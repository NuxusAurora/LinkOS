const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),path=require('node:path');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 const page=await browser.newPage({viewport:{width:760,height:900}}),errors=[];page.on('pageerror',e=>errors.push(String(e)));
 const add=async(id,device)=>page.evaluate(({id,device})=>window.__photoRows.push({id,device,op:'photo',phase:'completed',location:'fixture.jpg',detail:'照片已保存',preview:'',entries:[],packets:0}),{id,device});
 try{
  await page.goto(`${process.env.LINKOS_UI_URL}/tests/photo-preview.html`);
  assert.equal(await page.locator('.phone-photo').isVisible(),false);
  await add('1'.repeat(32),'a'.repeat(64));await page.waitForFunction(()=>window.__photoPending.length===1);
  assert.match(await page.locator('.phone-photo-status').innerText(),/正在显示/);
  await page.evaluate(()=>window.__photoContext.select('b'.repeat(64)));
  await page.evaluate(()=>window.__photoPending.shift()(window.__photoPicture));
  await page.waitForTimeout(900);assert.equal(await page.locator('.phone-photo').isVisible(),false);
  await add('2'.repeat(32),'b'.repeat(64));await page.waitForFunction(()=>window.__photoPending.length===1);
  await page.evaluate(()=>window.__photoPending.shift()(window.__photoPicture));await page.locator('.phone-photo-open').waitFor();
  assert.equal(await page.locator('.phone-photo-status').innerText(),'已收到');
  assert.equal(await page.evaluate(()=>window.__photoShown.length),1);
  assert.equal(await page.locator('.phone-photo-image').evaluate(i=>i.naturalWidth),640);
  await page.waitForTimeout(1600);assert.equal(await page.evaluate(()=>window.__photoCalls.length),2);
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'photo-wide.png')});
  await page.setViewportSize({width:360,height:740});assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await page.screenshot({path:path.join(process.env.LINKOS_UI_OUTPUT,'photo-narrow.png')});
  await add('3'.repeat(32),'b'.repeat(64));await page.waitForFunction(()=>window.__photoPending.length===1);
  await page.evaluate(()=>window.__photoPending.shift()({mime:'image/jpeg',data:'broken',width:1,height:1}));await page.locator('.phone-photo-retry').waitFor();
  assert.equal(await page.evaluate(()=>window.__photoShown.length),2);
  await page.locator('.phone-photo-retry').click();await page.waitForFunction(()=>window.__photoPending.length===1);
  await page.evaluate(()=>window.__photoPending.shift()(window.__photoPicture));await page.locator('.phone-photo-open').waitFor();
  assert.equal(await page.evaluate(()=>window.__photoShown.length),2);
  assert.deepEqual(errors,[]);console.log('PASS photo loading/display/no repeated reads/error retry/late peer result/360px checks');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
