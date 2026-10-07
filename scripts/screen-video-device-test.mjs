// Real EXE + dedicated Android AVD. Run under an active global FIFO reservation.
import {spawn,spawnSync} from "node:child_process";
import {readFileSync,writeFileSync,mkdirSync,unlinkSync} from "node:fs";
import {resolve,dirname} from "node:path";
import {fileURLToPath} from "node:url";
const root=resolve(dirname(fileURLToPath(import.meta.url)),"..");
const args=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r},[]));
if(!args.ticket||!args.owner||!args.exe||!args["python-libs"])throw Error("--ticket --owner --exe --python-libs required");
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
let instance=false,instrumentation,logs="";
const clients=[];
async function client(page){
  const ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((done,fail)=>{ws.onopen=done;ws.onerror=fail});
  let sequence=0;const pending=new Map();clients.push(ws);
  ws.onmessage=e=>{const r=JSON.parse(e.data);const p=pending.get(r.id);if(!p)return;pending.delete(r.id);r.error?p.fail(Error(r.error.message)):p.done(r.result);};
  function command(method,params={}){return new Promise((done,fail)=>{const id=++sequence;pending.set(id,{done,fail});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))fail(Error("CDP timeout: "+method))},15000).unref();});}
  async function evaluate(expression){const r=await command("Runtime.evaluate",{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error("Page evaluation failed");return r.result.value;}
  const invoke=(name,a={})=>evaluate("window.__TAURI_INTERNALS__.invoke("+JSON.stringify(name)+","+JSON.stringify(a)+")");
  async function screenshot(name){const r=await command("Page.captureScreenshot",{format:"png",captureBeyondViewport:false,fromSurface:false});writeFileSync(resolve(out,name),Buffer.from(r.data,"base64"));}
  return {invoke,evaluate,screenshot,command};
}
async function pages(){return(await(await fetch("http://127.0.0.1:"+port+"/json/list")).json()).filter(p=>p.type==="page");}
async function wait(fn,description,ms=45000){const end=Date.now()+ms;while(Date.now()<end){try{const r=await fn();if(r)return r}catch(e){if(e?.fatal)throw e;}await sleep(200);}throw Error("Timeout: "+description);}
async function phase(name){return wait(()=>{let report;try{report=JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/screen-video-report.json"))}catch{}if(report?.phase===name)return true;if(instrumentation && instrumentation.exitCode!==null){const e=Error("Instrumentation ended before "+name+"; see instrumentation.txt");e.fatal=true;throw e;}return false;},name,60000);}
function next(name){device("shell","run-as","dev.linkos.app","sh","-c",`'echo ${name} > files/screen-video-continue'`);}
async function viewer(id){return client(await wait(async()=>{const p=(await pages()).find(p=>p.url.includes("screen-video.html") && new URL(p.url).searchParams.get("id")===id);return p;},"native screen window for current stream"));}
const evidence={ticket:args.ticket,serial,scope:[]};
try {
  if(device("shell","getprop","sys.boot_completed")!=="1")throw Error("AVD is not booted");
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
  instrumentation=spawn(adb,["-s",serial,"shell","am","instrument","-w","-r","-e","recovery",args.recovery??"false","-e","class","dev.linkos.app.screen.ScreenVideoBridgeDeviceTest","dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner"],{cwd:root,windowsHide:true});
  const log=b=>{logs+=b.toString();writeFileSync(resolve(out,"instrumentation.txt"),logs);};instrumentation.stdout.on("data",log);instrumentation.stderr.on("data",log);
  await phase("denied");if((await main.invoke("video_status")).id)throw Error("Denial must leave video idle");evidence.scope.push("system denial leaves capture idle");next("denied");
  await phase("portrait");let screen=await viewer((await main.invoke("video_status")).id);
  await wait(()=>screen.evaluate("!document.querySelector('#screen-video').hidden && window.__screenVideoMetrics.drawn>2"),"real decoded frames");
  const row=await main.invoke("video_status");await screen.screenshot("windows-video-portrait.png");evidence.portrait={width:row.width,height:row.height};
  const fit=()=>screen.evaluate("(()=>{const c=document.querySelector('#screen-video').getBoundingClientRect(),s=document.querySelector('.screen-stage').getBoundingClientRect(),h=document.querySelector('.screen-toolbar').getBoundingClientRect(),f=document.querySelector('footer').getBoundingClientRect();return c.top>=h.bottom-1&&c.bottom<=f.top+1&&c.left>=s.left-1&&c.right<=s.right+1&&h.top>=-1&&f.bottom<=innerHeight+1})()");
  if(!await fit())throw Error("Canvas or controls clipped in normal window");
  await screen.invoke("video_fullscreen",{fullscreen:true});await sleep(300);await screen.screenshot("windows-video-fullscreen.png");await screen.invoke("video_fullscreen",{fullscreen:false});
  evidence.scope.push("system MediaProjection to Surface AVC to independent signed WSS to binary Channel and WebCodecs");next("portrait");
  await phase("motion");
  const first=await screen.evaluate("window.__screenVideoMetrics"),received=await main.invoke("video_status");
  await sleep(Number(args.seconds??20)*1000);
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
    await phase("static");const staticBefore=await main.invoke("video_status");await sleep(16000);const staticAfter=await main.invoke("video_status");
    evidence.static={before:staticBefore,after:staticAfter,seconds:16,metrics:await screen.evaluate("window.__screenVideoMetrics")};
    if(staticAfter.id!==sameId||staticAfter.phase!=="streaming"||staticAfter.recovering)throw Error("Static picture lost heartbeat liveness: "+staticAfter.detail);next("static");
    evidence.scope.push("same system consent/display survives portrait/landscape, injected decoder error with fresh IDR, delayed IPC feedback lowers bitrate, static heartbeat");
  }
  await screen.evaluate("document.querySelector('#screen-stop').click()");if(args.recovery!=="true")next("motion");
  await phase("pc_stopped");await wait(()=>screen.evaluate("document.querySelector('#screen-video').hidden && window.__screenVideoMetrics.disposed"),"desktop clear");await screen.screenshot("windows-video-stopped.png");next("pc_stopped");
  await phase("restarted");screen=await viewer((await main.invoke("video_status")).id);await wait(()=>screen.evaluate("window.__screenVideoMetrics.drawn>2"),"new real decoder stream");next("restarted");
  await phase("phone_stopped");await wait(async()=>(await main.invoke("video_status")).phase==="stopped","phone stop");next("phone_stopped");
  await phase("disconnect_stream");next("disconnect_stream");await phase("passed");await wait(async()=>(await main.invoke("video_status")).phase==="stopped","disconnect cleanup");
  await new Promise(done=>instrumentation.exitCode===null?instrumentation.once("exit",done):done());if(!logs.includes("OK (1 test)"))throw Error("Video instrumentation failed");
  evidence.scope.push("fullscreen, both stops, new system consent, original control disconnect cleanup");evidence.passed=true;await main.screenshot("windows-main.png");writeFileSync(resolve(out,"result.json"),JSON.stringify(evidence,null,2));console.log("PASS formal AVC capture/identity/channel/display/stop lifecycle");
}catch(error){evidence.passed=false;evidence.error=String(error);throw error;}finally {
  writeFileSync(resolve(out,"result.json"),JSON.stringify(evidence,null,2));
  if(instrumentation?.exitCode===null){device("shell","am","force-stop","dev.linkos.app");await new Promise(done=>instrumentation.once("exit",done));}
  try{device("shell","run-as","dev.linkos.app","rm","-f","files/screen-video-qr.json","files/screen-video-report.json","files/screen-video-continue")}catch{}
  try{device("shell","am","force-stop","dev.linkos.app.test")}catch{}
  for(const name of ["qr.png","qr.json"]){try{unlinkSync(resolve(out,name))}catch{}}
  for(const ws of clients)ws.close();if(instance)run("python",["scripts/test-instance.py","stop",...testArgs]);
}
