//! Installation and bounded opaque pipes only. No gamepad state, mappings or driver dependency.
use serde::{Deserialize,Serialize};
use std::{collections::BTreeMap,path::PathBuf,sync::{Arc,Mutex,atomic::{AtomicBool,Ordering}},time::Duration};
use tokio::{sync::{mpsc,watch},io::{AsyncBufReadExt,AsyncWriteExt,BufReader},process::Command};
use tokio_tungstenite::tungstenite::Message;
const MODULE:&str="gamepad";
#[derive(Deserialize)]#[serde(deny_unknown_fields)]
struct Packet {v:u8,r#type:String,module:String,id:String,#[serde(default)]payload:String}
async fn bounded_line(reader:&mut BufReader<tokio::process::ChildStdout>,bytes:&mut Vec<u8>)->Result<String,String>{
    loop{let available=reader.fill_buf().await.map_err(|_|"组件输出失败")?;if available.is_empty(){return Err("组件已退出".into())}
        let n=available.iter().position(|&b|b==b'\n').map_or(available.len(),|n|n+1);
        if n>1025-bytes.len(){return Err("组件输出过大".into())}
        bytes.extend_from_slice(&available[..n]);reader.consume(n);
        if bytes.ends_with(b"\n"){return String::from_utf8(std::mem::take(bytes)).map(|s|s.trim_end_matches(['\r','\n']).to_string()).map_err(|_|"组件输出编码无效".into())}
    }
}
pub fn handles(text:&str)->bool{serde_json::from_str::<serde_json::Value>(text).ok().and_then(|v|v["type"].as_str().map(|s|s.starts_with("module_"))).unwrap_or(false)}
fn parse(text:&str)->Result<Packet,String>{
    if text.len()>4096{return Err("组件消息过大".into())}
    let p:Packet=serde_json::from_str(text).map_err(|_|"组件消息无效")?;
    if p.v!=1 || p.module!=MODULE || !crate::audio_share::valid_id(&p.id) || !["module_open","module_input","module_close"].contains(&p.r#type.as_str()) || p.payload.len()>1024 || p.payload.contains(['\n','\r','\0']) || ((p.r#type=="module_input")!=!p.payload.is_empty()){return Err("组件消息字段无效".into())}
    Ok(p)
}
#[derive(Clone,Serialize)]pub struct Snapshot{pub installed:bool,pub active:bool,pub phase:String,pub detail:String}
struct Route{output:mpsc::Sender<Message>}
struct Running{session:String,id:String,input:mpsc::Sender<String>,cancel:watch::Sender<bool>,done:watch::Receiver<bool>}
struct Inner{routes:BTreeMap<String,Route>,running:Option<Running>,phase:String,detail:String}
pub struct Hub{pub(crate) root:PathBuf,inner:Mutex<Inner>,pub(crate) busy:AtomicBool}
pub struct Guard{hub:Arc<Hub>,session:String}
impl Drop for Guard{fn drop(&mut self){self.hub.detach(&self.session)}}
impl Hub{
    pub(crate) fn set_delivery_status(&self,phase:&str,detail:&str){let mut s=self.inner.lock().unwrap();s.phase=phase.into();s.detail=detail.into();}
    pub fn new(dir:PathBuf)->Arc<Self>{Arc::new(Self{root:dir.join("optional-modules").join(MODULE),inner:Mutex::new(Inner{routes:BTreeMap::new(),running:None,phase:"idle".into(),detail:String::new()}),busy:AtomicBool::new(false)})}
    pub(crate) fn executable(&self)->PathBuf{self.root.join("linkos-gamepad.exe")}
    pub fn snapshot(&self)->Snapshot{let s=self.inner.lock().unwrap();Snapshot{installed:self.executable().is_file(),active:s.running.is_some(),phase:s.phase.clone(),detail:s.detail.clone()}}
    pub fn attach(self:&Arc<Self>,session:String)->(Guard,mpsc::Receiver<Message>){let(tx,rx)=mpsc::channel(8);let mut s=self.inner.lock().unwrap();let _=tx.try_send(hello(self.executable().is_file()));s.routes.insert(session.clone(),Route{output:tx});(Guard{hub:self.clone(),session},rx)}
    pub fn announce(&self){let s=self.inner.lock().unwrap();for r in s.routes.values(){let _=r.output.try_send(hello(self.executable().is_file()));}}
    fn detach(&self,session:&str){let mut s=self.inner.lock().unwrap();s.routes.remove(session);if let Some(r)=&s.running{if r.session==session{let _=r.cancel.send(true);}}}
    pub fn route(self:&Arc<Self>,session:&str,text:&str)->Result<(),String>{
        let p=parse(text)?;let mut s=self.inner.lock().map_err(|_|"组件状态不可用")?;
        let output=s.routes.get(session).ok_or("组件会话已结束")?.output.clone();
        if p.r#type=="module_open" {
            if s.running.is_some() || self.busy.load(Ordering::SeqCst) || !self.executable().is_file(){let _=output.try_send(state(&p.id,"failed","请先安装电脑手柄组件，或停止当前手柄"));return Ok(())}
            let(tx,rx)=mpsc::channel(2);let(cancel,stopped)=watch::channel(false);let(done,finished)=watch::channel(false);
            s.running=Some(Running{session:session.into(),id:p.id.clone(),input:tx,cancel,done:finished});s.phase="starting".into();s.detail="正在启动手柄组件".into();
            let hub=self.clone();let session=session.to_owned();drop(s);
            tokio::spawn(async move{hub.worker(session,p.id,output,rx,stopped).await;let _=done.send(true);});
        }else if let Some(r)=&s.running{
            if r.session!=session || r.id!=p.id{return Ok(())}
            if p.r#type=="module_close"{let _=r.cancel.send(true);}else if r.input.try_send(p.payload).is_err(){let _=r.cancel.send(true);}
        }
        Ok(())
    }
    pub async fn stop(&self)->Result<(),String>{let done={let s=self.inner.lock().unwrap();s.running.as_ref().map(|r|{let _=r.cancel.send(true);r.done.clone()})};if let Some(mut done)=done{tokio::time::timeout(Duration::from_secs(5),async{while !*done.borrow(){if done.changed().await.is_err(){break}}}).await.map_err(|_|"手柄组件仍在退出，请稍后重试")?;}Ok(())}
    async fn worker(self:&Arc<Self>,session:String,id:String,output:mpsc::Sender<Message>,mut input:mpsc::Receiver<String>,mut cancel:watch::Receiver<bool>){
        let mut spawned=None;
        let result:Result<(),String>=async {
            let hub=self.clone();tokio::task::spawn_blocking(move||hub.verify_installed()).await.map_err(|_|"组件校验失败")??;
            if *cancel.borrow(){return Ok(())}
            let mut command=Command::new(self.executable());command.arg("--stdio-v1").stdin(std::process::Stdio::piped()).stdout(std::process::Stdio::piped()).stderr(std::process::Stdio::null()).kill_on_drop(true);
            #[cfg(windows)] command.creation_flags(0x08000000);
            spawned=Some(command.spawn().map_err(|_|"手柄组件无法启动")?);
            let child=spawned.as_mut().unwrap();
            let mut writer=child.stdin.take().ok_or("手柄输入管道不可用")?;
            let stdout=child.stdout.take().ok_or("手柄状态管道不可用")?;

            // A bounded first status. Never let a malformed helper allocate an unbounded line.
            let mut reader=BufReader::new(stdout);let mut pending=Vec::new();
            let line=tokio::select! {biased;_=cancel.changed()=>{let _=child.kill().await;return Ok(())},r=tokio::time::timeout(Duration::from_secs(8),bounded_line(&mut reader,&mut pending))=>{r.map_err(|_|"手柄启动超时")??}};
            let status:serde_json::Value=serde_json::from_str(&line).map_err(|_|"手柄状态无效")?;
            if status["phase"]!="ready"{return Err(status["detail"].as_str().unwrap_or("手柄未就绪").chars().take(150).collect())}
            {let mut s=self.inner.lock().unwrap();if *cancel.borrow(){return Ok(())}s.phase="ready".into();s.detail="手机手柄已连接".into();}
            output.try_send(state(&id,"ready","手机手柄已连接")).map_err(|_|"手柄状态通道繁忙")?;
            loop{tokio::select!{biased;
                reply=bounded_line(&mut reader,&mut pending)=>{let reply=reply?;output.try_send(Message::Text(serde_json::json!({"v":1,"type":"module_reply","module":MODULE,"id":id,"payload":reply}).to_string().into())).map_err(|_|"组件回执通道繁忙")?;},
                _=cancel.changed()=>{drop(writer);let _=tokio::time::timeout(Duration::from_millis(800),child.wait()).await;let _=child.kill().await;return Ok(())},
                result=child.wait()=>{let _=result;return Err("手柄组件已停止，请重新开始".into())},
                value=input.recv()=>{let Some(mut value)=value else{return Ok(())};value.push('\n');tokio::time::timeout(Duration::from_millis(100),writer.write_all(value.as_bytes())).await.map_err(|_|"手柄输入超时")?.map_err(|_|"手柄输入失败")?;}
            }}
        }.await;
        if let Some(child)=spawned.as_mut(){let _=child.kill().await;let _=child.wait().await;}
        let(phase,detail)=match result{Ok(())=>("stopped","手柄已停止".into()),Err(e)=>("failed",e)};
        let mut s=self.inner.lock().unwrap();if s.running.as_ref().is_some_and(|r|r.session==session && r.id==id){s.running=None;s.phase=phase.into();s.detail=detail.clone();let _=output.try_send(state(&id,phase,&detail));}
    }
}
fn hello(installed:bool)->Message{Message::Text(serde_json::json!({"v":1,"type":"module_hello","module":MODULE,"available":if installed{"true"}else{"false"}}).to_string().into())}
fn state(id:&str,phase:&str,detail:&str)->Message{Message::Text(serde_json::json!({"v":1,"type":"module_state","module":MODULE,"id":id,"phase":phase,"detail":detail}).to_string().into())}
#[cfg(test)]mod tests{use super::*;#[test]fn opaque_contract_rejects_extra_paths_newlines_and_wrong_ids(){let s=r#"{"v":1,"type":"module_input","module":"gamepad","id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","payload":"{}"}"#;assert!(parse(s).is_ok());assert!(parse(&s.replace("{}","x\\ny")).is_err());assert!(parse(&s.replace("gamepad","other")).is_err());assert!(parse(&s.replace("\"v\":1","\"v\":1,\"path\":\"x\"")).is_err());}}

#[cfg(test)]mod shared_vectors{
    #[test]fn kotlin_rust_vectors_match(){let v:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/optional-module-v1.json")).unwrap();for row in v["vectors"].as_array().unwrap(){assert_eq!(row["valid"].as_bool().unwrap(),super::parse(row["text"].as_str().unwrap()).is_ok(),"{}",row["text"]);}}
}
