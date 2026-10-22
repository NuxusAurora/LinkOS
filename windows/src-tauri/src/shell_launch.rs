//! Startup arguments and authenticated loopback handoff; no business-state persistence.
use std::{ffi::OsString,io::{Read,Write},net::{SocketAddr,TcpStream},path::{Path,PathBuf},time::{Duration,Instant}};
use base64::{engine::general_purpose::STANDARD,Engine};
use serde::Deserialize;
use zeroize::Zeroizing;
#[derive(Deserialize)]#[serde(deny_unknown_fields)]struct Descriptor{version:u8,pid:u32,base_url:String,token_dpapi:String}
pub fn split(args:Vec<OsString>)->Result<(Vec<OsString>,Vec<String>),String>{
    let Some(index)=args.iter().position(|a|a=="--send-files")else{return Ok((args,vec![]))};
    if args.get(index+1).is_none_or(|a|a!="--")||args[..index].iter().any(|a|a=="--background"){return Err("右键发送参数无效".into())}
    let paths=args[index+2..].iter().map(|a|a.to_str().map(str::to_owned).ok_or("文件路径编码不支持".to_string())).collect::<Result<Vec<_>,_>>()?;
    if paths.is_empty()||paths.len()>20||paths.iter().any(|p|p.is_empty()||p.len()>4096||p.chars().any(char::is_control))||paths.iter().map(String::len).sum::<usize>()>12000{return Err("每次请选择 1–20 个文件，文件路径不能过长".into())}
    Ok((args[..index].to_vec(),paths))
}
pub fn drop_mode(args:&[OsString])->bool{args.first().is_some_and(|a|a=="--shell-drop-server")&&(args.len()==1||args.len()==2&&args[1].to_str().is_some_and(|a|a.eq_ignore_ascii_case("-Embedding")))}
pub fn state_dir(config:&crate::runtime_config::RuntimeConfig,local:&Path)->PathBuf{config.root.as_ref().map(|p|p.join("state")).unwrap_or_else(||local.join("dev.linkos.desktop"))}
/// False means no listener before dispatch. Errors after connecting are never retried.
pub fn forward(dir:&Path,paths:&[String])->Result<bool,String>{
    let path=dir.join("local-api.json");crate::runtime_config::reject_links(&path)?;
    let file=match std::fs::File::open(&path){Ok(file)=>file,Err(e)if e.kind()==std::io::ErrorKind::NotFound=>return Ok(false),Err(_)=>return Err("无法读取 LinkOS 运行状态".into())};
    let mut raw=Vec::new();file.take(8193).read_to_end(&mut raw).map_err(|_|"无法读取 LinkOS 运行状态")?;if raw.len()>8192{return Err("本机 API 清单过大".into())}
    let descriptor:Descriptor=serde_json::from_slice(&raw).map_err(|_|"LinkOS 运行状态无效")?;
    let port=descriptor.base_url.strip_prefix("http://127.0.0.1:").filter(|p|!p.is_empty()&&p.bytes().all(|c|c.is_ascii_digit())).and_then(|p|p.parse::<u16>().ok()).filter(|p|*p!=0).ok_or("本机 API 地址无效")?;
    if descriptor.version!=1||descriptor.pid==0{return Err("本机 API 版本无效".into())}
    let address=SocketAddr::from(([127,0,0,1],port));let mut stream=match TcpStream::connect_timeout(&address,Duration::from_millis(400)){Ok(stream)=>stream,Err(e)if matches!(e.kind(),std::io::ErrorKind::ConnectionRefused|std::io::ErrorKind::TimedOut)=>return Ok(false),Err(_)=>return Err("无法连接已运行的 LinkOS".into())};
    stream.set_read_timeout(Some(Duration::from_secs(8))).map_err(|_|"本机连接设置失败")?;stream.set_write_timeout(Some(Duration::from_secs(3))).map_err(|_|"本机连接设置失败")?;
    let encrypted=STANDARD.decode(descriptor.token_dpapi).map_err(|_|"本机 API 令牌无效")?;
    let token=Zeroizing::new(crate::protected_storage::unprotect(&encrypted)?);if token.len()!=64||!token.iter().all(|c|c.is_ascii_digit()||(b'a'..=b'f').contains(c)){return Err("本机 API 令牌无效".into())}
    let body=serde_json::to_vec(&serde_json::json!({"paths":paths})).map_err(|_|"文件选择编码失败")?;if body.len()>16384{return Err("文件路径过长，请减少所选文件".into())}
    unsafe{let _=windows::Win32::UI::WindowsAndMessaging::AllowSetForegroundWindow(descriptor.pid);}
    let header=Zeroizing::new(format!("POST /v1/shell-send HTTP/1.1\r\nHost: 127.0.0.1:{port}\r\nAuthorization: Bearer {}\r\nContent-Type: application/json\r\nContent-Length: {}\r\nConnection: close\r\n\r\n",std::str::from_utf8(&token).map_err(|_|"令牌无效")?,body.len()));
    stream.write_all(header.as_bytes()).and_then(|_|stream.write_all(&body)).map_err(|_|"文件选择转交未确认，请查看 LinkOS 后再重试")?;
    let mut raw=Vec::new();stream.take(1_048_577).read_to_end(&mut raw).map_err(|_|"文件选择转交未确认，请查看 LinkOS 后再重试")?;if raw.len()>1_048_576{return Err("本机响应过大".into())}
    let text=std::str::from_utf8(&raw).map_err(|_|"本机响应无效")?;let(header,body)=text.split_once("\r\n\r\n").ok_or("本机响应无效")?;let status=header.lines().next().and_then(|l|l.split(' ').nth(1)).ok_or("本机响应无效")?;
    let value:serde_json::Value=serde_json::from_str(body).map_err(|_|"文件选择转交未确认，请查看 LinkOS")?;
    if status=="200"&&value["accepted"]==true{return Ok(true)}
    if status=="404"{return Err("正在运行的 LinkOS 尚不支持右键发送，请更新后重试".into())}
    Err(value["message"].as_str().unwrap_or("文件选择转交失败，请查看 LinkOS 后再重试").to_string())
}
pub fn wait_forward(dir:&Path,paths:&[String])->Result<(),String>{let deadline=Instant::now()+Duration::from_secs(15);loop{if forward(dir,paths)?{return Ok(())}if Instant::now()>deadline{return Err("LinkOS 尚未就绪，请稍后重新右键发送".into())}std::thread::sleep(Duration::from_millis(150));}}
pub fn handoff_or_launch(paths:Vec<String>)->Result<(),String>{
    crate::shell_send::validate(&paths,None)?;let local=std::env::var_os("LOCALAPPDATA").map(PathBuf::from).ok_or("用户目录不可用")?;
    if forward(&local.join("dev.linkos.desktop"),&paths)?{return Ok(())}
    let exe=std::env::current_exe().map_err(|_|"应用路径不可用")?;let child=std::process::Command::new(exe).arg("--send-files").arg("--").args(paths).spawn().map_err(|_|"无法启动 LinkOS")?;
    unsafe{let _=windows::Win32::UI::WindowsAndMessaging::AllowSetForegroundWindow(child.id());}Ok(())
}
pub fn error(message:&str){use windows::{core::{PCWSTR,w},Win32::UI::WindowsAndMessaging::{MessageBoxW,MB_OK,MB_ICONERROR}};let text:Vec<u16>=message.encode_utf16().filter(|c|*c!=0).chain(Some(0)).collect();unsafe{let _=MessageBoxW(None,PCWSTR(text.as_ptr()),w!("LinkOS"),MB_OK|MB_ICONERROR);}}
#[cfg(test)]mod tests{
    use super::*;
    #[test]fn arguments_preserve_selection_and_isolation(){let(ordinary,paths)=split(["--test-instance","shell-test","--send-files","--","C:\\中文 路径\\--file.txt","C:\\🐦.txt"].map(OsString::from).to_vec()).unwrap();assert_eq!(ordinary,["--test-instance","shell-test"].map(OsString::from));assert_eq!(paths.len(),2);assert!(paths[0].contains("--file"));for args in [vec!["--send-files"],vec!["--send-files","--"],vec!["--send-files","C:\\a"],vec!["--background","--send-files","--","C:\\a"]]{assert!(split(args.into_iter().map(OsString::from).collect()).is_err())}assert!(drop_mode(&["--shell-drop-server".into(),"-Embedding".into()]));assert!(!drop_mode(&["--shell-drop-server".into(),"other".into()]));}
    #[test]fn invalid_utf16_is_rejected(){use std::os::windows::ffi::OsStringExt;assert!(split(vec!["--send-files".into(),"--".into(),OsString::from_wide(&[0xd800])]).is_err());}
    #[tokio::test]async fn authenticated_handoff_dispatches_once_and_reports_busy(){
        use std::sync::{Arc,atomic::{AtomicUsize,Ordering}};let dir=std::env::temp_dir().join(format!("linkos-shell-forward-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir_all(&dir).unwrap();let calls=Arc::new(AtomicUsize::new(0));let current=calls.clone();
        let handler:crate::local_api::Handler=Arc::new(move|command|{let n=current.fetch_add(1,Ordering::SeqCst);Box::pin(async move{match command{crate::desktop_control::Command::ShellSend(crate::shell_send_commands::Command::Enqueue(paths))=>{assert_eq!(paths.paths,vec!["C:\\中文 文件.txt"]);if n==0{Ok(serde_json::json!({"accepted":true}))}else{Err("请先处理当前发送".into())}},_=>panic!("wrong route")}})});
        let server=crate::local_api::Server::start(dir.clone(),handler).await.unwrap();let d=dir.clone();assert!(tokio::task::spawn_blocking(move||forward(&d,&["C:\\中文 文件.txt".into()])).await.unwrap().unwrap());let d=dir.clone();assert_eq!(tokio::task::spawn_blocking(move||forward(&d,&["C:\\中文 文件.txt".into()])).await.unwrap().unwrap_err(),"请先处理当前发送");assert_eq!(calls.load(Ordering::SeqCst),2);server.stop().await;assert!(!forward(&dir,&[]).unwrap());std::fs::remove_dir_all(dir).unwrap();
    }
}
