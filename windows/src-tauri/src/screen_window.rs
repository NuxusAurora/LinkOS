use crate::{screen::Hub,runtime_config::RuntimeConfig};
use std::sync::Arc;
use tauri::Manager;

pub fn sync(app:&tauri::AppHandle,hub:&Arc<Hub>,shown:&mut crate::screen_viewport::Viewer) {
    let row=hub.snapshot(false);
    if !row.active(){return}
    let label=format!("screen-{}",row.id);
    if row.id==shown.id{shown.fit(app,&label,row.width.into(),row.height.into());return}
    *shown=crate::screen_viewport::Viewer::default();
    shown.id=row.id.clone();
    for (label,window) in app.webview_windows(){if label.starts_with("screen-"){let _=window.destroy();}}
    let url=format!("screen.html?id={}",row.id);
    let mut builder=tauri::WebviewWindowBuilder::new(app,format!("screen-{}",row.id),tauri::WebviewUrl::App(url.into()))
        .title("LinkOS · 手机屏幕").inner_size(360.0,780.0).min_inner_size(160.0,160.0);
    if let Some(root)=&app.state::<RuntimeConfig>().root{builder=builder.data_directory(root.join("webview"))}
    if builder.build().is_err(){let _=hub.stop(&row.id,"电脑无法打开画面窗口，请重新开始");}
    else {shown.fit(app,&label,row.width.into(),row.height.into());}
}
