use super::*;
use std::sync::atomic::AtomicUsize;
const ID:&str="aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
#[test]fn native_window_tokens_and_adapter_results_obey_wire_contract(){let a=random_id().unwrap();let b=random_id().unwrap();assert!(crate::audio_share::valid_id(&a));assert_ne!(a,b);assert!(checked_windows(vec![Window{token:crate::session_protocol::random().unwrap(),title:"Base64 nonce is not a window token".into()}]).is_err());assert!(checked_windows(vec![Window{token:a,title:"窗口".into()}]).is_ok());}
fn command(kind:&str,seq:u64,extra:serde_json::Value)->String{let mut v=serde_json::json!({"v":1,"type":format!("desktop_{kind}"),"id":ID,"seq":seq});for(k,x)in extra.as_object().unwrap(){v[k]=x.clone()}v.to_string()}
#[test]fn shared_contract_vectors_and_parameter_boundaries(){
    let v:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/reverse-desktop-v1.json")).unwrap();for row in v["vectors"].as_array().unwrap(){assert_eq!(row["valid"].as_bool().unwrap(),parse(row["text"].as_str().unwrap()).is_ok(),"{}",row["text"])}
    for x in [-1,10001,65536]{assert!(parse(&command("click",2,serde_json::json!({"view":1,"x":x,"y":0,"button":"left"}))).is_err());}
    for text in ["", "x\0y", &"x".repeat(1025)]{assert!(parse(&command("text",2,serde_json::json!({"view":1,"text":text}))).is_err());}
}
struct Fake{calls:Arc<AtomicUsize>,dropped:Arc<AtomicBool>}
impl Drop for Fake{fn drop(&mut self){self.dropped.store(true,Ordering::SeqCst)}}
impl Backend for Fake{
    fn windows(&mut self)->Result<Vec<Window>,String>{Ok(vec![Window{token:ID.into(),title:"Test".into()}])}
    fn configure(&mut self,_:Mode,_:Option<&str>)->Result<(),String>{Ok(())}
    fn selected(&self)->String{ID.into()}
    fn capture(&mut self,_:Profile)->Result<Capture,String>{Ok(Capture{jpeg:vec![255,216,255,217],width:2,height:2,view:7})}
    fn input(&mut self,_:&Action)->Result<(),String>{self.calls.fetch_add(1,Ordering::SeqCst);Ok(())}
}
fn hub()->(Arc<Hub>,Arc<AtomicUsize>,Arc<AtomicBool>){let c=Arc::new(AtomicUsize::new(0));let d=Arc::new(AtomicBool::new(false));let calls=c.clone();let dropped=d.clone();(Hub::with_factory(Arc::new(move||Ok(Box::new(Fake{calls:calls.clone(),dropped:dropped.clone()})))),c,d)}
async fn frame(rx:&mut mpsc::Receiver<Message>)->Vec<u8>{loop{let m=tokio::time::timeout(Duration::from_secs(2),rx.recv()).await.unwrap().unwrap();if let Message::Binary(b)=m{return b.to_vec()}}}
#[tokio::test]async fn stale_identity_sequence_view_and_detach_cannot_replay_input(){
    let(h,c,d)=hub();assert!(h.route("unknown",&command("start",1,serde_json::json!({"mode":"phone"}))).is_err());
    let(g,mut rx)=h.attach("s".into());h.route("s",&command("start",1,serde_json::json!({"mode":"phone"}))).unwrap();let b=frame(&mut rx).await;assert_eq!(&b[..4],b"LRD1");assert_eq!(b.len(),52);
    h.route("s",&command("click",2,serde_json::json!({"view":6,"x":10,"y":10,"button":"left"}))).unwrap();
    h.route("s",&command("click",3,serde_json::json!({"view":7,"x":10,"y":10,"button":"left"}))).unwrap();
    h.route("s",&command("click",3,serde_json::json!({"view":7,"x":10,"y":10,"button":"left"}))).unwrap();
    h.route("s",&command("click",4,serde_json::json!({"view":7,"x":10,"y":10,"button":"left"})).replace(ID,"bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb")).unwrap();
    tokio::time::sleep(Duration::from_millis(250)).await;assert_eq!(c.load(Ordering::SeqCst),1);
    assert!(tokio::time::timeout(Duration::from_millis(200),rx.recv()).await.is_err(),"no second frame before ack");
    h.route("s",&command("ack",5,serde_json::json!({"frame":1}))).unwrap();let b=frame(&mut rx).await;assert_eq!(u32::from_be_bytes(b[36..40].try_into().unwrap()),2);
    drop(g);h.shutdown().await;assert!(d.load(Ordering::SeqCst));assert!(!h.snapshot().active);
}
#[tokio::test]async fn lost_phone_ack_stops_worker_and_restores_backend(){let(h,_,d)=hub();let(_g,mut rx)=h.attach("s".into());h.route("s",&command("start",1,serde_json::json!({"mode":"traditional"}))).unwrap();frame(&mut rx).await;tokio::time::timeout(Duration::from_secs(5),async{while h.snapshot().active{tokio::time::sleep(Duration::from_millis(50)).await}}).await.unwrap();assert!(d.load(Ordering::SeqCst));assert_eq!(h.snapshot().phase,"failed");}
#[tokio::test]async fn repeated_or_retired_start_never_restarts_a_lease(){let(h,_,_)=hub();let(_g,mut rx)=h.attach("s".into());let start=command("start",1,serde_json::json!({"mode":"traditional"}));h.route("s",&start).unwrap();frame(&mut rx).await;h.route("s",&start).unwrap();assert!(h.snapshot().active);h.stop(ID).unwrap();h.shutdown().await;assert!(!h.snapshot().active);h.route("s",&start).unwrap();assert!(!h.snapshot().active);}
#[tokio::test]async fn revocation_removes_route_before_late_reader_input(){let(h,c,d)=hub();let(_g,mut rx)=h.attach("s".into());h.route("s",&command("start",1,serde_json::json!({"mode":"phone"}))).unwrap();frame(&mut rx).await;h.detach("s");assert!(h.route("s",&command("click",2,serde_json::json!({"view":7,"x":10,"y":10,"button":"left"}))).is_err());h.shutdown().await;assert_eq!(c.load(Ordering::SeqCst),0);assert!(d.load(Ordering::SeqCst));}
#[tokio::test]
async fn toolbar_actions_require_negotiation_traditional_mode_and_current_view(){
    for (extension,mode,view,accepted) in [(false,"traditional",7,false),(true,"phone",7,false),(true,"traditional",6,false),(true,"traditional",7,true)]{
        let(h,calls,_)=hub();let(_guard,mut rx)=h.attach_controls("s".into(),Profile::Legacy,extension);
        h.route("s",&command("start",1,serde_json::json!({"mode":mode}))).unwrap();
        frame(&mut rx).await;
        for(i,key)in ["copy","paste","apps","desktop"].iter().enumerate(){
            assert_eq!(extension,h.route("s",&command("key",2+i as u64,serde_json::json!({"view":view,"key":key}))).is_ok());
        }
        h.route("s",&command("ack",10,serde_json::json!({"frame":1}))).unwrap();
        frame(&mut rx).await;
        assert_eq!(calls.load(Ordering::SeqCst),if accepted{4}else{0});
        h.stop(ID).unwrap();h.shutdown().await;
    }
}
#[test]fn hd_packets_stay_inside_existing_transport_bound_and_preserve_metadata(){
    let c=Capture{jpeg:vec![42;MAX_HD_JPEG],width:1920,height:1200,view:19};let parts=packets(ID,7,&c,Profile::Hd);assert_eq!(parts.len(),13);
    let mut restored=vec![];for(p,i)in parts.iter().zip(0..){assert!(p.len()<=60056);assert_eq!(&p[..4],b"LRD2");assert_eq!(u32::from_be_bytes(p[36..40].try_into().unwrap()),7);assert_eq!(u32::from_be_bytes(p[48..52].try_into().unwrap())as usize,MAX_HD_JPEG);assert_eq!(u32::from_be_bytes(p[52..56].try_into().unwrap())as usize,i*MAX_JPEG);restored.extend_from_slice(&p[56..]);}assert_eq!(restored,c.jpeg);
    let c=Capture{jpeg:vec![1;MAX_JPEG],width:1280,height:800,view:2};let old=packets(ID,1,&c,Profile::Legacy);assert_eq!(old.len(),1);assert_eq!(&old[0][..4],b"LRD1");assert_eq!(old[0].len(),60048);
}
#[tokio::test]async fn acknowledgement_wakes_capture_without_an_extra_fixed_poll_delay(){
    let(h,_,_)=hub();let(_g,mut rx)=h.attach_profile("s".into(),Profile::Hd);h.route("s",&command("start",1,serde_json::json!({"mode":"traditional"}))).unwrap();frame(&mut rx).await;
    tokio::time::sleep(Duration::from_millis(170)).await;let at=Instant::now();h.route("s",&command("ack",2,serde_json::json!({"frame":1}))).unwrap();frame(&mut rx).await;assert!(at.elapsed()<Duration::from_millis(100));h.shutdown().await;
}
#[cfg(windows)]#[test]#[ignore="FIFO desktop-ui native screen capture timing"]fn native_screen_capture_cost(){
    let mut backend=crate::reverse_desktop_native::create().unwrap();backend.configure(Mode::Traditional,None).unwrap();let mut costs=vec![];
    for _ in 0..7{let at=Instant::now();let image=backend.capture(Profile::Hd).unwrap();costs.push(at.elapsed().as_millis());eprintln!("NATIVE_CAPTURE {}x{} jpeg={}",image.width,image.height,image.jpeg.len());}
    costs.sort();eprintln!("NATIVE_CAPTURE median_ms={}",costs[3]);
}
#[tokio::test]async fn mode_switch_drains_the_old_image_before_sending_new_fragments(){
    let(h,_,_)=hub();let(_g,mut rx)=h.attach_profile("s".into(),Profile::Hd);h.route("s",&command("start",1,serde_json::json!({"mode":"traditional"}))).unwrap();frame(&mut rx).await;
    h.route("s",&command("mode",2,serde_json::json!({"mode":"phone"}))).unwrap();assert!(tokio::time::timeout(Duration::from_millis(180),rx.recv()).await.is_err(),"Mode must not bypass the one-image ACK bound");
    h.route("s",&command("ack",3,serde_json::json!({"frame":1}))).unwrap();frame(&mut rx).await;h.shutdown().await;
}
