const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
(async()=>{
 const out=process.env.LINKOS_UI_OUTPUT;if(!out)throw Error('task output required');fs.mkdirSync(out,{recursive:true});
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 const page=await browser.newPage({viewport:{width:1100,height:850},reducedMotion:'reduce'}),errors=[];
 page.on('pageerror',e=>errors.push(String(e)));
 try{
  await page.goto(`${process.env.LINKOS_UI_URL}/tests/ux-preview.html`);
  await page.waitForSelector('#current-device');
  await page.locator('#current-device').selectOption('a'.repeat(64));
  await page.locator('#devices [data-open=files]').click();
  await page.waitForSelector('.inbox-thumbnail img');
  await page.waitForFunction(()=>document.querySelector('.inbox-thumbnail img').naturalWidth>0);
  const count=await page.evaluate(()=>window.__uxCalls.filter(c=>c.command==='transfer_thumbnail').length);
  await page.waitForTimeout(1200);
  assert.equal(await page.evaluate(()=>window.__uxCalls.filter(c=>c.command==='transfer_thumbnail').length),count);
  await page.locator('#history-search').fill('no match');assert.equal(await page.locator('.transfer-history-row').count(),0);
  assert.equal(await page.locator('#history-search').evaluate(e=>e===document.activeElement),true);
  await page.locator('#history-search').fill('received-1');assert.equal(await page.locator('.transfer-history-row').count(),1);
  await page.locator('#history-scope').selectOption('received');
  await page.waitForSelector('.inbox-thumbnail img');
  await page.locator('.history-action').first().click();
  assert(await page.evaluate(()=>window.__uxCalls.some(c=>c.command==='transfer_open_file'&&c.args.device==='a'.repeat(64))));
  for(const width of [360,720,1440]){
   await page.setViewportSize({width,height:900});
   await page.locator(".transfer-history-row").scrollIntoViewIfNeeded();
   await page.screenshot({path:path.join(out,`inbox-${width}.png`)});
   assert(await page.locator('.transfer-history-row').evaluate(e=>e.scrollWidth<=e.clientWidth+1));
  }
  await page.emulateMedia({colorScheme:'dark'});await page.screenshot({path:path.join(out,'inbox-dark.png')});
  await page.locator('#history-search').fill('');await page.locator('.shell-back').click();
  await page.locator('#current-device').selectOption('b'.repeat(64));await page.locator('#devices [data-open=files]').click();
  await page.waitForFunction(()=>document.querySelector('.inbox-thumbnail')?.title.includes('不可用'));
  assert.equal(await page.locator('.inbox-thumbnail').innerText(),'PNG');assert.equal(await page.locator('.history-action').count(),2);
  await page.locator('.inbox-settings summary').click();assert(await page.locator('#choose-folder').isVisible());
  assert(!await page.locator('#file-history').innerText().then(t=>t.includes('received-1')));
  assert.deepEqual(errors,[]);console.log('inbox: thumbnail, bounded polling, filters, focus, peer isolation, failure fallback, 3 widths and dark preview passed');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
