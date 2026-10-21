//! Actual Android Keystore/Room resume bridge; all keys are test-owned.
use super::*;

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
#[ignore = "scripts/identity-resume-device-test.py on emulator-5580 only"]
async fn android_identity_resume_host() {
    let root = bridge_root("identity-resume");
    std::fs::create_dir_all(&root).unwrap();
    let mut service = SessionService::isolated(root.join("state"), root.join("received"));
    service.start("127.0.0.1".into()).await.unwrap();
    let snapshot = service.snapshot();
    let empty = snapshot.devices.is_empty();
    let qr = if empty {
        service.qr("Identity Resume Test PC".into()).unwrap();
        let mut qr = service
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
        qr.endpoint = qr.endpoint.replace("127.0.0.1", "10.0.2.2");
        Some(serde_json::to_string(&qr).unwrap())
    } else {
        None
    };
    let info = serde_json::json!({"server_id":snapshot.server_id,"endpoint":snapshot.wifi_endpoint.replace("127.0.0.1","10.0.2.2"),"discovery_port":snapshot.key_discovery_port,"qr":qr,"trusted_count":snapshot.devices.len()});
    crate::trust::atomic_write(
        &root.join("bridge.json"),
        &serde_json::to_vec(&info).unwrap(),
    )
    .unwrap();
    let result = timeout(Duration::from_secs(180), async {
        while !root.join("stop").exists() {
            tokio::time::sleep(Duration::from_millis(100)).await;
        }
    })
    .await;
    let after = service.snapshot();
    assert_eq!(after.server_id, info["server_id"].as_str().unwrap());
    let key = std::fs::read(root.join("state/identity.dpapi")).unwrap();
    crate::trust::atomic_write(&root.join("result.json"),&serde_json::to_vec(&serde_json::json!({"server_id":after.server_id,"trusted_count":after.devices.len(),"identity_sha256":format!("{:x}",sha2::Sha256::digest(&key))})).unwrap()).unwrap();
    service.stop().await;
    assert!(result.is_ok(), "identity resume bridge timed out");
}

use sha2::Digest;
