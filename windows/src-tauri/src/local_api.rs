//! Bounded loopback HTTP adapter. It has no access to trust, UI or session internals.
use crate::desktop_control::Command;
use base64::{engine::general_purpose::STANDARD, Engine};
use futures_util::future::BoxFuture;
use serde_json::{json,Value};
use std::{collections::BTreeMap,net::Ipv4Addr,path::PathBuf,sync::Arc,time::Duration};
use tokio::{io::{AsyncReadExt,AsyncWriteExt},net::{TcpListener,TcpStream},sync::watch,task::{JoinHandle,JoinSet},time::timeout};
use zeroize::Zeroizing;
pub type Handler = Arc<dyn Fn(Command)->BoxFuture<'static,Result<Value,String>> + Send + Sync>;
const HEADER_LIMIT:usize=8192;
const BODY_LIMIT:usize=16384;
const IO_LIMIT:Duration=Duration::from_secs(3);

pub struct Server { cancel:watch::Sender<bool>, task:Option<JoinHandle<()>> }
impl Server {
    pub async fn start(dir:PathBuf,handler:Handler)->Result<Self,String> {
        let path=dir.join("local-api.json");
        crate::runtime_config::reject_links(&path)?;
        crate::runtime_config::reject_links(&path.with_extension("pending"))?;
        std::fs::create_dir_all(&dir).map_err(|_|"无法创建API目录")?;
        let listener=TcpListener::bind((Ipv4Addr::LOCALHOST,0)).await.map_err(|_|"无法启动本机API")?;
        let port=listener.local_addr().map_err(|_|"无法读取API端口")?.port();
        let mut random=Zeroizing::new([0u8;32]);getrandom::fill(&mut *random).map_err(|_|"API随机数不可用")?;
        let token=Arc::new(Zeroizing::new(random.iter().map(|b|format!("{b:02x}")).collect::<String>()));
        let descriptor=json!({"version":1,"pid":std::process::id(),"base_url":format!("http://127.0.0.1:{port}"),"token_dpapi":STANDARD.encode(crate::protected_storage::protect(token.as_bytes())?)});
        crate::trust::atomic_write(&path,&serde_json::to_vec(&descriptor).map_err(|_|"API清单编码失败")?)?;
        let guard=Manifest {path,pid:std::process::id(),port};
        let (cancel,receiver)=watch::channel(false);
        let task=tokio::spawn(serve(listener,token,handler,receiver,guard));
        Ok(Self{cancel,task:Some(task)})
    }
    pub async fn stop(mut self){let _=self.cancel.send(true);if let Some(task)=self.task.take(){let _=task.await;}}
}
impl Drop for Server {fn drop(&mut self){let _=self.cancel.send(true);}}
struct Manifest {path:PathBuf,pid:u32,port:u16}
impl Drop for Manifest {
    fn drop(&mut self){
        if let Ok(raw)=std::fs::read(&self.path){if let Ok(value)=serde_json::from_slice::<Value>(&raw){
            if value["pid"]==self.pid && value["base_url"]==format!("http://127.0.0.1:{}",self.port){let _=std::fs::remove_file(&self.path);}
        }}
    }
}
async fn serve(listener:TcpListener,token:Arc<Zeroizing<String>>,handler:Handler,mut cancel:watch::Receiver<bool>,_manifest:Manifest){
    let port=listener.local_addr().unwrap().port();let mut jobs=JoinSet::new();
    loop {tokio::select! {
        biased;
        _=cancel.changed()=>break,
        Some(_)=jobs.join_next(),if !jobs.is_empty()=>{},
        peer=listener.accept()=>match peer {
            Ok((stream,address))=>{
                if address.ip()!=Ipv4Addr::LOCALHOST || jobs.len()>=8 {drop(stream);continue;}
                let token=token.clone();let handler=handler.clone();let receiver=cancel.clone();
                jobs.spawn(async move{let _=connection(stream,port,&token,handler,receiver).await;});
            },
            Err(_)=>break,
        }
    }}
    // Cancel pending input, but drain dispatched operations: their blocking native
    // workers must finish kill/wait/join before API shutdown can return.
    drop(listener);while jobs.join_next().await.is_some(){}
}
struct Request {method:String,path:String,headers:BTreeMap<String,String>,length:usize}
#[derive(serde::Deserialize)]
#[serde(deny_unknown_fields)]
struct EmptyRequest {}
fn parse_header(raw:&[u8])->Result<Request,u16>{
    let text=std::str::from_utf8(raw).map_err(|_|400u16)?;
    let mut lines=text.split("\r\n");let first:Vec<_>=lines.next().unwrap_or("").split(' ').collect();
    if first.len()!=3 || first[2]!="HTTP/1.1" || !["GET","PUT","POST"].contains(&first[0]) || !first[1].starts_with("/v1/") || first[1].contains(['?','#','%']) {return Err(400)}
    let mut headers=BTreeMap::new();
    for line in lines {
        if line.is_empty(){continue;}
        let (name,value)=line.split_once(':').ok_or(400u16)?;
        if name.is_empty() || !name.bytes().all(|c|c.is_ascii_alphanumeric() || c==b'-') || value.bytes().any(|c|c<32 && c!=b'\t' || c==127){return Err(400)}
        if headers.insert(name.to_ascii_lowercase(),value.trim().to_owned()).is_some(){return Err(400)}
    }
    if headers.contains_key("transfer-encoding") || headers.contains_key("expect"){return Err(400)}
    let length=match headers.get("content-length") {
        Some(value) if !value.is_empty() && value.bytes().all(|c|c.is_ascii_digit())=>value.parse::<usize>().map_err(|_|413u16)?,
        Some(_)=>return Err(400),None=>0,
    };
    if length>BODY_LIMIT{return Err(413)}
    if first[0]=="GET" && length!=0{return Err(400)}
    if first[0]!="GET" && (length==0 || headers.get("content-type").map(String::as_str)!=Some("application/json")){return Err(400)}
    Ok(Request{method:first[0].into(),path:first[1].into(),headers,length})
}
fn authorize(request:&Request,port:u16,token:&str)->Result<(),u16>{
    if request.headers.contains_key("origin") || request.headers.get("host")!=Some(&format!("127.0.0.1:{port}")){return Err(403)}
    let expected=Zeroizing::new(format!("Bearer {token}"));
    let actual=request.headers.get("authorization").ok_or(401u16)?;
    let key=ring::hmac::Key::new(ring::hmac::HMAC_SHA256,token.as_bytes());
    let tag=ring::hmac::sign(&key,expected.as_bytes());
    ring::hmac::verify(&key,actual.as_bytes(),tag.as_ref()).map_err(|_|401u16)
}
fn route(request:&Request,body:&[u8])->Result<Command,u16>{
    match (request.method.as_str(),request.path.as_str()){
        ("GET","/v1/firewall")=>Ok(Command::FirewallStatus),
        ("POST","/v1/firewall/allow")=>serde_json::from_slice::<serde_json::Map<String,Value>>(body).map_err(|_|400).and_then(|value|if value.is_empty(){Ok(Command::FirewallAllow)}else{Err(400)}),
        ("GET","/v1/reverse-desktop")=>Ok(Command::ReverseDesktopStatus),
        ("POST","/v1/reverse-desktop/stop")=>{let c:crate::desktop_control::AudioStop=serde_json::from_slice(body).map_err(|_|400u16)?;if !crate::audio_share::valid_id(&c.id){return Err(400)}Ok(Command::ReverseDesktopStop(c))},
        ("GET","/v1/status")=>Ok(Command::Status),
        ("PUT","/v1/connection/transport")=>serde_json::from_slice(body).map(Command::SelectTransport).map_err(|_|400),
        ("GET","/v1/ui/notification-center")=>Ok(Command::NotificationCenterStatus),
        ("POST","/v1/ui/notification-center")=>serde_json::from_slice(body).map(Command::NotificationCenter).map_err(|_|400),
        ("GET","/v1/update")=>Ok(Command::UpdateStatus),
        ("PUT","/v1/update/configuration")=>serde_json::from_slice(body).map(Command::UpdateConfigure).map_err(|_|400),
        ("POST","/v1/update/check")=>serde_json::from_slice::<EmptyRequest>(body).map(|_|Command::UpdateCheck).map_err(|_|400),
        ("POST","/v1/update/install")=>{
            let command:crate::desktop_control::UpdateInstall=serde_json::from_slice(body).map_err(|_|400u16)?;
            if !crate::update_delta::version(&command.version){return Err(400)}
            Ok(Command::UpdateInstall(command))
        },
        ("GET","/v1/notifications")=>Ok(Command::NotificationStatus),
        ("GET","/v1/calls")=>Ok(Command::CallStatus),
        ("POST","/v1/calls/action")=>serde_json::from_slice(body).map(Command::CallAction).map_err(|_|400),
        ("PUT","/v1/notifications/configuration")=>serde_json::from_slice(body).map(Command::NotificationConfigure).map_err(|_|400),
        ("POST","/v1/notifications/action")=>serde_json::from_slice(body).map(Command::NotificationAction).map_err(|_|400),
        ("GET","/v1/chat")=>Ok(Command::ChatStatus),
        ("POST","/v1/pc/invite")=>serde_json::from_slice::<serde_json::Map<String,Value>>(body).map_err(|_|400).and_then(|m|if m.is_empty(){Ok(Command::PcInvite)}else{Err(400)}),
        ("POST","/v1/pc/connect")=>serde_json::from_slice(body).map(Command::PcConnect).map_err(|_|400),
        ("GET","/v1/chat/shared")=>Ok(Command::SharedChatStatus),
        ("POST","/v1/chat/shared/file")=>{
            let file:crate::desktop_control::SharedChatFile=serde_json::from_slice(body).map_err(|_|400u16)?;
            if file.path.is_empty() || file.path.len()>4096 || file.path.chars().any(char::is_control){return Err(400);}
            Ok(Command::SharedChatFile(file))
        },
        ("POST","/v1/chat/shared")=>serde_json::from_slice(body).map(Command::SharedChatSend).map_err(|_|400),
        ("PUT","/v1/channels/wifi")=>serde_json::from_slice(body).map(Command::Wifi).map_err(|_|400),
        ("PUT","/v1/channels/bluetooth")=>serde_json::from_slice(body).map(Command::Bluetooth).map_err(|_|400),
        ("POST","/v1/chat")=>serde_json::from_slice(body).map(Command::ChatSend).map_err(|_|400),
        ("POST","/v1/connection/stop")=>serde_json::from_slice::<EmptyRequest>(body).map(|_|Command::Stop).map_err(|_|400),
        ("GET","/v1/audio/group")=>Ok(Command::GroupAudio(None)),
        ("PUT","/v1/audio/group")=>serde_json::from_slice::<crate::group_audio_commands::Action>(body).ok().filter(|a|a.valid()).map(|a|Command::GroupAudio(Some(a))).ok_or(400),
        ("GET","/v1/audio/status")=>Ok(Command::AudioStatus),
        ("GET","/v1/audio/devices")=>Ok(Command::AudioDevices),
        ("PUT","/v1/audio/configuration")=>{
            let config:crate::desktop_control::AudioConfiguration=serde_json::from_slice(body).map_err(|_|400u16)?;
            if config.playback.len()>1024 || config.capture.len()>1024 {return Err(400)}
            Ok(Command::AudioConfigure(config))
        },
        ("PUT","/v1/audio/volume")=>{
            let volume:crate::desktop_control::AudioVolume=serde_json::from_slice(body).map_err(|_|400u16)?;
            if volume.value>100 {return Err(400)}
            Ok(Command::AudioVolume(volume))
        },
        ("POST","/v1/audio/stop")=>{
            let stop:crate::desktop_control::AudioStop=serde_json::from_slice(body).map_err(|_|400u16)?;
            if !crate::audio_share::valid_id(&stop.id) {return Err(400)}
            Ok(Command::AudioStop(stop))
        },
        _ if request.path.starts_with("/v1/usb")=>crate::usb_commands::route(&request.method,&request.path,body).map(Command::Usb),
        _ if request.path.starts_with("/v1/system-settings")=>crate::system_settings_commands::route(&request.method,&request.path,body).map(Command::SystemSettings),
        _ if request.path.starts_with("/v1/shell-send")=>crate::shell_send_commands::route(&request.method,&request.path,body).map(Command::ShellSend),
        _ if request.path.starts_with("/v1/mirror")=>crate::mirror_commands::route(&request.method,&request.path,body).map(Command::Mirror),
        _=>crate::desktop_operations::route(&request.method,&request.path,body).map(Command::Operations),
    }
}
async fn connection(mut stream:TcpStream,port:u16,token:&str,handler:Handler,mut cancel:watch::Receiver<bool>)->Result<(),()> {
    if *cancel.borrow(){return Ok(())}
    let result=tokio::select! {
      biased;
      _=cancel.changed()=>return Ok(()),
      result=timeout(IO_LIMIT,async {
        let mut header=Zeroizing::new(Vec::new());
        while !header.ends_with(b"\r\n\r\n") {
            if header.len()>=HEADER_LIMIT{return Err(431u16)}
            header.push(stream.read_u8().await.map_err(|_|400u16)?);
        }
        let request=parse_header(&header)?;authorize(&request,port,token)?;
        let mut body=Zeroizing::new(vec![0;request.length]);stream.read_exact(&mut body).await.map_err(|_|400u16)?;
        route(&request,&body)
      })=>result,
    };
    let (status,value)=match result {
        Ok(Ok(command))=>match timeout(Duration::from_secs(if matches!(&command,Command::FirewallAllow|Command::Operations(crate::desktop_operations::Command::ModuleAction(_))|Command::Operations(crate::desktop_operations::Command::GameAction(_))){150}else if matches!(&command,Command::Operations(crate::desktop_operations::Command::Thumbnail(_))){100}else{30}),handler(command)).await{
            Ok(Ok(value))=>(200,value),Ok(Err(message))=>(409,json!({"error":"operation_failed","message":message})),Err(_)=>(504,json!({"error":"operation_timeout"})),
        },
        Ok(Err(status))=>(status,json!({"error":"request_rejected"})),Err(_)=>(408,json!({"error":"request_timeout"})),
    };
    let body=serde_json::to_vec(&value).map_err(|_|())?;
    let reason=match status{200=>"OK",401=>"Unauthorized",403=>"Forbidden",404=>"Not Found",408=>"Request Timeout",409=>"Conflict",413=>"Content Too Large",431=>"Request Header Fields Too Large",504=>"Gateway Timeout",_=>"Bad Request"};
    let header=format!("HTTP/1.1 {status} {reason}\r\nContent-Type: application/json\r\nContent-Length: {}\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n\r\n",body.len());
    timeout(IO_LIMIT,async{stream.write_all(header.as_bytes()).await?;stream.write_all(&body).await?;stream.shutdown().await}).await.map_err(|_|())?.map_err(|_|())
}

#[cfg(test)]
#[path="local_api_tests.rs"]
mod tests;
