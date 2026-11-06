// Shared bounded signature/download primitives; no feature controllers.
pub(crate) fn verify(bytes:&[u8],signature:&[u8])->Result<(),String>{
    use base64::Engine;
    let config:serde_json::Value=serde_json::from_str(include_str!("../tauri.conf.json")).map_err(|_|"组件公钥不可用")?;
    let encoded=config["plugins"]["updater"]["pubkey"].as_str().ok_or("组件公钥不可用")?;
    let key=base64::engine::general_purpose::STANDARD.decode(encoded).map_err(|_|"组件公钥不可用")?;
    let key=std::str::from_utf8(&key).map_err(|_|"组件公钥不可用")?.lines().nth(1).ok_or("组件公钥不可用")?;
    let key=minisign_verify::PublicKey::from_base64(key).map_err(|_|"组件公钥不可用")?;
    let signature=minisign_verify::Signature::decode(std::str::from_utf8(signature).map_err(|_|"组件签名无效")?).map_err(|_|"组件签名无效")?;
    key.verify(bytes,&signature,false).map_err(|_|"组件签名校验失败".into())
}
fn delivery_url(url:&str)->String {
    url.strip_prefix("https://nuxusaurora.cn/updates/linkos/").map(|path|format!("https://space.nuxusaurora.com/updates/linkos/{path}")).unwrap_or_else(||url.into())
}
pub(crate) async fn download(client:&reqwest::Client,url:&str,limit:usize)->Result<Vec<u8>,String>{
    let mut response=client.get(delivery_url(url)).send().await.map_err(|_|"暂时无法下载游戏组件")?;
    if !response.status().is_success(){return Err("游戏组件尚未发布或暂时无法下载".into())}
    if response.content_length().is_some_and(|n|n>limit as u64){return Err("组件下载过大".into())}
    let mut bytes=Vec::new();while let Some(chunk)=response.chunk().await.map_err(|_|"组件下载中断")?{if chunk.len()>limit-bytes.len(){return Err("组件下载过大".into())}bytes.extend_from_slice(&chunk)}Ok(bytes)
}
#[cfg(test)]mod origin_tests {
    #[test]fn mirrors_transport_without_modifying_signed_manifest(){
        let old="https://nuxusaurora.cn/updates/linkos/modules/gamepad/windows-x86_64/latest.json";
        assert_eq!(super::delivery_url(old),"https://space.nuxusaurora.com/updates/linkos/modules/gamepad/windows-x86_64/latest.json");
        for other in ["https://nuxusaurora.cn/other","https://nuxusaurora.cn.evil/updates/linkos/x","https://user@nuxusaurora.cn/updates/linkos/x"]{assert_eq!(super::delivery_url(other),other)}
    }
}
pub(crate) fn download_client()->Result<reqwest::Client,String>{
    // rustls-no-provider requires initialization even before the first Wi-Fi session.
    // Keep reqwest's normal certificate/hostname verification and an existing provider.
    let _=rustls::crypto::ring::default_provider().install_default();
    reqwest::Client::builder().redirect(reqwest::redirect::Policy::none()).connect_timeout(std::time::Duration::from_secs(10)).timeout(std::time::Duration::from_secs(120)).build().map_err(|_|"下载组件不可用".into())
}
