const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 const page=await browser.newPage({viewport:{width:760,height:720}}),errors=[];page.on('pageerror',e=>errors.push(String(e)));
 try {
  await page.goto(`${process.env.LINKOS_UI_URL}/tests/camera-flip-preview.html`);
  const flip=page.locator('.phone-camera-flip');await flip.waitFor();assert.equal(await flip.isEnabled(),true);
  await flip.click();assert.equal(await flip.innerText(),'翻转中…');assert.equal(await flip.isDisabled(),true);
  assert.deepEqual(await page.evaluate(()=>window.__flipCalls),[{device:'a'.repeat(64),op:'camera_flip',entry:'1'.repeat(32),offset:0,audio:null}]);
  // Flip commands carry no audio endpoint, even if the microphone picker has a selection.
  await page.evaluate(()=>{window.__flipRows[1].phase='completed';window.__flipRows[0].detail='前置摄像头正在使用';});
  await page.waitForFunction(()=>document.querySelector('.phone-camera-flip')?.disabled===false);
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'camera-flip-wide.png')});
  await page.setViewportSize({width:360,height:740});assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'camera-flip-narrow.png')});
  await page.evaluate(()=>window.__flipRows[0].phase='waiting');await page.waitForFunction(()=>document.querySelector('.phone-camera-flip')?.disabled===true);
  await page.evaluate(()=>window.__flipRows[0].phase='stopped');await page.waitForFunction(()=>!document.querySelector('.phone-camera-flip'));
  assert.deepEqual(errors,[]);fs.writeFileSync(path.join(process.env.LINKOS_UI_OUTPUT,'camera-flip-browser.json'),JSON.stringify({passed:true,fixture:true,checks:['active camera action','one scoped command','pending disabled','completion recovers','360px no overflow','unconfirmed disabled','stopped removed'],errors},null,2));
  console.log('PASS camera flip browser checks');
 } finally {await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
