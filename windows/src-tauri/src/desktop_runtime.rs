//! Production launch/storage boundary. Never reads or creates an identity.
use std::{
    ffi::{OsStr, OsString},
    fs::{File, OpenOptions},
    os::windows::{ffi::OsStrExt, fs::OpenOptionsExt, io::AsRawHandle},
    path::Path,
};
use windows::{
    core::{PCWSTR, PWSTR},
    Win32::{
        Foundation::{CloseHandle, HANDLE},
        Security::{EqualSid, GetTokenInformation, TokenUser, TOKEN_QUERY, TOKEN_USER},
        Storage::FileSystem::{
            GetFinalPathNameByHandleW, FILE_FLAG_BACKUP_SEMANTICS, GETFINALPATHNAMEBYHANDLE_FLAGS,
        },
        System::Threading::{
            CreateProcessW, DeleteProcThreadAttributeList, GetCurrentProcess,
            InitializeProcThreadAttributeList, OpenProcess, OpenProcessToken,
            UpdateProcThreadAttribute, CREATE_NO_WINDOW, EXTENDED_STARTUPINFO_PRESENT,
            LPPROC_THREAD_ATTRIBUTE_LIST, PROCESS_CREATE_PROCESS, PROCESS_INFORMATION,
            PROCESS_QUERY_LIMITED_INFORMATION, PROC_THREAD_ATTRIBUTE_DESKTOP_APP_POLICY,
            PROC_THREAD_ATTRIBUTE_PARENT_PROCESS, STARTUPINFOEXW,
        },
        UI::WindowsAndMessaging::{GetShellWindow, GetWindowThreadProcessId},
    },
};

pub const CHILD_MARKER: &str = "--linkos-desktop-runtime";
struct OwnedHandle(HANDLE);
impl Drop for OwnedHandle {
    fn drop(&mut self) {
        unsafe {
            let _ = CloseHandle(self.0);
        }
    }
}
struct Attributes {
    list: LPPROC_THREAD_ATTRIBUTE_LIST,
    _storage: Vec<usize>,
}
impl Drop for Attributes {
    fn drop(&mut self) {
        unsafe {
            DeleteProcThreadAttributeList(self.list);
        }
    }
}

pub fn arguments(args: Vec<OsString>) -> Result<(Vec<OsString>, bool), String> {
    let count = args
        .iter()
        .filter(|a| a.as_os_str() == OsStr::new(CHILD_MARKER))
        .count();
    if count > 1 {
        return Err("启动参数重复".into());
    }
    Ok((
        args.into_iter()
            .filter(|a| a.as_os_str() != OsStr::new(CHILD_MARKER))
            .collect(),
        count == 1,
    ))
}

// Windows CommandLineToArgvW/CRT quoting; no shell, preserve Unicode and trailing slashes.
fn quote(value: &OsStr) -> Vec<u16> {
    let mut out = vec![b'"' as u16];
    let mut slashes = 0;
    for c in value.encode_wide() {
        if c == b'\\' as u16 {
            slashes += 1;
            continue;
        }
        out.extend(std::iter::repeat_n(
            b'\\' as u16,
            if c == b'"' as u16 {
                slashes * 2 + 1
            } else {
                slashes
            },
        ));
        out.push(c);
        slashes = 0;
    }
    out.extend(std::iter::repeat_n(b'\\' as u16, slashes * 2));
    out.push(b'"' as u16);
    out
}
fn token_user(process: HANDLE) -> Result<Vec<usize>, String> {
    let mut raw = HANDLE::default();
    unsafe { OpenProcessToken(process, TOKEN_QUERY, &mut raw) }.map_err(|_| "无法核对桌面用户")?;
    let token = OwnedHandle(raw);
    let mut bytes = 0;
    let _ = unsafe { GetTokenInformation(token.0, TokenUser, None, 0, &mut bytes) };
    if bytes == 0 || bytes > 4096 {
        return Err("桌面用户信息无效".into());
    }
    let mut data = vec![0usize; (bytes as usize).div_ceil(std::mem::size_of::<usize>())];
    unsafe {
        GetTokenInformation(
            token.0,
            TokenUser,
            Some(data.as_mut_ptr().cast()),
            bytes,
            &mut bytes,
        )
    }
    .map_err(|_| "无法读取桌面用户")?;
    Ok(data)
}

/// Start only our own executable with the current interactive user's desktop context.
/// A desktop-app-policy flag alone does not remove an already inherited file view.
pub fn relaunch(exe: &Path, args: &[OsString]) -> Result<(), String> {
    let mut args = args.to_vec();
    args.push(CHILD_MARKER.into());
    let _child = spawn_desktop(exe, &args)?;
    Ok(())
}
fn spawn_desktop(exe: &Path, args: &[OsString]) -> Result<OwnedHandle, String> {
    let mut pid = 0;
    unsafe {
        GetWindowThreadProcessId(GetShellWindow(), Some(&mut pid));
    }
    if pid == 0 {
        return Err("交互桌面尚未就绪，请稍后启动 LinkOS".into());
    }
    let parent = OwnedHandle(
        unsafe {
            OpenProcess(
                PROCESS_CREATE_PROCESS | PROCESS_QUERY_LIMITED_INFORMATION,
                false,
                pid,
            )
        }
        .map_err(|_| "无法打开当前用户桌面")?,
    );
    let own = token_user(unsafe { GetCurrentProcess() })?;
    let desktop = token_user(parent.0)?;
    unsafe {
        EqualSid(
            (*(own.as_ptr().cast::<TOKEN_USER>())).User.Sid,
            (*(desktop.as_ptr().cast::<TOKEN_USER>())).User.Sid,
        )
    }
    .map_err(|_| "桌面用户不同；保留原绑定并停止启动")?;
    let mut size = 0;
    let _ = unsafe { InitializeProcThreadAttributeList(None, 2, None, &mut size) };
    if size == 0 || size > 65536 {
        return Err("启动属性无效".into());
    }
    let mut storage = vec![0usize; size.div_ceil(std::mem::size_of::<usize>())];
    let list = LPPROC_THREAD_ATTRIBUTE_LIST(storage.as_mut_ptr().cast());
    unsafe { InitializeProcThreadAttributeList(Some(list), 2, None, &mut size) }
        .map_err(|_| "无法初始化独立启动")?;
    let attributes = Attributes {
        list,
        _storage: storage,
    };
    let policy = 1u32;
    unsafe {
        UpdateProcThreadAttribute(
            attributes.list,
            0,
            PROC_THREAD_ATTRIBUTE_PARENT_PROCESS as usize,
            Some((&parent.0 as *const HANDLE).cast()),
            std::mem::size_of::<HANDLE>(),
            None,
            None,
        )
        .map_err(|_| "无法设置桌面启动上下文")?;
        UpdateProcThreadAttribute(
            attributes.list,
            0,
            PROC_THREAD_ATTRIBUTE_DESKTOP_APP_POLICY as usize,
            Some((&policy as *const u32).cast()),
            std::mem::size_of::<u32>(),
            None,
            None,
        )
        .map_err(|_| "无法隔离桌面运行时")?;
    }
    let application: Vec<_> = exe.as_os_str().encode_wide().chain(Some(0)).collect();
    let cwd: Vec<_> = exe
        .parent()
        .ok_or("程序目录无效")?
        .as_os_str()
        .encode_wide()
        .chain(Some(0))
        .collect();
    let mut command = quote(exe.as_os_str());
    for arg in args.iter().map(OsString::as_os_str) {
        command.push(b' ' as u16);
        command.extend(quote(arg));
    }
    if command.contains(&0) || command.len() > 32766 {
        return Err("启动参数无效或过长".into());
    }
    command.push(0);
    let mut startup = STARTUPINFOEXW::default();
    startup.StartupInfo.cb = std::mem::size_of::<STARTUPINFOEXW>() as u32;
    startup.lpAttributeList = attributes.list;
    let mut process = PROCESS_INFORMATION::default();
    unsafe {
        CreateProcessW(
            PCWSTR(application.as_ptr()),
            Some(PWSTR(command.as_mut_ptr())),
            None,
            None,
            false,
            EXTENDED_STARTUPINFO_PRESENT | CREATE_NO_WINDOW,
            None,
            PCWSTR(cwd.as_ptr()),
            &startup.StartupInfo,
            &mut process,
        )
    }
    .map_err(|_| "无法独立启动 LinkOS；原身份未修改")?;
    let _thread = OwnedHandle(process.hThread);
    Ok(OwnedHandle(process.hProcess))
}

fn comparable(path: &str) -> String {
    path.strip_prefix(r"\\?\")
        .unwrap_or(path)
        .trim_end_matches(['\\', '/'])
        .replace('/', r"\")
        .to_lowercase()
}
pub fn physical_path(file: &File) -> Result<String, String> {
    let mut data = vec![0u16; 32768];
    let n = unsafe {
        GetFinalPathNameByHandleW(
            HANDLE(file.as_raw_handle()),
            &mut data,
            GETFINALPATHNAMEBYHANDLE_FLAGS(0),
        )
    } as usize;
    if n == 0 || n >= data.len() {
        return Err("无法确认实际数据目录".into());
    }
    String::from_utf16(&data[..n]).map_err(|_| "实际数据目录无效".into())
}
/// Lifetime cross-session profile lock, acquired before any DPAPI/TrustStore access.
pub fn guard(dir: &Path) -> Result<File, String> {
    if !dir.is_absolute() {
        return Err("数据目录必须是绝对路径".into());
    }
    std::fs::create_dir_all(dir).map_err(|_| "无法打开原数据目录")?;
    let directory = OpenOptions::new()
        .read(true)
        .custom_flags(FILE_FLAG_BACKUP_SEMANTICS.0)
        .open(dir)
        .map_err(|_| "无法核对原数据目录")?;
    if comparable(&physical_path(&directory)?) != comparable(&dir.to_string_lossy()) {
        return Err("启动环境重定向了数据目录；已停止以保留原绑定".into());
    }
    let path = dir.join("desktop-profile.lock");
    let lock = OpenOptions::new()
        .read(true)
        .write(true)
        .create(true)
        .truncate(false)
        .share_mode(0)
        .open(&path)
        .map_err(|_| "原数据目录正被另一会话使用")?;
    if comparable(&physical_path(&lock)?) != comparable(&path.to_string_lossy()) {
        return Err("启动环境重定向了数据文件；已停止以保留原绑定".into());
    }
    Ok(lock)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn arguments_preserve_background_and_test_options() {
        let args = vec![OsString::from("--background"), OsString::from(CHILD_MARKER)];
        let (value, child) = arguments(args).unwrap();
        assert!(child);
        assert_eq!(value, vec![OsString::from("--background")]);
        assert!(arguments(vec![CHILD_MARKER.into(), CHILD_MARKER.into()]).is_err());
        let (value, child) = arguments(vec!["--test-instance".into(), "lane-a".into()]).unwrap();
        assert!(!child);
        assert_eq!(value.len(), 2);
    }
    #[test]
    fn windows_arguments_escape_quotes_unicode_and_final_backslashes() {
        let text = |s: &str| String::from_utf16(&quote(OsStr::new(s))).unwrap();
        assert_eq!(text(""), "\"\"");
        assert_eq!(text("中文 path"), "\"中文 path\"");
        assert_eq!(text("a\"b"), "\"a\\\"b\"");
        assert_eq!(text("C:\\path\\"), "\"C:\\path\\\\\"");
    }
    #[test]
    fn profile_is_exclusive_and_released_with_the_owner() {
        let dir = std::env::temp_dir().join(format!("linkos-profile-{}", std::process::id()));
        let first = guard(&dir).unwrap();
        assert!(guard(&dir).is_err());
        drop(first);
        let second = guard(&dir).unwrap();
        drop(second);
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]
    fn redirected_profile_is_rejected_before_any_key_is_created() {
        let dir = std::path::PathBuf::from(std::env::var_os("LOCALAPPDATA").unwrap())
            .join("LinkOS/RuntimeProbe")
            .join(format!("redirected-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let directory = OpenOptions::new()
            .read(true)
            .custom_flags(FILE_FLAG_BACKUP_SEMANTICS.0)
            .open(&dir)
            .unwrap();
        if comparable(&physical_path(&directory).unwrap()) != comparable(&dir.to_string_lossy()) {
            assert!(guard(&dir).is_err());
        } else {
            let owned = guard(&dir).unwrap();
            drop(owned);
        }
        assert!(!dir.join("identity.dpapi").exists());
        drop(directory);
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]
    fn physical_comparison_accepts_extended_dos_paths_but_not_package_shadows() {
        assert_eq!(
            comparable(r"\\?\C:\Users\A\AppData\Local\dev.linkos.desktop"),
            comparable(r"c:\users\a\appdata\local\dev.linkos.desktop")
        );
        assert_ne!(
            comparable(r"C:\Users\A\AppData\Local\dev.linkos.desktop"),
            comparable(
                r"C:\Users\A\AppData\Local\Packages\app\LocalCache\Local\dev.linkos.desktop"
            )
        );
    }
    #[test]
    #[ignore = "spawned only by desktop_child_uses_the_actual_profile"]
    fn child_profile_probe() {
        let exe = std::env::current_exe().unwrap();
        let dir = std::path::PathBuf::from(std::env::var_os("LOCALAPPDATA").unwrap())
            .join("LinkOS/RuntimeProbe")
            .join(exe.file_stem().unwrap());
        let file = guard(&dir).unwrap();
        std::fs::write(exe.with_extension("desktop-child.json"),serde_json::to_vec(&serde_json::json!({"physical":physical_path(&file).unwrap(),"expected":dir.join("desktop-profile.lock")})).unwrap()).unwrap();
        drop(file);
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]
    fn desktop_child_uses_the_actual_profile() {
        use windows::Win32::{
            Foundation::WAIT_OBJECT_0,
            System::Threading::{GetExitCodeProcess, WaitForSingleObject},
        };
        let exe = std::env::current_exe().unwrap();
        let output = exe.with_extension("desktop-child.json");
        let child = spawn_desktop(
            &exe,
            &[
                "--ignored".into(),
                "--exact".into(),
                "desktop_runtime::tests::child_profile_probe".into(),
                "--nocapture".into(),
            ],
        )
        .unwrap();
        assert_eq!(
            unsafe { WaitForSingleObject(child.0, 30_000) },
            WAIT_OBJECT_0
        );
        let mut code = 1;
        unsafe { GetExitCodeProcess(child.0, &mut code) }.unwrap();
        assert_eq!(code, 0);
        let row: serde_json::Value =
            serde_json::from_slice(&std::fs::read(&output).unwrap()).unwrap();
        assert_eq!(
            comparable(row["physical"].as_str().unwrap()),
            comparable(row["expected"].as_str().unwrap())
        );
        std::fs::remove_file(output).unwrap();
    }
}
