// Real release EXE + authenticated API + real native WebView; isolated receipts only.
import {spawn,execFileSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,readdirSync,copyFileSync,existsSync} from 'node:fs';
import {join,resolve} from 'node:path';
import {createHash,randomUUID} from 'node:crypto';
import {createServer} from 'node:net';
import {tmpdir} from 'node:os';
import {createRequire} from 'node:module';
import assert from 'node:assert/strict';
const [root,exe,fixtures,out]=process.argv.slice(2,6).map(resolvePath=>resolve(resolvePath));
const only=process.argv[6]; // Optional exact fixture filename for focused renderer fixes.
mkdirSync(out,{recursive:true});
const id='thumb-'+randomUUID().slice(0,12),profile=join(process.env.LOCALAPPDATA,'LinkOS/TestInstances',id),state=join(profile,'state'),received=join(profile,'received');
mkdirSync(received,{recursive:true});
const files=readdirSync(fixtures).filter(n=>/\.(pdf|docx?|xlsx?|pptx?|mp4)$/.test(n)&&(!only||n===only||n.startsWith('broken.')));
for(const n of files)copyFileSync(join(fixtures,n),join(received,n));
const sha=p=>createHash('sha256').update(readFileSync(p)).digest('hex');
const original=Object.fromEntries(files.map(n=>[n,sha(join(received,n))]));
const oldTemp=new Set(readdirSync(tmpdir()).filter(n=>n.startsWith('linkos-thumbnail-')));
const api=(method,path,body,fail=false)=>{
 try{return JSON.parse(execFileSync('py',['-3','-B',join(root,'scripts/desktop-api.py'),'--state-dir',state,'--method',method,'--path',path,...(body===undefined?[]:['--json',JSON.stringify(body)])],{encoding:'utf8',windowsHide:true,timeout:110000}));}
 catch(e){if(fail)return String(e.stderr||e.stdout||e);throw e;}
};
const {chromium}=createRequire(import.meta.url)(process.env.LINKOS_PLAYWRIGHT_PATH||'C:/Users/jacky/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright');
const delay=ms=>new Promise(r=>setTimeout(r,ms));
const server=createServer();await new Promise(r=>server.listen(0,'127.0.0.1',r));const port=server.address().port;await new Promise(r=>server.close(r));
const child=spawn(exe,['--test-instance',id],{cwd:root,windowsHide:true,env:{...process.env,WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS:`--remote-debugging-port=${port} --remote-allow-origins=*`},stdio:'ignore'});
let browser,runtime;const previews=[];
try{
 for(let n=0;n<180;n++){if(child.exitCode!==null)throw Error('EXE exited');try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));if(runtime.pid===child.pid&&runtime.phase==='ready'&&existsSync(join(state,'local-api.json')))break;}catch{}await delay(300);}
 assert.equal(runtime?.phase,'ready');const rows=api('GET','/v1/files').tasks;assert.equal(rows.length,files.length);
 for(const row of rows){
  const args={device:'',id:row.id};
  if(row.name.startsWith('broken.')){const error=api('POST','/v1/files/thumbnail',args,true);assert.equal(typeof error,'string');assert.match(error,/409/);continue;}
  const started=Date.now();const p=api('POST','/v1/files/thumbnail',args);console.log(`${row.name}: ${Date.now()-started}ms`);assert.equal(p.mime,'image/jpeg');assert(p.width>0&&p.width<=160&&p.height>0&&p.height<=160);
  const bytes=Buffer.from(p.data,'base64');assert(bytes.length<=512*1024);writeFileSync(join(out,row.name+'.jpg'),bytes);previews.push({name:row.name,width:p.width,height:p.height,sha:sha(join(out,row.name+'.jpg'))});
 }
 const one=rows.find(r=>!r.name.startsWith('broken.'));
 assert.equal(typeof api('POST','/v1/files/thumbnail',{device:'a'.repeat(64),id:one.id},true),'string');
 browser=await chromium.connectOverCDP(`http://127.0.0.1:${port}`);let page;
 for(let n=0;n<40&&!page;n++){for(const p of browser.contexts().flatMap(c=>c.pages()))if(await p.locator('.phone-shell').count()){page=p;break;}if(!page)await delay(200);}
 assert(page);await page.locator('#devices [data-open=files]').click();await page.waitForFunction(()=>document.querySelectorAll('.transfer-history-row').length>0);
 // Content evidence, beyond dimensions/HTML image loading: no provider black placeholders.
 for(const p of previews){
  const data=readFileSync(join(out,p.name+'.jpg')).toString('base64');
  const pixels=await page.evaluate(async data=>{
   const image=new Image();image.src='data:image/jpeg;base64,'+data;await image.decode();
   const canvas=document.createElement('canvas');canvas.width=image.width;canvas.height=image.height;
   const context=canvas.getContext('2d');context.drawImage(image,0,0);const bytes=context.getImageData(0,0,canvas.width,canvas.height).data;
   let min=255,max=0,red=0,count=0;for(let n=0;n<bytes.length;n+=4){min=Math.min(min,bytes[n],bytes[n+1],bytes[n+2]);max=Math.max(max,bytes[n],bytes[n+1],bytes[n+2]);if(bytes[n]>180&&bytes[n+1]<60&&bytes[n+2]<60)red++;count++;}
   return {min,max,red:red/count};
  },data);
  if(p.name.endsWith('.mp4'))assert(pixels.red>.9,'expected the actual red video frame');
  else assert(pixels.max-pixels.min>40,p.name+' must contain actual page/slide content');
  if(p.name.endsWith('.pdf'))assert(pixels.red>.25,'must render PDF first red page, not its second blue page');
 }
 for(const name of files.filter(n=>!n.startsWith('broken.'))){await page.locator('#history-search').fill(name);await page.waitForFunction(()=>document.querySelector('.inbox-thumbnail img')?.naturalWidth>0,{},{timeout:105000});await page.screenshot({path:join(out,name+'.png')});}
 await page.locator('#history-search').fill('broken.pdf');await page.waitForFunction(()=>document.querySelector('.inbox-thumbnail')?.title.includes('无法预览'),{},{timeout:35000});assert(await page.locator('.history-action').count());
 for(const n of files)assert.equal(sha(join(received,n)),original[n]);
 assert.deepEqual(readdirSync(tmpdir()).filter(n=>n.startsWith('linkos-thumbnail-')&&!oldTemp.has(n)),[]);
 writeFileSync(join(out,'result.json'),JSON.stringify({id,profile,previews,broken:3,originalUnchanged:true,phase:'passed'},null,2));
 console.log('PASS native content thumbnails, broken-file fallback, exact identity, actual WebView and unchanged originals');
}finally{
 if(browser)await browser.close();
 if(child.exitCode===null){try{runtime=JSON.parse(readFileSync(join(profile,'runtime.json'),'utf8'));writeFileSync(join(profile,'stop-request.json'),JSON.stringify({pid:runtime.pid,started_unix_ms:runtime.started_unix_ms}));}catch{}await Promise.race([new Promise(r=>child.once('exit',r)),delay(15000)]);if(child.exitCode===null){child.kill();await new Promise(r=>child.once('exit',r));}}
 writeFileSync(join(out,'profile.txt'),profile);
}
