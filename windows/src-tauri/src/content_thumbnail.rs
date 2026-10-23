//! Local, bounded content previews. Hub owns authorization; this adapter never opens an app UI.
use std::{path::{Path,PathBuf},process::{Command,Stdio},sync::atomic::{AtomicUsize,Ordering},time::{Duration,Instant}};
use std::os::windows::{process::CommandExt,io::AsRawHandle};
use std::{io::Read,os::windows::fs::OpenOptionsExt};
use crate::photo_preview::Preview;

const WORKER:&str="--linkos-thumbnail-worker";
const LIMIT:u64=128*1024*1024;
static ACTIVE:AtomicUsize=AtomicUsize::new(0);
#[derive(Debug,PartialEq)]
enum Kind{Image,Pdf,Office,Video}
fn kind(path:&Path)->Result<Kind,String>{
    match path.extension().and_then(|s|s.to_str()).unwrap_or("").to_ascii_lowercase().as_str(){
        "jpg"|"jpeg"|"png"|"gif"|"webp"|"bmp"=>Ok(Kind::Image),
        "pdf"=>Ok(Kind::Pdf),
        "doc"|"docx"|"xls"|"xlsx"|"ppt"|"pptx"|"odt"|"ods"|"odp"=>Ok(Kind::Office),
        "mp4"|"m4v"|"mov"|"mkv"|"avi"|"webm"|"wmv"|"3gp"=>Ok(Kind::Video),
        _=>Err("此类型请打开文件查看".into())
    }
}
fn validate(path:&Path)->Result<Kind,String>{
    if !path.is_absolute(){return Err("收件路径无效".into())}
    crate::runtime_config::reject_links(path)?;
    let k=kind(path)?;
    let m=std::fs::metadata(path).map_err(|_|"文件已被移动或删除")?;
    let limit=if k==Kind::Video{2*1024*1024*1024}else{LIMIT};
    if !m.is_file()||m.len()==0||m.len()>limit{return Err("文件为空或过大，无法生成缩略图".into())}
    if matches!(k,Kind::Pdf|Kind::Office){
        let mut header=[0u8;1024];let n=std::fs::File::open(path).and_then(|mut f|f.read(&mut header)).map_err(|_|"文件无法读取")?;
        let ext=path.extension().and_then(|s|s.to_str()).unwrap_or("").to_ascii_lowercase();
        let valid=if k==Kind::Pdf{header[..n].windows(5).any(|b|b==b"%PDF-")}else if ["doc","xls","ppt"].contains(&ext.as_str()){header[..n].starts_with(&[0xd0,0xcf,0x11,0xe0,0xa1,0xb1,0x1a,0xe1])}else{header[..n].starts_with(b"PK\x03\x04")};
        if !valid{return Err("文件格式无效或已损坏，无法预览".into())}
    }
    Ok(k)
}
struct Slot;
impl Drop for Slot{fn drop(&mut self){ACTIVE.fetch_sub(1,Ordering::SeqCst);}}
struct Scratch(PathBuf);
impl Scratch{fn clean(&self)->bool{for _ in 0..40{if std::fs::remove_dir_all(&self.0).is_ok()||!self.0.exists(){return true}std::thread::sleep(Duration::from_millis(50));}false}}
impl Drop for Scratch{fn drop(&mut self){let _=self.clean();}}
struct Job(windows::Win32::Foundation::HANDLE);
impl Drop for Job{fn drop(&mut self){unsafe{let _=windows::Win32::Foundation::CloseHandle(self.0);}}}
impl Job{
    fn stop(&self)->bool{unsafe{
        use windows::Win32::System::JobObjects::*;
        let _=TerminateJobObject(self.0,1);
        let start=Instant::now();loop{
            let mut info=JOBOBJECT_BASIC_ACCOUNTING_INFORMATION::default();
            if QueryInformationJobObject(Some(self.0),JobObjectBasicAccountingInformation,&mut info as *mut _ as _,std::mem::size_of_val(&info)as u32,None).is_ok()&&info.ActiveProcesses==0{return true}
            if start.elapsed()>Duration::from_secs(3){return false}std::thread::sleep(Duration::from_millis(20));
        }
    }}
    fn new()->Result<Self,String>{unsafe{
        use windows::Win32::System::JobObjects::*;
        let job=Self(CreateJobObjectW(None,None).map_err(|_|"无法隔离缩略图进程")?);
        let mut info=JOBOBJECT_EXTENDED_LIMIT_INFORMATION::default();
        info.BasicLimitInformation.LimitFlags=JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE|JOB_OBJECT_LIMIT_ACTIVE_PROCESS|JOB_OBJECT_LIMIT_PROCESS_MEMORY;
        info.BasicLimitInformation.ActiveProcessLimit=8;
        info.ProcessMemoryLimit=768*1024*1024;
        SetInformationJobObject(job.0,JobObjectExtendedLimitInformation,&info as *const _ as _,std::mem::size_of_val(&info) as u32).map_err(|_|"无法限制缩略图进程")?;
        Ok(job)
    }}
}
pub fn read(path:&Path)->Result<Preview,String>{
    let k=validate(path)?;
    if k==Kind::Image{return crate::photo_preview::thumbnail(path)}
    // Keep the original read-only and immovable until the worker has finished.
    let _source=std::fs::OpenOptions::new().read(true).share_mode(1).open(path).map_err(|_|"文件正被修改，无法预览")?;
    if ACTIVE.fetch_update(Ordering::SeqCst,Ordering::SeqCst,|n|if n<2{Some(n+1)}else{None}).is_err(){return Err("缩略图繁忙，请稍后重试".into())}
    let _slot=Slot;
    let root=std::env::temp_dir().join(format!("linkos-thumbnail-{}",crate::peripheral_protocol::random_id()));
    std::fs::create_dir(&root).map_err(|_|"无法创建缩略图临时目录")?;
    let scratch=Scratch(root);
    let job=Job::new()?;
    let exe=std::env::current_exe().map_err(|_|"无法启动缩略图服务")?;
    let mut child=Command::new(exe).arg(WORKER).arg(path).arg(&scratch.0)
        .stdin(Stdio::null()).stdout(Stdio::null()).stderr(Stdio::null()).creation_flags(0x08000000)
        .spawn().map_err(|_|"无法启动缩略图服务")?;
    // Worker waits for this gate; its converters cannot escape the job before assignment.
    if unsafe{windows::Win32::System::JobObjects::AssignProcessToJobObject(job.0,windows::Win32::Foundation::HANDLE(child.as_raw_handle()))}.is_err(){let _=child.kill();let _=child.wait();return Err("无法隔离缩略图服务".into())}
    if std::fs::write(scratch.0.join("ready"),b"1").is_err(){drop(job);let _=child.wait();return Err("无法启动缩略图服务".into())}
    let start=Instant::now();
    let budget=if k==Kind::Office{90}else{24};
    let result=loop{
        match child.try_wait(){
            Ok(Some(status))=>break if status.success(){crate::photo_preview::thumbnail(&scratch.0.join("preview.png"))}else{
                let error=std::fs::read(scratch.0.join("error.txt")).ok().filter(|b|b.len()<=1024).and_then(|b|String::from_utf8(b).ok()).unwrap_or_else(||"缩略图生成失败，请打开文件查看".into());Err(error)
            },
            Ok(None) if start.elapsed()<Duration::from_secs(budget)=>std::thread::sleep(Duration::from_millis(40)),
            _=>break Err("缩略图生成超时，请打开文件查看".into())
        }
    };
    let stopped=job.stop();
    drop(job); // Kill worker AND converter children before deleting their private files.
    let _=child.wait();
    if !stopped||!scratch.clean(){return Err("缩略图临时资源未能及时清理，请稍后重试".into())}
    result
}

/// Private worker branch runs before identity, single-instance locks, Tauri or API startup.
pub fn worker_entry()->bool{
    let args:Vec<_>=std::env::args_os().skip(1).collect();
    if args.first().is_none_or(|a|a!=WORKER){return false}
    let result=if args.len()==3{
        let path=PathBuf::from(&args[1]);let root=PathBuf::from(&args[2]);
        worker(&path,&root)
    }else{Err("缩略图参数无效".into())};
    if let Err(e)=result{
        if args.len()==3{let root=PathBuf::from(&args[2]);if valid_root(&root){let _=std::fs::write(root.join("error.txt"),e);}}
        std::process::exit(1)
    }
    true
}
fn valid_root(root:&Path)->bool{
    root.is_absolute()&&root.parent()==Some(std::env::temp_dir().as_path())&&root.file_name().and_then(|s|s.to_str()).is_some_and(|n|n.starts_with("linkos-thumbnail-"))&&crate::runtime_config::reject_links(root).is_ok()
}
fn worker(path:&Path,root:&Path)->Result<(),String>{
    if !valid_root(root){return Err("缩略图目录无效".into())}
    let wait=Instant::now();while !root.join("ready").is_file(){if wait.elapsed()>Duration::from_secs(5){return Err("缩略图服务未就绪".into())}std::thread::sleep(Duration::from_millis(20));}
    let k=validate(path)?;
    use windows::Win32::System::Com::{CoInitializeEx,CoUninitialize,COINIT_MULTITHREADED};
    unsafe{CoInitializeEx(None,COINIT_MULTITHREADED).ok().map_err(|_|"系统缩略图服务不可用")?;}
    struct Com;impl Drop for Com{fn drop(&mut self){unsafe{CoUninitialize()}}}let _com=Com;
    let output=root.join("preview.png");
    match k{
        Kind::Pdf=>pdf(path,&output).map_err(|_|"PDF无法预览，可能已加密或损坏".into()),
        Kind::Office=>shell(path,&output,true).or_else(|_|office(path,root,&output)),
        Kind::Video=>video(path,&output).map_err(|_|"视频无法抽帧").or_else(|_|shell(path,&output,false)).map_err(|_|"视频无法预览，可能缺少解码器或文件已损坏".into()),
        Kind::Image=>Err("图片使用原有预览服务".into())
    }
}
fn pdf(path:&Path,output:&Path)->windows::core::Result<()>{
    use windows::{Storage::{StorageFile,Streams::{InMemoryRandomAccessStream,DataReader}},Data::Pdf::{PdfDocument,PdfPageRenderOptions}};
    let path=crate::windows_paths::shell_path(path);
    let file=StorageFile::GetFileFromPathAsync(&windows::core::HSTRING::from(path.as_os_str()))?.join()?;
    let doc=PdfDocument::LoadFromFileAsync(&file)?.join()?;
    let page=doc.GetPage(0)?;let size=page.Size()?;
    if !size.Width.is_finite()||!size.Height.is_finite()||size.Width<=0.0||size.Height<=0.0{return Err(windows::core::Error::from_hresult(windows::core::HRESULT(0x80070057u32 as i32)))}
    let scale=320.0/size.Width.max(size.Height);
    let options=PdfPageRenderOptions::new()?;
    options.SetDestinationWidth((size.Width*scale).round().max(1.0)as u32)?;
    options.SetDestinationHeight((size.Height*scale).round().max(1.0)as u32)?;
    let stream=InMemoryRandomAccessStream::new()?;
    page.RenderWithOptionsToStreamAsync(&stream,&options)?.join()?;
    let len=stream.Size()?;
    if len>4*1024*1024{return Err(windows::core::Error::from_hresult(windows::core::HRESULT(0x8007000eu32 as i32)))}
    let reader=DataReader::CreateDataReader(&stream.GetInputStreamAt(0)?)?;
    reader.LoadAsync(len as u32)?.join()?;let mut bytes=vec![0;len as usize];reader.ReadBytes(&mut bytes)?;
    std::fs::write(output,bytes).map_err(|_|windows::core::Error::from_hresult(windows::core::HRESULT(0x80070005u32 as i32)))?;
    page.Close()?;Ok(())
}
fn video(path:&Path,output:&Path)->windows::core::Result<()>{
    use windows::{Storage::{StorageFile,Streams::DataReader},Media::Editing::{MediaClip,MediaComposition,VideoFramePrecision},Foundation::TimeSpan};
    let path=crate::windows_paths::shell_path(path);
    let file=StorageFile::GetFileFromPathAsync(&windows::core::HSTRING::from(path.as_os_str()))?.join()?;
    let clip=MediaClip::CreateFromFileAsync(&file)?.join()?;
    let properties=clip.GetVideoEncodingProperties()?;
    let(w,h)=(properties.Width()?,properties.Height()?);
    if w==0||h==0||w>16384||h>16384{return Err(windows::core::Error::from_hresult(windows::core::HRESULT(0x80070057u32 as i32)))}
    let scale=320.0/f64::from(w.max(h));
    let composition=MediaComposition::new()?;composition.Clips()?.Append(&clip)?;
    let duration=composition.Duration()?.Duration;
    let frame=TimeSpan{Duration:(duration/10).clamp(0,10_000_000)};
    let stream=composition.GetThumbnailAsync(frame,(f64::from(w)*scale).round().max(1.0)as i32,(f64::from(h)*scale).round().max(1.0)as i32,VideoFramePrecision::NearestFrame)?.join()?;
    let len=stream.Size()?;
    if len==0||len>4*1024*1024{return Err(windows::core::Error::from_hresult(windows::core::HRESULT(0x8007000eu32 as i32)))}
    let reader=DataReader::CreateDataReader(&stream.GetInputStreamAt(0)?)?;
    reader.LoadAsync(len as u32)?.join()?;let mut bytes=vec![0;len as usize];reader.ReadBytes(&mut bytes)?;
    std::fs::write(output,bytes).map_err(|_|windows::core::Error::from_hresult(windows::core::HRESULT(0x80070005u32 as i32)))?;
    Ok(())
}
fn has_details(rgb:&[u8])->bool{
    rgb.len()>=3&&rgb.chunks_exact(3).any(|pixel|pixel.iter().zip(&rgb[..3]).any(|(a,b)|a.abs_diff(*b)>3))
}
fn shell(path:&Path,output:&Path,reject_flat:bool)->Result<(),String>{unsafe{
    use windows::{core::PCWSTR,Win32::{UI::Shell::{SHCreateItemFromParsingName,IShellItemImageFactory,SIIGBF_THUMBNAILONLY,SIIGBF_BIGGERSIZEOK},Foundation::SIZE,Graphics::Gdi::*}};
    use std::os::windows::ffi::OsStrExt;
    let path=crate::windows_paths::shell_path(path);let name:Vec<_>=path.as_os_str().encode_wide().chain([0]).collect();
    let factory:IShellItemImageFactory=SHCreateItemFromParsingName(PCWSTR(name.as_ptr()),None).map_err(|_|"系统预览不可用")?;
    let bitmap=factory.GetImage(SIZE{cx:320,cy:320},SIIGBF_THUMBNAILONLY|SIIGBF_BIGGERSIZEOK).map_err(|_|"系统没有此格式的内容预览组件")?;
    struct Bitmap(HBITMAP);impl Drop for Bitmap{fn drop(&mut self){unsafe{let _=DeleteObject(self.0.into());}}}let bitmap=Bitmap(bitmap);
    let mut object=BITMAP::default();if GetObjectW(bitmap.0.into(),std::mem::size_of_val(&object)as i32,Some(&mut object as *mut _ as _))==0{return Err("无法读取系统缩略图".into())}
    let(w,h)=(object.bmWidth,object.bmHeight.abs());if w<=0||h<=0||w>2048||h>2048{return Err("系统缩略图尺寸无效".into())}
    let dc=CreateCompatibleDC(None);if dc.is_invalid(){return Err("系统图像服务不可用".into())}
    struct Dc(HDC);impl Drop for Dc{fn drop(&mut self){unsafe{let _=DeleteDC(self.0);}}}let dc=Dc(dc);
    let mut info=BITMAPINFO::default();info.bmiHeader.biSize=std::mem::size_of::<BITMAPINFOHEADER>()as u32;info.bmiHeader.biWidth=w;info.bmiHeader.biHeight=-h;info.bmiHeader.biPlanes=1;info.bmiHeader.biBitCount=32;info.bmiHeader.biCompression=BI_RGB.0;
    let mut bytes=vec![0u8;(w*h*4)as usize];if GetDIBits(dc.0,bitmap.0,0,h as u32,Some(bytes.as_mut_ptr()as _),&mut info,DIB_RGB_COLORS)!=h{return Err("无法读取系统缩略图".into())}
    let rgb:Vec<u8>=bytes.chunks_exact(4).flat_map(|p|[p[2],p[1],p[0]]).collect();
    // Some installed Office providers return a valid HBITMAP containing only black.
    // Re-render those through the document engine; real blank pages remain valid there.
    if reject_flat&&!has_details(&rgb){return Err("系统预览未提供文档画面".into())}
    let image=image::RgbImage::from_raw(w as u32,h as u32,rgb).ok_or("系统缩略图无效")?;
    image.save(output).map_err(|_|"无法保存缩略图".into())
}}
fn libreoffice()->Option<PathBuf>{
    // Only known installation roots / App Paths; never execute a received file or search cwd.
    for hive in [winreg::enums::HKEY_CURRENT_USER,winreg::enums::HKEY_LOCAL_MACHINE]{
        if let Ok(key)=winreg::RegKey::predef(hive).open_subkey("Software\\Microsoft\\Windows\\CurrentVersion\\App Paths\\soffice.exe"){
            if let Ok(value)=key.get_value::<String,_>(""){let p=PathBuf::from(value.trim_matches('"'));if p.is_absolute()&&p.is_file(){return Some(p)}}
        }
    }
    for var in ["ProgramFiles","ProgramFiles(x86)","LOCALAPPDATA"]{
        if let Some(root)=std::env::var_os(var){let root=PathBuf::from(root);let root=if var=="LOCALAPPDATA"{root.join("Programs")}else{root};
            if let Ok(entries)=std::fs::read_dir(root){for entry in entries.flatten().take(256){if entry.file_name().to_string_lossy().starts_with("LibreOffice"){
                let p=entry.path().join("program/soffice.exe");if p.is_file(){return Some(p)}
            }}}
        }
    }None
}
fn office(path:&Path,root:&Path,output:&Path)->Result<(),String>{
    let exe=libreoffice().ok_or("Office缩略图需要Office预览组件或LibreOffice")?;
    let profile=root.join("profile");std::fs::create_dir(&profile).map_err(|_|"无法创建文档预览目录")?;
    let user=profile.join("user");std::fs::create_dir(&user).map_err(|_|"无法创建文档预览目录")?;
    std::fs::write(user.join("registrymodifications.xcu"),OFFICE_PROFILE).map_err(|_|"无法配置文档预览")?;
    let uri=tauri::Url::from_directory_path(&profile).map_err(|_|"文档预览目录无效")?;
    // Convert a private copy: converters may create lock/recovery sidecars.
    let inputs=root.join("input");std::fs::create_dir(&inputs).map_err(|_|"无法创建文档预览目录")?;
    let source=inputs.join(path.file_name().ok_or("文件名无效")?);
    std::fs::copy(path,&source).map_err(|_|"无法读取Office文件")?;
    let status=Command::new(exe).arg(format!("-env:UserInstallation={uri}")).args(["--headless","--nologo","--nodefault","--norestore","--convert-to","pdf","--outdir"]).arg(root).arg(&source)
        .stdin(Stdio::null()).stdout(Stdio::null()).stderr(Stdio::null()).creation_flags(0x08000000).status().map_err(|_|"无法使用LibreOffice生成缩略图")?;
    if !status.success(){return Err("Office文件无法预览，可能已加密或损坏".into())}
    let mut filename=path.file_stem().ok_or("文件名无效")?.to_os_string();filename.push(".pdf");
    let converted=root.join(filename);
    if std::fs::metadata(&converted).map(|m|m.len()>LIMIT).unwrap_or(true){return Err("Office文件转换失败或过大".into())}
    pdf(&converted,output).map_err(|_|"Office文件无法预览，可能已加密或损坏".into())
}

const OFFICE_PROFILE:&str=r#"<?xml version="1.0" encoding="UTF-8"?>
<oor:items xmlns:oor="http://openoffice.org/2001/registry">
<item oor:path="/org.openoffice.Office.Common/Security/Scripting">
<prop oor:name="DisableMacrosExecution" oor:op="fuse"><value>true</value></prop>
<prop oor:name="DisableActiveContent" oor:op="fuse"><value>true</value></prop>
<prop oor:name="BlockUntrustedRefererLinks" oor:op="fuse"><value>true</value></prop>
</item>
<item oor:path="/org.openoffice.Office.Writer/Content/Update"><prop oor:name="Link" oor:op="fuse"><value>2</value></prop><prop oor:name="Field" oor:op="fuse"><value>false</value></prop><prop oor:name="Chart" oor:op="fuse"><value>false</value></prop></item>
<item oor:path="/org.openoffice.Office.Calc/Content/Update"><prop oor:name="Link" oor:op="fuse"><value>1</value></prop></item>
</oor:items>"#;

#[cfg(test)]mod tests{
    use super::*;
    #[test]fn formats_are_explicit_and_case_insensitive(){
        for ext in ["PDF","doc","docx","xls","xlsx","ppt","pptx","odt","ods","odp","mp4","mov","mkv","webm","wmv","avi","3gp"]{assert!(kind(Path::new(&format!("file.{ext}"))).is_ok())}
        for ext in ["exe","html","svg","url","docm","xlsm"]{assert!(kind(Path::new(&format!("file.{ext}"))).is_err())}
        assert!(validate(Path::new("relative.pdf")).is_err());
    }
    #[test]fn worker_root_cannot_be_arbitrary(){assert!(!valid_root(Path::new("C:/")));assert!(!valid_root(Path::new("relative")));}
    #[test]fn blank_office_provider_bitmaps_require_document_rendering(){
        assert!(!has_details(&[0;36]));assert!(!has_details(&[255;36]));
        assert!(!has_details(&[0,0,0,1,2,3]));assert!(has_details(&[255,255,255,35,112,160]));
    }
    #[test]fn rejects_disguised_office_and_pdf_before_starting_a_renderer(){
        let dir=std::env::temp_dir().join(format!("linkos-signature-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir(&dir).unwrap();
        for ext in ["doc","docx","xls","xlsx","ppt","pptx","pdf"]{let p=dir.join(format!("broken.{ext}"));std::fs::write(&p,b"plain text is not a document container").unwrap();assert!(validate(&p).unwrap_err().contains("损坏"));}
        let pdf=dir.join("page.pdf");std::fs::write(&pdf,b"%PDF-1.4\nfirst header").unwrap();assert_eq!(validate(&pdf).unwrap(),Kind::Pdf);
        let xlsx=dir.join("sheet.xlsx");std::fs::write(&xlsx,b"PK\x03\x04zip header").unwrap();assert_eq!(validate(&xlsx).unwrap(),Kind::Office);
        std::fs::remove_dir_all(dir).unwrap();
    }
}
