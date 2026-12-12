//! Shared desktop commands. Transport and UI call the same service, never its storage.
use crate::session::{SessionService, Snapshot};
use serde::Deserialize;
use serde_json::Value;
use std::sync::Arc;
pub type Sessions = Arc<tokio::sync::Mutex<SessionService>>;

#[derive(Debug)]
pub enum Command { PcInvite, PcConnect(crate::session::desktop_peer::Request), Usb(crate::usb_commands::Command),ReverseDesktopStatus,ReverseDesktopStop(AudioStop), SystemSettings(crate::system_settings_commands::Command), FirewallStatus,FirewallAllow, CallStatus,CallAction(CallAction),ShellSend(crate::shell_send_commands::Command), Mirror(crate::mirror_commands::Command), NotificationCenterStatus,NotificationCenter(NotificationCenter),UpdateStatus,UpdateConfigure(UpdateConfiguration),UpdateCheck,UpdateInstall(UpdateInstall),Operations(crate::desktop_operations::Command), NotificationStatus, NotificationConfigure(NotificationConfiguration), NotificationAction(NotificationAction), Status, ChatStatus, SharedChatStatus, SharedChatFile(SharedChatFile), SharedChatSend(SharedChatMessage), SelectTransport(TransportSelection), Wifi(Channel), Bluetooth(Channel), Stop, ChatSend(ChatMessage), GroupAudio(Option<crate::group_audio_commands::Action>), AudioStatus, AudioDevices, AudioConfigure(AudioConfiguration), AudioVolume(AudioVolume), AudioStop(AudioStop) }
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct NotificationCenter{pub action:CenterAction}
#[derive(Debug,Clone,Copy,Deserialize,serde::Serialize)]#[serde(rename_all="lowercase",try_from="String")]pub enum CenterAction{Open,Collapse,Hide}
impl TryFrom<String> for CenterAction{
    type Error=&'static str;
    fn try_from(value:String)->Result<Self,Self::Error>{match value.as_str(){"open"=>Ok(Self::Open),"collapse"=>Ok(Self::Collapse),"hide"=>Ok(Self::Hide),_=>Err("通知窗口操作无效")}}
}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct UpdateConfiguration{pub enabled:bool}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]pub struct UpdateInstall{pub version:String}
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Channel { pub enabled: bool, pub ip: Option<String> }
#[derive(Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct TransportSelection { pub transport: Transport, pub ip: Option<String> }
#[derive(Debug,Clone,Copy,Deserialize)]
#[serde(try_from="String")]
pub enum Transport { Wifi, Bluetooth }
impl TryFrom<String> for Transport {
    type Error=&'static str;
    fn try_from(value:String)->Result<Self,Self::Error>{match value.as_str(){"wifi"=>Ok(Self::Wifi),"bluetooth"=>Ok(Self::Bluetooth),_=>Err("连接方式无效")}}
}

/// Keep enabled listeners available; an authenticated peer performs the actual route change.
pub async fn select_transport(state:&Sessions,selection:TransportSelection)->Result<Snapshot,String> {
    let mut service=state.lock().await;
    let current=service.snapshot();
    match selection.transport {
        Transport::Wifi=>{
            let ip=selection.ip.or_else(||current.addresses.first().cloned()).ok_or("Wi-Fi 无可用地址")?;
            if ip!="127.0.0.1" && !current.addresses.contains(&ip){return Err("请选择本机局域网 IPv4 地址".into())}
            if !current.wifi_running {service.start(ip.clone()).await?;}
            service.remember_channels(Some(true),None,Some(ip))?;
            service.request_route("Wi-Fi")?;
            Ok(service.snapshot())
        },
        Transport::Bluetooth=>{
            if selection.ip.is_some(){return Err("蓝牙通道不接受IP".into())}
            if !current.bluetooth_running {service.start_bluetooth().await?;}
            service.remember_channels(None,Some(true),None)?;
            service.request_route("蓝牙")?;
            Ok(service.snapshot())
        },
    }
}
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct ChatMessage { pub device: String, pub text: String }
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct SharedChatFile { pub path: String }
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct SharedChatMessage { pub text: String }
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AudioConfiguration { pub playback: String, pub capture: String }
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AudioVolume { pub value: u8 }
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AudioStop { pub id: String }

#[derive(Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct NotificationConfiguration {pub device:String,pub enabled:bool}
#[derive(Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct NotificationAction {pub device:String,pub id:String,pub revision:String,pub action:String,pub text:String}
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]
pub struct CallAction {pub device:String,pub id:String,pub revision:String,pub action:String}
pub async fn notification_action(state:&Sessions,c:NotificationAction)->Result<String,String>{state.lock().await.notifications.action(&c.device,&c.id,&c.revision,&c.action,c.text)}

// Clone under the Sessions lock; native IO and Hub locking never hold that lock.
pub async fn audio_status(state:&Sessions)->Result<crate::audio_share::Snapshot,String>{
    let hub=state.lock().await.audio.clone();
    tokio::task::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"声音状态读取失败".into())
}
pub async fn audio_devices()->Result<Vec<crate::audio_bridge::Device>,String>{
    tokio::task::spawn_blocking(crate::audio_bridge::devices).await.map_err(|_|"声音设备读取失败")?
}
pub async fn audio_configure(state:&Sessions,playback:String,capture:String)->Result<crate::audio_share::Snapshot,String>{
    let hub=state.lock().await.audio.clone();
    tokio::task::spawn_blocking(move||{hub.configure(playback,capture)?;Ok(hub.snapshot())}).await.map_err(|_|"声音设备设置失败")?
}
pub async fn audio_volume(state:&Sessions,value:u8)->Result<crate::audio_share::Snapshot,String>{
    let hub=state.lock().await.audio.clone();
    tokio::task::spawn_blocking(move||{hub.volume(value)?;Ok(hub.snapshot())}).await.map_err(|_|"声音音量设置失败")?
}
pub async fn audio_stop(state:&Sessions,id:String)->Result<crate::audio_share::Snapshot,String>{
    let hub=state.lock().await.audio.clone();
    tokio::task::spawn_blocking(move||{hub.stop(&id)?;Ok(hub.snapshot())}).await.map_err(|_|"停止声音失败")?
}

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
        Command::FirewallStatus=>serde_json::to_value(crate::firewall::status().await?).map_err(|_|"防火墙状态编码失败".into()),
        Command::FirewallAllow=>Err("防火墙授权服务未附加".into()),
        Command::CallStatus=>Ok(state.lock().await.notifications.calls_snapshot()),
        Command::CallAction(c)=>Ok(serde_json::json!({"request":state.lock().await.notifications.call_action(&c.device,&c.id,&c.revision,&c.action)?})),
        Command::Usb(_)=>Err("USB 服务未附加".into()),
        Command::SystemSettings(_)=>Err("系统设置服务未附加".into()),
        Command::ShellSend(_)=>Err("右键发送服务未附加".into()),
        Command::UpdateStatus|Command::UpdateConfigure(_)|Command::UpdateCheck|Command::UpdateInstall(_)=>Err("更新服务未附加".into()),
        Command::NotificationCenterStatus|Command::NotificationCenter(_)=>Err("通知窗口未附加".into()),
        Command::Mirror(c)=>crate::mirror_commands::execute(state,c).await,
        Command::Operations(c)=>crate::desktop_operations::execute(state,c).await,
        Command::ReverseDesktopStatus=>serde_json::to_value(state.lock().await.reverse_desktop.snapshot()).map_err(|_|"电脑状态编码失败".into()),
        Command::ReverseDesktopStop(c)=>{let hub=state.lock().await.reverse_desktop.clone();hub.stop(&c.id)?;Ok(serde_json::json!({"accepted":true}))},
        Command::Status=>public_status(state.lock().await.snapshot()),
        Command::SelectTransport(selection)=>public_status(select_transport(state,selection).await?),
        Command::Wifi(channel)=>public_status(wifi(state,channel.enabled,channel.ip).await?),
        Command::Bluetooth(channel)=>{if channel.ip.is_some(){return Err("蓝牙通道不接受IP".into())};public_status(bluetooth(state,channel.enabled).await?)},
        Command::Stop=>public_status(stop(state).await?),
        Command::ChatStatus=>{
            let mut rows=state.lock().await.chat.snapshot();rows.sort_by_key(|row|row.received_at);
            let skip=rows.len().saturating_sub(200);
            serde_json::to_value(&rows[skip..]).map_err(|_|"聊天状态编码失败".into())
        },
        Command::NotificationStatus=>serde_json::to_value(state.lock().await.notifications.snapshot()).map_err(|_|"通知状态编码失败".into()),
        Command::NotificationConfigure(c)=>{state.lock().await.notification_permission(c.device,c.enabled)?;Ok(serde_json::json!({"accepted":true}))},
        Command::NotificationAction(c)=>Ok(serde_json::json!({"request":notification_action(state,c).await?})),
        Command::PcInvite => {
            let mut service=state.lock().await;
            let snapshot=service.snapshot();
            if !snapshot.wifi_running {return Err("请先开启 Wi-Fi 连接".into())}
            service.pc_invite()
        },
        Command::PcConnect(request)=>public_status(crate::session::desktop_peer::connect(state,request).await?),
        Command::SharedChatStatus => serde_json::to_value(state.lock().await.shared_chat()?).map_err(|_| "共享会话状态编码失败".into()),
        Command::SharedChatFile(file) => { let count=state.lock().await.send_shared_files(vec![file.path.into()])?; Ok(serde_json::json!({"recipients":count})) },
        Command::SharedChatSend(message) => { state.lock().await.send_shared_chat(&message.text)?; Ok(serde_json::json!({"accepted":true})) },
        Command::ChatSend(message)=>{state.lock().await.chat.send(&message.device,message.text)?;Ok(serde_json::json!({"accepted":true}))},
        Command::GroupAudio(action)=>serde_json::to_value(crate::group_audio_commands::run(state,action).await?).map_err(|_|"声音状态编码失败".into()),
        Command::AudioStatus=>serde_json::to_value(audio_status(state).await?).map_err(|_|"声音状态编码失败".into()),
        Command::AudioDevices=>serde_json::to_value(audio_devices().await?).map_err(|_|"声音设备编码失败".into()),
        Command::AudioConfigure(config)=>serde_json::to_value(audio_configure(state,config.playback,config.capture).await?).map_err(|_|"声音状态编码失败".into()),
        Command::AudioVolume(volume)=>serde_json::to_value(audio_volume(state,volume.value).await?).map_err(|_|"声音状态编码失败".into()),
        Command::AudioStop(stop)=>serde_json::to_value(audio_stop(state,stop.id).await?).map_err(|_|"声音状态编码失败".into()),
    }
}
