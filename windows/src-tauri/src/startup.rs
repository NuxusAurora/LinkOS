//! Current-user Run entry. Windows StartupApproved remains owned by the user/system.
use serde::{Deserialize, Serialize};
use std::{
    path::{Path, PathBuf},
    sync::Mutex,
};
use winreg::{enums::HKEY_CURRENT_USER, RegKey};
const RUN: &str = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
#[derive(Clone, Serialize)]
pub struct Snapshot {
    pub enabled: bool,
    pub available: bool,
    pub registered: bool,
    pub detail: String,
}
#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct Saved {
    version: u8,
    enabled: bool,
}
pub struct Startup {
    path: PathBuf,
    exe: PathBuf,
    state: Mutex<Snapshot>,
}
fn installed(exe: &Path) -> bool {
    let Some(local) = std::env::var_os("LOCALAPPDATA").map(PathBuf::from) else {
        return false;
    };
    exe.file_name()
        .is_some_and(|n| n.to_string_lossy().eq_ignore_ascii_case("linkos.exe"))
        && exe.parent().is_some_and(|parent| {
            [local.join("Programs/LinkOS"), local.join("LinkOS")]
                .iter()
                .any(|p| {
                    p.to_string_lossy()
                        .eq_ignore_ascii_case(&parent.to_string_lossy())
                })
        })
}
fn apply(key: &RegKey, exe: &Path, enabled: bool) -> std::io::Result<()> {
    if enabled {
        key.set_value("LinkOS", &format!("\"{}\" --background", exe.display()))
    } else {
        match key.delete_value("LinkOS") {
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(()),
            result => result,
        }
    }
}
fn load(path: &Path) -> Result<bool, String> {
    use std::io::Read;
    crate::runtime_config::reject_links(path)?;
    match std::fs::File::open(path) {
        Err(e) if e.kind() == std::io::ErrorKind::NotFound => Ok(true),
        Err(_) => Err("启动设置不可读".into()),
        Ok(file) => {
            let mut bytes = Vec::new();
            file.take(4097)
                .read_to_end(&mut bytes)
                .map_err(|_| "启动设置不可读")?;
            if bytes.len() > 4096 {
                return Err("启动设置过大".into());
            }
            let saved: Saved = serde_json::from_slice(&bytes).map_err(|_| "启动设置损坏")?;
            if saved.version != 1 {
                return Err("启动设置版本无效".into());
            }
            Ok(saved.enabled)
        }
    }
}
impl Startup {
    pub fn open(root: &Path, testing: bool) -> Self {
        let path = root.join("startup-settings.json");
        let exe = std::env::current_exe().unwrap_or_default();
        let available = !testing && installed(&exe);
        let saved = load(&path);
        let mut state = Snapshot {
            enabled: saved.as_ref().copied().unwrap_or(false),
            available,
            registered: false,
            detail: saved.err().unwrap_or_default(),
        };
        if available {
            match RegKey::predef(HKEY_CURRENT_USER)
                .create_subkey(RUN)
                .and_then(|(key, _)| apply(&key, &exe, state.enabled))
            {
                Ok(()) => state.registered = state.enabled,
                Err(_) => state.detail = "无法更新开机启动，请重试".into(),
            }
        } else {
            state.detail = if testing {
                "测试实例不修改开机启动"
            } else {
                "安装版可用"
            }
            .into();
        }
        Self {
            path,
            exe,
            state: Mutex::new(state),
        }
    }
    pub fn snapshot(&self) -> Snapshot {
        let mut state = self.state.lock().unwrap().clone();
        if state.available {
            state.registered = RegKey::predef(HKEY_CURRENT_USER)
                .open_subkey(RUN)
                .ok()
                .and_then(|key| key.get_value::<String, _>("LinkOS").ok())
                .is_some_and(|v| v == format!("\"{}\" --background", self.exe.display()));
            if state.enabled && state.registered {
                if let Ok(key) = RegKey::predef(HKEY_CURRENT_USER).open_subkey(
                    "Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\StartupApproved\\Run",
                ) {
                    if key
                        .get_raw_value("LinkOS")
                        .is_ok_and(|v| v.bytes.first().is_some_and(|b| *b == 3 || *b == 7))
                    {
                        state.detail = "已在 Windows 启动应用中禁用".into();
                    }
                }
            }
        }
        state
    }
    pub fn configure(&self, enabled: bool) -> Result<Snapshot, String> {
        let mut state = self.state.lock().map_err(|_| "启动设置不可用")?;
        if !state.available {
            return Err(state.detail.clone());
        }
        crate::runtime_config::reject_links(&self.path)?;
        crate::runtime_config::reject_links(&self.path.with_extension("pending"))?;
        crate::trust::atomic_write(
            &self.path,
            &serde_json::to_vec(&Saved {
                version: 1,
                enabled,
            })
            .map_err(|_| "启动设置编码失败")?,
        )?;
        state.enabled = enabled;
        match RegKey::predef(HKEY_CURRENT_USER)
            .create_subkey(RUN)
            .and_then(|(key, _)| apply(&key, &self.exe, enabled))
        {
            Ok(()) => {
                state.registered = enabled;
                state.detail.clear();
            }
            Err(_) => {
                state.detail = "开机启动登记失败，请重试".into();
                return Err(state.detail.clone());
            }
        }
        drop(state);
        Ok(self.snapshot())
    }
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn disable_removes_only_our_value_and_restart_choice_survives() {
        let parent = RegKey::predef(HKEY_CURRENT_USER);
        let name = format!("Software\\LinkOS\\Tests\\Startup-{}", std::process::id());
        let (key, _) = parent.create_subkey(&name).unwrap();
        key.set_value("OtherApp", &"keep").unwrap();
        apply(&key, Path::new("C:\\程序 Files\\LinkOS\\linkos.exe"), true).unwrap();
        assert_eq!(
            key.get_value::<String, _>("LinkOS").unwrap(),
            "\"C:\\程序 Files\\LinkOS\\linkos.exe\" --background"
        );
        apply(&key, Path::new("unused"), false).unwrap();
        apply(&key, Path::new("unused"), false).unwrap();
        assert!(key.get_value::<String, _>("LinkOS").is_err());
        assert_eq!(key.get_value::<String, _>("OtherApp").unwrap(), "keep");
        drop(key);
        parent.delete_subkey_all(name).unwrap();
        let path = std::env::temp_dir().join(format!("linkos-startup-{}.json", std::process::id()));
        std::fs::write(&path, br#"{"version":1,"enabled":false}"#).unwrap();
        assert!(!load(&path).unwrap());
        std::fs::write(&path, b"broken").unwrap();
        assert!(load(&path).is_err());
        std::fs::remove_file(path).unwrap();
    }
}
