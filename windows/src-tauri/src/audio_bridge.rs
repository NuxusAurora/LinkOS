//! Explicit endpoint WASAPI helper. Bounded memory queues; no default device changes.
use serde::{Deserialize, Serialize};
use std::{
    io::{Read, Write},
    process::{Child, Command, Stdio},
    sync::{
        atomic::{AtomicBool, Ordering},
        mpsc, Arc,
    },
    thread::JoinHandle,
};
#[derive(Clone, Serialize, Deserialize)]
pub struct Device {
    pub id: String,
    pub name: String,
    #[serde(default)]pub headphones:bool,
    #[serde(default)]pub default:bool,
}
fn command() -> Command {
    let mut c = Command::new(
        std::env::current_exe()
            .unwrap_or_default()
            .with_file_name("linkos-media-bridge.exe"),
    );
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        c.creation_flags(0x08000000);
    }
    c
}
pub fn devices() -> Result<Vec<Device>, String> {
    let mut cmd = command();
    cmd.arg("--share-devices");
    device_output(cmd, std::time::Duration::from_secs(3))
}
fn device_output(mut cmd: Command, limit: std::time::Duration) -> Result<Vec<Device>, String> {
    const MAX_OUTPUT: usize = 65536;
    let mut child = cmd.stdin(Stdio::null()).stdout(Stdio::piped()).stderr(Stdio::null())
        .spawn().map_err(|_| "请构建共享音频组件")?;
    let stdout = child.stdout.take().expect("piped stdout");
    let (tx, rx) = mpsc::sync_channel(1);
    let reader = std::thread::spawn(move || {
        let mut bytes = Vec::new();
        let result = stdout.take((MAX_OUTPUT + 1) as u64).read_to_end(&mut bytes)
            .map(|_| bytes).map_err(|_| "无法读取音频设备".to_string());
        let _ = tx.send(result);
    });
    let deadline = std::time::Instant::now() + limit;
    let mut output = None;
    let result = loop {
        if output.is_none() {
            if let Ok(value) = rx.try_recv() { output = Some(value); }
        }
        match output.as_ref() {
            Some(Err(_)) => break Err("无法读取音频设备".into()),
            Some(Ok(bytes)) if bytes.len() > MAX_OUTPUT => break Err("音频设备列表过大".into()),
            _ => {}
        }
        match child.try_wait() {
            Ok(Some(status)) if !status.success() => break Err("无法读取音频设备".into()),
            Ok(Some(_)) if output.is_some() => break parse_devices(output.take().unwrap().unwrap()),
            Err(_) => break Err("无法读取音频设备".into()),
            _ => {}
        }
        if std::time::Instant::now() >= deadline { break Err("声音设备读取超时".into()); }
        std::thread::sleep(std::time::Duration::from_millis(10));
    };
    // Also runs on overflow, failure and timeout. Joining follows kill + wait.
    let _ = child.kill();
    let _ = child.wait();
    let _ = reader.join();
    result
}
fn parse_devices(bytes: Vec<u8>) -> Result<Vec<Device>, String> {
    let devices: Vec<Device> = serde_json::from_slice(&bytes).map_err(|_| "音频设备列表无效")?;
    if devices.len() > 128 || devices.iter().any(|d| d.id.is_empty() || d.id.len() > 1024 || d.name.len() > 1024) {
        return Err("音频设备列表无效".into());
    }
    Ok(devices)
}
/// Read or explicitly change the selected physical headphone level; never switch or unmute an endpoint.
pub fn headphone_volume(endpoint:&str,value:Option<u8>)->Result<u8,String>{
    if endpoint.is_empty() || endpoint.len()>1024 || value.is_some_and(|v|v>100){return Err("耳机音量参数无效".into())}
    let mut cmd=command();
    cmd.args(["--share-headphone-volume",endpoint]);
    if let Some(level)=value{cmd.arg(level.to_string());}
    let mut child=cmd.stdin(Stdio::null()).stdout(Stdio::piped()).stderr(Stdio::null())
        .spawn().map_err(|_|"耳机音量组件无法启动")?;
    let line=lease_line(&mut child);
    if !finish_child(&mut child){return Err("所选耳机不可用".into())}
    let bytes=line?;
    std::str::from_utf8(&bytes).ok().and_then(|v|v.parse::<u8>().ok())
        .filter(|v|*v<=100).ok_or_else(||"无法读取耳机音量".into())
}
pub struct Bridge {
    child: Child,
    pub capture: mpsc::Receiver<Vec<u8>>,
    playback: Option<mpsc::SyncSender<Vec<u8>>>,
    running: Arc<AtomicBool>,
    worker: Option<JoinHandle<()>>,
    mutes: Vec<MuteLease>,
}
// Only the Windows capture adapter owns a system mute lease. The native child
// also restores after parent death; it has no dependency on Hub, HTTP or UI.
struct MuteLease {
    child: Child,
    endpoint: String,
    original: Option<bool>,
    armed: bool,
}
fn finish_child(child: &mut Child) -> bool {
    child.stdin.take();
    let deadline = std::time::Instant::now() + std::time::Duration::from_secs(3);
    loop {
        match child.try_wait() {
            Ok(Some(status)) => return status.success(),
            Err(_) => break,
            _ if std::time::Instant::now() >= deadline => break,
            _ => std::thread::sleep(std::time::Duration::from_millis(10)),
        }
    }
    let _ = child.kill();
    let _ = child.wait();
    false
}
fn lease_line(child: &mut Child) -> Result<Vec<u8>, String> {
    let mut stdout = child.stdout.take().ok_or("声音静音组件输出缺失")?;
    let (tx, rx) = mpsc::sync_channel(1);
    let reader = std::thread::spawn(move || {
        let mut line = Vec::new();
        let mut byte = [0];
        while line.len() < 16 && stdout.read_exact(&mut byte).is_ok() {
            if byte[0] == b'\n' { break; }
            line.push(byte[0]);
        }
        let _ = tx.send((line, stdout));
    });
    let result = match rx.recv_timeout(std::time::Duration::from_secs(3)) {
        Ok((mut line, stdout)) => {
            if line.last() == Some(&b'\r') { line.pop(); }
            child.stdout = Some(stdout); Ok(line)
        }
        Err(_) => { finish_child(child); Err("声音静音组件启动超时".into()) }
    };
    let _ = reader.join();
    result
}
impl MuteLease {
    fn start(endpoint: &str) -> Result<Self, String> {
        let mut cmd = command();
        cmd.args(["--share-mute-lease", endpoint]);
        Self::start_command(cmd, endpoint)
    }
    fn start_command(mut cmd: Command, endpoint: &str) -> Result<Self, String> {
        let child = cmd.stdin(Stdio::piped()).stdout(Stdio::piped()).stderr(Stdio::null())
            .spawn().map_err(|_| "无法启动共享静音组件")?;
        let mut lease = Self { child, endpoint: endpoint.into(), original: None, armed: false };
        lease.original = Some(match lease_line(&mut lease.child)?.as_slice() {
            b"STATE 0" => false,
            b"STATE 1" => true,
            _ => return Err("无法读取电脑原静音状态".into()),
        });
        lease.armed = true;
        lease.child.stdin.as_mut().ok_or("声音静音组件输入缺失")?.write_all(b"MUTE\n")
            .map_err(|_| "无法静音所选电脑播放设备")?;
        if lease_line(&mut lease.child)? != b"READY" {
            return Err("无法静音所选电脑播放设备".into());
        }
        if !lease.healthy() { return Err("电脑静音状态已失效".into()); }
        Ok(lease)
    }
    fn healthy(&mut self) -> bool { matches!(self.child.try_wait(), Ok(None)) }
}
impl Drop for MuteLease {
    fn drop(&mut self) {
        if finish_child(&mut self.child) || !self.armed { return; }
        // Recovery after a killed or failed guardian. It acquires the same
        // endpoint mutex and cannot overwrite a newer owner's active lease.
        if let Some(original) = self.original {
            let mut cmd = command();
            cmd.args(["--share-mute-restore", &self.endpoint, if original { "1" } else { "0" }]);
            if let Ok(mut child) = cmd.stdin(Stdio::null()).stdout(Stdio::null()).stderr(Stdio::null()).spawn() {
                if !finish_child(&mut child) { eprintln!("Shared audio mute restoration failed"); }
            } else { eprintln!("Shared audio mute restoration unavailable"); }
        }
    }
}
fn muted_endpoints(devices:&[Device],selected:&str,capture:bool)->Result<Vec<String>,String>{
    let endpoint=devices.iter().find(|d|d.id==selected).ok_or("请选择仍在线的耳机或声音采集端")?;
    if !capture && !endpoint.headphones {return Err("电脑播放端必须是已连接的耳机".into())}
    let mut protected:Vec<_>=devices.iter().filter(|d|!d.headphones || (capture && d.id==selected))
        .map(|d|d.id.clone()).collect();
    protected.sort();
    protected.dedup();
    Ok(protected)
}
impl Bridge {
    pub fn start(device: &str, capture: bool) -> Result<Self, String> {
        let endpoints=devices()?;
        let protected=muted_endpoints(&endpoints,device,capture)?;
        // Acquire every non-headphone output before starting WASAPI. Failed partial acquisition
        // drops only our own leases and restores their original mute states.
        let mut mutes=Vec::new();
        for endpoint in protected {mutes.push(MuteLease::start(&endpoint)?);}
        let mut child = command()
            .arg(if capture {
                "--share-muted-capture"
            } else {
                "--share-headphones"
            })
            .arg(device)
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .stderr(Stdio::null())
            .spawn()
            .map_err(|_| "声音组件无法启动")?;
        let mut stdout = child.stdout.take().ok_or("声音组件输出缺失")?;
        // Read readiness off-thread and bound startup. Kill before joining on any failure.
        let (ready_tx, ready_rx) = mpsc::sync_channel(1);
        let ready = std::thread::spawn(move || {
            let mut line = Vec::new();
            let mut byte = [0];
            while line.len() < 16 && stdout.read_exact(&mut byte).is_ok() {
                if byte[0] == b'\n' {
                    break;
                }
                line.push(byte[0]);
            }
            let _ = ready_tx.send(line == b"READY" || line == b"READY\r");
            stdout
        });
        if !ready_rx
            .recv_timeout(std::time::Duration::from_secs(3))
            .unwrap_or(false)
        {
            let _ = child.kill();
            let _ = child.wait();
            let _ = ready.join();
            return Err("声音设备启动失败，请重新选择设备".into());
        }
        let mut stdout = ready.join().map_err(|_| "声音组件初始化失败")?;
        let running = Arc::new(AtomicBool::new(true));
        let flag = running.clone();
        let (tx, rx) = mpsc::sync_channel(4);
        let (playback, worker) = if capture {
            (
                None,
                std::thread::spawn(move || {
                    while flag.load(Ordering::Acquire) {
                        let mut size = [0; 4];
                        if stdout.read_exact(&mut size).is_err() {
                            break;
                        }
                        let n = u32::from_be_bytes(size) as usize;
                        if !(4..=7680).contains(&n) || n % 4 != 0 {
                            break;
                        }
                        let mut bytes = vec![0; n];
                        if stdout.read_exact(&mut bytes).is_err() {
                            break;
                        }
                        let _ = tx.try_send(bytes);
                    }
                    flag.store(false, Ordering::Release);
                }),
            )
        } else {
            let mut stdin = child.stdin.take().ok_or("声音组件输入缺失")?;
            let (send, receive) = mpsc::sync_channel::<Vec<u8>>(4);
            (
                Some(send),
                std::thread::spawn(move || {
                    while flag.load(Ordering::Acquire) {
                        match receive.recv_timeout(std::time::Duration::from_millis(100)) {
                            Ok(b) => {
                                if stdin
                                    .write_all(&(b.len() as u32).to_be_bytes())
                                    .and_then(|_| stdin.write_all(&b))
                                    .is_err()
                                {
                                    break;
                                }
                            }
                            Err(mpsc::RecvTimeoutError::Timeout) => continue,
                            Err(_) => break,
                        }
                    }
                    flag.store(false, Ordering::Release);
                }),
            )
        };
        Ok(Self {
            child,
            capture: rx,
            playback,
            running,
            worker: Some(worker),
            mutes,
        })
    }
    pub fn play(&self, bytes: &[u8], volume: u8) -> Result<(), String> {
        let mut data = bytes.to_vec();
        for sample in data.chunks_exact_mut(2) {
            let n = i16::from_le_bytes([sample[0], sample[1]]) as i32;
            sample.copy_from_slice(&((n * volume as i32 / 100) as i16).to_le_bytes());
        }
        match self.playback.as_ref().ok_or("声音方向无效")?.try_send(data) {
            Ok(()) | Err(mpsc::TrySendError::Full(_)) => Ok(()),
            Err(_) => Err("声音播放已结束".into()),
        }
    }
    pub fn healthy(&mut self) -> bool {
        self.running.load(Ordering::Acquire) && matches!(self.child.try_wait(), Ok(None))
            && self.mutes.iter_mut().all(MuteLease::healthy)
    }
}
impl Drop for Bridge {
    fn drop(&mut self) {
        self.running.store(false, Ordering::Release);
        self.playback.take();
        let _ = self.child.kill();
        let _ = self.child.wait();
        if let Some(thread) = self.worker.take() {
            let _ = thread.join();
        }
        self.mutes.clear();
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    #[cfg(windows)]
    fn non_headphone_outputs_are_guarded_in_both_directions(){
        let endpoint=|id:&str,h|Device{id:id.into(),name:id.into(),headphones:h,default:false};
        let routes=vec![endpoint("speaker",false),endpoint("dock",false),endpoint("buds",true)];
        assert!(muted_endpoints(&routes,"speaker",false).is_err());
        assert_eq!(muted_endpoints(&routes,"buds",false).unwrap(),["dock","speaker"]);
        assert_eq!(muted_endpoints(&routes,"speaker",true).unwrap(),["dock","speaker"]);
        assert_eq!(muted_endpoints(&routes,"buds",true).unwrap(),["buds","dock","speaker"]);
        assert!(muted_endpoints(&routes,"departed",true).is_err());
    }
    #[test]
    #[cfg(windows)]
    fn mute_lease_pipe_lifetime_and_invalid_start_are_bounded() {
        fn fixture(script: &str) -> Command {
            let mut cmd=Command::new("powershell.exe");
            cmd.args(["-NoProfile", "-NonInteractive", "-Command", script]);
            use std::os::windows::process::CommandExt;
            cmd.creation_flags(0x08000000);
            cmd
        }
        for original in [false, true] {
            let script=format!("[Console]::WriteLine('STATE {}'); if([Console]::ReadLine() -ne 'MUTE'){{exit 2}}; [Console]::WriteLine('READY'); [Console]::ReadLine() | Out-Null", if original {1} else {0});
            let mut lease=MuteLease::start_command(fixture(&script), "unit-fixture").unwrap();
            assert_eq!(lease.original,Some(original));
            assert!(lease.healthy());
            let pid=lease.child.id();
            drop(lease);
            // The exact child is reaped, rather than detached at API shutdown.
            let output=fixture(&format!("if(Get-Process -Id {pid} -ErrorAction SilentlyContinue){{exit 1}}")).status().unwrap();
            assert!(output.success());
        }
        let start=std::time::Instant::now();
        assert!(MuteLease::start_command(fixture("[Console]::WriteLine('INVALID'); [Console]::ReadLine() | Out-Null"), "unit-fixture").is_err());
        assert!(start.elapsed()<std::time::Duration::from_secs(4));
        let start=std::time::Instant::now();
        assert!(MuteLease::start_command(fixture("[Console]::ReadLine() | Out-Null"), "unit-fixture").is_err());
        assert!(start.elapsed()<std::time::Duration::from_secs(5));
    }
    #[test]
    #[ignore = "Child fixture only; invoked by enumeration bounds test"]
    fn enumeration_child_fixture() {
        if std::env::var("LINKOS_ENUM_FIXTURE").as_deref() == Ok("overflow") {
            std::io::stdout().write_all(&[b'x'; 70000]).unwrap();
        }
        std::thread::sleep(std::time::Duration::from_secs(60));
    }
    #[test]
    fn enumeration_timeout_overflow_and_invalid_output_are_bounded() {
        for mode in ["hang", "overflow"] {
            let mut cmd = Command::new(std::env::current_exe().unwrap());
            cmd.args(["--exact", "audio_bridge::tests::enumeration_child_fixture", "--ignored", "--nocapture"])
                .env("LINKOS_ENUM_FIXTURE", mode);
            #[cfg(windows)] {
                use std::os::windows::process::CommandExt;
                cmd.creation_flags(0x08000000);
            }
            let started = std::time::Instant::now();
            let error = device_output(cmd, std::time::Duration::from_secs(1)).err().unwrap();
            assert_eq!(error, if mode == "hang" { "声音设备读取超时" } else { "音频设备列表过大" });
            assert!(started.elapsed() < std::time::Duration::from_secs(3));
        }
        assert!(parse_devices(b"[]".to_vec()).unwrap().is_empty());
        assert!(parse_devices(br#"[{"id":"endpoint","name":"render"}]"#.to_vec()).is_ok());
        assert!(parse_devices(br#"[{"id":"","name":"render"}]"#.to_vec()).is_err());
        assert!(parse_devices(b"garbage".to_vec()).is_err());
    }
    #[test]
    #[ignore = "Explicit installed render endpoint and sibling native helper; no production settings"]
    fn native_stream_trait_play_capture_and_failure_release() {
        let endpoint = std::env::var("LINKOS_AUDIO_ENDPOINT").expect("explicit endpoint required");
        let mute_state = || {
            let output=command().args(["--share-mute-state", &endpoint]).output().unwrap();
            assert!(output.status.success());
            serde_json::from_slice::<serde_json::Value>(&output.stdout).unwrap()
        };
        let initial = mute_state();
        let actual=devices().unwrap().into_iter().find(|device|device.id==endpoint).unwrap();
        for capture in [false, true] {
            if !capture && !actual.headphones {
                assert!(Bridge::start(&endpoint,false).is_err());
                continue
            }
            let mut bridge = Bridge::start(&endpoint, capture).unwrap();
            assert!(crate::audio_share::Stream::healthy(&mut bridge));
            assert_eq!(mute_state()["muted"], if capture { serde_json::json!(true) } else { initial["muted"].clone() });
            if !capture {
                crate::audio_share::Stream::play(&mut bridge, &[0; 7680], 0).unwrap();
            } else {
                assert!(
                    bridge
                        .capture
                        .recv_timeout(std::time::Duration::from_secs(2))
                        .unwrap()
                        .len()
                        <= 7680
                );
            }
            bridge.child.kill().unwrap();
            bridge.child.wait().unwrap();
            assert!(!crate::audio_share::Stream::healthy(&mut bridge));
            let started = std::time::Instant::now();
            drop(bridge);
            assert!(started.elapsed() < std::time::Duration::from_secs(2));
            assert_eq!(mute_state(),initial);
        }
        // A killed mute guardian cannot leave the user's original state behind.
        let mut bridge=Bridge::start(&endpoint,true).unwrap();
        let lease=bridge.mutes.iter_mut().find(|lease|lease.endpoint==endpoint).unwrap();
        lease.child.kill().unwrap();lease.child.wait().unwrap();
        assert!(!bridge.healthy());
        drop(bridge);
        assert_eq!(mute_state(),initial);
    }
}
