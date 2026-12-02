//! One user-authorized native audio lease shared across independently authenticated mesh peers.
use crate::audio_share::{self,Access,Stream};
use serde::{Deserialize,Serialize};
use std::{collections::{BTreeMap,VecDeque},sync::Arc,time::{Instant,Duration}};
use tokio::sync::mpsc;
use tokio_tungstenite::tungstenite::Message;

const PCM_ID:&str="00000000000000000000000000000000";
#[derive(Clone,Copy,Debug,Default,Deserialize,Serialize,PartialEq,Eq)]
#[serde(rename_all="lowercase")]
pub enum Mode {#[default] Off,Source,Sink}
#[derive(Clone,Copy,Deserialize,PartialEq,Eq)]
#[serde(rename_all="lowercase")]
enum Platform {Phone,Computer}
#[derive(Deserialize)]
#[serde(tag="type",deny_unknown_fields)]
enum Control {
    #[serde(rename="mesh_audio_state")]
    State{v:u8,mode:Mode,sink:String,name:String,platform:Platform},
    #[serde(rename="mesh_audio_ack")]
    Ack{v:u8,id:String,sequence:u32},
}
fn identity(id:&str)->bool{id.len()==64 && id.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b))}
#[derive(Serialize)]
pub struct Member {pub id:String,pub name:String,pub mode:Mode,pub sink:String,pub volume:u8}
#[derive(Serialize)]
pub struct Snapshot {pub mode:Mode,pub ready:bool,pub sink:String,pub detail:String,pub headphone_volume:Option<u8>,pub members:Vec<Member>}
struct Peer {
    device:String,name:String,mode:Mode,sink:String,platform:Platform,tx:mpsc::Sender<Message>,gain:u8,
    pcm:VecDeque<Vec<u8>>, sent:u32,ack:Option<u32>,received:Option<u32>,last_ack:Instant,
}
#[derive(Default)]
pub struct Group {
    local:String,name:String,desired:Mode,mode:Mode,sink:String,endpoint:String,detail:String,
    peers:BTreeMap<String,Peer>,io:Option<Box<dyn Stream>>,next_play:Option<Instant>,headphone_volume:Option<u8>,
}
impl Group {
    pub fn enabled(&self)->bool{self.desired!=Mode::Off}
    pub fn snapshot(&self)->Snapshot{
        Snapshot{mode:self.desired,ready:self.io.is_some(),sink:self.sink.clone(),detail:self.detail.clone(),headphone_volume:self.headphone_volume,
            members:self.peers.values().filter(|p|p.mode!=Mode::Off).map(|p|Member{id:p.device.clone(),name:p.name.clone(),mode:p.mode,sink:p.sink.clone(),volume:p.gain}).collect()}
    }
    pub fn output_volume(&mut self,access:&dyn Access,value:u8)->Result<(),String>{
        if self.mode!=Mode::Sink || self.io.is_none() || value>100{return Err("当前没有正在使用的电脑耳机".into())}
        self.headphone_volume=Some(access.headphone_volume(&self.endpoint,Some(value))?);Ok(())
    }
    fn notice(&self)->Message {
        Message::Text(serde_json::json!({"v":1,"type":"mesh_audio_state","platform":"computer","mode":self.mode,"sink":self.sink,"name":self.name}).to_string().into())
    }
    fn publish(&self){
        let notice=self.notice();
        for p in self.peers.values(){let _=p.tx.try_send(notice.clone());}
    }
    fn end(&mut self,reason:&str){
        self.io=None;self.mode=Mode::Off;self.sink.clear();self.endpoint.clear();self.detail=reason.into();self.next_play=None;self.headphone_volume=None;
        for p in self.peers.values_mut(){p.pcm.clear();p.sent=0;p.ack=None;}
        self.publish();
    }
    pub fn set(&mut self,mode:Mode){
        if self.desired!=mode{self.end("");self.desired=mode}
    }
    pub fn gain(&mut self,device:&str,value:u8)->Result<(),String>{
        if value>100{return Err("音量无效".into())}
        let p=self.peers.values_mut().find(|p|p.device==device && p.mode==Mode::Source && p.sink==self.local && self.mode==Mode::Sink).ok_or("此设备未向本机共享声音")?;
        p.gain=value;Ok(())
    }
    fn attach(&mut self,session:&str,device:&str,local:String,name:String)->mpsc::Receiver<Message>{
        self.local=local;self.name=name;
        let (tx,rx)=mpsc::channel(16);
        let _=tx.try_send(self.notice());
        self.peers.retain(|_,p|p.device!=device);
        self.peers.insert(session.into(),Peer{device:device.into(),name:String::new(),mode:Mode::Off,sink:String::new(),platform:Platform::Computer,
            tx,gain:100,pcm:VecDeque::new(),sent:0,ack:None,received:None,last_ack:Instant::now()});rx
    }
    fn route(&mut self,session:&str,text:&str)->Result<(),String>{
        if text.len()>4096{return Err("声音消息过大".into())}
        let incoming:Control=serde_json::from_str(text).map_err(|_|"组网声音控制无效")?;
        let p=self.peers.get_mut(session).ok_or("声音连接已结束")?;
        match incoming {
            Control::State{v:1,mode,sink,name,platform} if crate::session_protocol::valid_name(&name) &&
                match mode {Mode::Off=>sink.is_empty(),Mode::Sink=>sink==p.device,Mode::Source=>identity(&sink) && sink!=p.device}=>{
                if p.sink!=sink || p.mode!=mode{p.pcm.clear();p.received=None}
                p.mode=mode;p.sink=sink;p.name=name;p.platform=platform;Ok(())
            }
            Control::Ack{v:1,id,sequence} if id==PCM_ID && sequence<=i32::MAX as u32=>{
                if sequence<p.sent && p.ack.is_none_or(|n|n<sequence){p.ack=Some(sequence);p.last_ack=Instant::now()}
                Ok(())
            }
            _=>Err("组网声音状态或确认无效".into()),
        }
    }
    fn receive(&mut self,session:&str,bytes:&[u8])->Result<(),String>{
        let p=self.peers.get_mut(session).ok_or("声音连接已结束")?;
        if self.mode!=Mode::Sink || p.mode!=Mode::Source || p.sink!=self.local{return Ok(())}
        let packet=audio_share::decode(bytes)?;
        if packet.id!=PCM_ID || packet.sequence!=p.received.map_or(0,|n|n+1){return Err("组网声音序号无效".into())}
        p.received=Some(packet.sequence);
        if p.pcm.len()==4{p.pcm.pop_front();}
        p.pcm.push_back(packet.pcm.into());
        p.tx.try_send(Message::Text(serde_json::json!({"v":1,"type":"mesh_audio_ack","id":PCM_ID,"sequence":packet.sequence}).to_string().into())).map_err(|_|"声音确认队列已满".into())
    }
    fn can_send(&self,session:&str)->bool{
        self.mode==Mode::Source && self.peers.get(session).is_some_and(|p|p.mode==Mode::Sink && p.device==self.sink)
    }
    fn step(&mut self,access:&dyn Access,playback:&str,capture:&str)->Result<(),String>{
        let (target,endpoint)=match self.desired{
            Mode::Off=>return Ok(()),
            Mode::Source=>match self.peers.values().filter(|p|p.mode==Mode::Sink).min_by_key(|p|(p.platform!=Platform::Phone,&p.device)){
                Some(p)=>(p.device.clone(),capture),
                None=>{if self.io.is_some(){self.end("等待耳机设备")}else{self.detail="等待耳机设备".into()}return Ok(())}
            },
            Mode::Sink if self.local.is_empty()=>{self.detail="等待组网连接".into();return Ok(())}
            Mode::Sink=>(self.local.clone(),playback),
        };
        if self.io.is_some() && self.endpoint!=endpoint{return Err("声音设备已变化，请重新开启".into())}
        if self.io.is_none() || self.sink!=target{
            self.end("");
            if endpoint.is_empty(){return Err("未找到可用的声音设备".into())}
            self.io=Some(access.start(endpoint,self.desired==Mode::Source)?);
            self.endpoint=endpoint.into();self.mode=self.desired;self.sink=target;
            self.detail=if self.mode==Mode::Source{"正在向耳机共享电脑声音"}else{"正在使用电脑耳机"}.into();
            if self.mode==Mode::Sink{self.headphone_volume=access.headphone_volume(endpoint,None).ok()}
            self.publish();
        }
        let io=self.io.as_mut().ok_or("声音设备未就绪")?;
        if !io.healthy(){return Err("声音设备已断开".into())}
        if self.mode==Mode::Source{
            let peer=self.peers.values_mut().find(|p|p.device==self.sink).ok_or("耳机设备已离线")?;
            for _ in 0..4{
                let pending=peer.sent-peer.ack.map_or(0,|n|n+1);
                if pending!=0 && peer.last_ack.elapsed()>Duration::from_secs(3){return Err("耳机设备未确认接收".into())}
                let Some(bytes)=io.take() else {break};
                if pending>=4{continue}
                let frame=audio_share::packet(PCM_ID,peer.sent,&bytes)?;
                if peer.tx.try_send(Message::Binary(frame.into())).is_ok(){
                    if pending==0{peer.last_ack=Instant::now()}
                    peer.sent+=1;
                }
            }
        }else if self.next_play.is_none_or(|at|Instant::now()>=at) {
            let frames:Vec<_>=self.peers.values_mut().filter(|p|!p.pcm.is_empty()).map(|p|{
                let mut samples=Vec::new();
                while let Some(mut chunk)=p.pcm.pop_front(){
                    let left=audio_share::MAX_PAYLOAD-samples.len();
                    if chunk.len()>left{
                        let rest=chunk.split_off(left);
                        p.pcm.push_front(rest);
                    }
                    samples.extend(chunk);
                    if samples.len()==audio_share::MAX_PAYLOAD{break}
                }
                (samples,p.gain)
            }).collect();
            if !frames.is_empty(){
                let mix=mix(frames);
                io.play(&mix,100)?;
                let now=Instant::now();
                let start=self.next_play.unwrap_or(now).max(now-Duration::from_millis(40));
                self.next_play=Some(start+Duration::from_secs_f64(mix.len() as f64/192000.0));
            }else{self.next_play=None}
        }
        Ok(())
    }
    pub fn tick(&mut self,access:&dyn Access,play:&str,capture:&str){
        if let Err(e)=self.step(access,play,capture){self.desired=Mode::Off;self.end(&e)}
    }
}
fn mix(frames:Vec<(Vec<u8>,u8)>)->Vec<u8>{
    let len=frames.iter().map(|(b,_)|b.len()/2).max().unwrap_or(0);
    let mut result=vec![0i32;len];
    for (bytes,gain) in frames{
        for (out,part) in result.iter_mut().zip(bytes.chunks_exact(2)){
            *out+=i16::from_le_bytes([part[0],part[1]]) as i32 * gain as i32 /100;
        }
    }
    result.into_iter().flat_map(|n|(n.clamp(i16::MIN as i32,i16::MAX as i32) as i16).to_le_bytes()).collect()
}
struct Guard{hub:Arc<audio_share::Hub>,id:String}
impl Drop for Guard{fn drop(&mut self){self.hub.group.lock().unwrap().peers.remove(&self.id);}}
pub(crate) async fn serve(mut conn:crate::mesh_endpoint::Accepted,hub:Arc<audio_share::Hub>,local:String,name:String)->Result<(),String>{
    let mut output=hub.group.lock().unwrap().attach(&conn.id,&conn.peer,local,name);
    let _guard=Guard{hub:hub.clone(),id:conn.id.clone()};
    let mut beat=tokio::time::interval(Duration::from_secs(8));
    loop{
        tokio::select!{
            frame=conn.input.recv()=>match frame{
                Some(Message::Text(text))=>hub.group.lock().unwrap().route(&conn.id,&text)?,
                Some(Message::Binary(bytes))=>hub.group.lock().unwrap().receive(&conn.id,&bytes)?,
                _=>return Ok(())
            },
            msg=output.recv()=>match msg{
                Some(Message::Text(t))=>conn.send(&t)?,
                Some(Message::Binary(b))=>{if hub.group.lock().unwrap().can_send(&conn.id){conn.send_binary(&b)?;}}
                _=>return Ok(())
            },
            _=beat.tick()=>{if !conn.alive(){return Ok(())}conn.send(crate::mesh_crypto::HEARTBEAT)?;}
        }
    }
}

#[cfg(test)]
mod tests{
    use super::*;
    use std::sync::Mutex;
    struct Device{output:Arc<Mutex<Vec<Vec<u8>>>>}
    impl Stream for Device{
        fn healthy(&mut self)->bool{true}
        fn take(&mut self)->Option<Vec<u8>>{Some(vec![1;4])}
        fn play(&mut self,pcm:&[u8],_:u8)->Result<(),String>{self.output.lock().unwrap().push(pcm.into());Ok(())}
    }
    impl Access for Device{
        fn start(&self,endpoint:&str,_capture:bool)->Result<Box<dyn Stream>,String>{
            if endpoint!="device"{return Err("unavailable".into())}
            Ok(Box::new(Device{output:self.output.clone()}))
        }
        fn headphone_volume(&self,_ep:&str,v:Option<u8>)->Result<u8,String>{Ok(v.unwrap_or(75))}
    }
    fn state(mode:&str,sink:&str,platform:&str)->String{
        serde_json::json!({"v":1,"type":"mesh_audio_state","mode":mode,"sink":sink,"name":"device","platform":platform}).to_string()
    }
    #[test] fn sink_mixes_multiple_opted_in_sources_with_independent_gain_and_stop(){
        let local="a".repeat(64);let mut g=Group::default();
        let _b=g.attach("b",&"b".repeat(64),local.clone(),"sink".into());
        let _c=g.attach("c",&"c".repeat(64),local.clone(),"sink".into());
        let native=Device{output:Default::default()};
        g.route("b",&state("source",&local,"computer")).unwrap();
        g.route("c",&state("source",&local,"phone")).unwrap();
        assert!(!g.enabled());g.set(Mode::Sink);g.tick(&native,"device","");
        g.gain(&"b".repeat(64),25).unwrap();
        g.output_volume(&native,43).unwrap();assert_eq!(Some(43),g.snapshot().headphone_volume);
        let pcm=[1000i16.to_le_bytes(),(-1000i16).to_le_bytes()].concat();
        let packet=audio_share::packet(PCM_ID,0,&pcm).unwrap();
        g.receive("b",&packet).unwrap();g.receive("c",&packet).unwrap();
        assert!(g.receive("b",&packet).is_err());
        g.tick(&native,"device","");
        assert_eq!(native.output.lock().unwrap()[0],[1250i16.to_le_bytes(),(-1250i16).to_le_bytes()].concat());
        g.set(Mode::Off);assert!(!g.snapshot().ready);assert!(g.output_volume(&native,10).is_err());
        assert_eq!(mix(vec![(vec![255,127,0,128],100),(vec![255,127,0,128],100)]),vec![255,127,0,128]);
    }
    #[test] fn source_prefers_phone_honors_four_acks_and_releases_on_failure(){
        let local="a".repeat(64);let pc="b".repeat(64);let phone="c".repeat(64);
        let mut g=Group::default();let _pc=g.attach("b",&pc,local.clone(),"source".into());let mut rx=g.attach("c",&phone,local,"source".into());
        let native=Device{output:Default::default()};g.set(Mode::Source);g.tick(&native,"","device");assert!(g.io.is_none());
        g.route("b",&state("sink",&pc,"computer")).unwrap();g.route("c",&state("sink",&phone,"phone")).unwrap();
        g.tick(&native,"","device");g.tick(&native,"","device");
        assert!(!g.can_send("b"));assert!(g.can_send("c"));
        let mut frames=vec![];while let Ok(msg)=rx.try_recv(){if let Message::Binary(b)=msg{frames.push(audio_share::decode(&b).unwrap().sequence)}}
        assert_eq!(frames,vec![0,1,2,3]);
        let ack=serde_json::json!({"v":1,"type":"mesh_audio_ack","id":PCM_ID,"sequence":0}).to_string();
        g.route("b",&ack).unwrap();assert_eq!(g.peers["b"].ack,None);g.route("c",&ack).unwrap();g.tick(&native,"","device");
        assert_eq!(g.peers["c"].sent,5);
        g.peers.get_mut("c").unwrap().last_ack=Instant::now()-Duration::from_secs(4);
        g.tick(&native,"","device");assert!(!g.enabled() && g.io.is_none());
    }
}
