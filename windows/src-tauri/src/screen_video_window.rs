//! Platform composition only. Domain hub sends bounded events and never imports Tauri.
use crate::{
    runtime_config::RuntimeConfig,
    screen_video::{Event, Hub, Snapshot},
    Sessions,
};
use std::sync::Arc;
use tauri::{
    ipc::{Channel, InvokeResponseBody},
    Manager,
};
fn authorized(window: &tauri::WebviewWindow, id: &str) -> Result<(), String> {
    if window.label() != format!("video-{id}") {
        Err("只允许本次视频窗口".into())
    } else {
        Ok(())
    }
}
#[tauri::command]
pub async fn video_status(state: tauri::State<'_, Sessions>) -> Result<Snapshot, String> {
    Ok(state.lock().await.video.snapshot())
}
#[tauri::command]
pub async fn video_subscribe(
    id: String,
    on_frame: Channel<InvokeResponseBody>,
    window: tauri::WebviewWindow,
    state: tauri::State<'_, Sessions>,
) -> Result<(), String> {
    authorized(&window, &id)?;
    let hub = state.lock().await.video.clone();
    let mut rx = hub.subscribe(&id)?;
    tauri::async_runtime::spawn(async move {
        while let Some(event) = rx.recv().await {
            let row = hub.snapshot();
            if row.id != id || !row.active() {
                break;
            }
            let body = match event {
                Event::Config(json) => InvokeResponseBody::Json(json),
                Event::Unit(bytes) => InvokeResponseBody::Raw(bytes),
                Event::Reset(generation) => InvokeResponseBody::Json(serde_json::json!({"type":"video_reset","generation":generation}).to_string()),
            };
            if on_frame.send(body).is_err() {
                break;
            }
        }
        hub.stop(&id, "视频显示窗口已关闭");
    });
    Ok(())
}
#[tauri::command]
pub async fn video_recover(id:String,generation:u32,window:tauri::WebviewWindow,state:tauri::State<'_,Sessions>)->Result<(),String>{
    authorized(&window,&id)?;state.lock().await.video.recover(&id,generation)
}
#[tauri::command]
pub async fn video_consumed(
    id: String,
    generation: u32,
    sequence: u32,
    window: tauri::WebviewWindow,
    state: tauri::State<'_, Sessions>,
) -> Result<(), String> {
    authorized(&window, &id)?;
    state.lock().await.video.consumed(&id, generation, sequence)
}
#[tauri::command]
pub async fn video_stop(
    id: String,
    window: tauri::WebviewWindow,
    state: tauri::State<'_, Sessions>,
) -> Result<(), String> {
    authorized(&window, &id)?;
    let (mirror,video)={let s=state.lock().await;(s.mirror.clone(),s.video.clone())};mirror.stop(&id);video.stop(&id, "电脑已停止投屏");
    Ok(())
}
#[tauri::command]
pub async fn video_fullscreen(
    fullscreen: Option<bool>,
    window: tauri::WebviewWindow,
) -> Result<(), String> {
    if !window.label().starts_with("video-") {
        return Err("只允许视频窗口".into());
    }
    window
        .set_fullscreen(
            fullscreen.unwrap_or(!window.is_fullscreen().map_err(|_| "无法读取窗口状态")?),
        )
        .map_err(|_| "无法切换全屏".into())
}
pub fn sync(app: &tauri::AppHandle, hub: &Arc<Hub>, shown: &mut crate::screen_viewport::Viewer) {
    let row = hub.snapshot();
    if !row.active() { return; }
    let label = format!("video-{}", row.id);
    if row.id == shown.id { shown.fit(app, &label, row.width, row.height); return; }
    *shown = crate::screen_viewport::Viewer::default();
    shown.id = row.id.clone();
    for (label, window) in app.webview_windows() {
        if label.starts_with("video-") {
            let _ = window.destroy();
        }
    }
    let mut builder = tauri::WebviewWindowBuilder::new(
        app,
        format!("video-{}", row.id),
        tauri::WebviewUrl::App(format!("screen-video.html?id={}", row.id).into()),
    )
    .title("LinkOS · 手机屏幕")
    .inner_size(360.0, 780.0)
    .min_inner_size(160.0, 160.0);
    if let Some(root) = &app.state::<RuntimeConfig>().root {
        builder = builder.data_directory(root.join("webview"))
    }
    if builder.build().is_err() {
        hub.stop(&row.id, "电脑无法打开视频窗口，请重新开始")
    } else { shown.fit(app, &label, row.width, row.height); }
}
