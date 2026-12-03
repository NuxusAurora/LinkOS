use std::{
    collections::BTreeMap,
    sync::{Arc, Mutex},
    time::{Duration, Instant},
};

use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

const HEADER: usize = 165;
const MAX_PAYLOAD: usize = 4400;
const MAX_LINKS: usize = 8;

fn is_hex(bytes: &[u8]) -> bool {
    bytes.iter().all(|byte| byte.is_ascii_digit() || (b'a'..=b'f').contains(byte))
}

pub(crate) struct Relay {
    state: Mutex<State>,
    pub(crate) endpoints: crate::mesh_endpoint::Endpoints,
    pub(crate) audio_endpoints:crate::mesh_endpoint::Endpoints,
    pub(crate) group_endpoints: crate::mesh_endpoint::Endpoints,
    pub(crate) group_chat: crate::shared_chat::SharedChat,
}

impl Default for Relay {
    fn default()->Self {Self{state:Mutex::default(),endpoints:Default::default(),group_endpoints:Default::default(),
        audio_endpoints:crate::mesh_endpoint::Endpoints::audio(),group_chat:Default::default()}}
}
const AUDIO_WRAPPER:&[u8]=b"\x18!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!";
pub(crate) fn audio_payload(bytes:&[u8])->Option<&[u8]> {
    bytes.strip_prefix(AUDIO_WRAPPER).filter(|b|matches!(b.first(),Some(31..=34)))
}

#[derive(Default)]
struct State {
    neighbours: BTreeMap<String, Neighbour>,
    seen: BTreeMap<Vec<u8>, Instant>,
    routes: BTreeMap<String,GroupRoute>,
}

#[derive(Clone)]
struct GroupRoute {
    key:Vec<u8>,
    via:String,
    hops:u8,
    role:u8,
    seen:Instant,
    learned:Instant,
    desktop_attempted:bool,
}

struct Neighbour {
    transport: &'static str,
    session: String,
    output: mpsc::Sender<Message>,
    rate_at: Instant,
    rate: u8,
}

pub(crate) struct LinkGuard {
    hub: Arc<Relay>,
    peer: String,
    session: String,
}

impl Drop for LinkGuard {
    fn drop(&mut self) {
        if let Ok(mut state) = self.hub.state.lock() {
            if state.neighbours.get(&self.peer).is_some_and(|link| link.session == self.session) {
                state.neighbours.remove(&self.peer);
                state.routes.retain(|_,r| r.via!=self.peer);
            }
        }
    }
}

impl Relay {
    pub(crate) fn attach(
        self: &Arc<Self>, peer: String, session: String, transport: &'static str,
    ) -> Result<(LinkGuard, mpsc::Receiver<Message>), String> {
        let (output, receiver) = mpsc::channel(16);
        let mut state = self.state.lock().map_err(|_| "中继状态不可用")?;
        if !state.neighbours.contains_key(&peer) && state.neighbours.len() >= MAX_LINKS {
            return Err("中继连接已达上限".into());
        }
        state.neighbours.insert(peer.clone(), Neighbour {
            session: session.clone(), transport, output, rate_at: Instant::now(), rate: 0,
        });
        Ok((LinkGuard { hub: self.clone(), peer, session }, receiver))
    }

    pub(crate) fn neighbour_transports(&self) -> BTreeMap<String,&'static str> {
        self.state.lock().map(|s|s.neighbours.iter().map(|(id,n)|(id.clone(),n.transport)).collect()).unwrap_or_default()
    }

    pub(crate) fn active(&self, peer: &str, session: &str) -> bool {
        self.state.lock().is_ok_and(|state| {
            state.neighbours.get(peer).is_some_and(|link| link.session == session)
        })
    }

    pub(crate) fn revoke(&self, peer: &str) {
        self.endpoints.revoke(peer);
        self.group_endpoints.revoke(peer);
        self.audio_endpoints.revoke(peer);
        self.group_chat.remove(peer);
        if let Ok(mut state) = self.state.lock() {
            state.neighbours.remove(peer);
            state.routes.retain(|_,r| r.via!=peer);
        }
    }

    pub(crate) fn connected(&self) -> bool {
        self.state.lock().is_ok_and(|state| !state.neighbours.is_empty())
    }

    pub(crate) fn originate(&self, local: &str, destination: &str, payload: &[u8]) -> Result<(), String> {
        let wrapped;
        let payload=if matches!(payload.first(),Some(31..=34)){wrapped=[AUDIO_WRAPPER,payload].concat();wrapped.as_slice()}else{payload};
        let group=payload.first().is_some_and(|b|(21..=24).contains(b));
        if payload.is_empty() || payload.len()>if group{33_000}else{MAX_PAYLOAD} || local.len()!=64 || destination.len()!=64 ||
            !is_hex(local.as_bytes()) || !is_hex(destination.as_bytes()) || local==destination {return Err("中继消息无效".into());}
        let frame=encode(local,destination,payload,group)?;
        let state=self.state.lock().map_err(|_|"中继状态不可用")?;
        let sent=if group {send_group(&state,destination,"",frame)} else {relay(&state,destination,"",frame)};
        if sent{Ok(())}else{Err("暂无中继链路".into())}
    }

    pub(crate) fn group_key(&self,id:&str)->Option<Vec<u8>> {
        let s=self.state.lock().ok()?;
        s.routes.get(id).filter(|r|r.role!=0 && r.seen.elapsed()<Duration::from_secs(20)
            && s.neighbours.contains_key(&r.via)).map(|r|r.key.clone())
    }

    pub(crate) fn new_desktops(&self,local:&str)->Vec<String> {
        let Ok(mut state)=self.state.lock() else {return Vec::new()};
        state.routes.iter_mut().filter_map(|(id,route)|{
            if local >= id.as_str() || route.role!=2 || route.desktop_attempted || route.seen.duration_since(route.learned)<Duration::from_secs(4) || route.seen.elapsed()>=Duration::from_secs(20){return None}
            route.desktop_attempted=true;
            Some(id.clone())
        }).collect()
    }

    pub(crate) fn advertise(&self,local:&str,peer:&str,key:&[u8],name:&str) {
        let Ok(s)=self.state.lock() else{return};
        // The Android dialler probes first, so old relay-only clients never receive new traffic.
        if !s.routes.get(peer).is_some_and(|r|r.via==peer && r.seen.elapsed()<Duration::from_secs(20)){return}
        if let Some(link)=s.neighbours.get(peer){
            let body=[&[20,2,key.len() as u8][..],key,name.as_bytes()].concat();
            if let Ok(frame)=encode(local,peer,&body,false){let _=link.output.try_send(Message::Binary(frame.into()));}
        }
    }

    pub(crate) fn receive(
        &self, local: &str, peer: &str, session: &str, bytes: &[u8],
    ) -> Result<Option<(String, Vec<u8>)>, String> {
        if bytes.len()<=HEADER{return Err("中继帧过短".into())}
        let group=&bytes[..4]==b"LMG2" && (21..=24).contains(&bytes[HEADER]);
        if bytes.len()>HEADER+(if group{33_000}else{MAX_PAYLOAD}) ||
            (!group && (&bytes[..4]!=b"LMR1" || (21..=24).contains(&bytes[HEADER]))) || !(1..=8).contains(&bytes[4]) ||
            !is_hex(&bytes[5..HEADER]) || bytes[5..69]==bytes[69..133]{return Err("中继帧无效".into())}
        let mut state = self.state.lock().map_err(|_| "中继状态不可用")?;
        let link = state.neighbours.get_mut(peer).filter(|link| link.session == session)
            .ok_or("中继连接已关闭")?;
        let now = Instant::now();
        if group {
            if !state.routes.get(peer).is_some_and(|r|r.via==peer && r.seen.elapsed()<Duration::from_secs(20)){
                return Ok(None)
            }
            let dst=std::str::from_utf8(&bytes[69..133]).map_err(|_|"无效目标")?;
            let src=std::str::from_utf8(&bytes[5..69]).map_err(|_|"无效来源")?;
            if src==local{return Ok(None)}
            if dst==local{return Ok(Some((src.into(),bytes[HEADER..].to_vec())))}
            if bytes[4]>1 {let mut frame=bytes.to_vec();frame[4]-=1;send_group(&state,dst,peer,frame);}
            return Ok(None)
        }
        if now.duration_since(link.rate_at) >= Duration::from_secs(1) {
            link.rate_at = now;
            link.rate = 0;
        }
        link.rate += 1;
        if link.rate > 40 { return Err("中继消息过于频繁".into()); }
        if &bytes[5..69] == local.as_bytes() { return Ok(None); }
        let key = [&bytes[5..69], &bytes[133..165]].concat();
        state.seen.retain(|_, at| now.duration_since(*at) < Duration::from_secs(120));
        if state.seen.contains_key(&key) || state.seen.len() >= 4096 { return Ok(None); }
        state.seen.insert(key, now);

        let destination = std::str::from_utf8(&bytes[69..133]).map_err(|_| "中继目标无效")?;
        if destination == local {
            let source = std::str::from_utf8(&bytes[5..69]).map_err(|_| "中继来源无效")?;
            if bytes[HEADER]==20 {
                let body=&bytes[HEADER..];
                if body.len()<5 || body.len()>360 || body[1]>2{return Ok(None)}
                let len=body[2] as usize;
                if !(64..=128).contains(&len) || body.len()<=3+len{return Ok(None)}
                let public=&body[3..3+len];
                let Ok(name)=std::str::from_utf8(&body[3+len..]) else{return Ok(None)};
                if !crate::session_protocol::valid_name(name) || crate::session_protocol::fingerprint(public)!=source{return Ok(None)}
                if bytes[4]==8 && source!=peer || bytes[4]<8 && !state.routes.get(peer).is_some_and(|r|r.via==peer){return Ok(None)}
                state.routes.retain(|_,r|r.seen.elapsed()<Duration::from_secs(20));
                if state.routes.len()>=64 && !state.routes.contains_key(source){return Ok(None)}
                if state.routes.get(source).is_some_and(|r|r.via!=peer && r.hops>bytes[4] && r.seen.elapsed()<Duration::from_secs(8)){return Ok(None)}
                let old=state.routes.get(source).filter(|r|r.via==peer && r.role==body[1]);
                let learned=old.map_or(now,|r|r.learned);
                let desktop_attempted=old.is_some_and(|r|r.desktop_attempted);
                state.routes.insert(source.into(),GroupRoute{learned,desktop_attempted,key:public.into(),via:peer.into(),hops:bytes[4],role:body[1],seen:now});
                if bytes[4]>1 {
                    for (id,link) in &state.neighbours {
                        if id==source || id==peer || !state.routes.get(id).is_some_and(|r|r.via==*id){continue}
                        let mut next=bytes.to_vec();next[4]-=1;next[69..133].copy_from_slice(id.as_bytes());
                        let _=link.output.try_send(Message::Binary(next.into()));
                    }
                }
                return Ok(None)
            }
            return Ok(Some((source.into(), bytes[HEADER..].to_vec())));
        }
        if bytes[4] > 1 {
            let mut encoded = bytes.to_vec();
            encoded[4] -= 1;
            relay(&state, destination, peer, encoded);
        }
        Ok(None)
    }
}

fn encode(local:&str,destination:&str,data:&[u8],group:bool)->Result<Vec<u8>,String>{
    let mut nonce=[0u8;16];getrandom::fill(&mut nonce).map_err(|_|"中继随机数不可用")?;
    let id:String=nonce.iter().map(|byte|format!("{byte:02x}")).collect();
    Ok([(if group{b"LMG2"}else{b"LMR1"}).as_slice(),&[8],local.as_bytes(),destination.as_bytes(),id.as_bytes(),data].concat())
}
fn send_group(state:&State,dest:&str,ingress:&str,frame:Vec<u8>)->bool{
    state.routes.get(dest).filter(|r|r.via!=ingress && r.seen.elapsed()<Duration::from_secs(20))
        .and_then(|r|state.neighbours.get(&r.via)).is_some_and(|l|l.output.try_send(Message::Binary(frame.into())).is_ok())
}

fn relay(state: &State, destination: &str, ingress: &str, frame: Vec<u8>) -> bool {
        let message = Message::Binary(frame.into());
        if let Some(link) = state.neighbours.get(destination).filter(|_| destination != ingress) {
            return link.output.try_send(message).is_ok();
        }
        let mut sent = false;
        for (id, next) in &state.neighbours {
            if id != ingress && next.output.try_send(message.clone()).is_ok() { sent = true; }
        }
        sent
}
