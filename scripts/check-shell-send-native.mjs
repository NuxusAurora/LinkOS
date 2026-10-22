// An actual compiled EXE and its embedded WebView, always using an isolated test instance.
import {spawn,execFileSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,existsSync} from 'node:fs';
import {resolve,join} from 'node:path';
import {createRequire} from 'node:module';
import {createServer} from 'node:net';
import {createHash,randomUUID} from 'node:crypto';
import assert from 'node:assert/strict';
const root=resolve(process.argv[2]),exe=resolve(process.argv[3]),out=resolve(process.argv[4]);mkdirSync(out,{recursive:true});
const id='shell-'+randomUUID().replaceAll('-','').slice(0,12),profile=join(process.env.LOCALAPPDATA,'LinkOS/TestInstances',id),state=join(profile,'state'),fixtures=join(profile,'fixtures');mkdirSync(fixtures,{recursive:true});
const paths=['原生 冷启动.txt','native 🐦.bin'].map(name=>{const p=join(fixtures,name);writeFileSync(p,'shell send fixture');return p;});
const listener=createServer();await new Promise(done=>listener.listen(0,'127.0.0.1',done));const port=listener.address().port;await new Promise(done=>listener.close(done));
const log=resolve(out,'native.log');const {openSync,closeSync}=await import('node:fs');const fd=openSync(log,'w');
const child=spawn(exe,['--test-instance',id,'--send-files','--',...paths],{cwd:root,windowsHide:true,env:{...process.env,WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS:`--remote-debugging-port=${port} --remote-allow-origins=*`},stdio:['ignore',fd,fd]});closeSync(fd);
const delay=ms=>new Promise(done=>setTimeout(done,ms));const sha=p=>createHash('sha256').update(readFileSync(p)).digest('hex');let browser,checks=0;const check=(value,message)=>{assert(value,message);checks++;};
const api=(method,path,body)=>JSON.parse(execFileSync('py',['-3','-B',join(root,'scripts/desktop-api.py'),'--state-dir',state,'--method',method,'--path',path,...(body===undefined?[]:['--json',JSON.stringify(body)])],{encoding:'utf8',windowsHide:true,timeout:40000}));
let runtime;
try{
  const deadline=Date.now()+90000;while(Date.now()<deadline){if(child.exitCode!==null)throw Error(`EXE exited ${child.exitCode}`);try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));if(runtime.phase==='ready'&&existsSync(join(state,'local-api.json')))break;}catch{}await delay(250);}
  check(runtime?.phase==='ready','isolated EXE ready');check(runtime.pid===child.pid,'cold launch owns actual process');
  let status=api('GET','/v1/shell-send');check(status.batch.files.length===2&&status.batch.phase==='pending','cold selection staged');check(status.configuration.available===false,'test registry adapter disabled');check(!JSON.stringify(status).includes(fixtures),'source paths not exported');
  const identity=sha(join(state,'identity.dpapi'));
  const require=createRequire(import.meta.url);const {chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||'C:/Users/jacky/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright');
  browser=await chromium.connectOverCDP(`http://127.0.0.1:${port}`);let page;
  for(let i=0;i<30&&!page;i++){for(const p of browser.contexts().flatMap(c=>c.pages())){if(await p.locator('.phone-shell').count()){page=p;break;}}if(!page)await delay(250);}
  check(Boolean(page),'actual embedded main page');await page.locator('.shell-send-dialog').waitFor({state:'visible'});check(await page.locator('.shell-send-files li').count()===2,'actual cold modal has two files');check(await page.getByRole('button',{name:'发送',exact:true}).isDisabled(),'actual offline confirm disabled');await page.screenshot({path:join(out,'native-cold.png')});
  api('POST','/v1/shell-send/send',{id:status.batch.id,device:'a'.repeat(64)});await delay(600);status=api('GET','/v1/shell-send');check(status.batch.phase==='failed'&&status.batch.done===0,'actual offline engine fails without fallback');
  api('POST','/v1/shell-send/dismiss',{id:status.batch.id});await delay(800);
  const warm=spawn(exe,['--test-instance',id,'--send-files','--',paths[1]],{cwd:root,windowsHide:true,stdio:'ignore'});const warmCode=await Promise.race([new Promise(done=>warm.once('exit',done)),delay(20000).then(()=>{throw Error('warm helper did not exit')})]);check(warmCode===0,'warm helper exits successfully');
  status=api('GET','/v1/shell-send');check(status.batch.phase==='pending'&&status.batch.files.length===1&&status.batch.files[0].name==='native 🐦.bin','warm selection handed to existing instance');check(JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8')).pid===child.pid,'warm launch keeps original PID');check(sha(join(state,'identity.dpapi'))===identity,'warm launch keeps identity');
  await delay(900);check(await page.locator('.shell-send-files li').count()===1,'actual warm modal updates');await page.screenshot({path:join(out,'native-warm.png')});await page.getByRole('button',{name:'取消',exact:true}).click();await page.locator('.shell-send-dialog').waitFor({state:'hidden'});check(api('GET','/v1/shell-send').batch===null,'actual cancel discards pending');
  writeFileSync(join(out,'native-result.json'),JSON.stringify({checks,id,profile,pid:child.pid,exe,sha256:sha(exe),phase:'passed'},null,2));console.log(JSON.stringify({checks,id,profile}));
}finally{
  if(browser)await browser.close();
  if(child.exitCode===null&&child.signalCode===null){try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));writeFileSync(join(profile,'stop-request.json'),JSON.stringify({pid:runtime.pid,started_unix_ms:runtime.started_unix_ms}));}catch{}const ended=await Promise.race([new Promise(done=>child.once('exit',()=>done(true))),delay(15000).then(()=>false)]);if(!ended&&child.exitCode===null&&child.signalCode===null){child.kill();await new Promise(done=>child.once('exit',done));}}
  console.log(JSON.stringify({stopped:child.exitCode!==null||child.signalCode!==null,profile}));
}
