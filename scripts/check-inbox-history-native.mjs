// Real isolated EXE: initial import, cross-process restore, images and missing files.
import {spawn,execFileSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,existsSync,unlinkSync} from 'node:fs';
import {join,resolve} from 'node:path';
import {createServer} from 'node:net';
import {createHash,randomUUID} from 'node:crypto';
import {createRequire} from 'node:module';
import assert from 'node:assert/strict';
const [root,exe,out]=process.argv.slice(2).map(s=>resolve(s));mkdirSync(out,{recursive:true});
const id='history-'+randomUUID().slice(0,12),profile=join(process.env.LOCALAPPDATA,'LinkOS/TestInstances',id),state=join(profile,'state'),received=join(profile,'received');
mkdirSync(received,{recursive:true});mkdirSync(join(received,'nested'));
const fixture=readFileSync(join(root,'windows/tests/ux-preview.ts'),'utf8');
const jpeg=fixture.match(/data:"([A-Za-z0-9+/=]+)",width:80/)[1];
writeFileSync(join(received,'历史照片.jpg'),Buffer.from(jpeg,'base64'));writeFileSync(join(received,'notes.txt'),'old receipt');writeFileSync(join(received,'.linkos-test.partial'),'partial');writeFileSync(join(received,'nested/skip.txt'),'not imported');
const sha=p=>createHash('sha256').update(readFileSync(p)).digest('hex'),original=sha(join(received,'历史照片.jpg'));
const api=(method,path,body)=>JSON.parse(execFileSync('py',['-3','-B',join(root,'scripts/desktop-api.py'),'--state-dir',state,'--method',method,'--path',path,...(body===undefined?[]:['--json',JSON.stringify(body)])],{encoding:'utf8',windowsHide:true,timeout:40000}));
const {chromium}=createRequire(import.meta.url)(process.env.LINKOS_PLAYWRIGHT_PATH||'C:/Users/jacky/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright');
const delay=ms=>new Promise(r=>setTimeout(r,ms));let ids;
for(let round=1;round<=2;round++){
 const server=createServer();await new Promise(r=>server.listen(0,'127.0.0.1',r));const port=server.address().port;await new Promise(r=>server.close(r));
 const child=spawn(exe,['--test-instance',id],{cwd:root,windowsHide:true,env:{...process.env,WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS:`--remote-debugging-port=${port} --remote-allow-origins=*`},stdio:'ignore'});let browser,runtime;
 try{
  for(let n=0;n<180;n++){if(child.exitCode!==null)throw Error('EXE exited');try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));if(runtime.pid===child.pid&&runtime.phase==='ready'&&existsSync(join(state,'local-api.json')))break;}catch{}await delay(300);}
  assert.equal(runtime?.phase,'ready');const rows=api('GET','/v1/files').tasks;assert.equal(rows.length,2);assert(rows.every(t=>t.history&&t.device_id===''&&t.device_name==='来源未记录'));
  const current=rows.map(r=>r.id).sort();if(ids)assert.deepEqual(current,ids);ids=current;
  const image=rows.find(r=>r.name.endsWith('.jpg'));const preview=api('POST','/v1/files/thumbnail',{device:'',id:image.id});assert.equal(preview.mime,'image/jpeg');assert(preview.width<=160&&preview.height<=160);assert.equal(sha(join(received,'历史照片.jpg')),original);
  browser=await chromium.connectOverCDP(`http://127.0.0.1:${port}`);let page;
  for(let n=0;n<30&&!page;n++){for(const p of browser.contexts().flatMap(c=>c.pages()))if(await p.locator('.phone-shell').count()){page=p;break;}if(!page)await delay(200);}
  assert(page);await page.locator('#devices [data-open=files]').click();await page.waitForFunction(()=>document.querySelectorAll('.transfer-history-row').length===2);assert.equal(await page.locator('.transfer-island').isVisible(),false);
  await page.waitForFunction(()=>document.querySelector('.inbox-thumbnail img')?.naturalWidth>0);await page.waitForTimeout(2500);await page.screenshot({path:join(out,`history-round-${round}.png`)});
  if(round===2){const note=rows.find(r=>r.name==='notes.txt');assert.throws(()=>api('POST','/v1/files/open',{device:'',id:note.id}));}
 }finally{
  if(browser)await browser.close();
  if(child.exitCode===null){runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));writeFileSync(join(profile,'stop-request.json'),JSON.stringify({pid:runtime.pid,started_unix_ms:runtime.started_unix_ms}));await Promise.race([new Promise(r=>child.once('exit',r)),delay(15000)]);if(child.exitCode===null){child.kill();await new Promise(r=>child.once('exit',r));}}
 }
 if(round===1)unlinkSync(join(received,'notes.txt'));
}
writeFileSync(join(out,'result.json'),JSON.stringify({id,profile,rounds:2,records:2,ids,thumbnail:true,originalUnchanged:true,missingFileRetained:true,phase:'passed'},null,2));console.log('PASS real EXE two cold starts, legacy receipts, stable IDs, thumbnails, missing file and no completion replay');
