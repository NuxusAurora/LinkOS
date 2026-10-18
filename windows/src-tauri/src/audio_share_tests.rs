use super::*;
use std::sync::atomic::{AtomicUsize, Ordering};
const ID: &str = "000102030405060708090a0b0c0d0e0f";
struct EnvironmentAccess{devices:Mutex<Vec<audio_bridge::Device>>,dropped:Arc<AtomicUsize>}
impl Access for EnvironmentAccess{
    fn devices(&self)->Result<Vec<audio_bridge::Device>,String>{Ok(self.devices.lock().unwrap().clone())}
    fn start(&self,endpoint:&str,capture:bool)->Result<Box<dyn Stream>,String>{FakeAccess{dropped:self.dropped.clone()}.start(endpoint,capture)}
}
#[test]fn opted_in_environment_real_route_selection_and_device_loss(){
    let access=Arc::new(EnvironmentAccess{devices:Mutex::new(vec![audio_bridge::Device{id:"headset".into(),name:"Headset".into(),headphones:true,default:false},audio_bridge::Device{id:"render".into(),name:"Render".into(),headphones:false,default:true}]),dropped:Arc::new(AtomicUsize::new(0))});
    let hub=Arc::new(Hub::new(access.clone()));let(_old,mut legacy)=hub.attach("legacy".into(),"p".into(),"Phone".into(),true);let(_new,mut current)=hub.attach_experience("current".into(),"p2".into(),"Phone".into(),true,true);
    hub.refresh_environment();assert!(legacy.try_recv().is_err());let Message::Text(text)=current.try_recv().unwrap()else{panic!("text environment")};assert!(matches!(parse(&text),Ok(Control::Environment{headphones,capture,..}) if headphones=="yes" && capture=="yes"));
    hub.route("current",&format!(r#"{{"v":1,"type":"audio_start","id":"{ID}","anchor":"phone"}}"#)).unwrap();assert_eq!(hub.snapshot().capture,"render");assert!(hub.snapshot().active());
    access.devices.lock().unwrap().retain(|d|d.id!="render");hub.refresh_environment();assert_eq!(hub.snapshot().phase,"stopped");assert_eq!(access.dropped.load(Ordering::SeqCst),1);
    assert!(hub.route("current",&text).is_err());
}
struct FakeAccess {
    dropped: Arc<AtomicUsize>,
}
struct FakeStream {
    capture: bool,
    dropped: Arc<AtomicUsize>,
}
impl Drop for FakeStream {
    fn drop(&mut self) {
        self.dropped.fetch_add(1, Ordering::SeqCst);
    }
}
impl Stream for FakeStream {
    fn take(&mut self) -> Option<Vec<u8>> {
        if self.capture {
            Some(vec![0; 4])
        } else {
            None
        }
    }
    fn play(&mut self, _: &[u8], _: u8) -> Result<(), String> {
        Ok(())
    }
    fn healthy(&mut self) -> bool {
        true
    }
}
impl Access for FakeAccess {
    fn start(&self, endpoint: &str, capture: bool) -> Result<Box<dyn Stream>, String> {
        if endpoint.is_empty() {
            return Err("请选择设备".into());
        }
        Ok(Box::new(FakeStream {
            capture,
            dropped: self.dropped.clone(),
        }))
    }
}
fn hub() -> (Arc<Hub>, Arc<AtomicUsize>) {
    let dropped = Arc::new(AtomicUsize::new(0));
    (
        Arc::new(Hub::new(Arc::new(FakeAccess {
            dropped: dropped.clone(),
        }))),
        dropped,
    )
}
fn start(anchor: &str) -> String {
    serde_json::json!({"v":1,"type":"audio_start","id":ID,"anchor":anchor}).to_string()
}
#[test]
fn shared_vectors_and_binary_limits() {
    let v: serde_json::Value =
        serde_json::from_str(include_str!("../../../protocol/audio-v1.json")).unwrap();
    for row in v["vectors"].as_array().unwrap() {
        assert_eq!(
            parse(row["text"].as_str().unwrap()).is_ok(),
            row["valid"].as_bool().unwrap()
        )
    }
    let hex = v["packetVector"].as_str().unwrap();
    let bytes: Vec<_> = (0..hex.len())
        .step_by(2)
        .map(|i| u8::from_str_radix(&hex[i..i + 2], 16).unwrap())
        .collect();
    let p = decode(&bytes).unwrap();
    assert_eq!(packet(&p.id, p.sequence, p.pcm).unwrap(), bytes);
    assert!(decode(&bytes[..31]).is_err());
    assert!(packet(ID, 0, &vec![0; 7684]).is_err());
}
#[test]
fn sender_window_ack_validation_and_stop_cleanup() {
    let (h, d) = hub();
    h.configure("sink".into(), "source".into()).unwrap();
    let (_g, mut rx) = h.attach("a".into(), "phone".into(), "手机".into(), true);
    h.route("a", &start("phone")).unwrap();
    rx.try_recv().unwrap();
    h.tick();
    assert_eq!(rx.len(), 4);
    h.tick();
    assert_eq!(rx.len(), 4);
    assert!(h
        .route(
            "a",
            &format!(r#"{{"v":1,"type":"audio_ack","id":"{ID}","sequence":4}}"#)
        )
        .is_err());
    h.route(
        "a",
        &format!(r#"{{"v":1,"type":"audio_ack","id":"{ID}","sequence":3}}"#),
    )
    .unwrap();
    while rx.try_recv().is_ok() {}
    h.tick();
    assert_eq!(rx.len(), 4);
    h.stop(ID).unwrap();
    assert_eq!(d.load(Ordering::SeqCst), 1);
    assert!(!h.snapshot().active());
}
#[test]
fn cross_session_packets_and_direction_rejected() {
    let (h, d) = hub();
    h.configure("sink".into(), "source".into()).unwrap();
    let (_a, mut rx) = h.attach("a".into(), "phone".into(), "手机".into(), true);
    let (_b, _) = h.attach("b".into(), "other".into(), "另一个".into(), true);
    h.route("a", &start("computer")).unwrap();
    rx.try_recv().unwrap();
    let packet = packet(ID, 0, &[0; 4]).unwrap();
    assert!(h.receive("b", &packet).is_err());
    h.receive("a", &packet).unwrap();
    assert!(h.receive("a", &packet).is_err());
    h.revoke("phone");
    assert_eq!(d.load(Ordering::SeqCst), 1);
    assert!(!h.snapshot().active());
}
#[test]
fn missing_device_and_bluetooth_fail_without_resources() {
    let (h, d) = hub();
    let (_g, mut rx) = h.attach("a".into(), "phone".into(), "手机".into(), false);
    h.route("a", &start("phone")).unwrap();
    assert!(rx.try_recv().unwrap().to_text().unwrap().contains("failed"));
    assert_eq!(d.load(Ordering::SeqCst), 0);
    assert!(!h.snapshot().active());
}
#[test]
fn unavailable_endpoint_can_retry_with_new_id() {
    let (h, d) = hub();
    let (_g, mut rx) = h.attach("a".into(), "phone".into(), "手机".into(), true);
    h.route("a", &start("computer")).unwrap();
    assert!(rx.try_recv().unwrap().to_text().unwrap().contains("failed"));
    assert!(!h.snapshot().active());
    h.configure("sink".into(), "source".into()).unwrap();
    let next = start("computer").replace(ID, "100102030405060708090a0b0c0d0e0f");
    h.route("a", &next).unwrap();
    assert!(h.snapshot().active());
    h.stop("100102030405060708090a0b0c0d0e0f").unwrap();
    assert_eq!(d.load(Ordering::SeqCst), 1);
}
#[test]
fn expiry_releases_and_no_automatic_restart() {
    let (h, d) = hub();
    h.configure("sink".into(), "source".into()).unwrap();
    let (g, _rx) = h.attach("a".into(), "phone".into(), "手机".into(), true);
    h.route("a", &start("computer")).unwrap();
    h.state.lock().unwrap().active.as_mut().unwrap().deadline =
        Instant::now() - Duration::from_secs(1);
    h.tick();
    assert_eq!(d.load(Ordering::SeqCst), 1);
    drop(g);
    let (_new, _) = h.attach("b".into(), "phone".into(), "手机".into(), true);
    assert!(!h.snapshot().active());
}

#[test]
#[ignore = "Explicit virtual WASAPI endpoint; continuous synthetic PCM with 80ms ACK delay"]
fn native_sender_continuity_with_delayed_ack() {
    use std::collections::VecDeque;
    use std::sync::atomic::AtomicBool;
    let endpoint = std::env::var("LINKOS_AUDIO_ENDPOINT").expect("explicit virtual render endpoint");
    let playback = audio_bridge::Bridge::start(&endpoint, false).unwrap();
    let running = Arc::new(AtomicBool::new(true));
    let flag = running.clone();
    let producer = std::thread::spawn(move || {
        let pcm: Vec<u8> = (0..1920).flat_map(|n| {
            let sample = (600.0 * (n as f64 * 2.0 * std::f64::consts::PI * 660.0 / 48000.0).sin()) as i16;
            let b = sample.to_le_bytes(); [b[0], b[1], b[0], b[1]]
        }).collect();
        while flag.load(Ordering::Acquire) {
            playback.play(&pcm, 100).unwrap();
            std::thread::sleep(Duration::from_millis(40));
        }
    });
    let h = Arc::new(Hub::default());
    h.configure(String::new(), endpoint).unwrap();
    let (_guard, mut output) = h.attach("continuity".into(), "test-device".into(), "test".into(), true);
    h.route("continuity", &start("phone")).unwrap();
    output.try_recv().unwrap();
    let began = Instant::now();
    let mut pending = VecDeque::new();
    let mut pcm_bytes = 0;
    let mut peak = 0i16;
    let mut lengths = BTreeMap::<usize, usize>::new();
    while began.elapsed() < Duration::from_secs(7) {
        while pending.front().is_some_and(|(deadline, _)| Instant::now() >= *deadline) {
            let (_, sequence) = pending.pop_front().unwrap();
            h.route("continuity", &serde_json::json!({"v":1,"type":"audio_ack","id":ID,"sequence":sequence}).to_string()).unwrap();
        }
        h.tick();
        while let Ok(Message::Binary(b)) = output.try_recv() {
            let p = decode(&b).unwrap();
            pending.push_back((Instant::now() + Duration::from_millis(80), p.sequence));
            if began.elapsed() >= Duration::from_secs(1) {
                pcm_bytes += p.pcm.len();
                *lengths.entry(p.pcm.len()).or_default() += 1;
                for bytes in p.pcm.chunks_exact(2) { peak = peak.max(i16::from_le_bytes([bytes[0], bytes[1]]).saturating_abs()); }
            }
        }
        std::thread::sleep(Duration::from_millis(10));
    }
    let elapsed = began.elapsed().as_secs_f64() - 1.0;
    h.stop(ID).unwrap();
    running.store(false, Ordering::Release);
    producer.join().unwrap();
    let seconds = pcm_bytes as f64 / 192000.0;
    println!("CONTINUITY {}", serde_json::json!({"elapsedSeconds":elapsed,"pcmSeconds":seconds,"ratio":seconds/elapsed,"lengths":lengths,"peak":peak,"ackDelayMs":80}));
    assert!(peak > 20, "actual loopback must contain synthetic signal");
    assert!(seconds / elapsed >= 0.93, "lost continuous audio despite an ACK delay within the four 40ms packet budget");
    assert!(seconds / elapsed <= 1.08, "capture must not duplicate audio");
}
