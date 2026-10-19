// Real EXE + dedicated Android AVD. Run under an active global FIFO reservation.
import {spawn,spawnSync} from "node:child_process";
import {readFileSync,writeFileSync,mkdirSync,unlinkSync} from "node:fs";
import {resolve,dirname} from "node:path";
import {fileURLToPath} from "node:url";
import {interval,longRun} from './lib/screen-video-acceptance.mjs';
const root=resolve(dirname(fileURLToPath(import.meta.url)),"..");
const args=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r},[]));
if(!args.ticket||!args.owner||!args.exe||!args["python-libs"])throw Error("--ticket --owner --exe --python-libs required");
const acceptance=args.acceptance==='true',smoke=args.smoke==='true',background=args.background==='true',duration=Number(args.seconds??20);
if(!Number.isFinite(duration)||duration<=0||duration>1800||acceptance&&!smoke&&duration<600)throw Error('Acceptance requires at least 600 seconds (smoke is diagnostic only)');
if(acceptance&&args.recovery!=='true')throw Error('Acceptance requires --recovery true');
const lane=args.lane??"b",serial=lane==="b"?"emulator-5582":"emulator-5580",port=9241;
if(!["a","b"].includes(lane))throw Error("Invalid lane");
const adb=resolve(process.env.LOCALAPPDATA,"Android/Sdk/platform-tools/adb.exe"),out=resolve(args.out??resolve(root,"artifacts/screen-mirroring"));
mkdirSync(out,{recursive:true});
function run(file,a){const r=spawnSync(file,a,{cwd:root,encoding:"utf8",windowsHide:true});if(r.status!==0)throw Error(r.stderr||r.stdout||"Command failed");return r.stdout.trim();}
const queue=JSON.parse(run("python",["-B",".agents/skills/linkos-test-queue/scripts/reserve.py","status"]));
const ticket=queue.tickets.find(t=>String(t.ticket)===args.ticket&&t.owner===args.owner);
if(!ticket?.ready||resolve(ticket.worktree)!==root)throw Error("Active ticket for this worktree required");
if(queue.schema_version===2&&!ticket.resources.includes("global-exclusive"))throw Error("Reserve all test resources");
const testArgs=["--lane",lane,"--ticket",args.ticket,"--owner",args.owner];
function device(...a){return run(adb,["-s",serial,...a]);}
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
let instance=false,instrumentation,logs="",restoreNotificationPermission=false,restoreDisabledKeyguard=false;
const clients=[];
async function client(page){
  const ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((done,fail)=>{ws.onopen=done;ws.onerror=fail});
  let sequence=0;const pending=new Map();clients.push(ws);
  ws.onmessage=e=>{const r=JSON.parse(e.data);const p=pending.get(r.id);if(!p)return;pending.delete(r.id);r.error?p.fail(Error(r.error.message)):p.done(r.result);};
  function command(method,params={}){return new Promise((done,fail)=>{const id=++sequence;pending.set(id,{done,fail});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))fail(Error("CDP timeout: "+method))},15000).unref();});}
  async function evaluate(expression){const r=await command("Runtime.evaluate",{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error("Page evaluation failed: "+(r.exceptionDetails.exception?.description??r.exceptionDetails.text));return r.result.value;}
  const invoke=(name,a={})=>evaluate("window.__TAURI_INTERNALS__.invoke("+JSON.stringify(name)+","+JSON.stringify(a)+")");
  async function screenshot(name){const r=await command("Page.captureScreenshot",{format:"png",captureBeyondViewport:false,fromSurface:false});writeFileSync(resolve(out,name),Buffer.from(r.data,"base64"));}
  return {invoke,evaluate,screenshot,command};
}
async function pages(){return(await(await fetch("http://127.0.0.1:"+port+"/json/list")).json()).filter(p=>p.type==="page");}
async function wait(fn,description,ms=45000){const end=Date.now()+ms;while(Date.now()<end){try{const r=await fn();if(r)return r}catch(e){if(e?.fatal)throw e;}await sleep(200);}throw Error("Timeout: "+description);}
async function phase(name){return wait(()=>{let report;try{report=JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/screen-video-report.json"))}catch{}if(report?.phase===name)return true;if(instrumentation && instrumentation.exitCode!==null){const e=Error("Instrumentation ended before "+name+"; see instrumentation.txt");e.fatal=true;throw e;}return false;},name,60000);}
function next(name){device("shell","run-as","dev.linkos.app","sh","-c",`'echo ${name} > files/screen-video-continue'`);}
async function viewer(id){return client(await wait(async()=>{const p=(await pages()).find(p=>p.url.includes("screen-video.html") && new URL(p.url).searchParams.get("id")===id);return p;},"native screen window for current stream"));}
const evidence={ticket:args.ticket,serial,stage:acceptance?(smoke?'matrix smoke':'step 5 acceptance'):'short runtime',scope:[]};
function phone(){return JSON.parse(device('shell','run-as','dev.linkos.app','cat','files/screen-video-report.json'));}
function resources(){
  const pc=JSON.parse(run('pwsh',['-NoProfile','-File',resolve(root,'scripts/lib/screen-video-resources.ps1'),'-Exe',resolve(args.exe)]));
  const memory=device('shell','dumpsys','meminfo','dev.linkos.app');
  const pss=/TOTAL PSS:\s+(\d+)/.exec(memory);if(!pss)throw Error('Missing Android PSS');
  return {...pc,androidPssKiB:Number(pss[1])};
}
async function sample(screen,main,withResources=false){return {metrics:await screen.evaluate('window.__screenVideoMetrics'),pc:await main.invoke('video_status'),...(withResources?{resources:resources()}: {})};}
async function sampleDuration(screen,main,ms){const before=await sample(screen,main);await sleep(ms);const after=await sample(screen,main);return {before,after,stats:interval(before,after)};}
async function delayConsumption(screen,ms){await screen.evaluate("(()=>{const original=window.fetch;window.__videoOriginalFetch=original;window.__videoDelayCount=0;window.fetch=function(input,options){if(String(input).includes('video_consumed')){window.__videoDelayCount++;return new Promise(resolve=>setTimeout(resolve,"+ms+")).then(()=>original.call(this,input,options))}return original.call(this,input,options)};if(window.fetch===original)throw Error('IPC injection unavailable')})()");}
async function restoreConsumption(screen){return screen.evaluate('window.fetch=window.__videoOriginalFetch;delete window.__videoOriginalFetch;window.__videoDelayCount');}
try {
  if(device("shell","getprop","sys.boot_completed")!=="1")throw Error("AVD is not booted");
  if(acceptance){const permission=/android\.permission\.POST_NOTIFICATIONS: granted=(true|false)/.exec(device('shell','dumpsys','package','dev.linkos.app'));if(!permission)throw Error('Missing API36 notification permission state');evidence.notificationPermissionOriginal=permission[1]==='true';if(!evidence.notificationPermissionOriginal){device('shell','pm','grant','dev.linkos.app','android.permission.POST_NOTIFICATIONS');restoreNotificationPermission=true;}}
  if(acceptance){const disabled=device('shell','locksettings','get-disabled');if(!['true','false'].includes(disabled))throw Error('Missing keyguard state');evidence.keyguardDisabledOriginal=disabled==='true';if(evidence.keyguardDisabledOriginal){device('shell','locksettings','set-disabled','false');restoreDisabledKeyguard=true;}device('shell','input','keyevent','224');device('shell','wm','dismiss-keyguard');}
  try{await fetch("http://127.0.0.1:"+port+"/json/list");throw Error("CDP port occupied")}catch(e){if(e.message==="CDP port occupied")throw e;}
  process.env.WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS=`--remote-debugging-port=${port} --remote-allow-origins=*`;
  run("python",["scripts/test-instance.py","start",...testArgs,"--exe",resolve(args.exe)]);instance=true;
  const main=await client(await wait(async()=>(await pages()).find(p=>!p.url.includes("floating")&&!p.url.includes("screen-video.html")),"main WebView"));
  const qr=await main.invoke("pairing_qr",{name:"Screen Test PC"});
  await main.evaluate("(()=>{const d=document.createElement('div');d.id='test-qr';d.style='position:fixed;inset:0;background:white;z-index:99999;display:grid;place-items:center';d.innerHTML="+JSON.stringify(qr.svg)+";document.body.append(d)})()");
  await main.screenshot("qr.png");
  const payload=run("python",["-c","import sys;sys.path.insert(0,sys.argv[1]);from PIL import Image;import zxingcpp;r=zxingcpp.read_barcode(Image.open(sys.argv[2]));assert r;print(r.text)",args["python-libs"],resolve(out,"qr.png")]);
  if(!JSON.parse(payload).endpoint.startsWith("wss://127.0.0.1:"))throw Error("Not an isolated test endpoint");
  await main.evaluate("document.getElementById('test-qr').remove()");writeFileSync(resolve(out,"qr.json"),payload);
  device("push",resolve(out,"qr.json"),"/data/local/tmp/linkos-screen-video-qr.json");device("shell","run-as","dev.linkos.app","mkdir","-p","files");device("shell","run-as","dev.linkos.app","cp","/data/local/tmp/linkos-screen-video-qr.json","files/screen-video-qr.json");device("shell","rm","/data/local/tmp/linkos-screen-video-qr.json");unlinkSync(resolve(out,"qr.png"));unlinkSync(resolve(out,"qr.json"));
  instrumentation=spawn(adb,["-s",serial,"shell","am","instrument","-w","-r","-e","background",String(background),"-e","recovery",args.recovery??"false","-e","acceptance",String(acceptance),"-e","seconds",String(duration),"-e","class","dev.linkos.app.screen.ScreenVideoBridgeDeviceTest","dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner"],{cwd:root,windowsHide:true});
  const log=b=>{logs+=b.toString();writeFileSync(resolve(out,"instrumentation.txt"),logs);};instrumentation.stdout.on("data",log);instrumentation.stderr.on("data",log);
  await phase("denied");if((await main.invoke("video_status")).id)throw Error("Denial must leave video idle");evidence.scope.push("system denial leaves capture idle");next("denied");
  await phase("portrait");let screen=await viewer((await main.invoke("video_status")).id);
  await wait(()=>screen.evaluate("!document.querySelector('#screen-video').hidden && window.__screenVideoMetrics.drawn>2"),"real decoded frames");
  const row=await main.invoke("video_status");evidence.portrait={width:row.width,height:row.height};
  const fit=async()=>{
    const measurement=await wait(async()=>{
      const value=await screen.evaluate("(()=>{const c=document.querySelector('#screen-video'),s=document.querySelector('.screen-stage').getBoundingClientRect();const scale=Math.min(s.width/c.width,s.height/c.height);return {width:innerWidth,height:innerHeight,frameWidth:c.width,frameHeight:c.height,occupancy:c.width*c.height*scale*scale/(innerWidth*innerHeight),overflow:document.documentElement.scrollWidth>innerWidth,controlsFit:[...document.querySelectorAll('.screen-actions button')].every(b=>{const r=b.getBoundingClientRect();return r.left>=0&&r.right<=innerWidth&&r.top>=0&&r.bottom<=innerHeight})}})()");
      return value.occupancy>=.9&&!value.overflow&&value.controlsFit?value:false;
    },'complete phone frame covers at least 90% of normal viewer');
    (evidence.viewports??=[]).push(measurement);return true;
  };
  if(!await fit())throw Error("Canvas or controls clipped in normal window");
  await screen.screenshot("windows-video-portrait.png");
  await screen.invoke("video_fullscreen",{fullscreen:true});await sleep(300);await screen.screenshot("windows-video-fullscreen.png");await screen.invoke("video_fullscreen",{fullscreen:false});
  evidence.scope.push("system MediaProjection to Surface AVC to independent signed WSS to binary Channel and WebCodecs");next("portrait");
  if(background) {
    evidence.background=[];
    for(const name of ['background_home','background_settings']) {
      await phase(name);
      const samples=[];
      for(let elapsed=0;elapsed<30;elapsed+=2) {
        await sleep(2000);
        const item={elapsedSeconds:elapsed+2,phone:phone(),video:await main.invoke('video_status'),sessions:await main.invoke('session_status'),metrics:await screen.evaluate('window.__screenVideoMetrics')};
        samples.push(item);writeFileSync(resolve(out,name+'.json'),JSON.stringify(samples,null,2));
        if(!item.phone.connected || item.phone.chatBackground!==false || !item.video.id || item.video.id!==row.id || item.video.phase!=='streaming' || item.metrics.disposed || item.sessions.devices.filter(d=>d.connected).length!==1)throw Error('Control/capture ended in '+name+'; see phase samples');
      }
      evidence.background.push({phase:name,seconds:30,connected:true,videoId:row.id,chatBackground:false});next(name);
    }
    evidence.scope.push('Home and Settings: 30s each, original authenticated control/video ID, optional chat service off');
  }
  await phase("motion");
  const first=await screen.evaluate("window.__screenVideoMetrics"),received=await main.invoke("video_status");
  if(acceptance&&!smoke){
    const samples=[await sample(screen,main,true)];const end=Date.now()+duration*1000;
    while(Date.now()<end){await sleep(Math.min(30000,end-Date.now()));samples.push(await sample(screen,main,true));writeFileSync(resolve(out,'long-run-samples.json'),JSON.stringify(samples,null,2));const w=interval(samples.at(-2),samples.at(-1));console.log('Long run '+Math.round((samples.at(-1).metrics.at-samples[0].metrics.at)/1000)+'s: '+w.differentFps.toFixed(2)+' different fps, local p95 '+w.localP95Ms+'ms');}
    evidence.longRun=longRun(samples,{seconds:600,minFps:Number(args['min-fps']??24)});writeFileSync(resolve(out,'long-run.json'),JSON.stringify(evidence.longRun,null,2));
  }else await sleep(duration*1000);
  const last=await screen.evaluate("window.__screenVideoMetrics"),finish=await main.invoke("video_status"),seconds=(last.at-first.at)/1000;
  writeFileSync(resolve(out,"motion-status.json"),JSON.stringify({first,last,received,finish},null,2));
  if(last.disposed || last.errors.length || finish.phase!=="streaming")throw Error("Video stopped during motion");
  const latency=[...last.latencyMs].sort((a,b)=>a-b);
  evidence.motion={seconds,received:finish.received-received.received,decoded:last.decoded-first.decoded,drawn:last.drawn-first.drawn,different:last.different-first.different,receivedFps:(finish.received-received.received)/seconds,drawnFps:(last.drawn-first.drawn)/seconds,differentFps:(last.different-first.different)/seconds,maxDecodeQueue:last.maxQueue,maxPending:last.maxPending,localReceiveToDrawMs:{p50:latency[Math.floor(latency.length*.5)],p95:latency[Math.floor(latency.length*.95)]},errors:last.errors};
  writeFileSync(resolve(out,"motion.json"),JSON.stringify(evidence.motion,null,2));await screen.screenshot("windows-video-motion.png");
  if(!await fit())throw Error("Canvas or controls clipped after fullscreen restore");
  if(evidence.motion.differentFps<Number(args["min-fps"]??24))throw Error("Different motion throughput below target; see motion.json");
  // Ordinary control/identity stays present while the media socket runs.
  const sessions=await main.invoke("session_status");if(sessions.devices.filter(d=>d.connected).length!==1)throw Error("Media replaced or duplicated control identity");
  if(args.recovery==="true") {
    const sameId=row.id;next("motion");await phase("landscape");
    await wait(async()=>{const r=await main.invoke("video_status");return r.id===sameId&&r.width>r.height&&r.generation>row.generation&&!r.recovering},"landscape generation");
    if(!await fit())throw Error("Landscape canvas clips");await screen.screenshot("windows-video-landscape.png");evidence.landscape=await main.invoke("video_status");next("landscape");
    await phase("portrait_restored");await wait(async()=>{const r=await main.invoke("video_status");return r.id===sameId&&r.height>r.width&&r.generation>evidence.landscape.generation},"portrait restore");next("portrait_restored");
    await phase("recovery");const beforeRecovery=await main.invoke("video_status"),beforeDraw=await screen.evaluate("window.__screenVideoMetrics.drawn");
    await screen.evaluate("(()=>{const decode=VideoDecoder.prototype.decode;VideoDecoder.prototype.decode=function(chunk){VideoDecoder.prototype.decode=decode;throw Error('test decoder failure')}})()");
    await wait(async()=>{const r=await main.invoke("video_status");return r.id===sameId&&r.generation>beforeRecovery.generation&&r.recoveries>0&&!r.recovering},"new config and IDR after decoder failure");
    await wait(()=>screen.evaluate("window.__screenVideoMetrics.drawn>"+(beforeDraw+3)),"real frames after recovery");evidence.recovery=await main.invoke("video_status");await screen.screenshot("windows-video-recovered.png");next("recovery");
    await phase("congestion");const congestionBefore=JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/screen-video-report.json"));
    // Tauri's invoke property is read-only. Delay the real custom-protocol request, retaining its payload/headers.
    await screen.evaluate("(()=>{const original=window.fetch;window.__videoOriginalFetch=original;window.__videoDelayCount=0;window.fetch=function(input,options){if(String(input).includes('video_consumed')){window.__videoDelayCount++;return new Promise(resolve=>setTimeout(resolve,650)).then(()=>original.call(this,input,options))}return original.call(this,input,options)};if(window.fetch===original)throw Error('IPC delay injection unavailable')})()");
    const congestionSamples=[];let delayed=0;
    try {await wait(async()=>{const phone=JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/screen-video-report.json")),pc=await main.invoke("video_status");congestionSamples.push({phone,pc});writeFileSync(resolve(out,"congestion-status.json"),JSON.stringify(congestionSamples,null,2));return phone.phase==='congestion'&&phone.bitrate<congestionBefore.bitrate},"receiver feedback lowers bitrate",10000);}
    finally {delayed=await screen.evaluate("window.fetch=window.__videoOriginalFetch;delete window.__videoOriginalFetch;window.__videoDelayCount");}
    if(delayed<4)throw Error("Real video consumption IPC was not delayed");
    evidence.congestion={before:congestionBefore,delayed,phone:JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/screen-video-report.json")),pc:await main.invoke("video_status")};next("congestion");
    if(acceptance){
      await phase('quality_down');await delayConsumption(screen,240);const qualitySamples=[];
      try{await wait(async()=>{const p=phone(),pc=await main.invoke('video_status');qualitySamples.push({p,pc});writeFileSync(resolve(out,'quality-samples.json'),JSON.stringify(qualitySamples,null,2));return p.bitrate===600000&&p.fps===15&&Math.max(pc.width,pc.height)<=640&&!pc.recovering;},'lowest size/FPS quality',45000);}
      finally{evidence.qualityDelayed=await restoreConsumption(screen);}
      if(evidence.qualityDelayed<10)throw Error('Low quality feedback was not actually injected');
      evidence.lowQuality=await sampleDuration(screen,main,6000);
      if(evidence.lowQuality.stats.differentFps<12||Math.max(evidence.lowQuality.after.pc.width,evidence.lowQuality.after.pc.height)>640)throw Error('Low quality actual frames/size failed');next('quality_down');
      await phase('quality_up');const rises=[];await wait(async()=>{const p=phone(),pc=await main.invoke('video_status');rises.push({p,pc});writeFileSync(resolve(out,'quality-rise.json'),JSON.stringify(rises,null,2));return p.bitrate===4000000&&p.fps===30&&Math.max(pc.width,pc.height)===1280&&!pc.recovering;},'healthy quality returns to top',80000);
      evidence.qualityLevels=qualitySamples; evidence.qualityRise=rises;
      if(!qualitySamples.some(x=>x.p.fps===24&&Math.max(x.pc.width,x.pc.height)<=960)||!rises.some(x=>x.p.fps===24))throw Error('Middle size/FPS tier not observed');
      evidence.restoredQuality=await sampleDuration(screen,main,5000);if(evidence.restoredQuality.stats.differentFps<24)throw Error('Top quality actual FPS did not recover');next('quality_up');
    }
    await phase("static");if(acceptance){evidence.staticScene=JSON.parse(device('shell','run-as','dev.linkos.app.test','cat','files/screen-scene.json'));if(!evidence.staticScene.still)throw Error('Static scene mode not actually applied');}const staticBefore=await main.invoke("video_status");await sleep(16000);const staticAfter=await main.invoke("video_status");
    evidence.static={before:staticBefore,after:staticAfter,seconds:16,metrics:await screen.evaluate("window.__screenVideoMetrics")};
    if(staticAfter.id!==sameId||staticAfter.phase!=="streaming"||staticAfter.recovering)throw Error("Static picture lost heartbeat liveness: "+staticAfter.detail);next("static");
    if(acceptance){
      await phase('zero_au');await sleep(1500);evidence.zeroAu=await sampleDuration(screen,main,20000);evidence.zeroAu.phone=phone();
      if(evidence.zeroAu.stats.received!==0||evidence.zeroAu.stats.drawn!==0||evidence.zeroAu.after.pc.phase!=='streaming'||evidence.zeroAu.after.pc.recovering||evidence.zeroAu.phone.suppressed<1)throw Error('Zero AU real heartbeat liveness failed');next('zero_au');
      await phase('zero_resumed');const old=await main.invoke('video_status');await screen.invoke('video_recover',{id:sameId,generation:old.generation});await wait(async()=>{const r=await main.invoke('video_status');return r.generation>old.generation&&!r.recovering&&r.phase==='streaming'},'new IDR after zero-AU injection');next('zero_resumed');
      await phase('protected');evidence.secureScene=JSON.parse(device('shell','run-as','dev.linkos.app.test','cat','files/screen-scene.json'));if(!evidence.secureScene.secure||!evidence.secureScene.secureFlag)throw Error('Secure scene flag not actually applied');const secureDraw=await screen.evaluate('window.__screenVideoMetrics.drawn');await wait(()=>screen.evaluate('window.__screenVideoMetrics.drawn>'+secureDraw+' && !document.querySelector("#screen-video").hidden'),'actual secure scene decoded/drawn');await sleep(1500);evidence.protectedPixels=await screen.evaluate("(()=>{const c=document.querySelector('#screen-video');const p=c.getContext('2d').getImageData(0,0,c.width,c.height).data;let bright=0,count=0;for(let y=Math.floor(c.height*.2);y<c.height*.8;y+=4)for(let x=Math.floor(c.width*.2);x<c.width*.8;x+=4){const o=(y*c.width+x)*4;bright+=p[o]+p[o+1]+p[o+2];count+=3;}return bright/count})()");await screen.screenshot('windows-video-protected.png');if(evidence.protectedPixels>10)throw Error('FLAG_SECURE content was visible');next('protected');
      await phase('unprotected');const unprotected=await sampleDuration(screen,main,3000);if(unprotected.stats.differentFps<20)throw Error('Capture did not resume after protected content');next('unprotected');
    }
    evidence.scope.push("same system consent/display survives portrait/landscape, injected decoder error with fresh IDR, delayed IPC feedback lowers bitrate, static heartbeat");
  }
  await screen.evaluate("document.querySelector('#screen-stop').click()");if(args.recovery!=="true")next("motion");
  await phase("pc_stopped");await wait(()=>screen.evaluate("document.querySelector('#screen-video').hidden && window.__screenVideoMetrics.disposed"),"desktop clear");await screen.screenshot("windows-video-stopped.png");next("pc_stopped");
  await phase("restarted");screen=await viewer((await main.invoke("video_status")).id);await wait(()=>screen.evaluate("window.__screenVideoMetrics.drawn>2"),"new real decoder stream");next("restarted");
  await phase("phone_stopped");await wait(async()=>(await main.invoke("video_status")).phase==="stopped","phone stop");next("phone_stopped");
  if(acceptance){
    await phase('window_close');const closedId=(await main.invoke('video_status')).id;screen=await viewer(closedId);await wait(()=>screen.evaluate('window.__screenVideoMetrics.drawn>2'),'frames before native close');
    run('python',['-B','scripts/lib/screen-video-close-window.py',resolve(args.exe)]);next('window_close');await phase('window_closed');await wait(async()=>!(await pages()).some(p=>p.url.includes('id='+closedId)),'native video window removed');if((await main.invoke('video_status')).phase!=='stopped')throw Error('OS close did not stop');next('window_closed');
    await phase('notification_stream');screen=await viewer((await main.invoke('video_status')).id);await wait(()=>screen.evaluate('window.__screenVideoMetrics.drawn>2'),'notification live stream');next('notification_stream');await phase('notification_stopped');evidence.notification=JSON.parse(device('shell','run-as','dev.linkos.app','cat','files/screen-video-notification.json'));await wait(()=>screen.evaluate('window.__screenVideoMetrics.disposed && document.querySelector("#screen-video").hidden'),'notification clears decoder/canvas');next('notification_stopped');
    await phase('lock_stream');screen=await viewer((await main.invoke('video_status')).id);await wait(()=>screen.evaluate('window.__screenVideoMetrics.drawn>2'),'pre-lock stream');next('lock_stream');await phase('locked_stopped');evidence.lock=JSON.parse(device('shell','run-as','dev.linkos.app','cat','files/screen-video-lock.json'));if(!evidence.lock.keyguardLocked)throw Error('Device was not actually locked');await wait(()=>screen.evaluate('window.__screenVideoMetrics.disposed && document.querySelector("#screen-video").hidden'),'system lock ends/clears capture');next('locked_stopped');await phase('unlocked');next('unlocked');
    evidence.scope.push('all five quality tiers/size/FPS and healthy rise; 20s zero AU real WSS Ping/Pong; FLAG_SECURE; native OS window close; actual notification PendingIntent; API36 system lock stop with fresh consent after each end');
  }
  await phase("disconnect_stream");next("disconnect_stream");await phase("passed");await wait(async()=>(await main.invoke("video_status")).phase==="stopped","disconnect cleanup");
  await new Promise(done=>instrumentation.exitCode===null?instrumentation.once("exit",done):done());if(!logs.includes("OK (1 test)"))throw Error("Video instrumentation failed");
  evidence.scope.push("fullscreen, both stops, new system consent, original control disconnect cleanup");evidence.passed=true;await main.screenshot("windows-main.png");writeFileSync(resolve(out,"result.json"),JSON.stringify(evidence,null,2));console.log("PASS formal AVC capture/identity/channel/display/stop lifecycle");
}catch(error){evidence.passed=false;evidence.error=String(error);throw error;}finally {
  writeFileSync(resolve(out,"result.json"),JSON.stringify(evidence,null,2));
  if(instrumentation?.exitCode===null){device("shell","am","force-stop","dev.linkos.app");await new Promise(done=>instrumentation.once("exit",done));}
  try{device("shell","run-as","dev.linkos.app","rm","-f","files/screen-video-qr.json","files/screen-video-report.json","files/screen-video-continue","files/screen-video-notification.json","files/screen-video-lock.json")}catch{}
  if(restoreNotificationPermission)device('shell','pm','revoke','dev.linkos.app','android.permission.POST_NOTIFICATIONS');
  if(restoreDisabledKeyguard){device('shell','input','keyevent','224');device('shell','wm','dismiss-keyguard');device('shell','locksettings','set-disabled','true');}
  try{device("shell","am","force-stop","dev.linkos.app.test")}catch{}
  for(const name of ["qr.png","qr.json"]){try{unlinkSync(resolve(out,name))}catch{}}
  for(const ws of clients)ws.close();if(instance)run("python",["scripts/test-instance.py","stop",...testArgs]);
}
