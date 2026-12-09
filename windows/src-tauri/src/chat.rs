use serde::{Deserialize,Serialize};
use std::{collections::{BTreeMap,VecDeque},sync::{Arc,Mutex},time::{Instant,SystemTime,UNIX_EPOCH}};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

#[derive(Clone,Debug,Serialize,Deserialize)]
#[serde(tag="type",deny_unknown_fields)]
pub enum Control {
    #[serde(rename="chat")] Chat{v:u8,id:String,text:String},
    #[serde(rename="chat_ack")] Ack{v:u8,id:String},
}
pub fn valid_text(text:&str)->bool {!text.trim().is_empty() && text.len()<=2048 && !text.chars().any(|c|c.is_control() && c!='\n' && c!='\t')}
fn now_ms()->u64 {SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_millis() as u64}
impl Control {
    pub fn parse(text:&str)->Result<Self,String> {
        if text.len()>4096 {return Err("聊天消息过大".into())}
        let value:Self=serde_json::from_str(text).map_err(|_|"聊天格式无效")?;
        let (v,id)=match &value {Self::Chat{v,id,text}=>{if !valid_text(text){return Err("消息需为 1–2048 字节".into())}(*v,id)},Self::Ack{v,id}=>(*v,id)};
        if v!=1 || !crate::transfer_protocol::valid_id(id) {return Err("聊天版本或标识无效".into())}Ok(value)
    }
    fn message(&self)->Message {Message::Text(serde_json::to_string(self).unwrap().into())}
}
pub fn handles(text:&str)->bool {serde_json::from_str::<serde_json::Value>(text).ok().and_then(|v|v["type"].as_str().map(|s|matches!(s,"chat"|"chat_ack"))).unwrap_or(false)}
#[derive(Clone,Serialize)]
pub struct Entry {pub id:String,pub peer_id:String,pub text:String,pub outgoing:bool,pub status:String,pub received_at:u64,#[serde(skip)]sent_at:Option<Instant>}
struct Peer {id:String,output:mpsc::Sender<Message>,rate_at:Instant,rate:u32}
#[derive(Default)] struct State {peers:BTreeMap<String,Peer>,messages:BTreeMap<String,VecDeque<Entry>>}
#[derive(Default)] pub struct Hub {state:Mutex<State>}
pub struct Guard {hub:Arc<Hub>,session:String}
impl Drop for Guard {
    fn drop(&mut self) {
        if let Ok(mut state) = self.hub.state.lock() { state.detach(&self.session); }
    }
}
impl State {
    fn detach(&mut self, session: &str) {
        if let Some(peer) = self.peers.remove(session) {
            if let Some(rows) = self.messages.get_mut(&peer.id) {
                for row in rows.iter_mut().filter(|row| row.outgoing && row.status == "sending") {
                    row.status = "failed".into();
                    row.sent_at = None;
                }
            }
        }
    }
}
impl Hub {
    pub fn attach(self:&Arc<Self>,session:String,id:String)->(Guard,mpsc::Receiver<Message>) {
        self.attach_replacing(session, id, None)
    }
    pub(crate) fn attach_replacing(self: &Arc<Self>, session: String, id: String, previous: Option<&str>) -> (Guard, mpsc::Receiver<Message>) {
        let (output, receiver) = mpsc::channel(32);
        let mut state = self.state.lock().unwrap();
        if let Some(previous) = previous { state.detach(previous); }
        state.peers.insert(session.clone(), Peer { id, output, rate_at: Instant::now(), rate: 0 });
        (Guard { hub: self.clone(), session }, receiver)
    }
    pub fn snapshot(&self)->Vec<Entry> {let mut state=self.state.lock().unwrap();for rows in state.messages.values_mut(){for row in rows {if row.status=="sending" && row.sent_at.is_some_and(|at|at.elapsed().as_secs()>=30){row.status="failed".into();row.sent_at=None;}}}state.messages.values().flat_map(|v|v.iter().cloned()).collect()}
    pub fn send(&self,id:&str,text:String)->Result<(),String> {
        if !valid_text(&text){return Err("消息需为 1–2048 字节".into())}
        let mut s=self.state.lock().map_err(|_|"聊天状态不可用")?;
        let peers=s.peers.values().filter(|p|p.id==id).collect::<Vec<_>>();
        if peers.len()!=1 {return Err("请保持该手机的唯一安全连接，再发送消息".into())}
        let peer=peers[0];
        let mut random=[0u8;16];getrandom::fill(&mut random).map_err(|_|"随机数不可用")?;
        let key=random.iter().map(|b|format!("{b:02x}")).collect::<String>();
        peer.output.try_send(Control::Chat{v:1,id:key.clone(),text:text.clone()}.message()).map_err(|_|"聊天队列已满或连接已断开")?;
        append(&mut s,id,Entry{id:key,peer_id:id.into(),text,outgoing:true,status:"sending".into(),received_at:now_ms(),sent_at:Some(Instant::now())});Ok(())
    }
    pub(crate) fn connected_sessions(&self)->Vec<(String,String)> {
        self.state.lock().unwrap().peers.iter().map(|(session,peer)|(session.clone(),peer.id.clone())).collect()
    }
    pub(crate) fn file_status(&self,peer:&str,id:&str,name:&str,outgoing:bool,status:&str){
        let mut state=self.state.lock().unwrap();
        let id=format!("file-{id}");
        if let Some(row)=state.messages.get_mut(peer).and_then(|rows|rows.iter_mut().find(|row|row.id==id && row.outgoing==outgoing)) {
            row.status=status.to_owned();
        } else {
            append(&mut state,peer,Entry{id,peer_id:peer.into(),text:format!("文件 · {name}"),outgoing,status:status.to_owned(),received_at:now_ms(),sent_at:None});
        }
    }
    pub(crate) fn connected_peers(&self) -> std::collections::BTreeSet<String> {
        self.state.lock().unwrap().peers.values().map(|p| p.id.clone()).collect()
    }
    pub(crate) fn send_shared(&self, members: &std::collections::BTreeSet<String>, text: &str) -> Result<(), String> {
        if !valid_text(text) { return Err("消息需为 1–2048 字节".into()); }
        let mut s = self.state.lock().map_err(|_| "聊天状态不可用")?;
        if !s.peers.values().any(|p| members.contains(&p.id)) { return Err("没有在线的共享会话成员".into()); }
        let mut random = [0u8; 16];
        getrandom::fill(&mut random).map_err(|_| "随机数不可用")?;
        let key: String = random.iter().map(|byte| format!("{byte:02x}")).collect();
        let content = Control::Chat { v: 1, id: key.clone(), text: text.to_owned() }.message();
        for device in members {
            let sent = s.peers.values().find(|p| &p.id == device)
                .is_some_and(|p| p.output.try_send(content.clone()).is_ok());
            append(&mut s, device, Entry {
                id: key.clone(), peer_id: device.clone(), text: text.into(), outgoing: true,
                status: if sent { "sending" } else { "failed" }.into(),
                received_at: now_ms(), sent_at: sent.then(Instant::now),
            });
        }
        Ok(())
    }
    pub fn route(&self,session:&str,text:&str)->Result<(),String> {
        let c=Control::parse(text)?;let mut s=self.state.lock().map_err(|_|"聊天状态不可用")?;
        let peer=s.peers.get_mut(session).ok_or("未认证的消息")?;let id=peer.id.clone();
        match c {
            Control::Chat{id:key,text,..}=>{
                if peer.rate_at.elapsed().as_secs()>=1 {peer.rate_at=Instant::now();peer.rate=0};peer.rate+=1;if peer.rate>20{return Err("消息过于频繁".into())}
                let output=peer.output.clone();
                let previous=s.messages.get(&id).and_then(|rows|rows.iter().find(|r|r.id==key));
                if previous.is_some_and(|r|r.outgoing || r.text!=text) {return Err("消息标识冲突".into())}
                if previous.is_none(){append(&mut s,&id,Entry{id:key.clone(),peer_id:id.clone(),text,outgoing:false,status:"received".into(),received_at:now_ms(),sent_at:None})}
                output.try_send(Control::Ack{v:1,id:key}.message()).map_err(|_|"消息确认队列已满")?;
            },
            Control::Ack{id:key,..}=>if let Some(rows)=s.messages.get_mut(&id){for row in rows {if row.id==key && row.outgoing && row.status=="sending" {row.status="delivered".into();row.sent_at=None}}},
        }Ok(())
    }
    pub fn revoke(&self,id:&str){let mut s=self.state.lock().unwrap();s.peers.retain(|_,p|p.id!=id);s.messages.remove(id);}
}
fn append(s:&mut State,id:&str,row:Entry){let rows=s.messages.entry(id.into()).or_default();rows.push_back(row);while rows.len()>200 {rows.pop_front();}}
#[cfg(test)] mod tests {
    use super::*;
    #[test]fn shared_contract_and_delivery(){
        let vectors:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/chat-v1.json")).unwrap();
        for v in vectors["vectors"]["valid"].as_array().unwrap(){assert!(Control::parse(v.as_str().unwrap()).is_ok())}
        for v in vectors["vectors"]["invalid"].as_array().unwrap(){assert!(Control::parse(v.as_str().unwrap()).is_err())}
        assert!(!valid_text(&"中".repeat(683)));
        let hub=Arc::new(Hub::default());assert!(hub.send("phone","hello".into()).is_err());let(g,mut out)=hub.attach("s".into(),"phone".into());
        let incoming=vectors["vectors"]["valid"][0].as_str().unwrap();hub.route("s",incoming).unwrap();hub.route("s",incoming).unwrap();assert_eq!(hub.snapshot().len(),1);assert!(out.try_recv().is_ok());
        hub.send("phone","reply".into()).unwrap();assert_eq!(hub.snapshot()[1].status,"sending");drop(g);assert_eq!(hub.snapshot()[1].status,"failed");hub.revoke("phone");assert!(hub.snapshot().is_empty());
    }
}
