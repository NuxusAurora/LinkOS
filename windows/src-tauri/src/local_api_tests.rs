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

#[test]fn transport_selection_rejects_unknown_or_ambiguous_input(){
    let request=parse_header(b"PUT /v1/connection/transport HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").unwrap();
    for body in [r#"{"transport":"wifi"}"#,r#"{"transport":"bluetooth"}"#]{assert!(matches!(route(&request,body.as_bytes()),Ok(Command::SelectTransport(_))));}
    for body in [r#"{}"#,r#"{"transport":"auto"}"#,r#"{"transport":"wifi","transport":"bluetooth"}"#,r#"{"transport":"wifi","force":true}"#]{assert!(route(&request,body.as_bytes()).is_err());}
}
#[tokio::test]async fn transport_selection_bluetooth_failure_keeps_wifi_and_saved_settings(){
    let root=temp("transport-switch");let state=Arc::new(tokio::sync::Mutex::new(crate::session::SessionService::isolated(root.join("state"),root.join("received"))));
    let wifi=crate::desktop_control::select_transport(&state,crate::desktop_control::TransportSelection{transport:crate::desktop_control::Transport::Wifi,ip:Some("127.0.0.1".into())}).await.unwrap();
    assert!(wifi.wifi_running);assert!(!wifi.bluetooth_running);
    let before=std::fs::read(root.join("state/connection-settings.json")).unwrap();
    assert!(crate::desktop_control::select_transport(&state,crate::desktop_control::TransportSelection{transport:crate::desktop_control::Transport::Bluetooth,ip:None}).await.is_err());
    assert!(state.lock().await.snapshot().wifi_running);
    assert_eq!(before,std::fs::read(root.join("state/connection-settings.json")).unwrap());
    state.lock().await.stop().await;drop(state);std::fs::remove_dir_all(root).unwrap();
}

#[test]
fn updates_require_separate_strict_check_and_versioned_install_commands(){
    let request=|path:&str|parse_header(format!("POST {path} HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").as_bytes()).unwrap();
    assert!(matches!(route(&request("/v1/update/check"),b"{}"),Ok(Command::UpdateCheck)));
    assert!(route(&request("/v1/update/check"),br#"{"install":true}"#).is_err());
    assert!(matches!(route(&request("/v1/update/install"),br#"{"version":"0.2.12"}"#),Ok(Command::UpdateInstall(_))));
    for body in [r#"{}"#,r#"{"version":"latest"}"#,r#"{"version":"0.2.12","force":true}"#,r#"{"version":"0.2.12","url":"https://example.com"}"#,r#"{"version":"0.2.12","version":"0.2.13"}"#]{assert!(route(&request("/v1/update/install"),body.as_bytes()).is_err());}
}

#[test]
fn notification_routes_are_explicit_and_strict(){
    let request=|method:&str,path:&str,body:&str|parse_header(format!("{method} {path} HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: {}\r\n\r\n",body.len()).as_bytes()).unwrap();
    assert!(matches!(route(&request("GET","/v1/notifications",""),b""),Ok(Command::NotificationStatus)));
    assert!(matches!(route(&request("PUT","/v1/notifications/configuration",r#"{"device":"phone","enabled":true}"#),br#"{"device":"phone","enabled":true}"#),Ok(Command::NotificationConfigure(_))));
    for body in [r#"{"device":"p","enabled":"yes"}"#,r#"{"device":"p","enabled":true,"enabled":false}"#,r#"{"device":"p","enabled":true,"intent":"bad"}"#]{assert!(route(&request("PUT","/v1/notifications/configuration",body),body.as_bytes()).is_err());}
    assert!(route(&request("POST","/v1/notifications/action",r#"{"device":"p","id":"x"}"#),br#"{"device":"p","id":"x"}"#).is_err());
}
#[test]fn call_routes_never_accept_reply_text_or_an_intent(){
    let request=parse_header(b"POST /v1/calls/action HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").unwrap();
    assert!(matches!(route(&request,br#"{"device":"p","id":"b","revision":"c","action":"d"}"#),Ok(Command::CallAction(_))));
    for body in [br#"{"device":"p","id":"b","revision":"c","action":"d","text":"reply"}"#.as_slice(),br#"{"device":"p","id":"b","revision":"c","action":"d","intent":"tel:123"}"#.as_slice()]{assert!(route(&request,body).is_err());}
}
#[test]fn notification_center_only_accepts_bounded_presentation_commands(){
    let request=parse_header(b"POST /v1/ui/notification-center HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 17\r\n\r\n").unwrap();
    for body in [r#"{"action":"open"}"#,r#"{"action":"collapse"}"#,r#"{"action":"hide"}"#]{assert!(matches!(route(&request,body.as_bytes()),Ok(Command::NotificationCenter(_))));}
    for body in [r#"{"action":"enable"}"#,r#"{"action":"open","device":"p"}"#,r#"{"action":"open","action":"hide"}"#,r#"{"action":{"open":null}}"#,r#"{}"#]{assert!(route(&request,body.as_bytes()).is_err());}
}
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

#[test]
fn audio_routes_are_explicit_and_strict(){
    for (method,path,body) in [
        ("GET","/v1/audio/status",""),
        ("GET","/v1/audio/devices",""),
        ("PUT","/v1/audio/configuration",r#"{"playback":"sink","capture":"source"}"#),
        ("PUT","/v1/audio/volume",r#"{"value":70}"#),
        ("POST","/v1/audio/stop",r#"{"id":"000102030405060708090a0b0c0d0e0f"}"#),
    ] {
        let header=format!("{method} {path} HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: {}\r\n\r\n",body.len());
        assert!(route(&parse_header(header.as_bytes()).unwrap(),body.as_bytes()).is_ok(),"{method} {path}");
    }
    for (path,body) in [
        ("configuration",r#"{"capture":"source"}"#),
        ("configuration",r#"{"playback":"a","capture":"b","start":true}"#),
        ("volume",r#"{"value":101}"#),
        ("volume",r#"{"value":-1}"#),
        ("volume",r#"{"value":1.5}"#),
        ("volume",r#"{"value":70,"value":80}"#),
        ("stop",r#"{"id":"all"}"#),
        ("stop",r#"{"id":"000102030405060708090a0b0c0d0e0f","force":true}"#),
    ] {
        let method=if path=="stop" {"POST"} else {"PUT"};
        let header=format!("{method} /v1/audio/{path} HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: {}\r\n\r\n",body.len());
        assert!(matches!(route(&parse_header(header.as_bytes()).unwrap(),body.as_bytes()),Err(400)));
    }
    let request=parse_header(b"POST /v1/audio/start HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").unwrap();
    assert!(matches!(route(&request,b"{}"),Err(404)));
    let oversized=serde_json::json!({"playback":"x".repeat(1025),"capture":""}).to_string();
    let header=format!("PUT /v1/audio/configuration HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: {}\r\n\r\n",oversized.len());
    assert!(matches!(route(&parse_header(header.as_bytes()).unwrap(),oversized.as_bytes()),Err(400)));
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
    assert!(call(port,"wrong","PUT","/v1/audio/volume",r#"{"value":70}"#,"").await.starts_with("HTTP/1.1 401"));
    assert!(call(port,&token,"GET","/v1/audio/status","","Origin: http://localhost\r\n").await.starts_with("HTTP/1.1 403"));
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
async fn shutdown_drains_dispatched_blocking_operation_and_cancels_pending_input(){
    let dir=temp("drain");
    let(started_tx,started_rx)=tokio::sync::oneshot::channel();
    let started=Arc::new(std::sync::Mutex::new(Some(started_tx)));
    let finished=Arc::new(AtomicUsize::new(0));let finished_worker=finished.clone();
    let(release_tx,release_rx)=std::sync::mpsc::channel::<()>();
    let release=Arc::new(std::sync::Mutex::new(Some(release_rx)));
    let handler:Handler=Arc::new(move|_|{
        let started=started.clone();let release=release.clone();let finished=finished_worker.clone();
        Box::pin(async move {
            tokio::task::spawn_blocking(move||{
                started.lock().unwrap().take().unwrap().send(()).unwrap();
                release.lock().unwrap().take().unwrap().recv_timeout(Duration::from_secs(3)).unwrap();
                finished.store(1,Ordering::SeqCst);Ok(json!({"done":true}))
            }).await.unwrap()
        })
    });
    let server=Server::start(dir.clone(),handler).await.unwrap();let(port,token)=descriptor(&dir);
    let client=tokio::spawn(async move{call(port,&token,"GET","/v1/audio/devices","","").await});
    timeout(Duration::from_secs(2),started_rx).await.unwrap().unwrap();
    let mut pending=TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.unwrap();
    pending.write_all(b"GET /v1/status HTTP/1.1\r\n").await.unwrap();
    let shutdown=tokio::spawn(server.stop());
    tokio::task::yield_now().await;
    assert_eq!(finished.load(Ordering::SeqCst),0);assert!(!shutdown.is_finished());
    release_tx.send(()).unwrap();
    timeout(Duration::from_secs(2),shutdown).await.unwrap().unwrap();
    assert_eq!(finished.load(Ordering::SeqCst),1);assert!(client.await.unwrap().starts_with("HTTP/1.1 200"));
    assert!(!dir.join("local-api.json").exists());assert!(TcpStream::connect((Ipv4Addr::LOCALHOST,port)).await.is_err());
    std::fs::remove_dir_all(dir).unwrap();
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

struct AudioAccess(Arc<AtomicUsize>);
struct AudioStream(Arc<AtomicUsize>);
impl Drop for AudioStream {fn drop(&mut self){self.0.fetch_add(1,Ordering::SeqCst);}}
impl crate::audio_share::Stream for AudioStream {
    fn take(&mut self)->Option<Vec<u8>>{None}
    fn play(&mut self,_:&[u8],_:u8)->Result<(),String>{Ok(())}
    fn healthy(&mut self)->bool{true}
}
impl crate::audio_share::Access for AudioAccess {
    fn start(&self,_:&str,_:bool)->Result<Box<dyn crate::audio_share::Stream>,String>{Ok(Box::new(AudioStream(self.0.clone())))}
}
fn service_handler(sessions:crate::desktop_control::Sessions)->Handler{
    Arc::new(move|command|{let state=sessions.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})})
}
#[tokio::test]
async fn audio_http_shares_ui_hub_and_exact_stop_is_instance_scoped(){
    let dir=temp("audio-service");
    let dropped=Arc::new(AtomicUsize::new(0));
    let mut service=crate::session::SessionService::isolated(dir.join("a"),dir.join("received-a"));
    service.audio=Arc::new(crate::audio_share::Hub::new(Arc::new(AudioAccess(dropped.clone()))));
    let hub=service.audio.clone();
    let sessions=Arc::new(tokio::sync::Mutex::new(service));
    let other=Arc::new(tokio::sync::Mutex::new(crate::session::SessionService::isolated(dir.join("b"),dir.join("received-b"))));
    let a=Server::start(dir.join("a"),service_handler(sessions.clone())).await.unwrap();
    let b=Server::start(dir.join("b"),service_handler(other.clone())).await.unwrap();
    let(pa,ta)=descriptor(&dir.join("a"));let(pb,tb)=descriptor(&dir.join("b"));
    assert_eq!(json_body(&call(pa,&ta,"GET","/v1/audio/group","","").await)["mode"],"off");
    let opt_in=call(pa,&ta,"PUT","/v1/audio/group",r#"{"action":"set_mode","mode":"source"}"#,"").await;
    assert_eq!(json_body(&opt_in)["mode"],"source");assert_eq!(json_body(&opt_in)["ready"],false);
    assert_eq!(json_body(&call(pb,&tb,"GET","/v1/audio/group","","").await)["mode"],"off");
    for invalid in [r#"{"action":"set_mode","mode":"all"}"#,r#"{"action":"headphone_volume","value":101}"#,r#"{"action":"source_volume","device":"other","value":60}"#]{
        assert!(call(pa,&ta,"PUT","/v1/audio/group",invalid,"").await.starts_with("HTTP/1.1 400"));
    }
    call(pa,&ta,"PUT","/v1/audio/group",r#"{"action":"set_mode","mode":"off"}"#,"").await;
    let configured=call(pa,&ta,"PUT","/v1/audio/configuration",r#"{"playback":"sink","capture":"source"}"#,"").await;
    assert!(configured.starts_with("HTTP/1.1 200"));assert_eq!(json_body(&configured)["capture"],"source");
    // This is the same adapter used by the Tauri commands, not a second state store.
    assert_eq!(crate::desktop_control::audio_status(&sessions).await.unwrap().playback,"sink");
    crate::desktop_control::audio_volume(&sessions,45).await.unwrap();
    assert_eq!(json_body(&call(pa,&ta,"GET","/v1/audio/status","","").await)["volume"],45);
    let volume=call(pa,&ta,"PUT","/v1/audio/volume",r#"{"value":80}"#,"").await;
    assert_eq!(json_body(&volume)["volume"],80);assert_eq!(hub.snapshot().volume,80);
    assert!(call(pa,&ta,"PUT","/v1/audio/volume",r#"{"value":101}"#,"").await.starts_with("HTTP/1.1 400"));
    assert_eq!(hub.snapshot().volume,80);
    assert_eq!(json_body(&call(pb,&tb,"GET","/v1/audio/status","","").await)["capture"],"");
    assert!(call(pb,&ta,"PUT","/v1/audio/configuration",r#"{"playback":"a","capture":"b"}"#,"").await.starts_with("HTTP/1.1 401"));
    let(_guard,mut rx)=hub.attach("session".into(),"unit-peer".into(),"unit-peer".into(),true);
    let old="000102030405060708090a0b0c0d0e0f";let new="100102030405060708090a0b0c0d0e0f";
    let start=|id|serde_json::json!({"v":1,"type":"audio_start","id":id,"anchor":"phone"}).to_string();
    hub.route("session",&start(old)).unwrap();rx.try_recv().unwrap();
    assert!(call(pa,&ta,"PUT","/v1/audio/group",r#"{"action":"set_mode","mode":"sink"}"#,"").await.starts_with("HTTP/1.1 409"));
    assert!(call(pa,&ta,"PUT","/v1/audio/configuration",r#"{"playback":"changed","capture":"changed"}"#,"").await.starts_with("HTTP/1.1 409"));
    assert_eq!(hub.snapshot().capture,"source");
    let stop=|id|serde_json::json!({"id":id}).to_string();
    assert!(call(pa,&ta,"POST","/v1/audio/stop",&stop(old),"").await.starts_with("HTTP/1.1 200"));
    assert_eq!(dropped.load(Ordering::SeqCst),1);assert!(!hub.snapshot().active());
    hub.route("session",&start(new)).unwrap();
    call(pa,&ta,"POST","/v1/audio/stop",&stop(old),"").await;
    assert_eq!(hub.snapshot().id,new);assert!(hub.snapshot().active());assert_eq!(dropped.load(Ordering::SeqCst),1);
    call(pb,&tb,"POST","/v1/audio/stop",&stop(new),"").await;assert!(hub.snapshot().active());
    let stopped=call(pa,&ta,"POST","/v1/audio/stop",&stop(new),"").await;
    assert_eq!(json_body(&stopped)["phase"],"stopped");assert_eq!(dropped.load(Ordering::SeqCst),2);
    assert!(call(pa,&ta,"POST","/v1/audio/start","{}","").await.starts_with("HTTP/1.1 404"));
    a.stop().await;b.stop().await;drop(_guard);drop(hub);drop(sessions);drop(other);
    assert!(!dir.join("a/local-api.json").exists());assert!(!dir.join("b/local-api.json").exists());
    std::fs::remove_dir_all(dir).unwrap();
}

#[test]
fn firewall_routes_never_accept_caller_paths_ports_or_scripts() {
    let get=parse_header(b"GET /v1/firewall HTTP/1.1\r\n\r\n").unwrap();
    assert!(matches!(route(&get,b""),Ok(Command::FirewallStatus)));
    let post=parse_header(b"POST /v1/firewall/allow HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").unwrap();
    assert!(matches!(route(&post,b"{}"),Ok(Command::FirewallAllow)));
    for body in [r#"{"port":80}"#,r#"{"program":"other.exe"}"#,r#"{"script":"anything"}"#,r#"{"confirmed":true}"#,r#"[]"#,r#"null"#] {assert!(route(&post,body.as_bytes()).is_err(),"{body}");}
}
#[test]
fn reverse_desktop_routes_only_observe_or_stop_matching_id(){
    let get=parse_header(b"GET /v1/reverse-desktop HTTP/1.1\r\n\r\n").unwrap();assert!(matches!(route(&get,b""),Ok(Command::ReverseDesktopStatus)));
    let post=parse_header(b"POST /v1/reverse-desktop/stop HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").unwrap();
    assert!(matches!(route(&post,br#"{"id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}"#),Ok(Command::ReverseDesktopStop(_))));
    for body in [r#"{}"#,r#"{"id":"x"}"#,r#"{"id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","start":true}"#,r#"{"id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","id":"bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"}"#]{assert!(route(&post,body.as_bytes()).is_err());}
}

#[test]
fn pc_api_rejects_extra_fields_and_arbitrary_destinations() {
    let post=parse_header(b"POST /v1/pc/connect HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").unwrap();
    assert!(matches!(route(&post,br#"{"action":"pair","address":"192.168.1.2","code":"01234"}"#),Ok(Command::PcConnect(_))));
    for body in [r#"{"action":"pair","address":"192.168.1.2","code":"01234","port":80}"#,
        r#"{"action":"pair","address":"https://host","code":"01234"}"#,
        r#"{"action":"connect","address":"192.168.1.2","code":"01234"}"#] {
        assert!(route(&post,body.as_bytes()).is_err());
    }
    let invite=parse_header(b"POST /v1/pc/invite HTTP/1.1\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n").unwrap();
    assert!(matches!(route(&invite,b"{}"),Ok(Command::PcInvite)));
    assert!(route(&invite,b"[]").is_err());
    assert!(route(&invite,br#"{"name":"test"}"#).is_err());
}
