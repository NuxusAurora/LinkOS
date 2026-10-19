use super::*;
use sha2::{Digest, Sha256};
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
        r#"{"v":1,"type":"peripheral_hello","features":["camera","microphone","photo","folders"]}"#,
    )
    .unwrap();
}
#[tokio::test]
async fn camera_flip_is_addressed_session_scoped_and_never_starts_another_bridge() {
    let dir=temp();let h=Hub::with_bridge_start(dir.clone(),Files::new(dir.clone(),dir.join("received")),Arc::new(|_,_,_|panic!("flip must reuse the original bridge")));
    let (_a,mut out)=h.attach("a".into(),"d1".into(),"Wi-Fi");hello(&h,"a");
    let (_b,_)=h.attach("b".into(),"d2".into(),"Wi-Fi");hello(&h,"b");
    let camera="a".repeat(32);
    h.state.lock().unwrap().tasks.insert(camera.clone(),Task {row:ResultRow {id:camera.clone(),device:"d1".into(),op:"camera".into(),phase:"waiting".into(),..Default::default()},session:"a".into(),deadline:Instant::now()+Duration::from_secs(60),last_seq:Some(7),last_time:10,last_frame:Instant::now(),bridge:None});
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
                Control::Offer {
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
