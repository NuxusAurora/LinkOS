// Renderer fixture only; tests lazy thumbnails without touching any user media.
import assert from 'node:assert/strict';
import {createRequire} from 'node:module';
import {mkdir,writeFile} from 'node:fs/promises';
import path from 'node:path';
const require=createRequire(import.meta.url),{chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||'playwright');
const [url,out]=process.argv.slice(2);await mkdir(out,{recursive:true});
const browser=await chromium.launch({headless:true,channel:'msedge'}),page=await browser.newPage({viewport:{width:900,height:1000}});
const errors=[];page.on('pageerror',e=>errors.push(String(e)));
try {
 await page.goto(url);await page.locator('.album-scan').click();
 await page.evaluate(()=>{window.albumFixture.thumbnails.delay=800;Object.assign(window.albumFixture.state,{phase:'selecting',detail:'请选择要备份的项目',listed:125});});
 await page.locator('.album-items input').first().waitFor();
 assert.equal(await page.locator('.album-items input:checked').count(),0);
 assert.equal(await page.locator('.album-thumbnail img:visible').count(),0);
 const initial=await page.locator('.album-items li').first().boundingBox();
 await page.locator('.album-items input').first().check();
 await page.waitForFunction(()=>document.querySelector('.album-selection').textContent.includes('已选 1 项'));
 await page.waitForFunction(()=>document.querySelector('.album-thumbnail img:not([hidden])'));
 const loaded=await page.locator('.album-items li').first().boundingBox();assert.equal(initial.height,loaded.height);
 assert.equal(await page.evaluate(()=>window.albumFixture.thumbnails.maxActive),1);
 assert((await page.evaluate(()=>window.albumFixture.calls.filter(c=>c.command==='album_thumbnail').length))<100,'only nearby rows may load');
 await page.locator('.album-next').click();
 await page.waitForFunction(()=>document.querySelector('.album-thumbnail img:not([hidden])'));
 assert(await page.evaluate(()=>[...document.querySelectorAll('.album-thumbnail img[src]')].every(img=>img.src===window.albumFixture.thumbnailData(img.closest('label').querySelector('input').dataset.entry))),'late response must never fill another page');
 await page.evaluate(()=>{window.albumFixture.thumbnails.delay=20;window.albumFixture.thumbnails.fail=[window.albumFixture.rows[0].id];});
 await page.locator('.album-prev').click();await page.waitForTimeout(1000);
 assert.equal(await page.locator('.album-thumbnail img').first().isVisible(),false);assert(await page.locator('.album-items input').first().isEnabled());
 for(const [color,width] of [['light',900],['dark',900],['light',320],['dark',320]]){
  await page.emulateMedia({colorScheme:color});await page.setViewportSize({width,height:1000});await page.addStyleTag({content:'body{font-size:22px}'});
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));await page.screenshot({path:path.join(out,`thumbnails-${color}-${width}.png`)});
 }
 await page.evaluate(()=>{window.albumFixture.thumbnails.unsupported=true;window.albumFixture.thumbnails.delay=10;});
 await page.locator('.album-next').click();await page.waitForTimeout(300);
 assert.equal(await page.locator('.album-thumbnail img:visible').count(),0);assert(await page.locator('.album-items input').first().isEnabled());
 assert.deepEqual(errors,[]);assert.deepEqual(await page.evaluate(()=>window.albumFixture.notices),[]);
 await writeFile(path.join(out,'result.json'),JSON.stringify({errors,lazy:true,maxActive:await page.evaluate(()=>window.albumFixture.thumbnails.maxActive),placeholderStable:true,latePageSafe:true,oldPeerFallback:true},null,2));
 console.log('album thumbnails: lazy, one at a time, nonblocking, stable slots, stale-page rejection and fallback passed');
} finally {await browser.close();}
