//! Signed Tauri updates, independent of device trust and business controllers.
use serde::{Deserialize,Serialize};
use std::{path::PathBuf,sync::{Arc,Mutex,atomic::{AtomicBool,Ordering}},time::Duration};
use tauri::Manager;
use tauri_plugin_updater::UpdaterExt;

#[derive(Clone,Serialize)]pub struct Snapshot{pub enabled:bool,pub phase:String,pub version:String,pub detail:String,pub downloaded:u64,pub total:Option<u64>,pub target_version:Option<String>,pub notice:u64,pub notes:String}
pub struct Updates{state:Mutex<Snapshot>,path:Option<PathBuf>,pending:Mutex<Option<tauri_plugin_updater::Update>>,busy:AtomicBool}
#[derive(Deserialize,Serialize)]#[serde(deny_unknown_fields)]struct Settings{v:u8,enabled:bool}
impl Updates{
    pub fn disabled(detail:&str)->Arc<Self>{Arc::new(Self{state:Mutex::new(Snapshot{enabled:false,phase:"disabled".into(),version:env!("CARGO_PKG_VERSION").into(),detail:detail.into(),downloaded:0,total:None,target_version:None,notice:0,notes:String::new()}),path:None,pending:Mutex::new(None),busy:AtomicBool::new(false)})}
    pub fn open(dir:&std::path::Path)->Result<Arc<Self>,String>{
        let path=dir.join("desktop-update-settings.json");crate::runtime_config::reject_links(&path)?;
        let enabled=if path.exists(){let bytes=std::fs::read(&path).map_err(|_|"更新设置无法读取")?;if bytes.len()>256{return Err("更新设置无效".into())}let settings:Settings=serde_json::from_slice(&bytes).map_err(|_|"更新设置无效")?;if settings.v!=1{return Err("更新设置版本无效".into())}settings.enabled}else{true};
        Ok(Arc::new(Self{state:Mutex::new(Snapshot{enabled,phase:if enabled{"idle"}else{"disabled"}.into(),version:env!("CARGO_PKG_VERSION").into(),detail:if enabled{"等待检查更新"}else{"自动更新已关闭"}.into(),downloaded:0,total:None,target_version:None,notice:0,notes:String::new()}),path:Some(path),pending:Mutex::new(None),busy:AtomicBool::new(false)}))
    }
    pub fn snapshot(&self)->Snapshot{self.state.lock().unwrap().clone()}
    pub fn request_check(self:&Arc<Self>,app:tauri::AppHandle)->Result<(),String>{self.begin_check(app,true)}
    fn begin_check(self:&Arc<Self>,app:tauri::AppHandle,manual:bool)->Result<(),String>{
        if self.path.is_none(){return Err("更新服务不可用".into())}
        if self.busy.swap(true,Ordering::SeqCst){return Err("更新任务正在进行".into())}
        self.status("checking","正在检查新版");
        let updates=self.clone();tauri::async_runtime::spawn(async move{if let Err(error)=updates.check(&app,manual).await{updates.status("failed",&error);}updates.busy.store(false,Ordering::SeqCst);});Ok(())
    }
    pub fn configure(self:&Arc<Self>,enabled:bool,app:tauri::AppHandle)->Result<Snapshot,String>{
        let path=self.path.as_ref().ok_or("更新设置不可用")?;crate::runtime_config::reject_links(path)?;crate::runtime_config::reject_links(&path.with_extension("pending"))?;
        let mut state=self.state.lock().map_err(|_|"更新状态不可用")?;
        crate::trust::atomic_write(path,&serde_json::to_vec(&Settings{v:1,enabled}).map_err(|_|"更新设置编码失败")?)?;
        let just_enabled=enabled && !state.enabled;state.enabled=enabled;
        if !self.busy.load(Ordering::SeqCst) && state.target_version.is_none(){state.phase=if enabled{"idle"}else{"disabled"}.into();state.detail=if enabled{"自动更新已开启"}else{"自动更新已关闭"}.into();}
        drop(state);if just_enabled{let _=self.begin_check(app,false);}Ok(self.snapshot())
    }
    fn status(&self,phase:&str,detail:&str){let mut s=self.state.lock().unwrap();s.phase=phase.into();s.detail=detail.into();s.downloaded=0;s.total=None;}
    fn progress(&self,done:u64,total:Option<u64>){let mut s=self.state.lock().unwrap();s.downloaded=done;s.total=total.filter(|n|*n>0);}
    pub fn start(self:&Arc<Self>,app:tauri::AppHandle){
        let updates=self.clone();tauri::async_runtime::spawn(async move{
            tokio::time::sleep(Duration::from_secs(30)).await;
            loop{
                if updates.snapshot().enabled{
                    let _=updates.begin_check(app.clone(),false);
                }
                tokio::time::sleep(Duration::from_secs(6*60*60)).await;
            }
        });
    }
    async fn check(&self,app:&tauri::AppHandle,manual:bool)->Result<(),String>{
        let updater=app.updater_builder().timeout(Duration::from_secs(20)).build().map_err(|_|"更新服务不可用")?;
        let result=updater.check().await.map_err(|_|"无法检查更新")?;
        if !manual && !self.snapshot().enabled{self.status("disabled","自动更新已关闭");return Ok(())}
        let Some(update)=result else{*self.pending.lock().unwrap()=None;{let mut state=self.state.lock().unwrap();state.target_version=None;state.notes.clear();}self.status("current","已是最新版本");return Ok(())};
        if !allowed_download(update.download_url.as_str()){return Err("更新地址无效".into())}
        let version=update.version.clone();let notes=announcement_notes(update.body.as_deref());*self.pending.lock().unwrap()=Some(update);
        {let mut state=self.state.lock().unwrap();state.target_version=Some(version.clone());state.notes=notes;state.notice=state.notice.saturating_add(1);}
        self.status("available",&format!("已检测到新版本 {version}"));
        if let Some(window)=app.get_webview_window("main"){let _=window.show();let _=window.unminimize();let _=window.set_focus();}
        Ok(())
    }
    pub fn request_install(self:&Arc<Self>,version:String,app:tauri::AppHandle,sessions:crate::desktop_control::Sessions)->Result<(),String>{
        if self.path.is_none(){return Err("更新服务不可用".into())}
        if self.busy.swap(true,Ordering::SeqCst){return Err("更新任务正在进行".into())}
        let update=self.pending.lock().unwrap().as_ref().filter(|u|u.version==version).cloned();
        let Some(update)=update else{self.busy.store(false,Ordering::SeqCst);return Err("新版已变化，请重新检查更新".into())};
        self.status("verifying","正在准备更新");
        let updates=self.clone();tauri::async_runtime::spawn(async move{if let Err(error)=updates.install(&app,&sessions,update).await{updates.status("failed",&error);}updates.busy.store(false,Ordering::SeqCst);});Ok(())
    }
    async fn install(&self,app:&tauri::AppHandle,sessions:&crate::desktop_control::Sessions,update:tauri_plugin_updater::Update)->Result<(),String>{
        if self.is_busy(app,sessions).await{return Err("请先结束传输或采集任务，再点击更新".into())}
        self.status("verifying","正在检查差分更新");
        let bytes=match self.delta(&update).await {
            Some(bytes)=>bytes,
            None=>{
                self.status("downloading","正在下载新版");
                let mut done=0u64;
                update.download(|chunk,total|{done=done.saturating_add(chunk as u64);self.progress(done,total);},||self.status("verifying","正在校验新版")).await.map_err(|_|"下载或签名校验失败")?
            },
        };
        if self.is_busy(app,sessions).await{return Err("任务进行中，请结束任务后再次点击更新".into())}
        let mut service=sessions.lock().await;
        if business_busy(&service){return Err("任务进行中，请结束任务后再次点击更新".into())}
        self.status("installing","正在安装新版");service.stop().await;drop(service);
        // The plugin verifies the release signature. Only its own per-user installer replaces binaries.
        if update.install(bytes).is_err(){sessions.lock().await.restore_channels().await;return Err("新版安装未启动，已保留当前版本".into())}
        app.restart();
    }
    async fn is_busy(&self,app:&tauri::AppHandle,sessions:&crate::desktop_control::Sessions)->bool{
        business_busy(&*sessions.lock().await) || ["checking","preparing","installing"].contains(&app.state::<crate::phone_update::Updater>().snapshot().phase.as_str())
    }
    async fn delta(&self,update:&tauri_plugin_updater::Update)->Option<Vec<u8>>{
        use crate::update_delta::{self,Offer};
        if !update_delta::version(&update.version){return None}
        let cache=self.path.as_ref()?.parent()?.join("update-cache/current-installer.exe");
        crate::runtime_config::reject_links(&cache).ok()?;
        let size=std::fs::metadata(&cache).ok()?.len();if size==0 || size>update_delta::MAX{return None}
        let client=reqwest::Client::builder().redirect(reqwest::redirect::Policy::none()).timeout(Duration::from_secs(180)).build().ok()?;
        let root=format!("https://space.nuxusaurora.com/updates/linkos/windows/{}",update.version);
        let metadata=bounded_download(&client,&format!("{root}/delta.json"),16384,|_|{}).await.ok()?;
        let offer:Offer=serde_json::from_slice(&metadata).ok()?;
        if !offer.valid() || offer.base_version!=env!("CARGO_PKG_VERSION") || offer.target_version!=update.version || offer.patch_size>=offer.target_size || offer.base_size!=size{return None}
        let base=std::fs::read(cache).ok()?;if update_delta::sha(&base)!=offer.base_sha256{return None}
        self.status("downloading","正在下载差分更新");self.progress(0,Some(offer.patch_size));
        let patch=bounded_download(&client,&format!("{root}/from-{}.ldp",offer.base_version),offer.patch_size,|done|self.progress(done,Some(offer.patch_size))).await.ok()?;
        self.status("rebuilding","正在合成新版");
        let bytes=update_delta::apply(&base,&patch,&offer).ok()?;
        // Reconstructed bytes pass the same pinned key AND signed version as full downloads.
        self.status("verifying","正在校验新版");update.verify(&bytes).ok()?;Some(bytes)
    }
}
fn announcement_notes(raw:Option<&str>)->String{
    raw.filter(|text|text.len()<=8192 && !text.chars().any(|c|(c<' ' && !['\n','\r','\t'].contains(&c)) || c=='\u{7f}')).unwrap_or("").trim().to_owned()
}
async fn bounded_download(client:&reqwest::Client,url:&str,limit:u64,mut progress:impl FnMut(u64))->Result<Vec<u8>,String>{
    let mut response=client.get(url).send().await.map_err(|_|"下载失败")?;
    if !response.status().is_success() || response.content_length().is_some_and(|n|n>limit){return Err("下载大小无效".into())}
    let mut bytes=vec![];while let Some(chunk)=response.chunk().await.map_err(|_|"下载中断")?{if chunk.len() as u64>limit-bytes.len() as u64{return Err("下载超出限制".into())}bytes.extend_from_slice(&chunk);progress(bytes.len() as u64);}Ok(bytes)
}
fn business_busy(s:&crate::session::SessionService)->bool{
    s.audio.snapshot().active() || s.screen.snapshot(false).active() || s.video.snapshot().active()
    || s.chat.snapshot().iter().any(|m|m.status=="sending") || s.notifications.snapshot().pending>0
    || s.files.snapshot().tasks.iter().any(|t|!["completed","failed","cancelled","rejected"].contains(&t.phase.as_str()))
    || s.peripherals.snapshot().requests.iter().any(|t|!["completed","failed","stopped"].contains(&t.phase.as_str()))
}
pub fn allowed_download(raw:&str)->bool{
    let Ok(url)=tauri::Url::parse(raw)else{return false};
    url.scheme()=="https" && url.host_str()==Some("space.nuxusaurora.com") && url.port().is_none() && url.username().is_empty() && url.password().is_none() && url.query().is_none() && url.fragment().is_none()
        && url.path().starts_with("/updates/linkos/windows/") && url.path().ends_with("-setup.exe")
}
#[cfg(test)]mod tests{
    use super::*;
    #[test]fn announcement_is_bounded_plain_text_and_survives_download_stages(){
        assert_eq!(announcement_notes(Some(" 更新说明 \n")),"更新说明");
        assert_eq!(announcement_notes(Some("<b>文字</b>")),"<b>文字</b>");
        for invalid in ["x".repeat(8193),"坏\0字符".into(),"坏\u{7f}字符".into()]{assert_eq!(announcement_notes(Some(&invalid)),"");}
        assert_eq!(announcement_notes(None),"");let updates=Updates::disabled("test");
        {let mut state=updates.state.lock().unwrap();state.target_version=Some("9.0.0".into());state.notes="修复连接".into();}
        for phase in ["downloading","rebuilding","verifying","installing","failed"]{updates.status(phase,phase);assert_eq!(updates.snapshot().notes,"修复连接");assert_eq!(updates.snapshot().target_version.as_deref(),Some("9.0.0"));}
        assert!(Updates::disabled("other").snapshot().notes.is_empty());
    }
    #[test]fn stages_clear_old_download_counts_and_instances_are_isolated(){
        let a=Updates::disabled("test");let b=Updates::disabled("test");
        a.status("downloading","差分");a.progress(5,Some(10));assert_eq!(a.snapshot().downloaded,5);assert_eq!(b.snapshot().downloaded,0);
        a.status("downloading","完整包回退");assert_eq!(a.snapshot().downloaded,0);assert_eq!(a.snapshot().total,None);
        a.progress(20,Some(0));assert_eq!(a.snapshot().total,None);
        for phase in ["rebuilding","verifying","waiting_idle","failed","disabled"]{a.status(phase,phase);assert_eq!(a.snapshot().downloaded,0);assert_eq!(a.snapshot().total,None);}
    }
    #[tokio::test]async fn bounded_stream_reports_received_bytes_and_rejects_overrun(){
        use std::{io::{Read,Write},net::TcpListener};
        // The production Tauri updater initializes this provider before checking/downloading.
        let _=rustls::crypto::ring::default_provider().install_default();
        async fn fetch(body:&'static str,limit:u64)->(Result<Vec<u8>,String>,Vec<u64>){
            let server=TcpListener::bind("127.0.0.1:0").unwrap();let address=server.local_addr().unwrap();
            let worker=std::thread::spawn(move||{let(mut stream,_)=server.accept().unwrap();let mut request=[0;4096];let _=stream.read(&mut request);stream.write_all(body.as_bytes()).unwrap();});
            let mut counts=vec![];let result=bounded_download(&reqwest::Client::builder().no_proxy().build().unwrap(),&format!("http://{address}"),limit,|n|counts.push(n)).await;worker.join().unwrap();(result,counts)
        }
        let(result,counts)=fetch("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nConnection: close\r\n\r\n3\r\nabc\r\n2\r\nde\r\n0\r\n\r\n",5).await;
        assert_eq!(result.unwrap(),b"abcde");assert_eq!(counts.last(),Some(&5));assert!(counts.windows(2).all(|p|p[0]<=p[1]));
        assert!(fetch("HTTP/1.1 200 OK\r\nContent-Length: 6\r\nConnection: close\r\n\r\nabcdef",5).await.0.is_err());
        assert!(fetch("HTTP/1.1 200 OK\r\nContent-Length: 5\r\nConnection: close\r\n\r\nabc",5).await.0.is_err());
    }
    #[test]fn download_origin_and_product_are_fixed(){assert!(allowed_download("https://space.nuxusaurora.com/updates/linkos/windows/0.2.1/LinkOS-setup.exe"));for raw in ["http://space.nuxusaurora.com/updates/linkos/windows/0.2.1/LinkOS-setup.exe","https://evil.example/updates/linkos/windows/a-setup.exe","https://space.nuxusaurora.com/updates/windows/a-setup.exe","https://user@space.nuxusaurora.com/updates/linkos/windows/a-setup.exe","https://space.nuxusaurora.com/updates/linkos/windows/a-setup.exe?other=1"]{assert!(!allowed_download(raw),"{raw}");}}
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
