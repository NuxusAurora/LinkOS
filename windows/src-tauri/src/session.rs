#[path="desktop_peer.rs"]
pub(crate) mod desktop_peer;
use crate::{identity::Identity, session_protocol::{self as protocol, Auth, PairingQr}, trust::{TrustStore, TrustedDevice}};
use crate::transfer_protocol::{ResumeCapability, RESUME_OFFER_HEADER};
use futures_util::{SinkExt, StreamExt};
use serde::Serialize;
use std::{collections::BTreeMap, net::Ipv4Addr, path::PathBuf, sync::{Arc, Mutex}, time::{Duration, Instant, SystemTime, UNIX_EPOCH}};
use tokio::{net::{TcpListener, TcpStream}, sync::{watch, Semaphore}, task::{JoinHandle, JoinSet}, time::timeout};
use tokio_rustls::TlsAcceptor;
use tokio::io::{AsyncBufReadExt, AsyncReadExt, AsyncWriteExt, BufReader};
use tokio::net::UdpSocket;
use zeroize::Zeroizing;
use tokio_tungstenite::{accept_hdr_async_with_config, tungstenite::{handshake::server::{Request, Response, ErrorResponse}, protocol::{Message, WebSocketConfig}}};

#[cfg(test)]
#[path = "session_tests.rs"]
mod tests;
#[cfg(test)]#[path="session_call_tests.rs"]mod call_tests;

pub fn now() -> u64 { SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_secs() }
pub fn addresses() -> Vec<String> {
    crate::lan_addresses::addresses()
}
struct SessionPeer { speed:Option<watch::Sender<u64>>,speed_detail:String, id: String, transport: &'static str, ended: watch::Receiver<bool>, route_switch: Option<watch::Sender<Option<&'static str>>> }
struct PendingKey {peer:String,deadline:Instant,exchange:crate::pairing_key::Exchange}
struct Ticket { qr: PairingQr, deadline: Instant, key: Zeroizing<String>, attempts:u8, pending:BTreeMap<String,PendingKey> }
struct Shared {
    own_name: watch::Sender<String>,
    mesh: Arc<crate::mesh_relay::Relay>,
    trust: TrustStore,
    ticket: Option<Ticket>,
    sessions: BTreeMap<String, SessionPeer>,
    fault: Option<String>,
    files: Arc<crate::transfer::Hub>,
    chat: Arc<crate::chat::Hub>,
    clipboard: Arc<crate::clipboard::Hub>,
    notifications: Arc<crate::notifications::Hub>,
    peripherals: Arc<crate::peripherals::Hub>,
    screen: Arc<crate::screen::Hub>,
    video: Arc<crate::screen_video::Hub>,
    mirror: Arc<crate::mirror::Hub>,
    audio: Arc<crate::audio_share::Hub>,
    modules: Arc<crate::optional_modules::Hub>,
    reverse_desktop: Arc<crate::reverse_desktop::Hub>,
    games: Arc<crate::games::Hub>,
    slots: Arc<Semaphore>,
}
impl Shared {
    fn device_snapshots(&self, running:bool)->Vec<DeviceSnapshot> {
        let authenticated_group=self.mesh.group_chat.chat.connected_peers();
        let neighbours=self.mesh.neighbour_transports();
        self.trust.list().into_iter().map(|device| {
            let transport=self.sessions.values().find(|peer|peer.id==device.device_id).map(|peer|peer.transport.to_string());
            let speed_detail=self.sessions.values().find(|peer|peer.id==device.device_id && peer.speed.is_some()).map(|peer|peer.speed_detail.clone());
            let network_transport=if running {
                neighbours.get(&device.device_id).copied().or_else(||authenticated_group.contains(&device.device_id).then_some("中继"))
            } else {None};
            DeviceSnapshot {connected:running && transport.is_some(),network_transport,speed_detail,transport,device}
        }).collect()
    }
    fn rename_peer(&mut self,session:&str,name:String)->Result<(),String> {
        if self.fault.is_some() {return Err("信任存储不可用".into())}
        let id=self.sessions.get(session).ok_or("会话已结束")?.id.clone();
        self.remember_peer_name(&id, name)
    }
    fn remember_peer_name(&mut self,id:&str,name:String)->Result<(),String> {
        let mut device=self.trust.list().into_iter().find(|d|d.device_id==id).ok_or("设备已撤销")?;
        if device.device_name==name {return Ok(())}
        device.device_name=name;
        let result=self.trust.save(device);
        if let Err(e)=&result {self.fault=Some(e.clone())}
        result
    }
    fn key_message(&mut self, request: &str, peer:&str) -> Result<String, String> {
        if self.fault.is_some() { return Err("信任存储不可用".into()); }
        let ticket = self.ticket.as_mut().ok_or("绑定已失效")?;
        if Instant::now() >= ticket.deadline || now() >= ticket.qr.expires { return Err("绑定已过期".into()); }
        if let Some(reply)=crate::pairing_key::probe_reply(request) {return Ok(reply);}
        let(start,nonce)=crate::pairing_key::message_nonce(request)?;
        ticket.pending.retain(|_,p|Instant::now()<p.deadline);
        if start {
            if let Some(p)=ticket.pending.get(&nonce) {
                if p.peer!=peer || p.exchange.request!=request {return Err("查找随机数重复".into());}
                return Ok(p.exchange.challenge.clone());
            }
            if ticket.attempts>=crate::pairing_key::ATTEMPTS {return Err("密码尝试次数已用完，请重新生成".into());}
            let exchange=crate::pairing_key::begin(&ticket.key,request)?;
            ticket.attempts+=1;
            let response=exchange.challenge.clone();
            ticket.pending.insert(nonce,PendingKey{peer:peer.into(),deadline:Instant::now()+Duration::from_secs(10),exchange});
            Ok(response)
        } else {
            let p=ticket.pending.get(&nonce).ok_or("查找已结束")?;
            if p.peer!=peer {return Err("查找来源不匹配".into());}
            let response=p.exchange.finish(request,&ticket.qr);
            if response.is_err() {ticket.pending.remove(&nonce);}
            response
        }
    }
    fn authorize(&mut self, auth: &Auth, id: String, at: Instant) -> Result<(), String> {
        if self.fault.is_some() { return Err("信任存储不可用".into()); }
        if self.trust.contains(&id) && !self.trust.mobile(&id) {return Err("电脑绑定仅用于文件互传".into())}
        if auth.mode == "pair" {
            let ticket = self.ticket.as_ref().ok_or("二维码已失效，请重新生成")?;
            if at >= ticket.deadline || now() >= ticket.qr.expires || auth.token != ticket.qr.token { return Err("二维码已过期或令牌错误".into()); }
            // Invalidate before I/O: failed persistence must never permit token reuse.
            self.ticket = None;
        } else if !self.trust.contains(&id) { return Err("设备未绑定或已撤销".into()); }
        let permissions=self.trust.permissions(&id);
        let result = self.trust.save(TrustedDevice { pc_address:None, device_id: id, device_name: auth.name.clone(), public_key: auth.public_key.clone(), last_seen: now(), permissions });
        if let Err(e) = &result { self.fault = Some(e.clone()); }
        result
    }
    fn revoke(&mut self, id: &str) -> Result<(), String> {
        for (session,peer) in &self.sessions{if peer.id==id{self.reverse_desktop.detach(session);}}
        self.files.close_device(id);
        self.chat.revoke(id);
        let clipboard_result=self.clipboard.revoke(id);
        let notification_result=self.notifications.revoke(id);
        self.peripherals.revoke(id);
        self.audio.revoke(id);
        self.screen.revoke(id);
        self.video.revoke(id);
        self.ticket = None;
        self.mesh.revoke(id);
        self.sessions.retain(|_, device| device.id != id);
        let result = self.trust.remove(id).and(notification_result);
        if let Err(e) = &result { self.fault = Some(e.clone()); }
        result.and(clipboard_result)
    }
}
#[derive(Serialize)]
pub struct DeviceSnapshot { pub speed_detail:Option<String>, #[serde(flatten)] device: TrustedDevice, connected: bool, transport: Option<String>, network_transport: Option<&'static str> }
#[derive(Serialize)]
pub struct Snapshot {
    running: bool, server_id: String, endpoint: String, pub addresses: Vec<String>, device_name: String,
    devices: Vec<DeviceSnapshot>, detail: String, qr_expires: Option<u64>,
    pub wifi_running: bool, pub bluetooth_running: bool, pub wifi_endpoint: String, bluetooth_endpoint: String,
    pub usb_running:bool, pub usb_endpoint:String,
    key_discovery_port: Option<u16>,
    key_attempts_remaining: Option<u8>,
}
#[derive(Serialize)]
pub struct QrDisplay { svg: String, expires: u64, key: String }
struct ServiceTask { endpoint: String, cancel: watch::Sender<bool>, task: JoinHandle<()> }
impl ServiceTask {
    fn running(&self) -> bool { !self.task.is_finished() }
    async fn stop(self) { let _ = self.cancel.send(true); let _ = self.task.await; }
}
pub struct SessionService {
    pc_dials: JoinSet<()>,
    port: u16,
    loopback_only: bool,
    pub files: Arc<crate::transfer::Hub>,
    pub chat: Arc<crate::chat::Hub>,
    pub clipboard: Arc<crate::clipboard::Hub>,
    pub notifications: Arc<crate::notifications::Hub>,
    pub peripherals: Arc<crate::peripherals::Hub>,
    pub album: Arc<crate::album_backup::Hub>,
    pub screen: Arc<crate::screen::Hub>,
    pub video: Arc<crate::screen_video::Hub>,
    pub mirror: Arc<crate::mirror::Hub>,
    pub audio: Arc<crate::audio_share::Hub>,
    pub modules: Arc<crate::optional_modules::Hub>,
    pub reverse_desktop: Arc<crate::reverse_desktop::Hub>,
    pub games: Arc<crate::games::Hub>,
    dir: PathBuf,
    shared: Option<Arc<Mutex<Shared>>>,
    identity: String,
    changes: watch::Sender<u64>,
    wifi_task: Option<ServiceTask>,
    usb_task: Option<ServiceTask>,
    key_task: Option<ServiceTask>,
    bluetooth_task: Option<ServiceTask>,
    bluetooth: Option<crate::rfcomm::Listener>,
    startup_notice: String,
    waiting_for_wifi: bool,
}
impl SessionService {
    #[cfg(test)]
    pub fn new(dir: PathBuf) -> Self { let received=dir.join("Received"); Self::with_received_dir(dir,received) }
    pub fn with_received_dir(dir:PathBuf,received:PathBuf)->Self {
        let files=crate::transfer::Hub::new(dir.clone(),received);
        let video=Arc::new(crate::screen_video::Hub::default());let mirror=crate::mirror::Hub::new(video.clone());
        let peripherals=crate::peripherals::Hub::new(dir.clone(),files.clone());let album=crate::album_backup::Hub::new(peripherals.clone());
        Self { pc_dials:JoinSet::new(), reverse_desktop:crate::reverse_desktop::Hub::new(), games:crate::games::Hub::new(dir.clone()), modules:crate::optional_modules::Hub::new(dir.clone()), album, notifications:crate::notifications::Hub::new(), audio:Arc::new(crate::audio_share::Hub::default()), port:53317, loopback_only:false, video, mirror, screen:Arc::new(crate::screen::Hub::default()), peripherals,files, chat:Arc::new(crate::chat::Hub::default()), clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)), dir,
            shared:None, identity:String::new(), changes:watch::channel(0).0, wifi_task:None, usb_task:None, key_task:None, bluetooth_task:None, bluetooth:None, startup_notice:String::new(), waiting_for_wifi:false }
    }
    pub fn remember_channels(&mut self, wifi: Option<bool>, bluetooth: Option<bool>, ip: Option<String>) -> Result<(), String> {
        let mut settings = crate::connection_settings::ConnectionSettings::load(&self.dir)?;
        if let Some(value) = wifi { settings.wifi = value; }
        if let Some(value) = bluetooth { settings.bluetooth = value; }
        if let Some(value) = ip { settings.ip = value; }
        settings.save(&self.dir)?;
        if wifi==Some(false){self.waiting_for_wifi=false;}
        self.startup_notice.clear();
        Ok(())
    }
    pub fn request_speed(&self,id:&str)->Result<(),String>{
        let shared=self.shared.as_ref().ok_or("尚未连接")?;
        let s=shared.lock().map_err(|_|"状态不可用")?;
        let sender=s.sessions.values().find(|p|p.id==id).and_then(|p|p.speed.as_ref()).ok_or("设备未连接或未支持局域网测速")?;
        sender.send_modify(|v|*v=v.wrapping_add(1));Ok(())
    }
    pub fn request_route(&self, target: &'static str) -> Result<(), String> {
        let Some(shared) = &self.shared else { return Ok(()) };
        let s = shared.lock().map_err(|_| "状态不可用")?;
        let peers: Vec<_> = s.sessions.values().filter(|p| p.transport != target && s.trust.mobile(&p.id)).collect();
        if peers.iter().any(|p| p.route_switch.is_none()) { return Err("手机版本不支持远程切换，请在手机选择连接方式".into()); }
        for peer in peers {
            if let Some(tx) = &peer.route_switch { tx.send_replace(Some(target)); }
        }
        Ok(())
    }
    pub async fn restore_channels(&mut self) {
        self.restore_channels_at(&addresses()).await;
    }
    async fn restore_channels_at(&mut self,available:&[String]) {
        self.waiting_for_wifi=false;
        let settings = match crate::connection_settings::ConnectionSettings::load(&self.dir) {
            Ok(value) => value,
            Err(error) => { self.startup_notice = error; return; }
        };
        if let Err(error) = self.shared_state() { self.startup_notice = error; return; }
        let mut errors = Vec::new();
        if settings.wifi {
            if let Some(ip) = settings.address(available) {
                if let Err(error) = self.start(ip).await { errors.push(error); }
            } else { self.waiting_for_wifi=true; }
        }
        if settings.bluetooth {
            if let Err(error) = self.start_bluetooth().await { errors.push(error); }
        }
        self.startup_notice = errors.join("；");
    }
    pub async fn recover_deferred_wifi(&mut self) {self.recover_deferred_wifi_at(&addresses()).await;}
    async fn recover_deferred_wifi_at(&mut self,available:&[String]) {
        if !self.waiting_for_wifi{return}
        let settings=match crate::connection_settings::ConnectionSettings::load(&self.dir){Ok(s)=>s,Err(e)=>{self.waiting_for_wifi=false;self.startup_notice=e;return}};
        if !settings.wifi || self.wifi_task.as_ref().is_some_and(ServiceTask::running){self.waiting_for_wifi=false;return}
        let Some(ip)=settings.address(available) else{return};
        // Retry only a deferred no-address startup. Storage/identity/bind failures
        // remain explicit, and physical Bluetooth is not reset in a retry loop.
        self.waiting_for_wifi=false;
        if let Err(e)=self.start(ip).await {if !self.startup_notice.is_empty(){self.startup_notice.push_str("；");}self.startup_notice.push_str(&e);}
    }
    pub fn isolated(dir:PathBuf,received:PathBuf)->Self {
        let mut service=Self::with_received_dir(dir.clone(),received.clone());
        service.port=0;service.loopback_only=true;
        service.files=crate::transfer::Hub::confined(dir.clone(),received);
        service.peripherals=crate::peripherals::Hub::new(dir.clone(),service.files.clone());
        service.album=crate::album_backup::Hub::confined(service.peripherals.clone(),dir.parent().unwrap_or(&dir).to_path_buf());
        service
    }
    pub(crate) fn shared_chat(&mut self) -> Result<crate::shared_chat::Snapshot, String> {
        let state = self.shared_state()?;
        let state = state.lock().map_err(|_| "共享会话不可用")?;
        state.mesh.group_chat.snapshot()
    }

    pub(crate) fn send_shared_files(&mut self,paths:Vec<PathBuf>)->Result<usize,String>{
        let state=self.shared_state()?;
        let state=state.lock().map_err(|_|"共享会话不可用")?;
        state.mesh.group_chat.send_files(state.files.clone(),paths)
    }

    pub(crate) fn send_shared_chat(&mut self, text: &str) -> Result<(), String> {
        let state = self.shared_state()?;
        let state = state.lock().map_err(|_| "共享会话不可用")?;
        state.mesh.group_chat.send(text)
    }

    pub fn snapshot(&self) -> Snapshot {
        let mut devices=vec![]; let mut qr_expires=None; let mut key_attempts_remaining=None;
        let wifi_running=self.wifi_task.as_ref().is_some_and(ServiceTask::running);
        let bluetooth_running=self.bluetooth_task.as_ref().is_some_and(ServiceTask::running);
        let usb_running=self.usb_task.as_ref().is_some_and(ServiceTask::running);
        let usb_endpoint=if usb_running{protocol::USB_ENDPOINT.to_string()}else{String::new()};
        let running=wifi_running || bluetooth_running || usb_running;
        let current_addresses=addresses();
        let wifi_endpoint=self.wifi_task.as_ref().filter(|s|s.running()).map(|s|current_endpoint(&s.endpoint,&current_addresses)).unwrap_or_default();
        let bluetooth_endpoint=self.bluetooth_task.as_ref().filter(|s|s.running()).map(|s|s.endpoint.clone()).unwrap_or_default();
        let endpoint=if wifi_running {wifi_endpoint.clone()} else if bluetooth_running {bluetooth_endpoint.clone()}else{usb_endpoint.clone()};
        let mut detail=match (wifi_running,bluetooth_running) {
            (true,true)=>"Wi-Fi、蓝牙已开启".to_string(),
            (true,false)=>"Wi-Fi 已开启".into(),
            (false,true)=>"蓝牙已开启".into(),
            _=>"连接已关闭".into(),
        };
        if usb_running {detail=if wifi_running||bluetooth_running{format!("{detail}；USB 已就绪")}else{"USB 已就绪".into()};}
        if let Some(shared)=&self.shared { if let Ok(s)=shared.lock() {
            devices=s.device_snapshots(running);
            qr_expires=s.ticket.as_ref().filter(|t|Instant::now()<t.deadline && now()<t.qr.expires).map(|t|t.qr.expires);
            key_attempts_remaining=s.ticket.as_ref().filter(|t|Instant::now()<t.deadline && now()<t.qr.expires).map(|t|crate::pairing_key::ATTEMPTS.saturating_sub(t.attempts));
            if let Some(e)=&s.fault {detail=e.clone();}
        }}
        if !self.startup_notice.is_empty() { detail = self.startup_notice.clone(); }
        if self.waiting_for_wifi {detail.push_str("；Wi-Fi 等待网络恢复");}
        if let Some(error)=self.files.configuration_error(){detail=format!("{detail}；文件功能不可用：{error}");}
        let key_discovery_port=self.key_task.as_ref().filter(|s|s.running()).and_then(|s|s.endpoint.parse().ok());
        Snapshot {running,server_id:self.identity.clone(),endpoint,addresses:current_addresses,device_name:crate::device_name::load(&self.dir).unwrap_or_default(),devices,detail,qr_expires,wifi_running,bluetooth_running,wifi_endpoint,bluetooth_endpoint,usb_running,usb_endpoint,key_discovery_port,key_attempts_remaining}
    }
    fn shared_state(&mut self)->Result<Arc<Mutex<Shared>>,String> {
        if let Some(shared)=&self.shared {
            if shared.lock().map_err(|_|"状态不可用")?.fault.is_some() {return Err("信任存储不可用".into());}
            return Ok(shared.clone());
        }
        // Optional file preferences fail only the file feature. Identity and trust
        // remain mandatory, with their original fail-closed behavior.
        let _=self.files.load();
        let trust=TrustStore::open(self.dir.join("trusted_devices.json"))?;
        if let Some(id)=self.clipboard.snapshot().device.filter(|id|!trust.mobile(id)){
            // Clear permission in memory before attempting optional persistence.
            // A clipboard preference failure must not prevent trust/auth startup.
            let _=self.clipboard.revoke(&id);
        }
        if self.notifications.snapshot().device.as_ref().is_some_and(|id|!trust.mobile(id)){self.notifications.select(None)?;}
        let own_name=watch::channel(crate::device_name::load(&self.dir)?).0;
        let shared=Arc::new(Mutex::new(Shared {mesh:Arc::default(),reverse_desktop:self.reverse_desktop.clone(),own_name,trust,ticket:None,sessions:BTreeMap::new(),fault:None,files:self.files.clone(),chat:self.chat.clone(),clipboard:self.clipboard.clone(),notifications:self.notifications.clone(),peripherals:self.peripherals.clone(),screen:self.screen.clone(),video:self.video.clone(),mirror:self.mirror.clone(),audio:self.audio.clone(),modules:self.modules.clone(),games:self.games.clone(),slots:Arc::new(Semaphore::new(16))}));
        self.shared=Some(shared.clone()); Ok(shared)
    }
    fn invalidate_qr(&self) {if let Some(shared)=&self.shared {if let Ok(mut s)=shared.lock(){s.ticket=None;}}}
    pub async fn start(&mut self,ip:String)->Result<Snapshot,String> {
        if self.loopback_only && ip!="127.0.0.1" {return Err("测试实例仅监听 127.0.0.1".into());}
        if self.wifi_task.as_ref().is_some_and(ServiceTask::running) {return Err("Wi-Fi 服务已经开启".into());}
        self.stop_wifi().await;
        if !addresses().contains(&ip) && ip!="127.0.0.1" {return Err("请选择本机局域网 IPv4 地址".into());}
        let parsed:Ipv4Addr=ip.parse().map_err(|_|"地址无效")?;
        let hosts=if self.loopback_only {vec![ip.clone(),"10.0.2.2".into()]}else{vec![ip.clone()]};
        let identity=Identity::load(&self.dir,hosts)?;
        let shared=self.shared_state()?;
        {
            let state = shared.lock().map_err(|_|"状态不可用")?;
            state.mesh.endpoints.set_signer(identity.signer.clone())?;
            state.mesh.group_endpoints.set_signer(identity.signer.clone())?;
            state.mesh.audio_endpoints.set_signer(identity.signer.clone())?;
        }
        // A production LAN listener survives address changes. Accepted interfaces are checked below.
        let listener=TcpListener::bind((if parsed.is_loopback(){parsed}else{Ipv4Addr::UNSPECIFIED},self.port)).await.map_err(|_|format!("无法监听端口 {}，请检查占用",self.port))?;
        let port=listener.local_addr().map_err(|_|"无法读取监听地址")?.port();
        // Production queries use a fixed LAN UDP port; test/bridge listeners stay on loopback with dynamic ports.
        let key_socket=UdpSocket::bind((if parsed.is_loopback() {Ipv4Addr::LOCALHOST} else {Ipv4Addr::UNSPECIFIED},if parsed.is_loopback() {0} else {crate::pairing_key::PORT}))
            .await.map_err(|_|"无法监听密钥查找端口 53318，请检查占用")?;
        let key_port=key_socket.local_addr().map_err(|_|"无法读取密钥查找端口")?.port();
        let(key_cancel,key_receiver)=watch::channel(false);
        let key_task=tokio::spawn(serve_keys(key_socket,parsed,identity.id.clone(),port,shared.clone(),key_receiver));
        // Keep the assigned port on service restart so this process's ADB mapping stays valid.
        if self.loopback_only {self.port=port;}
        let(cancel,receiver)=watch::channel(false); self.identity=identity.id.clone();
        let task=tokio::spawn(serve(listener,TlsAcceptor::from(identity.config),identity.id,shared,receiver,self.changes.clone(),if parsed.is_loopback(){None}else{Some((self.dir.clone(),parsed))}));
        self.wifi_task=Some(ServiceTask {endpoint:format!("wss://{ip}:{port}/linkos"),cancel,task});
        self.key_task=Some(ServiceTask {endpoint:key_port.to_string(),cancel:key_cancel,task:key_task});
        self.invalidate_qr(); Ok(self.snapshot())
    }
    pub async fn start_bluetooth(&mut self)->Result<Snapshot,String> {
        if self.loopback_only {return Err("测试实例不使用物理蓝牙".into());}
        if self.bluetooth_task.as_ref().is_some_and(ServiceTask::running) {return Err("蓝牙服务已经开启".into());}
        self.stop_bluetooth().await;
        let mut identity=Identity::load(&self.dir,vec![])?;
        Arc::make_mut(&mut identity.config).alpn_protocols=vec![protocol::RESUME_OFFER_ALPN.to_vec(),protocol::MESH_ALPN.to_vec(),protocol::ROUTE_SWITCH_ALPN.to_vec(),protocol::CALL_NOTIFICATIONS_ALPN.to_vec(),protocol::CONTENT_ALPN.to_vec(),protocol::NAME_SYNC_ALPN.to_vec()];
        let shared=self.shared_state()?;
        {
            let state = shared.lock().map_err(|_|"状态不可用")?;
            state.mesh.endpoints.set_signer(identity.signer.clone())?;
            state.mesh.group_endpoints.set_signer(identity.signer.clone())?;
            state.mesh.audio_endpoints.set_signer(identity.signer.clone())?;
        }
        let(listener,receiver,endpoint)=crate::rfcomm::Listener::start().await?;
        let(cancel,stop)=watch::channel(false); self.identity=identity.id.clone();
        let task=tokio::spawn(serve_bluetooth(receiver,TlsAcceptor::from(identity.config),identity.id,shared,stop,self.changes.clone()));
        self.bluetooth_task=Some(ServiceTask {endpoint,cancel,task}); self.bluetooth=Some(listener);
        self.invalidate_qr(); Ok(self.snapshot())
    }
    /// Separate loopback-only listener: USB never enables or changes the LAN listener.
    pub async fn start_usb(&mut self)->Result<u16,String> {
        if self.usb_task.as_ref().is_some_and(ServiceTask::running){return Err("USB 已开启，请先停止".into())}
        self.stop_usb().await;
        let identity=Identity::load(&self.dir,vec!["127.0.0.1".into()])?;
        let shared=self.shared_state()?;
        let listener=TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.map_err(|_|"无法准备 USB 监听")?;
        let port=listener.local_addr().map_err(|_|"无法读取 USB 端口")?.port();
        let(cancel,receiver)=watch::channel(false);self.identity=identity.id.clone();
        let task=tokio::spawn(serve_transport(listener,TlsAcceptor::from(identity.config),identity.id,shared,receiver,self.changes.clone(),None,"USB"));
        self.usb_task=Some(ServiceTask{endpoint:format!("wss://127.0.0.1:{port}/linkos"),cancel,task});
        self.invalidate_qr();Ok(port)
    }
    pub async fn stop_usb(&mut self)->Snapshot {
        if let Some(service)=self.usb_task.take(){service.stop().await;self.invalidate_qr();}
        self.peripherals.wait_retired().await;
        if !self.wifi_task.as_ref().is_some_and(ServiceTask::running){let _=self.games.stop().await;let _=self.modules.stop().await;self.reverse_desktop.shutdown().await;}
        self.snapshot()
    }
    pub fn usb_qr(&mut self)->Result<QrDisplay,String> {
        if !self.usb_task.as_ref().is_some_and(ServiceTask::running){return Err("请先连接 USB 设备".into())}
        self.qr_at(crate::device_name::load(&self.dir)?,Some(protocol::USB_ENDPOINT.into()))
    }
    pub fn qr(&mut self,name:String)->Result<QrDisplay,String> {
        self.qr_at(name,None)
    }
    fn qr_at(&mut self,name:String,usb:Option<String>)->Result<QrDisplay,String> {
        if !protocol::valid_name(&name) {return Err("设备名称需为 1–64 UTF-8 字节且不含控制字符".into());}
        self.set_name(name.clone())?;
        let status=self.snapshot(); if !status.running {return Err("请先开启 Wi-Fi 或蓝牙服务".into());}
        let alternate_endpoint=if usb.is_none() && status.wifi_running && status.bluetooth_running {status.bluetooth_endpoint} else {String::new()};
        let qr=PairingQr {v:1,name,server_id:self.identity.clone(),endpoint:usb.unwrap_or(status.endpoint),alternate_endpoint,token:protocol::random()?,expires:now()+protocol::QR_TTL};
        qr.validate(now())?;
        let text=serde_json::to_string(&qr).map_err(|_|"二维码编码失败")?;
        let svg=qrcode::QrCode::new(text.as_bytes()).map_err(|_|"二维码生成失败")?.render::<qrcode::render::svg::Color>().min_dimensions(320,320).build();
        let expires=qr.expires;
        let key=Zeroizing::new(crate::pairing_key::generate()?);
        let display=crate::pairing_key::display(&key);
        let mut shared=self.shared.as_ref().ok_or("服务已停止")?.lock().map_err(|_|"状态不可用")?;
        if shared.fault.is_some() {return Err("信任存储不可用".into());}
        shared.ticket=Some(Ticket {qr,deadline:Instant::now()+Duration::from_secs(protocol::QR_TTL),key,attempts:0,pending:BTreeMap::new()});
        Ok(QrDisplay {svg,expires,key:display})
    }
    pub fn revoke(&mut self,id:String)->Result<Snapshot,String> {
        let result=self.shared.as_ref().ok_or("请先开启服务以读取可信记录")?.lock().map_err(|_|"状态不可用")?.revoke(&id);
        self.changes.send_modify(|v|*v=v.wrapping_add(1)); result?; Ok(self.snapshot())
    }
    pub fn set_name(&mut self,name:String)->Result<Snapshot,String> {
        crate::device_name::save(&self.dir,&name)?;
        if let Some(shared)=&self.shared {shared.lock().map_err(|_|"状态不可用")?.own_name.send_replace(name);}
        self.invalidate_qr(); Ok(self.snapshot())
    }
    pub fn file_permission(&mut self,id:String,enabled:bool)->Result<Snapshot,String> {
        let mut s=self.shared.as_ref().ok_or("请先开启服务")?.lock().map_err(|_|"状态不可用")?;
        if s.fault.is_some() {return Err("信任存储不可用".into());}
        s.trust.auto_receive(&id,enabled)?; s.files.auto_receive(&id,enabled); drop(s); Ok(self.snapshot())
    }
    pub fn notification_permission(&self,id:String,enabled:bool)->Result<(),String>{
        let s=self.shared.as_ref().ok_or("请先开启连接")?.lock().map_err(|_|"状态不可用")?;
        if s.fault.is_some() || !s.trust.mobile(&id){return Err("设备未绑定或信任存储不可用".into())}
        self.notifications.select(if enabled{Some(id)}else{None})
    }
    pub fn clipboard_permission(&self,id:String,enabled:bool)->Result<(),String>{
        let s=self.shared.as_ref().ok_or("请先开启连接")?.lock().map_err(|_|"状态不可用")?;
        if s.fault.is_some() || !s.trust.mobile(&id){return Err("设备未绑定或信任存储不可用".into())}
        self.clipboard.select(if enabled{Some(id)}else{None})
    }
    pub async fn stop_wifi(&mut self)->Snapshot {
        self.pc_dials.shutdown().await;
        if let Some(service)=self.key_task.take() {service.stop().await;}
        if let Some(service)=self.wifi_task.take() {service.stop().await; self.invalidate_qr();}
        self.peripherals.wait_retired().await;
        if !self.usb_task.as_ref().is_some_and(ServiceTask::running){
            let _=self.games.stop().await;
            let _=self.modules.stop().await;
            self.reverse_desktop.shutdown().await;
        }
        self.snapshot()
    }
    pub async fn stop_bluetooth(&mut self)->Snapshot {
        self.bluetooth.take();
        if let Some(service)=self.bluetooth_task.take() {service.stop().await; self.invalidate_qr();}
        self.peripherals.wait_retired().await;
        self.snapshot()
    }
    pub async fn stop(&mut self)->Snapshot {
        self.stop_usb().await; self.stop_wifi().await; self.stop_bluetooth().await;
        if let Some(shared)=&self.shared {if let Ok(mut s)=shared.lock(){s.ticket=None; s.sessions.clear();}}
        self.snapshot()
    }
}
impl Drop for SessionService {fn drop(&mut self){for service in [&self.usb_task,&self.wifi_task,&self.key_task,&self.bluetooth_task].into_iter().flatten(){let _=service.cancel.send(true);}}}

fn lan_peer_allowed(interface:Ipv4Addr,ip:Ipv4Addr)->bool {
    if interface.is_loopback(){return ip.is_loopback()}
    let current=addresses();
    if_addrs::get_if_addrs().unwrap_or_default().into_iter().any(|i|match i.addr {
        if_addrs::IfAddr::V4(a) if current.contains(&a.ip.to_string()) => u32::from(ip)&u32::from(a.netmask)==u32::from(a.ip)&u32::from(a.netmask),_=>false
    })
}
fn current_endpoint(original:&str,current:&[String])->String {
    let Some(address)=original.strip_prefix("wss://").and_then(|s|s.strip_suffix("/linkos")) else{return String::new()};
    let Some((host,port))=address.split_once(':') else{return String::new()};
    if host=="127.0.0.1" || current.iter().any(|ip|ip==host){return original.into()}
    current.first().map(|ip|format!("wss://{ip}:{port}/linkos")).unwrap_or_default()
}
async fn serve_keys(socket:UdpSocket,interface:Ipv4Addr,id:String,port:u16,shared:Arc<Mutex<Shared>>,mut cancel:watch::Receiver<bool>) {
    let mut bytes=[0u8;crate::pairing_key::LIMIT+1];
    loop {tokio::select! {biased;
        _=cancel.changed()=>break,
        received=socket.recv_from(&mut bytes)=>{
            let Ok((len,peer))=received else {break};
            let std::net::IpAddr::V4(ip)=peer.ip() else {continue};
            let allowed=lan_peer_allowed(interface,ip);
            if allowed && len<=crate::pairing_key::LIMIT {
                let offer=std::str::from_utf8(&bytes[..len]).ok().and_then(|text| {
                    let mut s=shared.lock().ok()?;
                    if s.fault.is_some(){return None}
                    crate::trusted_discovery::reply(text,&id,port).or_else(||s.key_message(text,&peer.to_string()).ok())
                });
                if let Some(offer)=offer {let _=socket.send_to(offer.as_bytes(),peer).await;}
            }
            // Bound unauthenticated work and replies, including wrong-key traffic.
            tokio::select!{_=cancel.changed()=>break,_=tokio::time::sleep(Duration::from_millis(100))=>{}}
        }
    }}
}

/// Preserve the buffered TLS ClientHello. Key queries finish on a separate raw connection.
async fn bluetooth_bootstrap<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(stream:S,shared:&Arc<Mutex<Shared>>) -> Result<Option<BufReader<S>>,String> {
    let mut stream=BufReader::new(stream);
    if stream.fill_buf().await.map_err(|_|"蓝牙连接中断")?.first()!=Some(&b'{') {return Ok(Some(stream));}
    let peer=protocol::random()?;
    for round in 0..2 {
        let mut line=Vec::new();
        (&mut stream).take((crate::pairing_key::LIMIT+1) as u64).read_until(b'\n',&mut line).await.map_err(|_|"蓝牙查找中断")?;
        if line.len()>crate::pairing_key::LIMIT || !line.ends_with(b"\n") {return Err("蓝牙查找消息过大".into());}
        let text=std::str::from_utf8(&line).map_err(|_|"查找编码无效")?;
        let(start,_)=crate::pairing_key::message_nonce(text)?;
        if start!=(round==0) {return Err("蓝牙查找顺序无效".into());}
        let offer={let mut s=shared.lock().map_err(|_|"状态不可用")?;s.key_message(text,&peer)?};
        stream.write_all(format!("{offer}\n").as_bytes()).await.map_err(|_|"蓝牙查找中断")?;
        stream.flush().await.map_err(|_|"蓝牙查找中断")?;
    }
    // The duplex flush only reaches the local RFCOMM bridge. Keep the bridge
    // alive until the client has read the offer and closed this lookup socket.
    let mut extra = [0u8; 1];
    match stream.read(&mut extra).await {
        Ok(0) => {}
        Ok(_) => return Err("蓝牙查找已结束".into()),
        Err(_) => return Err("蓝牙查找中断".into()),
    }
    Ok(None)
}

async fn serve(listener: TcpListener, tls: TlsAcceptor, server_id: String, shared: Arc<Mutex<Shared>>, cancel: watch::Receiver<bool>, changes: watch::Sender<u64>, lan:Option<(PathBuf,Ipv4Addr)>) {
    serve_transport(listener,tls,server_id,shared,cancel,changes,lan,"Wi-Fi").await
}
async fn serve_transport(listener: TcpListener, mut tls: TlsAcceptor, server_id: String, shared: Arc<Mutex<Shared>>, mut cancel: watch::Receiver<bool>, changes: watch::Sender<u64>, mut lan:Option<(PathBuf,Ipv4Addr)>,transport:&'static str) {
    let slots = match shared.lock() { Ok(s) => s.slots.clone(), Err(_) => return }; let mut tasks = JoinSet::new();
    loop {
        tokio::select! {
            biased;
            _ = cancel.changed() => break,
            Some(_) = tasks.join_next(), if !tasks.is_empty() => {},
            accepted = listener.accept() => {
                let Ok((socket, _)) = accepted else { break };
                if let Some((dir,certificate_ip))=&mut lan {
                    let Ok(std::net::SocketAddr::V4(local))=socket.local_addr() else{continue};
                    if !addresses().contains(&local.ip().to_string()){continue}
                    if local.ip()!=certificate_ip {
                        let Ok(identity)=Identity::load(dir,vec![local.ip().to_string()]) else{continue};
                        if identity.id!=server_id {continue}
                        tls=TlsAcceptor::from(identity.config); *certificate_ip=*local.ip();
                    }
                }
                if let Ok(slot) = slots.clone().try_acquire_owned() {
                    let tls = tls.clone(); let id = server_id.clone(); let shared = shared.clone(); let changes = changes.clone();
                    tasks.spawn(async move { let _slot = slot; let _ = connection_transport(socket, tls, id, shared, changes,transport).await; });
                }
                // Global admission rate cap, including unauthenticated peers.
                tokio::select! { _ = cancel.changed() => break, _ = tokio::time::sleep(Duration::from_millis(100)) => {} }
            }
        }
    }
    tasks.abort_all(); while tasks.join_next().await.is_some() {}
}
struct Active { shared: Arc<Mutex<Shared>>, session_id: String, ended: watch::Sender<bool> }
impl Drop for Active { fn drop(&mut self) { if let Ok(mut s) = self.shared.lock() { s.sessions.remove(&self.session_id); } let _ = self.ended.send(true); } }

fn different_radio(current: &str, target: &str) -> bool {
    matches!((current, target), ("Wi-Fi", "蓝牙") | ("蓝牙", "Wi-Fi"))
}

// Dedicated media socket: a fresh challenge signature plus exact live control/request binding.
// This never attaches file/chat hubs, mutates trust, pairs, or replaces the original session.
async fn media_authenticated<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(mut ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>)->Result<(),String> {
    let mut changed=changes.subscribe();
    let transport=protocol::random()?;
    let (device,hub,_guard,session)=timeout(Duration::from_secs(15),async {
        let challenge=protocol::random()?;
        ws.send(Message::Text(serde_json::json!({"v":1,"type":"challenge","server_id":server_id,"challenge":challenge}).to_string().into())).await.map_err(|_|"媒体连接中断")?;
        let auth=match ws.next().await {Some(Ok(Message::Text(t))) if t.len()<=protocol::MAX_MESSAGE=>serde_json::from_str::<Auth>(&t).map_err(|_|"媒体认证格式错误")?,_=>return Err("缺少媒体认证".into())};
        let device=protocol::verify(&server_id,&challenge,&auth)?;
        if auth.mode!="resume" || !auth.token.is_empty(){return Err("媒体连接不能绑定设备".into())}
        let selected=match ws.next().await {Some(Ok(Message::Text(t)))=>crate::screen_media::parse(&t).map_err(str::to_owned)?,_=>return Err("缺少视频绑定".into())};
        let (hub,guard,session)={
            let s=shared.lock().map_err(|_|"状态不可用")?;
            if s.fault.is_some() || !s.trust.mobile(&device){return Err("媒体设备不可信".into())}
            let hub=s.video.clone();let(guard,session)=hub.join(&device,&selected,transport.clone())?;
            if !s.sessions.get(&session).is_some_and(|p|p.id==device && protocol::broadband(p.transport)){return Err("视频控制连接已关闭".into())}
            (hub,guard,session)
        };
        ws.send(Message::Text(serde_json::json!({"v":1,"type":"ready","server_id":server_id,"session_id":session}).to_string().into())).await.map_err(|_|"媒体连接中断")?;
        Ok::<_,String>((device,hub,guard,session))
    }).await.map_err(|_|"媒体认证超时")??;
    let mut tick=tokio::time::interval(Duration::from_millis(100));
    loop {
        if !hub.allowed(&transport){break}
        {let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some() || !s.trust.mobile(&device) || !s.sessions.contains_key(&session){break}}
        tokio::select! {biased;
            _=changed.changed()=>{},
            _=tick.tick()=>{hub.tick();},
            message=ws.next()=>match message {
                Some(Ok(Message::Ping(data)))=>{hub.heartbeat(&transport);timeout(Duration::from_secs(2),ws.send(Message::Pong(data))).await.map_err(|_|"媒体心跳超时")?.map_err(|_|"媒体心跳失败")?;},
                Some(Ok(Message::Text(text)))=>if let Err(e)=hub.config(&transport,&text){hub.failed(&transport,&e);return Err(e)},
                Some(Ok(Message::Binary(bytes)))=>{
                    // Four units may be pushed concurrently. When local IPC is full, stop reading
                    // this socket until it has capacity; never discard dependent AVC frames.
                    while !hub.capacity(&transport) {
                        if !hub.allowed(&transport){return Ok(())}
                        tokio::time::sleep(Duration::from_millis(4)).await;hub.tick();
                    }
                    if let Err(e)=hub.receive(&transport,&bytes){hub.failed(&transport,&e);return Err(e)}
                },
                _=>break,
            }
        }
    }
    let _=timeout(Duration::from_secs(1),ws.close(None)).await;Ok(())
}

async fn mirror_audio_authenticated<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(mut ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>)->Result<(),String>{
    let transport=protocol::random()?;let mut changed=changes.subscribe();
    let (device,hub,_guard,session)=timeout(Duration::from_secs(15),async {
        let challenge=protocol::random()?;
        ws.send(Message::Text(serde_json::json!({"v":1,"type":"challenge","server_id":server_id,"challenge":challenge}).to_string().into())).await.map_err(|_|"声音认证连接中断")?;
        let auth=match ws.next().await {Some(Ok(Message::Text(t))) if t.len()<=protocol::MAX_MESSAGE=>serde_json::from_str::<Auth>(&t).map_err(|_|"声音认证格式错误")?,_=>return Err("缺少声音认证".into())};
        let device=protocol::verify(&server_id,&challenge,&auth)?;if auth.mode!="resume"||!auth.token.is_empty(){return Err("声音连接不能绑定设备".into())}
        let binding=match ws.next().await {Some(Ok(Message::Text(t)))=>crate::mirror_protocol::parse(&t)?,_=>return Err("缺少镜像声音绑定".into())};
        if binding.kind!="mirror_audio_join"{return Err("镜像声音绑定类型错误".into())}
        let hub={let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some()||!s.trust.mobile(&device){return Err("声音设备不可信".into())}s.mirror.clone()};
        let join=hub.clone();let target=device.clone();let local=transport.clone();
        let (guard,session)=tokio::task::spawn_blocking(move||join.join_audio(&target,&binding,local)).await.map_err(|_|"声音输出初始化失败")??;
        {let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some()||!s.trust.mobile(&device)||!s.sessions.get(&session).is_some_and(|p|p.id==device&&protocol::broadband(p.transport)){return Err("声音控制连接已关闭".into())}}
        ws.send(Message::Text(serde_json::json!({"v":1,"type":"ready","server_id":server_id,"session_id":session}).to_string().into())).await.map_err(|_|"声音连接中断")?;
        Ok::<_,String>((device,hub,guard,session))
    }).await.map_err(|_|"声音认证超时")??;
    let mut tick=tokio::time::interval(Duration::from_millis(100));let mut last=Instant::now();
    loop {
        if !hub.audio_allowed(&transport)||last.elapsed()>Duration::from_secs(3){break}
        {let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some()||!s.trust.mobile(&device)||!s.sessions.contains_key(&session){break}}
        tokio::select!{biased;
            _=changed.changed()=>{},_=tick.tick()=>{},
            message=ws.next()=>match message {
                Some(Ok(Message::Ping(data)))=>{timeout(Duration::from_secs(2),ws.send(Message::Pong(data))).await.map_err(|_|"声音心跳超时")?.map_err(|_|"声音心跳失败")?;},
                Some(Ok(Message::Binary(data)))=>{hub.audio_packet(&transport,&data)?;last=Instant::now();},
                _=>break,
            }
        }
    }
    let _=timeout(Duration::from_secs(1),ws.close(None)).await;Ok(())
}

async fn connection(socket: TcpStream, tls: TlsAcceptor, server_id: String, shared: Arc<Mutex<Shared>>, changes: watch::Sender<u64>) -> Result<(), String> {
    connection_transport(socket,tls,server_id,shared,changes,"Wi-Fi").await
}
async fn connection_transport(socket: TcpStream, tls: TlsAcceptor, server_id: String, shared: Arc<Mutex<Shared>>, changes: watch::Sender<u64>,transport:&'static str) -> Result<(), String> {
    let lan = if transport == "Wi-Fi" {
        Some((socket.local_addr().map_err(|_|"本机地址不可用")?.ip(), socket.peer_addr().map_err(|_|"对端地址不可用")?.ip(), tls.clone()))
    } else {None};
    let resume_allowed=shared.lock().map_err(|_|"状态不可用")?.files.resume_enabled();
    let mut resume_capability = ResumeCapability::None;
    let mut mesh=false;
    let mut speed_enabled=false;
    let mut pc=false;
    let (ws,media_path,automatic_audio,name_sync,content_v1,mirror,mirror_audio,call_notifications,transfer_window,transfer_stream,optional_modules,games_v1,reverse_desktop_v1,route_switch)=timeout(Duration::from_secs(15),async {
        let stream = tls.accept(socket).await.map_err(|_| "TLS 认证失败")?;
        let config = WebSocketConfig::default().max_message_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER)).max_frame_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER));
        let mut media_path=false;
        let mut automatic_audio=false;
        let mut name_sync=false;
        let mut mirror=false;let mut mirror_audio=false;
        let mut content_v1=false;
        let mut call_notifications=false;
        let mut transfer_window=false;
        let mut transfer_stream=false;
        let mut optional_modules=false;
        let mut games_v1=false;
        let mut reverse_desktop_v1=0u8;
        let mut route_switch=false;
        let ws = accept_hdr_async_with_config(stream, |req: &Request, mut response: Response| -> Result<Response, ErrorResponse> {
            let path=req.uri().path_and_query().map(|p| p.as_str());media_path=path==Some("/linkos/media");
            if path==Some("/linkos/pc") && transport=="Wi-Fi" && !req.headers().contains_key("origin") {
                pc=true;
                return Ok(response)
            }
            if !matches!(path,Some("/linkos")|Some("/linkos/media")) || req.headers().contains_key("origin") {
                return Err(tokio_tungstenite::tungstenite::http::Response::builder().status(403).body(Some("Forbidden".into())).unwrap());
            }
            mesh=transport == "Wi-Fi" && !media_path && req.headers().get("x-linkos-mesh").is_some_and(|v| v == "1");
            if mesh { response.headers_mut().insert("x-linkos-mesh","1".parse().unwrap()); }
            automatic_audio=!media_path && req.headers().get("x-linkos-experience").is_some_and(|v|v=="1");
            route_switch=!media_path && req.headers().get("x-linkos-route-switch").is_some_and(|v|v=="1");
            if route_switch {response.headers_mut().insert("x-linkos-route-switch","1".parse().unwrap());}
            if !media_path && req.headers().get(RESUME_OFFER_HEADER).is_some_and(|v| v == "1") {
                resume_capability = ResumeCapability::PerTransfer;
                response.headers_mut().insert(RESUME_OFFER_HEADER, "1".parse().unwrap());
            } else if lan.is_some() && !media_path && req.headers().get("x-linkos-file-resume").is_some_and(|v| v == "1" || (resume_allowed && v == "supported")) {
                resume_capability = ResumeCapability::Legacy;
                response.headers_mut().insert("x-linkos-file-resume", "1".parse().unwrap());
            }
            speed_enabled=lan.is_some() && !media_path && req.headers().get("x-linkos-speed").is_some_and(|v|v=="1");
            if speed_enabled {
                response.headers_mut().insert("x-linkos-speed","1".parse().unwrap());
            }
            name_sync=!media_path && req.headers().get("x-linkos-name-sync").is_some_and(|v|v=="1");
            mirror=!media_path && req.headers().get("x-linkos-mirror").is_some_and(|v|v=="1");
            mirror_audio=media_path && req.headers().get("x-linkos-mirror-audio").is_some_and(|v|v=="1");
            if mirror {response.headers_mut().insert("x-linkos-mirror","1".parse().unwrap());}
            content_v1=!media_path && req.headers().get("x-linkos-content").is_some_and(|v|v=="1");
            transfer_window=!media_path && req.headers().get("x-linkos-transfer-window").is_some_and(|v|v=="1");
            if transfer_window {response.headers_mut().insert("x-linkos-transfer-window","1".parse().unwrap());}
            games_v1=!media_path && req.headers().get("x-linkos-games").is_some_and(|v|v=="1");
            if !media_path && req.headers().get("x-linkos-reverse-desktop").is_some_and(|v|v=="1"){
                reverse_desktop_v1=1;response.headers_mut().insert("x-linkos-reverse-desktop","1".parse().unwrap());
                if req.headers().get("x-linkos-reverse-desktop-hd").is_some_and(|v|v=="1"){reverse_desktop_v1=2;response.headers_mut().insert("x-linkos-reverse-desktop-hd","1".parse().unwrap());}
                if req.headers().get("x-linkos-desktop-toolbar").is_some_and(|v|v=="1"){reverse_desktop_v1|=4;response.headers_mut().insert("x-linkos-desktop-toolbar","1".parse().unwrap());}
            }
            if games_v1 {response.headers_mut().insert("x-linkos-games","1".parse().unwrap());}
            optional_modules=!media_path && req.headers().get("x-linkos-optional-modules").is_some_and(|v|v=="1");
            if optional_modules {response.headers_mut().insert("x-linkos-optional-modules","1".parse().unwrap());}
            transfer_stream=!media_path && req.headers().get("x-linkos-transfer-stream").is_some_and(|v|v=="1");
            if transfer_stream {response.headers_mut().insert("x-linkos-transfer-stream","1".parse().unwrap());}
            call_notifications=!media_path && req.headers().get("x-linkos-call-notifications").is_some_and(|v|v=="1");
            if call_notifications {response.headers_mut().insert("x-linkos-call-notifications","1".parse().unwrap());}
            if content_v1 {response.headers_mut().insert("x-linkos-content","1".parse().unwrap());}
            if name_sync {response.headers_mut().insert("x-linkos-name-sync","1".parse().unwrap());}
            if automatic_audio{response.headers_mut().insert("x-linkos-experience","1".parse().unwrap());}
            Ok(response)
        }, Some(config)).await.map_err(|_| "WebSocket 握手失败")?;
        Ok::<_,String>((ws,media_path,automatic_audio,name_sync,content_v1,mirror,mirror_audio,call_notifications,transfer_window,transfer_stream,optional_modules,games_v1,reverse_desktop_v1,route_switch))
    }).await.map_err(|_|"握手超时")??;
    if pc {
        let Some((std::net::IpAddr::V4(local),std::net::IpAddr::V4(remote),_))=lan else{return Err("需要局域网".into())};
        if !lan_peer_allowed(local,remote){return Err("请连接同一局域网".into())}
        return desktop_peer::accept(ws,server_id,remote,shared,changes).await
    }
    if media_path {if mirror_audio {mirror_audio_authenticated(ws,server_id,shared,changes).await}else{media_authenticated(ws,server_id,shared,changes).await}} else {authenticated_modules(ws,server_id,shared,changes,transport,automatic_audio,name_sync,content_v1,mirror,call_notifications,transfer_window,transfer_stream,optional_modules,games_v1,reverse_desktop_v1,route_switch,lan.filter(|_|speed_enabled),resume_capability,mesh).await}
}
async fn serve_bluetooth(mut receiver:tokio::sync::mpsc::Receiver<crate::rfcomm::Connection>,tls:TlsAcceptor,server_id:String,shared:Arc<Mutex<Shared>>,mut cancel:watch::Receiver<bool>,changes:watch::Sender<u64>){
    let mut tasks=JoinSet::new();let slots=match shared.lock(){Ok(s)=>s.slots.clone(),Err(_)=>return};
    loop{tokio::select!{biased;
        _=cancel.changed()=>break,
        Some(_)=tasks.join_next(),if !tasks.is_empty()=>{},
        socket=receiver.recv()=>{let Some(socket)=socket else{break};let Ok(slot)=slots.clone().try_acquire_owned() else{socket.close();continue};
            let tls=tls.clone();let server=server_id.clone();let shared=shared.clone();let changes=changes.clone();
            tasks.spawn(async move{let _slot=slot;let run=async{
                let(stream,_bridge)=crate::rfcomm::bridge(socket)?;
                let Some(stream)=timeout(Duration::from_secs(15),bluetooth_bootstrap(stream,&shared)).await.map_err(|_|"蓝牙查找超时")?? else {return Ok(());};
                let stream=timeout(Duration::from_secs(15),tls.accept(stream)).await.map_err(|_|"蓝牙 TLS 超时")?.map_err(|_|"蓝牙 TLS 失败")?;
                let alpn = stream.get_ref().1.alpn_protocol();
                let resume_capability = if alpn == Some(protocol::RESUME_OFFER_ALPN) {
                    ResumeCapability::PerTransfer
                } else {
                    ResumeCapability::None
                };
                let mesh = resume_capability == ResumeCapability::PerTransfer || alpn == Some(protocol::MESH_ALPN);
                let route_switch=mesh || stream.get_ref().1.alpn_protocol()==Some(protocol::ROUTE_SWITCH_ALPN);
                let call_notifications=route_switch || stream.get_ref().1.alpn_protocol()==Some(protocol::CALL_NOTIFICATIONS_ALPN);
                let content_v1=call_notifications || stream.get_ref().1.alpn_protocol()==Some(protocol::CONTENT_ALPN);
                let name_sync=content_v1 || stream.get_ref().1.alpn_protocol()==Some(protocol::NAME_SYNC_ALPN);
                let config=WebSocketConfig::default().max_message_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER)).max_frame_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER));
                let ws=tokio_tungstenite::WebSocketStream::from_raw_socket(stream,tokio_tungstenite::tungstenite::protocol::Role::Server,Some(config)).await;
                authenticated_modules(ws,server,shared,changes,"蓝牙",false,name_sync,content_v1,false,call_notifications,false,false,false,false,0,route_switch,None,resume_capability,mesh).await
            };let _=run.await;});
            tokio::select!{_=cancel.changed()=>break,_=tokio::time::sleep(Duration::from_millis(100))=>{}}
        }
    }}tasks.abort_all();while tasks.join_next().await.is_some(){}
}
#[cfg(test)]
async fn authenticated<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>,transport:&'static str)->Result<(),String>{
    authenticated_experience(ws,server_id,shared,changes,transport,false,false,false).await
}
async fn authenticated_experience<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>,transport:&'static str,automatic_audio:bool,name_sync:bool,content_v1:bool)->Result<(),String>{
    authenticated_capabilities(ws,server_id,shared,changes,transport,automatic_audio,name_sync,content_v1,false).await
}
async fn authenticated_capabilities<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>,transport:&'static str,automatic_audio:bool,name_sync:bool,content_v1:bool,mirror_enabled:bool)->Result<(),String>{
    authenticated_call_capabilities(ws,server_id,shared,changes,transport,automatic_audio,name_sync,content_v1,mirror_enabled,false).await
}
async fn authenticated_call_capabilities<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>,transport:&'static str,automatic_audio:bool,name_sync:bool,content_v1:bool,mirror_enabled:bool,call_notifications:bool)->Result<(),String>{
    authenticated_transfer_window(ws,server_id,shared,changes,transport,automatic_audio,name_sync,content_v1,mirror_enabled,call_notifications,false,false).await
}
async fn authenticated_transfer_window<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>,transport:&'static str,automatic_audio:bool,name_sync:bool,content_v1:bool,mirror_enabled:bool,call_notifications:bool,transfer_window:bool,transfer_stream:bool)->Result<(),String>{
    authenticated_modules(ws,server_id,shared,changes,transport,automatic_audio,name_sync,content_v1,mirror_enabled,call_notifications,transfer_window,transfer_stream,false,false,0,false,None,ResumeCapability::None,false).await
}
async fn authenticated_modules<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(mut ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>,transport:&'static str,automatic_audio:bool,name_sync:bool,content_v1:bool,mirror_enabled:bool,call_notifications:bool,transfer_window:bool,transfer_stream:bool,optional_modules:bool,games_v1:bool,reverse_desktop_v1:u8,route_switch:bool,lan:Option<crate::lan_speed::Route>,resume_capability:ResumeCapability,mesh_enabled:bool)->Result<(),String>{
    let mut changed=changes.subscribe();
    let (speed_tx,mut speed_rx)=watch::channel(0u64);
    let (route_tx,mut route_rx)=watch::channel(None::<&'static str>);
    let (ended,finished)=watch::channel(false);
    let (auth, challenge)=timeout(Duration::from_secs(15),async{
        let challenge = protocol::random()?;
        ws.send(Message::Text(serde_json::json!({"v":1,"type":"challenge","server_id":server_id,"challenge":challenge}).to_string().into())).await.map_err(|_| "连接中断")?;
        let text = match ws.next().await { Some(Ok(Message::Text(t))) => t, _ => return Err("缺少认证消息".into()) };
        if text.len()>protocol::MAX_MESSAGE {return Err("认证消息过大".into());}
        let auth: Auth = serde_json::from_str(&text).map_err(|_| "认证格式错误")?;
        Ok::<_, String>((auth, challenge))
    }).await.map_err(|_| "认证超时")??;
    if auth.mode == "mesh_resume" {
        if !mesh_enabled { return Err("此连接没有协商中继".into()); }
        let id = protocol::verify_mesh(&server_id, &challenge, &auth)?;
        let session = protocol::random()?;
        let (mesh, _guard, output) = {
            let mut state = shared.lock().map_err(|_| "状态不可用")?;
            if state.fault.is_some() || !state.trust.list().iter().any(|d| d.pc_address.is_none() && d.device_id == id && d.public_key == auth.public_key) {
                return Err("中继设备未绑定".into());
            }
            let mesh = state.mesh.clone();
            let (guard, output) = mesh.attach(id.clone(), session.clone(), transport)?;
            state.remember_peer_name(&id, auth.name.clone())?;
            (mesh, guard, output)
        };
        timeout(Duration::from_secs(3), ws.send(Message::Text(
            serde_json::json!({"v":1,"type":"ready","server_id":server_id,"session_id":session}).to_string().into()
        ))).await.map_err(|_| "中继应答超时")?.map_err(|_| "中继链路已断开")?;
        return relay_session(ws, mesh, shared, changes, server_id, id, session, output).await;
    }
    let (id, session_id, handoff_from) = {
        let id = protocol::verify(&server_id, &challenge, &auth)?;
        let session_id = protocol::random()?;
        let mut s = shared.lock().map_err(|_| "状态不可用")?;
        if let Err(error) = s.authorize(&auth, id.clone(), Instant::now()) {
            if s.fault.is_some() { changes.send_modify(|v| *v = v.wrapping_add(1)); }
            return Err(error);
        }
        let handoff_from = if auth.mode == "resume" {
            s.sessions.iter().find(|(_, peer)| peer.id == id && different_radio(peer.transport, transport))
                .map(|(session, _)| session.clone())
        } else { None };
        (id, session_id, handoff_from)
    };
    let ready = || Message::Text(serde_json::json!({"v":1,"type":"ready","server_id":server_id,"session_id":session_id}).to_string().into());
    if handoff_from.is_some() {
        // A failed write on the candidate must leave the current business session intact.
        bounded_send(&mut ws, ready()).await?;
    }
    let (previous, chat, handoff_chat) = {
        let mut s = shared.lock().map_err(|_| "状态不可用")?;
        if s.fault.is_some() || !s.trust.mobile(&id) { return Err("设备已撤销".into()); }
        if let Some(old) = &handoff_from {
            if s.sessions.iter().any(|(key, peer)| peer.id == id && key != old) {
                return Err("设备已切换到其他安全连接".into());
            }
        }
        let previous = s.sessions.values().filter(|peer|peer.id==id).map(|peer|peer.ended.clone()).collect::<Vec<_>>();
        let chat = s.chat.clone();
        let handoff_chat = handoff_from.as_deref().map(|old| chat.attach_replacing(session_id.clone(), id.clone(), Some(old)));
        s.sessions.retain(|_,peer|peer.id!=id);
        s.sessions.insert(session_id.clone(),SessionPeer {speed:lan.is_some().then_some(speed_tx),speed_detail:String::new(),id:id.clone(),transport,ended:finished,route_switch:route_switch.then_some(route_tx)});
        (previous, chat, handoff_chat)
    };
    let active = Active { shared: shared.clone(), session_id: session_id.clone(), ended };
    let result = async {
    if !previous.is_empty() {
        changes.send_modify(|v|*v=v.wrapping_add(1));
        timeout(Duration::from_secs(3),async {for mut closed in previous {if !*closed.borrow(){let _=closed.changed().await;}}}).await.map_err(|_|"旧通道尚未清理，请重试连接")?;
    }
    let files=shared.lock().map_err(|_|"状态不可用")?.files.clone();
    let (name,auto_receive)={let s=shared.lock().map_err(|_|"状态不可用")?;(s.trust.list().into_iter().find(|d|d.device_id==id).ok_or("设备已撤销")?.device_name,s.trust.receives_automatically(&id))};
    let (_files_guard,mut output)=files.attach_resume(session_id.clone(),id.clone(),name,auto_receive,content_v1,transfer_window && protocol::broadband(transport),transfer_stream && protocol::broadband(transport),resume_capability);
    let (_chat_guard,mut chat_output)=handoff_chat.unwrap_or_else(||chat.attach(session_id.clone(),id.clone()));
    let notifications=shared.lock().map_err(|_|"状态不可用")?.notifications.clone();
    let (_notifications_guard,mut notifications_output)=notifications.attach_calls(session_id.clone(),id.clone(),automatic_audio,call_notifications);
    let clipboard=shared.lock().map_err(|_|"状态不可用")?.clipboard.clone();
    let (_clipboard_guard,mut clipboard_output)=clipboard.attach_content(session_id.clone(),id.clone(),content_v1);
    let peripherals=shared.lock().map_err(|_|"状态不可用")?.peripherals.clone();
    let (_peripherals_guard,mut peripheral_output)=peripherals.attach(session_id.clone(),id.clone(),transport);
    let screen=shared.lock().map_err(|_|"状态不可用")?.screen.clone();
    let name=shared.lock().map_err(|_|"状态不可用")?.trust.list().into_iter().find(|d|d.device_id==id).map(|d|d.device_name).unwrap_or_else(||"手机".into());
    let (_screen_guard,mut screen_output)=screen.attach(session_id.clone(),id.clone(),name,transport);
    let video=shared.lock().map_err(|_|"状态不可用")?.video.clone();
    let name=shared.lock().map_err(|_|"状态不可用")?.trust.list().into_iter().find(|d|d.device_id==id).map(|d|d.device_name).unwrap_or_else(||"手机".into());
    let (_video_guard,mut video_output)=video.attach(session_id.clone(),id.clone(),name,protocol::broadband(transport));
    let mirror=shared.lock().map_err(|_|"状态不可用")?.mirror.clone();
    let (_mirror_guard,mut mirror_output)=mirror.attach(session_id.clone(),id.clone(),mirror_enabled&&protocol::broadband(transport));
    let audio=shared.lock().map_err(|_|"状态不可用")?.audio.clone();
    let mut names=shared.lock().map_err(|_|"状态不可用")?.own_name.subscribe();
    let name=shared.lock().map_err(|_|"状态不可用")?.trust.list().into_iter().find(|d|d.device_id==id).map(|d|d.device_name).unwrap_or_else(||"手机".into());
    let (_audio_guard,mut audio_output)=audio.attach_experience(session_id.clone(),id.clone(),name,protocol::broadband(transport),automatic_audio);
    if handoff_from.is_none() {
        timeout(Duration::from_secs(15),ws.send(ready())).await.map_err(|_|"写入超时")?.map_err(|_| "连接中断")?;
    }
    if name_sync {
        let name=names.borrow_and_update().clone();
        bounded_send(&mut ws,Message::Text(protocol::name_message(&name).into())).await?;
    }
    let modules=shared.lock().map_err(|_|"状态不可用")?.modules.clone();
    let (module_guard,mut module_output)=if optional_modules {let(g,r)=modules.attach(session_id.clone());(Some(g),r)}else{let(_t,r)=tokio::sync::mpsc::channel(1);(None,r)};
    let _module_guard=module_guard;
    let games=shared.lock().map_err(|_|"状态不可用")?.games.clone();
    let (_game_guard,mut game_output)=if games_v1 {let(g,r)=games.attach(session_id.clone());(Some(g),r)}else{let(_t,r)=tokio::sync::mpsc::channel(1);(None,r)};
    let reverse_desktop=shared.lock().map_err(|_|"状态不可用")?.reverse_desktop.clone();
    let (_desktop_guard,mut desktop_output)=if reverse_desktop_v1!=0 && protocol::broadband(transport) {let profile=if reverse_desktop_v1 & 2 !=0{crate::reverse_desktop::Profile::Hd}else{crate::reverse_desktop::Profile::Legacy};let(g,r)=reverse_desktop.attach_controls(session_id.clone(),profile,reverse_desktop_v1 & 4 !=0);(Some(g),r)}else{let(_t,r)=tokio::sync::mpsc::channel(1);(None,r)};
    let (mut speed,mut speed_output)=crate::lan_speed::Responder::new();
    let (mut sink,mut reader)=(&mut ws).split();
    let (controls,mut control_output)=tokio::sync::mpsc::channel::<WriterControl>(8);
    let writer=async {
        loop {
            let (message,receipt,revoked,fast)=tokio::select! {
                result=speed_rx.changed(),if lan.is_some()=>{result.map_err(|_|"测速请求已结束")?;(Message::Text(r#"{"type":"speed_request"}"#.into()),None,false,false)},
                result=route_rx.changed(),if route_switch=>{result.map_err(|_|"切换请求已结束")?; let route=*route_rx.borrow_and_update(); let message=match route {Some("Wi-Fi")=>"{\"type\":\"route_switch\",\"transport\":\"wifi\"}",Some("蓝牙")=>"{\"type\":\"route_switch\",\"transport\":\"bluetooth\"}",_=>continue}; (Message::Text(message.into()),None,false,false)},
                result=names.changed(),if name_sync=>{result.map_err(|_|"名称同步已结束")?;let name=names.borrow_and_update().clone();(Message::Text(protocol::name_message(&name).into()),None,false,false)},
                Some(control)=control_output.recv()=>match control {
                    WriterControl::Pong(data)=>(Message::Pong(data),None,false,false),
                    WriterControl::Revoked(receipt)=>(Message::Text("{\"type\":\"revoked\"}".into()),Some(receipt),true,false),
                },
                Some(message)=speed_output.recv()=>(message,None,false,false),
                Some(message)=desktop_output.recv(),if reverse_desktop_v1!=0=>(message,None,false,true),
                Some(message)=game_output.recv(),if games_v1=>(message,None,false,true),
                Some(message)=module_output.recv(),if optional_modules=>(message,None,false,true),
                Some(message)=audio_output.recv()=>(message,None,false,true),
                Some(message)=video_output.recv()=>(message,None,false,true),
                Some(message)=mirror_output.recv()=>(message,None,false,true),
                Some(message)=screen_output.recv()=>(message,None,false,false),
                Some(message)=notifications_output.recv()=>{if !notifications.allows_output(&session_id,&message){continue}(message,None,false,true)},
                Some(message)=peripheral_output.recv()=>(message,None,false,false),
                Some(message)=clipboard_output.recv()=>{if !clipboard.allows_output(&session_id,&message){continue}(message,None,false,false)},
                Some(message)=chat_output.recv()=>(message,None,false,false),
                Some(message)=output.recv()=>(message,None,false,false),
                else=>return Ok::<(),String>(()),
            };
            if !revoked {
                let s=shared.lock().map_err(|_|"状态不可用")?;
                if s.fault.is_some() || !s.trust.mobile(&id) || !s.sessions.contains_key(&session_id){return Ok(())}
            }
            let result=if fast {timeout(Duration::from_secs(2),bounded_send(&mut sink,message)).await.map_err(|_|"媒体或通知发送超时".to_string())?}else{bounded_send(&mut sink,message).await};
            if let Some(receipt)=receipt {let _=receipt.send(result.clone());}
            result?;
        }
    };
    tokio::pin!(writer);
    loop {
        {
            let s = shared.lock().map_err(|_| "状态不可用")?;
            if s.fault.is_some() || !s.trust.mobile(&id) || !s.sessions.contains_key(&session_id) { break; }
        }
        tokio::select! {
            biased;
            _ = changed.changed() => {},
            result=&mut writer=>{result?;break},
            message = timeout(Duration::from_secs(45), reader.next()) => match message {
                Ok(Some(Ok(Message::Ping(data)))) => {controls.try_send(WriterControl::Pong(data)).map_err(|_|"心跳输出暂时繁忙")?;},
                Ok(Some(Ok(Message::Text(text)))) if text.as_str() == "{\"type\":\"revoke\"}" => {
                    let result = {
                        let mut s = shared.lock().map_err(|_| "状态不可用")?;
                        if !s.sessions.contains_key(&session_id) { break; }
                        s.revoke(&id)
                    };
                    changes.send_modify(|v| *v = v.wrapping_add(1)); result?;
                    let (sent,receipt)=tokio::sync::oneshot::channel();
                    controls.try_send(WriterControl::Revoked(sent)).map_err(|_|"撤销回执通道繁忙")?;
                    tokio::select! {result=receipt=>result.map_err(|_|"撤销回执失败")??,result=&mut writer=>{result?;}}
                    break;
                },
                Ok(Some(Ok(message @ (Message::Text(_) | Message::Binary(_)))))=> {
                    {let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some() || !s.sessions.contains_key(&session_id) {break;}}
                    if let Message::Text(text)=&message {
                        if lan.is_some() && text.starts_with(r#"{"type":"speed_status","detail":"#) && text.len()<=1024 {
                            #[derive(serde::Deserialize)] #[serde(deny_unknown_fields)]
                            struct Status {#[serde(rename="type")] kind:String,detail:String}
                            if let Ok(status)=serde_json::from_str::<Status>(text) {
                                if status.kind=="speed_status" && !status.detail.chars().any(|c|c.is_control() && c!='\n') {
                                    if let Ok(mut s)=shared.lock(){if let Some(p)=s.sessions.get_mut(&session_id){p.speed_detail=status.detail}}
                                }
                            }
                            continue;
                        }
                        if text.as_str()==r#"{"type":"speed_start"}"# {
                            if let Some(route)=lan.clone(){speed.start(route,files.clone(),id.clone(),session_id.clone())}
                            continue;
                        }
                        if text.as_str()==r#"{"type":"speed_stop"}"# {speed.stop();continue;}
                        if serde_json::from_str::<serde_json::Value>(text).ok().and_then(|v|v.get("type").and_then(|v|v.as_str()).map(str::to_owned)).as_deref()==Some("device_name") {
                            if !name_sync {return Err("未协商名称同步".into())}
                            let name=protocol::parse_name(text)?;
                            let result=shared.lock().map_err(|_|"状态不可用")?.rename_peer(&session_id,name);
                            changes.send_modify(|v|*v=v.wrapping_add(1));result?;continue;
                        }
                        if crate::reverse_desktop::handles(text){if reverse_desktop_v1==0 || !protocol::broadband(transport){return Err("未协商使用电脑能力".into())}reverse_desktop.route(&session_id,text)?;continue;}
                        if crate::games::handles(text){if games_v1{games.route(&session_id,text)?;}continue;}
                        if crate::optional_modules::handles(text){if !optional_modules{return Err("未协商组件通道".into())}modules.route(&session_id,text)?;continue;}
                        if crate::mirror_protocol::handles(text){mirror.route(&session_id,text)?;continue;}
                        if crate::audio_share::handles(text){let hub=audio.clone();let text=text.to_string();let session=session_id.clone();tokio::task::spawn_blocking(move||hub.route(&session,&text)).await.map_err(|_|"声音请求失败")??;continue;}
                        if crate::screen_video::handles(text){if screen.snapshot(false).active(){return Err("电脑已有JPEG投屏".into())}video.route(&session_id,text)?;continue;}
                        if crate::screen::handles(text){if video.snapshot().active(){return Err("电脑已有视频投屏".into())}screen.route(&session_id,text)?;continue;}
                        if crate::peripheral_protocol::handles(text){peripherals.route(&session_id,text)?;continue;}
                        if crate::notifications::handles(text){
                            let s=shared.lock().map_err(|_|"状态不可用")?;
                            if s.fault.is_some() || !s.sessions.contains_key(&session_id){break}
                            notifications.route(&session_id,text)?;continue;
                        }
                        if crate::clipboard::handles(text) {
                            // Hold the authorization lock through the native write: revoke cannot race it.
                            let s=shared.lock().map_err(|_|"状态不可用")?;
                            if s.fault.is_some() || !s.sessions.contains_key(&session_id){break}
                            clipboard.route(&session_id,text)?;continue;
                        }
                        if crate::chat::handles(text) {chat.route(&session_id,text)?;continue;}
                    }
                    if let Message::Binary(bytes)=&message {if crate::audio_share::media(bytes){audio.receive(&session_id,bytes)?;continue;}if crate::screen::media(bytes){screen.receive(&session_id,bytes)?;continue;}if crate::peripheral_protocol::media(bytes){peripherals.media(&session_id,bytes)?;continue;}}
                    // Keep the independent writer and revocation observer alive while
                    // a slow file destination applies bounded network backpressure.
                    let route=files.route_wait(&session_id,message);tokio::pin!(route);
                    loop {tokio::select! {
                        result=&mut route=>{result?;break},
                        result=&mut writer=>{result?;return Ok(())},
                        _=changed.changed()=>{
                            let s=shared.lock().map_err(|_|"状态不可用")?;
                            if s.fault.is_some() || !s.trust.mobile(&id) || !s.sessions.contains_key(&session_id){return Ok(())}
                        }
                    }}
                },
                _ => break,
            }
        }
    }
    Ok(())
    }.await;
    drop(active);
    // Let the peer consume ready and close its old socket first. Retired sockets
    // hold no session or business guards and never dispatch additional frames.
    let switched = shared.lock().ok().is_some_and(|s|
        s.sessions.values().any(|peer| peer.id == id && different_radio(transport, peer.transport)));
    if switched {
        let _ = timeout(Duration::from_secs(3), async {
            while let Some(Ok(message)) = ws.next().await {
                if message.is_close() { break; }
            }
        }).await;
    }
    result
}

fn accept_mesh_record(
    mesh: &Arc<crate::mesh_relay::Relay>, shared: &Arc<Mutex<Shared>>,
    changes: &watch::Sender<u64>, local: &str, origin: &str, body: &[u8],
) {
    let opened = {
        let Ok(mut state) = shared.lock() else { return };
        if state.fault.is_some() { return; }
        if let Some(body)=crate::mesh_relay::audio_payload(body){
            let Some(key)=mesh.group_key(origin) else{return};
            if let Ok(Some(connection))=mesh.audio_endpoints.receive(mesh,local,origin,&key,body,true,true){
                let audio=state.audio.clone();
                let name=state.own_name.borrow().clone();
                let local=local.to_owned();
                tokio::spawn(async move {let _=crate::group_audio::serve(connection,audio,local,name).await;});
            }
            return
        }
        if body.first().is_some_and(|b| (21..=24).contains(b)) {
            let Some(key)=mesh.group_key(origin) else{return};
            if let Ok(Some(connection))=mesh.group_endpoints.receive(mesh,local,origin,&key,body,true,true){
                let mesh=mesh.clone();
                let shared=shared.clone();
                tokio::spawn(async move {let _=serve_shared_chat(connection,mesh,shared).await;});
            }
            return
        }
        let Some(trusted) = state.trust.list().into_iter().find(|p| p.device_id == origin && p.pc_address.is_none()) else { return };
        let Ok(pinned) = protocol::decode(&trusted.public_key) else { return };
        let available = !state.sessions.values().any(|p| p.id == origin);
        let Ok(Some(connection)) = mesh.endpoints.receive(mesh, local, origin, &pinned, body, available, false) else { return };
        let (ended, finished) = watch::channel(false);
        state.sessions.insert(connection.id.clone(), SessionPeer {
            speed: None, speed_detail: String::new(), id: origin.into(),
            transport: "中继", ended: finished, route_switch: None,
        });
        (connection, ended)
    };
    let shared = shared.clone();
    let mesh = mesh.clone();
    let changes = changes.clone();
    changes.send_modify(|v| *v = v.wrapping_add(1));
    tokio::spawn(async move {
        let result = serve_mesh_business(opened.0, mesh, shared, changes.clone(), opened.1).await;
        let _ = result;
        changes.send_modify(|v| *v = v.wrapping_add(1));
    });
}

async fn serve_shared_chat(mut connection:crate::mesh_endpoint::Accepted, mesh:Arc<crate::mesh_relay::Relay>,
    shared:Arc<Mutex<Shared>>)->Result<(),String>{
    let (files,clipboard,name,auto_receive)={
        let state=shared.lock().map_err(|_|"状态不可用")?;
        if state.fault.is_some(){return Err("信任存储不可用".into());}
        let name=state.trust.list().into_iter().find(|device|device.device_id==connection.peer)
            .map(|device|device.device_name).unwrap_or_else(||format!("组网设备 {}",&connection.peer[..6]));
        (state.files.clone(),state.clipboard.clone(),name,state.trust.receives_automatically(&connection.peer))
    };
    let id=connection.id.clone();
    let peer=connection.peer.clone();
    let chat=&mesh.group_chat.chat;
    let (_chat,mut chats)=chat.attach(id.clone(),peer.clone());
    let (_files,mut file_output)=files.attach_group(id.clone(),peer.clone(),name,auto_receive);
    let (_clipboard,mut clips)=clipboard.attach_group(id.clone(),peer.clone());
    let mut progress=files.subscribe();
    let mut heartbeat=tokio::time::interval(Duration::from_secs(10));
    heartbeat.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
    loop {
        let output=tokio::select! {
            message=connection.input.recv()=>{
                match message {
                    Some(Message::Text(text)) if crate::chat::handles(&text)=>chat.route(&id,&text)?,
                    Some(Message::Text(text)) if crate::clipboard::handles(&text)=>clipboard.route(&id,&text)?,
                    Some(frame @ Message::Binary(_))=>files.route_wait(&id,frame).await?,
                    Some(Message::Text(text))=>{
                        let control=crate::transfer_protocol::Control::parse(&text)?;
                        if control.content().is_some_and(|c|c.purpose!="clipboard"){return Err("组网文件用途无效".into());}
                        files.route_wait(&id,Message::Text(text)).await?;
                    },
                    _=>return Ok(())
                }
                continue;
            },
            Some(message)=chats.recv()=>message,
            Some(message)=file_output.recv()=>message,
            Some(message)=clips.recv()=>{
                if !clipboard.allows_output(&id,&message){continue;}
                message
            },
            Ok(row)=progress.recv()=>{
                if row.group && row.device_id==peer && row.direction=="receive" && row.purpose!="clipboard" && row.phase=="completed" {
                    chat.file_status(&peer,&row.id,&row.name,false,"received");
                }
                continue;
            },
            _=heartbeat.tick()=>{
                if !connection.alive() || !mesh.connected(){return Ok(());}
                connection.send(crate::mesh_crypto::HEARTBEAT)?;
                continue;
            }
        };
        match output {
            Message::Text(text)=>connection.send(&text)?,
            Message::Binary(data)=>connection.send_binary(&data)?,
            _=>return Err("无效组网输出".into())
        }
    }
}

async fn serve_mesh_business(
    mut connection: crate::mesh_endpoint::Accepted, mesh: Arc<crate::mesh_relay::Relay>,
    shared: Arc<Mutex<Shared>>, changes: watch::Sender<u64>, ended: watch::Sender<bool>,
) -> Result<(), String> {
    let id = connection.id.clone();
    let device = connection.peer.clone();
    let _active = Active { shared: shared.clone(), session_id: id.clone(), ended };
    let mut changes = changes.subscribe();
    let (chat, clipboard, notifications) = {
        let state = shared.lock().map_err(|_| "状态不可用")?;
        (state.chat.clone(), state.clipboard.clone(), state.notifications.clone())
    };
    let (_chat, mut chats) = chat.attach(id.clone(), device.clone());
    let (_clipboard, mut clips) = clipboard.attach(id.clone(), device.clone());
    let (_notification, mut notices) = notifications.attach_experience(id.clone(), device.clone(), true);
    let mut heartbeat = tokio::time::interval(Duration::from_secs(10));
    heartbeat.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);

    loop {
        {
            let state = shared.lock().map_err(|_| "状态不可用")?;
            if state.fault.is_some() || !state.trust.contains(&device) || !state.sessions.contains_key(&id) {
                let _ = connection.send(crate::mesh_crypto::CLOSE);
                return Ok(());
            }
        }
        let message = tokio::select! {
            _ = changes.changed() => continue,
            text = connection.input.recv() => {
                let Some(Message::Text(text)) = text else { return Ok(()) };
                let state = shared.lock().map_err(|_| "状态不可用")?;
                if state.fault.is_some() || !state.trust.contains(&device) || !state.sessions.contains_key(&id) { return Ok(()); }
                if crate::chat::handles(&text) { chat.route(&id, &text)?; }
                else if crate::clipboard::handles(&text) { clipboard.route(&id, &text)?; }
                else if crate::notifications::handles(&text) { notifications.route(&id, &text)?; }
                continue;
            },
            Some(message) = chats.recv() => message,
            Some(message) = clips.recv() => {
                if !clipboard.allows_output(&id, &message) { continue; }
                message
            }
            Some(message) = notices.recv() => {
                if !notifications.allows_output(&id, &message) { continue; }
                message
            }
            _ = heartbeat.tick() => {
                if !connection.alive() || !mesh.connected() { return Ok(()); }
                Message::Text(crate::mesh_crypto::HEARTBEAT.into())
            },
        };
        let state = shared.lock().map_err(|_| "状态不可用")?;
        if state.fault.is_some() || !state.trust.contains(&device) || !state.sessions.contains_key(&id) { return Ok(()); }
        if let Message::Text(text) = message { connection.send(&text)?; }
    }
}

async fn relay_session<S: tokio::io::AsyncRead + tokio::io::AsyncWrite + Unpin>(
    mut socket: tokio_tungstenite::WebSocketStream<S>,
    mesh: Arc<crate::mesh_relay::Relay>,
    shared: Arc<Mutex<Shared>>,
    changes: watch::Sender<u64>,
    local: String,
    peer: String,
    session: String,
    mut output: tokio::sync::mpsc::Receiver<Message>,
) -> Result<(), String> {
    let public=mesh.group_endpoints.public_key();
    let mut advertise=tokio::time::interval(Duration::from_secs(4));
    advertise.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Skip);
    loop {
        if !mesh.active(&peer, &session) { return Ok(()); }
        let message = tokio::select! {
            _=advertise.tick()=>{
                if let Some(key)=public.as_deref(){
                    let name=shared.lock().map_err(|_|"状态不可用")?.own_name.borrow().clone();
                    mesh.advertise(&local,&peer,key,&name);
                    for dest in mesh.new_desktops(&local){
                        let _=mesh.group_endpoints.dial(&mesh,&local,&dest);
                        let _=mesh.audio_endpoints.dial(&mesh,&local,&dest);
                    }
                }
                continue
            }
            message = output.recv() => match message {
                Some(frame) => frame,
                None => return Ok(()),
            },
            next = timeout(Duration::from_secs(45), socket.next()) => match next {
                Ok(Some(Ok(Message::Binary(bytes)))) => {
                    if let Some((origin, body)) = mesh.receive(&local, &peer, &session, &bytes)? {
                        accept_mesh_record(&mesh, &shared, &changes, &local, &origin, &body);
                    }
                    continue;
                }
                Ok(Some(Ok(Message::Ping(bytes)))) => Message::Pong(bytes),
                Ok(Some(Ok(Message::Pong(_)))) => continue,
                Ok(Some(Ok(Message::Close(_)))) | Ok(None) => return Ok(()),
                _ => return Err("中继连接已结束或收到无效消息".into()),
            },
        };
        if !mesh.active(&peer, &session) { return Ok(()); }
        timeout(Duration::from_secs(3), socket.send(message)).await
            .map_err(|_| "中继发送超时")?.map_err(|_| "中继发送失败")?;
    }
}

enum WriterControl {
    Pong(tokio_tungstenite::tungstenite::Bytes),
    Revoked(tokio::sync::oneshot::Sender<Result<(),String>>),
}
async fn bounded_send<W: futures_util::Sink<Message,Error=tokio_tungstenite::tungstenite::Error>+Unpin>(sink:&mut W,message:Message)->Result<(),String>{
    timeout(Duration::from_secs(15),sink.send(message)).await.map_err(|_|"通道写入超时，请重新连接")?.map_err(|_|"连接中断".into())
}
