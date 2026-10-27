// Actual game-room WebView QR and API36 controller; never requests device binding.
import{spawnSync}from'node:child_process';import{readFileSync,writeFileSync,unlinkSync,mkdirSync}from'node:fs';import{resolve,join,dirname}from'node:path';import{fileURLToPath}from'node:url';
const root=resolve(dirname(fileURLToPath(import.meta.url)),'..');const arg=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r;},[]));if(!arg.ticket||!arg.owner||!arg.output)throw Error('--ticket --owner --output required');
function run(file,args,options={}){const r=spawnSync(file,args,{cwd:root,encoding:'utf8',windowsHide:true,...options});if(r.status!==0)throw Error(r.stderr||r.stdout||'test command failed');return r.stdout;}
const q=JSON.parse(run('py',['-3','-B','.agents/skills/linkos-test-queue/scripts/reserve.py','status']));const t=q.tickets.find(t=>String(t.ticket)===arg.ticket&&t.owner===arg.owner);if(!t?.ready||resolve(t.worktree)!==root)throw Error('Active ticket for this worktree required');
const adb=join(process.env.LOCALAPPDATA,'Android/Sdk/platform-tools/adb.exe'),out=resolve(arg.output);mkdirSync(out,{recursive:true});
const debugPort=Number(arg.port??9238);if(!Number.isInteger(debugPort)||debugPort<1024||debugPort>65535)throw Error('Invalid debug port');
const pages=await(await fetch(`http://127.0.0.1:${debugPort}/json/list`)).json();const page=pages.find(p=>p.type==='page'&&/^http:\/\/127\.0\.0\.1:[0-9]+\//.test(p.url)&&!p.url.includes(':1420/'));if(!page)throw Error('No actual game WebView');
const ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((ok,no)=>{ws.onopen=ok;ws.onerror=no;});let seq=0;const pending=new Map();ws.onmessage=e=>{const r=JSON.parse(e.data),p=pending.get(r.id);if(!p)return;pending.delete(r.id);r.error?p.no(Error(r.error.message)):p.ok(r.result);};
function command(method,params={}){return new Promise((ok,no)=>{const id=++seq;pending.set(id,{ok,no});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))no(Error('CDP timeout'));},15000).unref();});}
async function evaluate(expression){const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error('WebView evaluation failed');return r.result.value;}
const png=join(out,'game-room-qr.png');try{
 await command('Emulation.setDeviceMetricsOverride',{width:1280,height:900,deviceScaleFactor:1,mobile:false});
 await evaluate('document.querySelector("#room-qr").scrollIntoView({block:"center"})');
 for(let n=0;n<50;n++){if(await evaluate('(()=>{const i=document.querySelector("#room-qr");return !i.hidden&&i.complete&&i.naturalWidth>0})()'))break;await new Promise(r=>setTimeout(r,100));}
 const clip=await evaluate('(()=>{const r=document.querySelector("#room-qr").getBoundingClientRect();return {x:r.x,y:r.y,width:r.width,height:r.height,scale:2}})()');
 if(!clip.width||!clip.height||clip.x<0||clip.y<0||clip.x+clip.width>1280||clip.y+clip.height>900)throw Error('Room QR is outside the test viewport');
 const screenshot=await command('Page.captureScreenshot',{format:'png',clip,captureBeyondViewport:false});writeFileSync(png,Buffer.from(screenshot.data,'base64'));
 run(adb,['-s','emulator-5580','push',png,'/data/local/tmp/linkos-game-room-qr.png']);run(adb,['-s','emulator-5580','shell','run-as','dev.linkos.app','cp','/data/local/tmp/linkos-game-room-qr.png','files/game-room-qr.png']);run(adb,['-s','emulator-5580','shell','rm','/data/local/tmp/linkos-game-room-qr.png']);unlinkSync(png);
 const log=run(adb,['-s','emulator-5580','shell','am','instrument','-w','-r','-e','class','dev.linkos.app.games.GameRoomDeviceTest','dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner']);writeFileSync(join(out,'game-room-session.txt'),log);if(!/OK \(1 test\)/.test(log)||/FAILURES|INSTRUMENTATION_FAILED/.test(log))throw Error('GameRoomDeviceTest failed; inspect bounded test log');
 console.log('PASS: actual game-room QR / wrong pin rejected / no binding or trust change / signed controller / game-process acknowledgement / focus close');
}finally{ws.close();if(pending.size){for(const p of pending.values())p.no(Error('CDP closed'));pending.clear();}}
