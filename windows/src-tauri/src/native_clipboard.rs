use std::sync::atomic::{AtomicIsize,Ordering};
use windows::Win32::{Foundation::{HANDLE,HWND,GlobalFree},System::{Memory::{GlobalAlloc,GlobalLock,GlobalUnlock,GlobalSize,GMEM_MOVEABLE},DataExchange::{OpenClipboard,EmptyClipboard,SetClipboardData,CloseClipboard,GetClipboardData,GetClipboardSequenceNumber,IsClipboardFormatAvailable,RegisterClipboardFormatW}}};

#[derive(Default)] pub struct NativeClipboard {owner:AtomicIsize}
impl NativeClipboard {pub fn set_owner(&self,hwnd:isize){self.owner.store(hwnd,Ordering::Relaxed);}}
struct Open;
impl Drop for Open {fn drop(&mut self){unsafe{let _=CloseClipboard();}}}
impl crate::clipboard::Access for NativeClipboard {
    fn sequence(&self)->u32{unsafe{GetClipboardSequenceNumber()}}
    fn read(&self)->Result<Option<String>,String>{unsafe{
        if IsClipboardFormatAvailable(13).is_err(){return Ok(None)}
        OpenClipboard(None).map_err(|_|"剪贴板正忙")?;let _open=Open;
        let handle=GetClipboardData(13).map_err(|_|"剪贴板无法读取")?;
        let mem=windows::Win32::Foundation::HGLOBAL(handle.0);
        let bytes=GlobalSize(mem);if bytes==0 || bytes>8192{return Ok(None)}
        let ptr=GlobalLock(mem);if ptr.is_null(){return Err("剪贴板无法读取".into())}
        let units=std::slice::from_raw_parts(ptr.cast::<u16>(),bytes/2);
        let end=units.iter().position(|u|*u==0);
        let result=end.and_then(|n|String::from_utf16(&units[..n]).ok());
        let _=GlobalUnlock(mem);Ok(result)
    }}
    fn write(&self,text:&str,_sensitive:bool)->Result<(),String>{unsafe{
        let owner=self.owner.load(Ordering::Relaxed);if owner==0{return Err("剪贴板窗口未就绪".into())}
        let value=text.encode_utf16().chain(Some(0)).collect::<Vec<_>>();
        let mem=GlobalAlloc(GMEM_MOVEABLE,value.len()*2).map_err(|_|"剪贴板内存不足")?;
        let ptr=GlobalLock(mem);if ptr.is_null(){let _=GlobalFree(Some(mem));return Err("剪贴板内存不足".into())}
        std::ptr::copy_nonoverlapping(value.as_ptr(),ptr.cast(),value.len());let _=GlobalUnlock(mem);
        let result:Result<(),&str>=(||{
            OpenClipboard(Some(HWND(owner as *mut _))).map_err(|_|"剪贴板正忙")?;let _open=Open;
            EmptyClipboard().map_err(|_|"剪贴板无法写入")?;
            SetClipboardData(13,Some(HANDLE(mem.0))).map_err(|_|"剪贴板无法写入")?;
            // Tell Windows not to save remotely received text in OS history/cloud clipboard.
            for name in ["CanIncludeInClipboardHistory","CanUploadToCloudClipboard"]{
                let name=name.encode_utf16().chain(Some(0)).collect::<Vec<_>>();
                let format=RegisterClipboardFormatW(windows::core::PCWSTR(name.as_ptr()));
                if format==0{continue}
                if let Ok(flag)=GlobalAlloc(GMEM_MOVEABLE,4){
                    let ptr=GlobalLock(flag);
                    if !ptr.is_null(){*ptr.cast::<u32>()=0;let _=GlobalUnlock(flag);if SetClipboardData(format,Some(HANDLE(flag.0))).is_ok(){continue}}
                    let _=GlobalFree(Some(flag));
                }
            }Ok(())
        })();
        if result.is_err(){let _=GlobalFree(Some(mem));}result.map_err(String::from)
    }}
}
