//! Stateless profile of existing chat records. Never opens a URL on receipt.
use crate::chat;
use serde::Serialize;

pub fn url(text:&str)->Option<String>{
    let value=text.trim();
    if !chat::valid_text(value) || value.chars().any(|c|c.is_whitespace() || c.is_control() || c=='\\'){return None}
    let lower=value.to_ascii_lowercase();
    if ["%00","%0a","%0d"].iter().any(|s|lower.contains(s)){return None}
    // Reject parser repair (e.g. https:example.com), credentials and non-browser schemes.
    if !value.starts_with("https://") && !value.starts_with("http://"){return None}
    let authority=value.split("://").nth(1)?.split(['/', '?', '#']).next()?;
    if authority.is_empty(){return None}
    let parsed=reqwest::Url::parse(value).ok()?;
    if parsed.host_str().is_none() || !parsed.username().is_empty() || parsed.password().is_some() || value.split("://").nth(1)?.split(['/', '?', '#']).next()?.contains('@'){return None}
    Some(value.into())
}
#[derive(Serialize)]pub struct Link {pub id:String,pub peer_id:String,pub url:String,pub outgoing:bool,pub status:String,pub received_at:u64}
pub fn snapshot(hub:&chat::Hub)->Vec<Link>{hub.snapshot().into_iter().filter_map(|m|Some(Link{id:m.id,peer_id:m.peer_id,url:url(&m.text)?,outgoing:m.outgoing,status:m.status,received_at:m.received_at})).collect()}
pub fn send(hub:&chat::Hub,device:&str,text:&str)->Result<(),String>{hub.send(device,url(text).ok_or("请输入完整的 http:// 或 https:// 链接")?)}
pub fn resolve(hub:&chat::Hub,device:&str,id:&str)->Result<String,String>{
    snapshot(hub).into_iter().find(|r|r.peer_id==device && r.id==id && (!r.outgoing || r.status=="delivered")).map(|r|r.url).ok_or_else(||"链接已失效或尚未送达".into())
}
pub fn open(hub:&chat::Hub,device:&str,id:&str)->Result<(),String>{
    let address=resolve(hub,device,id)?;
    std::thread::Builder::new().name("linkos-relay-open".into()).spawn(move||open_sta(&address)).map_err(|_|"无法打开浏览器")?.join().map_err(|_|"无法打开浏览器")?
}
fn open_sta(address:&str)->Result<(),String>{
    use windows::{core::{w,PCWSTR},Win32::{System::Com::{CoInitializeEx,CoUninitialize,COINIT_APARTMENTTHREADED,COINIT_DISABLE_OLE1DDE},UI::{Shell::ShellExecuteW,WindowsAndMessaging::SW_SHOWNORMAL}}};
    unsafe{CoInitializeEx(None,COINIT_APARTMENTTHREADED|COINIT_DISABLE_OLE1DDE)}.ok().map_err(|_|"无法打开浏览器")?;
    struct Apartment;impl Drop for Apartment{fn drop(&mut self){unsafe{CoUninitialize()}}}let _apartment=Apartment;
    let value:Vec<u16>=address.encode_utf16().chain([0]).collect();
    let result=unsafe{ShellExecuteW(None,w!("open"),PCWSTR(value.as_ptr()),None,None,SW_SHOWNORMAL)};
    if result.0 as isize<=32{Err("没有可用浏览器，请复制链接后打开".into())}else{Ok(())}
}
#[cfg(test)]mod tests{
    use super::*;use std::sync::Arc;
    #[test]fn shared_url_contract(){let contract:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/task-relay-v1.json")).unwrap();for v in contract["valid_urls"].as_array().unwrap(){assert_eq!(url(v.as_str().unwrap()).as_deref(),Some(v.as_str().unwrap()))}for v in contract["invalid_urls"].as_array().unwrap(){assert!(url(v.as_str().unwrap()).is_none(),"{v}")}}
    #[test]fn records_are_bound_to_peer_and_revocation(){let hub=Arc::new(chat::Hub::default());let(_guard,mut out)=hub.attach("session".into(),"phone".into());let id="00112233445566778899aabbccddeeff";hub.route("session",&serde_json::json!({"v":1,"type":"chat","id":id,"text":"https://example.com/report.pdf"}).to_string()).unwrap();out.try_recv().unwrap();assert_eq!(snapshot(&hub).len(),1);assert!(resolve(&hub,"other",id).is_err());assert!(resolve(&hub,"phone",id).is_ok());assert!(send(&hub,"phone","javascript:alert(1)").is_err());hub.revoke("phone");assert!(resolve(&hub,"phone",id).is_err());}
}
