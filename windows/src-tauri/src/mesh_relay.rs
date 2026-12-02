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

#[derive(Default)]
pub(crate) struct Relay {
    state: Mutex<State>,
}

#[derive(Default)]
struct State {
    neighbours: BTreeMap<String, Neighbour>,
    seen: BTreeMap<Vec<u8>, Instant>,
}

struct Neighbour {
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
            }
        }
    }
}

impl Relay {
    pub(crate) fn attach(
        self: &Arc<Self>, peer: String, session: String,
    ) -> Result<(LinkGuard, mpsc::Receiver<Message>), String> {
        let (output, receiver) = mpsc::channel(16);
        let mut state = self.state.lock().map_err(|_| "中继状态不可用")?;
        if !state.neighbours.contains_key(&peer) && state.neighbours.len() >= MAX_LINKS {
            return Err("中继连接已达上限".into());
        }
        state.neighbours.insert(peer.clone(), Neighbour {
            session: session.clone(), output, rate_at: Instant::now(), rate: 0,
        });
        Ok((LinkGuard { hub: self.clone(), peer, session }, receiver))
    }

    pub(crate) fn active(&self, peer: &str, session: &str) -> bool {
        self.state.lock().is_ok_and(|state| {
            state.neighbours.get(peer).is_some_and(|link| link.session == session)
        })
    }

    pub(crate) fn revoke(&self, peer: &str) {
        if let Ok(mut state) = self.state.lock() {
            state.neighbours.remove(peer);
        }
    }

    pub(crate) fn receive(
        &self, local: &str, peer: &str, session: &str, bytes: &[u8],
    ) -> Result<(), String> {
        if !(HEADER + 1..=HEADER + MAX_PAYLOAD).contains(&bytes.len()) ||
            &bytes[..4] != b"LMR1" || !(1..=8).contains(&bytes[4]) ||
            !is_hex(&bytes[5..HEADER]) || bytes[5..69] == bytes[69..133] {
            return Err("中继帧无效".into());
        }
        let mut state = self.state.lock().map_err(|_| "中继状态不可用")?;
        let link = state.neighbours.get_mut(peer).filter(|link| link.session == session)
            .ok_or("中继连接已关闭")?;
        let now = Instant::now();
        if now.duration_since(link.rate_at) >= Duration::from_secs(1) {
            link.rate_at = now;
            link.rate = 0;
        }
        link.rate += 1;
        if link.rate > 40 { return Err("中继消息过于频繁".into()); }
        if bytes[4] == 1 || &bytes[5..69] == local.as_bytes() || &bytes[69..133] == local.as_bytes() {
            return Ok(());
        }
        let key = [&bytes[5..69], &bytes[133..165]].concat();
        state.seen.retain(|_, at| now.duration_since(*at) < Duration::from_secs(120));
        if state.seen.contains_key(&key) || state.seen.len() >= 4096 { return Ok(()); }
        state.seen.insert(key, now);

        let destination = std::str::from_utf8(&bytes[69..133]).map_err(|_| "中继目标无效")?;
        let mut encoded = bytes.to_vec();
        encoded[4] -= 1;
        let message = Message::Binary(encoded.into());
        if let Some(link) = state.neighbours.get(destination).filter(|_| destination != peer) {
            let _ = link.output.try_send(message);
        } else {
            for (id, next) in &state.neighbours {
                if id != peer { let _ = next.output.try_send(message.clone()); }
            }
        }
        Ok(())
    }
}
