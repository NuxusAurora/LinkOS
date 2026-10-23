use super::*;
#[test]fn automatic_selection_and_explicit_off_survive_reopen(){
    let dir=std::env::temp_dir().join(format!("linkos-notification-defaults-{}",std::process::id()));std::fs::create_dir_all(&dir).unwrap();
    let h=Hub::open(dir.clone()).unwrap();let(g,mut rx)=h.attach_experience("first".into(),"a".repeat(64),true);assert!(matches!(rx.try_recv(),Ok(Message::Text(t)) if t.contains("\"on\"")));
    let(_second,mut other)=h.attach("second".into(),"b".repeat(64));assert!(other.try_recv().is_err());assert_eq!(h.snapshot().device,Some("a".repeat(64)));
    h.select(None).unwrap();drop(g);drop(h);let reopened=Hub::open(dir.clone()).unwrap();let(_g,mut rx)=reopened.attach("new".into(),"a".repeat(64));assert!(rx.try_recv().is_err());assert!(reopened.snapshot().device.is_none());std::fs::remove_dir_all(dir).unwrap();
}
fn mode()->String{serde_json::to_string(&Control::Mode{v:1,enabled:"on".into()}).unwrap()}
fn item()->Control {Control::Upsert{v:1,id:"b".repeat(32),revision:"c".repeat(32),app:"App".into(),title:"<script>".into(),text:"通知".into(),dismiss:"yes".into(),a0:"d".repeat(32),l0:"回复".into(),k0:"reply".into(),a1:String::new(),l1:String::new(),k1:String::new(),a2:String::new(),l2:String::new(),k2:String::new(),call:None}}
#[test]fn notification_center_receives_latest_update_first(){
    let h=Hub::new();h.select(Some("phone".into())).unwrap();let(_g,_rx)=h.attach("s".into(),"phone".into());h.route("s",&mode()).unwrap();
    h.route("s",&raw(&item())).unwrap();
    let mut second=item();if let Control::Upsert{id,..}=&mut second{*id="e".repeat(32);}
    h.route("s",&raw(&second)).unwrap();assert_eq!(h.snapshot().items[0].id,"e".repeat(32));
    let mut update=item();if let Control::Upsert{revision,..}=&mut update{*revision="f".repeat(32);}
    h.route("s",&raw(&update)).unwrap();assert_eq!(h.snapshot().items[0].revision,"f".repeat(32));
}
fn raw(c:&Control)->String{serde_json::to_string(c).unwrap()}
fn call_item(state:&str)->Control{let mut c=item();if let Control::Upsert{call,k0,l0,..}=&mut c{*call=Some(state.into());*k0="button".into();*l0="接听".into()}c}
#[test]fn calls_require_negotiation_and_original_button_and_are_prioritized(){
    let(h,_guard,_rx)=reply_fixture();assert!(h.route("s",&raw(&call_item("ringing"))).is_err());
    let h=Hub::new();h.select(Some("phone".into())).unwrap();let(_g,_rx)=h.attach_calls("s".into(),"phone".into(),false,true);h.route("s",&mode()).unwrap();
    h.route("s",&raw(&call_item("ringing"))).unwrap();
    let mut notice=item();if let Control::Upsert{id,..}=&mut notice{*id="e".repeat(32)}h.route("s",&raw(&notice)).unwrap();
    assert_eq!(h.snapshot().items[0].call.as_deref(),Some("ringing"));assert_eq!(h.calls_snapshot()["audio"],"phone");assert_eq!(h.calls_snapshot()["items"].as_array().unwrap().len(),1);
    assert!(h.call_action("phone",&"e".repeat(32),&"c".repeat(32),&"d".repeat(32)).is_err());
    assert!(h.call_action("phone",&"b".repeat(32),&"c".repeat(32),"dismiss").is_err());
    h.call_action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32)).unwrap();
    assert!(h.call_action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32)).is_err());
}
#[test]fn ongoing_call_survives_ten_minutes_but_stale_and_ambiguous_calls_are_rejected(){
    let h=Hub::new();h.select(Some("phone".into())).unwrap();let(_g,_rx)=h.attach_calls("s".into(),"phone".into(),false,true);h.route("s",&mode()).unwrap();h.route("s",&raw(&call_item("ongoing"))).unwrap();
    h.state.lock().unwrap().peers.get_mut("s").unwrap().items.get_mut(&"b".repeat(32)).unwrap().at=Instant::now()-Duration::from_secs(601);
    assert!(!h.snapshot().items[0].used);
    let(other,_rx2)=h.attach_calls("other".into(),"phone".into(),false,true);h.route("other",&mode()).unwrap();
    assert!(!h.calls_snapshot()["ready"].as_bool().unwrap());assert!(h.call_action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32)).is_err());drop(other);
    assert!(h.call_action("phone",&"b".repeat(32),&"e".repeat(32),&"d".repeat(32)).is_err());
    h.call_action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32)).unwrap();
}

fn reply_fixture()->(Arc<Hub>,Guard,mpsc::Receiver<Message>){
    let h=Hub::new();h.select(Some("phone".into())).unwrap();
    let(g,rx)=h.attach("s".into(),"phone".into());h.route("s",&mode()).unwrap();h.route("s",&raw(&item())).unwrap();(h,g,rx)
}
fn reply(h:&Hub)->String{h.action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32),"hello".into()).unwrap()}
fn result(h:&Hub,session:&str,request:String,status:&str){h.route(session,&raw(&Control::Result{v:1,request,status:status.into()})).unwrap();}
fn item_result(h:&Hub)->String{serde_json::to_value(h.snapshot()).unwrap()["items"][0]["result"].as_str().expect("per-notification result").into()}

#[test]fn reply_results_are_per_revision_and_do_not_claim_delivery(){
    for status in ["submitted","locked","disabled","expired","failed","dismissed"] {
        let(h,_g,_rx)=reply_fixture();let request=reply(&h);
        assert_eq!(item_result(&h),"pending");
        result(&h,"s",request,status);
        assert_eq!(item_result(&h),status);
        assert_eq!(h.snapshot().pending,0);
        assert_eq!(h.snapshot().items[0].used,!matches!(status,"locked"|"disabled"));
        assert!(!h.snapshot().detail.contains("送达"));
    }
}
#[test]fn reply_timeout_blocks_resend_and_late_result_cannot_claim_success(){
    let(h,_g,_rx)=reply_fixture();let request=reply(&h);
    h.state.lock().unwrap().pending.get_mut(&request).unwrap().at=Instant::now()-Duration::from_secs(11);
    assert_eq!(item_result(&h),"unknown");assert!(h.snapshot().items[0].used);
    assert!(h.action("phone",&"b".repeat(32),&"c".repeat(32),&"d".repeat(32),"again".into()).is_err());
    result(&h,"s",request,"submitted");assert_eq!(item_result(&h),"unknown");
}
#[test]fn old_revision_and_other_session_results_cannot_update_a_current_reply(){
    let(h,_g,_rx)=reply_fixture();let old=reply(&h);
    let(_other,_other_rx)=h.attach("other".into(),"other-phone".into());
    result(&h,"other",old.clone(),"submitted");assert_eq!(item_result(&h),"pending");
    let mut update=item();if let Control::Upsert{revision,..}=&mut update{*revision="e".repeat(32)}
    h.route("s",&raw(&update)).unwrap();assert_eq!(h.snapshot().pending,0);
    result(&h,"s",old,"submitted");assert_eq!(item_result(&h),"idle");
}
#[test]fn timed_out_result_is_not_accepted_without_a_snapshot_poll(){
    let(h,_g,_rx)=reply_fixture();let request=reply(&h);
    h.state.lock().unwrap().pending.get_mut(&request).unwrap().at=Instant::now()-Duration::from_secs(11);
    result(&h,"s",request,"submitted");assert_eq!(item_result(&h),"unknown");
}
#[test]fn queued_reply_cannot_be_sent_on_a_different_session(){
    let(h,_g,mut rx)=reply_fixture();reply(&h);
    let message=loop{let message=rx.try_recv().unwrap();if matches!(&message,Message::Text(t) if matches!(Control::parse(t),Ok(Control::Action{..}))){break message}};
    let(_new,_new_rx)=h.attach("new".into(),"phone".into());h.route("new",&mode()).unwrap();h.route("new",&raw(&item())).unwrap();
    assert!(h.allows_output("s",&message));assert!(!h.allows_output("new",&message));
}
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
