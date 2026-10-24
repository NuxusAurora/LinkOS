// Exercise real Tauri IPC in an isolated EXE; the target is deliberately offline.
import {spawn} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,openSync,closeSync} from 'node:fs';
import {resolve,join} from 'node:path';
import {randomUUID} from 'node:crypto';
import {createRequire} from 'node:module';
import assert from 'node:assert/strict';
const [root,exe,out]=process.argv.slice(2,5).map(value=>resolve(value)),expectCrash=process.argv.includes('--expect-crash');
mkdirSync(out,{recursive:true});
const id='album-runtime-'+randomUUID().slice(0,8),profile=join(process.env.LOCALAPPDATA,'LinkOS/TestInstances',id);
const {createServer}=await import('node:net');const listener=createServer();
await new Promise(done=>listener.listen(0,'127.0.0.1',done));const port=listener.address().port;await new Promise(done=>listener.close(done));
const fd=openSync(join(out,'native.log'),'w');
const child=spawn(exe,['--test-instance',id],{cwd:root,windowsHide:true,env:{...process.env,WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS:`--remote-debugging-port=${port} --remote-allow-origins=*`},stdio:['ignore',fd,fd]});closeSync(fd);
const delay=ms=>new Promise(done=>setTimeout(done,ms));let browser,runtime;const checks=[];
const ended=()=>child.exitCode!==null||child.signalCode!==null;
try{
 const deadline=Date.now()+90000;while(Date.now()<deadline){assert(!ended(),'EXE exited before IPC');try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));if(runtime.phase==='ready')break;}catch{}await delay(250);}
 assert.equal(runtime?.phase,'ready');
 const require=createRequire(import.meta.url),{chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||'C:/Users/jacky/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright');
 browser=await chromium.connectOverCDP(`http://127.0.0.1:${port}`);let page;
 for(let i=0;i<40&&!page;i++){for(const p of browser.contexts().flatMap(c=>c.pages())){if(await p.locator('.phone-shell').count()){page=p;break;}}if(!page)await delay(250);}
 assert(page,'actual embedded main WebView');await page.locator('[data-open="album-backup"]').click();
 assert(await page.locator('.album-scan').isDisabled(),'offline phone is not presented as connected');
 // Bypass only the disabled offline control, through the same real IPC command.
 const request=page.evaluate(()=>window.__TAURI_INTERNALS__.invoke('album_scan',{device:'a'.repeat(64)}));
 if(expectCrash){
   let error;try{await request;}catch(e){error=String(e);}
   for(let i=0;i<40&&!ended();i++)await delay(100);
   assert(ended(),'old synchronous scan must reproduce process termination');assert.notEqual(child.exitCode,0);
   checks.push('old EXE terminates on actual album_scan IPC');
 }else{
   const batch=await request;assert.match(batch,/^[a-f0-9]{32}$/);checks.push('scan returns a batch from actual synchronous Tauri IPC');
   await page.waitForFunction(()=>document.querySelector('.album-status')?.textContent.includes('正在读取'),undefined,{timeout:5000});
   await page.waitForFunction(()=>document.querySelector('.album-status')?.textContent.includes('尚未就绪'),undefined,{timeout:20000});
   assert(!ended(),'offline readiness failure must not terminate EXE');checks.push('offline readiness ends with visible error, process stays alive');
   await page.evaluate(async id=>{await window.__TAURI_INTERNALS__.invoke('album_cancel',{id});},batch);
   const second=await page.evaluate(()=>window.__TAURI_INTERNALS__.invoke('album_scan',{device:'a'.repeat(64)}));
   await page.evaluate(async id=>{await window.__TAURI_INTERNALS__.invoke('album_cancel',{id});},second);
   await page.waitForFunction(()=>/已停止|已取消/.test(document.querySelector('.album-status')?.textContent||''),undefined,{timeout:5000});
   const status=await page.evaluate(()=>window.__TAURI_INTERNALS__.invoke('album_status'));
   assert.equal(status.phase,'cancelled');assert.equal(status.cleaned,0);assert.equal(status.completed,0);checks.push('retry and cancellation preserve zero copied/deleted media');
 }
 writeFileSync(join(out,'result.json'),JSON.stringify({checks,expectCrash,id,profile,exitCode:child.exitCode},null,2));console.log(JSON.stringify({checks,profile}));
}finally{
 if(browser)await browser.close().catch(()=>{});
 if(!ended()){try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));writeFileSync(join(profile,'stop-request.json'),JSON.stringify({pid:runtime.pid,started_unix_ms:runtime.started_unix_ms}));}catch{}
 for(let i=0;i<150&&!ended();i++)await delay(100);if(!ended()){child.kill();await new Promise(done=>child.once('exit',done));}}
 console.log(JSON.stringify({stopped:ended(),profile}));
}
