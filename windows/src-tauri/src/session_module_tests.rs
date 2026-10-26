use super::*;
use tokio_tungstenite::tungstenite::client::IntoClientRequest;
#[tokio::test]
async fn optional_module_negotiation_missing_component_and_core_chat(){
    let dir=temp_dir("module-tls");let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();
    let listener=TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.unwrap();let port=listener.local_addr().unwrap().port();
    let mut service=SessionService::isolated(dir.clone(),dir.join("received"));let shared=service.shared_state().unwrap();
    let token={let mut s=shared.lock().unwrap();s.ticket=Some(ticket(&identity.id,&format!("wss://127.0.0.1:{port}/linkos")));s.ticket.as_ref().unwrap().qr.token.clone()};
    let(cancel,receiver)=watch::channel(false);let changes=watch::channel(0).0;
    let task=tokio::spawn(serve(listener,TlsAcceptor::from(identity.config),identity.id,shared.clone(),receiver,changes,None));
    let mut roots=rustls::RootCertStore::empty();roots.add(identity.certificate.clone()).unwrap();
    let config=rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider())).with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
    let tls=TlsConnector::from(Arc::new(config)).connect(ServerName::try_from("127.0.0.1").unwrap(),TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap()).await.unwrap();
    let mut request=format!("wss://127.0.0.1:{port}/linkos").into_client_request().unwrap();request.headers_mut().insert("x-linkos-optional-modules","1".parse().unwrap());
    let(mut ws,response)=client_async(request,tls).await.unwrap();assert_eq!(response.headers()["x-linkos-optional-modules"],"1");
    let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);authenticate(&mut ws,&key,&token).await;
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    let hello=ws.next().await.unwrap().unwrap().into_text().unwrap();assert!(hello.contains("module_hello") && hello.contains("false"));
    ws.send(Message::Text(r#"{"v":1,"type":"module_open","module":"gamepad","id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}"#.into())).await.unwrap();
    let failed=ws.next().await.unwrap().unwrap().into_text().unwrap();assert!(failed.contains("module_state") && failed.contains("failed"));assert!(!service.modules.snapshot().active);
    ws.send(Message::Text(r#"{"v":1,"type":"chat","id":"00112233445566778899aabbccddeeff","text":"component failure keeps chat"}"#.into())).await.unwrap();
    assert!(ws.next().await.unwrap().unwrap().into_text().unwrap().contains("chat_ack"));
    drop(ws);let mut old=connect(port,identity.certificate.clone()).await;authenticate(&mut old,&key,"").await;
    assert!(old.next().await.unwrap().unwrap().into_text().unwrap().contains("ready"));
    old.send(Message::Text(r#"{"v":1,"type":"chat","id":"10112233445566778899aabbccddeeff","text":"old peer preserved"}"#.into())).await.unwrap();
    assert!(old.next().await.unwrap().unwrap().into_text().unwrap().contains("chat_ack"));drop(old);
    cancel.send(true).unwrap();task.await.unwrap();service.modules.stop().await.unwrap();drop(shared);drop(service);std::fs::remove_dir_all(dir).unwrap();
}
