use crate::{chat, transfer};
use serde::Serialize;
use std::{collections::{BTreeMap,BTreeSet}, path::PathBuf, sync::{Arc,Mutex,Weak}, time::Duration};
use tokio::sync::Semaphore;

#[derive(Default)]
pub(crate) struct SharedChat {
    pub(crate) chat: Arc<chat::Hub>,
    senders: Mutex<BTreeMap<String,Weak<Semaphore>>>,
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
        // Pin each worker to the authenticated session selected for this batch.
        // A receiver waiting for confirmation only occupies its own sender.
        let batch=Arc::new(batch);
        let mut senders=self.senders.lock().map_err(|_|"共享发送状态不可用")?;
        senders.retain(|_,gate|gate.strong_count()>0);
        let mut count=0;
        for (session,peer) in targets {
            let gate=senders.get(&session).and_then(Weak::upgrade)
                .unwrap_or_else(||Arc::new(Semaphore::new(1)));
            senders.insert(session.clone(),Arc::downgrade(&gate));
            let Ok(permit)=gate.try_acquire_owned() else {
                for (_,name,id) in batch.iter(){self.chat.file_status(&peer,id,name,true,"failed");}
                continue;
            };
            count+=1;
            let files=files.clone();
            let chat=self.chat.clone();
            let batch=batch.clone();
            for (_,name,id) in batch.iter(){chat.file_status(&peer,id,name,true,"sending");}
            tokio::spawn(async move {
                let _permit=permit;
                for (path,name,id) in batch.iter() {
                    let mut status="failed";
                    if let Ok(handle)=files.tracked_group(&peer,path.clone(),&session).await {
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
                    chat.file_status(&peer,id,name,true,status);
                }
            });
        }
        if count==0 {return Err("所选设备均在发送文件，请稍后再试".into())}
        Ok(count)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::transfer_protocol::Control;
    use tokio::time::timeout;

    #[tokio::test]
    async fn stalled_recipient_does_not_delay_other_file_offers() {
        let root = tempfile::tempdir().unwrap();
        let inbox = root.path().join("received");
        std::fs::create_dir(&inbox).unwrap();
        let files = transfer::Hub::new(root.path().join("state"), inbox);
        let path = root.path().join("example.txt");
        std::fs::write(&path, b"payload").unwrap();
        let group = SharedChat::default();
        let slow = "a".repeat(64);
        let fast = "b".repeat(64);
        let _slow_chat = group.chat.attach("a".into(), slow.clone());
        let _fast_chat = group.chat.attach("b".into(), fast.clone());
        let (slow_files, mut slow_wire) = files.attach_group("a".into(), slow.clone(), "Slow".into(), false);
        let (_fast_files, mut fast_wire) = files.attach_group("b".into(), fast.clone(), "Fast".into(), false);
        assert_eq!(group.send_files(files.clone(), vec![path]).unwrap(), 2);
        let deadline = Duration::from_secs(5);
        let offer = timeout(deadline, slow_wire.recv()).await.unwrap().unwrap();
        assert!(matches!(Control::parse(offer.to_text().unwrap()), Ok(Control::Offer { .. })));

        let offer = timeout(deadline, fast_wire.recv()).await.unwrap().unwrap();
        let Control::Offer { id, .. } = Control::parse(offer.to_text().unwrap()).unwrap() else { panic!("expected file offer") };
        let reply = |control: Control| files.route("b", tokio_tungstenite::tungstenite::Message::Text(control.text().into())).unwrap();
        reply(Control::Accept { v: 1, id: id.clone() });
        let chunk = timeout(deadline, fast_wire.recv()).await.unwrap().unwrap();
        assert!(chunk.is_binary() && chunk.into_data().ends_with(b"payload"));
        drop(slow_files);
        reply(Control::Ack { v: 1, id: id.clone(), offset: 7 });
        let finish = timeout(deadline, fast_wire.recv()).await.unwrap().unwrap();
        assert!(matches!(Control::parse(finish.to_text().unwrap()), Ok(Control::Finish { .. })));
        reply(Control::Complete { v: 1, id });
        timeout(deadline, async {
            loop {
                let rows = group.chat.snapshot();
                if rows.iter().any(|r| r.peer_id==slow && r.status=="failed")
                    && rows.iter().any(|r| r.peer_id==fast && r.status=="delivered") { break; }
                tokio::time::sleep(Duration::from_millis(10)).await;
            }
        }).await.unwrap();
    }
}
