use sha2::{Digest, Sha256};
use std::{env, fs, path::PathBuf};
fn sha(bytes: &[u8]) -> String {
    Sha256::digest(bytes)
        .iter()
        .map(|b| format!("{b:02x}"))
        .collect()
}
fn main() {
    println!("cargo:rerun-if-env-changed=LINKOS_PHONE_UPDATE_PACKAGE");
    let mut generated =
        String::from("pub const BUNDLE_ID:&str=\"unavailable\";\npub const ASSETS:&[Asset]=&[];\n");
    if let Some(root) = env::var_os("LINKOS_PHONE_UPDATE_PACKAGE") {
        let root = PathBuf::from(root)
            .canonicalize()
            .expect("phone update package directory");
        let manifest = root.join("manifest.json");
        println!("cargo:rerun-if-changed={}", manifest.display());
        let bytes = fs::read(&manifest).expect("phone update package manifest");
        let data: serde_json::Value =
            serde_json::from_slice(&bytes).expect("phone update package JSON");
        assert_eq!(data["package"], "dev.linkos.app");
        assert_eq!(data["version_code"], 13);
        assert_eq!(data["version_name"], env::var("CARGO_PKG_VERSION").unwrap());
        generated = format!(
            "pub const BUNDLE_ID:&str={:?};\npub const ASSETS:&[Asset]=&[\n",
            sha(&bytes)
        );
        for name in [
            "LinkOS.apk",
            "adb.exe",
            "AdbWinApi.dll",
            "AdbWinUsbApi.dll",
            "NOTICE.txt",
        ] {
            let path = root.join(name);
            let content = fs::read(&path).expect("phone update package asset");
            let hash = sha(&content);
            assert_eq!(data["files"][name]["sha256"], hash);
            assert_eq!(data["files"][name]["size"], content.len() as u64);
            println!("cargo:rerun-if-changed={}", path.display());
            generated += &format!(
                "Asset{{name:{name:?},bytes:include_bytes!({:?}),sha256:{hash:?}}},\n",
                path.to_str().unwrap()
            );
        }
        generated += "];\n";
    }
    fs::write(
        PathBuf::from(env::var_os("OUT_DIR").unwrap()).join("phone-update-assets.rs"),
        generated,
    )
    .unwrap();
    tauri_build::build();
}
