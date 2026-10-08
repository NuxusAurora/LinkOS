use super::*;
use sha2::{Digest, Sha256};
fn temp() -> PathBuf {
    std::env::temp_dir().join(format!("linkos-peripheral-{}", protocol::random_id()))
}
fn hello(h: &Arc<Hub>, session: &str) {
    h.route(
        session,
        r#"{"v":1,"type":"peripheral_hello","features":["camera","microphone","photo","folders"]}"#,
    )
    .unwrap();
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
