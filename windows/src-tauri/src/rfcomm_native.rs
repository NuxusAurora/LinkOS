//! Desktop RFCOMM fallback for radios whose driver does not expose the WinRT path.
//! Owns only OS handles and byte transport; application authentication stays in session.
use std::{mem::size_of, sync::Arc, time::Duration};
use tokio::{io::{AsyncReadExt, AsyncWriteExt, DuplexStream}, sync::mpsc, task::JoinHandle};
use windows::{core::{GUID, PWSTR}, Win32::{Devices::Bluetooth::*, Foundation::{CloseHandle, HANDLE}, Networking::WinSock::*}};

const SERVICE: GUID = GUID::from_u128(0x4c696e6b4f5340018001000000000001);
const RETRY: Duration = Duration::from_millis(15);

struct Winsock;
impl Winsock {
    fn start() -> Result<Arc<Self>, String> {
        let mut data = WSADATA::default();
        let code = unsafe { WSAStartup(0x0202, &mut data) };
        if code != 0 { return Err(format!("无法启动原生蓝牙网络接口（Winsock {code}）")); }
        Ok(Arc::new(Self))
    }
}
impl Drop for Winsock { fn drop(&mut self) { unsafe { WSACleanup(); } } }

pub struct Socket { handle: SOCKET, _runtime: Arc<Winsock> }
impl Socket {
    fn nonblocking(&self) -> Result<(), String> {
        let mut enabled = 1;
        check(unsafe { ioctlsocket(self.handle, FIONBIO, &mut enabled) }, "无法设置蓝牙非阻塞通道")
    }
    fn shutdown(&self) { unsafe { shutdown(self.handle, SD_BOTH); } }
}
impl Drop for Socket { fn drop(&mut self) { self.shutdown(); unsafe { closesocket(self.handle); } } }

struct Radio(HANDLE);
impl Drop for Radio { fn drop(&mut self) { let _ = unsafe { CloseHandle(self.0) }; } }
struct RadioSearch(HBLUETOOTH_RADIO_FIND);
impl Drop for RadioSearch { fn drop(&mut self) { let _ = unsafe { BluetoothFindRadioClose(self.0) }; } }

fn radio_address() -> Result<u64, String> {
    let params = BLUETOOTH_FIND_RADIO_PARAMS { dwSize: size_of::<BLUETOOTH_FIND_RADIO_PARAMS>() as u32 };
    let mut handle = HANDLE::default();
    let search = RadioSearch(unsafe { BluetoothFindFirstRadio(&params, &mut handle) }
        .map_err(|e| format!("Windows 未提供可用的经典蓝牙适配器，请检查 USB 蓝牙及驱动（0x{:08X}）", e.code().0 as u32))?);
    let mut addresses = Vec::new();
    loop {
        let radio = Radio(handle);
        let mut info = BLUETOOTH_RADIO_INFO { dwSize: size_of::<BLUETOOTH_RADIO_INFO>() as u32, ..Default::default() };
        let code = unsafe { BluetoothGetRadioInfo(radio.0, &mut info) };
        if code != 0 { return Err(format!("无法读取原生蓝牙适配器信息（Win32 {code}）")); }
        addresses.push(unsafe { info.address.Anonymous.ullLong });
        match unsafe { BluetoothFindNextRadio(search.0, &mut handle) } {
            Ok(()) => {},
            Err(e) if e.code().0 as u32 == 0x80070103 => break, // ERROR_NO_MORE_ITEMS
            Err(e) => return Err(format!("枚举蓝牙适配器失败（0x{:08X}）", e.code().0 as u32)),
        }
    }
    unique_address(&addresses)
}

fn unique_address(addresses: &[u64]) -> Result<u64, String> {
    // Native bind is radio-agnostic. Never advertise a guessed MAC with multiple radios.
    if addresses.len() > 1 { return Err("检测到多个蓝牙适配器；兼容通道需要在 Windows 中仅保留一个启用的适配器".into()); }
    match addresses.first().copied() {
        Some(value) if value != 0 && value <= 0xffff_ffff_ffff && (value >> 40) & 1 == 0 => Ok(value),
        _ => Err("没有地址有效的经典蓝牙适配器；仅 BLE 接收器不可用于 LinkOS 数据连接".into()),
    }
}
fn error(stage: &str) -> String { format!("{stage}（Winsock {}）", unsafe { WSAGetLastError() }.0) }
fn check(result: i32, stage: &str) -> Result<(), String> { if result == SOCKET_ERROR { Err(error(stage)) } else { Ok(()) } }
fn would_block() -> bool { unsafe { WSAGetLastError() == WSAEWOULDBLOCK } }

struct Advertisement { address: SOCKADDR_BTH, registered: bool, _runtime: Arc<Winsock> }
impl Advertisement {
    fn update(&self, operation: WSAESETSERVICEOP) -> Result<(), String> {
        let mut address = self.address;
        let mut service = SERVICE;
        let mut name: Vec<u16> = "LinkOS\0".encode_utf16().collect();
        let mut location = CSADDR_INFO {
            LocalAddr: SOCKET_ADDRESS { lpSockaddr: (&mut address as *mut SOCKADDR_BTH).cast(), iSockaddrLength: size_of::<SOCKADDR_BTH>() as i32 },
            iSocketType: SOCK_STREAM.0, iProtocol: BTHPROTO_RFCOMM as i32, ..Default::default()
        };
        let query = WSAQUERYSETW {
            dwSize: size_of::<WSAQUERYSETW>() as u32, lpszServiceInstanceName: PWSTR(name.as_mut_ptr()),
            lpServiceClassId: &mut service, dwNameSpace: NS_BTH, dwNumberOfCsAddrs: 1,
            lpcsaBuffer: &mut location, ..Default::default()
        };
        check(unsafe { WSASetServiceW(&query, operation, 0) }, "原生蓝牙服务注册失败")
    }
}
impl Drop for Advertisement { fn drop(&mut self) { if self.registered { let _ = self.update(RNRSERVICE_DELETE); } } }

pub struct Listener { task: JoinHandle<()>, socket: Arc<Socket> }
impl Drop for Listener { fn drop(&mut self) { self.task.abort(); self.socket.shutdown(); } }
impl Listener {
    pub fn start() -> Result<(Self, mpsc::Receiver<super::Connection>, String), String> {
        let address = radio_address()?;
        let runtime = Winsock::start()?;
        let handle = unsafe { socket(AF_BTH as i32, SOCK_STREAM, BTHPROTO_RFCOMM as i32) }
            .map_err(|_| error("驱动未提供经典蓝牙 RFCOMM 数据通道"))?;
        let socket = Arc::new(Socket { handle, _runtime: runtime.clone() });
        // Both are mandatory, before bind/listen. No insecure compatibility mode.
        for option in [SO_BTH_AUTHENTICATE, SO_BTH_ENCRYPT] {
            check(unsafe { setsockopt(handle, SOL_RFCOMM as i32, option as i32, Some(&1u32.to_ne_bytes())) }, "无法启用蓝牙认证与加密")?;
        }
        let mut bound = SOCKADDR_BTH { addressFamily: AF_BTH, port: u32::MAX, ..Default::default() };
        check(unsafe { bind(handle, (&bound as *const SOCKADDR_BTH).cast(), size_of::<SOCKADDR_BTH>() as i32) }, "无法绑定原生蓝牙通道")?;
        let mut length = size_of::<SOCKADDR_BTH>() as i32;
        check(unsafe { getsockname(handle, (&mut bound as *mut SOCKADDR_BTH).cast(), &mut length) }, "无法读取原生蓝牙通道")?;
        let port = bound.port;
        if !(1..=30).contains(&port) || (bound.btAddr != 0 && bound.btAddr != address) {
            return Err("原生蓝牙通道地址与适配器不一致".into());
        }
        check(unsafe { listen(handle, 16) }, "无法启动原生蓝牙监听")?;
        socket.nonblocking()?;
        let mut advertisement = Advertisement { address: bound, registered: false, _runtime: runtime };
        advertisement.update(RNRSERVICE_REGISTER)?;
        advertisement.registered = true;
        let (sender, receiver) = mpsc::channel(16);
        let incoming = socket.clone();
        let task = tokio::spawn(async move {
            // Removing/aborting the accept task removes its SDP record, including on driver failure.
            let _advertisement = advertisement;
            loop {
                if sender.is_closed() { break; }
                match unsafe { accept(incoming.handle, None, None) } {
                    Ok(handle) => {
                        let socket = Arc::new(Socket { handle, _runtime: incoming._runtime.clone() });
                        if socket.nonblocking().is_ok() {
                            if let Err(e) = sender.try_send(super::Connection::Native(socket)) { e.into_inner().close(); }
                        }
                    },
                    Err(_) if would_block() => {},
                    Err(_) => break,
                }
                tokio::time::sleep(RETRY).await;
            }
        });
        let mac = format!("{address:012X}").as_bytes().chunks(2).map(|c| std::str::from_utf8(c).unwrap()).collect::<Vec<_>>().join(":");
        Ok((Self { task, socket }, receiver, format!("bt://{mac}/linkos")))
    }
}

pub struct Bridge { socket: Arc<Socket>, tasks: Vec<JoinHandle<()>> }
impl Drop for Bridge { fn drop(&mut self) { for task in &self.tasks { task.abort(); } self.socket.shutdown(); } }
pub fn bridge(socket: Arc<Socket>) -> Result<(DuplexStream, Bridge), String> {
    let (stream, pump) = tokio::io::duplex(131072);
    let (mut read, mut write) = tokio::io::split(pump);
    let incoming = socket.clone();
    let outgoing = socket.clone();
    let a = tokio::spawn(async move {
        let mut bytes = vec![0u8; 65536];
        loop {
            let n = unsafe { recv(incoming.handle, &mut bytes, SEND_RECV_FLAGS(0)) };
            if n > 0 {
                if write.write_all(&bytes[..n as usize]).await.is_err() { break; }
            } else if n == SOCKET_ERROR && would_block() { tokio::time::sleep(RETRY).await; }
            else { break; }
        }
        // A split DuplexStream retains both directions until both halves are dropped.
        // Explicitly signal EOF so session teardown can release the other (idle) pump.
        let _ = write.shutdown().await;
        incoming.shutdown();
    });
    let b = tokio::spawn(async move {
        let mut bytes = vec![0u8; 65536];
        'pump: loop {
            let Ok(n) = read.read(&mut bytes).await else { break; };
            if n == 0 { break; }
            let mut offset = 0;
            while offset < n {
                let sent = unsafe { send(outgoing.handle, &bytes[offset..n], SEND_RECV_FLAGS(0)) };
                if sent > 0 { offset += sent as usize; }
                else if sent == SOCKET_ERROR && would_block() { tokio::time::sleep(RETRY).await; }
                else { break 'pump; }
            }
        }
        outgoing.shutdown();
    });
    Ok((stream, Bridge { socket, tasks: vec![a, b] }))
}

#[cfg(test)]
#[path = "rfcomm_native_tests.rs"]
mod tests;
