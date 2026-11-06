//! Fixed official scrcpy distribution and bounded, exact-target child processes.
use sha2::{Digest, Sha256};
use std::{
    io::{Read, Write},
    path::{Path, PathBuf},
    process::{Child, Command, Stdio},
    sync::{
        atomic::{AtomicBool, Ordering},
        Arc,
    },
    time::{Duration, Instant},
};
pub const VERSION: &str = "3.3.3";
const SHA: &str = "4b458d33d0436688c69875cd267cae6fa8be08aa3c17772edf3a940a3dc4b17e";
const URL: &str =
    "https://github.com/Genymobile/scrcpy/releases/download/v3.3.3/scrcpy-win64-v3.3.3.zip";
fn download_client() -> Result<reqwest::Client, String> {
    // Session configs select ring locally; HTTP clients require a process default.
    let _ = rustls::crypto::ring::default_provider().install_default();
    reqwest::Client::builder()
        .https_only(true)
        .user_agent("LinkOS-ADB-Control")
        .connect_timeout(Duration::from_secs(10))
        .timeout(Duration::from_secs(120))
        .build()
        .map_err(|_| "无法准备组件下载".into())
}
pub fn command(exe: &Path) -> Command {
    use std::os::windows::process::CommandExt;
    let mut c = Command::new(exe);
    c.creation_flags(0x08000000);
    c.stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null());
    c
}
pub fn output(
    mut c: Command,
    input: Option<&str>,
    cancel: &AtomicBool,
    limit: Duration,
) -> Result<String, String> {
    c.stdout(Stdio::piped()).stderr(Stdio::piped());
    if input.is_some() {
        c.stdin(Stdio::piped());
    }
    let mut child = c.spawn().map_err(|_| "ADB 组件启动失败")?;
    if let Some(input) = input {
        if let Some(mut pipe) = child.stdin.take() {
            if pipe.write_all(input.as_bytes()).is_err() {
                let _ = child.kill();
                let _ = child.wait();
                return Err("无法提交配对码".into());
            }
        }
    }
    let overflow = Arc::new(AtomicBool::new(false));
    fn reader(
        mut stream: impl Read + Send + 'static,
        overflow: Arc<AtomicBool>,
    ) -> std::thread::JoinHandle<Vec<u8>> {
        std::thread::spawn(move || {
            let mut result = Vec::new();
            let mut buffer = [0; 4096];
            while let Ok(n) = stream.read(&mut buffer) {
                if n == 0 {
                    break;
                }
                if result.len() + n > 65536 {
                    overflow.store(true, Ordering::Release);
                } else {
                    result.extend_from_slice(&buffer[..n]);
                }
            }
            result
        })
    }
    let out = reader(child.stdout.take().unwrap(), overflow.clone());
    let err = reader(child.stderr.take().unwrap(), overflow.clone());
    let start = Instant::now();
    let status = loop {
        if cancel.load(Ordering::Acquire)
            || start.elapsed() > limit
            || overflow.load(Ordering::Acquire)
        {
            let _ = child.kill();
            let _ = child.wait();
            break Err("ADB 操作已取消或超时".to_string());
        }
        match child.try_wait() {
            Ok(Some(status)) => break Ok(status),
            Ok(None) => std::thread::sleep(Duration::from_millis(20)),
            Err(_) => {
                let _ = child.kill();
                let _ = child.wait();
                break Err("无法读取 ADB 状态".into());
            }
        }
    };
    let bytes = out.join().unwrap_or_default();
    let errors = err.join().unwrap_or_default();
    let status = status?;
    if !status.success() {
        return Err("ADB 操作失败，请检查手机授权和连接地址".into());
    }
    let mut result = String::from_utf8(bytes).map_err(|_| "ADB 返回格式无效")?;
    result.push_str(&String::from_utf8_lossy(&errors));
    Ok(result)
}
pub fn prepare(root: &Path, cancel: Arc<AtomicBool>) -> Result<PathBuf, String> {
    // USB data and optional scrcpy control reuse this distribution. Serialize extraction.
    static PREPARE: std::sync::Mutex<()> = std::sync::Mutex::new(());
    let _guard=loop {if cancel.load(Ordering::Acquire){return Err("组件准备已取消".into())}if let Ok(guard)=PREPARE.try_lock(){break guard}std::thread::sleep(Duration::from_millis(50));};
    let base = root.join(format!("adb-control-{VERSION}"));
    crate::runtime_config::reject_links(&base)?;
    std::fs::create_dir_all(&base).map_err(|_| "无法创建 ADB 组件目录")?;
    let archive = base.join("official.zip");
    crate::runtime_config::reject_links(&archive)?;
    let valid = || {
        std::fs::metadata(&archive).is_ok_and(|m| m.len() <= 50 * 1024 * 1024)
            && std::fs::read(&archive)
                .is_ok_and(|bytes| format!("{:x}", Sha256::digest(&bytes)) == SHA)
    };
    if !valid() {
        let pending = base.join("download.pending");
        crate::runtime_config::reject_links(&pending)?;
        let runtime = tokio::runtime::Builder::new_current_thread()
            .enable_all()
            .build()
            .map_err(|_| "无法准备组件下载")?;
        let result=runtime.block_on(async{
            let download=async{
                let client=download_client().map_err(|_|"无法准备组件下载")?;
                let mut response=client.get(URL).send().await.map_err(|_|"组件下载失败，请检查网络后重试")?.error_for_status().map_err(|_|"官方组件暂不可用")?;
                if response.content_length().is_some_and(|n|n>50*1024*1024){return Err("组件下载大小无效")}
                let mut bytes=Vec::new();while let Some(chunk)=response.chunk().await.map_err(|_|"组件下载中断")?{if bytes.len()+chunk.len()>50*1024*1024{return Err("组件下载过大")}bytes.extend_from_slice(&chunk);}
                if format!("{:x}",Sha256::digest(&bytes))!=SHA{return Err("官方组件校验失败")}
                std::fs::write(&pending,bytes).map_err(|_|"无法保存组件")?;Ok(())
            };
            tokio::pin!(download);loop{tokio::select!{result=&mut download=>break result,_=tokio::time::sleep(Duration::from_millis(40))=>if cancel.load(Ordering::Acquire){break Err("组件准备已取消")}}}
        });
        if let Err(e) = result {
            let _ = std::fs::remove_file(&pending);
            return Err(e.into());
        }
        if cancel.load(Ordering::Acquire) {
            let _ = std::fs::remove_file(&pending);
            return Err("组件准备已取消".into());
        }
        std::fs::rename(&pending, &archive).map_err(|_| "无法保存已校验组件")?;
    }
    // Re-extract the pinned archive at every explicit prepare. Never trust a mutable checksum manifest.
    // Only flat executable/runtime/license entries are materialized, never scripts or archive paths.
    let folder = base.join("runtime");
    crate::runtime_config::reject_links(&folder)?;
    std::fs::create_dir_all(&folder).map_err(|_| "无法准备 ADB 组件")?;
    let system = std::env::var_os("SystemRoot").ok_or("Windows 目录不可用")?;
    let mut c =
        command(&PathBuf::from(system).join("System32/WindowsPowerShell/v1.0/powershell.exe"));
    c.args(["-NoProfile","-NonInteractive","-Command",r#"$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.IO.Compression.FileSystem; $z=[IO.Compression.ZipFile]::OpenRead($env:LINKOS_ARCHIVE); try { foreach($e in $z.Entries) { $n=$e.Name; if($n -notmatch '^(scrcpy\.exe|adb\.exe|[A-Za-z0-9_.-]+\.dll|scrcpy-server|LICENSE|NOTICE(?:\.txt)?)$'){continue}; if($e.Length -gt 40000000){throw 'entry too large'}; $p=Join-Path $env:LINKOS_COMPONENTS $n; foreach($q in @($p,($p+'.pending'))) { if(Test-Path -LiteralPath $q){if((Get-Item -LiteralPath $q -Force).Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'linked component'}} }; [IO.Compression.ZipFileExtensions]::ExtractToFile($e,($p+'.pending'),$true); Move-Item -LiteralPath ($p+'.pending') -Destination $p -Force } } finally { $z.Dispose() }"#]);
    c.env("LINKOS_ARCHIVE", &archive)
        .env("LINKOS_COMPONENTS", &folder);
    output(c, None, &cancel, Duration::from_secs(20))?;
    for name in ["adb.exe", "scrcpy.exe", "scrcpy-server"] {
        crate::runtime_config::reject_links(&folder.join(name))?;
        if !folder.join(name).is_file() {
            return Err("官方组件不完整".into());
        }
    }
    Ok(folder)
}
pub fn adb(
    folder: &Path,
    args: &[&str],
    input: Option<&str>,
    cancel: &AtomicBool,
) -> Result<String, String> {
    let mut c = command(&folder.join("adb.exe"));
    c.args(args);
    output(c, input, cancel, Duration::from_secs(15))
}
pub fn mirror(folder: &Path, serial: &str) -> Result<Child, String> {
    let mut c = command(&folder.join("scrcpy.exe"));
    c.current_dir(folder)
        .env("ADB", folder.join("adb.exe"))
        .env("SCRCPY_SERVER_PATH", folder.join("scrcpy-server"));
    c.args([
        "--serial",
        serial,
        "--no-audio",
        "--no-clipboard-autosync",
        "--no-power-on",
        "--push-target=/sdcard/Download/LinkOS/",
        "--window-title=LinkOS · ADB 控制",
        "--max-size=1920",
        "--max-fps=60",
    ]);
    c.spawn().map_err(|_| "ADB 投屏启动失败".into())
}
pub fn window_control(pid: u32, close: bool) {
    use windows::core::BOOL;
    use windows::Win32::{
        Foundation::{HWND, LPARAM},
        UI::{
            Shell::DragAcceptFiles,
            WindowsAndMessaging::{EnumWindows, GetWindowThreadProcessId, PostMessageW, WM_CLOSE},
        },
    };
    struct Action {
        pid: u32,
        close: bool,
    }
    unsafe extern "system" fn visit(hwnd: HWND, param: LPARAM) -> BOOL {
        let a = &*(param.0 as *const Action);
        let mut id = 0;
        GetWindowThreadProcessId(hwnd, Some(&mut id));
        if id == a.pid {
            DragAcceptFiles(hwnd, false);
            if a.close {
                let _ = PostMessageW(Some(hwnd), WM_CLOSE, Default::default(), Default::default());
            }
        }
        BOOL(1)
    }
    let action = Action { pid, close };
    unsafe {
        let _ = EnumWindows(Some(visit), LPARAM(&action as *const Action as isize));
    }
}
pub fn stop(child: &mut Child) {
    window_control(child.id(), true);
    let until = Instant::now() + Duration::from_secs(2);
    while Instant::now() < until {
        if child.try_wait().ok().flatten().is_some() {
            return;
        }
        std::thread::sleep(Duration::from_millis(20));
    }
    let _ = child.kill();
    let _ = child.wait();
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn http_client_has_a_provider_on_an_independent_worker() {
        std::thread::spawn(|| {
            let runtime = tokio::runtime::Builder::new_current_thread()
                .enable_all()
                .build()
                .unwrap();
            runtime.block_on(async {
                assert!(download_client().is_ok());
            });
        })
        .join()
        .unwrap();
    }
    #[test]
    fn cancellation_ends_only_the_owned_command_and_rejects_nonzero_exit() {
        let exe = PathBuf::from(std::env::var_os("SystemRoot").unwrap())
            .join("System32/WindowsPowerShell/v1.0/powershell.exe");
        let mut failed = command(&exe);
        failed.args(["-NoProfile", "-NonInteractive", "-Command", "exit 7"]);
        assert!(output(
            failed,
            None,
            &AtomicBool::new(false),
            Duration::from_secs(10)
        )
        .is_err());
        let mut slow = command(&exe);
        slow.args([
            "-NoProfile",
            "-NonInteractive",
            "-Command",
            "Start-Sleep -Seconds 20",
        ]);
        let cancel = Arc::new(AtomicBool::new(false));
        let setter = cancel.clone();
        let worker = std::thread::spawn(move || {
            std::thread::sleep(Duration::from_millis(200));
            setter.store(true, Ordering::Release)
        });
        let start = Instant::now();
        assert!(output(slow, None, &cancel, Duration::from_secs(25)).is_err());
        worker.join().unwrap();
        assert!(start.elapsed() < Duration::from_secs(5));
    }
}
