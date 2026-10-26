//! Explicit, signed, independently removable optional component delivery.
use crate::optional_modules::{Hub,Snapshot};
use serde::Deserialize;
use sha2::{Digest,Sha256};
use std::sync::atomic::Ordering;
const BASE:&str="https://nuxusaurora.cn/updates/linkos/modules/gamepad/windows-x86_64/";
#[derive(Deserialize)]#[serde(deny_unknown_fields)]
struct Offer{v:u8,module:String,platform:String,version:String,url:String,size:u64,sha256:String}
fn offer(bytes:&[u8])->Result<Offer,String>{let o:Offer=serde_json::from_slice(bytes).map_err(|_|"组件清单无效")?;if o.v!=1 || o.module!="gamepad" || o.platform!="windows-x86_64" || o.size==0 || o.size>32*1024*1024 || !o.sha256.bytes().all(|b|b.is_ascii_hexdigit()&&!b.is_ascii_uppercase()) || o.sha256.len()!=64 || o.version.len()>32 || o.version.split('.').count()!=3 || o.version.split('.').any(|p|p.is_empty() || p.parse::<u32>().is_err()) || o.url!=format!("{BASE}{}/linkos-gamepad.exe",o.version){return Err("组件清单字段无效".into())}Ok(o)}
fn verify(bytes:&[u8],signature:&[u8])->Result<(),String>{
    use base64::Engine;
    let config:serde_json::Value=serde_json::from_str(include_str!("../tauri.conf.json")).map_err(|_|"组件公钥不可用")?;
    let encoded=config["plugins"]["updater"]["pubkey"].as_str().ok_or("组件公钥不可用")?;
    let key=base64::engine::general_purpose::STANDARD.decode(encoded).map_err(|_|"组件公钥不可用")?;
    let key=std::str::from_utf8(&key).map_err(|_|"组件公钥不可用")?.lines().nth(1).ok_or("组件公钥不可用")?;
    let key=minisign_verify::PublicKey::from_base64(key).map_err(|_|"组件公钥不可用")?;
    let signature=minisign_verify::Signature::decode(std::str::from_utf8(signature).map_err(|_|"组件签名无效")?).map_err(|_|"组件签名无效")?;
    key.verify(bytes,&signature,false).map_err(|_|"组件签名校验失败".into())
}
async fn download(client:&reqwest::Client,url:&str,limit:usize)->Result<Vec<u8>,String>{
    let mut response=client.get(url).send().await.map_err(|_|"暂时无法下载手柄组件")?;
    if !response.status().is_success(){return Err("手柄组件尚未发布或暂时无法下载".into())}
    if response.content_length().is_some_and(|n|n>limit as u64){return Err("组件下载过大".into())}
    let mut bytes=Vec::new();while let Some(chunk)=response.chunk().await.map_err(|_|"组件下载中断")?{if chunk.len()>limit-bytes.len(){return Err("组件下载过大".into())}bytes.extend_from_slice(&chunk)}Ok(bytes)
}
struct Busy<'a>(&'a Hub);impl Drop for Busy<'_>{fn drop(&mut self){self.0.busy.store(false,Ordering::SeqCst)}}
fn download_client()->Result<reqwest::Client,String>{
    // rustls-no-provider requires initialization even before the first Wi-Fi session.
    // Keep reqwest's normal certificate/hostname verification and an existing provider.
    let _=rustls::crypto::ring::default_provider().install_default();
    reqwest::Client::builder().redirect(reqwest::redirect::Policy::none()).connect_timeout(std::time::Duration::from_secs(10)).timeout(std::time::Duration::from_secs(120)).build().map_err(|_|"下载组件不可用".into())
}
impl Hub{
    pub(crate) fn verify_installed(&self)->Result<(),String>{
        if std::fs::metadata(self.root.join("manifest.json")).map_err(|_|"组件清单丢失")?.len()>8192 || std::fs::metadata(self.root.join("manifest.sig")).map_err(|_|"组件签名丢失")?.len()>2048{return Err("组件清单过大".into())}
        let manifest=std::fs::read(self.root.join("manifest.json")).map_err(|_|"组件清单丢失，请卸载后重新下载")?;
        let signature=std::fs::read(self.root.join("manifest.sig")).map_err(|_|"组件签名丢失，请卸载后重新下载")?;
        if manifest.len()>8192 || signature.len()>2048{return Err("组件清单过大".into())}verify(&manifest,&signature)?;let o=offer(&manifest)?;
        let meta=std::fs::symlink_metadata(self.executable()).map_err(|_|"组件文件不可用")?;
        if !meta.is_file() || meta.len()!=o.size{return Err("组件文件无效".into())}
        let bytes=std::fs::read(self.executable()).map_err(|_|"组件读取失败")?;
        if format!("{:x}",Sha256::digest(&bytes))!=o.sha256{return Err("组件内容已变化，请卸载后重新下载".into())}Ok(())
    }
    fn install_verified(&self,manifest:&[u8],signature:&[u8],bytes:&[u8])->Result<(),String>{
        if manifest.len()>8192 || signature.len()>2048{return Err("组件清单过大".into())}
        verify(manifest,signature)?;let o=offer(manifest)?;
        if bytes.len()!=o.size as usize || format!("{:x}",Sha256::digest(bytes))!=o.sha256{return Err("组件内容校验失败".into())}
        std::fs::create_dir_all(&self.root).map_err(|_|"无法创建组件目录")?;
        if std::fs::symlink_metadata(&self.root).map_err(|_|"组件目录不可用")?.file_type().is_symlink(){return Err("组件目录无效".into())}
        let partial=self.root.join("download.partial");
        let result=(||{std::fs::write(&partial,&bytes).map_err(|_|"无法保存组件")?;std::fs::write(self.root.join("manifest.json"),&manifest).map_err(|_|"无法保存组件清单")?;std::fs::write(self.root.join("manifest.sig"),&signature).map_err(|_|"无法保存组件签名")?;std::fs::rename(&partial,self.executable()).map_err(|_|"组件安装失败")})();let _=std::fs::remove_file(partial);result?;
        Ok(())
    }
    pub async fn action(&self,action:&str)->Result<Snapshot,String>{
        if action=="stop"{self.stop().await?;return Ok(self.snapshot())}
        if self.busy.swap(true,Ordering::SeqCst){return Err("组件操作进行中".into())}let _busy=Busy(self);
        match action {
            "setup"=>{
                self.verify_installed()?;
                let mut command=tokio::process::Command::new(self.executable());command.arg("--setup").kill_on_drop(true).stdin(std::process::Stdio::null()).stdout(std::process::Stdio::null()).stderr(std::process::Stdio::null());
                #[cfg(windows)] command.creation_flags(0x08000000);
                let result=tokio::time::timeout(std::time::Duration::from_secs(5),command.status()).await.map_err(|_|"组件设置超时")?.map_err(|_|"组件设置无法打开")?;
                if !result.success(){return Err("组件设置无法打开".into())}Ok(self.snapshot())
            },
            "install"=>{
                if self.snapshot().installed{return Ok(self.snapshot())}
                let client=download_client()?;
                let manifest=download(&client,&format!("{BASE}latest.json"),8192).await?;
                let signature=download(&client,&format!("{BASE}latest.json.sig"),2048).await?;verify(&manifest,&signature)?;let o=offer(&manifest)?;
                let bytes=download(&client,&o.url,o.size as usize).await?;
                if bytes.len()!=o.size as usize || format!("{:x}",Sha256::digest(&bytes))!=o.sha256{return Err("组件内容校验失败".into())}
                self.stop().await?;
                self.install_verified(&manifest,&signature,&bytes)?;
                self.set_delivery_status("idle","手柄组件已安装");self.announce();Ok(self.snapshot())
            },
            "uninstall"=>{
                self.stop().await?;
                if self.root.exists(){let meta=std::fs::symlink_metadata(&self.root).map_err(|_|"组件目录不可用")?;if meta.file_type().is_symlink(){return Err("组件目录无效".into())}
                for name in ["linkos-gamepad.exe","manifest.json","manifest.sig","download.partial"]{let p=self.root.join(name);if p.exists(){if !std::fs::symlink_metadata(&p).map_err(|_|"组件文件不可用")?.is_file(){return Err("组件文件无效".into())}std::fs::remove_file(p).map_err(|_|"组件文件仍被占用，请稍后重试")?;}}
                std::fs::remove_dir(&self.root).map_err(|_|"组件目录含其他文件，未删除未知内容")?;}
                self.set_delivery_status("idle","手柄组件已卸载");self.announce();Ok(self.snapshot())
            },
            _=>Err("组件操作无效".into())
        }
    }
}
#[cfg(test)]mod tests{use super::*;#[test]fn rejects_untrusted_location_and_signature(){let b=br#"{"v":1,"module":"gamepad","platform":"windows-x86_64","version":"1.0.0","url":"https://evil.invalid/a.exe","size":10,"sha256":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}"#;assert!(offer(b).is_err());assert!(verify(b,b"fake").is_err());}}

#[cfg(test)] mod lifecycle_tests {
    use super::*;
    #[test]fn cold_component_https_client(){
        // A fresh test process prevents other networking tests masking missing initialization.
        if std::env::var_os("LINKOS_TEST_GAMEPAD_TLS_COLD").is_some(){
            assert!(rustls::crypto::CryptoProvider::get_default().is_none());
            assert!(download_client().is_ok());
            assert!(rustls::crypto::CryptoProvider::get_default().is_some());
        }else{
            let result=std::process::Command::new(std::env::current_exe().unwrap()).args(["--exact","module_packages::lifecycle_tests::cold_component_https_client","--nocapture"]).env("LINKOS_TEST_GAMEPAD_TLS_COLD","1").output().unwrap();
            assert!(result.status.success(),"{}",String::from_utf8_lossy(&result.stderr));
        }
    }
    #[tokio::test]
    #[ignore="explicit local signed package; no download, production installation, setup or driver install"]
    async fn signed_optional_package_runtime_and_independent_removal(){
        let package=std::path::PathBuf::from(std::env::var("LINKOS_GAMEPAD_PACKAGE").expect("signed fixture path"));
        let manifest=std::fs::read(package.join("windows-x86_64/latest.json")).unwrap();let signature=std::fs::read(package.join("windows-x86_64/latest.json.sig")).unwrap();let offer=offer(&manifest).unwrap();
        let bytes=std::fs::read(package.join("windows-x86_64").join(offer.version).join("linkos-gamepad.exe")).unwrap();
        let root=std::env::temp_dir().join(format!("linkos-signed-module-{}",std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap().as_nanos()));let hub=Hub::new(root.clone());
        let mut changed=bytes.clone();changed[0]^=1;assert!(hub.install_verified(&manifest,&signature,&changed).is_err());assert!(!hub.root.exists());
        hub.install_verified(&manifest,&signature,&bytes).unwrap();hub.verify_installed().unwrap();
        let(guard,mut output)=hub.attach("signed-package-test-session".into());output.recv().await.unwrap();
        hub.route("signed-package-test-session",r#"{"v":1,"type":"module_open","module":"gamepad","id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}"#).unwrap();
        let message=tokio::time::timeout(std::time::Duration::from_secs(10),output.recv()).await.unwrap().unwrap().into_text().unwrap();let status:serde_json::Value=serde_json::from_str(&message).unwrap();
        if status["phase"]=="ready" {
            hub.route("signed-package-test-session",r#"{"v":1,"type":"module_input","module":"gamepad","id":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","payload":"{\"v\":1,\"seq\":1,\"buttons\":4096,\"lx\":1000,\"ly\":0,\"rx\":0,\"ry\":0,\"lt\":32,\"rt\":0}"}"#).unwrap();
            let reply=tokio::time::timeout(std::time::Duration::from_secs(2),output.recv()).await.unwrap().unwrap().into_text().unwrap();assert!(reply.contains("module_reply"));println!("SIGNED_MODULE_DEVICE_READY");
        }else{assert_eq!(status["phase"],"failed");assert!(status["detail"].as_str().unwrap().contains("ViGEmBus"));println!("SIGNED_MODULE_DRIVER_NOT_INSTALLED_REJECTED");}
        hub.action("uninstall").await.unwrap();assert!(!hub.snapshot().installed);assert!(!hub.snapshot().active);drop(guard);drop(hub);std::fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test]async fn uninstall_preserves_main_data_and_no_automatic_install(){
        let root=std::env::temp_dir().join(format!("linkos-module-remove-{}",std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap().as_nanos()));
        std::fs::create_dir_all(&root).unwrap();std::fs::write(root.join("identity.dpapi"),b"isolated test identity").unwrap();
        let hub=Hub::new(root.clone());assert!(!hub.snapshot().installed);assert!(!hub.root.exists());
        std::fs::create_dir_all(&hub.root).unwrap();std::fs::write(hub.executable(),b"not executable").unwrap();
        assert!(hub.verify_installed().is_err());hub.action("uninstall").await.unwrap();
        assert!(!hub.root.exists());assert_eq!(std::fs::read(root.join("identity.dpapi")).unwrap(),b"isolated test identity");
        std::fs::remove_dir_all(root).unwrap();
    }
    #[test]fn operation_api_rejects_paths_urls_and_unknown_actions(){
        use crate::desktop_operations::route;
        assert!(route("POST","/v1/modules/gamepad/action",br#"{"action":"uninstall"}"#).is_ok());
        for b in [br#"{"action":"shell"}"#.as_slice(),br#"{"action":"install","url":"https://invalid"}"#.as_slice(),br#"{}"#.as_slice()]{assert!(route("POST","/v1/modules/gamepad/action",b).is_err())}
    }
}
