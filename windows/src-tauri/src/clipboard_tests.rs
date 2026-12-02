use super::*;
use std::sync::atomic::{AtomicBool,AtomicU32,Ordering};
#[derive(Default)] struct Memory {text:Mutex<Option<String>>,sequence:AtomicU32,fail:AtomicBool,writes:Mutex<Vec<String>>}
impl Memory {fn copied(&self,text:&str){*self.text.lock().unwrap()=Some(text.into());self.sequence.fetch_add(1,Ordering::Relaxed);}}
impl Access for Memory {
    fn sequence(&self)->u32{self.sequence.load(Ordering::Relaxed)}
    fn read(&self)->Result<Option<String>,String>{Ok(self.text.lock().unwrap().clone())}
    fn write(&self,text:&str,_:bool)->Result<(),String>{if self.fail.load(Ordering::Relaxed){return Err("busy".into())}self.copied(text);self.writes.lock().unwrap().push(text.into());Ok(())}
}
fn mode()->String{r#"{"v":1,"type":"clipboard_mode","enabled":"on"}"#.into()}
fn incoming(id:&str,text:&str)->String{serde_json::to_string(&Control::Text{v:1,id:id.into(),text:text.into(),kind:"text".into()}).unwrap()}
#[test] fn broken_optional_settings_disable_only_clipboard_and_preserve_file(){
    let dir=std::env::temp_dir().join(format!("linkos-clipboard-broken-{}",sha2_id(&crate::session_protocol::random().unwrap())));
    std::fs::create_dir(&dir).unwrap();let path=dir.join("clipboard-settings.json");std::fs::write(&path,b"{broken").unwrap();
    let hub=Hub::open(dir.clone(),Arc::new(Memory::default())).expect("optional settings must not prevent app startup");
    assert!(hub.snapshot().device.is_none());assert!(!hub.snapshot().ready);assert!(hub.snapshot().detail.contains("设置"));
    assert!(hub.select(Some("a".repeat(64))).is_err());assert_eq!(std::fs::read(&path).unwrap(),b"{broken");
    std::fs::remove_file(path).unwrap();hub.select(Some("a".repeat(64))).unwrap();assert!(hub.snapshot().device.is_some());
    std::fs::remove_dir_all(dir).unwrap();
}
#[test] fn shared_contract(){
    let vectors:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/clipboard-v1.json")).unwrap();
    for v in vectors["vectors"]["valid"].as_array().unwrap(){assert!(Control::parse(v.as_str().unwrap()).is_ok(),"{v}")}
    for v in vectors["vectors"]["invalid"].as_array().unwrap(){assert!(Control::parse(v.as_str().unwrap()).is_err(),"{v}")}
}
#[test] fn permission_dedup_echo_and_disconnect(){
    let access=Arc::new(Memory::default());let hub=Hub::new(access.clone());
    let (guard,mut out)=hub.attach("session".into(),"phone".into());
    hub.route("session",&mode()).unwrap();out.try_recv().unwrap();
    hub.route("session",&incoming(&"a".repeat(32),"disabled")).unwrap();assert!(access.writes.lock().unwrap().is_empty());out.try_recv().unwrap();
    hub.select(Some("phone".into())).unwrap();out.try_recv().unwrap();hub.route("session",&mode()).unwrap();out.try_recv().unwrap();
    let text=incoming(&"b".repeat(32),"new phone text");
    hub.route("session",&text).unwrap();hub.route("session",&text).unwrap();
    assert_eq!(access.writes.lock().unwrap().len(),1);
    assert!(hub.route("session",&incoming(&"b".repeat(32),"conflict")).is_err());
    while out.try_recv().is_ok(){}
    let _=hub.poll();assert!(out.try_recv().is_err());
    access.copied("new PC text");let _=hub.poll();
    assert!(matches!(out.try_recv().unwrap(),Message::Text(t) if matches!(Control::parse(&t).unwrap(),Control::Text{..})));
    hub.select(None).unwrap();out.try_recv().unwrap();access.copied("private");let _=hub.poll();assert!(out.try_recv().is_err());
    drop(guard);assert!(hub.route("session",&text).is_err());assert!(!hub.snapshot().ready);
}
#[test] fn either_end_sets_one_persisted_peer_without_echo_or_cross_phone_takeover(){
    let dir=std::env::temp_dir().join(format!("linkos-single-clipboard-{}",sha2_id(&crate::session_protocol::random().unwrap())));
    let hub=Hub::open(dir.clone(),Arc::new(Memory::default())).unwrap();let phone="a".repeat(64);
    let (_guard,mut out)=hub.attach("s".into(),phone.clone());
    assert_eq!(hub.snapshot().device,Some(phone.clone()));
    assert!(matches!(Control::parse(out.try_recv().unwrap().to_text().unwrap()).unwrap(),Control::Mode{enabled,..} if enabled=="on"));
    let set=|enabled:&str|serde_json::to_string(&Control::Set{v:1,enabled:enabled.into()}).unwrap();
    hub.route("s",&set("on")).unwrap();assert_eq!(hub.snapshot().device,Some(phone.clone()));assert!(!hub.snapshot().ready);
    assert!(matches!(Control::parse(out.try_recv().unwrap().to_text().unwrap()).unwrap(),Control::Set{enabled,..} if enabled=="on"));
    hub.route("s",&mode()).unwrap();out.try_recv().unwrap();assert!(hub.snapshot().ready);
    let (_other,mut other)=hub.attach("other".into(),"b".repeat(64));
    hub.route("other",&set("on")).unwrap();other.try_recv().unwrap();assert_eq!(hub.snapshot().device,Some(phone.clone()));
    hub.route("other",&set("off")).unwrap();other.try_recv().unwrap();assert_eq!(hub.snapshot().device,Some(phone.clone()));
    // Crossed commands are emitted in desktop processing order, so the phone's last result wins.
    hub.select(None).unwrap();hub.route("s",&set("on")).unwrap();
    for enabled in ["off","on"] {assert!(matches!(Control::parse(out.try_recv().unwrap().to_text().unwrap()).unwrap(),Control::Set{enabled:actual,..} if actual==enabled));}
    hub.route("s",&set("off")).unwrap();assert!(hub.snapshot().device.is_none());
    let reopened=Hub::open(dir.clone(),Arc::new(Memory::default())).unwrap();let (_guard,mut output)=reopened.attach("again".into(),phone);
    assert!(reopened.snapshot().device.is_none());assert!(output.try_recv().is_err());
    std::fs::remove_dir_all(dir).unwrap();
}
#[test] fn failed_phone_setting_preserves_corrupt_preferences_and_stays_disabled(){
    let dir=std::env::temp_dir().join(format!("linkos-single-failed-{}",sha2_id(&crate::session_protocol::random().unwrap())));
    std::fs::create_dir(&dir).unwrap();std::fs::write(dir.join("clipboard-settings.json"),b"broken").unwrap();
    let hub=Hub::open(dir.clone(),Arc::new(Memory::default())).unwrap();let (_g,mut out)=hub.attach("s".into(),"a".repeat(64));
    hub.route("s",r#"{"v":1,"type":"clipboard_set","enabled":"on"}"#).unwrap();
    assert!(!hub.snapshot().ready);assert!(hub.snapshot().device.is_none());
    assert!(matches!(Control::parse(out.try_recv().unwrap().to_text().unwrap()).unwrap(),Control::Set{enabled,..} if enabled=="off"));
    assert_eq!(std::fs::read(dir.join("clipboard-settings.json")).unwrap(),b"broken");std::fs::remove_dir_all(dir).unwrap();
}
#[test] fn no_reconnect_replay_failure_ack_and_no_cross_phone_forward(){
    let access=Arc::new(Memory::default());let hub=Hub::new(access.clone());hub.select(Some("phone".into())).unwrap();
    access.copied("old before connect");let (_g,mut out)=hub.attach("s".into(),"phone".into());out.try_recv().unwrap();
    hub.route("s",&mode()).unwrap();out.try_recv().unwrap();let _=hub.poll();assert!(out.try_recv().is_err());
    let (_g2,mut other)=hub.attach("other".into(),"other-phone".into());hub.route("other",&mode()).unwrap();other.try_recv().unwrap();
    access.fail.store(true,Ordering::Relaxed);hub.route("s",&incoming(&"c".repeat(32),"new")).unwrap();
    assert!(matches!(out.try_recv().unwrap(),Message::Text(t) if matches!(Control::parse(&t).unwrap(),Control::Ack{status,..} if status=="failed")));
    access.fail.store(false,Ordering::Relaxed);hub.route("s",&incoming(&"c".repeat(32),"new")).unwrap();out.try_recv().unwrap();let _=hub.poll();assert!(other.try_recv().is_err());
    hub.revoke("phone").unwrap();assert!(hub.snapshot().device.is_none());assert!(hub.route("s",&mode()).is_err());
}
#[test] fn revoke_storage_failure_disables_memory_and_reports_error(){
    let dir=std::env::temp_dir().join(format!("linkos-clipboard-revoke-{}",sha2_id(&crate::session_protocol::random().unwrap())));
    std::fs::create_dir(&dir).unwrap();
    let hub=Hub::open(dir.clone(),Arc::new(Memory::default())).unwrap();
    let id="a".repeat(64);hub.select(Some(id.clone())).unwrap();
    let pending=dir.join("clipboard-settings.pending");
    std::fs::create_dir(&pending).unwrap();
    assert!(hub.revoke(&id).is_err());assert!(hub.snapshot().device.is_none());
    std::fs::remove_dir(pending).unwrap();std::fs::remove_file(dir.join("clipboard-settings.json")).unwrap();std::fs::remove_dir(dir).unwrap();
}

#[test]
fn group_fanout_respects_independent_modes_and_filters_private_controls(){
    let access=Arc::new(Memory::default());
    let hub=Hub::new(access.clone());
    hub.select(Some("b".repeat(64))).unwrap();
    let (_legacy,mut direct)=hub.attach("legacy".into(),"b".repeat(64));
    hub.route("legacy",&mode()).unwrap();
    while direct.try_recv().is_ok(){}
    let (_b,mut b)=hub.attach_group("b".into(),"b".repeat(64));
    let (_c,mut c)=hub.attach_group("c".into(),"c".repeat(64));
    let (_d,mut d)=hub.attach_group("d".into(),"d".repeat(64));
    for rx in [&mut b,&mut c,&mut d]{rx.try_recv().unwrap();}
    hub.route("b",&mode()).unwrap();hub.route("c",&mode()).unwrap();
    access.copied("ordinary copy");let _=hub.poll();
    assert_eq!(b.try_recv().unwrap(),c.try_recv().unwrap());
    assert!(d.try_recv().is_err());assert!(direct.try_recv().is_err());
    let remote=incoming(&"e".repeat(32),"received copy");
    hub.route("c",&remote).unwrap();hub.route("c",&remote).unwrap();let _=hub.poll();
    assert_eq!(access.writes.lock().unwrap().len(),1);
    assert!(b.try_recv().is_err());assert!(direct.try_recv().is_err());
    assert!(hub.route("c",r#"{"type":"clipboard_set","v":1,"enabled":"on"}"#).is_err());
    assert!(hub.route("c",&remote.replace(r#""kind":"text""#,r#""kind":"otp""#)).is_err());
    hub.select(None).unwrap();
    assert!(!hub.snapshot().ready);
    hub.route("b",&incoming(&"f".repeat(32),"disabled")).unwrap();
    assert_eq!(access.writes.lock().unwrap().len(),1);
}
