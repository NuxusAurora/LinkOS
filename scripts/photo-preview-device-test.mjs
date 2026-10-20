// Explicit FIFO + isolated EXE + API36, real system consent, camera, AVC and received JPEG.
import {spawn,spawnSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,unlinkSync} from 'node:fs';
import {resolve,dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
const root=resolve(dirname(fileURLToPath(import.meta.url)),'..');
if(process.platform==='win32'&&process.env.LINKOS_PHOTO_CLIPBOARD_GUARD!=='1'){
 const encoded=Buffer.from(JSON.stringify(process.argv.slice(2)),'utf8').toString('base64');
 const guarded=spawnSync('powershell.exe',['-NoProfile','-STA','-ExecutionPolicy','Bypass','-File',resolve(root,'scripts/lib/photo-preview-clipboard.ps1'),'-ArgumentsBase64',encoded],{cwd:root,stdio:'inherit',windowsHide:true});
 process.exit(guarded.status??1);
}
const args=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r},[]));
if(!args.ticket||!args.owner||!args.exe||!args.out)throw Error('--ticket --owner --exe --out required');
const lane=args.lane??'a',serial=lane==='a'?'emulator-5580':'emulator-5582',port=9242;
if(!['a','b'].includes(lane))throw Error('Unknown lane');
const python=process.env.LINKOS_PYTHON??'py',adb=resolve(process.env.LOCALAPPDATA,'Android/Sdk/platform-tools/adb.exe'),out=resolve(args.out);
mkdirSync(out,{recursive:true});
function run(file,a){const r=spawnSync(file,a,{cwd:root,encoding:'utf8',windowsHide:true});if(r.status!==0)throw Error(r.stderr||r.stdout);return r.stdout.trim();}
function device(...a){return run(adb,['-s',serial,...a]);}
const queue=JSON.parse(run(python,['-B','.agents/skills/linkos-test-queue/scripts/reserve.py','status']));
const ticket=queue.tickets.find(t=>String(t.ticket)===args.ticket&&t.owner===args.owner);
if(!ticket?.ready||resolve(ticket.worktree)!==root||queue.schema_version===2&&!ticket.resources.includes('global-exclusive'))throw Error('Active global reservation of this worktree required');
const testArgs=['--lane',lane,'--ticket',args.ticket,'--owner',args.owner];
const profile=resolve(process.env.LOCALAPPDATA,'LinkOS/TestInstances',`lane-${lane}`,'state');
function api(method,path,body){const a=['-B','scripts/desktop-api.py','--state-dir',profile,'--method',method,'--path',path];if(body!==undefined)a.push('--json',JSON.stringify(body));return JSON.parse(run(python,a));}
const sleep=ms=>new Promise(r=>setTimeout(r,ms));const clients=[];let instrumentation,instance=false,logs='';
async function wait(fn,description,ms=45000){const end=Date.now()+ms;while(Date.now()<end){if(instrumentation?.exitCode!==null&&instrumentation?.exitCode!==undefined&&!logs.includes('OK (1 test)'))throw Error('Instrumentation exited: '+logs);try{const r=await fn();if(r)return r}catch(e){if(e.message.startsWith('Instrumentation'))throw e;}await sleep(150);}throw Error('Timeout '+description);}
async function pages(){return(await(await fetch(`http://127.0.0.1:${port}/json/list`)).json()).filter(p=>p.type==='page');}
async function client(page){
 const ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((ok,no)=>{ws.onopen=ok;ws.onerror=no});clients.push(ws);let sequence=0;const pending=new Map();
 ws.onmessage=e=>{const r=JSON.parse(e.data),p=pending.get(r.id);if(!p)return;pending.delete(r.id);r.error?p.no(Error(r.error.message)):p.ok(r.result);};
 const command=(method,params={})=>new Promise((ok,no)=>{const id=++sequence;pending.set(id,{ok,no});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))no(Error('CDP timeout'))},15000).unref()});
 async function evaluate(expression){const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error(r.exceptionDetails.exception?.description??'Evaluation failed');return r.result.value;}
 return {evaluate,invoke:(name,a={})=>evaluate(`window.__TAURI_INTERNALS__.invoke(${JSON.stringify(name)},${JSON.stringify(a)})`),screenshot:async name=>{const r=await command('Page.captureScreenshot',{format:'png',captureBeyondViewport:false,fromSurface:false});writeFileSync(resolve(out,name),Buffer.from(r.data,'base64'));}};
}
async function phase(name){await wait(()=>JSON.parse(device('shell','run-as','dev.linkos.app','cat','files/photo-preview-report.json')).phase===name,name);}
function next(name){device('shell','run-as','dev.linkos.app','sh','-c',`'echo ${name} > files/photo-preview-continue'`);}
async function frame(){
 const row=await wait(()=>{const r=api('GET','/v1/screen').video;return r.phase==='streaming'&&r.received>2?r:false},'real video input');
 const page=await wait(async()=>(await pages()).find(p=>p.url.includes('screen-video.html')&&p.url.includes(row.id)),'viewer');
 const screen=await client(page);await wait(()=>screen.evaluate('window.__screenVideoMetrics.drawn>2 && !document.querySelector("#screen-video").hidden'),'decoded camera screen');return {screen,row};
}
const result={ticket:args.ticket,serial,checks:[]};
try {
 try{await fetch(`http://127.0.0.1:${port}/json/list`);throw Error('CDP occupied')}catch(e){if(e.message==='CDP occupied')throw e;}
 process.env.WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS=`--remote-debugging-port=${port} --remote-allow-origins=*`;
 run(python,['scripts/test-instance.py','start',...testArgs,'--exe',resolve(args.exe)]);instance=true;
 const main=await client(await wait(async()=>(await pages()).find(p=>!p.url.includes('floating')&&!p.url.includes('screen-video.html')),'main'));
 const qr=await main.invoke('pairing_qr',{name:'Photo Preview Test PC'});
 await main.evaluate(`(()=>{const d=document.createElement('div');d.id='photo-test-qr';d.style='position:fixed;inset:0;background:white;z-index:99999;display:grid;place-items:center';d.innerHTML=${JSON.stringify(qr.svg)};document.body.append(d)})()`);
 await main.screenshot('qr.png');device('push',resolve(out,'qr.png'),'/data/local/tmp/linkos-photo-preview-qr.png');
 device('shell','run-as','dev.linkos.app','mkdir','-p','files');device('shell','run-as','dev.linkos.app','cp','/data/local/tmp/linkos-photo-preview-qr.png','files/photo-preview-qr.png');device('shell','rm','/data/local/tmp/linkos-photo-preview-qr.png');unlinkSync(resolve(out,'qr.png'));
 await main.evaluate('document.getElementById("photo-test-qr").remove()');
 instrumentation=spawn(adb,['-s',serial,'shell','am','instrument','-w','-r','-e','class','dev.linkos.app.peripherals.PhotoLivePreviewDeviceTest','dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner'],{cwd:root,windowsHide:true});
 const log=b=>{logs+=b;writeFileSync(resolve(out,'instrumentation.txt'),logs)};instrumentation.stdout.on('data',log);instrumentation.stderr.on('data',log);
 const peer=await wait(()=>api('GET','/v1/status').devices.find(d=>d.connected)?.device_id,'authenticated peer');
 const request=()=>api('POST','/v1/peripherals/request',{device:peer,op:'photo',entry:'',offset:0,audio:null}).request;
 request();await phase('denied');result.checks.push('system denial leaves no camera/shared screen');request();next('denied');
 await phase('camera');let {screen,row}=await frame();await screen.screenshot('camera-portrait.png');result.video=row;next('camera');
 await phase('landscape');result.rotation=await wait(()=>{const r=api('GET','/v1/screen').video;return r.id===row.id&&r.phase==='streaming'&&r.received>row.received+3?r:false},'same capture continues after rotation request');await screen.screenshot('camera-rotation.png');next('landscape');
 await phase('received');const received=await wait(()=>api('GET','/v1/peripherals').requests.find(r=>r.op==='photo'&&r.phase==='completed'&&r.location),'received JPEG');
 result.photo={id:received.id,clipboard:received.clipboard};
 const image=api('POST','/v1/peripherals/photo-preview',{id:received.id});if(image.mime!=='image/jpeg'||!image.data||image.width>1280||image.height>1280)throw Error('Bad API photo preview');
 await wait(async()=>{
   result.presentation=await main.evaluate('(()=>{const i=document.querySelector(".phone-photo-image"),r=i.getBoundingClientRect();return {panel:!document.querySelector("#peripherals").hidden,photo:!document.querySelector(".phone-photo-open").hidden,width:i.naturalWidth,focused:document.hasFocus(),visible:r.width>0&&r.height>0&&r.top<innerHeight&&r.bottom>0,status:document.querySelector(".phone-photo-status").textContent}})()');
   const p=result.presentation;return p.panel&&p.photo&&p.width>0&&p.focused&&p.visible;
 },'received photo automatically revealed and main focused');
 await wait(()=>main.evaluate('!document.querySelector(".transfer-island") || document.querySelector(".transfer-island").hidden'),'completion overlay dismissed before visual check');
 await main.screenshot('received-photo.png');
 if(api('GET','/v1/screen').video.phase!=='stopped')throw Error('Photo completion leaked screen');
 await wait(()=>screen.evaluate('window.__screenVideoMetrics.disposed && document.querySelector("#screen-video").hidden'),'photo stops and clears video');
 result.checks.push('real AVC decode continues after rotation request (camera may lock portrait)','TLS JPEG delivery and explicit bounded API preview','photo rendered in actual EXE','completion clears shared screen');
 request();next('received');await phase('cancel_camera');({screen}=await frame());next('cancel_camera');await phase('cancelled');result.checks.push('camera cancel stops capture');
 request();next('cancelled');await phase('pc_stop');({screen}=await frame());
 const active=api('GET','/v1/peripherals').requests.find(r=>r.op==='photo'&&!['completed','failed','stopped'].includes(r.phase));api('POST','/v1/peripherals/request',{device:peer,op:'stop',entry:active.id,offset:0,audio:null});next('pc_stop');await phase('stopped');result.checks.push('exact desktop photo stop ends shared screen');
 request();next('stopped');await phase('disconnect');await frame();api('POST','/v1/connection/stop',{});next('disconnect');await phase('passed');next('passed');
 await new Promise(done=>instrumentation.exitCode===null?instrumentation.once('exit',done):done());if(!logs.includes('OK (1 test)'))throw Error(logs);
 result.checks.push('control disconnect cleans photo and capture');result.passed=true;console.log('PASS photo preview system camera / AVC / received image / end paths');
}catch(e){result.error=String(e);throw e;}finally{
 writeFileSync(resolve(out,'result.json'),JSON.stringify(result,null,2));
 if(instrumentation?.exitCode===null){device('shell','am','force-stop','dev.linkos.app');await new Promise(done=>instrumentation.exitCode===null?instrumentation.once('exit',done):done());}
 try{device('shell','run-as','dev.linkos.app','rm','-f','files/photo-preview-qr.png','files/photo-preview-report.json','files/photo-preview-continue')}catch{}
 for(const ws of clients)ws.close();if(instance)run(python,['scripts/test-instance.py','stop',...testArgs]);
}
