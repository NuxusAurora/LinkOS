//! Public discovery metadata only. Never use this packet to authorize a peer.
pub const COMPANY_ID: u16 = 0xffff;
pub const MAX_NAME_BYTES: usize = 12;

#[cfg(test)]
#[derive(Debug, PartialEq)]
pub struct Advertisement {
    pub os: u8,
    pub id: [u8; 8],
    pub name: String,
}

pub fn validate_name(name: &str) -> Result<(), String> {
    if name.trim().is_empty() { return Err("请输入公开设备名称".into()); }
    if name.len() > MAX_NAME_BYTES { return Err("名称最多 12 个 UTF-8 字节（通常为 12 个英文或 4 个汉字）".into()); }
    if name.chars().any(char::is_control) { return Err("名称不能包含控制字符".into()); }
    Ok(())
}

pub fn encode(os: u8, id: [u8; 8], name: &str) -> Result<Vec<u8>, String> {
    validate_name(name)?;
    if ![0, 10, 11].contains(&os) { return Err("未知 Windows 类型".into()); }
    let mut bytes = vec![0x4c, 0x4b, 1, os];
    bytes.extend_from_slice(&id);
    bytes.extend_from_slice(name.as_bytes());
    Ok(bytes)
}

#[cfg(test)]
fn decode(bytes: &[u8]) -> Option<Advertisement> {
    if !(13..=24).contains(&bytes.len()) || bytes[..3] != [0x4c, 0x4b, 1] || ![0, 10, 11].contains(&bytes[3]) { return None; }
    let name = std::str::from_utf8(&bytes[12..]).ok()?;
    validate_name(name).ok()?;
    Some(Advertisement { os: bytes[3], id: bytes[4..12].try_into().ok()?, name: name.into() })
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn shared_wire_vectors() {
        let spec: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/discovery-v1.json")).unwrap();
        for v in spec["vectors"].as_array().unwrap() {
            let hex = v["hex"].as_str().unwrap();
            let bytes: Vec<_> = (0..hex.len()).step_by(2).map(|i| u8::from_str_radix(&hex[i..i + 2], 16).unwrap()).collect();
            let actual = decode(&bytes);
            assert_eq!(actual.is_some(), v["valid"].as_bool().unwrap(), "{}", v["name"]);
            if let Some(a) = actual {
                assert_eq!(a.name, v["device_name"].as_str().unwrap());
                assert_eq!(a.os as u64, v["os"].as_u64().unwrap());
                assert_eq!(a.id.map(|b| format!("{b:02x}")).join(""), v["id"].as_str().unwrap());
                assert_eq!(encode(a.os, a.id, &a.name).unwrap(), bytes);
            }
        }
    }
    #[test]
    fn validates_name_without_silently_truncating_utf8() {
        assert!(encode(11, [0; 8], "我的电脑").is_ok());
        assert!(encode(11, [0; 8], "我的电脑呀").is_err());
        assert!(encode(11, [0; 8], "   ").is_err());
        assert!(encode(11, [0; 8], "pc\0").is_err());
    }
}
