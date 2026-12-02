use std::{io, net::IpAddr, sync::Arc, time::{Duration, Instant}};
use tokio::{io::{AsyncReadExt, AsyncWriteExt}, net::TcpListener, sync::mpsc, task::JoinHandle};
use tokio_rustls::TlsAcceptor;
use tokio_tungstenite::tungstenite::Message;
use crate::transfer::Hub;

pub type Route = (IpAddr, IpAddr, TlsAcceptor);
const BLOCK: usize = 65536;
const BLOCKS: usize = 256;

pub struct Responder {
    output: mpsc::Sender<Message>,
    job: Option<JoinHandle<()>>,
    last: Option<Instant>,
}
impl Responder {
    pub fn new() -> (Self,mpsc::Receiver<Message>) {
        let (output,rx)=mpsc::channel(4);
        (Self{output,job:None,last:None},rx)
    }
    pub fn stop(&mut self) { if let Some(job)=self.job.take(){job.abort()} }
    pub fn start(&mut self, route:Route, files:Arc<Hub>, device:String, session:String) {
        if self.job.as_ref().is_some_and(|job| !job.is_finished()) || self.last.is_some_and(|t|t.elapsed()<Duration::from_secs(5)) {return}
        self.last=Some(Instant::now());
        let output=self.output.clone();
        self.job=Some(tokio::spawn(async move {
            if !matches!(tokio::time::timeout(Duration::from_secs(180), run(route,files,device,session,&output)).await,Ok(Ok(()))){
                let _=output.send(Message::Text(r#"{"type":"speed_error"}"#.into())).await;
            }
        }));
    }
}
impl Drop for Responder {fn drop(&mut self){self.stop();}}

async fn run((local,peer,tls):Route,files:Arc<Hub>,device:String,session:String,output:&mpsc::Sender<Message>)->io::Result<()> {
    let listener=TcpListener::bind((local,0)).await?;
    let mut secret=[0u8;32];
    getrandom::fill(&mut secret).map_err(|_|io::Error::other("随机数不可用"))?;
    let token:String=secret.iter().map(|b|format!("{b:02x}")).collect();
    let name=format!("LinkOS-speed-{}.bin",&token[..12]);
    let ready=serde_json::json!({"type":"speed_ready","port":listener.local_addr()?.port().to_string(),"token":token,"name":name});
    output.send(Message::Text(ready.to_string().into())).await.map_err(io::Error::other)?;
    let (socket,addr)=listener.accept().await?;
    if addr.ip()!=peer {return Err(io::Error::other("peer changed"))}
    drop(listener);
    let mut stream=tls.accept(socket).await?;
    let mut credential=[0;32];stream.read_exact(&mut credential).await?;
    if credential!=secret {return Err(io::Error::other("invalid ticket"))}
    let mut block=vec![0u8;BLOCK];
    for _ in 0..BLOCKS {stream.read_exact(&mut block).await?;}
    stream.write_all(&[1]).await?;
    for _ in 0..BLOCKS {stream.write_all(&block).await?;}
    stream.flush().await?;
    let mut receipt=[0];stream.read_exact(&mut receipt).await?;
    if receipt!=[1]{return Err(io::Error::other("invalid receipt"))}
    let dir=files.benchmark_directory()?;
    let dir=Arc::new(dir);
    let returned=files.expect_benchmark(&session,&name,&dir)?;
    let path=dir.path().join(name);
    let mut fixture=tokio::fs::File::create_new(&path).await?;
    for _ in 0..BLOCKS {fixture.write_all(&block).await?;}
    fixture.flush().await?;drop(fixture);
    let handle=files.send_tracked(&device,path).map_err(io::Error::other)?;
    while handle.connected() {
        if let Some(state)=handle.snapshot(){
            match state.phase.as_str(){
                "completed"=>{
                    returned.await.map_err(io::Error::other)?;
                    return Ok(())
                },
                "failed"|"cancelled"|"rejected"=>break,
                _=>{}
            }
        }
        tokio::time::sleep(Duration::from_millis(100)).await;
    }
    Err(io::Error::other("file transfer interrupted"))
}
