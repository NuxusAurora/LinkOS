//! Album workflow owns final copies and confirmation, while peripherals owns authenticated I/O.
use crate::{peripherals::{Hub as Phone, ResultRow}, peripheral_protocol::{random_id, Entry}};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::{fs::{self, File, OpenOptions}, io::{Read, Write}, path::{Path, PathBuf}, sync::{Arc, Mutex}, time::{Duration, Instant}};

#[derive(Clone, Serialize, Deserialize)]
pub struct Saved { pub entry:String, pub name:String, pub size:u64, pub sha256:String, pub path:String, pub cleaned:bool }
#[derive(Clone, Serialize, Default)]
pub struct Snapshot {
    pub id:String, pub device:String, pub directory:String, pub phase:String, pub detail:String,
    pub total:usize, pub completed:usize, pub failed:usize, pub cleaned:usize, pub bytes:u64,
    pub current:String, pub errors:Vec<String>, pub can_cleanup:bool,
}
struct Job { view:Snapshot, files:Vec<Saved>, cancelled:bool, request:String, token:String }
pub struct Hub { phone:Arc<Phone>, job:Mutex<Option<Job>>, confined:Option<PathBuf> }
#[derive(Serialize)]
pub struct Confirmation { pub token:String, pub count:usize, pub bytes:u64, pub directory:String }
fn active(phase:&str)->bool {matches!(phase,"listing"|"backing_up"|"verifying"|"cleaning")}
fn move_file(source:&Path,target:&Path,replace:bool)->Result<(),String>{
    #[cfg(windows)] {
        use std::os::windows::ffi::OsStrExt;
        use windows::{core::PCWSTR,Win32::Storage::FileSystem::{MoveFileExW,MOVEFILE_REPLACE_EXISTING,MOVEFILE_WRITE_THROUGH,MOVE_FILE_FLAGS}};
        let a:Vec<u16>=source.as_os_str().encode_wide().chain(Some(0)).collect();let b:Vec<u16>=target.as_os_str().encode_wide().chain(Some(0)).collect();
        unsafe{MoveFileExW(PCWSTR(a.as_ptr()),PCWSTR(b.as_ptr()),if replace{MOVEFILE_REPLACE_EXISTING|MOVEFILE_WRITE_THROUGH}else{MOVE_FILE_FLAGS(0)})}.map_err(|_|"无法提交备份文件或清单".into())
    }
    #[cfg(not(windows))] {if !replace && target.exists(){return Err("备份文件已存在".into())}fs::rename(source,target).map_err(|_|"无法提交备份".into())}
}
pub fn hash(path:&Path)->Result<(u64,String),String> {
    if !fs::symlink_metadata(path).map_err(|_|"电脑备份文件不可读")?.file_type().is_file(){return Err("备份文件不是普通文件".into())}
    let mut input=File::open(path).map_err(|_|"电脑备份文件无法打开")?;
    let mut digest=Sha256::new();let mut size=0;let mut buffer=[0u8;131072];
    loop {let n=input.read(&mut buffer).map_err(|_|"电脑备份文件读取失败")?;if n==0{break}size+=n as u64;digest.update(&buffer[..n]);}
    Ok((size,format!("{:x}",digest.finalize())))
}
fn verify_saved(file:&Saved,dir:&Path)->Result<(),String> {
    let path=Path::new(&file.path);
    if path.parent().and_then(|p|p.canonicalize().ok()).as_deref()!=Some(dir) {return Err("备份目录已变化，未清理".into())}
    if hash(path)?!=(file.size,file.sha256.clone()){return Err("电脑备份副本已变化，未清理".into())}Ok(())
}
impl Hub {
    pub fn new(phone:Arc<Phone>)->Arc<Self>{Arc::new(Self{phone,job:Mutex::new(None),confined:None})}
    pub fn confined(phone:Arc<Phone>,root:PathBuf)->Arc<Self>{Arc::new(Self{phone,job:Mutex::new(None),confined:Some(root)})}
    pub fn snapshot(&self)->Snapshot {self.job.lock().unwrap().as_ref().map(|j|j.view.clone()).unwrap_or_default()}
    pub fn start(self:&Arc<Self>,device:String,directory:PathBuf)->Result<String,String>{
        if device.len()!=64 || !device.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b)){return Err("请选择可信手机".into())}
        if !directory.is_absolute() || !directory.is_dir(){return Err("请选择已有的电脑备份文件夹".into())}
        let base=directory.canonicalize().map_err(|_|"备份目录不可用")?;
        if let Some(root)=&self.confined {let root=root.canonicalize().map_err(|_|"测试实例目录不可用")?;if !base.starts_with(root){return Err("测试实例只能写入本实例目录".into())}}
        let mut lock=self.job.lock().unwrap();
        if lock.as_ref().is_some_and(|j|active(&j.view.phase)){return Err("已有相册任务".into())}
        let id=random_id();let dir=base.join(format!("LinkOS-Album-{id}"));fs::create_dir(&dir).map_err(|_|"无法创建备份文件夹")?;
        let view=Snapshot{id:id.clone(),device,directory:dir.to_string_lossy().into(),phase:"listing".into(),detail:"正在读取图片和视频".into(),..Default::default()};
        *lock=Some(Job{view,files:vec![],cancelled:false,request:String::new(),token:String::new()});drop(lock);
        let hub=self.clone();tokio::spawn(async move{let result=hub.backup().await;hub.end(result,false);});Ok(id)
    }
    fn check(&self)->Result<(),String>{if self.job.lock().unwrap().as_ref().is_some_and(|j|!j.cancelled){Ok(())}else{Err("已取消，手机原文件保留".into())}}
    fn update(&self,f:impl FnOnce(&mut Job)){if let Some(j)=self.job.lock().unwrap().as_mut(){f(j)}}
    pub fn cancel(&self,id:&str)->Result<(),String>{
        let (device,request)={let mut s=self.job.lock().unwrap();let j=s.as_mut().filter(|j|j.view.id==id).ok_or("备份任务已失效")?;j.cancelled=true;j.token.clear();j.view.can_cleanup=false;(j.view.device.clone(),j.request.clone())};
        if !request.is_empty(){let _=self.phone.request(&device,"stop",&request,0,None);}Ok(())
    }
    async fn request(&self,op:&str,entry:&str,offset:u32,digest:&str,ready:bool)->Result<ResultRow,String>{
        self.check()?;let device=self.snapshot().device;
        let id=self.phone.album_request(&device,op,entry,offset,digest)?;
        self.update(|j|j.request=id.clone());if self.check().is_err(){let _=self.phone.request(&device,"stop",&id,0,None);return Err("已取消".into())}let began=Instant::now();
        loop {
            self.check()?;
            let r=self.phone.snapshot().requests.into_iter().find(|r|r.id==id).ok_or("相册请求已失效")?;
            if r.phase=="completed" || (ready && r.phase=="ready"){self.update(|j|{if !ready{j.request.clear()}});return Ok(r)}
            if r.phase=="failed" || r.phase=="stopped" {return Err(r.detail)}
            if began.elapsed()>Duration::from_secs(86400){let _=self.phone.request(&device,"stop",&id,0,None);return Err("相册请求超时".into())}
            tokio::time::sleep(Duration::from_millis(150)).await;
        }
    }
    async fn backup(self:&Arc<Self>)->Result<(),String>{
        // Authentication can publish connected before the extension hello is routed.
        // Wait for readiness without sending/retrying any mutating operation.
        let device=self.snapshot().device;let deadline=Instant::now()+Duration::from_secs(15);
        while !self.phone.snapshot().devices.contains(&device) {
            self.check()?;if Instant::now()>=deadline{return Err("手机工具尚未就绪，请确认两端已更新并重新连接".into())}
            tokio::time::sleep(Duration::from_millis(100)).await;
        }
        let mut entries=Vec::new();let mut offset=0;
        loop {let page=self.request("album","",offset,"",false).await?;
            for e in page.entries {if e.directory || !(e.mime.starts_with("image/") || e.mime.starts_with("video/")) || entries.iter().any(|x:&Entry|x.id==e.id){return Err("手机相册清单无效".into())}entries.push(e)}
            match page.next{Some(n) if n>offset && n<=20000=>offset=n,None=>break,_=>return Err("相册分页无效".into())}
            if entries.len()>20000{return Err("相册超过本次上限".into())}
        }
        self.update(|j|{j.view.total=entries.len();j.view.phase="backing_up".into()});
        for entry in entries {
            self.check()?;self.update(|j|{j.view.current=entry.name.clone();j.view.detail="正在备份到电脑".into();j.view.phase="backing_up".into()});
            if let Err(error)=self.save(&entry).await {
                self.check()?;self.update(|j|{j.view.failed+=1;if j.view.errors.len()<20{j.view.errors.push(format!("{}：{}",entry.name,error));}});
            }
        }
        self.persist().await?;Ok(())
    }
    async fn save(&self,entry:&Entry)->Result<(),String>{
        if entry.size>2_147_483_648{return Err("超过单文件 2 GiB 上限，手机原文件保留".into())}
        let row=self.request("album_fetch",&entry.id,0,"",false).await?;
        self.check()?;
        let source=PathBuf::from(row.location);let dir=PathBuf::from(self.snapshot().directory);
        // Names generated locally prevent traversal, Windows reserved names and collisions.
        let ext=Path::new(&entry.name).extension().and_then(|x|x.to_str()).filter(|x|x.len()<=12 && x.bytes().all(|c|c.is_ascii_alphanumeric())).unwrap_or("bin");
        let path=dir.join(format!("{}.{ext}",entry.id));let partial=dir.join(format!("{}.partial",entry.id));let expected=entry.size;
        let result=tokio::task::spawn_blocking(move||->Result<Saved,String>{
            let result=(||{
                let original=hash(&source)?;if original.0!=expected{return Err("传输文件大小不一致".into())}
                let mut input=File::open(&source).map_err(|_|"接收文件不可读")?;
                let mut output=OpenOptions::new().write(true).create_new(true).open(&partial).map_err(|_|"无法写入备份，请检查空间")?;
                std::io::copy(&mut input,&mut output).map_err(|_|"备份写入失败，请检查空间")?;output.sync_all().map_err(|_|"备份落盘失败")?;drop(output);
                if hash(&partial)?!=original{return Err("备份副本校验失败".into())}
                move_file(&partial,&path,false)?;
                if hash(&path)?!=original{return Err("最终备份校验失败".into())}
                Ok(Saved{entry:String::new(),name:String::new(),size:original.0,sha256:original.1,path:path.to_string_lossy().into(),cleaned:false})
            })();let _=fs::remove_file(&partial);result
        }).await.map_err(|_|"备份工作线程失败")??;
        self.update(|j|{j.view.phase="verifying".into();j.view.detail="正在核对手机原文件".into()});
        self.request("album_verify",&entry.id,0,&result.sha256,false).await?;
        self.check()?;
        self.update(|j|{j.files.push(Saved{entry:entry.id.clone(),name:entry.name.clone(),..result});j.view.completed+=1;j.view.bytes+=entry.size;});
        if let Err(e)=self.persist().await {self.update(|j|{j.files.retain(|f|f.entry!=entry.id);j.view.completed-=1;j.view.bytes-=entry.size;});return Err(e)}Ok(())
    }
    async fn persist(&self)->Result<(),String>{
        let (dir,body)={let s=self.job.lock().unwrap();let j=s.as_ref().ok_or("任务不存在")?;(PathBuf::from(&j.view.directory),serde_json::to_vec_pretty(&serde_json::json!({"version":1,"device":j.view.device,"batch":j.view.id,"files":j.files})).map_err(|_|"备份清单编码失败")?)};
        tokio::task::spawn_blocking(move||{let temp=dir.join(format!("manifest-{}.partial",random_id()));let result=(||{let mut f=OpenOptions::new().write(true).create_new(true).open(&temp).map_err(|_|"备份清单无法保存")?;f.write_all(&body).map_err(|_|"备份清单写入失败")?;f.sync_all().map_err(|_|"备份清单落盘失败")?;drop(f);move_file(&temp,&dir.join("manifest.json"),true)})();let _=fs::remove_file(temp);result}).await.map_err(|_|"清单工作线程失败")?
    }
    fn end(&self,result:Result<(),String>,cleanup:bool){self.update(|j|{
        j.request.clear();j.view.current.clear();j.token.clear();
        j.view.phase=if j.cancelled{"cancelled"}else if result.is_err(){"failed"}else if cleanup{"cleaned"}else{"completed"}.into();
        j.view.detail=result.err().unwrap_or_else(||if cleanup{"清理结束，电脑备份保留"}else if j.view.failed>0{"备份结束，部分项目失败；手机原文件保留"}else{"备份并校验完成，手机原文件保留"}.into());
        j.view.can_cleanup=!j.cancelled && j.files.iter().any(|f|!f.cleaned);
    })}
    pub fn prepare(&self,id:&str)->Result<Confirmation,String>{
        let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==id && !active(&j.view.phase) && j.view.can_cleanup && !j.cancelled).ok_or("没有可清理的已校验项目")?;
        j.token=random_id();Ok(Confirmation{token:j.token.clone(),count:j.files.iter().filter(|f|!f.cleaned).count(),bytes:j.files.iter().filter(|f|!f.cleaned).map(|f|f.size).sum(),directory:j.view.directory.clone()})
    }
    pub fn cleanup(self:&Arc<Self>,id:&str,token:&str)->Result<(),String>{
        let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==id && !active(&j.view.phase) && !j.cancelled && !j.token.is_empty() && j.token==token).ok_or("清理确认已失效")?;
        j.token.clear();j.view.can_cleanup=false;j.view.phase="cleaning".into();j.view.detail="请在手机完成系统确认".into();drop(lock);
        let hub=self.clone();tokio::spawn(async move{let result=hub.clean().await;hub.end(result,true);});Ok(())
    }
    async fn clean(&self)->Result<(),String>{
        let files=self.job.lock().unwrap().as_ref().unwrap().files.clone();let dir=PathBuf::from(self.snapshot().directory);
        for file in files.into_iter().filter(|f|!f.cleaned) {
            self.check()?;self.update(|j|j.view.current=file.name.clone());
            let copy=file.clone();let base=dir.clone();tokio::task::spawn_blocking(move||verify_saved(&copy,&base)).await.map_err(|_|"校验线程失败")??;
            // The phone grants OS write access without deleting, then waits for this second commit.
            let ready=self.request("album_delete",&file.entry,0,&file.sha256,true).await?;
            let copy=file.clone();let base=dir.clone();let result=tokio::task::spawn_blocking(move||verify_saved(&copy,&base)).await.map_err(|_|"校验线程失败")?;
            if let Err(e)=result {let _=self.phone.request(&self.snapshot().device,"stop",&ready.id,0,None);return Err(e)}
            if let Err(e)=self.request("album_commit",&ready.id,0,&file.sha256,false).await {let _=self.phone.request(&self.snapshot().device,"stop",&ready.id,0,None);return Err(e)}
            self.update(|j|{if let Some(f)=j.files.iter_mut().find(|f|f.entry==file.entry){f.cleaned=true}j.view.cleaned+=1;});self.persist().await?;
        }Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::transfer_protocol::{self as fp,Control};
    use tokio_tungstenite::tungstenite::Message;
    async fn fixture()->(PathBuf,Arc<Hub>,tokio::task::JoinHandle<()>) {
        let root=std::env::temp_dir().join(random_id());fs::create_dir_all(&root).unwrap();
        let files=crate::transfer::Hub::new(root.join("state"),root.join("received"));let phone=Phone::new(root.join("state"),files.clone());
        let (file_guard,mut file_out)=files.attach("album-test".into(),"a".repeat(64),"Phone".into(),false);
        let (guard,mut controls)=phone.attach("album-test".into(),"a".repeat(64),"Wi-Fi");
        phone.route("album-test",r#"{"v":1,"type":"peripheral_hello","features":["folders"]}"#).unwrap();
        let hub=Hub::new(phone.clone());
        let responder=tokio::spawn(async move {
            let _guards=(guard,file_guard);
            while let Some(message)=controls.recv().await {
                let j:serde_json::Value=serde_json::from_str(message.to_text().unwrap()).unwrap();let id=j["id"].as_str().unwrap();let op=j["op"].as_str().unwrap();
                let reply=|phase:&str|serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":op,"phase":phase,"detail":"fixture"}).to_string();
                match op {
                    "album"=>{
                        let rows=vec![Entry{id:"b".repeat(32),name:"photo.jpg".into(),directory:false,size:3,mime:"image/jpeg".into(),modified:1},Entry{id:"c".repeat(32),name:"video.mp4".into(),directory:false,size:3,mime:"video/mp4".into(),modified:1}];
                        phone.route("album-test",&serde_json::json!({"v":1,"type":"peripheral_listing","id":id,"entries":rows,"next":null}).to_string()).unwrap();phone.route("album-test",&reply("completed")).unwrap();
                    }
                    "album_fetch"=>{
                        let tid=random_id();phone.route("album-test",&serde_json::json!({"v":1,"type":"peripheral_delivery","id":id,"transfer":tid}).to_string()).unwrap();
                        let data=b"abc";let offer=Control::Offer{v:1,id:tid.clone(),name:format!("{tid}.bin"),size:3,sha256:format!("{:x}",Sha256::digest(data)),content:None};
                        files.route("album-test",Message::Text(offer.text().into())).unwrap();
                        assert!(matches!(Control::parse(file_out.recv().await.unwrap().to_text().unwrap()).unwrap(),Control::Accept{..}));
                        files.route("album-test",Message::Binary(fp::chunk(&tid,0,data).unwrap().into())).unwrap();file_out.recv().await.unwrap();
                        files.route("album-test",Message::Text(Control::Finish{v:1,id:tid}.text().into())).unwrap();file_out.recv().await.unwrap();
                    }
                    "album_verify"=>{assert_eq!(j["sha256"],format!("{:x}",Sha256::digest(b"abc")));phone.route("album-test",&reply("completed")).unwrap();}
                    "album_delete"=>{phone.route("album-test",&reply("ready")).unwrap();}
                    "album_commit"=>{phone.route("album-test",&reply("completed")).unwrap();let original=j["entry"].as_str().unwrap();phone.route("album-test",&serde_json::json!({"v":1,"type":"peripheral_state","id":original,"op":"album_delete","phase":"completed","detail":"cleaned"}).to_string()).unwrap();}
                    "stop"=>{},
                    _=>panic!("Unexpected operation {op}"),
                }
            }
        });
        (root,hub,responder)
    }
    async fn settled(h:&Hub){tokio::time::timeout(Duration::from_secs(15),async{while active(&h.snapshot().phase){tokio::time::sleep(Duration::from_millis(25)).await;}}).await.unwrap();}
    #[tokio::test] async fn connected_before_extension_hello_waits_without_sending_early_request(){
        let root=std::env::temp_dir().join(random_id());fs::create_dir(&root).unwrap();let files=crate::transfer::Hub::new(root.join("state"),root.join("received"));
        let phone=Phone::new(root.join("state"),files);let(_guard,mut controls)=phone.attach("late".into(),"a".repeat(64),"Wi-Fi");let h=Hub::new(phone.clone());h.start("a".repeat(64),root.clone()).unwrap();
        assert!(tokio::time::timeout(Duration::from_millis(200),controls.recv()).await.is_err());assert_eq!(h.snapshot().phase,"listing");
        phone.route("late",r#"{"v":1,"type":"peripheral_hello","features":["folders"]}"#).unwrap();
        let wire=tokio::time::timeout(Duration::from_secs(2),controls.recv()).await.unwrap().unwrap();let j:serde_json::Value=serde_json::from_str(wire.to_text().unwrap()).unwrap();assert_eq!(j["op"],"album");
        phone.route("late",&serde_json::json!({"v":1,"type":"peripheral_listing","id":j["id"],"entries":[],"next":null}).to_string()).unwrap();
        phone.route("late",&serde_json::json!({"v":1,"type":"peripheral_state","id":j["id"],"op":"album","phase":"completed","detail":"empty"}).to_string()).unwrap();
        settled(&h).await;assert_eq!(h.snapshot().phase,"completed");assert!(!h.snapshot().can_cleanup);assert!(controls.try_recv().is_err());drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn image_video_backup_never_deletes_by_default_and_cleanup_requires_one_shot_confirmation(){
        let(root,h,responder)=fixture().await;let id=h.start("a".repeat(64),root.clone()).unwrap();settled(&h).await;
        let s=h.snapshot();assert_eq!(s.phase,"completed","{} {:?}",s.detail,s.errors);assert_eq!(s.completed,2);assert_eq!(s.cleaned,0);assert!(s.can_cleanup);
        assert!(Path::new(&s.directory).join("manifest.json").is_file());assert!(h.cleanup(&id,"").is_err());
        let confirmation=h.prepare(&id).unwrap();assert_eq!(confirmation.count,2);assert_eq!(confirmation.bytes,6);
        h.cleanup(&id,&confirmation.token).unwrap();assert!(h.cleanup(&id,&confirmation.token).is_err());settled(&h).await;
        assert_eq!(h.snapshot().cleaned,2);assert!(!h.snapshot().can_cleanup);assert_eq!(h.snapshot().phase,"cleaned");
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn modified_computer_backup_blocks_cleanup_and_cancel_invalidates_confirmation(){
        let(root,h,responder)=fixture().await;let id=h.start("a".repeat(64),root.clone()).unwrap();settled(&h).await;
        let file=h.job.lock().unwrap().as_ref().unwrap().files.first().unwrap().clone();fs::write(file.path,b"changed").unwrap();let c=h.prepare(&id).unwrap();
        h.cleanup(&id,&c.token).unwrap();settled(&h).await;assert_eq!(h.snapshot().phase,"failed");assert_eq!(h.snapshot().cleaned,0);
        let c=h.prepare(&id).unwrap();h.cancel(&id).unwrap();assert!(h.cleanup(&id,&c.token).is_err());assert!(!h.snapshot().can_cleanup);
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[test] fn changed_or_missing_copy_cannot_clean(){
        let dir=std::env::temp_dir().join(random_id());fs::create_dir(&dir).unwrap();let dir=dir.canonicalize().unwrap();let p=dir.join("image.jpg");fs::write(&p,b"original").unwrap();
        let (size,sha256)=hash(&p).unwrap();let f=Saved{entry:random_id(),name:"image.jpg".into(),size,sha256,path:p.to_string_lossy().into(),cleaned:false};
        assert!(verify_saved(&f,&dir).is_ok());fs::write(&p,b"modified").unwrap();assert!(verify_saved(&f,&dir).is_err());fs::remove_file(&p).unwrap();assert!(verify_saved(&f,&dir).is_err());fs::remove_dir(dir).unwrap();
    }
}
