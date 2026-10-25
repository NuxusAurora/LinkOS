// Renderer-only state and interaction regression; no production device or media.
import assert from 'node:assert/strict';
import {createRequire} from 'node:module';
import {mkdir,writeFile,readFile} from 'node:fs/promises';
import path from 'node:path';
const require=createRequire(import.meta.url),{chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||'playwright');
const [url,out]=process.argv.slice(2);await mkdir(out,{recursive:true});
const browser=await chromium.launch({headless:true,channel:'msedge'}),page=await browser.newPage({viewport:{width:800,height:900}});
const errors=[],checks=[];page.on('pageerror',e=>errors.push(String(e)));
const wait=fn=>page.waitForFunction(fn,undefined,{timeout:8000});
try{
 await page.goto(url);await page.locator('.album-scan').click();
 await wait(()=>document.querySelector('.album-progress').matches(':indeterminate'));
 await page.evaluate(()=>window.albumFixture.state.listed=150);
 await wait(()=>document.querySelector('.album-status').textContent.includes('150'));
 await page.screenshot({path:path.join(out,'reading-1.png')});await page.waitForTimeout(500);await page.screenshot({path:path.join(out,'reading-2.png')});assert.notDeepEqual(await readFile(path.join(out,'reading-1.png')),await readFile(path.join(out,'reading-2.png')));checks.push('listing shows visibly moving native indeterminate bar and live read count');
 await page.evaluate(()=>Object.assign(window.albumFixture.state,{phase:'selecting',detail:'请选择要备份的项目',listed:125}));
 await page.locator('.album-items input').first().waitFor();assert.equal(await page.locator('.album-items input:checked').count(),0);assert(await page.locator('.album-start').isDisabled());assert.equal(await page.locator('.album-items img:not(.album-thumbnail img)').count(),0);assert.equal(await page.locator('.album-row-text').first().innerText().then(s=>s.includes('<img src=x onerror=alert(1)>')),true);
 await page.locator('.album-items input').first().check();await wait(()=>document.querySelector('.album-selection').textContent.includes('已选 1 项'));
 await page.locator('.album-next').click();assert.equal(await page.locator('.album-items input').count(),25);await page.locator('.album-prev').click();assert(await page.locator('.album-items input').first().isChecked());checks.push('default none, individual selection persists across pages, names stay text');
 await page.locator('.album-from').fill('2026-10-22');await page.locator('.album-to').fill('2026-10-22');await page.locator('.album-filter').click();await wait(()=>document.querySelector('.album-selection').textContent.includes('筛选结果 20 项'));
 await page.locator('.album-all').click();await wait(()=>document.querySelector('.album-selection').textContent.includes('已选 21 项'));
 await page.locator('.album-none').click();await wait(()=>document.querySelector('.album-selection').textContent.includes('已选 1 项'));checks.push('inclusive end date and select/deselect filtered results retain other selections');
 for(const [color,width] of [['light',800],['dark',800],['light',320],['dark',320]]){
  await page.emulateMedia({colorScheme:color});await page.setViewportSize({width,height:900});await page.addStyleTag({content:'body{font-size:22px}'});
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));await page.screenshot({path:path.join(out,`selection-${color}-${width}.png`)});
 }checks.push('light/dark and 320px with 22px text stay within viewport');
 await page.locator('.album-start').click();await wait(()=>document.querySelector('.album-progress').hasAttribute('value'));
 await page.locator('.album-pause').click();await wait(()=>document.querySelector('.album-status').textContent.includes('正在暂停'));
 assert(await page.locator('.album-pause').isDisabled());assert(!(await page.locator('.album-clean').isVisible()));
 await page.evaluate(()=>Object.assign(window.albumFixture.state,{phase:'paused',completed:1,total:2,bytes:1048576,detail:'已暂停，手机原文件保留',can_cleanup:true}));
 await page.locator('.album-resume').waitFor({state:'visible'});await page.locator('.album-clean').click();await page.locator('.album-confirm').waitFor({state:'visible'});
 assert.equal(await page.evaluate(()=>document.activeElement.textContent),'保留手机原文件');await page.getByRole('button',{name:'保留手机原文件',exact:true}).click();
 assert.equal(await page.evaluate(()=>window.albumFixture.calls.filter(c=>c.command==='album_cleanup').length),0);
 await page.screenshot({path:path.join(out,'paused.png')});await page.locator('.album-resume').click();await wait(()=>window.albumFixture.state.phase==='backing_up');checks.push('pause waits for safe boundary, paused cleanup defaults keep, resume is explicit');
 await page.emulateMedia({reducedMotion:'reduce'});await page.evaluate(()=>Object.assign(window.albumFixture.state,{phase:'listing',listed:75,total:0,pause_requested:false}));await wait(()=>document.querySelector('.album-progress').matches(':indeterminate'));checks.push('reduced-motion retains explicit reading status and progress semantics');
 assert.deepEqual(errors,[]);assert.deepEqual(await page.evaluate(()=>window.albumFixture.notices),[]);await writeFile(path.join(out,'result.json'),JSON.stringify({checks,errors},null,2));console.log(JSON.stringify({checks:checks.length,errors}));
}finally{await browser.close();}
