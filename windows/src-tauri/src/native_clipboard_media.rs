//! Win32 media formats only. No session, UI, trust, or transfer state.
use super::*;
use crate::clipboard::MediaFile;
use std::{path::Path,sync::Arc,io::{Read,Write}};
use windows::Win32::UI::Shell::{DragQueryFileW,HDROP};

fn format(name:&str)->u32{let n=name.encode_utf16().chain([0]).collect::<Vec<_>>();unsafe{RegisterClipboardFormatW(windows::core::PCWSTR(n.as_ptr()))}}
unsafe fn put(kind:u32,bytes:&[u8])->Result<(),String>{
    let mem=GlobalAlloc(GMEM_MOVEABLE,bytes.len()).map_err(|_|"剪贴板内存不足")?;
    let p=GlobalLock(mem);if p.is_null(){let _=GlobalFree(Some(mem));return Err("剪贴板内存不足".into())}
    std::ptr::copy_nonoverlapping(bytes.as_ptr(),p.cast(),bytes.len());let _=GlobalUnlock(mem);
    if SetClipboardData(kind,Some(HANDLE(mem.0))).is_err(){let _=GlobalFree(Some(mem));return Err("剪贴板写入失败".into())}Ok(())
}
pub(super) unsafe fn has_origin()->bool{
    IsClipboardFormatAvailable(format("LinkOS-Origin")).is_ok()
}
pub(super) unsafe fn mark_origin(){let _=put(format("LinkOS-Origin"),b"1\0");}
pub(super) unsafe fn origin()->Result<(),String>{
    put(format("LinkOS-Origin"),b"1\0")?;
    for name in ["CanIncludeInClipboardHistory","CanUploadToCloudClipboard"]{put(format(name),&0u32.to_le_bytes())?;}Ok(())
}
unsafe fn bytes(kind:u32,max:usize)->Result<Vec<u8>,String>{
    let h=GetClipboardData(kind).map_err(|_|"剪贴板无法读取")?;let mem=windows::Win32::Foundation::HGLOBAL(h.0);
    let n=GlobalSize(mem);if n==0 || n>max{return Err("图片剪贴板超过大小限制".into())}
    let p=GlobalLock(mem);if p.is_null(){return Err("剪贴板无法读取".into())}
    let data=std::slice::from_raw_parts(p.cast::<u8>(),n).to_vec();let _=GlobalUnlock(mem);Ok(data)
}
fn png_from_dib(data:&[u8])->Result<Vec<u8>,String>{
    fn u32at(d:&[u8],n:usize)->Result<u32,String>{Ok(u32::from_le_bytes(d.get(n..n+4).ok_or("位图头无效")?.try_into().unwrap()))}
    let header=u32at(data,0)? as usize;let w=u32at(data,4)? as i32;let h=u32at(data,8)? as i32;
    let bits=u16::from_le_bytes(data.get(14..16).ok_or("位图头无效")?.try_into().unwrap());
    let compression=u32at(data,16)?;
    if ![40,108,124].contains(&header) || w<=0 || h==0 || h==i32::MIN || w>8192 || h.unsigned_abs()>8192 || w as u64*h.unsigned_abs() as u64>25_000_000 || ![24,32].contains(&bits) || ![0,3].contains(&compression) || data.get(12..14)!=Some(&1u16.to_le_bytes()) {return Err("位图格式或尺寸不支持".into())}
    let masks=if compression==3{if bits!=32 || u32at(data,40)?!=0xff0000 || u32at(data,44)?!=0xff00 || u32at(data,48)?!=0xff{return Err("位图颜色格式不支持".into())}if header==40{12}else{0}}else{0};
    let stride=((w as usize*bits as usize+31)/32)*4;let offset=header+masks;let height=h.unsigned_abs();
    if data.len()<offset+stride*height as usize{return Err("位图数据不完整".into())}
    let mut image=image::RgbaImage::new(w as u32,height);
    let alpha=compression==3 && header>=108 && u32at(data,52)?==0xff000000;
    for y in 0..height{for x in 0..w as u32{let row=if h>0{height-1-y}else{y};let n=offset+row as usize*stride+x as usize*(bits as usize/8);image.put_pixel(x,y,image::Rgba([data[n+2],data[n+1],data[n],if alpha{data[n+3]}else{255}]));}}
    let mut out=std::io::Cursor::new(Vec::new());image::DynamicImage::ImageRgba8(image).write_to(&mut out,image::ImageFormat::Png).map_err(|_|"位图编码失败")?;Ok(out.into_inner())
}
fn media_signature(path:&Path,mime:&str)->Result<(),String>{
    let mut f=std::fs::File::open(path).map_err(|_|"媒体无法读取")?;let mut head=[0u8;32];let n=f.read(&mut head).map_err(|_|"媒体无法读取")?;let h=&head[..n];
    let valid=match mime{
        "image/png"=>h.starts_with(b"\x89PNG\r\n\x1a\n"),"image/jpeg"=>h.starts_with(b"\xff\xd8\xff"),
        "image/gif"=>h.starts_with(b"GIF87a")||h.starts_with(b"GIF89a"),"image/bmp"=>h.starts_with(b"BM"),
        "image/webp"=>h.starts_with(b"RIFF")&&h.get(8..12)==Some(b"WEBP"),
        "video/mp4"|"video/3gpp"=>h.get(4..8)==Some(b"ftyp"),"video/webm"=>h.starts_with(b"\x1aE\xdf\xa3"),_=>false};
    if valid{Ok(())}else{Err("媒体内容与格式不符".into())}
}
impl NativeClipboard {
    pub(super) fn clean_media_cache(&self,root:&Path)->Result<(),String>{
        for name in ["outgoing","incoming"]{
            let dir=root.join("clipboard-media").join(name);crate::runtime_config::reject_links(&dir)?;
            if !dir.exists(){continue}
            for entry in std::fs::read_dir(&dir).map_err(|_|"临时媒体无法读取")?{
                let path=entry.map_err(|_|"临时媒体无法读取")?.path();crate::runtime_config::reject_links(&path)?;
                let file=path.file_name().and_then(|s|s.to_str()).unwrap_or("");
                let owned=if name=="outgoing"{path.file_stem().and_then(|s|s.to_str()).is_some_and(crate::transfer_protocol::valid_id)}else{file.strip_prefix(".linkos-").and_then(|s|s.strip_suffix(".partial")).is_some_and(crate::transfer_protocol::valid_id)};
                if owned && path.is_file(){std::fs::remove_file(&path).map_err(|_|"临时媒体无法清理")?;}
            }
        }Ok(())
    }
    pub(super) fn media_read(&self,dir:&Path)->Result<Option<Arc<MediaFile>>,String>{
        enum Source{File(std::path::PathBuf,String),Png(Vec<u8>),Dib(Vec<u8>)}
        // Keep the OS clipboard locked only for native enumeration/copy, never disk I/O.
        let source=unsafe{
            OpenClipboard(None).map_err(|_|"系统剪贴板正忙，请重新复制")?;let _open=Open;
            if IsClipboardFormatAvailable(format("LinkOS-Origin")).is_ok(){return Ok(None)}
            if IsClipboardFormatAvailable(15).is_ok(){
                let h=GetClipboardData(15).map_err(|_|"文件剪贴板无法读取")?;let drop=HDROP(h.0);
                if DragQueryFileW(drop,u32::MAX,None)!=1{return Err("媒体剪贴板每次支持一项".into())}
                let n=DragQueryFileW(drop,0,None) as usize;if n==0 || n>32767{return Err("文件路径无效".into())}
                let mut units=vec![0u16;n+1];if DragQueryFileW(drop,0,Some(&mut units)) as usize!=n{return Err("文件路径无效".into())}
                use std::os::windows::ffi::OsStringExt;
                let path=std::path::PathBuf::from(std::ffi::OsString::from_wide(&units[..n]));
                let c=crate::transfer_protocol::Content::for_name(path.file_name().and_then(|n|n.to_str()).unwrap_or(""),"clipboard");
                if c.mime=="application/octet-stream"{return Ok(None)}Source::File(path,c.mime)
            }else if IsClipboardFormatAvailable(format("PNG")).is_ok(){Source::Png(bytes(format("PNG"),32*1024*1024)?)}
            else if IsClipboardFormatAvailable(17).is_ok(){Source::Dib(bytes(17,128*1024*1024)?)}
            else if IsClipboardFormatAvailable(8).is_ok(){Source::Dib(bytes(8,128*1024*1024)?)}else{return Ok(None)}
        };
        crate::runtime_config::reject_links(dir)?;std::fs::create_dir_all(dir).map_err(|_|"媒体缓存无法创建")?;
        let (ext,mime)=match &source{Source::File(path,mime)=>(path.extension().and_then(|s|s.to_str()).unwrap_or("bin").to_string(),mime.clone()),_=>("png".into(),"image/png".into())};
        let path=dir.join(format!("{}.{}",crate::peripheral_protocol::random_id(),ext));
        let lease=Arc::new(MediaFile{path:path.clone(),mime:mime.clone(),remove_on_drop:true});
        let mut output=std::fs::OpenOptions::new().write(true).create_new(true).open(&path).map_err(|_|"媒体缓存无法创建")?;
        let limit=if mime.starts_with("image/"){32*1024*1024}else{256*1024*1024};
        match source{
            Source::File(source,_)=>{if let Some(root)=self.source_root.lock().unwrap().as_ref(){crate::runtime_config::reject_links(&source)?;if !source.canonicalize().map_err(|_|"复制文件无法读取")?.starts_with(root.canonicalize().map_err(|_|"测试来源目录不存在")?){return Err("测试媒体只能来自当前实例fixtures".into())}}let input=std::fs::File::open(source).map_err(|_|"复制文件无法读取")?;let m=input.metadata().map_err(|_|"复制文件无法读取")?;if !m.is_file() || m.len()>limit{return Err("媒体剪贴板超过大小限制".into())}let n=std::io::copy(&mut input.take(limit+1),&mut output).map_err(|_|"媒体缓存写入失败")?;if n>limit{return Err("媒体剪贴板超过大小限制".into())}},
            Source::Png(data)=>output.write_all(&data).map_err(|_|"媒体缓存写入失败")?,
            Source::Dib(data)=>{let png=png_from_dib(&data)?;if png.len()>limit as usize{return Err("图片剪贴板超过大小限制".into())}output.write_all(&png).map_err(|_|"媒体缓存写入失败")?;},
        }
        drop(output);media_signature(&path,&mime)?;Ok(Some(lease))
    }
    pub(super) fn media_write(&self,path:&Path,mime:&str,sequence:u32)->Result<(),String>{
        self.media_prepare(path,mime)?.commit(sequence)
    }
    pub(super) fn media_prepare(&self,path:&Path,mime:&str)->Result<Box<dyn crate::clipboard::PreparedMedia>,String>{
        media_signature(path,mime)?;
        if mime.starts_with("image/"){
            return Ok(Box::new(NativePrepared::Image(self.prepare_image(path)?)))
        }
        let owner=self.owner.load(Ordering::Relaxed);if owner==0{return Err("剪贴板窗口未就绪".into())}
        use std::os::windows::ffi::OsStrExt;
        let p=crate::windows_paths::shell_path(path);let units=p.as_os_str().encode_wide().chain([0,0]);
        let mut data=vec![0u8;20];data[..4].copy_from_slice(&20u32.to_le_bytes());data[16..20].copy_from_slice(&1u32.to_le_bytes());for n in units{data.extend_from_slice(&n.to_le_bytes());}
        Ok(Box::new(NativePrepared::File(owner,data)))
    }
}
enum NativePrepared{Image(PreparedImage),File(isize,Vec<u8>)}
impl crate::clipboard::PreparedMedia for NativePrepared{
    fn commit(self:Box<Self>,sequence:u32)->Result<(),String>{
        use crate::peripherals::PreparedPhoto;
        let (owner,data)=match *self{Self::Image(mut image)=>{image.expected_sequence=Some(sequence);return image.commit()},Self::File(owner,data)=>(owner,data)};
        unsafe{
            OpenClipboard(Some(HWND(owner as *mut _))).map_err(|_|"系统剪贴板正忙")?;let _open=Open;
            if GetClipboardSequenceNumber()!=sequence{return Err("复制内容已变化，请重新复制".into())}
            EmptyClipboard().map_err(|_|"剪贴板无法写入")?;put(15,&data)?;origin()?;
        }Ok(())
    }
}

#[cfg(test)] mod tests{
    use super::*;
    #[test]fn abandoned_media_cleanup_preserves_paste_backing_and_unknown_files(){
        let root=std::env::temp_dir().join(format!("linkos-media-cache-{}",crate::peripheral_protocol::random_id()));
        let out=root.join("clipboard-media/outgoing");let incoming=root.join("clipboard-media/incoming");std::fs::create_dir_all(&out).unwrap();std::fs::create_dir_all(&incoming).unwrap();
        let source=out.join(format!("{}.png","a".repeat(32)));let partial=incoming.join(format!(".linkos-{}.partial","b".repeat(32)));let current=incoming.join(format!("clipboard-{}.mp4","c".repeat(32)));let unknown=out.join("foreign.txt");
        for p in [&source,&partial,&current,&unknown]{std::fs::write(p,b"owned fixture").unwrap();}
        NativeClipboard::default().clean_abandoned_media(&root).unwrap();assert!(!source.exists());assert!(!partial.exists());assert!(current.exists());assert!(unknown.exists());std::fs::remove_dir_all(root).unwrap();
    }
    #[test] fn dib_bounds_and_bgr_pixels(){
        let mut dib=vec![0u8;44];dib[..4].copy_from_slice(&40u32.to_le_bytes());dib[4..8].copy_from_slice(&1i32.to_le_bytes());dib[8..12].copy_from_slice(&1i32.to_le_bytes());dib[12..14].copy_from_slice(&1u16.to_le_bytes());dib[14..16].copy_from_slice(&24u16.to_le_bytes());dib[40..43].copy_from_slice(&[30,20,10]);
        let png=png_from_dib(&dib).unwrap();assert_eq!(image::load_from_memory(&png).unwrap().to_rgb8().get_pixel(0,0).0,[10,20,30]);
        dib[4..8].copy_from_slice(&i32::MAX.to_le_bytes());assert!(png_from_dib(&dib).is_err());assert!(png_from_dib(&dib[..12]).is_err());
    }
}
