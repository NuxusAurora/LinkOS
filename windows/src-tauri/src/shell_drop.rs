//! STA COM local server: Explorer gives one IDataObject for the complete selection.
use std::{ffi::c_void,sync::{Arc,Mutex},time::{Duration,Instant}};
use windows::{core::{Interface,GUID,IUnknown,Ref},Win32::{Foundation::{CLASS_E_NOAGGREGATION,E_INVALIDARG,E_POINTER,POINTL},System::{Com::{IDataObject,IClassFactory,IClassFactory_Impl,FORMATETC,DVASPECT_CONTENT,TYMED_HGLOBAL,CoRegisterClassObject,CoRevokeClassObject,CLSCTX_LOCAL_SERVER,REGCLS_MULTIPLEUSE},Ole::{IDropTarget,IDropTarget_Impl,OleInitialize,OleUninitialize,ReleaseStgMedium,CF_HDROP,DROPEFFECT,DROPEFFECT_COPY,DROPEFFECT_NONE},SystemServices::MODIFIERKEYS_FLAGS},UI::{Shell::{DragQueryFileW,HDROP},WindowsAndMessaging::{MSG,PeekMessageW,TranslateMessage,DispatchMessageW,PM_REMOVE}}}};
pub const CLASS:GUID=GUID::from_u128(0xea08a10b_c380_4f80_af85_bc7d497fa541);
type Selection=Arc<Mutex<Option<Result<Vec<String>,String>>>>;
fn format()->FORMATETC{FORMATETC{cfFormat:CF_HDROP.0,ptd:std::ptr::null_mut(),dwAspect:DVASPECT_CONTENT.0,lindex:-1,tymed:TYMED_HGLOBAL.0 as u32}}
pub fn selection(data:&IDataObject)->Result<Vec<String>,String>{
    let mut medium=unsafe{data.GetData(&format())}.map_err(|_|"此选择不包含本机文件")?;
    struct Medium<'a>(&'a mut windows::Win32::System::Com::STGMEDIUM);impl Drop for Medium<'_>{fn drop(&mut self){unsafe{ReleaseStgMedium(self.0)}}}
    let guard=Medium(&mut medium);if guard.0.tymed!=TYMED_HGLOBAL.0 as u32{return Err("文件选择格式无效".into())}let drop=HDROP(unsafe{guard.0.u.hGlobal}.0);
    let count=unsafe{DragQueryFileW(drop,u32::MAX,None)};if count==0||count>20{return Err("每次请选择 1–20 个文件".into())}
    let mut paths=Vec::new();let mut total=0;
    for index in 0..count{let len=unsafe{DragQueryFileW(drop,index,None)};if len==0||len>4096{return Err("文件路径过长".into())}let mut text=vec![0u16;len as usize+1];let n=unsafe{DragQueryFileW(drop,index,Some(&mut text))};if n!=len{return Err("无法读取完整文件选择".into())}let path=String::from_utf16(&text[..n as usize]).map_err(|_|"文件路径编码不支持")?;total+=path.len();if total>12000{return Err("文件路径过长，请减少所选文件".into())}paths.push(path);}Ok(paths)
}
#[windows::core::implement(IDropTarget)]struct Target{result:Selection}
impl IDropTarget_Impl for Target_Impl{
    fn DragEnter(&self,data:Ref<IDataObject>,_:MODIFIERKEYS_FLAGS,_:&POINTL,effect:*mut DROPEFFECT)->windows::core::Result<()>{if effect.is_null(){return Err(E_POINTER.into())}let supported=data.as_ref().is_some_and(|data|unsafe{data.QueryGetData(&format())}.is_ok());unsafe{*effect=if supported{DROPEFFECT_COPY}else{DROPEFFECT_NONE}};Ok(())}
    fn DragOver(&self,_:MODIFIERKEYS_FLAGS,_:&POINTL,effect:*mut DROPEFFECT)->windows::core::Result<()>{if effect.is_null(){return Err(E_POINTER.into())}unsafe{*effect=DROPEFFECT_COPY};Ok(())}
    fn DragLeave(&self)->windows::core::Result<()>{Ok(())}
    fn Drop(&self,data:Ref<IDataObject>,_:MODIFIERKEYS_FLAGS,_:&POINTL,effect:*mut DROPEFFECT)->windows::core::Result<()>{
        if effect.is_null(){return Err(E_POINTER.into())}unsafe{*effect=DROPEFFECT_NONE};let data=data.as_ref().ok_or(E_POINTER)?;
        let mut result=self.result.lock().map_err(|_|windows::core::Error::from(E_INVALIDARG))?;
        if result.is_some(){return Err(E_INVALIDARG.into())}let paths=selection(data);let accepted=paths.is_ok();*result=Some(paths);if accepted{unsafe{*effect=DROPEFFECT_COPY};}Ok(())
    }
}
#[windows::core::implement(IClassFactory)]struct Factory{result:Selection}
impl IClassFactory_Impl for Factory_Impl{
    fn CreateInstance(&self,outer:Ref<IUnknown>,iid:*const GUID,object:*mut *mut c_void)->windows::core::Result<()>{
        if object.is_null()||iid.is_null(){return Err(E_POINTER.into())}unsafe{*object=std::ptr::null_mut()};if outer.as_ref().is_some(){return Err(CLASS_E_NOAGGREGATION.into())}
        let target:IDropTarget=Target{result:self.result.clone()}.into();unsafe{target.query(iid,object)}.ok()
    }
    fn LockServer(&self,_:windows::core::BOOL)->windows::core::Result<()>{Ok(())}
}
pub fn run()->Result<Vec<String>,String>{
    unsafe{OleInitialize(None)}.map_err(|_|"右键发送线程不可用")?;struct Apartment;impl Drop for Apartment{fn drop(&mut self){unsafe{OleUninitialize()}}}let _apartment=Apartment;
    let result:Selection=Arc::new(Mutex::new(None));let factory:IClassFactory=Factory{result:result.clone()}.into();
    let cookie=unsafe{CoRegisterClassObject(&CLASS,&factory,CLSCTX_LOCAL_SERVER,REGCLS_MULTIPLEUSE)}.map_err(|_|"无法连接资源管理器")?;
    struct Cookie(u32);impl Drop for Cookie{fn drop(&mut self){let _=unsafe{CoRevokeClassObject(self.0)};}}let _cookie=Cookie(cookie);
    let deadline=Instant::now()+Duration::from_secs(55);let mut received=None;
    loop{let mut msg=MSG::default();while unsafe{PeekMessageW(&mut msg,None,0,0,PM_REMOVE)}.as_bool(){unsafe{let _=TranslateMessage(&msg);DispatchMessageW(&msg);}}
        if result.lock().unwrap().is_some(){let since=received.get_or_insert_with(Instant::now);if since.elapsed()>Duration::from_millis(250){return result.lock().unwrap().take().unwrap()}}
        if Instant::now()>deadline{return Err("未收到文件选择，请重新右键发送".into())}std::thread::sleep(Duration::from_millis(10));
    }
}
#[cfg(test)]mod tests{
    use super::*;
    use windows::{core::PCWSTR,Win32::{System::Com::CoTaskMemFree,UI::Shell::{SHParseDisplayName,SHCreateShellItemArrayFromIDLists,BHID_DataObject,Common::ITEMIDLIST}}};
    #[test]fn real_shell_multi_selection_preserves_unicode_and_copies_only(){
        unsafe{OleInitialize(None)}.unwrap();let dir=std::env::temp_dir().join(format!("linkos-shell-drop-{}",std::process::id()));std::fs::create_dir_all(&dir).unwrap();let mut pidls=Vec::<*const ITEMIDLIST>::new();let mut paths=Vec::new();
        for name in ["file one.txt","中文 🐦.bin"]{let p=dir.join(name);std::fs::write(&p,b"original").unwrap();let text=p.to_str().unwrap().to_string();let wide:Vec<u16>=text.encode_utf16().chain(Some(0)).collect();let mut pidl=std::ptr::null_mut();unsafe{SHParseDisplayName(PCWSTR(wide.as_ptr()),None,&mut pidl,0,None)}.unwrap();pidls.push(pidl);paths.push(text);}
        {let array=unsafe{SHCreateShellItemArrayFromIDLists(&pidls)}.unwrap();let data:IDataObject=unsafe{array.BindToHandler(None,&BHID_DataObject)}.unwrap();assert_eq!(selection(&data).unwrap(),paths);
        let result=Arc::new(Mutex::new(None));let factory:IClassFactory=Factory{result:result.clone()}.into();let target:IDropTarget=unsafe{factory.CreateInstance(None)}.unwrap();let mut effect=DROPEFFECT_COPY;unsafe{target.DragEnter(&data,MODIFIERKEYS_FLAGS(0),POINTL::default(),&mut effect)}.unwrap();unsafe{target.Drop(&data,MODIFIERKEYS_FLAGS(0),POINTL::default(),&mut effect)}.unwrap();assert_eq!(effect,DROPEFFECT_COPY);assert_eq!(result.lock().unwrap().take().unwrap().unwrap(),paths);}
        for pidl in pidls{unsafe{CoTaskMemFree(Some(pidl as *const c_void))}}for p in &paths{assert_eq!(std::fs::read(p).unwrap(),b"original")}std::fs::remove_dir_all(dir).unwrap();unsafe{OleUninitialize()};
    }
}
