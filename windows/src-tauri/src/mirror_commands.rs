//! Tauri and loopback API composition. No second mirror state, raw file/intent remote execution.
use crate::{desktop_control::Sessions,mirror_protocol::Input};
use serde::Deserialize;
use serde_json::{Value,json};
use std::{path::PathBuf,sync::Arc,time::{Duration,Instant}};
use tauri::Manager;

#[derive(Debug)]pub enum Command {Status,Input(Input),Release(Id),Volume(Volume),Files(Files),Cancel(Cancel),Deliver(Deliver),Drag(Drag)}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Id {pub id:String}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Volume {pub id:String,pub value:u8}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Files {pub id:String,pub paths:Vec<String>,pub mode:String,pub editor:u32}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Deliver {pub id:String,pub transfer:String,pub mode:String,pub editor:u32}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Drag {pub id:String,pub file:String}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Cancel {pub id:String,pub batch:String}
fn decode<T:serde::de::DeserializeOwned>(body:&[u8])->Result<T,u16>{serde_json::from_slice(body).map_err(|_|400)}
pub fn route(method:&str,path:&str,body:&[u8])->Result<Command,u16>{Ok(match(method,path){
    ("GET","/v1/mirror")=>Command::Status,
    ("POST","/v1/mirror/input")=>Command::Input(decode(body)?),
    ("POST","/v1/mirror/release")=>Command::Release(decode(body)?),
    ("PUT","/v1/mirror/volume")=>Command::Volume(decode(body)?),
    ("POST","/v1/mirror/files")=>Command::Files(decode(body)?),
    ("POST","/v1/mirror/cancel-files")=>Command::Cancel(decode(body)?),
    ("POST","/v1/mirror/deliver")=>Command::Deliver(decode(body)?),
    ("POST","/v1/mirror/drag")=>Command::Drag(decode(body)?),_=>return Err(404),
})}
fn authorized(window:&tauri::WebviewWindow,id:&str)->Result<(),String>{if window.label()==format!("video-{id}"){Ok(())}else{Err("仅允许本次镜像窗口".into())}}
pub async fn status(state:&Sessions)->Result<Value,String>{let (hub,files)={let s=state.lock().await;(s.mirror.clone(),s.files.clone())};let row=hub.snapshot();let transfer=files.snapshot().tasks.into_iter().find(|t|hub.owns_transfer(&row.id,&t.id));let mut v=serde_json::to_value(row).map_err(|_|"镜像状态编码失败")?;v["transfer"]=json!(transfer);Ok(v)}
async fn send_files(state:&Sessions,c:Files,batch:&str)->Result<Value,String>{
    if c.paths.is_empty()||c.paths.len()>20 || !["content","share","save"].contains(&c.mode.as_str()) || (c.mode=="content")!=(c.editor>0){return Err("每次最多拖入20个文件，请选择交付方式".into())}
    let paths:Vec<PathBuf>=c.paths.iter().map(PathBuf::from).collect();
    for p in &paths {crate::runtime_config::reject_links(p)?;if !p.is_absolute()||!p.is_file()||std::fs::metadata(p).map_err(|_|"文件不可读")?.len()>crate::transfer_protocol::MAX_FILE{return Err(format!("请选择不超过 {} 的普通文件", crate::transfer_protocol::MAX_FILE_LABEL))}}
    let (hub,files)={let s=state.lock().await;(s.mirror.clone(),s.files.clone())};let (device,_,_)=hub.context(&c.id)?;let mut completed=Vec::new();let mut delivery_detail=String::new();
    for path in paths {
        if !hub.batch_live(&c.id,batch){return Err("文件批次已结束".into())}
        let mut progress=files.subscribe();let name=path.file_name().unwrap_or_default().to_string_lossy().into_owned();
        let f=files.clone();let d=device.clone();let handle=tokio::task::spawn_blocking(move||f.send_tracked(&d,path)).await.map_err(|_|"文件发送未开始")??;
        hub.mark_outgoing(&c.id,&handle.id)?;hub.batch_update(&c.id,batch,completed.len(),format!("正在发送 {name}"),true);
        let deadline=Instant::now()+Duration::from_secs(7200);
        loop {
            if !hub.batch_live(&c.id,batch)||Instant::now()>deadline {return Err("镜像已结束或传输超时，剩余文件未发送".into())}
            let row=match tokio::time::timeout(Duration::from_millis(200),progress.recv()).await {Ok(Ok(p))=>Some(p),_=>files.snapshot().tasks.into_iter().find(|p|p.device_id==device&&p.id==handle.id)};
            let Some(row)=row.filter(|p|p.device_id==device&&p.direction=="send"&&p.id==handle.id)else{continue};
            if row.phase=="completed" {hub.deliver_batch(&c.id,&row.id,if c.mode=="share"{"save"}else{&c.mode},c.editor,batch)?;delivery_detail=wait_delivery(&hub,&c.id,batch,&row.id).await?;completed.push(row.id);hub.batch_update(&c.id,batch,completed.len(),"文件已接收".into(),true);break}
            if ["failed","cancelled","rejected"].contains(&row.phase.as_str()){return Err(row.detail)}
        }
    }
    if c.mode=="share" {hub.deliver_group(&c.id,batch,&completed)?;delivery_detail=wait_delivery(&hub,&c.id,batch,batch).await?;}
    Ok(json!({"transfers":completed,"detail":delivery_detail}))
}
async fn wait_delivery(hub:&crate::mirror::Hub,id:&str,batch:&str,key:&str)->Result<String,String>{let deadline=Instant::now()+Duration::from_secs(15);loop {if !hub.batch_live(id,batch){return Err("批次已取消，已接收文件保留".into())}if let Some((ok,detail))=hub.delivery(id,key)?{return if ok{Ok(detail)}else{Err(detail)}}if Instant::now()>deadline{return Err("手机交付未确认，已接收文件保留".into())}tokio::time::sleep(Duration::from_millis(50)).await}}
pub async fn drag(app:tauri::AppHandle,state:&Sessions,c:Drag)->Result<Value,String>{
    let hub=state.lock().await.mirror.clone();let (_,binding,_)=hub.context(&c.id)?;let path=hub.drag_path(&c.id,&c.file)?;
    let window=app.get_webview_window(&format!("video-{}",c.id)).ok_or("镜像窗口已关闭")?;let hwnd=window.hwnd().map_err(|_|"镜像窗口不可用")?.0 as isize;
    let live:Arc<dyn Fn()->bool+Send+Sync>=Arc::new(move||hub.context(&c.id).is_ok_and(|(_,b,_)|b==binding));
    let (send,receive)=tokio::sync::oneshot::channel();app.run_on_main_thread(move||{let result=crate::mirror_drag::copy_drag(windows::Win32::Foundation::HWND(hwnd as *mut _),&path,live);let _=send.send(result);}).map_err(|_|"无法开始文件拖放")?;
    let copied=receive.await.map_err(|_|"原生拖放已结束")??;Ok(json!({"copied":copied}))
}
pub async fn execute(state:&Sessions,c:Command)->Result<Value,String>{match c {
    Command::Status=>status(state).await,
    Command::Input(c)=>{let hub=state.lock().await.mirror.clone();Ok(json!({"sequence":hub.input(c)?}))},
    Command::Release(c)=>{state.lock().await.mirror.release(&c.id)?;Ok(json!({"accepted":true}))},
    Command::Volume(c)=>{state.lock().await.mirror.volume(&c.id,c.value)?;Ok(json!({"accepted":true}))},
    Command::Files(c)=>{
        if c.paths.is_empty()||c.paths.len()>20||c.paths.iter().any(|p|p.is_empty()||p.len()>4096||p.chars().any(char::is_control))||!["content","share","save"].contains(&c.mode.as_str())||(c.mode=="content")!=(c.editor>0){return Err("拖入文件或交付方式无效".into())}
        let hub=state.lock().await.mirror.clone();let batch=hub.begin_batch(&c.id,c.paths.len())?;let id=c.id.clone();let task_batch=batch.clone();let state=state.clone();
        tokio::spawn(async move{let result=send_files(&state,c,&task_batch).await;let done=hub.snapshot().batch.done;hub.batch_update(&id,&task_batch,done,match result{Ok(value)=>value["detail"].as_str().unwrap_or("文件已保存").into(),Err(error)=>error},false);});
        Ok(json!({"accepted":true,"batch":batch}))
    },
    Command::Cancel(c)=>{state.lock().await.mirror.cancel_batch(&c.id,&c.batch)?;Ok(json!({"accepted":true}))},
    Command::Deliver(c)=>{state.lock().await.mirror.deliver(&c.id,&c.transfer,&c.mode,c.editor)?;Ok(json!({"accepted":true}))},
    Command::Drag(_)=>Err("原生拖放需要镜像窗口".into()),
}}
#[tauri::command]pub async fn mirror_status(state:tauri::State<'_,Sessions>)->Result<Value,String>{status(&state).await}
#[tauri::command]pub async fn mirror_input(request:Input,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<Value,String>{authorized(&window,&request.id)?;execute(&state,Command::Input(request)).await}
#[tauri::command]pub async fn mirror_release(id:String,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<Value,String>{authorized(&window,&id)?;execute(&state,Command::Release(Id{id})).await}
#[tauri::command]pub async fn mirror_volume(id:String,value:u8,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<Value,String>{authorized(&window,&id)?;execute(&state,Command::Volume(Volume{id,value})).await}
#[tauri::command]pub async fn mirror_presented(id:String,generation:u32,time_us:u64,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<(),String>{authorized(&window,&id)?;state.lock().await.mirror.presented(&id,generation,time_us)}
#[tauri::command]pub async fn mirror_files(request:Files,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<Value,String>{authorized(&window,&request.id)?;execute(&state,Command::Files(request)).await}
#[tauri::command]pub async fn mirror_cancel_files(id:String,batch:String,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<Value,String>{authorized(&window,&id)?;execute(&state,Command::Cancel(Cancel{id,batch})).await}
#[tauri::command]pub async fn mirror_deliver(request:Deliver,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<Value,String>{authorized(&window,&request.id)?;execute(&state,Command::Deliver(request)).await}
#[tauri::command]pub async fn mirror_drag(id:String,file:String,window:tauri::WebviewWindow,app:tauri::AppHandle,state:tauri::State<'_,Sessions>)->Result<Value,String>{authorized(&window,&id)?;drag(app,&state,Drag{id,file}).await}
