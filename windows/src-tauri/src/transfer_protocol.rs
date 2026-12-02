use serde::{Deserialize, Serialize};
pub const CHUNK: usize = 65536;
pub const RESUME_MIN_BYTES: u64 = 64 * 1024 * 1024;
pub const RESUME_OFFER_HEADER: &str = "x-linkos-file-resume-offer";

#[derive(Clone, Copy, PartialEq, Eq)]
pub enum ResumeCapability { None, Legacy, PerTransfer }

fn is_false(value: &bool) -> bool { !*value }

fn present_resume<'de, D: serde::Deserializer<'de>>(deserializer: D) -> Result<bool, D::Error> {
    if bool::deserialize(deserializer)? {
        Ok(true)
    } else {
        Err(serde::de::Error::custom("resume must be true when present"))
    }
}
pub const WINDOW_BYTES: u64 = 16 * CHUNK as u64;
pub const ACK_BYTES: u64 = 4 * CHUNK as u64;
pub fn valid_ack(offset:u64,confirmed:u64,sent:u64,size:u64,window:bool)->bool {
    offset>confirmed && offset<=sent && if window {offset%CHUNK as u64==0 || offset==size} else {offset==sent}
}
pub const HEADER: usize = 40;
pub const MAX_FILE: u64 = 100_000_000_000;
pub const MAX_FILE_LABEL: &str = "100 GB";

#[derive(Clone, Debug, Serialize, Deserialize, PartialEq)]
#[serde(deny_unknown_fields)]
pub struct Content { pub purpose:String, pub mime:String }
fn present_content<'de,D:serde::Deserializer<'de>>(d:D)->Result<Option<Content>,D::Error>{Content::deserialize(d).map(Some)}
impl Content {
    pub fn valid(&self,size:u64)->bool {
        let media=matches!(self.mime.as_str(),"image/png"|"image/jpeg"|"image/webp"|"image/gif"|"image/bmp"|"video/mp4"|"video/webm"|"video/3gpp");
        match self.purpose.as_str() {
            "save"=>size<=MAX_FILE && (media || self.mime=="application/octet-stream"),
            "clipboard"=>size>0 && media && size<=if self.mime.starts_with("image/"){32*1024*1024}else{256*1024*1024},
            _=>false,
        }
    }
    pub fn for_name(name:&str,purpose:&str)->Self {
        let ext=name.rsplit('.').next().unwrap_or("").to_ascii_lowercase();
        let mime=match ext.as_str(){"png"=>"image/png","jpg"|"jpeg"=>"image/jpeg","webp"=>"image/webp","gif"=>"image/gif","bmp"=>"image/bmp","mp4"|"m4v"=>"video/mp4","webm"=>"video/webm","3gp"=>"video/3gpp",_=>"application/octet-stream"};
        Self{purpose:purpose.into(),mime:mime.into()}
    }
}

pub fn valid_id(id: &str) -> bool { id.len() == 32 && id.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b)) }
pub fn valid_name(name: &str) -> bool {
    if name.is_empty() || name.len() > 180 || name.trim() != name || name == "." || name == ".." || name.ends_with('.') || name.chars().any(|c| c.is_control() || "\\/:<>\"|?*".contains(c)) { return false; }
    let stem = name.split('.').next().unwrap_or("").to_ascii_uppercase();
    !["CON","PRN","AUX","NUL"].contains(&stem.as_str()) && !(stem.len() == 4 && (stem.starts_with("COM") || stem.starts_with("LPT")) && matches!(stem.as_bytes()[3], b'1'..=b'9'))
}
#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(tag = "type", deny_unknown_fields)]
pub enum Control {
    #[serde(rename="offer")] Offer { v: u8, id: String, name: String, size: u64, sha256: String, #[serde(default,skip_serializing_if="Option::is_none",deserialize_with="present_content")] content:Option<Content>,
        #[serde(default,skip_serializing_if="is_false",deserialize_with="present_resume")] resume: bool },
    #[serde(rename="resume_accept")] ResumeAccept { v:u8,id:String,offset:u64 },
    #[serde(rename="accept")] Accept { v: u8, id: String },
    #[serde(rename="reject")] Reject { v: u8, id: String },
    #[serde(rename="ack")] Ack { v: u8, id: String, offset: u64 },
    #[serde(rename="finish")] Finish { v: u8, id: String },
    #[serde(rename="complete")] Complete { v: u8, id: String },
    #[serde(rename="cancel")] Cancel { v: u8, id: String },
    #[serde(rename="error")] Error { v: u8, id: String, code: String },
}
impl Control {
    pub fn resume_requested(&self) -> bool { matches!(self, Self::Offer { resume: true, .. }) }
    pub fn content(&self)->Option<&Content>{match self{Self::Offer{content,..}=>content.as_ref(),_=>None}}
    pub fn id(&self) -> &str { match self { Self::Offer{id,..}|Self::ResumeAccept{id,..}|Self::Accept{id,..}|Self::Reject{id,..}|Self::Ack{id,..}|Self::Finish{id,..}|Self::Complete{id,..}|Self::Cancel{id,..}|Self::Error{id,..} => id } }
    pub fn validate(&self) -> Result<(), String> {
        let v = match self { Self::Offer{v,..}|Self::ResumeAccept{v,..}|Self::Accept{v,..}|Self::Reject{v,..}|Self::Ack{v,..}|Self::Finish{v,..}|Self::Complete{v,..}|Self::Cancel{v,..}|Self::Error{v,..} => v };
        if *v != 1 || !valid_id(self.id()) { return Err("文件协议版本或任务标识无效".into()); }
        match self {
            Self::Offer{name,size,sha256,content,..} if !valid_name(name) || *size > MAX_FILE || sha256.len()!=64 || !sha256.bytes().all(|b|b.is_ascii_digit()||(b'a'..=b'f').contains(&b)) || content.as_ref().is_some_and(|c|!c.valid(*size)) => Err("文件名称、大小、用途或校验值无效".into()),
            Self::Offer { size, content, resume: true, .. } if *size < RESUME_MIN_BYTES || content.is_some() => Err("此文件不支持续传".into()),
            Self::ResumeAccept{offset,..}|Self::Ack{offset,..} if *offset > MAX_FILE => Err("文件偏移无效".into()),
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
    #[test]
    fn shared_resume_offer_vectors() {
        let contract: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/transfer-v1.json")).unwrap();
        let vectors = &contract["resume_offer_vectors"];
        for (index, value) in vectors["valid"].as_array().unwrap().iter().enumerate() {
            let offer = Control::parse(value.as_str().unwrap()).unwrap();
            assert_eq!(offer.resume_requested(), index == 1);
            assert_eq!(Control::parse(&offer.text()).unwrap().resume_requested(), index == 1);
        }
        for value in vectors["invalid"].as_array().unwrap() {
            assert!(Control::parse(value.as_str().unwrap()).is_err(), "{value}");
        }
    }

    #[test]
    fn shared_file_size_limits() {
        let contract: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/transfer-v1.json")).unwrap();
        assert_eq!(contract["limits"]["file_bytes"].as_u64().unwrap(), MAX_FILE);
        let id = contract["vectors"]["id"].as_str().unwrap();
        let payload = b"x";
        for vector in contract["file_size_vectors"].as_array().unwrap() {
            let size = vector[0].as_u64().unwrap();
            let valid = vector[1].as_bool().unwrap();
            for content in [None, Some(Content::for_name("large.bin", "save"))] {
                let offer = Control::Offer {
                    resume:false, v: 1, id: id.into(), name: "large.bin".into(), size,
                    sha256: "0".repeat(64), content,
                };
                assert_eq!(Control::parse(&offer.text()).is_ok(), valid, "offer size {size}");
            }
            let ack = Control::Ack { v: 1, id: id.into(), offset: size };
            assert_eq!(Control::parse(&ack.text()).is_ok(), valid, "ACK offset {size}");
            if size == 0 {
                continue;
            }
            let offset = size - 1;
            if valid {
                let encoded = chunk(id, offset, payload).unwrap();
                assert_eq!(decode(&encoded).unwrap(), (id, offset, &payload[..]));
            } else {
                assert!(chunk(id, offset, payload).is_err());
                let mut forged = chunk(id, 0, payload).unwrap();
                forged[32..HEADER].copy_from_slice(&offset.to_be_bytes());
                assert!(decode(&forged).is_err());
            }
        }
    }

    #[test] fn shared_window_ack_vectors(){
        let j:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/transfer-v1.json")).unwrap();let w=&j["window"];
        assert_eq!(w["in_flight_bytes"].as_u64().unwrap(),WINDOW_BYTES);assert_eq!(w["ack_bytes"].as_u64().unwrap(),ACK_BYTES);
        for row in w["ack_vectors"].as_array().unwrap(){assert_eq!(valid_ack(row[3].as_u64().unwrap(),row[0].as_u64().unwrap(),row[1].as_u64().unwrap(),row[2].as_u64().unwrap(),row[4].as_bool().unwrap()),row[5].as_bool().unwrap(),"{row}");}
    }
    #[test] fn shared_content_vectors_and_legacy_encoding(){
        let j:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/transfer-v1.json")).unwrap();
        for v in j["media_vectors"]["valid"].as_array().unwrap(){assert!(Control::parse(v.as_str().unwrap()).is_ok(),"{v}")}
        for v in j["media_vectors"]["invalid"].as_array().unwrap(){assert!(Control::parse(v.as_str().unwrap()).is_err(),"{v}")}
        let text=Control::Offer{resume:false, v:1,id:"a".repeat(32),name:"file.txt".into(),size:0,sha256:"0".repeat(64),content:None}.text();assert!(!text.contains("content"));
    }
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
