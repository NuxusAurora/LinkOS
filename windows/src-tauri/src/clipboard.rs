use serde::{Deserialize,Serialize};
use std::{collections::{BTreeMap,VecDeque},path::PathBuf,sync::{Arc,Mutex},time::{Duration,Instant}};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

#[cfg(test)]
#[path="clipboard_tests.rs"]
mod tests;

#[derive(Clone,Debug,PartialEq,Deserialize,Serialize)]
#[serde(tag="type",deny_unknown_fields)]
pub enum Control {
    #[serde(rename="clipboard_mode")] Mode{v:u8,enabled:String},
    #[serde(rename="clipboard_set")] Set{v:u8,enabled:String},
    #[serde(rename="clipboard")] Text{v:u8,id:String,text:String,kind:String},
    #[serde(rename="clipboard_ack")] Ack{v:u8,id:String,status:String},
}
impl Control {
    pub fn parse(text:&str)->Result<Self,String> {
        if text.len()>4096{return Err("剪贴板消息过大".into())}
        let c:Self=serde_json::from_str(text).map_err(|_|"剪贴板消息无效")?;
        let valid=match &c {
            Self::Mode{v,enabled}|Self::Set{v,enabled}=>*v==1 && matches!(enabled.as_str(),"on"|"off"),
            Self::Text{v,id,text,kind}=>*v==1 && crate::transfer_protocol::valid_id(id) && crate::chat::valid_text(text) && matches!(kind.as_str(),"text"|"otp"),
            Self::Ack{v,id,status}=>*v==1 && crate::transfer_protocol::valid_id(id) && matches!(status.as_str(),"applied"|"disabled"|"failed"),
        };
        if !valid{return Err("剪贴板字段无效".into())}Ok(c)
    }
    fn message(&self)->Result<Message,String>{
        let json=serde_json::to_string(self).map_err(|_|"剪贴板编码失败")?;
        Self::parse(&json)?;Ok(Message::Text(json.into()))
    }
}
pub fn handles(text:&str)->bool {
    serde_json::from_str::<serde_json::Value>(text).ok().and_then(|v|v["type"].as_str().map(|t|matches!(t,"clipboard"|"clipboard_mode"|"clipboard_set"|"clipboard_ack"))).unwrap_or(false)
}
/// Native access is replaceable; the hub never imports UI or owns native windows.
pub trait Access:Send+Sync {
    fn sequence(&self)->u32;
    fn read(&self)->Result<Option<String>,String>;
    fn write(&self,text:&str,sensitive:bool)->Result<(),String>;
}
pub struct Unavailable;
impl Access for Unavailable {
    fn sequence(&self)->u32{0}
    fn read(&self)->Result<Option<String>,String>{Ok(None)}
    fn write(&self,_:&str,_:bool)->Result<(),String>{Err("剪贴板不可用".into())}
}
#[derive(Default,Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
struct Settings {v:u8,device:Option<String>}
struct Peer {
    id:String,output:mpsc::Sender<Message>,enabled:bool,
    received:VecDeque<(String,String)>,pending:BTreeMap<String,Instant>,rate_at:Instant,rate:u32,
}
struct State {device:Option<String>,peers:BTreeMap<String,Peer>,sequence:u32,detail:String,config_error:Option<String>}
pub struct Hub {state:Mutex<State>,access:Arc<dyn Access>,path:Option<PathBuf>}
#[derive(Serialize)] pub struct Snapshot {pub device:Option<String>,pub ready:bool,pub detail:String}
pub struct Guard {hub:Arc<Hub>,session:String}
impl Drop for Guard {fn drop(&mut self){if let Ok(mut s)=self.hub.state.lock(){s.peers.remove(&self.session);s.sequence=self.hub.access.sequence();s.detail="剪贴板连接已断开".into();}}}
impl Hub {
    pub fn new(access:Arc<dyn Access>)->Arc<Self>{Arc::new(Self {
        state:Mutex::new(State{device:None,peers:BTreeMap::new(),sequence:access.sequence(),detail:"共享剪贴板已关闭".into(),config_error:None}),access,path:None,
    })}
    pub fn open(dir:PathBuf,access:Arc<dyn Access>)->Result<Arc<Self>,String> {
        let path=dir.join("clipboard-settings.json");
        let loaded=Self::read_settings(&path);
        let (device,config_error)=match loaded {Ok(device)=>(device,None),Err(e)=>(None,Some(e))};
        Ok(Arc::new(Self{state:Mutex::new(State{device,config_error,peers:BTreeMap::new(),sequence:access.sequence(),detail:"连接后同步新复制的文本".into()}),access,path:Some(path)}))
    }
    fn read_settings(path:&std::path::Path)->Result<Option<String>,String>{
        if path.try_exists().map_err(|_|"剪贴板设置无法读取")? {
            if std::fs::metadata(path).map_err(|_|"剪贴板设置无法读取")?.len()>512{return Err("剪贴板设置无效；共享已关闭，请保留原件后修复设置".into())}
            let bytes=std::fs::read(&path).map_err(|_|"剪贴板设置无法读取")?;
            if bytes.len()>512{return Err("剪贴板设置无效".into())}
            let s:Settings=serde_json::from_slice(&bytes).map_err(|_|"剪贴板设置无效")?;
            if s.v!=1 || s.device.as_ref().is_some_and(|d|d.len()!=64 || !d.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b))){return Err("剪贴板设置无效".into())}
            Ok(s.device)
        }else{Ok(None)}
    }
    fn save(&self,device:&Option<String>)->Result<(),String>{
        let Some(path)=&self.path else{return Ok(())};
        std::fs::create_dir_all(path.parent().ok_or("设置目录无效")?).map_err(|_|"剪贴板设置无法保存")?;
        let pending=path.with_extension("pending");
        let bytes=serde_json::to_vec(&Settings{v:1,device:device.clone()}).map_err(|_|"剪贴板设置编码失败")?;
        use std::io::Write;
        let mut file=std::fs::File::create(&pending).map_err(|_|"剪贴板设置无法保存")?;
        file.write_all(&bytes).and_then(|_|file.sync_all()).map_err(|_|"剪贴板设置无法保存")?;drop(file);
        use windows::{core::PCWSTR,Win32::Storage::FileSystem::{MoveFileExW,MOVEFILE_REPLACE_EXISTING,MOVEFILE_WRITE_THROUGH}};
        use std::os::windows::ffi::OsStrExt;
        let a=pending.as_os_str().encode_wide().chain(Some(0)).collect::<Vec<_>>();
        let b=path.as_os_str().encode_wide().chain(Some(0)).collect::<Vec<_>>();
        unsafe{MoveFileExW(PCWSTR(a.as_ptr()),PCWSTR(b.as_ptr()),MOVEFILE_REPLACE_EXISTING|MOVEFILE_WRITE_THROUGH)}.map_err(|_|"剪贴板设置无法保存".into())
    }
    pub fn select(&self,device:Option<String>)->Result<(),String>{
        let mut s=self.state.lock().map_err(|_|"剪贴板状态不可用")?;
        let previous=s.device.clone();
        if s.config_error.is_some(){if let Some(path)=&self.path {Self::read_settings(path)?;}}
        let saved=self.save(&device);
        if device.is_some(){saved.as_ref().map_err(|e|e.clone())?;}
        s.config_error=saved.as_ref().err().cloned();
        s.device=device;s.sequence=self.access.sequence();s.detail="连接后同步新复制的文本".into();
        let selected=s.device.clone();
        for p in s.peers.values_mut(){
            p.pending.clear();p.received.clear();
            // Only negotiate when enabling, or after this peer has advertised support.
            if selected.as_ref()==Some(&p.id) || previous.as_ref()==Some(&p.id) || p.enabled {
                let _=p.output.try_send(Control::Set{v:1,enabled:if selected.as_ref()==Some(&p.id){"on"}else{"off"}.into()}.message()?);
            }
            p.enabled=false;
        }saved
    }
    pub fn snapshot(&self)->Snapshot{
        let s=self.state.lock().unwrap();
        Snapshot{device:s.device.clone(),ready:s.config_error.is_none() && s.peers.values().any(|p|s.device.as_ref()==Some(&p.id) && p.enabled),detail:s.config_error.as_ref().map(|e|format!("共享剪贴板已关闭：{e}")).unwrap_or_else(||s.detail.clone())}
    }
    pub fn attach(self:&Arc<Self>,session:String,id:String)->(Guard,mpsc::Receiver<Message>){
        let (tx,rx)=mpsc::channel(32);let mut s=self.state.lock().unwrap();
        if s.device.as_ref()==Some(&id){let _=tx.try_send(Control::Mode{v:1,enabled:"on".into()}.message().unwrap());}
        s.sequence=self.access.sequence();
        s.peers.insert(session.clone(),Peer{id,output:tx,enabled:false,received:VecDeque::new(),pending:BTreeMap::new(),rate_at:Instant::now(),rate:0});
        (Guard{hub:self.clone(),session},rx)
    }
    pub fn route(&self,session:&str,text:&str)->Result<(),String>{
        let control=Control::parse(text)?;let mut s=self.state.lock().map_err(|_|"剪贴板状态不可用")?;
        let selected=s.device.clone();let p=s.peers.get_mut(session).ok_or("未认证的剪贴板消息")?;
        if p.rate_at.elapsed()>=Duration::from_secs(1){p.rate_at=Instant::now();p.rate=0}p.rate+=1;
        if p.rate>20{return Err("剪贴板消息过于频繁".into())}
        match &control {
            Control::Set{enabled,..}=>{
                let id=p.id.clone();let output=p.output.clone();
                let requested=if enabled=="on"{Some(id.clone())}else if selected.as_ref()==Some(&id){None}else{selected.clone()};
                // A phone cannot silently replace another selected trusted phone.
                let allowed=enabled!="on" || selected.as_ref().is_none_or(|d|d==&id);
                let saved=if !allowed {Err("另一台手机正在共享剪贴板".into())} else if s.config_error.is_some(){Err("剪贴板设置需要修复".into())}else{self.save(&requested)};
                if saved.is_ok(){s.device=requested;}
                else if enabled=="off" && selected.as_ref()==Some(&id){s.device=None;s.config_error=saved.as_ref().err().cloned();}
                let actual=s.device.as_ref()==Some(&id);
                s.sequence=self.access.sequence();
                let peer=s.peers.get_mut(session).unwrap();peer.received.clear();peer.pending.clear();peer.enabled=false;
                // All desktop-originated Set results share this serialized output order.
                // The phone replies with Mode, so commands cannot echo indefinitely.
                output.try_send(Control::Set{v:1,enabled:if actual{"on"}else{"off"}.into()}.message()?).map_err(|_|"剪贴板队列已满")?;
                s.detail=saved.err().unwrap_or_else(||if actual{"正在同步剪贴板开关"}else{"共享剪贴板已关闭"}.into());
            }
            Control::Mode{enabled,..}=>{
                let changed=p.enabled!=(enabled=="on");p.enabled=enabled=="on";
                if changed {p.received.clear();p.pending.clear();}
                if changed && p.enabled {p.output.try_send(Control::Mode{v:1,enabled:if selected.as_ref()==Some(&p.id){"on"}else{"off"}.into()}.message()?).map_err(|_|"剪贴板队列已满")?;}
                let ready=selected.as_ref()==Some(&p.id) && p.enabled;
                s.sequence=self.access.sequence();
                s.detail=if ready {"共享剪贴板已就绪"}else if selected.is_none(){"共享剪贴板已关闭"}else{"正在同步剪贴板开关"}.into();
            }
            Control::Text{id,text,kind,..}=>{
                let digest={use sha2::{Digest,Sha256};format!("{:x}",Sha256::digest(serde_json::to_vec(&control).map_err(|_|"剪贴板编码失败")?))};
                let previous=p.received.iter().find(|(key,_)|key==id);
                if previous.is_some_and(|(_,hash)|hash!=&digest){return Err("剪贴板标识冲突".into())}
                let enabled=selected.as_ref()==Some(&p.id) && p.enabled;
                let status=if !enabled{"disabled"}else if previous.is_some() || self.access.write(text,kind=="otp").is_ok(){"applied"}else{"failed"};
                if status=="applied" && previous.is_none(){p.received.push_back((id.clone(),digest));while p.received.len()>64{p.received.pop_front();}}
                p.output.try_send(Control::Ack{v:1,id:id.clone(),status:status.into()}.message()?).map_err(|_|"剪贴板队列已满")?;
                // Suppress this native write for every peer, including other phones.
                s.sequence=self.access.sequence();
                s.detail=match status{"applied"=>"已收到手机剪贴板","disabled"=>"共享剪贴板未开启",_=>"系统剪贴板正忙，请重新复制"}.into();
            }
            Control::Ack{id,status,..}=>{
                if p.pending.remove(id).is_some(){s.detail=match status.as_str(){"applied"=>"已同步到手机","disabled"=>"手机共享剪贴板未开启",_=>"手机未能写入剪贴板，请重新复制"}.into();}
            }
        }Ok(())
    }
    pub fn tick(&self){
        let Ok(mut s)=self.state.lock() else{return};
        let selected=s.device.clone();
        let mut expired=false;
        for p in s.peers.values_mut(){
            let before=p.pending.len();p.pending.retain(|_,at|at.elapsed()<Duration::from_secs(10));
            expired|=p.pending.len()!=before;
        }
        if expired{s.detail="剪贴板同步未确认，请重新复制".into();}
        let sequence=self.access.sequence();
        if sequence==s.sequence{return}
        if !s.peers.values().any(|p|selected.as_ref()==Some(&p.id) && p.enabled){s.sequence=sequence;return}
        let text=match self.access.read(){Ok(v)=>v,Err(_)=>{s.detail="系统剪贴板正忙，正在重试".into();return}};
        s.sequence=sequence;
        let Some(text)=text.filter(|t|crate::chat::valid_text(t)) else{return};
        let Ok(id)=crate::session_protocol::random() else{return};
        // Pairing random is 32 bytes; clipboard event IDs are 16 bytes of lowercase hex.
        let id=sha2_id(&id);
        let Ok(message)=Control::Text{v:1,id:id.clone(),text,kind:"text".into()}.message() else{return};
        for p in s.peers.values_mut().filter(|p|selected.as_ref()==Some(&p.id) && p.enabled){
            if p.pending.len()<20 && p.output.try_send(message.clone()).is_ok(){p.pending.insert(id.clone(),Instant::now());}
        }
        s.detail="剪贴板同步中".into();
    }
    pub fn allows_output(&self,session:&str,message:&Message)->bool{
        let Message::Text(text)=message else{return false};
        if !matches!(Control::parse(text),Ok(Control::Text{..})){return true}
        let s=self.state.lock().unwrap();
        s.peers.get(session).is_some_and(|p|s.device.as_ref()==Some(&p.id) && p.enabled)
    }
    pub fn revoke(&self,id:&str)->Result<(),String>{
        let mut s=self.state.lock().unwrap();s.peers.retain(|_,p|p.id!=id);
        let mut result=Ok(());
        if s.device.as_deref()==Some(id){
            s.device=None;result=self.save(&None);
        }
        s.sequence=self.access.sequence();s.detail="共享剪贴板已关闭".into();
        if let Err(error)=&result {s.config_error=Some(error.clone());}
        result
    }
}
fn sha2_id(random:&str)->String{use sha2::{Digest,Sha256};Sha256::digest(random.as_bytes())[..16].iter().map(|b|format!("{b:02x}")).collect()}
