//! Optional recommendation only. No installer, arbitrary URL or audio state.
pub const WEBSITE: &str = "https://vb-audio.com/Cable/";

pub fn open_website() -> Result<(), String> {
    // Shell URL handlers can require STA COM. Own a fresh apartment rather
    // than changing or assuming the caller's reused Tokio worker apartment.
    std::thread::Builder::new().name("linkos-driver-website".into()).spawn(open_sta)
        .map_err(|_|launch_error())?.join().map_err(|_|launch_error())?
}
fn launch_error()->String {format!("无法打开浏览器，请访问 {WEBSITE}")}
fn open_sta() -> Result<(),String> {
    use windows::{core::{w, PCWSTR}, Win32::{System::Com::{CoInitializeEx,CoUninitialize,COINIT_APARTMENTTHREADED,COINIT_DISABLE_OLE1DDE},UI::{Shell::ShellExecuteW, WindowsAndMessaging::SW_SHOWNORMAL}}};
    unsafe {CoInitializeEx(None,COINIT_APARTMENTTHREADED | COINIT_DISABLE_OLE1DDE)}.ok().map_err(|_|launch_error())?;
    struct Apartment;
    impl Drop for Apartment {fn drop(&mut self){unsafe{CoUninitialize();}}}
    let _apartment=Apartment;
    let url: Vec<u16> = WEBSITE.encode_utf16().chain([0]).collect();
    let result = unsafe { ShellExecuteW(None, w!("open"), PCWSTR(url.as_ptr()), None, None, SW_SHOWNORMAL) };
    if result.0 as isize <= 32 {
        Err(launch_error())
    } else {
        Ok(())
    }
}
