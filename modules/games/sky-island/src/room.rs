//! Ephemeral game-only LAN capability. No LinkOS identity, trust or business services.
use std::{collections::BTreeMap, io::{self, BufRead, BufReader, Write}, net::{IpAddr, Ipv4Addr, TcpListener, TcpStream}, sync::{Arc, Mutex, Condvar, atomic::{AtomicUsize, AtomicBool, Ordering}, mpsc::SyncSender}, time::{Duration, Instant}};
use serde::Deserialize;
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use rustls::pki_types::{CertificateDer, PrivatePkcs8KeyDer};

fn random(bytes: usize) -> io::Result<String> {
    let mut data=vec![0;bytes]; getrandom::fill(&mut data).map_err(|_|io::Error::other("random unavailable"))?;
    Ok(data.iter().map(|b|format!("{b:02x}")).collect())
}
fn invalid() -> io::Error { io::ErrorKind::InvalidData.into() }
struct Invite { room: String, key: String, generation: u64, enabled: bool }
pub struct Room {
    invite: Mutex<Invite>,
    replies: Mutex<BTreeMap<String, Option<String>>>,
    changed: Condvar,
    config: Arc<rustls::ServerConfig>,
    pin: String,
    port: u16,
    events: SyncSender<Value>,
    running: Arc<AtomicBool>,
}
impl Room {
    pub fn start(events: SyncSender<Value>, running: Arc<AtomicBool>) -> io::Result<Arc<Self>> {
        let listener=TcpListener::bind((Ipv4Addr::UNSPECIFIED,0))?;
        listener.set_nonblocking(true)?;
        let cert=rcgen::generate_simple_self_signed(vec!["linkos-game.local".into()]).map_err(io::Error::other)?;
        let pin=format!("{:x}",Sha256::digest(cert.cert.der()));
        let config=rustls::ServerConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
            .with_protocol_versions(&[&rustls::version::TLS13]).map_err(io::Error::other)?
            .with_no_client_auth().with_single_cert(vec![CertificateDer::from(cert.cert.der().to_vec())],PrivatePkcs8KeyDer::from(cert.key_pair.serialize_der()).into()).map_err(io::Error::other)?;
        let room=Arc::new(Self {invite:Mutex::new(Invite{room:random(16)?,key:random(32)?,generation:1,enabled:true}),replies:Mutex::new(BTreeMap::new()),changed:Condvar::new(),config:Arc::new(config),pin,port:listener.local_addr()?.port(),events,running});
        let owner=room.clone();
        std::thread::spawn(move|| {
            let active=Arc::new(AtomicUsize::new(0));
            while owner.running.load(Ordering::SeqCst) {
                match listener.accept() {
                    Ok((socket,address)) => {
                        if !allowed(address.ip()) || active.load(Ordering::SeqCst)>=8 {continue}
                        active.fetch_add(1,Ordering::SeqCst);
                        let (owner,active)=(owner.clone(),active.clone());
                        std::thread::spawn(move|| {let _=owner.client(socket);active.fetch_sub(1,Ordering::SeqCst);});
                    }
                    Err(e) if e.kind()==io::ErrorKind::WouldBlock=>std::thread::sleep(Duration::from_millis(5)),
                    Err(_)=>break,
                }
            }
        });
        Ok(room)
    }
    pub fn describe(&self) -> Value {
        let invite=self.invite.lock().unwrap();
        let addresses=if_addrs::get_if_addrs().unwrap_or_default().into_iter().filter_map(|i|match i.addr {if_addrs::IfAddr::V4(a) if !a.ip.is_loopback()&&private(a.ip)=>Some(a.ip.to_string()),_=>None}).collect::<std::collections::BTreeSet<_>>();
        let entries=if invite.enabled {addresses.into_iter().map(|host| {
            let code=format!("linkos-game://join?v=1&game=sky-island&host={host}&port={}&room={}&key={}&pin={}",self.port,invite.room,invite.key,self.pin);
            let svg=qrcode::QrCode::new(code.as_bytes()).unwrap().render::<qrcode::render::svg::Color>().min_dimensions(256,256).build();
            json!({"host":host,"code":code,"svg":svg})
        }).collect::<Vec<_>>()}else{vec![]};
        json!({"enabled":invite.enabled,"entries":entries})
    }
    pub fn change(&self, action: &str) -> io::Result<()> {
        let mut invite=self.invite.lock().unwrap();
        if !matches!(action,"rotate"|"close"|"open") {return Err(invalid())}
        invite.generation+=1;invite.room=random(16)?;invite.key=random(32)?;invite.enabled=action!="close";
        self.changed.notify_all();Ok(())
    }
    pub fn reply(&self, peer: &str, payload: &str) -> bool {
        if !peer.starts_with("guest-") {return false}
        let mut replies=self.replies.lock().unwrap();
        if let Some(Some(slot))=replies.get_mut(peer) {*slot=payload.into();self.changed.notify_all();}
        true
    }
    pub fn departures(&self)->Vec<Value> {
        let mut replies=self.replies.lock().unwrap();
        let closed=replies.iter().filter(|(_,v)|v.is_none()).map(|(k,_)|k.clone()).collect::<Vec<_>>();
        closed.into_iter().map(|peer|{replies.remove(&peer);json!({"peer":peer,"kind":"leave","payload":""})}).collect()
    }
    fn live(&self,generation:u64)->bool {let i=self.invite.lock().unwrap();self.running.load(Ordering::SeqCst)&&i.enabled&&i.generation==generation}
    fn client(&self, socket: TcpStream) -> io::Result<()> {
        socket.set_nonblocking(false)?;socket.set_nodelay(true)?;
        socket.set_read_timeout(Some(Duration::from_millis(900)))?;socket.set_write_timeout(Some(Duration::from_millis(500)))?;
        let connection=rustls::ServerConnection::new(self.config.clone()).map_err(io::Error::other)?;
        let mut stream=BufReader::with_capacity(4096,rustls::StreamOwned::new(connection,socket));
        let login:Login=serde_json::from_slice(&read_line(&mut stream)?)?;
        let generation={let i=self.invite.lock().unwrap();if login.v!=1||login.r#type!="room_join"||login.game!="sky-island"||!i.enabled||!constant(&login.room,&i.room)||!constant(&login.key,&i.key){return Err(invalid())}i.generation};
        let peer=format!("guest-{}",random(16)?);
        {let mut peers=self.replies.lock().unwrap();if peers.len()>=4{return Err(invalid())}peers.insert(peer.clone(),Some(String::new()));}
        struct Lease<'a>{room:&'a Room,peer:String}
        impl Drop for Lease<'_>{fn drop(&mut self){if let Some(slot)=self.room.replies.lock().unwrap().get_mut(&self.peer){*slot=None;}self.room.changed.notify_all();}}
        let _lease=Lease{room:self,peer:peer.clone()};
        send(&mut stream,&json!({"v":1,"type":"room_ready","game":"sky-island"}))?;
        let mut id=String::new();
        while self.live(generation) {
            let frame:Frame=serde_json::from_slice(&read_line(&mut stream)?)?;
            if !self.live(generation)||frame.v!=1||frame.game!="sky-island"||!hex(&frame.id,32)||frame.payload.len()>1024||frame.payload.contains(['\n','\r','\0']) {return Err(invalid())}
            match frame.r#type.as_str() {
                "game_open" if id.is_empty()&&frame.payload.is_empty()=>{
                    self.events.try_send(json!({"peer":peer,"kind":"join","payload":""})).map_err(io::Error::other)?;
                    id=frame.id;
                    send(&mut stream,&json!({"v":1,"type":"game_state","game":"sky-island","id":id,"phase":"ready","detail":"已加入游戏房间"}))?;
                }
                "game_input" if frame.id==id&&!id.is_empty()&&!frame.payload.is_empty()=>{
                    let payload:Value=serde_json::from_str(&frame.payload)?;
                    let seq=payload["seq"].as_u64().filter(|s|*s>0&&*s<=2147483647).ok_or_else(invalid)?;
                    self.events.try_send(json!({"peer":peer,"kind":"input","payload":frame.payload})).map_err(io::Error::other)?;
                    let until=Instant::now()+Duration::from_millis(400);
                    let mut replies=self.replies.lock().unwrap();
                    let payload=loop {
                        if !self.live(generation){return Err(invalid())}
                        let reply=replies.get(&peer).and_then(Option::as_ref).ok_or_else(invalid)?;
                        if let Ok(value)=serde_json::from_str::<Value>(reply){if value["phase"]=="rejected"||value["seq"].as_u64().is_some_and(|n|n>=seq){break reply.clone()}}
                        if Instant::now()>=until{return Err(io::ErrorKind::TimedOut.into())}
                        replies=self.changed.wait_timeout(replies,Duration::from_millis(20)).unwrap().0;
                    };drop(replies);
                    send(&mut stream,&json!({"v":1,"type":"game_reply","game":"sky-island","id":id,"payload":payload}))?;
                }
                "game_close" if frame.id==id&&!id.is_empty()&&frame.payload.is_empty()=>return Ok(()),
                _=>return Err(invalid()),
            }
        }Ok(())
    }
}
#[derive(Deserialize)]#[serde(deny_unknown_fields)]struct Login{v:u8,r#type:String,game:String,room:String,key:String}
#[derive(Deserialize)]#[serde(deny_unknown_fields)]struct Frame{v:u8,r#type:String,game:String,id:String,#[serde(default)]payload:String}
fn hex(s:&str,n:usize)->bool{s.len()==n&&s.bytes().all(|b|b.is_ascii_digit()||(b'a'..=b'f').contains(&b))}
fn constant(a:&str,b:&str)->bool{a.len()==b.len()&&a.bytes().zip(b.bytes()).fold(0,|v,(a,b)|v|(a^b))==0}
fn private(ip:Ipv4Addr)->bool{ip.is_private()||ip.is_link_local()}
fn allowed(ip:IpAddr)->bool{match ip {IpAddr::V4(ip) if ip.is_loopback()=>true,IpAddr::V4(ip) if private(ip)=>if_addrs::get_if_addrs().unwrap_or_default().into_iter().any(|i|match i.addr{if_addrs::IfAddr::V4(a)=>u32::from(ip)&u32::from(a.netmask)==u32::from(a.ip)&u32::from(a.netmask),_=>false}),_=>false}}
fn read_line(reader:&mut impl BufRead)->io::Result<Vec<u8>>{let mut data=Vec::new();loop{let b=reader.fill_buf()?;if b.is_empty(){return Err(io::ErrorKind::UnexpectedEof.into())}let n=b.iter().position(|b|*b==b'\n').map_or(b.len(),|n|n+1);if data.len()+n>4096{return Err(invalid())}data.extend_from_slice(&b[..n]);reader.consume(n);if data.ends_with(b"\n"){return Ok(data)}}}
fn send(stream:&mut BufReader<rustls::StreamOwned<rustls::ServerConnection,TcpStream>>,v:&Value)->io::Result<()>{writeln!(stream.get_mut(),"{v}")?;stream.get_mut().flush()}

#[cfg(test)]mod tests{use super::*;#[test]fn bounded_protocol_and_private_addresses(){assert!(allowed("127.0.0.1".parse().unwrap()));assert!(!allowed("8.8.8.8".parse().unwrap()));assert!(serde_json::from_str::<Login>(r#"{"v":1,"type":"room_join","game":"sky-island","room":"r","key":"k","path":"bad"}"#).is_err());assert!(read_line(&mut &vec![b'a';4097][..]).is_err());assert!(!constant("x","y"));assert!(hex(&"a".repeat(32),32));}}
