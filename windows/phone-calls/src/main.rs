//! Bounded capability probe. Never answers, dials, records, unpairs or changes audio.
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use std::time::Duration;
use windows::{
    ApplicationModel::{Calls::PhoneLineTransportDevice, Package},
    Devices::Enumeration::{DeviceAccessStatus, DeviceInformation},
    Win32::System::WinRT::{RoInitialize, RoUninitialize, RO_INIT_MULTITHREADED},
};

fn alias(id: &str) -> String { format!("{:x}", Sha256::digest(id.as_bytes())) }
fn error(stage: &str, e: impl std::fmt::Display) -> Value { json!({"stage":stage,"error":e.to_string()}) }

// Registration belongs only to this probe identity; never unregister an older owner.
struct Registration { device: PhoneLineTransportDevice, owned: bool }
impl Drop for Registration { fn drop(&mut self) { if self.owned { let _=self.device.UnregisterApp(); } } }

fn candidate(args:&[String])->Result<Option<String>,String>{
    Ok(match args {
        [] => None,
        [flag, id] if ["--request-access","--exercise-registration"].contains(&flag.as_str()) && id.len() == 64 && id.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b)) => Some(id.clone()),
        _ => return Err("usage: linkos-call-probe [--request-access|--exercise-registration <candidate-sha256>]".into()),
    })
}
async fn run(args: Vec<String>) -> Result<Value, String> {
    let requested = candidate(&args)?;
    let package = Package::Current().and_then(|p| p.Id()).and_then(|i| i.FullName());
    let identity = match package { Ok(name) => json!({"present":true,"name":name.to_string()}), Err(e) => json!({"present":false,"error":format!("{:08X}",e.code().0)}) };
    let selector = match PhoneLineTransportDevice::GetDeviceSelector() {
        Ok(v) => v,
        Err(e) => return Ok(json!({"identity":identity,"supported":false,"failure":error("selector",e)})),
    };
    let operation = DeviceInformation::FindAllAsyncAqsFilter(&selector).map_err(|e|e.to_string())?;
    let devices = match tokio::time::timeout(Duration::from_secs(10), operation.clone()).await {
        Ok(result) => result.map_err(|e|e.to_string())?,
        Err(_) => {let _=operation.Cancel();return Err("device enumeration timed out".into());}
    };
    let mut rows=Vec::new();
    for index in 0..devices.Size().map_err(|e|e.to_string())?.min(32) {
        let info=devices.GetAt(index).map_err(|e|e.to_string())?;
        let raw=info.Id().map_err(|e|e.to_string())?;
        let id=alias(&raw.to_string());
        let device=match PhoneLineTransportDevice::FromId(&raw) { Ok(v)=>v,Err(e)=>{rows.push(json!({"id":id,"failure":error("from_id",e)}));continue} };
        let mut row=json!({"id":id,"name":info.Name().map(|v|v.to_string()).unwrap_or_default(),
            "transport_interface_paired":info.Pairing().and_then(|p|p.IsPaired()).ok(),
            "registered":device.IsRegistered().ok(),"routing":device.AudioRoutingStatus().ok().map(|v|v.0)});
        if requested.as_ref()==Some(&id) {
            let operation=device.RequestAccessAsync().map_err(|e|e.to_string())?;
            match tokio::time::timeout(Duration::from_secs(15),operation.clone()).await {
                Ok(Ok(status))=>{
                    row["access"]=json!(if status==DeviceAccessStatus::Allowed {"allowed"} else if status==DeviceAccessStatus::DeniedBySystem {"denied_by_system"} else if status==DeviceAccessStatus::DeniedByUser {"denied_by_user"} else {"unspecified"});
                    if status==DeviceAccessStatus::Allowed && args[0]=="--exercise-registration" {
                        let before=device.IsRegistered().map_err(|e|e.to_string())?;
                        // Set ownership before invoking RegisterApp, including partial failure paths.
                        let registration=Registration{device:device.clone(),owned:!before};
                        row["registered_before"]=json!(before);
                        match device.RegisterApp() {
                            Err(e)=>{row["failure"]=error("register",format!("{:08X}: {e}",e.code().0));},
                            Ok(())=>{
                                let registered=device.IsRegistered().map_err(|e|e.to_string())?;
                                row["registered_after"]=json!(registered);
                                if registered {
                                    let operation=device.ConnectAsync().map_err(|e|e.to_string())?;
                                    match tokio::time::timeout(Duration::from_secs(10),operation.clone()).await {
                                        Ok(Ok(connected))=>{row["connected"]=json!(connected);row["routing_after"]=json!(device.AudioRoutingStatus().ok().map(|v|v.0));},
                                        Ok(Err(e))=>{row["failure"]=error("connect",e);},
                                        Err(_)=>{let _=operation.Cancel();row["failure"]=error("connect","timed out");}
                                    }
                                }
                            }
                        }
                        drop(registration);
                        row["registered_after_cleanup"]=json!(device.IsRegistered().ok());
                    }
                },
                Ok(Err(e))=>{row["failure"]=error("request_access",e);},
                Err(_)=>{let _=operation.Cancel();row["failure"]=error("request_access","timed out");}
            }
        }
        rows.push(row);
    }
    if requested.as_ref().is_some_and(|id| !rows.iter().any(|row|row["id"].as_str()==Some(id))) {return Err("candidate no longer available".into())}
    Ok(json!({"identity":identity,"supported":true,"devices":rows,"ready":false,
        "detail":"Probe only: access is not registration, connection or verified call audio"}))
}

#[cfg(test)]mod tests{
    use super::*;
    #[test]fn writes_require_explicit_action_and_exact_candidate(){
        assert_eq!(candidate(&[]).unwrap(),None);
        for flag in ["--request-access","--exercise-registration"]{assert_eq!(candidate(&[flag.into(),"a".repeat(64)]).unwrap(),Some("a".repeat(64)));}
        for args in [vec!["--register-all".into()],vec!["--exercise-registration".into()],vec!["--request-access".into(),"phone".into()],vec!["--request-access".into(),"A".repeat(64)],vec!["--request-access".into(),"a".repeat(64),"extra".into()]]{assert!(candidate(&args).is_err());}
    }
}

#[tokio::main(flavor="current_thread")]
async fn main() {
    if let Err(e)=unsafe {RoInitialize(RO_INIT_MULTITHREADED)} {eprintln!("{}",error("initialize",e));std::process::exit(1)}
    let result=run(std::env::args().skip(1).collect()).await;
    unsafe {RoUninitialize()};
    match result {Ok(value)=>println!("{value}"),Err(e)=>{eprintln!("{}",error("probe",e));std::process::exit(1)}}
}
