//! Per-user startup entry; Windows StartupApproved remains owned by the user/system.
pub fn register(){
    #[cfg(windows)]{
        let result=(||->Result<(),Box<dyn std::error::Error>>{
            let exe=std::env::current_exe()?;let local=std::path::PathBuf::from(std::env::var_os("LOCALAPPDATA").ok_or("用户目录不可用")?);
            let parent=exe.parent().ok_or("安装目录不可用")?.to_string_lossy().to_lowercase();
            if ![local.join("Programs/LinkOS"),local.join("LinkOS")].iter().any(|p|p.to_string_lossy().to_lowercase()==parent){return Ok(())}
            let user=winreg::RegKey::predef(winreg::enums::HKEY_CURRENT_USER);
            let(key,_)=user.create_subkey("Software\\Microsoft\\Windows\\CurrentVersion\\Run")?;
            key.set_value("LinkOS",&format!("\"{}\" --background",exe.display()))?;Ok(())
        })();
        if result.is_err(){eprintln!("LinkOS 开机启动未登记");}
    }
}
