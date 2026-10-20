const {chromium} = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const assert = require('node:assert/strict');
const fs = require('node:fs/promises'), path = require('node:path');
const {execFileSync}=require('node:child_process');
const root = process.env.LINKOS_DOCUMENT_PHOTO_OUTPUT;
const extension = path.resolve(process.env.LINKOS_DOCUMENT_PHOTO_PACKAGE, 'browser');
const fixture = `<!doctype html><html><head><meta charset="utf-8"><title>LinkOS document photo test</title><style>
body{font:16px system-ui;background:#fff;color:#111;margin:40px}#editor{padding:24px;border:1px solid #aaa;min-height:180px} [role=menu]{display:none;position:absolute;background:white;border:1px solid #999;padding:4px;width:210px;box-shadow:0 2px 5px #0002} [role=menu]>button{display:block;padding:6px 12px;border:0;background:transparent;font:inherit;width:100%;text-align:left}img{max-width:240px}
</style></head><body><h1>文档</h1><div id="editor" contenteditable="true" role="textbox">左边右边</div><div id="menu" role="menu"><button role="menuitem">复制</button><button role="menuitem">粘贴</button></div><script>
const editor=document.getElementById('editor'),menu=document.getElementById('menu');window.pastes=[];
editor.addEventListener('mousedown',e=>{if(e.button===2)e.preventDefault()});
editor.addEventListener('contextmenu',e=>{e.preventDefault();menu.style.cssText='display:block;left:'+e.clientX+'px;top:'+e.clientY+'px'});
editor.addEventListener('paste',e=>{e.preventDefault();const file=e.clipboardData.files[0];window.pastes.push({trusted:e.isTrusted,type:file?.type,size:file?.size});if(file){const img=document.createElement('img');img.src=URL.createObjectURL(file);const selection=getSelection(),range=selection.getRangeAt(0);range.insertNode(img);menu.style.display='none'}});
</script></body></html>`;
const exists = p => fs.access(path.join(root, p)).then(() => true, () => false);
async function until(check) {const deadline=Date.now()+15000;while(Date.now()<deadline){if(await check())return;await new Promise(r=>setTimeout(r,100));}throw new Error('Timed out');}
(async () => {
 const profile=path.join(root,'browser-profile');await fs.mkdir(path.join(profile,'Default'),{recursive:true});
 await fs.writeFile(path.join(profile,'Default','Preferences'),JSON.stringify({extensions:{ui:{developer_mode:true}}}));
 const browser = await chromium.launchPersistentContext(profile, {headless:false,executablePath:process.env.LINKOS_BROWSER,ignoreDefaultArgs:['--disable-extensions'],args:['--enable-unsafe-extension-debugging'],viewport:{width:900,height:680}});
 try {
  const cdp=await browser.browser().newBrowserCDPSession();
  const loaded=await cdp.send('Extensions.loadUnpacked',{path:extension});assert.equal(loaded.id,'nlaamhlhfpnolpmeoodlagohihmejaip');
  const processInfo=await cdp.send('SystemInfo.getProcessInfo');const browserPid=processInfo.processInfo.find(p=>p.type==='browser').id;
  await browser.route('https://docs.qq.com/**', route => route.fulfill({contentType:'text/html',body:fixture}));
  const page=await browser.newPage(); await page.goto('https://docs.qq.com/document/linkos-test');await page.bringToFront();
  const worker = browser.serviceWorkers()[0] || await browser.waitForEvent('serviceworker');
  assert.equal(new URL(worker.url()).host,'nlaamhlhfpnolpmeoodlagohihmejaip');
  async function context(){
    execFileSync(path.join(root,'NativeTestHost.exe'),['--activate-browser',String(browserPid)],{windowsHide:true});
    await page.locator('#editor').focus();await page.evaluate(()=>{const r=document.createRange(),e=document.querySelector('#editor');r.setStart(e.firstChild,2);r.collapse(true);getSelection().removeAllRanges();getSelection().addRange(r)});
    await page.locator('#editor').click({button:'right',position:{x:100,y:30}});await page.locator('[data-linkos-photo]').waitFor();
    assert.equal(await page.locator('[data-linkos-photo]').count(),1);
  }
  await context();await page.screenshot({path:path.join(root,'menu.png')});
  await page.locator('[data-linkos-photo]').click();await until(()=>exists('begun'));await fs.writeFile(path.join(root,'ready'),'1');
  await page.waitForFunction(()=>window.pastes.length===1,{},{timeout:20000});
  const paste=await page.evaluate(()=>window.pastes[0]);assert.equal(paste.trusted,true);assert.match(paste.type,/image\//);assert(paste.size>0);
  assert.equal(await page.locator('#editor').evaluate(e=>[...e.childNodes].map(n=>n.nodeName==='IMG'?'[照片]':n.textContent).join('')),'左边[照片]右边');
  await page.waitForFunction(()=>document.querySelector('#editor img')?.naturalWidth===64);
  assert.equal(await page.locator('#editor img').evaluate(e=>e.naturalHeight),40);await page.evaluate(()=>getSelection().removeAllRanges());
  await page.screenshot({path:path.join(root,'inserted.png')});
  // A second operation is cancelled while the same document remains open.
  await fs.rm(path.join(root,'ready'));await fs.rm(path.join(root,'begun'));await page.reload();await context();await page.locator('[data-linkos-photo]').click();await until(()=>exists('begun'));
  await page.locator('[data-linkos-status] button').click();await until(()=>exists('stopped'));assert.equal(await page.evaluate(()=>window.pastes.length),0);
  // A navigation discards its token; a late result cannot be inserted into the replacement document.
  await fs.rm(path.join(root,'stopped'));await fs.rm(path.join(root,'begun'));await page.reload();await context();await page.locator('[data-linkos-photo]').click();await until(()=>exists('begun'));
  await page.goto('https://docs.qq.com/document/replacement');await until(()=>exists('stopped'));await fs.writeFile(path.join(root,'ready'),'1');assert.equal(await page.evaluate(()=>window.pastes.length),0);
  // A different active tab must never receive the returned image.
  await fs.rm(path.join(root,'begun'));await fs.rm(path.join(root,'ready'));await page.reload();await page.bringToFront();await context();await page.locator('[data-linkos-photo]').click();await until(()=>exists('begun'));
  const other=await browser.newPage();await other.goto('https://docs.qq.com/document/other');await other.bringToFront();await fs.writeFile(path.join(root,'ready'),'1');
  await page.waitForFunction(()=>document.querySelector('[data-linkos-status]')?.textContent.includes('已切换文档'));assert.equal(await page.evaluate(()=>window.pastes.length),0);assert.equal(await other.evaluate(()=>window.pastes.length),0);await other.close();
  // The native guard independently rejects a replaced clipboard and a foreground window change.
  for (const [flag,error] of [['wrong-clipboard','图片剪贴板已变化'],['focus-change','原文档窗口已切换']]) {
    await fs.rm(path.join(root,'begun'));await fs.writeFile(path.join(root,flag),'1');await page.reload();await page.bringToFront();await context();await page.locator('[data-linkos-photo]').click();
    await page.waitForFunction(text=>document.querySelector('[data-linkos-status]')?.textContent.includes(text),error,{timeout:20000});
    assert.equal(await page.evaluate(()=>window.pastes.length),0);await fs.rm(path.join(root,flag));
  }
  await fs.rm(path.join(root,'begun'));await fs.rm(path.join(root,'ready'));await page.reload();await page.bringToFront();await context();await page.locator('[data-linkos-photo]').click();await until(()=>exists('begun'));
  await page.locator('#editor').evaluate(e=>e.textContent='已替换的正文');
  await page.waitForFunction(()=>document.querySelector('[data-linkos-status]')?.textContent.includes('位置已失效'));assert.equal(await page.evaluate(()=>window.pastes.length),0);
  console.log('PASS actual Chromium extension/native message/decoded image/trusted paste/original position/cancel/navigation/tab switch/clipboard and native foreground rejection');
 } catch(error) {
   for(const page of browser.pages()){console.error('TEST PAGE',page.url(),await page.locator('[data-linkos-status]').allTextContents().catch(()=>[]));}
   throw error;
 } finally {await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1});
