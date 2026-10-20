//! Native shell copy drag. Callers resolve a completed, current-mirror receive ID first.
use std::{path::Path,sync::Arc};
use windows::{core::PCWSTR,Win32::{Foundation::HWND,System::{Com::IDataObject,Ole::{OleInitialize,OleUninitialize,DROPEFFECT_COPY}},UI::Shell::{SHCreateItemFromParsingName,SHDoDragDrop,IShellItem,BHID_DataObject}}};

struct Apartment;
impl Apartment {fn open()->Result<Self,String>{unsafe {OleInitialize(None)}.map_err(|_|"文件拖放线程不可用")?;Ok(Self)}}
impl Drop for Apartment {fn drop(&mut self){unsafe {OleUninitialize()}}}
fn object(path:&Path)->Result<IDataObject,String>{
    crate::runtime_config::reject_links(path)?;
    if !path.is_absolute()||!path.is_file(){return Err("收件文件已不可用".into())}
    use std::os::windows::ffi::OsStrExt;
    let name:Vec<u16>=path.as_os_str().encode_wide().chain(Some(0)).collect();
    let item:IShellItem=unsafe {SHCreateItemFromParsingName(PCWSTR(name.as_ptr()),None)}.map_err(|_|"无法读取收件文件")?;
    unsafe {item.BindToHandler(None,&BHID_DataObject)}.map_err(|_|"无法准备原生文件拖放".into())
}
#[windows::core::implement(windows::Win32::System::Ole::IDropSource)]
struct DropSource {live:Arc<dyn Fn()->bool+Send+Sync>}
impl windows::Win32::System::Ole::IDropSource_Impl for DropSource_Impl {
    fn QueryContinueDrag(&self,escape:windows::core::BOOL,keys:windows::Win32::System::SystemServices::MODIFIERKEYS_FLAGS)->windows::core::HRESULT{
        use windows::Win32::{Foundation::{DRAGDROP_S_CANCEL,DRAGDROP_S_DROP,S_OK},System::SystemServices::MK_LBUTTON};
        if escape.as_bool()||!(self.live)(){DRAGDROP_S_CANCEL}else if keys.0 & MK_LBUTTON.0==0{DRAGDROP_S_DROP}else{S_OK}
    }
    fn GiveFeedback(&self,_:windows::Win32::System::Ole::DROPEFFECT)->windows::core::HRESULT{windows::Win32::Foundation::DRAGDROP_S_USEDEFAULTCURSORS}
}
pub fn copy_drag(hwnd:HWND,path:&Path,live:Arc<dyn Fn()->bool+Send+Sync>)->Result<bool,String>{
    let _apartment=Apartment::open()?;let data=object(path)?;
    let source:windows::Win32::System::Ole::IDropSource=DropSource{live}.into();
    let effect=unsafe {SHDoDragDrop(Some(hwnd),&data,&source,DROPEFFECT_COPY)}.map_err(|_|"文件拖放未完成")?;
    Ok(effect==DROPEFFECT_COPY)
}

#[cfg(test)]mod tests {
    use super::*;
    use windows::Win32::{System::{Com::{FORMATETC,DVASPECT_CONTENT,TYMED_HGLOBAL},Ole::{CF_HDROP,ReleaseStgMedium}},UI::Shell::{HDROP,DragQueryFileW}};
    #[test]fn shell_payload_contains_only_the_original_completed_file(){
        let dir=std::env::temp_dir().join(format!("linkos-mirror-drag-{}",std::process::id()));std::fs::create_dir_all(&dir).unwrap();
        let path=dir.join("原始图片-测试.bin");std::fs::write(&path,[1,2,3,4]).unwrap();
        {
            let _apartment=Apartment::open().unwrap();let data=object(&path).unwrap();
            let format=FORMATETC {cfFormat:CF_HDROP.0,ptd:std::ptr::null_mut(),dwAspect:DVASPECT_CONTENT.0,lindex:-1,tymed:TYMED_HGLOBAL.0 as u32};
            let mut medium=unsafe {data.GetData(&format)}.unwrap();
            let drop=HDROP(unsafe {medium.u.hGlobal}.0);assert_eq!(unsafe {DragQueryFileW(drop,u32::MAX,None)},1);
            let mut buffer=vec![0u16;32768];let n=unsafe {DragQueryFileW(drop,0,Some(&mut buffer))};
            assert_eq!(String::from_utf16(&buffer[..n as usize]).unwrap(),path.to_str().unwrap());
            unsafe {ReleaseStgMedium(&mut medium)};
        }
        assert_eq!(std::fs::read(&path).unwrap(),[1,2,3,4]);std::fs::remove_file(&path).unwrap();std::fs::remove_dir(&dir).unwrap();
    }
}
