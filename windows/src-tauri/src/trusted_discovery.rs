//! Public routing hints only. Trust is established by the original pinned TLS/auth flow.
use serde::{Deserialize, Serialize};
use crate::session_protocol;
pub const LIMIT: usize = 512;
#[derive(Deserialize)]
#[serde(deny_unknown_fields)]
struct Probe { v:u8, r#type:String, server_id:String, nonce:String }
#[derive(Serialize)]
struct Offer<'a> { v:u8, r#type:&'a str, server_id:&'a str, nonce:String, port:u16 }
pub fn reply(text:&str,id:&str,port:u16)->Option<String> {
    if text.len()>LIMIT || port==0 {return None}
    let p:Probe=serde_json::from_str(text).ok()?;
    if p.v!=1 || p.r#type!="trusted_probe" || p.server_id!=id || id.len()!=64
        || !id.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
        || session_protocol::decode(&p.nonce).ok()?.len()!=32 {return None}
    Some(serde_json::to_string(&Offer{v:1,r#type:"trusted_offer",server_id:id,nonce:p.nonce,port}).ok()?)
}
#[cfg(test)] mod tests {
    use super::*;
    #[test] fn shared_vectors() {
        let data:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/trusted-discovery-v1.json")).unwrap();
        for v in data["vectors"].as_array().unwrap() {
            assert_eq!(reply(v["probe"].as_str().unwrap(),data["server_id"].as_str().unwrap(),53317).is_some(),v["valid"].as_bool().unwrap(),"{}",v["name"]);
        }
    }
}
