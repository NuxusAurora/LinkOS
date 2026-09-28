use serde::{Deserialize, Serialize};
pub const CHUNK: usize = 65536;
pub const HEADER: usize = 40;
pub const MAX_FILE: u64 = 2 * 1024 * 1024 * 1024;

pub fn valid_id(id: &str) -> bool { id.len() == 32 && id.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b)) }
pub fn valid_name(name: &str) -> bool {
    if name.is_empty() || name.len() > 180 || name.trim() != name || name == "." || name == ".." || name.ends_with('.') || name.chars().any(|c| c.is_control() || "\\/:<>\"|?*".contains(c)) { return false; }
    let stem = name.split('.').next().unwrap_or("").to_ascii_uppercase();
    !["CON","PRN","AUX","NUL"].contains(&stem.as_str()) && !(stem.len() == 4 && (stem.starts_with("COM") || stem.starts_with("LPT")) && matches!(stem.as_bytes()[3], b'1'..=b'9'))
}
#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(tag = "type", deny_unknown_fields)]
pub enum Control {
    #[serde(rename="offer")] Offer { v: u8, id: String, name: String, size: u64, sha256: String },
    #[serde(rename="accept")] Accept { v: u8, id: String },
    #[serde(rename="reject")] Reject { v: u8, id: String },
    #[serde(rename="ack")] Ack { v: u8, id: String, offset: u64 },
    #[serde(rename="finish")] Finish { v: u8, id: String },
    #[serde(rename="complete")] Complete { v: u8, id: String },
    #[serde(rename="cancel")] Cancel { v: u8, id: String },
    #[serde(rename="error")] Error { v: u8, id: String, code: String },
}
impl Control {
    pub fn id(&self) -> &str { match self { Self::Offer{id,..}|Self::Accept{id,..}|Self::Reject{id,..}|Self::Ack{id,..}|Self::Finish{id,..}|Self::Complete{id,..}|Self::Cancel{id,..}|Self::Error{id,..} => id } }
    pub fn validate(&self) -> Result<(), String> {
        let v = match self { Self::Offer{v,..}|Self::Accept{v,..}|Self::Reject{v,..}|Self::Ack{v,..}|Self::Finish{v,..}|Self::Complete{v,..}|Self::Cancel{v,..}|Self::Error{v,..} => v };
        if *v != 1 || !valid_id(self.id()) { return Err("文件协议版本或任务标识无效".into()); }
        match self {
            Self::Offer{name,size,sha256,..} if !valid_name(name) || *size > MAX_FILE || sha256.len()!=64 || !sha256.bytes().all(|b|b.is_ascii_digit()||(b'a'..=b'f').contains(&b)) => Err("文件名称、大小或校验值无效".into()),
            Self::Ack{offset,..} if *offset > MAX_FILE => Err("文件偏移无效".into()),
            Self::Error{code,..} if !["busy","invalid","storage","checksum","timeout","source","disconnected"].contains(&code.as_str()) => Err("错误代码无效".into()),
            _ => Ok(())
        }
    }
    pub fn parse(text: &str) -> Result<Self,String> {
        if text.len() > 4096 { return Err("文件消息过大".into()); }
        let value: Self = serde_json::from_str(text).map_err(|_| "文件消息格式无效")?; value.validate()?; Ok(value)
    }
    pub fn text(&self) -> String { serde_json::to_string(self).expect("control serializable") }
}
pub fn chunk(id: &str, offset: u64, payload: &[u8]) -> Result<Vec<u8>,String> {
    if !valid_id(id) || payload.is_empty() || payload.len() > CHUNK || offset.checked_add(payload.len() as u64).is_none_or(|end| end > MAX_FILE) { return Err("文件分块无效".into()); }
    let mut data = Vec::with_capacity(HEADER+payload.len()); data.extend_from_slice(id.as_bytes()); data.extend_from_slice(&offset.to_be_bytes()); data.extend_from_slice(payload); Ok(data)
}
pub fn decode(data: &[u8]) -> Result<(&str,u64,&[u8]),String> {
    if data.len() <= HEADER || data.len() > HEADER+CHUNK { return Err("文件分块大小无效".into()); }
    let id = std::str::from_utf8(&data[..32]).map_err(|_| "文件标识无效")?;
    let offset = u64::from_be_bytes(data[32..40].try_into().unwrap());
    if !valid_id(id) || offset.checked_add((data.len()-HEADER) as u64).is_none_or(|end| end > MAX_FILE) { return Err("文件分块偏移无效".into()); }
    Ok((id,offset,&data[HEADER..]))
}

#[cfg(test)] mod tests {
    use super::*;
    #[test] fn shared_vectors_and_malicious_inputs() {
        let json: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/transfer-v1.json")).unwrap(); let v=&json["vectors"];
        for n in v["valid_names"].as_array().unwrap() { assert!(valid_name(n.as_str().unwrap())); }
        for n in v["invalid_names"].as_array().unwrap() { assert!(!valid_name(n.as_str().unwrap())); }
        let bytes=chunk(v["id"].as_str().unwrap(),5,b"LOS").unwrap();
        assert_eq!(bytes.iter().map(|b|format!("{b:02x}")).collect::<String>(),v["chunk_hex"].as_str().unwrap());
        let (id,offset,payload)=decode(&bytes).unwrap(); assert_eq!(id,v["id"].as_str().unwrap());assert_eq!(offset,5);assert_eq!(payload,b"LOS");
        assert!(decode(&bytes[..40]).is_err()); assert!(chunk(id,MAX_FILE,b"x").is_err());
        assert!(Control::parse(&format!("{{\"v\":1,\"type\":\"ack\",\"id\":\"{id}\",\"offset\":-1}}")).is_err());
        assert!(Control::parse(&format!("{{\"v\":1,\"v\":1,\"type\":\"accept\",\"id\":\"{id}\"}}")).is_err());
        assert!(Control::parse(&format!("{{\"v\":1,\"type\":\"accept\",\"id\":\"{id}\",\"extra\":1}}")).is_err());
    }
}
