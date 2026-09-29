use super::*;
use p256::{ecdsa::{signature::Signer, Signature, SigningKey}, pkcs8::EncodePublicKey};
use rustls::pki_types::ServerName;
use tokio_rustls::TlsConnector;
use tokio_tungstenite::{client_async, WebSocketStream};

fn temp_dir(label: &str) -> PathBuf {
    let dir = std::env::temp_dir().join(format!("linkos-{label}-{}-{}", std::process::id(), now()));
    std::fs::create_dir_all(&dir).unwrap(); dir
}
fn auth(key: &SigningKey, server_id: &str, challenge: &str, token: &str) -> Auth {
    let mut a = Auth { v: 1, mode: if token.is_empty() { "resume" } else { "pair" }.into(), public_key: protocol::b64(key.verifying_key().to_public_key_der().unwrap().as_bytes()), name: "测试手机".into(), token: token.into(), signature: String::new() };
    let sig: Signature = key.sign(&protocol::transcript(server_id, challenge, &a));
    a.signature = protocol::b64(sig.to_der().as_bytes()); a
}
fn ticket(id: &str, endpoint: &str) -> Ticket {
    Ticket { qr: PairingQr { v:1, name:"Test PC".into(), server_id:id.into(), endpoint:endpoint.into(), alternate_endpoint:String::new(), token:protocol::random().unwrap(), expires:now()+120 }, deadline:Instant::now()+Duration::from_secs(120) }
}

#[test]
fn token_is_single_use_and_store_survives_restart() {
    let dir = temp_dir("authorize"); let path = dir.join("trusted_devices.json");
    let mut s = Shared { clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)), slots:Arc::new(Semaphore::new(16)), chat:Arc::new(crate::chat::Hub::default()),files:crate::transfer::Hub::new(dir.clone(),dir.join("Received")),trust:TrustStore::open(path.clone()).unwrap(), ticket:Some(ticket("server", "wss://127.0.0.1:5/linkos")), sessions:BTreeMap::new(), fault:None };
    let key = SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let token = s.ticket.as_ref().unwrap().qr.token.clone();
    let a = auth(&key,"server","challenge",&token); let id = protocol::fingerprint(&protocol::decode(&a.public_key).unwrap());
    let resume = auth(&key,"server","challenge","");
    assert!(s.authorize(&resume,id.clone(),Instant::now()).is_err());
    assert!(s.authorize(&a,id.clone(),Instant::now()+Duration::from_secs(121)).is_err());
    assert!(s.authorize(&a,id.clone(),Instant::now()).is_ok());
    assert!(s.authorize(&a,id.clone(),Instant::now()).is_err());
    assert!(s.trust.permissions(&id).is_empty());
    assert!(s.trust.receives_automatically(&id));assert!(!s.trust.receives_automatically("unbound"));
    assert!(s.trust.auto_receive("unbound",true).is_err());
    s.trust.auto_receive(&id,true).unwrap();
    s.trust = TrustStore::open(path.clone()).unwrap();
    assert!(s.authorize(&resume,id.clone(),Instant::now()).is_ok());
    assert_eq!(s.trust.permissions(&id),["files_auto_receive"]);
    s.trust.auto_receive(&id,false).unwrap();
    assert!(!TrustStore::open(path.clone()).unwrap().receives_automatically(&id));
    s.sessions.insert("old-connection".into(),SessionPeer {id:id.clone(),transport:"Wi-Fi",ended:watch::channel(false).1}); s.revoke(&id).unwrap();
    assert!(s.sessions.is_empty());
    assert!(s.authorize(&resume,id,Instant::now()).is_err());
    std::fs::remove_file(path).unwrap(); std::fs::remove_dir(dir).unwrap();
}

type Client = WebSocketStream<tokio_rustls::client::TlsStream<TcpStream>>;
fn bridge_root(default:&str)->PathBuf {
    std::env::var_os("LINKOS_BRIDGE_OUTPUT").map(PathBuf::from).unwrap_or_else(||PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../../artifacts").join(default))
}
fn bridge_port()->u16 {std::env::var("LINKOS_BRIDGE_PORT").map(|p|p.parse().expect("invalid bridge port")).unwrap_or(53317)}
async fn connect(port: u16, cert: rustls::pki_types::CertificateDer<'static>) -> Client {
    let mut roots = rustls::RootCertStore::empty(); roots.add(cert).unwrap();
    let config = rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
        .with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
    let socket = TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
    let tls = TlsConnector::from(Arc::new(config)).connect(ServerName::try_from("127.0.0.1").unwrap(),socket).await.unwrap();
    assert_eq!(tls.get_ref().1.negotiated_cipher_suite().unwrap().suite(),rustls::CipherSuite::TLS13_AES_256_GCM_SHA384);
    client_async(format!("wss://127.0.0.1:{port}/linkos"),tls).await.unwrap().0
}
async fn authenticate<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws: &mut WebSocketStream<S>, key: &SigningKey, token: &str) -> Auth {
    let msg = ws.next().await.unwrap().unwrap().into_text().unwrap();
    let challenge: serde_json::Value = serde_json::from_str(&msg).unwrap();
    let a = auth(key,challenge["server_id"].as_str().unwrap(),challenge["challenge"].as_str().unwrap(),token);
    ws.send(Message::Text(serde_json::to_string(&a).unwrap().into())).await.unwrap(); a
}

#[tokio::test]
async fn real_tls_pair_replay_resume_revoke_and_shutdown() {
    let dir = temp_dir("tls");
    let identity = Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    let restart = Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap(); assert_eq!(identity.id,restart.id);
    let listener = TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap(); let port = listener.local_addr().unwrap().port();
    let ticket = ticket(&identity.id,&format!("wss://127.0.0.1:{port}/linkos")); let token = ticket.qr.token.clone();
    let shared = Arc::new(Mutex::new(Shared { clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)), slots:Arc::new(Semaphore::new(16)), chat:Arc::new(crate::chat::Hub::default()),files:crate::transfer::Hub::new(dir.clone(),dir.join("Received")),trust:TrustStore::open(dir.join("trusted_devices.json")).unwrap(),ticket:Some(ticket),sessions:BTreeMap::new(),fault:None }));
    let (cancel, receiver) = watch::channel(false); let changes = watch::channel(0).0;
    let task = tokio::spawn(serve(listener,TlsAcceptor::from(identity.config),identity.id,shared.clone(),receiver,changes.clone()));
    // Protocol downgrade and wrong IP SAN fail during TLS, before any auth message.
    for (version, host) in [(&rustls::version::TLS12,"127.0.0.1"), (&rustls::version::TLS13,"127.0.0.2")] {
        let mut roots = rustls::RootCertStore::empty(); roots.add(identity.certificate.clone()).unwrap();
        let cfg = rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
            .with_protocol_versions(&[version]).unwrap().with_root_certificates(roots).with_no_client_auth();
        let raw = TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
        assert!(TlsConnector::from(Arc::new(cfg)).connect(ServerName::try_from(host).unwrap(),raw).await.is_err());
    }
    let key = SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let mut ws = connect(port,identity.certificate.clone()).await;
    let old_auth = authenticate(&mut ws,&key,&token).await;
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    // Chat shares the authenticated session but has an independent contract and ACK.
    let phone_id=protocol::fingerprint(&protocol::decode(&old_auth.public_key).unwrap());
    let text="{\"v\":1,\"type\":\"chat\",\"id\":\"00112233445566778899aabbccddeeff\",\"text\":\"验证码 654321\"}";
    ws.send(Message::Text(text.into())).await.unwrap();
    assert!(matches!(crate::chat::Control::parse(&ws.next().await.unwrap().unwrap().into_text().unwrap()).unwrap(),crate::chat::Control::Ack{..}));
    let chat=shared.lock().unwrap().chat.clone();assert_eq!(chat.snapshot()[0].text,"验证码 654321");
    chat.send(&phone_id,"电脑回复".into()).unwrap();
    let reply=crate::chat::Control::parse(&ws.next().await.unwrap().unwrap().into_text().unwrap()).unwrap();
    let crate::chat::Control::Chat{id,..}=reply else {panic!("expected chat")};
    ws.send(Message::Text(serde_json::json!({"v":1,"type":"chat_ack","id":id}).to_string().into())).await.unwrap();
    timeout(Duration::from_secs(2),async{while chat.snapshot().last().unwrap().status!="delivered" {tokio::time::sleep(Duration::from_millis(10)).await}}).await.unwrap();
    let mut replay = connect(port,identity.certificate.clone()).await;
    replay.next().await.unwrap().unwrap(); replay.send(Message::Text(serde_json::to_string(&old_auth).unwrap().into())).await.unwrap();
    assert!(!matches!(replay.next().await,Some(Ok(Message::Text(_)))));
    let mut reused = connect(port,identity.certificate.clone()).await; authenticate(&mut reused,&key,&token).await;
    assert!(!matches!(reused.next().await,Some(Ok(Message::Text(_)))));
    let mut resume = connect(port,identity.certificate.clone()).await; authenticate(&mut resume,&key,"").await;
    assert!(resume.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    resume.send(Message::Text("{\"type\":\"revoke\"}".into())).await.unwrap();
    assert!(resume.next().await.unwrap().unwrap().into_text().unwrap().contains("revoked"));
    assert!(!matches!(timeout(Duration::from_secs(2),ws.next()).await.unwrap(),Some(Ok(Message::Text(_)))));
    let mut removed = connect(port,identity.certificate.clone()).await; authenticate(&mut removed,&key,"").await;
    assert!(!matches!(removed.next().await,Some(Ok(Message::Text(_)))));
    cancel.send(true).unwrap(); task.await.unwrap();
    assert!(shared.lock().unwrap().sessions.is_empty());
    assert!(TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.is_err());
    // Test-only directory contains no user data.
    for name in ["identity.dpapi","trusted_devices.json"] { std::fs::remove_file(dir.join(name)).unwrap(); }
    std::fs::remove_dir(dir).unwrap();
}

#[tokio::test]
#[ignore = "Manual Android bridge: run scripts/sprint2-device-test.ps1"]
async fn android_bridge_host() {
    let root = bridge_root("sprint2-device");
    std::fs::create_dir_all(&root).unwrap();
    let mut service = SessionService::new(root.join("identity"));
    service.port=bridge_port();
    service.start("127.0.0.1".into()).await.unwrap();
    service.qr("Bridge Test PC".into()).unwrap();
    let text = {
        let state = service.shared.as_ref().unwrap().lock().unwrap();
        serde_json::to_vec(&state.ticket.as_ref().unwrap().qr).unwrap()
    };
    crate::trust::atomic_write(&root.join("qr.json"),&text).unwrap();
    println!("ANDROID_BRIDGE_READY");
    timeout(Duration::from_secs(180),async {
        loop { if root.join("done").exists() { break } tokio::time::sleep(Duration::from_millis(200)).await; }
    }).await.ok();
    service.stop().await;
}

#[tokio::test]
#[ignore = "Manual Android files: run scripts/sprint3-device-test.ps1"]
async fn android_transfer_host() {
    use crate::transfer::Input;
    let root=bridge_root("sprint3-device");std::fs::create_dir_all(&root).unwrap();
    let received=root.join("Received");let mut service=SessionService::with_received_dir(root.join("identity"),received.clone());service.port=bridge_port();service.start("127.0.0.1".into()).await.unwrap();service.qr("File Test PC".into()).unwrap();
    let qr={let s=service.shared.as_ref().unwrap().lock().unwrap();serde_json::to_vec(&s.ticket.as_ref().unwrap().qr).unwrap()};crate::trust::atomic_write(&root.join("qr.json"),&qr).unwrap();println!("ANDROID_TRANSFER_READY");
    let mut echo_sent=false;let mut accepted=std::collections::BTreeSet::new();
    timeout(Duration::from_secs(600),async {loop {
        if root.join("done").exists() {break;}
        let snapshot=service.files.snapshot();
        for p in snapshot.tasks {
            if p.phase=="offered" && accepted.insert(p.id.clone()) {service.files.request(&p.device_id,Input::Accept(p.id.clone())).unwrap();}
            if p.phase=="completed" && p.direction=="receive" && !echo_sent && p.name=="benchmark.mp4" {
                echo_sent=true;service.files.request(&p.device_id,Input::Send(received.join("benchmark.mp4"))).unwrap();
            }
        }
        tokio::time::sleep(Duration::from_millis(40)).await;
    }}).await.ok();service.stop().await;
}

async fn file_control<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws:&mut WebSocketStream<S>)->crate::transfer_protocol::Control {
    loop {match timeout(Duration::from_secs(10),ws.next()).await.unwrap().unwrap().unwrap() {
        Message::Text(t)=>return crate::transfer_protocol::Control::parse(&t).unwrap(),
        Message::Ping(data)=>{ws.send(Message::Pong(data)).await.unwrap();},other=>panic!("unexpected frame: {other:?}")
    }}
}

#[tokio::test]
async fn dual_routes_share_trust_replace_stale_session_and_stop_independently() {
    let dir=temp_dir("dual-routes");
    let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    let mut service=SessionService::new(dir.clone()); service.identity=identity.id.clone();
    let shared=service.shared_state().unwrap();
    let listener=TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap();
    let port=listener.local_addr().unwrap().port();
    let(cancel,stop)=watch::channel(false);
    let task=tokio::spawn(serve(listener,TlsAcceptor::from(identity.config.clone()),identity.id.clone(),shared.clone(),stop,service.changes.clone()));
    service.wifi_task=Some(ServiceTask {endpoint:format!("wss://127.0.0.1:{port}/linkos"),cancel,task});
    let(client,server)=tokio::io::duplex(131072);
    let(cancel,mut stop)=watch::channel(false);
    let server_shared=shared.clone(); let server_id=identity.id.clone(); let changes=service.changes.clone(); let config=identity.config.clone();
    let task=tokio::spawn(async move {
        tokio::select! {
            _=stop.changed()=>{},
            _=async {
                let tls=TlsAcceptor::from(config).accept(server).await.unwrap();
                let ws=WebSocketStream::from_raw_socket(tls,tokio_tungstenite::tungstenite::protocol::Role::Server,None).await;
                authenticated(ws,server_id,server_shared,changes,"蓝牙").await.unwrap();
            }=>{},
        }
    });
    service.bluetooth_task=Some(ServiceTask {endpoint:"bt://02:12:34:56:78:9A/linkos".into(),cancel,task});
    assert!(service.snapshot().wifi_running && service.snapshot().bluetooth_running);
    service.qr("Dual PC".into()).unwrap();
    let token={let s=shared.lock().unwrap(); let qr=&s.ticket.as_ref().unwrap().qr; assert!(qr.endpoint.starts_with("wss://")); assert!(qr.alternate_endpoint.starts_with("bt://")); qr.token.clone()};
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let mut wifi=connect(port,identity.certificate.clone()).await;
    authenticate(&mut wifi,&key,&token).await;
    assert!(wifi.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    let mut roots=rustls::RootCertStore::empty(); roots.add(identity.certificate.clone()).unwrap();
    let cfg=rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider())).with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
    let tls=TlsConnector::from(Arc::new(cfg)).connect(ServerName::try_from("127.0.0.1").unwrap(),client).await.unwrap();
    let mut bt=WebSocketStream::from_raw_socket(tls,tokio_tungstenite::tungstenite::protocol::Role::Client,None).await;
    authenticate(&mut bt,&key,"").await;
    assert!(bt.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    assert_eq!(shared.lock().unwrap().sessions.len(),1);
    assert_eq!(service.snapshot().devices[0].transport.as_deref(),Some("蓝牙"));
    service.stop_wifi().await;
    assert!(!service.snapshot().wifi_running && service.snapshot().bluetooth_running);
    assert!(service.snapshot().devices[0].connected);
    service.chat.send(&service.snapshot().devices[0].device.device_id,"other listener stopped".into()).unwrap();
    assert!(bt.next().await.unwrap().unwrap().into_text().unwrap().contains("other listener stopped"));
    service.stop_bluetooth().await;
    assert!(!service.snapshot().running); assert!(shared.lock().unwrap().sessions.is_empty());
    drop(bt); drop(wifi); drop(service); drop(shared);
    std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
async fn raw_tls_without_http_authenticates_chats_and_auto_receives() {
    use crate::transfer_protocol::{self as fp,Control};
    use sha2::{Digest,Sha256};
    let dir=temp_dir("raw-tls");let received=dir.join("Received");
    let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    let ticket=ticket(&identity.id,"bt://02:12:34:56:78:9A/linkos");let token=ticket.qr.token.clone();
    let shared=Arc::new(Mutex::new(Shared{clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)),slots:Arc::new(Semaphore::new(16)),chat:Arc::new(crate::chat::Hub::default()),files:crate::transfer::Hub::new(dir.clone(),received.clone()),trust:TrustStore::open(dir.join("trusted_devices.json")).unwrap(),ticket:Some(ticket),sessions:BTreeMap::new(),fault:None}));
    let (client,server)=tokio::io::duplex(131072);let acceptor=TlsAcceptor::from(identity.config);let server_id=identity.id.clone();let shared_server=shared.clone();
    let task=tokio::spawn(async move {
        let tls=acceptor.accept(server).await.unwrap();
        let ws=WebSocketStream::from_raw_socket(tls,tokio_tungstenite::tungstenite::protocol::Role::Server,None).await;
        authenticated(ws,server_id,shared_server,watch::channel(0).0,"蓝牙").await
    });
    let mut roots=rustls::RootCertStore::empty();roots.add(identity.certificate).unwrap();
    let cfg=rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider())).with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
    let tls=TlsConnector::from(Arc::new(cfg)).connect(ServerName::try_from("127.0.0.1").unwrap(),client).await.unwrap();
    let mut ws=WebSocketStream::from_raw_socket(tls,tokio_tungstenite::tungstenite::protocol::Role::Client,None).await;
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);let auth=authenticate(&mut ws,&key,&token).await;
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    let device=protocol::fingerprint(&protocol::decode(&auth.public_key).unwrap());assert!(shared.lock().unwrap().trust.receives_automatically(&device));
    ws.send(Message::Text(serde_json::json!({"v":1,"type":"chat","id":"00112233445566778899aabbccddeeff","text":"蓝牙会话文本"}).to_string().into())).await.unwrap();
    assert!(matches!(crate::chat::Control::parse(&ws.next().await.unwrap().unwrap().into_text().unwrap()).unwrap(),crate::chat::Control::Ack{..}));
    let id="a".repeat(32);let bytes=b"trusted auto receive";
    ws.send(Message::Text(Control::Offer{v:1,id:id.clone(),name:"auto.txt".into(),size:bytes.len() as u64,sha256:format!("{:x}",Sha256::digest(bytes))}.text().into())).await.unwrap();
    assert!(matches!(file_control(&mut ws).await,Control::Accept{..}));
    ws.send(Message::Binary(fp::chunk(&id,0,bytes).unwrap().into())).await.unwrap();assert!(matches!(file_control(&mut ws).await,Control::Ack{..}));
    ws.send(Message::Text(Control::Finish{v:1,id}.text().into())).await.unwrap();assert!(matches!(file_control(&mut ws).await,Control::Complete{..}));
    assert_eq!(std::fs::read(received.join("auto.txt")).unwrap(),bytes);
    ws.close(None).await.unwrap();timeout(Duration::from_secs(5),task).await.unwrap().unwrap().unwrap();
    assert!(dir.starts_with(std::env::temp_dir()) && dir.file_name().unwrap().to_string_lossy().starts_with("linkos-raw-tls-"));std::fs::remove_dir_all(dir).unwrap();
}
async fn wait_phase(files:&crate::transfer::Hub,phase:&str) {
    timeout(Duration::from_secs(5),async {loop {if files.snapshot().tasks.iter().any(|p|p.phase==phase) {break;}tokio::time::sleep(Duration::from_millis(10)).await;}}).await.unwrap();
}

#[tokio::test]
async fn isolated_instances_have_independent_ports_identity_trust_and_lifecycle() {
    let root=temp_dir("isolated");
    let mut services=vec![];
    let mut clients=vec![];
    for lane in ["a","b"] {
        let dir=root.join(lane);let received=dir.join("received");std::fs::create_dir_all(&received).unwrap();
        let mut service=SessionService::isolated(dir.join("state"),received);
        assert!(service.start("0.0.0.0".into()).await.is_err());
        assert!(service.start_bluetooth().await.is_err());
        service.start("127.0.0.1".into()).await.unwrap();service.qr(format!("Test {lane}")).unwrap();
        let identity=Identity::load(&service.dir,vec!["127.0.0.1".into()]).unwrap();
        let qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
        let port=qr.endpoint.split(':').nth(2).unwrap().split('/').next().unwrap().parse().unwrap();
        let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
        let mut ws=connect(port,identity.certificate).await;authenticate(&mut ws,&key,&qr.token).await;
        assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
        clients.push(ws);services.push(service);
    }
    assert_ne!(services[0].snapshot().wifi_endpoint,services[1].snapshot().wifi_endpoint);
    assert_ne!(services[0].identity,services[1].identity);
    assert_ne!(services[0].snapshot().devices[0].device.device_id,services[1].snapshot().devices[0].device.device_id);
    assert!(services[0].files.directory(root.join("b/received")).is_err());
    let send=|mut ws:Client,text:&'static str| async move {
        ws.send(Message::Text(serde_json::json!({"v":1,"type":"chat","id":"00112233445566778899aabbccddeeff","text":text}).to_string().into())).await.unwrap();
        assert!(matches!(crate::chat::Control::parse(&ws.next().await.unwrap().unwrap().into_text().unwrap()).unwrap(),crate::chat::Control::Ack{..}));ws
    };
    let b=clients.pop().unwrap();let a=clients.pop().unwrap();
    let(mut a,mut b)=tokio::join!(send(a,"lane A"),send(b,"lane B"));
    a.close(None).await.unwrap();services[0].stop().await;
    let device=services[1].snapshot().devices[0].device.device_id.clone();
    services[1].chat.send(&device,"B survives A stop".into()).unwrap();
    assert!(b.next().await.unwrap().unwrap().into_text().unwrap().contains("B survives A stop"));
    b.close(None).await.unwrap();services[1].stop().await;
    assert!(root.starts_with(std::env::temp_dir()) && root.file_name().unwrap().to_string_lossy().starts_with("linkos-isolated-"));
    std::fs::remove_dir_all(root).unwrap();
}
#[tokio::test]
async fn real_tls_bidirectional_files_confirmation_checksum_cancel_and_revoke() {
    use crate::{transfer::{Hub,Input},transfer_protocol::{self as fp,Control}};use sha2::{Digest,Sha256};
    let dir=temp_dir("file-tls");let received=dir.join("Received");let files=Hub::new(dir.clone(),received.clone());
    let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();let listener=TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap();let port=listener.local_addr().unwrap().port();
    let ticket=ticket(&identity.id,&format!("wss://127.0.0.1:{port}/linkos"));let token=ticket.qr.token.clone();
    let shared=Arc::new(Mutex::new(Shared { clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)), slots:Arc::new(Semaphore::new(16)),chat:Arc::new(crate::chat::Hub::default()),trust:TrustStore::open(dir.join("trusted_devices.json")).unwrap(),ticket:Some(ticket),sessions:BTreeMap::new(),fault:None,files:files.clone()}));
    let (cancel,receiver)=watch::channel(false);let changes=watch::channel(0).0;
    let task=tokio::spawn(serve(listener,TlsAcceptor::from(identity.config),identity.id,shared.clone(),receiver,changes.clone()));
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);let mut ws=connect(port,identity.certificate).await;
    let auth=authenticate(&mut ws,&key,&token).await;let device=protocol::fingerprint(&protocol::decode(&auth.public_key).unwrap());ws.next().await.unwrap().unwrap();
    shared.lock().unwrap().trust.auto_receive(&device,false).unwrap();files.auto_receive(&device,false);
    let id="00112233445566778899aabbccddeeff".to_string();let data=vec![37u8;100000];let hash=format!("{:x}",Sha256::digest(&data));
    for round in 0..2 {
        ws.send(Message::Text(Control::Offer{v:1,id:id.clone(),name:"视频.mp4".into(),size:data.len() as u64,sha256:hash.clone()}.text().into())).await.unwrap();
        wait_phase(&files,"offered").await;assert!(!received.join("视频.mp4").exists() || round==1);
        assert!(timeout(Duration::from_millis(50),ws.next()).await.is_err());
        files.request(&device,Input::Accept(id.clone())).unwrap();assert!(matches!(file_control(&mut ws).await,Control::Accept{..}));
        let mut offset=0;for block in data.chunks(fp::CHUNK) {ws.send(Message::Binary(fp::chunk(&id,offset,block).unwrap().into())).await.unwrap();offset+=block.len() as u64;assert!(matches!(file_control(&mut ws).await,Control::Ack{offset:n,..} if n==offset));}
        ws.send(Message::Text(Control::Finish{v:1,id:id.clone()}.text().into())).await.unwrap();assert!(matches!(file_control(&mut ws).await,Control::Complete{..}));
    }
    assert_eq!(std::fs::read(received.join("视频.mp4")).unwrap(),data);assert_eq!(std::fs::read(received.join("视频 (1).mp4")).unwrap(),data);
    let source=dir.join("outgoing.pdf");std::fs::write(&source,&data).unwrap();files.request(&device,Input::Send(source.clone())).unwrap();
    let offer=file_control(&mut ws).await;let outgoing=offer.id().to_string();ws.send(Message::Text(Control::Accept{v:1,id:outgoing.clone()}.text().into())).await.unwrap();let mut got=vec![];
    loop {let frame=timeout(Duration::from_secs(10),ws.next()).await.unwrap().unwrap().unwrap();match frame {
        Message::Binary(bytes)=>{let (id,offset,payload)=fp::decode(&bytes).unwrap();assert_eq!(id,outgoing);assert_eq!(offset,got.len() as u64);got.extend_from_slice(payload);ws.send(Message::Text(Control::Ack{v:1,id:outgoing.clone(),offset:got.len() as u64}.text().into())).await.unwrap();},
        Message::Text(t)=>{assert!(matches!(Control::parse(&t).unwrap(),Control::Finish{..}));ws.send(Message::Text(Control::Complete{v:1,id:outgoing.clone()}.text().into())).await.unwrap();break},_=>panic!("unexpected")
    }}assert_eq!(got,data);wait_phase(&files,"completed").await;
    // Hash failure must delete the staging file and never publish the requested name.
    ws.send(Message::Text(Control::Offer{v:1,id:id.clone(),name:"bad.zip".into(),size:0,sha256:"0".repeat(64)}.text().into())).await.unwrap();wait_phase(&files,"offered").await;files.request(&device,Input::Accept(id.clone())).unwrap();file_control(&mut ws).await;
    ws.send(Message::Text(Control::Finish{v:1,id:id.clone()}.text().into())).await.unwrap();assert!(matches!(file_control(&mut ws).await,Control::Error{code,..} if code=="checksum"));assert!(!received.join("bad.zip").exists());
    // Explicit cancellation and identity revocation both clean a partially written file.
    for revoke in [false,true] {
        ws.send(Message::Text(Control::Offer{v:1,id:id.clone(),name:"partial.bin".into(),size:3,sha256:hash.clone()}.text().into())).await.unwrap();wait_phase(&files,"offered").await;files.request(&device,Input::Accept(id.clone())).unwrap();file_control(&mut ws).await;
        ws.send(Message::Binary(fp::chunk(&id,0,b"x").unwrap().into())).await.unwrap();file_control(&mut ws).await;
        if revoke {shared.lock().unwrap().revoke(&device).unwrap();changes.send_modify(|v|*v+=1);} else {ws.send(Message::Text(Control::Cancel{v:1,id:id.clone()}.text().into())).await.unwrap();wait_phase(&files,"cancelled").await;}
        timeout(Duration::from_secs(5),async {while received.join(format!(".linkos-{id}.partial")).exists() {tokio::time::sleep(Duration::from_millis(10)).await;}}).await.unwrap();assert!(!received.join("partial.bin").exists());
    }
    cancel.send(true).unwrap();task.await.unwrap();assert!(dir.starts_with(std::env::temp_dir()));assert!(dir.file_name().unwrap().to_string_lossy().starts_with("linkos-file-tls-"));std::fs::remove_dir_all(dir).unwrap();
}
