//! Current-user Explorer registration. No session, transport or window dependencies.
use serde::{Deserialize,Serialize};
use std::{path::{Path,PathBuf},sync::Mutex};
use winreg::{RegKey,enums::HKEY_CURRENT_USER};
pub const CLSID:&str="{EA08A10B-C380-4F80-AF85-BC7D497FA541}";
const VERB:&str="*\\shell\\LinkOS.SendDrop";
#[derive(Clone,Debug,Serialize)]pub struct Configuration{pub enabled:bool,pub registered:bool,pub available:bool,pub detail:String}
#[derive(Serialize,Deserialize)]#[serde(deny_unknown_fields)]struct Saved{version:u8,enabled:bool}
pub struct Registration{path:PathBuf,exe:PathBuf,value:Mutex<Configuration>}
fn installed(exe:&Path)->bool{
    let Some(local)=std::env::var_os("LOCALAPPDATA").map(PathBuf::from)else{return false};
    exe.file_name().is_some_and(|n|n.to_string_lossy().eq_ignore_ascii_case("linkos.exe")) && exe.parent().is_some_and(|parent|[local.join("Programs/LinkOS"),local.join("LinkOS")].iter().any(|p|p.to_string_lossy().eq_ignore_ascii_case(&parent.to_string_lossy())))
}
fn remove(root:&RegKey,path:&str)->std::io::Result<()>{match root.delete_subkey_all(path){Ok(())=>Ok(()),Err(e)if e.kind()==std::io::ErrorKind::NotFound=>Ok(()),Err(e)=>Err(e)}}
fn apply(root:&RegKey,exe:&Path,enabled:bool)->std::io::Result<()>{
    let class=format!("CLSID\\{CLSID}");
    if !enabled{remove(root,VERB)?;return remove(root,&class)}
    let server=format!("{}\\LocalServer32",class);let(key,_)=root.create_subkey(server)?;
    key.set_value("",&format!("\"{}\" --shell-drop-server",exe.display()))?;
    key.set_value("ServerExecutable",&exe.to_string_lossy().as_ref())?;
    let(key,_)=root.create_subkey(VERB)?;key.set_value("",&"发送到手机")?;
    key.set_value("NeverDefault",&"")?;
    key.set_value("Icon",&format!("\"{}\",0",exe.display()))?;key.set_value("MultiSelectModel",&"Player")?;
    let(key,_)=root.create_subkey(format!("{VERB}\\DropTarget"))?;key.set_value("CLSID",&CLSID)?;
    Ok(())
}
fn reconcile(exe:&Path,enabled:bool)->Result<(),String>{
    let user=RegKey::predef(HKEY_CURRENT_USER);let(root,_)=user.create_subkey("Software\\Classes").map_err(|_|"无法访问右键菜单设置")?;
    let result=apply(&root,exe,enabled).map_err(|_|"右键菜单设置失败，请重试".to_string());
    if result.is_err()&&enabled{let _=apply(&root,exe,false);}
    unsafe{windows::Win32::UI::Shell::SHChangeNotify(windows::Win32::UI::Shell::SHCNE_ASSOCCHANGED,windows::Win32::UI::Shell::SHCNF_IDLIST,None,None)};
    result
}
impl Registration{
    pub fn open(dir:&Path,testing:bool)->Self{
        let exe=std::env::current_exe().unwrap_or_default();let available=!testing&&installed(&exe);
        let path=dir.join("shell-send-settings.json");
        let saved:Result<bool,String>=(||{use std::io::Read;crate::runtime_config::reject_links(&path)?;match std::fs::File::open(&path){Ok(file)=>{let mut raw=Vec::new();file.take(4097).read_to_end(&mut raw).map_err(|_|"右键发送设置不可读")?;if raw.len()>4096{return Err("右键发送设置过大".into())}let s:Saved=serde_json::from_slice(&raw).map_err(|_|"右键发送设置损坏")?;if s.version!=1{return Err("右键发送设置版本无效".into())}Ok(s.enabled)},Err(e)if e.kind()==std::io::ErrorKind::NotFound=>Ok(true),Err(_)=>Err("右键发送设置不可读".into())}})();
        let mut value=Configuration{enabled:saved.as_ref().copied().unwrap_or(false),registered:false,available,detail:String::new()};
        if let Err(e)=saved{if available{let _=reconcile(&exe,false);}value.detail=e;}else if available{match reconcile(&exe,value.enabled){Ok(())=>value.registered=value.enabled,Err(e)=>value.detail=e}}else{value.detail=if testing{"测试实例不修改系统菜单"}else{"安装版可用"}.into();}
        Self{path,exe,value:Mutex::new(value)}
    }
    pub fn snapshot(&self)->Configuration{self.value.lock().unwrap().clone()}
    pub fn configure(&self,enabled:bool)->Result<Configuration,String>{
        let mut value=self.value.lock().map_err(|_|"右键菜单状态不可用")?;
        if !value.available{return Err(value.detail.clone())}
        crate::runtime_config::reject_links(&self.path)?;crate::runtime_config::reject_links(&self.path.with_extension("pending"))?;
        // Persist the user's choice first; a failed registry update is visible and retried at startup.
        crate::trust::atomic_write(&self.path,&serde_json::to_vec(&Saved{version:1,enabled}).map_err(|_|"设置编码失败")?)?;
        value.enabled=enabled;
        match reconcile(&self.exe,enabled){Ok(())=>{value.registered=enabled;value.detail.clear();Ok(value.clone())},Err(error)=>{value.registered=false;value.detail=error.clone();Err(error)}}
    }
}
#[cfg(test)]mod tests{
    use super::*;
    #[test]fn per_user_registration_handles_spaces_unicode_and_exact_removal(){
        let user=RegKey::predef(HKEY_CURRENT_USER);let path=format!("Software\\LinkOS\\Tests\\Shell-{}",std::process::id());let(root,_)=user.create_subkey(&path).unwrap();
        struct Clean(RegKey,String);impl Drop for Clean{fn drop(&mut self){let _=self.0.delete_subkey_all(&self.1);}}
        let _clean=Clean(user,path);root.create_subkey("unrelated").unwrap();let exe=Path::new("C:\\Program Files\\手机助手\\linkos.exe");
        apply(&root,exe,true).unwrap();let key=root.open_subkey(format!("CLSID\\{CLSID}\\LocalServer32")).unwrap();
        assert_eq!(key.get_value::<String,_>("").unwrap(),"\"C:\\Program Files\\手机助手\\linkos.exe\" --shell-drop-server");assert_eq!(key.get_value::<String,_>("ServerExecutable").unwrap(),exe.to_str().unwrap());
        assert_eq!(root.open_subkey(VERB).unwrap().get_value::<String,_>("MultiSelectModel").unwrap(),"Player");
        assert_eq!(root.open_subkey(VERB).unwrap().get_value::<String,_>("").unwrap(),"发送到手机");
        assert_eq!(root.open_subkey(VERB).unwrap().get_value::<String,_>("NeverDefault").unwrap(),"");
        apply(&root,Path::new("D:\\新版\\linkos.exe"),true).unwrap();assert!(key.get_value::<String,_>("").unwrap().contains("新版"));
        drop(key);apply(&root,exe,false).unwrap();apply(&root,exe,false).unwrap();assert!(root.open_subkey(VERB).is_err());assert!(root.open_subkey(format!("CLSID\\{CLSID}")).is_err());assert!(root.open_subkey("unrelated").is_ok());
    }
}
