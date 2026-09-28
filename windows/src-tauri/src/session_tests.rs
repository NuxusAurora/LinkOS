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
    Ticket { qr: PairingQr { v:1, name:"Test PC".into(), server_id:id.into(), endpoint:endpoint.into(), token:protocol::random().unwrap(), expires:now()+120 }, deadline:Instant::now()+Duration::from_secs(120) }
}

#[test]
fn token_is_single_use_and_store_survives_restart() {
    let dir = temp_dir("authorize"); let path = dir.join("trusted_devices.json");
    let mut s = Shared { trust:TrustStore::open(path.clone()).unwrap(), ticket:Some(ticket("server", "wss://127.0.0.1:5/linkos")), sessions:BTreeMap::new(), fault:None };
    let key = SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let token = s.ticket.as_ref().unwrap().qr.token.clone();
    let a = auth(&key,"server","challenge",&token); let id = protocol::fingerprint(&protocol::decode(&a.public_key).unwrap());
    let resume = auth(&key,"server","challenge","");
    assert!(s.authorize(&resume,id.clone(),Instant::now()).is_err());
    assert!(s.authorize(&a,id.clone(),Instant::now()+Duration::from_secs(121)).is_err());
    assert!(s.authorize(&a,id.clone(),Instant::now()).is_ok());
    assert!(s.authorize(&a,id.clone(),Instant::now()).is_err());
    s.trust = TrustStore::open(path.clone()).unwrap();
    assert!(s.authorize(&resume,id.clone(),Instant::now()).is_ok());
    s.sessions.insert("old-connection".into(),id.clone()); s.revoke(&id).unwrap();
    assert!(s.sessions.is_empty());
    assert!(s.authorize(&resume,id,Instant::now()).is_err());
    std::fs::remove_file(path).unwrap(); std::fs::remove_dir(dir).unwrap();
}

type Client = WebSocketStream<tokio_rustls::client::TlsStream<TcpStream>>;
async fn connect(port: u16, cert: rustls::pki_types::CertificateDer<'static>) -> Client {
    let mut roots = rustls::RootCertStore::empty(); roots.add(cert).unwrap();
    let config = rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
        .with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
    let socket = TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
    let tls = TlsConnector::from(Arc::new(config)).connect(ServerName::try_from("127.0.0.1").unwrap(),socket).await.unwrap();
    assert_eq!(tls.get_ref().1.negotiated_cipher_suite().unwrap().suite(),rustls::CipherSuite::TLS13_AES_256_GCM_SHA384);
    client_async(format!("wss://127.0.0.1:{port}/linkos"),tls).await.unwrap().0
}
async fn authenticate(ws: &mut Client, key: &SigningKey, token: &str) -> Auth {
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
    let shared = Arc::new(Mutex::new(Shared { trust:TrustStore::open(dir.join("trusted_devices.json")).unwrap(),ticket:Some(ticket),sessions:BTreeMap::new(),fault:None }));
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
    let root = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../../artifacts/sprint2-device");
    std::fs::create_dir_all(&root).unwrap();
    let mut service = SessionService::new(root.join("identity"));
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
