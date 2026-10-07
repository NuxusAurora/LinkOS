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
  async function screenshot(name){const r=await command("Page.captureScreenshot",{format:"png",captureBeyondViewport:false});writeFileSync(resolve(out,name),Buffer.from(r.data,"base64"));}
  return {invoke,evaluate,screenshot,command};
}
async function pages(){return(await(await fetch("http://127.0.0.1:"+port+"/json/list")).json()).filter(p=>p.type==="page");}
async function wait(fn,description,ms=45000){const end=Date.now()+ms;while(Date.now()<end){try{const r=await fn();if(r)return r}catch(e){if(e?.fatal)throw e;}await sleep(200);}throw Error("Timeout: "+description);}
async function phase(name){return wait(()=>{let report;try{report=JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/screen-report.json"))}catch{}if(report?.phase===name)return true;if(instrumentation && instrumentation.exitCode!==null){const e=Error("Instrumentation ended before "+name+"; see instrumentation.txt");e.fatal=true;throw e;}return false;},name,60000);}
function next(name){device("shell","run-as","dev.linkos.app","sh","-c",`'echo ${name} > files/screen-continue'`);}
async function viewer(id){return client(await wait(async()=>{const p=(await pages()).find(p=>p.url.includes("screen.html") && new URL(p.url).searchParams.get("id")===id);return p;},"native screen window for current stream"));}
const evidence={ticket:args.ticket,serial,scope:[]};
try {
  if(device("shell","getprop","sys.boot_completed")!=="1")throw Error("AVD is not booted");
  try{await fetch("http://127.0.0.1:"+port+"/json/list");throw Error("CDP port occupied")}catch(e){if(e.message==="CDP port occupied")throw e;}
  process.env.WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS=`--remote-debugging-port=${port} --remote-allow-origins=*`;
  run("python",["scripts/test-instance.py","start",...testArgs,"--exe",resolve(args.exe)]);instance=true;
  const main=await client(await wait(async()=>(await pages()).find(p=>!p.url.includes("floating")&&!p.url.includes("screen.html")),"main WebView"));
  const qr=await main.invoke("pairing_qr",{name:"Screen Test PC"});
  await main.evaluate("(()=>{const d=document.createElement('div');d.id='test-qr';d.style='position:fixed;inset:0;background:white;z-index:99999;display:grid;place-items:center';d.innerHTML="+JSON.stringify(qr.svg)+";document.body.append(d)})()");
  await main.screenshot("qr.png");
  const payload=run("python",["-c","import sys;sys.path.insert(0,sys.argv[1]);from PIL import Image;import zxingcpp;r=zxingcpp.read_barcode(Image.open(sys.argv[2]));assert r;print(r.text)",args["python-libs"],resolve(out,"qr.png")]);
  if(!JSON.parse(payload).endpoint.startsWith("wss://127.0.0.1:"))throw Error("Not an isolated test endpoint");
  await main.evaluate("document.getElementById('test-qr').remove()");writeFileSync(resolve(out,"qr.json"),payload);
  device("push",resolve(out,"qr.json"),"/data/local/tmp/linkos-screen-qr.json");device("shell","run-as","dev.linkos.app","mkdir","-p","files");device("shell","run-as","dev.linkos.app","cp","/data/local/tmp/linkos-screen-qr.json","files/screen-qr.json");device("shell","rm","/data/local/tmp/linkos-screen-qr.json");unlinkSync(resolve(out,"qr.png"));unlinkSync(resolve(out,"qr.json"));
  instrumentation=spawn(adb,["-s",serial,"shell","am","instrument","-w","-r","-e","class","dev.linkos.app.screen.ScreenBridgeDeviceTest","dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner"],{cwd:root,windowsHide:true});
  const log=b=>{logs+=b.toString();writeFileSync(resolve(out,"instrumentation.txt"),logs);};instrumentation.stdout.on("data",log);instrumentation.stderr.on("data",log);
  await phase("denied");if((await main.invoke("screen_status")).phase!=="idle")throw Error("Denial must not start computer capture");evidence.scope.push("system denial leaves capture idle");next("denied");
  await phase("portrait");let screen=await viewer((await main.invoke("screen_status")).id);
  let row=await wait(async()=>{const s=await main.invoke("screen_status");return s.phase==="streaming"&&s.width<s.height?s:null},"portrait frames");
  const first=row.sequence;await wait(async()=>(await main.invoke("screen_status")).sequence>first+2,"advancing screen sequence");
  await wait(()=>screen.evaluate("(()=>{const i=document.querySelector('#screen-image');return !i.hidden && i.complete && i.naturalWidth>0})()"),"decoded native image");
  await screen.screenshot("windows-portrait.png");writeFileSync(resolve(out,"phone-portrait.jpg"),Buffer.from((await screen.invoke("screen_frame",{id:row.id})).preview,"base64"));
  const fullBefore=await screen.evaluate("[innerWidth,innerHeight]");await screen.invoke("screen_fullscreen",{fullscreen:true});await sleep(300);await screen.screenshot("windows-fullscreen.png");await screen.invoke("screen_fullscreen",{fullscreen:false});
  evidence.portrait={width:row.width,height:row.height,fullscreenBefore:fullBefore};evidence.scope.push("real MediaProjection to pinned TLS to decoded native WebView","full-screen command");next("portrait");
  await phase("landscape");row=await wait(async()=>{const s=await main.invoke("screen_status");return s.phase==="streaming"&&s.width>s.height?s:null},"landscape resize");await sleep(300);await screen.screenshot("windows-landscape.png");evidence.landscape={width:row.width,height:row.height};evidence.scope.push("same-session landscape resize");
  await screen.evaluate("document.querySelector('#screen-stop').click()");await wait(async()=>!(await main.invoke("screen_status")).preview && (await main.invoke("screen_status")).phase==="stopped","desktop stop");next("landscape");
  await phase("pc_stopped");await wait(()=>screen.evaluate("document.querySelector('#screen-image').hidden"),"old frame erased");await screen.screenshot("windows-stopped.png");evidence.scope.push("desktop stop erases frame and stops phone service");next("pc_stopped");
  await phase("restarted");screen=await viewer((await main.invoke("screen_status")).id);await wait(()=>screen.evaluate("!document.querySelector('#screen-image').hidden"),"new native stream");evidence.scope.push("new system consent after stop");next("restarted");
  await phase("phone_stopped");await wait(async()=>(await main.invoke("screen_status")).phase==="stopped","phone stop");evidence.scope.push("phone stop clears receiver");next("phone_stopped");
  await phase("disconnect_stream");next("disconnect_stream");await phase("passed");await wait(async()=>(await main.invoke("screen_status")).phase==="failed","disconnect cleanup");
  await new Promise(done=>instrumentation.exitCode===null?instrumentation.once("exit",done):done());if(!logs.includes("OK (1 test)"))throw Error("Device instrumentation failed");
  evidence.scope.push("disconnect stops capture and clears receiver");evidence.passed=true;await main.screenshot("windows-main.png");writeFileSync(resolve(out,"result.json"),JSON.stringify(evidence,null,2));console.log("PASS real screen capture, denial, rotation, both stops, restart and disconnect");
}finally {
  if(instrumentation?.exitCode===null){device("shell","am","force-stop","dev.linkos.app");await new Promise(done=>instrumentation.once("exit",done));}
  try{device("shell","run-as","dev.linkos.app","rm","-f","files/screen-qr.json","files/screen-report.json","files/screen-continue")}catch{}
  for(const name of ["qr.png","qr.json"]){try{unlinkSync(resolve(out,name))}catch{}}
  for(const ws of clients)ws.close();if(instance)run("python",["scripts/test-instance.py","stop",...testArgs]);
}
