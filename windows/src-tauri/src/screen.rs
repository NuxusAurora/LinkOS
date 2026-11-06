//! Authenticated, memory-only screen receiver. No UI, file or camera dependencies.
use base64::{engine::general_purpose::STANDARD, Engine};
use image::ImageDecoder;
use serde::{Deserialize, Serialize};
use std::{collections::{BTreeMap, BTreeSet}, io::Cursor, sync::{Arc, Mutex}, time::{Duration, Instant}};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

pub const HEADER:usize=40;
pub const MAX_PAYLOAD:usize=64000;
pub fn valid_id(id:&str)->bool {id.len()==32 && id.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b))}
pub fn handles(text:&str)->bool {serde_json::from_str::<serde_json::Value>(text).ok().and_then(|v|v.get("type")?.as_str().map(|s|s.starts_with("screen_"))).unwrap_or(false)}
pub fn media(bytes:&[u8])->bool {bytes.starts_with(b"LPSC")}
#[derive(Debug,Deserialize)]
#[serde(tag="type",deny_unknown_fields)]
pub enum Control {
    #[serde(rename="screen_start")] Start{v:u8,id:String},
    #[serde(rename="screen_stop")] Stop{v:u8,id:String},
    #[serde(rename="screen_state")] State{v:u8,id:String,phase:String,detail:String},
    #[serde(rename="screen_ack")] Ack{v:u8,id:String,sequence:u32},
}
pub fn parse(text:&str)->Result<Control,String> {
    if text.len()>4096{return Err("投屏消息过大".into())}
    let c:Control=serde_json::from_str(text).map_err(|_|"投屏消息格式无效")?;
    let (v,id)=match &c {Control::Start{v,id}|Control::Stop{v,id}|Control::State{v,id,..}|Control::Ack{v,id,..}=>(*v,id)};
    if v!=1 || !valid_id(id){return Err("投屏版本或标识无效".into())}
    match &c {
        Control::State{phase,detail,..} if !["ready","failed","stopped"].contains(&phase.as_str()) || detail.len()>600=>return Err("投屏状态无效".into()),
        Control::Ack{sequence,..} if *sequence>i32::MAX as u32=>return Err("投屏序号无效".into()),_=>{}
    }
    Ok(c)
}
pub struct Packet<'a>{pub id:String,pub sequence:u32,pub time_us:u64,pub width:u16,pub height:u16,pub jpeg:&'a[u8]}
pub fn packet(b:&[u8])->Result<Packet<'_>,String> {
    if b.len()<=HEADER || b.len()>HEADER+MAX_PAYLOAD || !b.starts_with(b"LPSC\x01\x01\x00\x00"){return Err("投屏帧头或大小无效".into())}
    let p=Packet{id:b[8..24].iter().map(|v|format!("{v:02x}")).collect(),sequence:u32::from_be_bytes(b[24..28].try_into().unwrap()),time_us:u64::from_be_bytes(b[28..36].try_into().unwrap()),width:u16::from_be_bytes(b[36..38].try_into().unwrap()),height:u16::from_be_bytes(b[38..40].try_into().unwrap()),jpeg:&b[40..]};
    if p.sequence>i32::MAX as u32 || p.time_us>i64::MAX as u64 || p.width==0 || p.height==0 || p.width.max(p.height)>1280 || p.width.min(p.height)>720{return Err("投屏帧参数无效".into())}
    Ok(p)
}
#[derive(Clone,Default,Serialize)]
pub struct Snapshot {pub id:String,pub device:String,pub name:String,pub phase:String,pub detail:String,pub sequence:Option<u32>,pub width:u16,pub height:u16,pub preview:String}
impl Snapshot {pub fn active(&self)->bool {["starting","streaming"].contains(&self.phase.as_str())}}
struct Peer {device:String,name:String,wifi:bool,output:mpsc::Sender<Message>,seen:BTreeSet<String>}
struct Stream {row:Snapshot,session:String,last_time:u64,last_frame:Instant,budget_at:Instant,budget:u8}
#[derive(Default)]
struct State {peers:BTreeMap<String,Peer>,stream:Option<Stream>}
#[derive(Default)]
pub struct Hub {state:Mutex<State>}
pub struct Guard {hub:Arc<Hub>,session:String}
impl Drop for Guard {fn drop(&mut self){self.hub.detach(&self.session)}}
fn status(id:&str,phase:&str,detail:&str)->Message {Message::Text(serde_json::json!({"v":1,"type":"screen_state","id":id,"phase":phase,"detail":detail}).to_string().into())}
impl Hub {
    pub fn attach(self:&Arc<Self>,session:String,device:String,name:String,transport:&str)->(Guard,mpsc::Receiver<Message>) {
        let (tx,rx)=mpsc::channel(16);
        self.state.lock().unwrap().peers.insert(session.clone(),Peer{device,name,wifi:crate::session_protocol::broadband(transport),output:tx,seen:BTreeSet::new()});
        (Guard{hub:self.clone(),session},rx)
    }
    fn detach(&self,session:&str) {
        let mut s=self.state.lock().unwrap();s.peers.remove(session);
        if let Some(t)=s.stream.as_mut().filter(|t|t.session==session && t.row.active()){t.row.phase="failed".into();t.row.detail="连接已断开，投屏已停止".into();t.row.preview.clear();}
    }
    pub fn revoke(&self,device:&str) {
        let ids:Vec<_>=self.state.lock().unwrap().peers.iter().filter(|(_,p)|p.device==device).map(|(id,_)|id.clone()).collect();
        for id in ids {self.detach(&id)}
    }
    pub fn snapshot(&self,frames:bool)->Snapshot {
        let s=self.state.lock().unwrap();let Some(t)=&s.stream else{return Snapshot{phase:"idle".into(),detail:"在手机打开“屏幕投屏”，选择这台电脑后开始".into(),..Default::default()}};
        let mut row=t.row.clone();if !frames{row.preview.clear()}else if row.active() && t.last_frame.elapsed()>Duration::from_secs(2){row.preview.clear();row.detail="正在等待新画面".into()};row
    }
    pub fn route(&self,session:&str,text:&str)->Result<(),String> {
        let c=parse(text)?;let mut s=self.state.lock().map_err(|_|"投屏状态不可用")?;
        if !s.peers.contains_key(session){return Err("投屏会话不存在".into())}
        match c {
            Control::Start{id,..}=>{
                let peer=s.peers.get(session).unwrap();
                if !peer.wifi || s.stream.as_ref().is_some_and(|t|t.row.active()) {
                    return peer.output.try_send(status(&id,"failed",if !peer.wifi{"实时投屏需要 Wi-Fi 连接"}else{"电脑已有投屏，请先停止"})).map_err(|_|"投屏回复失败".into());
                }
                let peer=s.peers.get_mut(session).unwrap();
                if peer.seen.len()>=512 || !peer.seen.insert(id.clone()){return Err("投屏请求重复或过多，请重新连接".into())}
                peer.output.try_send(status(&id,"ready","电脑已就绪")).map_err(|_|"投屏回复失败")?;
                let row=Snapshot{id,device:peer.device.clone(),name:peer.name.clone(),phase:"starting".into(),detail:"等待手机画面".into(),..Default::default()};
                let now=Instant::now();s.stream=Some(Stream{row,session:session.into(),last_time:0,last_frame:now,budget_at:now,budget:0});Ok(())
            },
            Control::Stop{id,..}=>{
                if let Some(t)=s.stream.as_mut().filter(|t|t.row.id==id) {
                    if t.session!=session{return Err("投屏停止来自其他会话".into())}
                    t.row.phase="stopped".into();t.row.detail="手机已停止投屏".into();t.row.preview.clear();
                }Ok(())
            },_=>Err("投屏消息方向无效".into())
        }
    }
    pub fn receive(&self,session:&str,bytes:&[u8])->Result<(),String> {
        let p=packet(bytes)?;
        let mut s=self.state.lock().map_err(|_|"投屏状态不可用")?;
        if !s.peers.contains_key(session){return Err("投屏会话不存在".into())}
        let t=s.stream.as_mut().ok_or("没有已确认的投屏")?;
        if t.session!=session || t.row.id!=p.id{return Err("投屏帧来自其他会话".into())}
        if !t.row.active(){return Ok(())} // One in-flight frame may arrive after local stop.
        let expected=t.row.sequence.map_or(0,|n|n+1);
        if p.sequence!=expected || (t.row.sequence.is_some() && p.time_us<=t.last_time){return Err("投屏序号或时间无效".into())}
        // Tolerate network jitter at twice the sender cadence, but bound authenticated decode work.
        if t.budget_at.elapsed()>=Duration::from_secs(1){t.budget_at=Instant::now();t.budget=0;}
        if t.budget>=16{return Err("投屏帧率超限".into())}t.budget+=1;
        let decoder=image::codecs::jpeg::JpegDecoder::new(Cursor::new(p.jpeg)).map_err(|_|"投屏 JPEG 无效")?;
        if decoder.dimensions()!=(p.width as u32,p.height as u32){return Err("投屏 JPEG 尺寸不匹配".into())}
        // Decode only after dimension limits; reject malformed payloads before giving them to WebView.
        image::load_from_memory_with_format(p.jpeg,image::ImageFormat::Jpeg).map_err(|_|"投屏 JPEG 无效")?;
        t.row.preview=STANDARD.encode(p.jpeg);t.row.sequence=Some(p.sequence);t.row.width=p.width;t.row.height=p.height;t.last_time=p.time_us;t.last_frame=Instant::now();t.row.phase="streaming".into();t.row.detail="正在显示手机屏幕".into();
        let ack=Message::Text(serde_json::json!({"v":1,"type":"screen_ack","id":p.id,"sequence":p.sequence}).to_string().into());
        s.peers.get(session).unwrap().output.try_send(ack).map_err(|_|"投屏确认发送失败".into())
    }
    pub fn stop(&self,id:&str,detail:&str)->Result<(),String> {
        let mut s=self.state.lock().map_err(|_|"投屏状态不可用")?;
        let Some(t)=s.stream.as_mut().filter(|t|t.row.id==id && t.row.active()) else{return Ok(())};
        t.row.phase="stopped".into();t.row.detail=detail.into();t.row.preview.clear();let session=t.session.clone();
        if let Some(peer)=s.peers.get(&session){peer.output.try_send(status(id,"stopped",detail)).map_err(|_|"停止请求未送达，手机将超时停止")?;}Ok(())
    }
    pub fn tick(&self) {
        let expired={let s=self.state.lock().unwrap();s.stream.as_ref().filter(|t|t.row.active() && t.last_frame.elapsed()>Duration::from_secs(10)).map(|t|t.row.id.clone())};
        if let Some(id)=expired{let _=self.stop(&id,"长时间未收到画面，投屏已停止");}
    }
}

#[cfg(test)]
#[path="screen_tests.rs"]
mod tests;
