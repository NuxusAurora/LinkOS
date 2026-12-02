use crate::{chat, transfer};
use serde::Serialize;
use std::{collections::BTreeSet, path::PathBuf, sync::Arc, time::Duration};
use tokio::sync::Semaphore;

pub(crate) struct SharedChat {
    pub(crate) chat: Arc<chat::Hub>,
    file_batch: Arc<Semaphore>,
}

impl Default for SharedChat {
    fn default() -> Self {
        Self { chat: Arc::default(), file_batch: Arc::new(Semaphore::new(1)) }
    }
}

#[derive(Serialize)]
pub(crate) struct Snapshot {
    pub(crate) members: BTreeSet<String>,
    online: BTreeSet<String>,
    messages: Vec<chat::Entry>,
}

impl SharedChat {
    pub(crate) fn remove(&self, id: &str) { self.chat.revoke(id); }

    pub(crate) fn snapshot(&self) -> Result<Snapshot, String> {
        let online=self.chat.connected_peers();
        Ok(Snapshot { members: online.clone(), online, messages: self.chat.snapshot() })
    }

    pub(crate) fn send(&self,text:&str)->Result<(),String> {
        self.chat.send_shared(&self.chat.connected_peers(),text)
    }

    pub(crate) fn send_files(&self,files:Arc<transfer::Hub>,paths:Vec<PathBuf>)->Result<usize,String> {
        if paths.is_empty() || paths.len()>20 {return Err("请选择 1–20 个文件".into());}
        let targets=self.chat.connected_sessions();
        if targets.is_empty(){return Err("没有在线的组网设备".into());}
        let mut batch=Vec::with_capacity(paths.len());
        for path in paths {
            files.validate_send_path(&path)?;
            let name=path.file_name().and_then(|s|s.to_str())
                .filter(|s|crate::transfer_protocol::valid_name(s)).ok_or("文件名称无效")?.to_owned();
            batch.push((path,name,crate::peripheral_protocol::random_id()));
        }
        let count=targets.len();
        let permit=self.file_batch.clone().try_acquire_owned().map_err(|_|"请等待当前共享文件发送完成")?;
        let chat=self.chat.clone();
        for (_,name,id) in &batch {
            for (_,peer) in &targets {chat.file_status(peer,id,name,true,"sending");}
        }
        // Only sessions present at selection can receive the batch. Each sender streams from disk.
        tokio::spawn(async move {
            let _permit=permit;
            for (path,name,id) in batch {
                for (session,peer) in &targets {
                    let mut status="failed";
                    if let Ok(handle)=files.tracked_on(peer,path.clone(),Some(session)) {
                        loop {
                            if let Some(row)=handle.snapshot() {
                                match row.phase.as_str(){
                                    "completed"=>{status="delivered";break;}
                                    "failed"|"cancelled"|"rejected"=>break,
                                    _=>{}
                                }
                            }
                            if !handle.connected(){break;}
                            tokio::time::sleep(Duration::from_millis(100)).await;
                        }
                    }
                    chat.file_status(peer,&id,&name,true,status);
                }
            }
        });
        Ok(count)
    }
}
