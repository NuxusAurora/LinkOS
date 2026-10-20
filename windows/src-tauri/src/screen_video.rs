//! Authenticated video control and bounded receiver. Platform/IPC resources live in adapters.
use crate::screen_media::{self as media, Assembler, Control};
use serde::Serialize;
use std::{
    collections::{BTreeMap, BTreeSet, VecDeque},
    sync::{Arc, Mutex},
    time::{Duration, Instant},
};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

pub fn handles(text: &str) -> bool {
    serde_json::from_str::<serde_json::Value>(text)
        .ok()
        .and_then(|v| v.get("type")?.as_str().map(|s| s.starts_with("video_")))
        .unwrap_or(false)
}
pub fn encode(c: &Control) -> String {
    let mut v = serde_json::json!({"v":1,"type":c.kind,"id":c.id,"binding":c.binding});
    let fields = match c.kind.as_str() {
        "video_offer" | "video_accept" => {
            serde_json::json!({"codec":c.codec,"max_au":c.max_au,"max_chunk":c.max_chunk,"long_edge":c.long_edge,"short_edge":c.short_edge,"max_fps":c.max_fps})
        }
        "video_config" => {
            serde_json::json!({"codec":c.codec,"generation":c.generation,"width":c.width,"height":c.height,"rotation":c.rotation,"sps":c.sps,"pps":c.pps,"max_b_frames":0})
        }
        "video_feedback" => serde_json::json!({"generation":c.generation,"queue_ms":c.queue_ms}),
        _ => serde_json::json!({"generation":c.generation}),
    };
    v.as_object_mut()
        .unwrap()
        .extend(fields.as_object().unwrap().clone());
    v.to_string()
}
#[derive(Clone, Default, Serialize)]
pub struct Snapshot {
    pub id: String,
    pub name: String,
    pub phase: String,
    pub detail: String,
    pub received: u64,
    pub width: u32,
    pub height: u32,
    pub buffered: usize,
    pub inflight: usize,
    pub generation: u32,
    pub recoveries: u64,
    pub queue_ms: u32,
    pub recovering: bool,
}
impl Snapshot {
    pub fn active(&self) -> bool {
        self.phase == "starting" || self.phase == "streaming"
    }
}
pub enum Event {
    Config(String),
    Unit(Vec<u8>),
    Reset(u32),
}
struct Peer {
    device: String,
    name: String,
    wifi: bool,
    output: mpsc::Sender<Message>,
    seen: BTreeSet<String>,
}
struct Stream {
    row: Snapshot,
    session: String,
    offer: Control,
    selected: Option<Control>,
    transport: Option<String>,
    assembler: Option<Assembler>,
    subscriber: Option<mpsc::Sender<Event>>,
    inflight: BTreeMap<(u32, u32), (usize, Instant)>,
    alive: Instant,
    config: Option<Control>,
    budget_at: Instant,
    budget: u32,
    recovery_times: VecDeque<Instant>,
    recovery_at: Option<Instant>,
    feedback_at: Instant,
    consumed_at: Instant,
    key_at: Option<Instant>,
    pressure_since: Option<Instant>,
}
#[derive(Default)]
struct State {
    peers: BTreeMap<String, Peer>,
    stream: Option<Stream>,
}
#[derive(Default)]
pub struct Hub {
    state: Mutex<State>,
    clock: Mutex<Option<Instant>>,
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
pub struct MediaGuard {
    hub: Arc<Hub>,
    transport: String,
}
impl Drop for MediaGuard {
    fn drop(&mut self) {
        self.hub.media_closed(&self.transport)
    }
}
impl Hub {
    /// Read-only cross-feature binding; callers never receive mutable stream state.
    pub fn mirror_binding(&self,session:&str,id:&str,binding:&str)->bool {
        self.state.lock().unwrap().stream.as_ref().is_some_and(|t|t.row.active()&&t.session==session&&t.row.id==id&&t.offer.binding==binding)
    }
    pub fn attach(
        self: &Arc<Self>,
        session: String,
        device: String,
        name: String,
        wifi: bool,
    ) -> (Guard, mpsc::Receiver<Message>) {
        let (tx, rx) = mpsc::channel(8);
        self.state.lock().unwrap().peers.insert(
            session.clone(),
            Peer {
                device,
                name,
                wifi,
                output: tx,
                seen: BTreeSet::new(),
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
    fn end(s: &mut State, detail: &str) {
        if let Some(t) = s.stream.as_mut().filter(|t| t.row.active()) {
            t.row.phase = "stopped".into();
            t.row.detail = detail.into();
            t.transport = None;
            t.assembler = None;
            t.subscriber = None;
            t.inflight.clear();
            if let Some(peer) = s.peers.get(&t.session) {
                let mut c = t.offer.clone();
                c.kind = "video_stop".into();
                c.generation = t.config.as_ref().map_or(1, |c| c.generation);
                let _ = peer.output.try_send(Message::Text(encode(&c).into()));
            }
        }
    }
    fn detach(&self, session: &str) {
        let mut s = self.state.lock().unwrap();
        if s.stream.as_ref().is_some_and(|t| t.session == session) {
            Self::end(&mut s, "电脑连接已断开，投屏已停止")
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
        s.stream
            .as_ref()
            .map(|t| {
                let mut r = t.row.clone();
                r.buffered = t.assembler.as_ref().map_or(0, Assembler::buffered_bytes);
                r.inflight = t.inflight.len();
                r
            })
            .unwrap_or_default()
    }
    pub fn route(&self, session: &str, text: &str) -> Result<(), String> {
        let c = media::parse(text).map_err(str::to_owned)?;
        let mut s = self.state.lock().unwrap();
        let peer = s.peers.get_mut(session).ok_or("视频控制会话不存在")?;
        match c.kind.as_str() {
            "video_offer" => {
                if !peer.wifi {
                    return Err("实时投屏需要Wi-Fi".into());
                }
                if peer.seen.len() >= 512 || !peer.seen.insert(c.id.clone()) {
                    return Err("视频请求重复或过多".into());
                }
                if s.stream.as_ref().is_some_and(|t| t.row.active()) {
                    return Err("电脑已有投屏".into());
                }
                let peer = s.peers.get(session).unwrap();
                let row = Snapshot {
                    id: c.id.clone(),
                    name: peer.name.clone(),
                    phase: "starting".into(),
                    detail: "等待手机视频画面".into(),
                    ..Default::default()
                };
                s.stream = Some(Stream {
                    row,
                    session: session.into(),
                    offer: c,
                    selected: None,
                    transport: None,
                    assembler: None,
                    subscriber: None,
                    inflight: BTreeMap::new(),
                    alive: Instant::now(),
                    config: None,
                    budget_at: Instant::now(),
                    budget: 0,
                    recovery_times: VecDeque::new(),
                    recovery_at: None,
                    feedback_at: Instant::now(),
                    consumed_at: Instant::now(),
                    key_at: None,
                    pressure_since: None,
                });
                Ok(())
            }
            "video_stop" => {
                if let Some(t) = &s.stream {
                    if t.row.id == c.id {
                        if t.session != session || t.offer.binding != c.binding {
                            return Err("视频停止绑定不匹配".into());
                        }
                        Self::end(&mut s, "手机已停止投屏");
                    }
                }
                Ok(())
            }
            _ => Err("视频控制方向无效".into()),
        }
    }
    pub fn subscribe(&self, id: &str) -> Result<mpsc::Receiver<Event>, String> {
        let mut s = self.state.lock().unwrap();
        let t = s
            .stream
            .as_mut()
            .filter(|t| t.row.id == id && t.row.active())
            .ok_or("本次视频投屏已结束")?;
        if t.subscriber.is_some() {
            return Err("视频窗口已经订阅".into());
        }
        let selected = Control {
            kind: "video_accept".into(),
            ..t.offer.clone()
        };
        media::negotiate(&t.offer, &selected).map_err(str::to_owned)?;
        let (tx, rx) = mpsc::channel(4);
        t.subscriber = Some(tx);
        t.selected = Some(selected.clone());
        let session = t.session.clone();
        s.peers
            .get(&session)
            .ok_or("视频控制会话已关闭")?
            .output
            .try_send(Message::Text(encode(&selected).into()))
            .map_err(|_| "视频协商发送失败")?;
        Ok(rx)
    }
    // A signed, trusted Wi-Fi identity must also match the live original control session and selection.
    pub fn join(
        self: &Arc<Self>,
        device: &str,
        selected: &Control,
        transport: String,
    ) -> Result<(MediaGuard, String), String> {
        let mut s = self.state.lock().unwrap();
        let t = s
            .stream
            .as_ref()
            .filter(|t| {
                t.row.active() && t.row.id == selected.id && t.offer.binding == selected.binding
            })
            .ok_or("视频请求已失效")?;
        let peer = s.peers.get(&t.session).ok_or("视频控制已关闭")?;
        if peer.device != device
            || !peer.wifi
            || t.transport.is_some()
            || t.selected.as_ref() != Some(selected)
        {
            return Err("视频连接绑定不匹配或已占用".into());
        }
        let session = t.session.clone();
        let t = s.stream.as_mut().unwrap();
        t.assembler =
            Some(Assembler::new(transport.clone(), selected.clone()).map_err(str::to_owned)?);
        t.transport = Some(transport.clone());
        t.alive = Instant::now();
        Ok((
            MediaGuard {
                hub: self.clone(),
                transport,
            },
            session,
        ))
    }
    pub fn allowed(&self, transport: &str) -> bool {
        self.state
            .lock()
            .unwrap()
            .stream
            .as_ref()
            .is_some_and(|t| t.row.active() && t.transport.as_deref() == Some(transport))
    }
    pub fn heartbeat(&self, transport: &str) {
        if let Some(t) = self
            .state
            .lock()
            .unwrap()
            .stream
            .as_mut()
            .filter(|t| t.transport.as_deref() == Some(transport))
        {
            t.alive = Instant::now();
        }
    }
    /// Reserve the worst-case next AU before reading it; TCP backpressure bounds the sender too.
    pub fn capacity(&self, transport: &str) -> bool {
        self.state.lock().unwrap().stream.as_ref().is_some_and(|t| {
            t.row.active()
                && t.transport.as_deref() == Some(transport)
                && (t.row.recovering || (t.subscriber.as_ref().is_some_and(|tx|tx.capacity()>0) && t.inflight.len() < 4
                && t.inflight.values().map(|v| v.0).sum::<usize>() + media::MAX_AU + 24 <= 4_194_304))
        })
    }
    pub fn failed(&self, transport: &str, detail: &str) {
        let mut s = self.state.lock().unwrap();
        if s.stream
            .as_ref()
            .is_some_and(|t| t.transport.as_deref() == Some(transport))
        {
            Self::end(&mut s, detail);
        }
    }
    fn media_closed(&self, transport: &str) {
        let mut s = self.state.lock().unwrap();
        if s.stream
            .as_ref()
            .is_some_and(|t| t.transport.as_deref() == Some(transport))
        {
            Self::end(&mut s, "视频连接已结束，请重新开始")
        }
    }
    pub fn config(&self, transport: &str, text: &str) -> Result<(), String> {
        let c = media::parse(text).map_err(str::to_owned)?;
        let mut s = self.state.lock().unwrap();
        let t = s
            .stream
            .as_mut()
            .filter(|t| t.row.active() && t.transport.as_deref() == Some(transport))
            .ok_or("视频连接已失效")?;
        t.assembler
            .as_mut()
            .ok_or("视频未连接")?
            .configure(transport, &c)
            .map_err(str::to_owned)?;
        // Config is ordered after old network packets. Retire old IPC consumers/decoder dependencies.
        t.inflight.clear();
        t.subscriber
            .as_ref()
            .ok_or("视频窗口已关闭")?
            .try_send(Event::Config(encode(&c)))
            .map_err(|_| "视频配置队列已满")?;
        t.row.width = c.width;
        t.row.height = c.height;
        t.row.generation = c.generation;
        t.budget = 0;
        t.budget_at = Instant::now();
        t.row.recovering = false;
        t.recovery_at = None;
        t.pressure_since = None;
        t.row.queue_ms = 0;
        t.config = Some(c);
        t.key_at = Some(Instant::now());
        t.alive = Instant::now();
        Ok(())
    }
    pub fn receive(&self, transport: &str, bytes: &[u8]) -> Result<(), String> {
        let now = {
            let mut c = self.clock.lock().unwrap();
            c.get_or_insert_with(Instant::now).elapsed().as_millis() as u64
        };
        let mut s = self.state.lock().unwrap();
        let t = s
            .stream
            .as_mut()
            .filter(|t| t.row.active() && t.transport.as_deref() == Some(transport))
            .ok_or("视频连接已失效")?;
        if t.row.recovering {
            let p = media::packet(bytes,t.selected.as_ref().ok_or("视频未协商")?).map_err(str::to_owned)?;
            if p.generation != t.row.generation {return Err("恢复中的视频代际无效".into())}
            t.alive=Instant::now();return Ok(());
        }
        let Some(u) = t
            .assembler
            .as_mut()
            .ok_or("视频未连接")?
            .accept(transport, bytes, now)
            .map_err(str::to_owned)?
        else {
            return Ok(());
        };
        if t.budget_at.elapsed() >= Duration::from_secs(1) {
            t.budget_at = Instant::now();
            t.budget = 0;
        }
        if t.budget >= t.selected.as_ref().unwrap().max_fps * 2 {
            // A bounded writer may release a legitimate burst after TCP/IPC congestion clears.
            // Retire its dependencies instead of treating arrival timing as capture frame rate.
            Self::request_recovery(&mut s, "正在恢复手机画面")?;
            return Ok(());
        }
        t.budget += 1;
        t.key_at = None; // Assembler requires an IDR for the first completed AU in every generation.
        if t.inflight.len() >= 4
            || t.inflight.values().map(|v| v.0).sum::<usize>() + u.data.len() + 24 > 4_194_304
        {
            return Err("视频显示队列已满，请重新开始".into());
        }
        let mut data = Vec::with_capacity(24 + u.data.len());
        data.extend_from_slice(&u.generation.to_be_bytes());
        data.extend_from_slice(&u.sequence.to_be_bytes());
        data.extend_from_slice(&u.time_us.to_be_bytes());
        data.push(u.key as u8);
        data.extend_from_slice(&[0; 7]);
        data.extend_from_slice(&u.data);
        let size = data.len();
        t.subscriber
            .as_ref()
            .ok_or("视频窗口已关闭")?
            .try_send(Event::Unit(data))
            .map_err(|_| "视频显示队列已满")?;
        t.inflight
            .insert((u.generation, u.sequence), (size, Instant::now()));
        t.row.received += 1;
        t.row.phase = "streaming".into();
        t.row.detail = "正在显示手机屏幕".into();
        t.alive = Instant::now();
        Ok(())
    }
    pub fn consumed(&self, id: &str, generation: u32, sequence: u32) -> Result<(), String> {
        let mut s = self.state.lock().unwrap();
        let t = s
            .stream
            .as_mut()
            .filter(|t| t.row.id == id && t.row.active())
            .ok_or("视频已停止")?;
        // A callback already in flight when the generation was retired must not end the new stream.
        if generation<t.row.generation || (t.row.recovering && generation==t.row.generation){return Ok(())}
        let (_,received)=t.inflight
            .remove(&(generation, sequence))
            .ok_or("视频消费序号无效")?;
        t.row.queue_ms=received.elapsed().as_millis().min(15000) as u32;
        t.consumed_at=Instant::now();
        Ok(())
    }
    fn request_recovery(s:&mut State, detail:&str)->Result<(),String> {
        let t=s.stream.as_mut().filter(|t|t.row.active()).ok_or("视频已停止")?;
        if t.row.recovering{return Ok(())}
        let generation=t.row.generation;if generation==0{return Err("视频尚未配置".into())}
        while t.recovery_times.front().is_some_and(|at|at.elapsed()>=Duration::from_secs(10)){t.recovery_times.pop_front();}
        if t.recovery_times.len()>=3{return Err("视频恢复次数过多，请检查网络后重新开始".into())}
        t.recovery_times.push_back(Instant::now());t.recovery_at=Some(Instant::now());
        t.row.recovering=true;t.row.recoveries+=1;t.row.detail=detail.into();t.inflight.clear();
        if let Some(a)=t.assembler.as_mut(){a.close()}
        t.subscriber.as_ref().ok_or("视频窗口已关闭")?.try_send(Event::Reset(generation)).map_err(|_|"视频恢复队列已满")?;
        let mut c=t.offer.clone();c.kind="video_keyframe".into();c.generation=generation;
        s.peers.get(&t.session).ok_or("视频控制已关闭")?.output.try_send(Message::Text(encode(&c).into())).map_err(|_|"视频恢复请求失败".to_owned())
    }
    pub fn recover(&self,id:&str,generation:u32)->Result<(),String> {
        let mut s=self.state.lock().unwrap();let t=s.stream.as_ref().filter(|t|t.row.id==id&&t.row.active()).ok_or("视频已停止")?;
        if generation<t.row.generation{return Ok(())}
        if generation!=t.row.generation{return Err("视频恢复代际无效".into())}
        let result=Self::request_recovery(&mut s,"正在恢复手机画面");
        if let Err(detail)=&result{Self::end(&mut s,detail)}result
    }
    pub fn stop(&self, id: &str, detail: &str) {
        let mut s = self.state.lock().unwrap();
        if s.stream.as_ref().is_some_and(|t| t.row.id == id) {
            Self::end(&mut s, detail)
        }
    }
    pub fn tick(&self) {
        let now = {
            let mut c = self.clock.lock().unwrap();
            c.get_or_insert_with(Instant::now).elapsed().as_millis() as u64
        };
        let mut s = self.state.lock().unwrap();
        let Some(t)=s.stream.as_mut().filter(|t|t.row.active()) else{return};
        if t.alive.elapsed()>Duration::from_secs(15) || t.recovery_at.is_some_and(|at|at.elapsed()>Duration::from_secs(5)) || t.key_at.is_some_and(|at|at.elapsed()>=Duration::from_secs(5)) {
            Self::end(&mut s, "视频连接或显示超时，请重新开始")
            ;return;
        }
        let queue_ms=t.inflight.values().map(|v|v.1.elapsed().as_millis().min(15000) as u32).max().unwrap_or(0)
            .max(if t.consumed_at.elapsed()<Duration::from_secs(1){t.row.queue_ms}else{0});
        // A responding but persistently slow consumer also builds TCP backlog. Retire
        // dependent frames early enough to read real Ping/Pong, without adding a reader
        // queue or extending liveness deadlines. The existing recovery budget still applies.
        if !t.row.recovering && t.key_at.is_none() && queue_ms>=180 {
            t.pressure_since.get_or_insert_with(Instant::now);
        }else{t.pressure_since=None;}
        let pressure=t.pressure_since.is_some_and(|at|at.elapsed()>=Duration::from_secs(2))
            && t.recovery_times.back().is_none_or(|at|at.elapsed()>=Duration::from_secs(5));
        let recovery=!t.row.recovering && (pressure || t.inflight.values().any(|v|v.1.elapsed()>Duration::from_secs(2)) || t.assembler.as_mut().is_some_and(|a|a.expire(now)));
        if recovery {if let Err(detail)=Self::request_recovery(&mut s,"正在恢复手机画面"){Self::end(&mut s,&detail)}return}
        if t.row.generation>0 && !t.row.recovering && t.feedback_at.elapsed()>=Duration::from_secs(1) {
            t.feedback_at=Instant::now();let mut c=t.offer.clone();c.kind="video_feedback".into();c.generation=t.row.generation;
            c.queue_ms=queue_ms;
            let session=t.session.clone();
            if let Some(peer)=s.peers.get(&session){let _=peer.output.try_send(Message::Text(encode(&c).into()));}
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    fn offer(id: &str, binding: &str) -> Control {
        Control {
            kind: "video_offer".into(),
            id: id.into(),
            binding: binding.into(),
            codec: "avc-annexb".into(),
            max_au: media::MAX_AU,
            max_chunk: media::MAX_CHUNK,
            long_edge: 1280,
            short_edge: 720,
            max_fps: 30,
            ..Default::default()
        }
    }
    #[test]
    fn media_identity_and_lifetime_are_bound_to_control() {
        let h = Arc::new(Hub::default());
        let (_g, mut rx) = h.attach("control".into(), "phone".into(), "手机".into(), true);
        let o = offer(&"a".repeat(32), &"b".repeat(32));
        h.route("control", &encode(&o)).unwrap();
        let _frames = h.subscribe(&o.id).unwrap();
        let selected = media::parse(rx.try_recv().unwrap().to_text().unwrap()).unwrap();
        assert!(h.join("stranger", &selected, "wrong".into()).is_err());
        let (_m, _) = h.join("phone", &selected, "media".into()).unwrap();
        assert!(h.join("phone", &selected, "duplicate".into()).is_err());
        h.stop(&"c".repeat(32), "old close");
        assert!(h.allowed("media"));
        h.detach("control");
        assert!(!h.allowed("media"));
        assert_eq!(h.snapshot().inflight, 0);
        assert!(h.join("phone", &selected, "replay".into()).is_err());
    }
    #[test]
    fn ipc_window_is_bounded_and_consumption_is_exact() {
        let h = Arc::new(Hub::default());
        let (_g, mut control) = h.attach("control".into(), "phone".into(), "手机".into(), true);
        let o = offer(&"a".repeat(32), &"b".repeat(32));
        h.route("control", &encode(&o)).unwrap();
        let mut rx = h.subscribe(&o.id).unwrap();
        let selected = media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap();
        let (m, _) = h.join("phone", &selected, "media".into()).unwrap();
        let config = Control {
            kind: "video_config".into(),
            generation: 1,
            width: 576,
            height: 1280,
            sps: "000000016742001f".into(),
            pps: "0000000168aa".into(),
            ..selected.clone()
        };
        h.config("media", &encode(&config)).unwrap();
        assert!(matches!(rx.try_recv().unwrap(), Event::Config(_)));
        for n in 0..4 {
            let payload = [0, 0, 0, 1, if n == 0 { 0x65 } else { 0x41 }, 0xaa];
            let p = media::Packet {
                generation: 1,
                sequence: n,
                time_us: n as u64 + 1,
                key: n == 0,
                total: 6,
                offset: 0,
                payload: &payload,
            };
            let b = media::encode_packet(&selected, &p).unwrap();
            h.receive("media", &b).unwrap();
            assert!(matches!(rx.try_recv().unwrap(), Event::Unit(_)));
        }
        assert_eq!(h.snapshot().inflight, 4);
        assert!(!h.capacity("media"));
        assert!(h.consumed(&o.id, 2, 0).is_err());
        h.consumed(&o.id, 1, 0).unwrap();
        assert!(h.capacity("media"));
        assert!(h.consumed(&o.id, 1, 0).is_err());
        drop(m);
        assert_eq!(h.snapshot().inflight, 0);
        assert!(!h.snapshot().active());
    }
    #[test]
    fn metadata_slots_also_backpressure_the_bounded_subscriber_queue() {
        let h=Arc::new(Hub::default());let (_g,mut control)=h.attach("control".into(),"phone".into(),"phone".into(),true);
        let o=offer(&"a".repeat(32),&"b".repeat(32));h.route("control",&encode(&o)).unwrap();let mut rx=h.subscribe(&o.id).unwrap();
        let selected=media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap();let (_m,_)=h.join("phone",&selected,"media".into()).unwrap();
        h.config("media",&encode(&Control{kind:"video_config".into(),generation:1,width:576,height:1280,sps:"000000016742001f".into(),pps:"0000000168aa".into(),..selected.clone()})).unwrap();
        // Keep the actual configuration event in the four-slot pipe, then add three AUs.
        for n in 0..3 {
            assert!(h.capacity("media"));let data=[0,0,0,1,if n==0{0x65}else{0x41},0xaa];
            let p=media::Packet{generation:1,sequence:n,time_us:n as u64+1,key:n==0,total:6,offset:0,payload:&data};h.receive("media",&media::encode_packet(&selected,&p).unwrap()).unwrap();
        }
        assert_eq!(h.snapshot().inflight,3);assert!(!h.capacity("media"),"configuration occupies the fourth pipe slot");
        assert!(matches!(rx.try_recv().unwrap(),Event::Config(_)));assert!(h.capacity("media"));
        let data=[0,0,0,1,0x41,0xaa];let p=media::Packet{generation:1,sequence:3,time_us:4,key:false,total:6,offset:0,payload:&data};h.receive("media",&media::encode_packet(&selected,&p).unwrap()).unwrap();
        assert!(h.snapshot().active());assert_eq!(h.snapshot().inflight,4);assert!(!h.capacity("media"));
    }
    #[test]
    fn sustained_slow_consumption_retires_backlog_before_media_ping_is_starved() {
        let h=Arc::new(Hub::default());let (_g,mut control)=h.attach("control".into(),"phone".into(),"phone".into(),true);
        let o=offer(&"a".repeat(32),&"b".repeat(32));h.route("control",&encode(&o)).unwrap();let mut rx=h.subscribe(&o.id).unwrap();
        let selected=media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap();let (_m,_)=h.join("phone",&selected,"media".into()).unwrap();
        let config=Control{kind:"video_config".into(),generation:1,width:576,height:1280,sps:"000000016742001f".into(),pps:"0000000168aa".into(),..selected.clone()};
        h.config("media",&encode(&config)).unwrap();rx.try_recv().unwrap();
        // The consumer keeps responding, so the existing 2s 'no consumption' timeout
        // never fires. Actual local consumption age is nevertheless persistently bad.
        for n in 0..25 {
            let data=[0,0,0,1,if n==0 {0x65}else{0x41},0xaa];
            let packet=media::Packet{generation:1,sequence:n,time_us:n as u64+1,key:n==0,total:6,offset:0,payload:&data};
            h.receive("media",&media::encode_packet(&selected,&packet).unwrap()).unwrap();rx.try_recv().unwrap();
            h.state.lock().unwrap().stream.as_mut().unwrap().inflight.get_mut(&(1,n)).unwrap().1=Instant::now()-Duration::from_millis(240);
            h.consumed(&o.id,1,n).unwrap();h.tick();
            if h.snapshot().recovering {break}
            std::thread::sleep(Duration::from_millis(100));
        }
        assert!(h.snapshot().recovering,"sustained pressure must retire dependencies before Pong is trapped in backlog");
        assert!(h.allowed("media"));assert_eq!(h.snapshot().inflight,0);assert!(h.capacity("media"));
        assert!(matches!(rx.try_recv().unwrap(),Event::Reset(1)));
        assert!(std::iter::from_fn(||control.try_recv().ok()).any(|m|media::parse(m.to_text().unwrap()).unwrap().kind=="video_keyframe"));
    }
    #[test]
    fn heartbeat_cannot_extend_config_without_first_idr() {
        let h=Arc::new(Hub::default());let (_g,mut control)=h.attach("control".into(),"phone".into(),"phone".into(),true);
        let o=offer(&"a".repeat(32),&"b".repeat(32));h.route("control",&encode(&o)).unwrap();let mut rx=h.subscribe(&o.id).unwrap();
        let selected=media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap();let (_m,_)=h.join("phone",&selected,"media".into()).unwrap();
        let config=Control{kind:"video_config".into(),generation:1,width:576,height:1280,sps:"000000016742001f".into(),pps:"0000000168aa".into(),..selected};
        h.config("media",&encode(&config)).unwrap();rx.try_recv().unwrap();
        h.state.lock().unwrap().stream.as_mut().unwrap().key_at=Some(Instant::now()-Duration::from_secs(5));
        h.heartbeat("media");h.tick();assert!(!h.snapshot().active());assert_eq!(h.snapshot().inflight,0);
    }
    #[test]
    fn congestion_release_burst_recovers_and_resets_generation_budget() {
        let h=Arc::new(Hub::default());let (_g,mut control)=h.attach("control".into(),"phone".into(),"phone".into(),true);
        let o=offer(&"a".repeat(32),&"b".repeat(32));h.route("control",&encode(&o)).unwrap();let mut rx=h.subscribe(&o.id).unwrap();
        let selected=media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap();let (_m,_)=h.join("phone",&selected,"media".into()).unwrap();
        let config=Control{kind:"video_config".into(),generation:1,width:576,height:1280,sps:"000000016742001f".into(),pps:"0000000168aa".into(),..selected.clone()};
        h.config("media",&encode(&config)).unwrap();rx.try_recv().unwrap();
        for n in 0..=60 {
            let data=[0,0,0,1,if n==0 {0x65}else{0x41},0xaa];
            let packet=media::Packet{generation:1,sequence:n,time_us:n as u64*33333+1,key:n==0,total:6,offset:0,payload:&data};
            h.receive("media",&media::encode_packet(&selected,&packet).unwrap()).unwrap();
            if n<60 {assert!(matches!(rx.try_recv().unwrap(),Event::Unit(_)));h.consumed(&o.id,1,n).unwrap();}
        }
        assert!(h.snapshot().recovering);assert!(h.snapshot().active());assert_eq!(h.snapshot().inflight,0);
        assert!(matches!(rx.try_recv().unwrap(),Event::Reset(1)));assert_eq!(media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap().kind,"video_keyframe");
        h.config("media",&encode(&Control{generation:2,..config})).unwrap();rx.try_recv().unwrap();
        let data=[0,0,0,1,0x65,0xaa];let first=media::Packet{generation:2,sequence:0,time_us:1,key:true,total:6,offset:0,payload:&data};
        h.receive("media",&media::encode_packet(&selected,&first).unwrap()).unwrap();assert!(matches!(rx.try_recv().unwrap(),Event::Unit(_)));
        assert!(!h.snapshot().recovering);assert_eq!(h.snapshot().generation,2);
    }
    #[test]
    fn recovery_retires_dependencies_and_old_consumers_without_reauthorizing() {
        let h=Arc::new(Hub::default());let (_g,mut control)=h.attach("control".into(),"phone".into(),"phone".into(),true);
        let o=offer(&"a".repeat(32),&"b".repeat(32));h.route("control",&encode(&o)).unwrap();let mut rx=h.subscribe(&o.id).unwrap();
        let selected=media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap();let (_m,_)=h.join("phone",&selected,"media".into()).unwrap();
        let config=Control{kind:"video_config".into(),generation:1,width:576,height:1280,sps:"000000016742001f".into(),pps:"0000000168aa".into(),..selected.clone()};
        h.config("media",&encode(&config)).unwrap();rx.try_recv().unwrap();
        let data=[0,0,0,1,0x65,0xaa];let packet=media::Packet{generation:1,sequence:0,time_us:1,key:true,total:6,offset:0,payload:&data};
        let bytes=media::encode_packet(&selected,&packet).unwrap();h.receive("media",&bytes).unwrap();rx.try_recv().unwrap();
        h.recover(&o.id,1).unwrap();h.recover(&o.id,1).unwrap();assert_eq!(h.snapshot().recoveries,1);assert!(matches!(rx.try_recv().unwrap(),Event::Reset(1)));
        let request=media::parse(control.try_recv().unwrap().to_text().unwrap()).unwrap();assert_eq!(request.kind,"video_keyframe");
        h.receive("media",&bytes).unwrap();assert_eq!(h.snapshot().inflight,0);
        let next=Control{generation:2,width:1280,height:576,..config.clone()};h.config("media",&encode(&next)).unwrap();rx.try_recv().unwrap();
        h.consumed(&o.id,1,0).unwrap();assert!(!h.snapshot().recovering);assert!(h.allowed("media"));
        let delta=[0,0,0,1,0x41,0xaa];let wrong=media::Packet{generation:2,key:false,payload:&delta,..packet.clone()};
        assert!(h.receive("media",&media::encode_packet(&selected,&wrong).unwrap()).is_err());
        // Reconfiguring is mandatory after an invalid dependent start; replay config cannot reopen it.
        assert!(h.config("media",&encode(&next)).is_err());
        for g in 3..=4 {h.config("media",&encode(&Control{generation:g,..config.clone()})).unwrap();rx.try_recv().unwrap();h.recover(&o.id,g).unwrap();rx.try_recv().unwrap();control.try_recv().unwrap();}
        h.config("media",&encode(&Control{generation:5,..config})).unwrap();rx.try_recv().unwrap();assert!(h.recover(&o.id,5).is_err());assert!(!h.snapshot().active());
    }
}
