#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
#[cfg(test)]
mod protocol;
mod connection_settings;
mod session_protocol;
mod pairing_key;
mod identity;
mod trust;
mod session;
mod lan_addresses;
mod transfer_protocol;
mod transfer;
mod chat;
mod clipboard;
mod native_clipboard;
mod peripheral_protocol;
mod peripherals;
mod media_bridge;
mod local_files;
mod floating;
mod rfcomm;
mod runtime_config;
mod runtime_status;
#[cfg(windows)]
mod single_instance;

use tauri::Manager;
type Sessions = tokio::sync::Mutex<session::SessionService>;
struct Business {
    files:std::sync::Arc<transfer::Hub>,
    chat:std::sync::Arc<chat::Hub>,
    clipboard:std::sync::Arc<clipboard::Hub>,
    peripherals:std::sync::Arc<peripherals::Hub>,
}

#[tauri::command]
async fn peripheral_status(state:tauri::State<'_,Business>)->Result<peripherals::Snapshot,String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"手机工具状态不可用".into())}
#[tauri::command]
async fn peripheral_request(device:String,op:String,entry:String,offset:u32,audio:Option<u32>,state:tauri::State<'_,Business>)->Result<String,String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.request(&device,&op,&entry,offset,audio)).await.map_err(|_|"手机工具请求失败")?}
#[tauri::command]
async fn peripheral_devices()->Result<media_bridge::Availability,String>{tauri::async_runtime::spawn_blocking(media_bridge::availability).await.map_err(|_|"系统外设检测失败".into())}
#[tauri::command]
async fn peripheral_open(id:String,folder:bool,state:tauri::State<'_,Business>)->Result<(),String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.open(&id,folder)).await.map_err(|_|"打开文件失败")?}
#[tauri::command]
async fn peripheral_copy_photo(id:String,state:tauri::State<'_,Business>)->Result<(),String>{let hub=state.peripherals.clone();tauri::async_runtime::spawn_blocking(move||hub.copy_photo(&id)).await.map_err(|_|"照片处理失败")?}

#[tauri::command]
async fn clipboard_status(state:tauri::State<'_,Business>)->Result<clipboard::Snapshot,String>{let hub=state.clipboard.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"剪贴板状态不可用".into())}
#[tauri::command]
async fn clipboard_enable(device:String,enabled:bool,state:tauri::State<'_,Sessions>)->Result<(),String>{state.lock().await.clipboard_permission(device,enabled)}

#[tauri::command]
async fn chat_status(state:tauri::State<'_,Business>)->Result<Vec<chat::Entry>,String> {let hub=state.chat.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"聊天状态不可用".into())}
#[tauri::command]
async fn chat_send(device:String,text:String,state:tauri::State<'_,Business>)->Result<(),String> {let hub=state.chat.clone();tauri::async_runtime::spawn_blocking(move||hub.send(&device,text)).await.map_err(|_|"聊天发送失败")?}
#[tauri::command]
async fn recent_files(app:tauri::AppHandle)->Result<local_files::Recent,String>{let roots=if let Some(root)=&app.state::<runtime_config::RuntimeConfig>().root {vec![root.join("fixtures")]}else{vec![app.path().desktop_dir(),app.path().document_dir(),app.path().download_dir()].into_iter().flatten().collect()};tauri::async_runtime::spawn_blocking(move||local_files::recent(roots)).await.map_err(|_|"近期文件检索失败".into())}
#[tauri::command]
async fn send_file_path(device:String,path:String,state:tauri::State<'_,Business>)->Result<(),String>{
    let path=std::path::PathBuf::from(path);if !path.is_absolute() || !path.is_file(){return Err("请选择有效文件".into())}
    let files=state.files.clone();if files.snapshot().tasks.iter().any(|t|t.device_id==device && ["preparing","waiting","offered","transferring","verifying"].contains(&t.phase.as_str())){return Err("该手机正在传输，请完成后再发送".into())}
    files.request(&device,transfer::Input::Send(path))
}

#[tauri::command]
async fn session_status(state: tauri::State<'_, Sessions>,status:tauri::State<'_,runtime_status::RuntimeStatus>) -> Result<session::Snapshot, String> {
    let snapshot=state.lock().await.snapshot();status.publish("ready",&snapshot.wifi_endpoint)?;Ok(snapshot)
}
#[tauri::command]
async fn start_session(ip: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { let mut service=state.lock().await; service.remember_channels(Some(true),None,Some(ip.clone()))?; service.start(ip).await }
#[tauri::command]
async fn start_bluetooth_session(state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String>{let mut service=state.lock().await; service.remember_channels(None,Some(true),None)?; service.start_bluetooth().await}
#[tauri::command]
async fn stop_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { let mut service=state.lock().await; service.remember_channels(Some(false),Some(false),None)?; Ok(service.stop().await) }
#[tauri::command]
async fn stop_wifi_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { let mut service=state.lock().await; service.remember_channels(Some(false),None,None)?; Ok(service.stop_wifi().await) }
#[tauri::command]
async fn stop_bluetooth_session(state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { let mut service=state.lock().await; service.remember_channels(None,Some(false),None)?; Ok(service.stop_bluetooth().await) }
#[tauri::command]
async fn pairing_qr(name: String, state: tauri::State<'_, Sessions>) -> Result<session::QrDisplay, String> { state.lock().await.qr(name) }
#[tauri::command]
async fn revoke_device(id: String, state: tauri::State<'_, Sessions>) -> Result<session::Snapshot, String> { state.lock().await.revoke(id) }
#[tauri::command]
async fn transfer_status(state:tauri::State<'_,Business>)->Result<transfer::Snapshot,String> {let hub=state.files.clone();tauri::async_runtime::spawn_blocking(move||hub.snapshot()).await.map_err(|_|"传输状态不可用".into())}
#[tauri::command]
async fn file_auto_receive(id:String,enabled:bool,state:tauri::State<'_,Sessions>)->Result<session::Snapshot,String> {state.lock().await.file_permission(id,enabled)}
#[tauri::command]
async fn send_file(window:tauri::WebviewWindow,device:String,state:tauri::State<'_,Business>)->Result<bool,String> {
    let files=state.files.clone();
    let Some(file)=rfd::AsyncFileDialog::new().set_parent(&window).set_title("选择发送到手机的文件").pick_file().await else {return Ok(false)};
    if device.is_empty(){return Err("先连接并选择接收手机".into())}
    files.request(&device,transfer::Input::Send(file.path().to_path_buf()))?;Ok(true)
}
#[tauri::command]
async fn choose_received_dir(state:tauri::State<'_,Business>)->Result<(),String> {
    let files=state.files.clone();let Some(folder)=rfd::AsyncFileDialog::new().set_title("选择 LinkOS 收件文件夹").pick_folder().await else {return Ok(())};tauri::async_runtime::spawn_blocking(move||files.directory(folder.path().to_path_buf())).await.map_err(|_|"收件设置失败")?
}
#[tauri::command]
async fn transfer_action(device:String,id:String,action:String,state:tauri::State<'_,Business>)->Result<(),String> {
    let input=match action.as_str() {"accept"=>transfer::Input::Accept(id),"reject"=>transfer::Input::Reject(id),"cancel"=>transfer::Input::Cancel(id),_=>return Err("未知文件操作".into())};state.files.request(&device,input)
}

fn main() {
    let local=std::env::var_os("LOCALAPPDATA").map(std::path::PathBuf::from).unwrap_or_default();
    let config=runtime_config::RuntimeConfig::parse(std::env::args().skip(1),&local).unwrap_or_else(|e|{eprintln!("{e}");std::process::exit(2)});
    // Hold the OS handle for the complete app lifetime, including hidden/tray mode.
    // This happens before any identity, listener, tray or window is created.
    #[cfg(windows)]
    let _instance = match if config.testing(){single_instance::InstanceGuard::named(&config.lock_name())}else{single_instance::InstanceGuard::acquire()} {
        Ok(Some(guard)) => guard,
        Ok(None) => return,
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
        .manage(config)
        .manage(status)
        .setup(|app| {
            let config=app.state::<runtime_config::RuntimeConfig>();
            let mut service=if let Some(root)=&config.root {session::SessionService::isolated(root.join("state"),root.join("received"))}else{session::SessionService::with_received_dir(app.path().app_local_data_dir()?,app.path().document_dir()?.join("LinkOS/Received"))};
            let native=std::sync::Arc::new(native_clipboard::NativeClipboard::default());
            let clipboard_dir=if let Some(root)=&config.root {root.join("state")}else{app.path().app_local_data_dir()?};
            service.clipboard=clipboard::Hub::open(clipboard_dir,native.clone()).map_err(std::io::Error::other)?;
            service.peripherals.photo_access(native.clone());
            let peripherals=service.peripherals.clone();
            let clipboard=service.clipboard.clone();
            if config.testing() {tauri::async_runtime::block_on(service.start("127.0.0.1".into())).map_err(std::io::Error::other)?;}
            let endpoint=service.snapshot().wifi_endpoint;
            app.manage(Business{files:service.files.clone(),chat:service.chat.clone(),clipboard:service.clipboard.clone(),peripherals:service.peripherals.clone()});
            app.manage(Sessions::new(service));
            if let Some(root)=&config.root {
                for window in &app.config().app.windows {
                    tauri::WebviewWindowBuilder::from_config(app,window)?.data_directory(root.join("webview")).build()?;
                }
            }
            if let Some(window)=app.get_webview_window("main"){native.set_owner(window.hwnd()?.0 as isize);}
            tauri::async_runtime::spawn(async move {
                loop {tokio::time::sleep(std::time::Duration::from_millis(350)).await;let hub=clipboard.clone();let _=tauri::async_runtime::spawn_blocking(move||hub.tick()).await;}
            });
            tauri::async_runtime::spawn(async move {loop {tokio::time::sleep(std::time::Duration::from_millis(350)).await;let hub=peripherals.clone();let _=tauri::async_runtime::spawn_blocking(move||hub.tick()).await;}});
            if !config.testing() {
                let handle=app.handle().clone();
                tauri::async_runtime::spawn(async move {handle.state::<Sessions>().lock().await.restore_channels().await;});
            }
            floating::create(app)?;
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
        .invoke_handler(tauri::generate_handler![peripheral_status,peripheral_request,peripheral_devices,peripheral_open,peripheral_copy_photo,clipboard_status,clipboard_enable,session_status, start_session, start_bluetooth_session,stop_session,stop_wifi_session,stop_bluetooth_session, pairing_qr, revoke_device,transfer_status,file_auto_receive,send_file,choose_received_dir,transfer_action,chat_status,chat_send,recent_files,send_file_path,floating::show_chat_ball,floating::ball_layout,floating::hide_chat_ball,floating::drag_chat_ball,floating::copy_chat_text])
        .build(context)
        .expect("无法启动 LinkOS")
        .run(|app, event| {
            if let tauri::RunEvent::WindowEvent{label,event:tauri::WindowEvent::CloseRequested{api,..},..}=&event {api.prevent_close();if let Some(w)=app.get_webview_window(label){let _=w.hide();}}
            if let tauri::RunEvent::Exit = event {
                use tauri::Manager;
                tauri::async_runtime::block_on(async { app.state::<Sessions>().lock().await.stop().await; });
                let _=app.state::<runtime_status::RuntimeStatus>().publish("stopped","");
            }
        });
}
