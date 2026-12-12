//! Immutable startup policy. No queue, UI or business-state dependencies.
use std::{path::{Path, PathBuf}, fs::{self, File, OpenOptions}};

#[derive(Clone, Debug, Default)]
pub struct RuntimeConfig { pub instance: Option<String>, pub root: Option<PathBuf> }

impl RuntimeConfig {
    pub fn parse(args: impl IntoIterator<Item=String>, local: &Path) -> Result<Self,String> {
        let args:Vec<_>=args.into_iter().collect();
        if args.is_empty() { return Ok(Self::default()); }
        if args.len()!=2 || args[0]!="--test-instance" {return Err("用法：linkos.exe [--test-instance <id>]".into());}
        let id=&args[1];
        let reserved=["con","prn","aux","nul","com1","com2","com3","com4","com5","com6","com7","com8","com9","lpt1","lpt2","lpt3","lpt4","lpt5","lpt6","lpt7","lpt8","lpt9"];
        if id.is_empty() || id.len()>32 || !id.bytes().all(|c|c.is_ascii_lowercase() || c.is_ascii_digit() || c==b'-') || reserved.contains(&id.as_str()) {
            return Err("测试实例 ID 需要 1–32 位小写字母、数字或短横线，不能使用设备保留名".into());
        }
        if !local.is_absolute() {return Err("LocalAppData 路径无效".into());}
        Ok(Self{instance:Some(id.clone()),root:Some(local.join("LinkOS/TestInstances").join(id))})
    }
    pub fn testing(&self)->bool {self.instance.is_some()}
    pub fn title(&self, normal:&str)->String {match &self.instance {Some(id)=>format!("{normal} [测试 {id}]"),None=>normal.into()}}
    pub fn lock_name(&self)->String {match &self.instance {Some(id)=>format!("Local\\LinkOS.Desktop.TestInstance.v1.{id}"),None=>"Local\\LinkOS.Desktop.SingleInstance.v1".into()}}
    pub fn bluetooth_allowed(&self)->Result<(),String> {if self.testing(){Err("并发测试实例不使用物理蓝牙，请通过独占测试使用普通实例".into())}else{Ok(())}}
    /// A live exclusive file handle also protects the profile across logon sessions.
    pub fn prepare(&self)->Result<Option<File>,String> {
        let Some(root)=&self.root else{return Ok(None)};
        reject_links(root)?;
        fs::create_dir_all(root).map_err(|e|e.to_string())?;
        let lock=root.join("instance.lock");reject_links(&lock)?;
        use std::os::windows::fs::OpenOptionsExt;
        let guard=OpenOptions::new().read(true).write(true).create(true).truncate(false).share_mode(0).open(lock).map_err(|_|"测试数据目录正被使用或无法打开")?;
        for name in ["state","webview","received","fixtures","logs"] {
            let path=root.join(name);reject_links(&path)?;fs::create_dir_all(&path).map_err(|e|e.to_string())?;
        }
        for name in ["state/identity.dpapi","state/trusted_devices.json","state/trusted_computers.json","state/trusted_computers.pending","state/transfer-settings.json","state/connection-settings.json","runtime.json","runtime.pending"] {reject_links(&root.join(name))?;}
        Ok(Some(guard))
    }
}

pub fn reject_links(path:&Path)->Result<(),String> {
    use std::os::windows::fs::MetadataExt;
    for ancestor in path.ancestors() {
        match fs::symlink_metadata(ancestor) {
            Ok(m) if m.file_attributes() & 0x400 != 0=>return Err("测试路径不能包含重解析点".into()),
            Ok(_)=>{},Err(e) if e.kind()==std::io::ErrorKind::NotFound=>{},Err(e)=>return Err(e.to_string())
        }
    } Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test] fn explicit_mode_and_invalid_inputs() {
        let root=Path::new("C:/Users/Test/AppData/Local");
        let normal=RuntimeConfig::parse([],root).unwrap();
        assert!(!normal.testing());assert_eq!(normal.lock_name(),"Local\\LinkOS.Desktop.SingleInstance.v1");
        for id in ["","../main","A","con","lane/a","lane\\b","a.b"] {assert!(RuntimeConfig::parse(["--test-instance".into(),id.into()],root).is_err());}
        assert!(RuntimeConfig::parse(["--test-instance".into()],root).is_err());
        let a=RuntimeConfig::parse(["--test-instance".into(),"lane-a".into()],root).unwrap();
        let b=RuntimeConfig::parse(["--test-instance".into(),"lane-b".into()],root).unwrap();
        assert_ne!(a.root,b.root);assert_ne!(a.lock_name(),b.lock_name());assert!(a.bluetooth_allowed().is_err());
    }
    #[test] fn profile_handle_excludes_duplicate_and_releases() {
        let temp=std::env::temp_dir().join(format!("linkos-profile-lock-{}",std::process::id()));
        let config=RuntimeConfig::parse(["--test-instance".into(),"lane".into()],&temp).unwrap();
        let first=config.prepare().unwrap();
        assert!(config.prepare().is_err());
        drop(first);
        drop(config.prepare().unwrap());
        assert!(temp.starts_with(std::env::temp_dir()) && temp.file_name().unwrap().to_string_lossy().starts_with("linkos-profile-lock-"));
        fs::remove_dir_all(temp).unwrap();
    }
}
