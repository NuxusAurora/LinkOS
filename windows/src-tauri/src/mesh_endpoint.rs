use crate::{mesh_crypto, mesh_relay::Relay, session_protocol as protocol};
use p256::ecdsa::{Signature, SigningKey, signature::Signer};
use std::{
    collections::BTreeMap,
    sync::{Arc, Mutex},
    time::{Duration, Instant},
};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;
use p256::pkcs8::EncodePublicKey;

const HELLO: u8 = 1;
const ANSWER: u8 = 2;
const DATA: u8 = 3;
const MAX_PEERS: usize = 8;

#[derive(Default)]
pub(crate) struct Endpoints {
    audio:bool,
    state: Mutex<State>,
}

#[derive(Default)]
struct State {
    signer: Option<Arc<SigningKey>>,
    pending: BTreeMap<String, (Instant, mesh_crypto::Channel,bool)>,
    dials:BTreeMap<String,(Instant,mesh_crypto::Initiator)>,
    active: BTreeMap<String, Peer>,
}

struct Peer {
    channel: mesh_crypto::Channel,
    id: String,
    last_seen: Instant,
    input: mpsc::Sender<Message>,
    fragment:Option<(usize,Vec<u8>)>,
}

pub(crate) struct Accepted {
    owner: Arc<Relay>,
    local: String,
    base:u8,
    pub peer: String,
    pub id: String,
    pub input: mpsc::Receiver<Message>,
}

impl Accepted {
    fn endpoint(&self) -> &Endpoints {
        match self.base {30=>&self.owner.audio_endpoints,20=>&self.owner.group_endpoints,_=>&self.owner.endpoints}
    }
}

impl Drop for Accepted {
    fn drop(&mut self) {
        if let Ok(mut state) = self.endpoint().state.lock() {
            if state.active.get(&self.peer).is_some_and(|peer| peer.id == self.id) {
                state.active.remove(&self.peer);
            }
        }
    }
}

impl Accepted {
    pub(crate) fn send(&self, text: &str) -> Result<(), String> {
        let packet = {
            let mut state = self.endpoint().state.lock().map_err(|_| "中继状态不可用")?;
            let peer = state.active.get_mut(&self.peer).filter(|p| p.id == self.id).ok_or("中继已断开")?;
            seal(peer, text, self.base)?
        };
        self.owner.originate(&self.local, &self.peer, &packet)
    }

    pub(crate) fn send_binary(&self,bytes:&[u8])->Result<(),String> {
        let limit=crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER;
        if self.base==0 || bytes.is_empty() || bytes.len()>limit{return Err("无效组文件帧".into())}
        let mut state=self.endpoint().state.lock().map_err(|_|"组网状态不可用")?;
        let peer=state.active.get_mut(&self.peer).filter(|p| p.id==self.id).ok_or("组会话已断开")?;
        for (index,chunk) in bytes.chunks(32768).enumerate(){
            let offset=(index*32768) as u32;
            let plain=[&[0u8][..],&(bytes.len() as u32).to_be_bytes(),&offset.to_be_bytes(),chunk].concat();
            let encrypted=peer.channel.seal_bounded(&plain,32_778)?;
            let packet=[&[self.base+4][..],peer.id.as_bytes(),&encrypted].concat();
            self.owner.originate(&self.local,&self.peer,&packet)?;
        }
        Ok(())
    }

    pub(crate) fn alive(&self) -> bool {
        self.endpoint().state.lock().is_ok_and(|state| {
            state.active.get(&self.peer).is_some_and(|p| p.id == self.id && p.last_seen.elapsed() < Duration::from_secs(40))
        })
    }
}

impl Endpoints {
    pub(crate) fn audio()->Self {Self{audio:true,..Self::default()}}
    fn base(&self,group:bool)->u8 {if self.audio{30}else if group{20}else{0}}
    pub(crate) fn set_signer(&self, key: Arc<SigningKey>) -> Result<(), String> {
        self.state.lock().map_err(|_| "中继状态不可用")?.signer = Some(key);
        Ok(())
    }

    pub(crate) fn public_key(&self)->Option<Vec<u8>>{
        let s=self.state.lock().ok()?;
        Some(s.signer.as_ref()?.verifying_key().to_public_key_der().ok()?.as_bytes().into())
    }

    pub(crate) fn dial(&self,relay:&Relay,local:&str,remote:&str)->Result<(),String>{
        let mut s=self.state.lock().map_err(|_|"组网状态不可用")?;
        s.dials.retain(|_,(at,_)|at.elapsed()<Duration::from_secs(8));
        s.pending.retain(|_,(at,_,_)|at.elapsed()<Duration::from_secs(10));
        if s.dials.contains_key(remote) || s.pending.contains_key(remote) || s.active.contains_key(remote) || s.dials.len()>=64{return Ok(())}
        let signer=s.signer.as_ref().ok_or("组网身份未加载")?;
        let pending=mesh_crypto::initiate(local,remote,|bytes|{
            let sig:Signature=signer.sign(bytes);Ok(sig.to_der().as_bytes().to_vec())
        })?;
        let offer=[&[self.base(true)+1][..],pending.hello.key.as_bytes(),b"\n",pending.hello.signature.as_bytes()].concat();
        relay.originate(local,remote,&offer)?;
        s.dials.insert(remote.to_string(),(Instant::now(),pending));Ok(())
    }

    pub(crate) fn revoke(&self, device: &str) {
        if let Ok(mut state) = self.state.lock() {
            state.pending.remove(device);state.dials.remove(device);
            state.active.remove(device);
        }
    }

    pub(crate) fn receive(
        &self, relay: &Arc<Relay>, local: &str, source: &str, pinned: &[u8], body: &[u8], available: bool, group: bool,
    ) -> Result<Option<Accepted>, String> {
        let Some(&kind) = body.first() else { return Ok(None) };
        if protocol::fingerprint(pinned) != source { return Ok(None); }
        let mut state = self.state.lock().map_err(|_| "中继状态不可用")?;
        state.pending.retain(|_, (at, _, _)| at.elapsed() < Duration::from_secs(10));
        let base=self.base(group);
        let open=if self.audio{mesh_crypto::OPEN_AUDIO}else if group{mesh_crypto::OPEN_GROUP}else{mesh_crypto::OPEN};
        let ready=if self.audio{mesh_crypto::READY_AUDIO}else if group{mesh_crypto::READY_GROUP}else{mesh_crypto::READY_DESKTOP};
        let max=if group {64} else {MAX_PEERS};
        match kind.checked_sub(base).unwrap_or(0) {
            HELLO if available && !state.active.contains_key(source) && !state.pending.contains_key(source) && state.pending.len() < max => {
                let hello = handshake(body)?;
                let signer = state.signer.as_ref().ok_or("中继身份未加载")?;
                let (answer, channel) = mesh_crypto::accept(local, pinned, &hello, |bytes| {
                    let signature: Signature = signer.sign(bytes);
                    Ok(signature.to_der().as_bytes().to_vec())
                })?;
                let reply = [( &[ANSWER + base] ).as_slice(), answer.key.as_bytes(), b"\n", answer.signature.as_bytes()].concat();
                relay.originate(local, source, &reply)?;
                state.pending.insert(source.into(), (Instant::now(), channel,false));
            }
            ANSWER if group => {
                let Some((at,dial))=state.dials.remove(source) else{return Ok(None)};
                if at.elapsed()>=Duration::from_secs(8){return Ok(None)}
                let mut channel=dial.finish(pinned,&handshake(body)?)?;
                let encrypted=channel.seal_control(open)?;
                let packet=[&[base+3][..],channel.session_id().as_bytes(),&encrypted].concat();
                relay.originate(local,source,&packet)?;
                state.pending.insert(source.into(),(Instant::now(),channel,true));
            }
            DATA | 4 if body.len() >= 70 && (kind==DATA+base || group) => {
                let id = std::str::from_utf8(&body[1..45]).map_err(|_| "中继会话标识无效")?;
                let record = &body[45..];
                if let Some(active) = state.active.get_mut(source).filter(|p| p.id == id) {
                    if kind==base+4 {
                        let plain=active.channel.open_bounded(record,32778)?;
                        if let Some(frame)=fragment(&mut active.fragment,&plain)? {
                            active.input.try_send(Message::Binary(frame.into())).map_err(|_|"组文件通道繁忙")?;
                        }
                        active.last_seen=Instant::now();
                        return Ok(None)
                    }
                    let text=if group {
                        String::from_utf8(active.channel.open(record)?).map_err(|_|"组会话文本无效")?
                    }else{active.channel.open_control(record)?};
                    active.last_seen = Instant::now();
                    match text.as_str() {
                        mesh_crypto::HEARTBEAT | mesh_crypto::OPEN | mesh_crypto::READY_ANDROID | mesh_crypto::READY_DESKTOP | mesh_crypto::OPEN_GROUP | mesh_crypto::READY_GROUP | mesh_crypto::OPEN_AUDIO | mesh_crypto::READY_AUDIO => {}
                        mesh_crypto::CLOSE => { state.active.remove(source); }
                        _ => if active.input.try_send(Message::Text(text.into())).is_err() { state.active.remove(source); },
                    }
                } else if available && kind==DATA+base && state.active.len() < max {
                    let Some((_, channel,initiated)) = state.pending.get_mut(source).filter(|(_, c,_)| c.session_id() == id) else {
                        return Ok(None);
                    };
                    let expected = if *initiated {ready}else{open};
                    if channel.open_control(record)? != expected { return Ok(None); }
                    let (_, channel,initiated) = state.pending.remove(source).ok_or("中继会话已结束")?;
                    let (input, receiver) = mpsc::channel(32);
                    let mut peer = Peer { channel, id: id.into(), last_seen: Instant::now(), input, fragment:None };
                    if !initiated {relay.originate(local, source, &seal(&mut peer, ready, base)?)?;}
                    state.active.insert(source.to_owned(), peer);
                    return Ok(Some(Accepted {
                        owner: relay.clone(), local: local.into(), base, peer: source.into(), id: id.into(), input: receiver,
                    }));
                }
            }
            _ => {}
        }
        Ok(None)
    }
}

fn handshake(body: &[u8]) -> Result<mesh_crypto::Handshake, String> {
    if !(102..=186).contains(&body.len()) || body[89] != b'\n' { return Err("中继握手格式错误".into()); }
    let text = |bytes: &[u8]| String::from_utf8(bytes.to_vec()).map_err(|_| "中继握手格式错误");
    Ok(mesh_crypto::Handshake { key: text(&body[1..89])?, signature: text(&body[90..])? })
}

fn seal(peer: &mut Peer, text: &str, base:u8) -> Result<Vec<u8>, String> {
    let kind = DATA+base;
    let encrypted = if base!=0 {peer.channel.seal(text.as_bytes())?} else {peer.channel.seal_control(text)?};
    Ok([[kind].as_slice(), peer.id.as_bytes(), encrypted.as_slice()].concat())
}

fn fragment(current:&mut Option<(usize,Vec<u8>)>,bytes:&[u8])->Result<Option<Vec<u8>>,String>{
    if !(10..=32777).contains(&bytes.len()) || bytes[0]!=0{return Err("组文件分片无效".into())}
    let total=u32::from_be_bytes(bytes[1..5].try_into().unwrap()) as usize;
    let offset=u32::from_be_bytes(bytes[5..9].try_into().unwrap()) as usize;
    if !(1..=crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER).contains(&total){return Err("组文件帧过大".into())}
    if offset==0{*current=Some((total,Vec::with_capacity(total)))}
    let (expected,buffer)=current.as_mut().ok_or("缺少组文件帧头")?;
    if *expected!=total || offset!=buffer.len() || offset+bytes.len()-9>total{return Err("组文件分片顺序错误".into())}
    buffer.extend_from_slice(&bytes[9..]);
    if buffer.len()==total{Ok(current.take().map(|(_,bytes)|bytes))}else{Ok(None)}
}

#[cfg(test)]
mod group_tests {
    use super::*;
    use crate::mesh_relay::Relay;

    // Two desktop endpoints share only their respective authenticated links to a router.
    #[test]
    fn routed_desktops_exchange_complete_transfer_frames(){routed(false)}
    #[test]
    fn routed_audio_has_independent_handshake_and_pcm_across_an_intermediate(){routed(true)}
    fn routed(audio:bool) {
        let nodes:Vec<_>=(1u8..=3).map(|value|{
            let signer=Arc::new(SigningKey::from_slice(&[value;32]).unwrap());
            let relay=Arc::new(Relay::default());
            relay.group_endpoints.set_signer(signer.clone()).unwrap();
            relay.audio_endpoints.set_signer(signer).unwrap();
            let key=relay.group_endpoints.public_key().unwrap();
            (relay,protocol::fingerprint(&key),key)
        }).collect();
        let mut edges=Vec::new();
        let mut guards=Vec::new();
        for (from,to) in [(0,1),(1,0),(1,2),(2,1)] {
            let (guard,rx)=nodes[from].0.attach(nodes[to].1.clone(),"link".into(),"Wi-Fi").unwrap();
            guards.push(guard);edges.push((from,to,rx));
        }
        let mut sessions:BTreeMap<usize,Accepted>=BTreeMap::new();
        let mut drain=|sessions:&mut BTreeMap<usize,Accepted>|{
            for _ in 0..64 {
                let mut found=false;
                for (from,to,rx) in &mut edges {
                    while let Ok(Message::Binary(packet))=rx.try_recv(){
                        found=true;
                        let (relay,local,_)=&nodes[*to];
                        if let Some((origin,body))=relay.receive(local,&nodes[*from].1,"link",&packet).unwrap(){
                            let key=relay.group_key(&origin).unwrap();
                            let accepted=if audio{
                                let inner=crate::mesh_relay::audio_payload(&body).expect("audio must traverse legacy group envelope");
                                assert!(relay.group_endpoints.receive(relay,local,&origin,&key,&body,true,true).unwrap().is_none());
                                relay.audio_endpoints.receive(relay,local,&origin,&key,inner,true,true)
                            }else{relay.group_endpoints.receive(relay,local,&origin,&key,&body,true,true)}.unwrap();
                            if let Some(connection)=accepted{sessions.insert(*to,connection);}
                        }
                    }
                }
                if !found{return}
            }
            panic!("group route did not settle");
        };
        for _ in 0..2 {
            for (from,to) in [(0,1),(1,0),(1,2),(2,1)]{
                let (relay,id,key)=&nodes[from];
                let body=[&[20,if from==1{0}else{2},key.len() as u8][..],key,b"node"].concat();
                relay.originate(id,&nodes[to].1,&body).unwrap();
            }
            drain(&mut sessions);
        }
        let (left,right)=if nodes[0].1<nodes[2].1{(0,2)}else{(2,0)};
        let endpoint=if audio{&nodes[left].0.audio_endpoints}else{&nodes[left].0.group_endpoints};
        endpoint.dial(&nodes[left].0,&nodes[left].1,&nodes[right].1).unwrap();
        drain(&mut sessions);
        assert_eq!(sessions.len(),2);
        let mut bytes=if audio{crate::audio_share::packet(&"0".repeat(32),0,&vec![42;7680]).unwrap()}
            else{(0..crate::transfer_protocol::CHUNK+crate::transfer_protocol::HEADER).map(|i|i as u8).collect()};
        for (from,to) in [(left,right),(right,left)] {
            if !audio{bytes.reverse();}
            sessions[&from].send_binary(&bytes).unwrap();
            drain(&mut sessions);
            let message=sessions.get_mut(&to).unwrap().input.try_recv().unwrap();
            assert_eq!(message.into_data().as_ref(),bytes.as_slice());
        }
    }
}
