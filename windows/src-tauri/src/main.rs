#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
mod protocol;
mod bluetooth;
mod session_protocol;
mod identity;
mod trust;
mod session;

use std::sync::Mutex;
use bluetooth::{Advertiser, Snapshot};
use tauri::Manager;
type Sessions = tokio::sync::Mutex<session::SessionService>;

#[tauri::command]
async fn session_status(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { Ok(state.lock().await.snapshot()) }
#[tauri::command]
async fn start_session(ip: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { state.lock().await.start(ip).await }
#[tauri::command]
async fn stop_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { Ok(state.lock().await.stop().await) }
#[tauri::command]
async fn pairing_qr(name: String, state: tauri::State<'_, Sessions>) -> Result<session::QrDisplay, String> { state.lock().await.qr(name) }
#[tauri::command]
async fn revoke_device(id: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { state.lock().await.revoke(id) }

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
    tauri::Builder::default()
        .manage(Mutex::new(Advertiser::new().expect("系统随机数不可用")))
        .setup(|app| {
            app.manage(Sessions::new(session::SessionService::new(app.path().app_local_data_dir()?)));
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![discovery_status, start_advertising, stop_advertising, session_status, start_session, stop_session, pairing_qr, revoke_device])
        .build(tauri::generate_context!())
        .expect("无法启动 LinkOS")
        .run(|app, event| {
            if let tauri::RunEvent::Exit = event {
                use tauri::Manager;
                if let Ok(mut state) = app.state::<Mutex<Advertiser>>().lock() { state.stop(); }
                tauri::async_runtime::block_on(async { app.state::<Sessions>().lock().await.stop().await; });
            }
        });
}
