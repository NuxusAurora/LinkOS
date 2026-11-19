use crate::{
    media_bridge::{self, Bridge},
    peripheral_protocol as protocol,
    transfer::{self, Hub as Files},
};
use base64::Engine;
use serde::{Deserialize, Serialize};
use std::{
    collections::BTreeMap,
    path::{Path, PathBuf},
    sync::{Arc, Mutex},
    time::{Duration, Instant},
};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;
#[cfg(test)]
#[path = "peripheral_tests.rs"]
mod tests;

pub trait PreparedPhoto: Send {
    fn commit(&self) -> Result<(), String>;
}
pub trait PhotoAccess: Send + Sync {
    fn prepare(&self, path: &Path) -> Result<Box<dyn PreparedPhoto>, String>;
}
struct NoPhoto;
impl PhotoAccess for NoPhoto {
    fn prepare(&self, _: &Path) -> Result<Box<dyn PreparedPhoto>, String> {
        Err("图片剪贴板未就绪".into())
    }
}
struct Peer {
    device: String,
    transport: String,
    output: mpsc::Sender<Message>,
    ready: bool,
    album_thumbnails: bool,
    starts: std::collections::BTreeSet<String>,
    audio: Option<u32>,
}
#[derive(Clone, Serialize, Default)]
pub struct ResultRow {
    pub created_ms: u64,
    pub id: String,
    pub device: String,
    pub op: String,
    pub entry: String,
    pub phase: String,
    pub detail: String,
    pub entries: Vec<protocol::Entry>,
    pub next: Option<u32>,
    pub transfer: String,
    pub location: String,
    pub clipboard: bool,
    pub packets: u64,
    pub audio_dropped_packets: u64,
    pub preview: String,
}
const FILE_PREPARE_SECONDS: u64 = 2 * 60 * 60;

struct Task {
    row: ResultRow,
    session: String,
    deadline: Instant,
    last_seq: Option<u32>,
    last_time: u64,
    last_frame: Instant,
    bridge: Option<Bridge>,
    thumbnail: Option<String>,
}
struct State {
    peers: BTreeMap<String, Peer>,
    tasks: BTreeMap<String, Task>,
    photo: Arc<dyn PhotoAccess>,
}
fn cancel_flips(state:&mut State,session:&str,target:&str) {
    for t in state.tasks.values_mut().filter(|t|t.session==session && t.row.op=="camera_flip" && t.row.entry==target && live(&t.row.phase)) {
        t.row.phase="failed".into();t.row.detail="摄像头已停止".into();
    }
}
pub struct Hub {
    state: Mutex<State>,
    files: Arc<Files>,
    dir: PathBuf,
    start_bridge: Arc<dyn Fn(&str, PathBuf, Option<u32>) -> Result<Bridge, String> + Send + Sync>,
    retired:Mutex<Vec<std::thread::JoinHandle<()>>>,
    starting:std::sync::atomic::AtomicUsize,
    starts_finished:tokio::sync::Notify,
    audio_devices: Arc<dyn Fn()->Vec<media_bridge::AudioDevice> + Send + Sync>,
}
struct Starting<'a>(&'a Hub);
impl Drop for Starting<'_>{fn drop(&mut self){if self.0.starting.fetch_sub(1,std::sync::atomic::Ordering::AcqRel)==1 {self.0.starts_finished.notify_waiters();}}}
pub struct Guard {
    hub: Arc<Hub>,
    session: String,
}
impl Drop for Guard {
    fn drop(&mut self) {
        self.hub.detach(&self.session)
    }
}
#[derive(Serialize)]
pub struct Snapshot {
    pub devices: Vec<String>,
    pub requests: Vec<ResultRow>,
}
#[derive(Deserialize)]
#[serde(tag = "type", deny_unknown_fields)]
enum Control {
    #[serde(rename = "peripheral_start")]
    Start { v: u8, id: String, op: String, #[serde(default,deserialize_with="audio_option")] audio: Option<u32> },
    #[serde(rename = "peripheral_hello")]
    Hello { v: u8, features: Vec<String> },
    #[serde(rename = "peripheral_state")]
    Status {
        v: u8,
        id: String,
        op: String,
        phase: String,
        detail: String,
    },
    #[serde(rename = "peripheral_listing")]
    Listing {
        v: u8,
        id: String,
        entries: Vec<protocol::Entry>,
        next: Option<u32>,
    },
    #[serde(rename = "peripheral_delivery")]
    Delivery { v: u8, id: String, transfer: String },
}
fn audio_option<'de,D:serde::Deserializer<'de>>(deserializer:D)->Result<Option<u32>,D::Error>{u32::deserialize(deserializer).map(Some)}
impl Hub {
    pub fn new(dir: PathBuf, files: Arc<Files>) -> Arc<Self> {
        Self::with_adapters(dir, files, Arc::new(|op, path, audio| match op {
            "camera" => Bridge::camera(path),
            "microphone" => {
                Bridge::microphone(audio.ok_or("请选择音频接收设备")?)
            },
            _ => unreachable!(),
        }),Arc::new(||media_bridge::availability().audio))
    }
    #[cfg(test)]
    fn with_bridge_start(dir: PathBuf, files: Arc<Files>, start_bridge: Arc<dyn Fn(&str, PathBuf, Option<u32>) -> Result<Bridge, String> + Send + Sync>) -> Arc<Self> {
        Self::with_adapters(dir,files,start_bridge,Arc::new(||vec![media_bridge::AudioDevice{id:1,name:"Test virtual receiver".into()}]))
    }
    fn with_adapters(dir: PathBuf, files: Arc<Files>, start_bridge: Arc<dyn Fn(&str, PathBuf, Option<u32>) -> Result<Bridge, String> + Send + Sync>, audio_devices:Arc<dyn Fn()->Vec<media_bridge::AudioDevice> + Send + Sync>) -> Arc<Self> {
        Arc::new(Self {
            state: Mutex::new(State {
                peers: BTreeMap::new(),
                tasks: BTreeMap::new(),
                photo: Arc::new(NoPhoto),
            }),
            files,
            dir,
            start_bridge,
            retired:Mutex::new(Vec::new()),
            starting:std::sync::atomic::AtomicUsize::new(0),
            starts_finished:tokio::sync::Notify::new(),
            audio_devices,
        })
    }
    pub fn photo_access(&self, access: Arc<dyn PhotoAccess>) {
        self.state.lock().unwrap().photo = access;
    }
    fn retire(&self,bridge:Bridge){
        let mut retired=self.retired.lock().unwrap();
        retired.retain(|task|!task.is_finished());retired.push(bridge.retire());
    }
    pub async fn wait_retired(&self){
        loop {
            let finished=self.starts_finished.notified();tokio::pin!(finished);finished.as_mut().enable();
            if self.starting.load(std::sync::atomic::Ordering::Acquire)==0 {break}
            finished.await;
        }
        let retired=std::mem::take(&mut *self.retired.lock().unwrap());
        let _=tokio::task::spawn_blocking(move||{for task in retired {let _=task.join();}}).await;
    }
    pub fn attach(
        self: &Arc<Self>,
        session: String,
        device: String,
        transport: &str,
    ) -> (Guard, mpsc::Receiver<Message>) {
        let (tx, rx) = mpsc::channel(16);
        self.state.lock().unwrap().peers.insert(
            session.clone(),
            Peer {
                device,
                transport: transport.into(),
                output: tx,
                ready: false,
                album_thumbnails:false,
                starts: Default::default(),
                audio: None,
            },
        );
        (
            Guard {
                hub: self.clone(),
                session,
            },
            rx,
        )
    }
    fn detach(&self, session: &str) {
        let mut retired=Vec::new();
        let mut s = self.state.lock().unwrap();
        s.peers.remove(session);
        for t in s.tasks.values_mut().filter(|t| t.session == session) {
            if live(&t.row.phase) {
                t.row.phase = "failed".into();
                t.row.detail = "连接已断开，采集已停止".into();
                if !t.row.transfer.is_empty() {
                    let _ = self.files.request(
                        &t.row.device,
                        transfer::Input::Cancel(t.row.transfer.clone()),
                    );
                }
            }
            if let Some(bridge)=t.bridge.take(){retired.push(bridge)}
            t.row.preview.clear();t.thumbnail=None;
        }
        drop(s);for bridge in retired {self.retire(bridge);}
    }
    pub fn revoke(&self, device: &str) {
        let ids: Vec<_> = self
            .state
            .lock()
            .unwrap()
            .peers
            .iter()
            .filter(|(_, p)| p.device == device)
            .map(|(s, _)| s.clone())
            .collect();
        for id in ids {
            self.detach(&id)
        }
    }
    pub fn snapshot(&self) -> Snapshot {
        let s = self.state.lock().unwrap();
        let mut requests: Vec<_> = s.tasks.values().filter(|t|t.row.op!="album_thumbnail").map(|t| t.row.clone()).collect();
        requests.sort_by_key(|r| (r.created_ms, r.id.clone()));
        Snapshot {
            devices: s
                .peers
                .values()
                .filter(|p| p.ready)
                .map(|p| p.device.clone())
                .collect(),
            requests,
        }
    }
    pub fn request(
        self: &Arc<Self>,
        device: &str,
        op: &str,
        entry: &str,
        offset: u32,
        audio: Option<u32>,
    ) -> Result<String, String> {
        self.request_bound_digest(device,op,entry,offset,audio,None,"")
    }
    fn request_bound(self:&Arc<Self>,device:&str,op:&str,entry:&str,offset:u32,audio:Option<u32>,binding:Option<(&str,&str)>)->Result<String,String> {
        self.request_bound_digest(device,op,entry,offset,audio,binding,"")
    }
    pub(crate) fn album_request(self:&Arc<Self>,device:&str,op:&str,entry:&str,offset:u32,digest:&str)->Result<String,String>{
        if !["album","album_fetch","album_verify","album_delete", "album_commit","album_thumbnail"].contains(&op) {return Err("相册操作无效".into());}
        if (op=="album" && !entry.is_empty()) || (op!="album" && (offset!=0 || !protocol::valid_id(entry))) {return Err("相册参数无效".into());}
        self.request_bound_digest(device,op,entry,offset,None,None,digest)
    }
    fn request_bound_digest(self:&Arc<Self>,device:&str,op:&str,entry:&str,offset:u32,audio:Option<u32>,binding:Option<(&str,&str)>,digest:&str)->Result<String,String>{
        let needs_digest=["album_verify","album_delete", "album_commit"].contains(&op);
        if (needs_digest && !(digest.len()==64 && digest.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b)))) || (!needs_digest && !digest.is_empty()) {return Err("备份摘要无效".into());}
        if ![
            "camera",
            "camera_flip",
            "microphone",
            "photo",
            "album", "album_fetch", "album_verify", "album_delete", "album_commit", "album_thumbnail",
            "roots",
            "list",
            "fetch",
            "stop",
        ]
        .contains(&op)
            || offset > 20000
            || (!entry.is_empty() && !protocol::valid_id(entry))
        {
            return Err("手机操作参数无效".into());
        }
        let mut s = self.state.lock().map_err(|_| "手机工具状态不可用")?;
        let session = s
            .peers
            .iter()
            .find(|(id, p)| p.device == device && p.ready && binding.is_none_or(|(session,_)|session==id.as_str()))
            .map(|(id, _)| id.clone())
            .ok_or("请连接支持手机工具的新版本 LinkOS 手机")?;
        let p = &s.peers[&session];
        let output = p.output.clone();
        if op=="album_thumbnail" && (!p.album_thumbnails || !crate::session_protocol::broadband(&p.transport)) {return Err("手机暂不支持缩略图".into());}
        if op=="camera_flip" {
            if offset!=0 || audio.is_some() || !protocol::valid_id(entry) {return Err("摄像头翻转参数无效".into());}
            if !crate::session_protocol::broadband(&p.transport) || !s.tasks.get(entry).is_some_and(|t|t.session==session && t.row.device==device && t.row.op=="camera" && t.row.phase=="streaming") {
                return Err("请先在手机确认并开启摄像头".into());
            }
        } else if op=="camera" && !entry.is_empty() {return Err("请使用摄像头翻转操作".into());}
        if op == "stop" {
            let t = s
                .tasks
                .get_mut(entry)
                .filter(|t| t.row.device == device && t.session == session)
                .ok_or("任务已失效")?;
            let bridge=t.bridge.take();
            t.row.preview.clear();t.thumbnail=None;
            t.row.phase = "stopped".into();
            t.row.detail = "电脑已停止".into();
            let result=send(
                &output,
                serde_json::json!({"v":1,"type":"peripheral_request","id":protocol::random_id(),"op":"stop","entry":entry}),
            );
            if !t.row.transfer.is_empty() {
                let _ = self
                    .files
                    .request(device, transfer::Input::Cancel(t.row.transfer.clone()));
            }
            cancel_flips(&mut s,&session,entry);
            drop(s);if let Some(bridge)=bridge {self.retire(bridge);}
            result?;
            return Ok(entry.into());
        }
        if ["list", "fetch", "album_fetch", "album_verify", "album_delete", "album_commit", "album_thumbnail"].contains(&op) && !protocol::valid_id(entry) {
            return Err("请先选择手机文件夹或文件".into());
        }
        if ["camera", "microphone"].contains(&op) && !crate::session_protocol::broadband(&p.transport) {
            return Err("实时摄像头和麦克风需要 Wi-Fi 连接".into());
        }
        if s.tasks.values().any(|t| {
            t.row.device == device
                && live(&t.row.phase)
                && (t.row.op == op
                    || (["photo", "fetch", "album_fetch"].contains(&op)
                        && ["photo", "fetch", "album_fetch"].contains(&t.row.op.as_str())))
        }) {
            return Err("已有同类请求，请完成或停止后重试".into());
        }
        if s.tasks.values().filter(|t| live(&t.row.phase)).count() >= 16 {
            return Err("手机请求达到上限".into());
        }
        while s.tasks.len() >= 64 {
            let old = s
                .tasks
                .iter()
                .filter(|(_, t)| !live(&t.row.phase))
                .min_by_key(|(_, t)| t.row.created_ms)
                .map(|(id, _)| id.clone());
            if let Some(old) = old {
                s.tasks.remove(&old);
            } else {
                break;
            }
        }
        let id = binding.map(|(_,id)|id.to_string()).unwrap_or_else(protocol::random_id);
        if s.tasks.contains_key(&id) {return Err("请求标识已使用".into());}
        let row = ResultRow {
            created_ms: std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .unwrap_or_default()
                .as_millis() as u64,
            id: id.clone(),
            device: device.into(),
            op: op.into(),
            entry: entry.into(),
            phase: "waiting".into(),
            detail: if op=="camera_flip" {"正在翻转摄像头"} else if ["camera", "microphone", "photo"].contains(&op) {
                if op=="photo" {"正在打开手机相机"}else{"正在开启手机采集"}
            } else {
                "正在读取手机目录"
            }
            .into(),
            ..Default::default()
        };
        s.tasks.insert(
            id.clone(),
            Task {
                row,
                session:session.clone(),
                deadline: Instant::now()
                    + Duration::from_secs(match op {
                        // The phone must hash the full original before verification or cleanup.
                        "album_verify" | "album_delete" | "album_commit" => FILE_PREPARE_SECONDS,
                        "photo" => 600,
                        "album_thumbnail" => 6,
                        "camera_flip" => 15,
                        _ => 60,
                    }),
                last_seq: None,
                last_time: 0,
                last_frame: Instant::now(),
                bridge:None,
                thumbnail:None,
            },
        );
        // Reserve the request while locked, then start the OS adapter independently.
        // A stop/revoke during startup invalidates this reservation.
        self.starting.fetch_add(1,std::sync::atomic::Ordering::AcqRel);
        drop(s);
        let digest=digest.to_string();
        let args=(id.clone(),session.clone(),device.to_string(),op.to_string(),output.clone(),entry.to_string());
        if binding.is_some() {
            // Reserve synchronously so a following cancellation always finds the task;
            // only slow receiver preparation runs away from the session reader.
            let hub=self.clone();let failure_output=output;let request_id=id.clone();
            let mut workers=self.retired.lock().unwrap();
            workers.retain(|worker|!worker.is_finished());
            match std::thread::Builder::new().name("linkos-peripheral-start".into()).spawn(move||{
                let _starting=Starting(&hub);
                let (id,session,device,op,output,entry)=args;
                if let Err(error)=hub.start_reserved(id.clone(),session.clone(),device,op.clone(),output,entry,offset,audio,false,&digest) {
                    let s=hub.state.lock().unwrap();
                    if s.peers.contains_key(&session) {let _=send(&failure_output,serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":op,"phase":"failed","detail":error.chars().take(200).collect::<String>()}));}
                }
            }) {
                Ok(worker)=>workers.push(worker),
                Err(_)=>{
                    drop(Starting(self));let mut s=self.state.lock().unwrap();
                    if let Some(task)=s.tasks.get_mut(&request_id){task.row.phase="failed".into();task.row.detail="接收端启动失败".into();}
                    return Err("接收端启动失败".into());
                }
            }
            return Ok(id);
        }
        let _starting=Starting(self);
        let (request_id,session,device,op,output,entry)=args;
        self.start_reserved(request_id,session,device,op,output,entry,offset,audio,true,&digest)?;
        Ok(id)
    }
    fn start_reserved(self:&Arc<Self>,id:String,session:String,device:String,op:String,output:mpsc::Sender<Message>,entry:String,offset:u32,audio:Option<u32>,desktop_selection:bool,digest:&str)->Result<(),String> {
        {
            let s=self.state.lock().map_err(|_|"手机工具状态不可用")?;
            if !s.peers.contains_key(&session) || !s.tasks.get(&id).is_some_and(|t|live(&t.row.phase)){return Err("请求已取消或连接关闭".into());}
        }
        let mut remember_audio=false;
        let audio=if op=="microphone" {
            let devices=(self.audio_devices)();
            let preferred=self.state.lock().unwrap().peers.get(&session).and_then(|p|p.audio);
            let selected=audio.or(preferred).or_else(||(devices.len()==1).then(||devices[0].id));
            // Phone-originated choices and implicit defaults remain restricted.
            // An explicit local desktop choice may use another installed driver;
            // the bridge rechecks the live OS endpoint and supported PCM format.
            match selected.filter(|id|(desktop_selection && audio==Some(*id)) || devices.iter().any(|d|d.id==*id)) {
                Some(id)=>{remember_audio=devices.iter().any(|d|d.id==id);Some(id)},
                None=>{
                    let mut s=self.state.lock().unwrap();
                    if s.peers.contains_key(&session) && s.tasks.get(&id).is_some_and(|t|live(&t.row.phase)) {
                        let detail=if devices.is_empty(){"电脑未安装麦克风连接组件"}else{"请选择音频接收设备"};
                        let task=s.tasks.get_mut(&id).unwrap();task.row.phase="failed".into();task.row.detail=detail.into();
                        // Choices are an authenticated response to this reserved phone request.
                        if !devices.is_empty() {send(&output,serde_json::json!({"v":1,"type":"peripheral_audio_choices","id":id,"devices":devices.into_iter().take(8).map(|d|media_bridge::AudioDevice{id:d.id,name:d.name.chars().take(64).collect()}).collect::<Vec<_>>()}))?;}
                    }
                    return Err("请选择音频接收设备".into());
                }
            }
        }else{audio};
        let started=match op.as_str() {
            "camera" | "microphone" => (self.start_bridge)(&op,self.dir.join("camera").join(format!("{id}.jpg")),audio).map(Some),
            _ => Ok(None),
        };
        let mut s=self.state.lock().map_err(|_|"手机工具状态不可用")?;
        if !s.peers.get(&session).is_some_and(|p|p.ready && p.device==device) || !s.tasks.get(&id).is_some_and(|t|live(&t.row.phase)) {
            drop(s);if let Ok(Some(bridge))=started {self.retire(bridge);}
            return Err("请求已取消或连接关闭".into());
        }
        match started {
            Ok(bridge)=>{s.tasks.get_mut(&id).unwrap().bridge=bridge;if op=="microphone" {s.peers.get_mut(&session).unwrap().audio=audio.filter(|_|remember_audio);}},
            Err(error)=>{let t=s.tasks.get_mut(&id).unwrap();t.row.phase="failed".into();t.row.detail=error.clone();return Err(error)},
        }
        if let Err(e) = send(
            &output,
            // Existing peers safely reject this addressed camera request as a duplicate.
            {let mut wire=serde_json::json!({"v":1,"type":"peripheral_request","id":id,"op":if op=="camera_flip" {"camera"} else {op.as_str()},"entry":entry,"offset":offset});if !digest.is_empty(){wire["sha256"]=serde_json::json!(digest);}wire},
        ) {
            let bridge=s.tasks.remove(&id).and_then(|t|t.bridge);drop(s);if let Some(bridge)=bridge {self.retire(bridge);}
            return Err(e);
        }
        Ok(())
    }
    pub fn route(self: &Arc<Self>, session: &str, text: &str) -> Result<(), String> {
        let mut retired=None;
        let mut stopped_camera=None;
        if text.len() > protocol::MAX_TEXT_BYTES {
            return Err("手机工具消息过长".into());
        }
        let control: Control = serde_json::from_str(text).map_err(|_| "手机工具消息格式错误")?;
        if let Control::Start{v,id,op,audio}=&control {
            if *v!=1 || !protocol::valid_id(id) || !["camera","microphone","photo"].contains(&op.as_str()) || (audio.is_some() && op!="microphone") {return Err("手机发起参数无效".into());}
            let (device,output)={
                let mut s=self.state.lock().map_err(|_|"手机工具状态不可用")?;
                let p=s.peers.get_mut(session).filter(|p|p.ready).ok_or("手机工具尚未就绪")?;
                if p.starts.contains(id) {return Ok(());}
                if p.starts.len()>=512 {return Err("本次连接请求达到上限，请重新连接".into());}
                p.starts.insert(id.clone());(p.device.clone(),p.output.clone())
            };
            if let Err(error)=self.request_bound(&device,op,"",0,*audio,Some((session,id))) {
                let s=self.state.lock().map_err(|_|"手机工具状态不可用")?;
                if s.peers.contains_key(session) {send(&output,serde_json::json!({"v":1,"type":"peripheral_state","id":id,"op":op,"phase":"failed","detail":error.chars().take(200).collect::<String>()}))?;}
            }
            return Ok(());
        }
        if text.len()>crate::session_protocol::MAX_MESSAGE && !matches!(&control,Control::Listing {..}) {
            return Err("手机工具控制消息过长".into());
        }
        let mut s = self.state.lock().map_err(|_| "手机工具状态不可用")?;
        match control {
            Control::Start{..}=>unreachable!(),
            Control::Hello { v, features } => {
                if v != 1
                    || features.len() > 8
                    || features.iter().any(|f| {
                        !["camera", "microphone", "photo", "folders", "album_backup"].contains(&f.as_str())
                    })
                {
                    return Err("手机工具版本不兼容".into());
                }
                let peer=s.peers.get_mut(session).ok_or("连接已关闭")?;
                peer.ready=true;peer.album_thumbnails=features.iter().any(|f|f=="album_backup");
            }
            Control::Status {
                v,
                id,
                op,
                phase,
                detail,
            } => {
                let t = s
                    .tasks
                    .get_mut(&id)
                    .filter(|t| t.session == session)
                    .ok_or("手机请求不存在")?;
                if v != 1
                    || (if t.row.op=="camera_flip" {"camera"}else{t.row.op.as_str()}) != op
                    || detail.len() > 1024
                    || ![
                        "waiting",
                        "starting",
                        "ready",
                        "streaming",
                        "transferring",
                        "completed",
                        "failed",
                        "stopped",
                    ]
                    .contains(&phase.as_str())
                {
                    return Err("手机状态格式错误".into());
                }
                if !live(&t.row.phase) {
                    return Ok(());
                }
                if phase == "streaming" && !["camera", "microphone"].contains(&t.row.op.as_str()) {
                    return Err("手机状态不匹配".into());
                }
                if ["photo", "fetch", "album_fetch"].contains(&op.as_str()) && phase == "completed" {
                    return Ok(());
                }
                if op=="album_thumbnail" && phase=="completed" && t.thumbnail.is_none(){return Err("缩略图内容缺失".into());}
                t.row.phase = phase.clone();
                t.row.detail = album_access_detail(&op,&detail);
                if op=="album_thumbnail" && phase!="completed" {t.thumbnail=None;}
                if phase == "streaming" {
                    t.deadline = Instant::now() + Duration::from_secs(86400);
                    t.last_frame = Instant::now();
                }
                if !live(&phase) {
                    if t.row.op=="camera" {stopped_camera=Some(t.row.id.clone());}
                    retired=t.bridge.take();
                    t.row.preview.clear();
                }
            }
            Control::Listing {
                v,
                id,
                entries,
                next,
            } => {
                let t = s
                    .tasks
                    .get_mut(&id)
                    .filter(|t| t.session == session)
                    .ok_or("目录请求不存在")?;
                if v != 1
                    || !["roots", "list", "album"].contains(&t.row.op.as_str())
                    || entries.len() > 50
                    || next.is_some_and(|n| n > 20000)
                    || entries.iter().any(|e| {
                        !protocol::valid_id(&e.id)
                            || e.name.len() > 1024
                            || e.name.chars().any(char::is_control)
                            || e.mime.len() > 200
                    })
                {
                    return Err("目录条目无效".into());
                }
                if live(&t.row.phase) {
                    t.row.entries = entries;
                    t.row.next = next;
                }
            }
            Control::Delivery { v, id, transfer } => {
                let t = s
                    .tasks
                    .get_mut(&id)
                    .filter(|t| t.session == session)
                    .ok_or("下载请求不存在")?;
                if v != 1
                    || !protocol::valid_id(&transfer)
                    || !["photo", "fetch", "album_fetch"].contains(&t.row.op.as_str())
                    || !t.row.transfer.is_empty()
                {
                    return Err("文件请求关联无效".into());
                }
                if !live(&t.row.phase) {
                    return Ok(());
                }
                t.row.transfer = transfer.clone();
                t.row.phase = "transferring".into();
                // Fetch delivers the transfer ID before hashing, so no receive progress exists yet.
                let prepare_seconds = if t.row.op == "photo" { 600 } else { FILE_PREPARE_SECONDS };
                t.deadline = Instant::now() + Duration::from_secs(prepare_seconds);
                let device = t.row.device.clone();
                let mut events = self.files.subscribe();
                let hub = self.clone();
                let request = id.clone();
                let route = session.to_string();
                tokio::spawn(async move {
                    let result = async {
                        loop {
                            if !hub.is_live(&route, &request) {
                                return Err("请求已取消");
                            }
                            let row =
                                match tokio::time::timeout(Duration::from_secs(2), events.recv())
                                    .await
                                {
                                    Err(_) => continue,
                                    Ok(Err(_)) => return Err("下载进度记录丢失，请重试"),
                                    Ok(Ok(row)) => row,
                                };
                            if row.id != transfer
                                || row.device_id != device
                                || row.direction != "receive"
                            {
                                continue;
                            }
                            {
                                let mut s = hub.state.lock().unwrap();
                                if let Some(t) = s.tasks.get_mut(&request) {
                                    t.deadline = Instant::now() + Duration::from_secs(600);
                                }
                            }
                            if !hub.is_live(&route, &request) {
                                return Err("请求已取消");
                            }
                            if row.phase == "offered" {
                                hub.files
                                    .request(&device, transfer::Input::Accept(transfer.clone()))
                                    .map_err(|_| "文件接收失败")?;
                            }
                            if row.phase == "completed" {
                                return Ok(row);
                            }
                            if ["failed", "cancelled", "rejected"].contains(&row.phase.as_str()) {
                                return Err("手机文件传输失败");
                            }
                        }
                    }
                    .await;
                    let prepared = if let Ok(row) = &result {
                        let (photo, is_photo) = {
                            let s = hub.state.lock().unwrap();
                            (
                                s.photo.clone(),
                                s.tasks.get(&request).is_some_and(|t| t.row.op == "photo"),
                            )
                        };
                        if is_photo {
                            let path = PathBuf::from(&row.location);
                            Some(
                                tokio::task::spawn_blocking(move || photo.prepare(&path))
                                    .await
                                    .unwrap_or_else(|_| Err("图片处理失败".into())),
                            )
                        } else {
                            None
                        }
                    } else {
                        None
                    };
                    let mut s = hub.state.lock().unwrap();
                    if !s.peers.contains_key(&route) {
                        return;
                    }
                    let Some(t) = s.tasks.get_mut(&request).filter(|t| live(&t.row.phase)) else {
                        return;
                    };
                    match result {
                        Ok(row) => {
                            t.row.phase = "completed".into();
                            t.row.location = row.location;
                            t.row.detail = "文件已保存到电脑，可打开或另存".into();
                            if let Some(prepared) = prepared {
                                match prepared.and_then(|p| p.commit()) {
                                    Ok(()) => {
                                        t.row.clipboard = true;
                                        t.row.detail = "照片已保存并复制到电脑图片剪贴板".into()
                                    }
                                    Err(e) => {
                                        t.row.detail = format!("照片已保存；剪贴板未复制：{e}")
                                    }
                                }
                            }
                        }
                        Err(e) => {
                            t.row.phase = "failed".into();
                            t.row.detail = e.into();
                            let _ = hub
                                .files
                                .request(&device, transfer::Input::Cancel(transfer.clone()));
                        }
                    }
                });
            }
        }
        if let Some(id)=stopped_camera {cancel_flips(&mut s,session,&id);}
        drop(s);if let Some(bridge)=retired {self.retire(bridge);}
        Ok(())
    }
    fn is_live(&self, session: &str, id: &str) -> bool {
        let s = self.state.lock().unwrap();
        s.peers.contains_key(session)
            && s.tasks
                .get(id)
                .is_some_and(|t| t.session == session && live(&t.row.phase))
    }
    pub fn media(&self, session: &str, bytes: &[u8]) -> Result<(), String> {
        let p = protocol::packet(bytes)?;
        let mut s = self.state.lock().unwrap();
        let output = s.peers.get(session).ok_or("连接已断开")?.output.clone();
        let t = s
            .tasks
            .get_mut(&p.id)
            .filter(|t| t.session == session)
            .ok_or("媒体请求不存在")?;
        if !live(&t.row.phase) {
            return Ok(());
        }
        if t.row.op=="album_thumbnail" {
            if p.kind!=1 || p.sequence!=0 || p.time_us!=0 || t.thumbnail.is_some(){return Err("缩略图帧无效".into());}
            t.thumbnail=Some(thumbnail_data(p.payload)?);t.row.packets=1;
            return Ok(());
        }
        if (p.kind == 1 && t.row.op != "camera")
            || (p.kind == 2 && t.row.op != "microphone")
            || t.last_seq.is_some_and(|n| p.sequence <= n)
            || p.time_us < t.last_time
        {
            return Err("媒体帧类型或序号无效".into());
        }
        t.last_seq = Some(p.sequence);
        t.last_time = p.time_us;
        t.last_frame = Instant::now();
        let (result, dropped) = {
            let bridge = t.bridge.as_mut().ok_or("系统外设未启动")?;
            let result = bridge.push(p.kind, p.payload);
            (result, bridge.audio_dropped_packets())
        };
        t.row.audio_dropped_packets = dropped;
        if let Err(e) = result {
            t.row.phase = "failed".into();
            t.row.detail = e;
            let bridge=t.bridge.take();
            t.row.preview.clear();
            let _ = send(
                &output,
                serde_json::json!({"v":1,"type":"peripheral_request","id":protocol::random_id(),"op":"stop","entry":p.id}),
            );
            if p.kind==1 {cancel_flips(&mut s,session,&p.id);}
            drop(s);if let Some(bridge)=bridge {self.retire(bridge);}
            return Ok(());
        }
        t.row.packets += 1;
        if p.kind == 1 {
            t.row.preview = base64::engine::general_purpose::STANDARD.encode(p.payload);
        }
        Ok(())
    }
    pub fn tick(&self) {
        let mut retired=Vec::new();
        let mut stopped_cameras=Vec::new();
        let mut s = self.state.lock().unwrap();
        let peers = s
            .peers
            .iter()
            .map(|(id, p)| (id.clone(), p.output.clone()))
            .collect::<BTreeMap<_, _>>();
        for t in s.tasks.values_mut() {
            if live(&t.row.phase)
                && (Instant::now() > t.deadline
                    || (t.row.phase == "streaming"
                        && t.last_frame.elapsed() > Duration::from_secs(4)))
            {
                t.row.phase = "failed".into();
                if t.row.op=="camera" {stopped_cameras.push((t.session.clone(),t.row.id.clone()));}
                t.row.detail = "手机请求或媒体输入超时，已停止".into();
                if let Some(bridge)=t.bridge.take(){retired.push(bridge)}
                t.row.preview.clear();
                t.thumbnail=None;
                if !t.row.transfer.is_empty() {
                    let _ = self.files.request(
                        &t.row.device,
                        transfer::Input::Cancel(t.row.transfer.clone()),
                    );
                }
                if let Some(output) = peers.get(&t.session) {
                    let _ = send(
                        output,
                        serde_json::json!({"v":1,"type":"peripheral_request","id":protocol::random_id(),"op":"stop","entry":t.row.id}),
                    );
                }
            }
        }
        for (session,id) in stopped_cameras {cancel_flips(&mut s,&session,&id);}
        drop(s);for bridge in retired {self.retire(bridge);}
    }
    pub fn photo_preview(&self, id: &str) -> Result<crate::photo_preview::Preview, String> {
        let path={
            let s=self.state.lock().unwrap();
            let t=s.tasks.get(id).filter(|t|t.row.op=="photo" && t.row.phase=="completed" && !t.row.location.is_empty()).ok_or("照片尚未接收完成")?;
            PathBuf::from(&t.row.location)
        };
        crate::photo_preview::read(&path)
    }
    pub(crate) fn album_thumbnail_scope(&self,device:&str)->Option<String>{
        self.state.lock().unwrap().peers.iter().find(|(_,p)|p.device==device && p.ready && p.album_thumbnails && crate::session_protocol::broadband(&p.transport)).map(|(id,_)|id.clone())
    }
    pub(crate) fn take_thumbnail(&self,device:&str,id:&str)->Result<Option<String>,String>{
        let mut s=self.state.lock().unwrap();
        let session=s.tasks.get(id).filter(|t|t.row.device==device && t.row.op=="album_thumbnail").map(|t|t.session.clone()).ok_or("缩略图请求已失效")?;
        if !s.peers.get(&session).is_some_and(|p|p.ready && p.device==device){return Err("手机已断开".into());}
        let t=s.tasks.get_mut(id).unwrap();
        match t.row.phase.as_str(){
            "completed"=>{let data=t.thumbnail.take().ok_or("缩略图内容缺失")?;s.tasks.remove(id);Ok(Some(data))},
            "failed"|"stopped"=>Err(t.row.detail.clone()),
            _=>Ok(None),
        }
    }
    pub fn copy_photo(&self, id: &str) -> Result<(), String> {
        let (photo, path) = {
            let s = self.state.lock().unwrap();
            let t = s
                .tasks
                .get(id)
                .filter(|t| {
                    t.row.op == "photo" && t.row.phase == "completed" && !t.row.location.is_empty()
                })
                .ok_or("照片尚未接收完成")?;
            (s.photo.clone(), PathBuf::from(&t.row.location))
        };
        let prepared = photo.prepare(&path)?;
        let mut s = self.state.lock().unwrap();
        let t = s
            .tasks
            .get_mut(id)
            .filter(|t| t.row.phase == "completed")
            .ok_or("照片记录已失效")?;
        prepared.commit()?;
        t.row.clipboard = true;
        Ok(())
    }
    pub fn open(&self, id: &str, folder: bool) -> Result<(), String> {
        let s = self.state.lock().unwrap();
        let t = s
            .tasks
            .get(id)
            .filter(|t| t.row.phase == "completed" && !t.row.location.is_empty())
            .ok_or("文件尚未接收完成")?;
        let path=PathBuf::from(&t.row.location);drop(s);
        media_bridge::open(&path, folder)
    }
}
fn album_access_detail(op:&str,detail:&str)->String {
    if op.starts_with("album") && ["共享存储已关闭，请在手机为这台电脑开启共享存储","未允许所有文件访问，请在手机为 LinkOS 开启此权限","请在手机允许文件访问并开启共享存储"].contains(&detail) {
        "请在手机端共享文件夹中打开权限".into()
    }else{detail.into()}
}
fn thumbnail_data(bytes:&[u8])->Result<String,String>{
    if bytes.len()>32768 || bytes.len()<4 || !bytes.starts_with(&[255,216]) || !bytes.ends_with(&[255,217]) {return Err("缩略图内容无效".into());}
    let mut reader=image::ImageReader::with_format(std::io::Cursor::new(bytes),image::ImageFormat::Jpeg);
    let mut limits=image::Limits::default();limits.max_image_width=Some(160);limits.max_image_height=Some(160);limits.max_alloc=Some(2*1024*1024);reader.limits(limits);
    reader.decode().map_err(|_|"缩略图无法解码或尺寸超限")?;
    Ok(format!("data:image/jpeg;base64,{}",base64::engine::general_purpose::STANDARD.encode(bytes)))
}
fn live(phase: &str) -> bool {
    !["completed", "failed", "stopped"].contains(&phase)
}
fn send(output: &mpsc::Sender<Message>, json: serde_json::Value) -> Result<(), String> {
    output
        .try_send(Message::Text(json.to_string().into()))
        .map_err(|_| "手机工具通道忙，请重试".into())
}
