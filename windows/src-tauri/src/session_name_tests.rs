use super::*;
use tokio_tungstenite::tungstenite::client::IntoClientRequest;

#[tokio::test(flavor="multi_thread",worker_threads=2)]
#[ignore="Official API36 DeviceNameSyncDeviceTest under FIFO; isolated identity only"]
async fn android_name_sync_host() {
    let root=bridge_root("name-sync-device");std::fs::create_dir_all(&root).unwrap();
    let dir=root.join("state");let mut service=SessionService::isolated(dir.clone(),root.join("received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("原电脑".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    let raw=TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap();let raw_port=raw.local_addr().unwrap().port();
    let mut identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();Arc::make_mut(&mut identity.config).alpn_protocols=vec![protocol::NAME_SYNC_ALPN.to_vec()];
    let alpn=tokio::spawn(async move {
        let(stream,_)=raw.accept().await.unwrap();let tls=TlsAcceptor::from(identity.config).accept(stream).await.unwrap();
        assert_eq!(tls.get_ref().1.alpn_protocol(),Some(protocol::NAME_SYNC_ALPN));
        tokio::time::sleep(Duration::from_millis(150)).await;
    });
    crate::trust::atomic_write(&root.join("bridge-name.json"),&serde_json::to_vec(&serde_json::json!({"qr":qr,"raw_port":raw_port})).unwrap()).unwrap();
    let result=timeout(Duration::from_secs(100),async {
        loop {if service.snapshot().devices.first().is_some_and(|d|d.device.device_name=="在线手机"){break}tokio::time::sleep(Duration::from_millis(20)).await;}
        let initial=service.shared.as_ref().unwrap().lock().unwrap().sessions.keys().cloned().collect::<Vec<_>>();
        service.set_name("在线电脑".into()).unwrap();
        loop {if service.snapshot().devices.iter().all(|d|!d.connected){break}tokio::time::sleep(Duration::from_millis(20)).await;}
        service.set_name("离线电脑".into()).unwrap();
        loop {if service.snapshot().devices.first().is_some_and(|d|d.connected && d.device.device_name=="恢复确认手机"){break}tokio::time::sleep(Duration::from_millis(20)).await;}
        let resumed=service.shared.as_ref().unwrap().lock().unwrap().sessions.keys().cloned().collect::<Vec<_>>();assert_ne!(initial,resumed);
        service.set_name("离线同步完成".into()).unwrap();
        loop {if service.snapshot().devices.iter().all(|d|!d.connected){break}tokio::time::sleep(Duration::from_millis(20)).await;}
    }).await;
    service.stop().await;
    if !alpn.is_finished(){alpn.abort();}else{alpn.await.unwrap();}
    assert!(result.is_ok(),"name synchronization bridge timed out");
    crate::trust::atomic_write(&root.join("passed.json"),br#"{"online_both":true,"offline_resume":true,"android_tls_alpn":true}"#).unwrap();
}

async fn connect_names(port:u16,cert:rustls::pki_types::CertificateDer<'static>)->Client {
    let mut roots=rustls::RootCertStore::empty();roots.add(cert).unwrap();
    let config=rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
        .with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
    let socket=TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
    let tls=TlsConnector::from(Arc::new(config)).connect(ServerName::try_from("127.0.0.1").unwrap(),socket).await.unwrap();
    let mut request=format!("wss://127.0.0.1:{port}/linkos").into_client_request().unwrap();
    request.headers_mut().insert("x-linkos-name-sync","1".parse().unwrap());
    let(ws,response)=client_async(request,tls).await.unwrap();assert_eq!(response.headers()["x-linkos-name-sync"],"1");ws
}
async fn text(ws:&mut Client)->String {timeout(Duration::from_secs(2),ws.next()).await.unwrap().unwrap().unwrap().into_text().unwrap().to_string()}

#[test]
fn shared_name_vectors() {
    let contract:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/pairing-v1.json")).unwrap();
    for v in contract["name_sync"]["vectors"].as_array().unwrap() {assert_eq!(protocol::parse_name(v["text"].as_str().unwrap()).is_ok(),v["valid"].as_bool().unwrap(),"{v}");}
}

#[tokio::test]
async fn bluetooth_tls_alpn_is_optional_for_both_legacy_directions() {
    for (server_support,client_support) in [(true,true),(true,false),(false,true)] {
        let dir=temp_dir(&format!("name-alpn-{server_support}-{client_support}"));
        let mut identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
        if server_support {Arc::make_mut(&mut identity.config).alpn_protocols=vec![protocol::NAME_SYNC_ALPN.to_vec()];}
        let mut roots=rustls::RootCertStore::empty();roots.add(identity.certificate).unwrap();
        let mut config=rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider())).with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
        if client_support {config.alpn_protocols=vec![protocol::NAME_SYNC_ALPN.to_vec()];}
        let listener=TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap();let port=listener.local_addr().unwrap().port();
        let expected=if server_support && client_support {Some(protocol::NAME_SYNC_ALPN)}else{None};
        let server=tokio::spawn(async move {let(socket,_)=listener.accept().await.unwrap();let stream=TlsAcceptor::from(identity.config).accept(socket).await.unwrap();assert_eq!(stream.get_ref().1.alpn_protocol(),expected);tokio::time::sleep(Duration::from_millis(20)).await;});
        let socket=TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
        let stream=TlsConnector::from(Arc::new(config)).connect(ServerName::try_from("127.0.0.1").unwrap(),socket).await.unwrap();
        assert_eq!(stream.get_ref().1.alpn_protocol(),expected);drop(stream);server.await.unwrap();std::fs::remove_dir_all(dir).unwrap();
    }
}

#[tokio::test]
async fn bidirectional_name_sync_keeps_session_identity_permissions_and_persists() {
    let dir=temp_dir("name-sync");let mut service=SessionService::isolated(dir.clone(),dir.join("received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("原电脑".into()).unwrap();
    let cert=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap().certificate;
    let port=service.wifi_task.as_ref().unwrap().endpoint.split(':').nth(2).unwrap().split('/').next().unwrap().parse().unwrap();
    let token=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.token.clone();
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    let mut ws=connect_names(port,cert.clone()).await;let auth=authenticate(&mut ws,&key,&token).await;
    let ready=text(&mut ws).await;assert!(ready.contains("ready"));assert_eq!(protocol::parse_name(&text(&mut ws).await).unwrap(),"原电脑");
    let id=protocol::fingerprint(&protocol::decode(&auth.public_key).unwrap());
    service.file_permission(id.clone(),false).unwrap();
    let before=service.shared.as_ref().unwrap().lock().unwrap().trust.list()[0].clone();
    service.set_name("新电脑".into()).unwrap();assert_eq!(protocol::parse_name(&text(&mut ws).await).unwrap(),"新电脑");
    ws.send(Message::Text(protocol::name_message("新手机").into())).await.unwrap();
    timeout(Duration::from_secs(2),async {loop {if service.snapshot().devices[0].device.device_name=="新手机"{break}tokio::task::yield_now().await;}}).await.unwrap();
    let after=service.shared.as_ref().unwrap().lock().unwrap().trust.list()[0].clone();
    assert_eq!(after.device_id,before.device_id);assert_eq!(after.public_key,before.public_key);assert_eq!(after.permissions,before.permissions);assert_eq!(after.last_seen,before.last_seen);
    let session=serde_json::from_str::<serde_json::Value>(&ready).unwrap()["session_id"].as_str().unwrap().to_owned();
    assert!(service.shared.as_ref().unwrap().lock().unwrap().sessions.contains_key(&session));
    ws.send(Message::Text(r#"{"v":1,"type":"device_name","name":""}"#.into())).await.unwrap();
    timeout(Duration::from_secs(2),async {while service.snapshot().devices[0].connected {tokio::task::yield_now().await;}}).await.unwrap();
    assert_eq!(TrustStore::open(dir.join("trusted_devices.json")).unwrap().list()[0].device_name,"新手机");
    drop(ws);service.set_name("离线新电脑".into()).unwrap();
    let mut resumed=connect_names(port,cert.clone()).await;authenticate(&mut resumed,&key,"").await;text(&mut resumed).await;
    assert_eq!(protocol::parse_name(&text(&mut resumed).await).unwrap(),"离线新电脑");
    resumed.close(None).await.ok();drop(resumed);
    let mut legacy=connect(port,cert).await;authenticate(&mut legacy,&key,"").await;text(&mut legacy).await;
    service.set_name("旧端不收新帧".into()).unwrap();assert!(timeout(Duration::from_millis(100),legacy.next()).await.is_err());
    legacy.close(None).await.ok();drop(legacy);service.stop().await;drop(service);std::fs::remove_dir_all(dir).unwrap();
}
