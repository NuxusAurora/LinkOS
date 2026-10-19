// Presentation state only; phone content and unread markers never persist.
export function createNotificationCenter() {
  /** @type {string|null} */
  let device = null;
  /** @type {Map<string,string>} */
  let versions = new Map();
  const unread = new Map();
  return {
    /** @param {{device:string|null,ready:boolean,items:import('./notifications').Item[]}} snapshot */
    sync(snapshot, reading = false) {
      if (snapshot.device !== device || !snapshot.ready) {
        versions.clear();unread.clear();device = snapshot.device;
      }
      const items = snapshot.ready ? snapshot.items : [];
      const active = new Map(items.map(item => [item.id, item.revision]));
      for (const [id, revision] of unread) {
        if (active.get(id) !== revision) unread.delete(id);
      }
      const changed = items.filter(item => versions.get(item.id) !== item.revision);
      for (const item of changed) unread.set(item.id, item.revision);
      if (reading) unread.clear();
      versions = active;
      return { unread: unread.size, latest: changed[0] ?? null };
    },
    read() { unread.clear(); },
  };
}
