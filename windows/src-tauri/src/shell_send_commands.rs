//! Strict API/Tauri adapters; the batch and transfer services own all mutable state.
use serde::Deserialize;
use serde_json::{json,Value};
use std::sync::Arc;
use tauri::Manager;
#[derive(Debug)]pub enum Command{Status,Enqueue(Paths),Send(Send),Cancel(Id),Dismiss(Id),Configure(Configuration)}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Paths{pub paths:Vec<String>}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Send{pub id:String,pub device:String}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Id{pub id:String}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Configuration{pub enabled:bool}
fn decode<T:serde::de::DeserializeOwned>(body:&[u8])->Result<T,u16>{serde_json::from_slice(body).map_err(|_|400)}
pub fn route(method:&str,path:&str,body:&[u8])->Result<Command,u16>{Ok(match(method,path){
    ("GET","/v1/shell-send")=>Command::Status,
    ("POST","/v1/shell-send")=>Command::Enqueue(decode(body)?),
    ("POST","/v1/shell-send/send")=>Command::Send(decode(body)?),
    ("POST","/v1/shell-send/cancel")=>Command::Cancel(decode(body)?),
    ("POST","/v1/shell-send/dismiss")=>Command::Dismiss(decode(body)?),
    ("PUT","/v1/shell-send/configuration")=>Command::Configure(decode(body)?),_=>return Err(404),
})}
pub fn snapshot(app:&tauri::AppHandle)->Value{json!({"configuration":app.state::<Arc<crate::shell_registration::Registration>>().snapshot(),"batch":app.state::<Arc<crate::shell_send::Hub>>().snapshot()})}
pub async fn execute(app:tauri::AppHandle,c:Command)->Result<Value,String>{
    let hub=app.state::<Arc<crate::shell_send::Hub>>().inner().clone();
    match c{
        Command::Status=>Ok(snapshot(&app)),
        Command::Enqueue(c)=>{let row=tokio::task::spawn_blocking(move||hub.enqueue(c.paths)).await.map_err(|_|"文件选择未转交")??;if let Some(w)=app.get_webview_window("main"){let _=w.unminimize();let _=w.show();let _=w.set_focus();}Ok(json!({"accepted":true,"id":row.id}))},
        Command::Send(c)=>{let files=app.state::<crate::Sessions>().lock().await.files.clone();tokio::task::spawn_blocking(move||hub.send(c.id,c.device,files)).await.map_err(|_|"文件确认未开始")??;Ok(json!({"accepted":true}))},
        Command::Cancel(c)=>{hub.cancel(&c.id)?;Ok(json!({"accepted":true}))},
        Command::Dismiss(c)=>{hub.dismiss(&c.id)?;Ok(json!({"accepted":true}))},
        Command::Configure(c)=>{let registration=app.state::<Arc<crate::shell_registration::Registration>>().inner().clone();let config=tokio::task::spawn_blocking(move||registration.configure(c.enabled)).await.map_err(|_|"右键菜单设置失败")??;Ok(json!(config))},
    }
}
#[tauri::command]pub async fn shell_send_status(app:tauri::AppHandle)->Value{snapshot(&app)}
#[tauri::command]pub async fn shell_send_confirm(id:String,device:String,app:tauri::AppHandle)->Result<Value,String>{execute(app,Command::Send(Send{id,device})).await}
#[tauri::command]pub async fn shell_send_cancel(id:String,app:tauri::AppHandle)->Result<Value,String>{execute(app,Command::Cancel(Id{id})).await}
#[tauri::command]pub async fn shell_send_dismiss(id:String,app:tauri::AppHandle)->Result<Value,String>{execute(app,Command::Dismiss(Id{id})).await}
#[tauri::command]pub async fn shell_send_configure(enabled:bool,app:tauri::AppHandle)->Result<Value,String>{execute(app,Command::Configure(Configuration{enabled})).await}
#[cfg(test)]mod tests{use super::*;#[test]fn strict_routes(){assert!(matches!(route("GET","/v1/shell-send",b""),Ok(Command::Status)));for body in [br#"{"paths":[],"device":"x"}"#.as_slice(),br#"{"paths":"file"}"#,br#"{}"#]{assert!(route("POST","/v1/shell-send",body).is_err())}assert!(route("POST","/v1/shell-send/send",br#"{"id":"a","device":"b","force":true}"#).is_err());assert!(route("PUT","/v1/shell-send/configuration",br#"{"enabled":true,"registry":"other"}"#).is_err());assert!(route("GET","/v1/shell-send/unknown",b"").is_err());}}
