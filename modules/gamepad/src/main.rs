//! Optional process. This is the only binary that links a virtual-gamepad SDK.
use serde::Deserialize;
use std::io::{self,BufRead,Read,Write};
use std::sync::mpsc;
use std::time::Duration;

#[derive(Debug,Default,Deserialize)]
#[serde(deny_unknown_fields)]
struct State {v:u8,seq:u32,buttons:u16,lx:i16,ly:i16,rx:i16,ry:i16,lt:u8,rt:u8}
fn parse(line:&str,last:u32)->Result<State,String>{
    if line.len()>1024{return Err("手柄输入过大".into())}
    let s:State=serde_json::from_str(line).map_err(|_|"手柄输入无效")?;
    if s.v!=1 || s.seq<=last || s.seq>i32::MAX as u32 || s.buttons&0x0c00!=0 || s.buttons&3==3 || s.buttons&12==12{return Err("手柄状态或序号无效".into())}
    Ok(s)
}
fn status(phase:&str,detail:&str){println!("{}",serde_json::json!({"phase":phase,"detail":detail}));let _=io::stdout().flush();}
trait Device {fn submit(&mut self,s:&State)->Result<(),String>;}
#[cfg(windows)]
struct Pad(vigem_client::Xbox360Wired<vigem_client::Client>);
#[cfg(windows)]
impl Pad {
    fn open()->Result<Self,String>{
        let c=vigem_client::Client::connect().map_err(|_|"请先安装 ViGEmBus 虚拟手柄驱动")?;
        let mut target=vigem_client::Xbox360Wired::new(c,vigem_client::TargetId::XBOX360_WIRED);
        target.plugin().map_err(|_|"无法创建虚拟手柄")?;target.wait_ready().map_err(|_|"虚拟手柄尚未就绪")?;
        Ok(Self(target))
    }
}
#[cfg(windows)]
impl Device for Pad {
    fn submit(&mut self,s:&State)->Result<(),String>{
        let report=vigem_client::XGamepad{buttons:s.buttons.into(),left_trigger:s.lt,right_trigger:s.rt,thumb_lx:s.lx,thumb_ly:s.ly,thumb_rx:s.rx,thumb_ry:s.ry};
        self.0.update(&report).map_err(|_|"虚拟手柄输入失败".into())
    }
}
#[cfg(windows)] impl Drop for Pad{fn drop(&mut self){let _=self.submit(&State::default());let _=self.0.unplug();}}
fn run(device:&mut dyn Device,rx:mpsc::Receiver<Result<String,String>>)->Result<(),String>{
    let mut last=0;
    loop{match rx.recv_timeout(Duration::from_millis(500)){
        Ok(Ok(line))=>{let s=parse(&line,last)?;device.submit(&s)?;last=s.seq;println!("{}",serde_json::json!({"seq":last}));io::stdout().flush().map_err(|_|"手柄回执中断")?;},
        Ok(Err(e))=>return Err(e),
        Err(mpsc::RecvTimeoutError::Timeout)=>return Err("手柄输入超时，已释放全部按键".into()),
        Err(mpsc::RecvTimeoutError::Disconnected)=>return Ok(()),
    }}
}
fn main(){
    #[cfg(windows)]if std::env::args().skip(1).collect::<Vec<_>>()==["--setup"]{open_driver_website();return}
    if std::env::args().skip(1).collect::<Vec<_>>()!=["--stdio-v1"]{status("failed","此组件由 LinkOS 启动");std::process::exit(2)}
    #[cfg(windows)] let result=Pad::open().and_then(|mut pad|{
        let(tx,rx)=mpsc::sync_channel(2);
        std::thread::spawn(move||{let mut input=io::stdin().lock();loop{
            let mut bytes=Vec::new();let result=input.by_ref().take(1026).read_until(b'\n',&mut bytes);
            match result {Ok(0)=>break,Ok(_) if bytes.len()<=1025 && bytes.ends_with(b"\n")=>{let line=String::from_utf8(bytes).map_err(|_|"手柄输入编码无效".into());if tx.send(line).is_err(){break}},_=>{let _=tx.send(Err("手柄输入过大或管道中断".into()));break}}
        }});
        status("ready","手机手柄已连接");let result=run(&mut pad,rx);let _=pad.submit(&State::default());result
    });
    #[cfg(not(windows))] let result:Result<(),String>=Err("此组件仅支持 Windows".into());
    match result {Ok(())=>status("stopped","手柄已停止"),Err(e)=>{status("failed",&e);std::process::exit(1)}}
}
#[cfg(windows)]fn open_driver_website(){
    use std::ffi::c_void;
    #[link(name="shell32")]unsafe extern "system"{fn ShellExecuteW(window:*mut c_void,operation:*const u16,file:*const u16,parameters:*const u16,directory:*const u16,show:i32)->*mut c_void;}
    #[link(name="ole32")]unsafe extern "system"{fn CoInitializeEx(reserved:*mut c_void,flags:u32)->i32;fn CoUninitialize();}
    let url:Vec<u16>="https://docs.nefarius.at/Downloads/".encode_utf16().chain([0]).collect();
    let open:Vec<u16>="open".encode_utf16().chain([0]).collect();
    unsafe{let initialized=CoInitializeEx(std::ptr::null_mut(),6)>=0;let result=ShellExecuteW(std::ptr::null_mut(),open.as_ptr(),url.as_ptr(),std::ptr::null(),std::ptr::null(),1);if initialized{CoUninitialize()}if result as isize<=32{std::process::exit(1)}}
}
#[cfg(test)]mod tests{
    use super::*;
    fn frame(seq:u32)->String{format!(r#"{{"v":1,"seq":{seq},"buttons":4096,"lx":32767,"ly":-32768,"rx":0,"ry":0,"lt":255,"rt":0}}"#)}
    #[test]fn rejects_replay_unknown_invalid_and_overflow(){assert!(parse(&frame(1),0).is_ok());assert!(parse(&frame(1),1).is_err());assert!(parse(&frame(1).replace("4096","3072"),0).is_err());assert!(parse(&frame(1).replace("32767","32768"),0).is_err());assert!(parse(&frame(1).replace("255","256"),0).is_err());assert!(parse(&frame(1).replace("\"v\":1","\"v\":1,\"shell\":\"x\""),0).is_err());}
    struct Recorder(Vec<u16>);impl Device for Recorder{fn submit(&mut self,s:&State)->Result<(),String>{self.0.push(s.buttons);Ok(())}}
    #[test]fn eof_ends_and_replay_never_reaches_device(){let(tx,rx)=mpsc::channel();tx.send(Ok(frame(1))).unwrap();tx.send(Ok(frame(1))).unwrap();drop(tx);let mut r=Recorder(vec![]);assert!(run(&mut r,rx).is_err());assert_eq!(r.0,vec![4096]);}
    #[test]fn missing_heartbeat_ends(){let(_tx,rx)=mpsc::channel();let mut r=Recorder(vec![]);assert!(run(&mut r,rx).unwrap_err().contains("超时"));}
}
