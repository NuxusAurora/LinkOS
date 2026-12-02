use crate::{mesh_crypto, mesh_relay::Relay, session_protocol as protocol};
use p256::ecdsa::{Signature, SigningKey, signature::Signer};
use std::{
    collections::BTreeMap,
    sync::{Arc, Mutex},
    time::{Duration, Instant},
};
use tokio::sync::mpsc;

const HELLO: u8 = 1;
const ANSWER: u8 = 2;
const DATA: u8 = 3;
const MAX_PEERS: usize = 8;

#[derive(Default)]
pub(crate) struct Endpoints {
    state: Mutex<State>,
}

#[derive(Default)]
struct State {
    signer: Option<Arc<SigningKey>>,
    pending: BTreeMap<String, (Instant, mesh_crypto::Channel)>,
    active: BTreeMap<String, Peer>,
}

struct Peer {
    channel: mesh_crypto::Channel,
    id: String,
    last_seen: Instant,
    input: mpsc::Sender<String>,
}

pub(crate) struct Accepted {
    owner: Arc<Relay>,
    local: String,
    group: bool,
    pub peer: String,
    pub id: String,
    pub input: mpsc::Receiver<String>,
}

impl Accepted {
    fn endpoint(&self) -> &Endpoints {
        if self.group { &self.owner.group_endpoints } else { &self.owner.endpoints }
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
            seal(peer, text, self.group)?
        };
        self.owner.originate(&self.local, &self.peer, &packet)
    }

    pub(crate) fn alive(&self) -> bool {
        self.endpoint().state.lock().is_ok_and(|state| {
            state.active.get(&self.peer).is_some_and(|p| p.id == self.id && p.last_seen.elapsed() < Duration::from_secs(40))
        })
    }
}

impl Endpoints {
    pub(crate) fn set_signer(&self, key: Arc<SigningKey>) -> Result<(), String> {
        self.state.lock().map_err(|_| "中继状态不可用")?.signer = Some(key);
        Ok(())
    }

    pub(crate) fn revoke(&self, device: &str) {
        if let Ok(mut state) = self.state.lock() {
            state.pending.remove(device);
            state.active.remove(device);
        }
    }

    pub(crate) fn receive(
        &self, relay: &Arc<Relay>, local: &str, source: &str, pinned: &[u8], body: &[u8], available: bool, group: bool,
    ) -> Result<Option<Accepted>, String> {
        let Some(&kind) = body.first() else { return Ok(None) };
        if protocol::fingerprint(pinned) != source { return Ok(None); }
        let mut state = self.state.lock().map_err(|_| "中继状态不可用")?;
        state.pending.retain(|_, (at, _)| at.elapsed() < Duration::from_secs(10));
        let base = if group { 10 } else { 0 };
        match kind.checked_sub(base).unwrap_or(0) {
            HELLO if available && !state.active.contains_key(source) && !state.pending.contains_key(source) && state.pending.len() < MAX_PEERS => {
                let hello = handshake(body)?;
                let signer = state.signer.as_ref().ok_or("中继身份未加载")?;
                let (answer, channel) = mesh_crypto::accept(local, pinned, &hello, |bytes| {
                    let signature: Signature = signer.sign(bytes);
                    Ok(signature.to_der().as_bytes().to_vec())
                })?;
                let reply = [( &[ANSWER + base] ).as_slice(), answer.key.as_bytes(), b"\n", answer.signature.as_bytes()].concat();
                relay.originate(local, source, &reply)?;
                state.pending.insert(source.into(), (Instant::now(), channel));
            }
            DATA if body.len() >= 70 => {
                let id = std::str::from_utf8(&body[1..45]).map_err(|_| "中继会话标识无效")?;
                let record = &body[45..];
                if let Some(active) = state.active.get_mut(source).filter(|p| p.id == id) {
                    let text = active.channel.open_control(record)?;
                    active.last_seen = Instant::now();
                    match text.as_str() {
                        mesh_crypto::HEARTBEAT | mesh_crypto::OPEN | mesh_crypto::READY_ANDROID | mesh_crypto::READY_DESKTOP | mesh_crypto::OPEN_GROUP | mesh_crypto::READY_GROUP => {}
                        mesh_crypto::CLOSE => { state.active.remove(source); }
                        _ if group && !crate::chat::handles(&text) => {},
                        _ => if active.input.try_send(text).is_err() { state.active.remove(source); },
                    }
                } else if available && state.active.len() < MAX_PEERS {
                    let Some((_, channel)) = state.pending.get_mut(source).filter(|(_, c)| c.session_id() == id) else {
                        return Ok(None);
                    };
                    let expected = if group { mesh_crypto::OPEN_GROUP } else { mesh_crypto::OPEN };
                    if channel.open_control(record)? != expected { return Ok(None); }
                    let (_, channel) = state.pending.remove(source).ok_or("中继会话已结束")?;
                    let (input, receiver) = mpsc::channel(32);
                    let mut peer = Peer { channel, id: id.into(), last_seen: Instant::now(), input };
                    let ready = if group { mesh_crypto::READY_GROUP } else { mesh_crypto::READY_DESKTOP };
                    relay.originate(local, source, &seal(&mut peer, ready, group)?)?;
                    state.active.insert(source.to_owned(), peer);
                    return Ok(Some(Accepted {
                        owner: relay.clone(), local: local.into(), group, peer: source.into(), id: id.into(), input: receiver,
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

fn seal(peer: &mut Peer, text: &str, group: bool) -> Result<Vec<u8>, String> {
    let kind = if group { DATA + 10 } else { DATA };
    let encrypted = peer.channel.seal_control(text)?;
    Ok([[kind].as_slice(), peer.id.as_bytes(), encrypted.as_slice()].concat())
}
