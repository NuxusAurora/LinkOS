// Real isolated EXE, Tauri IPC and authenticated API. No synthetic online device.
import {spawn,execFileSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,existsSync} from 'node:fs';
import {join,resolve} from 'node:path';
import {createServer} from 'node:net';
import {randomUUID} from 'node:crypto';
import {createRequire} from 'node:module';
import {fileURLToPath} from 'node:url';
import assert from 'node:assert/strict';
const [exe,out]=process.argv.slice(2).map(s=>resolve(s)),root=fileURLToPath(new URL('..',import.meta.url));
assert(process.env.LINKOS_PYTHON,'Set LINKOS_PYTHON to an existing interpreter');mkdirSync(out,{recursive:true});
const id='relay-'+randomUUID().slice(0,12),profile=join(process.env.LOCALAPPDATA,'LinkOS/TestInstances',id),state=join(profile,'state');
const {chromium}=createRequire(import.meta.url)(process.env.LINKOS_PLAYWRIGHT_PATH||'C:/Users/jacky/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright');
const delay=ms=>new Promise(r=>setTimeout(r,ms)),server=createServer();await new Promise(r=>server.listen(0,'127.0.0.1',r));const port=server.address().port;await new Promise(r=>server.close(r));
const child=spawn(exe,['--test-instance',id],{cwd:root,windowsHide:true,env:{...process.env,WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS:`--remote-debugging-port=${port} --remote-allow-origins=*`},stdio:'ignore'});let runtime,browser;
const api=(method,path,body)=>JSON.parse(execFileSync(process.env.LINKOS_PYTHON,['-B',join(root,'scripts/desktop-api.py'),'--state-dir',state,'--method',method,'--path',path,...(body===undefined?[]:['--json',JSON.stringify(body)])],{encoding:'utf8',windowsHide:true,timeout:40000,stdio:['ignore','pipe','pipe']}));
try{
 for(let n=0;n<180;n++){if(child.exitCode!==null)throw Error('EXE exited');try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));if(runtime.pid===child.pid&&runtime.phase==='ready'&&existsSync(join(state,'local-api.json')))break;}catch{}await delay(300);}
 assert.equal(runtime?.phase,'ready');assert.deepEqual(api('GET','/v1/relay'),[]);
 assert.throws(()=>api('POST','/v1/relay/open',{device:'a'.repeat(64),id:'b'.repeat(32)}));
 browser=await chromium.connectOverCDP(`http://127.0.0.1:${port}`);let page;
 for(let n=0;n<30&&!page;n++){for(const p of browser.contexts().flatMap(c=>c.pages()))if(await p.locator('.phone-shell').count()){page=p;break;}if(!page)await delay(200);}
 assert(page);await page.locator('#devices [data-open=task-relay]').click();await page.waitForFunction(()=>document.querySelector('.relay-links')?.textContent.includes('暂无链接'));
 assert(await page.locator('.relay-compose button').isDisabled());assert.equal(await page.locator('#detail-title').innerText(),'任务接力');
 await page.screenshot({path:join(out,'native-relay.png')});
 writeFileSync(join(out,'passed.json'),JSON.stringify({instance:id,profile,ipc:true,api:true,unavailableOpenRejected:true,offlineSendDisabled:true}));console.log('PASS isolated EXE relay IPC/API, empty state and disabled offline send');
}finally{
 if(browser)await browser.close();
 if(child.exitCode===null){runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));writeFileSync(join(profile,'stop-request.json'),JSON.stringify({pid:runtime.pid,started_unix_ms:runtime.started_unix_ms}));for(let n=0;n<150&&child.exitCode===null;n++)await delay(100);assert.notEqual(child.exitCode,null,'Isolated EXE did not stop; retain test reservation');}
}
