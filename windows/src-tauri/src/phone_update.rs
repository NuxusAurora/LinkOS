//! USB upgrade policy and serialized worker. No UI, pairing or platform dependencies.
use serde::Serialize;
use std::{
    sync::{
        atomic::{AtomicBool, Ordering},
        mpsc, Arc, Mutex,
    },
    thread,
    time::Duration,
};

pub const VERSION_CODE: u64 = 31;
pub const VERSION_NAME: &str = env!("CARGO_PKG_VERSION");
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Phone {
    pub serial: String,
    pub user: u32,
    pub name: String,
    pub version_code: u64,
    pub version_name: String,
    pub first_install: String,
    pub data_inode: String,
}
#[derive(Clone, Debug, Serialize)]
pub struct Snapshot {
    pub phase: String,
    pub detail: String,
    pub phone: String,
    pub current: String,
    pub target: String,
    pub offer: u64,
}
impl Default for Snapshot {
    fn default() -> Self {
        Self {
            phase: "checking".into(),
            detail: "正在检查 USB 手机…".into(),
            phone: String::new(),
            current: String::new(),
            target: VERSION_NAME.into(),
            offer: 0,
        }
    }
}
pub trait Backend: Send {
    fn probe(&mut self) -> Result<Option<Phone>, String>;
    fn prepare(&mut self, phone: &Phone) -> Result<(), String>;
    fn install(&mut self, phone: &Phone) -> Result<Phone, String>;
    fn clean(&mut self, phone: &Phone);
}
pub struct Engine {
    pub snapshot: Snapshot,
    phone: Option<Phone>,
    prepared: bool,
    blocked: bool,
    next_offer: u64,
}
impl Default for Engine {
    fn default() -> Self {
        Self {
            snapshot: Snapshot::default(),
            phone: None,
            prepared: false,
            blocked: false,
            next_offer: 0,
        }
    }
}
impl Engine {
    fn publish(&mut self, phase: &str, detail: impl Into<String>) {
        self.snapshot.phase = phase.into();
        self.snapshot.detail = detail.into();
        self.snapshot.offer = 0;
    }
    fn ready(&mut self) {
        self.snapshot.phase = "ready".into();
        self.snapshot.detail = "新版已传送到手机，可覆盖安装。安装期间连接会短暂中断。".into();
        self.snapshot.offer = self.next_offer;
    }
    pub fn refresh(
        &mut self,
        backend: &mut dyn Backend,
        retry: bool,
        progress: &mut dyn FnMut(&Snapshot),
    ) {
        let found = match backend.probe() {
            Ok(v) => v,
            Err(e) => {
                self.invalidate(backend);
                self.publish("waiting", e);
                return;
            }
        };
        if found != self.phone {
            self.invalidate(backend);
            self.phone = found;
            self.next_offer = self.next_offer.wrapping_add(1).max(1);
        }
        let Some(phone) = self.phone.clone() else {
            self.snapshot.phone.clear();
            self.snapshot.current.clear();
            self.publish("waiting", "用 USB 连接手机，并在手机上允许此电脑调试。");
            return;
        };
        self.snapshot.phone = phone.name.clone();
        self.snapshot.current = phone.version_name.clone();
        if self.blocked && self.snapshot.phase == "failed" && !retry {
            return;
        }
        if phone.version_code >= VERSION_CODE {
            self.publish(
                "latest",
                if phone.version_code == VERSION_CODE {
                    "手机已是配套新版，无需再次安装。"
                } else {
                    "手机版本更高，保留当前版本。"
                },
            );
            return;
        }
        if retry {
            self.blocked = false;
        }
        if self.blocked {
            return;
        }
        if self.prepared {
            self.ready();
            return;
        }
        self.publish("preparing", "正在通过 USB 传送新版 APK…");
        progress(&self.snapshot);
        match backend.prepare(&phone) {
            Ok(()) => {
                self.prepared = true;
                self.ready();
            }
            Err(e) => {
                backend.clean(&phone);
                self.blocked = true;
                self.publish("failed", e);
            }
        }
    }
    fn invalidate(&mut self, backend: &mut dyn Backend) {
        if let Some(old) = self.phone.take() {
            backend.clean(&old);
        }
        self.prepared = false;
        self.blocked = false;
        self.snapshot.offer = 0;
        self.snapshot.phone.clear();
        self.snapshot.current.clear();
    }
    pub fn install(
        &mut self,
        backend: &mut dyn Backend,
        offer: u64,
        progress: &mut dyn FnMut(&Snapshot),
    ) {
        if offer == 0 || self.snapshot.phase != "ready" || self.snapshot.offer != offer {
            return;
        }
        let Some(phone) = self.phone.clone() else {
            return;
        };
        match backend.probe() {
            Ok(Some(current)) if current == phone => {}
            _ => {
                self.invalidate(backend);
                self.publish("waiting", "手机或版本已经变化，请重新检查。");
                return;
            }
        }
        self.publish("installing", "正在覆盖安装，保留原有绑定和数据…");
        progress(&self.snapshot);
        let result = backend.install(&phone);
        backend.clean(&phone);
        self.prepared = false;
        self.blocked = true;
        match result {
            Ok(after)
                if after.serial == phone.serial
                    && after.user == phone.user
                    && after.version_code == VERSION_CODE
                    && after.first_install == phone.first_install
                    && after.data_inode == phone.data_inode =>
            {
                self.phone = Some(after);
                self.snapshot.current = VERSION_NAME.into();
                self.publish(
                    "installed",
                    "安装完成，原有绑定和数据目录保持。请在手机打开 LinkOS。",
                );
            }
            Ok(after) => {
                if after.serial == phone.serial {
                    self.phone = Some(after);
                }
                self.publish(
                    "failed",
                    "安装后的版本或数据目录核对未通过，请检查手机；不会自动重试安装。",
                );
            }
            Err(e) => self.publish("failed", e),
        }
    }
    pub fn close(&mut self, backend: &mut dyn Backend) {
        self.invalidate(backend);
    }
}
enum Action {
    Refresh,
    Install(u64),
    Stop,
}
pub struct Updater {
    snapshot: Arc<Mutex<Snapshot>>,
    send: mpsc::SyncSender<Action>,
    stop: Arc<AtomicBool>,
    worker: Mutex<Option<thread::JoinHandle<()>>>,
}
impl Updater {
    pub fn start(
        mut make: impl FnMut(Arc<AtomicBool>) -> Result<Box<dyn Backend>, String> + Send + 'static,
    ) -> Self {
        let snapshot = Arc::new(Mutex::new(Snapshot::default()));
        let stop = Arc::new(AtomicBool::new(false));
        let (send, receive) = mpsc::sync_channel(8);
        let state = snapshot.clone();
        let cancelled = stop.clone();
        let worker = thread::spawn(move || {
            let mut backend = loop {
                if cancelled.load(Ordering::Acquire) {
                    return;
                }
                match make(cancelled.clone()) {
                    Ok(v) => break v,
                    Err(e) => {
                        if let Ok(mut s) = state.lock() {
                            s.phase = "unavailable".into();
                            s.detail = e;
                        }
                        loop {
                            if cancelled.load(Ordering::Acquire) {
                                return;
                            }
                            match receive.recv_timeout(Duration::from_secs(1)) {
                                Ok(Action::Refresh) => break,
                                Ok(Action::Stop) | Err(mpsc::RecvTimeoutError::Disconnected) => {
                                    return
                                }
                                _ => {}
                            }
                        }
                    }
                }
            };
            let mut engine = Engine::default();
            let mut publish = |s: &Snapshot| {
                if !cancelled.load(Ordering::Acquire) {
                    if let Ok(mut value) = state.lock() {
                        *value = s.clone();
                    }
                }
            };
            engine.refresh(backend.as_mut(), false, &mut publish);
            publish(&engine.snapshot);
            while !cancelled.load(Ordering::Acquire) {
                match receive.recv_timeout(Duration::from_secs(5)) {
                    Ok(Action::Install(offer)) => {
                        engine.install(backend.as_mut(), offer, &mut publish)
                    }
                    Ok(Action::Refresh) => engine.refresh(backend.as_mut(), true, &mut publish),
                    Ok(Action::Stop) | Err(mpsc::RecvTimeoutError::Disconnected) => break,
                    Err(mpsc::RecvTimeoutError::Timeout) => {
                        engine.refresh(backend.as_mut(), false, &mut publish)
                    }
                }
                publish(&engine.snapshot);
            }
            engine.close(backend.as_mut());
        });
        Self {
            snapshot,
            send,
            stop,
            worker: Mutex::new(Some(worker)),
        }
    }
    pub fn snapshot(&self) -> Snapshot {
        self.snapshot
            .lock()
            .map(|v| v.clone())
            .unwrap_or_else(|_| Snapshot {
                phase: "failed".into(),
                detail: "无法读取升级状态".into(),
                ..Default::default()
            })
    }
    pub fn refresh(&self) -> Result<(), String> {
        self.send
            .try_send(Action::Refresh)
            .map_err(|_| "升级服务忙或此版本未提供配套升级包".into())
    }
    pub fn install(&self, offer: u64) -> Result<(), String> {
        let s = self.snapshot();
        if offer == 0 || s.phase != "ready" || s.offer != offer {
            return Err("升级目标已经变化，请重新检查".into());
        }
        self.send
            .try_send(Action::Install(offer))
            .map_err(|_| "升级服务忙或已关闭".into())
    }
    pub fn shutdown(&self) {
        self.stop.store(true, Ordering::Release);
        let _ = self.send.try_send(Action::Stop);
        if let Ok(mut worker) = self.worker.lock() {
            if let Some(worker) = worker.take() {
                let _ = worker.join();
            }
        }
    }
}
impl Drop for Updater {
    fn drop(&mut self) {
        self.shutdown();
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    struct Fake {
        phone: Option<Phone>,
        prepared: u32,
        installs: u32,
        cleaned: u32,
        fail: bool,
        changed_data: bool,
    }
    fn old() -> Phone {
        Phone {
            serial: "phone-a".into(),
            user: 0,
            name: "Phone".into(),
            version_code: 1,
            version_name: "0.1.0".into(),
            first_install: "2026-09-28".into(),
            data_inode: "42".into(),
        }
    }
    fn fake() -> Fake {
        Fake {
            phone: Some(old()),
            prepared: 0,
            installs: 0,
            cleaned: 0,
            fail: false,
            changed_data: false,
        }
    }
    impl Backend for Fake {
        fn probe(&mut self) -> Result<Option<Phone>, String> {
            Ok(self.phone.clone())
        }
        fn prepare(&mut self, _: &Phone) -> Result<(), String> {
            self.prepared += 1;
            if self.fail {
                Err("传送失败".into())
            } else {
                Ok(())
            }
        }
        fn install(&mut self, p: &Phone) -> Result<Phone, String> {
            self.installs += 1;
            let mut after = p.clone();
            after.version_code = VERSION_CODE;
            after.version_name = VERSION_NAME.into();
            if self.changed_data {
                after.data_inode = "43".into();
            }
            self.phone = Some(after.clone());
            Ok(after)
        }
        fn clean(&mut self, _: &Phone) {
            self.cleaned += 1;
        }
    }
    #[test]
    fn prepare_once_and_install_only_on_explicit_current_offer() {
        let mut b = fake();
        let mut e = Engine::default();
        e.refresh(&mut b, false, &mut |_| {});
        let offer = e.snapshot.offer;
        e.refresh(&mut b, false, &mut |_| {});
        assert_eq!(b.prepared, 1);
        assert_eq!(b.installs, 0);
        e.install(&mut b, offer, &mut |_| {});
        assert_eq!(e.snapshot.phase, "installed");
        assert_eq!(b.installs, 1);
        e.install(&mut b, offer, &mut |_| {});
        assert_eq!(b.installs, 1);
        assert!(b.cleaned > 0);
    }
    #[test]
    fn switch_phone_invalidates_old_offer() {
        let mut b = fake();
        let mut e = Engine::default();
        e.refresh(&mut b, false, &mut |_| {});
        let offer = e.snapshot.offer;
        b.phone.as_mut().unwrap().serial = "phone-b".into();
        e.install(&mut b, offer, &mut |_| {});
        assert_eq!(b.installs, 0);
        assert_eq!(e.snapshot.offer, 0);
        e.refresh(&mut b, false, &mut |_| {});
        assert_ne!(e.snapshot.offer, offer);
    }
    #[test]
    fn switch_android_user_invalidates_old_offer() {
        let mut b = fake();
        let mut e = Engine::default();
        e.refresh(&mut b, false, &mut |_| {});
        let offer = e.snapshot.offer;
        b.phone.as_mut().unwrap().user = 10;
        e.install(&mut b, offer, &mut |_| {});
        assert_eq!(b.installs, 0);
        assert_eq!(e.snapshot.offer, 0);
    }
    #[test]
    fn newer_and_same_versions_never_prepare_or_install() {
        for code in [VERSION_CODE, VERSION_CODE+1] {
            let mut b = fake();
            b.phone.as_mut().unwrap().version_code = code;
            let mut e = Engine::default();
            e.refresh(&mut b, false, &mut |_| {});
            assert_eq!(e.snapshot.phase, "latest");
            assert_eq!(b.prepared, 0);
            e.install(&mut b, 1, &mut |_| {});
            assert_eq!(b.installs, 0);
        }
    }
    #[test]
    fn stage_failure_is_not_retried_until_requested() {
        let mut b = fake();
        b.fail = true;
        let mut e = Engine::default();
        e.refresh(&mut b, false, &mut |_| {});
        e.refresh(&mut b, false, &mut |_| {});
        assert_eq!(b.prepared, 1);
        assert_eq!(e.snapshot.phase, "failed");
        b.fail = false;
        e.refresh(&mut b, true, &mut |_| {});
        assert_eq!(e.snapshot.phase, "ready");
        assert_eq!(b.prepared, 2);
    }
    #[test]
    fn data_directory_mismatch_is_not_reported_as_success() {
        let mut b = fake();
        b.changed_data = true;
        let mut e = Engine::default();
        e.refresh(&mut b, false, &mut |_| {});
        e.install(&mut b, e.snapshot.offer, &mut |_| {});
        assert_eq!(e.snapshot.phase, "failed");
        e.refresh(&mut b, false, &mut |_| {});
        assert_eq!(e.snapshot.phase, "failed");
        assert_eq!(b.installs, 1);
    }
    #[test]
    fn disconnect_cleans_and_invalidates() {
        let mut b = fake();
        let mut e = Engine::default();
        e.refresh(&mut b, false, &mut |_| {});
        b.phone = None;
        e.refresh(&mut b, false, &mut |_| {});
        assert_eq!(e.snapshot.phase, "waiting");
        assert_eq!(e.snapshot.offer, 0);
        assert_eq!(b.cleaned, 1);
    }
    #[test]
    fn resource_failure_can_be_retried_explicitly_and_worker_shuts_down() {
        let mut attempts = 0;
        let updater = Updater::start(move |_| {
            attempts += 1;
            if attempts == 1 {
                Err("cache unavailable".into())
            } else {
                Ok(Box::new(fake()))
            }
        });
        let wait_phase = |phase: &str| {
            let deadline = std::time::Instant::now() + Duration::from_secs(3);
            while updater.snapshot().phase != phase && std::time::Instant::now() < deadline {
                thread::sleep(Duration::from_millis(10));
            }
            assert_eq!(updater.snapshot().phase, phase);
        };
        wait_phase("unavailable");
        updater.refresh().unwrap();
        wait_phase("ready");
        updater.shutdown();
        assert!(updater.refresh().is_err());
    }
}
