use serde::Serialize;
use std::{path::{Path,PathBuf},time::UNIX_EPOCH};
#[derive(Serialize)]pub struct FileEntry {pub name:String,pub path:String,pub directory:bool,pub size:u64,pub modified:u64}
fn entry(path:&Path)->Option<FileEntry> {
    let meta=std::fs::symlink_metadata(path).ok()?;
    #[cfg(windows)] {use std::os::windows::fs::MetadataExt;if meta.file_attributes()&(0x2|0x4|0x400)!=0{return None}}
    let name=path.file_name()?.to_str()?.to_string();if name.starts_with('.') || meta.file_type().is_symlink(){return None}
    Some(FileEntry{name,path:path.to_string_lossy().into(),directory:meta.is_dir(),size:meta.len(),modified:meta.modified().ok()?.duration_since(UNIX_EPOCH).ok()?.as_secs()})
}
pub fn browse(path:PathBuf)->Result<Vec<FileEntry>,String> {
    if !path.is_absolute() || !path.is_dir(){return Err("请输入有效文件夹路径".into())}
    let mut rows=std::fs::read_dir(path).map_err(|_|"无法读取该文件夹")?.filter_map(|r|entry(&r.ok()?.path())).take(2000).collect::<Vec<_>>();
    rows.sort_by(|a,b|b.directory.cmp(&a.directory).then(a.name.to_lowercase().cmp(&b.name.to_lowercase())));Ok(rows)
}
#[derive(Serialize)]pub struct Recent {pub files:Vec<FileEntry>,pub roots:Vec<String>,pub truncated:bool}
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
    #[test]fn latest_files_and_directory_browsing(){
        let dir=std::env::temp_dir().join(format!("linkos-recent-{}",std::process::id()));std::fs::create_dir_all(dir.join("folder")).unwrap();
        for n in 0..7 {let file=std::fs::File::create(dir.join(format!("{n}.txt"))).unwrap();file.set_times(std::fs::FileTimes::new().set_modified(std::time::UNIX_EPOCH+std::time::Duration::from_secs(100+n))).unwrap();}
        let found=super::recent(vec![dir.clone()]);assert_eq!(found.files.len(),5);assert!(!found.truncated);
        assert_eq!(found.files.iter().map(|f|f.name.as_str()).collect::<Vec<_>>(),["6.txt","5.txt","4.txt","3.txt","2.txt"]);
        assert!(super::browse(dir.clone()).unwrap()[0].directory);assert!(super::browse("relative".into()).is_err());
        for n in 0..7 {std::fs::remove_file(dir.join(format!("{n}.txt"))).unwrap()};std::fs::remove_dir(dir.join("folder")).unwrap();std::fs::remove_dir(dir).unwrap();
    }
}
