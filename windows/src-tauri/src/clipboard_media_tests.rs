use super::*;
use crate::transfer::{ContentAccess,Input};
use std::sync::atomic::{AtomicU32,AtomicBool,Ordering};
#[derive(Default)]struct Native{sequence:AtomicU32,busy:AtomicBool,fail:AtomicBool,writes:AtomicU32,reads:AtomicU32,text_reads:AtomicU32,video:AtomicBool}
impl Access for Native{
    fn sequence(&self)->u32{self.sequence.load(Ordering::SeqCst)}
    fn read(&self)->Result<Option<String>,String>{self.text_reads.fetch_add(1,Ordering::SeqCst);Ok(None)}
    fn write(&self,_:&str,_:bool)->Result<(),String>{Ok(())}
    fn read_media(&self,dir:&std::path::Path)->Result<Option<Arc<MediaFile>>,String>{
        self.reads.fetch_add(1,Ordering::SeqCst);if self.busy.load(Ordering::SeqCst){return Err("剪贴板正忙".into())}
        std::fs::create_dir_all(dir).unwrap();let video=self.video.load(Ordering::SeqCst);let path=dir.join(if video{"owned.mp4"}else{"owned.png"});std::fs::write(&path,b"bounded native snapshot").unwrap();
        Ok(Some(Arc::new(MediaFile{path,mime:if video{"video/mp4"}else{"image/png"}.into(),remove_on_drop:true})))
    }
    fn write_media(&self,_:&std::path::Path,_:&str,sequence:u32)->Result<(),String>{
        if self.fail.load(Ordering::SeqCst) || self.sequence()!=sequence{return Err("native failed".into())}
        self.writes.fetch_add(1,Ordering::SeqCst);self.sequence.fetch_add(1,Ordering::SeqCst);Ok(())
    }
}
fn root()->PathBuf{std::env::temp_dir().join(format!("linkos-content-{}",crate::peripheral_protocol::random_id()))}
fn ready(dir:PathBuf,native:Arc<Native>)->(Arc<Hub>,Guard){
    let hub=Hub::open(dir,native).unwrap();hub.select(Some("a".repeat(64))).unwrap();let (guard,_)=hub.attach_content("session".into(),"a".repeat(64),true);
    // Use direct peer setup for this domain test; actual authenticated wiring has device tests.
    hub.state.lock().unwrap().peers.get_mut("session").unwrap().enabled=true;(hub,guard)
}
#[test]fn clipboard_lease_checks_local_copy_consent_epoch_session_and_native_success(){
    let dir=root();let legacy=dir.join(format!("clipboard-media/incoming/clipboard-{}.png","0".repeat(32)));std::fs::create_dir_all(legacy.parent().unwrap()).unwrap();std::fs::write(&legacy,b"previous OS paste lease").unwrap();let native=Arc::new(Native::default());let (hub,guard)=ready(dir.clone(),native.clone());let content=crate::transfer_protocol::Content{purpose:"clipboard".into(),mime:"image/png".into()};
    let lease=hub.clone().reserve("session",&content).unwrap();native.sequence.fetch_add(1,Ordering::SeqCst);assert!(lease.apply(&dir.join("old.png")).is_err());
    let name=lease.file_name(".linkos-unsafe.partial",&"f".repeat(32)).unwrap();assert_eq!(name,format!("clipboard-{}.png","f".repeat(32)));
    let lease=hub.clone().reserve("session",&content).unwrap();hub.select(None).unwrap();assert!(lease.apply(&dir.join("off.png")).is_err());
    hub.select(Some("a".repeat(64))).unwrap();hub.state.lock().unwrap().peers.get_mut("session").unwrap().enabled=true;
    let lease=hub.clone().reserve("session",&content).unwrap();native.fail.store(true,Ordering::SeqCst);assert!(lease.apply(&dir.join("fail.png")).is_err());assert_eq!(native.writes.load(Ordering::SeqCst),0);
    assert!(legacy.exists());native.fail.store(false,Ordering::SeqCst);let lease=hub.clone().reserve("session",&content).unwrap();std::fs::write(dir.join("good.png"),b"native test").unwrap();lease.apply(&dir.join("good.png")).unwrap();assert!(!legacy.exists());assert!(dir.join("good.png").exists());assert_eq!(native.writes.load(Ordering::SeqCst),1);assert_eq!(hub.state.lock().unwrap().sequence,native.sequence());
    let late=hub.clone().reserve("session",&content).unwrap();drop(guard);assert!(late.apply(&dir.join("late.png")).is_err());std::fs::remove_dir_all(dir).unwrap();
}
#[test]fn source_snapshot_is_owned_and_invalidated_without_replay_or_legacy_capture(){
    let dir=root();let native=Arc::new(Native::default());let (hub,guard)=ready(dir.clone(),native.clone());native.sequence.fetch_add(1,Ordering::SeqCst);
    let input=hub.poll().unwrap().pop().unwrap().input;let Input::Content(path,_,valid,tag)=&input else{panic!()};let path=path.clone();assert!(path.exists());assert!(valid());assert!(hub.poll().is_none());
    let mut progress=crate::transfer::Progress{device_id:"a".repeat(64),direction:"send".into(),purpose:"clipboard".into(),phase:"completed".into(),source_tag:Some((999,999)),..Default::default()};
    hub.media_progress(&progress);assert_eq!(hub.snapshot().detail,"正在同步媒体剪贴板");progress.source_tag=*tag;hub.media_progress(&progress);assert_eq!(hub.snapshot().detail,"已同步到手机，可以粘贴");
    native.sequence.fetch_add(1,Ordering::SeqCst);assert!(!valid());drop(input);assert!(!path.exists());
    hub.state.lock().unwrap().peers.get_mut("session").unwrap().content_v1=false;let reads=native.reads.load(Ordering::SeqCst);assert!(hub.poll().is_none());assert_eq!(reads,native.reads.load(Ordering::SeqCst));
    drop(guard);std::fs::remove_dir_all(dir).unwrap();
}
#[test]fn poll_retries_busy_video_without_consuming_it_as_empty_text(){
    let dir=root();
    let native=Arc::new(Native::default());
    let (hub,guard)=ready(dir.clone(),native.clone());
    native.sequence.fetch_add(1,Ordering::SeqCst);
    native.video.store(true,Ordering::SeqCst);
    native.busy.store(true,Ordering::SeqCst);
    assert!(hub.poll().is_none());
    assert_ne!(hub.state.lock().unwrap().sequence,native.sequence());
    assert_eq!(native.text_reads.load(Ordering::SeqCst),0);
    native.busy.store(false,Ordering::SeqCst);
    let copies=hub.poll().unwrap();
    assert!(matches!(&copies[0].input,Input::Content(_,content,..) if content.mime=="video/mp4"));
    assert!(hub.poll().is_none());
    assert_eq!(native.reads.load(Ordering::SeqCst),2);
    drop(copies);drop(guard);std::fs::remove_dir_all(dir).unwrap();
}

#[test]
fn group_media_snapshots_once_and_each_recipient_has_its_own_lease(){
    let dir=root();let native=Arc::new(Native::default());
    let hub=Hub::open(dir.clone(),native.clone()).unwrap();
    let (_b,mut rb)=hub.attach_group("b-session".into(),"b".repeat(64));
    let (_c,mut rc)=hub.attach_group("c-session".into(),"c".repeat(64));
    rb.try_recv().unwrap();rc.try_recv().unwrap();
    for session in ["b-session","c-session"]{
        hub.route(session,r#"{"v":1,"type":"clipboard_mode","enabled":"on"}"#).unwrap();
    }
    native.sequence.fetch_add(1,Ordering::SeqCst);
    let copies=hub.poll().unwrap();assert_eq!(copies.len(),2);
    assert_eq!(native.reads.load(Ordering::SeqCst),1);
    let content=crate::transfer_protocol::Content{purpose:"clipboard".into(),mime:"video/mp4".into()};
    let receive=hub.clone().reserve("b-session",&content).unwrap();
    let Input::Content(path,_,b_valid,_)=&copies[0].input else{panic!()};
    let Input::Content(other,_,c_valid,_)=&copies[1].input else{panic!()};
    assert_eq!(path,other);assert!(copies.iter().all(|c|c.group));assert!(b_valid() && c_valid());
    hub.route("b-session",r#"{"v":1,"type":"clipboard_mode","enabled":"off"}"#).unwrap();
    hub.route("b-session",r#"{"v":1,"type":"clipboard_mode","enabled":"on"}"#).unwrap();
    assert!(!b_valid() && c_valid());assert!(receive.apply(&dir.join("old.mp4")).is_err());
    let path=path.clone();drop(copies);assert!(!path.exists());
    std::fs::remove_dir_all(dir).unwrap();
}
