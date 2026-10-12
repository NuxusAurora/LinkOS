use super::*;
use std::sync::atomic::{AtomicUsize,Ordering};
fn temp(label:&str)->PathBuf{
    let mut nonce=[0u8;8];getrandom::fill(&mut nonce).unwrap();
    let path=std::env::temp_dir().join(format!("linkos-api-{label}-{}-{:x}",std::process::id(),u64::from_le_bytes(nonce)));
    std::fs::create_dir_all(&path).unwrap();path
}
fn descriptor(path:&std::path::Path)->(u16,Zeroizing<String>){
    let value:Value=serde_json::from_slice(&std::fs::read(path.join("local-api.json")).unwrap()).unwrap();
    let token=Zeroizing::new(String::from_utf8(crate::protected_storage::unprotect(&STANDARD.decode(value["token_dpapi"].as_str().unwrap()).unwrap()).unwrap()).unwrap());
    let port=value["base_url"].as_str().unwrap().rsplit(':').next().unwrap().parse().unwrap();(port,token)
}
async fn call(port:u16,token:&str,method:&str,path:&str,body:&str,extra:&str)->String{
    let mut stream=TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
    let request=format!("{method} {path} HTTP/1.1\r\nHost: 127.0.0.1:{port}\r\nAuthorization: Bearer {token}\r\nContent-Type: application/json\r\nContent-Length: {}\r\n{extra}\r\n{body}",body.len());
    stream.write_all(request.as_bytes()).await.unwrap();
    let mut reply=Vec::new();timeout(Duration::from_secs(5),stream.read_to_end(&mut reply)).await.unwrap().unwrap();String::from_utf8(reply).unwrap()
}
fn json_body(reply:&str)->Value{serde_json::from_str(reply.split_once("\r\n\r\n").unwrap().1).unwrap()}
fn handler(calls:Arc<AtomicUsize>)->Handler{Arc::new(move|_|{calls.fetch_add(1,Ordering::SeqCst);Box::pin(async{Ok(json!({"ok":true}))})})}

#[test]
fn ambiguous_http_and_json_are_rejected(){
    for header in [
        "GET /v1/status HTTP/1.0\r\nHost: x\r\n\r\n",
        "GET /v1/status HTTP/1.1\r\nContent-Length: 0\r\ncontent-length: 0\r\n\r\n",
        "GET /v1/status HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n",
        "GET /v1/status HTTP/1.1\r\nContent-Length: -1\r\n\r\n",
        "POST /v1/chat HTTP/1.1\r\nContent-Length: 999999\r\n\r\n",
        "GET http://127.0.0.1/v1/status HTTP/1.1\r\n\r\n",
        "GET /v1/status?token=x HTTP/1.1\r\n\r\n",
    ]{assert!(parse_header(header.as_bytes()).is_err());}
    let request=parse_header(b"PUT /v1/channels/wifi HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 16\r\n\r\n").unwrap();
    for body in [r#"{"enabled":true,"enabled":false}"#,r#"{"enabled":true,"revoke":true}"#,r#"{"enabled":"yes"}"#]{assert!(route(&request,body.as_bytes()).is_err());}
}

#[tokio::test]
async fn real_socket_auth_origin_host_bounds_and_shutdown(){
    let dir=temp("security");let calls=Arc::new(AtomicUsize::new(0));
    let server=Server::start(dir.clone(),handler(calls.clone())).await.unwrap();let(port,token)=descriptor(&dir);
    let raw=std::fs::read(dir.join("local-api.json")).unwrap();assert!(!String::from_utf8(raw).unwrap().contains(token.as_str()));
    let good=call(port,&token,"GET","/v1/status","","").await;assert!(good.starts_with("HTTP/1.1 200"));
    assert!(good.contains("Cache-Control: no-store"));assert!(!good.contains("Access-Control-Allow-Origin"));
    assert!(call(port,"wrong","GET","/v1/status","","").await.starts_with("HTTP/1.1 401"));
    assert!(call(port,&token,"GET","/v1/status","","Origin: http://localhost\r\n").await.starts_with("HTTP/1.1 403"));
    assert!(call(port,&token,"GET","/v1/status","","Host: attacker\r\n").await.starts_with("HTTP/1.1 400"));
    let request=parse_header(b"GET /v1/status HTTP/1.1\r\nHost: localhost:1\r\n\r\n").unwrap();assert_eq!(authorize(&request,port,&token),Err(403));
    assert!(call(port,&token,"PUT","/v1/channels/wifi",r#"{"enabled":true,"x":1}"#,"").await.starts_with("HTTP/1.1 400"));
    assert_eq!(calls.load(Ordering::SeqCst),1);
    let mut pending=TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();pending.write_all(b"GET /v1/status HTTP/1.1\r\n").await.unwrap();
    server.stop().await;assert!(!dir.join("local-api.json").exists());assert!(TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.is_err());
    std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
async fn instances_rotate_credentials_and_do_not_cross_authorize(){
    let a=temp("a");let b=temp("b");let calls=Arc::new(AtomicUsize::new(0));
    let first=Server::start(a.clone(),handler(calls.clone())).await.unwrap();let second=Server::start(b.clone(),handler(calls.clone())).await.unwrap();
    let(pa,ta)=descriptor(&a);let(pb,tb)=descriptor(&b);assert_ne!(pa,pb);assert_ne!(&*ta,&*tb);
    assert!(call(pb,&ta,"GET","/v1/status","","").await.starts_with("HTTP/1.1 401"));first.stop().await;
    assert!(call(pb,&tb,"GET","/v1/status","","").await.starts_with("HTTP/1.1 200"));
    let restart=Server::start(a.clone(),handler(calls)).await.unwrap();let(pc,tc)=descriptor(&a);assert_ne!(&*ta,&*tc);
    assert!(call(pc,&ta,"GET","/v1/status","","").await.starts_with("HTTP/1.1 401"));
    restart.stop().await;second.stop().await;std::fs::remove_dir_all(a).unwrap();std::fs::remove_dir_all(b).unwrap();
}

#[tokio::test]
async fn shared_service_channels_identity_and_hardware_restriction(){
    let dir=temp("service");
    let sessions=Arc::new(tokio::sync::Mutex::new(crate::session::SessionService::isolated(dir.join("state"),dir.join("received"))));
    let state=sessions.clone();let handler:Handler=Arc::new(move|command|{let state=state.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})});
    let server=Server::start(dir.join("state"),handler).await.unwrap();let(port,token)=descriptor(&dir.join("state"));
    let start=call(port,&token,"PUT","/v1/channels/wifi",r#"{"enabled":true,"ip":"127.0.0.1"}"#,"").await;
    assert!(start.starts_with("HTTP/1.1 200"));let value=json_body(&start);assert_eq!(value["wifi_running"],true);
    let identity=std::fs::read(dir.join("state/identity.dpapi")).unwrap();
    let duplicate=call(port,&token,"PUT","/v1/channels/wifi",r#"{"enabled":true,"ip":"127.0.0.1"}"#,"").await;assert_eq!(json_body(&duplicate)["wifi_endpoint"],value["wifi_endpoint"]);
    assert!(call(port,&token,"PUT","/v1/channels/bluetooth",r#"{"enabled":true}"#,"").await.starts_with("HTTP/1.1 409"));
    assert!(call(port,&token,"PUT","/v1/channels/wifi",r#"{"enabled":true,"ip":"203.0.113.9"}"#,"").await.starts_with("HTTP/1.1 409"));
    assert!(call(port,&token,"POST","/v1/chat",r#"{"device":"missing","text":"test"}"#,"").await.starts_with("HTTP/1.1 409"));
    let stop=call(port,&token,"POST","/v1/connection/stop","{}","").await;assert_eq!(json_body(&stop)["wifi_running"],false);
    let resume=call(port,&token,"PUT","/v1/channels/wifi",r#"{"enabled":true,"ip":"127.0.0.1"}"#,"").await;
    assert_eq!(json_body(&resume)["server_id"],value["server_id"]);assert_eq!(std::fs::read(dir.join("state/identity.dpapi")).unwrap(),identity);
    server.stop().await;sessions.lock().await.stop().await;std::fs::remove_dir_all(dir).unwrap();
}
