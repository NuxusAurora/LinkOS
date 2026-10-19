use super::*;
#[test]fn automatic_selection_and_explicit_off_survive_reopen(){
    let dir=std::env::temp_dir().join(format!("linkos-notification-defaults-{}",std::process::id()));std::fs::create_dir_all(&dir).unwrap();
    let h=Hub::open(dir.clone()).unwrap();let(g,mut rx)=h.attach_experience("first".into(),"a".repeat(64),true);assert!(matches!(rx.try_recv(),Ok(Message::Text(t)) if t.contains("\"on\"")));
    let(_second,mut other)=h.attach("second".into(),"b".repeat(64));assert!(other.try_recv().is_err());assert_eq!(h.snapshot().device,Some("a".repeat(64)));
    h.select(None).unwrap();drop(g);drop(h);let reopened=Hub::open(dir.clone()).unwrap();let(_g,mut rx)=reopened.attach("new".into(),"a".repeat(64));assert!(rx.try_recv().is_err());assert!(reopened.snapshot().device.is_none());std::fs::remove_dir_all(dir).unwrap();
}
fn mode()->String{serde_json::to_string(&Control::Mode{v:1,enabled:"on".into()}).unwrap()}
fn item()->Control {Control::Upsert{v:1,id:"b".repeat(32),revision:"c".repeat(32),app:"App".into(),title:"<script>".into(),text:"通知".into(),dismiss:"yes".into(),a0:"d".repeat(32),l0:"回复".into(),k0:"reply".into(),a1:String::new(),l1:String::new(),k1:String::new(),a2:String::new(),l2:String::new(),k2:String::new()}}
#[test]fn notification_center_receives_latest_update_first(){
    let h=Hub::new();h.select(Some("phone".into())).unwrap();let(_g,_rx)=h.attach("s".into(),"phone".into());h.route("s",&mode()).unwrap();
    h.route("s",&raw(&item())).unwrap();
    let mut second=item();if let Control::Upsert{id,..}=&mut second{*id="e".repeat(32);}
    h.route("s",&raw(&second)).unwrap();assert_eq!(h.snapshot().items[0].id,"e".repeat(32));
    let mut update=item();if let Control::Upsert{revision,..}=&mut update{*revision="f".repeat(32);}
    h.route("s",&raw(&update)).unwrap();assert_eq!(h.snapshot().items[0].revision,"f".repeat(32));
}
fn raw(c:&Control)->String{serde_json::to_string(c).unwrap()}
#[test]fn shared_vectors(){let v:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/notification-v1.json")).unwrap();for s in v["vectors"]["valid"].as_array().unwrap(){Control::parse(s.as_str().unwrap()).unwrap();}for s in v["vectors"]["invalid"].as_array().unwrap(){assert!(Control::parse(s.as_str().unwrap()).is_err(),"{}",s);}}
#[test]fn consent_exact_revision_once_and_lifecycle(){
    let h=Hub::new();let (guard,mut rx)=h.attach("session".into(),"phone".into());assert!(rx.try_recv().is_err());
    h.route("session",&mode()).unwrap();assert!(h.route("session",&raw(&item())).is_err());h.select(Some("phone".into())).unwrap();h.route("session",&raw(&item())).unwrap();
    assert_eq!(h.snapshot().items.len(),1);assert!(h.action("other",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32),"hi".into()).is_err());
    assert!(h.action("phone",&"b".repeat(32),&"e".repeat(32),&"d".repeat(32),"hi".into()).is_err());
    h.action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32),"hi".into()).unwrap();assert!(h.action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32),"hi".into()).is_err());
    let msg=loop {let msg=rx.try_recv().unwrap();if matches!(msg,Message::Text(ref t) if matches!(Control::parse(t),Ok(Control::Action{..}))){break msg}};
    assert!(h.allows_output("session",&msg));h.select(None).unwrap();assert!(!h.allows_output("session",&msg));assert!(h.snapshot().items.is_empty());
    drop(guard);assert!(!h.snapshot().ready);
}
#[test]fn removal_and_old_guard_are_isolated(){let h=Hub::new();h.select(Some("phone".into())).unwrap();let(g,_rx)= h.attach("old".into(),"phone".into());h.route("old",&mode()).unwrap();let(_new,_rx2)=h.attach("new".into(),"phone".into());drop(g);h.route("new",&mode()).unwrap();h.route("new",&raw(&item())).unwrap();h.route("new",&raw(&Control::Remove{v:1,id:"b".repeat(32)})).unwrap();assert!(h.snapshot().ready);assert!(h.snapshot().items.is_empty());h.revoke("phone").unwrap();assert!(h.snapshot().device.is_none());}
#[test]fn wrong_direction_and_rate(){let h=Hub::new();let(_g,_rx)=h.attach("s".into(),"p".into());assert!(h.route("s",&raw(&Control::Action{v:1,request:"a".repeat(32),id:"b".repeat(32),revision:"c".repeat(32),action:"dismiss".into(),text:String::new()})).is_err());for _ in 1..20{h.route("s",&mode()).unwrap();}assert!(h.route("s",&mode()).is_err());}
