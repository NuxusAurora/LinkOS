//! One user-confirmed batch, backed by the existing authenticated transfer engine.
use serde::Serialize;
use std::{path::{Path,PathBuf},sync::{Arc,Mutex,atomic::{AtomicBool,Ordering}},time::{Duration,Instant}};
#[derive(Clone,Debug,Serialize)]pub struct FileRow{pub name:String,pub size:u64,pub phase:String,pub bytes:u64}
#[derive(Clone,Debug,Serialize)]pub struct Batch{pub id:String,pub phase:String,pub device:String,pub files:Vec<FileRow>,pub done:usize,pub detail:String}
struct Pending{row:Batch,paths:Vec<PathBuf>,cancel:Arc<AtomicBool>,created:Instant}
pub struct Hub{state:Mutex<Option<Pending>>,fixtures:Option<PathBuf>}
pub fn validate(paths:&[String],fixtures:Option<&Path>)->Result<Vec<FileRow>,String>{
    if paths.is_empty()||paths.len()>20{return Err("每次请选择 1–20 个文件".into())}
    if paths.iter().map(String::len).sum::<usize>()>12000{return Err("文件路径过长，请减少所选文件".into())}
    if serde_json::to_vec(&serde_json::json!({"paths":paths})).map_err(|_|"文件选择编码失败")?.len()>16384{return Err("文件路径过长，请减少所选文件".into())}
    let mut seen=std::collections::BTreeSet::new();let mut rows=Vec::new();
    let root=fixtures.map(|p|p.canonicalize().map_err(|_|"测试文件目录不存在".to_string())).transpose()?;
    for text in paths{
        if text.is_empty()||text.len()>4096||text.chars().any(char::is_control){return Err("文件路径无效".into())}
        let p=Path::new(text);
        use std::path::{Component,Prefix};
        if !p.is_absolute()||!matches!(p.components().next(),Some(Component::Prefix(prefix))if matches!(prefix.kind(),Prefix::Disk(_)|Prefix::VerbatimDisk(_)))||text.chars().filter(|c|*c==':').count()!=1{return Err("请选择本机的普通文件".into())}
        crate::runtime_config::reject_links(p)?;
        let resolved=p.canonicalize().map_err(|_|"所选文件已移动或不可读")?;
        if root.as_ref().is_some_and(|root|!resolved.starts_with(root)){return Err("测试发送只能使用当前实例 fixtures 文件".into())}
        if !seen.insert(resolved.to_string_lossy().to_lowercase()){return Err("所选文件重复".into())}
        let meta=std::fs::metadata(&resolved).map_err(|_|"所选文件不可读")?;
        if !meta.is_file()||meta.len()>crate::transfer_protocol::MAX_FILE{return Err(format!("请选择不超过 {} 的普通文件", crate::transfer_protocol::MAX_FILE_LABEL))}
        let name=p.file_name().and_then(|n|n.to_str()).ok_or("文件名称无效")?.to_string();
        if !crate::transfer_protocol::valid_name(&name){return Err("文件名不支持，请缩短或修改后重试".into())}
        rows.push(FileRow{name,size:meta.len(),phase:"pending".into(),bytes:0});
    }Ok(rows)
}
impl Hub{
    pub fn new(fixtures:Option<PathBuf>)->Arc<Self>{Arc::new(Self{state:Mutex::new(None),fixtures})}
    fn expire(p:&mut Pending){if p.row.phase=="pending"&&p.created.elapsed()>Duration::from_secs(300){p.paths.clear();p.row.phase="failed".into();p.row.detail="文件选择已过期，请重新右键发送".into();for f in &mut p.row.files{f.phase="not_sent".into();}}}
    pub fn snapshot(&self)->Option<Batch>{let mut s=self.state.lock().unwrap();s.as_mut().map(|p|{Self::expire(p);p.row.clone()})}
    pub fn enqueue(&self,paths:Vec<String>)->Result<Batch,String>{
        let rows=validate(&paths,self.fixtures.as_deref())?;
        let mut s=self.state.lock().map_err(|_|"发送状态不可用")?;
        if let Some(p)=s.as_mut(){Self::expire(p);if ["pending","sending"].contains(&p.row.phase.as_str()){return Err("请先处理当前右键发送，再选择其他文件".into())}}
        let row=Batch{id:crate::peripheral_protocol::random_id(),phase:"pending".into(),device:String::new(),files:rows,done:0,detail:String::new()};
        *s=Some(Pending{row:row.clone(),paths:paths.into_iter().map(PathBuf::from).collect(),cancel:Arc::new(AtomicBool::new(false)),created:Instant::now()});Ok(row)
    }
    fn begin(&self,id:&str,device:&str)->Result<(Vec<PathBuf>,Arc<AtomicBool>),String>{
        if device.len()!=64||!device.bytes().all(|c|c.is_ascii_hexdigit()&&!c.is_ascii_uppercase()){return Err("请选择接收设备".into())}
        let mut s=self.state.lock().map_err(|_|"发送状态不可用")?;let p=s.as_mut().filter(|p|p.row.id==id).ok_or("文件选择已失效")?;Self::expire(p);
        if p.row.phase!="pending"{return Err("此批文件已处理，请勿重复发送".into())}
        validate(&p.paths.iter().map(|p|p.to_string_lossy().into_owned()).collect::<Vec<_>>(),self.fixtures.as_deref())?;
        p.row.phase="sending".into();p.row.device=device.into();p.row.detail="正在准备发送".into();Ok((std::mem::take(&mut p.paths),p.cancel.clone()))
    }
    pub fn dismiss(&self,id:&str)->Result<(),String>{let mut s=self.state.lock().map_err(|_|"发送状态不可用")?;let p=s.as_mut().filter(|p|p.row.id==id).ok_or("文件选择已失效")?;if p.row.phase=="sending"{return Err("请先取消或等待发送结束".into())}*s=None;Ok(())}
    pub fn cancel(&self,id:&str)->Result<(),String>{let mut s=self.state.lock().map_err(|_|"发送状态不可用")?;let p=s.as_mut().filter(|p|p.row.id==id).ok_or("文件选择已失效")?;p.cancel.store(true,Ordering::Release);p.paths.clear();if p.row.phase=="pending"{p.row.phase="cancelled".into();p.row.detail="已取消发送".into();for f in &mut p.row.files{f.phase="not_sent".into();}}Ok(())}
    fn update(&self,id:&str,index:usize,phase:&str,bytes:u64,detail:&str){let mut s=self.state.lock().unwrap();if let Some(p)=s.as_mut().filter(|p|p.row.id==id&&p.row.phase=="sending"){if let Some(f)=p.row.files.get_mut(index){f.phase=phase.into();f.bytes=bytes;}p.row.done=p.row.files.iter().filter(|f|f.phase=="completed").count();p.row.detail=detail.into();}}
    fn finish(&self,id:&str,result:Result<(),String>,cancelled:bool){let mut s=self.state.lock().unwrap();if let Some(p)=s.as_mut().filter(|p|p.row.id==id){p.paths.clear();p.row.phase=if p.row.done==p.row.files.len(){"completed"}else if cancelled{"cancelled"}else if result.is_ok(){"completed"}else{"failed"}.into();p.row.detail=if p.row.phase=="completed"{"全部文件已发送".into()}else{result.err().unwrap_or_else(||"已取消，剩余文件未发送".into())};for f in &mut p.row.files{if f.phase!="completed"{f.phase=if cancelled{"cancelled"}else if f.phase=="pending"{"not_sent"}else if f.phase=="rejected"{"rejected"}else{"failed"}.into();}}}}
    pub fn send(self:&Arc<Self>,id:String,device:String,files:Arc<crate::transfer::Hub>)->Result<(),String>{
        let(paths,cancel)=self.begin(&id,&device)?;let hub=self.clone();
        tokio::spawn(async move{let result=hub.run(&id,&device,paths,&cancel,&files).await;hub.finish(&id,result,cancel.load(Ordering::Acquire));});Ok(())
    }
    async fn run(&self,id:&str,device:&str,paths:Vec<PathBuf>,cancel:&AtomicBool,files:&Arc<crate::transfer::Hub>)->Result<(),String>{
        for(index,path)in paths.into_iter().enumerate(){
            if cancel.load(Ordering::Acquire){return Err("已取消，剩余文件未发送".into())}
            let f=files.clone();let d=device.to_string();
            self.update(id,index,"preparing",0,"正在准备发送");
            let handle=tokio::task::spawn_blocking(move||f.send_tracked(&d,path)).await.map_err(|_|"文件发送未开始")??;
            // Dropping this uniquely owned handle only cancels this transfer, including preparation.
            let deadline=Instant::now()+Duration::from_secs(7200);self.update(id,index,"preparing",0,"正在准备发送");
            loop{
                if cancel.load(Ordering::Acquire){return Err("已取消，剩余文件未发送".into())}
                if !handle.connected(){return Err("接收设备已断开，剩余文件未发送".into())}
                if Instant::now()>deadline{return Err("传输超时，剩余文件未发送".into())}
                let row=handle.snapshot();
                let Some(row)=row.filter(|p|p.device_id==device&&p.id==handle.id&&p.direction=="send")else{tokio::time::sleep(Duration::from_millis(100)).await;continue};
                self.update(id,index,&row.phase,row.bytes,&row.detail);
                if row.phase=="completed"{break}
                if ["failed","rejected","cancelled"].contains(&row.phase.as_str()){return Err(format!("{}；剩余文件未发送",row.detail))}
                tokio::time::sleep(Duration::from_millis(100)).await;
            }
        }Ok(())
    }
}
#[cfg(test)]mod tests{
    use super::*;
    fn fixture()->(PathBuf,Vec<String>){let dir=std::env::temp_dir().join(format!("linkos-shell-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir_all(&dir).unwrap();let paths=["空格 文件.txt","emoji 🐦.txt"].iter().map(|n|{let p=dir.join(n);std::fs::write(&p,b"").unwrap();p.to_str().unwrap().to_owned()}).collect();(dir,paths)}
    #[test]fn selection_is_atomic_bounded_and_private(){let(dir,paths)=fixture();let h=Hub::new(Some(dir.clone()));let b=h.enqueue(paths.clone()).unwrap();assert_eq!(b.files.len(),2);assert!(!serde_json::to_string(&b).unwrap().contains(&dir.to_string_lossy().to_string()));assert!(h.enqueue(paths.clone()).is_err());h.dismiss(&b.id).unwrap();for invalid in [vec![],vec![paths[0].clone();21],vec![paths[0].clone(),paths[0].clone()],vec![paths[0].clone(),dir.join("gone.txt").to_str().unwrap().into()],vec![dir.to_str().unwrap().into()],vec!["relative.txt".into()]]{assert!(h.enqueue(invalid).is_err());assert!(h.snapshot().is_none())}std::fs::remove_dir_all(dir).unwrap();}
    #[test]fn confirmation_is_once_and_pins_target(){let(dir,paths)=fixture();let h=Hub::new(None);let b=h.enqueue(paths).unwrap();assert!(h.begin(&b.id,"").is_err());assert!(h.begin("wrong",&"a".repeat(64)).is_err());let(_,cancel)=h.begin(&b.id,&"a".repeat(64)).unwrap();assert!(h.begin(&b.id,&"b".repeat(64)).is_err());assert_eq!(h.snapshot().unwrap().device,"a".repeat(64));assert!(h.dismiss(&b.id).is_err());h.cancel(&b.id).unwrap();assert!(cancel.load(Ordering::Acquire));h.finish(&b.id,Err("cancelled".into()),true);assert_eq!(h.snapshot().unwrap().phase,"cancelled");h.dismiss(&b.id).unwrap();assert!(h.snapshot().is_none());std::fs::remove_dir_all(dir).unwrap();}
    #[test]fn expiry_and_test_confinement(){let(dir,paths)=fixture();let h=Hub::new(Some(dir.join("not-created")));assert!(h.enqueue(paths.clone()).is_err());let h=Hub::new(None);let b=h.enqueue(paths).unwrap();h.state.lock().unwrap().as_mut().unwrap().created=Instant::now()-Duration::from_secs(301);assert_eq!(h.snapshot().unwrap().phase,"failed");assert!(h.begin(&b.id,&"a".repeat(64)).is_err());assert!(h.state.lock().unwrap().as_ref().unwrap().paths.is_empty());std::fs::remove_dir_all(dir).unwrap();}
    #[tokio::test]async fn disconnected_target_fails_without_falling_back(){let(dir,paths)=fixture();let h=Hub::new(None);let b=h.enqueue(paths).unwrap();let files=crate::transfer::Hub::new(dir.join("state"),dir.join("received"));h.send(b.id.clone(),"a".repeat(64),files.clone()).unwrap();tokio::time::timeout(Duration::from_secs(3),async{while h.snapshot().unwrap().phase=="sending"{tokio::time::sleep(Duration::from_millis(10)).await}}).await.unwrap();assert_eq!(h.snapshot().unwrap().phase,"failed");assert_eq!(h.snapshot().unwrap().done,0);assert!(files.snapshot().tasks.is_empty());std::fs::remove_dir_all(dir).unwrap();}
    async fn settled(h:&Hub){tokio::time::timeout(Duration::from_secs(3),async{while h.snapshot().unwrap().phase=="sending"{tokio::time::sleep(Duration::from_millis(10)).await}}).await.unwrap();}
    async fn wire(rx:&mut tokio::sync::mpsc::Receiver<tokio_tungstenite::tungstenite::Message>)->crate::transfer_protocol::Control{crate::transfer_protocol::Control::parse(tokio::time::timeout(Duration::from_secs(3),rx.recv()).await.unwrap().unwrap().to_text().unwrap()).unwrap()}
    #[tokio::test]async fn batch_uses_real_engine_sequentially_and_keeps_completed_results(){
        use crate::transfer_protocol::Control;use tokio_tungstenite::tungstenite::Message;
        let(dir,paths)=fixture();let h=Hub::new(None);let b=h.enqueue(paths).unwrap();let files=crate::transfer::Hub::new(dir.join("state"),dir.join("received"));let device="a".repeat(64);let(guard,mut rx)=files.attach("shell-session".into(),device.clone(),"Phone".into(),true);h.send(b.id.clone(),device,files.clone()).unwrap();
        for _ in 0..2{let offer=wire(&mut rx).await;assert!(matches!(offer,Control::Offer{..}));assert!(rx.try_recv().is_err());let id=offer.id().to_owned();files.route("shell-session",Message::Text(Control::Accept{v:1,id:id.clone()}.text().into())).unwrap();assert!(matches!(wire(&mut rx).await,Control::Finish{..}));files.route("shell-session",Message::Text(Control::Complete{v:1,id}.text().into())).unwrap();}
        settled(&h).await;let row=h.snapshot().unwrap();assert_eq!(row.phase,"completed");assert_eq!(row.done,2);assert!(row.files.iter().all(|f|f.phase=="completed"));assert!(h.send(b.id.clone(),"b".repeat(64),files.clone()).is_err());drop(guard);std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn cancelling_batch_does_not_send_remaining_or_cancel_later_work(){
        use crate::transfer_protocol::Control;let(dir,paths)=fixture();let h=Hub::new(None);let b=h.enqueue(paths.clone()).unwrap();let files=crate::transfer::Hub::new(dir.join("state"),dir.join("received"));let device="a".repeat(64);let(guard,mut rx)=files.attach("s".into(),device.clone(),"Phone".into(),true);h.send(b.id.clone(),device.clone(),files.clone()).unwrap();let first=wire(&mut rx).await;h.cancel(&b.id).unwrap();settled(&h).await;assert_eq!(h.snapshot().unwrap().phase,"cancelled");let cancelled=wire(&mut rx).await;assert!(matches!(cancelled,Control::Cancel{..}));assert_eq!(first.id(),cancelled.id());assert!(rx.try_recv().is_err());let later=files.send_tracked(&device,PathBuf::from(&paths[0])).unwrap();assert_eq!(wire(&mut rx).await.id(),later.id);drop(later);drop(guard);std::fs::remove_dir_all(dir).unwrap();
    }
    #[tokio::test]async fn loss_of_original_connection_stops_batch(){let(dir,paths)=fixture();let h=Hub::new(None);let b=h.enqueue(paths).unwrap();let files=crate::transfer::Hub::new(dir.join("state"),dir.join("received"));let device="a".repeat(64);let(guard,mut rx)=files.attach("s".into(),device.clone(),"Phone".into(),true);h.send(b.id,device.clone(),files.clone()).unwrap();let _=wire(&mut rx).await;drop(guard);let(other,_)=files.attach("other".into(),device,"Phone".into(),true);settled(&h).await;assert_eq!(h.snapshot().unwrap().phase,"failed");assert_eq!(h.snapshot().unwrap().done,0);drop(other);std::fs::remove_dir_all(dir).unwrap();}
    #[tokio::test]async fn slot_limit_is_a_terminal_batch_failure(){
        let(dir,paths)=fixture();let files=crate::transfer::Hub::new(dir.join("state"),dir.join("received"));let mut guards=Vec::new();let mut receivers=Vec::new();
        for key in ["b","c"]{let device=key.repeat(64);let(guard,mut rx)=files.attach(key.into(),device.clone(),"Other".into(),true);files.send_path(&device,PathBuf::from(&paths[0])).unwrap();let _=wire(&mut rx).await;guards.push(guard);receivers.push(rx);}
        let device="a".repeat(64);let(guard,_)=files.attach("batch".into(),device.clone(),"Target".into(),true);let h=Hub::new(None);let batch=h.enqueue(paths).unwrap();h.send(batch.id,device,files).unwrap();settled(&h).await;let row=h.snapshot().unwrap();assert_eq!(row.phase,"failed");assert_eq!(row.done,0);assert!(row.detail.contains("两个文件"));assert_eq!(row.files[0].phase,"failed");drop(guard);drop(guards);drop(receivers);std::fs::remove_dir_all(dir).unwrap();
    }
}
