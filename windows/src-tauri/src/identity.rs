use crate::{session_protocol::fingerprint, trust::atomic_write};
use rcgen::{CertificateParams, KeyPair};
use p256::{ecdsa::SigningKey, pkcs8::DecodePrivateKey};
use rustls::pki_types::{CertificateDer, PrivatePkcs8KeyDer};
use std::{fs, path::Path, sync::Arc};
use zeroize::Zeroizing;
use crate::protected_storage::{protect, unprotect};

pub struct Identity {
    pub id: String, pub config: Arc<rustls::ServerConfig>,
    pub signer: Arc<SigningKey>,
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
            if dir.join("trusted_devices.json").exists() || dir.join("trusted_computers.json").exists() { return Err("电脑私钥丢失；不能静默替换已有身份".into()); }
            let key = KeyPair::generate().map_err(|_| "无法创建电脑身份")?;
            let der = Zeroizing::new(key.serialize_der());
            atomic_write(&path, &protect(&der)?)?;
            key
        };
        let serialized = Zeroizing::new(key.serialize_der());
        let signer = Arc::new(SigningKey::from_pkcs8_der(&serialized).map_err(|_| "电脑中继身份无效")?);
        let id = fingerprint(&key.public_key_der());
        let cert = CertificateParams::new(hosts).map_err(|_| "证书地址无效")?.self_signed(&key).map_err(|_| "无法生成证书")?;
        let mut provider = rustls::crypto::ring::default_provider();
        provider.cipher_suites = vec![rustls::crypto::ring::cipher_suite::TLS13_AES_256_GCM_SHA384];
        let config = rustls::ServerConfig::builder_with_provider(Arc::new(provider))
            .with_protocol_versions(&[&rustls::version::TLS13]).map_err(|_| "TLS 配置失败")?
            .with_no_client_auth()
            .with_single_cert(vec![CertificateDer::from(cert.der().to_vec())], PrivatePkcs8KeyDer::from(serialized.to_vec()).into()).map_err(|_| "TLS 证书失败")?;
        Ok(Self { id, signer, config: Arc::new(config), #[cfg(test)] certificate: CertificateDer::from(cert.der().to_vec()) })
    }
}
