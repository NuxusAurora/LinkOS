fn consume_test_video(video:Arc<crate::screen_video::Hub>)->tokio::task::JoinHandle<()> {
    tokio::spawn(async move {
        loop {
            let row=video.snapshot();
            if row.active() {
                if let Ok(mut events)=video.subscribe(&row.id) {
                    while let Some(event)=events.recv().await {
                        if let crate::screen_video::Event::Unit(bytes)=event {
                            let _=video.consumed(&row.id,u32::from_be_bytes(bytes[..4].try_into().unwrap()),u32::from_be_bytes(bytes[4..8].try_into().unwrap()));
                        }
                    }
                }
            }
            tokio::time::sleep(Duration::from_millis(20)).await;
        }
    })
}

use super::*;
#[path="session_usb_tests.rs"]mod usb_tests;
#[path="session_reverse_desktop_tests.rs"]mod reverse_desktop_bridge_tests;
#[path="session_album_thumbnail_tests.rs"] mod album_thumbnail_tests;
#[path="session_transfer_window_tests.rs"] mod transfer_window_tests;
#[path="session_identity_tests.rs"]
mod identity_resume_tests;

#[tokio::test(flavor="multi_thread",worker_threads=2)]
#[ignore="API36 ParallelInstanceDeviceTest plus authenticated desktop operations API; isolated state only"]
async fn android_operations_api_host(){
    let root=bridge_root("operations-api-device");std::fs::create_dir_all(&root).unwrap();
    std::fs::create_dir_all(root.join("received")).unwrap();std::fs::create_dir_all(root.join("fixtures")).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Operations API Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let sessions=Arc::new(tokio::sync::Mutex::new(service));let state=sessions.clone();
    let handler:crate::local_api::Handler=Arc::new(move|command|{let state=state.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})});
    let api=crate::local_api::Server::start(root.join("state"),handler).await.unwrap();
    let result=timeout(Duration::from_secs(180),async{while !root.join("done").exists(){tokio::time::sleep(Duration::from_millis(100)).await;}}).await;
    api.stop().await;sessions.lock().await.stop().await;
    assert!(result.is_ok(),"operations API bridge timed out");assert!(!root.join("state/local-api.json").exists());
}

#[path="session_audio_tests.rs"]
mod audio_transport_tests;

#[tokio::test(flavor="multi_thread",worker_threads=2)]
#[ignore="First-stage DesktopApiDeviceTest on a dedicated API36 emulator; no production state"]
async fn android_desktop_api_host(){
    let root=bridge_root("desktop-api-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("API Bridge PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let sessions=Arc::new(tokio::sync::Mutex::new(service));let state=sessions.clone();
    let handler:crate::local_api::Handler=Arc::new(move|command|{let state=state.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})});
    let api=crate::local_api::Server::start(root.join("state"),handler).await.unwrap();
    println!("ANDROID_DESKTOP_API_READY");
    let result=timeout(Duration::from_secs(120),async{
        loop{
            if sessions.lock().await.chat.snapshot().iter().any(|m|m.text=="api-reply" && m.outgoing && m.status=="delivered"){break;}
            tokio::time::sleep(Duration::from_millis(150)).await;
        }
        let status=serde_json::to_value(sessions.lock().await.snapshot()).unwrap();
        assert_eq!(status["devices"].as_array().unwrap().len(),1);
        crate::trust::atomic_write(&root.join("host-passed.json"),b"{\"api_reply_delivered\":true,\"trust_count\":1}").unwrap();
    }).await;
    api.stop().await;sessions.lock().await.stop().await;
    assert!(!root.join("state/local-api.json").exists());assert!(result.is_ok(),"API bridge timed out");
}
use p256::{ecdsa::{signature::Signer, Signature, SigningKey}, pkcs8::EncodePublicKey};
use rustls::pki_types::ServerName;
use tokio_rustls::TlsConnector;
use tokio_tungstenite::{client_async, WebSocketStream};
#[path="session_name_tests.rs"]
mod name_sync_tests;

#[tokio::test]
async fn key_udp_pake_original_tls_single_use_and_regeneration() {
    use crate::pairing_key as kp;
    let dir=temp_dir("key-udp");
    let mut service=SessionService::isolated(dir.clone(),dir.join("Received"));
    service.start("127.0.0.1".into()).await.unwrap();
    let display=service.qr("Key PC".into()).unwrap();
    assert_eq!(display.key.len(),5);
    let status=service.snapshot();
    let peer=std::net::SocketAddr::from((Ipv4Addr::LOCALHOST,status.key_discovery_port.unwrap()));
    let socket=UdpSocket::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap();
    let nonce=protocol::random().unwrap();
    let probe=serde_json::json!({"v":1,"type":"key_probe","nonce":nonce}).to_string();
    socket.send_to(probe.as_bytes(),peer).await.unwrap();
    let mut bytes=[0u8;kp::LIMIT+1];
    let(len,_)=timeout(Duration::from_secs(2),socket.recv_from(&mut bytes)).await.unwrap().unwrap();
    assert!(std::str::from_utf8(&bytes[..len]).unwrap().contains("key_available"));
    let client=kp::Client::new(&display.key,&nonce);
    let request=client.request();
    socket.send_to(request.as_bytes(),peer).await.unwrap();
    let(len,_)=timeout(Duration::from_secs(2),socket.recv_from(&mut bytes)).await.unwrap().unwrap();
    let challenge=std::str::from_utf8(&bytes[..len]).unwrap().to_string();
    assert_eq!(service.snapshot().key_attempts_remaining,Some(4));
    socket.send_to(request.as_bytes(),peer).await.unwrap();
    let(len,_)=timeout(Duration::from_secs(2),socket.recv_from(&mut bytes)).await.unwrap().unwrap();
    assert_eq!(std::str::from_utf8(&bytes[..len]).unwrap(),challenge);
    assert_eq!(service.snapshot().key_attempts_remaining,Some(4));
    socket.send_to(client.finish(&challenge).as_bytes(),peer).await.unwrap();
    let(len,_)=timeout(Duration::from_secs(2),socket.recv_from(&mut bytes)).await.unwrap().unwrap();
    let qr=client.open(&challenge,std::str::from_utf8(&bytes[..len]).unwrap());
    assert!(service.snapshot().devices.is_empty()); // Lookup never writes trust.
    let certificate=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap().certificate;
    let port=qr.endpoint.split(':').nth(2).unwrap().split('/').next().unwrap().parse().unwrap();
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let mut ws=connect(port,certificate).await;authenticate(&mut ws,&key,&qr.token).await;
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    assert_eq!(service.snapshot().devices.len(),1);assert!(service.snapshot().qr_expires.is_none());
    socket.send_to(client.finish(&challenge).as_bytes(),peer).await.unwrap();
    assert!(timeout(Duration::from_millis(300),socket.recv_from(&mut bytes)).await.is_err());
    let fresh=service.qr("Key PC".into()).unwrap();
    let stale=kp::Client::new(&fresh.key,&protocol::random().unwrap());let text=stale.request();
    let shared=service.shared.as_ref().unwrap().clone();
    let old=shared.lock().unwrap().key_message(&text,"test").unwrap();
    service.qr("Key PC".into()).unwrap();
    assert!(shared.lock().unwrap().key_message(&stale.finish(&old),"test").is_err());
    service.stop_wifi().await;assert!(service.key_task.is_none());assert!(service.snapshot().qr_expires.is_none());
    ws.close(None).await.ok();drop(ws);drop(service);drop(shared);
    std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
async fn bluetooth_key_bootstrap_and_quota_share_the_ticket() {
    use crate::pairing_key as kp;
    let dir=temp_dir("key-raw");let mut service=SessionService::isolated(dir.clone(),dir.join("Received"));
    let shared=service.shared_state().unwrap();
    let mut t=ticket(&"a".repeat(64),"bt://02:12:34:56:78:9A/linkos");t.key=Zeroizing::new("01234".into());
    shared.lock().unwrap().ticket=Some(t);
    let(client,server)=tokio::io::duplex(4096);let state=shared.clone();
    let mut task=tokio::spawn(async move {assert!(bluetooth_bootstrap(server,&state).await.unwrap().is_none());});
    let mut client=BufReader::new(client);
    let c=kp::Client::new("01234",&protocol::random().unwrap());
    client.write_all(format!("{}\n",c.request()).as_bytes()).await.unwrap();client.flush().await.unwrap();
    let mut challenge=String::new();client.read_line(&mut challenge).await.unwrap();
    client.write_all(format!("{}\n",c.finish(&challenge)).as_bytes()).await.unwrap();client.flush().await.unwrap();
    let mut offer=String::new();client.read_line(&mut offer).await.unwrap();
    assert_eq!(c.open(&challenge,&offer).endpoint,"bt://02:12:34:56:78:9A/linkos");
    assert!(timeout(Duration::from_millis(25), &mut task).await.is_err());
    drop(client);
    timeout(Duration::from_secs(2), task).await.unwrap().unwrap();
    // Wrong password and source cannot release the pin/token; all transports share five starts.
    for i in 0..4 {
        let wrong=kp::Client::new("01235",&protocol::random().unwrap());let request=wrong.request();
        let response=shared.lock().unwrap().key_message(&request,"udp-peer").unwrap();
        assert!(shared.lock().unwrap().key_message(&wrong.finish(&response),"other-peer").is_err());
        assert!(shared.lock().unwrap().key_message(&wrong.finish(&response),"udp-peer").is_err());
        assert_eq!(shared.lock().unwrap().ticket.as_ref().unwrap().attempts,i+2);
    }
    let c=kp::Client::new("01234",&protocol::random().unwrap());
    assert!(shared.lock().unwrap().key_message(&c.request(),"udp-peer").is_err());
    assert!(shared.lock().unwrap().trust.list().is_empty());
    // Expiry and storage fault also reject probes before exposing anything.
    shared.lock().unwrap().ticket.as_mut().unwrap().deadline=Instant::now()-Duration::from_secs(1);
    assert!(shared.lock().unwrap().key_message(&c.request(),"udp-peer").is_err());
    shared.lock().unwrap().fault=Some("disk fault".into());
    assert!(shared.lock().unwrap().key_message(&c.request(),"udp-peer").is_err());
    drop(service);drop(shared);std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
#[ignore = "Manual five-digit PAKE bridge: run scripts/pairing-key-device-test.ps1"]
async fn android_key_bridge_host() {
    let root=bridge_root("pairing-key-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("identity"),root.join("Received"));
    service.start("127.0.0.1".into()).await.unwrap();let display=service.qr("Key Bridge PC".into()).unwrap();let status=service.snapshot();
    crate::trust::atomic_write(&root.join("key.json"),&serde_json::to_vec(&serde_json::json!({"key":display.key,"endpoint":status.wifi_endpoint,"discovery_port":status.key_discovery_port,"server_id":status.server_id})).unwrap()).unwrap();
    println!("ANDROID_KEY_BRIDGE_READY");
    timeout(Duration::from_secs(180),async {while !root.join("done").exists(){tokio::time::sleep(Duration::from_millis(100)).await}}).await.ok();
    service.stop().await;
}

fn temp_dir(label: &str) -> PathBuf {
    let dir = std::env::temp_dir().join(format!("linkos-{label}-{}-{}", std::process::id(), now()));
    std::fs::create_dir_all(&dir).unwrap(); dir
}
#[test]
fn changed_route_keeps_identity_and_selects_current_address() {
    let dir=temp_dir("changed-route");
    let old=Identity::load(&dir,vec!["192.168.1.2".into()]).unwrap();
    let new=Identity::load(&dir,vec!["192.168.43.93".into()]).unwrap();
    assert_eq!(old.id,new.id);
    assert_eq!(current_endpoint("wss://192.168.1.2:53317/linkos",&["192.168.43.93".into()]),"wss://192.168.43.93:53317/linkos");
    assert_eq!(current_endpoint("wss://192.168.1.2:53317/linkos",&[]),"");
    assert_eq!(current_endpoint("wss://127.0.0.1:43317/linkos",&[]),"wss://127.0.0.1:43317/linkos");
    std::fs::remove_dir_all(dir).unwrap();
}
#[tokio::test]
async fn boot_without_network_recovers_original_identity_when_address_arrives() {
    let dir=temp_dir("boot-network");
    let original=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap().id;
    let key=std::fs::read(dir.join("identity.dpapi")).unwrap();
    crate::connection_settings::ConnectionSettings{wifi:true,bluetooth:false,ip:"192.168.1.5".into()}.save(&dir).unwrap();
    let mut service=SessionService::isolated(dir.clone(),dir.join("received"));
    service.restore_channels_at(&[]).await;
    assert!(!service.snapshot().wifi_running);assert!(service.waiting_for_wifi);
    service.recover_deferred_wifi_at(&[]).await;assert!(service.waiting_for_wifi);
    service.recover_deferred_wifi_at(&["127.0.0.1".into()]).await;
    assert!(service.snapshot().wifi_running);assert_eq!(service.snapshot().server_id,original);assert!(!service.waiting_for_wifi);
    assert_eq!(std::fs::read(dir.join("identity.dpapi")).unwrap(),key);
    let endpoint=service.snapshot().wifi_endpoint;
    service.recover_deferred_wifi_at(&["127.0.0.1".into()]).await;assert_eq!(service.snapshot().wifi_endpoint,endpoint);
    service.stop().await;drop(service);std::fs::remove_dir_all(dir).unwrap();
}
#[tokio::test]
async fn deferred_boot_respects_disabled_wifi_and_does_not_replace_a_lost_key() {
    let dir=temp_dir("boot-disabled");
    crate::connection_settings::ConnectionSettings{wifi:true,bluetooth:false,ip:String::new()}.save(&dir).unwrap();
    let mut service=SessionService::isolated(dir.clone(),dir.join("received"));
    service.restore_channels_at(&[]).await;service.remember_channels(Some(false),None,None).unwrap();
    service.recover_deferred_wifi_at(&["127.0.0.1".into()]).await;assert!(!service.snapshot().wifi_running);assert!(!dir.join("identity.dpapi").exists());
    service.remember_channels(Some(true),None,None).unwrap();service.restore_channels_at(&[]).await;
    std::fs::write(dir.join("trusted_devices.json"),br#"{"version":1,"devices":[]}"#).unwrap();
    service.recover_deferred_wifi_at(&["127.0.0.1".into()]).await;
    assert!(!service.snapshot().wifi_running);assert!(!service.waiting_for_wifi);assert!(!dir.join("identity.dpapi").exists());
    assert!(service.snapshot().detail.contains("私钥丢失"));
    service.stop().await;drop(service);std::fs::remove_dir_all(dir).unwrap();
}
fn auth(key: &SigningKey, server_id: &str, challenge: &str, token: &str) -> Auth {
    let mut a = Auth { v: 1, mode: if token.is_empty() { "resume" } else { "pair" }.into(), public_key: protocol::b64(key.verifying_key().to_public_key_der().unwrap().as_bytes()), name: "测试手机".into(), token: token.into(), signature: String::new() };
    let sig: Signature = key.sign(&protocol::transcript(server_id, challenge, &a));
    a.signature = protocol::b64(sig.to_der().as_bytes()); a
}
fn ticket(id: &str, endpoint: &str) -> Ticket {
    Ticket { qr: PairingQr { v:1, name:"Test PC".into(), server_id:id.into(), endpoint:endpoint.into(), alternate_endpoint:String::new(), token:protocol::random().unwrap(), expires:now()+120 }, deadline:Instant::now()+Duration::from_secs(120), key:Zeroizing::new(crate::pairing_key::generate().unwrap()), attempts:0, pending:BTreeMap::new() }
}

#[test]
fn token_is_single_use_and_store_survives_restart() {
    let dir = temp_dir("authorize"); let path = dir.join("trusted_devices.json");
    let files=crate::transfer::Hub::new(dir.clone(),dir.join("Received"));
    let test_video=Arc::new(crate::screen_video::Hub::default());
    let mut s = Shared { mesh:Arc::default(), reverse_desktop:crate::reverse_desktop::Hub::new(), games:crate::games::Hub::new(dir.clone()), modules:crate::optional_modules::Hub::new(dir.clone()), own_name:watch::channel("Test PC".into()).0, notifications:crate::notifications::Hub::new(), audio:Arc::new(crate::audio_share::Hub::default()), video:test_video.clone(),mirror:crate::mirror::Hub::new(test_video), screen:Arc::new(crate::screen::Hub::default()), peripherals:crate::peripherals::Hub::new(dir.clone(),files.clone()),clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)), slots:Arc::new(Semaphore::new(16)), chat:Arc::new(crate::chat::Hub::default()),files,trust:TrustStore::open(path.clone()).unwrap(), ticket:Some(ticket("server", "wss://127.0.0.1:5/linkos")), sessions:BTreeMap::new(), fault:None };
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
    s.sessions.insert("old-connection".into(),SessionPeer {speed:None,speed_detail:String::new(),id:id.clone(),transport:"Wi-Fi",ended:watch::channel(false).1,route_switch:None}); s.revoke(&id).unwrap();
    assert!(s.sessions.is_empty());
    assert!(s.authorize(&resume,id,Instant::now()).is_err());
    std::fs::remove_file(path).unwrap(); std::fs::remove_dir(dir).unwrap();
}

type Client = WebSocketStream<tokio_rustls::client::TlsStream<TcpStream>>;
fn bridge_root(default:&str)->PathBuf {
    std::env::var_os("LINKOS_BRIDGE_OUTPUT").map(PathBuf::from).unwrap_or_else(||PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../../artifacts").join(default))
}
fn bridge_port()->u16 {std::env::var("LINKOS_BRIDGE_PORT").map(|p|p.parse().expect("invalid bridge port")).unwrap_or(53317)}

#[tokio::test(flavor="multi_thread",worker_threads=2)]
#[ignore="API36 NotificationOpenBridgeDeviceTest under FIFO; isolated TLS/media host"]
async fn android_notification_open_host(){
    let root=bridge_root("notification-open-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("identity"),root.join("Received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Notification Open Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let consumer=consume_test_video(service.video.clone());
    let result=timeout(Duration::from_secs(180),async{
        let device=loop{let id=service.shared.as_ref().unwrap().lock().unwrap().trust.list().first().map(|d|d.device_id.clone());if let Some(id)=id{break id}tokio::time::sleep(Duration::from_millis(100)).await;};
        service.notification_permission(device.clone(),true).unwrap();
        for title in ["Open cancelled","Open stale","Open accepted","Open existing"] {
            let item=loop{if let Some(item)=service.notifications.snapshot().items.into_iter().find(|i|i.title==title){break item}tokio::time::sleep(Duration::from_millis(50)).await;};
            let action=item.actions.iter().find(|a|a.label=="打开并投屏" && a.kind=="button").expect("Original notification open action missing");
            service.notifications.action(&device,&item.id,&item.revision,&action.id,String::new()).unwrap();
            if title=="Open cancelled" {
                loop {
                    if service.notifications.snapshot().items.iter().any(|i|i.title==title && i.revision!=item.revision && !i.used){break}
                    tokio::time::sleep(Duration::from_millis(20)).await;
                }
            }
        }
        while !root.join("done").exists(){tokio::time::sleep(Duration::from_millis(100)).await;}
    }).await;
    consumer.abort();let _=consumer.await;service.stop().await;
    assert!(result.is_ok(),"notification open TLS/media fixture timed out");
    crate::trust::atomic_write(&root.join("passed.json"),br#"{"tls":true,"original_content":true,"projection_consent":true}"#).unwrap();
}

#[tokio::test]
#[ignore="Official API36 + NotificationBridgeDeviceTest, under FIFO"]
async fn android_notification_host(){
    let root=bridge_root("notification-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("identity"),root.join("Received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Notification Test PC".into()).unwrap();
    let mut qr={let s=service.shared.as_ref().unwrap().lock().unwrap();s.ticket.as_ref().unwrap().qr.clone()};
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let result=timeout(Duration::from_secs(120),async{
        let device=loop{let id=service.shared.as_ref().unwrap().lock().unwrap().trust.list().first().map(|d|d.device_id.clone());if let Some(id)=id{break id}tokio::time::sleep(Duration::from_millis(100)).await;};
        service.notification_permission(device.clone(),true).unwrap();
        for (title,kind,text) in [("TLS reply","reply","TLS reply received"),("TLS button","button",""),("TLS dismiss","dismiss","")]{
            let item=loop{if let Some(item)=service.notifications.snapshot().items.into_iter().find(|i|i.title==title){break item}tokio::time::sleep(Duration::from_millis(50)).await;};
            let action=if kind=="dismiss"{"dismiss".to_owned()}else{item.actions.iter().find(|a|a.kind==kind).unwrap().id.clone()};
            service.notifications.action(&device,&item.id,&item.revision,&action,text.into()).unwrap();
        }
        loop{let snap=service.notifications.snapshot();if snap.items.is_empty() && snap.pending==0{break}tokio::time::sleep(Duration::from_millis(50)).await;}
    }).await;
    service.stop().await;assert!(result.is_ok(),"notification TLS fixture timed out");
    crate::trust::atomic_write(&root.join("passed.json"),br#"{"tls":true,"reply":true,"button":true,"dismiss":true}"#).unwrap();
}
async fn connect(port: u16, cert: rustls::pki_types::CertificateDer<'static>) -> Client {
    connect_with_route(port,cert,false).await
}
async fn connect_with_route(port: u16, cert: rustls::pki_types::CertificateDer<'static>, route: bool) -> Client {
    connect_with_features(port, cert, route, false).await
}
async fn connect_with_features(port: u16, cert: rustls::pki_types::CertificateDer<'static>, route: bool, mesh: bool) -> Client {
    use tokio_tungstenite::tungstenite::client::IntoClientRequest;
    let mut roots = rustls::RootCertStore::empty(); roots.add(cert).unwrap();
    let config = rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
        .with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
    let socket = TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
    let tls = TlsConnector::from(Arc::new(config)).connect(ServerName::try_from("127.0.0.1").unwrap(),socket).await.unwrap();
    assert_eq!(tls.get_ref().1.negotiated_cipher_suite().unwrap().suite(),rustls::CipherSuite::TLS13_AES_256_GCM_SHA384);
    let mut request=format!("wss://127.0.0.1:{port}/linkos").into_client_request().unwrap();
    if route {request.headers_mut().insert("x-linkos-route-switch","1".parse().unwrap());}
    if mesh { request.headers_mut().insert("x-linkos-mesh", "1".parse().unwrap()); }
    let (ws,response)=client_async(request,tls).await.unwrap();
    assert_eq!(response.headers().get("x-linkos-route-switch").is_some(),route);
    assert_eq!(response.headers().get("x-linkos-mesh").is_some(), mesh);
    ws
}
async fn authenticate<S:tokio::io::AsyncRead+tokio::io::AsyncWrite+Unpin>(ws: &mut WebSocketStream<S>, key: &SigningKey, token: &str) -> Auth {
    let msg = ws.next().await.unwrap().unwrap().into_text().unwrap();
    let challenge: serde_json::Value = serde_json::from_str(&msg).unwrap();
    let a = auth(key,challenge["server_id"].as_str().unwrap(),challenge["challenge"].as_str().unwrap(),token);
    ws.send(Message::Text(serde_json::to_string(&a).unwrap().into())).await.unwrap(); a
}

async fn mesh_authenticate(socket: &mut Client, key: &SigningKey) -> Auth {
    let text = socket.next().await.unwrap().unwrap().into_text().unwrap();
    let request: serde_json::Value = serde_json::from_str(&text).unwrap();
    let server = request["server_id"].as_str().unwrap();
    let nonce = request["challenge"].as_str().unwrap();
    let mut proof = auth(key, server, nonce, "");
    proof.mode = "mesh_resume".into();
    let signature: Signature = key.sign(&protocol::transcript(server, nonce, &proof));
    proof.signature = protocol::b64(signature.to_der().as_bytes());
    socket.send(Message::Text(serde_json::to_string(&proof).unwrap().into())).await.unwrap();
    proof
}

#[tokio::test]
async fn real_tls_pair_replay_resume_revoke_and_shutdown() {
    let dir = temp_dir("tls");
    let identity = Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    let restart = Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap(); assert_eq!(identity.id,restart.id);
    let listener = TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap(); let port = listener.local_addr().unwrap().port();
    let ticket = ticket(&identity.id,&format!("wss://127.0.0.1:{port}/linkos")); let token = ticket.qr.token.clone();
    let files=crate::transfer::Hub::new(dir.clone(),dir.join("Received"));
    let test_video=Arc::new(crate::screen_video::Hub::default());
    let shared = Arc::new(Mutex::new(Shared { mesh:Arc::default(), reverse_desktop:crate::reverse_desktop::Hub::new(), games:crate::games::Hub::new(dir.clone()), modules:crate::optional_modules::Hub::new(dir.clone()), own_name:watch::channel("Test PC".into()).0, notifications:crate::notifications::Hub::new(), audio:Arc::new(crate::audio_share::Hub::default()), video:test_video.clone(),mirror:crate::mirror::Hub::new(test_video), screen:Arc::new(crate::screen::Hub::default()), peripherals:crate::peripherals::Hub::new(dir.clone(),files.clone()),clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)), slots:Arc::new(Semaphore::new(16)), chat:Arc::new(crate::chat::Hub::default()),files,trust:TrustStore::open(dir.join("trusted_devices.json")).unwrap(),ticket:Some(ticket),sessions:BTreeMap::new(),fault:None }));
    shared.lock().unwrap().mesh.endpoints.set_signer(identity.signer.clone()).unwrap();
    shared.lock().unwrap().mesh.group_endpoints.set_signer(identity.signer.clone()).unwrap();
    let desktop_id = identity.id.clone();
    let desktop_key = identity.signer.verifying_key().to_public_key_der().unwrap();
    let (cancel, receiver) = watch::channel(false); let changes = watch::channel(0).0;
    let task = tokio::spawn(serve(listener,TlsAcceptor::from(identity.config),identity.id,shared.clone(),receiver,changes.clone(),None));
    // Protocol downgrade and wrong IP SAN fail during TLS, before any auth message.
    for (version, host) in [(&rustls::version::TLS12,"127.0.0.1"), (&rustls::version::TLS13,"127.0.0.2")] {
        let mut roots = rustls::RootCertStore::empty(); roots.add(identity.certificate.clone()).unwrap();
        let cfg = rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
            .with_protocol_versions(&[version]).unwrap().with_root_certificates(roots).with_no_client_auth();
        let raw = TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
        assert!(TlsConnector::from(Arc::new(cfg)).connect(ServerName::try_from(host).unwrap(),raw).await.is_err());
    }
    let key = SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let mut ws = connect_with_route(port,identity.certificate.clone(),true).await;
    let old_auth = authenticate(&mut ws,&key,&token).await;
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    let mut control=SessionService::isolated(dir.clone(),dir.join("Received"));
    control.shared=Some(shared.clone());
    control.request_route("蓝牙").unwrap();
    assert_eq!(ws.next().await.unwrap().unwrap().into_text().unwrap(),"{\"type\":\"route_switch\",\"transport\":\"bluetooth\"}");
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
    // Two separately authenticated sockets share the real TLS relay while the normal chat stays attached.
    let second = SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let second_der = second.verifying_key().to_public_key_der().unwrap();
    let second_id = protocol::fingerprint(second_der.as_bytes());
    let mut unbound = connect_with_features(port, identity.certificate.clone(), false, true).await;
    let second_proof = mesh_authenticate(&mut unbound, &second).await;
    assert!(!matches!(unbound.next().await, Some(Ok(Message::Text(_)))));
    shared.lock().unwrap().trust.save(TrustedDevice {
        pc_address:None, device_id: second_id.clone(),
        device_name: "Second phone".into(),
        public_key: second_proof.public_key,
        permissions: vec![],
        last_seen: now(),
    }).unwrap();
    let mut first_relay = connect_with_features(port, identity.certificate.clone(), false, true).await;
    mesh_authenticate(&mut first_relay, &key).await;
    assert!(first_relay.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    let mut second_relay = connect_with_features(port, identity.certificate.clone(), false, true).await;
    let resumed = mesh_authenticate(&mut second_relay, &second).await;
    assert!(second_relay.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    assert_eq!(shared.lock().unwrap().sessions.len(), 1);
    assert_eq!(shared.lock().unwrap().trust.list().into_iter().find(|d| d.device_id == second_id).unwrap().device_name, resumed.name);

    let first_der = key.verifying_key().to_public_key_der().unwrap();
    let sign = |identity: &SigningKey, bytes: &[u8]| {
        let signature: Signature = identity.sign(bytes);
        Ok(signature.to_der().as_bytes().to_vec())
    };
    let pending = crate::mesh_crypto::initiate(&phone_id, &second_id, |bytes| sign(&key, bytes)).unwrap();
    let (answer, mut endpoint) = crate::mesh_crypto::accept(&second_id, first_der.as_bytes(), &pending.hello, |bytes| sign(&second, bytes)).unwrap();
    let ciphertext = pending.finish(second_der.as_bytes(), &answer).unwrap().seal_control(text).unwrap();
    let mut packet = format!("LMR1x{phone_id}{second_id}{}", "a".repeat(32)).into_bytes();
    packet[4] = 8;
    packet.extend(ciphertext);
    first_relay.send(Message::Binary(packet.clone().into())).await.unwrap();
    let relayed = timeout(Duration::from_secs(3), second_relay.next()).await.unwrap().unwrap().unwrap().into_data();
    assert_eq!(relayed[4], 7);
    assert_eq!(endpoint.open_control(&relayed[165..]).unwrap(), text);
    first_relay.send(Message::Binary(packet.into())).await.unwrap();
    assert!(timeout(Duration::from_millis(100), second_relay.next()).await.is_err());

    // Use the same live relay sockets to establish an end-to-end Windows business session.
    let mut nonce = 0u128;
    let mut frame = |body: Vec<u8>| {
        nonce += 1;
        let mut packet = format!("LMR1x{second_id}{desktop_id}{nonce:032x}").into_bytes();
        packet[4] = 8;
        if body.first().is_some_and(|b|(21..=24).contains(b)){packet[..4].copy_from_slice(b"LMG2");}
        packet.extend(body);
        Message::Binary(packet.into())
    };
    let opening = crate::mesh_crypto::initiate(&second_id, &desktop_id, |bytes| sign(&second, bytes)).unwrap();
    let hello = [&[1], opening.hello.key.as_bytes(), b"\n", opening.hello.signature.as_bytes()].concat();
    second_relay.send(frame(hello)).await.unwrap();
    let answer = timeout(Duration::from_secs(3), second_relay.next()).await.unwrap().unwrap().unwrap().into_data();
    assert_eq!(answer[165], 2);
    let (key_text, sig_text) = std::str::from_utf8(&answer[166..]).unwrap().split_once('\n').unwrap();
    let mut channel = opening.finish(desktop_key.as_bytes(), &crate::mesh_crypto::Handshake {
        key: key_text.into(), signature: sig_text.into(),
    }).unwrap();
    let stream = channel.session_id();
    let encode = |channel: &mut crate::mesh_crypto::Channel, text: &str| {
        [&[3], stream.as_bytes(), &channel.seal_control(text).unwrap()].concat()
    };
    second_relay.send(frame(encode(&mut channel, crate::mesh_crypto::OPEN))).await.unwrap();
    let ready = timeout(Duration::from_secs(3), second_relay.next()).await.unwrap().unwrap().unwrap().into_data();
    assert_eq!(channel.open_control(&ready[210..]).unwrap(), crate::mesh_crypto::READY_DESKTOP);
    assert!(shared.lock().unwrap().sessions.values().any(|p| p.id == second_id && p.transport == "中继"));
    second_relay.send(frame(encode(&mut channel, text))).await.unwrap();
    let receipt = timeout(Duration::from_secs(3), async {
        loop {
            let record = second_relay.next().await.unwrap().unwrap().into_data();
            let text = channel.open_control(&record[210..]).unwrap();
            if let Ok(crate::chat::Control::Ack { id, .. }) = crate::chat::Control::parse(&text) { break id; }
        }
    }).await.unwrap();
    assert_eq!(receipt, "00112233445566778899aabbccddeeff");
    assert!(chat.snapshot().iter().any(|row| row.peer_id == second_id && row.text == "验证码 654321"));
    second_relay.send(frame(encode(&mut channel, crate::mesh_crypto::CLOSE))).await.unwrap();
    timeout(Duration::from_secs(3), async {
        while shared.lock().unwrap().sessions.values().any(|p| p.id == second_id) {
            tokio::time::sleep(Duration::from_millis(10)).await;
        }
    }).await.unwrap();

    // The private session can enqueue its final control frame while the group opens.
    let mut retired_channel = channel;
    let mut is_private_teardown = |packet: &[u8]| {
        if packet[165]==20{return true}
        if packet[165] != 3 {
            return false;
        }
        assert_eq!(&packet[166..210], stream.as_bytes());
        let control = retired_channel.open_control(&packet[210..]).unwrap();
        assert!(matches!(control.as_str(), crate::mesh_crypto::CLOSE | crate::mesh_crypto::HEARTBEAT));
        true
    };

    let group_mesh = shared.lock().unwrap().mesh.clone();
    let presence=[&[20,1,second_der.as_bytes().len() as u8][..],second_der.as_bytes(),b"Second"].concat();
    second_relay.send(frame(presence)).await.unwrap();
    let shared_opening = crate::mesh_crypto::initiate(&second_id, &desktop_id, |bytes| sign(&second, bytes)).unwrap();
    let shared_hello = [&[21], shared_opening.hello.key.as_bytes(), b"\n", shared_opening.hello.signature.as_bytes()].concat();
    second_relay.send(frame(shared_hello)).await.unwrap();
    let answer = timeout(Duration::from_secs(3), async {
        loop {
            let packet = second_relay.next().await.unwrap().unwrap().into_data();
            if !is_private_teardown(&packet) { break packet; }
        }
    }).await.unwrap();
    assert_eq!(answer[165], 22);
    let (key_text, sig_text) = std::str::from_utf8(&answer[166..]).unwrap().split_once('\n').unwrap();
    let mut channel = shared_opening.finish(desktop_key.as_bytes(), &crate::mesh_crypto::Handshake {
        key: key_text.into(), signature: sig_text.into(),
    }).unwrap();
    let stream = channel.session_id();
    let encode = |channel: &mut crate::mesh_crypto::Channel, text: &str| {
        [&[23], stream.as_bytes(), &channel.seal_control(text).unwrap()].concat()
    };
    second_relay.send(frame(encode(&mut channel, crate::mesh_crypto::OPEN_GROUP))).await.unwrap();
    let answer = timeout(Duration::from_secs(3), async {
        loop {
            let packet = second_relay.next().await.unwrap().unwrap().into_data();
            if !is_private_teardown(&packet) { break packet; }
        }
    }).await.unwrap();
    assert_eq!(answer[165], 23);
    assert_eq!(channel.open_control(&answer[210..]).unwrap(), crate::mesh_crypto::READY_GROUP);
    timeout(Duration::from_secs(3), async {
        while !group_mesh.group_chat.chat.connected_peers().contains(&second_id) {
            tokio::time::sleep(Duration::from_millis(10)).await;
        }
    }).await.unwrap();
    let status=shared.lock().unwrap().device_snapshots(true).into_iter().find(|row|row.device.device_id==second_id).unwrap();
    assert_eq!(status.network_transport, Some("Wi-Fi"));
    assert!(!status.connected && status.transport.is_none(), "a shared endpoint must not enable private commands");
    group_mesh.group_chat.send("在共享会话发出").unwrap();
    let id = timeout(Duration::from_secs(3), async {
        loop {
            let packet = second_relay.next().await.unwrap().unwrap().into_data();
            if is_private_teardown(&packet) { continue; }
            let body = channel.open_control(&packet[210..]).unwrap();
            if let Ok(crate::chat::Control::Chat { id, text, .. }) = crate::chat::Control::parse(&body) {
                assert_eq!(text, "在共享会话发出");
                break id;
            }
        }
    }).await.unwrap();
    let ack = serde_json::json!({"v":1,"type":"chat_ack","id":id}).to_string();
    second_relay.send(frame(encode(&mut channel, &ack))).await.unwrap();
    timeout(Duration::from_secs(3), async {
        while !group_mesh.group_chat.chat.snapshot().iter().any(|row| row.status == "delivered") {
            tokio::time::sleep(Duration::from_millis(10)).await;
        }
    }).await.unwrap();
    assert!(!chat.snapshot().iter().any(|row| row.text == "在共享会话发出"));
    second_relay.send(frame(encode(&mut channel, crate::mesh_crypto::CLOSE))).await.unwrap();
    timeout(Duration::from_secs(3),async {
        while group_mesh.group_chat.chat.connected_peers().contains(&second_id) {tokio::time::sleep(Duration::from_millis(10)).await;}
    }).await.unwrap();
    assert_eq!(shared.lock().unwrap().device_snapshots(true).into_iter().find(|r|r.device.device_id==second_id).unwrap().network_transport,Some("Wi-Fi"));

    let mut resume = connect(port,identity.certificate.clone()).await; authenticate(&mut resume,&key,"").await;
    assert!(resume.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    assert!(control.request_route("蓝牙").is_err(),"old peer must not receive an unknown control frame");
    resume.send(Message::Text("{\"type\":\"revoke\"}".into())).await.unwrap();
    assert!(resume.next().await.unwrap().unwrap().into_text().unwrap().contains("revoked"));
    assert!(!matches!(timeout(Duration::from_secs(2), first_relay.next()).await.unwrap(), Some(Ok(Message::Binary(_)))));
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

#[tokio::test(flavor="multi_thread",worker_threads=2)]
#[ignore="API36 LanTransferDeviceTest; isolated identity and generated files only"]
async fn android_lan_speed_resume_host(){
    let root=bridge_root("lan-speed-resume");
    let received=root.join("received");
    let fixtures=root.join("fixtures");
    std::fs::create_dir_all(&received).unwrap();std::fs::create_dir_all(&fixtures).unwrap();
    let source=fixtures.join("pc-retry-test.bin");
    std::fs::File::create(&source).unwrap().set_len(80*1024*1024).unwrap();
    let mut service=SessionService::isolated(root.join("state"),received);
    service.files.set_resume(true).unwrap();
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Speed Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("bridge.json"),&serde_json::to_vec(&serde_json::json!({"qr":serde_json::to_string(&qr).unwrap()})).unwrap()).unwrap();
    let mut requested=false;let mut sent=false;let mut retried=false;let mut displayed=false;
    let result=timeout(Duration::from_secs(240),async {
        while !root.join("stop").exists(){
            if let Some(peer)=service.snapshot().devices.into_iter().find(|p|p.connected){
                let id=peer.device.device_id;
                if !requested && peer.speed_detail.is_some(){requested=service.request_speed(&id).is_ok()}
                displayed|=peer.speed_detail.as_deref().is_some_and(|v|v.contains("手机下载") && v.contains("手机上传"));
                let tasks=service.files.snapshot().tasks;
                if !sent && tasks.iter().any(|p|p.name.starts_with("retry-") && p.phase=="completed" && p.direction=="receive"){
                    sent=service.files.send_path(&id,source.clone()).is_ok()
                }
                if !retried {
                    if let Some(row)=tasks.iter().find(|p|p.name=="pc-retry-test.bin" && p.retryable && p.phase=="failed"){
                        retried=service.files.retry(&id,&row.id).is_ok();
                    }
                }
            }
            tokio::time::sleep(Duration::from_millis(50)).await;
        }
    }).await;
    service.stop().await;
    assert!(!root.join("received").read_dir().unwrap().flatten().any(|entry| entry.file_name().to_string_lossy().starts_with("LinkOS-speed-")));
    assert!(result.is_ok() && requested && displayed && sent && retried,"requested {requested}, displayed {displayed}, sent {sent}, retried {retried}");
}

#[tokio::test]
#[ignore = "First-stage emulator: peripheral bridge + PeripheralBridgeDeviceTest"]
async fn android_peripheral_host() {
    use crate::peripherals::{PhotoAccess,PreparedPhoto};
    struct VerifyPhoto;
    impl PhotoAccess for VerifyPhoto {
        fn prepare(&self,path:&std::path::Path)->Result<Box<dyn PreparedPhoto>,String>{
            let image=image::ImageReader::open(path).map_err(|e|e.to_string())?.decode().map_err(|e|e.to_string())?;
            assert!(image.width()>0 && image.height()>0);Ok(Box::new(VerifyPhoto))
        }
    }
    impl PreparedPhoto for VerifyPhoto{fn commit(&self)->Result<(),String>{Ok(())}}
    let root=bridge_root("peripheral-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::with_received_dir(root.join("identity"),root.join("Received"));
    service.port=bridge_port();service.peripherals.photo_access(Arc::new(VerifyPhoto));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Peripheral Test PC".into()).unwrap();
    let qr={let s=service.shared.as_ref().unwrap().lock().unwrap();serde_json::to_vec(&s.ticket.as_ref().unwrap().qr).unwrap()};
    crate::trust::atomic_write(&root.join("qr.json"),&qr).unwrap();println!("ANDROID_PERIPHERAL_READY");
    // The system-photo path now explicitly shares the camera app's screen. This
    // protocol host consumes bounded units; actual decoding/display is covered by
    // photo-preview-device-test.mjs against the real EXE.
    let video_sink=consume_test_video(service.video.clone());
    let result=timeout(Duration::from_secs(180),async {
        let device=loop{if let Some(d)=service.peripherals.snapshot().devices.first(){break d.clone()}tokio::time::sleep(Duration::from_millis(50)).await;};
        if std::env::var("LINKOS_SYSTEM_PHOTO_CANCEL_FIRST").as_deref()==Ok("1") {
            let cancelled=service.peripherals.request(&device,"photo","",0,None).unwrap();
            loop {let row=service.peripherals.snapshot().requests.into_iter().find(|r|r.id==cancelled).unwrap();if row.phase=="stopped"{break}assert_ne!(row.phase,"failed","{}",row.detail);tokio::time::sleep(Duration::from_millis(50)).await;}
        }
        let photo=service.peripherals.request(&device,"photo","",0,None).unwrap();
        let row=loop {service.peripherals.tick();let row=service.peripherals.snapshot().requests.into_iter().find(|r|r.id==photo).unwrap();if row.phase=="completed"{break row}assert!(!["failed","stopped"].contains(&row.phase.as_str()),"{}",row.detail);tokio::time::sleep(Duration::from_millis(50)).await;};
        assert!(row.clipboard);assert!(std::path::Path::new(&row.location).exists());
        let roots=service.peripherals.request(&device,"roots","",0,None).unwrap();
        let storage=loop{let row=service.peripherals.snapshot().requests.into_iter().find(|r|r.id==roots).unwrap();if row.phase=="completed"{assert!(row.entries.iter().all(|entry|entry.directory));break row.entries.into_iter().find(|e|e.name=="手机共享存储").expect("Fixture requires authorized shared storage")}assert_ne!(row.phase,"failed","{}",row.detail);tokio::time::sleep(Duration::from_millis(50)).await;};
        let listing=service.peripherals.request(&device,"list",&storage.id,0,None).unwrap();
        let folder=loop{let row=service.peripherals.snapshot().requests.into_iter().find(|r|r.id==listing).unwrap();if row.phase=="completed"{break row.entries.into_iter().find(|e|e.name=="LinkOS_Isolation_Test").expect("Missing isolated test directory")}assert_ne!(row.phase,"failed","{}",row.detail);tokio::time::sleep(Duration::from_millis(50)).await;};
        let mut entries=Vec::new();let mut offset=0;let mut pages=0;
        loop {
            let listing=service.peripherals.request(&device,"list",&folder.id,offset,None).unwrap();
            let row=loop{let row=service.peripherals.snapshot().requests.into_iter().find(|r|r.id==listing).unwrap();if row.phase=="completed"{break row}assert_ne!(row.phase,"failed","{}",row.detail);tokio::time::sleep(Duration::from_millis(50)).await;};
            assert!(serde_json::to_vec(&row.entries).unwrap().len()<4096);
            pages+=1;entries.extend(row.entries);
            if let Some(next)=row.next {assert!(next>offset);offset=next;}else{break}
        }
        assert_eq!(entries.len(),50);assert!(pages>1);
        assert!(entries.iter().all(|e|e.name.starts_with("file_") && e.size==9));
        let listing_bytes=serde_json::to_vec(&entries).unwrap().len();assert!(listing_bytes>4096);
        let bad=service.peripherals.request(&device,"fetch",&"a".repeat(32),0,None).unwrap();
        loop{let row=service.peripherals.snapshot().requests.into_iter().find(|r|r.id==bad).unwrap();if row.phase=="failed"{break}tokio::time::sleep(Duration::from_millis(50)).await;}
        crate::trust::atomic_write(&root.join("result.json"),&serde_json::to_vec(&serde_json::json!({"photo":row.location,"clipboard":"prepared-image callback only; OS clipboard pending real-device test","roots":"authorized shared storage","listing_entries":entries.len(),"listing_bytes":listing_bytes,"forged_entry":"rejected"})).unwrap()).unwrap();
        println!("ANDROID_PERIPHERAL_PHOTO_VERIFIED");
        while !root.join("done").exists(){tokio::time::sleep(Duration::from_millis(100)).await;}
    }).await;
    video_sink.abort();let _=video_sink.await;
    service.stop().await;assert!(result.is_ok(),"Peripheral bridge timed out");
}

#[tokio::test]
#[ignore = "API36 CameraFlipBridgeDeviceTest; adjacent matching native helper; queue required"]
async fn android_camera_flip_host() {
    let root=bridge_root("camera-flip-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));
    service.port=bridge_port();service.start("127.0.0.1".into()).await.unwrap();service.qr("Camera Flip Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    println!("ANDROID_CAMERA_FLIP_READY");
    let result=timeout(Duration::from_secs(120),async {
        let device=loop{if let Some(d)=service.peripherals.snapshot().devices.first(){break d.clone()}tokio::time::sleep(Duration::from_millis(50)).await;};
        let camera=service.peripherals.request(&device,"camera","",0,None).unwrap();
        async fn wait(h:&Arc<crate::peripherals::Hub>,id:&str,phase:&str)->crate::peripherals::ResultRow {
            timeout(Duration::from_secs(25),async {loop{h.tick();let r=h.snapshot().requests.into_iter().find(|r|r.id==id).unwrap();if r.phase==phase{return r}assert!(!["failed","stopped"].contains(&r.phase.as_str()),"{}",r.detail);tokio::time::sleep(Duration::from_millis(50)).await;}}).await.unwrap()
        }
        let first=wait(&service.peripherals,&camera,"streaming").await;
        let mut counts=vec![first.packets];
        for facing in ["前置","后置"] {
            let flip=service.peripherals.request(&device,"camera_flip",&camera,0,None).unwrap();
            assert!(service.peripherals.request(&device,"camera_flip",&camera,0,None).is_err());
            let completed=wait(&service.peripherals,&flip,"completed").await;assert!(completed.detail.contains(facing));
            tokio::time::sleep(Duration::from_millis(1200)).await;
            let row=wait(&service.peripherals,&camera,"streaming").await;
            assert!(row.packets>*counts.last().unwrap());assert!(!row.preview.is_empty());counts.push(row.packets);
        }
        service.peripherals.request(&device,"stop",&camera,0,None).unwrap();
        assert!(service.peripherals.request(&device,"camera_flip",&camera,0,None).is_err());
        crate::trust::atomic_write(&root.join("result.json"),&serde_json::to_vec(&serde_json::json!({"camera":camera,"packets_back_front_back":counts,"duplicate_and_stopped_rejected":true,"native_bridge":"matching installed helper; frames accepted, system consumer not verified"})).unwrap()).unwrap();
        while !root.join("done").exists(){tokio::time::sleep(Duration::from_millis(100)).await;}
    }).await;
    service.stop().await;assert!(result.is_ok(),"camera flip bridge timed out");
}

#[tokio::test]
#[ignore = "API36 SingleEndDeviceTest; adjacent native helper and signed virtual audio receiver; FIFO required"]
async fn android_single_end_host() {
    use crate::peripherals::{PhotoAccess,PreparedPhoto};
    struct Photo;
    impl PhotoAccess for Photo {fn prepare(&self,path:&std::path::Path)->Result<Box<dyn PreparedPhoto>,String>{
        let image=image::ImageReader::open(path).map_err(|e|e.to_string())?.decode().map_err(|e|e.to_string())?;
        assert!(image.width()>0 && image.height()>0);Ok(Box::new(Photo))
    }}
    impl PreparedPhoto for Photo {fn commit(&self)->Result<(),String>{Ok(())}}
    let root=bridge_root("single-end-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));
    service.port=bridge_port();service.peripherals.photo_access(Arc::new(Photo));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Single End Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    async fn wait_row(h:&Arc<crate::peripherals::Hub>,op:&str,except:&str)->crate::peripherals::ResultRow {
        timeout(Duration::from_secs(30),async {loop {h.tick();if let Some(r)=h.snapshot().requests.into_iter().find(|r|r.op==op && r.id!=except && r.phase!="failed" && (op!="microphone" || r.phase=="streaming")){return r}tokio::time::sleep(Duration::from_millis(40)).await;}}).await.unwrap()
    }
    async fn completed(h:&Arc<crate::peripherals::Hub>,id:&str,phase:&str)->crate::peripherals::ResultRow {
        timeout(Duration::from_secs(30),async {loop {h.tick();let r=h.snapshot().requests.into_iter().find(|r|r.id==id).unwrap();if r.phase==phase && (phase!="streaming" || r.packets>=3){return r}assert!(!["failed","stopped"].contains(&r.phase.as_str()),"{}",r.detail);tokio::time::sleep(Duration::from_millis(40)).await;}}).await.unwrap()
    }
    let video_sink=consume_test_video(service.video.clone());
    let result=timeout(Duration::from_secs(180),async {
        let photo=wait_row(&service.peripherals,"photo","").await;
        let photo=completed(&service.peripherals,&photo.id,"completed").await;
        assert!(std::path::Path::new(&photo.location).is_file());assert!(photo.clipboard);
        let mic=wait_row(&service.peripherals,"microphone","").await;
        let mic=completed(&service.peripherals,&mic.id,"streaming").await;
        service.peripherals.request(&mic.device,"stop",&mic.id,0,None).unwrap();
        tokio::time::sleep(Duration::from_millis(1000)).await;
        let pc_mic=service.peripherals.request(&mic.device,"microphone","",0,None).unwrap();
        let pc=completed(&service.peripherals,&pc_mic,"streaming").await;
        service.peripherals.request(&mic.device,"stop",&pc_mic,0,None).unwrap();
        timeout(Duration::from_secs(20),async {while !service.clipboard.snapshot().ready {tokio::time::sleep(Duration::from_millis(30)).await;}}).await.unwrap();
        timeout(Duration::from_secs(10),async {while service.clipboard.snapshot().device.is_some(){tokio::time::sleep(Duration::from_millis(30)).await;}}).await.unwrap();
        tokio::time::sleep(Duration::from_millis(500)).await;
        service.clipboard.select(Some(mic.device.clone())).unwrap();
        timeout(Duration::from_secs(10),async {while !service.clipboard.snapshot().ready {tokio::time::sleep(Duration::from_millis(30)).await;}}).await.unwrap();
        timeout(Duration::from_secs(10),async {while service.clipboard.snapshot().device.is_some(){tokio::time::sleep(Duration::from_millis(30)).await;}}).await.unwrap();
        let direct=service.peripherals.request(&mic.device,"photo","",0,None).unwrap();
        let direct=completed(&service.peripherals,&direct,"completed").await;
        assert!(std::path::Path::new(&direct.location).is_file());assert!(direct.clipboard);
        crate::trust::atomic_write(&root.join("result.json"),&serde_json::to_vec(&serde_json::json!({"phone_photo":photo.location,"desktop_photo":direct.location,"phone_mic_packets":mic.packets,"desktop_mic_packets":pc.packets,"clipboard_either_end":true,"clipboard":"settings and negotiated readiness only; native text adapter covered separately","system_audio":"PCM reception only, physical sound pending"})).unwrap()).unwrap();
        while !root.join("done").exists(){tokio::time::sleep(Duration::from_millis(100)).await;}
    }).await;
    video_sink.abort();let _=video_sink.await;
    service.stop().await;assert!(result.is_ok(),"single-end bridge timed out");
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
    let task=tokio::spawn(serve(listener,TlsAcceptor::from(identity.config.clone()),identity.id.clone(),shared.clone(),stop,service.changes.clone(),None));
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
    let peer = service.snapshot().devices[0].device.device_id.clone();
    service.chat.send(&peer, "Wi-Fi while the target is opening".into()).unwrap();
    assert!(wifi.next().await.unwrap().unwrap().into_text().unwrap().contains("Wi-Fi while the target is opening"));
    assert_eq!(service.snapshot().devices[0].transport.as_deref(), Some("Wi-Fi"));
    authenticate(&mut bt,&key,"").await;
    assert!(bt.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    assert_eq!(shared.lock().unwrap().sessions.len(),1);
    assert_eq!(service.snapshot().devices[0].transport.as_deref(),Some("蓝牙"));
    assert!(timeout(Duration::from_millis(50), wifi.next()).await.is_err());
    let _ = wifi.close(None).await;
    bt.send(Message::Text(r#"{"v":1,"type":"chat","id":"1234567890abcdef1234567890abcdef","text":"蓝牙接续"}"#.into())).await.unwrap();
    assert!(matches!(crate::chat::Control::parse(&bt.next().await.unwrap().unwrap().into_text().unwrap()).unwrap(), crate::chat::Control::Ack { .. }));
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
async fn raw_tls_without_http_sends_and_receives_full_file_chunks_and_keeps_chat() {
    use crate::transfer_protocol::{self as fp,Control};
    use sha2::{Digest,Sha256};
    let dir=temp_dir("raw-tls");let received=dir.join("Received");
    let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    let ticket=ticket(&identity.id,"bt://02:12:34:56:78:9A/linkos");let token=ticket.qr.token.clone();
    let files=crate::transfer::Hub::new(dir.clone(),received.clone());
    let sender=files.clone();
    let test_video=Arc::new(crate::screen_video::Hub::default());
    let shared=Arc::new(Mutex::new(Shared{mesh:Arc::default(),reverse_desktop:crate::reverse_desktop::Hub::new(),games:crate::games::Hub::new(dir.clone()),modules:crate::optional_modules::Hub::new(dir.clone()),own_name:watch::channel("Test PC".into()).0,notifications:crate::notifications::Hub::new(),audio:Arc::new(crate::audio_share::Hub::default()),video:test_video.clone(),mirror:crate::mirror::Hub::new(test_video),screen:Arc::new(crate::screen::Hub::default()),peripherals:crate::peripherals::Hub::new(dir.clone(),files.clone()),clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)),slots:Arc::new(Semaphore::new(16)),chat:Arc::new(crate::chat::Hub::default()),files,trust:TrustStore::open(dir.join("trusted_devices.json")).unwrap(),ticket:Some(ticket),sessions:BTreeMap::new(),fault:None}));
    let (client,server)=tokio::io::duplex(131072);let acceptor=TlsAcceptor::from(identity.config);let server_id=identity.id.clone();let shared_server=shared.clone();
    let task=tokio::spawn(async move {
        let stream=bluetooth_bootstrap(server,&shared_server).await.unwrap().unwrap();
        let tls=acceptor.accept(stream).await.unwrap();
        let config=WebSocketConfig::default().max_message_size(Some(fp::CHUNK+fp::HEADER)).max_frame_size(Some(fp::CHUNK+fp::HEADER));
        let ws=WebSocketStream::from_raw_socket(tls,tokio_tungstenite::tungstenite::protocol::Role::Server,Some(config)).await;
        authenticated_experience(ws,server_id,shared_server,watch::channel(0).0,"蓝牙",false,false,true).await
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
    let id="a".repeat(32);
    let bytes: Vec<u8>=(0..122_187).map(|n| (n % 251) as u8).collect();
    ws.send(Message::Text(Control::Offer{resume:false, content:None,v:1,id:id.clone(),name:"auto.txt".into(),size:bytes.len() as u64,sha256:format!("{:x}",Sha256::digest(&bytes))}.text().into())).await.unwrap();
    assert!(matches!(file_control(&mut ws).await,Control::Accept{..}));
    for (index, payload) in bytes.chunks(fp::CHUNK).enumerate() {
        let offset=(index*fp::CHUNK) as u64;
        ws.send(Message::Binary(fp::chunk(&id,offset,payload).unwrap().into())).await.unwrap();
        assert!(matches!(file_control(&mut ws).await,Control::Ack{offset: ack,..} if ack==offset+payload.len() as u64));
    }
    ws.send(Message::Text(Control::Finish{v:1,id}.text().into())).await.unwrap();assert!(matches!(file_control(&mut ws).await,Control::Complete{..}));
    assert_eq!(std::fs::read(received.join("auto.txt")).unwrap(),bytes);
    let source=dir.join("send.txt");
    std::fs::write(&source,&bytes).unwrap();
    sender.save_to_phone(&device,source).unwrap();
    let Control::Offer{id,size,content:Some(content),..}=file_control(&mut ws).await else {panic!("expected outgoing save offer")};
    assert_eq!(size,bytes.len() as u64);
    assert_eq!(content.purpose,"save");
    ws.send(Message::Text(Control::Accept{v:1,id:id.clone()}.text().into())).await.unwrap();
    let mut written=0;
    while written<bytes.len() {
        let frame=timeout(Duration::from_secs(5),ws.next()).await.unwrap().unwrap().unwrap().into_data();
        let (chunk_id,offset,payload)=fp::decode(&frame).unwrap();
        assert_eq!(chunk_id,id);
        assert_eq!(offset,written as u64);
        assert_eq!(payload,&bytes[written..written+payload.len()]);
        written+=payload.len();
        ws.send(Message::Text(Control::Ack{v:1,id:id.clone(),offset:written as u64}.text().into())).await.unwrap();
    }
    assert!(matches!(file_control(&mut ws).await,Control::Finish{..}));
    ws.send(Message::Text(Control::Complete{v:1,id}.text().into())).await.unwrap();
    timeout(Duration::from_secs(5),async {
        while !sender.snapshot().tasks.iter().any(|row|row.name=="send.txt"&&row.phase=="completed") {
            tokio::time::sleep(Duration::from_millis(10)).await;
        }
    }).await.unwrap();
    ws.send(Message::Text(serde_json::json!({"v":1,"type":"chat","id":"10112233445566778899aabbccddeeff","text":"传完文件后继续聊天"}).to_string().into())).await.unwrap();
    assert!(matches!(crate::chat::Control::parse(&ws.next().await.unwrap().unwrap().into_text().unwrap()).unwrap(),crate::chat::Control::Ack{..}));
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
    let test_video=Arc::new(crate::screen_video::Hub::default());
    let shared=Arc::new(Mutex::new(Shared { mesh:Arc::default(), reverse_desktop:crate::reverse_desktop::Hub::new(), games:crate::games::Hub::new(dir.clone()), modules:crate::optional_modules::Hub::new(dir.clone()), own_name:watch::channel("Test PC".into()).0, notifications:crate::notifications::Hub::new(), audio:Arc::new(crate::audio_share::Hub::default()), video:test_video.clone(),mirror:crate::mirror::Hub::new(test_video), screen:Arc::new(crate::screen::Hub::default()), peripherals:crate::peripherals::Hub::new(dir.clone(),files.clone()),clipboard:crate::clipboard::Hub::new(Arc::new(crate::clipboard::Unavailable)), slots:Arc::new(Semaphore::new(16)),chat:Arc::new(crate::chat::Hub::default()),trust:TrustStore::open(dir.join("trusted_devices.json")).unwrap(),ticket:Some(ticket),sessions:BTreeMap::new(),fault:None,files:files.clone()}));
    let (cancel,receiver)=watch::channel(false);let changes=watch::channel(0).0;
    let task=tokio::spawn(serve(listener,TlsAcceptor::from(identity.config),identity.id,shared.clone(),receiver,changes.clone(),None));
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);let mut ws=connect(port,identity.certificate).await;
    let auth=authenticate(&mut ws,&key,&token).await;let device=protocol::fingerprint(&protocol::decode(&auth.public_key).unwrap());ws.next().await.unwrap().unwrap();
    shared.lock().unwrap().trust.auto_receive(&device,false).unwrap();files.auto_receive(&device,false);
    let id="00112233445566778899aabbccddeeff".to_string();let data=vec![37u8;100000];let hash=format!("{:x}",Sha256::digest(&data));
    for round in 0..2 {
        ws.send(Message::Text(Control::Offer{resume:false, content:None,v:1,id:id.clone(),name:"视频.mp4".into(),size:data.len() as u64,sha256:hash.clone()}.text().into())).await.unwrap();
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
    ws.send(Message::Text(Control::Offer{resume:false, content:None,v:1,id:id.clone(),name:"bad.zip".into(),size:0,sha256:"0".repeat(64)}.text().into())).await.unwrap();wait_phase(&files,"offered").await;files.request(&device,Input::Accept(id.clone())).unwrap();file_control(&mut ws).await;
    ws.send(Message::Text(Control::Finish{v:1,id:id.clone()}.text().into())).await.unwrap();assert!(matches!(file_control(&mut ws).await,Control::Error{code,..} if code=="checksum"));assert!(!received.join("bad.zip").exists());
    // Explicit cancellation and identity revocation both clean a partially written file.
    for revoke in [false,true] {
        ws.send(Message::Text(Control::Offer{resume:false, content:None,v:1,id:id.clone(),name:"partial.bin".into(),size:3,sha256:hash.clone()}.text().into())).await.unwrap();wait_phase(&files,"offered").await;files.request(&device,Input::Accept(id.clone())).unwrap();file_control(&mut ws).await;
        ws.send(Message::Binary(fp::chunk(&id,0,b"x").unwrap().into())).await.unwrap();file_control(&mut ws).await;
        if revoke {shared.lock().unwrap().revoke(&device).unwrap();changes.send_modify(|v|*v+=1);} else {ws.send(Message::Text(Control::Cancel{v:1,id:id.clone()}.text().into())).await.unwrap();wait_phase(&files,"cancelled").await;}
        timeout(Duration::from_secs(5),async {while received.join(format!(".linkos-{id}.partial")).exists() {tokio::time::sleep(Duration::from_millis(10)).await;}}).await.unwrap();assert!(!received.join("partial.bin").exists());
    }
    cancel.send(true).unwrap();task.await.unwrap();assert!(dir.starts_with(std::env::temp_dir()));assert!(dir.file_name().unwrap().to_string_lossy().starts_with("linkos-file-tls-"));std::fs::remove_dir_all(dir).unwrap();
}
#[tokio::test]
async fn corrupt_optional_file_settings_do_not_block_session_or_chat() {
    let dir=temp_dir("optional-config");
    let path=dir.join("transfer-settings.json");std::fs::write(&path,b"{broken").unwrap();
    let mut service=SessionService::isolated(dir.clone(),dir.join("received"));
    service.start("127.0.0.1".into()).await.expect("file preferences must not prevent authenticated services");
    assert!(service.snapshot().running);assert_eq!(std::fs::read(&path).unwrap(),b"{broken");
    let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    service.qr("Config isolation".into()).unwrap();
    let token=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.token.clone();
    let port=service.snapshot().wifi_endpoint.split(':').nth(2).unwrap().split('/').next().unwrap().parse().unwrap();
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let mut ws=connect(port,identity.certificate).await;authenticate(&mut ws,&key,&token).await;
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    let device=service.snapshot().devices[0].device.device_id.clone();
    service.chat.send(&device,"chat survives broken file settings".into()).unwrap();
    assert!(timeout(Duration::from_secs(2),ws.next()).await.unwrap().unwrap().unwrap().into_text().unwrap().contains("chat survives"));
    assert!(service.files.request(&device,crate::transfer::Input::Send(dir.join("file"))).is_err());
    assert!(service.files.snapshot().detail.is_some());assert_eq!(std::fs::read(&path).unwrap(),b"{broken");
    ws.close(None).await.ok();
    service.stop().await;std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
async fn untrusted_optional_clipboard_selection_is_disabled_even_when_save_fails(){
    let dir=temp_dir("optional-clipboard-save");let path=dir.join("clipboard-settings.json");
    std::fs::write(&path,serde_json::json!({"v":1,"device":"a".repeat(64)}).to_string()).unwrap();
    let mut service=SessionService::isolated(dir.clone(),dir.join("received"));
    service.clipboard=crate::clipboard::Hub::open(dir.clone(),Arc::new(crate::clipboard::Unavailable)).unwrap();
    // Replace only this test's preference target to force an atomic-save failure.
    std::fs::rename(&path,dir.join("preserved.json")).unwrap();std::fs::create_dir(&path).unwrap();
    service.start("127.0.0.1".into()).await.expect("optional clipboard persistence must not prevent identity/auth startup");
    assert!(service.snapshot().running);assert!(service.clipboard.snapshot().device.is_none());assert!(!service.clipboard.snapshot().ready);
    assert!(service.clipboard.snapshot().detail.contains("保存"));assert!(service.shared.as_ref().unwrap().lock().unwrap().fault.is_none());
    service.stop().await;drop(service);std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
async fn blocked_writer_keeps_reader_and_revocation_responsive(){
    let dir=temp_dir("blocked-writer");let mut service=SessionService::new(dir.clone());
    let shared=service.shared_state().unwrap();let id="a".repeat(64);let t=ticket(&id,"bt://02:12:34:56:78:9A/linkos");let token=t.qr.token.clone();shared.lock().unwrap().ticket=Some(t);
    let (client,server)=tokio::io::duplex(512);let state=shared.clone();let changes=service.changes.clone();
    let task=tokio::spawn(async move{let ws=WebSocketStream::from_raw_socket(server,tokio_tungstenite::tungstenite::protocol::Role::Server,None).await;authenticated(ws,id,state,changes,"蓝牙").await});
    let mut ws=WebSocketStream::from_raw_socket(client,tokio_tungstenite::tungstenite::protocol::Role::Client,None).await;
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);authenticate(&mut ws,&key,&token).await;
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    let device=shared.lock().unwrap().trust.list()[0].device_id.clone();
    service.chat.send(&device,"x".repeat(2048)).unwrap(); // cannot fit; client intentionally stops reading
    tokio::time::sleep(Duration::from_millis(100)).await;
    ws.send(Message::Text(serde_json::json!({"v":1,"type":"chat","id":"b".repeat(32),"text":"reader alive"}).to_string().into())).await.unwrap();
    timeout(Duration::from_millis(700),async{while !service.chat.snapshot().iter().any(|row|row.text=="reader alive"){tokio::time::sleep(Duration::from_millis(10)).await}}).await.expect("write stall blocked the reader");
    shared.lock().unwrap().revoke(&device).unwrap();service.changes.send_modify(|v|*v+=1);
    timeout(Duration::from_millis(700),task).await.expect("write stall blocked revocation").unwrap().unwrap();
    drop(ws);drop(service);drop(shared);std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
#[ignore = "First-stage real API36 DirectShareBridgeDeviceTest, queue required"]
async fn android_direct_share_host(){
    let root=bridge_root("direct-share-device");std::fs::create_dir_all(root.join("received")).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));service.port=0;
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Direct Share Test PC".into()).unwrap();
    let qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let state=Arc::new(tokio::sync::Mutex::new(service));
    let handler:crate::local_api::Handler={let state=state.clone();Arc::new(move|command|{let state=state.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})})};
    let api=crate::local_api::Server::start(root.join("state"),handler).await.unwrap();
    crate::trust::atomic_write(&root.join("ready.json"),br#"{"ready":true}"#).unwrap();
    let result=timeout(Duration::from_secs(180),async{while !root.join("host-finish").exists(){tokio::time::sleep(Duration::from_millis(100)).await;}}).await;
    let valid={let s=state.lock().await;let links=s.chat.snapshot();let files=s.files.snapshot();
        links.iter().any(|l|!l.outgoing && l.text=="https://example.com/phone-share") && links.iter().any(|l|l.outgoing && l.text=="https://example.com/desktop-share" && l.status=="delivered") && files.tasks.iter().filter(|t|t.direction=="receive" && t.phase=="completed").count()==2};
    api.stop().await;state.lock().await.stop().await;let _=std::fs::remove_file(root.join("qr.json"));
    result.expect("direct share host timed out");assert!(valid,"direct share transport did not finish");
}

#[tokio::test]
#[ignore = "First-stage real API36 AlbumBackupBridgeDeviceTest, queue required"]
async fn android_album_backup_host() {
    let root=bridge_root("album-backup-device");std::fs::create_dir_all(&root).unwrap();
    std::fs::create_dir_all(root.join("received")).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));
    service.port=bridge_port();service.start("127.0.0.1".into()).await.unwrap();service.qr("Album Backup Test PC".into()).unwrap();
    let qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    println!("ANDROID_ALBUM_BACKUP_READY");
    let result=tokio::time::timeout(Duration::from_secs(180),async{
        let device=loop{if let Some(d)=service.snapshot().devices.into_iter().find(|d|d.connected){break d.device.device_id}tokio::time::sleep(Duration::from_millis(100)).await;};
        let batch=service.album.scan(device.clone()).unwrap();
        loop{let s=service.album.snapshot();if s.phase=="selecting"{break}assert_ne!(s.phase,"failed","{}",s.detail);tokio::time::sleep(Duration::from_millis(100)).await;}
        let query=crate::album_backup::CatalogQuery{id:batch.clone(),offset:0,from:None,to:None};
        let page=service.album.catalog(&query).unwrap();assert_eq!(page.selected,0);assert_eq!(page.total,2,"fixture-only MediaStore required");
        service.album.select(&batch,&[page.entries[0].entry.id.clone()],true).unwrap();assert_eq!(service.album.snapshot().selected,1);
        service.album.select_range(&query,true).unwrap();service.album.begin(&batch,root.clone()).unwrap();service.album.pause(&batch).unwrap();
        loop{let s=service.album.snapshot();if s.phase=="paused"{break}assert_ne!(s.phase,"failed","{}",s.detail);tokio::time::sleep(Duration::from_millis(50)).await;}
        assert_eq!(service.album.snapshot().cleaned,0);service.album.resume(&batch).unwrap();
        loop{let s=service.album.snapshot();if s.phase=="completed"{assert_eq!(s.failed,0,"{:?}",s.errors);break}assert_ne!(s.phase,"failed","{}",s.detail);tokio::time::sleep(Duration::from_millis(100)).await;}
        let s=service.album.snapshot();assert!(s.completed>=2);assert_eq!(s.cleaned,0);
        let manifest:serde_json::Value=serde_json::from_slice(&std::fs::read(PathBuf::from(&s.directory).join("manifest.json")).unwrap()).unwrap();
        for name in ["LinkOSAlbumBridge-image.jpg","LinkOSAlbumBridge-video.mp4"] {
            let f=manifest["files"].as_array().unwrap().iter().find(|f|f["name"]==name).unwrap();
            let (size,hash)=crate::album_backup::hash(std::path::Path::new(f["path"].as_str().unwrap())).unwrap();
            assert_eq!(f["size"].as_u64().unwrap(),size);assert_eq!(f["sha256"].as_str().unwrap(),hash);
        }
        service.chat.send(&device,"album-default-preserved".into()).unwrap();
        loop{if service.chat.snapshot().iter().any(|m|m.text=="album-originals-checked"){break}tokio::time::sleep(Duration::from_millis(100)).await;}
        // Fail closed on any pre-existing emulator media: only these two owned fixtures may delete.
        assert_eq!(s.completed,2,"cleanup test requires fixture-only MediaStore");
        let confirmation=service.album.prepare(&s.id).unwrap();assert_eq!(confirmation.count,2);
        service.album.cleanup(&s.id,&confirmation.token).unwrap();
        loop{let c=service.album.snapshot();if c.phase=="cleaned"{assert_eq!(c.cleaned,2);break}assert_ne!(c.phase,"failed","{}",c.detail);tokio::time::sleep(Duration::from_millis(100)).await;}
        service.chat.send(&device,"album-test-done".into()).unwrap();
        crate::trust::atomic_write(&root.join("result.json"),&serde_json::to_vec(&serde_json::json!({"phase":"cleaned","completed":s.completed,"cleaned":2,"real_tls":true,"phone_originals":"verified unchanged BEFORE optional cleanup","deletion":"only owned image+video fixtures, explicit token and Android system grant, reverified commit"})).unwrap()).unwrap();
        tokio::time::sleep(Duration::from_secs(2)).await;
    }).await;
    service.stop().await;assert!(result.is_ok(),"album bridge timed out");
}

#[path="session_module_tests.rs"] mod optional_module_tests;

#[path="session_game_tests.rs"]mod games;
