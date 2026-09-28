#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
mod protocol;
mod bluetooth;

use std::sync::Mutex;
use bluetooth::{Advertiser, Snapshot};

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
        .invoke_handler(tauri::generate_handler![discovery_status, start_advertising, stop_advertising])
        .build(tauri::generate_context!())
        .expect("无法启动 LinkOS")
        .run(|app, event| {
            if let tauri::RunEvent::Exit = event {
                use tauri::Manager;
                if let Ok(mut state) = app.state::<Mutex<Advertiser>>().lock() { state.stop(); }
            }
        });
}
