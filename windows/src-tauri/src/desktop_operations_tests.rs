use super::*;
#[test]fn relay_routes_do_not_accept_arbitrary_open_targets(){
    let device="a".repeat(64);let id="b".repeat(32);
    assert!(route("GET","/v1/relay",b"").is_ok());
    assert!(route("POST","/v1/relay/send",&body(json!({"device":device,"url":"https://example.com"}))).is_ok());
    assert!(route("POST","/v1/relay/open",&body(json!({"device":device,"id":id}))).is_ok());
    for (path,value) in [("send",json!({"device":device,"url":"file:///C:/x"})),("open",json!({"device":device,"id":id,"url":"https://example.com"})),("open",json!({"device":"","id":id})),("send",json!({"device":device,"url":"https://example.com","automatic":true}))]{assert!(route("POST",&format!("/v1/relay/{path}"),&body(value)).is_err());}
}
#[test] fn album_selection_routes_are_bounded_and_do_not_accept_paths_or_unknown_fields(){
    let id="a".repeat(32);let device="b".repeat(64);
    for(path,payload) in [
        ("scan",json!({"device":device})),("catalog",json!({"id":id,"offset":0,"from":1,"to":2})),("thumbnail",json!({"id":id,"entry":id})),
        ("select",json!({"id":id,"entries":[id],"selected":true})),("select-range",json!({"id":id,"from":1,"to":2,"selected":true})),
        ("begin",json!({"id":id,"directory":"C:/Album"})),("pause",json!({"id":id})),("resume",json!({"id":id})),
    ]{assert!(route("POST",&format!("/v1/album-backup/{path}"),&body(payload)).is_ok());}
    for(path,payload) in [
        ("thumbnail",json!({"id":id,"entry":"content://media/private"})),("thumbnail",json!({"id":id,"entry":id,"path":"C:/photo.jpg"})),
        ("catalog",json!({"id":id,"offset":20001})),("catalog",json!({"id":id,"from":2,"to":1})),
        ("select",json!({"id":id,"entries":vec![id.clone();101],"selected":true})),("select",json!({"id":id,"entries":["content://media/x"],"selected":true})),
        ("select-range",json!({"id":id,"selected":true,"delete_all":true})),("pause",json!({"id":id,"path":"C:/Album"})),
        ("begin",json!({"id":id,"directory":"x".repeat(4097)})),
    ]{assert!(matches!(route("POST",&format!("/v1/album-backup/{path}"),&body(payload)),Err(400)));}
}
#[test] fn album_cleanup_routes_require_exact_batch_and_confirmation_token(){
    let id="a".repeat(32);let token="b".repeat(32);
    assert!(route("GET","/v1/album-backup",b"").is_ok());
    assert!(route("POST","/v1/album-backup/prepare-cleanup",&body(json!({"id":id}))).is_ok());
    assert!(route("POST","/v1/album-backup/confirm-cleanup",&body(json!({"id":id,"token":token}))).is_ok());
    for payload in [json!({"id":id}),json!({"id":id,"token":""}),json!({"id":id,"token":token,"delete_all":true})]{assert!(route("POST","/v1/album-backup/confirm-cleanup",&body(payload)).is_err());}
}
fn body(extra:Value)->Vec<u8>{serde_json::to_vec(&extra).unwrap()}
#[test]
fn operation_routes_reject_ambiguous_or_unbounded_commands(){
    let device="a".repeat(64);let id="b".repeat(32);
    for (path,payload) in [
        ("/v1/files/send",json!({"device":device,"path":"C:\\test.txt"})),
        ("/v1/files/action",json!({"device":device,"id":id,"action":"accept"})),
        ("/v1/files/reveal",json!({"device":device,"id":id})),
        ("/v1/files/open",json!({"device":device,"id":id})),
        ("/v1/files/thumbnail",json!({"device":device,"id":id})),
        ("/v1/files/thumbnail",json!({"device":"","id":id})),
        ("/v1/files/open",json!({"device":"","id":id})),
        ("/v1/files/reveal",json!({"device":"","id":id})),
        ("/v1/files/folder",json!({})),
        ("/v1/peripherals/request",json!({"device":device,"op":"photo","entry":"","offset":0})),
        ("/v1/peripherals/request",json!({"device":device,"op":"camera_flip","entry":id,"offset":0})),
        ("/v1/peripherals/copy-photo",json!({"id":id})),
        ("/v1/peripherals/photo-preview",json!({"id":id})),
        ("/v1/peripherals/driver-website",json!({})),
        ("/v1/screen/stop",json!({"id":id})),
    ]{assert!(route("POST",path,&body(payload)).is_ok(),"{path}");}
    for (path,payload) in [
        ("/v1/files/send",json!({"device":device,"path":"x".repeat(4097)})),
        ("/v1/files/send",json!({"device":device,"path":"C:\\a\n.txt"})),
        ("/v1/files/send",json!({"device":"any","path":"C:\\a.txt"})),
        ("/v1/files/reveal",json!({"device":device,"id":id,"path":"C:\\arbitrary"})),
        ("/v1/files/open",json!({"device":device,"id":id,"path":"C:\\arbitrary"})),
        ("/v1/files/open",json!({"device":"any","id":id})),
        ("/v1/files/thumbnail",json!({"device":device,"id":id,"path":"arbitrary"})),
        ("/v1/files/thumbnail",json!({"device":"any","id":id})),
        ("/v1/files/folder",json!({"path":"C:\\arbitrary"})),
        ("/v1/files/action",json!({"device":device,"id":id,"action":"execute"})),
        ("/v1/peripherals/request",json!({"device":device,"op":"intent","entry":"","offset":0})),
        ("/v1/peripherals/request",json!({"device":device,"op":"list","entry":"","offset":0})),
        ("/v1/peripherals/request",json!({"device":device,"op":"camera_flip","entry":"","offset":0})),
        ("/v1/peripherals/request",json!({"device":device,"op":"camera_flip","entry":id,"offset":1})),
        ("/v1/peripherals/request",json!({"device":device,"op":"camera_flip","entry":id,"offset":0,"audio":1})),
        ("/v1/peripherals/request",json!({"device":device,"op":"roots","entry":"","offset":20001})),
        ("/v1/screen/stop",json!({"id":"all"})),
        ("/v1/peripherals/photo-preview",json!({"id":"all"})),
        ("/v1/peripherals/photo-preview",json!({"id":id,"path":"C:\\arbitrary"})),
        ("/v1/peripherals/driver-website",json!({"url":"https://example.com"})),
        ("/v1/peripherals/driver-website",json!({"install":true})),
    ]{assert!(matches!(route("POST",path,&body(payload)),Err(400)),"{path}");}
    assert!(matches!(route("POST","/v1/screen/stop",br#"{"id":"00000000000000000000000000000000","id":"11111111111111111111111111111111"}"#),Err(400)));
    assert!(matches!(route("POST","/v1/screen/start",b"{}"),Err(404)));
}

#[tokio::test]
async fn snapshots_and_commands_use_existing_hubs_without_granting_trust(){
    let root=std::env::temp_dir().join(format!("linkos-operations-{}",crate::peripheral_protocol::random_id()));
    std::fs::create_dir_all(root.join("fixtures")).unwrap();std::fs::create_dir_all(root.join("received")).unwrap();
    let state=Arc::new(tokio::sync::Mutex::new(crate::session::SessionService::isolated(root.join("state"),root.join("received"))));
    let device="a".repeat(64);let id="b".repeat(32);
    assert_eq!(execute(&state,Command::Files).await.unwrap()["tasks"],json!([]));
    assert_eq!(execute(&state,Command::Peripherals).await.unwrap()["requests"],json!([]));
    assert!(execute(&state,Command::Screen).await.unwrap()["legacy"]["preview"].as_str().unwrap().is_empty());
    assert!(execute(&state,Command::PeripheralRequest(PeripheralRequest{device:device.clone(),op:"photo".into(),entry:String::new(),offset:0,audio:None})).await.is_err());
    assert!(execute(&state,Command::Reveal(Task{device:device.clone(),id:id.clone()})).await.is_err());
    assert!(execute(&state,Command::Open(Task{device:device.clone(),id})).await.is_err());
    assert!(execute(&state,Command::ClipboardConfigure(Configuration{device,enabled:true})).await.is_err());
    assert_eq!(serde_json::to_value(state.lock().await.snapshot()).unwrap()["devices"],json!([]));
    drop(state);std::fs::remove_dir_all(root).unwrap();
}

#[tokio::test]
async fn sending_is_confined_to_test_fixtures_and_disconnected_peers_are_rejected(){
    let root=std::env::temp_dir().join(format!("linkos-operation-files-{}",crate::peripheral_protocol::random_id()));
    std::fs::create_dir_all(root.join("fixtures")).unwrap();std::fs::create_dir_all(root.join("received")).unwrap();
    let hub=transfer::Hub::confined(root.join("state"),root.join("received"));
    let outside=root.join("outside.txt");let fixture=root.join("fixtures/input.txt");
    std::fs::write(&outside,b"outside").unwrap();std::fs::write(&fixture,b"fixture").unwrap();
    let device="a".repeat(64);
    assert!(send_file(hub.clone(),device.clone(),outside).await.unwrap_err().contains("fixtures"));
    assert!(send_file(hub.clone(),device,fixture).await.unwrap_err().contains("唯一安全连接"));
    assert!(hub.snapshot().tasks.is_empty());drop(hub);std::fs::remove_dir_all(root).unwrap();
}
