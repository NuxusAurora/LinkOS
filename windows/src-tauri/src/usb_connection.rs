//! Explicit USB data route. Owns only one exact ADB reverse lease; authentication stays in SessionService.
use crate::{adb_control_tools as tools, desktop_control::Sessions};
use serde::Serialize;
use std::{path::{Path,PathBuf},sync::{Arc,Mutex,atomic::{AtomicBool,Ordering}}};

pub const PHONE_PORT:&str="tcp:53319";
#[derive(Clone,Serialize)]
pub struct Snapshot {pub phase:String,pub detail:String,pub devices:Vec<crate::adb_control::Device>,pub serial:String}
#[derive(Clone)]struct Lease {folder:PathBuf,serial:String,target:String}
struct State {view:Snapshot,folder:Option<PathBuf>,lease:Option<Lease>}
trait Adb:Send+Sync {
    fn prepare(&self,root:&Path,cancel:Arc<AtomicBool>)->Result<PathBuf,String>;
    fn call(&self,folder:&Path,args:&[&str],cancel:&AtomicBool)->Result<String,String>;
}

#[cfg(test)]mod tests {
    use super::*;
    struct Fake {mapping:Mutex<String>,calls:Mutex<Vec<Vec<String>>>}
    impl Adb for Fake {
        fn prepare(&self,root:&Path,_:Arc<AtomicBool>)->Result<PathBuf,String>{Ok(root.into())}
        fn call(&self,_:&Path,args:&[&str],cancel:&AtomicBool)->Result<String,String>{
            self.calls.lock().unwrap().push(args.iter().map(|v|v.to_string()).collect());
            if cancel.load(Ordering::Acquire){return Err("cancelled".into())}
            if args==["devices","-l"]{return Ok("emulator-5580 device model:API36".into())}
            if args.ends_with(&["get-state"]){return Ok("device".into())}
            if args.ends_with(&["reverse","--list"]){return Ok(self.mapping.lock().unwrap().clone())}
            if args.ends_with(&["reverse","--remove",PHONE_PORT]){self.mapping.lock().unwrap().clear();return Ok(String::new())}
            if args.len()==6 && args[2]=="reverse" && args[3]=="--no-rebind" {
                let mut mapping=self.mapping.lock().unwrap();if !mapping.is_empty(){return Err("already bound".into())}
                *mapping=format!("host {PHONE_PORT} {}",args[5]);return Ok(String::new())
            }
            Err("unexpected ADB call".into())
        }
    }
    #[test]fn only_explicit_usb_devices_and_exact_owned_mapping(){
        assert_eq!(usb_devices("PHONE device\n192.168.1.2:5555 device\nadb-test._adb-tls-connect._tcp device\nemulator-5580 device",false).len(),1);
        assert!(usb_devices("PHONE device",true).is_empty());
        assert!(owns_mapping("host tcp:53319 tcp:1234","tcp:1234"));
        assert!(!owns_mapping("host tcp:53319 tcp:5678","tcp:1234"));
    }
    async fn phase(hub:&Hub,expected:&str){tokio::time::timeout(std::time::Duration::from_secs(5),async {while hub.snapshot().phase!=expected{tokio::time::sleep(std::time::Duration::from_millis(10)).await;}}).await.unwrap();}
    #[tokio::test]async fn usb_lease_does_not_touch_wifi_or_foreign_reverse(){
        let root=std::env::temp_dir().join(format!("linkos-usb-lease-{}",std::process::id()));
        let sessions=Arc::new(tokio::sync::Mutex::new(crate::session::SessionService::isolated(root.join("state"),root.join("received"))));
        sessions.lock().await.start("127.0.0.1".into()).await.unwrap();
        let fake=Arc::new(Fake{mapping:Mutex::new(String::new()),calls:Mutex::new(vec![])});
        let hub=Hub::with_adb(root.clone(),sessions.clone(),true,fake.clone());
        hub.action("prepare","").await.unwrap();phase(&hub,"ready").await;
        assert!(hub.action("start","PHONE").await.is_err());
        hub.action("start","emulator-5580").await.unwrap();phase(&hub,"active").await;
        assert!(sessions.lock().await.snapshot().usb_running);assert!(!fake.mapping.lock().unwrap().is_empty());
        hub.stop().await.unwrap();assert!(fake.mapping.lock().unwrap().is_empty());assert!(!sessions.lock().await.snapshot().usb_running);assert!(sessions.lock().await.snapshot().wifi_running);
        *fake.mapping.lock().unwrap()="host tcp:53319 tcp:9999".into();
        hub.action("start","emulator-5580").await.unwrap();phase(&hub,"failed").await;
        assert_eq!("host tcp:53319 tcp:9999",*fake.mapping.lock().unwrap());
        assert!(!sessions.lock().await.snapshot().usb_running);hub.shutdown().await;sessions.lock().await.stop().await;
        assert!(root.starts_with(std::env::temp_dir()) && root.file_name().unwrap().to_string_lossy().starts_with("linkos-usb-lease-"));std::fs::remove_dir_all(root).unwrap();
    }
}
struct Official;
impl Adb for Official {
    fn prepare(&self,root:&Path,cancel:Arc<AtomicBool>)->Result<PathBuf,String>{tools::prepare(root,cancel)}
    fn call(&self,folder:&Path,args:&[&str],cancel:&AtomicBool)->Result<String,String>{tools::adb(folder,args,None,cancel)}
}
pub struct Hub {
    root:PathBuf,sessions:Sessions,testing:bool,adb:Arc<dyn Adb>,state:Mutex<State>,
    control:tokio::sync::Mutex<()>,job:Mutex<Option<tokio::task::JoinHandle<()>>>,cancel:Mutex<Arc<AtomicBool>>,closed:AtomicBool,
}
pub fn usb_devices(text:&str,testing:bool)->Vec<crate::adb_control::Device> {
    crate::adb_control::devices(text,testing).into_iter().filter(|d| {
        // ADB TCP/mDNS serials are never USB candidates; official emulators are test-only.
        if testing {matches!(d.serial.as_str(),"emulator-5580"|"emulator-5582")}
        else {!d.serial.starts_with("emulator-") && !d.serial.contains(':') && !d.serial.contains('.') && !d.serial.contains("_adb-")}
    }).collect()
}
pub fn owns_mapping(text:&str,target:&str)->bool {
    text.lines().any(|line|{let fields:Vec<_>=line.split_whitespace().collect();fields.len()==3 && fields[1]==PHONE_PORT && fields[2]==target})
}
impl Hub {
    pub fn new(root:PathBuf,sessions:Sessions,testing:bool)->Arc<Self>{Self::with_adb(root,sessions,testing,Arc::new(Official))}
    fn with_adb(root:PathBuf,sessions:Sessions,testing:bool,adb:Arc<dyn Adb>)->Arc<Self>{
        Arc::new(Self{root,sessions,testing,adb,state:Mutex::new(State{view:Snapshot{phase:"idle".into(),detail:"连接数据线并在手机确认 USB 调试授权".into(),devices:vec![],serial:String::new()},folder:None,lease:None}),control:tokio::sync::Mutex::new(()),job:Mutex::new(None),cancel:Mutex::new(Arc::new(AtomicBool::new(false))),closed:AtomicBool::new(false)})
    }
    pub fn snapshot(&self)->Snapshot{self.state.lock().unwrap().view.clone()}
    fn phase(&self,phase:&str,detail:&str){let mut s=self.state.lock().unwrap();s.view.phase=phase.into();s.view.detail=detail.into();}
    async fn call(self:&Arc<Self>,folder:PathBuf,args:Vec<String>,cancel:Arc<AtomicBool>)->Result<String,String>{
        let adb=self.adb.clone();tokio::task::spawn_blocking(move||{let args:Vec<_>=args.iter().map(String::as_str).collect();adb.call(&folder,&args,&cancel)}).await.map_err(|_|"USB 操作失败")?
    }
    pub async fn action(self:&Arc<Self>,action:&str,serial:&str)->Result<Snapshot,String>{
        if action=="stop" {return self.stop().await}
        if !matches!(action,"prepare"|"refresh"|"start"){return Err("USB 操作无效".into())}
        let _guard=self.control.try_lock().map_err(|_|"USB 正在停止，请稍后重试")?;
        if self.closed.load(Ordering::Acquire){return Err("USB 服务已退出".into())}
        if self.state.lock().unwrap().lease.is_some(){return Err("请先停止原 USB 连接并完成清理".into())}
        if self.job.lock().unwrap().as_ref().is_some_and(|j|!j.is_finished()){return Err("请先停止当前 USB 操作或连接".into())}
        if action!="prepare" && self.state.lock().unwrap().folder.is_none(){return Err("请先准备 USB 组件".into())}
        if action=="start" && !usb_devices(&format!("{serial} device"),self.testing).iter().any(|d|d.serial==serial){return Err("请选择 USB 设备".into())}
        let cancel=Arc::new(AtomicBool::new(false));*self.cancel.lock().unwrap()=cancel.clone();
        self.phase(if action=="prepare"{"preparing"}else{"busy"},if action=="prepare"{"正在准备 USB 组件"}else{"正在处理 USB 连接"});
        let hub=self.clone();let action=action.to_string();let serial=serial.to_string();
        *self.job.lock().unwrap()=Some(tokio::spawn(async move {
            let result=hub.run(&action,&serial,cancel.clone()).await;
            if hub.state.lock().unwrap().lease.is_some(){hub.phase("cleanup_pending","USB 已断开；接回原设备后点停止完成隧道清理");}
            else if cancel.load(Ordering::Acquire){hub.phase("idle","USB 已停止");}
            else if let Err(error)=result {hub.phase("failed",&error);}
            hub.state.lock().unwrap().view.serial.clear();
        }));
        Ok(self.snapshot())
    }
    async fn run(self:&Arc<Self>,action:&str,serial:&str,cancel:Arc<AtomicBool>)->Result<(),String>{
        if action=="prepare" {
            let adb=self.adb.clone();let root=self.root.clone();let c=cancel.clone();
            let folder=tokio::task::spawn_blocking(move||adb.prepare(&root,c)).await.map_err(|_|"USB 组件准备失败")??;
            if !cancel.load(Ordering::Acquire){self.state.lock().unwrap().folder=Some(folder);self.phase("ready","组件已就绪，请刷新 USB 设备");}
            return Ok(())
        }
        let folder=self.state.lock().unwrap().folder.clone().ok_or("请先准备组件")?;
        let text=self.call(folder.clone(),vec!["devices".into(),"-l".into()],cancel.clone()).await?;
        let devices=usb_devices(&text,self.testing);
        self.state.lock().unwrap().view.devices=devices.clone();
        if cancel.load(Ordering::Acquire){return Ok(())}
        if action=="refresh"{self.phase("ready",if devices.is_empty(){"未发现 USB 设备，请检查数据线和调试授权"}else{"请选择已授权的 USB 设备"});return Ok(())}
        if !devices.iter().any(|d|d.serial==serial && d.state=="device"){return Err("USB 设备未授权、已离线或已拔出".into())}
        let port=self.sessions.lock().await.start_usb().await?;
        let target=format!("tcp:{port}");
        self.state.lock().unwrap().lease=Some(Lease{folder:folder.clone(),serial:serial.into(),target:target.clone()});
        // The target port is allocated by our listener, never supplied by an API caller.
        let outcome=async {
            self.call(folder.clone(),["-s",serial,"reverse","--no-rebind",PHONE_PORT,&target].iter().map(|s|s.to_string()).collect(),cancel.clone()).await?;
            if cancel.load(Ordering::Acquire){return Ok(())}
            self.state.lock().unwrap().view.serial=serial.into();
            self.phase("active","USB 通道已就绪；首次请扫描 USB 二维码，已绑定可在手机选择 USB");
            loop {
                if cancel.load(Ordering::Acquire) || !self.sessions.lock().await.snapshot().usb_running{break}
                let state=self.call(folder.clone(),vec!["-s".into(),serial.into(),"get-state".into()],cancel.clone()).await?;
                if state.trim()!="device"{return Err("USB 设备已断开".into())}
                tokio::time::sleep(std::time::Duration::from_millis(500)).await;
            }
            Ok::<_,String>(())
        }.await;
        // Stop sessions before removing the tunnel; no late business work may outlive the route.
        self.sessions.lock().await.stop_usb().await;
        self.cleanup().await?;
        if outcome.is_ok() && !cancel.load(Ordering::Acquire){self.phase("idle","USB 已停止");}
        outcome
    }
    async fn cleanup(self:&Arc<Self>)->Result<(),String>{
        let lease=self.state.lock().unwrap().lease.clone();let Some(lease)=lease else{return Ok(())};
        let clean=Arc::new(AtomicBool::new(false));
        let list=self.call(lease.folder.clone(),vec!["-s".into(),lease.serial.clone(),"reverse".into(),"--list".into()],clean.clone()).await?;
        if owns_mapping(&list,&lease.target){self.call(lease.folder,vec!["-s".into(),lease.serial,"reverse".into(),"--remove".into(),PHONE_PORT.into()],clean).await?;}
        self.state.lock().unwrap().lease=None;Ok(())
    }
    pub async fn stop(self:&Arc<Self>)->Result<Snapshot,String>{
        let _guard=self.control.lock().await;
        self.cancel.lock().unwrap().store(true,Ordering::Release);
        let job=self.job.lock().unwrap().take();
        if let Some(job)=job{job.await.map_err(|_|"USB 清理异常，请检查设备")?;}
        // A SessionService stop does not touch other listeners or their settings.
        self.sessions.lock().await.stop_usb().await;
        if self.cleanup().await.is_err(){self.phase("cleanup_pending","USB 已停止；接回原设备后点停止完成隧道清理");return Ok(self.snapshot())}
        self.state.lock().unwrap().view.serial.clear();
        self.phase("idle","USB 已停止");
        Ok(self.snapshot())
    }
    pub async fn shutdown(self:&Arc<Self>){self.closed.store(true,Ordering::Release);let _=self.stop().await;}
}
