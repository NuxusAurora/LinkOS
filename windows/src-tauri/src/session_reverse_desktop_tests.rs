use super::*;
// The OS cabled headset is covered separately; this sink observes real AVD packets and ACK flow.
#[derive(Default,Clone)]
struct AudioProbe(Arc<std::sync::atomic::AtomicUsize>);
impl crate::audio_share::Stream for AudioProbe{
    fn take(&mut self)->Option<Vec<u8>>{None}
    fn play(&mut self,bytes:&[u8],_:u8)->Result<(),String>{
        self.0.fetch_add(bytes.len(),std::sync::atomic::Ordering::Relaxed);Ok(())
    }
    fn healthy(&mut self)->bool{true}
}
impl crate::audio_share::Access for AudioProbe{
    fn devices(&self)->Result<Vec<crate::audio_bridge::Device>,String>{
        Ok(vec![crate::audio_bridge::Device{id:"fixture-sink".into(),name:"Audio Probe".into(),headphones:true,default:true}])
    }
    fn start(&self,ep:&str,capture:bool)->Result<Box<dyn crate::audio_share::Stream>,String>{
        if capture || ep!="fixture-sink"{return Err("unexpected audio probe route".into())}
        Ok(Box::new(self.clone()))
    }
}
#[tokio::test(flavor="multi_thread",worker_threads=2)]
#[ignore="FIFO desktop-ui + official API36; native fixture windows and actual pinned TLS"]
async fn android_reverse_desktop_host(){
    let root=bridge_root("reverse-desktop-device");std::fs::create_dir_all(&root).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));
    let probe=AudioProbe::default();
    service.audio=Arc::new(crate::audio_share::Hub::new(Arc::new(probe.clone())));
    let audio=service.audio.clone();
    audio.refresh_environment();
    audio.group_mode(crate::group_audio::Mode::Sink).unwrap();
    service.start("127.0.0.1".into()).await.unwrap();service.qr("Reverse Desktop Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();
    let sessions=Arc::new(tokio::sync::Mutex::new(service));let state=sessions.clone();
    let handler:crate::local_api::Handler=Arc::new(move|command|{let state=state.clone();Box::pin(async move{crate::desktop_control::execute(&state,command).await})});
    let api=crate::local_api::Server::start(root.join("state"),handler).await.unwrap();
    let mut audio_passed=false;
    let result=timeout(Duration::from_secs(180),async{
        while !root.join("done").is_file(){
            audio.tick();
            let bytes=probe.0.load(std::sync::atomic::Ordering::Relaxed);
            if !audio_passed && bytes>4*crate::audio_share::MAX_PAYLOAD{
                audio_passed=true;
                crate::trust::atomic_write(&root.join("mesh-audio-bytes.txt"),bytes.to_string().as_bytes()).unwrap();
                audio.group_mode(crate::group_audio::Mode::Off).unwrap();
            }
            tokio::time::sleep(Duration::from_millis(10)).await;
        }
    }).await;
    api.stop().await;sessions.lock().await.stop().await;
    assert!(result.is_ok(),"reverse desktop instrument timed out");
    assert!(audio_passed,"Android did not cross the four-packet audio acknowledgement window");
    let input=std::fs::read_to_string(root.join("fixture-input.txt")).unwrap();
    assert!(input.contains("LinkOS reverse 中文 abc中") && !input.contains("LinkOS reverse 中文 abc中文"),
        "native input did not receive compact Pinyin and Backspace: {input:?}");
    assert!(!sessions.lock().await.reverse_desktop.snapshot().active);
    crate::trust::atomic_write(&root.join("host-passed.json"),b"{\"native_unicode_input\":true,\"lease_stopped\":true}").unwrap();
}
