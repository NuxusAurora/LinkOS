//! Local receipt metadata only. No UI, network, trust grants or image decoding.
use serde::{Deserialize,Serialize};
use sha2::{Digest,Sha256};
use std::io::Read;
use std::{collections::BTreeSet,path::{Path,PathBuf},time::UNIX_EPOCH};
const MAX_ROWS:usize=10_000;
const MAX_BYTES:u64=16*1024*1024;
#[derive(Clone,Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Entry {
    pub id:String,pub device_id:String,pub device_name:String,pub name:String,
    pub size:u64,pub location:PathBuf,pub received_at:u64,
}

#[cfg(test)]
mod tests {
    use super::*;
    fn fixture()->(PathBuf,PathBuf){let dir=std::env::temp_dir().join(format!("linkos-history-{}",crate::peripheral_protocol::random_id()));let inbox=dir.join("inbox");std::fs::create_dir_all(&inbox).unwrap();(dir,inbox)}
    #[test]fn upgrade_imports_only_direct_files_and_reopens_without_duplicates(){
        let(dir,inbox)=fixture();std::fs::write(inbox.join("old.txt"),b"old").unwrap();std::fs::write(inbox.join(".linkos-a.partial"),b"partial").unwrap();std::fs::create_dir(inbox.join("nested")).unwrap();std::fs::write(inbox.join("nested/skip.txt"),b"skip").unwrap();
        let path=dir.join("received-history.json");let mut store=Store::new(path.clone());store.load(&inbox);assert!(store.error().is_none());assert_eq!(store.entries().len(),1);assert_eq!(store.entries()[0].name,"old.txt");assert_eq!(store.entries()[0].device_id,"");
        let id=store.entries()[0].id.clone();drop(store);let mut reopened=Store::new(path);reopened.load(&inbox);assert_eq!(reopened.entries().len(),1);assert_eq!(reopened.entries()[0].id,id);assert_eq!(std::fs::read(inbox.join("old.txt")).unwrap(),b"old");
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]fn records_survive_missing_files_new_folders_and_two_devices(){
        let(dir,inbox)=fixture();let path=dir.join("history.json");let mut store=Store::new(path.clone());store.load(&inbox);
        for (n,device) in [(1,"a"),(2,"b")] {let e=Entry{id:"c".repeat(32),device_id:device.repeat(64),device_name:device.into(),name:format!("{n}.txt"),size:3,location:inbox.join(format!("{n}.txt")),received_at:n};store.remember(e.clone()).unwrap();store.remember(e).unwrap();}
        drop(store);let another=dir.join("new");std::fs::create_dir(&another).unwrap();let mut reopened=Store::new(path);reopened.load(&another);assert_eq!(reopened.entries().len(),2);assert!(reopened.entries().iter().all(|e|e.location.starts_with(&inbox)));
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]fn filesystem_names_longer_than_wire_offer_limit_are_preserved(){
        let(dir,inbox)=fixture();let name=format!("{}.txt","a".repeat(200));std::fs::write(inbox.join(&name),b"long").unwrap();let mut store=Store::new(dir.join("history.json"));store.load(&inbox);assert!(store.error().is_none());assert_eq!(store.entries()[0].name,name);std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]fn corrupt_or_invalid_stores_are_never_overwritten(){
        let(dir,inbox)=fixture();let path=dir.join("history.json");std::fs::write(&path,b"{broken").unwrap();let mut store=Store::new(path.clone());store.load(&inbox);assert!(store.error().is_some());
        let entry=Entry{id:"a".repeat(32),device_id:"b".repeat(64),device_name:"phone".into(),name:"file.txt".into(),size:0,location:inbox.join("file.txt"),received_at:1};assert!(store.remember(entry).is_err());assert_eq!(std::fs::read(&path).unwrap(),b"{broken");
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]fn write_failure_retains_in_memory_receipt_and_source(){
        let(dir,inbox)=fixture();let path=dir.join("history.json");let mut store=Store::new(path.clone());store.load(&inbox);std::fs::remove_file(&path).unwrap();std::fs::create_dir(&path).unwrap();
        let file=inbox.join("file.txt");std::fs::write(&file,b"keep").unwrap();let entry=Entry{id:"a".repeat(32),device_id:"b".repeat(64),device_name:"phone".into(),name:"file.txt".into(),size:4,location:file.clone(),received_at:1};assert!(store.remember(entry).is_err());assert_eq!(store.entries().len(),1);assert_eq!(std::fs::read(file).unwrap(),b"keep");
        std::fs::remove_dir_all(dir).unwrap();
    }
}
#[derive(Serialize,Deserialize)]
#[serde(deny_unknown_fields)]
struct Document {version:u8,entries:Vec<Entry>}
pub struct Store {path:PathBuf,entries:Vec<Entry>,loaded:bool,error:Option<String>}
fn hex(s:&str,n:usize)->bool{s.len()==n&&s.bytes().all(|b|b.is_ascii_hexdigit()&&!b.is_ascii_uppercase())}
fn local_name(name:&str)->bool{!name.is_empty()&&name.len()<=1024&&!name.chars().any(|c|c.is_control()||['/','\\',':'].contains(&c))&&name!="."&&name!=".."}
fn valid(e:&Entry)->bool {
    hex(&e.id,32)&&(e.device_id.is_empty()||hex(&e.device_id,64))&&e.device_name.len()<=512&&
    local_name(&e.name)&&e.location.is_absolute()&&e.location.as_os_str().len()<=4096&&
    e.location.file_name().and_then(|s|s.to_str())==Some(e.name.as_str())&&e.received_at<=std::time::SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_millis() as u64+86_400_000&&e.size<=crate::transfer_protocol::MAX_FILE
}
impl Store {
    pub fn new(path:PathBuf)->Self{Self{path,entries:vec![],loaded:false,error:None}}
    pub fn entries(&self)->&[Entry]{&self.entries}
    pub fn error(&self)->Option<String>{self.error.clone()}
    pub fn load(&mut self,folder:&Path){
        if self.loaded{return}self.loaded=true;
        if let Err(e)=self.read_or_import(folder){self.error=Some(e)}
    }
    fn read_or_import(&mut self,folder:&Path)->Result<(),String>{
        crate::runtime_config::reject_links(&self.path).map_err(|_|"收件历史路径不可用")?;
        if self.path.try_exists().map_err(|_|"收件历史无法读取")? {
            if std::fs::metadata(&self.path).map_err(|_|"收件历史无法读取")?.len()>MAX_BYTES{return Err("收件历史过大，请保留数据后处理".into())}
            let mut bytes=Vec::new();std::fs::File::open(&self.path).map_err(|_|"收件历史无法读取")?.take(MAX_BYTES+1).read_to_end(&mut bytes).map_err(|_|"收件历史无法读取")?;if bytes.len() as u64>MAX_BYTES{return Err("收件历史过大".into())}
            let data:Document=serde_json::from_slice(&bytes).map_err(|_|"收件历史损坏，请保留数据后处理")?;
            if data.version!=1||data.entries.len()>MAX_ROWS||data.entries.iter().any(|e|!valid(e)){return Err("收件历史格式无效，请保留数据后处理".into())}
            let mut keys=BTreeSet::new();
            if data.entries.iter().any(|e|!keys.insert((e.device_id.clone(),e.id.clone()))){return Err("收件历史存在重复记录，请保留数据后处理".into())}
            self.entries=data.entries;return Ok(())
        }
        if !folder.is_absolute(){return Err("原收件目录无效".into())}
        // First upgrade only: recover the actual files already in the configured
        // inbox. Their sender is unknown; never infer a trusted device identity.
        if folder.exists(){
            crate::runtime_config::reject_links(folder).map_err(|_|"原收件目录无法补录")?;
            let mut scanned=0;
            for child in std::fs::read_dir(folder).map_err(|_|"原收件目录无法读取")? {
                scanned+=1;if scanned>MAX_ROWS{return Err("原收件目录文件过多，历史补录未保存".into())}
                let child=child.map_err(|_|"原收件目录无法读取")?;let path=child.path();
                let Some(name)=path.file_name().and_then(|n|n.to_str())else{continue};
                if name.starts_with('.')||!local_name(name)||crate::runtime_config::reject_links(&path).is_err(){continue}
                let meta=std::fs::symlink_metadata(&path).map_err(|_|"原收件文件无法读取")?;
                use std::os::windows::fs::MetadataExt;
                if !meta.is_file()||meta.file_attributes()&(0x2|0x4|0x400)!=0||meta.len()>crate::transfer_protocol::MAX_FILE{continue}
                let at=meta.modified().ok().and_then(|t|t.duration_since(UNIX_EPOCH).ok()).map(|d|d.as_millis() as u64).unwrap_or(0).min(std::time::SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or_default().as_millis() as u64);
                let digest=format!("{:x}",Sha256::digest(path.to_string_lossy().as_bytes()));
                self.entries.push(Entry{id:digest[..32].into(),device_id:String::new(),device_name:"来源未记录".into(),name:name.into(),size:meta.len(),location:path,received_at:at});
            }
        }
        self.save()
    }
    fn save(&self)->Result<(),String>{
        if let Some(parent)=self.path.parent(){std::fs::create_dir_all(parent).map_err(|_|"无法创建收件历史目录")?;}
        crate::runtime_config::reject_links(&self.path).map_err(|_|"收件历史路径不可用")?;
        crate::runtime_config::reject_links(&self.path.with_extension("pending")).map_err(|_|"收件历史暂存路径不可用")?;
        let data=serde_json::to_vec(&Document{version:1,entries:self.entries.clone()}).map_err(|_|"收件历史编码失败")?;
        if data.len() as u64>MAX_BYTES{return Err("收件历史已达容量上限".into())}
        crate::trust::atomic_write(&self.path,&data).map_err(|_|"收件已保存，但历史写入失败".into())
    }
    pub fn remember(&mut self,entry:Entry)->Result<(),String>{
        if !self.loaded {self.load(entry.location.parent().ok_or("收件目录无效")?);}
        if let Some(error)=&self.error{return Err(error.clone())}
        if !valid(&entry){return Err("收件历史字段无效".into())}
        if let Some(index)=self.entries.iter().position(|e|e.device_id==entry.device_id&&e.id==entry.id){self.entries[index]=entry;}
        else {
            // A lazy first load may have imported this just-committed file.
            self.entries.retain(|e|!(e.device_id.is_empty()&&e.location==entry.location));
            if self.entries.len()>=MAX_ROWS{return Err("收件历史已达一万条上限".into())}
            self.entries.push(entry);
        }
        let result=self.save();if let Err(e)=&result{self.error=Some(e.clone())}result
    }
}
