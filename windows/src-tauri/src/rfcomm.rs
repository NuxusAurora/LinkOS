use tokio::{io::{AsyncReadExt,AsyncWriteExt,DuplexStream},sync::mpsc,task::JoinHandle};
use windows::{core::{GUID,HSTRING},Devices::{Bluetooth::{BluetoothAdapter,Rfcomm::{RfcommServiceId,RfcommServiceProvider}},Radios::RadioState},Foundation::TypedEventHandler,Networking::Sockets::{StreamSocket,StreamSocketListener,StreamSocketListenerConnectionReceivedEventArgs,SocketProtectionLevel},Storage::Streams::{DataReader,DataWriter,InputStreamOptions}};
pub struct Listener {provider:RfcommServiceProvider,listener:StreamSocketListener,token:i64}
impl Drop for Listener {fn drop(&mut self){let _=self.provider.StopAdvertising();let _=self.listener.RemoveConnectionReceived(self.token);let _=self.listener.Close();}}
impl Listener {
    pub async fn start()->Result<(Self,mpsc::Receiver<StreamSocket>,String),String>{
        let adapter=BluetoothAdapter::GetDefaultAsync().map_err(|_|"无法读取蓝牙适配器")?.await.map_err(|_|"没有蓝牙适配器")?;
        if !adapter.IsClassicSupported().map_err(|_|"无法读取蓝牙能力")? {return Err("该适配器不支持经典蓝牙数据通道".into())}
        let radio=adapter.GetRadioAsync().map_err(|_|"无法读取蓝牙状态")?.await.map_err(|_|"无法读取蓝牙状态")?;
        if radio.State().map_err(|_|"无法读取蓝牙状态")?!=RadioState::On {return Err("请先开启电脑蓝牙".into())}
        let mac=format!("{:012X}",adapter.BluetoothAddress().map_err(|_|"无法读取蓝牙地址")?);let address=mac.as_bytes().chunks(2).map(|c|std::str::from_utf8(c).unwrap()).collect::<Vec<_>>().join(":");
        let id=RfcommServiceId::FromUuid(GUID::from_u128(0x4c696e6b4f5340018001000000000001)).map_err(|_|"蓝牙服务标识无效")?;
        let provider=RfcommServiceProvider::CreateAsync(&id).map_err(|_|"无法创建蓝牙服务")?.await.map_err(|_|"蓝牙服务权限或系统不可用")?;
        let listener=StreamSocketListener::new().map_err(|_|"无法创建蓝牙监听")?;let(tx,rx)=mpsc::channel(16);
        let token=listener.ConnectionReceived(&TypedEventHandler::<StreamSocketListener,StreamSocketListenerConnectionReceivedEventArgs>::new(move|_,args|{
            if let Some(args)=args.as_ref(){if let Ok(socket)=args.Socket(){if let Err(e)=tx.try_send(socket){let _=e.into_inner().Close();}}}Ok(())
        })).map_err(|_|"无法订阅蓝牙连接")?;
        let guard=Self{provider,listener,token};
        guard.listener.BindServiceNameWithProtectionLevelAsync(&HSTRING::from(id.AsString().map_err(|_|"蓝牙服务无效")?),SocketProtectionLevel::BluetoothEncryptionWithAuthentication).map_err(|_|"无法监听蓝牙通道")?.await.map_err(|_|"蓝牙通道启动失败，请检查系统蓝牙权限")?;
        guard.provider.StartAdvertising(&guard.listener).map_err(|_|"无法发布蓝牙服务")?;
        Ok((guard,rx,format!("bt://{address}/linkos")))
    }
}
pub struct Bridge {socket:StreamSocket,tasks:Vec<JoinHandle<()>>}
impl Drop for Bridge {fn drop(&mut self){for t in &self.tasks {t.abort()};let _=self.socket.Close();}}
pub fn bridge(socket:StreamSocket)->Result<(DuplexStream,Bridge),String>{
    let reader=DataReader::CreateDataReader(&socket.InputStream().map_err(|_|"蓝牙输入不可用")?).map_err(|_|"蓝牙输入不可用")?;
    reader.SetInputStreamOptions(InputStreamOptions::Partial).map_err(|_|"蓝牙输入配置失败")?;
    let writer=DataWriter::CreateDataWriter(&socket.OutputStream().map_err(|_|"蓝牙输出不可用")?).map_err(|_|"蓝牙输出不可用")?;
    let(stream,pump)=tokio::io::duplex(131072);let(mut read,mut write)=tokio::io::split(pump);let incoming=socket.clone();let outgoing=socket.clone();
    let a=tokio::spawn(async move{let run=async{
        loop {let n=reader.LoadAsync(65536)?.await?;if n==0 {break}let mut data=vec![0;n as usize];reader.ReadBytes(&mut data)?;if write.write_all(&data).await.is_err(){break}}
        Ok::<_,windows::core::Error>(())};let _=run.await;let _=incoming.Close();});
    let b=tokio::spawn(async move{let run=async{
        let mut data=vec![0;65536];loop{let Ok(n)=read.read(&mut data).await else{break};if n==0 {break}writer.WriteBytes(&data[..n])?;if writer.StoreAsync()?.await?!=n as u32 {break}}
        Ok::<_,windows::core::Error>(())};let _=run.await;let _=outgoing.Close();});
    Ok((stream,Bridge{socket,tasks:vec![a,b]}))
}
