//! Timestamped PCM, isolated from legacy headphone framing and the AVC reassembler.
pub const HEADER:usize=56;
pub const MAX_PCM:usize=7680;
pub struct Packet<'a>{pub id:String,pub binding:String,pub generation:u32,pub sequence:u32,pub time_us:u64,pub pcm:&'a[u8]}
pub fn packet(bytes:&[u8])->Result<Packet<'_>,String>{
    if !(HEADER+4..=HEADER+MAX_PCM).contains(&bytes.len()) || (bytes.len()-HEADER)%4!=0 || &bytes[..8]!=b"LPSA\x01\x02\0\0" {return Err("投屏音频帧无效".into())}
    let id=bytes[8..24].iter().map(|b|format!("{b:02x}")).collect();let binding=bytes[24..40].iter().map(|b|format!("{b:02x}")).collect();
    let generation=u32::from_be_bytes(bytes[40..44].try_into().unwrap());let sequence=u32::from_be_bytes(bytes[44..48].try_into().unwrap());let time_us=u64::from_be_bytes(bytes[48..56].try_into().unwrap());
    if generation==0 || generation>i32::MAX as u32 || sequence>i32::MAX as u32 || time_us>9_007_199_254_740_991{return Err("投屏音频序号或时间无效".into())}
    Ok(Packet{id,binding,generation,sequence,time_us,pcm:&bytes[56..]})
}
#[cfg(test)]mod tests {
    #[test]fn shared_vectors(){let doc:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/mirror-audio-v1.json")).unwrap();for v in doc["vectors"].as_array().unwrap(){let hex=v["hex"].as_str().unwrap();let bytes:Vec<u8>=hex.as_bytes().chunks(2).map(|p|u8::from_str_radix(std::str::from_utf8(p).unwrap(),16).unwrap()).collect();assert_eq!(super::packet(&bytes).is_ok(),v["valid"].as_bool().unwrap(),"{hex}");}}
}
