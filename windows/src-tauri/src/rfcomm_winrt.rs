use tokio::{io::{AsyncReadExt,AsyncWriteExt,DuplexStream},sync::mpsc,task::JoinHandle};
use windows::{core::{GUID,HSTRING},Devices::{Bluetooth::{BluetoothAdapter,Rfcomm::{RfcommServiceId,RfcommServiceProvider}},Radios::RadioState},Foundation::TypedEventHandler,Networking::Sockets::{StreamSocket,StreamSocketListener,StreamSocketListenerConnectionReceivedEventArgs,SocketProtectionLevel},Storage::Streams::{DataReader,DataWriter,InputStreamOptions}};
pub struct Listener {provider:RfcommServiceProvider,listener:StreamSocketListener,token:i64}
impl Drop for Listener {fn drop(&mut self){let _=self.provider.StopAdvertising();let _=self.listener.RemoveConnectionReceived(self.token);let _=self.listener.Close();}}
impl Listener {
    pub async fn start()->Result<(Self,mpsc::Receiver<super::Connection>,String),String>{
        let adapter=BluetoothAdapter::GetDefaultAsync().map_err(|e|format!("无法读取蓝牙适配器（0x{:08X}）", e.code().0 as u32))?.await.map_err(|e|format!("没有蓝牙适配器（0x{:08X}）", e.code().0 as u32))?;
        if !adapter.IsClassicSupported().map_err(|e|format!("无法读取蓝牙能力（0x{:08X}）", e.code().0 as u32))? {return Err("该适配器不支持经典蓝牙数据通道".into())}
        let radio=adapter.GetRadioAsync().map_err(|e|format!("无法读取蓝牙状态（0x{:08X}）", e.code().0 as u32))?.await.map_err(|e|format!("无法读取蓝牙状态（0x{:08X}）", e.code().0 as u32))?;
        if radio.State().map_err(|e|format!("无法读取蓝牙状态（0x{:08X}）", e.code().0 as u32))?!=RadioState::On {return Err("请先开启电脑蓝牙".into())}
        let mac=format!("{:012X}",adapter.BluetoothAddress().map_err(|e|format!("无法读取蓝牙地址（0x{:08X}）", e.code().0 as u32))?);let address=mac.as_bytes().chunks(2).map(|c|std::str::from_utf8(c).unwrap()).collect::<Vec<_>>().join(":");
        crate::session_protocol::endpoint(&format!("bt://{address}/linkos")).map_err(|_|"蓝牙驱动返回了无效的本机地址".to_string())?;
        let id=RfcommServiceId::FromUuid(GUID::from_u128(0x4c696e6b4f5340018001000000000001)).map_err(|e|format!("蓝牙服务标识无效（0x{:08X}）", e.code().0 as u32))?;
        let provider=RfcommServiceProvider::CreateAsync(&id).map_err(|e|format!("无法创建蓝牙服务（0x{:08X}）", e.code().0 as u32))?.await.map_err(|e|format!("蓝牙服务权限或系统不可用（0x{:08X}）", e.code().0 as u32))?;
        let listener=StreamSocketListener::new().map_err(|e|format!("无法创建蓝牙监听（0x{:08X}）", e.code().0 as u32))?;let(tx,rx)=mpsc::channel(16);
        let token=listener.ConnectionReceived(&TypedEventHandler::<StreamSocketListener,StreamSocketListenerConnectionReceivedEventArgs>::new(move|_,args|{
            if let Some(args)=args.as_ref(){if let Ok(socket)=args.Socket(){if let Err(e)=tx.try_send(super::Connection::Winrt(socket)){e.into_inner().close();}}}Ok(())
        })).map_err(|e|format!("无法订阅蓝牙连接（0x{:08X}）", e.code().0 as u32))?;
        let guard=Self{provider,listener,token};
        guard.listener.BindServiceNameWithProtectionLevelAsync(&HSTRING::from(id.AsString().map_err(|e|format!("蓝牙服务无效（0x{:08X}）", e.code().0 as u32))?),SocketProtectionLevel::BluetoothEncryptionWithAuthentication).map_err(|e|format!("无法监听蓝牙通道（0x{:08X}）", e.code().0 as u32))?.await.map_err(|e|format!("蓝牙通道启动失败，请检查系统蓝牙权限（0x{:08X}）", e.code().0 as u32))?;
        guard.provider.StartAdvertising(&guard.listener).map_err(|e|format!("无法发布蓝牙服务（0x{:08X}）", e.code().0 as u32))?;
        Ok((guard,rx,format!("bt://{address}/linkos")))
    }
}
pub struct Bridge {socket:StreamSocket,tasks:Vec<JoinHandle<()>>}
impl Drop for Bridge {fn drop(&mut self){for t in &self.tasks {t.abort()};let _=self.socket.Close();}}
pub fn bridge(socket:StreamSocket)->Result<(DuplexStream,Bridge),String>{
    let reader=DataReader::CreateDataReader(&socket.InputStream().map_err(|e|format!("蓝牙输入不可用（0x{:08X}）", e.code().0 as u32))?).map_err(|e|format!("蓝牙输入不可用（0x{:08X}）", e.code().0 as u32))?;
    reader.SetInputStreamOptions(InputStreamOptions::Partial).map_err(|e|format!("蓝牙输入配置失败（0x{:08X}）", e.code().0 as u32))?;
    let writer=DataWriter::CreateDataWriter(&socket.OutputStream().map_err(|e|format!("蓝牙输出不可用（0x{:08X}）", e.code().0 as u32))?).map_err(|e|format!("蓝牙输出不可用（0x{:08X}）", e.code().0 as u32))?;
    let(stream,pump)=tokio::io::duplex(131072);let(mut read,mut write)=tokio::io::split(pump);let incoming=socket.clone();let outgoing=socket.clone();
    let a=tokio::spawn(async move{let run=async{
        loop {let n=reader.LoadAsync(65536)?.await?;if n==0 {break}let mut data=vec![0;n as usize];reader.ReadBytes(&mut data)?;if write.write_all(&data).await.is_err(){break}}
        Ok::<_,windows::core::Error>(())};let _=run.await;let _=incoming.Close();});
    let b=tokio::spawn(async move{let run=async{
        let mut data=vec![0;65536];loop{let Ok(n)=read.read(&mut data).await else{break};if n==0 {break}writer.WriteBytes(&data[..n])?;if writer.StoreAsync()?.await?!=n as u32 {break}}
        Ok::<_,windows::core::Error>(())};let _=run.await;let _=outgoing.Close();});
    Ok((stream,Bridge{socket,tasks:vec![a,b]}))
}
