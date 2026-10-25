//! Tauri and authenticated loopback API share settings services.
use serde::Deserialize;
use serde_json::{json, Value};
use std::sync::Arc;
use tauri::Manager;
#[derive(Debug)]
pub enum Command {
    Status,
    Startup(Toggle),
    Adb(Toggle),
    Prepare,
    Refresh,
    Pair(Pair),
    Connect(Address),
    Start(Target),
    Stop,
}
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Toggle {
    pub enabled: bool,
}
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Address {
    pub address: String,
}
#[derive(Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Pair {
    pub address: String,
    pub code: String,
}
impl std::fmt::Debug for Pair {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Pair")
            .field("address", &self.address)
            .field("code", &"[redacted]")
            .finish()
    }
}
#[derive(Debug, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Target {
    pub serial: String,
}
#[derive(Deserialize)]
#[serde(deny_unknown_fields)]
struct Empty {}
fn decode<T: serde::de::DeserializeOwned>(body: &[u8]) -> Result<T, u16> {
    serde_json::from_slice(body).map_err(|_| 400)
}
pub fn route(method: &str, path: &str, body: &[u8]) -> Result<Command, u16> {
    Ok(match (method, path) {
        ("GET", "/v1/system-settings") => Command::Status,
        ("PUT", "/v1/system-settings/startup") => Command::Startup(decode(body)?),
        ("PUT", "/v1/system-settings/adb") => Command::Adb(decode(body)?),
        ("POST", "/v1/system-settings/adb/prepare") => {
            let _: Empty = decode(body)?;
            Command::Prepare
        }
        ("POST", "/v1/system-settings/adb/refresh") => {
            let _: Empty = decode(body)?;
            Command::Refresh
        }
        ("POST", "/v1/system-settings/adb/pair") => Command::Pair(decode(body)?),
        ("POST", "/v1/system-settings/adb/connect") => Command::Connect(decode(body)?),
        ("POST", "/v1/system-settings/adb/start") => Command::Start(decode(body)?),
        ("POST", "/v1/system-settings/adb/stop") => {
            let _: Empty = decode(body)?;
            Command::Stop
        }
        _ => return Err(404),
    })
}
pub async fn execute(app: tauri::AppHandle, c: Command) -> Result<Value, String> {
    let startup = app.state::<Arc<crate::startup::Startup>>().inner().clone();
    let adb = app.state::<Arc<crate::adb_control::Hub>>().inner().clone();
    tokio::task::spawn_blocking(move || match c {
        Command::Status => Ok(json!({"startup":startup.snapshot(),"adb":adb.snapshot()})),
        Command::Startup(c) => Ok(json!(startup.configure(c.enabled)?)),
        Command::Adb(c) => {
            adb.configure(c.enabled)?;
            if c.enabled && adb.snapshot().phase == "idle" {
                adb.prepare()?;
            }
            Ok(json!(adb.snapshot()))
        }
        Command::Prepare => Ok(json!(adb.prepare()?)),
        Command::Refresh => Ok(json!(adb.act("refresh", "", "")?)),
        Command::Pair(c) => {
            let code = zeroize::Zeroizing::new(c.code);
            Ok(json!(adb.act("pair", &c.address, &code)?))
        }
        Command::Connect(c) => Ok(json!(adb.act("connect", &c.address, "")?)),
        Command::Start(c) => Ok(json!(adb.act("start", &c.serial, "")?)),
        Command::Stop => Ok(json!(adb.stop())),
    })
    .await
    .map_err(|_| "系统设置操作失败")?
}
#[tauri::command]
pub async fn system_settings_status(app: tauri::AppHandle) -> Result<Value, String> {
    execute(app, Command::Status).await
}
#[tauri::command]
pub async fn system_startup_configure(
    enabled: bool,
    app: tauri::AppHandle,
) -> Result<Value, String> {
    execute(app, Command::Startup(Toggle { enabled })).await
}
#[tauri::command]
pub async fn adb_control_configure(enabled: bool, app: tauri::AppHandle) -> Result<Value, String> {
    execute(app, Command::Adb(Toggle { enabled })).await
}
#[tauri::command]
pub async fn adb_control_action(
    action: String,
    address: Option<String>,
    code: Option<String>,
    serial: Option<String>,
    app: tauri::AppHandle,
) -> Result<Value, String> {
    let c = match action.as_str() {
        "prepare" => Command::Prepare,
        "refresh" => Command::Refresh,
        "stop" => Command::Stop,
        "pair" => Command::Pair(Pair {
            address: address.ok_or("缺少配对地址")?,
            code: code.ok_or("缺少配对码")?,
        }),
        "connect" => Command::Connect(Address {
            address: address.ok_or("缺少连接地址")?,
        }),
        "start" => Command::Start(Target {
            serial: serial.ok_or("缺少设备")?,
        }),
        _ => return Err("ADB 操作无效".into()),
    };
    execute(app, c).await
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rejects_arbitrary_commands_and_extra_fields() {
        assert!(route("POST", "/v1/system-settings/adb/shell", b"{}").is_err());
        assert!(route(
            "POST",
            "/v1/system-settings/adb/pair",
            br#"{"address":"a","code":"123456","command":"reboot"}"#
        )
        .is_err());
        assert!(route(
            "PUT",
            "/v1/system-settings/startup",
            br#"{"enabled":true,"path":"other"}"#
        )
        .is_err());
        assert!(route(
            "POST",
            "/v1/system-settings/adb/stop",
            br#"{"serial":"all"}"#
        )
        .is_err());
        assert!(matches!(
            route("GET", "/v1/system-settings", b""),
            Ok(Command::Status)
        ));
    }
}
