// Browser contract/visual checks; fixtures do not prove real phone connectivity.
import {createRequire} from 'node:module';
import {pathToFileURL} from 'node:url';
import {resolve} from 'node:path';
import {mkdirSync} from 'node:fs';
import assert from 'node:assert/strict';
const root=resolve(process.argv[2]||'.'),out=resolve(process.argv[3]||'.builds/shell-send');mkdirSync(out,{recursive:true});
const require=createRequire(import.meta.url);const {createServer}=await import(pathToFileURL(require.resolve('vite',{paths:[resolve(root,'windows')]})).href);
const {chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||'C:/Users/jacky/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright');
const server=await createServer({configFile:false,root:resolve(root,'windows'),cacheDir:resolve(out,'vite-cache'),optimizeDeps:{entries:['tests/shell-send-preview.html']},server:{host:'127.0.0.1',port:0},logLevel:'error'});await server.listen();
const browser=await chromium.launch({headless:true,channel:'msedge'});const page=await browser.newPage({viewport:{width:1060,height:760}});let checks=0;const errors=[];page.on('pageerror',error=>errors.push(String(error)));
const sleep=()=>page.waitForTimeout(850);const check=(value,message)=>{assert(value,message);checks++;};
const batch=(phase='pending')=>({id:'1'.repeat(32),phase,device:'',done:0,detail:'',files:[{name:'季度项目文档与会议纪要—中文和空格 🐦.pdf',size:1048576,phase:'pending',bytes:0},{name:'长文件名'.repeat(10)+'.zip',size:2097152,phase:'pending',bytes:0}]});
try{
  await page.goto(`http://127.0.0.1:${server.httpServer.address().port}/tests/shell-send-preview.html`);await page.waitForFunction(()=>window.fixture);await page.locator('#before').focus();
  await page.evaluate(value=>window.fixture.set(value),batch());await page.locator('dialog').waitFor({state:'visible'});
  check(await page.locator('.shell-send-files li').count()===2,'two files');check(await page.getByRole('combobox',{name:'接收手机'}).inputValue()==='a'.repeat(64),'selected phone default');
  await page.getByRole('combobox',{name:'接收手机'}).focus();await page.getByRole('combobox',{name:'接收手机'}).selectOption('b'.repeat(64));await sleep();check(await page.getByRole('combobox').evaluate(el=>document.activeElement===el),'stable polling preserves focus');
  await page.screenshot({path:resolve(out,'confirm-wide.png')});await page.setViewportSize({width:320,height:620});await sleep();
  check(await page.locator('dialog').evaluate(el=>el.getBoundingClientRect().width<=innerWidth-16),'narrow dialog bounded');check(await page.locator('dialog').evaluate(el=>el.scrollWidth<=el.clientWidth+1),'narrow no horizontal overflow');
  check(await page.locator('.shell-send-files strong').last().evaluate(el=>el.scrollWidth>el.clientWidth),'long name ellipsis');await page.screenshot({path:resolve(out,'confirm-narrow.png')});
  await page.getByRole('button',{name:'发送',exact:true}).click();await sleep();check(await page.getByRole('combobox').isDisabled(),'target pinned while sending');
  check(await page.evaluate(()=>window.fixture.calls.filter(c=>c.command==='shell_send_confirm').length)===1,'one confirm');check(await page.evaluate(()=>window.fixture.calls.find(c=>c.command==='shell_send_confirm').args.device)==='b'.repeat(64),'explicit phone retained');
  await page.evaluate(()=>window.fixture.peers([{device_id:window.fixture.a,device_name:'测试手机 A',connected:true}]));await sleep();check(await page.getByRole('combobox').inputValue()==='b'.repeat(64),'disconnect does not change target');
  await page.getByRole('button',{name:'取消发送'}).click();await sleep();check((await page.locator('.shell-send-note').textContent()).includes('已取消'),'cancel result visible');await page.screenshot({path:resolve(out,'cancelled-narrow.png')});
  await page.getByRole('button',{name:'关闭'}).click();await sleep();check(!await page.locator('dialog').isVisible(),'dismiss result');
  await page.evaluate(value=>{window.fixture.peers([]);window.fixture.set(value);},batch());await sleep();check(await page.getByRole('button',{name:'发送',exact:true}).isDisabled(),'offline cannot send');
  await page.keyboard.press('Escape');await sleep();check(!await page.locator('dialog').isVisible(),'Escape discards pending');check(await page.locator('#before').evaluate(el=>document.activeElement===el),'focus restored');
  await page.evaluate(value=>window.fixture.set(value),{...batch('completed'),done:2,detail:'全部文件已发送',files:batch().files.map(f=>({...f,phase:'completed',bytes:f.size}))});await sleep();check(await page.locator('.shell-send-file-state').first().textContent()==='已发送','terminal text');
  await page.getByRole('button',{name:'关闭'}).click();await sleep();await page.getByRole('switch',{name:'右键发送文件'}).uncheck();await sleep();check(!await page.getByRole('switch').isChecked(),'setting off');
  await page.evaluate(value=>window.fixture.set(value),batch());await sleep();await page.evaluate(()=>window.fixture.fail(true));await sleep();check(await page.getByRole('button',{name:'发送',exact:true}).isDisabled(),'API loss disables confirm');check((await page.locator('.shell-send-note').textContent()).includes('暂不可用'),'API loss visible');
  await page.evaluate(()=>window.fixture.dispose());check(await page.locator('dialog').count()===0,'dispose removes modal');check(errors.length===0,errors.join('\n'));console.log(JSON.stringify({checks,errors}));
}finally{await browser.close();await server.close();}
