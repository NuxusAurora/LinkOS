const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),path=require('node:path');
const fs=require('node:fs');
const count=fs.readdirSync(path.join(__dirname,'../../docs/releases')).filter(n=>/^\d+\.\d+\.\d+\.md$/.test(n)).length;
const version=JSON.parse(fs.readFileSync(path.join(__dirname,'../package.json'),'utf8')).version;
(async()=>{
 const {releaseNoteText}=await import("../src/release-notes.mjs");
 const expected=releaseNoteText(fs.readFileSync(path.join(__dirname,"../../docs/releases",version+".md"),"utf8"));
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 try{
  const page=await browser.newPage(),errors=[];page.on('pageerror',e=>errors.push(String(e)));
  for(const width of [360,1000])for(const colorScheme of ['light','dark']){
   await page.setViewportSize({width,height:800});await page.emulateMedia({colorScheme});
   await page.goto(`${process.env.LINKOS_UI_URL}/tests/update-progress-preview.html`);
   await page.evaluate(async()=>{await import('/src/phone-shell.css');document.querySelector('body>div').classList.add('phone-shell');});
   const section=page.locator('#desktop .release-notes');await section.waitFor();
   const items=section.locator('details');assert.equal(await items.count(),count);
   assert.equal(await items.first().getAttribute('open'),'');
   assert((await items.first().innerText()).includes(`LinkOS ${version}`));assert((await items.first().innerText()).includes(expected.split('\n').find(line=>line.startsWith('• '))));
   const previous=section.locator('summary').filter({hasText:/^LinkOS 0\.2\.17$/}).locator('..');assert.equal(await previous.getAttribute('open'),null);
   await previous.locator('summary').click();assert.match(await previous.innerText(),/防火墙/);
   await previous.locator('summary').click();assert.equal(await previous.getAttribute('open'),null);
   await section.locator('summary').first().focus();await page.keyboard.press('Enter');
   assert.equal(await items.first().getAttribute('open'),null);
   await page.keyboard.press('Enter');assert.equal(await items.first().getAttribute('open'),'');
   assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
   assert.deepEqual(await page.evaluate(()=>window.__updateInstalls),[]);
   await section.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,`announcements-${width}-${colorScheme}.png`)});
  }
  await page.evaluate(async()=>{
   const {mountReleaseNotes}=await import('/src/release-notes.mjs');
   const host=document.querySelector('#desktop .release-notes').parentElement;
   mountReleaseNotes(host,[{version:'9.0.0',text:'<img src=x onerror="window.__unsafe=true">'}]);
  });
  assert.equal(await page.locator('.release-notes img').count(),0);
  assert.match(await page.locator('.release-notes .release-notes-body').innerText(),/<img/);
  await page.evaluate(async()=>{const {mountReleaseNotes}=await import('/src/release-notes.mjs');mountReleaseNotes(document.querySelector('.release-notes').parentElement,[]);});
  assert.match(await page.locator('.release-notes').innerText(),/暂无更新公告/);
  await page.reload();await page.locator('.release-notes').waitFor();
  await page.evaluate(async()=>{await import('/src/phone-shell.css');document.querySelector('body>div').classList.add('phone-shell');});
  await page.evaluate(()=>Object.assign(window.__updates.desktop,{phase:'available',detail:'新版可用',target_version:'99.0.0',notice:1,notes:'# LinkOS 99.0.0\n\n- 修复连接并改进更新说明'}));
  await page.locator('.update-dialog[open]').waitFor();
  assert.match(await page.locator('[data-prompt-notes]').innerText(),/修复连接并改进更新说明/);
  const colors=await page.locator('.update-dialog [data-update]').evaluate(e=>({fg:getComputedStyle(e).color,bg:getComputedStyle(e).backgroundColor}));
  assert.equal(colors.fg,'rgb(32, 33, 38)');assert.equal(colors.bg,'rgb(139, 194, 255)');
  await page.locator('[data-later]').click();
  await page.evaluate(()=>Object.assign(window.__updates.desktop,{phase:'downloading',detail:'正在下载新版',downloaded:37,total:100}));
  await page.waitForFunction(()=>document.querySelector('[data-update-status]').textContent==='正在下载新版');
  assert.match(await page.locator('[data-target-notes]').innerText(),/修复连接并改进更新说明/);
  assert.match(await page.locator('[data-target-title]').innerText(),/99\.0\.0/);
  assert.deepEqual(await page.evaluate(()=>window.__updateInstalls),[]);
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'this-update-downloading.png')});
  await page.evaluate(()=>Object.assign(window.__updates.desktop,{phase:'available',target_version:'100.0.0',notice:2,notes:''}));
  await page.waitForFunction(()=>document.querySelector('[data-target-notes]').textContent==='本次更新暂无说明');
  assert.equal(await page.locator('[data-prompt-notes]').innerText(),'本次更新暂无说明');
  await page.locator('[data-later]').click();
  await page.evaluate(()=>Object.assign(window.__updates.desktop,{phase:'current',target_version:null,notes:''}));
  await page.waitForFunction(()=>document.querySelector('.target-release-notes').hidden);
  assert.deepEqual(errors,[]);console.log('PASS announcements: four layouts, version order, expand/collapse/keyboard, inert text, empty state, no install');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
