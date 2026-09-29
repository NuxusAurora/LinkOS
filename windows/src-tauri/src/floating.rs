use tauri::{Manager,WebviewUrl,WebviewWindowBuilder,LogicalSize,LogicalPosition};
const BALL_WINDOW_SIZE:f64=96.;
#[tauri::command]pub fn copy_chat_text(window:tauri::WebviewWindow,text:String)->Result<(),String>{
    if !crate::chat::valid_text(&text){return Err("消息无效".into())}
    use windows::Win32::{Foundation::{HANDLE,HWND,GlobalFree},System::{Memory::{GlobalAlloc,GlobalLock,GlobalUnlock,GMEM_MOVEABLE},DataExchange::{OpenClipboard,EmptyClipboard,SetClipboardData,CloseClipboard}}};
    let value=text.encode_utf16().chain(Some(0)).collect::<Vec<_>>();
    let hwnd=window.hwnd().map_err(|_|"窗口不可用")?;
    unsafe{
        let mem=GlobalAlloc(GMEM_MOVEABLE,value.len()*2).map_err(|_|"无法复制消息")?;
        let ptr=GlobalLock(mem);if ptr.is_null(){let _=GlobalFree(Some(mem));return Err("无法复制消息".into())}
        std::ptr::copy_nonoverlapping(value.as_ptr(),ptr.cast(),value.len());let _=GlobalUnlock(mem);
        let result=(||{OpenClipboard(Some(HWND(hwnd.0))).map_err(|_|"剪贴板正忙，请重试")?;
            let copied=EmptyClipboard().and_then(|_|SetClipboardData(13,Some(HANDLE(mem.0))).map(|_|()));let _=CloseClipboard();copied.map_err(|_|"无法复制消息")})();
        if result.is_err(){let _=GlobalFree(Some(mem));}result.map_err(String::from)
    }
}
pub fn create(app:&tauri::App)->tauri::Result<()> {
    let config=app.state::<crate::runtime_config::RuntimeConfig>();
    let mut builder=WebviewWindowBuilder::new(app,"chat-ball",WebviewUrl::App("floating.html".into())).title(config.title("LinkOS 悬浮聊天"))
        .inner_size(BALL_WINDOW_SIZE,BALL_WINDOW_SIZE).decorations(false).transparent(true).always_on_top(true).resizable(false).skip_taskbar(true).shadow(false).focused(false).visible(true);
    if let Some(root)=&config.root {builder=builder.data_directory(root.join("webview"));}
    let window=builder.build()?;
    if let Some(monitor)=window.current_monitor()? {let area=monitor.work_area();let scale=monitor.scale_factor();window.set_position(LogicalPosition::new((area.position.x+area.size.width as i32)as f64/scale-110.,(area.position.y+area.size.height as i32)as f64/scale-130.))?;}
    use tauri::menu::{Menu,MenuItem};
    let open=MenuItem::with_id(app,"open","打开 LinkOS",true,None::<&str>)?;
    let show=MenuItem::with_id(app,"show","显示悬浮小球",true,None::<&str>)?;
    let hide=MenuItem::with_id(app,"hide","隐藏悬浮小球",true,None::<&str>)?;
    let quit=MenuItem::with_id(app,"quit","退出 LinkOS",true,None::<&str>)?;
    let menu=Menu::with_items(app,&[&open,&show,&hide,&quit])?;
    let mut tray=tauri::tray::TrayIconBuilder::new().menu(&menu).tooltip(config.title("LinkOS · 设备聊天")).on_menu_event(|app,event|match event.id.as_ref(){
        "open"=>if let Some(w)=app.get_webview_window("main"){let _=w.show();let _=w.set_focus();},
        "show"=>if let Some(w)=app.get_webview_window("chat-ball"){let _=w.show();},
        "hide"=>if let Some(w)=app.get_webview_window("chat-ball"){let _=w.hide();},
        "quit"=>app.exit(0),_=>{}
    });
    if let Some(icon)=app.default_window_icon(){tray=tray.icon(icon.clone())};tray.build(app)?;Ok(())
}
#[tauri::command]pub fn show_chat_ball(app:tauri::AppHandle)->Result<(),String>{app.get_webview_window("chat-ball").ok_or("悬浮窗未就绪")?.show().map_err(|_|"无法显示悬浮窗".into())}
#[tauri::command]pub fn ball_layout(window:tauri::WebviewWindow,expanded:bool)->Result<(),String>{
    if window.label()!="chat-ball"{return Err("窗口无效".into())}
    let size=if expanded {LogicalSize::new(320.,560.)}else{LogicalSize::new(BALL_WINDOW_SIZE,BALL_WINDOW_SIZE)};window.set_size(size).map_err(|_|"无法调整悬浮窗")?;
    if expanded {if let Ok(Some(m))=window.current_monitor(){let p=window.outer_position().map_err(|_|"无法读取位置")?;let area=m.work_area();let scale=m.scale_factor();let x=(p.x as f64/scale).min((area.position.x+area.size.width as i32)as f64/scale-size.width).max(area.position.x as f64/scale);let y=(p.y as f64/scale).min((area.position.y+area.size.height as i32)as f64/scale-size.height).max(area.position.y as f64/scale);let _=window.set_position(LogicalPosition::new(x,y));}}
    Ok(())
}
#[tauri::command]pub fn hide_chat_ball(window:tauri::WebviewWindow)->Result<(),String>{if window.label()!="chat-ball"{return Err("窗口无效".into())}window.hide().map_err(|_|"无法隐藏悬浮窗".into())}
#[tauri::command]pub fn drag_chat_ball(window:tauri::WebviewWindow)->Result<(),String>{if window.label()!="chat-ball"{return Err("窗口无效".into())}window.start_dragging().map_err(|_|"无法移动悬浮窗".into())}
