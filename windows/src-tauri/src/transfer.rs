use crate::transfer_protocol::{self as protocol, Control, CHUNK, MAX_FILE};
use serde::{Serialize,Deserialize};
use sha2::{Digest,Sha256};
use std::{collections::BTreeMap, path::{Path,PathBuf}, sync::{Arc,Mutex,atomic::{AtomicBool,Ordering}}, time::{Duration,Instant}};
use tokio::{fs::File,io::{AsyncReadExt,AsyncSeekExt},sync::{mpsc,Semaphore,OwnedSemaphorePermit},task::JoinHandle};
use std::io::Write;
use tokio_tungstenite::tungstenite::Message;

#[derive(Clone,Serialize,Default)]
pub struct Progress {
    pub group:bool,
    pub id:String, pub device_id:String, pub device_name:String, pub name:String, pub direction:String,
    pub phase:String, pub size:u64, pub bytes:u64, pub elapsed_ms:u64, pub updated_at:u64, pub detail:String,
    pub location:String,
    #[serde(default)] pub retryable:bool,
    pub history:bool,
    pub purpose:String,
    #[serde(skip_serializing)] pub source_tag:Option<(u64,u32)>,
}
#[derive(Serialize)] pub struct Snapshot { pub resume_enabled:bool,pub received_dir:String,pub tasks:Vec<Progress>,pub detail:Option<String> }
#[derive(Serialize,Deserialize)] #[serde(deny_unknown_fields)] struct Settings { version:u8,received_dir:PathBuf }
pub type SourceValid=Arc<dyn Fn()->bool+Send+Sync>;
pub trait ContentLease:Send+Sync {fn directory(&self)->PathBuf;fn file_name(&self,original:&str,_id:&str)->Result<String,String>{Ok(original.into())}fn apply(&self,path:&Path)->Result<(),String>;}
pub trait ContentAccess:Send+Sync {fn reserve(self:Arc<Self>,session:&str,content:&protocol::Content)->Result<Arc<dyn ContentLease>,String>;}
pub type TrackedProgress=Arc<Mutex<Option<Progress>>>;
const PEER_BUSY:&str="该设备正在传输，请完成后再发送";
pub enum Input { Wire(Message), Send(PathBuf), TrackedSend(PathBuf,String,Arc<AtomicBool>,TrackedProgress,Option<OwnedSemaphorePermit>), Content(PathBuf,protocol::Content,SourceValid,Option<(u64,u32)>), ReservedContent(PathBuf,protocol::Content,SourceValid,(u64,u32),OwnedSemaphorePermit), Accept(String), Reject(String), Cancel(String), Pump }
struct BenchmarkReturn {
    name:String, folder:std::sync::Weak<tempfile::TempDir>, done:Option<tokio::sync::oneshot::Sender<()>>,
}
struct Peer { benchmark:Option<BenchmarkReturn>, group:bool, device:String, input:mpsc::Sender<Input>, cancel:Arc<AtomicBool>,auto_receive:Arc<AtomicBool>,live:Arc<Mutex<bool>>,send_pending:Arc<AtomicBool>,content_v1:bool,stream_v1:bool }
pub struct SendHandle {pub id:String,cancel:Arc<AtomicBool>,connection:Arc<Mutex<bool>>,progress:TrackedProgress}
impl SendHandle {pub fn connected(&self)->bool{self.connection.lock().is_ok_and(|live|*live)}pub fn snapshot(&self)->Option<Progress>{self.progress.lock().ok().and_then(|p|p.clone())}}
impl Drop for SendHandle {fn drop(&mut self){self.cancel.store(true,Ordering::Release);}}
struct State { peers:BTreeMap<String,Peer>,tasks:BTreeMap<String,Progress>,received_dir:PathBuf,sequence:u64,config_error:Option<String> }
pub struct Hub { resume_enabled:AtomicBool,resume_write:Mutex<()>,resume:Mutex<BTreeMap<String,ResumeSlot>>, recent:Mutex<std::collections::VecDeque<(Progress,PathBuf)>>, state:Mutex<State>,history:Mutex<crate::received_history::Store>,history_error:Mutex<Option<String>>, slots:Arc<Semaphore>,settings:PathBuf, confined:Option<PathBuf>, progress_tx:tokio::sync::broadcast::Sender<Progress>,content_access:Mutex<Option<Arc<dyn ContentAccess>>> }
impl Hub {
    pub fn new(dir:PathBuf,received_dir:PathBuf)->Arc<Self> {Self::create(dir,received_dir,None)}
    pub fn confined(dir:PathBuf,received_dir:PathBuf)->Arc<Self> {Self::create(dir,received_dir.clone(),Some(received_dir))}
    fn create(dir:PathBuf,received_dir:PathBuf,confined:Option<PathBuf>)->Arc<Self> { Arc::new(Self { resume_enabled:AtomicBool::new(std::fs::read(dir.join("file-resume.setting")).is_ok_and(|v|v==b"1")),resume_write:Mutex::new(()),resume:Mutex::new(BTreeMap::new()),recent:Mutex::default(),history:Mutex::new(crate::received_history::Store::new(dir.join("received-history.json"))),history_error:Mutex::new(None),state:Mutex::new(State {peers:BTreeMap::new(),tasks:BTreeMap::new(),received_dir,sequence:0,config_error:None}),slots:Arc::new(Semaphore::new(2)),settings:dir.join("transfer-settings.json"),confined,progress_tx:tokio::sync::broadcast::channel(64).0,content_access:Mutex::new(None) }) }
    pub fn content_access(&self,access:Arc<dyn ContentAccess>){*self.content_access.lock().unwrap()=Some(access);}
    pub fn save_to_phone(&self,device:&str,path:PathBuf)->Result<(),String>{
        self.validate_send_path(&path)?;
        let content=protocol::Content::for_name(path.file_name().and_then(|n|n.to_str()).ok_or("文件名称无效")?,"save");
        self.request(device,Input::Content(path,content,Arc::new(||true),None))
    }
    pub fn resume_enabled(&self)->bool{self.resume_enabled.load(Ordering::Acquire)}
    pub fn set_resume(&self,enabled:bool)->Result<(),String>{
        let _guard=self.resume_write.lock().map_err(|_|"续传设置不可用")?;
        let parent=self.settings.parent().ok_or("设置目录不可用")?;
        std::fs::create_dir_all(parent).map_err(|_|"不能创建设置目录")?;
        crate::trust::atomic_write(&parent.join("file-resume.setting"),if enabled{b"1"}else{b"0"})?;
        self.resume_enabled.store(enabled,Ordering::Release);
        Ok(())
    }
    pub fn expect_benchmark(&self,session:&str,name:&str,folder:&Arc<tempfile::TempDir>)->std::io::Result<tokio::sync::oneshot::Receiver<()>> {
        let mut state=self.state.lock().unwrap();
        let peer=state.peers.get_mut(session).ok_or_else(||std::io::Error::other("测速会话已结束"))?;
        let (tx,rx)=tokio::sync::oneshot::channel();
        peer.benchmark=Some(BenchmarkReturn{name:name.to_owned(),folder:Arc::downgrade(folder),done:Some(tx)});
        Ok(rx)
    }
    pub fn benchmark_directory(&self)->std::io::Result<tempfile::TempDir> {
        if let Some(root)=&self.confined {
            let fixtures=root.parent().ok_or_else(||std::io::Error::other("实例目录无效"))?.join("fixtures");
            std::fs::create_dir_all(&fixtures)?;
            return tempfile::tempdir_in(fixtures)
        }
        tempfile::tempdir()
    }
    pub fn retry(&self,device:&str,id:&str)->Result<(),String>{
        let mut recent=self.recent.lock().map_err(|_|"重传记录不可用")?;
        let pos=recent.iter().position(|(r,_)|r.device_id==device && r.id==id).ok_or("找不到可重传的文件")?;
        let (row,path)=&recent[pos];
        if row.group { self.validate_send_path(path)?;self.group_request(device,Input::Send(path.clone()))? } else if row.purpose=="save"{self.save_to_phone(device,path.clone())?}else{self.send_path(device,path.clone())?}
        recent.remove(pos);
        Ok(())
    }
    pub fn subscribe(&self)->tokio::sync::broadcast::Receiver<Progress>{self.progress_tx.subscribe()}
    fn validate_directory(&self,path:&Path)->Result<(),String> {
        if let Some(root)=&self.confined {
            crate::runtime_config::reject_links(path)?;
            let resolved=path.canonicalize().map_err(|_|"测试收件目录不存在")?;
            if !resolved.starts_with(root.canonicalize().map_err(|_|"测试收件根不存在")?) {return Err("测试收件只能使用当前实例 received 目录".into());}
        } Ok(())
    }
    pub fn load(&self)->Result<(),String> {
        let result=self.read_settings();
        let mut s=self.state.lock().map_err(|_|"传输状态不可用")?;
        match &result {Ok(Some(path))=>s.received_dir=path.clone(),_=>{}}
        s.config_error=result.as_ref().err().cloned();
        let folder=s.received_dir.clone();drop(s);
        let (last,error)={let mut history=self.history.lock().unwrap();history.load(&folder);(history.entries().iter().map(|e|e.received_at).max().unwrap_or(0),history.error())};
        self.state.lock().unwrap().sequence=last;
        *self.history_error.lock().unwrap()=error;
        result.map(|_|())
    }
    fn read_settings(&self)->Result<Option<PathBuf>,String>{
        if self.settings.try_exists().map_err(|_|"收件设置无法读取")? {
            if std::fs::metadata(&self.settings).map_err(|_|"收件设置无法读取")?.len()>4096 { return Err("收件设置过大".into()); }
            let cfg:Settings=serde_json::from_slice(&std::fs::read(&self.settings).map_err(|_|"收件设置无法读取")?).map_err(|_|"收件设置损坏，请保留数据后处理")?;
            if cfg.version!=1 || !cfg.received_dir.is_absolute() {return Err("收件目录设置无效".into());}
            self.validate_directory(&cfg.received_dir)?;
            return Ok(Some(cfg.received_dir));
        } Ok(None)
    }
    pub fn configuration_error(&self)->Option<String>{self.state.lock().unwrap().config_error.clone()}
    pub fn snapshot(&self)->Snapshot {
        let (received_dir,mut tasks,config_error)={let s=self.state.lock().unwrap();(if s.config_error.is_some(){String::new()}else{s.received_dir.to_string_lossy().into()},s.tasks.values().cloned().collect::<Vec<_>>(),s.config_error.clone())};
        for (row,_) in self.recent.lock().unwrap().iter(){
            if let Some(task)=tasks.iter_mut().find(|t|t.id==row.id && t.device_id==row.device_id){task.retryable=true}
            else {tasks.push(row.clone())}
        }
        for e in self.history.lock().unwrap().entries(){if !tasks.iter().any(|t|t.device_id==e.device_id&&t.id==e.id){tasks.push(Self::historical(e));}}
        Snapshot{resume_enabled:self.resume_enabled(),received_dir,tasks,detail:config_error.or_else(||self.history_error.lock().unwrap().clone())}
    }
    fn historical(e:&crate::received_history::Entry)->Progress {
        Progress{id:e.id.clone(),device_id:e.device_id.clone(),device_name:e.device_name.clone(),name:e.name.clone(),direction:"receive".into(),phase:"completed".into(),size:e.size,bytes:e.size,updated_at:e.received_at,location:e.location.to_string_lossy().into(),detail:if e.device_id.is_empty(){"已有收件"}else{"已接收"}.into(),history:true,..Default::default()}
    }
    fn remember_saved(&self,session:&str){
        let row=self.state.lock().unwrap().tasks.get(session).cloned();
        let Some(row)=row.filter(|r|r.direction=="receive"&&r.purpose!="clipboard"&&!r.location.is_empty())else{return};
        let entry=crate::received_history::Entry{id:row.id,device_id:row.device_id,device_name:row.device_name,name:Path::new(&row.location).file_name().unwrap_or_default().to_string_lossy().into(),size:row.size,location:row.location.into(),received_at:std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap_or_default().as_millis() as u64};
        if let Err(e)=self.history.lock().unwrap().remember(entry){*self.history_error.lock().unwrap()=Some(e)}
    }
    pub fn send_path(&self,device:&str,path:PathBuf)->Result<(),String> {
        self.validate_send_path(&path)?;
        self.request(device,Input::Send(path))
    }
    pub fn send_selected_path(&self,device:&str,path:PathBuf,media:bool)->Result<(),String> {
        if media {
            let name=path.file_name().and_then(|n|n.to_str()).ok_or("文件名称无效")?;
            if protocol::Content::for_name(name,"save").mime=="application/octet-stream" {
                return Err("此格式暂不支持保存到相册，请使用发文件".into());
            }
            self.save_to_phone(device,path)
        } else { self.send_path(device,path) }
    }
    pub(crate) fn validate_send_path(&self,path:&Path)->Result<(),String>{
        if !path.is_absolute() || !path.is_file(){return Err("请选择有效文件".into())}
        if let Some(root)=&self.confined {
            crate::runtime_config::reject_links(&path)?;
            let fixtures=root.parent().ok_or("测试实例目录无效")?.join("fixtures").canonicalize().map_err(|_|"测试文件目录不存在")?;
            if !path.canonicalize().map_err(|_|"测试文件不存在")?.starts_with(fixtures){return Err("测试发送只能使用当前实例fixtures目录".into())}
        }
        Ok(())
    }
    /// A unique cancel token also covers the interval before the worker publishes its ID.
    pub fn send_tracked(&self,device:&str,path:PathBuf)->Result<SendHandle,String>{
        self.tracked_on(device,path,None,None)
    }
    pub(crate) async fn tracked_group(&self,device:&str,path:PathBuf,session:&str)->Result<SendHandle,String>{
        let slot=self.slots.clone().acquire_owned().await.map_err(|_|"传输已关闭")?;
        self.tracked_on(device,path,Some(session),Some(slot))
    }
    fn tracked_on(&self,device:&str,path:PathBuf,group_session:Option<&str>,slot:Option<OwnedSemaphorePermit>)->Result<SendHandle,String>{
        self.validate_send_path(&path)?;let mut bytes=[0u8;16];getrandom::fill(&mut bytes).map_err(|_|"文件随机数不可用")?;
        let id:String=bytes.iter().map(|b|format!("{b:02x}")).collect();let cancel=Arc::new(AtomicBool::new(false));
        let progress=Arc::new(Mutex::new(Some(Progress{id:id.clone(),device_id:device.into(),name:path.file_name().unwrap_or_default().to_string_lossy().into(),direction:"send".into(),phase:"preparing".into(),..Default::default()})));
        let connection=self.enqueue_route(device,Input::TrackedSend(path,id.clone(),cancel.clone(),progress.clone(),slot),group_session.is_some(),group_session)?;Ok(SendHandle{id,cancel,connection,progress})
    }
    pub fn received_location(&self,device:&str,id:&str)->Result<PathBuf,String> {
        let live={let s=self.state.lock().map_err(|_|"传输状态不可用")?;s.tasks.values().find(|t|t.device_id==device&&t.id==id&&t.direction=="receive"&&t.phase=="completed"&&!t.location.is_empty()).map(|t|PathBuf::from(&t.location))};
        let path=if let Some(path)=live{path}else{self.history.lock().map_err(|_|"收件历史不可用")?.entries().iter().find(|e|e.device_id==device&&e.id==id).map(|e|e.location.clone()).ok_or("该文件尚未接收完成或记录已失效")?};
        if let Some(parent)=path.parent(){self.validate_directory(parent)?;}
        crate::runtime_config::reject_links(&path).map_err(|_|"收件文件位置已变更")?;Ok(path)
    }
    pub fn thumbnail(&self,device:&str,id:&str)->Result<crate::photo_preview::Preview,String> {
        let path=self.received_location(device,id)?;
        if !path.is_absolute(){return Err("收件路径无效".into())}
        crate::runtime_config::reject_links(&path).map_err(|_|"收件文件已变更，无法预览")?;
        crate::content_thumbnail::read(&path)
    }
    pub fn directory(&self,path:PathBuf)->Result<(),String> {
        if self.configuration_error().is_some(){self.read_settings()?;}
        self.validate_directory(&path)?;
        if !path.is_absolute() || !path.is_dir() {return Err("请选择有效收件文件夹".into());}
        if let Some(parent)=self.settings.parent() {std::fs::create_dir_all(parent).map_err(|_|"无法创建收件设置目录")?;}
        let cfg=Settings {version:1,received_dir:path.clone()};crate::trust::atomic_write(&self.settings,&serde_json::to_vec(&cfg).map_err(|_|"设置编码失败")?)?;
        let mut s=self.state.lock().map_err(|_|"传输状态不可用")?;s.received_dir=path;s.config_error=None;Ok(())
    }
    pub fn request(&self,device:&str,input:Input)->Result<(),String> {
        self.enqueue(device,input).map(|_|())
    }
    fn enqueue(&self,device:&str,input:Input)->Result<Arc<Mutex<bool>>,String> {
        self.enqueue_route(device,input,false,None)
    }
    pub(crate) fn group_request(&self,device:&str,input:Input)->Result<(),String> {
        self.enqueue_route(device,input,true,None).map(|_|())
    }
    /// Each endpoint receives the same snapshot, waiting for a global slot while its copy is still current.
    pub async fn request_clipboard(&self,device:&str,group:bool,input:Input)->Result<(),String>{
        let Input::Content(path,content,valid,Some(tag))=input else{return Err("媒体剪贴板请求无效".into())};
        loop {
            if !valid(){return Err("复制内容已变化或共享已关闭".into())}
            let slot=match tokio::time::timeout(Duration::from_millis(500),self.slots.clone().acquire_owned()).await {
                Ok(result)=>result.map_err(|_|"传输已关闭")?,
                Err(_)=>continue,
            };
            let queued=Input::ReservedContent(path.clone(),content.clone(),valid.clone(),tag,slot);
            match self.enqueue_route(device,queued,group,None) {
                Ok(_)=>return Ok(()),
                Err(reason) if reason==PEER_BUSY=>tokio::time::sleep(Duration::from_millis(100)).await,
                Err(reason)=>return Err(reason),
            }
        }
    }
    fn enqueue_route(&self,device:&str,input:Input,group:bool,session:Option<&str>)->Result<Arc<Mutex<bool>>,String> {
        let s=self.state.lock().map_err(|_|"传输状态不可用")?;
        if matches!(&input,Input::Send(_) | Input::TrackedSend(..) | Input::Content(..) | Input::ReservedContent(..) | Input::Accept(_)){if let Some(e)=&s.config_error{return Err(e.clone())}}
        let task_id=match &input { Input::Accept(id)|Input::Reject(id)|Input::Cancel(id)=>Some(id), _=>None };
        let peers:Vec<_>=s.peers.iter().filter(|(key,peer)|{
            peer.device==device && session.is_none_or(|wanted|wanted==key.as_str()) &&
            match task_id {
                Some(id)=>s.tasks.get(*key).is_some_and(|row| &row.id==id),
                None=>peer.group==group,
            }
        }).collect();
        if peers.len()!=1 {return Err("请保持该设备的唯一安全连接，再传输文件".into());}
        let (session_key,peer)=peers[0];
        if matches!(&input,Input::Content(..)|Input::ReservedContent(..)) && !peer.content_v1{return Err("双方更新后才能保存媒体或同步媒体剪贴板".into())}
        let sending=matches!(&input,Input::Send(_) | Input::TrackedSend(..) | Input::Content(..) | Input::ReservedContent(..));
        if sending {
            if s.tasks.get(session_key).is_some_and(|p|["preparing","waiting","offered","transferring","verifying"].contains(&p.phase.as_str())) || peer.send_pending.compare_exchange(false,true,Ordering::SeqCst,Ordering::SeqCst).is_err() {return Err(PEER_BUSY.into());}
        }
        if let Input::Cancel(id)=&input {if s.tasks.get(session_key).is_some_and(|p|p.id==*id) {peer.cancel.store(true,Ordering::Relaxed);}}
        peer.input.try_send(input).map_err(|_|{if sending {peer.send_pending.store(false,Ordering::SeqCst)};"文件任务繁忙，请稍后重试".to_string()})?;
        Ok(peer.live.clone())
    }
    pub fn route(&self,session:&str,message:Message)->Result<(),String> {
        let s=self.state.lock().map_err(|_|"传输状态不可用")?;let peer=s.peers.get(session).ok_or("连接已关闭")?;
        if let Message::Text(t)=&message {if let Ok(Control::Cancel{id,..})=Control::parse(t) {if s.tasks.get(session).is_some_and(|p|p.id==id) {peer.cancel.store(true,Ordering::Relaxed);}}}
        peer.input.try_send(Input::Wire(message)).map_err(|_|"传输消息超过限制".into())
    }
    pub async fn route_wait(&self,session:&str,message:Message)->Result<(),String> {
        let sender={
            let s=self.state.lock().map_err(|_|"传输状态不可用")?;let peer=s.peers.get(session).ok_or("连接已关闭")?;
            if !peer.stream_v1 {drop(s);return self.route(session,message)}
            if let Message::Text(t)=&message {if let Ok(Control::Cancel{id,..})=Control::parse(t){if s.tasks.get(session).is_some_and(|p|p.id==id){peer.cancel.store(true,Ordering::Relaxed);}}}
            peer.input.clone()
        };
        sender.send(Input::Wire(message)).await.map_err(|_|"文件连接已关闭".into())
    }
    pub fn close_device(&self,id:&str) {
        self.recent.lock().unwrap().retain(|(r,_)|r.device_id!=id);
        self.resume.lock().unwrap().remove(id);
        let peers:Vec<_>={let s=self.state.lock().unwrap();s.peers.values().filter(|p|p.device==id).map(|p|(p.cancel.clone(),p.live.clone())).collect()};
        for(cancel,live) in peers {cancel.store(true,Ordering::Relaxed);*live.lock().unwrap()=false;}
    }
    pub fn auto_receive(&self,id:&str,enabled:bool) {let s=self.state.lock().unwrap();for p in s.peers.values().filter(|p|p.device==id) {p.auto_receive.store(enabled,Ordering::Relaxed);}}
    pub fn attach(self:&Arc<Self>,session:String,device:String,name:String,auto_receive:bool)->(Guard,mpsc::Receiver<Message>) {
        self.attach_content(session,device,name,auto_receive,false)
    }
    pub fn attach_content(self:&Arc<Self>,session:String,device:String,name:String,auto_receive:bool,content_v1:bool)->(Guard,mpsc::Receiver<Message>) {
        self.attach_window(session,device,name,auto_receive,content_v1,false)
    }
    pub fn attach_window(self:&Arc<Self>,session:String,device:String,name:String,auto_receive:bool,content_v1:bool,window_v1:bool)->(Guard,mpsc::Receiver<Message>) {
        self.attach_stream(session,device,name,auto_receive,content_v1,window_v1,false)
    }
    pub fn attach_stream(self:&Arc<Self>,session:String,device:String,name:String,auto_receive:bool,content_v1:bool,window_v1:bool,stream_v1:bool)->(Guard,mpsc::Receiver<Message>) {
        self.attach_resume(session,device,name,auto_receive,content_v1,window_v1,stream_v1,protocol::ResumeCapability::None)
    }
    pub fn attach_resume(self:&Arc<Self>,session:String,device:String,name:String,auto_receive:bool,content_v1:bool,window_v1:bool,stream_v1:bool,resume_capability:protocol::ResumeCapability)->(Guard,mpsc::Receiver<Message>) {
        self.attach_route(session,device,name,auto_receive,content_v1,window_v1,stream_v1,resume_capability,false)
    }
    pub(crate) fn attach_group(self:&Arc<Self>,session:String,device:String,name:String,auto_receive:bool)->(Guard,mpsc::Receiver<Message>) {
        self.attach_route(session,device,name,auto_receive,true,false,false,protocol::ResumeCapability::None,true)
    }
    #[allow(clippy::too_many_arguments)]
    fn attach_route(self:&Arc<Self>,session:String,device:String,name:String,auto_receive:bool,content_v1:bool,window_v1:bool,stream_v1:bool,resume_capability:protocol::ResumeCapability,group:bool)->(Guard,mpsc::Receiver<Message>) {
        let (tx,rx)=mpsc::channel(if window_v1 || stream_v1 {32}else{8});let (output,out)=mpsc::channel(8);let cancel=Arc::new(AtomicBool::new(false));let auto_receive=Arc::new(AtomicBool::new(auto_receive));let live=Arc::new(Mutex::new(true));let send_pending=Arc::new(AtomicBool::new(false));
        {let mut s=self.state.lock().unwrap();s.peers.insert(session.clone(),Peer {benchmark:None,group,device:device.clone(),input:tx,cancel:cancel.clone(),auto_receive:auto_receive.clone(),live:live.clone(),send_pending:send_pending.clone(),content_v1,stream_v1});
         if s.tasks.len()>=16 { if let Some(key)=s.tasks.iter().find(|(k,_)|!s.peers.contains_key(*k)).map(|(k,_)|k.clone()) {s.tasks.remove(&key);} }}
        let engine=Engine {group,resume_capability,retry_path:None,tracked_progress:None,tracked_cancel:None,tracked_id:None,hub:self.clone(),session:session.clone(),device,name,auto_receive,output,cancel:cancel.clone(),live:live.clone(),active:None,permit:None,started:Instant::now(),send_pending,content_v1,window_v1,stream_v1};
        let task=tokio::spawn(engine.run(rx));
        (Guard {hub:self.clone(),session,cancel,live,task},out)
    }
}
pub struct Guard {hub:Arc<Hub>,session:String,cancel:Arc<AtomicBool>,live:Arc<Mutex<bool>>,task:JoinHandle<()>}
impl Drop for Guard {fn drop(&mut self) {
    self.cancel.store(true,Ordering::Relaxed);*self.live.lock().unwrap()=false;self.task.abort();
    let mut s=self.hub.state.lock().unwrap();s.peers.remove(&self.session);s.sequence+=1;let sequence=s.sequence;
    if let Some(task)=s.tasks.get_mut(&self.session){if ["preparing","waiting","offered","transferring","verifying"].contains(&task.phase.as_str()){task.phase="failed".into();task.detail="连接已断开，请在重新连接后重传".into();task.updated_at=sequence;}}
} }
type ResumeSlot=Arc<Mutex<Option<(String,Receiving)>>>;
struct ResumeLease {slot:ResumeSlot,key:String,live:Arc<Mutex<bool>>}
struct Receiving { lease:Option<ResumeLease>,file:Option<std::fs::File>,temp:PathBuf,dir:PathBuf,hash:Sha256,offset:u64,acknowledged:u64 }
impl Drop for Receiving {fn drop(&mut self) {if let Some(lease)=self.lease.take(){
        if !*lease.live.lock().unwrap() && self.offset>0 && self.file.is_some(){
            let current=Receiving{lease:None,file:self.file.take(),temp:std::mem::take(&mut self.temp),dir:self.dir.clone(),hash:self.hash.clone(),offset:self.offset,acknowledged:self.acknowledged};
            *lease.slot.lock().unwrap()=Some((lease.key,current));
            return
        }
    }
    self.file.take();if !self.temp.as_os_str().is_empty(){let _=std::fs::remove_file(&self.temp);}} }
struct Published {path:PathBuf,keep:bool}
impl Drop for Published {fn drop(&mut self){if !self.keep {let _=std::fs::remove_file(&self.path);}}}
async fn file_work<T:Send+'static>(live:Arc<Mutex<bool>>,cancel:Arc<AtomicBool>,action:impl FnOnce()->Result<T,String>+Send+'static)->Result<T,String>{
    tokio::task::spawn_blocking(move||{
        if !*live.lock().map_err(|_|"会话不可用")? || cancel.load(Ordering::Relaxed){return Err("传输已取消或连接关闭".into())}
        let result=action()?;
        if !*live.lock().map_err(|_|"会话不可用")? || cancel.load(Ordering::Relaxed){return Err("传输已取消或连接关闭".into())}
        Ok(result)
    }).await.map_err(|_|"文件工作任务失败")?
}
struct Sending {file:File,offset:u64,awaiting:u64,accepted:bool,finished:bool}
struct Active {benchmark:Option<(Arc<tempfile::TempDir>,tokio::sync::oneshot::Sender<()>)>,offer:Control,resume_receive:bool,receive:Option<Receiving>,send:Option<Sending>,deadline:Instant,source_valid:Option<SourceValid>,source_tag:Option<(u64,u32)>,content_lease:Option<Arc<dyn ContentLease>>}
struct Engine {group:bool,resume_capability:protocol::ResumeCapability,retry_path:Option<PathBuf>,tracked_progress:Option<TrackedProgress>,tracked_cancel:Option<Arc<AtomicBool>>,tracked_id:Option<String>,hub:Arc<Hub>,session:String,device:String,name:String,auto_receive:Arc<AtomicBool>,output:mpsc::Sender<Message>,cancel:Arc<AtomicBool>,live:Arc<Mutex<bool>>,active:Option<Active>,permit:Option<OwnedSemaphorePermit>,started:Instant,send_pending:Arc<AtomicBool>,content_v1:bool,window_v1:bool,stream_v1:bool}
impl Engine {
    fn progress(&self,phase:&str,bytes:u64,detail:&str) {
        let mut s=self.hub.state.lock().unwrap();let previous=self.tracked_progress.as_ref().and_then(|p|p.lock().ok().and_then(|p|p.clone())).or_else(||s.tasks.get(&self.session).cloned()).unwrap_or_default();
        let (id,name,size)=match self.active.as_ref().map(|a|&a.offer) {Some(Control::Offer{id,name,size,..})=>(id.clone(),name.clone(),*size),_ => (previous.id,previous.name,previous.size)};
        let direction=if self.active.as_ref().is_some_and(|a|a.send.is_some()) {"send"} else if phase=="preparing" {"send"} else {previous.direction.as_str()};
        s.sequence=s.sequence.max(std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap_or_default().as_millis() as u64).saturating_add(1);let updated_at=s.sequence;
        let purpose=self.active.as_ref().and_then(|a|a.offer.content()).map(|c|c.purpose.clone()).unwrap_or(previous.purpose);
        let source_tag=self.active.as_ref().and_then(|a|a.source_tag).or(previous.source_tag);
        let row=Progress {group:self.group,id,device_id:self.device.clone(),device_name:self.name.clone(),name,direction:direction.into(),phase:phase.into(),size,bytes,elapsed_ms:self.started.elapsed().as_millis() as u64,updated_at,detail:detail.into(),location:previous.location,purpose,source_tag,history:false,retryable:false};
        if let Some(progress)=&self.tracked_progress{*progress.lock().unwrap()=Some(row.clone());}
        s.tasks.insert(self.session.clone(),row.clone());let _=self.hub.progress_tx.send(row);
    }
    async fn emit(&self,c:Control)->Result<(),String> {if !*self.live.lock().map_err(|_|"会话不可用")? {return Err("设备已撤销或连接关闭".into());}self.output.send(Message::Text(c.text().into())).await.map_err(|_|"连接已断开".into())}
    fn remember_failed(&mut self){
        let Some(path)=self.retry_path.take() else{return};
        let row=self.hub.state.lock().unwrap().tasks.get(&self.session).cloned();
        if let Some(mut row)=row.filter(|r|r.direction=="send" && !r.id.is_empty()) {
            row.phase="failed".into();row.retryable=true;
            let mut recent=self.hub.recent.lock().unwrap();
            recent.push_front((row,path));recent.truncate(12);
        }
    }
    fn clear(&mut self){self.retry_path=None;self.active=None;self.permit=None;self.tracked_cancel=None;self.tracked_id=None;self.tracked_progress=None;}
    fn terminal(&mut self,phase:&str,detail:&str) {let bytes=self.hub.state.lock().unwrap().tasks.get(&self.session).map(|p|p.bytes).unwrap_or(0);self.progress(phase,bytes,detail);if phase=="failed"{self.remember_failed()}self.clear();}
    async fn fail(&mut self,code:&str,detail:&str) {if let Some(a)=&self.active {let _=self.emit(Control::Error {v:1,id:a.offer.id().into(),code:code.into()}).await;}self.terminal("failed",detail);}
    async fn run(mut self,mut input:mpsc::Receiver<Input>) {
        loop {
            if self.tracked_cancel.as_ref().is_some_and(|c|c.load(Ordering::Acquire)) && self.active.is_some(){if let Some(a)=&self.active{let _=self.emit(Control::Cancel{v:1,id:a.offer.id().into()}).await;}self.terminal("cancelled","镜像已结束，文件发送已取消");}
            let streaming=self.stream_v1 && self.active.as_ref().and_then(|a|a.send.as_ref()).is_some_and(|s|s.accepted && !s.finished);
            let output=self.output.clone();
            let next=tokio::select! {biased;value=input.recv()=>value, _=output.reserve(),if streaming=>Some(Input::Pump), _=tokio::time::sleep(Duration::from_millis(200)) => {
                if self.active.as_ref().is_some_and(|a|Instant::now()>a.deadline) {self.fail("timeout","等待超时，请重新发送").await;}
                continue;
            }};
            let Some(next)=next else {break};
            let sending=matches!(&next,Input::Send(_) | Input::TrackedSend(..) | Input::Content(..) | Input::ReservedContent(..));
            let handled=self.handle(next).await;
            if sending {self.send_pending.store(false,Ordering::SeqCst);}
            if let Err(detail)=handled {self.fail("invalid",&detail).await;}
        }
    }
    async fn reserve(&mut self,offer:Control,direction:&str)->Result<(),String> {
        let content_lease=if direction=="receive" {if let Some(content)=offer.content(){
            if !self.content_v1{return Err("未协商媒体用途".into())}
            let access=self.hub.content_access.lock().unwrap().clone().ok_or("媒体接收不可用")?;
            Some(access.reserve(&self.session,content)?)
        }else{None}}else{None};
        let permit=match self.permit.take(){
            Some(reserved)=>reserved,
            None=>self.hub.slots.clone().try_acquire_owned().map_err(|_|"最多同时传输两个文件")?,
        };
        self.cancel.store(false,Ordering::Relaxed);self.started=Instant::now();
        let resume_receive = direction == "receive" && match self.resume_capability {
            protocol::ResumeCapability::None => false,
            protocol::ResumeCapability::Legacy => true,
            protocol::ResumeCapability::PerTransfer => offer.resume_requested() || self.hub.resume_enabled(),
        };
        let mut s=self.hub.state.lock().unwrap();
        let mut benchmark=None;
        if let Control::Offer{name,size,content,..}=&offer {
            if direction=="receive" {
                if let Some(slot)=s.peers.get_mut(&self.session).and_then(|p|p.benchmark.as_mut()).filter(|slot|slot.name==*name) {
                    if *size!=16*1024*1024 || content.is_some(){return Err("测速文件无效".into());}
                    benchmark=Some((slot.folder.upgrade().ok_or("测速已结束")?,slot.done.take().ok_or("测速文件已接收")?));
                }
            }
        }
        self.permit=Some(permit);
        let purpose=if benchmark.is_some(){"benchmark"}else{""}.to_owned();
        self.active=Some(Active {benchmark,offer,resume_receive,receive:None,send:None,deadline:Instant::now()+Duration::from_secs(120),source_valid:None,source_tag:None,content_lease});
        s.tasks.insert(self.session.clone(),Progress {purpose,direction:direction.into(),..Default::default()});Ok(())
    }
    async fn handle(&mut self,input:Input)->Result<(),String> {
        if !*self.live.lock().map_err(|_|"会话不可用")? {return Err("设备已撤销或连接关闭".into());}
        let input=match input {Input::TrackedSend(path,id,cancel,progress,slot)=>{if cancel.load(Ordering::Acquire){return Ok(())}if self.active.is_some(){let row=Progress{id,device_id:self.device.clone(),direction:"send".into(),phase:"failed".into(),detail:"设备已有文件任务".into(),..Default::default()};*progress.lock().unwrap()=Some(row.clone());let _=self.hub.progress_tx.send(row);return Ok(())}self.permit=slot;self.tracked_id=Some(id);self.tracked_cancel=Some(cancel);self.tracked_progress=Some(progress);Input::Send(path)},other=>other};
        let input=match input {
            Input::ReservedContent(path,content,valid,tag,slot)=>{
                if self.active.is_some() || !valid(){
                    let row=Progress{group:self.group,device_id:self.device.clone(),direction:"send".into(),
                        phase:"failed".into(),purpose:"clipboard".into(),source_tag:Some(tag),..Default::default()};
                    let _=self.hub.progress_tx.send(row);
                    return Ok(())
                }
                self.permit=Some(slot);
                Input::Content(path,content,valid,Some(tag))
            }
            other=>other
        };
        let mut source_content=None;
        let input=match input{Input::Content(path,content,valid,tag)=>{if !self.content_v1 || !valid(){return Err("媒体复制已失效或对端需更新".into())}source_content=Some((content,valid,tag));Input::Send(path)},other=>other};
        match input {
            Input::Pump=>if self.stream_v1 && self.active.as_ref().and_then(|a|a.send.as_ref()).is_some_and(|s|s.accepted && !s.finished){self.pump().await?;},
            Input::Send(path)=> {
                if self.active.is_some() {return Ok(());}
                let mut name=path.file_name().and_then(|s|s.to_str()).filter(|s|protocol::valid_name(s)).ok_or("文件名称不支持")?.to_string();
                if source_content.as_ref().is_some_and(|(c,_,_)|c.purpose=="clipboard"){name=format!("剪贴板{}.{}",if source_content.as_ref().unwrap().0.mime.starts_with("image/"){"图片"}else{"视频"},path.extension().and_then(|x|x.to_str()).unwrap_or("bin"));}
                let id=if let Some(id)=self.tracked_id.take(){id}else{let mut random=[0u8;16];getrandom::fill(&mut random).map_err(|_|"随机数不可用")?;random.iter().map(|b|format!("{b:02x}")).collect::<String>()};
                let (content,valid,tag)=source_content.map(|(c,v,t)|(Some(c),Some(v),t)).unwrap_or((None,None,None));
                let request_resume = self.resume_capability == protocol::ResumeCapability::PerTransfer
                    && content.is_none() && self.hub.resume_enabled();
                self.reserve(Control::Offer {resume:false, v:1,id:id.clone(),name,size:0,sha256:String::new(),content},"send").await?;
                self.active.as_mut().unwrap().source_valid=valid;
                self.active.as_mut().unwrap().source_tag=tag;
                self.progress("preparing",0,"正在校验所选文件…");
                if self.tracked_progress.is_none() && self.active.as_ref().unwrap().offer.content().is_none_or(|content|content.purpose=="save"){self.retry_path=Some(path.clone());}
                let mut file=File::open(path).await.map_err(|_|"无法读取所选文件")?;
                let meta=file.metadata().await.map_err(|_|"无法读取文件大小")?;
                if !meta.is_file() || meta.len()>MAX_FILE {return Err(format!("请选择不超过 {} 的普通文件", protocol::MAX_FILE_LABEL));}
                if self.active.as_ref().unwrap().offer.content().is_some_and(|c|!c.valid(meta.len())){return Err("媒体格式或剪贴板大小不支持".into())}
                if let Control::Offer{size,resume,..}=&mut self.active.as_mut().unwrap().offer{*size=meta.len();*resume=request_resume && *size>=protocol::RESUME_MIN_BYTES;}
                let mut hash=Sha256::new();let mut buffer=vec![0u8;CHUNK];let mut total=0;
                loop {if self.cancel.load(Ordering::Relaxed)||self.tracked_cancel.as_ref().is_some_and(|c|c.load(Ordering::Acquire)) {self.terminal("cancelled","已取消发送");return Ok(());}let n=file.read(&mut buffer).await.map_err(|_|"读取文件失败")?;if n==0 {break;}total+=n as u64;if total>MAX_FILE {return Err(format!("单个文件超过 {}", protocol::MAX_FILE_LABEL));}hash.update(&buffer[..n]);}
                if total!=meta.len() {return Err("文件已变化，请重新选择".into());}
                file.rewind().await.map_err(|_|"文件不支持重新读取")?;
                if let Some(a)=&mut self.active {if let Control::Offer{sha256,..}=&mut a.offer {*sha256=format!("{:x}",hash.finalize());}a.send=Some(Sending {file,offset:0,awaiting:0,accepted:false,finished:false});a.deadline=Instant::now()+Duration::from_secs(120);}
                if self.tracked_cancel.as_ref().is_some_and(|c|c.load(Ordering::Acquire)){self.terminal("cancelled","已取消发送");return Ok(())}
                if self.active.as_ref().unwrap().source_valid.as_ref().is_some_and(|v|!v()){return Err("复制内容已变化，请重新复制".into())}
                self.emit(self.active.as_ref().unwrap().offer.clone()).await?;self.progress("waiting",0,"等待对方接收");
            },
            Input::Accept(id)=> {if self.active.as_ref().is_some_and(|a|a.offer.id()==id && a.receive.is_none() && a.send.is_none()) {self.accept().await?;}},
            Input::Reject(id)=> {if self.active.as_ref().is_some_and(|a|a.offer.id()==id && a.receive.is_none() && a.send.is_none()) {self.emit(Control::Reject{v:1,id}).await?;self.terminal("rejected","已拒绝接收");}},
            Input::Cancel(id)=> {if self.active.as_ref().is_some_and(|a|a.offer.id()==id) {self.emit(Control::Cancel{v:1,id}).await?;self.terminal("cancelled","传输已取消，未完成文件已清理");}},
            Input::Wire(Message::Text(text))=>self.control(Control::parse(&text)?).await?,
            Input::Wire(Message::Binary(bytes))=>self.receive(&bytes).await?,
            Input::Wire(_)=>return Err("不支持的文件消息".into())
            ,Input::TrackedSend(..)|Input::Content(..)|Input::ReservedContent(..)=>unreachable!()
        } Ok(())
    }
    async fn control(&mut self,c:Control)->Result<(),String> {
        if let Control::Offer{..}=&c {
            if c.content().is_some() && !self.content_v1{return Err("未协商媒体用途".into())}
            if c.resume_requested() && self.resume_capability != protocol::ResumeCapability::PerTransfer {
                return Err("未协商按传输续传".into());
            }
            if self.active.is_some() || self.send_pending.load(Ordering::SeqCst) {self.emit(Control::Error {v:1,id:c.id().into(),code:"busy".into()}).await?;return Ok(());}
            if let Err(_)=self.reserve(c.clone(),"receive").await {self.emit(Control::Error{v:1,id:c.id().into(),code:"busy".into()}).await?;return Ok(());}
            self.progress("offered",0,"请求向你发送文件");if self.active.as_ref().is_some_and(|a|a.benchmark.is_some()) || self.auto_receive.load(Ordering::Relaxed) || c.content().is_some_and(|c|c.purpose=="clipboard") {self.accept().await?;}return Ok(());
        }
        let Some(a)=&self.active else {return Ok(())};
        if a.offer.id()!=c.id() {return Err("文件任务标识不匹配".into());}
        match c {
            Control::ResumeAccept{offset,..} if self.resume_capability != protocol::ResumeCapability::None=>{
                let size=match a.offer {Control::Offer{size,content:None,..}=>size,_=>0};
                if size<protocol::RESUME_MIN_BYTES || offset==0 || offset>size || (offset!=size && offset%CHUNK as u64!=0){return Err("无效续传偏移".into())}
                let send=self.active.as_mut().unwrap().send.as_mut().filter(|s|!s.accepted && !s.finished).ok_or("续传状态无效")?;
                send.file.seek(std::io::SeekFrom::Start(offset)).await.map_err(|_|"无法定位发送文件")?;
                send.offset=offset;send.awaiting=offset;send.accepted=true;self.pump().await?;
            }
            Control::Accept{..} if a.send.as_ref().is_some_and(|s|!s.accepted && s.offset==0 && s.awaiting==0 && !s.finished)=>{self.active.as_mut().unwrap().send.as_mut().unwrap().accepted=true;self.pump().await?;},
            Control::Ack{offset,..} if a.send.is_some()=> {
                let size=match a.offer {Control::Offer{size,..}=>size,_=>0};
                let s=self.active.as_mut().unwrap().send.as_mut().unwrap();
                if (s.finished && !self.stream_v1) || !protocol::valid_ack(offset,s.offset,s.awaiting,size,self.window_v1 || self.stream_v1) {return Err("文件确认偏移无效".into());}s.offset=offset;
                if !s.finished {self.progress("transferring",offset,"正在发送");}if !self.stream_v1 {self.pump().await?;}
            },
            Control::Finish{..} if a.receive.is_some()=>self.finish().await?,
            Control::Complete{..} if a.send.as_ref().is_some_and(|s|s.finished)=> {let size=match a.offer {Control::Offer{size,..}=>size,_=>0};self.progress("completed",size,"发送完成 · 校验一致");self.clear();},
            Control::Cancel{..}=>self.terminal("cancelled","对方取消传输，未完成文件已清理"),
            Control::Reject{..}=>self.terminal("rejected","对方未接收此文件"),
            Control::Error{code,..}=>self.terminal("failed",&format!("传输失败：{code}，请重试")),
            _=>return Err("文件消息与当前状态不匹配".into())
        } Ok(())
    }
    async fn accept(&mut self)->Result<(),String> {
        if let Some(e)=self.hub.configuration_error(){return Err(e)}
        let a=self.active.as_ref().ok_or("请求已失效")?;let id=a.offer.id().to_string();
        let content_dir=a.content_lease.as_ref().map(|c|c.directory()).or_else(||a.benchmark.as_ref().map(|(d,_)|d.path().to_path_buf()));
        let dir=content_dir.clone().unwrap_or_else(||self.hub.state.lock().unwrap().received_dir.clone());let hub=self.hub.clone();let task_id=id.clone();
        let key=match &a.offer {Control::Offer{name,size,sha256,content:None,..} if a.resume_receive && *size>=protocol::RESUME_MIN_BYTES=>Some(format!("{name}/{size}/{sha256}")),_=>None};
        let lease = key.map(|key| {
            let slot = self.hub.resume.lock().unwrap().entry(self.device.clone()).or_default().clone();
            ResumeLease { slot, key, live: self.live.clone() }
        });
        let cached=lease.as_ref().and_then(|lease|lease.slot.lock().unwrap().take().filter(|(key,r)|key==&lease.key && r.dir==dir).map(|(_,r)|r));
        let mut receiving=if let Some(saved)=cached{
            file_work(self.live.clone(),self.cancel.clone(),move||{
                use std::io::{Read,Seek};
                let mut saved=saved;
                let file=saved.file.as_mut().ok_or("续传文件已关闭")?;
                let mut valid=file.metadata().map_err(|_|"无法读取断点")?.len()==saved.offset;
                file.rewind().map_err(|_|"无法定位断点")?;
                let mut hash=Sha256::new();let mut buffer=[0u8;CHUNK];
                let mut remaining=saved.offset;
                while valid && remaining>0{
                    let count=remaining.min(CHUNK as u64) as usize;
                    if file.read_exact(&mut buffer[..count]).is_err(){valid=false;break}
                    hash.update(&buffer[..count]);remaining-=count as u64;
                }
                if !valid || hash.finalize()!=saved.hash.clone().finalize(){
                    file.set_len(0).map_err(|_|"无法重建断点")?;file.rewind().map_err(|_|"无法定位断点")?;
                    saved.offset=0;saved.acknowledged=0;saved.hash=Sha256::new();
                }
                Ok(saved)
            }).await?
        }else{file_work(self.live.clone(),self.cancel.clone(),move||{
            if content_dir.is_none(){hub.validate_directory(&dir)?;}else{crate::runtime_config::reject_links(&dir)?;}std::fs::create_dir_all(&dir).map_err(|_|"无法创建收件目录")?;
            let temp=dir.join(format!(".linkos-{task_id}.partial"));
            let file=std::fs::OpenOptions::new().read(true).write(true).create_new(true).open(&temp).map_err(|_|"无法创建临时文件，请检查空间和权限")?;
            Ok(Receiving{lease:None,file:Some(file),temp,dir,hash:Sha256::new(),offset:0,acknowledged:0})
        }).await?};
        receiving.lease=lease;
        let offset=receiving.offset;
        self.active.as_mut().unwrap().receive=Some(receiving);
        self.active.as_mut().unwrap().deadline=Instant::now()+Duration::from_secs(30);
        self.emit(if offset>0{Control::ResumeAccept{v:1,id,offset}}else{Control::Accept {v:1,id}}).await?;self.progress("transferring",offset,"正在接收");Ok(())
    }
    async fn pump(&mut self)->Result<(),String> {
        let window=if self.window_v1 {protocol::WINDOW_BYTES}else{CHUNK as u64};
        loop {
            if self.cancel.load(Ordering::Relaxed)||self.tracked_cancel.as_ref().is_some_and(|c|c.load(Ordering::Acquire)) || !*self.live.lock().map_err(|_|"会话不可用")? {return Err("传输已取消".into());}
            let a=self.active.as_mut().ok_or("任务已结束")?;let size=match a.offer {Control::Offer{size,..}=>size,_=>0};let id=a.offer.id().to_string();
            if a.source_valid.as_ref().is_some_and(|v|!v()){return Err("复制内容已变化，请重新复制".into())}
            let s=a.send.as_mut().ok_or("非发送任务")?;
            a.deadline=Instant::now()+Duration::from_secs(30);
            if (if self.stream_v1 {s.awaiting}else{s.offset})==size {
                let mut extra=[0u8;1];if s.file.read(&mut extra).await.map_err(|_|"读取文件失败")?!=0 {return Err("文件已变化".into());}
                s.finished=true;self.emit(Control::Finish {v:1,id}).await?;self.progress("verifying",size,"对方正在校验文件");return Ok(());
            }
            if s.awaiting==size || (!self.stream_v1 && s.awaiting-s.offset>=window) {return Ok(())}
            let mut data=vec![0u8;(size-s.awaiting).min(CHUNK as u64) as usize];s.file.read_exact(&mut data).await.map_err(|_|"文件已变化或读取失败")?;
            let frame=protocol::chunk(&id,s.awaiting,&data)?;s.awaiting+=data.len() as u64;
            self.output.send(Message::Binary(frame.into())).await.map_err(|_|"连接已关闭")?;
            if self.stream_v1 {return Ok(())}
        }
    }
    async fn receive(&mut self,data:&[u8])->Result<(),String> {
        let (id,offset,payload)=protocol::decode(data)?;let a=self.active.as_mut().ok_or("未确认接收")?;
        let size=match a.offer {Control::Offer{size,..}=>size,_=>0};
        if a.offer.id()!=id {return Err("文件任务标识不匹配".into());}
        let mut r=a.receive.take().ok_or("未确认接收")?;
        if offset!=r.offset || offset+payload.len() as u64>size {return Err("文件分块偏移无效".into());}
        let bytes=payload.to_vec();
        let mut r=file_work(self.live.clone(),self.cancel.clone(),move||{
            r.file.as_mut().ok_or("收件文件已关闭")?.write_all(&bytes).map_err(|_|"写入失败，请检查磁盘空间与权限")?;
            r.hash.update(&bytes);r.offset+=bytes.len() as u64;Ok(r)
        }).await?;
        let next=r.offset;let acknowledge=!(self.window_v1 || self.stream_v1) || next==size || next-r.acknowledged>=protocol::ACK_BYTES;
        if acknowledge {r.acknowledged=next;}
        self.active.as_mut().unwrap().receive=Some(r);self.active.as_mut().unwrap().deadline=Instant::now()+Duration::from_secs(30);
        self.progress("transferring",next,"正在接收");if acknowledge {self.emit(Control::Ack{v:1,id:id.into(),offset:next}).await?;}Ok(())
    }
    async fn finish(&mut self)->Result<(),String> {
        let a=self.active.as_mut().ok_or("任务已失效")?;let (mut name,size,sha256)=match &a.offer {Control::Offer{name,size,sha256,..}=>(name.clone(),*size,sha256.clone()),_=>unreachable!()};let id=a.offer.id().to_string();
        if let Some(lease)=&a.content_lease{name=lease.file_name(&name,&id)?;}
        let r=a.receive.as_ref().ok_or("未确认接收")?;
        if r.offset!=size || format!("{:x}",r.hash.clone().finalize())!=sha256 {self.fail("checksum","校验不一致，文件已丢弃").await;return Ok(());}
        let mut r=a.receive.take().unwrap();
        if let Some((_directory,done))=a.benchmark.take() {
            file_work(self.live.clone(),self.cancel.clone(),move||{
                r.file.as_mut().unwrap().sync_all().map_err(|_|"测速文件无法落盘")?;
                drop(r);Ok(())
            }).await?;
            self.progress("completed",size,"测速回传已校验");
            self.emit(Control::Complete{v:1,id}).await?;
            self.clear();let _=done.send(());return Ok(())
        }
        let lease=a.content_lease.clone();
        let mut published=file_work(self.live.clone(),self.cancel.clone(),move||{
            r.file.as_mut().unwrap().sync_all().map_err(|_|"无法保存文件，请检查空间")?;r.file.take();
            let mut published=Published{path:commit(&r.temp,&r.dir,&name)?,keep:false};
            if let Some(lease)=lease{lease.apply(&published.path)?;published.keep=true;}
            Ok(published)
        }).await?;
        {
            let live=self.live.lock().map_err(|_|"会话不可用")?;
            if !*live || self.cancel.load(Ordering::Relaxed){return Err("传输已取消或连接关闭".into())}
            let final_path=&published.path;
            if let Some(row)=self.hub.state.lock().unwrap().tasks.get_mut(&self.session){row.location=final_path.to_string_lossy().into();}
            published.keep=true;
        }
        let hub=self.hub.clone();let session=self.session.clone();
        if tokio::task::spawn_blocking(move||hub.remember_saved(&session)).await.is_err(){*self.hub.history_error.lock().unwrap()=Some("收件已保存，但历史写入失败".into());}
        self.progress("completed",size,&format!("已保存 · {}",published.path.file_name().unwrap().to_string_lossy()));
        self.emit(Control::Complete{v:1,id}).await?;self.clear();Ok(())
    }
}
impl Drop for Engine {fn drop(&mut self) {if self.active.is_some() {self.terminal("failed","连接已断开，请在重新连接后重传");}}}
pub fn commit(temp:&Path,dir:&Path,name:&str)->Result<PathBuf,String> {
    if !protocol::valid_name(name) {return Err("文件名称无效".into());}
    let path=Path::new(name);let stem=path.file_stem().and_then(|s|s.to_str()).unwrap_or(name);let extension=path.extension().and_then(|s|s.to_str());
    for n in 0..10000 {
        let candidate=dir.join(if n==0 {name.to_string()} else {format!("{stem} ({n}){}",extension.map(|e|format!(".{e}")).unwrap_or_default())});
        #[cfg(windows)] {
            use std::os::windows::ffi::OsStrExt;use windows::{core::PCWSTR,Win32::Storage::FileSystem::{MoveFileExW,MOVEFILE_WRITE_THROUGH}};
            let a:Vec<u16>=temp.as_os_str().encode_wide().chain(Some(0)).collect();let b:Vec<u16>=candidate.as_os_str().encode_wide().chain(Some(0)).collect();
            match unsafe {MoveFileExW(PCWSTR(a.as_ptr()),PCWSTR(b.as_ptr()),MOVEFILE_WRITE_THROUGH)} {Ok(())=>return Ok(candidate),Err(_) if candidate.exists()=>continue,Err(_)=>return Err("无法完成文件保存".into())}
        }
        #[cfg(not(windows))] {match std::fs::hard_link(temp,&candidate) {Ok(())=>{std::fs::remove_file(temp).map_err(|_|"临时文件清理失败")?;return Ok(candidate)},Err(_) if candidate.exists()=>continue,Err(_)=>return Err("无法完成文件保存".into())}}
    } Err("同名文件过多，请更换目录".into())
}

#[cfg(test)] #[path="transfer_window_tests.rs"] mod window_tests;
#[cfg(test)] mod tests {
    use super::*;
    #[tokio::test]
    async fn shared_offer_uses_its_own_session_and_explicit_receive_confirmation() {
        let root=std::env::temp_dir().join(format!("linkos-group-file-{}",crate::peripheral_protocol::random_id()));
        let inbox=root.join("received");
        std::fs::create_dir_all(&inbox).unwrap();
        let hub=Hub::new(root.join("state"),inbox.clone());
        let peer="a".repeat(64);
        let (private,mut private_wire)=hub.attach("private".into(),peer.clone(),"Device".into(),true);
        let (group,mut group_wire)=hub.attach_group("group".into(),peer.clone(),"Device".into(),false);
        async fn next(wire:&mut mpsc::Receiver<Message>)->Control {
            let frame=tokio::time::timeout(Duration::from_secs(3),wire.recv()).await.unwrap().unwrap();
            Control::parse(frame.to_text().unwrap()).unwrap()
        }
        for name in ["LICENSE","报告.custom-format"] {
            let bytes=name.as_bytes();
            let id=crate::peripheral_protocol::random_id();
            let offer=Control::Offer {v:1,id:id.clone(),name:name.into(),size:bytes.len() as u64,
                sha256:format!("{:x}",Sha256::digest(bytes)),content:None,resume:false};
            hub.route("group",Message::Text(offer.text().into())).unwrap();
            tokio::time::timeout(Duration::from_secs(3),async {
                while !hub.snapshot().tasks.iter().any(|r|r.group && r.id==id && r.phase=="offered") {
                    tokio::time::sleep(Duration::from_millis(5)).await;
                }
            }).await.unwrap();
            assert!(group_wire.try_recv().is_err());
            assert!(!inbox.join(name).exists());
            hub.request(&peer,Input::Accept(id.clone())).unwrap();
            assert!(matches!(next(&mut group_wire).await,Control::Accept{..}));
            hub.route("group",Message::Binary(protocol::chunk(&id,0,bytes).unwrap().into())).unwrap();
            assert!(matches!(next(&mut group_wire).await,Control::Ack{..}));
            hub.route("group",Message::Text(Control::Finish{v:1,id}.text().into())).unwrap();
            assert!(matches!(next(&mut group_wire).await,Control::Complete{..}));
            assert_eq!(std::fs::read(inbox.join(name)).unwrap(),bytes);
            assert!(private_wire.try_recv().is_err());
        }
        drop((group,private));
        std::fs::remove_dir_all(root).unwrap();
    }

    #[tokio::test]
    async fn next_offer_uses_current_preference_on_a_live_connection() {
        use protocol::ResumeCapability::PerTransfer;
        async fn next(wire: &mut mpsc::Receiver<Message>) -> Control {
            let frame = tokio::time::timeout(Duration::from_secs(3), wire.recv()).await.unwrap().unwrap();
            Control::parse(frame.to_text().unwrap()).unwrap()
        }
        async fn until(mut predicate: impl FnMut() -> bool) {
            tokio::time::timeout(Duration::from_secs(3), async {
                while !predicate() {
                    tokio::time::sleep(Duration::from_millis(10)).await;
                }
            }).await.unwrap();
        }
        let dir = std::env::temp_dir().join(format!("linkos-resume-live-{}", crate::peripheral_protocol::random_id()));
        let inbox = dir.join("received");
        std::fs::create_dir_all(&inbox).unwrap();
        let hub = Hub::new(dir.clone(), inbox);
        let peer = "a".repeat(64);
        let offer = |n: &str, resume| Control::Offer {
            v: 1, id: n.repeat(32), name: "large.bin".into(),
            size: protocol::RESUME_MIN_BYTES, sha256: "0".repeat(64), content: None, resume
        };
        let route = |session, frame: Control| hub.route(session, Message::Text(frame.text().into())).unwrap();
        let (first, mut first_wire) = hub.attach_resume("first".into(), peer.clone(), "Peer".into(),
            true, false, false, false, PerTransfer);
        route("first", offer("1", true));
        assert!(matches!(next(&mut first_wire).await, Control::Accept { .. }));
        let chunk = protocol::chunk(&"1".repeat(32), 0, &vec![0; CHUNK]).unwrap();
        hub.route("first", Message::Binary(chunk.into())).unwrap();
        assert!(matches!(next(&mut first_wire).await, Control::Ack { .. }));
        drop(first);
        until(|| hub.resume.lock().unwrap().get(&peer).is_some_and(|slot| slot.lock().unwrap().is_some())).await;

        let (active, mut wire) = hub.attach_resume("attached".into(), peer.clone(), "Peer".into(),
            false, false, false, false, PerTransfer);
        route("attached", offer("2", false));
        until(|| hub.snapshot().tasks.iter().any(|p| p.id == "2".repeat(32) && p.phase == "offered")).await;
        hub.set_resume(true).unwrap();
        hub.request(&peer, Input::Accept("2".repeat(32))).unwrap();
        assert!(matches!(next(&mut wire).await, Control::Accept { .. }));
        route("attached", Control::Cancel { v: 1, id: "2".repeat(32) });
        until(|| hub.snapshot().tasks.iter().any(|p| p.id == "2".repeat(32) && p.phase == "cancelled")).await;

        route("attached", offer("3", false));
        until(|| hub.snapshot().tasks.iter().any(|p| p.id == "3".repeat(32) && p.phase == "offered")).await;
        hub.set_resume(false).unwrap();
        hub.request(&peer, Input::Accept("3".repeat(32))).unwrap();
        assert!(matches!(next(&mut wire).await, Control::ResumeAccept { offset, .. } if offset == CHUNK as u64));
        route("attached", Control::Cancel { v: 1, id: "3".repeat(32) });
        until(|| hub.snapshot().tasks.iter().any(|p| p.id == "3".repeat(32) && p.phase == "cancelled")).await;

        let source = dir.join("source.bin");
        std::fs::File::create(&source).unwrap().set_len(protocol::RESUME_MIN_BYTES).unwrap();
        hub.set_resume(true).unwrap();
        hub.send_path(&peer, source).unwrap();
        assert!(next(&mut wire).await.resume_requested());
        drop(active);
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[tokio::test]async fn two_real_receipts_survive_same_session_and_hub_restart_with_thumbnail(){
        let dir=std::env::temp_dir().join(format!("linkos-history-engine-{}",crate::peripheral_protocol::random_id()));let inbox=dir.join("received");std::fs::create_dir_all(&inbox).unwrap();
        let hub=Hub::new(dir.join("state"),inbox.clone());hub.load().unwrap();let device="a".repeat(64);let(guard,mut rx)=hub.attach("s".into(),device.clone(),"Phone".into(),true);
        let mut cursor=std::io::Cursor::new(Vec::new());image::DynamicImage::ImageRgb8(image::RgbImage::from_pixel(200,100,image::Rgb([10,80,140]))).write_to(&mut cursor,image::ImageFormat::Png).unwrap();let bytes=cursor.into_inner();
        for n in 1..=2 {let id=n.to_string().repeat(32);let offer=Control::Offer{resume:false, v:1,id:id.clone(),name:"same.png".into(),size:bytes.len() as u64,sha256:format!("{:x}",Sha256::digest(&bytes)),content:None};hub.route("s",Message::Text(offer.text().into())).unwrap();assert!(matches!(Control::parse(rx.recv().await.unwrap().to_text().unwrap()).unwrap(),Control::Accept{..}));hub.route("s",Message::Binary(protocol::chunk(&id,0,&bytes).unwrap().into())).unwrap();assert!(matches!(Control::parse(rx.recv().await.unwrap().to_text().unwrap()).unwrap(),Control::Ack{..}));hub.route("s",Message::Text(Control::Finish{v:1,id}.text().into())).unwrap();assert!(matches!(Control::parse(rx.recv().await.unwrap().to_text().unwrap()).unwrap(),Control::Complete{..}));}
        assert_eq!(hub.snapshot().tasks.len(),2);drop(guard);drop(hub);
        let restored=Hub::new(dir.join("state"),inbox);restored.load().unwrap();let rows=restored.snapshot().tasks;assert_eq!(rows.len(),2);assert!(rows.iter().all(|r|r.history));assert!(rows.iter().any(|r|r.name=="same (1).png"));
        for row in rows{let p=restored.thumbnail(&row.device_id,&row.id).unwrap();assert_eq!((p.width,p.height),(160,80));assert!(restored.received_location(&"b".repeat(64),&row.id).is_err());}
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn tracked_snapshot_keeps_its_terminal_after_broadcast_overflow_and_next_task(){
        let dir=std::env::temp_dir().join(format!("linkos-tracked-terminal-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir_all(&dir).unwrap();let source=dir.join("empty.txt");std::fs::write(&source,b"").unwrap();let hub=Hub::new(dir.clone(),dir.join("received"));let(guard,mut rx)=hub.attach("s".into(),"phone".into(),"Phone".into(),true);let mut events=hub.subscribe();
        let handle=hub.send_tracked("phone",source.clone()).unwrap();let _=tokio::time::timeout(Duration::from_secs(3),rx.recv()).await.unwrap().unwrap();hub.route("s",Message::Text(Control::Reject{v:1,id:handle.id.clone()}.text().into())).unwrap();tokio::time::timeout(Duration::from_secs(3),async{while handle.snapshot().unwrap().phase!="rejected"{tokio::time::sleep(Duration::from_millis(5)).await}}).await.unwrap();
        for _ in 0..100{let _=hub.progress_tx.send(Progress::default());}assert!(matches!(events.recv().await,Err(tokio::sync::broadcast::error::RecvError::Lagged(_))));let later=hub.send_tracked("phone",source).unwrap();let _=tokio::time::timeout(Duration::from_secs(3),rx.recv()).await.unwrap().unwrap();let row=handle.snapshot().unwrap();assert_eq!(row.id,handle.id);assert_eq!(row.phase,"rejected");assert_eq!(later.snapshot().unwrap().id,later.id);drop(handle);assert!(later.connected());drop(later);drop(guard);std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn selected_media_uses_album_save_and_regular_files_keep_legacy_offers(){
        let dir=std::env::temp_dir().join(format!("linkos-selected-media-{}",crate::peripheral_protocol::random_id()));
        std::fs::create_dir_all(&dir).unwrap();
        for (name,media,mime) in [("photo.PNG",true,Some("image/png")),("clip.mp4",true,Some("video/mp4")),("photo.png",false,None),("notes.txt",false,None)] {
            let source=dir.join(name);std::fs::write(&source,b"fixture").unwrap();
            let hub=Hub::new(dir.clone(),dir.join("received"));let(guard,mut wire)=hub.attach_content("s".into(),"phone".into(),"Phone".into(),true,true);
            hub.send_selected_path("phone",source,media).unwrap();
            let message=tokio::time::timeout(Duration::from_secs(3),wire.recv()).await.unwrap().unwrap();
            match Control::parse(message.to_text().unwrap()).unwrap() {
                Control::Offer{content,..}=>assert_eq!(content,mime.map(|mime|protocol::Content{purpose:"save".into(),mime:mime.into()})),
                other=>panic!("Expected offer, got {}",other.text()),
            }
            drop(guard);
        }
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn selected_media_rejects_unsupported_formats_and_legacy_peers_without_fallback(){
        let dir=std::env::temp_dir().join(format!("linkos-selected-reject-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir_all(&dir).unwrap();
        let hub=Hub::new(dir.clone(),dir.join("received"));let(guard,mut wire)=hub.attach("s".into(),"phone".into(),"Phone".into(),true);
        for name in ["clip.mov","photo.heic","photo.png"] {
            let path=dir.join(name);std::fs::write(&path,b"fixture").unwrap();assert!(hub.send_selected_path("phone",path,true).is_err());
        }
        assert!(wire.try_recv().is_err());assert!(hub.snapshot().tasks.is_empty());drop(guard);std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn completed_owned_send_cannot_cancel_the_following_incoming_file(){
        let dir=std::env::temp_dir().join(format!("linkos-completed-send-{}",crate::peripheral_protocol::random_id()));let received=dir.join("Received");std::fs::create_dir_all(&received).unwrap();let source=dir.join("empty.txt");std::fs::write(&source,b"").unwrap();let hub=Hub::new(dir.clone(),received.clone());let (guard,mut wire)=hub.attach("session".into(),"phone".into(),"phone".into(),true);
        async fn next(wire:&mut mpsc::Receiver<Message>)->Control{let m=tokio::time::timeout(Duration::from_secs(3),wire.recv()).await.unwrap().unwrap();Control::parse(m.to_text().unwrap()).unwrap()}
        let handle=hub.send_tracked("phone",source.clone()).unwrap();let offer=next(&mut wire).await;assert_eq!(offer.id(),handle.id);hub.route("session",Message::Text(Control::Accept{v:1,id:handle.id.clone()}.text().into())).unwrap();assert!(matches!(next(&mut wire).await,Control::Finish{..}));hub.route("session",Message::Text(Control::Complete{v:1,id:handle.id.clone()}.text().into())).unwrap();tokio::time::timeout(Duration::from_secs(3),async{while !hub.snapshot().tasks.iter().any(|p|p.phase=="completed"){tokio::time::sleep(Duration::from_millis(5)).await}}).await.unwrap();drop(handle);
        let id="d".repeat(32);let incoming=Control::Offer{resume:false, v:1,id:id.clone(),name:"incoming.txt".into(),size:0,sha256:format!("{:x}",Sha256::digest(b"")),content:None};hub.route("session",Message::Text(incoming.text().into())).unwrap();assert!(matches!(next(&mut wire).await,Control::Accept{..}));hub.route("session",Message::Text(Control::Finish{v:1,id:id.clone()}.text().into())).unwrap();assert!(matches!(next(&mut wire).await,Control::Complete{..}));assert!(hub.snapshot().tasks.iter().any(|p|p.id==id&&p.phase=="completed"));assert_eq!(std::fs::read(received.join("incoming.txt")).unwrap(),b"");drop(guard);std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn dropping_tracked_send_before_publish_cannot_cancel_the_next_file(){
        let dir=std::env::temp_dir().join(format!("linkos-owned-send-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir_all(&dir).unwrap();let source=dir.join("original.txt");std::fs::write(&source,b"original").unwrap();let hub=Hub::new(dir.clone(),dir.join("Received"));let (_guard,mut wire)=hub.attach("session".into(),"phone".into(),"phone".into(),true);
        let handle=hub.send_tracked("phone",source.clone()).unwrap();drop(handle);tokio::time::sleep(Duration::from_millis(50)).await;assert!(wire.try_recv().is_err());assert!(hub.snapshot().tasks.is_empty());
        let kept=hub.send_tracked("phone",source.clone()).unwrap();let offer=tokio::time::timeout(Duration::from_secs(2),wire.recv()).await.unwrap().unwrap();assert_eq!(Control::parse(offer.to_text().unwrap()).unwrap().id(),kept.id);drop(kept);tokio::time::timeout(Duration::from_secs(2),async{loop{if hub.snapshot().tasks.iter().any(|p|p.phase=="cancelled"){break}tokio::time::sleep(Duration::from_millis(20)).await;}}).await.unwrap();
        assert_eq!(std::fs::read(&source).unwrap(),b"original");drop(_guard);std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn failed_media_preparation_keeps_its_typed_terminal_tag(){
        let dir=std::env::temp_dir().join(format!("linkos-prepare-{}",crate::peripheral_protocol::random_id()));
        let hub=Hub::new(dir.clone(),dir.join("received"));let(_guard,mut output)=hub.attach_content("s".into(),"phone".into(),"Phone".into(),true,true);
        hub.request("phone",Input::Content(dir.join("missing.png"),protocol::Content{purpose:"clipboard".into(),mime:"image/png".into()},Arc::new(||true),Some((7,8)))).unwrap();
        tokio::time::timeout(Duration::from_secs(3),async{loop{let rows=hub.snapshot().tasks;if let Some(p)=rows.iter().find(|p|p.phase=="failed"){assert_eq!(p.purpose,"clipboard");assert_eq!(p.source_tag,Some((7,8)));break}let _=output.try_recv();tokio::time::sleep(Duration::from_millis(10)).await;}}).await.unwrap();
    }
    #[test] fn thumbnail_is_scoped_bounded_and_preserves_original() {
        let dir=std::env::temp_dir().join(format!("linkos-inbox-{}",crate::peripheral_protocol::random_id()));
        std::fs::create_dir_all(&dir).unwrap();let path=dir.join("photo.png");
        image::RgbImage::from_pixel(800,400,image::Rgb([20,80,140])).save(&path).unwrap();
        let original=std::fs::read(&path).unwrap();let hub=Hub::new(dir.join("state"),dir.clone());
        let task=Progress{id:"id".into(),device_id:"phone".into(),direction:"receive".into(),phase:"completed".into(),location:path.to_string_lossy().into(),..Default::default()};
        hub.state.lock().unwrap().tasks.insert("session".into(),task.clone());
        let p=hub.thumbnail("phone","id").unwrap();assert_eq!((p.width,p.height),(160,80));assert_eq!(std::fs::read(&path).unwrap(),original);
        assert!(hub.thumbnail("other","id").is_err());assert!(hub.thumbnail("phone","../photo.png").is_err());
        for phase in ["offered","transferring","failed"]{hub.state.lock().unwrap().tasks.get_mut("session").unwrap().phase=phase.into();assert!(hub.thumbnail("phone","id").is_err());}
        hub.state.lock().unwrap().tasks.insert("session".into(),task);
        std::fs::write(&path,b"broken").unwrap();assert!(hub.thumbnail("phone","id").is_err());
        let file=std::fs::File::create(&path).unwrap();file.set_len(32*1024*1024+1).unwrap();drop(file);assert!(hub.thumbnail("phone","id").is_err());
        hub.state.lock().unwrap().tasks.get_mut("session").unwrap().location=dir.join("document.svg").to_string_lossy().into();assert!(hub.thumbnail("phone","id").is_err());
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test] fn location_requires_a_completed_incoming_task() {
        let dir=std::env::temp_dir().join("linkos-location-policy");
        let hub=Hub::new(dir.clone(),dir.join("Received"));
        let saved=dir.join("Received").join("照片 (1).jpg");
        let mut task=Progress {id:"saved-id".into(),device_id:"phone".into(),direction:"receive".into(),phase:"completed".into(),location:saved.to_string_lossy().into(),..Default::default()};
        let set=|row:Progress|{hub.state.lock().unwrap().tasks.insert("session".into(),row);};
        set(task.clone());
        assert_eq!(hub.received_location("phone","saved-id").unwrap(),saved);
        assert!(hub.received_location("phone","unknown-id").is_err());
        assert!(hub.received_location("other-phone","saved-id").is_err());
        let other=Progress {device_id:"other-phone".into(),location:dir.join("other.txt").to_string_lossy().into(),..task.clone()};
        hub.state.lock().unwrap().tasks.insert("other-session".into(),other.clone());
        assert_eq!(hub.received_location("other-phone","saved-id").unwrap(),PathBuf::from(other.location));
        // Changing the preferred folder cannot redirect an already saved task.
        hub.state.lock().unwrap().received_dir=dir.join("New-folder");
        assert_eq!(hub.received_location("phone","saved-id").unwrap(),saved);
        for phase in ["offered","transferring","verifying","failed","cancelled","rejected"] {
            task.phase=phase.into();set(task.clone());assert!(hub.received_location("phone","saved-id").is_err());
        }
        task.phase="completed".into();task.direction="send".into();set(task.clone());
        assert!(hub.received_location("phone","saved-id").is_err());
        task.direction="receive".into();task.location.clear();set(task);
        assert!(hub.received_location("phone","saved-id").is_err());
    }
    #[tokio::test]
    async fn blocked_file_work_never_holds_teardown_lock_or_leaves_a_late_file(){
        let dir=std::env::temp_dir().join(format!("linkos-late-file-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir(&dir).unwrap();
        let path=dir.join("late.txt");let output=path.clone();
        let live=Arc::new(Mutex::new(true));let cancel=Arc::new(AtomicBool::new(false));
        let (entered,waiting)=tokio::sync::oneshot::channel();let (release,gate)=std::sync::mpsc::channel();
        let current=live.clone();let task=tokio::spawn(file_work(current,cancel,move||{
            entered.send(()).unwrap();gate.recv_timeout(Duration::from_secs(3)).unwrap();
            std::fs::write(&output,b"late").unwrap();Ok(Published{path:output,keep:false})
        }));
        waiting.await.unwrap();
        let detached=tokio::task::spawn_blocking(move||{*live.lock().unwrap()=false;});
        let responsive=tokio::time::timeout(Duration::from_millis(500),detached).await.is_ok();
        release.send(()).unwrap();assert!(task.await.unwrap().is_err());
        assert!(responsive);assert!(!path.exists());std::fs::remove_dir(dir).unwrap();
    }
    #[test] fn directory_setting_persists_before_first_session() {
        let dir=std::env::temp_dir().join(format!("linkos-settings-{}",std::process::id()));let received=dir.join("Received");std::fs::create_dir_all(&received).unwrap();
        let data=dir.join("first-launch");let hub=Hub::new(data.clone(),dir.join("default"));
        assert!(hub.directory(PathBuf::from("relative")).is_err());hub.directory(received.clone()).unwrap();
        let restart=Hub::new(data.clone(),dir.join("default"));restart.load().unwrap();assert_eq!(restart.snapshot().received_dir,received.to_string_lossy());
        assert!(data.join("received-history.json").is_file());std::fs::remove_file(data.join("received-history.json")).unwrap();std::fs::remove_file(data.join("transfer-settings.json")).unwrap();std::fs::remove_dir(data).unwrap();std::fs::remove_dir(received).unwrap();std::fs::remove_dir(dir).unwrap();
    }
    #[test] fn atomic_commit_never_overwrites_and_drop_cleans() {
        let dir=std::env::temp_dir().join(format!("linkos-file-{}-{}",std::process::id(),crate::session_protocol::random().unwrap().replace('/',"")));std::fs::create_dir_all(&dir).unwrap();
        std::fs::write(dir.join("same.txt"),b"old").unwrap();let temp=dir.join(".partial");std::fs::write(&temp,b"new").unwrap();
        assert_eq!(commit(&temp,&dir,"same.txt").unwrap(),dir.join("same (1).txt"));assert_eq!(std::fs::read(dir.join("same.txt")).unwrap(),b"old");
        assert!(commit(&temp,&dir,"../escape").is_err());
        std::fs::write(&temp,b"pending").unwrap();drop(Receiving {lease:None,file:None,temp:temp.clone(),dir:dir.clone(),hash:Sha256::new(),offset:0,acknowledged:0});assert!(!temp.exists());
        std::fs::remove_file(dir.join("same.txt")).unwrap();std::fs::remove_file(dir.join("same (1).txt")).unwrap();std::fs::remove_dir(dir).unwrap();
    }
}
