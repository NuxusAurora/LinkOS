//! A byte-transport boundary: both Windows backends feed the same authenticated session.
use std::sync::Arc;
use tokio::{io::DuplexStream, sync::mpsc};
use windows::Networking::Sockets::StreamSocket;
#[path = "rfcomm_winrt.rs"] mod winrt;
#[path = "rfcomm_native.rs"] mod native;

pub enum Connection { Winrt(StreamSocket), Native(Arc<native::Socket>) }
impl Connection {
    pub fn close(self) { match self { Self::Winrt(socket) => { let _ = socket.Close(); }, Self::Native(socket) => drop(socket) } }
}
// Variants are ownership guards: keeping them alive, and dropping them, is their use.
#[allow(dead_code)]
pub enum Listener { Winrt(winrt::Listener), Native(native::Listener) }
fn fallback<T>(primary: Result<T, String>, compatible: impl FnOnce() -> Result<T, String>) -> Result<T, String> {
    primary.or_else(|original| compatible().map_err(|native| format!("蓝牙启动失败：{original}；USB 兼容通道：{native}")))
}
impl Listener {
    pub async fn start() -> Result<(Self, mpsc::Receiver<Connection>, String), String> {
        let primary = tokio::time::timeout(std::time::Duration::from_secs(10), winrt::Listener::start()).await
            .map_err(|_| "Windows 蓝牙接口启动超时".to_string()).and_then(|value| value)
            .map(|(listener, receiver, endpoint)| (Self::Winrt(listener), receiver, endpoint));
        fallback(primary, || native::Listener::start().map(|(listener, receiver, endpoint)| (Self::Native(listener), receiver, endpoint)))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn successful_primary_does_not_start_a_second_listener() {
        assert_eq!(fallback(Ok(7), || panic!("must not open another backend")).unwrap(), 7);
    }
    #[test]
    fn failed_primary_uses_compatible_backend_and_preserves_both_errors() {
        assert_eq!(fallback(Err("WinRT 0x80004005".into()), || Ok(9)).unwrap(), 9);
        let error = fallback::<()>(Err("WinRT 0x80004005".into()), || Err("Winsock 10047".into())).unwrap_err();
        assert!(error.contains("0x80004005") && error.contains("10047"));
    }
}
#[allow(dead_code)]
pub enum Bridge { Winrt(winrt::Bridge), Native(native::Bridge) }
pub fn bridge(connection: Connection) -> Result<(DuplexStream, Bridge), String> {
    match connection {
        Connection::Winrt(socket) => winrt::bridge(socket).map(|(stream, guard)| (stream, Bridge::Winrt(guard))),
        Connection::Native(socket) => native::bridge(socket).map(|(stream, guard)| (stream, Bridge::Native(guard))),
    }
}
