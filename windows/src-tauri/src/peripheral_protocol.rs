use serde::{Deserialize, Serialize};
pub const HEADER: usize = 36;
pub const MAX_PAYLOAD: usize = 64000;
pub fn valid_id(id: &str) -> bool {
    id.len() == 32
        && id
            .bytes()
            .all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
}
pub fn random_id() -> String {
    let mut bytes = [0u8; 16];
    getrandom::fill(&mut bytes).expect("system random unavailable");
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}
pub fn handles(text: &str) -> bool {
    serde_json::from_str::<serde_json::Value>(text)
        .ok()
        .and_then(|v| {
            v.get("type")
                .and_then(|x| x.as_str())
                .map(|t| t.starts_with("peripheral_"))
        })
        .unwrap_or(false)
}
pub fn media(bytes: &[u8]) -> bool {
    bytes.starts_with(b"LPAV")
}
#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Entry {
    pub id: String,
    pub name: String,
    pub directory: bool,
    pub size: u64,
    pub mime: String,
    pub modified: u64,
}
pub struct Packet<'a> {
    pub kind: u8,
    pub id: String,
    pub sequence: u32,
    pub time_us: u64,
    pub payload: &'a [u8],
}
pub fn packet(bytes: &[u8]) -> Result<Packet<'_>, String> {
    if bytes.len() <= HEADER
        || bytes.len() > HEADER + MAX_PAYLOAD
        || !bytes.starts_with(b"LPAV\x01")
        || ![1, 2].contains(&bytes[5])
        || bytes[6..8] != [0, 0]
    {
        return Err("媒体帧格式错误".into());
    }
    let kind = bytes[5];
    let payload = &bytes[HEADER..];
    if kind == 2 && (payload.len() > 8192 || payload.len() % 2 != 0) {
        return Err("音频帧格式错误".into());
    }
    let sequence = u32::from_be_bytes(bytes[24..28].try_into().unwrap());
    let time_us = u64::from_be_bytes(bytes[28..36].try_into().unwrap());
    if sequence > i32::MAX as u32 || time_us > i64::MAX as u64 {
        return Err("媒体序号或时间错误".into());
    }
    Ok(Packet {
        kind,
        id: bytes[8..24].iter().map(|b| format!("{b:02x}")).collect(),
        sequence,
        time_us,
        payload,
    })
}
pub const LISTING_TEXT_BYTES:usize=65536;
