//! Current-mirror permissions and child IDs. UI/HTTP use these same bounded commands.
use crate::{mirror_protocol::{self as protocol,Control,Input},mirror_audio_sink::{self as audio,Factory,Sink,Timeline},screen_video};
use serde::Serialize;
use serde_json::json;
use std::{collections::{BTreeMap,BTreeSet},sync::{Arc,Mutex,atomic::{AtomicU8,Ordering}},time::{Duration,Instant},path::PathBuf};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

#[derive(Clone,Default,Serialize)]pub struct File {pub id:String,pub name:String,pub phase:String,pub detail:String,#[serde(skip)]pub path:PathBuf}
#[derive(Clone,Default,Serialize)]pub struct Batch {pub id:String,pub active:bool,pub done:usize,pub total:usize,pub detail:String}
#[derive(Clone,Default,Serialize)]pub struct Snapshot {
    pub id:String,pub device:String,pub active:bool,pub control:bool,pub pointer:bool,pub keyboard:bool,pub content:bool,pub editor:u32,
    pub generation:u32,pub width:u32,pub height:u32,pub detail:String,pub audio:bool,pub volume:u8,pub sound:audio::Snapshot,pub files:Vec<File>,pub batch:Batch,
}
#[cfg(test)]mod tests {
    use super::*;use crate::screen_media as media;
    struct Fixture {hub:Arc<Hub>,video:Arc<screen_video::Hub>,_video:screen_video::Guard,_media:screen_video::MediaGuard,_mirror:Guard,_frames:mpsc::Receiver<screen_video::Event>,_video_commands:mpsc::Receiver<Message>,commands:mpsc::Receiver<Message>}
    fn fixture()->Fixture {
        let video=Arc::new(screen_video::Hub::default());let (vg,mut tx)=video.attach("control".into(),"phone".into(),"phone".into(),true);
        let offer=media::Control{kind:"video_offer".into(),id:"a".repeat(32),binding:"b".repeat(32),codec:"avc-annexb".into(),max_au:media::MAX_AU,max_chunk:media::MAX_CHUNK,long_edge:1280,short_edge:720,max_fps:30,..Default::default()};video.route("control",&screen_video::encode(&offer)).unwrap();let mut frames=video.subscribe(&offer.id).unwrap();let selected=media::parse(tx.try_recv().unwrap().to_text().unwrap()).unwrap();let (mg,_)=video.join("phone",&selected,"media".into()).unwrap();video.config("media",&screen_video::encode(&media::Control{kind:"video_config".into(),generation:1,width:576,height:1280,sps:"000000016742001f".into(),pps:"0000000168aa".into(),..selected.clone()})).unwrap();frames.try_recv().unwrap();let data=[0,0,0,1,0x65,0xaa];video.receive("media",&media::encode_packet(&selected,&media::Packet{generation:1,sequence:0,time_us:1,key:true,total:6,offset:0,payload:&data}).unwrap()).unwrap();
        let hub=Hub::with_output(video.clone(),Arc::new(||Err("No physical device in domain test".into())));let (guard,mut commands)=hub.attach("control".into(),"phone".into(),true);
        for (kind,fields) in [("mirror_offer",json!({"control":true,"audio":true})),("mirror_geometry",json!({"generation":1,"width":1080,"height":2400})),("mirror_state",json!({"pointer":true,"keyboard":true,"content":true,"editor":7,"phase":"ready","detail":""}))] {hub.route("control",&protocol::make(kind,&offer.id,&offer.binding,fields).unwrap().encode()).unwrap();}commands.try_recv().unwrap();
        hub.presented(&offer.id,1,1).unwrap();
        Fixture{hub,video,_video:vg,_media:mg,_mirror:guard,_frames:frames,_video_commands:tx,commands}
    }
    #[test]fn old_ids_editors_generations_and_recovery_cannot_control_current_phone(){
        let mut f=fixture();let mut c:Input=serde_json::from_value(json!({"id":"a".repeat(32),"generation":1,"op":"text","text":"中文","editor":8})).unwrap();assert!(f.hub.input(c.clone()).is_err());c.editor=Some(7);c.generation=2;assert!(f.hub.input(c.clone()).is_err());c.generation=1;assert_eq!(f.hub.input(c.clone()).unwrap(),1);assert_eq!(protocol::parse(f.commands.try_recv().unwrap().to_text().unwrap()).unwrap().s("text"),"中文");
        f.video.recover(&c.id,1).unwrap();assert!(f.hub.input(c.clone()).is_err());assert!(!f.hub.snapshot().pointer);f.video.stop(&c.id,"done");f.hub.tick();assert!(!f.hub.snapshot().active);assert!(f.hub.input(c).is_err());
    }
    #[test]fn delivery_requires_current_binding_authorized_transfer_and_editor(){
        let f=fixture();let id="a".repeat(32);let transfer="c".repeat(32);assert!(f.hub.deliver(&id,&transfer,"save",0).is_err());f.hub.mark_outgoing(&id,&transfer).unwrap();assert!(f.hub.deliver(&id,&transfer,"content",8).is_err());f.hub.deliver(&id,&transfer,"content",7).unwrap();assert_eq!(f.hub.delivery(&id,&transfer).unwrap(),None);
        let reply=protocol::make("mirror_delivery_result",&id,&"d".repeat(32),json!({"transfer_id":transfer,"batch":transfer,"ok":true,"detail":"accepted"})).unwrap();assert!(f.hub.route("control",&reply.encode()).is_err());let mut reply=reply;reply.binding="b".repeat(32);f.hub.route("control",&reply.encode()).unwrap();assert_eq!(f.hub.delivery(&id,&transfer).unwrap(),Some((true,"accepted".into())));assert!(f.hub.route("control",&reply.encode()).is_err());
    }
    #[test]fn audio_failure_and_cancel_do_not_stop_video(){let f=fixture();let id="a".repeat(32);let batch=f.hub.begin_batch(&id,2).unwrap();f.hub.cancel_batch(&id,&batch).unwrap();assert!(!f.hub.batch_live(&id,&batch));let join=protocol::make("mirror_audio_join",&id,&"b".repeat(32),json!({})).unwrap();assert!(f.hub.join_audio("other",&join,"sound".into()).is_err());assert!(f.hub.join_audio("phone",&join,"sound".into()).is_err());assert_eq!(f.hub.snapshot().sound.phase,"failed");assert!(f.video.snapshot().active());}
    #[test]fn cancelled_delivery_cannot_complete_a_later_retry(){let f=fixture();let id="a".repeat(32);let file="c".repeat(32);let batch=f.hub.begin_batch(&id,1).unwrap();f.hub.mark_outgoing(&id,&file).unwrap();f.hub.deliver_batch(&id,&file,"save",0,&batch).unwrap();f.hub.cancel_batch(&id,&batch).unwrap();assert_eq!(f.hub.delivery(&id,&file).unwrap().unwrap().0,false);f.hub.deliver(&id,&file,"save",0).unwrap();let mut receipt=protocol::make("mirror_delivery_result",&id,&"b".repeat(32),json!({"transfer_id":file,"batch":batch,"ok":true,"detail":"late"})).unwrap();f.hub.route("control",&receipt.encode()).unwrap();assert!(f.hub.delivery(&id,&file).unwrap().is_none());receipt.fields.insert("batch".into(),json!(file));f.hub.route("control",&receipt.encode()).unwrap();assert_eq!(f.hub.delivery(&id,&file).unwrap().unwrap().0,true);}
}
struct Delivery {batch:String,result:Option<(bool,String)>,cancelled:bool}
struct Peer {device:String,enabled:bool,out:mpsc::Sender<Message>}
struct Stream {
    row:Snapshot,session:String,binding:String,sequence:u32,budget:u32,budget_at:Instant,
    shares:BTreeSet<String>,outgoing:BTreeSet<String>,audio_transport:Option<String>,audio_generation:u32,audio_sequence:Option<u32>,audio_pts:u64,
    sound:Option<Sink>,clock:Arc<Mutex<Timeline>>,volume:Arc<AtomicU8>,joining:bool,
    deliveries:BTreeMap<String,Delivery>,audio_budget:u32,audio_budget_at:Instant,
}
#[derive(Default)]struct State {peers:BTreeMap<String,Peer>,stream:Option<Stream>}
pub struct Hub {state:Mutex<State>,video:Arc<screen_video::Hub>,factory:Factory}
pub struct Guard {hub:Arc<Hub>,session:String}
impl Drop for Guard {fn drop(&mut self){self.hub.detach(&self.session)}}
pub struct AudioGuard {hub:Arc<Hub>,transport:String}
impl Drop for AudioGuard {fn drop(&mut self){self.hub.close_audio(&self.transport)}}
impl Hub {
    pub fn new(video:Arc<screen_video::Hub>)->Arc<Self>{Self::with_output(video,audio::native())}
    pub fn with_output(video:Arc<screen_video::Hub>,factory:Factory)->Arc<Self>{Arc::new(Self{state:Mutex::new(State::default()),video,factory})}
    pub fn attach(self:&Arc<Self>,session:String,device:String,enabled:bool)->(Guard,mpsc::Receiver<Message>){
        let(out,rx)=mpsc::channel(32);self.state.lock().unwrap().peers.insert(session.clone(),Peer{device,enabled,out});(Guard{hub:self.clone(),session},rx)
    }
    fn detach(&self,session:&str){let old={let mut s=self.state.lock().unwrap();s.peers.remove(session);if s.stream.as_ref().is_some_and(|t|t.session==session){s.stream.take()}else{None}};Self::dispose(old)}
    fn dispose(old:Option<Stream>){if let Some(mut t)=old {t.clock.lock().unwrap().active=false;t.sound.take();}}
    fn live(&self,t:&Stream)->bool{self.video.mirror_binding(&t.session,&t.row.id,&t.binding)}
    fn emit(s:&State,t:&Stream,c:Control)->Result<(),String>{s.peers.get(&t.session).ok_or("镜像连接已结束")?.out.try_send(Message::Text(c.encode().into())).map_err(|_|"镜像操作暂时繁忙".into())}
    pub fn route(&self,session:&str,text:&str)->Result<(),String>{
        let c=protocol::parse(text)?;let mut s=self.state.lock().unwrap();let peer=s.peers.get(session).ok_or("镜像会话不存在")?;
        if !peer.enabled{return Err("未协商镜像交互".into())}
        if c.kind=="mirror_offer" {
            if !self.video.mirror_binding(session,&c.id,&c.binding){return Err("镜像与视频绑定不匹配".into())}
            if s.stream.as_ref().is_some_and(|t|self.live(t)){return Err("已有镜像交互".into())}
            let device=peer.device.clone();let old=s.stream.take();drop(s);Self::dispose(old);let mut s=self.state.lock().unwrap();
            if !self.video.mirror_binding(session,&c.id,&c.binding) || !s.peers.contains_key(session){return Err("镜像已结束".into())}
            let t=Stream {row:Snapshot{id:c.id.clone(),device,active:true,control:c.b("control"),audio:c.b("audio"),volume:100,..Default::default()},session:session.into(),binding:c.binding.clone(),sequence:0,budget:0,budget_at:Instant::now(),shares:BTreeSet::new(),outgoing:BTreeSet::new(),deliveries:BTreeMap::new(),audio_budget:0,audio_budget_at:Instant::now(),audio_transport:None,audio_generation:0,audio_sequence:None,audio_pts:0,sound:None,clock:Arc::new(Mutex::new(Timeline::default())),volume:Arc::new(AtomicU8::new(100)),joining:false};
            Self::emit(&s,&t,protocol::make("mirror_accept",&c.id,&c.binding,json!({}))?)?;s.stream=Some(t);return Ok(())
        }
        let Some(t)=s.stream.as_mut().filter(|t|t.row.id==c.id)else{return Ok(())};
        if t.session!=session || t.binding!=c.binding{return Err("镜像控制绑定不匹配".into())}
        if c.kind=="mirror_stop" {let old=s.stream.take();drop(s);Self::dispose(old);return Ok(())}
        if !self.live(t){return Ok(())}
        match c.kind.as_str(){
            "mirror_geometry"=>{
                let g=c.n("generation") as u32;if g<t.row.generation{return Err("镜像画面代际过期".into())}
                if g!=t.row.generation {t.clock.lock().unwrap().active=false;}
                t.row.generation=g;t.row.width=c.n("width") as u32;t.row.height=c.n("height") as u32;
            }
            "mirror_state"=>{t.row.pointer=t.row.control&&c.b("pointer");t.row.keyboard=t.row.control&&c.b("keyboard");t.row.content=t.row.control&&c.b("content");t.row.editor=c.n("editor") as u32;t.row.detail=c.s("detail").into();}
            "mirror_sound"=>{t.row.sound.phase=c.s("phase").into();t.row.sound.detail=c.s("detail").into();t.row.detail=c.s("detail").into();}
            "mirror_result"=>{if c.n("sequence")>t.sequence as i64{return Err("镜像回执序号无效".into())}if !c.b("ok"){t.row.detail=c.s("detail").into();}}
            "mirror_share"=>{if t.shares.len()>=512 || !t.shares.insert(c.s("transfer_id").into()){return Err("镜像文件数量超限或重复".into())}}
            "mirror_delivery_result"|"mirror_batch_result"=>{let key=if c.kind=="mirror_batch_result"{c.s("batch")}else{c.s("transfer_id")};let result=t.deliveries.get_mut(key).ok_or("文件交付未授权")?;if result.batch!=c.s("batch") || result.cancelled{return Ok(())}if result.result.is_some(){return Err("交付回执重复".into())}result.result=Some((c.b("ok"),c.s("detail").into()));t.row.detail=c.s("detail").into();}
            _=>return Err("镜像控制方向无效".into()),
        };Ok(())
    }
    pub fn snapshot(&self)->Snapshot {
        let s=self.state.lock().unwrap();let Some(t)=s.stream.as_ref()else{return Snapshot::default()};let mut row=t.row.clone();row.active=self.live(t);
        let v=self.video.snapshot();if !row.active || v.recovering || v.phase!="streaming" || v.generation!=row.generation {row.pointer=false;row.keyboard=false;row.content=false;}
        row.sound=t.sound.as_ref().map(Sink::snapshot).unwrap_or_else(||if !t.row.sound.phase.is_empty(){t.row.sound.clone()}else{audio::Snapshot{phase:if row.audio{"waiting"}else{"off"}.into(),..Default::default()}});row
    }
    pub fn context(&self,id:&str)->Result<(String,String,String),String>{let s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id&&self.live(t)).ok_or("本次镜像已结束")?;Ok((t.row.device.clone(),t.binding.clone(),t.session.clone()))}
    pub fn owns_transfer(&self,id:&str,transfer:&str)->bool{let s=self.state.lock().unwrap();s.stream.as_ref().is_some_and(|t|t.row.id==id&&self.live(t)&&(t.shares.contains(transfer)||t.outgoing.contains(transfer)))}
    pub fn begin_batch(&self,id:&str,total:usize)->Result<String,String>{let mut bytes=[0u8;16];getrandom::fill(&mut bytes).map_err(|_|"文件批次随机数不可用")?;let batch:String=bytes.iter().map(|b|format!("{b:02x}")).collect();let mut s=self.state.lock().unwrap();let t=s.stream.as_mut().filter(|t|t.row.id==id&&self.live(t)).ok_or("镜像已结束")?;if t.row.batch.active{return Err("当前文件批次尚未结束".into())}t.row.batch=Batch{id:batch.clone(),active:true,total,detail:"正在准备文件".into(),..Default::default()};Ok(batch)}
    pub fn batch_live(&self,id:&str,batch:&str)->bool {let s=self.state.lock().unwrap();s.stream.as_ref().is_some_and(|t|t.row.id==id&&self.live(t)&&t.row.batch.id==batch&&t.row.batch.active)}
    pub fn batch_update(&self,id:&str,batch:&str,done:usize,detail:String,active:bool){
        let mut s=self.state.lock().unwrap();let Some(t)=s.stream.as_ref().filter(|t|t.row.id==id&&t.row.batch.id==batch&&t.row.batch.active)else{return};
        let cancel_failed=!active && Self::emit(&s,t,protocol::make("mirror_cancel_batch",id,&t.binding,json!({"batch":batch})).unwrap()).is_err();
        let t=s.stream.as_mut().unwrap();if !active{for delivery in t.deliveries.values_mut().filter(|d|d.batch==batch&&d.result.is_none()){delivery.cancelled=true;delivery.result=Some((false,"交付已取消，文件已保存".into()));}}t.row.batch.done=done;t.row.batch.detail=detail;t.row.batch.active=active;drop(s);
        if cancel_failed{self.video.stop(id,"交付取消未确认，镜像已停止");}
    }
    pub fn cancel_batch(&self,id:&str,batch:&str)->Result<(),String>{let done={let s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id&&t.row.batch.id==batch&&t.row.batch.active&&self.live(t)).ok_or("本次文件批次已结束")?;t.row.batch.done};self.batch_update(id,batch,done,"已取消，剩余文件未发送".into(),false);Ok(())}
    pub fn input(&self,c:Input)->Result<u32,String>{
        let mut s=self.state.lock().unwrap();let t=s.stream.as_mut().filter(|t|t.row.id==c.id&&self.live(t)).ok_or("本次镜像已结束")?;
        let clock=t.clock.lock().unwrap();if !clock.active||clock.generation!=c.generation||clock.at.elapsed()>Duration::from_millis(800){return Err("请等待当前手机画面".into())}drop(clock);
        let v=self.video.snapshot();if !t.row.control || v.recovering || v.phase!="streaming" || c.generation!=t.row.generation || c.generation!=v.generation{return Err("控制已暂停，请等待当前画面".into())}
        if matches!(c.op.as_str(),"text"|"key") {if !t.row.keyboard || c.editor!=Some(t.row.editor){return Err("手机输入框已变化".into())}}else if !t.row.pointer{return Err("请在手机开启控制权限".into())}
        if t.budget_at.elapsed()>=Duration::from_secs(1){t.budget=0;t.budget_at=Instant::now()}
        if t.budget>=90 || t.sequence==i32::MAX as u32{return Err("输入频率过高".into())}t.budget+=1;
        let seq=t.sequence+1;let binding=t.binding.clone();let id=t.row.id.clone();let session=t.session.clone();
        let mut fields=serde_json::to_value(c).map_err(|_|"镜像输入无效")?;fields.as_object_mut().unwrap().remove("id");fields["sequence"]=json!(seq);
        let message=protocol::make("mirror_input",&id,&binding,fields)?;
        s.peers.get(&session).ok_or("镜像连接已结束")?.out.try_send(Message::Text(message.encode().into())).map_err(|_|"镜像输入队列已满")?;
        s.stream.as_mut().unwrap().sequence=seq;Ok(seq)
    }
    pub fn release(&self,id:&str)->Result<(),String>{let s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id).ok_or("本次镜像已结束")?;Self::emit(&s,t,protocol::make("mirror_release",id,&t.binding,json!({}))?)}
    pub fn stop(&self,id:&str){let old={let mut s=self.state.lock().unwrap();if s.stream.as_ref().is_some_and(|t|t.row.id==id){if let Some(t)=s.stream.as_ref(){let _=Self::emit(&s,t,protocol::make("mirror_stop",id,&t.binding,json!({})).unwrap());}s.stream.take()}else{None}};Self::dispose(old)}
    pub fn tick(&self){let old={let mut s=self.state.lock().unwrap();if s.stream.as_ref().is_some_and(|t|!self.live(t)){s.stream.take()}else{None}};Self::dispose(old)}
    pub fn presented(&self,id:&str,generation:u32,time_us:u64)->Result<(),String>{
        if time_us>9_007_199_254_740_991{return Err("视频时间无效".into())}
        let s=self.state.lock().unwrap();let Some(t)=s.stream.as_ref().filter(|t|t.row.id==id&&self.live(t))else{return Ok(())};let v=self.video.snapshot();
        if generation!=t.row.generation || generation!=v.generation || v.recovering{return Ok(())}
        let mut clock=t.clock.lock().unwrap();if clock.generation==generation&&clock.active&&time_us<clock.time_us{return Err("视频时间倒退".into())}
        *clock=Timeline{active:true,generation,time_us,at:Instant::now()};Ok(())
    }
    pub fn volume(&self,id:&str,value:u8)->Result<(),String>{if value>100{return Err("音量无效".into())}let mut s=self.state.lock().unwrap();let t=s.stream.as_mut().filter(|t|t.row.id==id&&self.live(t)).ok_or("本次镜像已结束")?;t.row.volume=value;t.volume.store(value,Ordering::Release);Ok(())}
    pub fn join_audio(self:&Arc<Self>,device:&str,c:&Control,transport:String)->Result<(AudioGuard,String),String>{
        let (clock,volume,session)={let mut s=self.state.lock().unwrap();let t=s.stream.as_mut().filter(|t|t.row.id==c.id&&t.binding==c.binding&&t.row.device==device&&t.row.audio&&self.live(t)).ok_or("投屏声音未授权")?;
            if t.joining||t.audio_transport.is_some(){return Err("投屏声音已连接".into())}t.joining=true;(t.clock.clone(),t.volume.clone(),t.session.clone())};
        let output=(self.factory)();let mut s=self.state.lock().unwrap();let Some(t)=s.stream.as_mut().filter(|t|t.row.id==c.id&&t.binding==c.binding&&t.joining&&self.live(t))else{return Err("镜像已结束".into())};t.joining=false;
        let output=match output{Ok(output)=>output,Err(e)=>{t.row.sound.phase="failed".into();t.row.sound.detail=e.clone();return Err(e)}};t.sound=Some(Sink::start(output,clock,volume));t.audio_transport=Some(transport.clone());t.audio_generation=0;t.audio_sequence=None;
        Ok((AudioGuard{hub:self.clone(),transport},session))
    }
    pub fn audio_allowed(&self,transport:&str)->bool {let s=self.state.lock().unwrap();s.stream.as_ref().is_some_and(|t|t.audio_transport.as_deref()==Some(transport)&&self.live(t)&&t.sound.as_ref().is_some_and(|s|s.snapshot().phase!="failed"))}
    pub fn audio_packet(&self,transport:&str,bytes:&[u8])->Result<(),String>{
        let p=crate::mirror_audio_protocol::packet(bytes)?;let mut s=self.state.lock().unwrap();let t=s.stream.as_mut().filter(|t|t.audio_transport.as_deref()==Some(transport)&&self.live(t)).ok_or("声音会话已结束")?;
        if t.audio_budget_at.elapsed()>=Duration::from_secs(1){t.audio_budget=0;t.audio_budget_at=Instant::now()}t.audio_budget+=1;if t.audio_budget>60{return Err("声音帧频率超限".into())}
        if p.id!=t.row.id||p.binding!=t.binding{return Err("声音帧绑定无效".into())}
        let v=self.video.snapshot();if p.generation<t.row.generation || p.generation<v.generation{return Ok(())}if p.generation>t.row.generation{return Err("声音代际无效".into())}
        if p.generation!=t.audio_generation {t.audio_generation=p.generation;t.audio_sequence=None;t.audio_pts=0;}
        if t.audio_sequence.is_some_and(|seq|p.sequence<=seq) || (t.audio_sequence.is_some()&&p.time_us<=t.audio_pts){return Err("声音序号或时间倒退".into())}
        t.audio_sequence=Some(p.sequence);t.audio_pts=p.time_us;
        if !v.recovering {t.sound.as_ref().ok_or("声音输出未就绪")?.push(audio::Frame{generation:p.generation,time_us:p.time_us,pcm:p.pcm.to_vec()});}Ok(())
    }
    fn close_audio(&self,transport:&str){let sound={let mut s=self.state.lock().unwrap();s.stream.as_mut().filter(|t|t.audio_transport.as_deref()==Some(transport)).and_then(|t|{t.audio_transport=None;t.row.sound.phase="stopped".into();t.row.sound.detail="声音连接已结束".into();t.sound.take()})};drop(sound)}
    pub fn mark_outgoing(&self,id:&str,transfer:&str)->Result<(),String>{let mut s=self.state.lock().unwrap();let t=s.stream.as_mut().filter(|t|t.row.id==id&&self.live(t)).ok_or("镜像已结束")?;if t.outgoing.len()>=512{return Err("本次镜像文件已达上限".into())}t.outgoing.insert(transfer.into());Ok(())}
    pub fn deliver(&self,id:&str,transfer:&str,mode:&str,editor:u32)->Result<(),String>{self.deliver_owned(id,transfer,mode,editor,None)}
    pub fn deliver_batch(&self,id:&str,transfer:&str,mode:&str,editor:u32,batch:&str)->Result<(),String>{self.deliver_owned(id,transfer,mode,editor,Some(batch))}
    fn deliver_owned(&self,id:&str,transfer:&str,mode:&str,editor:u32,batch:Option<&str>)->Result<(),String>{
        let mut s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id&&self.live(t)&&t.outgoing.contains(transfer)).ok_or("文件不属于本次镜像")?;
        if batch.is_some_and(|b|t.row.batch.id!=b||!t.row.batch.active){return Err("文件批次已取消".into())}
        if t.deliveries.get(transfer).is_some_and(|v|v.result.is_none()&&!v.cancelled){return Err("文件仍在交付".into())}
        let v=self.video.snapshot();if mode=="content"&&(!t.row.content||editor!=t.row.editor||v.recovering||v.generation!=t.row.generation){return Err("手机输入框已变化，文件已保存".into())}
        Self::emit(&s,t,protocol::make("mirror_deliver",id,&t.binding,json!({"transfer_id":transfer,"mode":mode,"editor":editor,"batch":batch.unwrap_or(transfer)}))?)?;
        s.stream.as_mut().unwrap().deliveries.insert(transfer.into(),Delivery{batch:batch.unwrap_or(transfer).into(),result:None,cancelled:false});Ok(())
    }
    pub fn delivery(&self,id:&str,key:&str)->Result<Option<(bool,String)>,String>{let s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id&&self.live(t)).ok_or("镜像已结束")?;t.deliveries.get(key).map(|d|d.result.clone()).ok_or("交付任务不存在".into())}
    pub fn deliver_group(&self,id:&str,batch:&str,ids:&[String])->Result<(),String>{let mut s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id&&self.live(t)&&t.row.batch.id==batch&&t.row.batch.active).ok_or("批次已结束")?;if ids.iter().any(|v|!t.outgoing.contains(v)){return Err("文件不属于本次镜像".into())}Self::emit(&s,t,protocol::make("mirror_batch",id,&t.binding,json!({"batch":batch,"transfer_ids":ids.join(",")}))?)?;s.stream.as_mut().unwrap().deliveries.insert(batch.into(),Delivery{batch:batch.into(),result:None,cancelled:false});Ok(())}
    pub fn received(&self,p:&crate::transfer::Progress){
        if p.direction!="receive"||p.phase!="completed"{return}let mut s=self.state.lock().unwrap();let Some(t)=s.stream.as_mut().filter(|t|t.row.device==p.device_id&&t.shares.contains(&p.id)&&self.live(t))else{return};
        if !t.row.files.iter().any(|f|f.id==p.id){if t.row.files.len()>=20{t.row.files.remove(0);}t.row.files.push(File{id:p.id.clone(),name:p.name.clone(),phase:p.phase.clone(),detail:String::new(),path:PathBuf::from(&p.location)})}
    }
    pub fn drag_path(&self,id:&str,file:&str)->Result<PathBuf,String>{let s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id&&self.live(t)).ok_or("镜像已结束")?;t.row.files.iter().find(|f|f.id==file&&!f.path.as_os_str().is_empty()).map(|f|f.path.clone()).ok_or("文件尚未接收完成".into())}
}
