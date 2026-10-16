use super::*;
fn control(kind:&str,id:&str)->String {serde_json::json!({"v":1,"type":kind,"id":id}).to_string()}
fn frame(id:&str,sequence:u32)->Vec<u8> {
    let mut jpeg=Cursor::new(Vec::new());image::DynamicImage::new_rgb8(2,3).write_to(&mut jpeg,image::ImageFormat::Jpeg).unwrap();
    let mut bytes=b"LPSC\x01\x01\x00\x00".to_vec();for n in (0..32).step_by(2){bytes.push(u8::from_str_radix(&id[n..n+2],16).unwrap())}
    bytes.extend(sequence.to_be_bytes());bytes.extend((sequence as u64+1).to_be_bytes());bytes.extend(2u16.to_be_bytes());bytes.extend(3u16.to_be_bytes());bytes.extend(jpeg.into_inner());bytes
}
#[test]
fn shared_vectors(){
    let j:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/screen-v1.json")).unwrap();let v=&j["vectors"];
    for s in v["validControls"].as_array().unwrap(){parse(s.as_str().unwrap()).unwrap();}
    for s in v["invalidControls"].as_array().unwrap(){assert!(parse(s.as_str().unwrap()).is_err(),"{s}");}
    for v in v["packets"].as_array().unwrap(){let hex=v["hex"].as_str().unwrap();let b:Vec<u8>=(0..hex.len()).step_by(2).map(|i|u8::from_str_radix(&hex[i..i+2],16).unwrap()).collect();let p=packet(&b).unwrap();assert_eq!(p.id,v["id"]);assert_eq!(p.sequence,v["sequence"]);assert_eq!(p.width,v["width"]);assert_eq!(p.height,v["height"]);}
}
#[tokio::test]
async fn wifi_only_single_target_session_bound_and_no_capture_before_start(){
    let hub=Arc::new(Hub::default());let (_a,mut a)=hub.attach("a".into(),"phone-a".into(),"手机 A".into(),"Wi-Fi");let (_b,mut b)=hub.attach("b".into(),"phone-b".into(),"手机 B".into(),"蓝牙");
    let id="a".repeat(32);assert!(hub.receive("a",&frame(&id,0)).is_err());
    hub.route("b",&control("screen_start",&id)).unwrap();assert!(b.recv().await.unwrap().to_text().unwrap().contains("failed"));
    hub.route("a",&control("screen_start",&id)).unwrap();assert!(a.recv().await.unwrap().to_text().unwrap().contains("ready"));
    assert!(hub.receive("b",&frame(&id,0)).is_err());hub.receive("a",&frame(&id,0)).unwrap();assert!(a.recv().await.unwrap().to_text().unwrap().contains("screen_ack"));
    let snap=hub.snapshot(true);assert_eq!(snap.name,"手机 A");assert!(!snap.preview.is_empty());assert!(hub.snapshot(false).preview.is_empty());
    assert!(hub.receive("a",&frame(&id,0)).is_err());assert!(hub.route("b",&control("screen_stop",&id)).is_err());
    hub.stop(&id,"停止").unwrap();assert!(hub.snapshot(true).preview.is_empty());hub.receive("a",&frame(&id,1)).unwrap();assert!(hub.snapshot(true).preview.is_empty());
}
#[tokio::test]
async fn stale_disconnect_revoke_and_bad_jpeg_clear_or_reject(){
    let hub=Arc::new(Hub::default());let (guard,mut rx)=hub.attach("a".into(),"d".into(),"手机".into(),"Wi-Fi");let id="0".repeat(32);hub.route("a",&control("screen_start",&id)).unwrap();rx.recv().await;
    let mut invalid=frame(&id,0);invalid[40]=0;assert!(hub.receive("a",&invalid).is_err());
    let mut wrong=frame(&id,0);wrong[37]=3;assert!(hub.receive("a",&wrong).is_err());
    hub.receive("a",&frame(&id,0)).unwrap();rx.recv().await;
    hub.state.lock().unwrap().stream.as_mut().unwrap().last_frame=Instant::now()-Duration::from_secs(3);assert!(hub.snapshot(true).preview.is_empty());
    hub.state.lock().unwrap().stream.as_mut().unwrap().last_frame=Instant::now()-Duration::from_secs(11);hub.tick();assert!(!hub.snapshot(false).active());assert!(hub.snapshot(true).preview.is_empty());
    let new="1".repeat(32);hub.route("a",&control("screen_start",&new)).unwrap();hub.revoke("d");assert_eq!(hub.snapshot(true).phase,"failed");drop(guard);
    assert!(hub.receive("a",&frame(&new,0)).is_err());
}
#[tokio::test]
async fn authenticated_decode_work_is_bounded(){
    let hub=Arc::new(Hub::default());let (_guard,mut rx)=hub.attach("a".into(),"d".into(),"phone".into(),"Wi-Fi");let id="2".repeat(32);hub.route("a",&control("screen_start",&id)).unwrap();rx.recv().await;
    for sequence in 0..16 {hub.receive("a",&frame(&id,sequence)).unwrap();rx.recv().await;}
    assert!(hub.receive("a",&frame(&id,16)).unwrap_err().contains("帧率"));
}
