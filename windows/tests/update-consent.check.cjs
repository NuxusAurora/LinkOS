const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 const page=await browser.newPage({viewport:{width:760,height:740}}),errors=[];page.on('pageerror',e=>errors.push(String(e)));
 try{
  await page.goto(`${process.env.LINKOS_UI_URL}/tests/update-progress-preview.html`);
  async function offer(notice=1){await page.evaluate(notice=>Object.assign(window.__updates.desktop,{phase:'available',detail:'已检测到新版本 99.0.0',target_version:'99.0.0',notice}),notice);await page.locator('.update-dialog[open]').waitFor();}
  await page.evaluate(()=>{const other=document.createElement('dialog');other.id='other-confirmation';other.textContent='测试文件确认';document.body.append(other);other.showModal();Object.assign(window.__updates.desktop,{phase:'available',target_version:'99.0.0',notice:1});});await page.waitForTimeout(1100);assert.equal(await page.locator('.update-dialog').getAttribute('open'),null);assert.deepEqual(await page.evaluate(()=>window.__updateInstalls),[]);await page.evaluate(()=>{const other=document.querySelector('#other-confirmation');other.close();other.remove();});
  await offer();assert.match(await page.locator('.update-dialog').innerText(),/已检测到新版本/);
  assert.deepEqual(await page.evaluate(()=>window.__updateInstalls),[]);
  await page.locator('[data-later]').click();await page.waitForTimeout(1100);
  assert.equal(await page.locator('.update-dialog').getAttribute('open'),null);
  assert.deepEqual(await page.evaluate(()=>window.__updateInstalls),[]);
  assert.equal(await page.locator('[data-install-update]').isVisible(),true);
  await offer(2);await page.keyboard.press('Escape');await page.waitForTimeout(600);assert.deepEqual(await page.evaluate(()=>window.__updateInstalls),[]);
  await offer(3);await page.setViewportSize({width:360,height:740});
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'update-consent-narrow.png')});
  await page.locator('[data-update]').click();await page.waitForFunction(()=>window.__updateInstalls.length===1);
  assert.deepEqual(await page.evaluate(()=>window.__updateInstalls),['99.0.0']);
  await page.evaluate(()=>Object.assign(window.__updates.desktop,{phase:'current',target_version:null,enabled:false}));
  await page.waitForFunction(()=>!document.querySelector('[data-auto-update]').checked);
  await page.locator('[data-auto-update]').check();await page.waitForFunction(()=>window.__updateConfigurations.length===1);
  assert.deepEqual(await page.evaluate(()=>window.__updateConfigurations),[true]);
  await page.locator('[data-check-update]').click();await page.waitForFunction(()=>window.__updateChecks===1);
  assert.deepEqual(errors,[]);console.log('PASS update consent: waits for existing modal, prompt, later/Esc do not install, exact explicit install, enabling, manual check, 360px');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
