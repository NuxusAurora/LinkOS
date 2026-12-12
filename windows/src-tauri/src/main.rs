#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
#[cfg(test)]
mod protocol;
mod connection_settings;
mod session_protocol;
mod pairing_key;
mod identity;
mod trust;
mod session;
mod mesh_relay;
mod mesh_endpoint;
mod shared_chat;
mod mesh_crypto;
mod lan_addresses;
mod transfer_protocol;
mod transfer;
mod received_history;
mod chat;
mod clipboard;
mod notifications;
mod native_clipboard;
mod peripheral_protocol;
mod peripherals;
mod album_backup;
mod photo_preview;
mod content_thumbnail;
mod media_bridge;
mod audio_driver_help;
mod screen;
mod audio_bridge;
mod audio_share;
mod group_audio;
mod group_audio_commands;
mod screen_window;
mod screen_viewport;
mod screen_media;
mod screen_video;
mod screen_video_window;
mod mirror_protocol;
mod mirror_audio_protocol;
mod mirror_audio_sink;
mod mirror;
mod mirror_drag;
mod mirror_commands;
mod local_files;
mod optional_modules;
mod reverse_desktop;
mod reverse_desktop_native;
mod reverse_desktop_jpeg;
mod reverse_desktop_capture;
mod signed_payload;
mod games;
mod game_packages;
mod module_packages;
mod shell_drop;
mod shell_launch;
mod shell_registration;
mod shell_send;
mod shell_send_commands;
mod windows_paths;
mod floating;
mod rfcomm;
mod firewall;
mod runtime_config;
mod runtime_status;
mod phone_update;
mod phone_update_bundle;
mod phone_update_usb;
#[cfg(windows)]
mod lan_speed;
mod single_instance;

use tauri::Manager;
mod trusted_discovery;
mod device_name;
mod protected_storage;
mod desktop_control;
mod desktop_operations;
mod local_api;
type Sessions = desktop_control::Sessions;
struct LocalApi(std::sync::Mutex<Option<local_api::Server>>);

#[tauri::command]
async fn firewall_status()->Result<firewall::Snapshot,String>{firewall::status().await}
#[tauri::command]
async fn firewall_allow(app:tauri::AppHandle)->Result<firewall::Snapshot,String>{firewall::allow(app.state::<runtime_config::RuntimeConfig>().testing()).await}
#[tauri::command]
fn phone_update_status(state:tauri::State<'_,phone_update::Updater>)->phone_update::Snapshot{state.snapshot()}
#[tauri::command]
fn phone_update_refresh(state:tauri::State<'_,phone_update::Updater>)->Result<(),String>{state.refresh()}
#[tauri::command]
fn phone_update_install(offer:u64,state:tauri::State<'_,phone_update::Updater>)->Result<(),String>{state.install(offer)}

#[tauri::command]
async fn screen_status(state:tauri::State<'_,Sessions>)->Result<screen::Snapshot,String>{let s=state.lock().await;let video=s.video.snapshot();let legacy=s.screen.snapshot(false);if video.active() || (!legacy.active() && !video.id.is_empty()){return Ok(screen::Snapshot{id:video.id,name:video.name,phase:video.phase,detail:video.detail,width:video.width as u16,height:video.height as u16,..Default::default()})}Ok(legacy)}
#[tauri::command]
async fn screen_frame(id:String,state:tauri::State<'_,Sessions>)->Result<screen::Snapshot,String>{let row=state.lock().await.screen.snapshot(true);if row.id!=id{return Ok(screen::Snapshot{phase:"stopped".into(),detail:"本次投屏已结束".into(),..Default::default()})}Ok(row)}
#[tauri::command]
async fn screen_stop(id:String,state:tauri::State<'_,Sessions>)->Result<(),String>{desktop_operations::stop_screen(&state,id).await}
#[tauri::command]
async fn reverse_desktop_status(state:tauri::State<'_,Sessions>)->Result<reverse_desktop::Snapshot,String>{Ok(state.lock().await.reverse_desktop.snapshot())}
#[tauri::command]
async fn reverse_desktop_stop(id:String,state:tauri::State<'_,Sessions>)->Result<(),String>{let hub=state.lock().await.reverse_desktop.clone();hub.stop(&id)}
#[tauri::command]
async fn screen_fullscreen(fullscreen:Option<bool>,window:tauri::WebviewWindow)->Result<(),String>{if !window.label().starts_with("screen-"){return Err("只支持投屏窗口".into())}window.set_fullscreen(fullscreen.unwrap_or(!window.is_fullscreen().map_err(|_|"无法读取窗口状态")?)).map_err(|_|"无法切换全屏".into())}

struct Business {
    files:std::sync::Arc<transfer::Hub>,
    chat:std::sync::Arc<chat::Hub>,
    clipboard:std::sync::Arc<clipboard::Hub>,
    peripherals:std::sync::Arc<peripherals::Hub>,
    album:std::sync::Arc<album_backup::Hub>,
}

#[tauri::command]
fn album_status(state:tauri::State<'_,Business>)->album_backup::Snapshot{state.album.snapshot()}
#[tauri::command]
fn album_scan(device:String,state:tauri::State<'_,Business>)->Result<String,String>{state.album.scan(device)}
#[tauri::command]
fn album_catalog(query:album_backup::CatalogQuery,state:tauri::State<'_,Business>)->Result<album_backup::CatalogPage,String>{state.album.catalog(&query)}
#[tauri::command]
async fn album_thumbnail(query:album_backup::ThumbnailQuery,state:tauri::State<'_,Business>)->Result<Option<String>,String>{state.album.thumbnail(&query).await}
#[tauri::command]
fn album_select(selection:album_backup::Selection,state:tauri::State<'_,Business>)->Result<(),String>{if !selection.valid(){return Err("相册选择无效".into())}state.album.select(&selection.id,&selection.entries,selection.selected)}
#[tauri::command]
fn album_select_range(selection:album_backup::RangeSelection,state:tauri::State<'_,Business>)->Result<(),String>{state.album.select_range(&selection.query(),selection.selected)}
#[tauri::command]
async fn album_begin(id:String,state:tauri::State<'_,Business>)->Result<bool,String>{
    let hub=state.album.clone();let selected=rfd::AsyncFileDialog::new().set_title("选择相册备份文件夹").pick_folder().await;
    match selected{Some(folder)=>{hub.begin(&id,folder.path().to_path_buf())?;Ok(true)},None=>Ok(false)}
}
#[tauri::command]
fn album_pause(id:String,state:tauri::State<'_,Business>)->Result<(),String>{state.album.pause(&id)}
#[tauri::command]
fn album_resume(id:String,state:tauri::State<'_,Business>)->Result<(),String>{state.album.resume(&id)}
#[tauri::command]
async fn album_start(device:String,state:tauri::State<'_,Business>)->Result<Option<String>,String>{
    let hub=state.album.clone();
    let selected=rfd::AsyncFileDialog::new().set_title("选择相册备份文件夹").pick_folder().await;
    match selected {Some(folder)=>hub.start(device,folder.path().to_path_buf()).map(Some),None=>Ok(None)}
}
#[tauri::command]
fn album_prepare(id:String,state:tauri::State<'_,Business>)->Result<album_backup::Confirmation,String>{state.album.prepare(&id)}
#[tauri::command]
fn album_cleanup(id:String,token:String,state:tauri::State<'_,Business>)->Result<(),String>{state.album.cleanup(&id,&token)}
#[tauri::command]
fn album_cancel(id:String,state:tauri::State<'_,Business>)->Result<(),String>{state.album.cancel(&id)}
#[tauri::command]
async fn peripheral_status(state:tauri::State<'_,Business>)->Result<peripherals::Snapshot,String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"手机工具状态不可用".into())}
#[tauri::command]
async fn audio_status(state:tauri::State<'_,Sessions>)->Result<audio_share::Snapshot,String>{desktop_control::audio_status(&state).await}
#[tauri::command]
async fn audio_devices()->Result<Vec<audio_bridge::Device>,String>{desktop_control::audio_devices().await}
#[tauri::command]
async fn audio_configure(playback:String,capture:String,state:tauri::State<'_,Sessions>)->Result<(),String>{desktop_control::audio_configure(&state,playback,capture).await.map(|_|())}
#[tauri::command]
async fn audio_volume(value:u8,state:tauri::State<'_,Sessions>)->Result<(),String>{desktop_control::audio_volume(&state,value).await.map(|_|())}
#[tauri::command]
async fn audio_stop(id:String,state:tauri::State<'_,Sessions>)->Result<(),String>{desktop_control::audio_stop(&state,id).await.map(|_|())}
#[tauri::command]
async fn peripheral_request(device:String,op:String,entry:String,offset:u32,audio:Option<u32>,state:tauri::State<'_,Business>)->Result<String,String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.request(&device,&op,&entry,offset,audio)).await.map_err(|_|"手机工具请求失败")?}
#[tauri::command]
async fn peripheral_devices()->Result<media_bridge::Availability,String>{tauri::async_runtime::spawn_blocking(media_bridge::availability).await.map_err(|_|"系统外设检测失败".into())}
#[tauri::command]
async fn peripheral_driver_website()->Result<(),String>{desktop_operations::open_driver_website().await}
#[tauri::command]
async fn peripheral_open(id:String,folder:bool,state:tauri::State<'_,Business>)->Result<(),String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.open(&id,folder)).await.map_err(|_|"打开文件失败")?}
#[tauri::command]
async fn peripheral_copy_photo(id:String,state:tauri::State<'_,Business>)->Result<(),String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.copy_photo(&id)).await.map_err(|_|"照片处理失败")?}
#[tauri::command]
async fn peripheral_photo_preview(id:String,state:tauri::State<'_,Business>)->Result<photo_preview::Preview,String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.photo_preview(&id)).await.map_err(|_|"照片显示失败")?}

#[tauri::command]
async fn notification_status(state:tauri::State<'_,Sessions>)->Result<notifications::Snapshot,String>{Ok(state.lock().await.notifications.snapshot())}
#[tauri::command]
async fn notification_enable(device:String,enabled:bool,state:tauri::State<'_,Sessions>)->Result<(),String>{state.lock().await.notification_permission(device,enabled)}
#[tauri::command]
async fn notification_action(command:desktop_control::NotificationAction,state:tauri::State<'_,Sessions>)->Result<String,String>{desktop_control::notification_action(&state,command).await}

#[tauri::command]
async fn clipboard_status(state:tauri::State<'_,Business>)->Result<clipboard::Snapshot,String>{let hub=state.clipboard.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"剪贴板状态不可用".into())}
#[tauri::command]
async fn clipboard_enable(device:String,enabled:bool,state:tauri::State<'_,Sessions>)->Result<(),String>{state.lock().await.clipboard_permission(device,enabled)}

#[tauri::command]
async fn chat_status(state:tauri::State<'_,Business>)->Result<Vec<chat::Entry>,String> {let hub=state.chat.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"聊天状态不可用".into())}
#[tauri::command]
async fn game_status(state:tauri::State<'_,Sessions>)->Result<games::Snapshot,String>{Ok(state.lock().await.games.snapshot())}
#[tauri::command]
async fn game_action(action:String,state:tauri::State<'_,Sessions>)->Result<games::Snapshot,String>{let hub=state.lock().await.games.clone();hub.action(&action).await}
#[tauri::command]
async fn optional_module_status(state:tauri::State<'_,Sessions>)->Result<optional_modules::Snapshot,String>{let hub=state.lock().await.modules.clone();Ok(hub.snapshot())}
#[tauri::command]
async fn optional_module_action(action:String,state:tauri::State<'_,Sessions>)->Result<optional_modules::Snapshot,String>{let hub=state.lock().await.modules.clone();hub.action(&action).await}
#[tauri::command]
async fn chat_send(device:String,text:String,state:tauri::State<'_,Business>)->Result<(),String> {let hub=state.chat.clone();tauri::async_runtime::spawn_blocking(move||hub.send(&device,text)).await.map_err(|_|"聊天发送失败")?}
#[tauri::command]
async fn chat_send_screenshot(request:tauri::ipc::Request<'_>,state:tauri::State<'_,Business>,config:tauri::State<'_,runtime_config::RuntimeConfig>)->Result<(),String>{
    let device=request.headers().get("x-device").and_then(|v|v.to_str().ok()).ok_or("请选择接收设备")?;
    let tauri::ipc::InvokeBody::Raw(bytes)=request.body() else{return Err("截图格式无效".into())};
    if bytes.len()>16*1024*1024 || !bytes.starts_with(b"\x89PNG\r\n\x1a\n"){return Err("请选择 16 MB 以内的 PNG 截图".into())}
    let parent=config.root.as_ref().map(|root|root.join("fixtures")).unwrap_or_else(std::env::temp_dir);
    std::fs::create_dir_all(&parent).map_err(|_|"截图目录不可用")?;
    let temp=tempfile::Builder::new().prefix("linkos-chat-").tempdir_in(parent).map_err(|_|"无法暂存截图")?;
    let path=temp.path().join("截图.png");
    std::fs::write(&path,bytes).map_err(|_|"无法暂存截图")?;
    let handle=state.files.send_tracked(device,path)?;
    let deadline=std::time::Instant::now()+std::time::Duration::from_secs(7200);
    while handle.connected() && std::time::Instant::now()<deadline {
        if let Some(row)=handle.snapshot(){
            match row.phase.as_str(){
                "completed"=>return Ok(()),
                "failed"|"cancelled"|"rejected"=>return Err(row.detail),
                _=>{}
            }
        }
        tokio::time::sleep(std::time::Duration::from_millis(200)).await;
    }
    Err("截图传输中断".into())
}
#[tauri::command]
async fn recent_files(app:tauri::AppHandle)->Result<local_files::Recent,String>{let roots=if let Some(root)=&app.state::<runtime_config::RuntimeConfig>().root {vec![root.join("fixtures")]}else{vec![app.path().desktop_dir(),app.path().document_dir(),app.path().download_dir()].into_iter().flatten().collect()};tauri::async_runtime::spawn_blocking(move||local_files::recent(roots)).await.map_err(|_|"近期文件检索失败".into())}
#[tauri::command]
async fn send_file_path(device:String,path:String,state:tauri::State<'_,Business>)->Result<(),String>{
    desktop_operations::send_file(state.files.clone(),device,path.into()).await
}
#[tauri::command]
async fn save_file_path(device:String,path:String,state:tauri::State<'_,Business>)->Result<(),String>{desktop_operations::save_to_phone(state.files.clone(),device,path.into()).await}

#[tauri::command]
async fn shared_chat_status(state: tauri::State<'_, Sessions>) -> Result<shared_chat::Snapshot, String> {
    state.lock().await.shared_chat()
}

#[tauri::command]
async fn shared_chat_send_file(window:tauri::WebviewWindow,paths:Option<Vec<String>>,state:tauri::State<'_,Sessions>) -> Result<usize,String> {
    let paths=match paths {
        Some(paths)=>paths.into_iter().map(std::path::PathBuf::from).collect(),
        None=>{
            let Some(files)=rfd::AsyncFileDialog::new().set_parent(&window).set_title("发送文件到共享会话").pick_files().await else{return Ok(0)};
            files.into_iter().map(|file|file.path().to_path_buf()).collect()
        }
    };
    state.lock().await.send_shared_files(paths)
}

#[tauri::command]
async fn shared_chat_send(text: String, state: tauri::State<'_, Sessions>) -> Result<(), String> {
    state.lock().await.send_shared_chat(&text)
}

#[tauri::command]
async fn session_status(state: tauri::State<'_, Sessions>,status:tauri::State<'_,runtime_status::RuntimeStatus>) -> Result<session::Snapshot, String> {
    let snapshot=state.lock().await.snapshot();status.publish("ready",&snapshot.wifi_endpoint)?;Ok(snapshot)
}
#[tauri::command]
async fn start_session(ip: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { desktop_control::wifi(&state,true,Some(ip)).await }
#[tauri::command]
async fn select_transport(selection:desktop_control::TransportSelection,state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String>{desktop_control::select_transport(&state,selection).await}
#[tauri::command]
async fn start_bluetooth_session(state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String>{desktop_control::bluetooth(&state,true).await}
#[tauri::command]
async fn stop_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { desktop_control::stop(&state).await }
#[tauri::command]
async fn stop_wifi_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { desktop_control::wifi(&state,false,None).await }
#[tauri::command]
async fn stop_bluetooth_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { desktop_control::bluetooth(&state,false).await }
#[tauri::command]
async fn connect_pc(request:session::desktop_peer::Request, state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String>{
    session::desktop_peer::connect(&state,request).await
}
#[tauri::command]
async fn pairing_qr(name: String, state: tauri::State<'_, Sessions>) -> Result<session::QrDisplay, String> { state.lock().await.qr(name) }
#[tauri::command]
async fn set_device_name(name:String,state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String>{state.lock().await.set_name(name)}
#[tauri::command]
async fn revoke_device(id: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { state.lock().await.revoke(id) }
#[tauri::command]
async fn file_resume_setting(enabled:bool,state:tauri::State<'_,Business>)->Result<(),String>{state.files.set_resume(enabled)}
#[tauri::command]
async fn lan_speed_start(device:String,state:tauri::State<'_,Sessions>)->Result<(),String>{state.lock().await.request_speed(&device)}
#[tauri::command]
async fn transfer_status(state:tauri::State<'_,Business>)->Result<transfer::Snapshot,String> {let hub=state.files.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"传输状态不可用".into())}
#[tauri::command]
async fn file_auto_receive(id:String,enabled:bool,state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String> {state.lock().await.file_permission(id,enabled)}
#[tauri::command]
async fn send_file(window:tauri::WebviewWindow,device:String,image:Option<bool>,sessions:tauri::State<'_,Sessions>,state:tauri::State<'_,Business>)->Result<bool,String> {
    let files=state.files.clone();
    let picker=rfd::AsyncFileDialog::new().set_parent(&window);
    let media=image.unwrap_or(false);
    let picker=if media {picker.set_title("选择发送的图片和视频").add_filter("图片和视频", &["jpg","jpeg","png","gif","webp","bmp","mp4","m4v","webm","3gp"])} else {picker.set_title("选择发送的文件")};
    let Some(file)=picker.pick_file().await else {return Ok(false)};
    if device.is_empty(){return Err("先连接并选择接收设备".into())}
    let to_album=media && !sessions.lock().await.is_pc(&device);
    files.send_selected_path(&device,file.path().to_path_buf(),to_album)?;Ok(true)
}
#[tauri::command]
async fn choose_received_dir(state:tauri::State<'_,Business>)->Result<(),String> {
    let files=state.files.clone();let Some(folder)=rfd::AsyncFileDialog::new().set_title("选择 LinkOS 收件文件夹").pick_folder().await else {return Ok(())};tauri::async_runtime::spawn_blocking(move||files.directory(folder.path().to_path_buf())).await.map_err(|_|"收件设置失败")?
}
#[tauri::command]
async fn transfer_open_location(device:String,id:String,state:tauri::State<'_,Business>)->Result<(),String> {
    desktop_operations::reveal(state.files.clone(),device,id).await
}
#[tauri::command]
async fn transfer_open_file(device:String,id:String,state:tauri::State<'_,Business>)->Result<(),String> {
    desktop_operations::open_file(state.files.clone(),device,id).await
}
#[tauri::command]
async fn transfer_thumbnail(device:String,id:String,state:tauri::State<'_,Business>)->Result<photo_preview::Preview,String> {
    desktop_operations::thumbnail(state.files.clone(),device,id).await
}
#[tauri::command]
async fn open_received_dir(state:tauri::State<'_,Business>)->Result<(),String> {
    desktop_operations::open_folder(state.files.clone()).await
}
#[tauri::command]
async fn transfer_action(device:String,id:String,action:String,state:tauri::State<'_,Business>)->Result<(),String> {
    if action=="retry"{return state.files.retry(&device,&id)}
    let input=match action.as_str() {"accept"=>transfer::Input::Accept(id),"reject"=>transfer::Input::Reject(id),"cancel"=>transfer::Input::Cancel(id),_=>return Err("未知文件操作".into())};state.files.request(&device,input)
}

mod desktop_update;
mod update_delta;
mod startup;
mod adb_control;
mod usb_connection;
mod usb_commands;
mod adb_control_tools;
mod system_settings_commands;
mod desktop_runtime;
#[tauri::command]fn desktop_update_status(state:tauri::State<'_,std::sync::Arc<desktop_update::Updates>>)->desktop_update::Snapshot{state.snapshot()}
#[tauri::command]fn desktop_update_configure(enabled:bool,app:tauri::AppHandle,state:tauri::State<'_,std::sync::Arc<desktop_update::Updates>>)->Result<desktop_update::Snapshot,String>{state.configure(enabled,app)}
#[tauri::command]fn desktop_update_check(app:tauri::AppHandle,state:tauri::State<'_,std::sync::Arc<desktop_update::Updates>>)->Result<(),String>{state.request_check(app)}
#[tauri::command]fn desktop_update_install(version:String,app:tauri::AppHandle,sessions:tauri::State<'_,Sessions>,state:tauri::State<'_,std::sync::Arc<desktop_update::Updates>>)->Result<(),String>{state.request_install(version,app,sessions.inner().clone())}
fn main() {
    if firewall::worker_entry() { return; }
    if content_thumbnail::worker_entry() { return; }
    let local=std::env::var_os("LOCALAPPDATA").map(std::path::PathBuf::from).unwrap_or_default();
    let (startup_args,desktop_child)=desktop_runtime::arguments(std::env::args_os().skip(1).collect()).unwrap_or_else(|e|{eprintln!("{e}");std::process::exit(2)});
    if shell_launch::drop_mode(&startup_args){if let Err(error)=shell_drop::run().and_then(shell_launch::handoff_or_launch){shell_launch::error(&error);std::process::exit(1)}return;}
    let (ordinary,initial_paths)=shell_launch::split(startup_args.clone()).unwrap_or_else(|e|{shell_launch::error(&e);std::process::exit(2)});
    let ordinary=ordinary.iter().filter(|arg|arg.as_os_str()!=std::ffi::OsStr::new("--background")).map(|arg|arg.to_str().map(str::to_owned).ok_or("启动参数编码无效")).collect::<Result<Vec<_>,_>>().unwrap_or_else(|e|{eprintln!("{e}");std::process::exit(2)});
    let config=runtime_config::RuntimeConfig::parse(ordinary,&local).unwrap_or_else(|e|{eprintln!("{e}");std::process::exit(2)});
    if !config.testing() && !desktop_child {
        let result=std::env::current_exe().map_err(|e|e.to_string()).and_then(|exe|desktop_runtime::relaunch(&exe,&startup_args));
        if let Err(error)=result {eprintln!("{error}");std::process::exit(1)}
        return;
    }
    // Hold the OS handle for the complete app lifetime, including hidden/tray mode.
    // This happens before any identity, listener, tray or window is created.
    #[cfg(windows)]
    let _instance = match if config.testing(){single_instance::InstanceGuard::named(&config.lock_name())}else{single_instance::InstanceGuard::acquire()} {
        Ok(Some(guard)) => guard,
        Ok(None) => {if !initial_paths.is_empty(){if let Err(error)=shell_launch::wait_forward(&shell_launch::state_dir(&config,&local),&initial_paths){shell_launch::error(&error);std::process::exit(1)}}return;},
        Err(error) => { eprintln!("无法获取 LinkOS 实例锁：{error}"); std::process::exit(1); }
    };
    let _profile=config.prepare().unwrap_or_else(|e|{eprintln!("{e}");std::process::exit(2)});
    let status=runtime_status::RuntimeStatus::new(&config).unwrap_or_else(|e|{eprintln!("{e}");std::process::exit(2)});
    if let Err(e)=status.publish("starting",""){eprintln!("{e}");std::process::exit(2)}
    let mut context=tauri::generate_context!();
    if config.testing() {
        for window in &mut context.config_mut().app.windows {
            // Tauri 2.12's WindowConfig conversion does not forward data_directory.
            // Create explicitly below, using the builder API before WebView initialization.
            window.create=false;window.title=config.title(&window.title);
        }
    }
    tauri::Builder::default()
        .plugin(tauri_plugin_updater::Builder::new().build())
        .manage(config)
        .manage(status)
        .setup(move|app| {
            let config=app.state::<runtime_config::RuntimeConfig>();
            let state_dir=if let Some(root)=&config.root {root.join("state")}else{app.path().app_local_data_dir()?};
            if !config.testing(){app.manage(desktop_runtime::guard(&state_dir).map_err(std::io::Error::other)?);}
            let shell=shell_send::Hub::new(config.root.as_ref().map(|p|p.join("fixtures")));
            if !initial_paths.is_empty(){if let Err(error)=shell.enqueue(initial_paths.clone()){shell_launch::error(&error);return Err(std::io::Error::other(error).into())}}
            app.manage(shell);
            app.manage(std::sync::Arc::new(startup::Startup::open(&state_dir,config.testing())));
            app.manage(adb_control::Hub::open(&state_dir,config.testing()));
            app.manage(std::sync::Arc::new(shell_registration::Registration::open(&state_dir,config.testing())));
            let mut service=if let Some(root)=&config.root {session::SessionService::isolated(state_dir.clone(),root.join("received"))}else{session::SessionService::with_received_dir(state_dir.clone(),app.path().document_dir()?.join("LinkOS/Received"))};
            let native=std::sync::Arc::new(native_clipboard::NativeClipboard::default());
            if let Some(root)=&config.root{native.confine_sources(root.join("fixtures"));}
            let clipboard_dir=state_dir.clone();
            if let Err(error)=service.audio.load_settings(&clipboard_dir){eprintln!("声音设置未恢复：{error}");}
            service.notifications=notifications::Hub::open(clipboard_dir.clone()).map_err(std::io::Error::other)?;
            if let Err(error)=native.clean_abandoned_media(&clipboard_dir){eprintln!("{error}");}
            service.clipboard=clipboard::Hub::open(clipboard_dir,native.clone()).map_err(std::io::Error::other)?;
            service.files.content_access(service.clipboard.clone());
            service.peripherals.photo_access(native.clone());
            let peripherals=service.peripherals.clone();
            let screen=service.screen.clone();
            let audio=service.audio.clone();
            let audio_environment=audio.clone();
            tauri::async_runtime::spawn(async move {loop {let hub=audio_environment.clone();let _=tauri::async_runtime::spawn_blocking(move||hub.refresh_environment()).await;tokio::time::sleep(std::time::Duration::from_secs(2)).await;}});
            tauri::async_runtime::spawn(async move {loop {tokio::time::sleep(std::time::Duration::from_millis(10)).await;let hub=audio.clone();let _=tauri::async_runtime::spawn_blocking(move||hub.tick()).await;}});
            let video=service.video.clone();
            let mirror=service.mirror.clone();let mut mirror_files=service.files.subscribe();
            tauri::async_runtime::spawn(async move {
                let mut tick=tokio::time::interval(std::time::Duration::from_millis(50));
                loop {tokio::select!{_=tick.tick()=>{mirror.tick();},p=mirror_files.recv()=>match p{Ok(p)=>mirror.received(&p),Err(tokio::sync::broadcast::error::RecvError::Lagged(_))=>{},Err(_)=>break}}}
            });
            // Phone notifications are presented by the floating notification center.
            // Do not also copy their content into Windows toast/Action Center storage.
            let screen_handle=app.handle().clone();
            let clipboard=service.clipboard.clone();
            let clipboard_files=service.files.clone();
            let mut media_progress=service.files.subscribe();let clipboard_progress=service.clipboard.clone();
            tauri::async_runtime::spawn(async move{loop{match media_progress.recv().await{Ok(row)=>clipboard_progress.media_progress(&row),Err(tokio::sync::broadcast::error::RecvError::Lagged(_))=>continue,Err(_)=>break}}});
            if config.testing() {tauri::async_runtime::block_on(service.start("127.0.0.1".into())).map_err(std::io::Error::other)?;}
            let endpoint=service.snapshot().wifi_endpoint;
            app.manage(Business{files:service.files.clone(),chat:service.chat.clone(),clipboard:service.clipboard.clone(),peripherals:service.peripherals.clone(),album:service.album.clone()});
                        let sessions=std::sync::Arc::new(tokio::sync::Mutex::new(service));
            tauri::async_runtime::block_on(async {sessions.lock().await.games.set_app(app.handle().clone());});
            let api_sessions=sessions.clone();
            app.manage(usb_connection::Hub::new(state_dir.clone(),sessions.clone(),config.testing()));
            let api_dir=state_dir.clone();
            let updates=if config.testing(){desktop_update::Updates::disabled("测试实例不检查或安装更新")}else{desktop_update::Updates::open(&api_dir).unwrap_or_else(|_|desktop_update::Updates::disabled("更新设置不可用"))};
            app.manage(updates.clone());let api_updates=updates.clone();let api_app=app.handle().clone();
            let handler:local_api::Handler=std::sync::Arc::new(move|command|{
                let sessions=api_sessions.clone();let updates=api_updates.clone();let ui=api_app.clone();Box::pin(async move{match command{
                    desktop_control::Command::Usb(c)=>usb_commands::execute(ui,c).await,
                    desktop_control::Command::SystemSettings(c)=>system_settings_commands::execute(ui,c).await,
                    desktop_control::Command::FirewallAllow=>serde_json::to_value(firewall::allow(ui.state::<runtime_config::RuntimeConfig>().testing()).await?).map_err(|_|"防火墙状态编码失败".into()),
                    desktop_control::Command::ShellSend(c)=>{if updates.snapshot().phase=="installing"{return Err("正在安装新版，请稍后重试".into())}shell_send_commands::execute(ui,c).await},
                    desktop_control::Command::Mirror(mirror_commands::Command::Drag(c))=>mirror_commands::drag(ui.clone(),&sessions,c).await,
                    desktop_control::Command::NotificationCenterStatus=>floating::status(&ui),
                    desktop_control::Command::NotificationCenter(c)=>floating::control(&ui,c.action),
                    desktop_control::Command::UpdateStatus=>serde_json::to_value(updates.snapshot()).map_err(|_|"更新状态编码失败".into()),
                    desktop_control::Command::UpdateConfigure(c)=>serde_json::to_value(updates.configure(c.enabled,ui.clone())?).map_err(|_|"更新状态编码失败".into()),
                    desktop_control::Command::UpdateCheck=>{updates.request_check(ui.clone())?;Ok(serde_json::json!({"ok":true}))},
                    desktop_control::Command::UpdateInstall(c)=>{updates.request_install(c.version,ui.clone(),sessions.clone())?;Ok(serde_json::json!({"ok":true}))},
                    command=>{if updates.snapshot().phase=="installing"{return Err("正在安装新版，请稍后重连".into())}desktop_control::execute(&sessions,command).await}}})
            });
            let api=match tauri::async_runtime::block_on(local_api::Server::start(api_dir,handler)){
                Ok(api)=>Some(api),Err(error)=>{eprintln!("本机API未启动：{error}");None}
            };
            app.manage(LocalApi(std::sync::Mutex::new(api)));
            if !config.testing(){updates.start(app.handle().clone());}
            app.manage(sessions);
            let update_root=state_dir.clone();
            let testing=config.testing();
            app.manage(phone_update::Updater::start(move|stop|Ok(Box::new(phone_update_usb::Usb::new(&update_root,stop,testing)?))));
            if let Some(root)=&config.root {
                for window in &app.config().app.windows {
                    tauri::WebviewWindowBuilder::from_config(app,window)?.data_directory(root.join("webview")).build()?;
                }
            }
            if let Some(window)=app.get_webview_window("main"){native.set_owner(window.hwnd()?.0 as isize);}
            tauri::async_runtime::spawn(async move {
                let mut shown=screen_viewport::Viewer::default();
                let mut video_shown=screen_viewport::Viewer::default();
                loop {tokio::time::sleep(std::time::Duration::from_millis(350)).await;screen.tick();video.tick();screen_window::sync(&screen_handle,&screen,&mut shown);screen_video_window::sync(&screen_handle,&video,&mut video_shown);}
            });
            tauri::async_runtime::spawn(async move {loop {tokio::time::sleep(std::time::Duration::from_millis(350)).await;let hub=clipboard.clone();let files=clipboard_files.clone();let _=tauri::async_runtime::spawn_blocking(move||{if let Some(items)=hub.poll(){
                    for item in items {
                        let files=files.clone();
                        let hub=hub.clone();
                        tauri::async_runtime::spawn(async move {
                            if files.request_clipboard(&item.device,item.group,item.input).await.is_err(){
                                hub.media_error(&item.device,item.tag);
                            }
                        });
                    }
                }
                }).await;}});
            tauri::async_runtime::spawn(async move {loop {tokio::time::sleep(std::time::Duration::from_millis(350)).await;let hub=peripherals.clone();let _=tauri::async_runtime::spawn_blocking(move||hub.tick()).await;}});
            if !config.testing() {
                let handle=app.handle().clone();
                tauri::async_runtime::spawn(async move {
                    handle.state::<Sessions>().lock().await.restore_channels().await;
                    loop {tokio::time::sleep(std::time::Duration::from_secs(3)).await;handle.state::<Sessions>().lock().await.recover_deferred_wifi().await;}
                });
            }
            floating::create(app)?;
            if !config.testing(){if std::env::args().any(|arg|arg=="--background"){if let Some(window)=app.get_webview_window("main"){let _=window.hide();}}}
            app.state::<runtime_status::RuntimeStatus>().publish("ready",&endpoint).map_err(std::io::Error::other)?;
            if config.testing() {
                let handle=app.handle().clone();
                tauri::async_runtime::spawn(async move {
                    loop {
                        tokio::time::sleep(std::time::Duration::from_millis(500)).await;
                        let status=handle.state::<runtime_status::RuntimeStatus>();
                        if status.stop_requested(){handle.exit(0);break}
                        let endpoint=handle.state::<Sessions>().lock().await.snapshot().wifi_endpoint;
                        let _=status.publish("ready",&endpoint);
                    }
                });
            }
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![usb_commands::usb_status,usb_commands::usb_action,reverse_desktop_status,reverse_desktop_stop,game_status,game_action,optional_module_status,optional_module_action,system_settings_commands::system_settings_status,system_settings_commands::system_startup_configure,system_settings_commands::adb_control_configure,system_settings_commands::adb_control_action,firewall_status,firewall_allow,album_scan,album_catalog,album_thumbnail,album_select,album_select_range,album_begin,album_pause,album_resume,album_status,album_start,album_prepare,album_cleanup,album_cancel,shell_send_commands::shell_send_status,shell_send_commands::shell_send_confirm,shell_send_commands::shell_send_cancel,shell_send_commands::shell_send_dismiss,shell_send_commands::shell_send_configure,mirror_commands::mirror_status,mirror_commands::mirror_input,mirror_commands::mirror_release,mirror_commands::mirror_volume,mirror_commands::mirror_presented,mirror_commands::mirror_files,mirror_commands::mirror_cancel_files,mirror_commands::mirror_deliver,mirror_commands::mirror_drag,desktop_update_status,desktop_update_configure,desktop_update_check,desktop_update_install,notification_status,notification_enable,notification_action,group_audio_commands::group_audio_status,group_audio_commands::group_audio_action,audio_status,audio_devices,audio_configure,audio_volume,audio_stop,phone_update_status,phone_update_refresh,phone_update_install,screen_video_window::video_status,screen_video_window::video_subscribe,screen_video_window::video_consumed,screen_video_window::video_recover,screen_video_window::video_stop,screen_video_window::video_fullscreen,screen_status,screen_frame,screen_stop,screen_fullscreen,peripheral_status,peripheral_request,peripheral_devices,peripheral_driver_website,peripheral_open,peripheral_copy_photo,peripheral_photo_preview,clipboard_status,clipboard_enable,session_status, select_transport, start_session, start_bluetooth_session,stop_session,stop_wifi_session,stop_bluetooth_session, connect_pc, pairing_qr, set_device_name, revoke_device,file_resume_setting,lan_speed_start,transfer_status,file_auto_receive,send_file,choose_received_dir,transfer_open_location,transfer_open_file,transfer_thumbnail,open_received_dir,transfer_action,chat_status,chat_send,shared_chat_status,shared_chat_send_file,shared_chat_send,chat_send_screenshot,recent_files,send_file_path,save_file_path,floating::show_chat_ball,floating::ball_layout,floating::hide_chat_ball,floating::drag_chat_ball,floating::copy_chat_text])
        .build(context)
        .expect("无法启动 LinkOS")
        .run(|app, event| {
            if let tauri::RunEvent::WindowEvent{label,event:tauri::WindowEvent::CloseRequested{api,..},..}=&event {
                if let Some(id)=label.strip_prefix("screen-"){let id=id.to_string();let handle=app.clone();tauri::async_runtime::spawn(async move {let _=handle.state::<Sessions>().lock().await.screen.stop(&id,"电脑已关闭投屏窗口");});}
                else if let Some(id)=label.strip_prefix("video-"){let id=id.to_string();let handle=app.clone();tauri::async_runtime::spawn(async move {handle.state::<Sessions>().lock().await.video.stop(&id,"电脑已关闭投屏窗口");});}
                else {api.prevent_close();if let Some(w)=app.get_webview_window(label){let _=w.hide();}}
            }
            if let tauri::RunEvent::Exit = event {
                use tauri::Manager;
                let api=app.state::<LocalApi>().0.lock().ok().and_then(|mut value|value.take());
                if let Some(api)=api{tauri::async_runtime::block_on(api.stop());}
                app.state::<std::sync::Arc<adb_control::Hub>>().shutdown();
                let usb=app.state::<std::sync::Arc<usb_connection::Hub>>().inner().clone();
                tauri::async_runtime::block_on(usb.shutdown());
                app.state::<phone_update::Updater>().shutdown();
                tauri::async_runtime::block_on(async { app.state::<Sessions>().lock().await.stop().await; });
                let _=app.state::<runtime_status::RuntimeStatus>().publish("stopped","");
            }
        });
}
