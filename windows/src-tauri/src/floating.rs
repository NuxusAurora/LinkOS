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
    let mut builder=WebviewWindowBuilder::new(app,"chat-ball",WebviewUrl::App("floating.html".into())).title(config.title("LinkOS 手机通知中心"))
        .inner_size(BALL_WINDOW_SIZE,BALL_WINDOW_SIZE).min_inner_size(BALL_WINDOW_SIZE,BALL_WINDOW_SIZE).decorations(false).transparent(true).always_on_top(true).resizable(false).skip_taskbar(true).shadow(false).focused(false).visible(true);
    if let Some(root)=&config.root {builder=builder.data_directory(root.join("webview"));}
    let window=builder.build()?;
    // The first Windows WM_GETMINMAXINFO precedes Tao's window state. Reapply
    // after creation so the system's default minimum width cannot clamp the ball.
    window.set_size(LogicalSize::new(BALL_WINDOW_SIZE,BALL_WINDOW_SIZE))?;
    if let Some(monitor)=window.current_monitor()? {let area=monitor.work_area();let scale=monitor.scale_factor();window.set_position(LogicalPosition::new((area.position.x+area.size.width as i32)as f64/scale-110.,(area.position.y+area.size.height as i32)as f64/scale-130.))?;}
    use tauri::menu::{Menu,MenuItem};
    let open=MenuItem::with_id(app,"open","打开 LinkOS",true,None::<&str>)?;
    let show=MenuItem::with_id(app,"show","显示通知小球",true,None::<&str>)?;
    let hide=MenuItem::with_id(app,"hide","隐藏通知小球",true,None::<&str>)?;
    let quit=MenuItem::with_id(app,"quit","退出 LinkOS",true,None::<&str>)?;
    let stop_desktop=MenuItem::with_id(app,"stop-desktop","停止手机控制电脑",true,None::<&str>)?;
    let menu=Menu::with_items(app,&[&open,&show,&hide,&stop_desktop,&quit])?;
    let mut tray=tauri::tray::TrayIconBuilder::new().menu(&menu).tooltip(config.title("LinkOS · 手机通知中心")).on_menu_event(|app,event|match event.id.as_ref(){
        "open"=>if let Some(w)=app.get_webview_window("main"){let _=w.show();let _=w.set_focus();},
        "show"=>if let Some(w)=app.get_webview_window("chat-ball"){let _=w.show();},
        "hide"=>if let Some(w)=app.get_webview_window("chat-ball"){let _=w.hide();},
        "stop-desktop"=>{let app=app.clone();tauri::async_runtime::spawn(async move{let hub=app.state::<crate::Sessions>().lock().await.reverse_desktop.clone();let id=hub.snapshot().id;if !id.is_empty(){let _=hub.stop(&id);}});},
        "quit"=>app.exit(0),_=>{}
    });
    if let Some(icon)=app.default_window_icon(){tray=tray.icon(icon.clone())};tray.build(app)?;Ok(())
}
#[tauri::command]pub fn show_chat_ball(app:tauri::AppHandle)->Result<(),String>{app.get_webview_window("chat-ball").ok_or("悬浮窗未就绪")?.show().map_err(|_|"无法显示悬浮窗".into())}
pub fn status(app:&tauri::AppHandle)->Result<serde_json::Value,String>{
    let w=app.get_webview_window("chat-ball").ok_or("通知窗口未就绪")?;
    let size=w.inner_size().map_err(|_|"无法读取窗口尺寸")?;let scale=w.scale_factor().map_err(|_|"无法读取缩放")?;
    Ok(serde_json::json!({"visible":w.is_visible().map_err(|_|"无法读取窗口状态")?,"width":size.width as f64/scale,"height":size.height as f64/scale}))
}
pub fn control(app:&tauri::AppHandle,action:crate::desktop_control::CenterAction)->Result<serde_json::Value,String>{
    use tauri::Emitter;
    let w=app.get_webview_window("chat-ball").ok_or("通知窗口未就绪")?;
    if matches!(action,crate::desktop_control::CenterAction::Hide){w.hide().map_err(|_|"无法隐藏通知窗口")?;}
    else{w.show().map_err(|_|"无法显示通知窗口")?;}
    w.emit("notification-center",action).map_err(|_|"无法更新通知窗口")?;
    Ok(serde_json::json!({"accepted":true}))
}
struct WindowDimensions {ball:f64,width:f64,height:f64,preview:f64}
impl WindowDimensions {
    fn checked(ball:Option<f64>,width:Option<f64>,height:Option<f64>,preview:Option<f64>)->Result<Self,String>{
        let ball=ball.unwrap_or(BALL_WINDOW_SIZE);
        let value=Self{ball,width:width.unwrap_or(380.),height:height.unwrap_or(600.),preview:preview.unwrap_or(ball+184.)};
        if !value.ball.is_finite() || !(80. ..=144.).contains(&value.ball)
            || !value.width.is_finite() || !(320. ..=640.).contains(&value.width)
            || !value.preview.is_finite() || !(240. ..=560.).contains(&value.preview)
            || !value.height.is_finite() || !(420. ..=900.).contains(&value.height){return Err("外观尺寸无效".into())}
        Ok(value)
    }
}
fn layout_size(expanded:bool,preview:bool,width:f64,height:f64,dimensions:&WindowDimensions)->LogicalSize<f64>{
    let (w,h)=if expanded{(dimensions.width,dimensions.height)}else if preview{((dimensions.width-20.).max(320.),dimensions.preview)}else{(dimensions.ball,dimensions.ball)};
    LogicalSize::new(w.min(width),h.min(height))
}
fn anchor(position:f64,old:f64,new:f64,start:f64,available:f64)->f64{
    (position+old-new).min(start+available-new).max(start)
}
#[tauri::command]pub fn ball_layout(window:tauri::WebviewWindow,expanded:bool,preview:Option<bool>,ball_size:Option<f64>,panel_width:Option<f64>,panel_height:Option<f64>,preview_height:Option<f64>)->Result<(),String>{
    if window.label()!="chat-ball"{return Err("窗口无效".into())}
    let dimensions=WindowDimensions::checked(ball_size,panel_width,panel_height,preview_height)?;
    window.set_min_size(Some(LogicalSize::new(80.,80.))).map_err(|_|"无法调整最小尺寸")?;
    if let Some(m)=window.current_monitor().map_err(|_|"无法读取显示器")?{
        let p=window.outer_position().map_err(|_|"无法读取位置")?;
        let old=window.outer_size().map_err(|_|"无法读取窗口尺寸")?;
        let area=m.work_area();let scale=m.scale_factor();let width=area.size.width as f64/scale;let height=area.size.height as f64/scale;
        let size=layout_size(expanded,preview.unwrap_or(false),width,height,&dimensions);
        let x=anchor(p.x as f64/scale,old.width as f64/scale,size.width,area.position.x as f64/scale,width);
        let y=anchor(p.y as f64/scale,old.height as f64/scale,size.height,area.position.y as f64/scale,height);
        window.set_size(size).map_err(|_|"无法调整悬浮窗")?;
        window.set_position(LogicalPosition::new(x,y)).map_err(|_|"无法移动悬浮窗")?;
    }else{window.set_size(layout_size(expanded,preview.unwrap_or(false),dimensions.width,dimensions.height,&dimensions)).map_err(|_|"无法调整悬浮窗")?;}
    Ok(())
}
#[tauri::command]pub fn hide_chat_ball(window:tauri::WebviewWindow)->Result<(),String>{if window.label()!="chat-ball"{return Err("窗口无效".into())}window.hide().map_err(|_|"无法隐藏悬浮窗".into())}
#[tauri::command]pub fn drag_chat_ball(window:tauri::WebviewWindow)->Result<(),String>{if window.label()!="chat-ball"{return Err("窗口无效".into())}window.start_dragging().map_err(|_|"无法移动悬浮窗".into())}

#[cfg(test)]mod tests{
    #[test]fn sizes_fit_small_work_areas(){let d=super::WindowDimensions::checked(None,None,None,None).unwrap();let s=super::layout_size(true,false,320.,480.,&d);assert_eq!((s.width,s.height),(320.,480.));let p=super::layout_size(false,true,1920.,1080.,&d);assert_eq!((p.width,p.height),(360.,280.));}
    #[test]fn appearance_dimensions_are_bounded(){
        for value in [f64::NAN,f64::INFINITY,79.,145.]{assert!(super::WindowDimensions::checked(Some(value),None,None,None).is_err());}
        assert!(super::WindowDimensions::checked(None,Some(641.),None,None).is_err());
        assert!(super::WindowDimensions::checked(None,None,Some(419.),None).is_err());
        assert!(super::WindowDimensions::checked(None,None,None,Some(561.)).is_err());
        let d=super::WindowDimensions::checked(Some(144.),Some(640.),Some(900.),Some(464.)).unwrap();
        let s=super::layout_size(true,false,500.,700.,&d);assert_eq!((s.width,s.height),(500.,700.));
        let b=super::layout_size(false,false,1920.,1080.,&d);assert_eq!((b.width,b.height),(144.,144.));
        let p=super::layout_size(false,true,1920.,1080.,&d);assert_eq!((p.width,p.height),(620.,464.));
    }
    #[test]fn expansion_and_collapse_preserve_bottom_right_anchor(){let expanded=super::anchor(1700.,96.,380.,0.,1920.);assert_eq!(super::anchor(expanded,380.,96.,0.,1920.),1700.);assert_eq!(super::anchor(-1900.,96.,380.,-1920.,1920.),-1920.);}
}
