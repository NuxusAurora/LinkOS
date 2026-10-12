//! Exact-target ADB adapter; no shell strings, UI or LinkOS trust-store access.
use crate::{
    phone_update::{Backend, Phone, VERSION_CODE},
    phone_update_bundle::{self, Files},
};
use std::{
    io::Read,
    path::Path,
    process::{Command, Stdio},
    sync::{
        atomic::{AtomicBool, Ordering},
        Arc,
    },
    thread,
    time::{Duration, Instant},
};
pub struct Usb {
    files: Files,
    stop: Arc<AtomicBool>,
    test_serial: Option<String>,
}
impl Usb {
    pub fn new(root: &Path, stop: Arc<AtomicBool>, testing: bool) -> Result<Self, String> {
        let test_serial = if testing {
            Some(
                std::env::var("LINKOS_UPDATE_TEST_SERIAL")
                    .map_err(|_| "测试实例默认不操作 USB，请显式指定专用模拟器。")?,
            )
        } else {
            None
        };
        if test_serial.as_ref().is_some_and(|s| !valid_emulator(s)) {
            return Err("测试升级只能使用明确的模拟器 serial".into());
        }
        Ok(Self {
            files: phone_update_bundle::materialize(root)?,
            stop,
            test_serial,
        })
    }
    fn run(&self, args: &[&str], seconds: u64, cleaning: bool) -> Result<String, String> {
        let mut command = Command::new(&self.files.adb);
        command
            .args(args)
            .stdin(Stdio::null())
            .stdout(Stdio::piped())
            .stderr(Stdio::piped());
        #[cfg(windows)]
        {
            use std::os::windows::process::CommandExt;
            command.creation_flags(0x08000000);
        }
        let mut child = command.spawn().map_err(|_| "USB 升级工具无法启动")?;
        fn reader(
            pipe: impl Read + Send + 'static,
        ) -> thread::JoinHandle<std::io::Result<Vec<u8>>> {
            thread::spawn(move || {
                let mut data = Vec::new();
                pipe.take(2 * 1024 * 1024 + 1).read_to_end(&mut data)?;
                Ok(data)
            })
        }
        let out = reader(child.stdout.take().unwrap());
        let err = reader(child.stderr.take().unwrap());
        let deadline = Instant::now() + Duration::from_secs(seconds);
        let result: Result<std::process::ExitStatus, String> = loop {
            if (!cleaning && self.stop.load(Ordering::Acquire)) || Instant::now() >= deadline {
                let _ = child.kill();
                let _ = child.wait();
                break Err("USB 操作已取消或超时，请检查手机后重新检查。".into());
            }
            match child.try_wait() {
                Ok(Some(status)) => break Ok(status),
                Ok(None) => thread::sleep(Duration::from_millis(50)),
                Err(_) => {
                    let _ = child.kill();
                    let _ = child.wait();
                    break Err("无法读取 USB 操作结果".into());
                }
            }
        };
        let stdout = out
            .join()
            .map_err(|_| "USB 输出读取失败")?
            .map_err(|_| "USB 输出读取失败")?;
        let stderr = err
            .join()
            .map_err(|_| "USB 输出读取失败")?
            .map_err(|_| "USB 输出读取失败")?;
        if stdout.len() > 2 * 1024 * 1024 || stderr.len() > 2 * 1024 * 1024 {
            return Err("USB 输出超出限制".into());
        }
        let status = result?;
        if !status.success() {
            let e = String::from_utf8_lossy(&stderr);
            return Err(if e.contains("more than one") {
                "连接了多台 USB 手机，请只保留要升级的一台。".into()
            } else if e.contains("unauthorized") {
                "请解锁手机，并允许此电脑进行 USB 调试。".into()
            } else if e.contains("no devices") || e.contains("not found") {
                "未检测到已授权 USB 手机，请连接并解锁。".into()
            } else {
                "USB 操作失败，请检查手机；不会卸载或清除数据。".into()
            });
        }
        String::from_utf8(stdout).map_err(|_| "USB 返回文本无效".into())
    }
    fn selected(&self) -> Result<String, String> {
        let value = if let Some(serial) = &self.test_serial {
            self.run(&["-s", serial, "get-state"], 8, false)?;
            serial.clone()
        } else {
            self.run(&["-d", "get-serialno"], 8, false)?
                .trim()
                .to_string()
        };
        if !valid_serial(&value)
            || (self.test_serial.is_none()
                && (value.starts_with("emulator-") || value == "unknown"))
        {
            return Err("无法确认唯一 USB 手机身份".into());
        }
        Ok(value)
    }
    fn package(&self, serial: &str) -> Result<Option<Phone>, String> {
        let user = self
            .run(&["-s", serial, "shell", "am", "get-current-user"], 8, false)?
            .trim()
            .parse::<u32>()
            .map_err(|_| "无法核对手机当前用户")?;
        let user_arg = user.to_string();
        let path = self.run(
            &[
                "-s",
                serial,
                "shell",
                "pm",
                "path",
                "--user",
                &user_arg,
                "dev.linkos.app",
            ],
            10,
            false,
        )?;
        if !path.lines().any(|line| line.starts_with("package:")) {
            return Ok(None);
        }
        let dump = self.run(
            &[
                "-s",
                serial,
                "shell",
                "dumpsys",
                "package",
                "dev.linkos.app",
            ],
            10,
            false,
        )?;
        let sdk = self
            .run(
                &["-s", serial, "shell", "getprop", "ro.build.version.sdk"],
                8,
                false,
            )?
            .trim()
            .parse::<u32>()
            .map_err(|_| "无法读取手机系统版本")?;
        if sdk < 31 {
            return Err("配套新版要求 Android 12 或更高版本".into());
        }
        let name = self
            .run(
                &["-s", serial, "shell", "getprop", "ro.product.model"],
                8,
                false,
            )?
            .trim()
            .to_string();
        parse_package(serial, user, &name, &dump).map(Some)
    }
    fn verify_remote(&self, serial: &str) -> Result<(), String> {
        let result = self.run(
            &["-s", serial, "shell", "sha256sum", &self.files.remote],
            20,
            false,
        )?;
        if result.split_whitespace().next() != Some(self.files.apk_sha.as_str()) {
            return Err("手机上的 APK 校验未通过，请重新传送。".into());
        }
        Ok(())
    }
}
impl Backend for Usb {
    fn probe(&mut self) -> Result<Option<Phone>, String> {
        let serial = self.selected()?;
        let phone = self.package(&serial)?;
        if phone
            .as_ref()
            .is_some_and(|p| p.version_code >= VERSION_CODE)
        {
            if let Some(p) = &phone {
                self.clean(p)
            }
        }
        if phone.is_none() {
            return Err("这台 USB 手机尚未安装 LinkOS，升级功能仅覆盖现有应用。".into());
        }
        Ok(phone)
    }
    fn prepare(&mut self, phone: &Phone) -> Result<(), String> {
        if self.selected()? != phone.serial {
            return Err("USB 手机已经变化，请重新检查".into());
        }
        if phone_update_bundle::sha(&std::fs::read(&self.files.apk).map_err(|_| "无法读取安装包")?)
            != self.files.apk_sha
        {
            return Err("电脑安装包校验失败".into());
        }
        self.run(
            &[
                "-s",
                &phone.serial,
                "push",
                self.files.apk.to_str().ok_or("安装包路径无效")?,
                &self.files.remote,
            ],
            180,
            false,
        )?;
        self.verify_remote(&phone.serial)
    }
    fn install(&mut self, phone: &Phone) -> Result<Phone, String> {
        if self.selected()? != phone.serial || self.package(&phone.serial)?.as_ref() != Some(phone)
        {
            return Err("手机或版本发生变化，请重新检查".into());
        }
        self.verify_remote(&phone.serial)?;
        let user_arg = phone.user.to_string();
        let result = self.run(
            &[
                "-s",
                &phone.serial,
                "shell",
                "pm",
                "install",
                "-r",
                "--user",
                &user_arg,
                &self.files.remote,
            ],
            180,
            false,
        )?;
        if !result.lines().any(|l| l.trim() == "Success") {
            return Err("手机未完成安装，可能需要系统确认或签名不兼容；原应用与数据保留。".into());
        }
        self.package(&phone.serial)?
            .ok_or_else(|| "安装后无法读取 LinkOS 版本，请检查手机。".into())
    }
    fn clean(&mut self, phone: &Phone) {
        let _ = self.run(
            &["-s", &phone.serial, "shell", "rm", "-f", &self.files.remote],
            5,
            true,
        );
    }
}
fn valid_serial(s: &str) -> bool {
    !s.is_empty()
        && s.len() <= 128
        && s.as_bytes()[0].is_ascii_alphanumeric()
        && s.bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
}
fn valid_emulator(s: &str) -> bool {
    s.strip_prefix("emulator-")
        .is_some_and(|n| !n.is_empty() && n.bytes().all(|b| b.is_ascii_digit()))
}
fn field(dump: &str, key: &str) -> Option<String> {
    dump.lines()
        .find_map(|line| line.trim().strip_prefix(key).map(|s| s.trim().to_string()))
        .filter(|s| !s.is_empty())
}
fn install_time(rows: &[&str]) -> Result<Option<String>, String> {
    let mut found = None;
    for row in rows {
        if let Some(value) = row.trim().strip_prefix("firstInstallTime=") {
            if value.trim().is_empty() || found.is_some() {
                return Err("原安装记录为空或不明确".into());
            }
            found = Some(value.trim().to_string());
        }
    }
    Ok(found)
}
pub fn parse_package(serial: &str, user: u32, name: &str, dump: &str) -> Result<Phone, String> {
    let version = field(dump, "versionCode=")
        .and_then(|s| s.split_whitespace().next()?.parse::<u64>().ok())
        .ok_or("无法核对 LinkOS 版本")?;
    let prefix = format!("User {user}:");
    let lines: Vec<&str> = dump.lines().collect();
    let start = lines
        .iter()
        .position(|line| line.trim().starts_with(&prefix))
        .ok_or("无法核对原应用用户")?;
    let row = lines[start].trim();
    if !row
        .split_whitespace()
        .any(|value| value == "installed=true")
    {
        return Err("当前手机用户尚未安装 LinkOS".into());
    }
    let end = lines[start + 1..]
        .iter()
        .position(|line| line.trim().starts_with("User "))
        .map_or(lines.len(), |offset| start + 1 + offset);
    // Recent Android versions store this per user; Android 12 stores it at
    // package level. Never use another user's section as the legacy fallback.
    let first_user = lines
        .iter()
        .position(|line| line.trim().starts_with("User "))
        .unwrap_or(start);
    let first_install = match install_time(&lines[start..end])? {
        Some(time) => time,
        None => install_time(&lines[..first_user])?.ok_or("无法核对原安装记录")?,
    };
    let inode = row
        .split_whitespace()
        .find_map(|value| value.strip_prefix("ceDataInode="))
        .filter(|s| !s.is_empty() && s.bytes().all(|b| b.is_ascii_digit()) && *s != "0")
        .ok_or("无法核对原应用数据目录")?;
    Ok(Phone {
        serial: serial.into(),
        user,
        name: name.into(),
        version_code: version,
        version_name: field(dump, "versionName=").ok_or("无法核对 LinkOS 版本名称")?,
        first_install,
        data_inode: inode.into(),
    })
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rejects_shell_network_and_implicit_test_targets() {
        for value in [
            "",
            "../phone",
            "-s",
            "phone;rm",
            "192.168.1.2:5555",
            "adb-phone._adb-tls-connect._tcp",
        ] {
            assert!(!valid_serial(value));
        }
        assert!(valid_serial("3EV0225618004634"));
        assert!(valid_emulator("emulator-5582"));
        assert!(!valid_emulator("3EV0225618004634"));
    }
    #[test]
    fn package_metadata_is_required_for_data_preservation() {
        let data="versionCode=1 minSdk=31\nversionName=0.1.0\nUser 0: ceDataInode=42 deDataInode=40 installed=true stopped=true\n  firstInstallTime=2026-09-28 19:15:11\nUser 10: ceDataInode=99 installed=true\n  firstInstallTime=2026-10-01 19:15:11";
        assert_eq!(
            parse_package("phone", 0, "Phone", data)
                .unwrap()
                .version_code,
            1
        );
        for key in ["versionCode=", "ceDataInode=", "firstInstallTime="] {
            assert!(parse_package("phone", 0, "Phone", &data.replace(key, "unknown=")).is_err());
        }
        let secondary = parse_package("phone", 10, "Phone", data).unwrap();
        assert_eq!(secondary.user, 10);
        assert_eq!(secondary.data_inode, "99");
        assert_eq!(secondary.first_install, "2026-10-01 19:15:11");
        assert!(parse_package("phone", 1, "Phone", data).is_err());
        assert!(parse_package(
            "phone",
            0,
            "Phone",
            &data.replacen("installed=true", "installed=false", 1)
        )
        .is_err());
    }

    #[test]
    fn supports_package_install_time_without_borrowing_other_users() {
        // Actual Huawei Android 12/API31 shape; package time precedes user rows.
        let legacy = "versionCode=1 minSdk=31 targetSdk=36\nversionName=0.1.0\nfirstInstallTime=2026-09-28 19:15:11\nUser 0: ceDataInode=515924 installed=true\nUser 128: ceDataInode=0 installed=false";
        let phone = parse_package("phone", 0, "PLA-AL10", legacy).unwrap();
        assert_eq!(phone.first_install, "2026-09-28 19:15:11");
        assert_eq!(phone.data_inode, "515924");
        assert!(parse_package("phone", 128, "PLA-AL10", legacy).is_err());

        let modern = "versionCode=1\nversionName=0.1.0\nfirstInstallTime=package-time\nUser 0: ceDataInode=42 installed=true\nfirstInstallTime=user-zero\nUser 10: ceDataInode=99 installed=true\nfirstInstallTime=user-ten";
        assert_eq!(
            parse_package("phone", 10, "Phone", modern)
                .unwrap()
                .first_install,
            "user-ten"
        );
        let missing = modern
            .replace("firstInstallTime=package-time\n", "")
            .replace("firstInstallTime=user-ten", "");
        assert!(parse_package("phone", 10, "Phone", &missing).is_err());
    }

    #[test]
    fn rejects_ambiguous_or_empty_install_time_metadata() {
        let prefix = "versionCode=1\nversionName=0.1.0\n";
        let user = "User 0: ceDataInode=42 installed=true\n";
        for data in [
            format!("{prefix}firstInstallTime=one\nfirstInstallTime=two\n{user}"),
            format!("{prefix}firstInstallTime=\n{user}"),
            format!("{prefix}{user}firstInstallTime=one\nfirstInstallTime=two"),
            format!("{prefix}firstInstallTime=package\n{user}firstInstallTime="),
        ] {
            assert!(parse_package("phone", 0, "Phone", &data).is_err());
        }
    }
}
