//! Single-direction authenticated media sharing; platform resources behind Access.
use crate::audio_bridge;
use serde::{Deserialize, Serialize};
use sha2::{Digest,Sha256};
use std::{
    collections::{BTreeMap, BTreeSet},
    sync::{Arc, Mutex},
    time::{Duration, Instant},
};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;
pub const HEADER: usize = 28;
pub const MAX_PAYLOAD: usize = 7680;
pub fn valid_id(id: &str) -> bool {
    id.len() == 32
        && id
            .bytes()
            .all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
}
pub fn handles(text: &str) -> bool {
    serde_json::from_str::<serde_json::Value>(text)
        .ok()
        .and_then(|v| v.get("type")?.as_str().map(|s| s.starts_with("audio_")))
        .unwrap_or(false)
}
pub fn media(bytes: &[u8]) -> bool {
    bytes.starts_with(b"LPAU")
}
#[derive(Debug, Deserialize)]
#[serde(tag = "type", deny_unknown_fields)]
pub enum Control {
    #[serde(rename = "audio_start")]
    Start { v: u8, id: String, anchor: String },
    #[serde(rename = "audio_stop")]
    Stop { v: u8, id: String },
    #[serde(rename = "audio_state")]
    State {
        v: u8,
        id: String,
        phase: String,
        detail: String,
    },
    #[serde(rename = "audio_ack")]
    Ack { v: u8, id: String, sequence: u32 },
    #[serde(rename="audio_environment")]
    Environment {v:u8,id:String,headphones:String,capture:String},
}
pub fn parse(text: &str) -> Result<Control, String> {
    if text.len() > 4096 {
        return Err("声音消息过大".into());
    }
    let c: Control = serde_json::from_str(text).map_err(|_| "声音消息格式无效")?;
    let (v, id) = match &c {
        Control::Start { v, id, .. }
        | Control::Stop { v, id }
        | Control::State { v, id, .. }
        | Control::Ack { v, id, .. } | Control::Environment {v,id,..} => (*v, id),
    };
    if v != 1 || !valid_id(id) {
        return Err("声音消息版本或标识无效".into());
    }
    match &c {
        Control::Environment{headphones,capture,..} if !["yes","no"].contains(&headphones.as_str()) || !["yes","no"].contains(&capture.as_str())=>return Err("声音设备状态无效".into()),
        Control::Start { anchor, .. } if !["phone", "computer"].contains(&anchor.as_str()) => {
            return Err("声音方向无效".into())
        }
        Control::State { phase, detail, .. }
            if !["ready", "failed", "stopped"].contains(&phase.as_str()) || detail.len() > 600 =>
        {
            return Err("声音状态无效".into())
        }
        Control::Ack { sequence, .. } if *sequence > i32::MAX as u32 => {
            return Err("声音序号无效".into())
        }
        _ => {}
    }
    Ok(c)
}
pub fn packet(id: &str, sequence: u32, pcm: &[u8]) -> Result<Vec<u8>, String> {
    if !valid_id(id)
        || sequence > i32::MAX as u32
        || !(4..=MAX_PAYLOAD).contains(&pcm.len())
        || pcm.len() % 4 != 0
    {
        return Err("声音数据无效".into());
    }
    let mut b = b"LPAU\x01\x02\0\0".to_vec();
    for i in (0..32).step_by(2) {
        b.push(u8::from_str_radix(&id[i..i + 2], 16).unwrap())
    }
    b.extend(sequence.to_be_bytes());
    b.extend(pcm);
    Ok(b)
}
pub struct Packet<'a> {
    pub id: String,
    pub sequence: u32,
    pub pcm: &'a [u8],
}
pub fn decode(b: &[u8]) -> Result<Packet<'_>, String> {
    if !(HEADER + 4..=HEADER + MAX_PAYLOAD).contains(&b.len())
        || (b.len() - HEADER) % 4 != 0
        || !b.starts_with(b"LPAU\x01\x02\0\0")
    {
        return Err("声音帧无效".into());
    }
    let sequence = u32::from_be_bytes(b[24..28].try_into().unwrap());
    if sequence > i32::MAX as u32 {
        return Err("声音序号无效".into());
    }
    Ok(Packet {
        id: b[8..24].iter().map(|n| format!("{n:02x}")).collect(),
        sequence,
        pcm: &b[28..],
    })
}
pub trait Stream: Send {
    fn take(&mut self) -> Option<Vec<u8>>;
    fn play(&mut self, b: &[u8], volume: u8) -> Result<(), String>;
    fn healthy(&mut self) -> bool;
}
impl Stream for audio_bridge::Bridge {
    fn take(&mut self) -> Option<Vec<u8>> {
        self.capture.try_recv().ok()
    }
    fn play(&mut self, b: &[u8], volume: u8) -> Result<(), String> {
        audio_bridge::Bridge::play(self, b, volume)
    }
    fn healthy(&mut self) -> bool {
        audio_bridge::Bridge::healthy(self)
    }
}
pub trait Access: Send + Sync {
    fn headphone_volume(&self,_endpoint:&str,_value:Option<u8>)->Result<u8,String>{Err("耳机不支持音量调节".into())}
    fn start(&self, endpoint: &str, capture: bool) -> Result<Box<dyn Stream>, String>;
    fn devices(&self)->Result<Vec<audio_bridge::Device>,String>{Ok(Vec::new())}
}
struct Native;
impl Access for Native {
    fn headphone_volume(&self,endpoint:&str,value:Option<u8>)->Result<u8,String>{audio_bridge::headphone_volume(endpoint,value)}
    fn devices(&self)->Result<Vec<audio_bridge::Device>,String>{audio_bridge::devices()}
    fn start(&self, endpoint: &str, capture: bool) -> Result<Box<dyn Stream>, String> {
        Ok(Box::new(audio_bridge::Bridge::start(endpoint, capture)?))
    }
}
#[derive(Clone, Default, Serialize)]
pub struct Snapshot {
    pub id: String,
    pub name: String,
    pub anchor: String,
    pub phase: String,
    pub detail: String,
    pub playback: String,
    pub capture: String,
    pub volume: u8,
}
impl Snapshot {
    pub fn active(&self) -> bool {
        ["ready", "streaming"].contains(&self.phase.as_str())
    }
}
struct Peer {
    name: String,
    device: String,
    wifi: bool,
    output: mpsc::Sender<Message>,
    seen: BTreeSet<String>,
    automatic:bool,
    environment:String,
}
struct Active {
    session: String,
    row: Snapshot,
    io: Box<dyn Stream>,
    sent: u32,
    acknowledged: i64,
    received: i64,
    deadline: Instant,
}
struct State {
    peers: BTreeMap<String, Peer>,
    active: Option<Active>,
    last: Snapshot,
    playback: String,
    capture: String,
    volume: u8,
    devices:Vec<audio_bridge::Device>,
    settings:Option<std::path::PathBuf>,
    configuration_failed:bool,
}
pub struct Hub {
    pub(crate) group:Mutex<crate::group_audio::Group>,
    state: Mutex<State>,
    access: Arc<dyn Access>,
}
impl Default for Hub {
    fn default() -> Self {
        Self::new(Arc::new(Native))
    }
}
pub struct Guard {
    hub: Arc<Hub>,
    session: String,
}
impl Drop for Guard {
    fn drop(&mut self) {
        self.hub.detach(&self.session)
    }
}
fn state_message(id: &str, phase: &str, detail: &str) -> Message {
    Message::Text(
        serde_json::json!({"v":1,"type":"audio_state","id":id,"phase":phase,"detail":detail})
            .to_string()
            .into(),
    )
}
impl Hub {
    pub fn new(access: Arc<dyn Access>) -> Self {
        Self {
            access,group:Mutex::default(),
            state: Mutex::new(State {
                peers: BTreeMap::new(),
                active: None,
                last: Snapshot {
                    phase: "idle".into(),
                    detail: "未共享".into(),
                    ..Default::default()
                },
                playback: String::new(),
                capture: String::new(),
                volume: 70,
                devices:Vec::new(),settings:None,configuration_failed:false,
            }),
        }
    }
    pub fn attach(
        self: &Arc<Self>,
        session: String,
        device: String,
        name: String,
        wifi: bool,
    ) -> (Guard, mpsc::Receiver<Message>) {
        self.attach_experience(session,device,name,wifi,false)
    }
    pub fn attach_experience(self:&Arc<Self>,session:String,device:String,name:String,wifi:bool,automatic:bool)->(Guard,mpsc::Receiver<Message>){
        let (tx, rx) = mpsc::channel(16);
        self.state.lock().unwrap().peers.insert(
            session.clone(),
            Peer {
                name,
                device,
                wifi,
                output: tx,
                seen: BTreeSet::new(),
                automatic:automatic && wifi,environment:String::new(),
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
    fn end(s: &mut State, phase: &str, detail: &str, notify: bool) {
        if let Some(a) = s.active.take() {
            if notify {
                if let Some(p) = s.peers.get(&a.session) {
                    let _ = p.output.try_send(state_message(&a.row.id, phase, detail));
                }
            }
            s.last = Snapshot {
                phase: phase.into(),
                detail: detail.into(),
                ..a.row
            };
            drop(a.io);
        }
    }
    fn detach(&self, session: &str) {
        let mut s = self.state.lock().unwrap();
        if s.active.as_ref().is_some_and(|a| a.session == session) {
            Self::end(&mut s, "failed", "连接已断开，声音共享已停止", false)
        }
        s.peers.remove(session);
    }
    pub fn revoke(&self, device: &str) {
        let ids: Vec<_> = self
            .state
            .lock()
            .unwrap()
            .peers
            .iter()
            .filter(|(_, p)| p.device == device)
            .map(|(id, _)| id.clone())
            .collect();
        for id in ids {
            self.detach(&id)
        }
    }
    pub fn snapshot(&self) -> Snapshot {
        let s = self.state.lock().unwrap();
        let mut row = s
            .active
            .as_ref()
            .map(|a| a.row.clone())
            .unwrap_or_else(|| s.last.clone());
        let(playback,capture)=Self::endpoints(&s);
        row.playback = playback;
        row.capture = capture;
        row.volume = s.volume;
        row
    }
    pub fn group_output_volume(&self,value:u8)->Result<(),String>{
        self.group.lock().unwrap().output_volume(self.access.as_ref(),value)
    }
    pub fn group_mode(&self,mode:crate::group_audio::Mode)->Result<(),String>{
        let state=self.state.lock().map_err(|_|"声音状态不可用")?;
        if mode!=crate::group_audio::Mode::Off && state.active.is_some(){return Err("请先停止当前声音共享".into())}
        self.group.lock().unwrap().set(mode);
        Ok(())
    }
    pub fn configure(&self, playback: String, capture: String) -> Result<(), String> {
        let mut s = self.state.lock().unwrap();
        if s.active.is_some() || self.group.lock().unwrap().enabled() {
            return Err("请先停止共享再更换设备".into());
        }
        if playback.len() > 1024 || capture.len() > 1024 {
            return Err("设备标识无效".into());
        }
        if !playback.is_empty() && s.devices.iter().any(|d|d.id==playback && !d.headphones){
            return Err("共享播放端只能选择耳机".into());
        }
        if let Some(path)=&s.settings{crate::runtime_config::reject_links(path)?;crate::runtime_config::reject_links(&path.with_extension("pending"))?;crate::trust::atomic_write(path,&serde_json::to_vec(&serde_json::json!({"v":1,"playback":playback,"capture":capture})).map_err(|_|"声音设置编码失败")?)?;}
        s.playback = playback;
        s.capture = capture;
        s.configuration_failed=false;
        Ok(())
    }
    pub fn load_settings(&self,dir:&std::path::Path)->Result<(),String>{
        #[derive(Deserialize)]#[serde(deny_unknown_fields)]struct Settings{v:u8,playback:String,capture:String}
        let path=dir.join("audio-settings.json");{let mut s=self.state.lock().map_err(|_|"声音状态不可用")?;s.settings=Some(path.clone());s.configuration_failed=true;}crate::runtime_config::reject_links(&path)?;
        let saved=if path.exists(){let bytes=std::fs::read(&path).map_err(|_|"声音设置无法读取")?;if bytes.len()>4096{return Err("声音设置无效".into())}let saved:Settings=serde_json::from_slice(&bytes).map_err(|_|"声音设置无效")?;if saved.v!=1 || saved.playback.len()>1024 || saved.capture.len()>1024{return Err("声音设置无效".into())}Some(saved)}else{None};
        let mut s=self.state.lock().map_err(|_|"声音状态不可用")?;if let Some(saved)=saved{s.playback=saved.playback;s.capture=saved.capture;}s.configuration_failed=false;Ok(())
    }
    fn endpoints(s:&State)->(String,String){
        if s.configuration_failed{return(String::new(),String::new())}
        let playback=if s.playback.is_empty(){s.devices.iter().find(|d|d.headphones && d.default).or_else(||s.devices.iter().find(|d|d.headphones)).map(|d|d.id.clone()).unwrap_or_default()}else if s.devices.iter().any(|d|d.id==s.playback && !d.headphones){String::new()}else{s.playback.clone()};
        let capture=if s.capture.is_empty(){s.devices.iter().find(|d|d.default).map(|d|d.id.clone()).unwrap_or_default()}else{s.capture.clone()};(playback,capture)
    }
    pub fn refresh_environment(&self){
        let devices=self.access.devices().unwrap_or_default();let mut s=self.state.lock().unwrap();s.devices=devices;
        let(playback,capture)=Self::endpoints(&s);
        let headphones=s.devices.iter().any(|d|d.id==playback && d.headphones);
        let can_capture=s.devices.iter().any(|d|d.id==capture);
        // An auto-selected route changing cannot leak a previous stream to another output.
        if let Some(a)=&s.active{let endpoint=if a.row.anchor=="phone"{&capture}else{&playback};let selected=if a.row.anchor=="phone"{&a.row.capture}else{&a.row.playback};if selected!=endpoint || !s.devices.iter().any(|d|&d.id==selected){Self::end(&mut s,"stopped","声音设备已变化",true);}}
        for(session,peer)in &mut s.peers{if !peer.automatic{continue}let digest=Sha256::digest(format!("{session}|{playback}|{capture}|{headphones}|{can_capture}").as_bytes());let id:String=digest[..16].iter().map(|b|format!("{b:02x}")).collect();
            if peer.environment!=id{let message=Message::Text(serde_json::json!({"v":1,"type":"audio_environment","id":id,"headphones":if headphones{"yes"}else{"no"},"capture":if can_capture{"yes"}else{"no"}}).to_string().into());if peer.output.try_send(message).is_ok(){peer.environment=id;}}
        }
    }
    pub fn volume(&self, value: u8) -> Result<(), String> {
        if value > 100 {
            return Err("音量范围无效".into());
        }
        self.state.lock().unwrap().volume = value;
        Ok(())
    }
    pub fn stop(&self, id: &str) -> Result<(), String> {
        let mut s = self.state.lock().unwrap();
        if s.active.as_ref().is_some_and(|a| a.row.id == id) {
            Self::end(&mut s, "stopped", "电脑已停止声音共享", true)
        }
        Ok(())
    }
    pub fn route(&self, session: &str, text: &str) -> Result<(), String> {
        let c = parse(text)?;
        let mut s = self.state.lock().map_err(|_| "声音状态不可用")?;
        if !s.peers.contains_key(session) {
            return Err("声音会话不存在".into());
        }
        match c {
            Control::Start { id, anchor, .. } => {
                let p = s.peers.get(session).unwrap();
                if !p.wifi || s.active.is_some() || self.group.lock().unwrap().enabled() {
                    return p
                        .output
                        .try_send(state_message(
                            &id,
                            "failed",
                            if !p.wifi {
                                "声音共享需要 Wi-Fi"
                            } else {
                                "已有声音共享，请先停止"
                            },
                        ))
                        .map_err(|_| "声音回复失败".into());
                }
                let p = s.peers.get_mut(session).unwrap();
                if p.seen.len() >= 512 || !p.seen.insert(id.clone()) {
                    return Err("声音请求重复或过多".into());
                }
                let(playback,capture)=Self::endpoints(&s);
                let endpoint = if anchor == "phone" {
                    capture.clone()
                } else {
                    playback.clone()
                };
                let io = match self.access.start(&endpoint, anchor == "phone") {
                    Ok(io) => io,
                    Err(e) => {
                        s.peers
                            .get(session)
                            .unwrap()
                            .output
                            .try_send(state_message(&id, "failed", &e))
                            .map_err(|_| "声音回复失败")?;
                        return Ok(());
                    }
                };
                let p = s.peers.get(session).unwrap();
                p.output
                    .try_send(state_message(&id, "ready", "声音通道已就绪"))
                    .map_err(|_| "声音回复失败")?;
                s.active = Some(Active {
                    session: session.into(),
                    row: Snapshot {
                        id,
                        name: p.name.clone(),
                        anchor,
                        phase: "ready".into(),
                        detail: "等待声音".into(),
                        playback,capture,
                        ..Default::default()
                    },
                    io,
                    sent: 0,
                    acknowledged: -1,
                    received: -1,
                    deadline: Instant::now() + Duration::from_secs(3),
                });
                Ok(())
            }
            Control::Stop { id, .. } => {
                if let Some(a) = &s.active {
                    if a.row.id == id {
                        if a.session != session {
                            return Err("声音停止来自其他会话".into());
                        }
                        Self::end(&mut s, "stopped", "手机已停止声音共享", false)
                    }
                }
                Ok(())
            }
            Control::Ack { id, sequence, .. } => {
                let Some(a) = s.active.as_mut().filter(|a| a.row.id == id) else {
                    return Ok(());
                };
                if a.session != session
                    || a.row.anchor != "phone"
                    || sequence as i64 <= a.acknowledged
                    || sequence >= a.sent
                {
                    return Err("声音确认无效".into());
                }
                a.acknowledged = sequence as i64;
                a.deadline = Instant::now() + Duration::from_secs(3);
                a.row.phase = "streaming".into();
                a.row.detail = "耳机播放中 · 电脑已静音".into();
                Ok(())
            }
            _ => Err("声音消息方向无效".into()),
        }
    }
    pub fn receive(&self, session: &str, bytes: &[u8]) -> Result<(), String> {
        let p = decode(bytes)?;
        let mut s = self.state.lock().unwrap();
        if !s.peers.contains_key(session) {
            return Err("声音会话不存在".into());
        }
        let volume = s.volume;
        let Some(a) = s.active.as_mut() else {
            return Ok(());
        };
        if a.row.id != p.id {
            return Ok(());
        }
        if a.session != session || a.row.anchor != "computer" || p.sequence as i64 != a.received + 1
        {
            return Err("声音数据方向或序号无效".into());
        }
        a.io.play(p.pcm, volume)?;
        a.received = p.sequence as i64;
        a.deadline = Instant::now() + Duration::from_secs(3);
        a.row.phase = "streaming".into();
        a.row.detail = "手机声音正在电脑耳机中混播".into();
        s.peers
            .get(session)
            .unwrap()
            .output
            .try_send(Message::Text(
                serde_json::json!({"v":1,"type":"audio_ack","id":p.id,"sequence":p.sequence})
                    .to_string()
                    .into(),
            ))
            .map_err(|_| "声音确认发送失败".into())
    }
    pub fn tick(&self) {
        let mut s = self.state.lock().unwrap();
        {
            let mut group=self.group.lock().unwrap();
            if group.enabled(){
                let(playback,capture)=Self::endpoints(&s);
                let play=if s.devices.iter().any(|d|d.id==playback && d.headphones){playback.as_str()}else{""};
                let capture=if s.devices.iter().any(|d|d.id==capture){capture.as_str()}else{""};
                group.tick(self.access.as_ref(),play,capture);
            }
        }
        let Some(a) = s.active.as_mut() else { return };
        if !a.io.healthy() || Instant::now() >= a.deadline {
            Self::end(&mut s, "failed", "声音设备或连接不可用，请重新开始", true);
            return;
        }
        if a.row.anchor != "phone" {
            return;
        }
        let session = a.session.clone();
        let output = match s.peers.get(&session) {
            Some(p) => p.output.clone(),
            None => return,
        };
        let a = s.active.as_mut().unwrap();
        for _ in 0..4 {
            let Some(pcm) = a.io.take() else { break };
            if a.sent as i64 - a.acknowledged - 1 >= 4 {
                continue;
            }
            let message = match packet(&a.row.id, a.sent, &pcm) {
                Ok(b) => Message::Binary(b.into()),
                Err(_) => {
                    Self::end(&mut s, "failed", "声音采集数据无效", true);
                    return;
                }
            };
            if output.try_send(message).is_err() {
                Self::end(&mut s, "failed", "声音通道拥塞，请重新开始", true);
                return;
            }
            a.sent += 1;
        }
    }
}
#[cfg(test)]
#[path = "audio_share_tests.rs"]
mod tests;
