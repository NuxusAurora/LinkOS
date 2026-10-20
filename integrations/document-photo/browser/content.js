(() => {
  let anchor = null, menuTime = 0, point = {x: 0, y: 0};
  const editable = node => node instanceof Element && (node.isContentEditable || node.closest('[contenteditable="true"], [role="textbox"]') || node.matches('textarea,input') && !node.readOnly);
  function capture(event) {
    let target = event?.composedPath?.().find(editable) || (editable(document.activeElement) ? document.activeElement : null);
    // Canvas editors often keep the native paste target in a focused, same-origin input iframe.
    if (!target && document.activeElement instanceof HTMLIFrameElement) {
      try { const inner = document.activeElement.contentDocument; const active = inner?.activeElement;
        if (active && (active.isContentEditable || active.matches('textarea,input,[role="textbox"]'))) target = active;
      } catch { /* Cross-origin frames receive their own content script and token. */ }
    }
    // Canvas document apps retain a hidden input/iframe; a visible custom menu alone is insufficient.
    if (!target) { anchor = null; return; }
    target = target.closest('[contenteditable="true"], [role="textbox"]') || target;
    const selection = target.ownerDocument.getSelection();
    let range = selection?.rangeCount ? selection.getRangeAt(0).cloneRange() : null;
    if (range && !target.contains(range.startContainer)) range = null;
    if (target.isContentEditable && !range) { anchor = null; return; }
    if (range) range.collapse(true);
    anchor = {token: crypto.randomUUID(), href: location.href, target, range, startNode: range?.startContainer, start: target.selectionStart, end: target.selectionEnd};
    return anchor;
  }
  document.addEventListener('contextmenu', event => {
    menuTime = performance.now(); point = {x: event.clientX, y: event.clientY}; capture(event);
    setTimeout(extendMenu, 0); setTimeout(extendMenu, 100);
  }, true);
  function valid(token) {
    return !!anchor && anchor.token === token && anchor.href === location.href && anchor.target.isConnected && editable(anchor.target) && (!anchor.range || anchor.startNode.isConnected && anchor.target.contains(anchor.range.startContainer));
  }
  function extendMenu() {
    if (!anchor || performance.now() - menuTime > 1500) return;
    for (const menu of document.querySelectorAll('[role="menu"],.goog-menu')) {
      if (menu.querySelector('[data-linkos-photo]') || !menu.getClientRects().length || !/(复制|粘贴|\bcopy\b|\bpaste\b)/i.test(menu.textContent)) continue;
      const rect = menu.getBoundingClientRect();
      if (Math.abs(rect.left - point.x) > 500 || Math.abs(rect.top - point.y) > 500) continue;
      const button = document.createElement('button'); button.type = 'button'; button.role = 'menuitem'; button.dataset.linkosPhoto = 'true'; button.textContent = '插入手机照片';
      Object.assign(button.style, {display: 'block', width: '100%', textAlign: 'start', font: 'inherit', color: 'inherit', background: 'transparent', border: '0', padding: '6px 12px', cursor: 'pointer'});
      button.addEventListener('pointerdown', event => event.preventDefault());
      button.addEventListener('click', event => { event.preventDefault(); event.stopPropagation(); chrome.runtime.sendMessage({action: 'insert'}); });
      menu.append(button); break;
    }
  }
  new MutationObserver(extendMenu).observe(document, {childList: true, subtree: true});
  function status(text) {
    document.querySelector('[data-linkos-status]')?.remove();
    const box = document.createElement('div'); box.dataset.linkosStatus = 'true'; box.role = 'status';
    Object.assign(box.style, {position: 'fixed', bottom: '20px', left: '20px', zIndex: '2147483647', background: 'Canvas', color: 'CanvasText', border: '1px solid GrayText', padding: '8px 12px', font: '14px system-ui', maxWidth: 'min(420px, 90vw)'});
    box.append(document.createTextNode(text));
    if (text === '等待手机拍照…') { const cancel = document.createElement('button'); cancel.textContent = '取消'; cancel.style.marginInlineStart = '12px'; cancel.onclick = () => chrome.runtime.sendMessage({action: 'cancel'}); box.append(cancel); }
    document.documentElement.append(box); if (text !== '等待手机拍照…') setTimeout(() => box.remove(), 7000);
  }
  chrome.runtime.onMessage.addListener((data, sender, reply) => {
    if (sender.id !== chrome.runtime.id) return;
    if (data.action === 'capture') { reply(anchor ? {token: anchor.token} : {}); return; }
    if (data.action === 'status') { status(data.text); reply({}); return; }
    if (data.action === 'check') { reply({valid: valid(data.token)}); return; }
    if (data.action === 'restore') {
      const okay = valid(data.token);
      if (okay) {
        anchor.target.focus({preventScroll: true});
        if (anchor.range) { const selection = anchor.target.ownerDocument.getSelection(); selection.removeAllRanges(); selection.addRange(anchor.range); }
        if (typeof anchor.start === 'number' && anchor.target.setSelectionRange) anchor.target.setSelectionRange(anchor.start, anchor.start);
      }
      reply({valid: okay});
    }
  });
})();
