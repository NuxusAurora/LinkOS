use serde::{Deserialize, Serialize};
use std::{
    collections::VecDeque,
    io::{Read, Write},
    path::{Path, PathBuf},
    process::{Child, Command, Stdio},
    sync::{mpsc, Arc, Condvar, Mutex},
    time::{Duration, Instant},
};

const AUDIO_QUEUE_PACKETS: usize = 4;
const AUDIO_WRITE_TIMEOUT: Duration = Duration::from_secs(2);

#[derive(Default)]
struct AudioState {
    pending: VecDeque<Vec<u8>>,
    closed: bool,
    writing_since: Option<Instant>,
    dropped: u64,
}
#[derive(Default)]
struct AudioQueue {
    state: Mutex<AudioState>,
    available: Condvar,
}
impl AudioQueue {
    fn push(&self, bytes: Vec<u8>, now: Instant) -> Result<(), String> {
        let mut state = self.state.lock().unwrap();
        if state.closed { return Err("虚拟音频设备已断开".into()); }
        if state.writing_since.is_some_and(|start| now.saturating_duration_since(start) >= AUDIO_WRITE_TIMEOUT) {
            return Err("音频输出持续阻塞超过 2 秒，请停止后重试".into());
        }
        // Live PCM cannot build an unbounded latency backlog. A network burst or
        // brief writer scheduling pause replaces the oldest pending audio; it is
        // not proof that the output device has failed. Preserve the old 4-packet
        // memory bound and separately detect a genuinely stuck OS pipe write.
        if state.pending.len() == AUDIO_QUEUE_PACKETS {
            state.pending.pop_front();
            state.dropped = state.dropped.saturating_add(1);
        }
        state.pending.push_back(bytes);
        self.available.notify_one();
        Ok(())
    }
    fn receive(&self) -> Option<Vec<u8>> {
        let mut state = self.state.lock().unwrap();
        while state.pending.is_empty() && !state.closed {
            state = self.available.wait(state).unwrap();
        }
        if state.closed { return None; }
        let bytes = state.pending.pop_front()?;
        state.writing_since = Some(Instant::now());
        Some(bytes)
    }
    fn written(&self) { self.state.lock().unwrap().writing_since = None; }
    fn dropped(&self) -> u64 { self.state.lock().unwrap().dropped }
    fn close(&self) {
        let mut state = self.state.lock().unwrap();
        state.closed = true;
        state.pending.clear();
        self.available.notify_all();
    }
}

#[derive(Clone, Serialize, Deserialize)]
pub struct AudioDevice {
    pub id: u32,
    pub name: String,
}
#[derive(Serialize)]
pub struct Availability {
    pub helper: bool,
    pub camera: bool,
    pub audio: Vec<AudioDevice>,
    pub manual_audio: Vec<AudioDevice>,
    pub detail: String,
}
fn helper() -> PathBuf {
    std::env::current_exe()
        .unwrap_or_default()
        .with_file_name("linkos-media-bridge.exe")
}
fn command() -> Command {
    let mut c = Command::new(helper());
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        c.creation_flags(0x08000000);
    }
    c
}
fn read_ready(mut stdout: impl Read) -> Vec<u8> {
    let mut result = vec![];
    let mut b = [0];
    while result.len() < 200 && stdout.read_exact(&mut b).is_ok() {
        if b[0] == b'\n' {
            break;
        }
        result.push(b[0]);
    }
    if result.last() == Some(&b'\r') {
        result.pop();
    }
    result
}
fn bounded_output(c:&mut Command)->Result<std::process::Output,String>{
    #[cfg(windows)] { use std::os::windows::process::CommandExt; c.creation_flags(0x08000000); }
    let mut child=c.stdout(Stdio::piped()).stderr(Stdio::null()).spawn().map_err(|_|"系统外设检查无法启动")?;
    let stdout=child.stdout.take().ok_or("系统外设检查输出不可用")?;
    let reader=std::thread::spawn(move||{let mut bytes=Vec::new();let _=stdout.take(65537).read_to_end(&mut bytes);bytes});
    let deadline=Instant::now()+Duration::from_secs(3);
    let status=loop {
        match child.try_wait() {Ok(Some(status))=>break Ok(status),Ok(None) if Instant::now()<deadline=>std::thread::sleep(Duration::from_millis(20)),_=>{let _=child.kill();let _=child.wait();break Err("系统外设检查超时".to_string())}}
    };
    let stdout=reader.join().unwrap_or_default();
    let status=status?;if stdout.len()>65536{return Err("系统外设检查输出超过限制".into())}
    Ok(std::process::Output{status,stdout,stderr:Vec::new()})
}
pub fn availability() -> Availability {
    if !helper().is_file() {
        return Availability {
            helper: false,
            camera: false,
            audio: vec![],
            manual_audio: vec![],
            detail: "请先构建并安装 LinkOS 摄像头组件；麦克风需已签名虚拟音频设备".into(),
        };
    }
    let camera = bounded_output(command().arg("--probe"))
        .ok()
        .is_some_and(|o| o.status.success());
    let devices = audio_outputs();
    let (audio, manual_audio) = split_audio_outputs(devices);
    Availability {
        helper: true,
        camera,
        audio,
        manual_audio,
        detail: if camera {
            "摄像头组件可用；麦克风请选择虚拟音频输出端"
        } else {
            "摄像头组件尚未注册，请运行安装脚本"
        }
        .into(),
    }
}
fn audio_outputs() -> Vec<AudioDevice> {
    bounded_output(command().arg("--devices"))
        .ok()
        .filter(|o| o.status.success())
        .and_then(|o| serde_json::from_slice::<Vec<AudioDevice>>(&o.stdout).ok())
        .unwrap_or_default()
}
fn split_audio_outputs(devices: Vec<AudioDevice>) -> (Vec<AudioDevice>, Vec<AudioDevice>) {
    let (automatic, manual): (Vec<_>,Vec<_>)=devices.into_iter().partition(known_virtual_output);
    (automatic,manual.into_iter().map(|mut d|{d.id=manual_output_token(&d);d}).collect())
}
fn known_virtual_output(d:&AudioDevice)->bool {
    let n=d.name.to_lowercase();
    n.contains("cable input") || n.contains("voicemeeter") || n.contains("vb-audio")
}
fn manual_output_token(d:&AudioDevice)->u32 {
    use sha2::{Digest,Sha256};
    let mut h=Sha256::new();h.update(d.id.to_le_bytes());h.update(d.name.as_bytes());
    let digest=h.finalize();
    // Names + WinMM index bind the user's snapshot selection to a live adapter.
    // The high bit separates manual tokens from ordinary OS device indices.
    u32::from_le_bytes(digest[..4].try_into().unwrap()) | 0x8000_0000
}
fn resolve_audio_output(devices:&[AudioDevice],selected:u32)->Option<u32> {
    let mut matches=devices.iter().filter(|d|if selected & 0x8000_0000 !=0 {
        !known_virtual_output(d) && manual_output_token(d)==selected
    }else{known_virtual_output(d) && d.id==selected});
    let id=matches.next()?.id;
    // Reject collisions, stale IDs, device reordering and unknown raw indices.
    matches.next().is_none().then_some(id)
}
#[cfg(test)]
#[test]
fn unrecognized_outputs_are_manual_only() {
    let (automatic, manual)=split_audio_outputs(vec![
        AudioDevice{id:0,name:"Speakers".into()},
        AudioDevice{id:1,name:"CABLE Input (VB-Audio Virtual Cable)".into()},
        AudioDevice{id:2,name:"Other Virtual Driver".into()},
    ]);
    assert_eq!(automatic.iter().map(|d|d.id).collect::<Vec<_>>(),vec![1]);
    assert!(manual.iter().all(|d|d.id & 0x8000_0000 != 0));
    let original=vec![AudioDevice{id:2,name:"Other Virtual Driver".into()}];
    let token=manual_output_token(&original[0]);
    assert_eq!(resolve_audio_output(&original,token),Some(2));
    assert_eq!(resolve_audio_output(&original,2),None,"raw unknown IDs are not desktop opt-in tokens");
    assert_eq!(resolve_audio_output(&[AudioDevice{id:2,name:"Speakers".into()}],token),None,"index reuse cannot redirect audio");
    assert_eq!(resolve_audio_output(&[AudioDevice{id:3,name:"Other Virtual Driver".into()}],token),None,"reordered output must be selected again");
    assert_eq!(resolve_audio_output(&[],token),None);
}
pub struct Bridge {
    child: Child,
    frame: Option<PathBuf>,
    frame_directory: Option<CameraDirectory>,
    audio: Option<Arc<AudioQueue>>,
    camera: Option<mpsc::SyncSender<Vec<u8>>>,
    writer: Option<std::thread::JoinHandle<()>>,
    fault: Arc<Mutex<Option<String>>>,
}
// Frame Server cannot resolve this app's private user-profile namespace. Keep
// only transient camera bytes in a fresh common-data directory, with a protected
// DACL; identity, trust and every other app file stay in the private state dir.
struct CameraDirectory(PathBuf);
impl CameraDirectory {
    fn create() -> Result<Self, String> {
        use windows::Win32::{System::Com::CoTaskMemFree, UI::Shell::{SHGetKnownFolderPath,FOLDERID_ProgramData,KF_FLAG_DEFAULT}};
        let root = unsafe {
            let value=SHGetKnownFolderPath(&FOLDERID_ProgramData,KF_FLAG_DEFAULT,None).map_err(|_|"系统摄像头临时目录不可用")?;
            let root=value.to_string();
            CoTaskMemFree(Some(value.0.cast()));
            PathBuf::from(root.map_err(|_|"系统摄像头临时目录无效")?)
        };
        let mut nonce=[0u8;16];
        getrandom::fill(&mut nonce).map_err(|_|"摄像头临时目录随机数不可用")?;
        let name:String=nonce.iter().map(|value|format!("{value:02x}")).collect();
        let path=root.join(format!("LinkOS-Camera-{name}"));
        // create_dir (not create_dir_all) rejects pre-existing/reparse targets.
        std::fs::create_dir(&path).map_err(|_|"无法创建系统摄像头临时目录")?;
        let dir=Self(path);
        let system=PathBuf::from(std::env::var_os("SystemRoot").ok_or("Windows 系统目录不可用")?).join("System32");
        let identity=bounded_output(Command::new(system.join("whoami.exe")).args(["/user","/fo","csv","/nh"]))?;
        if !identity.status.success(){return Err("无法确认摄像头目录所有者".into());}
        let text=String::from_utf8_lossy(&identity.stdout);
        let sid=text.split('"').find(|part|part.starts_with("S-1-") && part[2..].bytes().all(|c|c.is_ascii_digit() || c==b'-'))
            .ok_or("无法确认摄像头目录所有者")?;
        let owner=format!("*{sid}:(OI)(CI)F");
        let secured=bounded_output(Command::new(system.join("icacls.exe"))
            .arg(&dir.0).args(["/inheritance:r","/grant:r",&owner,"*S-1-5-18:(OI)(CI)F","*S-1-5-32-544:(OI)(CI)F","*S-1-5-19:(OI)(CI)RX"]))?;
        if !secured.status.success(){return Err("系统摄像头临时目录授权失败".into());}
        Ok(dir)
    }
}
impl Drop for CameraDirectory {
    fn drop(&mut self) {
        for name in ["frame.jpg","frame.pending"] {let _=std::fs::remove_file(self.0.join(name));}
        let _=std::fs::remove_dir(&self.0);
    }
}
// Unlike durable application stores, a live frame is replaced while Frame
// Server may still hold a shared-delete read handle. Legacy MoveFileEx rejects
// that case with ERROR_ACCESS_DENIED. POSIX rename preserves the old snapshot
// for existing readers and atomically publishes the complete new snapshot.
fn publish_camera_frame(path: &Path, bytes: &[u8]) -> Result<(), String> {
    use std::os::windows::{ffi::OsStrExt, fs::OpenOptionsExt, io::AsRawHandle};
    use windows::Win32::{Foundation::HANDLE, Storage::FileSystem::{SetFileInformationByHandle, FileRenameInfoEx}};
    #[repr(C)]
    struct RenameInfo {
        flags: u32,
        root: HANDLE,
        length: u32,
        name: [u16; 1024],
    }
    let publish = || -> std::io::Result<()> {
        let name: Vec<u16> = path.as_os_str().encode_wide().collect();
        if name.len() > 1024 { return Err(std::io::Error::new(std::io::ErrorKind::InvalidInput, "camera frame path too long")); }
        let mut file = std::fs::OpenOptions::new().write(true).create(true).truncate(true)
            .access_mode(0x40000000 | 0x00010000) // GENERIC_WRITE | DELETE
            .open(path.with_extension("pending"))?;
        file.write_all(bytes)?;
        file.sync_all()?;
        let mut info = RenameInfo { flags: 3, root: HANDLE::default(), length: (name.len()*2) as u32, name: [0;1024] };
        info.name[..name.len()].copy_from_slice(&name);
        // FILE_RENAME_FLAG_REPLACE_IF_EXISTS | FILE_RENAME_FLAG_POSIX_SEMANTICS.
        unsafe { SetFileInformationByHandle(HANDLE(file.as_raw_handle()), FileRenameInfoEx,
            (&info as *const RenameInfo).cast(), (std::mem::offset_of!(RenameInfo,name)+name.len()*2) as u32) }
            .map_err(std::io::Error::from)?;
        Ok(())
    };
    publish().map_err(|error| format!("摄像头帧发布失败：{error}"))
}
impl Bridge {
    pub fn camera(path: PathBuf) -> Result<Self, String> {
        if !path.is_absolute() {
            return Err("摄像头帧目录无效".into());
        }
        let directory=CameraDirectory::create()?;
        let path=directory.0.join("frame.jpg");
        let mut bridge=Self::start(command().arg("--camera").arg(&path), Some(path), false)?;
        bridge.frame_directory=Some(directory);
        Ok(bridge)
    }
    pub fn microphone(device: u32) -> Result<Self, String> {
        // Only explicit desktop selections reach here for unrecognized drivers.
        // Re-enumerate so stale/nonexistent IDs fail before opening the helper.
        let device=resolve_audio_output(&audio_outputs(),device)
            .ok_or("接收端已变化或不可用，请重新检测并选择虚拟音频驱动的接收端")?;
        Self::start(command().arg("--audio").arg(device.to_string()), None, true)
    }
    fn start(c: &mut Command, frame: Option<PathBuf>, audio: bool) -> Result<Self, String> {
        let mut child = c
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .stderr(Stdio::null())
            .spawn()
            .map_err(|_| "LinkOS 系统外设组件无法启动，请先安装组件")?;
        let stdout = child.stdout.take().ok_or("系统外设组件输出不可用")?;
        let (send, recv) = mpsc::sync_channel(1);
        let ready = std::thread::spawn(move || {
            let _ = send.send(read_ready(stdout));
        });
        if recv.recv_timeout(Duration::from_secs(8)).ok().as_deref() != Some(b"ready") {
            let _ = child.kill();
            let _ = child.wait();
            let _ = ready.join();
            return Err("系统外设组件未就绪，请检查摄像头注册或虚拟音频驱动".into());
        }
        let _ = ready.join();
        let fault = Arc::new(Mutex::new(None));
        let mut bridge = Self {
            child,
            frame,
            frame_directory: None,
            audio: None,
            camera: None,
            writer: None,
            fault: fault.clone(),
        };
        if audio {
            let mut stdin = bridge.child.stdin.take().ok_or("虚拟音频管道不可用")?;
            let queue = Arc::new(AudioQueue::default());
            bridge.audio = Some(queue.clone());
            bridge.writer = Some(std::thread::spawn(move || {
                while let Some(bytes) = queue.receive() {
                    if stdin
                        .write_all(&(bytes.len() as u32).to_le_bytes())
                        .and_then(|_| stdin.write_all(&bytes))
                        .is_err()
                    {
                        *fault.lock().unwrap() = Some("虚拟音频设备已断开".into());
                        queue.close();
                        break;
                    }
                    queue.written();
                }
            }));
        } else if let Some(path)=bridge.frame.clone() {
            let (tx,rx)=mpsc::sync_channel::<Vec<u8>>(1);
            bridge.camera=Some(tx);
            bridge.writer=Some(std::thread::spawn(move||{
                while let Ok(bytes)=rx.recv() {
                    if let Err(error)=publish_camera_frame(&path,&bytes){*fault.lock().unwrap()=Some(error);break;}
                }
            }));
        }
        Ok(bridge)
    }
    pub fn push(&mut self, kind: u8, payload: &[u8]) -> Result<(), String> {
        if let Some(error) = self.fault.lock().unwrap().clone() {
            return Err(error);
        }
        if self
            .child
            .try_wait()
            .map_err(|_| "系统外设状态不可用")?
            .is_some()
        {
            return Err("系统外设组件已退出".into());
        }
        if kind == 1 {
            self.frame.as_ref().ok_or("媒体类型不匹配")?;
            let (w, h) = image::ImageReader::new(std::io::Cursor::new(payload))
                .with_guessed_format()
                .map_err(|_| "图片格式无效")?
                .into_dimensions()
                .map_err(|_| "图片格式无效")?;
            if w == 0 || h == 0 || w > 1280 || h > 1280 {
                return Err("摄像头画面尺寸超出限制".into());
            }
            match self.camera.as_ref().ok_or("摄像头管道不可用")?.try_send(payload.to_vec()) {
                Ok(()) | Err(mpsc::TrySendError::Full(_))=>Ok(()), // bounded preview: drop an obsolete frame
                Err(_)=>Err("摄像头帧输出已关闭".into()),
            }
        } else {
            self.audio.as_ref().ok_or("媒体类型不匹配")?.push(payload.to_vec(), Instant::now())
        }
    }
    pub fn audio_dropped_packets(&self) -> u64 {
        self.audio.as_ref().map_or(0, |queue| queue.dropped())
    }
    pub fn retire(self)->std::thread::JoinHandle<()> {
        // Child exit and disk/pipe cleanup must never run under a business or
        // authorization lock, or on the shared network reader.
        std::thread::spawn(move||drop(self))
    }
}
impl Drop for Bridge {
    fn drop(&mut self) {
        if let Some(queue) = self.audio.take() { queue.close(); }
        self.camera.take();
        self.child.stdin.take();
        let limit = Instant::now() + Duration::from_millis(800);
        while Instant::now() < limit {
            if self.child.try_wait().ok().flatten().is_some() {
                break;
            }
            std::thread::sleep(Duration::from_millis(20));
        }
        if self.child.try_wait().ok().flatten().is_none() {
            let _ = self.child.kill();
        }
        let _ = self.child.wait();
        if let Some(writer) = self.writer.take() {
            let _ = writer.join();
        }
        if let Some(path) = &self.frame {
            let _ = std::fs::remove_file(path);
        }
    }
}
pub fn open(path: &Path, folder: bool) -> Result<(), String> {
    if !path.is_absolute() || !path.exists() {
        return Err("下载文件已被移动或删除".into());
    }
    let path = crate::windows_paths::shell_path(path);
    let mut c = Command::new("explorer.exe");
    if folder {
        return select_file(&path);
    } else {
        let extension = path
            .extension()
            .and_then(|e| e.to_str())
            .unwrap_or("")
            .to_ascii_lowercase();
        if [
            "exe", "com", "bat", "cmd", "ps1", "vbs", "js", "msi", "lnk", "url", "scr", "hta",
        ]
        .contains(&extension.as_str())
        {
            return select_file(&path);
        } else {
            c.arg(path);
        }
    }
    c.spawn()
        .map(|_| ())
        .map_err(|_| "文件无法打开，请从收件目录手动打开".into())
}

fn select_file(path: &Path) -> Result<(), String> {
    use std::os::windows::ffi::OsStrExt;
    use windows::Win32::{
        System::Com::{CoInitializeEx, CoUninitialize, COINIT_MULTITHREADED},
        UI::Shell::{ILFree, SHOpenFolderAndSelectItems, SHParseDisplayName},
    };
    struct Com(bool);
    impl Drop for Com {
        fn drop(&mut self) { if self.0 { unsafe { CoUninitialize(); } } }
    }
    struct Item(*mut windows::Win32::UI::Shell::Common::ITEMIDLIST);
    impl Drop for Item {
        fn drop(&mut self) { unsafe { ILFree(Some(self.0)); } }
    }
    unsafe {
        let hr = CoInitializeEx(None, COINIT_MULTITHREADED);
        // An existing STA is usable too; only balance successful init calls.
        if hr.is_err() && hr.0 as u32 != 0x80010106 {
            return Err("系统文件夹服务不可用".into());
        }
        let _com = Com(hr.is_ok());
        let name: Vec<u16> = path.as_os_str().encode_wide().chain([0]).collect();
        let mut item = std::ptr::null_mut();
        SHParseDisplayName(windows::core::PCWSTR(name.as_ptr()), None, &mut item, 0, None)
            .map_err(|_| "文件已移动或系统无法定位文件".to_string())?;
        let item = Item(item);
        // With no child array, Shell opens the parent and selects this item.
        SHOpenFolderAndSelectItems(item.0, None, 0)
            .map_err(|_| "文件夹无法打开，请从收件目录手动打开".into())
    }
}

#[cfg(test)]
mod tests {
    use super::{read_ready, AudioQueue, Bridge, AUDIO_WRITE_TIMEOUT};
    use std::{process::Command, time::{Duration, Instant}, sync::{mpsc, Arc}};
    #[test]
    fn camera_publication_preserves_open_reader_snapshot() {
        use std::{io::Read, os::windows::fs::OpenOptionsExt};
        let mut nonce=[0u8;16];getrandom::fill(&mut nonce).unwrap();
        let folder=std::env::temp_dir().join(format!("linkos-frame-{:032x}",u128::from_le_bytes(nonce)));
        std::fs::create_dir(&folder).unwrap();
        let path=folder.join("frame.jpg");
        super::publish_camera_frame(&path,b"old-complete-frame").unwrap();
        let mut reader=std::fs::OpenOptions::new().read(true).share_mode(7).open(&path).unwrap();
        for _ in 0..100 { super::publish_camera_frame(&path,b"new-complete-frame").unwrap(); }
        let mut old=Vec::new();reader.read_to_end(&mut old).unwrap();
        assert_eq!(old,b"old-complete-frame");
        assert_eq!(std::fs::read(&path).unwrap(),b"new-complete-frame");
        assert!(!path.with_extension("pending").exists());
        drop(reader);std::fs::remove_file(path).unwrap();std::fs::remove_dir(folder).unwrap();
    }
    #[test]
    #[ignore = "requires the matching registered camera DLL, adjacent native helper and LINKOS_FFMPEG; hold the Windows test queue"]
    fn camera_frames_reach_system_consumer_and_clean_up() {
        use std::process::Stdio;
        use std::os::windows::process::CommandExt;
        let ffmpeg=std::env::var_os("LINKOS_FFMPEG").expect("explicit FFmpeg path");
        let mut bridge=Bridge::camera(std::env::temp_dir().join("unused-camera-state.jpg")).unwrap();
        let path=bridge.frame.clone().unwrap();
        let directory=path.parent().unwrap().to_path_buf();
        let name=directory.file_name().unwrap().to_str().unwrap();
        let nonce=name.strip_prefix("LinkOS-Camera-").unwrap();
        assert_eq!(nonce.len(),32);
        assert!(nonce.bytes().all(|value|value.is_ascii_hexdigit()));
        println!("isolated camera directory {}",directory.display());
        let mut jpeg=Vec::new();
        image::codecs::jpeg::JpegEncoder::new(&mut jpeg).encode(&[210,100,60].repeat(480*640),480,640,image::ExtendedColorType::Rgb8).unwrap();
        let devices=Command::new(&ffmpeg).creation_flags(0x08000000).args(["-hide_banner","-list_devices","true","-f","dshow","-i","dummy"]).output().unwrap();
        let names=String::from_utf8_lossy(&devices.stderr);
        let name=names.lines().find(|line|line.contains("LinkOS Phone Camera") && line.contains("(video)"))
            .and_then(|line|line.split('"').nth(1)).expect("registered LinkOS camera");
        let mut consumer=Command::new(ffmpeg).creation_flags(0x08000000)
            .args(["-hide_banner","-nostdin","-nostats","-f","dshow","-i",&format!("video={name}"),"-t","120","-vf","signalstats,metadata=mode=print:key=lavfi.signalstats.YAVG","-f","null","-"])
            .stdout(Stdio::null()).stderr(Stdio::piped()).spawn().unwrap();
        let mut stderr=consumer.stderr.take().unwrap();
        let reader=std::thread::spawn(move || {
            use std::io::Read;
            let mut bytes=Vec::new();
            stderr.by_ref().take(1024*1024).read_to_end(&mut bytes).unwrap();
            bytes
        });
        let deadline=Instant::now()+Duration::from_secs(140);
        let mut timed_out=false;
        loop {
            if consumer.try_wait().unwrap().is_some(){break;}
            if Instant::now()>=deadline {timed_out=true;consumer.kill().unwrap();break;}
            bridge.push(1,&jpeg).unwrap();
            std::thread::sleep(Duration::from_millis(50));
        }
        let result=consumer.wait_with_output().unwrap();
        let bytes=reader.join().unwrap();
        let output=String::from_utf8_lossy(&bytes);
        let levels:Vec<f64>=output.lines().filter_map(|line|line.split("lavfi.signalstats.YAVG=").nth(1)?.parse().ok()).collect();
        assert!(!timed_out && result.status.success(),"{output}");
        assert!(levels.len()>=1800 && levels.iter().all(|value|*value>50.0) && !output.contains("Error during demuxing"),"{output}");
        drop(bridge);
        assert!(!path.exists() && !directory.exists(),"capture stop must remove its own transient frame and directory");
    }
    #[test]
    fn audio_burst_survives_a_brief_consumer_pause() {
        let mut helper = Command::new("powershell.exe");
        use std::os::windows::process::CommandExt;
        helper.creation_flags(0x08000000);
        helper.args(["-NoProfile", "-NonInteractive", "-Command",
            "[Console]::WriteLine('ready'); Start-Sleep -Milliseconds 200; [Console]::OpenStandardInput().CopyTo([System.IO.Stream]::Null)"]);
        let mut bridge = Bridge::start(&mut helper, None, true).unwrap();
        for _ in 0..100 {
            bridge.push(2, &[0; 1920]).expect("a transient audio burst must not stop an otherwise healthy session");
        }
        std::thread::sleep(Duration::from_millis(500));
        bridge.push(2, &[0; 1920]).expect("consumer resumes after the burst");
        assert!(bridge.audio_dropped_packets() > 0, "transient drops are observable");
    }
    #[test]
    fn audio_queue_retains_latest_bounded_packets_and_counts_drops() {
        let queue = AudioQueue::default();
        let now = Instant::now();
        for value in 0..100 { queue.push(vec![value], now).unwrap(); }
        assert_eq!(queue.dropped(), 96);
        for expected in 96..100 {
            assert_eq!(queue.receive().unwrap(), vec![expected]);
            queue.written();
        }
    }
    #[test]
    fn audio_queue_distinguishes_a_stuck_write_from_a_transient_burst() {
        let queue = AudioQueue::default();
        queue.push(vec![0], Instant::now()).unwrap();
        queue.receive().unwrap();
        let since = queue.state.lock().unwrap().writing_since.unwrap();
        queue.push(vec![1], since + Duration::from_millis(200)).unwrap();
        assert!(queue.push(vec![2], since + AUDIO_WRITE_TIMEOUT).unwrap_err().contains("持续阻塞"));
        queue.written();
        queue.push(vec![3], since + AUDIO_WRITE_TIMEOUT).unwrap();
    }
    #[test]
    fn closing_audio_discards_pending_data_and_wakes_the_writer() {
        let queue = Arc::new(AudioQueue::default());
        let other = queue.clone();
        let (sent, received) = mpsc::channel();
        let reader = std::thread::spawn(move || sent.send(other.receive()).unwrap());
        queue.close();
        assert_eq!(received.recv_timeout(Duration::from_secs(1)).unwrap(), None);
        reader.join().unwrap();
        assert!(queue.push(vec![0], Instant::now()).is_err());
        let pending = AudioQueue::default();
        pending.push(vec![0], Instant::now()).unwrap();
        pending.close();
        assert_eq!(pending.receive(), None);
    }
    #[test]
    fn helper_ready_accepts_windows_line_endings_and_bounds_output() {
        assert_eq!(read_ready(&b"ready\r\n"[..]), b"ready");
        assert_eq!(read_ready(&b"ready\n"[..]), b"ready");
        assert_ne!(read_ready(&b"error\r\n"[..]), b"ready");
        assert_eq!(read_ready(&vec![b'x'; 201][..]).len(), 200);
    }
}
