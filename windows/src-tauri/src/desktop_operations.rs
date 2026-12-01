//! Desktop automation of existing business commands. No transport, UI or second state.
use crate::{desktop_control::Sessions,transfer};
use serde::Deserialize;
use serde_json::{json,Value};
use std::{path::PathBuf,sync::Arc};

#[derive(Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AlbumStart {pub device:String,pub directory:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct ResumeSetting { pub enabled:bool }
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct AlbumScan {pub device:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct AlbumBegin {pub id:String,pub directory:String}
#[derive(Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct AlbumCleanup {pub id:String,pub token:String}
#[derive(Debug)]
pub enum Command { Speed(AlbumScan),ResumeFiles(ResumeSetting),GameStatus,GameAction(ModuleAction),ModuleStatus,ModuleAction(ModuleAction), RelayStatus,RelaySend(RelaySend),RelayOpen(Task),AlbumStatus, AlbumScan(AlbumScan), AlbumCatalog(crate::album_backup::CatalogQuery), AlbumThumbnail(crate::album_backup::ThumbnailQuery), AlbumSelect(crate::album_backup::Selection), AlbumSelectRange(crate::album_backup::RangeSelection), AlbumBegin(AlbumBegin), AlbumPause(Id), AlbumResume(Id), AlbumStart(AlbumStart), AlbumPrepare(Id), AlbumCleanup(AlbumCleanup), AlbumCancel(Id), Files, Send(FileSend), SaveToPhone(FileSend), FileAction(FileAction), Reveal(Task), Open(Task), Thumbnail(Task), ReceivedFolder, Peripherals, PeripheralDevices, DriverWebsite, PeripheralRequest(PeripheralRequest), CopyPhoto(Id), PhotoPreview(Id), Screen, StopScreen(Id), Clipboard, ClipboardConfigure(Configuration) }
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct ModuleAction{pub action:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct RelaySend{pub device:String,pub url:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
struct Empty {}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct FileSend {pub device:String,pub path:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct FileAction {pub device:String,pub id:String,pub action:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct Task {pub device:String,pub id:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct Id {pub id:String}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct Configuration {pub device:String,pub enabled:bool}
#[derive(Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct PeripheralRequest {pub device:String,pub op:String,pub entry:String,pub offset:u32,pub audio:Option<u32>}
fn hex(s:&str,n:usize)->bool{s.len()==n && s.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b))}
fn decode<T:serde::de::DeserializeOwned>(body:&[u8])->Result<T,u16>{serde_json::from_slice(body).map_err(|_|400)}
pub fn route(method:&str,path:&str,body:&[u8])->Result<Command,u16>{
    Ok(match (method,path) {
        ("GET","/v1/games/sky-island")=>Command::GameStatus,
        ("POST","/v1/games/sky-island/action")=>{let c:ModuleAction=decode(body)?;if !["install","update","uninstall","open","stop"].contains(&c.action.as_str()){return Err(400)}Command::GameAction(c)},
        ("GET","/v1/modules/gamepad")=>Command::ModuleStatus,
        ("POST","/v1/modules/gamepad/action")=>{let c:ModuleAction=decode(body)?;if !["install","uninstall","stop","setup"].contains(&c.action.as_str()){return Err(400)}Command::ModuleAction(c)},
        ("GET","/v1/relay")=>Command::RelayStatus,
        ("POST","/v1/relay/send")=>{let c:RelaySend=decode(body)?;if !hex(&c.device,64) || crate::task_relay::url(&c.url).is_none(){return Err(400)}Command::RelaySend(c)},
        ("POST","/v1/relay/open")=>{let c:Task=decode(body)?;if !hex(&c.device,64) || !hex(&c.id,32){return Err(400)}Command::RelayOpen(c)},
        ("PUT","/v1/files/resume")=>Command::ResumeFiles(decode(body)?),
        ("POST","/v1/files/speed")=>{let c:AlbumScan=decode(body)?;if !hex(&c.device,64){return Err(400)} Command::Speed(c)},
        ("GET","/v1/files")=>Command::Files,
        ("POST","/v1/files/send")=>{let c:FileSend=decode(body)?;if !hex(&c.device,64) || c.path.is_empty() || c.path.len()>4096 || c.path.chars().any(char::is_control){return Err(400)}Command::Send(c)},
        ("POST","/v1/files/save-to-phone")=>{let c:FileSend=decode(body)?;if !hex(&c.device,64) || c.path.is_empty() || c.path.len()>4096 || c.path.chars().any(char::is_control){return Err(400)}Command::SaveToPhone(c)},
        ("POST","/v1/files/action")=>{let c:FileAction=decode(body)?;if !hex(&c.device,64) || !hex(&c.id,32) || !["accept","reject","cancel","retry"].contains(&c.action.as_str()){return Err(400)}Command::FileAction(c)},
        ("POST","/v1/files/reveal")=>{let c:Task=decode(body)?;if (!c.device.is_empty()&&!hex(&c.device,64)) || !hex(&c.id,32){return Err(400)}Command::Reveal(c)},
        ("POST","/v1/files/open")=>{let c:Task=decode(body)?;if (!c.device.is_empty()&&!hex(&c.device,64)) || !hex(&c.id,32){return Err(400)}Command::Open(c)},
        ("POST","/v1/files/thumbnail")=>{let c:Task=decode(body)?;if (!c.device.is_empty()&&!hex(&c.device,64)) || !hex(&c.id,32){return Err(400)}Command::Thumbnail(c)},
        ("POST","/v1/files/folder")=>{let _:Empty=decode(body)?;Command::ReceivedFolder},
        ("GET","/v1/album-backup")=>Command::AlbumStatus,
        ("POST","/v1/album-backup/scan")=>{let c:AlbumScan=decode(body)?;if !hex(&c.device,64){return Err(400)}Command::AlbumScan(c)},
        ("POST","/v1/album-backup/catalog")=>{let c:crate::album_backup::CatalogQuery=decode(body)?;if !c.valid(){return Err(400)}Command::AlbumCatalog(c)},
        ("POST","/v1/album-backup/thumbnail")=>{let c:crate::album_backup::ThumbnailQuery=decode(body)?;if !c.valid(){return Err(400)}Command::AlbumThumbnail(c)},
        ("POST","/v1/album-backup/select")=>{let c:crate::album_backup::Selection=decode(body)?;if !c.valid(){return Err(400)}Command::AlbumSelect(c)},
        ("POST","/v1/album-backup/select-range")=>{let c:crate::album_backup::RangeSelection=decode(body)?;if !c.query().valid(){return Err(400)}Command::AlbumSelectRange(c)},
        ("POST","/v1/album-backup/begin")=>{let c:AlbumBegin=decode(body)?;if !hex(&c.id,32) || c.directory.is_empty() || c.directory.len()>4096 || c.directory.chars().any(char::is_control){return Err(400)}Command::AlbumBegin(c)},
        ("POST","/v1/album-backup/pause")=>{let c:Id=decode(body)?;if !hex(&c.id,32){return Err(400)}Command::AlbumPause(c)},
        ("POST","/v1/album-backup/resume")=>{let c:Id=decode(body)?;if !hex(&c.id,32){return Err(400)}Command::AlbumResume(c)},
        ("POST","/v1/album-backup/start")=>{let c:AlbumStart=decode(body)?;if !hex(&c.device,64) || c.directory.is_empty() || c.directory.len()>4096 || c.directory.chars().any(char::is_control){return Err(400)}Command::AlbumStart(c)},
        ("POST","/v1/album-backup/prepare-cleanup")=>{let c:Id=decode(body)?;if !hex(&c.id,32){return Err(400)}Command::AlbumPrepare(c)},
        ("POST","/v1/album-backup/confirm-cleanup")=>{let c:AlbumCleanup=decode(body)?;if !hex(&c.id,32) || !hex(&c.token,32){return Err(400)}Command::AlbumCleanup(c)},
        ("POST","/v1/album-backup/cancel")=>{let c:Id=decode(body)?;if !hex(&c.id,32){return Err(400)}Command::AlbumCancel(c)},
        ("GET","/v1/peripherals")=>Command::Peripherals,
        ("GET","/v1/peripherals/devices")=>Command::PeripheralDevices,
        ("POST","/v1/peripherals/driver-website")=>{let _:Empty=decode(body)?;Command::DriverWebsite},
        ("POST","/v1/peripherals/request")=>{let c:PeripheralRequest=decode(body)?;
            if !hex(&c.device,64) || !["camera","camera_flip","microphone","photo","roots","list","fetch","stop"].contains(&c.op.as_str()) || c.offset>20000 || (!c.entry.is_empty() && !hex(&c.entry,32)) || (["list","fetch","stop","camera_flip"].contains(&c.op.as_str()) && !hex(&c.entry,32)) || (c.op=="camera_flip" && (c.offset!=0 || c.audio.is_some())){return Err(400)}Command::PeripheralRequest(c)},
        ("POST","/v1/peripherals/copy-photo")=>{let c:Id=decode(body)?;if !hex(&c.id,32){return Err(400)}Command::CopyPhoto(c)},
        ("POST","/v1/peripherals/photo-preview")=>{let c:Id=decode(body)?;if !hex(&c.id,32){return Err(400)}Command::PhotoPreview(c)},
        ("GET","/v1/screen")=>Command::Screen,
        ("POST","/v1/screen/stop")=>{let c:Id=decode(body)?;if !hex(&c.id,32){return Err(400)}Command::StopScreen(c)},
        ("GET","/v1/clipboard")=>Command::Clipboard,
        ("PUT","/v1/clipboard/configuration")=>{let c:Configuration=decode(body)?;if !hex(&c.device,64){return Err(400)}Command::ClipboardConfigure(c)},
        _=>return Err(404),
    })
}
async fn blocking<T:Send+'static>(f:impl FnOnce()->Result<T,String>+Send+'static)->Result<T,String>{tokio::task::spawn_blocking(f).await.map_err(|_|"电脑操作执行失败")?}
fn value(v:impl serde::Serialize)->Result<Value,String>{serde_json::to_value(v).map_err(|_|"电脑状态编码失败".into())}
pub async fn send_file(files:Arc<transfer::Hub>,device:String,path:PathBuf)->Result<(),String>{blocking(move||files.send_path(&device,path)).await}
pub async fn save_to_phone(files:Arc<transfer::Hub>,device:String,path:PathBuf)->Result<(),String>{blocking(move||files.save_to_phone(&device,path)).await}
pub async fn reveal(files:Arc<transfer::Hub>,device:String,id:String)->Result<(),String>{blocking(move||crate::local_files::reveal_received(&files.received_location(&device,&id)?)).await}
pub async fn open_file(files:Arc<transfer::Hub>,device:String,id:String)->Result<(),String>{blocking(move||crate::local_files::open_received(&files.received_location(&device,&id)?)).await}
pub async fn open_link(chat:Arc<crate::chat::Hub>,device:String,id:String)->Result<(),String>{blocking(move||crate::task_relay::open(&chat,&device,&id)).await}
pub async fn thumbnail(files:Arc<transfer::Hub>,device:String,id:String)->Result<crate::photo_preview::Preview,String>{blocking(move||files.thumbnail(&device,&id)).await}
pub async fn open_folder(files:Arc<transfer::Hub>)->Result<(),String>{blocking(move||{
    let snapshot=files.snapshot();
    if snapshot.received_dir.is_empty(){return Err("收件文件夹设置不可用".into());}
    crate::local_files::open_received_folder(&PathBuf::from(snapshot.received_dir))
}).await}
pub async fn open_driver_website()->Result<(),String>{blocking(crate::audio_driver_help::open_website).await}
pub async fn screen_status(state:&Sessions)->Value{
    let (video,legacy)={let s=state.lock().await;(s.video.clone(),s.screen.clone())};
    // Metadata only: no decoded frames, screen pixels, raw PCM or subscription.
    json!({"video":video.snapshot(),"legacy":legacy.snapshot(false)})
}
pub async fn stop_screen(state:&Sessions,id:String)->Result<(),String>{
    let (video,legacy,mirror)={let s=state.lock().await;(s.video.clone(),s.screen.clone(),s.mirror.clone())};
    if video.snapshot().id==id{mirror.stop(&id);video.stop(&id,"电脑已停止投屏");Ok(())}else{legacy.stop(&id,"电脑已停止投屏")}
}
pub async fn execute(state:&Sessions,c:Command)->Result<Value,String>{
    match c {
        Command::GameStatus=>value(state.lock().await.games.snapshot()),
        Command::GameAction(c)=>{let h=state.lock().await.games.clone();value(h.action(&c.action).await?)},
        Command::ModuleStatus=>value(state.lock().await.modules.snapshot()),
        Command::ModuleAction(c)=>{let hub=state.lock().await.modules.clone();value(hub.action(&c.action).await?)},
        Command::RelayStatus=>value(crate::task_relay::snapshot(&state.lock().await.chat)),
        Command::RelaySend(c)=>{crate::task_relay::send(&state.lock().await.chat,&c.device,&c.url)?;Ok(json!({"accepted":true}))},
        Command::RelayOpen(c)=>{let hub=state.lock().await.chat.clone();open_link(hub,c.device,c.id).await?;Ok(json!({"accepted":true}))},
        Command::AlbumStatus=>value(state.lock().await.album.snapshot()),
        Command::AlbumScan(c)=>{let hub=state.lock().await.album.clone();value(hub.scan(c.device)?)},
        Command::AlbumCatalog(c)=>value(state.lock().await.album.catalog(&c)?),
        Command::AlbumThumbnail(c)=>{let hub=state.lock().await.album.clone();value(hub.thumbnail(&c).await?)},
        Command::AlbumSelect(c)=>{state.lock().await.album.select(&c.id,&c.entries,c.selected)?;Ok(json!({"accepted":true}))},
        Command::AlbumSelectRange(c)=>{state.lock().await.album.select_range(&c.query(),c.selected)?;Ok(json!({"accepted":true}))},
        Command::AlbumBegin(c)=>{let hub=state.lock().await.album.clone();hub.begin(&c.id,c.directory.into())?;Ok(json!({"accepted":true}))},
        Command::AlbumPause(c)=>{state.lock().await.album.pause(&c.id)?;Ok(json!({"accepted":true}))},
        Command::AlbumResume(c)=>{state.lock().await.album.resume(&c.id)?;Ok(json!({"accepted":true}))},
        Command::AlbumStart(c)=>{let hub=state.lock().await.album.clone();let id=hub.start(c.device,c.directory.into())?;Ok(json!({"id":id}))},
        Command::AlbumPrepare(c)=>value(state.lock().await.album.prepare(&c.id)?),
        Command::AlbumCleanup(c)=>{state.lock().await.album.cleanup(&c.id,&c.token)?;Ok(json!({"accepted":true}))},
        Command::AlbumCancel(c)=>{state.lock().await.album.cancel(&c.id)?;Ok(json!({"accepted":true}))},

        Command::ResumeFiles(c)=>{state.lock().await.files.set_resume(c.enabled)?;Ok(json!({"accepted":true}))},
        Command::Speed(c)=>{state.lock().await.request_speed(&c.device)?;Ok(json!({"accepted":true}))},
        Command::Files=>{let hub=state.lock().await.files.clone();blocking(move||value(hub.snapshot())).await},
        Command::Send(c)=>{let hub=state.lock().await.files.clone();send_file(hub,c.device,c.path.into()).await?;Ok(json!({"accepted":true}))},
        Command::SaveToPhone(c)=>{let hub=state.lock().await.files.clone();save_to_phone(hub,c.device,c.path.into()).await?;Ok(json!({"accepted":true}))},
        Command::FileAction(c)=>{let hub=state.lock().await.files.clone();blocking(move||{if c.action=="retry"{return hub.retry(&c.device,&c.id)}let input=match c.action.as_str(){"accept"=>transfer::Input::Accept(c.id),"reject"=>transfer::Input::Reject(c.id),"cancel"=>transfer::Input::Cancel(c.id),_=>return Err("未知文件操作".into())};hub.request(&c.device,input)}).await?;Ok(json!({"accepted":true}))},
        Command::Reveal(c)=>{let hub=state.lock().await.files.clone();reveal(hub,c.device,c.id).await?;Ok(json!({"accepted":true}))},
        Command::Open(c)=>{let hub=state.lock().await.files.clone();open_file(hub,c.device,c.id).await?;Ok(json!({"accepted":true}))},
        Command::Thumbnail(c)=>{let hub=state.lock().await.files.clone();value(thumbnail(hub,c.device,c.id).await?)},
        Command::ReceivedFolder=>{let hub=state.lock().await.files.clone();open_folder(hub).await?;Ok(json!({"accepted":true}))},
        Command::Peripherals=>{let hub=state.lock().await.peripherals.clone();blocking(move||{let mut s=hub.snapshot();for r in &mut s.requests{r.preview.clear()}value(s)}).await},
        Command::PeripheralDevices=>blocking(||value(crate::media_bridge::availability())).await,
        Command::DriverWebsite=>{open_driver_website().await?;Ok(json!({"accepted":true}))},
        Command::PeripheralRequest(c)=>{let hub=state.lock().await.peripherals.clone();let id=blocking(move||hub.request(&c.device,&c.op,&c.entry,c.offset,c.audio)).await?;Ok(json!({"request":id}))},
        Command::CopyPhoto(c)=>{let hub=state.lock().await.peripherals.clone();blocking(move||hub.copy_photo(&c.id)).await?;Ok(json!({"accepted":true}))},
        Command::PhotoPreview(c)=>{let hub=state.lock().await.peripherals.clone();blocking(move||value(hub.photo_preview(&c.id)?)).await},
        Command::Screen=>Ok(screen_status(state).await),
        Command::StopScreen(c)=>{stop_screen(state,c.id).await?;Ok(json!({"accepted":true}))},
        Command::Clipboard=>{let hub=state.lock().await.clipboard.clone();blocking(move||value(hub.snapshot())).await},
        Command::ClipboardConfigure(c)=>{state.lock().await.clipboard_permission(c.device,c.enabled)?;Ok(json!({"accepted":true}))},
    }
}

#[cfg(test)]
#[path="desktop_operations_tests.rs"]
mod tests;
