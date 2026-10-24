use super::*;
use tokio_tungstenite::tungstenite::client::IntoClientRequest;

#[tokio::test]
async fn window_header_is_optional_exact_and_excluded_from_media(){
    for capability in ["x-linkos-transfer-window","x-linkos-transfer-stream"] {
    for(header,path,enabled) in [(None,"/linkos",false),(Some("1"),"/linkos",true),(Some("2"),"/linkos",false),(Some("1"),"/linkos/media",false)] {
        let dir=temp_dir("transfer-window-header");let mut service=SessionService::isolated(dir.clone(),dir.join("received"));service.start("127.0.0.1".into()).await.unwrap();
        let identity=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap();let port=service.wifi_task.as_ref().unwrap().endpoint.split(':').nth(2).unwrap().split('/').next().unwrap().parse::<u16>().unwrap();
        let mut roots=rustls::RootCertStore::empty();roots.add(identity.certificate.clone()).unwrap();
        let config=rustls::ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider())).with_protocol_versions(&[&rustls::version::TLS13]).unwrap().with_root_certificates(roots).with_no_client_auth();
        let socket=TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();let tls=TlsConnector::from(Arc::new(config)).connect(ServerName::try_from("127.0.0.1").unwrap(),socket).await.unwrap();
        let mut request=format!("wss://127.0.0.1:{port}{path}").into_client_request().unwrap();if let Some(h)=header{request.headers_mut().insert(capability,h.parse().unwrap());}
        let(mut ws,response)=client_async(request,tls).await.unwrap();assert_eq!(response.headers().get(capability).is_some_and(|h|h=="1"),enabled);
        // Upgrade negotiation alone must not attach an authenticated file engine.
        assert!(service.files.snapshot().tasks.is_empty());assert!(service.shared.as_ref().unwrap().lock().unwrap().sessions.is_empty());
        ws.close(None).await.ok();drop(ws);drop(identity);service.stop().await;drop(service);std::fs::remove_dir_all(dir).unwrap();
    }}
}
