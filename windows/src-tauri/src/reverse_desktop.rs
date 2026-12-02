//! Authenticated reverse desktop leases. Native work never runs on the session reader.
use serde::{Deserialize, Serialize};
use std::{collections::{BTreeMap,BTreeSet}, sync::{Arc, Mutex, atomic::{AtomicBool, Ordering}, mpsc as sync}, time::{Duration, Instant}};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

pub const MAX_JPEG: usize = 60_000;
pub const MAX_HD_JPEG:usize=768_000;
#[derive(Clone,Copy,Debug,PartialEq)]pub enum Profile{Legacy,Hd}
impl Profile {
    pub fn max_jpeg(self)->usize{if self==Self::Hd{MAX_HD_JPEG}else{MAX_JPEG}}
    pub fn max_edge(self)->u16{if self==Self::Hd{1920}else{1280}}
    fn period(self)->Duration{Duration::from_millis(if self==Self::Hd{50}else{125})}
}
pub fn random_id()->Result<String,String>{let mut bytes=[0u8;16];getrandom::fill(&mut bytes).map_err(|_|"随机标识不可用")?;Ok(bytes.iter().map(|b|format!("{b:02x}")).collect())}
#[derive(Clone, Copy, Debug, Deserialize, Serialize, PartialEq)]
#[serde(rename_all="lowercase")]
pub enum Mode { Phone, Traditional }
#[derive(Clone, Debug, Deserialize)]
#[serde(tag="type", deny_unknown_fields)]
pub enum Action {
    #[serde(rename="desktop_start")] Start {v:u8,id:String,seq:u64,mode:Mode},
    #[serde(rename="desktop_stop")] Stop {v:u8,id:String,seq:u64},
    #[serde(rename="desktop_ack")] Ack {v:u8,id:String,seq:u64,frame:u32},
    #[serde(rename="desktop_mode")] Mode {v:u8,id:String,seq:u64,mode:Mode},
    #[serde(rename="desktop_select")] Select {v:u8,id:String,seq:u64,window:String},
    #[serde(rename="desktop_click")] Click {v:u8,id:String,seq:u64,view:u32,x:u16,y:u16,button:String},
    #[serde(rename="desktop_scroll")] Scroll {v:u8,id:String,seq:u64,view:u32,delta:i16},
    #[serde(rename="desktop_text")] Text {v:u8,id:String,seq:u64,view:u32,text:String},
    #[serde(rename="desktop_key")] Key {v:u8,id:String,seq:u64,view:u32,key:String},
}
impl Action {
    pub fn identity(&self)->(u8,&str,u64) {match self {
        Self::Start{v,id,seq,..}|Self::Stop{v,id,seq}|Self::Ack{v,id,seq,..}|Self::Mode{v,id,seq,..}|Self::Select{v,id,seq,..}|Self::Click{v,id,seq,..}|Self::Scroll{v,id,seq,..}|Self::Text{v,id,seq,..}|Self::Key{v,id,seq,..}=>(*v,id,*seq)
    }}
    fn toolbar(&self)->bool {matches!(self,Self::Key{key,..} if matches!(key.as_str(),"copy"|"paste"|"apps"|"desktop"))}
    fn view(&self)->Option<u32>{match self {Self::Click{view,..}|Self::Scroll{view,..}|Self::Text{view,..}|Self::Key{view,..}=>Some(*view),_=>None}}
}
pub fn handles(text:&str)->bool {serde_json::from_str::<serde_json::Value>(text).ok().and_then(|v|v["type"].as_str().map(|s|s.starts_with("desktop_"))).unwrap_or(false)}
pub fn parse(text:&str)->Result<Action,String>{
    if text.len()>4096{return Err("电脑操作消息过大".into())}
    let action:Action=serde_json::from_str(text).map_err(|_|"电脑操作字段无效")?;
    let (v,id,seq)=action.identity();
    if v!=1 || !crate::audio_share::valid_id(id) || seq==0 || seq>9_007_199_254_740_991 {return Err("电脑操作标识无效".into())}
    let valid=match &action {
        Action::Select{window,..}=>crate::audio_share::valid_id(window),
        Action::Click{x,y,button,..}=>*x<=10000 && *y<=10000 && ["left","right","double"].contains(&button.as_str()),
        Action::Scroll{delta,..}=>*delta!=0 && delta.unsigned_abs()<=1200,
        Action::Text{text,..}=>!text.is_empty() && text.len()<=1024 && !text.chars().any(|c|c.is_control()),
        Action::Key{key,..}=>action.toolbar() || ["enter","backspace","tab","escape","left","right","up","down","delete"].contains(&key.as_str()),
        _=>true
    };
    if !valid || action.view()==Some(0){return Err("电脑操作参数无效".into())} Ok(action)
}
#[derive(Clone, Serialize)]pub struct Window {pub token:String,pub title:String}
fn checked_windows(rows:Vec<Window>)->Result<Vec<Window>,String>{let mut used=BTreeSet::new();if rows.len()>12 || rows.iter().any(|w|!crate::audio_share::valid_id(&w.token) || !used.insert(w.token.clone()) || w.title.is_empty() || w.title.chars().count()>32 || w.title.chars().any(char::is_control)){return Err("电脑应用列表字段无效".into())}Ok(rows)}
pub struct Capture {pub jpeg:Vec<u8>,pub width:u16,pub height:u16,pub view:u32}
pub trait Backend {
    fn windows(&mut self)->Result<Vec<Window>,String>;
    fn configure(&mut self,mode:Mode,selected:Option<&str>)->Result<(),String>;
    fn selected(&self)->String;
    fn capture(&mut self,profile:Profile)->Result<Capture,String>;
    fn input(&mut self,action:&Action)->Result<(),String>;
}
type Factory=Arc<dyn Fn()->Result<Box<dyn Backend>,String>+Send+Sync>;
#[derive(Clone,Default,Serialize)]pub struct Snapshot {pub id:String,pub active:bool,pub phase:String,pub detail:String}
struct Running {session:String,id:String,cancel:Arc<AtomicBool>,input:sync::SyncSender<Action>,sequence:u64,done:Arc<AtomicBool>}
#[derive(Clone)]struct Route{output:mpsc::Sender<Message>,profile:Profile,toolbar:bool}
#[derive(Default)]struct Inner {routes:BTreeMap<String,Route>,used:BTreeMap<String,BTreeSet<String>>,running:Option<Running>,snapshot:Snapshot}
pub struct Hub {inner:Mutex<Inner>,factory:Factory}
pub struct Guard {hub:Arc<Hub>,session:String}
impl Drop for Guard {fn drop(&mut self){self.hub.detach(&self.session)}}
impl Hub {
    pub fn new()->Arc<Self>{Self::with_factory(Arc::new(crate::reverse_desktop_native::create))}
    fn with_factory(factory:Factory)->Arc<Self>{Arc::new(Self{inner:Mutex::new(Inner::default()),factory})}
    pub fn snapshot(&self)->Snapshot{self.inner.lock().unwrap().snapshot.clone()}
    pub(crate) fn detach(&self,session:&str){let mut s=self.inner.lock().unwrap();s.routes.remove(session);s.used.remove(session);if let Some(r)=&s.running {if r.session==session{r.cancel.store(true,Ordering::Release)}}}
    pub fn attach(self:&Arc<Self>,session:String)->(Guard,mpsc::Receiver<Message>){self.attach_profile(session,Profile::Legacy)}
    pub fn attach_profile(self:&Arc<Self>,session:String,profile:Profile)->(Guard,mpsc::Receiver<Message>){self.attach_controls(session,profile,false)}
    pub fn attach_controls(self:&Arc<Self>,session:String,profile:Profile,toolbar:bool)->(Guard,mpsc::Receiver<Message>){let(tx,rx)=mpsc::channel(if profile==Profile::Hd{16}else{4});self.inner.lock().unwrap().routes.insert(session.clone(),Route{output:tx,profile,toolbar});(Guard{hub:self.clone(),session},rx)}
    pub fn stop(&self,id:&str)->Result<(),String>{if !crate::audio_share::valid_id(id){return Err("电脑会话标识无效".into())}let s=self.inner.lock().unwrap();if let Some(r)=&s.running{if r.id==id{r.cancel.store(true,Ordering::Release)}}Ok(())}
    pub async fn shutdown(&self){let done={let s=self.inner.lock().unwrap();s.running.as_ref().map(|r|{r.cancel.store(true,Ordering::Release);r.done.clone()})};if let Some(done)=done{while !done.load(Ordering::Acquire){tokio::time::sleep(Duration::from_millis(10)).await}}}
    pub fn route(self:&Arc<Self>,session:&str,text:&str)->Result<(),String>{
        let action=parse(text)?;let (_,id,seq)=action.identity();let id=id.to_owned();let mut s=self.inner.lock().map_err(|_|"电脑状态不可用")?;
        let Route{output,profile,toolbar}=s.routes.get(session).ok_or("电脑会话已结束")?.clone();
        if action.toolbar() && !toolbar{return Err("未协商桌面工具栏".into())}
        if let Action::Start{mode,..}=action {
            let used=s.used.entry(session.into()).or_default();if used.contains(&id){return Ok(())}
            if used.len()>=256{let _=output.try_send(state(&id,"failed","请重新连接电脑后开始",mode,vec![],"",0));return Ok(())}used.insert(id.clone());
            if s.running.is_some(){let _=output.try_send(state(&id,"failed","电脑正在使用中",mode,vec![],"",0));return Ok(())}
            let(tx,rx)=sync::sync_channel(8);let cancel=Arc::new(AtomicBool::new(false));let done=Arc::new(AtomicBool::new(false));
            s.snapshot=Snapshot{id:id.clone(),active:true,phase:"starting".into(),detail:"正在连接手机".into()};
            s.running=Some(Running{session:session.into(),id:id.clone(),cancel:cancel.clone(),input:tx,sequence:seq,done:done.clone()});
            let hub=self.clone();let session=session.to_owned();drop(s);
            std::thread::spawn(move||{hub.worker(&session,&id,mode,profile,output,rx,&cancel);done.store(true,Ordering::Release);});
        }else if let Some(r)=s.running.as_mut(){
            if r.session!=session || r.id!=id || seq<=r.sequence{return Ok(())}r.sequence=seq;
            if matches!(action,Action::Stop{..}){r.cancel.store(true,Ordering::Release)}else if r.input.try_send(action).is_err(){r.cancel.store(true,Ordering::Release)}
        }
        Ok(())
    }
    fn worker(&self,session:&str,id:&str,mut mode:Mode,profile:Profile,output:mpsc::Sender<Message>,input:sync::Receiver<Action>,cancel:&AtomicBool){
        // Backend Drop restores only windows changed by this lease; actions are atomic key/click pairs.
        let result=(||->Result<(),String>{
            if cancel.load(Ordering::Acquire){return Ok(())}let mut backend=(self.factory)()?;
            if cancel.load(Ordering::Acquire){return Ok(())}
            let mut windows=checked_windows(backend.windows()?)?;
            backend.configure(mode,if mode==Mode::Phone{windows.first().map(|w|w.token.as_str())}else{None})?;
            let mut sequence=0u32;let mut acknowledged=0u32;let mut view=0u32;let mut announced=0u32;let mut last=Instant::now();let mut list_at=Instant::now()-Duration::from_secs(3);let mut next=Instant::now();
            while !cancel.load(Ordering::Acquire){
                let wait=if sequence==acknowledged{next.saturating_duration_since(Instant::now()).min(Duration::from_millis(10))}else{Duration::from_millis(10)};
                for i in 0..8 {if cancel.load(Ordering::Acquire){break}let action=if i==0{input.recv_timeout(wait).ok()}else{input.try_recv().ok()};let Some(action)=action else{break};last=Instant::now();
                    #[cfg(test)]if !matches!(&action,Action::Ack{..}){eprintln!("reverse worker: action {}",match &action{Action::Select{..}=>"select",Action::Mode{..}=>"mode",_=>"input"});}
                    if action.view().is_some_and(|v|v!=view){continue}
                    if action.toolbar() && mode!=Mode::Traditional {continue}
                    match action {
                        Action::Ack{frame,..}=>{if frame==sequence{acknowledged=frame}},
                        Action::Mode{mode:next,..}=>{mode=next;let selected=backend.selected();backend.configure(mode,if mode==Mode::Phone && selected.is_empty(){windows.first().map(|w|w.token.as_str())}else{None})?;view=0;list_at=Instant::now()-Duration::from_secs(3)},
                        Action::Select{window,..}=>{backend.configure(mode,Some(&window))?;view=0;list_at=Instant::now()-Duration::from_secs(3)},
                        _=>backend.input(&action)?
                    }
                }
                if last.elapsed()>Duration::from_secs(3){return Err("手机画面回执超时，请重新开始".into())}
                if sequence==acknowledged && Instant::now()>=next {
                    let started=Instant::now();
                    #[cfg(test)]if sequence==0 || view==0{eprintln!("reverse worker: capture after configure");}
                    #[cfg(test)]let capture_at=Instant::now();
                    let capture=backend.capture(profile)?;view=capture.view;
                    #[cfg(test)]eprintln!("reverse worker: capture elapsed {}ms jpeg {} bytes",capture_at.elapsed().as_millis(),capture.jpeg.len());
                    if cancel.load(Ordering::Acquire){break}
                    if capture.jpeg.len()<4 || capture.jpeg.len()>profile.max_jpeg() || capture.width==0 || capture.height==0 || capture.width>profile.max_edge() || capture.height>profile.max_edge() || view==0{return Err("电脑画面超过限制".into())}
                    if list_at.elapsed()>Duration::from_secs(2) || announced!=view{windows=checked_windows(backend.windows()?)?;output.try_send(state(id,"ready","正在使用电脑",mode,windows.clone(),&backend.selected(),view)).map_err(|_|"电脑状态通道繁忙")?;let mut s=self.inner.lock().unwrap();s.snapshot.phase="ready".into();s.snapshot.detail="手机正在使用电脑".into();announced=view;list_at=Instant::now()}
                    sequence=sequence.checked_add(1).ok_or("电脑画面序号已用尽")?;
                    for bytes in packets(id,sequence,&capture,profile){output.try_send(Message::Binary(bytes.into())).map_err(|_|"电脑画面通道繁忙")?;}
                    next=started+profile.period();
                }
            }Ok(())
        })();
        let (phase,detail)=match result {Ok(())=>("stopped","电脑控制已停止".into()),Err(e)=>("failed",e)};
        let mut s=self.inner.lock().unwrap();
        if s.running.as_ref().is_some_and(|r|r.session==session && r.id==id){s.running=None;s.snapshot=Snapshot{id:id.into(),active:false,phase:phase.into(),detail:detail.clone()};let _=output.try_send(state(id,phase,&detail,mode,vec![],"",0));}
    }
}
fn packets(id:&str,sequence:u32,capture:&Capture,profile:Profile)->Vec<Vec<u8>>{
    let mut result=vec![];
    for (i,part) in capture.jpeg.chunks(if profile==Profile::Hd{MAX_JPEG}else{capture.jpeg.len().max(1)}).enumerate(){
        let mut bytes=Vec::with_capacity(56+part.len());bytes.extend_from_slice(if profile==Profile::Hd{b"LRD2"}else{b"LRD1"});bytes.extend_from_slice(id.as_bytes());bytes.extend_from_slice(&sequence.to_be_bytes());bytes.extend_from_slice(&capture.view.to_be_bytes());bytes.extend_from_slice(&capture.width.to_be_bytes());bytes.extend_from_slice(&capture.height.to_be_bytes());
        if profile==Profile::Hd{bytes.extend_from_slice(&(capture.jpeg.len()as u32).to_be_bytes());bytes.extend_from_slice(&((i*MAX_JPEG)as u32).to_be_bytes());}bytes.extend_from_slice(part);result.push(bytes);
    }result
}
fn state(id:&str,phase:&str,detail:&str,mode:Mode,windows:Vec<Window>,selected:&str,view:u32)->Message {Message::Text(serde_json::json!({"v":1,"type":"desktop_state","id":id,"phase":phase,"detail":detail,"mode":mode,"windows":serde_json::to_string(&windows).unwrap(),"selected":selected,"view":view.to_string()}).to_string().into())}

#[cfg(test)]#[path="reverse_desktop_tests.rs"]mod tests;
