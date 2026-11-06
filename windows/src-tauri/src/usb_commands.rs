//! Shared, strictly bounded Tauri/API entry points for USB data connections.
use serde::Deserialize;
use serde_json::Value;
use std::sync::Arc;
use tauri::Manager;
#[derive(Debug)]pub enum Command {Status,Prepare,Refresh,Start(Target),Stop,Qr}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct Target {pub serial:String}
#[derive(Deserialize)]#[serde(deny_unknown_fields)]struct Empty {}
pub fn route(method:&str,path:&str,body:&[u8])->Result<Command,u16>{
    if method=="GET" && path=="/v1/usb"{return Ok(Command::Status)}
    if method!="POST"{return Err(404)}
    if path=="/v1/usb/start"{return serde_json::from_slice(body).map(Command::Start).map_err(|_|400)}
    let _:Empty=serde_json::from_slice(body).map_err(|_|400u16)?;
    Ok(match path{"/v1/usb/prepare"=>Command::Prepare,"/v1/usb/refresh"=>Command::Refresh,"/v1/usb/stop"=>Command::Stop,"/v1/usb/qr"=>Command::Qr,_=>return Err(404)})
}
pub async fn execute(app:tauri::AppHandle,command:Command)->Result<Value,String>{
    let hub=app.state::<Arc<crate::usb_connection::Hub>>().inner().clone();
    let snapshot=match command {
        Command::Status=>hub.snapshot(),
        Command::Prepare=>hub.action("prepare","").await?,
        Command::Refresh=>hub.action("refresh","").await?,
        Command::Start(c)=>hub.action("start",&c.serial).await?,
        Command::Stop=>hub.action("stop","").await?,
        Command::Qr=>{
            if hub.snapshot().phase!="active"{return Err("请先连接 USB 设备".into())}
            let sessions=app.state::<crate::desktop_control::Sessions>().inner().clone();
            let qr=sessions.lock().await.usb_qr()?;
            return serde_json::to_value(qr).map_err(|_|"USB 二维码编码失败".into())
        }
    };
    serde_json::to_value(snapshot).map_err(|_|"USB 状态编码失败".into())
}
#[tauri::command]pub async fn usb_status(app:tauri::AppHandle)->Result<Value,String>{execute(app,Command::Status).await}
#[tauri::command]pub async fn usb_action(action:String,serial:Option<String>,app:tauri::AppHandle)->Result<Value,String>{
    let c=match action.as_str(){"prepare"=>Command::Prepare,"refresh"=>Command::Refresh,"start"=>Command::Start(Target{serial:serial.ok_or("缺少 USB 设备")?}),"stop"=>Command::Stop,"qr"=>Command::Qr,_=>return Err("USB 操作无效".into())};
    execute(app,c).await
}
#[cfg(test)]mod tests {
    use super::*;
    #[test]fn strict_usb_api(){
        assert!(matches!(route("GET","/v1/usb",b""),Ok(Command::Status)));
        assert!(matches!(route("POST","/v1/usb/start",br#"{"serial":"emulator-5580"}"#),Ok(Command::Start(_))));
        for (path,body) in [("/v1/usb/shell",b"{}".as_slice()),("/v1/usb/start",br#"{"serial":"x","port":123}"#),("/v1/usb/stop",br#"{"all":true}"#)]{assert!(route("POST",path,body).is_err())}
    }
}
