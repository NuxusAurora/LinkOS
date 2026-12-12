use crate::session_protocol::{fingerprint, public_key, valid_name};
use serde::{Deserialize, Serialize};
use std::{collections::BTreeMap, fs, path::{Path, PathBuf}};

#[derive(Clone, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct TrustedDevice {
    pub device_id: String,
    pub device_name: String,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub pc_address: Option<std::net::Ipv4Addr>,
    pub public_key: String,
    pub last_seen: u64,
    // User-authorized default is automatic reception for authenticated trusted peers.
    pub permissions: Vec<String>,
}
#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct FileData { version: u8, devices: Vec<TrustedDevice> }
pub struct TrustStore { path: PathBuf, devices: BTreeMap<String, TrustedDevice> }
impl TrustStore {
    pub fn open(path: PathBuf) -> Result<Self, String> {
        let mut devices = BTreeMap::new();
        // Keep desktop-only grants out of the mobile file, including for older releases.
        for (file_path,desktop) in [(path.clone(),false),(path.with_file_name("trusted_computers.json"),true)] {
            if !file_path.try_exists().map_err(|_|"信任文件无法读取")? { continue; }
            if fs::metadata(&file_path).map_err(|_| "信任文件无法读取")?.len() > 131072 { return Err("信任文件过大".into()); }
            let file: FileData = serde_json::from_slice(&fs::read(&file_path).map_err(|_| "信任文件无法读取")?).map_err(|_| "信任文件损坏；服务已关闭，请保留文件后处理")?;
            if file.version != 1 || file.devices.len() > 64 { return Err("不支持的信任文件".into()); }
            for d in file.devices {
                if desktop != d.pc_address.is_some() || devices.len()>=64 || fingerprint(&public_key(&d.public_key)?) != d.device_id || !valid_name(&d.device_name) || !(d.permissions.is_empty() || d.permissions==["files_auto_receive"] || d.permissions==["files_require_confirmation"]) || devices.contains_key(&d.device_id) {
                    return Err("信任文件校验失败".into());
                }
                devices.insert(d.device_id.clone(), d);
            }
        }
        Ok(Self { path, devices })
    }
    pub fn list(&self) -> Vec<TrustedDevice> { self.devices.values().cloned().collect() }
    pub fn mobile(&self, id:&str)->bool { self.devices.get(id).is_some_and(|d|d.pc_address.is_none()) }
    pub fn contains(&self, id: &str) -> bool { self.devices.contains_key(id) }
    pub fn permissions(&self,id:&str)->Vec<String> {self.devices.get(id).map(|d|d.permissions.clone()).unwrap_or_default()}
    pub fn receives_automatically(&self,id:&str)->bool {self.contains(id) && !self.permissions(id).iter().any(|p|p=="files_require_confirmation")}
    pub fn auto_receive(&mut self,id:&str,enabled:bool)->Result<(),String> {
        let mut device=self.devices.get(id).ok_or("设备未绑定")?.clone();device.permissions=if enabled {vec!["files_auto_receive".into()]} else {vec!["files_require_confirmation".into()]};self.save(device)
    }
    pub fn save(&mut self, device: TrustedDevice) -> Result<(), String> {
        let mut next = self.devices.clone();
        let desktop=device.pc_address.is_some();
        if self.devices.get(&device.device_id).is_some_and(|old|old.pc_address.is_some()!=desktop) {return Err("设备类型不匹配".into())}
        next.insert(device.device_id.clone(), device);
        if next.len() > 64 { return Err("最多绑定 64 个设备".into()); }
        self.persist(&next,desktop)?; self.devices = next; Ok(())
    }
    pub fn remove(&mut self, id: &str) -> Result<(), String> {
        let mut next = self.devices.clone();
        let Some(removed)=next.remove(id) else {return Ok(())};
        let desktop=removed.pc_address.is_some();
        self.persist(&next,desktop)?; self.devices = next; Ok(())
    }
    fn persist(&self, devices: &BTreeMap<String, TrustedDevice>, desktop:bool) -> Result<(), String> {
        let path=if desktop {self.path.with_file_name("trusted_computers.json")} else {self.path.clone()};
        let devices=devices.values().filter(|d|d.pc_address.is_some()==desktop).cloned().collect();
        atomic_write(&path, &serde_json::to_vec_pretty(&FileData { version: 1, devices }).map_err(|_| "信任编码失败")?)
    }
}
pub fn atomic_write(path: &Path, bytes: &[u8]) -> Result<(), String> {
    use std::io::Write;
    let tmp = path.with_extension("pending");
    let mut file = fs::OpenOptions::new().write(true).create(true).truncate(true).open(&tmp).map_err(|_| "无法写入本机存储")?;
    file.write_all(bytes).and_then(|_| file.sync_all()).map_err(|_| "无法保存本机存储")?;
    drop(file);
    #[cfg(windows)] {
        use std::os::windows::ffi::OsStrExt;
        use windows::{core::PCWSTR, Win32::Storage::FileSystem::{MoveFileExW, MOVEFILE_REPLACE_EXISTING, MOVEFILE_WRITE_THROUGH}};
        let a: Vec<u16> = tmp.as_os_str().encode_wide().chain(Some(0)).collect();
        let b: Vec<u16> = path.as_os_str().encode_wide().chain(Some(0)).collect();
        unsafe { MoveFileExW(PCWSTR(a.as_ptr()), PCWSTR(b.as_ptr()), MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH) }.map_err(|_| "无法替换本机存储")?;
    }
    #[cfg(not(windows))] fs::rename(tmp, path).map_err(|_| "无法替换本机存储")?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn corrupt_store_does_not_become_empty() {
        let dir = std::env::temp_dir().join(format!("linkos-trust-{}", std::process::id()));
        fs::create_dir_all(&dir).unwrap(); let path = dir.join("trusted.json");
        fs::write(&path, b"{broken").unwrap();
        assert!(TrustStore::open(path.clone()).is_err());
        assert_eq!(fs::read(&path).unwrap(), b"{broken");
        fs::remove_file(path).unwrap(); fs::remove_dir(dir).unwrap();
    }
}
