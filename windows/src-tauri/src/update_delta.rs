//! Pure package reconstruction. Never mutates an installed program or launches an installer.
use std::io::{Cursor,Read};
use serde::Deserialize;
use sha2::{Digest,Sha256};
pub const MAX:u64=350*1024*1024;
#[derive(Debug,Deserialize)]#[serde(deny_unknown_fields)]
pub struct Offer{pub format:String,pub base_version:String,pub target_version:String,pub base_size:u64,pub base_sha256:String,pub target_size:u64,pub target_sha256:String,pub patch_size:u64,pub patch_sha256:String}
pub fn version(value:&str)->bool {let parts:Vec<_>=value.split('.').collect();parts.len()==3 && parts.iter().all(|s|!s.is_empty() && s.bytes().all(|c|c.is_ascii_digit()) && s.parse::<u64>().is_ok())}
pub fn sha(bytes:&[u8])->String{format!("{:x}",Sha256::digest(bytes))}
impl Offer{
    pub fn valid(&self)->bool{
        self.format=="linkos-copy-v1" && version(&self.base_version) && version(&self.target_version)
        && [self.base_size,self.target_size,self.patch_size].iter().all(|s|*s>0 && *s<=MAX)
        && [&self.base_sha256,&self.target_sha256,&self.patch_sha256].iter().all(|s|s.len()==64 && s.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b)))
    }
}
fn exact<const N:usize>(input:&mut impl Read)->Result<[u8;N],String>{let mut value=[0;N];input.read_exact(&mut value).map_err(|_|"差分包不完整")?;Ok(value)}
pub fn apply(base:&[u8],patch:&[u8],offer:&Offer)->Result<Vec<u8>,String>{
    if !offer.valid() || base.len() as u64!=offer.base_size || patch.len() as u64!=offer.patch_size || sha(base)!=offer.base_sha256 || sha(patch)!=offer.patch_sha256{return Err("差分包或原安装包不匹配".into())}
    let mut input=flate2::bufread::GzDecoder::new(Cursor::new(patch));
    if exact::<8>(&mut input)?!=*b"LINKOSD1" || u64::from_le_bytes(exact::<8>(&mut input)?)!=offer.target_size || hex(&exact::<32>(&mut input)?)!=offer.base_sha256 || hex(&exact::<32>(&mut input)?)!=offer.target_sha256{return Err("差分包头无效".into())}
    let mut output=Vec::with_capacity(offer.target_size as usize);let mut operations=0;
    loop{
        let op=exact::<1>(&mut input)?[0];if op==255{break}operations+=1;if operations>131072{return Err("差分操作过多".into())}
        let offset=if op==0{u64::from_le_bytes(exact::<8>(&mut input)?)}else{0};
        if op>1{return Err("差分操作无效".into())}
        let length=u32::from_le_bytes(exact::<4>(&mut input)?) as u64;
        if length==0 || length>offer.target_size-output.len() as u64{return Err("差分输出越界".into())}
        if op==0{
            if offset>offer.base_size || length>offer.base_size-offset{return Err("差分来源越界".into())}
            output.extend_from_slice(&base[offset as usize..(offset+length) as usize]);
        }else{let at=output.len();output.resize(at+length as usize,0);input.read_exact(&mut output[at..]).map_err(|_|"差分内容不完整")?;}
    }
    let mut tail=[0];if output.len() as u64!=offer.target_size || input.read(&mut tail).map_err(|_|"差分内容无效")?!=0 || input.into_inner().position()!=patch.len() as u64 || sha(&output)!=offer.target_sha256{return Err("差分重建校验失败".into())}
    Ok(output)
}
fn hex(bytes:&[u8])->String{bytes.iter().map(|b|format!("{b:02x}")).collect()}
#[cfg(test)]mod tests{
 use super::*;use base64::{Engine,engine::general_purpose::STANDARD};
 #[test]fn python_vector_wrong_base_and_truncated_gzip(){
  let v:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/package-delta-v1.json")).unwrap();let v=&v["vectors"][0];
  let mut offer:Offer=serde_json::from_value(v["metadata"].clone()).unwrap();let base:Vec<u8>=(0..16384).map(|i|((i*73+19)%256) as u8).collect();let patch=STANDARD.decode(v["patch_base64"].as_str().unwrap()).unwrap();
  let expected=[&base[..8000],b"LinkOS delta",&base[8000..]].concat();assert_eq!(apply(&base,&patch,&offer).unwrap(),expected);
  assert!(apply(b"wrong",&patch,&offer).is_err());offer.target_size=MAX+1;assert!(apply(&base,&patch,&offer).is_err());offer.target_size=expected.len() as u64;
  let patch=&patch[..patch.len()-4];offer.patch_sha256=sha(patch);offer.patch_size=patch.len() as u64;assert!(apply(&base,patch,&offer).is_err());
 }
 #[test]#[ignore="requires final release and exact base installer"]fn signed_candidate_delta_round_trip(){
  let Ok(root)=std::env::var("LINKOS_DELTA_CANDIDATE") else{return};let root=std::path::Path::new(&root);let offer:Offer=serde_json::from_slice(&std::fs::read(root.join("windows-delta.json")).unwrap()).unwrap();
  let base=std::fs::read(std::env::var("LINKOS_DELTA_BASE").unwrap()).unwrap();let patch=std::fs::read(root.join(format!("windows-from-{}.ldp",offer.base_version))).unwrap();let target=std::fs::read(root.join(std::env::var("LINKOS_DELTA_TARGET_NAME").unwrap())).unwrap();assert_eq!(apply(&base,&patch,&offer).unwrap(),target);
 }
}
