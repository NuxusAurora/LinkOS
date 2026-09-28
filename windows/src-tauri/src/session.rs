use crate::{identity::Identity, session_protocol::{self as protocol, Auth, PairingQr}, trust::{TrustStore, TrustedDevice}};
use futures_util::{SinkExt, StreamExt};
use serde::Serialize;
use std::{collections::BTreeMap, net::Ipv4Addr, path::PathBuf, sync::{Arc, Mutex}, time::{Duration, Instant, SystemTime, UNIX_EPOCH}};
use tokio::{net::{TcpListener, TcpStream}, sync::{watch, Semaphore}, task::{JoinHandle, JoinSet}, time::timeout};
use tokio_rustls::TlsAcceptor;
use tokio_tungstenite::{accept_hdr_async_with_config, tungstenite::{handshake::server::{Request, Response, ErrorResponse}, protocol::{Message, WebSocketConfig}}};

#[cfg(test)]
#[path = "session_tests.rs"]
mod tests;

pub fn now() -> u64 { SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_secs() }
pub fn addresses() -> Vec<String> {
    let mut ips: Vec<String> = if_addrs::get_if_addrs().unwrap_or_default().into_iter().filter_map(|v| match v.ip() {
        std::net::IpAddr::V4(ip) if !ip.is_loopback() && !ip.is_link_local() && !ip.is_unspecified() => Some(ip.to_string()), _ => None
    }).collect();
    ips.sort(); ips.dedup(); ips
}
struct Ticket { qr: PairingQr, deadline: Instant }
struct Shared {
    trust: TrustStore,
    ticket: Option<Ticket>,
    sessions: BTreeMap<String, String>,
    fault: Option<String>,
    files: Arc<crate::transfer::Hub>,
    chat: Arc<crate::chat::Hub>,
}
impl Shared {
    fn authorize(&mut self, auth: &Auth, id: String, at: Instant) -> Result<(), String> {
        if self.fault.is_some() { return Err("信任存储不可用".into()); }
        if auth.mode == "pair" {
            let ticket = self.ticket.as_ref().ok_or("二维码已失效，请重新生成")?;
            if at >= ticket.deadline || now() >= ticket.qr.expires || auth.token != ticket.qr.token { return Err("二维码已过期或令牌错误".into()); }
            // Invalidate before I/O: failed persistence must never permit token reuse.
            self.ticket = None;
        } else if !self.trust.contains(&id) { return Err("设备未绑定或已撤销".into()); }
        let permissions=self.trust.permissions(&id);
        let result = self.trust.save(TrustedDevice { device_id: id, device_name: auth.name.clone(), public_key: auth.public_key.clone(), last_seen: now(), permissions });
        if let Err(e) = &result { self.fault = Some(e.clone()); }
        result
    }
    fn revoke(&mut self, id: &str) -> Result<(), String> {
        self.files.close_device(id);
        self.chat.revoke(id);
        self.ticket = None;
        self.sessions.retain(|_, device| device != id);
        let result = self.trust.remove(id);
        if let Err(e) = &result { self.fault = Some(e.clone()); }
        result
    }
}
#[derive(Serialize)]
pub struct DeviceSnapshot { #[serde(flatten)] device: TrustedDevice, connected: bool }
#[derive(Serialize)]
pub struct Snapshot {
    running: bool, server_id: String, endpoint: String, addresses: Vec<String>,
    devices: Vec<DeviceSnapshot>, detail: String, qr_expires: Option<u64>,
}
#[derive(Serialize)]
pub struct QrDisplay { svg: String, expires: u64 }
pub struct SessionService {
    pub files: Arc<crate::transfer::Hub>,
    pub chat: Arc<crate::chat::Hub>,
    dir: PathBuf,
    shared: Option<Arc<Mutex<Shared>>>,
    identity: String,
    endpoint: String,
    cancel: Option<watch::Sender<bool>>,
    changes: watch::Sender<u64>,
    task: Option<JoinHandle<()>>,
    bluetooth:Option<crate::rfcomm::Listener>,
    error: Option<String>,
}
impl SessionService {
    #[cfg(test)]
    pub fn new(dir: PathBuf) -> Self {
        let received=dir.join("Received");Self::with_received_dir(dir,received)
    }
    pub fn with_received_dir(dir:PathBuf,received:PathBuf)->Self {
        Self { files:crate::transfer::Hub::new(dir.clone(),received),chat:Arc::new(crate::chat::Hub::default()),dir, shared: None, identity: String::new(), endpoint: String::new(), cancel: None, changes: watch::channel(0).0, task: None,bluetooth:None, error: None }
    }
    pub fn snapshot(&self) -> Snapshot {
        let mut devices = vec![]; let mut qr_expires = None;
        let running = self.task.as_ref().is_some_and(|t| !t.is_finished());
        let mut detail = self.error.clone().unwrap_or_else(|| if running { if self.endpoint.starts_with("bt://"){"仅蓝牙服务已开启；等待手机连接".into()}else{"局域网服务已开启；等待扫码或可信设备连接".into()} } else { "连接服务已停止".into() });
        if let Some(shared) = &self.shared { if let Ok(s) = shared.lock() {
            devices = s.trust.list().into_iter().map(|device| DeviceSnapshot { connected: running && s.sessions.values().any(|id| *id == device.device_id), device }).collect();
            qr_expires = s.ticket.as_ref().filter(|t| Instant::now() < t.deadline && now() < t.qr.expires).map(|t| t.qr.expires);
            if let Some(e) = &s.fault { detail = e.clone(); }
        }}
        Snapshot { running, server_id: self.identity.clone(), endpoint: self.endpoint.clone(), addresses: addresses(), devices, detail, qr_expires }
    }
    pub async fn start(&mut self, ip: String) -> Result<Snapshot, String> {
        self.files.load()?;
        if self.task.is_some() { return Err("请先停止已有服务".into()); }
        if !addresses().contains(&ip) && ip != "127.0.0.1" { return Err("请选择本机局域网 IPv4 地址".into()); }
        let parsed: Ipv4Addr = ip.parse().map_err(|_| "地址无效")?;
        let identity = Identity::load(&self.dir, vec![ip.clone()])?;
        let trust = TrustStore::open(self.dir.join("trusted_devices.json"))?;
        let listener = TcpListener::bind((parsed, 53317)).await.map_err(|_| "无法监听端口 53317，请检查占用")?;
        let shared = Arc::new(Mutex::new(Shared { trust, ticket: None, sessions: BTreeMap::new(), fault: None,files:self.files.clone(),chat:self.chat.clone() }));
        let (cancel, receiver) = watch::channel(false);
        self.identity = identity.id.clone(); self.endpoint = format!("wss://{ip}:53317/linkos"); self.error = None;
        self.task = Some(tokio::spawn(serve(listener, TlsAcceptor::from(identity.config), identity.id, shared.clone(), receiver, self.changes.clone())));
        self.shared = Some(shared); self.cancel = Some(cancel);
        Ok(self.snapshot())
    }
    pub async fn start_bluetooth(&mut self)->Result<Snapshot,String>{
        self.files.load()?;if self.task.is_some(){return Err("请先停止已有服务".into())}
        let identity=Identity::load(&self.dir,vec!["127.0.0.1".into()])?;let trust=TrustStore::open(self.dir.join("trusted_devices.json"))?;
        let (listener,receiver,endpoint)=crate::rfcomm::Listener::start().await?;
        let shared=Arc::new(Mutex::new(Shared{trust,ticket:None,sessions:BTreeMap::new(),fault:None,files:self.files.clone(),chat:self.chat.clone()}));
        let(cancel,stop)=watch::channel(false);self.identity=identity.id.clone();self.endpoint=endpoint;self.error=None;
        self.task=Some(tokio::spawn(serve_bluetooth(receiver,TlsAcceptor::from(identity.config),identity.id,shared.clone(),stop,self.changes.clone())));
        self.shared=Some(shared);self.cancel=Some(cancel);self.bluetooth=Some(listener);Ok(self.snapshot())
    }
    pub fn qr(&mut self, name: String) -> Result<QrDisplay, String> {
        if !protocol::valid_name(&name) { return Err("设备名称需为 1–64 UTF-8 字节且不含控制字符".into()); }
        if !self.task.as_ref().is_some_and(|t| !t.is_finished()) { return Err("请先开启局域网服务".into()); }
        let qr = PairingQr { v: 1, name, server_id: self.identity.clone(), endpoint: self.endpoint.clone(), token: protocol::random()?, expires: now() + protocol::QR_TTL };
        qr.validate(now())?;
        let text = serde_json::to_string(&qr).map_err(|_| "二维码编码失败")?;
        let svg = qrcode::QrCode::new(text.as_bytes()).map_err(|_| "二维码生成失败")?.render::<qrcode::render::svg::Color>().min_dimensions(320,320).build();
        let expires = qr.expires;
        let mut shared = self.shared.as_ref().ok_or("服务已停止")?.lock().map_err(|_| "状态不可用")?;
        if shared.fault.is_some() { return Err("信任存储不可用".into()); }
        shared.ticket = Some(Ticket { qr, deadline: Instant::now() + Duration::from_secs(protocol::QR_TTL) });
        Ok(QrDisplay { svg, expires })
    }
    pub fn revoke(&mut self, id: String) -> Result<Snapshot, String> {
        let result = self.shared.as_ref().ok_or("请先开启服务以读取可信记录")?.lock().map_err(|_| "状态不可用")?.revoke(&id);
        self.changes.send_modify(|v| *v = v.wrapping_add(1));
        result?; Ok(self.snapshot())
    }
    pub fn file_permission(&mut self,id:String,enabled:bool)->Result<Snapshot,String> {
        let mut s=self.shared.as_ref().ok_or("请先开启服务")?.lock().map_err(|_|"状态不可用")?;
        if s.fault.is_some() {return Err("信任存储不可用".into());}
        s.trust.auto_receive(&id,enabled)?;s.files.auto_receive(&id,enabled);drop(s);Ok(self.snapshot())
    }
    pub async fn stop(&mut self) -> Snapshot {
        self.bluetooth.take();
        if let Some(cancel) = self.cancel.take() { let _ = cancel.send(true); }
        if let Some(task) = self.task.take() { let _ = task.await; }
        if let Some(shared) = &self.shared { if let Ok(mut s) = shared.lock() { s.ticket = None; s.sessions.clear(); } }
        self.snapshot()
    }
}
impl Drop for SessionService { fn drop(&mut self) { if let Some(c) = &self.cancel { let _ = c.send(true); } } }

async fn serve(listener: TcpListener, tls: TlsAcceptor, server_id: String, shared: Arc<Mutex<Shared>>, mut cancel: watch::Receiver<bool>, changes: watch::Sender<u64>) {
    let slots = Arc::new(Semaphore::new(16)); let mut tasks = JoinSet::new();
    loop {
        tokio::select! {
            biased;
            _ = cancel.changed() => break,
            Some(_) = tasks.join_next(), if !tasks.is_empty() => {},
            accepted = listener.accept() => {
                let Ok((socket, _)) = accepted else { break };
                if let Ok(slot) = slots.clone().try_acquire_owned() {
                    let tls = tls.clone(); let id = server_id.clone(); let shared = shared.clone(); let changes = changes.clone();
                    tasks.spawn(async move { let _slot = slot; let _ = connection(socket, tls, id, shared, changes).await; });
                }
                // Global admission rate cap, including unauthenticated peers.
                tokio::select! { _ = cancel.changed() => break, _ = tokio::time::sleep(Duration::from_millis(100)) => {} }
            }
        }
    }
    tasks.abort_all(); while tasks.join_next().await.is_some() {}
    if let Ok(mut s) = shared.lock() { s.sessions.clear(); s.ticket = None; }
}
struct Active { shared: Arc<Mutex<Shared>>, session_id: String }
impl Drop for Active { fn drop(&mut self) { if let Ok(mut s) = self.shared.lock() { s.sessions.remove(&self.session_id); } } }

async fn connection(socket: TcpStream, tls: TlsAcceptor, server_id: String, shared: Arc<Mutex<Shared>>, changes: watch::Sender<u64>) -> Result<(), String> {
    let ws=timeout(Duration::from_secs(15),async {
        let stream = tls.accept(socket).await.map_err(|_| "TLS 认证失败")?;
        let config = WebSocketConfig::default().max_message_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER)).max_frame_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER));
        let ws = accept_hdr_async_with_config(stream, |req: &Request, response: Response| -> Result<Response, ErrorResponse> {
            if req.uri().path_and_query().map(|p| p.as_str()) != Some("/linkos") || req.headers().contains_key("origin") {
                return Err(tokio_tungstenite::tungstenite::http::Response::builder().status(403).body(Some("Forbidden".into())).unwrap());
            }
            Ok(response)
        }, Some(config)).await.map_err(|_| "WebSocket 握手失败")?;
        Ok::<_,String>(ws)
    }).await.map_err(|_|"握手超时")??;
    authenticated(ws,server_id,shared,changes).await
}
async fn serve_bluetooth(mut receiver:tokio::sync::mpsc::Receiver<windows::Networking::Sockets::StreamSocket>,tls:TlsAcceptor,server_id:String,shared:Arc<Mutex<Shared>>,mut cancel:watch::Receiver<bool>,changes:watch::Sender<u64>){
    let mut tasks=JoinSet::new();let slots=Arc::new(Semaphore::new(16));
    loop{tokio::select!{biased;
        _=cancel.changed()=>break,
        Some(_)=tasks.join_next(),if !tasks.is_empty()=>{},
        socket=receiver.recv()=>{let Some(socket)=socket else{break};let Ok(slot)=slots.clone().try_acquire_owned() else{let _=socket.Close();continue};
            let tls=tls.clone();let server=server_id.clone();let shared=shared.clone();let changes=changes.clone();
            tasks.spawn(async move{let _slot=slot;let run=async{
                let(stream,_bridge)=crate::rfcomm::bridge(socket)?;
                let stream=timeout(Duration::from_secs(15),tls.accept(stream)).await.map_err(|_|"蓝牙 TLS 超时")?.map_err(|_|"蓝牙 TLS 失败")?;
                let config=WebSocketConfig::default().max_message_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER)).max_frame_size(Some(crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER));
                let ws=tokio_tungstenite::WebSocketStream::from_raw_socket(stream,tokio_tungstenite::tungstenite::protocol::Role::Server,Some(config)).await;
                authenticated(ws,server,shared,changes).await
            };let _=run.await;});
            tokio::select!{_=cancel.changed()=>break,_=tokio::time::sleep(Duration::from_millis(100))=>{}}
        }
    }}tasks.abort_all();while tasks.join_next().await.is_some(){}if let Ok(mut s)=shared.lock(){s.sessions.clear();s.ticket=None;}
}
async fn authenticated<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(mut ws:tokio_tungstenite::WebSocketStream<S>,server_id:String,shared:Arc<Mutex<Shared>>,changes:watch::Sender<u64>)->Result<(),String>{
    let mut changed=changes.subscribe();
    let (id,session_id)=timeout(Duration::from_secs(15),async{
        let challenge = protocol::random()?;
        ws.send(Message::Text(serde_json::json!({"v":1,"type":"challenge","server_id":server_id,"challenge":challenge}).to_string().into())).await.map_err(|_| "连接中断")?;
        let text = match ws.next().await { Some(Ok(Message::Text(t))) => t, _ => return Err("缺少认证消息".into()) };
        if text.len()>protocol::MAX_MESSAGE {return Err("认证消息过大".into());}
        let auth: Auth = serde_json::from_str(&text).map_err(|_| "认证格式错误")?;
        let id = protocol::verify(&server_id, &challenge, &auth)?;
        let session_id = protocol::random()?;
        {
            let mut s = shared.lock().map_err(|_| "状态不可用")?;
            if let Err(error) = s.authorize(&auth, id.clone(), Instant::now()) {
                if s.fault.is_some() { changes.send_modify(|v| *v = v.wrapping_add(1)); }
                return Err(error);
            }
            s.sessions.insert(session_id.clone(), id.clone());
        }
        Ok::<_, String>((id, session_id))
    }).await.map_err(|_| "认证超时")??;
    let _active = Active { shared: shared.clone(), session_id: session_id.clone() };
    let files=shared.lock().map_err(|_|"状态不可用")?.files.clone();
    let (name,auto_receive)={let s=shared.lock().map_err(|_|"状态不可用")?;(s.trust.list().into_iter().find(|d|d.device_id==id).ok_or("设备已撤销")?.device_name,s.trust.receives_automatically(&id))};
    let (_files_guard,mut output)=files.attach(session_id.clone(),id.clone(),name,auto_receive);
    let chat=shared.lock().map_err(|_|"状态不可用")?.chat.clone();
    let (_chat_guard,mut chat_output)=chat.attach(session_id.clone(),id.clone());
    ws.send(Message::Text(serde_json::json!({"v":1,"type":"ready","server_id":server_id,"session_id":session_id}).to_string().into())).await.map_err(|_| "连接中断")?;
    loop {
        {
            let s = shared.lock().map_err(|_| "状态不可用")?;
            if s.fault.is_some() || !s.trust.contains(&id) || !s.sessions.contains_key(&session_id) { break; }
        }
        tokio::select! {
            biased;
            _ = changed.changed() => {},
            Some(message)=chat_output.recv()=> {
                {let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some() || !s.sessions.contains_key(&session_id) {break;}}
                ws.send(message).await.map_err(|_|"聊天连接已断开")?;
            },
            Some(message)=output.recv()=> {
                {let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some() || !s.sessions.contains_key(&session_id) {break;}}
                ws.send(message).await.map_err(|_|"文件连接已断开")?;
            },
            message = timeout(Duration::from_secs(45), ws.next()) => match message {
                Ok(Some(Ok(Message::Ping(data)))) => { ws.send(Message::Pong(data)).await.map_err(|_| "连接中断")?; },
                Ok(Some(Ok(Message::Text(text)))) if text.as_str() == "{\"type\":\"revoke\"}" => {
                    let result = {
                        let mut s = shared.lock().map_err(|_| "状态不可用")?;
                        if !s.sessions.contains_key(&session_id) { break; }
                        s.revoke(&id)
                    };
                    changes.send_modify(|v| *v = v.wrapping_add(1)); result?;
                    ws.send(Message::Text("{\"type\":\"revoked\"}".into())).await.map_err(|_| "连接中断")?;
                    break;
                },
                Ok(Some(Ok(message @ (Message::Text(_) | Message::Binary(_)))))=> {
                    {let s=shared.lock().map_err(|_|"状态不可用")?;if s.fault.is_some() || !s.sessions.contains_key(&session_id) {break;}}
                    if let Message::Text(text)=&message {if crate::chat::handles(text) {chat.route(&session_id,text)?;continue;}}
                    files.route(&session_id,message)?;
                },
                _ => break,
            }
        }
    }
    let _ = timeout(Duration::from_secs(1), ws.close(None)).await;
    Ok(())
}
