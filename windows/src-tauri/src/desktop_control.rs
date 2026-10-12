//! Shared desktop commands. Transport and UI call the same service, never its storage.
use crate::session::{SessionService, Snapshot};
use serde::Deserialize;
use serde_json::Value;
use std::sync::Arc;
pub type Sessions = Arc<tokio::sync::Mutex<SessionService>>;

#[derive(Debug)]
pub enum Command { Status, ChatStatus, Wifi(Channel), Bluetooth(Channel), Stop, ChatSend(ChatMessage) }
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Channel { pub enabled: bool, pub ip: Option<String> }
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct ChatMessage { pub device: String, pub text: String }

pub async fn wifi(state:&Sessions, enabled:bool, ip:Option<String>)->Result<Snapshot,String> {
    let mut service=state.lock().await;
    if !enabled { service.remember_channels(Some(false),None,None)?; return Ok(service.stop_wifi().await); }
    let current=service.snapshot();
    if let Some(address)=&ip {if address!="127.0.0.1" && !current.addresses.contains(address){return Err("请选择本机局域网 IPv4 地址".into());}}
    if current.wifi_running { return Ok(current); }
    let address=ip.or_else(||current.addresses.first().cloned())
        .ok_or("Wi-Fi 无可用地址")?;
    service.remember_channels(Some(true),None,Some(address.clone()))?;
    service.start(address).await
}
pub async fn bluetooth(state:&Sessions,enabled:bool)->Result<Snapshot,String> {
    let mut service=state.lock().await;
    if !enabled {service.remember_channels(None,Some(false),None)?;return Ok(service.stop_bluetooth().await);}
    if service.snapshot().bluetooth_running{return Ok(service.snapshot());}
    // start_bluetooth enforces the isolated-instance hardware restriction.
    service.remember_channels(None,Some(true),None)?;
    service.start_bluetooth().await
}
pub async fn stop(state:&Sessions)->Result<Snapshot,String> {
    let mut service=state.lock().await;service.remember_channels(Some(false),Some(false),None)?;Ok(service.stop().await)
}
fn public_status(snapshot:Snapshot)->Result<Value,String> {
    let mut value=serde_json::to_value(snapshot).map_err(|_|"连接状态编码失败")?;
    if let Some(devices)=value["devices"].as_array_mut(){for device in devices {if let Some(object)=device.as_object_mut(){object.remove("public_key");}}}
    Ok(value)
}
pub async fn execute(state:&Sessions,command:Command)->Result<Value,String> {
    match command {
        Command::Status=>public_status(state.lock().await.snapshot()),
        Command::Wifi(channel)=>public_status(wifi(state,channel.enabled,channel.ip).await?),
        Command::Bluetooth(channel)=>{if channel.ip.is_some(){return Err("蓝牙通道不接受IP".into())};public_status(bluetooth(state,channel.enabled).await?)},
        Command::Stop=>public_status(stop(state).await?),
        Command::ChatStatus=>{
            let mut rows=state.lock().await.chat.snapshot();rows.sort_by_key(|row|row.received_at);
            let skip=rows.len().saturating_sub(200);
            serde_json::to_value(&rows[skip..]).map_err(|_|"聊天状态编码失败".into())
        },
        Command::ChatSend(message)=>{state.lock().await.chat.send(&message.device,message.text)?;Ok(serde_json::json!({"accepted":true}))},
    }
}
