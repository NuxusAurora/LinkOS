//! Current-user protection shared by identity and local API; no application state.
#[cfg(windows)]
fn dpapi(bytes: &[u8], encrypt: bool) -> Result<Vec<u8>, String> {
    use windows::{core::PCWSTR, Win32::{Security::Cryptography::{CryptProtectData, CryptUnprotectData, CRYPT_INTEGER_BLOB, CRYPTPROTECT_UI_FORBIDDEN}, Foundation::{HLOCAL, LocalFree}}};
    if bytes.len() > 16384 { return Err("受保护数据过大".into()); }
    let input = CRYPT_INTEGER_BLOB { cbData: bytes.len() as u32, pbData: bytes.as_ptr() as *mut u8 };
    let mut output = CRYPT_INTEGER_BLOB::default();
    unsafe {
        if encrypt { CryptProtectData(&input, PCWSTR::null(), None, None, None, CRYPTPROTECT_UI_FORBIDDEN, &mut output) }
        else { CryptUnprotectData(&input, None, None, None, None, CRYPTPROTECT_UI_FORBIDDEN, &mut output) }
        .map_err(|_| "当前 Windows 用户无法保护或解密本机数据")?;
        let result = std::slice::from_raw_parts(output.pbData, output.cbData as usize).to_vec();
        std::ptr::write_bytes(output.pbData, 0, output.cbData as usize);
        let _ = LocalFree(Some(HLOCAL(output.pbData.cast())));
        Ok(result)
    }
}
#[cfg(windows)] pub fn protect(bytes: &[u8]) -> Result<Vec<u8>, String> { dpapi(bytes, true) }
#[cfg(windows)] pub fn unprotect(bytes: &[u8]) -> Result<Vec<u8>, String> { dpapi(bytes, false) }
#[cfg(not(windows))] pub fn protect(_: &[u8]) -> Result<Vec<u8>, String> { Err("需要 Windows DPAPI".into()) }
#[cfg(not(windows))] pub fn unprotect(_: &[u8]) -> Result<Vec<u8>, String> { Err("需要 Windows DPAPI".into()) }
