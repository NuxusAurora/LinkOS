//! Direct Windows peers. Only file frames travel on this path. Never attach mobile capabilities.
use super::*;
use crate::{desktop_control::Sessions, pairing_key};
use p256::{
    ecdsa::{signature::Signer, Signature},
    pkcs8::EncodePublicKey,
};
use rustls::{
    client::danger::{HandshakeSignatureValid, ServerCertVerified, ServerCertVerifier},
    pki_types::{CertificateDer, ServerName, UnixTime},
    DigitallySignedStruct, SignatureScheme,
};
use serde::Deserialize;
use tokio::{
    io::{AsyncRead, AsyncWrite},
    sync::oneshot,
};
use tokio_tungstenite::WebSocketStream;

#[derive(Deserialize)]
#[serde(tag = "action", rename_all = "snake_case", deny_unknown_fields)]
pub(crate) enum Request {
    Pair { address: Ipv4Addr, code: String },
    Connect { device: String, address: Ipv4Addr },
}
// Keep pairing codes out of command diagnostics.
impl std::fmt::Debug for Request {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("DesktopPeer")
    }
}

pub(crate) async fn connect(state: &Sessions, request: Request) -> Result<Snapshot, String> {
    let result = state
        .lock()
        .await
        .begin_pc(request, pairing_key::PORT, 53317)?;
    result.await.map_err(|_| "连接已停止")??;
    Ok(state.lock().await.snapshot())
}

struct Dial {
    ip: Ipv4Addr,
    code: Option<Zeroizing<String>>,
    pin: String,
    identity: Identity,
    shared: Arc<Mutex<Shared>>,
    changes: watch::Sender<u64>,
}

impl SessionService {
    pub(crate) fn is_pc(&self, id: &str) -> bool {
        self.shared
            .as_ref()
            .and_then(|shared| shared.lock().ok())
            .is_some_and(|s| s.trust.contains(id) && !s.trust.mobile(id))
    }
    pub(crate) fn pc_invite(&mut self) -> Result<serde_json::Value, String> {
        let address = self
            .snapshot()
            .wifi_endpoint
            .strip_prefix("wss://")
            .and_then(|v| v.split_once(':'))
            .and_then(|(ip, _)| ip.parse::<Ipv4Addr>().ok())
            .ok_or("请先开启 Wi-Fi 连接")?;
        let qr = self.qr(crate::device_name::load(&self.dir)?)?;
        Ok(serde_json::json!({"address":address,"code":qr.key,"expires":qr.expires}))
    }
    fn begin_pc(
        &mut self,
        request: Request,
        key_port: u16,
        port: u16,
    ) -> Result<oneshot::Receiver<Result<(), String>>, String> {
        let wifi = self
            .wifi_task
            .as_ref()
            .filter(|t| t.running())
            .ok_or("请先开启 Wi-Fi 连接")?;
        let testing = wifi.endpoint.starts_with("wss://127.0.0.1:");
        let shared = self.shared.as_ref().ok_or("请先开启连接")?.clone();
        let (ip, code, pin) = match request {
            Request::Pair { address, code } => (
                address,
                Some(Zeroizing::new(pairing_key::normalize(&code)?)),
                String::new(),
            ),
            Request::Connect { device, address } => {
                let s = shared.lock().map_err(|_| "状态不可用")?;
                if !s.trust.contains(&device) || s.trust.mobile(&device) {
                    return Err("请先绑定这台电脑".into());
                }
                if s.sessions.values().any(|p| p.id == device) {
                    return Err("电脑已连接".into());
                }
                (address, None, device)
            }
        };
        if testing != ip.is_loopback()
            || ip.is_unspecified()
            || ip.is_broadcast()
            || ip.is_multicast()
            || (!testing
                && (addresses().contains(&ip.to_string())
                    || !lan_peer_allowed(Ipv4Addr::UNSPECIFIED, ip)))
        {
            return Err("请输入同一局域网内另一台电脑的 IPv4 地址".into());
        }
        while self.pc_dials.try_join_next().is_some() {}
        if self.pc_dials.len() >= 8 {
            return Err("电脑连接数已达上限".into());
        }
        let identity = Identity::load(&self.dir, vec![])?;
        if identity.id != self.identity {
            return Err("本机身份已变化".into());
        }
        let dial = Dial {
            ip,
            code,
            pin,
            identity,
            shared,
            changes: self.changes.clone(),
        };
        let (tx, rx) = oneshot::channel();
        self.pc_dials.spawn(async move {
            match timeout(Duration::from_secs(15), dial.open(key_port, port)).await {
                Ok(Ok((ws, link))) => {
                    if tx.send(Ok(())).is_ok() {
                        let _ = link.run(ws).await;
                    }
                }
                Ok(Err(e)) => {
                    let _ = tx.send(Err(e));
                }
                Err(_) => {
                    let _ = tx.send(Err("连接超时，请检查对方地址和防火墙".into()));
                }
            }
        });
        Ok(rx)
    }
}

async fn exchange(socket: &UdpSocket, request: String) -> Result<String, String> {
    let mut buf = [0; pairing_key::LIMIT + 1];
    for _ in 0..2 {
        socket
            .send(request.as_bytes())
            .await
            .map_err(|_| "发送配对请求失败")?;
        if let Ok(Ok(n)) = timeout(Duration::from_secs(2), socket.recv(&mut buf)).await {
            if n > pairing_key::LIMIT {
                return Err("配对应答过大".into());
            }
            return String::from_utf8(buf[..n].to_vec()).map_err(|_| "配对应答无效".into());
        }
    }
    Err("没有收到邀请，请检查地址并在对方电脑重新生成配对码".into())
}

// Authenticate possession of the pinned identity key via rustls CertificateVerify.
// The LAN address is only a routing hint, never an identity.
#[derive(Debug)]
struct Pin(String);
fn public(cert: &CertificateDer<'_>) -> Result<Vec<u8>, rustls::Error> {
    Ok(rustls::server::ParsedCertificate::try_from(cert)?
        .subject_public_key_info()
        .as_ref()
        .to_vec())
}
impl ServerCertVerifier for Pin {
    fn verify_server_cert(
        &self,
        cert: &CertificateDer<'_>,
        chain: &[CertificateDer<'_>],
        _: &ServerName<'_>,
        _: &[u8],
        _: UnixTime,
    ) -> Result<ServerCertVerified, rustls::Error> {
        if !chain.is_empty() || protocol::fingerprint(&public(cert)?) != self.0 {
            return Err(rustls::Error::General("电脑身份不符".into()));
        }
        Ok(ServerCertVerified::assertion())
    }
    fn verify_tls12_signature(
        &self,
        _: &[u8],
        _: &CertificateDer<'_>,
        _: &DigitallySignedStruct,
    ) -> Result<HandshakeSignatureValid, rustls::Error> {
        Err(rustls::Error::General("需要 TLS 1.3".into()))
    }
    fn verify_tls13_signature(
        &self,
        msg: &[u8],
        cert: &CertificateDer<'_>,
        sig: &DigitallySignedStruct,
    ) -> Result<HandshakeSignatureValid, rustls::Error> {
        rustls::crypto::verify_tls13_signature(
            msg,
            cert,
            sig,
            &rustls::crypto::ring::default_provider().signature_verification_algorithms,
        )
    }
    fn supported_verify_schemes(&self) -> Vec<SignatureScheme> {
        vec![SignatureScheme::ECDSA_NISTP256_SHA256]
    }
}

#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct Hello {
    challenge: String,
    name: String,
}

async fn read<S: AsyncRead + AsyncWrite + Unpin, T: serde::de::DeserializeOwned>(
    ws: &mut WebSocketStream<S>,
) -> Result<T, String> {
    match ws.next().await {
        Some(Ok(Message::Text(t))) if t.len() <= protocol::MAX_MESSAGE => {
            serde_json::from_str(&t).map_err(|_| "电脑认证格式无效".into())
        }
        _ => Err("对方未接受连接，请确认双方版本和绑定".into()),
    }
}
async fn send<S: AsyncRead + AsyncWrite + Unpin>(
    ws: &mut WebSocketStream<S>,
    value: impl Serialize,
) -> Result<(), String> {
    bounded_send(
        ws,
        Message::Text(
            serde_json::to_string(&value)
                .map_err(|_| "认证编码失败")?
                .into(),
        ),
    )
    .await
}
fn domain(pin: &str) -> String {
    format!("pc/v1/{pin}")
}

impl Dial {
    async fn open(
        mut self,
        key_port: u16,
        port: u16,
    ) -> Result<
        (
            WebSocketStream<tokio_rustls::client::TlsStream<TcpStream>>,
            Link,
        ),
        String,
    > {
        let token = if let Some(code) = self.code.take() {
            let socket = UdpSocket::bind((Ipv4Addr::UNSPECIFIED, 0))
                .await
                .map_err(|_| "无法启动配对")?;
            socket
                .connect((self.ip, key_port))
                .await
                .map_err(|_| "地址不可达")?;
            let (client, start) = pairing_key::Initiator::start(&code)?;
            let (confirmed, finish) = client.confirm(&exchange(&socket, start).await?)?;
            let qr = confirmed.open(&exchange(&socket, finish).await?)?;
            qr.validate(now())?;
            if !qr.endpoint.starts_with("wss://") {
                return Err("请在对方电脑开启 Wi-Fi 后重新配对".into());
            }
            self.pin = qr.server_id;
            qr.token
        } else {
            String::new()
        };
        if self.pin == self.identity.id {
            return Err("不能连接本机".into());
        }
        let tcp = TcpStream::connect((self.ip, port))
            .await
            .map_err(|_| "连接失败，请检查对方地址和 Wi-Fi 服务")?;
        let config = rustls::ClientConfig::builder_with_provider(Arc::new(
            rustls::crypto::ring::default_provider(),
        ))
        .with_protocol_versions(&[&rustls::version::TLS13])
        .map_err(|_| "TLS 初始化失败")?
        .dangerous()
        .with_custom_certificate_verifier(Arc::new(Pin(self.pin.clone())))
        .with_no_client_auth();
        let stream = tokio_rustls::TlsConnector::from(Arc::new(config))
            .connect(ServerName::IpAddress(self.ip.into()), tcp)
            .await
            .map_err(|_| "无法验证对方电脑身份")?;
        let cert = stream
            .get_ref()
            .1
            .peer_certificates()
            .and_then(|v| v.first())
            .ok_or("缺少身份证书")?;
        let key = protocol::b64(&public(cert).map_err(|_| "证书无效")?);
        let limit = crate::transfer_protocol::CHUNK + crate::transfer_protocol::HEADER;
        let config = WebSocketConfig::default()
            .max_message_size(Some(limit))
            .max_frame_size(Some(limit));
        let (mut ws, _) = tokio_tungstenite::client_async_with_config(
            format!("wss://{}:{port}/linkos/pc", self.ip),
            stream,
            Some(config),
        )
        .await
        .map_err(|_| "请确认对方版本支持电脑互传")?;
        let hello: Hello = read(&mut ws).await?;
        if !protocol::valid_name(&hello.name) || protocol::decode(&hello.challenge)?.len() != 32 {
            return Err("无效的电脑认证请求".into());
        }
        let own_key = self
            .identity
            .signer
            .verifying_key()
            .to_public_key_der()
            .map_err(|_| "本机身份无效")?;
        let pair = !token.is_empty();
        let name = self
            .shared
            .lock()
            .map_err(|_| "状态不可用")?
            .own_name
            .borrow()
            .clone();
        let mut auth = Auth {
            v: 1,
            mode: if pair { "pair" } else { "resume" }.into(),
            token,
            name,
            public_key: protocol::b64(own_key.as_bytes()),
            signature: String::new(),
        };
        let signature: Signature = self.identity.signer.sign(&protocol::transcript(
            &domain(&self.pin),
            &hello.challenge,
            &auth,
        ));
        auth.signature = protocol::b64(signature.to_der().as_bytes());
        send(&mut ws, auth).await?;
        if read::<_, String>(&mut ws).await? != "pc_ready" {
            return Err("对方未就绪".into());
        }
        let link = Link::attach(
            self.shared,
            self.changes,
            self.pin,
            self.ip,
            hello.name,
            key,
            pair,
            None,
        )?;
        Ok((ws, link))
    }
}

pub(super) async fn accept<S: AsyncRead + AsyncWrite + Unpin>(
    mut ws: WebSocketStream<S>,
    pin: String,
    ip: Ipv4Addr,
    shared: Arc<Mutex<Shared>>,
    changes: watch::Sender<u64>,
) -> Result<(), String> {
    let link = timeout(Duration::from_secs(15), async {
        let hello = Hello {
            challenge: protocol::random()?,
            name: shared
                .lock()
                .map_err(|_| "状态不可用")?
                .own_name
                .borrow()
                .clone(),
        };
        send(&mut ws, &hello).await?;
        let auth: Auth = read(&mut ws).await?;
        let id = protocol::verify(&domain(&pin), &hello.challenge, &auth)?;
        if id == pin {
            return Err("不能绑定本机".to_string());
        }
        let pairing = auth.mode == "pair";
        let link = Link::attach(
            shared,
            changes,
            id,
            ip,
            auth.name,
            auth.public_key,
            pairing,
            pairing.then_some(auth.token),
        )?;
        send(&mut ws, "pc_ready").await?;
        Ok(link)
    })
    .await
    .map_err(|_| "认证超时")??;
    link.run(ws).await
}

struct Link {
    active: Active,
    changes: watch::Receiver<u64>,
    files: Arc<crate::transfer::Hub>,
    _guard: crate::transfer::Guard,
    output: tokio::sync::mpsc::Receiver<Message>,
}

impl Link {
    fn attach(
        shared: Arc<Mutex<Shared>>,
        changes: watch::Sender<u64>,
        id: String,
        ip: Ipv4Addr,
        name: String,
        key: String,
        pair: bool,
        incoming_token: Option<String>,
    ) -> Result<Self, String> {
        let session = protocol::random()?;
        let (ended, finished) = watch::channel(false);
        let mut s = shared.lock().map_err(|_| "状态不可用")?;
        if s.fault.is_some()
            || s.trust.mobile(&id)
            || (!pair && !s.trust.contains(&id))
            || protocol::fingerprint(&protocol::public_key(&key)?) != id
        {
            return Err("电脑未绑定或已撤销".into());
        }
        if s.sessions.values().any(|p| p.id == id) {
            return Err("电脑已连接".into());
        }
        if let Some(token) = incoming_token {
            let ticket = s.ticket.as_ref().ok_or("邀请已失效")?;
            if !ticket.qr.endpoint.starts_with("wss://")
                || Instant::now() >= ticket.deadline
                || now() >= ticket.qr.expires
                || token != ticket.qr.token
            {
                return Err("邀请已过期或不匹配".into());
            }
            s.ticket = None;
        }
        let device = TrustedDevice {
            device_id: id.clone(),
            device_name: name.clone(),
            pc_address: Some(ip),
            public_key: key,
            last_seen: now(),
            permissions: s.trust.permissions(&id),
        };
        s.trust.save(device)?;
        let files = s.files.clone();
        let (guard, output) = files.attach_stream(
            session.clone(),
            id.clone(),
            name,
            s.trust.receives_automatically(&id),
            false,
            true,
            true,
        );
        s.sessions.insert(
            session.clone(),
            SessionPeer {
                speed: None,
                speed_detail: String::new(),
                id,
                transport: "Wi-Fi",
                ended: finished,
                route_switch: None,
            },
        );
        let changes = changes.subscribe();
        drop(s);
        Ok(Self {
            active: Active {
                shared,
                session_id: session,
                ended,
            },
            changes,
            files,
            _guard: guard,
            output,
        })
    }

    async fn run<S: AsyncRead + AsyncWrite + Unpin>(
        mut self,
        ws: WebSocketStream<S>,
    ) -> Result<(), String> {
        let (mut sink, mut source) = ws.split();
        let session = &self.active.session_id;
        let reader = async {
            loop {
                let message = timeout(Duration::from_secs(45), source.next())
                    .await
                    .map_err(|_| "电脑连接超时")?;
                match message {
                    Some(Ok(frame @ Message::Binary(_))) => {
                        self.files.route_wait(session, frame).await?
                    }
                    Some(Ok(Message::Text(text))) => {
                        let control = crate::transfer_protocol::Control::parse(&text)?;
                        if control.content().is_some() {
                            return Err("电脑仅支持普通文件".into());
                        }
                        self.files.route_wait(session, Message::Text(text)).await?;
                    }
                    Some(Ok(Message::Ping(_) | Message::Pong(_))) => {}
                    _ => return Ok(()),
                }
            }
        };
        let writer = async {
            let mut tick = tokio::time::interval(Duration::from_secs(10));
            tick.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
            loop {
                let frame = tokio::select! {
                    _=tick.tick()=>Message::Ping(Default::default()),
                    m=self.output.recv()=>match m {Some(frame)=>frame,None=>return Ok(())},
                };
                bounded_send(&mut sink, frame).await?;
            }
        };
        let revoke = async {
            while self.changes.changed().await.is_ok() {
                let state = self.active.shared.lock().map_err(|_| "状态不可用")?;
                if state.fault.is_some() || !state.sessions.contains_key(session) {
                    break;
                }
            }
            Ok(())
        };
        tokio::select! {biased; result=revoke=>result,result=reader=>result,result=writer=>result}
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    async fn start(root: &std::path::Path, name: &str) -> SessionService {
        let base = root.join(name);
        // Match runtime_config's test-instance boundary before opening a confined inbox.
        for folder in ["state", "received", "fixtures"] {
            std::fs::create_dir_all(base.join(folder)).unwrap();
        }
        let mut service = SessionService::isolated(base.join("state"), base.join("received"));
        service.start("127.0.0.1".into()).await.unwrap();
        service.set_name(name.into()).unwrap();
        service
    }
    async fn dial(
        client: &mut SessionService,
        server: &SessionService,
        request: Request,
    ) -> Result<(), String> {
        let port = server.snapshot().key_discovery_port.unwrap();
        client.begin_pc(request, port, server.port)?.await.unwrap()
    }
    async fn transfer(from: &SessionService, to: &SessionService, name: &str, size: usize) {
        let path = from.dir.parent().unwrap().join("fixtures").join(name);
        std::fs::create_dir_all(path.parent().unwrap()).unwrap();
        let data: Vec<u8> = (0..size).map(|i| (i % 239) as u8).collect();
        std::fs::write(&path, &data).unwrap();
        from.files.send_path(&to.identity, path).unwrap();
        timeout(Duration::from_secs(90), async {
            loop {
                let tasks = from.files.snapshot().tasks;
                if let Some(t) = tasks
                    .iter()
                    .find(|t| t.name == name && t.direction == "send")
                {
                    assert_ne!(
                        t.phase,
                        "failed",
                        "{} / {:?}",
                        t.detail,
                        to.files
                            .snapshot()
                            .tasks
                            .iter()
                            .map(|r| r.detail.clone())
                            .collect::<Vec<_>>()
                    );
                    if t.phase == "completed" {
                        break;
                    }
                }
                tokio::time::sleep(Duration::from_millis(20)).await;
            }
        })
        .await
        .unwrap();
        let saved = std::fs::read(to.dir.parent().unwrap().join("received").join(name)).unwrap();
        assert_eq!(protocol::fingerprint(&saved), protocol::fingerprint(&data));
    }
    fn resume(service: &SessionService) -> Request {
        Request::Connect {
            device: service.identity.clone(),
            address: Ipv4Addr::LOCALHOST,
        }
    }

    #[tokio::test(flavor = "multi_thread", worker_threads = 2)]
    async fn pc_pair_send_both_ways_restart_reverse_resume_and_revoke() {
        let dir = tempfile::tempdir().unwrap();
        let mut a = start(dir.path(), "甲").await;
        let mut b = start(dir.path(), "乙").await;
        let pair = |code: String| Request::Pair {
            address: Ipv4Addr::LOCALHOST,
            code,
        };
        let invite = b.pc_invite().unwrap();
        assert_eq!(invite["address"], "127.0.0.1");
        let code = invite["code"].as_str().unwrap().to_owned();
        let wrong = if code == "00000" { "00001" } else { "00000" };
        assert!(dial(&mut a, &b, pair(wrong.into()))
            .await
            .unwrap_err()
            .contains("配对码"));
        assert!(a.snapshot().devices.is_empty() && b.snapshot().devices.is_empty());
        dial(&mut a, &b, pair(code)).await.unwrap();
        assert!(b.snapshot().qr_expires.is_none());
        assert!(a.is_pc(&b.identity) && b.is_pc(&a.identity));
        assert!(a.clipboard_permission(b.identity.clone(), true).is_err());
        assert!(b.notification_permission(a.identity.clone(), true).is_err());
        assert!(a.chat.connected_peers().is_empty());
        assert!(a.request_route("蓝牙").is_ok());
        assert!(a.dir.join("trusted_computers.json").is_file());
        assert!(!a.dir.join("trusted_devices.json").exists());
        transfer(&a, &b, "大文件.bin", 100 * 1024 * 1024 + 17).await;
        transfer(&b, &a, "返回", 65537).await;
        b.file_permission(a.identity.clone(), false).unwrap();
        let source = a.dir.parent().unwrap().join("fixtures").join("不接收.bin");
        std::fs::write(&source, b"do not deliver").unwrap();
        a.files.send_path(&b.identity, source).unwrap();
        let offer = timeout(Duration::from_secs(5), async {
            loop {
                if let Some(t) = b
                    .files
                    .snapshot()
                    .tasks
                    .into_iter()
                    .find(|t| t.name == "不接收.bin" && t.phase == "offered")
                {
                    break t;
                }
                tokio::time::sleep(Duration::from_millis(20)).await;
            }
        })
        .await
        .unwrap();
        b.files
            .request(&a.identity, crate::transfer::Input::Reject(offer.id))
            .unwrap();
        timeout(Duration::from_secs(5), async {
            while !a
                .files
                .snapshot()
                .tasks
                .iter()
                .any(|t| t.name == "不接收.bin" && t.phase == "rejected")
            {
                tokio::time::sleep(Duration::from_millis(20)).await;
            }
        })
        .await
        .unwrap();
        assert!(!b
            .dir
            .parent()
            .unwrap()
            .join("received")
            .join("不接收.bin")
            .exists());
        a.stop().await;
        b.stop().await;
        drop(a);
        drop(b);
        let mut a = start(dir.path(), "甲").await;
        let mut b = start(dir.path(), "乙").await;
        assert!(!a.snapshot().devices[0].connected && !b.snapshot().devices[0].connected);
        let mut c = start(dir.path(), "丙").await;
        assert!(dial(&mut b, &c, resume(&a)).await.is_err());
        assert!(c.snapshot().devices.is_empty());
        dial(&mut b, &a, resume(&a)).await.unwrap();
        transfer(&b, &a, "重新连接.txt", 4097).await;
        a.revoke(b.identity.clone()).unwrap();
        timeout(Duration::from_secs(3), async {
            while b.snapshot().devices[0].connected {
                tokio::time::sleep(Duration::from_millis(20)).await
            }
        })
        .await
        .unwrap();
        assert!(dial(&mut b, &a, resume(&a)).await.is_err());
        assert!(a.snapshot().devices.is_empty());
        a.stop().await;
        b.stop().await;
        c.stop().await;
    }
}
