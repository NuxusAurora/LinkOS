// Runs only against an owned test-instance and the named AVD under the shared FIFO.
// Node 22+; QR decoding needs Pillow and zxing-cpp in the supplied Python library dir.
import {spawn,spawnSync} from "node:child_process";
import {readFileSync,writeFileSync,mkdirSync,unlinkSync} from "node:fs";
import {resolve,dirname} from "node:path";
import {fileURLToPath} from "node:url";
const root=resolve(dirname(fileURLToPath(import.meta.url)),"..");
const args=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r},[]));
if(!args.ticket||!args.owner||!args["python-libs"])throw Error("--ticket --owner --python-libs required");
const lane=args.lane??"b";
if(!["a","b"].includes(lane))throw Error("lane must be a or b");
const serial=lane==="a"?"emulator-5580":"emulator-5582",port=9237;
const adb=resolve(process.env.LOCALAPPDATA,"Android/Sdk/platform-tools/adb.exe");
const island=args.island==="true";
const out=resolve(root,island?"artifacts/island-clipboard":"artifacts/shared-clipboard");
mkdirSync(out,{recursive:true});
function run(file,a,options={}) {
  const {trimOutput=true,...spawnOptions}=options;
  const r=spawnSync(file,a,{cwd:root,encoding:"utf8",windowsHide:true,...spawnOptions});
  if(r.status!==0)throw Error(r.stderr||r.stdout||"Command failed");return trimOutput?r.stdout.trim():r.stdout;
}
const queue=JSON.parse(run("python",["-B",".agents/skills/linkos-test-queue/scripts/reserve.py","status"]));
const ticket=queue.tickets.find(t=>String(t.ticket)===args.ticket&&t.owner===args.owner);
if(!ticket?.ready||resolve(ticket.worktree)!==root)throw Error("Active ticket for this worktree required");
if(queue.schema_version===2&&!ticket.resources.includes("global-exclusive"))throw Error("This integration uses AVD, desktop clipboard, UI and build artifacts; reserve global-exclusive");
const testArgs=["--lane",lane,"--ticket",args.ticket,"--owner",args.owner];
function device(...a){return run(adb,["-s",serial,...a])}
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
let ws,instance=false,instrumentation,sequence=0,logs="";
const pending=new Map();
function command(method,params={}) {
  return new Promise((done,fail)=>{
    const id=++sequence;pending.set(id,{done,fail});
    ws.send(JSON.stringify({id,method,params}));
    setTimeout(()=>{if(pending.delete(id))fail(Error("CDP timeout: "+method))},15000).unref();
  });
}
async function evaluate(expression){
  const r=await command("Runtime.evaluate",{expression,awaitPromise:true,returnByValue:true});
  if(r.exceptionDetails)throw Error("Test page evaluation failed");return r.result.value;
}
async function invoke(name,args={}) {
  return evaluate("window.__TAURI_INTERNALS__.invoke("+JSON.stringify(name)+","+JSON.stringify(args)+")");
}
async function screenshot(name) {
  const r=await command("Page.captureScreenshot",{format:"png",captureBeyondViewport:false});
  writeFileSync(resolve(out,name),Buffer.from(r.data,"base64"));
}
function setClipboard(text){run("powershell",["-NoProfile","-Command","Set-Clipboard -Value '"+text.replaceAll("'","''")+"'"])}
function getClipboard(){return run("powershell",["-NoProfile","-Command","[Console]::OutputEncoding=[System.Text.UTF8Encoding]::new(); [Console]::Write((Get-Clipboard -Raw))"],{trimOutput:false})}
const originalHostClipboard=getClipboard();
async function phase(target,ms=45000){
  const end=Date.now()+ms;
  while(Date.now()<end){
    if(instrumentation?.exitCode!==null)throw Error("Instrumentation exited before "+target);
    try{const r=JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/clipboard-report.json"));if(r.phase===target){console.log("PHASE "+target);return}}catch{}
    await sleep(400);
  }throw Error("Timeout waiting for "+target);
}
try {
  if(device("shell","getprop","sys.boot_completed")!=="1")throw Error("AVD is not ready");
  // A debugging endpoint is scoped to this explicitly launched test EXE.
  try{await fetch("http://127.0.0.1:"+port+"/json/list");throw Error("CDP port already occupied")}catch(e){if(e.message==="CDP port already occupied")throw e}
  process.env.WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS="--remote-debugging-port="+port+" --remote-allow-origins=*";
  run("python",["scripts/test-instance.py","start",...testArgs,"--exe",resolve(args.exe??resolve(root,"windows/src-tauri/target/release/linkos.exe"))]);instance=true;
  let pages;
  for(let n=0;n<50;n++){try{pages=await(await fetch("http://127.0.0.1:"+port+"/json/list")).json();if(pages.some(p=>p.type==="page"&&!p.url.includes("floating")))break}catch{}await sleep(200)}
  const page=pages.find(p=>p.type==="page"&&!p.url.includes("floating"));
  ws=new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((done,fail)=>{ws.onopen=done;ws.onerror=fail});
  ws.onmessage=e=>{const r=JSON.parse(e.data);const p=pending.get(r.id);if(!p)return;pending.delete(r.id);r.error?p.fail(Error(r.error.message)):p.done(r.result)};
  const qr=await invoke("pairing_qr",{name:"Clipboard Test PC"});
  // Test profiles persist across runs. Both protocol modes must be off during
  // the host-clipboard independence preflight, even after a prior failed test.
  const priorClipboard=await invoke("clipboard_status");
  if(priorClipboard.device)await invoke("clipboard_enable",{device:priorClipboard.device,enabled:false});
  await evaluate("(()=>{const d=document.createElement('div');d.id='test-qr';d.style='position:fixed;inset:0;background:white;z-index:99999;display:grid;place-items:center';d.innerHTML="+JSON.stringify(qr.svg)+";document.body.append(d);})()");
  await screenshot("qr.png");
  const decode="import sys;sys.path.insert(0,sys.argv[1]);from PIL import Image;import zxingcpp;r=zxingcpp.read_barcode(Image.open(sys.argv[2]));assert r;print(r.text)";
  const payload=run("python",["-c",decode,args["python-libs"],resolve(out,"qr.png")]);
  const decoded=JSON.parse(payload);
  if(!decoded.endpoint.startsWith("wss://127.0.0.1:"))throw Error("Expected isolated loopback endpoint");
  await evaluate("document.getElementById('test-qr').remove()");
  writeFileSync(resolve(out,"qr.json"),payload);
  device("shell","run-as","dev.linkos.app","mkdir","-p","files");
  device("push",resolve(out,"qr.json"),"/data/local/tmp/linkos-clipboard-qr.json");
  device("shell","run-as","dev.linkos.app","cp","/data/local/tmp/linkos-clipboard-qr.json","files/clipboard-qr.json");
  device("shell","rm","/data/local/tmp/linkos-clipboard-qr.json");
  unlinkSync(resolve(out,"qr.png"));unlinkSync(resolve(out,"qr.json"));
  device("shell","pm","grant","dev.linkos.app","android.permission.RECEIVE_SMS");
  instrumentation=spawn(adb,["-s",serial,"shell","am","instrument","-w","-r","-e","island",String(island),"-e","class","dev.linkos.app.clipboard.SharedClipboardDeviceTest","dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner"],{cwd:root,windowsHide:true});
  function log(s){logs+=s;writeFileSync(resolve(out,"instrumentation.txt"),logs)}
  instrumentation.stdout.on("data",log);instrumentation.stderr.on("data",log);
  await phase("paired");
  setClipboard("LinkOS host-only preflight");
  await phase("clipboard_independent");
  const session=await invoke("session_status");const phone=session.devices.find(d=>d.connected);
  if(!phone)throw Error("No authenticated phone");
  await invoke("clipboard_enable",{device:phone.device_id,enabled:true});
  await phase("await_pc");
  if(getClipboard()!=="phone clipboard 文本")throw Error("Phone copy was not applied to native Windows clipboard");
  setClipboard("desktop clipboard 文本");
  if(island){
    for(const [name,expected] of [
      ["await_island_no_tap","desktop clipboard 文本"],
      ["await_island_pc","island clipboard 文本"],
      ["await_island_drag","island clipboard 文本"],
      ["await_island_disabled","island clipboard 文本"]]){
      await phase(name);
      if(getClipboard()!==expected)throw Error("Unexpected Windows clipboard during "+name);
      device("shell","run-as","dev.linkos.app","touch","files/island-host-checked");
    }
  }
  await phase("await_sms");
  device("emu","sms","send","15555215554","Your verification code is 012345");
  await phase("await_disabled_sms");
  if(getClipboard()!=="012345")throw Error("OTP not received by native Windows clipboard");
  device("emu","sms","send","15555215554","Your verification code is 987654");
  await phase("await_disabled_pc");
  setClipboard("disabled desktop clipboard");
  await phase("passed");
  await new Promise(done=>instrumentation.exitCode===null?instrumentation.once("exit",done):done());
  writeFileSync(resolve(out,"instrumentation.txt"),logs);
  if(!logs.includes("OK (1 test)"))throw Error("Instrumentation failed; inspect local log");
  await evaluate("document.querySelector('.clipboard-settings-toggle').click()");
  await sleep(300); // Inspect the expanded panel after its 200ms transition.
  await screenshot("windows-wide.png");
  await command("Emulation.setDeviceMetricsOverride",{width:360,height:700,deviceScaleFactor:1,mobile:false});
  await screenshot("windows-narrow.png");
  await command("Emulation.clearDeviceMetricsOverride");
  writeFileSync(resolve(out,"result.json"),JSON.stringify({passed:true,serial,scope:["real TLS pairing","native bidirectional text clipboard",...(island?["external APK copy","tap to sync and release focus","duplicate chat and draft","drag and disabled gates"]:[]),"system SMS OTP","OTP off","clipboard off","native Windows UI preview"],ticket:args.ticket},null,2));
  console.log("PASS native bidirectional clipboard, SMS OTP, disable gates, UI capture");
}finally {
  if(instrumentation?.exitCode===null){
    await new Promise(done=>{instrumentation.once("exit",done);setTimeout(done,45000).unref()});
    if(instrumentation.exitCode===null){device("shell","am","force-stop","dev.linkos.app");await new Promise(done=>instrumentation.once("exit",done));}
  }
  try{device("shell","run-as","dev.linkos.app","rm","-f","files/clipboard-qr.json","files/clipboard-report.json","files/island-host-checked")}catch{}
  for(const name of ["qr.png","qr.json"]){try{unlinkSync(resolve(out,name))}catch{}}
  ws?.close();
  try{if(instance)run("python",["scripts/test-instance.py","stop",...testArgs]);}
  finally{setClipboard(originalHostClipboard);}
}
