use crate::{desktop_control::Sessions,group_audio::{Mode,Snapshot}};
use serde::Deserialize;

#[derive(Debug,Deserialize)]
#[serde(tag="action",rename_all="snake_case",deny_unknown_fields)]
pub enum Action {SetMode{mode:Mode},SourceVolume{device:String,value:u8},HeadphoneVolume{value:u8}}
impl Action{
    pub fn valid(&self)->bool{
        match self{
            Self::SetMode{..}=>true,
            Self::HeadphoneVolume{value}=>*value<=100,
            Self::SourceVolume{device,value}=>*value<=100 && device.len()==64 && device.bytes().all(|b|b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
        }
    }
}
pub async fn run(state:&Sessions,action:Option<Action>)->Result<Snapshot,String>{
    if action.as_ref().is_some_and(|a|!a.valid()){return Err("音频操作参数无效".into())}
    let hub=state.lock().await.audio.clone();
    tokio::task::spawn_blocking(move||{
        match action{
            Some(Action::SetMode{mode})=>hub.group_mode(mode)?,
            Some(Action::SourceVolume{device,value})=>hub.group.lock().unwrap().gain(&device,value)?,
            Some(Action::HeadphoneVolume{value})=>hub.group_output_volume(value)?,
            None=>{}
        }
        Ok(hub.group.lock().unwrap().snapshot())
    }).await.map_err(|_|"无法读取组网声音状态")?
}
#[tauri::command]
pub async fn group_audio_status(state:tauri::State<'_,Sessions>)->Result<Snapshot,String>{run(&state,None).await}
#[tauri::command]
pub async fn group_audio_action(action:Action,state:tauri::State<'_,Sessions>)->Result<Snapshot,String>{run(&state,Some(action)).await}
