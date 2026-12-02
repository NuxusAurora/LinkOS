use base64::{engine::general_purpose::STANDARD, Engine};
use p256::{ecdsa::{signature::Verifier, Signature, VerifyingKey}, pkcs8::DecodePublicKey};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::net::Ipv4Addr;

pub const MAX_MESSAGE: usize = 4096;
pub const QR_TTL: u64 = 120;
pub const NAME_SYNC_ALPN: &[u8] = b"linkos-name-sync-v1";
pub const CONTENT_ALPN: &[u8] = b"linkos-content-v1";
pub const CALL_NOTIFICATIONS_ALPN: &[u8] = b"linkos-call-notifications-v1";
pub const RESUME_OFFER_ALPN: &[u8] = b"linkos-mesh-resume-offer-v1";
pub const MESH_ALPN: &[u8] = b"linkos-mesh-v1";
pub const ROUTE_SWITCH_ALPN: &[u8] = b"linkos-route-switch-v1";
#[derive(Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct DeviceName {pub v:u8,#[serde(rename="type")] pub kind:String,pub name:String}
pub fn name_message(name:&str)->String {serde_json::json!({"v":1,"type":"device_name","name":name}).to_string()}
pub fn parse_name(text:&str)->Result<String,String> {
    if text.len()>MAX_MESSAGE {return Err("名称消息过大".into())}
    let value:DeviceName=serde_json::from_str(text).map_err(|_|"名称消息无效")?;
    if value.v!=1 || value.kind!="device_name" || !valid_name(&value.name) {return Err("名称消息无效".into())}
    Ok(value.name)
}
pub fn b64(bytes: &[u8]) -> String { STANDARD.encode(bytes) }
pub fn decode(value: &str) -> Result<Vec<u8>, String> { STANDARD.decode(value).map_err(|_| "非法 Base64".into()) }
pub fn fingerprint(bytes: &[u8]) -> String { Sha256::digest(bytes).iter().map(|v| format!("{v:02x}")).collect() }
pub fn random() -> Result<String, String> { let mut b = [0; 32]; getrandom::fill(&mut b).map_err(|_| "随机数不可用")?; Ok(b64(&b)) }
pub fn valid_name(name: &str) -> bool { !name.trim().is_empty() && name.len() <= 64 && !name.chars().any(char::is_control) }
pub fn public_key(value: &str) -> Result<Vec<u8>, String> {
    let key = decode(value)?;
    if key.len() != 91 { return Err("无效 P-256 公钥".into()); }
    VerifyingKey::from_public_key_der(&key).map_err(|_| "无效 P-256 公钥")?;
    Ok(key)
}
pub fn endpoint(value: &str) -> Result<(), String> {
    if value.starts_with("usb://") {return if value==USB_ENDPOINT {Ok(())}else{Err("USB 地址无效".into())}}
    if value.starts_with("bt://") {
        let mac=value.strip_prefix("bt://").and_then(|v|v.strip_suffix("/linkos")).ok_or("蓝牙地址无效")?;
        let parts=mac.split(':').collect::<Vec<_>>();
        if parts.len()!=6 || parts.iter().any(|v|v.len()!=2 || !v.bytes().all(|b|b.is_ascii_digit()||(b'A'..=b'F').contains(&b))) {return Err("蓝牙地址无效".into())}
        let bytes=parts.iter().map(|v|u8::from_str_radix(v,16).unwrap()).collect::<Vec<_>>();
        if bytes.iter().all(|v|*v==0) || bytes[0]&1!=0 {return Err("蓝牙地址无效".into())}return Ok(())
    }
    let addr = value.strip_prefix("wss://").and_then(|v| v.strip_suffix("/linkos"))
        .ok_or("只支持 wss://IPv4:port/linkos")?;
    let (ip, port) = addr.split_once(':').ok_or("无效地址")?;
    let ip: Ipv4Addr = ip.parse().map_err(|_| "需要 IPv4 地址")?;
    let port: u16 = port.parse().map_err(|_| "无效端口")?;
    if port == 0 || ip.is_unspecified() || ip.is_multicast() || ip.is_broadcast() || ip.is_link_local() { return Err("无效地址".into()); }
    Ok(())
}

pub const USB_ENDPOINT: &str = "usb://127.0.0.1:53319/linkos";
pub fn endpoint_kind(value:&str)->u8 {if value==USB_ENDPOINT{2}else if value.starts_with("bt://"){1}else{0}}
pub fn broadband(transport:&str)->bool {matches!(transport,"Wi-Fi"|"USB")}

#[derive(Clone, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct PairingQr {
    pub v: u8,
    pub name: String,
    pub server_id: String,
    pub endpoint: String,
    #[serde(default, skip_serializing_if = "String::is_empty", deserialize_with = "nonempty_alternate")]
    pub alternate_endpoint: String,
    pub token: String,
    pub expires: u64,
}
fn nonempty_alternate<'de, D: serde::Deserializer<'de>>(deserializer: D) -> Result<String, D::Error> {
    let value = String::deserialize(deserializer)?;
    if value.is_empty() { return Err(serde::de::Error::custom("备用地址不能为空")); }
    Ok(value)
}
impl PairingQr {
    pub fn validate(&self, now: u64) -> Result<(), String> {
        if self.v != 1 || !valid_name(&self.name) || self.server_id.len() != 64 || !self.server_id.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b)) {
            return Err("无效绑定二维码".into());
        }
        endpoint(&self.endpoint)?;
        if !self.alternate_endpoint.is_empty() {
            endpoint(&self.alternate_endpoint)?;
            if endpoint_kind(&self.endpoint) == endpoint_kind(&self.alternate_endpoint) { return Err("备用地址必须使用另一种通道".into()); }
        }
        if decode(&self.token)?.len() != 32 || self.expires <= now || self.expires > now + QR_TTL { return Err("二维码已过期或有效期无效".into()); }
        Ok(())
    }
}

#[derive(Serialize, Deserialize, Clone)]
#[serde(deny_unknown_fields)]
pub struct Auth {
    pub v: u8,
    pub mode: String,
    pub public_key: String,
    pub name: String,
    pub token: String,
    pub signature: String,
}
pub fn transcript(server_id: &str, challenge: &str, auth: &Auth) -> Vec<u8> {
    format!("LinkOS/auth/v1\n{}\n{}\n{}\n{}\n{}\n{}\n", server_id, challenge, auth.mode, auth.public_key, b64(auth.name.as_bytes()), auth.token).into_bytes()
}
pub fn verify(server_id: &str, challenge: &str, auth: &Auth) -> Result<String, String> {
    verify_mode(server_id, challenge, auth, false)
}
pub fn verify_mesh(server_id: &str, challenge: &str, auth: &Auth) -> Result<String, String> {
    if auth.mode != "mesh_resume" { return Err("无效中继认证".into()); }
    verify_mode(server_id, challenge, auth, true)
}
fn verify_mode(server_id: &str, challenge: &str, auth: &Auth, mesh: bool) -> Result<String, String> {
    let token_valid = match auth.mode.as_str() {
        "pair" => decode(&auth.token)?.len() == 32,
        "resume" => auth.token.is_empty(),
        "mesh_resume" => mesh && auth.token.is_empty(),
        _ => false,
    };
    if auth.v != 1 || !valid_name(&auth.name) || !token_valid {
        return Err("无效认证消息".into());
    }
    let key = public_key(&auth.public_key)?;
    let sig = Signature::from_der(&decode(&auth.signature)?).map_err(|_| "无效签名")?;
    VerifyingKey::from_public_key_der(&key).map_err(|_| "无效公钥")?
        .verify(&transcript(server_id, challenge, auth), &sig).map_err(|_| "签名验证失败")?;
    Ok(fingerprint(&key))
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn shared_dual_transport_qr_vectors() {
        let data: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/pairing-v1.json")).unwrap();
        for v in data["qr_vectors"].as_array().unwrap() {
            let result=serde_json::from_str::<PairingQr>(v["json"].as_str().unwrap()).map_err(|e|e.to_string()).and_then(|qr|qr.validate(v["now"].as_u64().unwrap()));
            assert_eq!(result.is_ok(),v["valid"].as_bool().unwrap(),"{}",v["name"]);
        }
    }
    #[test]
    fn shared_signature_vectors() {
        let data: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/pairing-v1.json")).unwrap();
        for v in data["auth_vectors"].as_array().unwrap() {
            let auth: Auth = serde_json::from_value(v["auth"].clone()).unwrap();
            let result = verify(v["server_id"].as_str().unwrap(), v["challenge"].as_str().unwrap(), &auth);
            assert_eq!(result.is_ok(), v["valid"].as_bool().unwrap(), "{}", v["name"]);
        }
    }
    #[test]
    fn qr_bounds_and_addresses() {
        let vectors:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/bluetooth-session-v1.json")).unwrap();
        for value in vectors["vectors"]["valid_endpoints"].as_array().unwrap() {assert!(endpoint(value.as_str().unwrap()).is_ok());}
        for value in vectors["vectors"]["invalid_endpoints"].as_array().unwrap() {assert!(endpoint(value.as_str().unwrap()).is_err());}
        let mut qr = PairingQr { v: 1, name: "我的电脑".into(), server_id: "a".repeat(64), endpoint: "wss://192.168.1.2:53317/linkos".into(), alternate_endpoint: String::new(), token: b64(&[0;32]), expires: 220 };
        assert!(qr.validate(100).is_ok());
        assert!(qr.validate(220).is_err());
        qr.expires = 221; assert!(qr.validate(100).is_err());
        for url in ["ws://192.168.1.2:5/linkos", "wss://host:5/linkos", "wss://u@192.168.1.2:5/linkos", "wss://192.168.1.2:5/linkos?q=1", "wss://0.0.0.0:5/linkos"] { assert!(endpoint(url).is_err()); }
    }
}
