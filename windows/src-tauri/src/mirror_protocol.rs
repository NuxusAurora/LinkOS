//! Capability-negotiated, bounded mirror control. Pure validation shared by IPC and the wire.
use serde::{Deserialize,Deserializer,de::{MapAccess,Visitor}};
use serde_json::{Value,json};
use std::collections::BTreeMap;

#[derive(Clone,Debug,PartialEq)]
pub struct Control {pub kind:String,pub id:String,pub binding:String,pub fields:BTreeMap<String,Value>}
impl Control {
    pub fn n(&self,key:&str)->i64 {self.fields.get(key).and_then(Value::as_i64).unwrap_or(0)}
    pub fn s(&self,key:&str)->&str {self.fields.get(key).and_then(Value::as_str).unwrap_or("")}
    pub fn b(&self,key:&str)->bool {self.fields.get(key).and_then(Value::as_bool).unwrap_or(false)}
    pub fn encode(&self)->String {let mut v=json!({"v":1,"type":self.kind,"id":self.id,"binding":self.binding});v.as_object_mut().unwrap().extend(self.fields.clone());v.to_string()}
}
struct Fields(BTreeMap<String,Value>);
impl<'de> Deserialize<'de> for Fields {
    fn deserialize<D:Deserializer<'de>>(d:D)->Result<Self,D::Error>{
        struct Flat;
        impl<'de> Visitor<'de> for Flat {
            type Value=Fields;
            fn expecting(&self,f:&mut std::fmt::Formatter)->std::fmt::Result{f.write_str("unique mirror fields")}
            fn visit_map<M:MapAccess<'de>>(self,mut m:M)->Result<Fields,M::Error>{let mut f=BTreeMap::new();while let Some((k,v))=m.next_entry::<String,Value>()?{if f.insert(k,v).is_some(){return Err(serde::de::Error::custom("duplicate field"))}}Ok(Fields(f))}
        }
        d.deserialize_map(Flat)
    }
}
pub fn valid_id(s:&str)->bool{s.len()==32&&s.bytes().all(|b|b.is_ascii_digit()||(b'a'..=b'f').contains(&b))}
pub fn handles(s:&str)->bool{serde_json::from_str::<Value>(s).ok().and_then(|v|v.get("type")?.as_str().map(|t|t.starts_with("mirror_"))).unwrap_or(false)}
pub fn make(kind:&str,id:&str,binding:&str,fields:Value)->Result<Control,String>{
    let mut v=json!({"v":1,"type":kind,"id":id,"binding":binding});
    v.as_object_mut().unwrap().extend(fields.as_object().ok_or("镜像字段无效")?.clone());parse(&v.to_string())
}
pub fn parse(text:&str)->Result<Control,String>{
    let invalid=||"镜像消息无效".to_string();if text.len()>4096{return Err(invalid())}
    let mut f=serde_json::from_str::<Fields>(text).map_err(|_|invalid())?.0;
    let string=|k:&str|f.get(k).and_then(Value::as_str).ok_or_else(invalid);
    let kind=string("type")?.to_owned();let id=string("id")?.to_owned();let binding=string("binding")?.to_owned();
    if f.get("v").and_then(Value::as_u64)!=Some(1)||!valid_id(&id)||!valid_id(&binding){return Err(invalid())}
    let extra:&[&str]=match kind.as_str(){
        "mirror_offer"=>&["control","audio"],
        "mirror_accept"|"mirror_stop"|"mirror_release"|"mirror_audio_join"=>&[],
        "mirror_geometry"=>&["generation","width","height"],
        "mirror_state"=>&["pointer","keyboard","content","phase","detail","editor"],
        "mirror_sound"=>&["phase","detail"],
        "mirror_result"=>&["sequence","ok","detail"],
        "mirror_share"=>&["transfer_id"],
        "mirror_deliver"=>&["transfer_id","mode","editor","batch"],
        "mirror_cancel_batch"=>&["batch"],
        "mirror_delivery_result"=>&["transfer_id","ok","detail","batch"],
        "mirror_batch"=>&["batch","transfer_ids"],
        "mirror_batch_result"=>&["batch","ok","detail"],
        "mirror_input"=>match string("op")? {
            "down"|"move"|"up"=>&["generation","sequence","op","x","y"],
            "scroll"=>&["generation","sequence","op","x","y","dx","dy"],
            "text"=>&["generation","sequence","op","text","editor"],
            "key"=>&["generation","sequence","op","key","editor"],
            "navigate"=>&["generation","sequence","op","key"],
            _=>return Err(invalid()),
        },
        _=>return Err(invalid()),
    };
    if f.len()!=extra.len()+4 || !extra.iter().all(|k|f.contains_key(*k)){return Err(invalid())}
    for key in extra {
        let v=&f[*key];let ok=match *key {
            "control"|"audio"|"pointer"|"keyboard"|"content"|"ok"=>v.is_boolean(),
            "generation"|"sequence"=>v.as_i64().is_some_and(|n|(1..=i32::MAX as i64).contains(&n)),
            "width"|"height"=>v.as_i64().is_some_and(|n|(1..=16384).contains(&n)),
            "editor"=>v.as_i64().is_some_and(|n|(0..=i32::MAX as i64).contains(&n)),
            "x"|"y"=>v.as_i64().is_some_and(|n|(0..=1_000_000).contains(&n)),
            "dx"|"dy"=>v.as_i64().is_some_and(|n|(-1_000_000..=1_000_000).contains(&n)),
            "text"=>v.as_str().is_some_and(|s|!s.is_empty()&&s.len()<=2048&&!s.contains('\0')),
            "detail"=>v.as_str().is_some_and(|s|s.len()<=256),
            "transfer_id"|"batch"=>v.as_str().is_some_and(valid_id),
            "transfer_ids"=>v.as_str().is_some_and(|s|{let ids:Vec<_>=s.split(',').collect();!ids.is_empty()&&ids.len()<=20&&ids.iter().all(|id|valid_id(id))&&ids.iter().collect::<std::collections::BTreeSet<_>>().len()==ids.len()}),
            _=>v.is_string(),
        };if !ok{return Err(invalid())}
    }
    for key in ["v","type","id","binding"]{f.remove(key);}
    let c=Control{kind,id,binding,fields:f};
    if c.kind=="mirror_input" {
        if ["text","key"].contains(&c.s("op")) && c.n("editor")==0{return Err(invalid())}
        match c.s("op"){
            "scroll" if c.n("dx")==0&&c.n("dy")==0=>return Err(invalid()),
            "key" if !["ArrowUp","ArrowDown","ArrowLeft","ArrowRight","Backspace","Delete","Enter","Tab","Home","End","selectAll","copy","cut"].contains(&c.s("key"))=>return Err(invalid()),
            "navigate" if !["back","home","recents"].contains(&c.s("key"))=>return Err(invalid()),_=>{}
        }
    }
    if c.kind=="mirror_state" && !["ready","stopped"].contains(&c.s("phase")){return Err(invalid())}
    if c.kind=="mirror_sound" && !["failed","stopped"].contains(&c.s("phase")){return Err(invalid())}
    if c.kind=="mirror_deliver" && !["content","share","save"].contains(&c.s("mode")){return Err(invalid())}
    if c.kind=="mirror_deliver" && ((c.s("mode")=="content") != (c.n("editor")>0)){return Err(invalid())}
    Ok(c)
}

#[derive(Clone,Debug,Deserialize,serde::Serialize)]#[serde(deny_unknown_fields)]
pub struct Input {
    pub id:String,pub generation:u32,pub op:String,
    #[serde(skip_serializing_if="Option::is_none")]pub x:Option<u32>,
    #[serde(skip_serializing_if="Option::is_none")]pub y:Option<u32>,
    #[serde(skip_serializing_if="Option::is_none")]pub dx:Option<i32>,
    #[serde(skip_serializing_if="Option::is_none")]pub dy:Option<i32>,
    #[serde(skip_serializing_if="Option::is_none")]pub text:Option<String>,
    #[serde(skip_serializing_if="Option::is_none")]pub key:Option<String>,
    #[serde(skip_serializing_if="Option::is_none")]pub editor:Option<u32>,
}

#[cfg(test)]mod tests {
    #[test]fn shared_vectors(){let v:serde_json::Value=serde_json::from_str(include_str!("../../../protocol/mirror-control-v1.json")).unwrap();for case in v["vectors"].as_array().unwrap(){let text=case["text"].as_str().unwrap();assert_eq!(super::parse(text).is_ok(),case["valid"].as_bool().unwrap(),"{text}");}}
}
