use crate::{session_protocol::fingerprint, trust::atomic_write};
use rcgen::{CertificateParams, KeyPair};
use rustls::pki_types::{CertificateDer, PrivatePkcs8KeyDer};
use std::{fs, path::Path, sync::Arc};
use zeroize::Zeroizing;

pub struct Identity {
    pub id: String, pub config: Arc<rustls::ServerConfig>,
    #[cfg(test)] pub certificate: CertificateDer<'static>,
}
impl Identity {
    pub fn load(dir: &Path, hosts: Vec<String>) -> Result<Self, String> {
        fs::create_dir_all(dir).map_err(|_| "无法创建身份目录")?;
        let path = dir.join("identity.dpapi");
        let key = if path.exists() {
            if fs::metadata(&path).map_err(|_| "无法读取电脑身份")?.len() > 16384 { return Err("身份文件过大".into()); }
            let protected = fs::read(&path).map_err(|_| "无法读取电脑身份")?;
            let der = Zeroizing::new(unprotect(&protected)?);
            KeyPair::try_from(&PrivatePkcs8KeyDer::from(der.to_vec())).map_err(|_| "电脑身份损坏")?
        } else {
            if dir.join("trusted_devices.json").exists() { return Err("电脑私钥丢失；不能静默替换已有身份".into()); }
            let key = KeyPair::generate().map_err(|_| "无法创建电脑身份")?;
            let der = Zeroizing::new(key.serialize_der());
            atomic_write(&path, &protect(&der)?)?;
            key
        };
        let id = fingerprint(&key.public_key_der());
        let cert = CertificateParams::new(hosts).map_err(|_| "证书地址无效")?.self_signed(&key).map_err(|_| "无法生成证书")?;
        let mut provider = rustls::crypto::ring::default_provider();
        provider.cipher_suites = vec![rustls::crypto::ring::cipher_suite::TLS13_AES_256_GCM_SHA384];
        let config = rustls::ServerConfig::builder_with_provider(Arc::new(provider))
            .with_protocol_versions(&[&rustls::version::TLS13]).map_err(|_| "TLS 配置失败")?
            .with_no_client_auth()
            .with_single_cert(vec![CertificateDer::from(cert.der().to_vec())], PrivatePkcs8KeyDer::from(key.serialize_der()).into()).map_err(|_| "TLS 证书失败")?;
        Ok(Self { id, config: Arc::new(config), #[cfg(test)] certificate: CertificateDer::from(cert.der().to_vec()) })
    }
}

#[cfg(windows)]
fn dpapi(bytes: &[u8], encrypt: bool) -> Result<Vec<u8>, String> {
    use windows::{core::PCWSTR, Win32::{Security::Cryptography::{CryptProtectData, CryptUnprotectData, CRYPT_INTEGER_BLOB, CRYPTPROTECT_UI_FORBIDDEN}, Foundation::{HLOCAL, LocalFree}}};
    if bytes.len() > 16384 { return Err("身份文件过大".into()); }
    let input = CRYPT_INTEGER_BLOB { cbData: bytes.len() as u32, pbData: bytes.as_ptr() as *mut u8 };
    let mut output = CRYPT_INTEGER_BLOB::default();
    unsafe {
        if encrypt { CryptProtectData(&input, PCWSTR::null(), None, None, None, CRYPTPROTECT_UI_FORBIDDEN, &mut output) }
        else { CryptUnprotectData(&input, None, None, None, None, CRYPTPROTECT_UI_FORBIDDEN, &mut output) }
        .map_err(|_| "当前 Windows 用户无法保护或解密电脑身份")?;
        let result = std::slice::from_raw_parts(output.pbData, output.cbData as usize).to_vec();
        std::ptr::write_bytes(output.pbData, 0, output.cbData as usize);
        let _ = LocalFree(Some(HLOCAL(output.pbData.cast())));
        Ok(result)
    }
}
#[cfg(windows)] fn protect(bytes: &[u8]) -> Result<Vec<u8>, String> { dpapi(bytes, true) }
#[cfg(windows)] fn unprotect(bytes: &[u8]) -> Result<Vec<u8>, String> { dpapi(bytes, false) }
#[cfg(not(windows))] fn protect(_: &[u8]) -> Result<Vec<u8>, String> { Err("需要 Windows DPAPI".into()) }
#[cfg(not(windows))] fn unprotect(_: &[u8]) -> Result<Vec<u8>, String> { Err("需要 Windows DPAPI".into()) }
