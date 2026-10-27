use crate::{games::{Hub,Snapshot,GAME},signed_payload::{verify,download,download_client}};
use base64::{Engine,engine::general_purpose::STANDARD};
use serde::{Deserialize,Serialize};
use sha2::{Digest,Sha256};
use std::{path::{Path,PathBuf},sync::{Arc,atomic::Ordering},io::Read};
const BASE:&str="https://nuxusaurora.cn/updates/linkos/games/sky-island/windows-x86_64/";
const MAX:usize=32*1024*1024;
#[derive(Deserialize)]#[serde(deny_unknown_fields)]
struct Offer{v:u8,module:String,platform:String,version:String,url:String,size:u64,sha256:String}
fn offer(b:&[u8])->Result<Offer,String>{
 let o:Offer=serde_json::from_slice(b).map_err(|_|"游戏清单无效")?;
 if o.v!=1||o.module!=GAME||o.platform!="windows-x86_64"||o.size==0||o.size>MAX as u64||o.version.len()>32||version(&o.version).is_none()||o.sha256.len()!=64||!o.sha256.bytes().all(|b|b.is_ascii_digit()||(b'a'..=b'f').contains(&b))||o.url!=format!("{BASE}{}/linkos-sky-island.exe",o.version){return Err("游戏清单字段无效".into())}Ok(o)
}
fn version(s:&str)->Option<[u32;3]>{if s.split('.').any(|p|p.is_empty()||!p.bytes().all(|b|b.is_ascii_digit())){return None}let v=s.split('.').map(str::parse::<u32>).collect::<Result<Vec<_>,_>>().ok()?;v.try_into().ok()}
fn read(path:&Path,max:usize)->Result<Vec<u8>,String>{
 crate::runtime_config::reject_links(path)?;
 let m=std::fs::symlink_metadata(path).map_err(|_|"游戏文件缺失")?;
 if !m.is_file()||m.len()>max as u64{return Err("游戏文件无效".into())}
 let mut bytes=Vec::new();std::fs::File::open(path).map_err(|_|"游戏文件不可读")?.take(max as u64+1).read_to_end(&mut bytes).map_err(|_|"游戏文件不可读")?;
 if bytes.len()>max{return Err("游戏文件过大".into())}Ok(bytes)
}
fn check_payload(o:&Offer,b:&[u8])->Result<(),String>{if b.len()!=o.size as usize||format!("{:x}",Sha256::digest(b))!=o.sha256{Err("游戏下载校验失败".into())}else{Ok(())}}
#[derive(Deserialize,Serialize)]#[serde(deny_unknown_fields)]
struct Record{manifest:String,signature:String}
struct Package{offer:Offer,path:PathBuf}
struct Busy<'a>(&'a Hub);impl Drop for Busy<'_>{fn drop(&mut self){self.0.busy.store(false,Ordering::SeqCst);if self.0.snapshot().phase=="updating"{self.0.status("idle","操作已停止")}}}

impl Hub{
 fn package(&self)->Result<Package,String>{
  let record=self.root.join("active.json");
  let (b,sig,new)=if record.exists(){let r:Record=serde_json::from_slice(&read(&record,16384)?).map_err(|_|"游戏记录无效")?;(STANDARD.decode(r.manifest).map_err(|_|"游戏记录无效")?,STANDARD.decode(r.signature).map_err(|_|"游戏记录无效")?,true)}
   else{(read(&self.root.join("manifest.json"),8192)?,read(&self.root.join("manifest.sig"),2048)?,false)};
  if b.len()>8192||sig.len()>2048{return Err("游戏记录过大".into())}verify(&b,&sig)?;let o=offer(&b)?;
  let path=if new{self.root.join("versions").join(&o.sha256).join("linkos-sky-island.exe")}else{self.root.join("linkos-sky-island.exe")};
  Ok(Package{offer:o,path})
 }
 pub(crate)fn installed_version(&self)->Option<String>{self.package().ok().map(|p|p.offer.version)}
 pub(crate)fn package_executable(&self)->PathBuf{self.package().map(|p|p.path).unwrap_or_else(|_|self.root.join("linkos-sky-island.exe"))}
 pub(crate)fn verify_installed(&self)->Result<(),String>{let p=self.package()?;check_payload(&p.offer,&read(&p.path,MAX)?)}

 // The signed active record is the commit point. A crash before it leaves the old package selected.
 fn activate(&self,b:&[u8],sig:&[u8],payload:&[u8])->Result<(),String>{
  verify(b,sig)?;let o=offer(b)?;check_payload(&o,payload)?;
  let folder=self.root.join("versions").join(&o.sha256);let path=folder.join("linkos-sky-island.exe");
  let record=self.root.join("active.json");let pending=self.root.join("active.pending");
  for p in [&self.root,&folder,&path,&record,&pending]{crate::runtime_config::reject_links(p)?;}
  std::fs::create_dir_all(&folder).map_err(|_|"游戏目录不可用")?;
  let reused=path.exists()&&read(&path,MAX).and_then(|v|check_payload(&o,&v)).is_ok();
  let result=(||{
   if !reused{let mut f=std::fs::OpenOptions::new().create(true).truncate(true).write(true).open(&path).map_err(|_|"游戏保存失败")?;use std::io::Write;f.write_all(payload).and_then(|_|f.sync_all()).map_err(|_|"游戏保存失败")?;}
   let data=serde_json::to_vec(&Record{manifest:STANDARD.encode(b),signature:STANDARD.encode(sig)}).map_err(|_|"游戏记录无效")?;
   crate::trust::atomic_write(&record,&data)
  })();
  if result.is_err(){let _=std::fs::remove_file(self.root.join("active.pending"));if !reused{let _=std::fs::remove_file(&path);let _=std::fs::remove_dir(&folder);}return result;}
  // Post-commit cleanup never invalidates a successfully activated package.
  let _=self.prune_versions(Some(&o.sha256));
  for name in ["linkos-sky-island.exe","manifest.json","manifest.sig","download.partial"]{let p=self.root.join(name);if p.exists()&&crate::runtime_config::reject_links(&p).is_ok(){let _=std::fs::remove_file(p);}}
  Ok(())
 }
 fn prune_versions(&self,keep:Option<&str>)->Result<(),String>{
  let root=self.root.join("versions");if !root.exists(){return Ok(())}crate::runtime_config::reject_links(&root)?;
  for row in std::fs::read_dir(&root).map_err(|_|"游戏缓存不可读")?{
   let row=row.map_err(|_|"游戏缓存不可读")?;let name=row.file_name().to_string_lossy().to_string();
   if name.len()!=64||!name.bytes().all(|b|b.is_ascii_digit()||(b'a'..=b'f').contains(&b)){return Err("游戏缓存有未知内容".into())}
   let folder=row.path();crate::runtime_config::reject_links(&folder)?;if !folder.is_dir(){return Err("游戏缓存无效".into())}if keep==Some(name.as_str()){continue}
   let files=std::fs::read_dir(&folder).map_err(|_|"游戏缓存不可读")?.collect::<Result<Vec<_>,_>>().map_err(|_|"游戏缓存不可读")?;
   if files.iter().any(|f|f.file_name()!="linkos-sky-island.exe"){return Err("游戏缓存有未知内容".into())}
   for f in files{crate::runtime_config::reject_links(&f.path())?;std::fs::remove_file(f.path()).map_err(|_|"游戏缓存仍被占用")?;}
   std::fs::remove_dir(folder).map_err(|_|"游戏缓存仍被占用")?;
  }
  if keep.is_none(){std::fs::remove_dir(root).map_err(|_|"游戏缓存仍被占用")?;}Ok(())
 }
 pub async fn action(self:&Arc<Self>,action:&str)->Result<Snapshot,String>{
  if action=="stop"{self.stop().await?;return Ok(self.snapshot())}
  if self.busy.swap(true,Ordering::SeqCst){return Err("游戏操作进行中".into())}let _busy=Busy(self);
  match action{
   "open"=>self.start().await?,
   "install"|"update"=>{
    let old=if action=="update"{if self.snapshot().active{return Err("请先停止游戏再更新".into())}Some(self.package()?)}else{if self.snapshot().installed{return Ok(self.snapshot())}None};
    self.status("updating",if old.is_some(){"正在检查更新…"}else{"正在下载…"});
    let delivery:Result<(),String>=async{
     let c=download_client()?;let b=download(&c,&format!("{BASE}latest.json"),8192).await?;let sig=download(&c,&format!("{BASE}latest.json.sig"),2048).await?;
     verify(&b,&sig)?;let o=offer(&b)?;
     if let Some(old)=&old{
      if o.version==old.offer.version&&o.sha256==old.offer.sha256&&o.size==old.offer.size{self.status("idle","已是最新版本");return Ok(())}
      if version(&o.version)<=version(&old.offer.version){return Err("服务器游戏版本无效，已保留当前版本".into())}
     }
     self.status("updating",if old.is_some(){"正在更新…"}else{"正在下载…"});
     let payload=download(&c,&o.url,o.size as usize).await?;check_payload(&o,&payload)?;
     self.stop().await?;self.activate(&b,&sig,&payload)?;
     self.status("idle",if old.is_some(){"游戏已更新"}else{"已下载"});Ok(())
    }.await;
    if let Err(e)=delivery{self.status("idle",if old.is_some(){"更新失败，已保留当前版本"}else{"下载失败"});return Err(e)}
   },
   "uninstall"=>{
    self.stop().await?;if self.root.exists(){crate::runtime_config::reject_links(&self.root)?;self.prune_versions(None)?;
     for name in ["linkos-sky-island.exe","manifest.json","manifest.sig","download.partial","active.json","active.pending"]{let p=self.root.join(name);if p.exists(){crate::runtime_config::reject_links(&p)?;std::fs::remove_file(p).map_err(|_|"游戏文件被占用，请重试")?;}}
     std::fs::remove_dir(&self.root).map_err(|_|"游戏目录有未知文件，未移除")?;
    }self.status("idle","未下载");
   },_=>return Err("游戏操作无效".into())
  }Ok(self.snapshot())
 }
}

#[cfg(test)]mod tests{
 use super::*;
 #[test]fn wrong_sources_and_extra_fields_rejected(){let b=br#"{"v":1,"module":"sky-island","platform":"windows-x86_64","version":"1.0.0","url":"https://evil.invalid/game.exe","size":10,"sha256":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}"#;assert!(offer(b).is_err());assert!(verify(b,b"fake").is_err());}
 #[test]fn versions_compare_numerically_and_reject_invalid_components(){assert!(version("1.10.0")>version("1.9.9"));for s in ["1.2","1.2.3.4","1.-2.3","1.x.3","4294967296.0.0"]{assert!(version(s).is_none())}}
 #[tokio::test]async fn update_requires_existing_package_and_does_not_create_files(){let p=std::env::temp_dir().join(format!("linkos-game-update-{}",crate::session::now()));let h=Hub::new(p.clone());assert!(h.action("update").await.is_err());assert!(!h.root.exists());}
 #[test]fn corrupted_record_never_falls_back_to_legacy_executable(){let p=std::env::temp_dir().join(format!("linkos-game-record-{}",crate::session::now()));let h=Hub::new(p.clone());std::fs::create_dir_all(&h.root).unwrap();std::fs::write(h.root.join("active.json"),b"{}").unwrap();std::fs::write(h.root.join("linkos-sky-island.exe"),b"not executed").unwrap();assert!(h.package().is_err());assert!(h.verify_installed().is_err());std::fs::remove_dir_all(p).unwrap();}
 #[test]fn unknown_version_cache_is_never_deleted(){let p=std::env::temp_dir().join(format!("linkos-game-cache-{}",crate::session::now()));let h=Hub::new(p.clone());let f=h.root.join("versions/user-files");std::fs::create_dir_all(&f).unwrap();std::fs::write(f.join("keep.txt"),b"keep").unwrap();assert!(h.prune_versions(None).is_err());assert_eq!(std::fs::read(f.join("keep.txt")).unwrap(),b"keep");std::fs::remove_dir_all(p).unwrap();}
 #[tokio::test]#[ignore="explicit real signed old/new optional game fixtures, no production state"]
 async fn signed_update_is_atomic_preserves_old_on_failure_and_accepts_legacy(){
  fn fixture(name:&str)->(Vec<u8>,Vec<u8>,Vec<u8>){let root=PathBuf::from(std::env::var(name).expect("signed fixture path")).join("windows-x86_64");let b=read(&root.join("latest.json"),8192).unwrap();let s=read(&root.join("latest.json.sig"),2048).unwrap();let o=offer(&b).unwrap();let payload=read(&root.join(&o.version).join("linkos-sky-island.exe"),MAX).unwrap();(b,s,payload)}
  let old=fixture("LINKOS_GAME_UPDATE_OLD");let next=fixture("LINKOS_GAME_UPDATE_NEW");assert_eq!(offer(&old.0).unwrap().version,"1.2.0");assert_eq!(offer(&next.0).unwrap().version,"1.3.0");
  let root=std::env::temp_dir().join(format!("linkos-signed-game-update-{}",std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap().as_nanos()));let h=Hub::new(root.clone());std::fs::create_dir_all(&h.root).unwrap();std::fs::write(root.join("keep.txt"),b"main state sentinel").unwrap();
  std::fs::write(h.root.join("manifest.json"),&old.0).unwrap();std::fs::write(h.root.join("manifest.sig"),&old.1).unwrap();std::fs::write(h.root.join("linkos-sky-island.exe"),&old.2).unwrap();h.verify_installed().unwrap();assert_eq!(h.snapshot().version.as_deref(),Some("1.2.0"));
  let same=h.action("update").await.unwrap();assert_eq!(same.detail,"已是最新版本");assert!(!h.root.join("active.json").exists());
  let mut damaged=next.2.clone();damaged[0]^=1;assert!(h.activate(&next.0,&next.1,&damaged).is_err());h.verify_installed().unwrap();
  std::fs::create_dir(h.root.join("active.pending")).unwrap();assert!(h.activate(&next.0,&next.1,&next.2).is_err());assert_eq!(h.snapshot().version.as_deref(),Some("1.2.0"));h.verify_installed().unwrap();std::fs::remove_dir(h.root.join("active.pending")).unwrap();
  h.activate(&next.0,&next.1,&next.2).unwrap();assert_eq!(h.snapshot().version.as_deref(),Some("1.3.0"));h.verify_installed().unwrap();assert!(!h.root.join("linkos-sky-island.exe").exists());assert!(h.root.join("active.json").is_file());
  h.action("uninstall").await.unwrap();assert!(!h.root.exists());assert_eq!(std::fs::read(root.join("keep.txt")).unwrap(),b"main state sentinel");std::fs::remove_dir_all(root).unwrap();
 }
 #[test]fn cancellation_releases_busy_and_terminal_status(){let h=Hub::new(std::env::temp_dir().join("game-update-drop-test"));h.busy.store(true,Ordering::SeqCst);h.status("updating","正在更新…");{let _b=Busy(&h);}assert!(!h.busy.load(Ordering::SeqCst));assert_eq!(h.snapshot().phase,"idle");assert_eq!(h.snapshot().detail,"操作已停止");}
}
