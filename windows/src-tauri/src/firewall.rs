//! Windows Firewall adapter. No session, trust or UI state is owned here.
use base64::{engine::general_purpose::STANDARD, Engine};
use serde::{Deserialize, Serialize};
use std::{io::Read, process::{Command, Stdio}, time::{Duration, Instant}};
use std::sync::atomic::{AtomicBool, Ordering};
static AUTHORIZING: AtomicBool = AtomicBool::new(false);
struct Authorization;
impl Drop for Authorization { fn drop(&mut self) { AUTHORIZING.store(false,Ordering::Release); } }
fn now() -> u64 { std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap_or_default().as_secs() }
fn valid_expiry(value: Option<&str>, current: u64) -> bool {
    value.and_then(|s|s.parse::<u64>().ok()).is_some_and(|expiry|expiry>=current && expiry<=current.saturating_add(90))
}

#[derive(Debug, Deserialize, Serialize)]
pub struct Snapshot { pub configured: bool, pub restricted: bool, pub disabled: bool, pub profiles: i32 }

fn quote(value: &str) -> String { format!("'{}'", value.replace('\'', "''")) }
fn executable() -> Result<String,String> {
    crate::windows_paths::shell_path(&std::env::current_exe().map_err(|_|"无法读取程序路径")?).to_str().map(str::to_owned).ok_or("程序路径编码无效".into())
}
fn script(exe: &str, apply: bool) -> String {
    let prefix=format!("$ErrorActionPreference='Stop';[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false);$exe={};$policy=New-Object -ComObject HNetCfg.FwPolicy2;",quote(exe));
    let action=if apply { r#"
foreach($spec in @(@('LinkOS.LAN.TCP.53317.v1',6,'53317'),@('LinkOS.LAN.UDP.53318.v1',17,'53318'))) {
  $r=New-Object -ComObject HNetCfg.FWRule
  $r.Name=$spec[0];$r.Description='LinkOS local subnet connection';$r.ApplicationName=$exe
  $r.Protocol=$spec[1];$r.LocalPorts=$spec[2];$r.RemoteAddresses='LocalSubnet'
  $r.Direction=1;$r.Action=1;$r.Profiles=6;$r.InterfaceTypes='All';$r.EdgeTraversal=$false;$r.Enabled=$true
  $policy.Rules.Add($r)
}
"# } else { "" };
    format!("{prefix}{action}{}",r#"
$configured=$true
foreach($spec in @(@('LinkOS.LAN.TCP.53317.v1',6,'53317'),@('LinkOS.LAN.UDP.53318.v1',17,'53318'))) {
  try {$r=$policy.Rules.Item($spec[0])} catch {$configured=$false;continue}
  if(!$r.Enabled -or $r.Action -ne 1 -or $r.Direction -ne 1 -or $r.Protocol -ne $spec[1] -or $r.LocalPorts -ne $spec[2] -or $r.ApplicationName -ine $exe -or $r.Profiles -ne 6 -or $r.RemoteAddresses -ine 'LocalSubnet' -or $r.EdgeTraversal) {$configured=$false}
}
$profiles=$policy.CurrentProfileTypes;$restricted=($policy.LocalPolicyModifyState -ne 0) -or (($profiles -band 1) -ne 0);$disabled=$false
foreach($p in @(1,2,4)) {if(($profiles -band $p) -ne 0) {if($policy.BlockAllInboundTraffic($p)) {$restricted=$true};if(!$policy.FirewallEnabled($p)) {$disabled=$true}}}
# Conservative: a matching block may have a narrower remote scope. Never claim reachability.
foreach($r in $policy.Rules) {
 if(!$r.Enabled -or $r.Action -ne 0 -or $r.Direction -ne 1 -or ($r.Profiles -band $profiles) -eq 0) {continue}
 if($r.ApplicationName -and $r.ApplicationName -ne '*' -and $r.ApplicationName -ine $exe) {continue}
 foreach($spec in @(@(6,53317),@(17,53318))) {
  if($r.Protocol -ne 256 -and $r.Protocol -ne $spec[0]) {continue}
  $ports=$r.LocalPorts
  if(!$ports -or $ports -eq '*') {$restricted=$true;continue}
  foreach($part in $ports.Split(',')) {if($part -match '^\s*(\d+)(?:-(\d+))?\s*$') {$lo=[int]$Matches[1];$hi=$lo;if($Matches[2]){$hi=[int]$Matches[2]};if($spec[1] -ge $lo -and $spec[1] -le $hi){$restricted=$true}}}
 }
}
@{configured=$configured;restricted=$restricted;disabled=$disabled;profiles=$profiles}|ConvertTo-Json -Compress
"#)
}
fn encoded(script: &str) -> String { STANDARD.encode(script.encode_utf16().flat_map(u16::to_le_bytes).collect::<Vec<_>>()) }
fn run(script: &str, seconds: u64) -> Result<String,String> {
    use std::os::windows::process::CommandExt;
    use std::os::windows::ffi::OsStringExt;
    let mut buffer=[0u16;32768];
    let count=unsafe{windows::Win32::System::SystemInformation::GetSystemDirectoryW(Some(&mut buffer))} as usize;
    if count==0 || count>=buffer.len(){return Err("无法定位 Windows 系统目录".into())}
    let ps=std::path::PathBuf::from(std::ffi::OsString::from_wide(&buffer[..count])).join("WindowsPowerShell/v1.0/powershell.exe");
    let mut child=Command::new(ps).args(["-NoLogo","-NoProfile","-NonInteractive","-EncodedCommand",&encoded(script)])
        .creation_flags(0x08000000).stdin(Stdio::null()).stdout(Stdio::piped()).stderr(Stdio::null()).spawn().map_err(|_|"无法启动防火墙检查")?;
    let stdout=child.stdout.take().ok_or("无法读取防火墙检查")?;
    let reader=std::thread::spawn(move||{let mut data=Vec::new();let result=stdout.take(65537).read_to_end(&mut data);(result,data)});
    let deadline=Instant::now()+Duration::from_secs(seconds);
    let result=loop {match child.try_wait(){Ok(Some(s))=>break if s.success(){Ok(())}else{Err("防火墙操作失败或管理员授权已取消")},Ok(None) if Instant::now()<deadline=>std::thread::sleep(Duration::from_millis(50)),_=>{let _=child.kill();let _=child.wait();break Err("防火墙操作超时，请重新检查状态")}}};
    let (read,data)=reader.join().map_err(|_|"防火墙状态读取失败")?;
    result?;read.map_err(|_|"防火墙状态读取失败")?;
    if data.len()>65536{return Err("防火墙状态超出限制".into())}
    String::from_utf8(data).map_err(|_|"防火墙状态编码无效".into())
}
pub async fn status() -> Result<Snapshot,String> {
    tokio::task::spawn_blocking(||serde_json::from_str(&run(&script(&executable()?,false),15)?).map_err(|_|"无法解析防火墙状态".into())).await.map_err(|_|"防火墙检查失败")?
}
pub async fn allow(testing: bool) -> Result<Snapshot,String> {
    if testing {return Err("测试实例不能修改系统防火墙".into())}
    if AUTHORIZING.compare_exchange(false,true,Ordering::AcqRel,Ordering::Acquire).is_err(){return Err("已有防火墙授权等待处理".into())}
    let guard=Authorization;
    let confirmed=rfd::AsyncMessageDialog::new().set_title("允许 LinkOS 局域网连接")
        .set_description("为当前 LinkOS 程序放行 TCP 53317 和 UDP 53318 入站连接，仅限本地子网，适用于专用和公用网络。接下来需要 Windows 管理员授权。")
        .set_buttons(rfd::MessageButtons::YesNo).show().await;
    if confirmed!=rfd::MessageDialogResult::Yes {return Err("已取消防火墙授权".into())}
    tokio::task::spawn_blocking(|| {
        // Keep the guard in the worker even if the HTTP caller disconnects/times out.
        let _guard=guard;
        let expiry=now()+90;
        let outer=format!("$ErrorActionPreference='Stop';try {{$p=Start-Process -FilePath {} -ArgumentList '--configure-linkos-firewall {expiry}' -Verb RunAs -WindowStyle Hidden -PassThru -Wait;exit $p.ExitCode}}catch{{exit 1}}",quote(&executable()?));
        run(&outer,120).map(|_|())
    }).await.map_err(|_|"防火墙授权失败")??;
    status().await
}
/// Fixed privileged operation before desktop startup; no caller path/port/script is accepted.
pub fn worker_entry() -> bool {
    let args=std::env::args_os().skip(1).collect::<Vec<_>>();
    if args.first().is_none_or(|s|s!="--configure-linkos-firewall"){return false}
    // A consent prompt left open past the parent deadline must never apply later.
    let valid=valid_expiry(args.get(1).and_then(|s|s.to_str()),now());
    if args.len()!=2 || !valid {std::process::exit(2)}
    let result=executable().and_then(|exe|run(&script(&exe,true),15));
    std::process::exit(if result.is_ok(){0}else{1})
}

#[cfg(test)] mod tests {
    use super::*;
    #[test] fn paths_are_data_and_scope_is_fixed() {
        let value=script("C:\\a'b $x;\\LinkOS.exe",true);
        assert!(value.contains("$exe='C:\\a''b $x;\\LinkOS.exe'"));
        assert!(value.contains("$r.Profiles=6"));assert!(value.contains("$r.RemoteAddresses='LocalSubnet'"));
        assert!(!script("C:\\LinkOS.exe",false).contains("$policy.Rules.Add"));
        assert!(!value.contains("Rules.Remove"));assert!(!value.contains("FirewallEnabled="));
    }
    #[tokio::test] async fn test_instance_cannot_request_elevation() {assert!(allow(true).await.unwrap_err().contains("测试实例"));}
    #[test] fn delayed_or_arbitrary_helper_input_is_rejected() {
        for input in [None,Some("99"),Some("191"),Some("-1"),Some("100;anything"),Some("18446744073709551616")] {assert!(!valid_expiry(input,100));}
        assert!(valid_expiry(Some("100"),100));assert!(valid_expiry(Some("190"),100));
    }
    #[test] fn both_scripts_parse_without_executing_a_write() {
        for apply in [false,true] {
            let source=script("C:\\Program Files\\测试's\\LinkOS.exe",apply);
            let parser=format!("$tokens=$null;$errors=$null;$null=[System.Management.Automation.Language.Parser]::ParseInput({},[ref]$tokens,[ref]$errors);if($errors.Count){{exit 1}}",quote(&source));
            run(&parser,15).unwrap();
        }
    }
    #[tokio::test] async fn real_windows_com_status_is_read_only_and_decodes() {
        let value=status().await.unwrap();assert!((0..=7).contains(&value.profiles));
    }
    #[test] fn real_com_rule_objects_validate_without_adding_rules() {
        // Exercise the real COM setters, replacing only the persistent Add call.
        let dry=script(&executable().unwrap(),true).replace("$policy.Rules.Add($r)",r#"
if($r.ApplicationName -ine $exe -or $r.Profiles -ne 6 -or $r.RemoteAddresses -ine 'LocalSubnet' -or $r.Direction -ne 1 -or $r.Action -ne 1 -or !$r.Enabled -or $r.EdgeTraversal) {throw 'scope'}
if(!(($r.Protocol -eq 6 -and $r.LocalPorts -eq '53317') -or ($r.Protocol -eq 17 -and $r.LocalPorts -eq '53318'))) {throw 'port'}
$script:prepared++
"#);
        assert!(!dry.contains("$policy.Rules.Add"));
        let source=format!("$script:prepared=0;{dry};if($script:prepared -ne 2){{exit 1}}");
        run(&source,15).unwrap();
    }
}
