use serde::{Deserialize, Serialize};
use std::{fs, path::Path};

#[derive(Clone, Debug, Deserialize, Serialize, PartialEq)]
#[serde(deny_unknown_fields)]
pub struct ConnectionSettings {
    pub wifi: bool,
    pub bluetooth: bool,
    pub ip: String,
}
impl Default for ConnectionSettings {
    fn default() -> Self { Self { wifi: true, bluetooth: true, ip: String::new() } }
}
impl ConnectionSettings {
    pub fn load(dir: &Path) -> Result<Self, String> {
        match fs::read(dir.join("connection-settings.json")) {
            Ok(bytes) => serde_json::from_slice(&bytes).map_err(|_| "连接设置损坏，请检查本机设置文件".into()),
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(Self::default()),
            Err(_) => Err("连接设置无法读取".into()),
        }
    }
    pub fn save(&self, dir: &Path) -> Result<(), String> {
        fs::create_dir_all(dir).map_err(|_| "连接设置目录无法创建")?;
        crate::trust::atomic_write(&dir.join("connection-settings.json"), &serde_json::to_vec(self).map_err(|_| "连接设置编码失败")?)
    }
    pub fn address(&self, available: &[String]) -> Option<String> {
        available.iter().find(|ip| **ip == self.ip).or_else(|| available.first()).cloned()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn saved_virtual_address_falls_back_to_filtered_lan() {
        let settings = ConnectionSettings { ip: "172.24.144.1".into(), ..Default::default() };
        assert_eq!(settings.address(&["192.168.43.93".into()]), Some("192.168.43.93".into()));
        assert_eq!(settings.address(&[]), None);
    }
    #[test]
    fn preferences_survive_restart_and_corruption_is_not_defaulted() {
        let dir = std::env::temp_dir().join(format!("linkos-connection-settings-{}", std::process::id()));
        assert_eq!(ConnectionSettings::load(&dir).unwrap(), ConnectionSettings::default());
        let preferences = ConnectionSettings { wifi: false, bluetooth: true, ip: "192.168.1.8".into() };
        preferences.save(&dir).unwrap();
        assert_eq!(ConnectionSettings::load(&dir).unwrap(), preferences);
        let ips = vec!["192.168.1.2".into(), "192.168.1.8".into()];
        assert_eq!(preferences.address(&ips), Some("192.168.1.8".into()));
        assert_eq!(preferences.address(&ips[..1]), Some("192.168.1.2".into()));
        assert_eq!(preferences.address(&[]), None);
        fs::write(dir.join("connection-settings.json"), b"broken").unwrap();
        assert!(ConnectionSettings::load(&dir).is_err());
        fs::remove_file(dir.join("connection-settings.json")).unwrap();
        fs::remove_dir(dir).unwrap();
    }
}
