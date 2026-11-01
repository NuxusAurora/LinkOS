use super::*;
#[tokio::test(flavor="multi_thread",worker_threads=2)]
#[ignore="FIFO desktop-ui + official API36; native fixture windows and actual pinned TLS"]
async fn android_reverse_desktop_host(){
    let root=bridge_root("reverse-desktop-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Reverse Desktop Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let sessions=Arc::new(tokio::sync::Mutex::new(service));let state=sessions.clone();
    let handler:crate::local_api::Handler=Arc::new(move|command|{let state=state.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})});
    let api=crate::local_api::Server::start(root.join("state"),handler).await.unwrap();
    let result=timeout(Duration::from_secs(150),async{while !root.join("done").is_file(){tokio::time::sleep(Duration::from_millis(100)).await}}).await;
    api.stop().await;sessions.lock().await.stop().await;
    assert!(result.is_ok(),"reverse desktop instrument timed out");
    let input=std::fs::read_to_string(root.join("fixture-input.txt")).unwrap();assert!(input.contains("LinkOS reverse 中文 abc"),"native input did not reach own fixture: {input:?}");
    assert!(!sessions.lock().await.reverse_desktop.snapshot().active);
    crate::trust::atomic_write(&root.join("host-passed.json"),b"{\"native_unicode_input\":true,\"lease_stopped\":true}").unwrap();
}
