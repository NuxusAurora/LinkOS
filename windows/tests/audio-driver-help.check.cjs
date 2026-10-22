const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 const page=await browser.newPage({viewport:{width:760,height:900}}),errors=[];page.on('pageerror',e=>errors.push(String(e)));
 try{
  await page.goto(`${process.env.LINKOS_UI_URL}/tests/audio-driver-help.html`);
  const help=page.locator('.phone-driver-help'),website=page.getByRole('button',{name:'VB-CABLE 官网下载',exact:true});
  await help.waitFor();assert.match(await help.innerText(),/推荐.*其他虚拟音频驱动/);
  assert.match(await help.innerText(),/仅“手机作为电脑麦克风”.*其他功能无需此驱动，可以跳过/);
  assert.equal(await page.evaluate(()=>window.__driverState.calls.filter(c=>c.command==='peripheral_driver_website').length),0);
  assert.equal(await page.locator('.phone-audio-device').inputValue(),'','unknown driver never auto-selected');
  assert.equal(await page.locator('[data-op="microphone"]').isDisabled(),true);
  await website.click();assert.equal(await page.evaluate(()=>window.__driverState.calls.filter(c=>c.command==='peripheral_driver_website').length),1);
  await page.evaluate(()=>window.__driverState.failWebsite=true);await website.click();
  await page.waitForFunction(()=>window.__driverState.notices.some(t=>t.includes('https://vb-audio.com/Cable/')));assert.equal(await website.isEnabled(),true);
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'driver-help-wide.png')});
  await page.setViewportSize({width:360,height:740});await page.emulateMedia({colorScheme:'dark'});
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
  assert((await website.boundingBox()).height>=44);
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'driver-help-narrow-dark.png')});
  await page.locator('.phone-advanced').evaluate(d=>d.open=true);await page.locator('.phone-audio-device').selectOption('2147483655');
  assert.equal(await help.isVisible(),false);await page.locator('[data-op="microphone"]').click();
  assert.equal(await page.evaluate(()=>window.__driverState.calls.findLast(c=>c.command==='peripheral_request').args.audio),2147483655);
  await page.evaluate(()=>window.__driverState.availability.audio=[{id:1,name:'CABLE Input'}]);await page.locator('.phone-refresh').click();
  assert.equal(await page.locator('.phone-audio-device').inputValue(),'2147483655','refresh preserves explicit manual selection');
  await page.evaluate(()=>window.__driverState.availability.manual_audio=[]);await page.locator('.phone-refresh').click();
  assert.equal(await page.locator('.phone-audio-device').inputValue(),'1');assert.equal(await help.isVisible(),false);
  await page.evaluate(()=>{window.__driverState.availability.audio=[];window.__driverState.availability.manual_audio=[{id:2147483656,name:'Speakers'}];});await page.locator('.phone-refresh').click();
  assert.equal(await page.locator('.phone-audio-device').inputValue(),'');assert.equal(await help.isVisible(),true);
  assert.equal(await page.locator('[data-op="microphone"]').isDisabled(),true);
  await page.evaluate(()=>window.__driverState.availability.audio=[{id:1,name:'CABLE Input'},{id:2,name:'Voicemeeter Input'}]);await page.locator('.phone-driver-refresh').click();
  assert.equal(await help.isVisible(),false,'multiple installed receivers must not suggest a download');
  assert.match(await page.locator('.phone-system-note').innerText(),/选择/);
  assert.deepEqual(errors,[]);console.log('PASS missing-driver recommendation/manual opt-in/website explicit+failure/recheck/selection removal/360px dark/44px controls');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
