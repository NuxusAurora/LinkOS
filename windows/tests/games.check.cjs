const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const out=process.env.LINKOS_UI_OUTPUT;if(!out)throw Error('Task output required');fs.mkdirSync(out,{recursive:true});
(async()=>{const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});const page=await browser.newPage({viewport:{width:1000,height:500}});const errors=[];page.on('pageerror',e=>errors.push(String(e)));try{
 await page.goto((process.env.LINKOS_UI_URL||'http://127.0.0.1:5198')+'/tests/games-preview.html');
 const update=page.locator('[data-game=update]');assert.equal(await update.isVisible(),false);
 await page.evaluate(()=>{window.gameState={installed:true,active:false,phase:'idle',detail:'已下载',version:'1.2.0'};});await update.waitFor({state:'visible'});
 assert.match(await page.locator('[role=status]').innerText(),/1\.2\.0/);
 await update.click();await page.waitForFunction(()=>window.gameNotice==='已是最新版本');assert.deepEqual(await page.evaluate(()=>window.gameCalls),['update']);
 await page.evaluate(()=>window.gameMode='hold');await update.click();assert(await update.isDisabled());await page.evaluate(()=>window.gameResolve());await page.waitForFunction(()=>!document.querySelector('[data-game=update]').disabled);
 await page.evaluate(()=>window.gameMode='new');await update.click();await page.waitForFunction(()=>document.querySelector('[role=status]').textContent.includes('1.3.0'));
 await page.evaluate(()=>window.gameMode='fail');await update.click();await page.locator('[role=alert]').waitFor({state:'visible'});assert.match(await page.locator('[role=status]').innerText(),/1\.3\.0/);assert(await page.locator('[data-game=open]').isVisible());
 await page.evaluate(()=>window.gameState.active=true);await page.waitForFunction(()=>document.querySelector('[data-game=update]').disabled);assert(await page.locator('[data-game=stop]').isVisible());
 await page.evaluate(()=>window.gameState.active=false);await page.waitForFunction(()=>!document.querySelector('[data-game=update]').disabled);
 for(const width of [1000,360]){await page.setViewportSize({width,height:500});assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));await page.screenshot({path:path.join(out,'game-update-'+width+'.png')});}
 await page.evaluate(()=>window.gameDispose());assert.deepEqual(errors,[]);console.log('PASS update visibility/version/same/new/failure/busy/active and two layouts');
 }finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
