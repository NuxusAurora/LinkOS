use super::*;
use sha2::{Digest, Sha256};
#[test]
fn shared_thumbnail_vector_matches_the_android_envelope_and_decodes_with_limits(){
    let contract:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/album-backup-v1.json")).unwrap();let v=&contract["thumbnailVector"];
    let jpeg=base64::engine::general_purpose::STANDARD.decode(v["jpegBase64"].as_str().unwrap()).unwrap();
    let header=v["headerHex"].as_str().unwrap();let mut bytes=(0..header.len()).step_by(2).map(|i|u8::from_str_radix(&header[i..i+2],16).unwrap()).collect::<Vec<_>>();bytes.extend_from_slice(&jpeg);
    let p=protocol::packet(&bytes).unwrap();assert_eq!(p.id,v["requestId"].as_str().unwrap());assert_eq!(p.sequence,0);assert_eq!(p.time_us,0);
    assert_eq!(format!("{:x}",Sha256::digest(p.payload)),v["sha256"].as_str().unwrap());assert!(thumbnail_data(p.payload).is_ok());
    assert_eq!(contract["thumbnailLimits"]["edge"],160);assert_eq!(contract["thumbnailLimits"]["maxBytes"],32768);
}
#[test]
fn album_permission_errors_use_the_requested_instruction_without_hiding_other_failures(){
    for detail in ["共享存储已关闭，请在手机为这台电脑开启共享存储","未允许所有文件访问，请在手机为 LinkOS 开启此权限","请在手机允许文件访问并开启共享存储"]{
        assert_eq!(album_access_detail("album",detail),"请在手机端共享文件夹中打开权限");
        assert_eq!(album_access_detail("album_thumbnail",detail),"请在手机端共享文件夹中打开权限");
    }
    for detail in ["手机原文件已变化，未清理","单个文件超过 2 GiB","手机已断开"]{assert_eq!(album_access_detail("album",detail),detail);}
    assert_eq!(album_access_detail("camera","共享存储已关闭，请在手机为这台电脑开启共享存储"),"共享存储已关闭，请在手机为这台电脑开启共享存储");
}
fn thumbnail_packet(id:&str,jpeg:&[u8])->Vec<u8>{
    let mut bytes=b"LPAV\x01\x01\0\0".to_vec();for i in 0..16{bytes.push(u8::from_str_radix(&id[i*2..i*2+2],16).unwrap());}
    bytes.extend_from_slice(&0u32.to_be_bytes());bytes.extend_from_slice(&0u64.to_be_bytes());bytes.extend_from_slice(jpeg);bytes
}
fn tiny_jpeg(edge:u32)->Vec<u8>{let mut bytes=vec![];image::codecs::jpeg::JpegEncoder::new(&mut bytes).encode_image(&image::RgbImage::from_pixel(edge,edge,image::Rgb([30,90,180]))).unwrap();bytes}
#[tokio::test]
async fn thumbnail_requires_capability_is_not_a_camera_or_snapshot_and_is_consumed_once(){
    let dir=temp();let h=Hub::with_bridge_start(dir.clone(),Files::new(dir.clone(),dir.join("received")),Arc::new(|_,_,_|panic!("thumbnail must never start a system bridge")));
    let (_guard,mut out)=h.attach("s".into(),"d".into(),"Wi-Fi");
    h.route("s",r#"{"v":1,"type":"peripheral_hello","features":["camera","microphone","photo","folders"]}"#).unwrap();
    assert!(h.album_thumbnail_scope("d").is_none());assert!(h.album_request("d","album_thumbnail",&"b".repeat(32),0,"").is_err());assert!(out.try_recv().is_err());
    hello(&h,"s");assert_eq!(h.album_thumbnail_scope("d").as_deref(),Some("s"));
    let id=h.album_request("d","album_thumbnail",&"b".repeat(32),0,"").unwrap();assert!(out.recv().await.unwrap().to_text().unwrap().contains("album_thumbnail"));
    assert!(h.snapshot().requests.is_empty());assert!(h.take_thumbnail("other",&id).is_err());
    assert!(h.media("other",&thumbnail_packet(&id,&tiny_jpeg(16))).is_err());
    assert!(h.media("s",&thumbnail_packet(&id,&tiny_jpeg(161))).is_err());
    assert!(h.media("s",&thumbnail_packet(&id,&vec![0;32769])).is_err());
    assert!(h.media("s",&thumbnail_packet(&id,b"broken")).is_err());
    h.media("s",&thumbnail_packet(&id,&tiny_jpeg(16))).unwrap();
    assert!(h.media("s",&thumbnail_packet(&id,&tiny_jpeg(16))).is_err());
    h.route("s",&serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":"album_thumbnail","phase":"completed","detail":"ok"}).to_string()).unwrap();
    assert!(h.take_thumbnail("d",&id).unwrap().unwrap().starts_with("data:image/jpeg;base64,"));assert!(h.take_thumbnail("d",&id).is_err());
    let id=h.album_request("d","album_thumbnail",&"b".repeat(32),0,"").unwrap();let _=out.recv().await;
    h.media("s",&thumbnail_packet(&id,&tiny_jpeg(16))).unwrap();h.revoke("d");assert!(h.take_thumbnail("d",&id).is_err());
    drop(h);let _=std::fs::remove_dir_all(dir);
}
#[tokio::test]
async fn album_shared_requests_preserve_digests_and_reject_invalid_parameters(){
    let dir=temp();let h=Hub::new(dir.clone(),Files::new(dir.clone(),dir.join("received")));
    let(_guard,mut output)=h.attach("s".into(),"d".into(),"Wi-Fi");hello(&h,"s");
    let contract:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/album-backup-v1.json")).unwrap();
    for vector in contract["vectors"]["validRequests"].as_array().unwrap(){
        let j:serde_json::Value=serde_json::from_str(vector.as_str().unwrap()).unwrap();let op=j["op"].as_str().unwrap();let entry=j["entry"].as_str().unwrap_or("");let digest=j["sha256"].as_str().unwrap_or("");
        let id=h.album_request("d",op,entry,0,digest).unwrap();let actual:serde_json::Value=serde_json::from_str(output.recv().await.unwrap().to_text().unwrap()).unwrap();
        assert_eq!(actual["op"],j["op"]);assert_eq!(actual["entry"].as_str().unwrap(),entry);assert_eq!(actual["sha256"].as_str().unwrap_or(""),digest);
        h.route("s",&serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":op,"phase":"failed","detail":"end fixture"}).to_string()).unwrap();
    }
    let entry="b".repeat(32);let digest="c".repeat(64);
    assert!(h.album_request("d","album_verify",&entry,0,"").is_err());assert!(h.album_request("d","album_verify",&entry,1,&digest).is_err());
    assert!(h.album_request("d","album_delete",&entry,0,&"C".repeat(64)).is_err());assert!(h.album_request("d","album_fetch",&entry,0,&digest).is_err());
    assert!(h.album_request("d","album",&entry,0,"").is_err());assert!(h.album_request("d","album_commit","content://private",0,&digest).is_err());
}
#[tokio::test]
async fn service_shutdown_waits_for_inflight_bridge_start_cleanup(){
    let dir=temp();let mut service=crate::session::SessionService::isolated(dir.clone(),dir.join("received"));
    let (entered,waiting)=tokio::sync::oneshot::channel();let entered=Mutex::new(Some(entered));
    let (release,gate)=std::sync::mpsc::channel();let gate=Mutex::new(gate);
    let h=Hub::with_bridge_start(dir,service.files.clone(),Arc::new(move|_,_,_|{
        entered.lock().unwrap().take().unwrap().send(()).unwrap();
        gate.lock().unwrap().recv_timeout(Duration::from_secs(3)).unwrap();Err("test bridge unavailable".into())
    }));service.peripherals=h.clone();
    let (_guard,_output)=h.attach("s".into(),"d".into(),"Wi-Fi");hello(&h,"s");
    let request=std::thread::spawn(move||h.request("d","camera","",0,None));waiting.await.unwrap();
    let mut shutdown=tokio::spawn(async move{service.stop().await;});
    let waited=tokio::time::timeout(Duration::from_millis(100),&mut shutdown).await.is_err();
    release.send(()).unwrap();assert!(request.join().unwrap().is_err());
    tokio::time::timeout(Duration::from_secs(2),shutdown).await.unwrap().unwrap();
    assert!(waited,"shutdown must include cleanup from requests that are still starting");
}
#[test]
fn slow_bridge_start_does_not_block_snapshot_or_revocation() {
    let dir = temp();
    let (entered, waiting) = std::sync::mpsc::channel();
    let gate = Arc::new((Mutex::new(false), std::sync::Condvar::new()));
    let release = gate.clone();
    let h = Hub::with_bridge_start(dir.clone(), Files::new(dir.clone(), dir.join("received")), Arc::new(move |_, _, _| {
        entered.send(()).unwrap();
        let (lock, signal) = &*gate;
        let mut done = lock.lock().unwrap();
        while !*done { done = signal.wait(done).unwrap(); }
        Err("test bridge unavailable".into())
    }));
    let (_guard, mut output) = h.attach("s".into(), "d".into(), "Wi-Fi");
    hello(&h, "s");
    let requester = h.clone();
    let request = std::thread::spawn(move || requester.request("d", "camera", "", 0, None));
    waiting.recv_timeout(Duration::from_secs(2)).unwrap();
    let (sent, received) = std::sync::mpsc::channel();
    let observer = h.clone();
    let inspect = std::thread::spawn(move || { observer.snapshot(); observer.revoke("d"); sent.send(()).unwrap(); });
    let responsive = received.recv_timeout(Duration::from_millis(500)).is_ok();
    *release.0.lock().unwrap() = true; release.1.notify_all();
    assert!(request.join().unwrap().is_err()); inspect.join().unwrap();
    assert!(responsive, "bridge startup must not hold the hub lock");
    assert!(output.try_recv().is_err(), "revoked startup must not send a capture request");
}
fn temp() -> PathBuf {
    std::env::temp_dir().join(format!("linkos-peripheral-{}", protocol::random_id()))
}
#[tokio::test]
async fn phone_can_choose_between_virtual_receivers_without_starting_an_arbitrary_output() {
    let dir=temp();let calls=Arc::new(Mutex::new(Vec::new()));let observed=calls.clone();
    let h=Hub::with_adapters(dir.clone(),Files::new(dir.clone(),dir.join("received")),Arc::new(move|_,_,audio|{observed.lock().unwrap().push(audio);Err("injected adapter failure".into())}),Arc::new(||vec![media_bridge::AudioDevice{id:1,name:"Virtual A".into()},media_bridge::AudioDevice{id:2,name:"Virtual B".into()}]));
    let (_guard,mut output)=h.attach("s".into(),"d".into(),"Wi-Fi");hello(&h,"s");
    let start=|id:String,audio:Option<u32>|{let mut j=serde_json::json!({"v":1,"type":"peripheral_start","id":id,"op":"microphone"});if let Some(audio)=audio{j["audio"]=audio.into();}j.to_string()};
    h.route("s",&start("a".repeat(32),None)).unwrap();h.wait_retired().await;
    let choices:serde_json::Value=serde_json::from_str(output.recv().await.unwrap().to_text().unwrap()).unwrap();
    assert_eq!(choices["type"],"peripheral_audio_choices");assert_eq!(choices["devices"].as_array().unwrap().len(),2);assert!(calls.lock().unwrap().is_empty());
    assert!(output.recv().await.unwrap().to_text().unwrap().contains("failed"));
    h.route("s",&start("b".repeat(32),Some(0))).unwrap();h.wait_retired().await;assert!(calls.lock().unwrap().is_empty());
    while output.try_recv().is_ok(){}
    h.route("s",&start("c".repeat(32),Some(2))).unwrap();h.wait_retired().await;
    assert_eq!(*calls.lock().unwrap(),vec![Some(2)]);assert!(output.recv().await.unwrap().to_text().unwrap().contains("injected adapter failure"));
    assert!(h.state.lock().unwrap().peers["s"].audio.is_none(),"failed adapter must not remember a receiver");
}
#[tokio::test]
async fn phone_initiated_photo_is_session_scoped_deduplicated_and_uses_the_same_task() {
    let dir=temp();let h=Hub::new(dir.clone(),Files::new(dir.clone(),dir.join("received")));
    let (_a,mut out)=h.attach("a".into(),"d1".into(),"Wi-Fi");hello(&h,"a");
    let (_b,mut other)=h.attach("b".into(),"d2".into(),"Wi-Fi");hello(&h,"b");
    let id="a".repeat(32);let start=serde_json::json!({"v":1,"type":"peripheral_start","id":id,"op":"photo"}).to_string();
    h.route("a",&start).unwrap();h.route("a",&start).unwrap();
    let wire=tokio::time::timeout(Duration::from_secs(2),out.recv()).await.unwrap().unwrap();
    let sent:serde_json::Value=serde_json::from_str(wire.to_text().unwrap()).unwrap();
    assert_eq!(sent["id"],id);assert_eq!(sent["type"],"peripheral_request");assert!(out.try_recv().is_err());
    assert_eq!(h.snapshot().requests.len(),1);assert_eq!(h.snapshot().requests[0].device,"d1");assert!(other.try_recv().is_err());
    h.route("b",&start).unwrap();assert_eq!(h.snapshot().requests.len(),1);
    assert!(other.try_recv().unwrap().to_text().unwrap().contains("failed"));
    h.route("a",&serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":"photo","phase":"stopped","detail":"phone cancel"}).to_string()).unwrap();
    assert_eq!(h.snapshot().requests[0].phase,"stopped");
}

#[tokio::test]
async fn other_audio_driver_requires_an_explicit_desktop_choice() {
    let dir=temp();let calls=Arc::new(Mutex::new(Vec::new()));let observed=calls.clone();
    let h=Hub::with_adapters(dir.clone(),Files::new(dir.clone(),dir.join("received")),Arc::new(move|_,_,audio|{observed.lock().unwrap().push(audio);Err("injected adapter failure".into())}),Arc::new(Vec::new));
    let (_cancel,mut output)=h.attach("s".into(),"d".into(),"Wi-Fi");hello(&h,"s");
    assert!(h.request("d","microphone","",0,None).is_err());
    assert!(calls.lock().unwrap().is_empty(),"never guess an unrecognized output");
    assert!(h.request("d","microphone","",0,Some(0x8000_002a)).is_err());
    assert_eq!(*calls.lock().unwrap(),vec![Some(0x8000_002a)],"explicit desktop ID reaches the validating system adapter");
    while output.try_recv().is_ok(){}
    h.route("s",&serde_json::json!({"v":1,"type":"peripheral_start","id":"f".repeat(32),"op":"microphone","audio":0x8000_002au32}).to_string()).unwrap();
    h.wait_retired().await;
    assert_eq!(*calls.lock().unwrap(),vec![Some(0x8000_002a)],"phone cannot inject an unrecognized output ID");
    assert!(h.state.lock().unwrap().peers["s"].audio.is_none());
}
#[tokio::test]
async fn phone_start_rejects_bad_fields_bluetooth_media_and_bridge_failures_without_starting_capture() {
    let dir=temp();let calls=Arc::new(std::sync::atomic::AtomicU32::new(0));let captured=calls.clone();
    let h=Hub::with_bridge_start(dir.clone(),Files::new(dir.clone(),dir.join("received")),Arc::new(move|_,_,_|{captured.fetch_add(1,std::sync::atomic::Ordering::SeqCst);Err("missing receiver".into())}));
    let (_bt,mut bluetooth)=h.attach("bt".into(),"d1".into(),"蓝牙");hello(&h,"bt");
    let start=|id:&str,op:&str|serde_json::json!({"v":1,"type":"peripheral_start","id":id,"op":op}).to_string();
    h.route("bt",&start(&"a".repeat(32),"microphone")).unwrap();assert!(bluetooth.try_recv().unwrap().to_text().unwrap().contains("Wi-Fi"));
    assert_eq!(calls.load(std::sync::atomic::Ordering::SeqCst),0);
    let (_wifi,mut output)=h.attach("wifi".into(),"d2".into(),"Wi-Fi");hello(&h,"wifi");
    h.route("wifi",&start(&"b".repeat(32),"microphone")).unwrap();assert!(tokio::time::timeout(Duration::from_secs(2),output.recv()).await.unwrap().unwrap().to_text().unwrap().contains("missing receiver"));
    assert_eq!(calls.load(std::sync::atomic::Ordering::SeqCst),1);
    assert!(h.route("wifi",&start("bad","photo")).is_err());assert!(h.route("wifi",&start(&"c".repeat(32),"fetch")).is_err());
    assert!(h.route("wifi",&format!("{}",start(&"d".repeat(32),"photo").replace("\"v\":1","\"v\":\"1\""))).is_err());
    assert!(h.route("wifi",&start(&"e".repeat(32),"photo").replace("\"op\"","\"entry\":\"arbitrary\",\"op\"")).is_err());
}
#[tokio::test]
async fn phone_start_returns_without_blocking_reader_and_cancel_prevents_a_late_capture_request() {
    let dir=temp();let (entered,waiting)=tokio::sync::oneshot::channel();let entered=Mutex::new(Some(entered));
    let (release,gate)=std::sync::mpsc::channel();let gate=Mutex::new(gate);
    let h=Hub::with_bridge_start(dir.clone(),Files::new(dir.clone(),dir.join("received")),Arc::new(move|_,_,_|{entered.lock().unwrap().take().unwrap().send(()).unwrap();gate.lock().unwrap().recv_timeout(Duration::from_secs(3)).unwrap();Err("test unavailable".into())}));
    let (_guard,mut out)=h.attach("s".into(),"d".into(),"Wi-Fi");hello(&h,"s");let id="a".repeat(32);
    let started=Instant::now();h.route("s",&serde_json::json!({"v":1,"type":"peripheral_start","id":id,"op":"microphone"}).to_string()).unwrap();
    assert!(started.elapsed()<Duration::from_millis(500));waiting.await.unwrap();
    h.route("s",&serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":"microphone","phase":"stopped","detail":"phone cancelled"}).to_string()).unwrap();
    release.send(()).unwrap();h.wait_retired().await;
    while let Ok(message)=out.try_recv(){assert!(!message.to_text().unwrap().contains("peripheral_request"));}
    assert_eq!(h.snapshot().requests[0].phase,"stopped");
}
#[test]
fn oversized_listings_are_rejected_on_both_channels() {
    let contract:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/bluetooth-session-v1.json")).unwrap();
    assert_eq!(contract["limits"]["peripheral_listing_bytes"].as_u64().unwrap() as usize,protocol::MAX_TEXT_BYTES);
    assert_eq!(contract["limits"]["text_bytes"].as_u64().unwrap() as usize,crate::session_protocol::MAX_MESSAGE);
    let dir=temp();let h=Hub::new(dir.clone(),Files::new(dir.clone(),dir.join("received")));
    for (session,device,route) in [("wifi","d1","Wi-Fi"),("bt","d2","蓝牙")] {
        let (_guard,_output)=h.attach(session.into(),device.into(),route);hello(&h,session);
        let id=h.request(device,"roots","",0,None).unwrap();
        let entries:Vec<_>=(0..50).map(|i|serde_json::json!({"id":format!("{i:032x}"),"name":format!("file_{i}_{}","x".repeat(160)),"directory":false,"size":9,"mime":"text/plain","modified":1})).collect();
        let text=serde_json::json!({"v":1,"type":"peripheral_listing","id":id,"entries":entries}).to_string();
        assert!(text.len()>4096);assert!(h.route(session,&text).is_err());
        assert!(h.snapshot().requests.into_iter().find(|r|r.id==id).unwrap().entries.is_empty());
    }
}
fn hello(h: &Arc<Hub>, session: &str) {
    h.route(
        session,
        r#"{"v":1,"type":"peripheral_hello","features":["camera","microphone","photo","folders","album_backup"]}"#,
    )
    .unwrap();
}
#[tokio::test]
async fn camera_flip_is_addressed_session_scoped_and_never_starts_another_bridge() {
    let dir=temp();let h=Hub::with_bridge_start(dir.clone(),Files::new(dir.clone(),dir.join("received")),Arc::new(|_,_,_|panic!("flip must reuse the original bridge")));
    let (_a,mut out)=h.attach("a".into(),"d1".into(),"Wi-Fi");hello(&h,"a");
    let (_b,_)=h.attach("b".into(),"d2".into(),"Wi-Fi");hello(&h,"b");
    let camera="a".repeat(32);
    h.state.lock().unwrap().tasks.insert(camera.clone(),Task {row:ResultRow {id:camera.clone(),device:"d1".into(),op:"camera".into(),phase:"waiting".into(),..Default::default()},session:"a".into(),deadline:Instant::now()+Duration::from_secs(60),last_seq:Some(7),last_time:10,last_frame:Instant::now(),bridge:None,thumbnail:None});
    assert!(h.request("d1","camera_flip",&camera,0,None).is_err());
    h.state.lock().unwrap().tasks.get_mut(&camera).unwrap().row.phase="streaming".into();
    assert!(h.request("d2","camera_flip",&camera,0,None).is_err());
    assert!(h.request("d1","camera_flip",&camera,1,None).is_err());
    let flip=h.request("d1","camera_flip",&camera,0,None).unwrap();
    let sent=out.recv().await.unwrap();let wire:serde_json::Value=serde_json::from_str(sent.to_text().unwrap()).unwrap();
    let contract:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/peripheral-v1.json")).unwrap();
    let vector=contract["vectors"]["validRequests"].as_array().unwrap().iter().map(|v|serde_json::from_str::<serde_json::Value>(v.as_str().unwrap()).unwrap()).find(|v|v["op"]=="camera" && v.get("entry").is_some()).unwrap();
    assert_eq!(wire["op"],vector["op"]);assert_eq!(wire["entry"],camera);assert_eq!(wire["id"],flip);
    assert!(h.request("d1","camera_flip",&camera,0,None).is_err());
    let reply=serde_json::json!({"v":1,"type":"peripheral_state","id":flip,"op":"camera","phase":"completed","detail":"front"}).to_string();
    assert!(h.route("b",&reply).is_err());h.route("a",&reply).unwrap();
    {let s=h.state.lock().unwrap();assert_eq!(s.tasks[&camera].row.phase,"streaming");assert_eq!(s.tasks[&camera].last_seq,Some(7));assert_eq!(s.tasks[&flip].row.phase,"completed");}
    let late=h.request("d1","camera_flip",&camera,0,None).unwrap();
    h.request("d1","stop",&camera,0,None).unwrap();assert!(h.request("d1","camera_flip",&camera,0,None).is_err());
    h.route("a",&serde_json::json!({"v":1,"type":"peripheral_state","id":late,"op":"camera","phase":"completed","detail":"late"}).to_string()).unwrap();
    assert_eq!(h.state.lock().unwrap().tasks[&late].row.phase,"failed");
}
#[test]
fn shared_media_vectors_and_rejections() {
    let j: serde_json::Value =
        serde_json::from_str(include_str!("../../../protocol/peripheral-v1.json")).unwrap();
    for v in j["vectors"]["validStarts"].as_array().unwrap() {
        assert!(matches!(serde_json::from_str::<Control>(v.as_str().unwrap()),Ok(Control::Start{v:1,id,op,audio}) if protocol::valid_id(&id) && ["camera","microphone","photo"].contains(&op.as_str()) && (audio.is_none() || op=="microphone")));
    }
    for v in j["vectors"]["invalidStarts"].as_array().unwrap() {
        assert!(!matches!(serde_json::from_str::<Control>(v.as_str().unwrap()),Ok(Control::Start{v:1,id,op,audio}) if protocol::valid_id(&id) && ["camera","microphone","photo"].contains(&op.as_str()) && (audio.is_none() || op=="microphone")));
    }
    for p in j["vectors"]["packets"].as_array().unwrap() {
        let hex = p["hex"].as_str().unwrap();
        let bytes = (0..hex.len())
            .step_by(2)
            .map(|i| u8::from_str_radix(&hex[i..i + 2], 16).unwrap())
            .collect::<Vec<_>>();
        let actual = protocol::packet(&bytes).unwrap();
        assert_eq!(actual.id, p["id"]);
        assert_eq!(actual.sequence, p["sequence"].as_u64().unwrap() as u32);
        assert_eq!(actual.time_us, p["timeUs"].as_u64().unwrap());
        let mut invalid = bytes.clone();
        invalid[6] = 1;
        assert!(protocol::packet(&invalid).is_err());
        assert!(protocol::packet(&bytes[..35]).is_err());
    }
}
#[test]
fn shared_listing_vectors_obey_text_transport_budget() {
    let j: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/peripheral-v1.json")).unwrap();
    for vector in j["vectors"]["listings"].as_array().unwrap() {
        let dir = temp();
        let h = Hub::new(dir.clone(), Files::new(dir.clone(), dir.join("received")));
        let (_guard, _output) = h.attach("s".into(), "d".into(), "Wi-Fi");
        hello(&h, "s");
        let id = h.request("d", "roots", "", 0, None).unwrap();
        let text = vector["value"].as_str().unwrap().replace("00112233445566778899aabbccddeeff", &id);
        assert_eq!(h.route("s", &text).is_ok(), vector["accepted"].as_bool().unwrap());
    }
}
#[tokio::test]
async fn negotiation_requests_and_responses_are_session_scoped() {
    let dir = temp();
    let files = Files::new(dir.clone(), dir.join("received"));
    let h = Hub::new(dir.clone(), files);
    let (_a, mut output) = h.attach("s1".into(), "d1".into(), "Wi-Fi");
    let (_b, _) = h.attach("s2".into(), "d2".into(), "蓝牙");
    assert!(h.request("d1", "roots", "", 0, None).is_err());
    hello(&h, "s1");
    hello(&h, "s2");
    let id = h.request("d1", "roots", "", 0, None).unwrap();
    assert!(protocol::valid_id(&id));
    assert!(output
        .recv()
        .await
        .unwrap()
        .to_text()
        .unwrap()
        .contains(&id));
    let listing =
        serde_json::json!({"v":1,"type":"peripheral_listing","id":id,"entries":[],"next":null})
            .to_string();
    assert!(h.route("s2", &listing).is_err());
    h.route("s1", &listing).unwrap();
    assert!(h.request("d2", "camera", "", 0, None).is_err());
    assert!(h.request("d1", "list", "../../escape", 0, None).is_err());
    h.revoke("d1");
    assert!(h.request("d1", "roots", "", 0, None).is_err());
    assert_eq!(h.snapshot().requests[0].phase, "failed");
}
struct Photo(Arc<std::sync::atomic::AtomicUsize>);
#[test]
fn preview_reads_only_a_completed_photo_record() {
    let dir=temp();std::fs::create_dir_all(&dir).unwrap();
    let h=Hub::new(dir.clone(),Files::new(dir.clone(),dir.join("received")));
    let (_guard,_output)=h.attach("s".into(),"d".into(),"Wi-Fi");hello(&h,"s");
    let id=h.request("d","photo","",0,None).unwrap();
    let path=dir.join("received.jpg");image::RgbImage::from_pixel(30,20,image::Rgb([1,2,3])).save(&path).unwrap();
    assert!(h.photo_preview(&id).is_err());assert!(h.photo_preview("../received.jpg").is_err());
    {let mut s=h.state.lock().unwrap();let t=s.tasks.get_mut(&id).unwrap();t.row.location=path.to_string_lossy().into();}
    assert!(h.photo_preview(&id).is_err());
    {h.state.lock().unwrap().tasks.get_mut(&id).unwrap().row.phase="completed".into();}
    assert_eq!(h.photo_preview(&id).unwrap().width,30);
    {h.state.lock().unwrap().tasks.get_mut(&id).unwrap().row.op="fetch".into();}
    assert!(h.photo_preview(&id).is_err());
    std::fs::remove_dir_all(dir).unwrap();
}
impl PhotoAccess for Photo {
    fn prepare(&self, path: &Path) -> Result<Box<dyn PreparedPhoto>, String> {
        assert_eq!(std::fs::read(path).unwrap(), b"verified-photo");
        Ok(Box::new(Photo(self.0.clone())))
    }
}
impl PreparedPhoto for Photo {
    fn commit(&self) -> Result<(), String> {
        self.0.fetch_add(1, std::sync::atomic::Ordering::SeqCst);
        Ok(())
    }
}
#[tokio::test]
async fn requested_photo_uses_exact_transfer_and_copies_only_after_hash_commit() {
    use crate::transfer_protocol::{self as fp, Control};
    let dir = temp();
    let files = Files::new(dir.clone(), dir.join("received"));
    let h = Hub::new(dir.clone(), files.clone());
    let photo = Arc::new(Photo(Arc::new(std::sync::atomic::AtomicUsize::new(0))));
    h.photo_access(photo.clone());
    let (_session, mut out) = files.attach("s".into(), "d".into(), "phone".into(), false);
    let (_guard, mut controls) = h.attach("s".into(), "d".into(), "Wi-Fi");
    hello(&h, "s");
    let id = h.request("d", "photo", "", 0, None).unwrap();
    let sent=controls.recv().await.unwrap();
    assert!(sent.to_text().unwrap().contains(&id));
    let tid = "1234567890abcdef1234567890abcdef";
    h.route(
        "s",
        &serde_json::json!({"v":1,"type":"peripheral_delivery","id":id,"transfer":tid}).to_string(),
    )
    .unwrap();
    let data = b"verified-photo";
    files
        .route(
            "s",
            Message::Text(
                Control::Offer { resume:false, content:None,
                    v: 1,
                    id: tid.into(),
                    name: "photo.jpg".into(),
                    size: data.len() as u64,
                    sha256: format!("{:x}", Sha256::digest(data)),
                }
                .text()
                .into(),
            ),
        )
        .unwrap();
    let accepted = tokio::time::timeout(Duration::from_secs(3), out.recv())
        .await
        .unwrap()
        .unwrap();
    assert!(matches!(
        Control::parse(accepted.to_text().unwrap()).unwrap(),
        Control::Accept { .. }
    ));
    assert_eq!(photo.0.load(std::sync::atomic::Ordering::SeqCst), 0);
    files
        .route(
            "s",
            Message::Binary(fp::chunk(tid, 0, data).unwrap().into()),
        )
        .unwrap();
    let _ = tokio::time::timeout(Duration::from_secs(3), out.recv())
        .await
        .unwrap();
    files
        .route(
            "s",
            Message::Text(
                Control::Finish {
                    v: 1,
                    id: tid.into(),
                }
                .text()
                .into(),
            ),
        )
        .unwrap();
    let _ = tokio::time::timeout(Duration::from_secs(3), out.recv())
        .await
        .unwrap();
    tokio::time::timeout(Duration::from_secs(3), async {
        while h.snapshot().requests[0].phase != "completed" {
            tokio::time::sleep(Duration::from_millis(10)).await;
        }
    })
    .await
    .unwrap();
    assert!(h.snapshot().requests[0].clipboard);
    assert_eq!(photo.0.load(std::sync::atomic::Ordering::SeqCst), 1);
    drop(_session);
    drop(_guard);
    let _ = std::fs::remove_dir_all(dir);
}
