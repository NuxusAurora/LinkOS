//! Immutable release assets. Build-generated digests are compiled into the desktop executable.
use sha2::{Digest, Sha256};
use std::{
    fs,
    path::{Path, PathBuf},
};
pub struct Asset {
    pub name: &'static str,
    pub bytes: &'static [u8],
    pub sha256: &'static str,
}
include!(concat!(env!("OUT_DIR"), "/phone-update-assets.rs"));
pub fn sha(bytes: &[u8]) -> String {
    Sha256::digest(bytes)
        .iter()
        .map(|b| format!("{b:02x}"))
        .collect()
}
pub struct Files {
    pub adb: PathBuf,
    pub apk: PathBuf,
    pub apk_sha: String,
    pub remote: String,
}
pub fn materialize(root: &Path) -> Result<Files, String> {
    if ASSETS.is_empty() {
        return Err("此电脑版本未提供配套手机升级包，请使用完整发布版。".into());
    }
    let directory = root.join("phone-update").join(BUNDLE_ID);
    crate::runtime_config::reject_links(&directory)?;
    fs::create_dir_all(&directory).map_err(|_| "无法准备手机升级缓存")?;
    for asset in ASSETS {
        write_asset(&directory, asset)?;
    }
    let apk_sha = ASSETS
        .iter()
        .find(|a| a.name == "LinkOS.apk")
        .ok_or("缺少手机安装包")?
        .sha256
        .to_string();
    Ok(Files {
        adb: directory.join("adb.exe"),
        apk: directory.join("LinkOS.apk"),
        remote: format!("/data/local/tmp/linkos-update-{apk_sha}.apk"),
        apk_sha,
    })
}

fn write_asset(directory: &Path, asset: &Asset) -> Result<(), String> {
    use std::{
        io::Write,
        sync::atomic::{AtomicU64, Ordering},
    };
    static SEQUENCE: AtomicU64 = AtomicU64::new(0);
    if sha(asset.bytes) != asset.sha256 {
        return Err("内置升级资源校验失败".into());
    }
    let path = directory.join(asset.name);
    crate::runtime_config::reject_links(&path)?;
    if fs::read(&path).is_ok_and(|bytes| sha(&bytes) == asset.sha256) {
        return Ok(());
    }
    let pending = directory.join(format!(
        ".{}.{}.{}.pending",
        asset.name,
        std::process::id(),
        SEQUENCE.fetch_add(1, Ordering::Relaxed)
    ));
    crate::runtime_config::reject_links(&pending)?;
    let mut file = fs::OpenOptions::new()
        .create_new(true)
        .write(true)
        .open(&pending)
        .map_err(|_| "无法创建升级资源")?;
    let result = (|| {
        file.write_all(asset.bytes)
            .and_then(|_| file.sync_all())
            .map_err(|_| "升级资源保存失败")?;
        drop(file);
        if sha(&fs::read(&pending).map_err(|_| "无法核对升级资源")?) != asset.sha256 {
            return Err("升级资源校验失败".into());
        }
        crate::runtime_config::reject_links(&path)?;
        fs::rename(&pending, &path).map_err(|_| "无法保存升级资源，请关闭占用后重新检查")?;
        Ok(())
    })();
    if result.is_err() {
        let _ = fs::remove_file(&pending);
    }
    result
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn truncated_cache_is_repaired_from_verified_embedded_asset() {
        let root =
            std::env::temp_dir().join(format!("linkos-update-asset-test-{}", std::process::id()));
        fs::create_dir_all(&root).unwrap();
        let asset = Asset {
            name: "fixture.apk",
            bytes: b"verified",
            sha256: Box::leak(sha(b"verified").into_boxed_str()),
        };
        fs::write(root.join(asset.name), b"partial").unwrap();
        write_asset(&root, &asset).unwrap();
        assert_eq!(fs::read(root.join(asset.name)).unwrap(), asset.bytes);
        write_asset(&root, &asset).unwrap();
        assert_eq!(fs::read_dir(&root).unwrap().count(), 1);
        fs::remove_file(root.join(asset.name)).unwrap();
        fs::remove_dir(root).unwrap();
    }
}
