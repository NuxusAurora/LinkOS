use std::sync::atomic::{AtomicIsize, Ordering};
#[path="native_clipboard_media.rs"]
mod media;
use windows::Win32::{
    Foundation::{GlobalFree, HANDLE, HWND},
    System::{
        DataExchange::{
            CloseClipboard, EmptyClipboard, GetClipboardData, GetClipboardSequenceNumber,
            IsClipboardFormatAvailable, OpenClipboard, RegisterClipboardFormatW, SetClipboardData,
        },
        Memory::{GlobalAlloc, GlobalLock, GlobalSize, GlobalUnlock, GMEM_MOVEABLE},
    },
};

#[derive(Default)]
pub struct NativeClipboard {
    owner: AtomicIsize,
    source_root:std::sync::Mutex<Option<std::path::PathBuf>>,
}
impl NativeClipboard {
    pub fn set_owner(&self, hwnd: isize) {
        self.owner.store(hwnd, Ordering::Relaxed);
    }
    pub fn confine_sources(&self,root:std::path::PathBuf){*self.source_root.lock().unwrap()=Some(root);}
    pub fn clean_abandoned_media(&self,root:&std::path::Path)->Result<(),String>{self.clean_media_cache(root)}
}
struct Open;
impl NativeClipboard {
    fn prepare_image(
        &self,
        path: &std::path::Path,
    ) -> Result<PreparedImage, String> {
        use image::ImageDecoder;
        let owner = self.owner.load(Ordering::Relaxed);
        if owner == 0 {
            return Err("剪贴板窗口未就绪".into());
        }
        if std::fs::metadata(path).map_err(|_| "照片无法读取")?.len() > 32 * 1024 * 1024 {
            return Err("照片超过图片剪贴板大小限制".into());
        }
        let mut reader = image::ImageReader::open(path)
            .map_err(|_| "照片无法读取")?
            .with_guessed_format()
            .map_err(|_| "照片格式错误")?;
        let mut limits = image::Limits::default();
        limits.max_image_width = Some(8192);
        limits.max_image_height = Some(8192);
        limits.max_alloc = Some(128 * 1024 * 1024);
        reader.limits(limits);
        let mut decoder = reader.into_decoder().map_err(|_| "照片格式错误")?;
        let (w, h) = decoder.dimensions();
        if u64::from(w) * u64::from(h) > 25_000_000 {
            return Err("照片分辨率超过剪贴板限制".into());
        }
        let orientation = decoder.orientation().map_err(|_| "照片方向无法读取")?;
        let mut image = image::DynamicImage::from_decoder(decoder).map_err(|_| "照片无法解码")?;
        image.apply_orientation(orientation);
        let rgb = image.to_rgb8();
        let (w, h) = rgb.dimensions();
        let stride = (w as usize * 3 + 3) & !3;
        let mut dib = vec![0u8; 40 + stride * h as usize];
        dib[0..4].copy_from_slice(&40u32.to_le_bytes());
        dib[4..8].copy_from_slice(&(w as i32).to_le_bytes());
        dib[8..12].copy_from_slice(&(h as i32).to_le_bytes());
        dib[12..14].copy_from_slice(&1u16.to_le_bytes());
        dib[14..16].copy_from_slice(&24u16.to_le_bytes());
        for y in 0..h {
            for x in 0..w {
                let p = rgb.get_pixel(x, y).0;
                let offset = 40 + (h - 1 - y) as usize * stride + x as usize * 3;
                dib[offset..offset + 3].copy_from_slice(&[p[2], p[1], p[0]]);
            }
        }
        let mut png = std::io::Cursor::new(Vec::new());
        image
            .write_to(&mut png, image::ImageFormat::Png)
            .map_err(|_| "图片剪贴板编码失败")?;
        use std::os::windows::ffi::OsStrExt;
        let shell_path = crate::windows_paths::shell_path(path);
        let units = shell_path
            .as_os_str()
            .encode_wide()
            .chain([0, 0])
            .collect::<Vec<_>>();
        let mut drop = vec![0u8; 20];
        drop[0..4].copy_from_slice(&20u32.to_le_bytes());
        drop[16..20].copy_from_slice(&1u32.to_le_bytes());
        for u in units {
            drop.extend_from_slice(&u.to_le_bytes());
        }
        Ok(PreparedImage {
            owner,
            dib,
            png: png.into_inner(),
            drop,
            expected_sequence:None,
        })
    }
}
impl crate::peripherals::PhotoAccess for NativeClipboard {
    fn prepare(&self,path:&std::path::Path)->Result<Box<dyn crate::peripherals::PreparedPhoto>,String>{Ok(Box::new(self.prepare_image(path)?))}
}
struct PreparedImage {
    owner: isize,
    dib: Vec<u8>,
    png: Vec<u8>,
    drop: Vec<u8>,
    expected_sequence:Option<u32>,
}
impl crate::peripherals::PreparedPhoto for PreparedImage {
    fn commit(&self) -> Result<(), String> {
        let Self {
            owner,
            dib,
            png,
            drop,
            expected_sequence,
        } = self;
        unsafe {
            OpenClipboard(Some(HWND(*owner as *mut _)))
                .map_err(|_| "剪贴板正忙，可稍后重新复制")?;
            let _open = Open;
            if expected_sequence.is_some_and(|n|n!=GetClipboardSequenceNumber()){return Err("复制内容已变化，请重新复制".into())}
            EmptyClipboard().map_err(|_| "剪贴板无法写入")?;
            fn put(format: u32, bytes: &[u8]) -> Result<(), String> {
                unsafe {
                    let mem =
                        GlobalAlloc(GMEM_MOVEABLE, bytes.len()).map_err(|_| "剪贴板内存不足")?;
                    let ptr = GlobalLock(mem);
                    if ptr.is_null() {
                        let _ = GlobalFree(Some(mem));
                        return Err("剪贴板内存不足".into());
                    }
                    std::ptr::copy_nonoverlapping(bytes.as_ptr(), ptr.cast(), bytes.len());
                    let _ = GlobalUnlock(mem);
                    if SetClipboardData(format, Some(HANDLE(mem.0))).is_err() {
                        let _ = GlobalFree(Some(mem));
                        return Err("剪贴板无法写入".into());
                    }
                    Ok(())
                }
            }
            put(8, &dib)?;
            put(15, &drop)?;
            media::origin()?;
            let png_name = "PNG".encode_utf16().chain([0]).collect::<Vec<_>>();
            let format = RegisterClipboardFormatW(windows::core::PCWSTR(png_name.as_ptr()));
            if format != 0 {
                put(format, png)?;
            }
            for name in ["CanIncludeInClipboardHistory", "CanUploadToCloudClipboard"] {
                let units = name.encode_utf16().chain([0]).collect::<Vec<_>>();
                let f = RegisterClipboardFormatW(windows::core::PCWSTR(units.as_ptr()));
                if f != 0 {
                    let _ = put(f, &0u32.to_le_bytes());
                }
            }
        }
        Ok(())
    }
}
impl Drop for Open {
    fn drop(&mut self) {
        unsafe {
            let _ = CloseClipboard();
        }
    }
}
#[cfg(test)]
mod photo_tests {
    use super::*;
    use crate::peripherals::PhotoAccess;
    #[test]
    fn prepare_actual_image_and_reject_corruption_without_opening_clipboard() {
        let root = std::env::temp_dir().join(format!(
            "linkos-photo-{}",
            crate::peripheral_protocol::random_id()
        ));
        std::fs::create_dir_all(&root).unwrap();
        let path = root.join("photo.jpg");
        let image = image::RgbImage::from_pixel(9, 7, image::Rgb([12, 45, 210]));
        image.save(&path).unwrap();
        let clipboard = NativeClipboard::default();
        assert!(clipboard.prepare(&path).is_err());
        clipboard.set_owner(1);
        let prepared = clipboard.prepare(&path).unwrap();
        drop(prepared); // Never commit: preserves the user's clipboard.
        std::fs::write(&path, b"invalid jpeg").unwrap();
        assert!(clipboard.prepare(&path).is_err());
        std::fs::remove_dir_all(root).unwrap();
    }

    // Explicit desktop-exclusive acceptance: this writes the system clipboard
    // and leaves a known image there for an actual Paint / Explorer paste.
    #[test]
    #[ignore = "requires exclusive desktop/clipboard test ticket"]
    fn actual_system_photo_clipboard_and_file_location() {
        use std::os::windows::ffi::OsStrExt;
        #[link(name = "user32")]
        unsafe extern "system" {
            fn CreateWindowExW(ex: u32, class: *const u16, title: *const u16, style: u32,
                x: i32, y: i32, w: i32, h: i32, parent: isize, menu: isize,
                instance: isize, param: *const std::ffi::c_void) -> isize;
            fn DestroyWindow(window: isize) -> i32;
        }
        struct Owner(isize);
        impl Drop for Owner {
            fn drop(&mut self) { unsafe { DestroyWindow(self.0); } }
        }
        let class: Vec<u16> = "STATIC".encode_utf16().chain([0]).collect();
        let owner = Owner(unsafe { CreateWindowExW(0, class.as_ptr(), class.as_ptr(), 0,
            0, 0, 0, 0, 0, 0, 0, std::ptr::null()) });
        assert_ne!(owner.0, 0);
        let root = std::env::temp_dir().join("LinkOS-photo-shell-acceptance");
        std::fs::create_dir_all(root.join("Received")).unwrap();
        let mixed = root.join("Received/照片 1.png");
        image::RgbImage::from_pixel(9, 7, image::Rgb([12, 45, 210])).save(&mixed).unwrap();
        let clipboard = NativeClipboard::default();
        clipboard.set_owner(owner.0);
        clipboard.prepare(&mixed).unwrap().commit().unwrap();
        unsafe {
            OpenClipboard(Some(HWND(owner.0 as *mut _))).unwrap();
            let _open = Open;
            let handle = GetClipboardData(15).unwrap();
            let mem = windows::Win32::Foundation::HGLOBAL(handle.0);
            let ptr = GlobalLock(mem);
            assert!(!ptr.is_null());
            let bytes = std::slice::from_raw_parts(ptr.cast::<u8>(), GlobalSize(mem));
            assert_eq!(&bytes[..4], &20u32.to_le_bytes());
            assert_eq!(&bytes[16..20], &1u32.to_le_bytes());
            let units: Vec<u16> = bytes[20..].chunks_exact(2)
                .map(|p| u16::from_le_bytes([p[0], p[1]])).collect();
            let expected: Vec<u16> = crate::windows_paths::shell_path(&mixed)
                .as_os_str().encode_wide().chain([0, 0]).collect();
            assert_eq!(units, expected);
            assert!(!units.contains(&(b'/' as u16)));
            let _ = GlobalUnlock(mem);
            let handle = GetClipboardData(8).unwrap();
            let mem = windows::Win32::Foundation::HGLOBAL(handle.0);
            let ptr = GlobalLock(mem);
            let bytes = std::slice::from_raw_parts(ptr.cast::<u8>(), GlobalSize(mem));
            assert_eq!(&bytes[4..8], &9i32.to_le_bytes());
            assert_eq!(&bytes[8..12], &7i32.to_le_bytes());
            assert_eq!(&bytes[40..43], &[210, 45, 12]);
            let _ = GlobalUnlock(mem);
        }
        crate::media_bridge::open(&mixed, true).unwrap();
        println!("SHELL_PHOTO_FIXTURE={}", mixed.display());
    }
}
impl crate::clipboard::Access for NativeClipboard {
    fn read_media(&self,dir:&std::path::Path)->Result<Option<std::sync::Arc<crate::clipboard::MediaFile>>,String>{self.media_read(dir)}
    fn write_media(&self,path:&std::path::Path,mime:&str,sequence:u32)->Result<(),String>{self.media_write(path,mime,sequence)}
    fn prepare_media(&self,path:&std::path::Path,mime:&str)->Result<Option<Box<dyn crate::clipboard::PreparedMedia>>,String>{Ok(Some(self.media_prepare(path,mime)?))}
    fn sequence(&self) -> u32 {
        unsafe { GetClipboardSequenceNumber() }
    }
    fn read(&self) -> Result<Option<String>, String> {
        unsafe {
            if IsClipboardFormatAvailable(13).is_err() {
                return Ok(None);
            }
            OpenClipboard(None).map_err(|_| "剪贴板正忙")?;
            let _open = Open;
            if media::has_origin(){return Ok(None)}
            let handle = GetClipboardData(13).map_err(|_| "剪贴板无法读取")?;
            let mem = windows::Win32::Foundation::HGLOBAL(handle.0);
            let bytes = GlobalSize(mem);
            if bytes == 0 || bytes > 8192 {
                return Ok(None);
            }
            let ptr = GlobalLock(mem);
            if ptr.is_null() {
                return Err("剪贴板无法读取".into());
            }
            let units = std::slice::from_raw_parts(ptr.cast::<u16>(), bytes / 2);
            let end = units.iter().position(|u| *u == 0);
            let result = end.and_then(|n| String::from_utf16(&units[..n]).ok());
            let _ = GlobalUnlock(mem);
            Ok(result)
        }
    }
    fn write(&self, text: &str, _sensitive: bool) -> Result<(), String> {
        unsafe {
            let owner = self.owner.load(Ordering::Relaxed);
            if owner == 0 {
                return Err("剪贴板窗口未就绪".into());
            }
            let value = text.encode_utf16().chain(Some(0)).collect::<Vec<_>>();
            let mem = GlobalAlloc(GMEM_MOVEABLE, value.len() * 2).map_err(|_| "剪贴板内存不足")?;
            let ptr = GlobalLock(mem);
            if ptr.is_null() {
                let _ = GlobalFree(Some(mem));
                return Err("剪贴板内存不足".into());
            }
            std::ptr::copy_nonoverlapping(value.as_ptr(), ptr.cast(), value.len());
            let _ = GlobalUnlock(mem);
            let result: Result<(), &str> = (|| {
                OpenClipboard(Some(HWND(owner as *mut _))).map_err(|_| "剪贴板正忙")?;
                let _open = Open;
                EmptyClipboard().map_err(|_| "剪贴板无法写入")?;
                SetClipboardData(13, Some(HANDLE(mem.0))).map_err(|_| "剪贴板无法写入")?;
                // Mark incoming data before releasing the native clipboard lock.
                media::mark_origin();
                // Tell Windows not to save remotely received text in OS history/cloud clipboard.
                for name in ["CanIncludeInClipboardHistory", "CanUploadToCloudClipboard"] {
                    let name = name.encode_utf16().chain(Some(0)).collect::<Vec<_>>();
                    let format = RegisterClipboardFormatW(windows::core::PCWSTR(name.as_ptr()));
                    if format == 0 {
                        continue;
                    }
                    if let Ok(flag) = GlobalAlloc(GMEM_MOVEABLE, 4) {
                        let ptr = GlobalLock(flag);
                        if !ptr.is_null() {
                            *ptr.cast::<u32>() = 0;
                            let _ = GlobalUnlock(flag);
                            if SetClipboardData(format, Some(HANDLE(flag.0))).is_ok() {
                                continue;
                            }
                        }
                        let _ = GlobalFree(Some(flag));
                    }
                }
                Ok(())
            })();
            if result.is_err() {
                let _ = GlobalFree(Some(mem));
            }
            result.map_err(String::from)
        }
    }
}
