#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
mod protocol;
mod bluetooth;
mod session_protocol;
mod identity;
mod trust;
mod session;
mod transfer_protocol;
mod transfer;
mod chat;
mod local_files;
mod floating;
mod rfcomm;
#[cfg(windows)]
mod single_instance;

use std::sync::Mutex;
use bluetooth::{Advertiser, Snapshot};
use tauri::Manager;
type Sessions = tokio::sync::Mutex<session::SessionService>;

#[tauri::command]
async fn chat_status(state:tauri::State<'_,Sessions>)->Result<Vec<chat::Entry>,String> {Ok(state.lock().await.chat.snapshot())}
#[tauri::command]
async fn chat_send(device:String,text:String,state:tauri::State<'_,Sessions>)->Result<(),String> {state.lock().await.chat.send(&device,text)}
#[tauri::command]
async fn recent_files(app:tauri::AppHandle)->Result<local_files::Recent,String>{let roots=vec![app.path().desktop_dir(),app.path().document_dir(),app.path().download_dir()].into_iter().flatten().collect();tauri::async_runtime::spawn_blocking(move||local_files::recent(roots)).await.map_err(|_|"近期文件检索失败".into())}
#[tauri::command]
async fn send_file_path(device:String,path:String,state:tauri::State<'_,Sessions>)->Result<(),String>{
    let path=std::path::PathBuf::from(path);if !path.is_absolute() || !path.is_file(){return Err("请选择有效文件".into())}
    let files=state.lock().await.files.clone();if files.snapshot().tasks.iter().any(|t|t.device_id==device && ["preparing","waiting","offered","transferring","verifying"].contains(&t.phase.as_str())){return Err("该手机正在传输，请完成后再发送".into())}
    files.request(&device,transfer::Input::Send(path))
}

#[tauri::command]
async fn session_status(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { Ok(state.lock().await.snapshot()) }
#[tauri::command]
async fn start_session(ip: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { state.lock().await.start(ip).await }
#[tauri::command]
async fn start_bluetooth_session(state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String>{state.lock().await.start_bluetooth().await}
#[tauri::command]
async fn stop_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { Ok(state.lock().await.stop().await) }
#[tauri::command]
async fn stop_wifi_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { Ok(state.lock().await.stop_wifi().await) }
#[tauri::command]
async fn stop_bluetooth_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { Ok(state.lock().await.stop_bluetooth().await) }
#[tauri::command]
async fn pairing_qr(name: String, state: tauri::State<'_, Sessions>) -> Result<session::QrDisplay, String> { state.lock().await.qr(name) }
#[tauri::command]
async fn revoke_device(id: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { state.lock().await.revoke(id) }
#[tauri::command]
async fn transfer_status(state:tauri::State<'_,Sessions>)->Result<transfer::Snapshot,String> {Ok(state.lock().await.files.snapshot())}
#[tauri::command]
async fn file_auto_receive(id:String,enabled:bool,state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String> {state.lock().await.file_permission(id,enabled)}
#[tauri::command]
async fn send_file(window:tauri::WebviewWindow,device:String,state:tauri::State<'_,Sessions>)->Result<bool,String> {
    let files=state.lock().await.files.clone();
    let Some(file)=rfd::AsyncFileDialog::new().set_parent(&window).set_title("选择发送到手机的文件").pick_file().await else {return Ok(false)};
    if device.is_empty(){return Err("先连接并选择接收手机".into())}
    files.request(&device,transfer::Input::Send(file.path().to_path_buf()))?;Ok(true)
}
#[tauri::command]
async fn choose_received_dir(state:tauri::State<'_,Sessions>)->Result<(),String> {
    let files=state.lock().await.files.clone();let Some(folder)=rfd::AsyncFileDialog::new().set_title("选择 LinkOS 收件文件夹").pick_folder().await else {return Ok(())};files.directory(folder.path().to_path_buf())
}
#[tauri::command]
async fn transfer_action(device:String,id:String,action:String,state:tauri::State<'_,Sessions>)->Result<(),String> {
    let input=match action.as_str() {"accept"=>transfer::Input::Accept(id),"reject"=>transfer::Input::Reject(id),"cancel"=>transfer::Input::Cancel(id),_=>return Err("未知文件操作".into())};state.lock().await.files.request(&device,input)
}

#[tauri::command]
fn discovery_status(state: tauri::State<Mutex<Advertiser>>) -> Result<Snapshot, String> {
    Ok(state.lock().map_err(|_| "广播状态不可用")?.snapshot())
}
#[tauri::command]
async fn start_advertising(name: String, state: tauri::State<'_, Mutex<Advertiser>>) -> Result<Snapshot, String> {
    state.lock().map_err(|_| "广播状态不可用")?.start(name)
}
#[tauri::command]
fn stop_advertising(state: tauri::State<Mutex<Advertiser>>) -> Result<Snapshot, String> {
    Ok(state.lock().map_err(|_| "广播状态不可用")?.stop())
}

fn main() {
    // Hold the OS handle for the complete app lifetime, including hidden/tray mode.
    // This happens before any identity, listener, tray or window is created.
    #[cfg(windows)]
    let _instance = match single_instance::InstanceGuard::acquire() {
        Ok(Some(guard)) => guard,
        Ok(None) => return,
        Err(error) => { eprintln!("无法获取 LinkOS 实例锁：{error}"); std::process::exit(1); }
    };
    tauri::Builder::default()
        .manage(Mutex::new(Advertiser::new().expect("系统随机数不可用")))
        .setup(|app| {
            app.manage(Sessions::new(session::SessionService::with_received_dir(app.path().app_local_data_dir()?,app.path().document_dir()?.join("LinkOS/Received"))));
            floating::create(app)?;
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![discovery_status, start_advertising, stop_advertising, session_status, start_session, start_bluetooth_session,stop_session,stop_wifi_session,stop_bluetooth_session, pairing_qr, revoke_device,transfer_status,file_auto_receive,send_file,choose_received_dir,transfer_action,chat_status,chat_send,recent_files,send_file_path,floating::show_chat_ball,floating::ball_layout,floating::hide_chat_ball,floating::drag_chat_ball,floating::copy_chat_text])
        .build(tauri::generate_context!())
        .expect("无法启动 LinkOS")
        .run(|app, event| {
            if let tauri::RunEvent::WindowEvent{label,event:tauri::WindowEvent::CloseRequested{api,..},..}=&event {api.prevent_close();if let Some(w)=app.get_webview_window(label){let _=w.hide();}}
            if let tauri::RunEvent::Exit = event {
                use tauri::Manager;
                if let Ok(mut state) = app.state::<Mutex<Advertiser>>().lock() { state.stop(); }
                tauri::async_runtime::block_on(async { app.state::<Sessions>().lock().await.stop().await; });
            }
        });
}
