// First-stage native WebView + official AVD, real pinned TLS and system consent.
// Requires an active global FIFO ticket. Creates only its own test instance/reverse.
import {spawn,spawnSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,existsSync} from 'node:fs';
import {resolve,dirname} from 'node:path';import {fileURLToPath} from 'node:url';import {createHash} from 'node:crypto';
const root=resolve(dirname(fileURLToPath(import.meta.url)),'..');
const args=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r},[]));
if(!args.python||!args.exe||!args.ticket||!args.owner||!args.out)throw Error('--python --exe --ticket --owner --out required');
const out=resolve(args.out),serial='emulator-5580',adb=resolve(process.env.LOCALAPPDATA,'Android/Sdk/platform-tools/adb.exe');mkdirSync(out,{recursive:true});
function run(file,a){const r=spawnSync(file,a,{cwd:root,encoding:'utf8',windowsHide:true});if(r.status!==0)throw Error(r.stderr||r.stdout||'command failed');return r.stdout.trim();}
const queue=JSON.parse(run(args.python,['.agents/skills/linkos-test-queue/scripts/reserve.py','status'])),ticket=queue.tickets.find(t=>String(t.ticket)===args.ticket&&t.owner===args.owner);
if(!ticket?.ready||resolve(ticket.worktree)!==root||queue.schema_version===2&&!ticket.resources.includes('global-exclusive'))throw Error('Active global reservation for this worktree required');
const name='mirror-'+args.ticket,profile=resolve(process.env.LOCALAPPDATA,'LinkOS/TestInstances',name),port=9257;
if(existsSync(profile))throw Error('Use a fresh, task-owned instance');
const clients=[];let child,instrumentation,reverse,logs='';const evidence={ticket:args.ticket,serial};const exited=p=>p.exitCode!==null||p.signalCode!==null;const duration=Number(args.seconds??20);if(!Number.isFinite(duration)||duration<0||duration>900)throw Error('Invalid duration');
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
async function wait(fn,why,ms=45000){const end=Date.now()+ms;let last;while(Date.now()<end){try{const value=await fn();if(value)return value;}catch(e){if(e.fatal)throw e;last=e;}await sleep(200);}throw Error('Timeout '+why+(last?': '+last:''));}
async function pages(){return(await(await fetch(`http://127.0.0.1:${port}/json/list`)).json()).filter(p=>p.type==='page');}
async function client(page){const ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((ok,fail)=>{ws.onopen=ok;ws.onerror=fail});clients.push(ws);let seq=0;const pending=new Map();ws.onmessage=e=>{const r=JSON.parse(e.data),p=pending.get(r.id);if(p){pending.delete(r.id);r.error?p.fail(Error(r.error.message)):p.ok(r.result)}};
  const command=(method,params={})=>new Promise((ok,fail)=>{const id=++seq;pending.set(id,{ok,fail});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))fail(Error('CDP timeout '+method))},15000).unref();});
  const evaluate=async expression=>{const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error(r.exceptionDetails.exception?.description??r.exceptionDetails.text);return r.result.value;};
  return {command,evaluate,invoke:(name,a={})=>evaluate('window.__TAURI_INTERNALS__.invoke('+JSON.stringify(name)+','+JSON.stringify(a)+')'),screenshot:async name=>{const r=await command('Page.captureScreenshot',{format:'png',captureBeyondViewport:false,fromSurface:false});writeFileSync(resolve(out,name),Buffer.from(r.data,'base64'));}};
}
const device=(...a)=>run(adb,['-s',serial,...a]);
function phone(){return JSON.parse(device('shell','run-as','dev.linkos.app','cat','files/mirror-report.json'));}
async function phase(name){return wait(()=>{if(instrumentation&&exited(instrumentation))throw Object.assign(Error('Instrumentation ended: '+logs.slice(-1500)),{fatal:true});const row=phone();return row.phase===name?row:false;},'phone '+name,90000);}
function next(name){device('shell','run-as','dev.linkos.app','sh','-c',`'echo ${name} > files/mirror-continue'`);}
function api(path,method='GET',body){return JSON.parse(run(args.python,['scripts/desktop-api.py','--state-dir',resolve(profile,'state'),'--path',path,'--method',method,...(body?['--json',JSON.stringify(body)]:[])]));}
try {
  if(device('shell','getprop','sys.boot_completed')!=='1')throw Error('AVD not ready');
  try{await pages();throw Error('CDP port occupied')}catch(e){if(e.message==='CDP port occupied')throw e;}
  child=spawn(resolve(args.exe),['--test-instance',name],{cwd:dirname(resolve(args.exe)),env:{...process.env,WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS:`--remote-debugging-port=${port} --remote-allow-origins=*`},stdio:'ignore',windowsHide:true});
  const runtime=await wait(()=>{const r=JSON.parse(readFileSync(resolve(profile,'runtime.json'),'utf8'));return r.pid===child.pid&&r.phase==='ready'?r:false;},'native ready');
  if(runtime.sha256!==createHash('sha256').update(readFileSync(args.exe)).digest('hex'))throw Error('EXE changed');evidence.exe=runtime.sha256;
  const endpoint=new URL(runtime.endpoint);if(endpoint.hostname!=='127.0.0.1')throw Error('Not isolated');const mapping='tcp:'+endpoint.port;device('reverse','--no-rebind',mapping,mapping);reverse=mapping;
  const main=await client(await wait(async()=>(await pages()).find(p=>!p.url.includes('floating')),'main WebView'));const qr=await main.invoke('pairing_qr',{name:'Mirror Verification PC'});
  await main.evaluate('(()=>{const d=document.createElement("div");d.id="test-qr";d.style="position:fixed;inset:0;background:white;z-index:99999;display:grid;place-items:center";d.innerHTML='+JSON.stringify(qr.svg)+';document.body.append(d)})()');await main.screenshot('qr.png');await main.evaluate('document.getElementById("test-qr").remove()');device('push',resolve(out,'qr.png'),'/data/local/tmp/mirror-qr.png');device('shell','run-as','dev.linkos.app','mkdir','-p','files');device('shell','run-as','dev.linkos.app','cp','/data/local/tmp/mirror-qr.png','files/mirror-qr.png');device('shell','rm','/data/local/tmp/mirror-qr.png');
  instrumentation=spawn(adb,['-s',serial,'shell','am','instrument','-w','-r','-e','ticket',args.ticket,'-e','long_seconds',String(duration),'-e','class','dev.linkos.app.mirror.MirrorBridgeDeviceTest','dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner'],{cwd:root,windowsHide:true});const log=b=>{logs+=b.toString();writeFileSync(resolve(out,'instrumentation.txt'),logs)};instrumentation.stdout.on('data',log);instrumentation.stderr.on('data',log);
  const source=await phase('source'),id=source.id;const screen=await client(await wait(async()=>(await pages()).find(p=>p.url.includes('screen-video.html')&&new URL(p.url).searchParams.get('id')===id),'mirror viewer'));
  await wait(async()=>{const r=api('/v1/mirror');return r.id===id&&r.pointer&&r.keyboard&&r.content},'live control');await wait(()=>screen.evaluate('window.__screenVideoMetrics.drawn>2'),'decoded current frame');
  const current=phone(),row=api('/v1/mirror');const point=await screen.evaluate(`(()=>{const c=document.querySelector('#screen-video'),r=c.getBoundingClientRect(),k=Math.min(r.width/c.width,r.height/c.height);return {x:r.left+(r.width-c.width*k)/2+${current.editX}/${row.width}*c.width*k,y:r.top+(r.height-c.height*k)/2+${current.editY}/${row.height}*c.height*k}})()`);
  await screen.command('Input.dispatchMouseEvent',{type:'mousePressed',...point,button:'left',clickCount:1});await sleep(100);await screen.command('Input.dispatchMouseEvent',{type:'mouseReleased',...point,button:'left',clickCount:1});await sleep(500);await screen.command('Input.insertText',{text:'中文🧑‍💻abc'});await wait(()=>phone().text==='中文🧑‍💻abc','real Unicode editor');next('source');await phase('input');
  const fixtures=resolve(profile,'fixtures');mkdirSync(fixtures,{recursive:true});const file=resolve(fixtures,'mirror-'+args.ticket+'-原始图片.png');const bytes=Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aXioAAAAASUVORK5CYII=','base64');writeFileSync(file,bytes);const originalHash=createHash('sha256').update(bytes).digest('hex');
  const ready=api('/v1/mirror');api('/v1/mirror/files','POST',{id,paths:[file],mode:'content',editor:ready.editor});await wait(()=>!api('/v1/mirror').batch.active,'content batch');evidence.batch=api('/v1/mirror').batch;next('input');await phase('content');next('content');await phase('shared');
  const shelf=await wait(()=>{const r=api('/v1/mirror');return r.files.length?r.files:false;},'real phone share shelf');evidence.shelf=shelf;
  const received=api('/v1/files').tasks.find(t=>t.direction==='receive'&&t.phase==='completed');if(!received||createHash('sha256').update(readFileSync(received.location)).digest('hex')!==originalHash)throw Error('Native receipt bytes differ');
  await wait(()=>api('/v1/mirror').sound.nonzero>0,'native PCM playback');evidence.sound=api('/v1/mirror').sound;evidence.metrics=await screen.evaluate('window.__screenVideoMetrics');await screen.screenshot('mirror-portrait.png');
  await screen.evaluate('document.querySelector("#mirror-menu").open=true');await screen.screenshot('mirror-menu.png');api('/v1/mirror/volume','PUT',{id,value:0});if(api('/v1/mirror').volume!==0)throw Error('Volume not applied');api('/v1/mirror/volume','PUT',{id,value:100});
  device('shell','am','start','-f','0x20000','-n','dev.linkos.app.test/dev.linkos.app.mirror.MirrorSourceActivity');
  api('/v1/mirror/volume','PUT',{id,value:0});const before=await screen.evaluate('window.__screenVideoMetrics');const end=Date.now()+duration*1000;while(Date.now()<end){await sleep(Math.min(1000,end-Date.now()));if(!api('/v1/mirror').active)throw Error('Mirror ended during continuous run');}evidence.continuous={seconds:duration,before,after:await screen.evaluate('window.__screenVideoMetrics'),sound:api('/v1/mirror').sound};
  next('shared');await phase('landscape');await wait(()=>api('/v1/mirror').generation>ready.generation,'rotated generation');await screen.screenshot('mirror-landscape.png');next('landscape');await phase('restored');next('restored');api('/v1/screen/stop','POST',{id});await phase('stopped');if(api('/v1/mirror').active)throw Error('Mirror survived stop');await wait(()=>screen.evaluate('document.querySelector("#screen-video").hidden'),'cleared viewer');next('stopped');
  await phase('lock_stream');next('lock_stream');await phase('locked');if(api('/v1/mirror').active)throw Error('Mirror survived lock');next('locked');await wait(()=>instrumentation.exitCode!==null,'instrumentation exit');if(!logs.includes('OK (1 test)'))throw Error('Android integration failed: '+logs.slice(-1800));evidence.passed=true;
}catch(error){evidence.error=String(error);throw error;}finally{
  const errors=[];clients.forEach(w=>w.close());
  try{if(instrumentation&&!exited(instrumentation)){device('shell','am','force-stop','dev.linkos.app');await wait(()=>exited(instrumentation),'instrumentation stop',15000);}device('shell','am','force-stop','dev.linkos.app.test');}catch(e){errors.push(String(e));}
  try{if(child&&!exited(child)){child.kill();await wait(()=>exited(child),'owned EXE stop',15000);}}catch(e){errors.push(String(e));}
  try{if(reverse)device('reverse','--remove',reverse);}catch(e){errors.push(String(e));}
  evidence.instance=name;evidence.pid=child?.pid;evidence.cleanupErrors=errors;writeFileSync(resolve(out,'result.json'),JSON.stringify(evidence,null,2));if(errors.length)throw Error('Cleanup incomplete: '+errors.join(';'));
}
console.log(JSON.stringify(evidence));
