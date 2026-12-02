use crate::chat;
use serde::Serialize;
use std::{collections::BTreeSet, sync::{Arc, Mutex}};

#[derive(Default)]
pub(crate) struct SharedChat {
    members: Mutex<BTreeSet<String>>,
    pub(crate) chat: Arc<chat::Hub>,
}

#[derive(Serialize)]
pub(crate) struct Snapshot {
    pub(crate) members: BTreeSet<String>,
    online: BTreeSet<String>,
    messages: Vec<chat::Entry>,
}

impl SharedChat {
    pub(crate) fn select(&self, members: BTreeSet<String>) -> Result<(), String> {
        let mut current = self.members.lock().map_err(|_| "共享会话不可用")?;
        for id in current.difference(&members) { self.chat.revoke(id); }
        *current = members;
        Ok(())
    }

    pub(crate) fn remove(&self, id: &str) {
        if let Ok(mut members) = self.members.lock() {
            members.remove(id);
            self.chat.revoke(id);
        }
    }

    pub(crate) fn contains(&self, device: &str) -> bool {
        self.members.lock().is_ok_and(|selected| selected.contains(device))
    }

    pub(crate) fn snapshot(&self) -> Result<Snapshot, String> {
        let members = self.members.lock().map_err(|_| "共享会话不可用")?.clone();
        Ok(Snapshot { members, online: self.chat.connected_peers(), messages: self.chat.snapshot() })
    }

    pub(crate) fn send(&self, text: &str) -> Result<(), String> {
        let members = self.members.lock().map_err(|_| "共享会话不可用")?;
        self.chat.send_shared(&members, text)
    }
}
