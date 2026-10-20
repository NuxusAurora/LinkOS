//! Playback worker owns native IO. It never holds a Hub/session lock or a Hub Arc.
use std::{sync::{Arc,Mutex,mpsc,atomic::{AtomicBool,AtomicU8,Ordering}},thread::JoinHandle,time::{Duration,Instant}};
pub trait Playback:Send {fn play(&mut self,pcm:&[u8],volume:u8)->Result<(),String>;fn healthy(&mut self)->bool;}
impl Playback for crate::audio_bridge::Bridge {
    fn play(&mut self,pcm:&[u8],volume:u8)->Result<(),String>{crate::audio_bridge::Bridge::play(self,pcm,volume)}
    fn healthy(&mut self)->bool{crate::audio_bridge::Bridge::healthy(self)}
}
pub type Factory=Arc<dyn Fn()->Result<Box<dyn Playback>,String>+Send+Sync>;
pub fn native()->Factory{Arc::new(||{let device=crate::audio_bridge::devices()?.into_iter().find(|d|d.default).ok_or("电脑没有可用的默认声音输出")?;Ok(Box::new(crate::audio_bridge::Bridge::start(&device.id,false)?) as Box<dyn Playback>)})}
pub struct Timeline {pub active:bool,pub generation:u32,pub time_us:u64,pub at:Instant}
impl Default for Timeline {fn default()->Self{Self{active:false,generation:0,time_us:0,at:Instant::now()}}}
#[derive(Clone,Default,serde::Serialize)]pub struct Snapshot {pub phase:String,pub played:u64,pub nonzero:u64,pub dropped:u64,pub max_skew_us:u64,pub detail:String}
pub struct Frame {pub generation:u32,pub time_us:u64,pub pcm:Vec<u8>}
pub struct Sink {send:Option<mpsc::SyncSender<Frame>>,stop:Arc<AtomicBool>,worker:Option<JoinHandle<()>>,stats:Arc<Mutex<Snapshot>>}
impl Sink {
    pub fn start(mut output:Box<dyn Playback>,clock:Arc<Mutex<Timeline>>,volume:Arc<AtomicU8>)->Self {
        let (tx,rx)=mpsc::sync_channel::<Frame>(4);let stop=Arc::new(AtomicBool::new(false));let flag=stop.clone();
        let stats=Arc::new(Mutex::new(Snapshot{phase:"ready".into(),..Default::default()}));let report=stats.clone();
        let worker=std::thread::spawn(move||{
            while !flag.load(Ordering::Acquire) {
                let frame=match rx.recv_timeout(Duration::from_millis(20)){Ok(f)=>f,Err(mpsc::RecvTimeoutError::Timeout)=>{if !output.healthy(){report.lock().unwrap().phase="failed".into();report.lock().unwrap().detail="声音输出已不可用".into();break}continue},Err(_)=>break};
                let deadline=Instant::now()+Duration::from_millis(150);let mut play=false;
                while !flag.load(Ordering::Acquire) {
                    let t=clock.lock().unwrap();
                    if !t.active || t.generation!=frame.generation || t.at.elapsed()>Duration::from_millis(800){break}
                    let expected=t.time_us.saturating_add(t.at.elapsed().as_micros() as u64);
                    let skew=frame.time_us as i128-expected as i128;drop(t);
                    if skew < -150_000 || skew>150_000 || Instant::now()>deadline{break}
                    if skew<=0 {play=true;let mut s=report.lock().unwrap();s.max_skew_us=s.max_skew_us.max((-skew) as u64);break}
                    std::thread::sleep(Duration::from_millis(3));
                }
                if play {
                    if output.play(&frame.pcm,volume.load(Ordering::Acquire)).is_err(){let mut s=report.lock().unwrap();s.phase="failed".into();s.detail="声音播放已停止".into();break}
                    let mut s=report.lock().unwrap();s.played+=1;if frame.pcm.iter().any(|b|*b!=0){s.nonzero+=1;}s.phase="playing".into();
                } else {report.lock().unwrap().dropped+=1;}
            }
        });
        Self{send:Some(tx),stop,worker:Some(worker),stats}
    }
    pub fn push(&self,frame:Frame){match self.send.as_ref().unwrap().try_send(frame){Ok(())=>{},Err(_)=>self.stats.lock().unwrap().dropped+=1}}
    pub fn snapshot(&self)->Snapshot{self.stats.lock().unwrap().clone()}
}
impl Drop for Sink {fn drop(&mut self){self.stop.store(true,Ordering::Release);self.send.take();if let Some(worker)=self.worker.take(){let _=worker.join();}}}
#[cfg(test)]mod tests {
    use super::*;
    struct Output(Arc<Mutex<Vec<(Vec<u8>,u8)>>>);
    impl Playback for Output {fn healthy(&mut self)->bool{true}fn play(&mut self,p:&[u8],v:u8)->Result<(),String>{self.0.lock().unwrap().push((p.to_vec(),v));Ok(())}}
    #[test]fn drops_stale_generation_and_stale_timestamps_without_replay(){
        let output=Arc::new(Mutex::new(Vec::new()));let clock=Arc::new(Mutex::new(Timeline{active:true,generation:2,time_us:1_000_000,at:Instant::now()}));let volume=Arc::new(AtomicU8::new(31));let sink=Sink::start(Box::new(Output(output.clone())),clock,volume);
        for (generation,time_us) in [(1,1_000_000),(2,500_000),(2,2_000_000),(2,1_000_000)] {sink.push(Frame{generation,time_us,pcm:vec![1,2,3,4]});}
        let deadline=Instant::now()+Duration::from_secs(2);while sink.snapshot().played+sink.snapshot().dropped<4 && Instant::now()<deadline{std::thread::sleep(Duration::from_millis(5));}
        assert_eq!(sink.snapshot().played,1);assert_eq!(sink.snapshot().dropped,3);assert_eq!(output.lock().unwrap()[0].1,31);drop(sink);
    }
}
