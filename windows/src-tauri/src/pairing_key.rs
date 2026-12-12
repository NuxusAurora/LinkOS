//! RFC 9382 SPAKE2-P256-SHA256-HKDF-HMAC. Five digit codes are never sent or hashed on the wire.
use crate::session_protocol::{self as protocol, PairingQr};
use p256::{AffinePoint, EncodedPoint, ProjectivePoint, Scalar};
use p256::elliptic_curve::{bigint::U256, ops::Reduce, ff::PrimeField, sec1::{FromEncodedPoint, ToEncodedPoint}};
use ring::{aead, hmac, pbkdf2};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use zeroize::Zeroizing;

pub const PORT: u16 = 53318;
pub const LIMIT: usize = 1024;
pub const ATTEMPTS: u8 = 5;
const M: &str = "02886e2f97ace46e55ba9dd7242579f2993b64e16ef3dcab95afd497333d8fa12f";
const N: &str = "03d8bbd6c639c62937b04d997f38c3770719c629d7014d49a24b4f98baa1292b49";
pub fn normalize(value:&str)->Result<String,String> {
    if value.len()>16 {return Err("密码格式无效".into());}
    let key=value.trim_matches(' ');
    if key.len()!=5 || !key.bytes().all(|c|c.is_ascii_digit()) {return Err("请输入电脑显示的 5 位配对码".into());}
    Ok(key.into())
}
pub fn generate()->Result<String,String> {
    // Rejection sampling, including 00000, without modulo bias.
    loop {let mut bytes=[0u8;4];getrandom::fill(&mut bytes).map_err(|_|"安全随机数不可用")?;
        let n=u32::from_le_bytes(bytes);if n<4_294_900_000 {return Ok(format!("{:05}",n%100_000));}
    }
}
pub fn display(key:&str)->String {key.into()}
fn hex(text:&str)->Vec<u8> {(0..text.len()).step_by(2).map(|i|u8::from_str_radix(&text[i..i+2],16).unwrap()).collect()}
fn point(bytes:&[u8])->Result<ProjectivePoint,String> {
    let encoded=EncodedPoint::from_bytes(bytes).map_err(|_|"无效曲线点")?;
    let p=Option::<AffinePoint>::from(AffinePoint::from_encoded_point(&encoded)).ok_or("无效曲线点")?;
    let p=ProjectivePoint::from(p);if p==ProjectivePoint::IDENTITY {return Err("曲线点为无穷远".into());} Ok(p)
}
fn wire_point(text:&str)->Result<ProjectivePoint,String> {
    let bytes=protocol::decode(text)?;
    if bytes.len()!=65 || bytes[0]!=4 {return Err("无效曲线点编码".into());}
    point(&bytes)
}
fn encoded(point:ProjectivePoint)->Vec<u8> {point.to_affine().to_encoded_point(false).as_bytes().to_vec()}
fn password(code:&str)->Result<Scalar,String> {
    let code=Zeroizing::new(normalize(code)?);let mut bytes=Zeroizing::new([0u8;40]);
    pbkdf2::derive(pbkdf2::PBKDF2_HMAC_SHA256,std::num::NonZeroU32::new(10_000).unwrap(),b"LinkOS/key/spake2/v1",code.as_bytes(),bytes.as_mut());
    // Reduce the 320-bit MHF output, as recommended by RFC 9382 section 3.2.
    let mut w=Scalar::ZERO;for byte in bytes.iter() {w=w*Scalar::from(256u64)+Scalar::from(*byte as u64);}
    if w==Scalar::ZERO {return Err("密码映射无效".into());} Ok(w)
}
fn random_scalar()->Result<Scalar,String> {
    loop {let bytes=protocol::decode(&protocol::random()?)?;let field=p256::FieldBytes::from_slice(&bytes);
        if let Some(n)=Option::<Scalar>::from(Scalar::from_repr(*field)) {if n!=Scalar::ZERO {return Ok(n);}}
    }
}
fn mac(key:&[u8],bytes:&[u8])->Vec<u8> {hmac::sign(&hmac::Key::new(hmac::HMAC_SHA256,key),bytes).as_ref().to_vec()}
fn schedule(a:&[u8],b:&[u8],pa:&[u8],pb:&[u8],z:&[u8],w:&[u8])->Keys {
    let mut tt=Zeroizing::new(Vec::new());
    for field in [a,b,pa,pb,z,w] {tt.extend_from_slice(&(field.len() as u64).to_le_bytes());tt.extend_from_slice(field);}
    let hash=Zeroizing::new(Sha256::digest(&*tt).to_vec());
    // RFC 5869 HKDF extract (nil salt), single-block expand to 32 bytes.
    let prk=Zeroizing::new(mac(&[0u8;32],&hash[16..]));
    let confirmations=Zeroizing::new(mac(&prk,b"ConfirmationKeys\x01"));
    let client_confirmation=Zeroizing::new(mac(&confirmations[..16],&tt));
    let server_confirmation=mac(&confirmations[16..],&tt);
    Keys {encryption:Zeroizing::new(hash[..16].to_vec()),client_key:Zeroizing::new(confirmations[..16].to_vec()),transcript:tt,client_confirmation,server_confirmation}
}
pub struct Keys {encryption:Zeroizing<Vec<u8>>,client_key:Zeroizing<Vec<u8>>,transcript:Zeroizing<Vec<u8>>,client_confirmation:Zeroizing<Vec<u8>>,pub server_confirmation:Vec<u8>}
#[derive(Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
struct Start {v:u8,r#type:String,nonce:String,element:String}
#[derive(Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
struct Finish {v:u8,r#type:String,nonce:String,proof:String}
#[derive(Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
struct Challenge {v:u8,r#type:String,nonce:String,element:String,proof:String}
#[derive(Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
struct Offer {v:u8,r#type:String,nonce:String,iv:String,sealed:String}
#[derive(Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
struct Probe {v:u8,r#type:String,nonce:String}
pub fn probe_reply(text:&str)->Option<String> {
    if text.len()>LIMIT {return None;}
    let r:Probe=serde_json::from_str(text).ok()?;
    if r.v!=1 || r.r#type!="key_probe" || protocol::decode(&r.nonce).ok()?.len()!=32 {return None;}
    serde_json::to_string(&Probe {v:1,r#type:"key_available".into(),nonce:r.nonce}).ok()
}
pub struct Exchange {pub nonce:String,pub request:String,pub challenge:String,keys:Keys}
pub fn message_nonce(text:&str)->Result<(bool,String),String> {
    if text.len()>LIMIT {return Err("查找消息过大".into());}
    if let Ok(r)=serde_json::from_str::<Start>(text) {if r.v==1 && r.r#type=="key_start" && protocol::decode(&r.nonce)?.len()==32 {wire_point(&r.element)?;return Ok((true,r.nonce));}}
    if let Ok(r)=serde_json::from_str::<Finish>(text) {if r.v==1 && r.r#type=="key_finish" && protocol::decode(&r.nonce)?.len()==32 && protocol::decode(&r.proof)?.len()==32 {return Ok((false,r.nonce));}}
    Err("无效配对码查找".into())
}
pub fn begin(code:&str,text:&str)->Result<Exchange,String> {
    message_nonce(text)?;let r:Start=serde_json::from_str(text).map_err(|_|"无效查找")?;
    begin_scalar(code,text,&r,random_scalar()?)
}
fn begin_scalar(code:&str,text:&str,r:&Start,y:Scalar)->Result<Exchange,String> {
    let w=password(code)?;let m=point(&hex(M))?;let n=point(&hex(N))?;
    let pa=wire_point(&r.element)?;let pb=ProjectivePoint::GENERATOR*y+n*w;let z=(pa-m*w)*y;
    if z==ProjectivePoint::IDENTITY {return Err("无效共享点".into());}
    let keys=schedule(format!("LinkOS/key/phone/v1\n{}",r.nonce).as_bytes(),b"LinkOS/key/computer/v1",&encoded(pa),&encoded(pb),&encoded(z),&w.to_bytes());
    let challenge=serde_json::to_string(&Challenge {v:1,r#type:"key_challenge".into(),nonce:r.nonce.clone(),element:protocol::b64(&encoded(pb)),proof:protocol::b64(&keys.server_confirmation)}).map_err(|_|"查找编码失败")?;
    Ok(Exchange {nonce:r.nonce.clone(),request:text.into(),challenge,keys})
}
impl Exchange {
    pub fn finish(&self,text:&str,qr:&PairingQr)->Result<String,String> {
        let r:Finish=serde_json::from_str(text).map_err(|_|"配对码确认无效")?;
        if r.v!=1 || r.r#type!="key_finish" || r.nonce!=self.nonce {return Err("配对码确认无效".into());}
        let proof=protocol::decode(&r.proof)?;
        hmac::verify(&hmac::Key::new(hmac::HMAC_SHA256,&self.keys.client_key),&self.keys.transcript,&proof).map_err(|_|"密码不匹配")?;
        let mut iv=[0u8;12];getrandom::fill(&mut iv).map_err(|_|"安全随机数不可用")?;
        self.seal(qr,iv)
    }
    fn seal(&self,qr:&PairingQr,iv:[u8;12])->Result<String,String> {
        let mut bytes=serde_json::to_vec(qr).map_err(|_|"绑定编码失败")?;
        let cipher=aead::LessSafeKey::new(aead::UnboundKey::new(&aead::AES_128_GCM,&self.keys.encryption).map_err(|_|"密钥无效")?);
        cipher.seal_in_place_append_tag(aead::Nonce::assume_unique_for_key(iv),aead::Aad::from(format!("LinkOS/key/offer/v1\n{}\n",self.nonce)),&mut bytes).map_err(|_|"绑定加密失败")?;
        serde_json::to_string(&Offer {v:1,r#type:"key_offer".into(),nonce:self.nonce.clone(),iv:protocol::b64(&iv),sealed:protocol::b64(&bytes)}).map_err(|_|"绑定编码失败".into())
    }
}
#[cfg(test)]
pub struct Client {code:String,nonce:String,x:Scalar,pa:ProjectivePoint}
#[cfg(test)]
impl Client {
    pub fn new(code:&str,nonce:&str)->Self {let x=random_scalar().unwrap();let w=password(code).unwrap();Self {code:code.into(),nonce:nonce.into(),x,pa:ProjectivePoint::GENERATOR*x+point(&hex(M)).unwrap()*w}}
    pub fn request(&self)->String {serde_json::to_string(&Start{v:1,r#type:"key_start".into(),nonce:self.nonce.clone(),element:protocol::b64(&encoded(self.pa))}).unwrap()}
    fn keys(&self,challenge:&str)->Keys {
        let r:Challenge=serde_json::from_str(challenge).unwrap();let w=password(&self.code).unwrap();let pb=wire_point(&r.element).unwrap();
        schedule(format!("LinkOS/key/phone/v1\n{}",self.nonce).as_bytes(),b"LinkOS/key/computer/v1",&encoded(self.pa),&encoded(pb),&encoded((pb-point(&hex(N)).unwrap()*w)*self.x),&w.to_bytes())
    }
    pub fn finish(&self,challenge:&str)->String {let k=self.keys(challenge);serde_json::to_string(&Finish{v:1,r#type:"key_finish".into(),nonce:self.nonce.clone(),proof:protocol::b64(&k.client_confirmation)}).unwrap()}
    pub fn open(&self,challenge:&str,text:&str)->PairingQr {
        let keys=self.keys(challenge);let r:Offer=serde_json::from_str(text).unwrap();assert_eq!(self.nonce,r.nonce);
        let iv: [u8;12]=protocol::decode(&r.iv).unwrap().try_into().unwrap();let mut bytes=protocol::decode(&r.sealed).unwrap();
        let cipher=aead::LessSafeKey::new(aead::UnboundKey::new(&aead::AES_128_GCM,&keys.encryption).unwrap());
        let qr=cipher.open_in_place(aead::Nonce::assume_unique_for_key(iv),aead::Aad::from(format!("LinkOS/key/offer/v1\n{}\n",self.nonce)),&mut bytes).unwrap();
        serde_json::from_slice(qr).unwrap()
    }
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rfc9382_vector() {
        let w=hex("2ee57912099d31560b3a44b1184b9b4866e904c49d12ac5042c97dca461b1a5f");
        let x=<Scalar as Reduce<U256>>::reduce_bytes(p256::FieldBytes::from_slice(&hex("43dd0fd7215bdcb482879fca3220c6a968e66d70b1356cac18bb26c84a78d729")));
        let y=<Scalar as Reduce<U256>>::reduce_bytes(p256::FieldBytes::from_slice(&hex("dcb60106f276b02606d8ef0a328c02e4b629f84f89786af5befb0bc75b6e66be")));
        let ws=<Scalar as Reduce<U256>>::reduce_bytes(p256::FieldBytes::from_slice(&w));
        let pa=ProjectivePoint::GENERATOR*x+point(&hex(M)).unwrap()*ws;let pb=ProjectivePoint::GENERATOR*y+point(&hex(N)).unwrap()*ws;
        let z=(pa-point(&hex(M)).unwrap()*ws)*y;
        assert_eq!(z,(pb-point(&hex(N)).unwrap()*ws)*x);
        let k=schedule(b"server",b"client",&encoded(pa),&encoded(pb),&encoded(z),&w);
        assert_eq!(&*k.encryption,&hex("0e0672dc86f8e45565d338b0540abe69"));
        assert_eq!(&*k.client_confirmation,&hex("58ad4aa88e0b60d5061eb6b5dd93e80d9c4f00d127c65b3b35b1b5281fee38f0"));
        assert_eq!(k.server_confirmation,hex("d3e2e547f1ae04f2dbdbf0fc4b79f8ecff2dff314b5d32fe9fcef2fb26dc459b"));
    }
    #[test]
    fn shared_five_digit_vector() {
        let data:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/pairing-v1.json")).unwrap();let v=&data["key_vector"];
        let r:Start=serde_json::from_str(v["start"].as_str().unwrap()).unwrap();
        let y=<Scalar as Reduce<U256>>::reduce_bytes(p256::FieldBytes::from_slice(&hex(v["y"].as_str().unwrap())));
        let exchange=begin_scalar("01234",v["start"].as_str().unwrap(),&r,y).unwrap();
        assert_eq!(exchange.challenge,v["challenge"].as_str().unwrap());
        let qr:PairingQr=serde_json::from_value(v["qr"].clone()).unwrap();
        assert_eq!(exchange.seal(&qr,[7;12]).unwrap(),v["offer"].as_str().unwrap());
        assert!(exchange.finish(v["finish"].as_str().unwrap(),&qr).is_ok());
        for input in ["1234","123456","12a45","１２３４５","12 34","01234\n"] {assert!(normalize(input).is_err());}
        assert_eq!(normalize(" 00000 ").unwrap(),"00000");
        let changed=v["finish"].as_str().unwrap().replace("key_finish","bad");
        assert!(exchange.finish(&changed,&qr).is_err());
    }
}

// Initiator for the existing five-digit exchange. No test-only decoding or unchecked wire fields.
pub(crate) struct Initiator {
    nonce: String,
    x: Scalar,
    w: Scalar,
    pa: ProjectivePoint,
}
pub(crate) struct Confirmed { nonce: String, keys: Keys }
impl Initiator {
    pub fn start(code: &str) -> Result<(Self, String), String> {
        let nonce = protocol::random()?;
        let x = random_scalar()?;
        let w = password(code)?;
        let pa = ProjectivePoint::GENERATOR * x + point(&hex(M))? * w;
        let request = serde_json::to_string(&Start {
            v:1, r#type:"key_start".into(), nonce:nonce.clone(), element:protocol::b64(&encoded(pa))
        }).map_err(|_|"配对请求失败")?;
        Ok((Self{nonce,x,w,pa},request))
    }
    pub fn confirm(self, text: &str) -> Result<(Confirmed, String), String> {
        let r: Challenge = serde_json::from_str(text).map_err(|_|"配对应答无效")?;
        if r.v!=1 || r.r#type!="key_challenge" || r.nonce!=self.nonce {return Err("配对应答不匹配".into())}
        let pb = wire_point(&r.element)?;
        let z = (pb - point(&hex(N))? * self.w) * self.x;
        if z==ProjectivePoint::IDENTITY {return Err("无效共享点".into())}
        let keys = schedule(format!("LinkOS/key/phone/v1\n{}",self.nonce).as_bytes(),b"LinkOS/key/computer/v1",
            &encoded(self.pa),&encoded(pb),&encoded(z),&self.w.to_bytes());
        if protocol::decode(&r.proof)? != keys.server_confirmation {return Err("配对码不正确，请重新输入".into())}
        let finish = serde_json::to_string(&Finish {
            v:1, r#type:"key_finish".into(), nonce:self.nonce.clone(), proof:protocol::b64(&keys.client_confirmation)
        }).map_err(|_|"配对确认失败")?;
        Ok((Confirmed{nonce:self.nonce,keys},finish))
    }
}
impl Confirmed {
    pub fn open(self, text:&str)->Result<PairingQr,String>{
        let r: Offer = serde_json::from_str(text).map_err(|_|"邀请无效")?;
        if r.v!=1 || r.r#type!="key_offer" || r.nonce!=self.nonce {return Err("邀请不匹配".into())}
        let iv: [u8;12]=protocol::decode(&r.iv)?.try_into().map_err(|_|"邀请无效")?;
        let mut bytes=protocol::decode(&r.sealed)?;
        let cipher=aead::LessSafeKey::new(aead::UnboundKey::new(&aead::AES_128_GCM,&self.keys.encryption).map_err(|_|"密钥无效")?);
        let qr=cipher.open_in_place(aead::Nonce::assume_unique_for_key(iv),aead::Aad::from(format!("LinkOS/key/offer/v1\n{}\n",self.nonce)),&mut bytes).map_err(|_|"邀请验证失败")?;
        serde_json::from_slice(qr).map_err(|_|"邀请无效".into())
    }
}
