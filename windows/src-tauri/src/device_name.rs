use std::{fs,path::Path};
use crate::{session_protocol::valid_name,trust::atomic_write};
pub fn load(dir:&Path)->Result<String,String> {
    let path=dir.join("device-name.txt");
    if !path.exists(){return Ok("我的电脑".into())}
    if fs::metadata(&path).map_err(|_|"设备名称无法读取")?.len()>64{return Err("设备名称存储无效".into())}
    let name=fs::read_to_string(path).map_err(|_|"设备名称无法读取")?;
    if !valid_name(&name){return Err("设备名称存储无效".into())} Ok(name)
}
pub fn save(dir:&Path,name:&str)->Result<(),String> {
    if !valid_name(name){return Err("请输入较短的单行设备名称".into())}
    fs::create_dir_all(dir).map_err(|_|"设备名称无法保存")?;
    atomic_write(&dir.join("device-name.txt"),name.as_bytes())
}
#[cfg(test)] mod tests {
    use super::*;
    #[test] fn name_survives_restart_and_invalid_write_preserves_value() {
        let dir=std::env::temp_dir().join(format!("linkos-name-{}",crate::session_protocol::fingerprint(crate::session_protocol::random().unwrap().as_bytes())));
        assert_eq!(load(&dir).unwrap(),"我的电脑");save(&dir,"工作电脑").unwrap();
        for name in ["","  ","A\nB",&"中".repeat(22)] {assert!(save(&dir,name).is_err());assert_eq!(load(&dir).unwrap(),"工作电脑")}
        fs::remove_dir_all(dir).unwrap();
    }
}
