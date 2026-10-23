use super::*;

#[tokio::test]
async fn call_alpn_keeps_legacy_content_and_name_fallback(){
    use tokio_rustls::TlsConnector;
    use rustls::pki_types::ServerName;
    let dir=std::env::temp_dir().join(format!("linkos-call-alpn-{}-{}",std::process::id(),now()));
    let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    let all=vec![protocol::CALL_NOTIFICATIONS_ALPN,protocol::CONTENT_ALPN,protocol::NAME_SYNC_ALPN];
    let cases=vec![(all.clone(),all.clone(),Some(protocol::CALL_NOTIFICATIONS_ALPN)),(vec![protocol::CONTENT_ALPN],all.clone(),Some(protocol::CONTENT_ALPN)),(vec![protocol::NAME_SYNC_ALPN],all.clone(),Some(protocol::NAME_SYNC_ALPN)),(vec![],all.clone(),None),(all,vec![protocol::CONTENT_ALPN],Some(protocol::CONTENT_ALPN))];
    for (server_protocols,client_protocols,expected) in cases {
        let mut config=(*identity.config).clone();config.alpn_protocols=server_protocols.iter().map(|p|p.to_vec()).collect();let acceptor=TlsAcceptor::from(Arc::new(config));
        let (client,server)=tokio::io::duplex(65536);
        let job=tokio::spawn(async move{acceptor.accept(server).await.unwrap().get_ref().1.alpn_protocol().map(|p|p.to_vec())});
        let mut roots=rustls::RootCertStore::empty();roots.add(identity.certificate.clone()).unwrap();
        let mut client_config=rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider())).with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();client_config.alpn_protocols=client_protocols.iter().map(|p|p.to_vec()).collect();
        let connection=TlsConnector::from(Arc::new(client_config)).connect(ServerName::try_from("127.0.0.1").unwrap(),client).await.unwrap();
        assert_eq!(connection.get_ref().1.alpn_protocol(),expected);assert_eq!(job.await.unwrap().as_deref(),expected);
    }
    std::fs::remove_dir_all(dir).unwrap();
}

/// Real API36 telephony + NLS + pinned TLS + authenticated loopback API host.
/// The driver uses emulator GSM commands, never a real outbound phone call.
#[tokio::test]
#[ignore="FIFO; API36 PhoneCallBridgeDeviceTest and scripts/check-phone-control.py"]
async fn android_phone_call_host(){
    let root=PathBuf::from(std::env::var_os("LINKOS_BRIDGE_OUTPUT").expect("isolated bridge output required"));
    std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("identity"),root.join("Received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Phone Control Test PC".into()).unwrap();
    let mut qr={let s=service.shared.as_ref().unwrap().lock().unwrap();s.ticket.as_ref().unwrap().qr.clone()};
    qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let state=Arc::new(tokio::sync::Mutex::new(service));let handler_state=state.clone();
    let handler:crate::local_api::Handler=Arc::new(move|command|{let state=handler_state.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})});
    let api=crate::local_api::Server::start(root.join("api"),handler).await.unwrap();
    let result=timeout(Duration::from_secs(240),async {
        let shared=state.lock().await.shared.as_ref().unwrap().clone();
        let device=loop{if let Some(device)=shared.lock().unwrap().trust.list().first().map(|d|d.device_id.clone()){break device}tokio::time::sleep(Duration::from_millis(100)).await;};
        state.lock().await.notification_permission(device,true).unwrap();
        loop{
            if state.lock().await.notifications.calls_snapshot()["ready"]==true{break}
            tokio::time::sleep(Duration::from_millis(100)).await;
        }
        crate::trust::atomic_write(&root.join("ready.json"),br#"{"ready":true}"#).unwrap();
        while !root.join("stop").exists(){tokio::time::sleep(Duration::from_millis(100)).await;}
    }).await;
    api.stop().await;state.lock().await.stop().await;
    assert!(result.is_ok(),"phone control driver timed out");
}
