use serde::Serialize;
use std::{path::{Path,PathBuf},time::UNIX_EPOCH};
#[derive(Serialize)]pub struct FileEntry {pub name:String,pub path:String,pub directory:bool,pub size:u64,pub modified:u64}
fn entry(path:&Path)->Option<FileEntry> {
    let meta=std::fs::symlink_metadata(path).ok()?;
    #[cfg(windows)] {use std::os::windows::fs::MetadataExt;if meta.file_attributes()&(0x2|0x4|0x400)!=0{return None}}
    let name=path.file_name()?.to_str()?.to_string();if name.starts_with('.') || meta.file_type().is_symlink(){return None}
    Some(FileEntry{name,path:path.to_string_lossy().into(),directory:meta.is_dir(),size:meta.len(),modified:meta.modified().ok()?.duration_since(UNIX_EPOCH).ok()?.as_secs()})
}
#[derive(Serialize)]pub struct Recent {pub files:Vec<FileEntry>,pub roots:Vec<String>,pub truncated:bool}
pub fn reveal_received(path:&Path)->Result<(),String> {
    if !path.is_absolute() || !path.is_file() {return Err("接收的文件已被移动或删除".into());}
    use std::os::windows::ffi::OsStrExt;
    use windows::Win32::{System::Com::{CoInitializeEx,CoUninitialize,COINIT_MULTITHREADED},UI::Shell::{ILFree,SHOpenFolderAndSelectItems,SHParseDisplayName}};
    struct Com(bool);
    impl Drop for Com {fn drop(&mut self){if self.0 {unsafe {CoUninitialize();}}}}
    struct Item(*mut windows::Win32::UI::Shell::Common::ITEMIDLIST);
    impl Drop for Item {fn drop(&mut self){unsafe {ILFree(Some(self.0));}}}
    let path=crate::windows_paths::shell_path(path);
    unsafe {
        let hr=CoInitializeEx(None,COINIT_MULTITHREADED);
        // An existing STA can be used; balance only successful initialization.
        if hr.is_err() && hr.0 as u32!=0x80010106 {return Err("系统文件夹服务不可用".into());}
        let _com=Com(hr.is_ok());
        let name:Vec<u16>=path.as_os_str().encode_wide().chain([0]).collect();
        let mut item=std::ptr::null_mut();
        SHParseDisplayName(windows::core::PCWSTR(name.as_ptr()),None,&mut item,0,None)
            .map_err(|_|"接收的文件已被移动或系统无法定位".to_string())?;
        let item=Item(item);
        SHOpenFolderAndSelectItems(item.0,None,0).map_err(|_|"无法打开文件位置，请从收件文件夹查找".into())
    }
}
pub fn open_received(path:&Path)->Result<(),String> {
    if !path.is_absolute() || !path.is_file(){return Err("接收的文件已被移动或删除".into());}
    // Reuse the existing system adapter, including its executable/shortcut guard.
    crate::media_bridge::open(path,false)
}
pub fn open_received_folder(path:&Path)->Result<(),String> {
    if !path.is_absolute() || !path.is_dir(){return Err("收件文件夹不存在，请先接收文件或选择文件夹".into());}
    crate::media_bridge::open(path,false)
}
pub fn recent(roots:Vec<PathBuf>)->Recent {
    let mut stack=roots.iter().cloned().map(|p|(p,0)).collect::<Vec<_>>();let mut files=vec![];let mut scanned=0;let mut truncated=false;
    while let Some((dir,depth))=stack.pop(){
        if scanned>=20000 {truncated=true;break}
        let Ok(children)=std::fs::read_dir(dir)else{continue};
        for child in children.flatten(){scanned+=1;if scanned>20000 {truncated=true;break}
            if let Some(row)=entry(&child.path()){
                if row.directory {if depth<6 && !["node_modules","target","build","artifacts","AppData"].contains(&row.name.as_str()){stack.push((child.path(),depth+1))}else{truncated=true}}
                else if row.size<=crate::transfer_protocol::MAX_FILE && crate::transfer_protocol::valid_name(&row.name){files.push(row);files.sort_by(|a,b|b.modified.cmp(&a.modified).then(a.path.cmp(&b.path)));files.truncate(5)}
            }
        }
    }
    Recent{files,roots:roots.into_iter().map(|p|p.to_string_lossy().into()).collect(),truncated}
}
#[cfg(test)]mod tests {
    #[test]fn reveal_rejects_missing_or_non_file_paths(){
        assert!(super::reveal_received(std::path::Path::new("relative.txt")).is_err());
        let dir=std::env::temp_dir();
        assert!(super::reveal_received(&dir).is_err());
        assert!(super::reveal_received(&dir.join(format!("linkos-missing-{}.txt",std::process::id()))).is_err());
        assert!(super::open_received(std::path::Path::new("relative.txt")).is_err());
        assert!(super::open_received(&dir).is_err());
        assert!(super::open_received_folder(std::path::Path::new("relative")).is_err());
        assert!(super::open_received_folder(&dir.join(format!("linkos-missing-dir-{}",std::process::id()))).is_err());
    }
    #[test]fn latest_files(){
        let dir=std::env::temp_dir().join(format!("linkos-recent-{}",std::process::id()));std::fs::create_dir_all(dir.join("folder")).unwrap();
        for n in 0..7 {let file=std::fs::File::create(dir.join(format!("{n}.txt"))).unwrap();file.set_times(std::fs::FileTimes::new().set_modified(std::time::UNIX_EPOCH+std::time::Duration::from_secs(100+n))).unwrap();}
        let found=super::recent(vec![dir.clone()]);assert_eq!(found.files.len(),5);assert!(!found.truncated);
        assert_eq!(found.files.iter().map(|f|f.name.as_str()).collect::<Vec<_>>(),["6.txt","5.txt","4.txt","3.txt","2.txt"]);
        for n in 0..7 {std::fs::remove_file(dir.join(format!("{n}.txt"))).unwrap()};std::fs::remove_dir(dir.join("folder")).unwrap();std::fs::remove_dir(dir).unwrap();
    }
}
