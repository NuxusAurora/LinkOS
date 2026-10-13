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
    let out = command()
        .arg("--share-devices")
        .output()
        .map_err(|_| "请构建共享音频组件")?;
    if !out.status.success() {
        return Err("无法读取音频设备".into());
    }
    serde_json::from_slice(&out.stdout).map_err(|_| "音频设备列表无效".into())
}
pub struct Bridge {
    child: Child,
    pub capture: mpsc::Receiver<Vec<u8>>,
    playback: Option<mpsc::SyncSender<Vec<u8>>>,
    running: Arc<AtomicBool>,
    worker: Option<JoinHandle<()>>,
}
impl Bridge {
    pub fn start(device: &str, capture: bool) -> Result<Self, String> {
        if !devices()?.iter().any(|d| d.id == device) {
            return Err("请选择仍在线的耳机或声音采集端".into());
        }
        let mut child = command()
            .arg(if capture {
                "--share-capture"
            } else {
                "--share-play"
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
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    #[ignore = "Explicit installed render endpoint and sibling native helper; no production settings"]
    fn native_stream_trait_play_capture_and_failure_release() {
        let endpoint = std::env::var("LINKOS_AUDIO_ENDPOINT").expect("explicit endpoint required");
        for capture in [false, true] {
            let mut bridge = Bridge::start(&endpoint, capture).unwrap();
            assert!(crate::audio_share::Stream::healthy(&mut bridge));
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
        }
    }
}
