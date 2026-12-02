//! Album workflow owns final copies and confirmation, while peripherals owns authenticated I/O.
use crate::{peripherals::{Hub as Phone, ResultRow}, peripheral_protocol::{random_id, Entry}};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::{collections::{HashSet,VecDeque}, fs::{self, File, OpenOptions}, io::{Read, Write}, path::{Path, PathBuf}, sync::{Arc, Mutex}, time::{Duration, Instant}};

#[derive(Clone, Serialize, Deserialize)]
pub struct Saved { pub entry:String, pub name:String, pub size:u64, pub sha256:String, pub path:String, pub cleaned:bool }
#[derive(Clone, Serialize, Default)]
pub struct Snapshot {
    pub id:String, pub device:String, pub directory:String, pub phase:String, pub detail:String,
    pub total:usize, pub completed:usize, pub failed:usize, pub cleaned:usize, pub bytes:u64,
    pub current:String, pub errors:Vec<String>, pub can_cleanup:bool,
    pub listed:usize, pub selected:usize, pub pause_requested:bool,
}
struct Job { view:Snapshot, files:Vec<Saved>, entries:Vec<Entry>, selected:HashSet<String>, cancelled:bool, request:String, token:String, worker:bool, cleaning:bool, paused_from:String, cleaning_from_pause:bool, thumbnail_scope:String, thumbnail_request:String, thumbnails:VecDeque<(String,String)> }
#[derive(Clone,Debug,Deserialize)] #[serde(deny_unknown_fields)]
pub struct ThumbnailQuery {pub id:String,pub entry:String}
impl ThumbnailQuery {pub fn valid(&self)->bool{crate::peripheral_protocol::valid_id(&self.id) && crate::peripheral_protocol::valid_id(&self.entry)}}
#[derive(Clone,Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct CatalogQuery {pub id:String,#[serde(default)]pub offset:usize,pub from:Option<u64>,pub to:Option<u64>}
#[derive(Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Selection {pub id:String,pub entries:Vec<String>,pub selected:bool}
impl Selection {pub fn valid(&self)->bool{crate::peripheral_protocol::valid_id(&self.id) && !self.entries.is_empty() && self.entries.len()<=100 && self.entries.iter().all(|s|crate::peripheral_protocol::valid_id(s))}}
#[derive(Debug,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct RangeSelection {pub id:String,pub from:Option<u64>,pub to:Option<u64>,pub selected:bool}
impl RangeSelection {pub fn query(&self)->CatalogQuery{CatalogQuery{id:self.id.clone(),offset:0,from:self.from,to:self.to}}}
impl CatalogQuery {
    pub fn valid(&self)->bool {crate::peripheral_protocol::valid_id(&self.id) && self.offset<=20000 && self.from.unwrap_or(0)<self.to.unwrap_or(u64::MAX)}
    fn matches(&self,e:&Entry)->bool {self.from.is_none_or(|n|e.modified>=n) && self.to.is_none_or(|n|e.modified<n)}
}
#[derive(Serialize)]
pub struct CatalogRow {#[serde(flatten)]pub entry:Entry,pub selected:bool}
#[derive(Serialize)]
pub struct CatalogPage {pub entries:Vec<CatalogRow>,pub total:usize,pub next:Option<usize>,pub selected:usize,pub selected_filtered:usize}
pub struct Hub { phone:Arc<Phone>, job:Mutex<Option<Job>>, confined:Option<PathBuf>, thumbnail_gate:tokio::sync::Mutex<()> }
struct ThumbnailRequest<'a>{hub:&'a Hub,device:String,id:String}
impl Drop for ThumbnailRequest<'_>{fn drop(&mut self){
    {let mut lock=self.hub.job.lock().unwrap();if let Some(j)=lock.as_mut(){if j.thumbnail_request==self.id{j.thumbnail_request.clear();}}}
    let _=self.hub.phone.request(&self.device,"stop",&self.id,0,None);
}}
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
    pub fn new(phone:Arc<Phone>)->Arc<Self>{Arc::new(Self{phone,job:Mutex::new(None),confined:None,thumbnail_gate:tokio::sync::Mutex::new(())})}
    pub fn confined(phone:Arc<Phone>,root:PathBuf)->Arc<Self>{Arc::new(Self{phone,job:Mutex::new(None),confined:Some(root),thumbnail_gate:tokio::sync::Mutex::new(())})}
    pub fn snapshot(&self)->Snapshot {self.job.lock().unwrap().as_ref().map(|j|j.view.clone()).unwrap_or_default()}
    fn available(&self)->Result<(),String>{
        if self.job.lock().unwrap().as_ref().is_some_and(|j|j.worker || j.cleaning || matches!(j.view.phase.as_str(),"selecting"|"paused"|"cleaning")) {return Err("已有相册任务，请先停止".into())}Ok(())
    }
    fn initialize(&self,device:String,directory:String,id:String)->Result<String,String>{
        if device.len()!=64 || !device.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b)){return Err("请选择可信手机".into())}
        let mut lock=self.job.lock().unwrap();
        if lock.as_ref().is_some_and(|j|j.worker || j.cleaning || matches!(j.view.phase.as_str(),"selecting"|"paused"|"cleaning")){return Err("已有相册任务，请先停止".into())}
        let view=Snapshot{id:id.clone(),device,directory,phase:"listing".into(),detail:"正在读取图片和视频".into(),..Default::default()};
        *lock=Some(Job{view,files:vec![],entries:vec![],selected:HashSet::new(),cancelled:false,request:String::new(),token:String::new(),worker:true,cleaning:false,paused_from:String::new(),cleaning_from_pause:false,thumbnail_scope:String::new(),thumbnail_request:String::new(),thumbnails:VecDeque::new()});Ok(id)
    }
    pub fn scan(self:&Arc<Self>,device:String)->Result<String,String>{
        let id=self.initialize(device,String::new(),random_id())?;let hub=self.clone();
        // Synchronous Tauri commands run on the UI thread without a Tokio context.
        tauri::async_runtime::spawn(async move{match hub.read_catalog().await{Ok(())=>hub.update(|j|{j.worker=false;j.view.pause_requested=false;j.view.phase=if j.cancelled{"cancelled"}else{"selecting"}.into();j.view.detail=if j.cancelled{"已停止，手机原文件保留"}else{"请选择要备份的项目"}.into();}),Err(e)=>hub.end(Err(e),false)}});Ok(id)
    }
    pub fn catalog(&self,q:&CatalogQuery)->Result<CatalogPage,String>{
        if !q.valid(){return Err("相册筛选无效".into())}
        let lock=self.job.lock().unwrap();let j=lock.as_ref().filter(|j|j.view.id==q.id && !j.cancelled).ok_or("相册清单已失效")?;
        let rows:Vec<_>=j.entries.iter().filter(|e|q.matches(e)).collect();
        let entries=rows.iter().skip(q.offset).take(100).map(|e|CatalogRow{entry:(*e).clone(),selected:j.selected.contains(&e.id)}).collect();
        Ok(CatalogPage{entries,total:rows.len(),next:(q.offset+100<rows.len()).then_some(q.offset+100),selected:j.selected.len(),selected_filtered:rows.iter().filter(|e|j.selected.contains(&e.id)).count()})
    }
    pub async fn thumbnail(&self,q:&ThumbnailQuery)->Result<Option<String>,String>{
        if !q.valid(){return Err("缩略图参数无效".into());}
        let _gate=self.thumbnail_gate.lock().await;
        let (device,scope,cached)={
            let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==q.id && !j.cancelled && j.view.phase=="selecting").ok_or("相册清单已失效")?;
            if !j.entries.iter().any(|e|e.id==q.entry){return Err("相册条目已失效".into());}
            let cached=j.thumbnails.iter().position(|(id,_)|id==&q.entry).and_then(|i|j.thumbnails.remove(i));
            let data=cached.as_ref().map(|(_,data)|data.clone());if let Some(row)=cached{j.thumbnails.push_back(row);}
            (j.view.device.clone(),j.thumbnail_scope.clone(),data)
        };
        if scope.is_empty() || self.phone.album_thumbnail_scope(&device).as_deref()!=Some(scope.as_str()) {
            let mut lock=self.job.lock().unwrap();if let Some(j)=lock.as_mut().filter(|j|j.view.id==q.id){j.thumbnails.clear();}return Ok(None);
        }
        if let Some(data)=cached{return Ok(Some(data));}
        let id=self.phone.album_request(&device,"album_thumbnail",&q.entry,0,"")?;
        let _request=ThumbnailRequest{hub:self,device:device.clone(),id:id.clone()};
        {let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==q.id && !j.cancelled && j.view.phase=="selecting").ok_or("相册清单已失效")?;j.thumbnail_request=id.clone();}
        let deadline=Instant::now()+Duration::from_secs(5);
        loop {
            let valid=self.job.lock().unwrap().as_ref().is_some_and(|j|j.view.id==q.id && !j.cancelled && j.view.phase=="selecting");
            if !valid || self.phone.album_thumbnail_scope(&device).as_deref()!=Some(scope.as_str()){return Ok(None);}
            match self.phone.take_thumbnail(&device,&id){
                Ok(Some(data))=>{
                    if self.phone.album_thumbnail_scope(&device).as_deref()!=Some(scope.as_str()){return Ok(None);}
                    let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==q.id && !j.cancelled && j.view.phase=="selecting").ok_or("相册清单已失效")?;
                    j.thumbnails.push_back((q.entry.clone(),data.clone()));while j.thumbnails.len()>128{j.thumbnails.pop_front();}return Ok(Some(data));
                },
                Err(e)=>{let mut lock=self.job.lock().unwrap();if let Some(j)=lock.as_mut().filter(|j|j.view.id==q.id){j.thumbnails.clear();}return Err(e);},
                Ok(None)=>{},
            }
            if Instant::now()>=deadline{return Err("缩略图读取超时".into());}
            tokio::time::sleep(Duration::from_millis(50)).await;
        }
    }
    pub fn select(&self,id:&str,ids:&[String],selected:bool)->Result<(),String>{
        if ids.is_empty() || ids.len()>100{return Err("每次最多选择100项".into())}
        let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==id && j.view.phase=="selecting" && !j.worker && !j.cancelled).ok_or("当前不能修改选择")?;
        let known:HashSet<_>=j.entries.iter().map(|e|e.id.as_str()).collect();
        if ids.iter().any(|id|!known.contains(id.as_str())){return Err("相册条目已失效".into())}
        for id in ids {if selected {j.selected.insert(id.clone());}else{j.selected.remove(id);}}
        j.view.selected=j.selected.len();Ok(())
    }
    pub fn select_range(&self,q:&CatalogQuery,selected:bool)->Result<(),String>{
        if !q.valid() || q.offset!=0{return Err("相册筛选无效".into())}
        let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==q.id && j.view.phase=="selecting" && !j.worker && !j.cancelled).ok_or("当前不能修改选择")?;
        for e in j.entries.iter().filter(|e|q.matches(e)){if selected {j.selected.insert(e.id.clone());}else{j.selected.remove(&e.id);}}
        j.view.selected=j.selected.len();Ok(())
    }
    fn directory(&self,directory:PathBuf,id:&str)->Result<PathBuf,String>{
        if !directory.is_absolute() || !directory.is_dir(){return Err("请选择已有的电脑备份文件夹".into())}
        let base=directory.canonicalize().map_err(|_|"备份目录不可用")?;
        if let Some(root)=&self.confined {let root=root.canonicalize().map_err(|_|"测试实例目录不可用")?;if !base.starts_with(root){return Err("测试实例只能写入本实例目录".into())}}
        let dir=base.join(format!("LinkOS-Album-{id}"));fs::create_dir(&dir).map_err(|_|"无法创建备份文件夹")?;Ok(dir)
    }
    pub fn begin(self:&Arc<Self>,id:&str,directory:PathBuf)->Result<(),String>{
        let entries:Vec<Entry>={let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==id && j.view.phase=="selecting" && !j.worker && !j.cancelled).ok_or("相册选择已失效")?;
            if j.selected.is_empty(){return Err("请至少选择一项".into())}j.worker=true;j.thumbnails.clear();j.entries.iter().filter(|e|j.selected.contains(&e.id)).cloned().collect()};
        let dir=match self.directory(directory,id){Ok(dir)=>dir,Err(e)=>{self.update(|j|{j.worker=false;if j.cancelled{j.view.phase="cancelled".into();}});return Err(e)}};
        let cancelled={let mut lock=self.job.lock().unwrap();let j=lock.as_mut().unwrap();if j.cancelled{j.worker=false;j.view.phase="cancelled".into();true}else{j.view.directory=dir.to_string_lossy().into();j.view.total=entries.len();j.view.phase="backing_up".into();false}};
        if cancelled{let _=fs::remove_dir(&dir);return Err("已停止，手机原文件保留".into())}
        let hub=self.clone();tauri::async_runtime::spawn(async move{let result=hub.backup_entries(entries).await;hub.end(result,false);});Ok(())
    }
    pub fn pause(&self,id:&str)->Result<(),String>{
        let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==id && j.worker && !j.cancelled && matches!(j.view.phase.as_str(),"listing"|"backing_up"|"verifying"|"paused")).ok_or("当前任务不能暂停")?;
        j.view.pause_requested=true;if j.view.phase!="paused"{j.view.detail="正在暂停，等待当前项目完成校验".into();}Ok(())
    }
    pub fn resume(&self,id:&str)->Result<(),String>{
        let mut lock=self.job.lock().unwrap();let j=lock.as_mut().filter(|j|j.view.id==id && j.view.phase=="paused" && j.worker && !j.cancelled).ok_or("当前任务不能继续")?;
        j.view.pause_requested=false;j.view.can_cleanup=false;j.view.phase=std::mem::take(&mut j.paused_from);j.token.clear();Ok(())
    }
    async fn checkpoint(&self,phase:&str)->Result<(),String>{
        loop {self.check()?;let paused={let mut lock=self.job.lock().unwrap();let j=lock.as_mut().unwrap();if j.view.pause_requested {
            if j.view.phase!="cleaning"{j.paused_from=phase.into();j.view.phase="paused".into();j.view.detail=if j.view.cleaned>0{"已暂停，电脑备份保留"}else{"已暂停，手机原文件保留"}.into();j.view.can_cleanup=j.files.iter().any(|f|!f.cleaned);}
            true
        }else{false}};if !paused{return Ok(())}tokio::time::sleep(Duration::from_millis(100)).await;}
    }
    pub fn start(self:&Arc<Self>,device:String,directory:PathBuf)->Result<String,String>{
        if device.len()!=64 || !device.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b)){return Err("请选择可信手机".into())}
        self.available()?;let id=random_id();let dir=self.directory(directory,&id)?;
        let id=self.initialize(device,dir.to_string_lossy().into(),id)?;
        let hub=self.clone();tauri::async_runtime::spawn(async move{let result=hub.backup().await;hub.end(result,false);});Ok(id)
    }
    fn check(&self)->Result<(),String>{if self.job.lock().unwrap().as_ref().is_some_and(|j|!j.cancelled){Ok(())}else{Err("已取消，手机原文件保留".into())}}
    fn update(&self,f:impl FnOnce(&mut Job)){if let Some(j)=self.job.lock().unwrap().as_mut(){f(j)}}
    pub fn cancel(&self,id:&str)->Result<(),String>{
        let (device,requests)={let mut s=self.job.lock().unwrap();let j=s.as_mut().filter(|j|j.view.id==id).ok_or("备份任务已失效")?;j.cancelled=true;j.token.clear();j.thumbnails.clear();j.view.can_cleanup=false;j.view.pause_requested=false;if !j.worker && j.view.phase!="cleaning"{j.view.phase="cancelled".into();j.view.detail="已停止，手机原文件保留".into();}(j.view.device.clone(),[j.request.clone(),j.thumbnail_request.clone()])};
        for request in requests {if !request.is_empty(){let _=self.phone.request(&device,"stop",&request,0,None);}}Ok(())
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
    async fn read_catalog(&self)->Result<(),String>{
        // Authentication can publish connected before the extension hello is routed.
        // Wait for readiness without sending/retrying any mutating operation.
        let device=self.snapshot().device;let deadline=Instant::now()+Duration::from_secs(15);
        while !self.phone.snapshot().devices.contains(&device) {
            self.check()?;if Instant::now()>=deadline{return Err("手机工具尚未就绪，请确认两端已更新并重新连接".into())}
            tokio::time::sleep(Duration::from_millis(100)).await;
        }
        let scope=self.phone.album_thumbnail_scope(&device).unwrap_or_default();self.update(|j|j.thumbnail_scope=scope);
        let mut entries=Vec::new();let mut offset=0;
        loop {self.checkpoint("listing").await?;let page=self.request("album","",offset,"",false).await?;
            for e in page.entries {if e.directory || !(e.mime.starts_with("image/") || e.mime.starts_with("video/")) || entries.iter().any(|x:&Entry|x.id==e.id){return Err("手机相册清单无效".into())}entries.push(e)}
            self.update(|j|{j.view.listed=entries.len();j.view.detail="正在读取图片和视频".into();});
            match page.next{Some(n) if n>offset && n<=20000=>offset=n,None=>break,_=>return Err("相册分页无效".into())}
            if entries.len()>20000{return Err("相册超过本次上限".into())}
        }
        entries.sort_by(|a,b|b.modified.cmp(&a.modified).then_with(||a.id.cmp(&b.id)));
        self.update(|j|j.entries=entries);self.checkpoint("listing").await?;Ok(())
    }
    async fn backup(self:&Arc<Self>)->Result<(),String>{
        self.read_catalog().await?;
        let entries={let mut lock=self.job.lock().unwrap();let j=lock.as_mut().unwrap();j.selected=j.entries.iter().map(|e|e.id.clone()).collect();j.view.selected=j.selected.len();j.view.total=j.entries.len();j.entries.clone()};
        self.backup_entries(entries).await
    }
    async fn backup_entries(&self,entries:Vec<Entry>)->Result<(),String>{
        for entry in entries {
            self.checkpoint("backing_up").await?;self.update(|j|{j.view.current=entry.name.clone();j.view.detail="正在备份到电脑".into();j.view.phase="backing_up".into()});
            if let Err(error)=self.save(&entry).await {
                self.check()?;self.update(|j|{j.view.failed+=1;if j.view.errors.len()<20{j.view.errors.push(format!("{}：{}",entry.name,error));}});
            }
        }
        self.checkpoint("backing_up").await?;self.persist().await?;Ok(())
    }
    async fn save(&self,entry:&Entry)->Result<(),String>{
        if entry.size>crate::transfer_protocol::MAX_FILE{return Err(format!("超过单文件 {} 上限，手机原文件保留", crate::transfer_protocol::MAX_FILE_LABEL))}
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
        if cleanup{j.cleaning=false;}
        if cleanup && j.cleaning_from_pause && !j.cancelled {j.cleaning_from_pause=false;j.view.phase="paused".into();j.view.detail=result.err().unwrap_or("已暂停，清理结束，电脑备份保留".into());j.view.can_cleanup=j.files.iter().any(|f|!f.cleaned);return;}
        if !cleanup{j.worker=false;}j.view.pause_requested=false;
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
        j.cleaning=true;j.cleaning_from_pause=j.view.phase=="paused";j.token.clear();j.view.can_cleanup=false;j.view.phase="cleaning".into();j.view.detail="请在手机完成系统确认".into();drop(lock);
        let hub=self.clone();tauri::async_runtime::spawn(async move{let result=hub.clean().await;hub.end(result,true);});Ok(())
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
    async fn fixture()->(PathBuf,Arc<Hub>,tokio::task::JoinHandle<()>) {fixture_mode(false).await}
    async fn fixture_mode(pause_after_first:bool)->(PathBuf,Arc<Hub>,tokio::task::JoinHandle<()>) {
        let root=std::env::temp_dir().join(random_id());fs::create_dir_all(&root).unwrap();
        let files=crate::transfer::Hub::new(root.join("state"),root.join("received"));let phone=Phone::new(root.join("state"),files.clone());
        let (file_guard,mut file_out)=files.attach("album-test".into(),"a".repeat(64),"Phone".into(),false);
        let (guard,mut controls)=phone.attach("album-test".into(),"a".repeat(64),"Wi-Fi");
        phone.route("album-test",r#"{"v":1,"type":"peripheral_hello","features":["folders","album_backup"]}"#).unwrap();
        let hub=Hub::new(phone.clone());
        let workflow=hub.clone();
        let responder=tokio::spawn(async move {
            let _guards=(guard,file_guard);
            let mut thumbnail_count=0u8;
            while let Some(message)=controls.recv().await {
                let j:serde_json::Value=serde_json::from_str(message.to_text().unwrap()).unwrap();let id=j["id"].as_str().unwrap();let op=j["op"].as_str().unwrap();
                let reply=|phase:&str|serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":op,"phase":phase,"detail":"fixture"}).to_string();
                match op {
                    "album_thumbnail"=>{
                        thumbnail_count=thumbnail_count.wrapping_add(1);tokio::time::sleep(Duration::from_millis(200)).await;
                        let mut jpeg=vec![];image::codecs::jpeg::JpegEncoder::new(&mut jpeg).encode_image(&image::RgbImage::from_pixel(8,8,image::Rgb([thumbnail_count*20,70,180]))).unwrap();
                        let mut bytes=b"LPAV\x01\x01\0\0".to_vec();for i in 0..16{bytes.push(u8::from_str_radix(&id[i*2..i*2+2],16).unwrap());}bytes.extend_from_slice(&0u32.to_be_bytes());bytes.extend_from_slice(&0u64.to_be_bytes());bytes.extend_from_slice(&jpeg);
                        phone.media("album-test",&bytes).unwrap();phone.route("album-test",&reply("completed")).unwrap();
                    }
                    "album"=>{
                        let rows=vec![Entry{id:"b".repeat(32),name:"photo.jpg".into(),directory:false,size:3,mime:"image/jpeg".into(),modified:1},Entry{id:"c".repeat(32),name:"video.mp4".into(),directory:false,size:3,mime:"video/mp4".into(),modified:1}];
                        phone.route("album-test",&serde_json::json!({"v":1,"type":"peripheral_listing","id":id,"entries":rows,"next":null}).to_string()).unwrap();phone.route("album-test",&reply("completed")).unwrap();
                    }
                    "album_fetch"=>{
                        let tid=random_id();phone.route("album-test",&serde_json::json!({"v":1,"type":"peripheral_delivery","id":id,"transfer":tid}).to_string()).unwrap();
                        let data=b"abc";let offer=Control::Offer{resume:false, v:1,id:tid.clone(),name:format!("{tid}.bin"),size:3,sha256:format!("{:x}",Sha256::digest(data)),content:None};
                        files.route("album-test",Message::Text(offer.text().into())).unwrap();
                        assert!(matches!(Control::parse(file_out.recv().await.unwrap().to_text().unwrap()).unwrap(),Control::Accept{..}));
                        files.route("album-test",Message::Binary(fp::chunk(&tid,0,data).unwrap().into())).unwrap();file_out.recv().await.unwrap();
                        files.route("album-test",Message::Text(Control::Finish{v:1,id:tid}.text().into())).unwrap();file_out.recv().await.unwrap();
                    }
                    "album_verify"=>{assert_eq!(j["sha256"],format!("{:x}",Sha256::digest(b"abc")));if pause_after_first && workflow.snapshot().completed==0{workflow.pause(&workflow.snapshot().id).unwrap();}phone.route("album-test",&reply("completed")).unwrap();}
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
    #[tokio::test] async fn thumbnails_cache_only_within_the_catalog_and_never_grant_backup_or_cleanup(){
        let(root,h,responder)=fixture().await;let id=h.scan("a".repeat(64)).unwrap();settled(&h).await;
        let q=ThumbnailQuery{id:id.clone(),entry:"b".repeat(32)};
        let first=h.thumbnail(&q).await.unwrap().unwrap();assert_eq!(h.thumbnail(&q).await.unwrap().unwrap(),first,"provider returns a different image for each actual request");
        assert_eq!(h.job.lock().unwrap().as_ref().unwrap().thumbnails.len(),1);
        assert_eq!(h.snapshot().selected,0);assert_eq!(h.snapshot().completed,0);assert!(!h.snapshot().can_cleanup);assert!(h.prepare(&id).is_err());
        assert!(h.phone.snapshot().requests.iter().all(|r|r.op!="album_thumbnail" && r.op!="album_fetch"));
        assert!(h.thumbnail(&ThumbnailQuery{id:id.clone(),entry:"f".repeat(32)}).await.is_err());
        h.cancel(&id).unwrap();assert!(h.thumbnail(&q).await.is_err());let next=h.scan("a".repeat(64)).unwrap();settled(&h).await;
        assert_ne!(h.thumbnail(&ThumbnailQuery{id:next.clone(),entry:q.entry.clone()}).await.unwrap().unwrap(),first,"new batch must not reuse an old thumbnail");
        h.phone.revoke(&"a".repeat(64));assert!(h.thumbnail(&ThumbnailQuery{id:next,entry:q.entry}).await.unwrap().is_none());
        assert!(h.job.lock().unwrap().as_ref().unwrap().thumbnails.is_empty());
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn dropping_a_thumbnail_future_stops_its_phone_request_and_releases_the_gate(){
        let(root,h,responder)=fixture().await;let id=h.scan("a".repeat(64)).unwrap();settled(&h).await;
        let hub=h.clone();let query=ThumbnailQuery{id:id.clone(),entry:"b".repeat(32)};
        let worker=tokio::spawn(async move{hub.thumbnail(&query).await});
        let request=tokio::time::timeout(Duration::from_secs(2),async{loop{let request=h.job.lock().unwrap().as_ref().unwrap().thumbnail_request.clone();if !request.is_empty(){break request}tokio::time::sleep(Duration::from_millis(1)).await;}}).await.unwrap();
        worker.abort();let _=worker.await;assert!(h.phone.take_thumbnail(&"a".repeat(64),&request).is_err());
        assert!(h.job.lock().unwrap().as_ref().unwrap().thumbnail_request.is_empty());
        let result=tokio::time::timeout(Duration::from_secs(3),h.thumbnail(&ThumbnailQuery{id,entry:"c".repeat(32)})).await.unwrap().unwrap();assert!(result.is_some());
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn workflow_launchers_accept_threads_without_a_tokio_runtime(){
        let(root,h,responder)=fixture().await;
        let hub=h.clone();let id=std::thread::spawn(move||{assert!(tokio::runtime::Handle::try_current().is_err());hub.scan("a".repeat(64)).unwrap()}).join().unwrap();
        settled(&h).await;assert_eq!(h.snapshot().phase,"selecting");assert_eq!(h.snapshot().listed,2);
        h.select(&id,&["b".repeat(32)],true).unwrap();
        let hub=h.clone();let batch=id.clone();let directory=root.clone();std::thread::spawn(move||hub.begin(&batch,directory).unwrap()).join().unwrap();
        settled(&h).await;assert_eq!(h.snapshot().phase,"completed");assert_eq!(h.snapshot().completed,1);assert_eq!(h.snapshot().cleaned,0);
        let confirmation=h.prepare(&id).unwrap();let hub=h.clone();std::thread::spawn(move||hub.cleanup(&id,&confirmation.token).unwrap()).join().unwrap();
        settled(&h).await;assert_eq!(h.snapshot().phase,"cleaned");assert_eq!(h.snapshot().cleaned,1);
        let hub=h.clone();let directory=root.clone();std::thread::spawn(move||hub.start("a".repeat(64),directory).unwrap()).join().unwrap();
        settled(&h).await;assert_eq!(h.snapshot().completed,2);assert_eq!(h.snapshot().cleaned,0);
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn catalog_selection_starts_empty_filters_dates_and_only_transfers_selected(){
        let(root,h,responder)=fixture().await;let id=h.scan("a".repeat(64)).unwrap();settled(&h).await;
        assert_eq!(h.snapshot().phase,"selecting");assert_eq!(h.snapshot().listed,2);assert_eq!(h.snapshot().selected,0);assert!(h.begin(&id,root.clone()).is_err());
        let q=CatalogQuery{id:id.clone(),offset:0,from:Some(1),to:Some(2)};
        let page=h.catalog(&q).unwrap();assert_eq!(page.total,2);assert_eq!(page.selected,0);
        assert!(h.select(&id,&["d".repeat(32)],true).is_err());
        h.select_range(&q,true).unwrap();assert_eq!(h.snapshot().selected,2);
        h.select(&id,&["c".repeat(32)],false).unwrap();assert_eq!(h.snapshot().selected,1);
        let empty=CatalogQuery{from:Some(2),to:Some(3),..q.clone()};assert_eq!(h.catalog(&empty).unwrap().total,0);
        let inverted=CatalogQuery{from:Some(2),to:Some(2),..q.clone()};assert!(h.catalog(&inverted).is_err());
        h.begin(&id,root.clone()).unwrap();assert!(h.select_range(&q,false).is_err());settled(&h).await;
        assert_eq!(h.snapshot().completed,1);assert_eq!(h.snapshot().total,1);assert_eq!(h.snapshot().cleaned,0);
        let fetches=h.phone.snapshot().requests.into_iter().filter(|r|r.op=="album_fetch").collect::<Vec<_>>();assert_eq!(fetches.len(),1);assert_eq!(fetches[0].entry,"b".repeat(32));
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn pause_waits_for_verified_copy_cleanup_stays_paused_and_resume_keeps_remaining(){
        let(root,h,responder)=fixture_mode(true).await;let id=h.start("a".repeat(64),root.clone()).unwrap();settled(&h).await;
        assert_eq!(h.snapshot().phase,"paused");assert_eq!(h.snapshot().completed,1);assert!(h.snapshot().can_cleanup);
        assert!(h.scan("a".repeat(64)).is_err());tokio::time::sleep(Duration::from_millis(180)).await;
        assert_eq!(h.phone.snapshot().requests.iter().filter(|r|r.op=="album_fetch").count(),1);
        let c=h.prepare(&id).unwrap();assert_eq!(c.count,1);h.cleanup(&id,&c.token).unwrap();assert!(h.resume(&id).is_err());settled(&h).await;
        assert_eq!(h.snapshot().phase,"paused");assert_eq!(h.snapshot().cleaned,1);assert!(!h.snapshot().can_cleanup);
        tokio::time::sleep(Duration::from_millis(150)).await;assert_eq!(h.snapshot().detail,"已暂停，电脑备份保留");
        h.resume(&id).unwrap();settled(&h).await;assert_eq!(h.snapshot().completed,2);assert_eq!(h.snapshot().cleaned,1);
        assert!(h.cleanup(&id,&c.token).is_err());
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn catalog_pages_are_bounded_and_range_selection_preserves_other_dates(){
        let(root,h,responder)=fixture().await;let id=h.scan("a".repeat(64)).unwrap();settled(&h).await;
        h.update(|j|{j.entries=(0..205).map(|n|Entry{id:format!("{n:032x}"),name:format!("{n}.jpg"),directory:false,size:1,mime:"image/jpeg".into(),modified:n}).collect();j.view.listed=205;});
        let q=CatalogQuery{id:id.clone(),offset:0,from:None,to:None};let page=h.catalog(&q).unwrap();assert_eq!(page.entries.len(),100);assert_eq!(page.next,Some(100));
        let tail=h.catalog(&CatalogQuery{offset:200,..q.clone()}).unwrap();assert_eq!(tail.entries.len(),5);assert_eq!(tail.next,None);
        h.select(&id,&[format!("{:032x}",1)],true).unwrap();let range=CatalogQuery{from:Some(100),to:Some(120),..q.clone()};h.select_range(&range,true).unwrap();assert_eq!(h.snapshot().selected,21);
        let selected=h.catalog(&range).unwrap();assert_eq!(selected.total,20);assert_eq!(selected.selected_filtered,20);h.select_range(&range,false).unwrap();assert_eq!(h.snapshot().selected,1);
        h.cancel(&id).unwrap();responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
    #[tokio::test] async fn listing_pause_can_cancel_without_sending_requests_or_blocking_next_batch(){
        let(root,h,responder)=fixture().await;let id=h.scan("a".repeat(64)).unwrap();h.pause(&id).unwrap();settled(&h).await;
        assert_eq!(h.snapshot().phase,"paused");assert_eq!(h.snapshot().listed,0);assert!(!h.snapshot().can_cleanup);
        h.cancel(&id).unwrap();tokio::time::timeout(Duration::from_secs(2),async{while h.job.lock().unwrap().as_ref().unwrap().worker{tokio::time::sleep(Duration::from_millis(20)).await;}}).await.unwrap();
        assert_eq!(h.snapshot().phase,"cancelled");assert!(h.resume(&id).is_err());
        let next=h.scan("a".repeat(64)).unwrap();settled(&h).await;assert!(h.catalog(&CatalogQuery{id,offset:0,from:None,to:None}).is_err());h.cancel(&next).unwrap();
        responder.abort();let _=responder.await;drop(h);fs::remove_dir_all(root).unwrap();
    }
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
