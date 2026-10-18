//! Signed Tauri updates, independent of device trust and business controllers.
use serde::{Deserialize,Serialize};
use std::{path::PathBuf,sync::{Arc,Mutex},time::Duration};
use tauri::Manager;
use tauri_plugin_updater::UpdaterExt;

#[derive(Clone,Serialize)]pub struct Snapshot{pub enabled:bool,pub phase:String,pub version:String,pub detail:String}
pub struct Updates{state:Mutex<Snapshot>,path:Option<PathBuf>}
#[derive(Deserialize,Serialize)]#[serde(deny_unknown_fields)]struct Settings{v:u8,enabled:bool}
impl Updates{
    pub fn disabled(detail:&str)->Arc<Self>{Arc::new(Self{state:Mutex::new(Snapshot{enabled:false,phase:"disabled".into(),version:env!("CARGO_PKG_VERSION").into(),detail:detail.into()}),path:None})}
    pub fn open(dir:&std::path::Path)->Result<Arc<Self>,String>{
        let path=dir.join("desktop-update-settings.json");crate::runtime_config::reject_links(&path)?;
        let enabled=if path.exists(){let bytes=std::fs::read(&path).map_err(|_|"更新设置无法读取")?;if bytes.len()>256{return Err("更新设置无效".into())}let settings:Settings=serde_json::from_slice(&bytes).map_err(|_|"更新设置无效")?;if settings.v!=1{return Err("更新设置版本无效".into())}settings.enabled}else{true};
        Ok(Arc::new(Self{state:Mutex::new(Snapshot{enabled,phase:if enabled{"idle"}else{"disabled"}.into(),version:env!("CARGO_PKG_VERSION").into(),detail:if enabled{"等待检查更新"}else{"自动更新已关闭"}.into()}),path:Some(path)}))
    }
    pub fn snapshot(&self)->Snapshot{self.state.lock().unwrap().clone()}
    pub fn configure(&self,enabled:bool)->Result<Snapshot,String>{
        let path=self.path.as_ref().ok_or("更新设置不可用")?;crate::runtime_config::reject_links(path)?;crate::runtime_config::reject_links(&path.with_extension("pending"))?;
        let mut state=self.state.lock().map_err(|_|"更新状态不可用")?;
        crate::trust::atomic_write(path,&serde_json::to_vec(&Settings{v:1,enabled}).map_err(|_|"更新设置编码失败")?)?;
        state.enabled=enabled;state.detail=if enabled{"自动更新已开启"}else{"自动更新已关闭"}.into();Ok(state.clone())
    }
    fn status(&self,phase:&str,detail:&str){let mut s=self.state.lock().unwrap();s.phase=phase.into();s.detail=detail.into();}
    pub fn start(self:&Arc<Self>,app:tauri::AppHandle,sessions:crate::desktop_control::Sessions){
        let updates=self.clone();tauri::async_runtime::spawn(async move{
            tokio::time::sleep(Duration::from_secs(30)).await;
            loop{
                if updates.snapshot().enabled{
                    if let Err(error)=updates.check(&app,&sessions).await{updates.status("failed",&error);}
                }
                tokio::time::sleep(Duration::from_secs(6*60*60)).await;
            }
        });
    }
    async fn check(&self,app:&tauri::AppHandle,sessions:&crate::desktop_control::Sessions)->Result<(),String>{
        self.status("checking","正在检查新版");
        let updater=app.updater_builder().timeout(Duration::from_secs(20)).build().map_err(|_|"更新服务不可用")?;
        let Some(update)=updater.check().await.map_err(|_|"无法检查更新")? else{self.status("current","已是最新版本");return Ok(())};
        if !allowed_download(update.download_url.as_str()){return Err("更新地址无效".into())}
        self.state.lock().unwrap().version=update.version.clone();
        self.status("downloading","正在下载新版");
        let bytes=match self.delta(&update).await {
            Some(bytes)=>bytes,
            None=>{
                if !self.snapshot().enabled{self.status("disabled","自动更新已关闭");return Ok(())}
                update.download(|_,_|{},||{}).await.map_err(|_|"下载或签名校验失败")?
            },
        };
        self.status("waiting_idle","新版已就绪，空闲时自动安装");
        let mut idle=IdleGate::default();
        loop{
            if !self.snapshot().enabled{self.status("disabled","自动更新已关闭");return Ok(())}
            let hidden=app.get_webview_window("main").is_some_and(|w|!w.is_visible().unwrap_or(true) || w.is_minimized().unwrap_or(false));
            let busy=business_busy(&*sessions.lock().await) || ["checking","preparing","installing"].contains(&app.state::<crate::phone_update::Updater>().snapshot().phase.as_str());
            if idle.ready(hidden && !busy,30){
                self.status("installing","正在安装新版");
                let mut service=sessions.lock().await;
                if business_busy(&service){self.status("waiting_idle","新版已就绪，空闲时自动安装");idle.ready(false,30);continue}
                service.stop().await;drop(service);break
            }
            tokio::time::sleep(Duration::from_secs(1)).await;
        }
        // The plugin verifies the release signature. Only its own per-user installer replaces binaries.
        if update.install(bytes).is_err(){sessions.lock().await.restore_channels().await;return Err("新版安装未启动，已保留当前版本".into())}
        app.restart();
    }
    async fn delta(&self,update:&tauri_plugin_updater::Update)->Option<Vec<u8>>{
        use crate::update_delta::{self,Offer};
        if !update_delta::version(&update.version){return None}
        let cache=self.path.as_ref()?.parent()?.join("update-cache/current-installer.exe");
        crate::runtime_config::reject_links(&cache).ok()?;
        let size=std::fs::metadata(&cache).ok()?.len();if size==0 || size>update_delta::MAX{return None}
        let client=reqwest::Client::builder().redirect(reqwest::redirect::Policy::none()).timeout(Duration::from_secs(180)).build().ok()?;
        let root=format!("https://nuxusaurora.cn/updates/linkos/windows/{}",update.version);
        let metadata=bounded_download(&client,&format!("{root}/delta.json"),16384).await.ok()?;
        let offer:Offer=serde_json::from_slice(&metadata).ok()?;
        if !offer.valid() || offer.base_version!=env!("CARGO_PKG_VERSION") || offer.target_version!=update.version || offer.patch_size>=offer.target_size || offer.base_size!=size{return None}
        let base=std::fs::read(cache).ok()?;if update_delta::sha(&base)!=offer.base_sha256{return None}
        let patch=bounded_download(&client,&format!("{root}/from-{}.ldp",offer.base_version),offer.patch_size).await.ok()?;
        let bytes=update_delta::apply(&base,&patch,&offer).ok()?;
        // Reconstructed bytes pass the same pinned key AND signed version as full downloads.
        update.verify(&bytes).ok()?;Some(bytes)
    }
}
async fn bounded_download(client:&reqwest::Client,url:&str,limit:u64)->Result<Vec<u8>,String>{
    let mut response=client.get(url).send().await.map_err(|_|"下载失败")?;
    if !response.status().is_success() || response.content_length().is_some_and(|n|n>limit){return Err("下载大小无效".into())}
    let mut bytes=vec![];while let Some(chunk)=response.chunk().await.map_err(|_|"下载中断")?{if chunk.len() as u64>limit-bytes.len() as u64{return Err("下载超出限制".into())}bytes.extend_from_slice(&chunk)}Ok(bytes)
}
fn business_busy(s:&crate::session::SessionService)->bool{
    s.audio.snapshot().active() || s.screen.snapshot(false).active() || s.video.snapshot().active()
    || s.chat.snapshot().iter().any(|m|m.status=="sending") || s.notifications.snapshot().pending>0
    || s.files.snapshot().tasks.iter().any(|t|!["completed","failed","cancelled","rejected"].contains(&t.phase.as_str()))
    || s.peripherals.snapshot().requests.iter().any(|t|!["completed","failed","stopped"].contains(&t.phase.as_str()))
}
pub fn allowed_download(raw:&str)->bool{
    let Ok(url)=tauri::Url::parse(raw)else{return false};
    url.scheme()=="https" && url.host_str()==Some("nuxusaurora.cn") && url.port().is_none() && url.username().is_empty() && url.password().is_none() && url.query().is_none() && url.fragment().is_none()
        && url.path().starts_with("/updates/linkos/windows/") && url.path().ends_with("-setup.exe")
}
#[derive(Default)]struct IdleGate{seconds:u32}
impl IdleGate{fn ready(&mut self,idle:bool,required:u32)->bool{if idle{self.seconds=self.seconds.saturating_add(1)}else{self.seconds=0}self.seconds>=required}}
#[cfg(test)]mod tests{
    use super::*;
    #[test]fn download_origin_and_product_are_fixed(){assert!(allowed_download("https://nuxusaurora.cn/updates/linkos/windows/0.2.1/LinkOS-setup.exe"));for raw in ["http://nuxusaurora.cn/updates/linkos/windows/0.2.1/LinkOS-setup.exe","https://evil.example/updates/linkos/windows/a-setup.exe","https://nuxusaurora.cn/updates/windows/a-setup.exe","https://user@nuxusaurora.cn/updates/linkos/windows/a-setup.exe","https://nuxusaurora.cn/updates/linkos/windows/a-setup.exe?other=1"]{assert!(!allowed_download(raw),"{raw}");}}
    #[test]fn busy_or_visible_resets_idle(){let mut gate=IdleGate::default();assert!(!gate.ready(true,3));assert!(!gate.ready(true,3));assert!(!gate.ready(false,3));assert!(!gate.ready(true,3));assert!(!gate.ready(true,3));assert!(gate.ready(true,3));}
    #[test]#[ignore="requires the signed release candidate"]fn signed_installer_and_tamper_rejection(){
        use base64::{Engine,engine::general_purpose::STANDARD};
        let path=std::env::var("LINKOS_RELEASE_INSTALLER").expect("explicit release installer");let mut bytes=std::fs::read(&path).unwrap();
        let config:serde_json::Value=serde_json::from_str(include_str!("../tauri.conf.json")).unwrap();
        let key=String::from_utf8(STANDARD.decode(config["plugins"]["updater"]["pubkey"].as_str().unwrap()).unwrap()).unwrap();
        let signature=String::from_utf8(STANDARD.decode(std::fs::read_to_string(format!("{path}.sig")).unwrap().trim()).unwrap()).unwrap();
        let key=minisign_verify::PublicKey::decode(&key).unwrap();let signature=minisign_verify::Signature::decode(&signature).unwrap();
        key.verify(&bytes,&signature,true).unwrap();assert!(signature.trusted_comment().ends_with(&format!("\tversion:{}",env!("CARGO_PKG_VERSION"))));
        bytes[0]^=1;assert!(key.verify(&bytes,&signature,true).is_err());
    }
}
