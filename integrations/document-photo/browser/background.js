const MENU = 'linkos-insert-phone-photo', HOST = 'dev.linkos.document_photo';
const patterns = chrome.runtime.getManifest().content_scripts[0].matches;
chrome.runtime.onInstalled.addListener(() => {
  chrome.contextMenus.removeAll(() => chrome.contextMenus.create({id: MENU, title: '插入手机照片', contexts: ['editable', 'page'], documentUrlPatterns: patterns}));
});
const busy = new Map();
function message(tabId, frameId, documentId, data) {
  return chrome.tabs.sendMessage(tabId, data, documentId ? {documentId} : {frameId});
}
async function insert(tabId, frameId, documentId) {
  if (busy.has(tabId)) return;
  let port;
  const job = {cancelled: false}; busy.set(tabId, job);
  try {
    const capture = await message(tabId, frameId, documentId, {action: 'capture'});
    if (!capture?.token) throw new Error('请在可编辑的文档正文中右键');
    documentId = capture.documentId || documentId;
    port = chrome.runtime.connectNative(HOST);
    const ask = data => new Promise((resolve, reject) => {
      let timer;
      const clean = () => { clearTimeout(timer); port.onMessage.removeListener(receive); port.onDisconnect.removeListener(disconnect); };
      const receive = result => { clean(); result.phase === 'failed' ? reject(new Error(result.error)) : resolve(result); };
      const disconnect = () => { clean(); reject(new Error(chrome.runtime.lastError?.message || 'LinkOS照片连接已结束')); };
      port.onMessage.addListener(receive); port.onDisconnect.addListener(disconnect);
      timer = setTimeout(() => { clean(); reject(new Error('等待LinkOS响应超时')); }, 40000);
      port.postMessage(data);
    });
    await message(tabId, frameId, documentId, {action: 'status', text: '等待手机拍照…'});
    await ask({action: 'begin'});
    const deadline = Date.now() + 240000;
    while (true) {
      if (job.cancelled || Date.now() > deadline) throw new Error('本次插入已取消或超时');
      const check = await message(tabId, frameId, documentId, {action: 'check', token: capture.token});
      if (!check?.valid) throw new Error('原文档位置已失效，未自动插入');
      const result = await ask({action: 'poll'});
      if (result.phase === 'ready') break;
      await new Promise(resolve => setTimeout(resolve, 400));
    }
    const tab = await chrome.tabs.get(tabId);
    // Preserve the tab's activation state: don't switch from another user-selected tab.
    if (!tab.active) throw new Error('已切换文档，照片已保留');
    const restored = await message(tabId, frameId, documentId, {action: 'restore', token: capture.token});
    if (!restored?.valid) throw new Error('原文档位置已失效，照片已保留');
    // LinkOS may foreground its result preview. Only refocus this still-active original tab.
    await chrome.windows.update(tab.windowId, {focused: true});
    const final = await message(tabId, frameId, documentId, {action: 'check', token: capture.token});
    if (job.cancelled || !final?.valid) throw new Error('原文档位置已失效');
    await ask({action: 'paste'});
    await message(tabId, frameId, documentId, {action: 'status', text: '照片已发送至文档，请核对插入结果'});
  } catch (error) {
    await message(tabId, frameId, documentId, {action: 'status', text: error.message || '无法插入手机照片'}).catch(() => {});
    chrome.action.setBadgeText({tabId, text: '!'}).catch(() => {});
    chrome.action.setTitle({tabId, title: error.message || '无法插入手机照片'}).catch(() => {});
  } finally {
    if (port) { try { port.postMessage({action: 'cancel'}); port.disconnect(); } catch {} }
    busy.delete(tabId);
  }
}
chrome.contextMenus.onClicked.addListener((info, tab) => { if (info.menuItemId === MENU && tab?.id) void insert(tab.id, info.frameId || 0); });
chrome.runtime.onMessage.addListener((data, sender, reply) => {
  if (!sender.tab?.id || sender.id !== chrome.runtime.id) return;
  if (data.action === 'insert') { void insert(sender.tab.id, sender.frameId, sender.documentId); reply({accepted: true}); }
  if (data.action === 'cancel') { const job = busy.get(sender.tab.id); if (job) job.cancelled = true; reply({accepted: true}); }
});
chrome.tabs.onRemoved.addListener(id => { const job = busy.get(id); if (job) job.cancelled = true; });
