const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 const page=await browser.newPage({viewport:{width:760,height:740}}),errors=[];page.on('pageerror',e=>errors.push(String(e)));
 try{
  await page.goto(`${process.env.LINKOS_UI_URL}/tests/update-progress-preview.html`);
  const bar=page.locator('#desktop progress'),phone=page.locator('#phone progress');await bar.waitFor();
  assert.equal(await bar.getAttribute('value'),'0.37');assert.match(await page.locator('#desktop .update-progress-value').innerText(),/^37% · 37.0 MB \/ 100.0 MB$/);
  assert.equal(await phone.getAttribute('value'),null);assert(await phone.isVisible());
  const checkbox=await page.locator('[data-auto-update]').boundingBox();assert(checkbox&&checkbox.width<=24&&checkbox.height<=24);
  assert.equal(await page.locator('#desktop [data-current-version]').innerText(),'当前版本：0.2.4');
  assert.equal(await page.locator('#desktop [data-check-update]').isDisabled(),true);
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'update-progress-wide.png')});
  await page.setViewportSize({width:360,height:740});assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'update-progress-narrow.png')});
  async function stage(phase,extra={}){await page.evaluate(({phase,extra})=>Object.assign(window.__updates.desktop,{phase,detail:phase,...extra}),{phase,extra});await page.waitForFunction(phase=>document.querySelector('#desktop [data-update-status]').textContent===phase,phase);}
  await stage('downloading',{downloaded:1024,total:null});assert.equal(await bar.getAttribute('value'),null);assert.match(await page.locator('#desktop .update-progress-value').innerText(),/已下载/);
  for(const phase of ['checking','rebuilding','verifying','installing']){await stage(phase);assert(await bar.isVisible());assert.equal(await bar.getAttribute('value'),null);}
  await stage('downloading',{downloaded:0,total:20});assert.equal(await bar.getAttribute('value'),'0');
  await stage('waiting_idle');assert.equal(await bar.getAttribute('value'),'1');assert.equal(await page.locator('#desktop .update-progress-value').innerText(),'下载完成');
  for(const phase of ['failed','current','disabled']){await stage(phase);assert.equal(await bar.isVisible(),false);}
  await stage('current');await page.locator('#desktop [data-check-update]').click();await page.waitForFunction(()=>window.__updateChecks===1);
  await page.evaluate(()=>Object.assign(window.__updates.phone,{phase:'installing',detail:'正在安装手机版'}));await page.waitForFunction(()=>document.querySelector('#phone #update-detail').textContent==='正在安装手机版');assert(await phone.isVisible());assert.equal(await phone.getAttribute('value'),null);
  await page.evaluate(()=>Object.assign(window.__updates.phone,{phase:'installed',detail:'安装完成'}));await page.waitForFunction(()=>document.querySelector('#phone #update-detail').textContent==='安装完成');assert.equal(await phone.isVisible(),false);
  assert.deepEqual(errors,[]);console.log('PASS update progress: known/unknown totals, stage reset/fallback, terminal cleanup, USB, 360px/760px');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
