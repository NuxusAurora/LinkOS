//! Local diagnostic manifest, deliberately excludes pairing tokens and user content.
use crate::runtime_config::RuntimeConfig;
use sha2::{Digest,Sha256};
use std::{path::PathBuf,sync::Mutex};
pub struct RuntimeStatus { path:Option<PathBuf>, base:serde_json::Value, write:Mutex<()> }
impl RuntimeStatus {
    pub fn new(config:&RuntimeConfig)->Result<Self,String> {
        let mut base=serde_json::json!({});
        if config.testing() {
            let exe=std::env::current_exe().map_err(|e|e.to_string())?;
            let hash=format!("{:x}",Sha256::digest(std::fs::read(&exe).map_err(|e|e.to_string())?));
            base=serde_json::json!({"instance":config.instance,"pid":std::process::id(),"executable":exe,"sha256":hash,
                "started_unix_ms":std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap_or_default().as_millis(),
                "root":config.root});
        }
        Ok(Self {path:config.root.as_ref().map(|p|p.join("runtime.json")),base,write:Mutex::new(())})
    }
    pub fn publish(&self,phase:&str,endpoint:&str)->Result<(),String> {
        let Some(path)=&self.path else{return Ok(())};
        let _guard=self.write.lock().map_err(|_|"运行状态锁不可用")?;
        crate::runtime_config::reject_links(path)?;
        crate::runtime_config::reject_links(&path.with_extension("pending"))?;
        let mut data=self.base.clone();data["phase"]=phase.into();data["endpoint"]=endpoint.into();
        crate::trust::atomic_write(path,&serde_json::to_vec_pretty(&data).map_err(|e|e.to_string())?)
    }
    pub fn stop_requested(&self)->bool {
        let Some(path)=self.path.as_ref().map(|p|p.with_file_name("stop-request.json")) else{return false};
        if crate::runtime_config::reject_links(&path).is_err(){return false}
        let Ok(bytes)=std::fs::read(&path) else{return false};
        if bytes.len()>1024 {return false}
        let Ok(value)=serde_json::from_slice::<serde_json::Value>(&bytes) else{return false};
        value["pid"]==self.base["pid"] && value["started_unix_ms"]==self.base["started_unix_ms"]
    }
}
