// Browser integration against the explicit UX fixture; requires Playwright and a local Vite server.
const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const out=process.env.LINKOS_UI_OUTPUT;
if(!out)throw new Error('Set LINKOS_UI_OUTPUT to a task-owned evidence directory');
fs.mkdirSync(out,{recursive:true});
(async()=>{
 const browser=await chromium.launch({headless:true,...(process.env.LINKOS_BROWSER?{executablePath:process.env.LINKOS_BROWSER}:{})});
 const context=await browser.newContext({viewport:{width:1100,height:850},reducedMotion:'reduce'}),page=await context.newPage(),errors=[];
 page.on('pageerror',e=>errors.push(String(e)));
 const a='a'.repeat(64),b='b'.repeat(64),checks=[];
 const check=name=>checks.push(name);
 const home=()=>page.locator('[data-view=devices]').click();
 const tool=id=>page.locator(`#devices [data-open="${id}"]`).click();
 const back=()=>page.locator('.shell-back').click();
 const target=async id=>{await home();await page.locator('#current-device').selectOption(id);};
 const calls=()=>page.evaluate(()=>window.__uxCalls);
 try{
  await page.goto(`${process.env.LINKOS_UI_URL||'http://127.0.0.1:5194'}/tests/ux-preview.html`);
  await page.waitForFunction(()=>document.querySelector('#current-device')?.value==='a'.repeat(64));
  assert.deepEqual(await page.locator('.bottom-nav button').allTextContents(),['设备','聊天','设置']);
  assert.equal(await page.locator('.current-device-status').innerText(),'已连接 · Wi-Fi');
  assert.equal(await page.locator('.detail-content > div:visible').count(),0);
  assert.equal(await page.locator('.home-tools button').count(),4);check('three tabs and phone-style home without expanded tools');
  await tool('clipboard-tools');assert.equal(await page.locator('#detail-title').innerText(),'共享剪贴板');
  assert.equal(await page.locator('.detail-content > div:visible').count(),1);await back();
  assert.equal(await page.evaluate(()=>document.activeElement?.dataset.open),'clipboard-tools');check('one detail panel and keyboard focus returns to entry');
  await page.locator('[data-view=conversation]').click();await page.locator('.chat-draft').fill('draft for A');
  await page.locator('#conversation [data-select-device]').click();await page.locator('#current-device').selectOption(b);
  await page.locator('[data-view=conversation]').click();assert.equal(await page.locator('.chat-draft').inputValue(),'');
  await page.locator('.chat-draft').fill('draft for B');await target(a);await page.locator('[data-view=conversation]').click();
  assert.equal(await page.locator('.chat-draft').inputValue(),'draft for A');check('target switch preserves per-phone message drafts');
  assert.deepEqual((await calls()).filter(c=>['clipboard_enable','notification_enable','chat_send','peripheral_request','send_file'].includes(c.command)),[]);check('navigation and target selection grant no permissions or capture');
  await home();await page.locator('[data-send=image]').click();await page.locator('[data-send=file]').click();
  const sends=(await calls()).filter(c=>c.command==='send_file');assert.deepEqual(sends.map(c=>c.args),[{device:a,image:true},{device:a,image:false}]);check('home pickers use the selected peer and image filter flag');
  await tool('files');await page.waitForFunction(()=>document.querySelector('#file-history')?.textContent.includes('received-1.png'));
  await page.locator('#file-history button').filter({hasText:'打开文件'}).click();assert((await calls()).some(c=>c.command==='transfer_open_file'&&c.args.device===a&&c.args.id==='1'.repeat(32)));
  await target(b);await tool('files');await page.waitForFunction(()=>document.querySelector('#file-history')?.textContent.includes('received-2.png'));
  assert(!await page.locator('#file-history').innerText().then(t=>t.includes('received-1.png')));
  await page.locator('#file-history button').filter({hasText:'所在文件夹'}).click();assert((await calls()).some(c=>c.command==='transfer_open_location'&&c.args.device===b));check('persistent received-file actions remain scoped to peer');
  await target(a);await tool('folders');assert.equal(await page.locator('[data-op=camera]').isVisible(),false);
  await page.locator('[data-op=roots]').click();await target(b);await tool('folders');await page.waitForTimeout(1600);
  assert.equal(await page.locator('.phone-browser').isVisible(),false);assert(!await page.locator('#peripherals').innerText().then(t=>t.includes('A 的文件夹')));
  await back();await tool('peripherals');assert.equal(await page.locator('[data-op=roots]').isVisible(),false);assert.equal(await page.locator('[data-op=camera]').isVisible(),true);check('folder and capture pages separated; late result cannot leak across peers');
  await home();await tool('notifications');assert.equal(await page.locator('.notification-toggle input').isChecked(),false);
  await target(a);await tool('notifications');await page.waitForFunction(()=>document.querySelector('.notification-toggle input')?.checked);check('notification detail follows target without automatic authorization');
  await page.locator('[data-view=settings]').click();await page.locator('#settings [data-open=connection-options]').click();assert.equal(await page.locator('#connection-options').getAttribute('aria-hidden'),'false');assert.equal(await page.locator('.trusted-panel').isVisible(),false);
  await back();assert.equal(await page.locator('#settings').isVisible(),true);
  for(const id of ['phone-update','desktop-update']){await page.locator(`#settings [data-open="${id}"]`).click();assert.equal(await page.locator(`#${id}`).isVisible(),true);await back();}check('settings disclosure and both update pages retained');
  await home();await page.evaluate(()=>window.__uxDevices.forEach(d=>d.connected=false));await page.waitForFunction(()=>document.querySelector('[data-send=image]')?.disabled);check('offline send controls disabled');
  await page.evaluate(()=>window.__uxDevices.splice(0));await page.waitForFunction(()=>document.querySelector('#device-name')?.textContent==='添加手机');
  assert.equal(await page.locator('.device-choice').isVisible(),false);assert.equal(await page.locator('[data-send=file]').isDisabled(),true);
  await page.evaluate(()=>window.__uxHideHistory=true);await page.waitForFunction(()=>document.querySelector('.transfer-island')?.hidden);
  await page.screenshot({path:path.join(out,'home-empty.png')});check('unbound empty state hides target selector');
  await page.evaluate(a=>window.__uxDevices.push({device_id:a,device_name:'测试手机 A',connected:true,transport:'Wi-Fi',permissions:[]}),a);
  await page.waitForFunction(()=>document.querySelector('[data-send=file]')?.disabled===false);
  await page.evaluate(()=>window.__uxFailSession=true);await page.waitForFunction(()=>document.querySelector('.current-device-status')?.textContent==='连接状态暂不可用');assert.equal(await page.locator('[data-send=file]').isDisabled(),true);
  await page.evaluate(()=>window.__uxFailSession=false);await page.waitForFunction(()=>document.querySelector('[data-send=file]')?.disabled===false);check('read failures disable sending and recover');
  await page.waitForTimeout(9000);
  await page.screenshot({path:path.join(out,'home-wide.png')});
  await page.emulateMedia({colorScheme:'dark'});await page.screenshot({path:path.join(out,'home-dark.png')});
  for(const width of [360,720,1440]){
   await page.setViewportSize({width,height:850});
   for(const id of ['home','files','folders','peripherals','notifications','audio-tools','screen-tools','clipboard-tools']){
    await home();if(id!=='home')await tool(id);
    assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),`${id} overflows at ${width}`);
   }
  }
  await home();await page.screenshot({path:path.join(out,'home-narrow-dark.png')});
  await page.emulateMedia({colorScheme:'light'});await page.setViewportSize({width:360,height:780});await page.screenshot({path:path.join(out,'home-narrow.png'),fullPage:true});check('light/dark and 360/720/1440px layouts');
  await page.setViewportSize({width:720,height:850});await page.evaluate(()=>document.documentElement.style.zoom='1.25');await home();
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  assert.deepEqual(errors,[]);check('no browser exceptions');
  fs.writeFileSync(path.join(out,'browser-check.json'),JSON.stringify({passed:true,fixture:true,checks,errors},null,2));
  console.log(`PASS ${checks.length} desktop-shell browser checks.`);
 }finally{await context.close();await browser.close();}
})().catch(error=>{console.error(error);process.exitCode=1;});
