use super::*;
use crate::audio_share::{Access, Hub, Stream};
use std::sync::atomic::{AtomicUsize, Ordering};

#[tokio::test]
#[ignore = "API36 authenticated AudioTransportDeviceTest; scripts/shared-headphones-device-test.ps1"]
async fn android_audio_bridge_host() {
    let root = bridge_root("shared-headphones-device");
    std::fs::create_dir_all(&root).unwrap();
    let dropped = Arc::new(AtomicUsize::new(0));
    let mut service = SessionService::isolated(root.join("identity"), root.join("received"));
    service.audio = Arc::new(Hub::new(Arc::new(AudioAccess(dropped.clone()))));
    service.port = bridge_port();
    service.start("127.0.0.1".into()).await.unwrap();
    service.qr("Audio test PC".into()).unwrap();
    let qr = service
        .shared
        .as_ref()
        .unwrap()
        .lock()
        .unwrap()
        .ticket
        .as_ref()
        .unwrap()
        .qr
        .clone();
    crate::trust::atomic_write(&root.join("qr.json"), &serde_json::to_vec(&qr).unwrap()).unwrap();
    println!("ANDROID_AUDIO_READY");
    let passed=timeout(Duration::from_secs(90),async {
        loop {service.audio.tick();if dropped.load(Ordering::SeqCst)>=2 {break;}tokio::time::sleep(Duration::from_millis(10)).await;}
        crate::trust::atomic_write(&root.join("host-passed.json"),b"{\"authenticated_both_directions\":true,\"short_pcm32_bytes\":true,\"resources_released\":2}").unwrap();
        while !root.join("done").exists(){tokio::time::sleep(Duration::from_millis(50)).await;}
    }).await;
    service.stop().await;
    assert!(passed.is_ok(), "Android audio bridge timed out");
}

struct AudioAccess(Arc<AtomicUsize>);
struct AudioStream {
    capture: bool,
    remaining: usize,
    dropped: Arc<AtomicUsize>,
}
impl Drop for AudioStream {
    fn drop(&mut self) {
        self.dropped.fetch_add(1, Ordering::SeqCst);
    }
}
impl Stream for AudioStream {
    fn take(&mut self) -> Option<Vec<u8>> {
        if self.capture && self.remaining > 0 {
            self.remaining -= 1;
            Some(vec![1, 2, 3, 4])
        } else {
            None
        }
    }
    fn play(&mut self, pcm: &[u8], _: u8) -> Result<(), String> {
        assert_eq!(pcm, &[1, 2, 3, 4]);
        Ok(())
    }
    fn healthy(&mut self) -> bool {
        true
    }
}
impl Access for AudioAccess {
    fn start(&self, _: &str, capture: bool) -> Result<Box<dyn Stream>, String> {
        Ok(Box::new(AudioStream {
            capture,
            remaining: 1,
            dropped: self.0.clone(),
        }))
    }
}
async fn next_audio(ws: &mut Client) -> Message {
    timeout(Duration::from_secs(5), async {
        loop {
            let message = ws.next().await.unwrap().unwrap();
            match &message {
                Message::Text(t) if crate::audio_share::handles(t) => return message,
                Message::Binary(b) if crate::audio_share::media(b) => return message,
                Message::Ping(p) => {
                    ws.send(Message::Pong(p.clone())).await.unwrap();
                }
                _ => {}
            }
        }
    })
    .await
    .unwrap()
}

#[tokio::test]
async fn authenticated_tls_audio_both_directions_stop_and_disconnect() {
    let dir = temp_dir("audio-tls");
    let dropped = Arc::new(AtomicUsize::new(0));
    let mut service = SessionService::isolated(dir.clone(), dir.join("received"));
    service.audio = Arc::new(Hub::new(Arc::new(AudioAccess(dropped.clone()))));
    service.start("127.0.0.1".into()).await.unwrap();
    service.qr("Audio TLS test".into()).unwrap();
    let qr = service
        .shared
        .as_ref()
        .unwrap()
        .lock()
        .unwrap()
        .ticket
        .as_ref()
        .unwrap()
        .qr
        .clone();
    let certificate = Identity::load(&dir, vec!["127.0.0.1".into()])
        .unwrap()
        .certificate;
    let port = qr
        .endpoint
        .split(':')
        .nth(2)
        .unwrap()
        .split('/')
        .next()
        .unwrap()
        .parse()
        .unwrap();
    let mut ws = connect(port, certificate).await;
    let key = SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    authenticate(&mut ws, &key, &qr.token).await;
    assert!(ws
        .next()
        .await
        .unwrap()
        .unwrap()
        .to_text()
        .unwrap()
        .contains("ready"));
    let id = "000102030405060708090a0b0c0d0e0f";
    let start = |id: &str, anchor: &str| {
        Message::Text(
            serde_json::json!({"v":1,"type":"audio_start","id":id,"anchor":anchor})
                .to_string()
                .into(),
        )
    };
    ws.send(start(id, "computer")).await.unwrap();
    assert!(next_audio(&mut ws)
        .await
        .to_text()
        .unwrap()
        .contains("ready"));
    ws.send(Message::Binary(
        crate::audio_share::packet(id, 0, &[1, 2, 3, 4])
            .unwrap()
            .into(),
    ))
    .await
    .unwrap();
    assert!(matches!(
        crate::audio_share::parse(next_audio(&mut ws).await.to_text().unwrap()).unwrap(),
        crate::audio_share::Control::Ack { sequence: 0, .. }
    ));
    service.audio.stop(id).unwrap();
    assert!(next_audio(&mut ws)
        .await
        .to_text()
        .unwrap()
        .contains("stopped"));
    assert_eq!(dropped.load(Ordering::SeqCst), 1);
    let next = "100102030405060708090a0b0c0d0e0f";
    ws.send(start(next, "phone")).await.unwrap();
    assert!(next_audio(&mut ws)
        .await
        .to_text()
        .unwrap()
        .contains("ready"));
    service.audio.tick();
    let message = next_audio(&mut ws).await;
    let bytes = message.into_data();
    let packet = crate::audio_share::decode(&bytes).unwrap();
    assert_eq!(packet.id, next);
    assert_eq!(packet.pcm, &[1, 2, 3, 4]);
    ws.send(Message::Text(
        serde_json::json!({"v":1,"type":"audio_ack","id":next,"sequence":0})
            .to_string()
            .into(),
    ))
    .await
    .unwrap();
    ws.close(None).await.unwrap();
    drop(ws);
    timeout(Duration::from_secs(5), async {
        while service.audio.snapshot().active() {
            tokio::time::sleep(Duration::from_millis(10)).await;
        }
    })
    .await
    .unwrap();
    assert_eq!(dropped.load(Ordering::SeqCst), 2);
    service.stop().await;
    drop(service);
    std::fs::remove_dir_all(dir).unwrap();
}
