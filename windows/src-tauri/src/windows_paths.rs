//! Paths passed to Windows Shell and CF_HDROP, independent of transfer state.
use std::path::{Path, PathBuf};

pub fn shell_path(path: &Path) -> PathBuf {
    use std::os::windows::ffi::{OsStrExt, OsStringExt};
    // Preserve UTF-16 (including unpaired surrogates); Shell/CF_HDROP need
    // backslashes and ordinary DOS/UNC names rather than Rust's verbatim names.
    let mut units: Vec<u16> = path.as_os_str().encode_wide().map(|c| {
        if c == b'/' as u16 { b'\\' as u16 } else { c }
    }).collect();
    let unc: Vec<u16> = r"\\?\UNC\".encode_utf16().collect();
    let verbatim: Vec<u16> = r"\\?\".encode_utf16().collect();
    if units.starts_with(&unc) {
        units.splice(..unc.len(), [b'\\' as u16, b'\\' as u16]);
    } else if units.starts_with(&verbatim) && units.get(5) == Some(&(b':' as u16)) {
        units.drain(..verbatim.len());
    }
    std::ffi::OsString::from_wide(&units).into()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn shell_and_file_clipboard_use_windows_separators() {
        assert_eq!(shell_path(Path::new("C:\\Users\\Test\\Documents\\LinkOS/Received/照片 1.jpg")).as_os_str(),
                   Path::new("C:\\Users\\Test\\Documents\\LinkOS\\Received\\照片 1.jpg").as_os_str());
    }

    #[test]
    fn shell_accepts_local_and_network_verbatim_paths() {
        assert_eq!(shell_path(Path::new(r"\\?\C:\收件\photo.jpg")), PathBuf::from(r"C:\收件\photo.jpg"));
        assert_eq!(shell_path(Path::new(r"\\?\UNC\server\share\photo.jpg")), PathBuf::from(r"\\server\share\photo.jpg"));
    }
}
