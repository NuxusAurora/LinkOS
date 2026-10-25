//! Opt-in ADB control. No LinkOS trust/session/UI dependencies or arbitrary shell interface.
use crate::adb_control_tools as tools;
use serde::{Deserialize, Serialize};
use std::{
    path::{Path, PathBuf},
    process::Child,
    sync::{
        atomic::{AtomicBool, Ordering},
        Arc, Mutex,
    },
    time::Duration,
};
#[derive(Clone, Debug, Serialize)]
pub struct Device {
    pub serial: String,
    pub name: String,
    pub state: String,
}
#[derive(Clone, Serialize)]
pub struct Snapshot {
    pub enabled: bool,
    pub phase: String,
    pub detail: String,
    pub devices: Vec<Device>,
    pub active: String,
    pub version: &'static str,
}
#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct Saved {
    version: u8,
    enabled: bool,
}
struct State {
    view: Snapshot,
    folder: Option<PathBuf>,
    child: Option<Child>,
}
pub struct Hub {
    root: PathBuf,
    state: Mutex<State>,
    operation: Mutex<()>,
    cancel: Mutex<Arc<AtomicBool>>,
    jobs: Mutex<Vec<std::thread::JoinHandle<()>>>,
    testing: bool,
    closed: AtomicBool,
}
pub fn endpoint(text: &str) -> bool {
    let Ok(addr) = text.parse::<std::net::SocketAddrV4>() else {
        return false;
    };
    addr.port() != 0 && addr.ip().is_private() && !addr.ip().is_broadcast()
}
fn serial_valid(text: &str) -> bool {
    !text.is_empty()
        && text.len() <= 192
        && !text.starts_with('-')
        && text
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b"._:-".contains(&b))
}
pub fn devices(text: &str, testing: bool) -> Vec<Device> {
    text.lines()
        .filter_map(|line| {
            let mut parts = line.split_whitespace();
            let serial = parts.next()?;
            let state = parts.next()?;
            if !serial_valid(serial)
                || !["device", "offline", "unauthorized"].contains(&state)
                || (if testing {
                    !["emulator-5580", "emulator-5582"].contains(&serial)
                } else {
                    serial.starts_with("emulator-")
                })
            {
                return None;
            }
            let name = parts
                .find_map(|p| p.strip_prefix("model:"))
                .unwrap_or(serial)
                .replace('_', " ");
            Some(Device {
                serial: serial.into(),
                name,
                state: state.into(),
            })
        })
        .take(32)
        .collect()
}
// Fail closed if an OEM does not expose a recognizable keyguard state.
pub fn unlocked(policy: &str) -> bool {
    let states: Vec<_> = policy
        .lines()
        .map(str::trim)
        .filter_map(|l| l.strip_prefix("showing="))
        .collect();
    !states.is_empty()
        && states
            .iter()
            .all(|s| s.split_whitespace().next() == Some("false"))
        && !policy.contains("mShowingLockscreen=true")
        && policy
            .lines()
            .map(str::trim)
            .any(|line| line == "screenState=SCREEN_STATE_ON")
        && policy
            .lines()
            .map(str::trim)
            .any(|line| line == "interactiveState=INTERACTIVE_STATE_AWAKE")
}
impl Hub {
    pub fn open(root: &Path, testing: bool) -> Arc<Self> {
        let path = root.join("adb-control.json");
        let saved = (|| {
            crate::runtime_config::reject_links(&path)?;
            use std::io::Read;
            let file = match std::fs::File::open(&path) {
                Ok(f) => f,
                Err(e) if e.kind() == std::io::ErrorKind::NotFound => return Ok(false),
                Err(_) => return Err("ADB 设置不可读".to_string()),
            };
            let mut bytes = Vec::new();
            file.take(4097)
                .read_to_end(&mut bytes)
                .map_err(|_| "ADB 设置不可读")?;
            if bytes.len() > 4096 {
                return Err("ADB 设置过大".into());
            }
            let s: Saved = serde_json::from_slice(&bytes).map_err(|_| "ADB 设置损坏")?;
            if s.version != 1 {
                return Err("ADB 设置版本无效".into());
            }
            Ok(s.enabled)
        })();
        let enabled = saved.as_ref().copied().unwrap_or(false);
        let detail = saved.err().unwrap_or_else(|| {
            if enabled {
                "点击准备组件后可使用".into()
            } else {
                String::new()
            }
        });
        Arc::new(Self {
            root: root.to_owned(),
            state: Mutex::new(State {
                view: Snapshot {
                    enabled,
                    phase: "idle".into(),
                    detail,
                    devices: vec![],
                    active: String::new(),
                    version: tools::VERSION,
                },
                folder: None,
                child: None,
            }),
            operation: Mutex::new(()),
            cancel: Mutex::new(Arc::new(AtomicBool::new(false))),
            jobs: Mutex::new(vec![]),
            testing,
            closed: AtomicBool::new(false),
        })
    }
    pub fn snapshot(&self) -> Snapshot {
        let mut s = self.state.lock().unwrap();
        if let Some(child) = s.child.as_mut() {
            if let Ok(Some(status)) = child.try_wait() {
                s.child = None;
                s.view.active.clear();
                s.view.phase = "ready".into();
                s.view.detail = if status.success() {
                    "控制已结束"
                } else {
                    "投屏已结束，请检查手机授权后重试"
                }
                .into();
            }
        }
        s.view.clone()
    }
    fn stop_locked(s: &mut State) {
        if let Some(mut child) = s.child.take() {
            tools::stop(&mut child);
        }
        s.view.active.clear();
    }
    pub fn stop(&self) -> Snapshot {
        let mut s = self.state.lock().unwrap();
        let mut token = self.cancel.lock().unwrap();
        token.store(true, Ordering::Release);
        *token = Arc::new(AtomicBool::new(false));
        Self::stop_locked(&mut s);
        s.view.phase = if s.folder.is_some() { "ready" } else { "idle" }.into();
        s.view.detail = "控制已停止".into();
        s.view.clone()
    }
    pub fn configure(&self, enabled: bool) -> Result<Snapshot, String> {
        if self.closed.load(Ordering::Acquire) {
            return Err("应用正在退出".into());
        }
        let mut s = self.state.lock().map_err(|_| "ADB 设置不可用")?;
        let path = self.root.join("adb-control.json");
        crate::runtime_config::reject_links(&path)?;
        crate::runtime_config::reject_links(&path.with_extension("pending"))?;
        crate::trust::atomic_write(
            &path,
            &serde_json::to_vec(&Saved {
                version: 1,
                enabled,
            })
            .map_err(|_| "ADB 设置编码失败")?,
        )?;
        if enabled && !s.view.enabled {
            *self.cancel.lock().unwrap() = Arc::new(AtomicBool::new(false));
        }
        s.view.enabled = enabled;
        s.view.detail.clear();
        if !enabled {
            self.cancel.lock().unwrap().store(true, Ordering::Release);
            Self::stop_locked(&mut s);
            s.view.devices.clear();
            s.folder = None;
            s.view.phase = "idle".into();
        }
        Ok(s.view.clone())
    }
    fn token(&self) -> Result<Arc<AtomicBool>, String> {
        let s = self.state.lock().unwrap();
        if self.closed.load(Ordering::Acquire) || !s.view.enabled {
            return Err("请先开启 ADB 控制".into());
        }
        Ok(self.cancel.lock().unwrap().clone())
    }
    pub fn prepare(self: &Arc<Self>) -> Result<Snapshot, String> {
        let guard = self
            .operation
            .try_lock()
            .map_err(|_| "ADB 正在操作，请稍后重试")?;
        let cancel = self.token()?;
        {
            let mut s = self.state.lock().unwrap();
            if s.child.is_some() {
                return Err("请先停止当前控制".into());
            }
            if s.view.phase == "preparing" {
                return Err("组件正在准备".into());
            }
            s.folder = None;
            s.view.phase = "preparing".into();
            s.view.detail = "正在准备控制组件".into();
        }
        let hub = self.clone();
        drop(guard);
        let job = std::thread::spawn(move || {
            let _guard = hub.operation.lock().unwrap();
            let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
                tools::prepare(&hub.root, cancel.clone())
            }))
            .unwrap_or_else(|_| Err("组件准备失败，请重试".into()));
            let mut s = hub.state.lock().unwrap();
            if cancel.load(Ordering::Acquire) || !s.view.enabled {
                return;
            }
            match result {
                Ok(folder) => {
                    s.folder = Some(folder);
                    s.view.phase = "ready".into();
                    s.view.detail = "组件已就绪，请刷新设备".into();
                }
                Err(e) => {
                    s.folder = None;
                    s.view.phase = "failed".into();
                    s.view.detail = e;
                }
            }
        });
        let mut jobs = self.jobs.lock().unwrap();
        jobs.retain(|job| !job.is_finished());
        jobs.push(job);
        drop(jobs);
        Ok(self.snapshot())
    }
    pub fn act(
        self: &Arc<Self>,
        action: &str,
        value: &str,
        code: &str,
    ) -> Result<Snapshot, String> {
        let _guard = self
            .operation
            .try_lock()
            .map_err(|_| "ADB 正在操作，请稍后重试")?;
        let cancel = self.token()?;
        let folder = self
            .state
            .lock()
            .unwrap()
            .folder
            .clone()
            .ok_or("请先准备控制组件")?;
        let result: Result<(), String> = (|| {
            match action {
                "refresh" => {
                    let text = tools::adb(&folder, &["devices", "-l"], None, &cancel)?;
                    let mut s = self.state.lock().unwrap();
                    if cancel.load(Ordering::Acquire) || !s.view.enabled {
                        return Err("ADB 操作已取消".into());
                    }
                    s.view.devices = devices(&text, self.testing);
                    s.view.detail = if s.view.devices.is_empty() {
                        "未发现设备，请连接 USB 或无线调试"
                    } else {
                        "请选择已授权设备"
                    }
                    .into();
                }
                "pair" | "connect" => {
                    if self.testing {
                        return Err("测试实例不连接或配对物理设备".into());
                    }
                    if !endpoint(value) {
                        return Err("请输入局域网 IPv4 地址和端口".into());
                    }
                    let text = if action == "pair" {
                        if code.len() != 6 || !code.bytes().all(|c| c.is_ascii_digit()) {
                            return Err("配对码须为六位数字".into());
                        }
                        let input = zeroize::Zeroizing::new(format!("{code}\n"));
                        tools::adb(&folder, &["pair", value], Some(&input), &cancel)?
                    } else {
                        tools::adb(&folder, &["connect", value], None, &cancel)?
                    };
                    let ok = if action == "pair" {
                        text.contains("Successfully paired")
                    } else {
                        text.contains("connected to")
                    };
                    if !ok {
                        return Err("连接失败，请检查地址、配对码及手机无线调试".into());
                    }
                    if cancel.load(Ordering::Acquire) {
                        return Err("ADB 操作已取消".into());
                    }
                    self.state.lock().unwrap().view.detail = if action == "pair" {
                        "配对成功，请填写连接地址"
                    } else {
                        "已连接，请刷新设备"
                    }
                    .into();
                }
                "start" => {
                    if !serial_valid(value) || (!self.testing && value.starts_with("emulator-")) {
                        return Err("请选择实际手机".into());
                    }
                    let text = tools::adb(&folder, &["devices", "-l"], None, &cancel)?;
                    if !devices(&text, self.testing)
                        .iter()
                        .any(|d| d.serial == value && d.state == "device")
                    {
                        return Err("设备未授权或已断开，请在手机确认".into());
                    }
                    let policy = tools::adb(
                        &folder,
                        &["-s", value, "shell", "dumpsys", "window", "policy"],
                        None,
                        &cancel,
                    )?;
                    if !unlocked(&policy) {
                        return Err("请先解锁手机；当前系统须提供可识别的锁屏状态".into());
                    }
                    let mut s = self.state.lock().unwrap();
                    if cancel.load(Ordering::Acquire) || !s.view.enabled {
                        return Err("ADB 操作已取消".into());
                    }
                    if s.child.is_some() {
                        return Err("请先停止当前控制".into());
                    }
                    s.child = Some(tools::mirror(&folder, value)?);
                    let pid = s.child.as_ref().unwrap().id();
                    s.view.active = value.into();
                    s.view.phase = "running".into();
                    s.view.detail = "正在控制".into();
                    drop(s);
                    let hub = self.clone();
                    let target = value.to_string();
                    let cancel = cancel.clone();
                    let job = std::thread::spawn(move || loop {
                        std::thread::sleep(Duration::from_millis(400));
                        if cancel.load(Ordering::Acquire) || hub.closed.load(Ordering::Acquire) {
                            break;
                        }
                        let view = hub.snapshot();
                        if view.active != target
                            || hub
                                .state
                                .lock()
                                .unwrap()
                                .child
                                .as_ref()
                                .is_none_or(|c| c.id() != pid)
                        {
                            break;
                        }
                        tools::window_control(pid, false);
                        match tools::adb(
                            &folder,
                            &["-s", &target, "shell", "dumpsys", "window", "policy"],
                            None,
                            &cancel,
                        ) {
                            Ok(text) if unlocked(&text) => {}
                            _ => {
                                let mut s = hub.state.lock().unwrap();
                                if s.child.as_ref().is_some_and(|c| c.id() == pid) {
                                    Self::stop_locked(&mut s);
                                    s.view.phase = "ready".into();
                                    s.view.detail = "手机已锁屏或连接中断，控制已停止".into();
                                }
                                break;
                            }
                        }
                    });
                    self.jobs.lock().unwrap().push(job);
                }
                _ => return Err("ADB 操作无效".into()),
            }
            Ok(())
        })();
        if let Err(e) = result {
            if !cancel.load(Ordering::Acquire) {
                self.state.lock().unwrap().view.detail = e.clone();
            }
            return Err(e);
        }
        Ok(self.snapshot())
    }
    pub fn shutdown(&self) {
        self.closed.store(true, Ordering::Release);
        self.cancel.lock().unwrap().store(true, Ordering::Release);
        self.stop();
        let jobs = std::mem::take(&mut *self.jobs.lock().unwrap());
        for job in jobs {
            let _ = job.join();
        }
    }
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn endpoints_and_device_selection_are_bounded() {
        for bad in [
            "8.8.8.8:5555",
            "127.0.0.1:5555",
            "host:5555",
            "192.168.0.1:0",
            "192.168.0.1:5555;reboot",
            "[::1]:5555",
        ] {
            assert!(!endpoint(bad), "{bad}")
        }
        assert!(endpoint("192.168.1.7:37111"));
        assert!(endpoint("10.0.0.2:5555"));
        let list=devices("List of devices attached\nphone device model:Pixel_9\nother unauthorized\nemulator-5580 device\n--bad device\n",false);
        assert_eq!(list.len(), 2);
        assert_eq!(list[0].name, "Pixel 9");
        assert_eq!(list[1].state, "unauthorized");
    }
    #[test]
    fn lock_state_is_fail_closed() {
        assert!(unlocked(
            "KeyguardServiceDelegate\n showing=false\n inputRestricted=false\n screenState=SCREEN_STATE_ON\n interactiveState=INTERACTIVE_STATE_AWAKE"
        ));
        for text in [
            "",
            "showing=true",
            "showing=false\nmShowingLockscreen=true",
            "showing=false\nscreenState=SCREEN_STATE_OFF\ninteractiveState=INTERACTIVE_STATE_SLEEP",
            "unknown=false",
        ] {
            assert!(!unlocked(text))
        }
    }
    #[test]
    fn preferences_survive_restart_without_automatic_operations() {
        let root = std::env::temp_dir().join(format!("linkos-adb-setting-{}", std::process::id()));
        std::fs::create_dir_all(&root).unwrap();
        let h = Hub::open(&root, true);
        assert!(!h.snapshot().enabled);
        h.configure(true).unwrap();
        let next = Hub::open(&root, true);
        assert!(next.snapshot().enabled);
        assert!(next.snapshot().active.is_empty());
        assert_eq!(next.snapshot().phase, "idle");
        h.configure(false).unwrap();
        assert!(!Hub::open(&root, true).snapshot().enabled);
        std::fs::remove_file(root.join("adb-control.json")).unwrap();
        std::fs::remove_dir(root).unwrap();
    }
}
