//! Authenticated, memory-only notifications. No UI or Android intent knowledge.
use serde::{Deserialize,Serialize};
use std::{collections::BTreeMap,path::PathBuf,sync::{Arc,Mutex},time::{Duration,Instant}};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;
#[cfg(test)]#[path="notifications_tests.rs"]mod tests;

#[derive(Clone,Debug,PartialEq,Serialize,Deserialize)]
#[serde(tag="type",deny_unknown_fields)]
pub enum Control {
    #[serde(rename="notification_mode")] Mode{v:u8,enabled:String},
    #[serde(rename="notification_clear")] Clear{v:u8},
    #[serde(rename="notification_upsert")] Upsert{v:u8,id:String,revision:String,app:String,title:String,text:String,dismiss:String,a0:String,l0:String,k0:String,a1:String,l1:String,k1:String,a2:String,l2:String,k2:String,#[serde(default,skip_serializing_if="Option::is_none",deserialize_with="call_field")]call:Option<String>},
    #[serde(rename="notification_remove")] Remove{v:u8,id:String},
    #[serde(rename="notification_action")] Action{v:u8,request:String,id:String,revision:String,action:String,text:String},
    #[serde(rename="notification_result")] Result{v:u8,request:String,status:String},
}
pub fn valid_id(s:&str)->bool{crate::transfer_protocol::valid_id(s)}
fn call_field<'de,D:serde::Deserializer<'de>>(d:D)->Result<Option<String>,D::Error>{String::deserialize(d).map(Some)}
fn text(s:&str,max:usize)->bool{s.len()<=max && !s.chars().any(|c|c.is_control() && c!='\n' && c!='\t')}
impl Control {
    pub fn parse(raw:&str)->Result<Self,String>{
        if raw.len()>4096{return Err("通知消息过大".into())}
        let c:Self=serde_json::from_str(raw).map_err(|_|"通知格式无效")?;
        let valid=match &c{
            Self::Mode{v,enabled}=>*v==1 && matches!(enabled.as_str(),"on"|"off"),
            Self::Clear{v}=>*v==1,
            Self::Remove{v,id}=>*v==1 && valid_id(id),
            Self::Result{v,request,status}=>*v==1 && valid_id(request) && ["submitted","dismissed","expired","disabled","locked","failed"].contains(&status.as_str()),
            Self::Action{v,request,id,revision,action,text:t}=>*v==1 && valid_id(request) && valid_id(id) && valid_id(revision) && (action=="dismiss" || valid_id(action)) && text(t,1024),
            Self::Upsert{v,id,revision,app,title,text:t,dismiss,a0,l0,k0,a1,l1,k1,a2,l2,k2,call}=>{
                let mut ids=std::collections::BTreeSet::new();
                *v==1 && valid_id(id) && valid_id(revision) && !app.trim().is_empty() && text(app,128) && text(title,256) && text(t,1024) && ["yes","no"].contains(&dismiss.as_str()) && call.as_ref().is_none_or(|v|["ringing","ongoing","unknown"].contains(&v.as_str())) &&
                [(a0,l0,k0),(a1,l1,k1),(a2,l2,k2)].into_iter().all(|(a,l,k)|if a.is_empty(){l.is_empty() && k.is_empty()}else{valid_id(a) && ids.insert(a) && !l.trim().is_empty() && text(l,80) && ["button","reply"].contains(&k.as_str())})
            }
        };if !valid{return Err("通知字段无效".into())}Ok(c)
    }
    fn message(&self)->Result<Message,String>{let raw=serde_json::to_string(self).map_err(|_|"通知编码失败")?;Self::parse(&raw)?;Ok(Message::Text(raw.into()))}
}
pub fn handles(raw:&str)->bool{serde_json::from_str::<serde_json::Value>(raw).ok().and_then(|v|v["type"].as_str().map(|t|t.starts_with("notification_"))).unwrap_or(false)}
#[derive(Clone,Serialize)] pub struct Action {pub id:String,pub label:String,pub kind:String}
#[derive(Clone,Serialize)] pub struct Item {pub id:String,pub revision:String,pub app:String,pub title:String,pub text:String,pub dismiss:bool,pub actions:Vec<Action>,pub used:bool,pub result:String,pub call:Option<String>,#[serde(skip)] at:Instant}
impl Item {fn fresh(&self)->bool{self.at.elapsed()<Duration::from_secs(if matches!(self.call.as_deref(),Some("ongoing"|"unknown")){86400}else{600})}}
struct Peer {device:String,output:mpsc::Sender<Message>,enabled:bool,calls:bool,items:BTreeMap<String,Item>,rate:usize,at:Instant}
struct Pending {session:String,id:String,revision:String,at:Instant}
struct State {device:Option<String>,automatic:bool,peers:BTreeMap<String,Peer>,pending:BTreeMap<String,Pending>,detail:String}
// A timed-out request may already have reached the phone. Never make it resendable.
fn expire_pending(s:&mut State){
    let expired:Vec<_>=s.pending.iter().filter(|(_,p)|p.at.elapsed()>=Duration::from_secs(10)).map(|(id,_)|id.clone()).collect();
    for request in expired {
        let Some(pending)=s.pending.remove(&request) else {continue};
        if let Some(item)=s.peers.get_mut(&pending.session).and_then(|p|p.items.get_mut(&pending.id)).filter(|i|i.revision==pending.revision){
            item.result="unknown".into();item.used=true;s.detail="结果未知，请在手机核对".into();
        }
    }
}
pub struct Hub {state:Mutex<State>,path:Option<PathBuf>}
#[derive(Serialize)]pub struct Snapshot {pub device:Option<String>,pub ready:bool,pub detail:String,pub items:Vec<Item>,pub pending:usize}
pub struct Guard {hub:Arc<Hub>,session:String}
impl Drop for Guard {fn drop(&mut self){if let Ok(mut s)=self.hub.state.lock(){s.peers.remove(&self.session);s.pending.retain(|_,p|p.session!=self.session);s.detail="通知连接已断开".into();}}}
fn default_automatic()->bool{true}
#[derive(Serialize,Deserialize)]#[serde(deny_unknown_fields)]struct Settings{v:u8,device:Option<String>,#[serde(default="default_automatic")]automatic:bool}
impl Hub {
    pub fn new()->Arc<Self>{Arc::new(Self{path:None,state:Mutex::new(State{device:None,automatic:false,peers:BTreeMap::new(),pending:BTreeMap::new(),detail:"通知同步已关闭".into()})})}
    pub fn open(dir:PathBuf)->Result<Arc<Self>,String>{
        let path=dir.join("notification-settings.json");crate::runtime_config::reject_links(&path)?;
        let settings=if path.exists(){let bytes=std::fs::read(&path).map_err(|_|"通知设置无法读取")?;if bytes.len()>512{return Err("通知设置无效".into())}
            let settings:Settings=serde_json::from_slice(&bytes).map_err(|_|"通知设置无效")?;
            if settings.v!=1 || settings.device.as_ref().is_some_and(|d|d.len()!=64 || !d.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b))){return Err("通知设置无效".into())}settings}else{Settings{v:1,device:None,automatic:true}};
        let mut hub=Self::new();let h=Arc::get_mut(&mut hub).unwrap();h.path=Some(path);let state=h.state.get_mut().unwrap();state.device=settings.device;state.automatic=settings.automatic;if state.automatic{state.detail="等待可信手机连接".into();}Ok(hub)
    }
    pub fn select(&self,device:Option<String>)->Result<(),String>{
        let mut s=self.state.lock().map_err(|_|"通知状态不可用")?;
        if let Some(path)=&self.path{crate::runtime_config::reject_links(path)?;crate::runtime_config::reject_links(&path.with_extension("pending"))?;crate::trust::atomic_write(path,&serde_json::to_vec(&Settings{v:1,device:device.clone(),automatic:false}).map_err(|_|"设置编码失败")?)?;}
        s.device=device;s.automatic=false;s.pending.clear();s.detail="等待手机开启通知同步".into();let selected=s.device.clone();
        for p in s.peers.values_mut(){p.items.clear();if p.enabled || selected.as_ref()==Some(&p.device){let _=p.output.try_send(Control::Mode{v:1,enabled:if selected.as_ref()==Some(&p.device){"on"}else{"off"}.into()}.message()?);}}
        Ok(())
    }
    pub fn attach(self:&Arc<Self>,session:String,device:String)->(Guard,mpsc::Receiver<Message>){
        self.attach_experience(session,device,false)
    }
    pub fn attach_experience(self:&Arc<Self>,session:String,device:String,experience:bool)->(Guard,mpsc::Receiver<Message>){
        self.attach_calls(session,device,experience,false)
    }
    pub fn attach_calls(self:&Arc<Self>,session:String,device:String,experience:bool,calls:bool)->(Guard,mpsc::Receiver<Message>){
        let (tx,rx)=mpsc::channel(32);let mut s=self.state.lock().unwrap();
        if s.automatic && experience && (s.device.is_none() || !s.peers.values().any(|p|Some(&p.device)==s.device.as_ref())) {
            s.device=Some(device.clone());s.pending.clear();s.detail="等待手机通知权限".into();
            for p in s.peers.values_mut(){p.items.clear();let _=p.output.try_send(Control::Mode{v:1,enabled:"off".into()}.message().unwrap());}
        }
        if s.device.as_ref()==Some(&device) && (!s.automatic || experience){let _=tx.try_send(Control::Mode{v:1,enabled:"on".into()}.message().unwrap());}
        s.peers.insert(session.clone(),Peer{device,output:tx,enabled:false,calls,items:BTreeMap::new(),rate:0,at:Instant::now()});
        (Guard{hub:self.clone(),session},rx)
    }
    pub fn route(&self,session:&str,raw:&str)->Result<(),String>{
        let c=Control::parse(raw)?;let mut s=self.state.lock().map_err(|_|"通知状态不可用")?;
        expire_pending(&mut s);
        if s.automatic && s.device.is_none() && matches!(&c,Control::Mode{enabled,..} if enabled=="on"){if let Some(p)=s.peers.get(session){s.device=Some(p.device.clone());}}
        let selected=s.device.clone();
        let p=s.peers.get_mut(session).ok_or("未认证的通知")?;
        if p.at.elapsed()>=Duration::from_secs(1){p.at=Instant::now();p.rate=0}p.rate+=1;if p.rate>20{return Err("通知过于频繁".into())}
        match c {
            Control::Mode{enabled,..}=>{let changed=p.enabled!=(enabled=="on");p.enabled=enabled=="on";if changed{p.items.clear();}
                if changed{p.output.try_send(Control::Mode{v:1,enabled:if selected.as_ref()==Some(&p.device){"on"}else{"off"}.into()}.message()?).map_err(|_|"通知队列已满")?;}
                if !p.enabled{s.pending.retain(|_,v|v.session!=session);}s.detail="通知设置已更新".into();},
            Control::Clear{..}=>{p.items.clear();s.pending.retain(|_,v|v.session!=session);},
            Control::Remove{id,..}=>{p.items.remove(&id);s.pending.retain(|_,v|v.session!=session || v.id!=id);},
            Control::Upsert{id,revision,app,title,text,dismiss,a0,l0,k0,a1,l1,k1,a2,l2,k2,call,..}=>{
                if selected.as_ref()!=Some(&p.device) || !p.enabled{return Err("通知同步未开启".into())}
                if call.is_some() && !p.calls{return Err("未协商电话通知".into())}
                if p.items.get(&id).is_some_and(|i|i.revision==revision){return Ok(())}
                if p.items.len()>=100 && !p.items.contains_key(&id){return Err("通知数量超限".into())}
                let actions=[(a0,l0,k0),(a1,l1,k1),(a2,l2,k2)].into_iter().filter(|(a,_,_)|!a.is_empty()).map(|(id,label,kind)|Action{id,label,kind}).collect();
                p.items.insert(id.clone(),Item{id:id.clone(),revision,app:app.clone(),title:title.clone(),text,dismiss:dismiss=="yes",actions,used:false,result:"idle".into(),call,at:Instant::now()});
                s.pending.retain(|_,pending|pending.session!=session || pending.id!=id);
            },
            Control::Result{request,status,..}=>{
                if s.pending.get(&request).is_some_and(|p|p.session==session){
                    if let Some(pending)=s.pending.remove(&request){
                        if let Some(item)=s.peers.get_mut(session).and_then(|p|p.items.get_mut(&pending.id)).filter(|i|i.revision==pending.revision){
                            item.result=status.clone();
                            if status=="locked" || status=="disabled"{item.used=false;}
                            s.detail=match status.as_str(){"submitted"=>"已提交给手机应用","dismissed"=>"已请求关闭通知","locked"=>"请先解锁手机","expired"=>"通知已更新或过期","disabled"=>"手机通知同步已关闭",_=>"手机未能执行操作"}.into();
                        }
                    }
                }
            },
            _=>return Err("通知方向无效".into()),
        }Ok(())
    }
    pub fn action(&self,device:&str,id:&str,revision:&str,action:&str,text:String)->Result<String,String>{
        self.action_inner(device,id,revision,action,text,false)
    }
    pub fn call_action(&self,device:&str,id:&str,revision:&str,action:&str)->Result<String,String>{
        self.action_inner(device,id,revision,action,String::new(),true)
    }
    fn action_inner(&self,device:&str,id:&str,revision:&str,action:&str,text:String,calls_only:bool)->Result<String,String>{
        let request=crate::session_protocol::random()?;use sha2::{Digest,Sha256};let request=Sha256::digest(request.as_bytes())[..16].iter().map(|b|format!("{b:02x}")).collect::<String>();
        let c=Control::Action{v:1,request:request.clone(),id:id.into(),revision:revision.into(),action:action.into(),text:text.clone()};let message=c.message()?;
        let mut s=self.state.lock().map_err(|_|"通知状态不可用")?;expire_pending(&mut s);if s.device.as_deref()!=Some(device){return Err("未开启此手机通知".into())}
        if s.pending.len()>=20{return Err("通知操作尚未完成".into())}
        if s.peers.values().filter(|p|p.device==device && p.enabled).count()!=1{return Err("手机会话不明确，请重新连接".into())}
        let (session,p)=s.peers.iter_mut().find(|(_,p)|p.device==device && p.enabled).ok_or("手机未连接")?;
        let item=p.items.get_mut(id).filter(|i|i.revision==revision && !i.used && i.fresh()).ok_or("通知已更新或过期")?;
        if calls_only && (!p.calls || item.call.is_none() || !item.actions.iter().any(|a|a.id==action && a.kind=="button")){return Err("电话操作不可用".into())}
        if action=="dismiss"{if !item.dismiss || !text.is_empty(){return Err("通知不可关闭".into())}}
        else{let a=item.actions.iter().find(|a|a.id==action).ok_or("操作已失效")?;if (a.kind=="reply" && text.trim().is_empty()) || (a.kind=="button" && !text.is_empty()){return Err("回复内容无效".into())}}
        p.output.try_send(message).map_err(|_|"通知队列已满")?;item.used=true;item.result="pending".into();let session=session.clone();
        s.pending.insert(request.clone(),Pending{session,id:id.into(),revision:revision.into(),at:Instant::now()});s.detail="正在等待手机确认".into();Ok(request)
    }
    pub fn snapshot(&self)->Snapshot{
        let mut s=self.state.lock().unwrap();expire_pending(&mut s);
        let ready=s.peers.values().any(|p|s.device.as_ref()==Some(&p.device) && p.enabled);
        let mut items:Vec<_>=s.peers.values().filter(|p|s.device.as_ref()==Some(&p.device) && p.enabled).flat_map(|p|p.items.values()).cloned().map(|mut i|{if !i.fresh(){i.used=true;if i.result=="idle"{i.result="expired".into();}}i}).collect();
        let priority=|i:&Item|match i.call.as_deref(){Some("ringing")=>0,Some(_)=>1,None=>2};
        items.sort_by(|a,b|priority(a).cmp(&priority(b)).then_with(||b.at.cmp(&a.at)).then_with(||a.id.cmp(&b.id)));
        Snapshot{device:s.device.clone(),ready,detail:s.detail.clone(),items,pending:s.pending.len()}
    }
    pub fn revoke(&self,device:&str)->Result<(),String>{
        {let mut s=self.state.lock().unwrap();s.peers.retain(|_,p|p.device!=device);s.pending.clear();}
        if self.snapshot().device.as_deref()==Some(device){self.select(None)?;}Ok(())
    }
    pub fn calls_snapshot(&self)->serde_json::Value{
        let mut snapshot=self.snapshot();let s=self.state.lock().unwrap();
        snapshot.ready=snapshot.ready && s.peers.values().filter(|p|s.device.as_ref()==Some(&p.device) && p.enabled).count()==1 && s.peers.values().any(|p|s.device.as_ref()==Some(&p.device) && p.enabled && p.calls);
        snapshot.items.retain(|i|i.call.is_some());
        serde_json::json!({"device":snapshot.device,"ready":snapshot.ready,"detail":if snapshot.ready{"声音由手机处理"}else{"连接手机并开启通知同步；双方需支持电话通知"},"audio":"phone","items":snapshot.items,"pending":snapshot.pending})
    }
    pub fn allows_output(&self,session:&str,message:&Message)->bool{
        let Message::Text(raw)=message else{return false};
        let Ok(Control::Action{id,revision,request,..})=Control::parse(raw) else{return true};
        let s=self.state.lock().unwrap();s.pending.get(&request).is_some_and(|p|p.session==session && p.id==id && p.revision==revision && p.at.elapsed()<Duration::from_secs(10)) && s.peers.get(session).is_some_and(|p|p.enabled && s.device.as_ref()==Some(&p.device) && p.items.get(&id).is_some_and(|i|i.revision==revision && i.fresh()))
    }
}
