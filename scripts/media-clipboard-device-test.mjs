// Actual EXE + API36/native clipboard integration, under one global FIFO ticket.
import {spawn,spawnSync} from "node:child_process";
import {mkdirSync,readFileSync,writeFileSync,unlinkSync,existsSync} from "node:fs";
import {resolve,dirname,join} from "node:path";
import {fileURLToPath} from "node:url";
import {createHash} from "node:crypto";
const root=resolve(dirname(fileURLToPath(import.meta.url)),"..");
const args=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r},[]));
if(!args.ticket||!args.owner||!args.exe)throw Error("--ticket --owner --exe required; optional --python --ffmpeg");
const out=join(root,".builds/media-clipboard-20261020/device");mkdirSync(out,{recursive:true});
const py=args.python??"py",pyPrefix=args.python?[]:["-3"];
function run(file,a,options={}){const r=spawnSync(file,a,{cwd:root,encoding:"utf8",windowsHide:true,...options});if(r.status!==0)throw Error(r.stderr||r.stdout||"Command failed: "+file);return r.stdout.trim();}
const python=(...a)=>run(py,[...pyPrefix,...a]);
const queue=JSON.parse(python("-B",".agents/skills/linkos-test-queue/scripts/reserve.py","status"));
const ticket=queue.tickets.find(t=>String(t.ticket)===args.ticket&&t.owner===args.owner);
if(!ticket?.ready||resolve(ticket.worktree)!==root||!ticket.resources?.includes("global-exclusive")&&queue.schema_version===2)throw Error("Active global ticket for this worktree required");
const serial="emulator-5580",adb=join(process.env.LOCALAPPDATA,"Android/Sdk/platform-tools/adb.exe");
const device=(...a)=>run(adb,["-s",serial,...a]);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const instanceId="media-clip-"+Date.now();
const profile=join(process.env.LOCALAPPDATA,"LinkOS/TestInstances",instanceId),fixtures=join(profile,"fixtures");mkdirSync(fixtures,{recursive:true});
writeFileSync(join(out,"instance.json"),JSON.stringify({instance:instanceId,profile}));
const tag="media-test-"+Date.now();
const png=join(fixtures,tag+".png"),video=join(fixtures,tag+".mp4"),file=join(fixtures,tag+".txt"),bad=join(fixtures,tag+"-bad.png");
const manifest={image_name:tag+".png",video_name:tag+".mp4",file_name:tag+".txt",bad_name:tag+"-bad.png"};
const hash=path=>createHash("sha256").update(readFileSync(path)).digest("hex");
function push(path,name){const tmp="/data/local/tmp/"+tag+"-"+name;device("push",path,tmp);device("shell","run-as","dev.linkos.app","cp",tmp,"files/"+name);device("shell","rm",tmp);}
function ack(value){const path=join(out,"ack.txt");writeFileSync(path,value);push(path,"media-host-ack");}
function native(action,path,text){return JSON.parse(python("scripts/media-clipboard-native.py",action,"--ticket",args.ticket,"--owner",args.owner,"--instance",instanceId,...path?["--path",path]:[],...text?["--text",text]:[]));}
function api(method,path,body){return JSON.parse(python("scripts/desktop-api.py","--state-dir",join(profile,"state"),"--method",method,"--path",path,...body?["--json",JSON.stringify(body)]:[]));}
let ws,instance=false,instrumentation,sequence=0,logs="",backed=false;
const pending=new Map();
function command(method,params={}){return new Promise((done,fail)=>{const id=++sequence;pending.set(id,{done,fail});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))fail(Error("CDP timeout"));},15000).unref();});}
async function evaluate(expression){const r=await command("Runtime.evaluate",{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error("Test page evaluation failed");return r.result.value;}
async function invoke(name,args={}){return evaluate("window.__TAURI_INTERNALS__.invoke("+JSON.stringify(name)+","+JSON.stringify(args)+")");}
async function phase(value,ms=60000){const deadline=Date.now()+ms;while(Date.now()<deadline){try{const r=JSON.parse(device("shell","run-as","dev.linkos.app","cat","files/media-report.json"));if(r.phase===value){console.log("PHASE "+value);return r;}}catch{}if(instrumentation&&instrumentation.exitCode!==null)throw Error("Instrumentation exited before "+value);await sleep(250);}throw Error("Timeout waiting for "+value);}
async function waitTask(deviceId,path,expected="completed"){
  const previous=api("GET","/v1/files").tasks.filter(t=>t.device_id===deviceId).at(-1)?.id;
  api("POST","/v1/files/save-to-phone",{device:deviceId,path});
  const end=Date.now()+45000;while(Date.now()<end){const current=api("GET","/v1/files").tasks.find(t=>t.device_id===deviceId&&t.id!==previous);
    if(current&&!['preparing','waiting','offered','transferring','verifying'].includes(current.phase)){if(current.phase!==expected)throw Error("Save task ended "+current.phase+": "+current.detail);return current;}
    await sleep(200);
  }throw Error("Save-to-phone task timed out");
}
try{
  if(device("shell","getprop","sys.boot_completed")!=="1")throw Error("AVD must already be ready under this ticket");
  run(args.ffmpeg??"ffmpeg",["-hide_banner","-loglevel","error","-f","lavfi","-i","color=c=blue:s=32x24:d=1","-frames:v","1",png]);
  run(args.ffmpeg??"ffmpeg",["-hide_banner","-loglevel","error","-f","lavfi","-i","color=c=red:s=32x24:r=10:d=1","-c:v","libx264","-pix_fmt","yuv420p","-movflags","+faststart",video]);
  writeFileSync(file,"LinkOS explicit file save\n");writeFileSync(bad,"corrupt image fixture");manifest.image_hash=hash(png);manifest.video_hash=hash(video);
  const manifestPath=join(out,"fixtures.json");writeFileSync(manifestPath,JSON.stringify(manifest));
  const backup=join(out,"clipboard-backup.json");native("backup",backup);backed=true;
  try{await fetch("http://127.0.0.1:9237/json/list");throw Error("CDP 9237 is occupied");}catch(e){if(e.message==="CDP 9237 is occupied")throw e;}
  process.env.WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS="--remote-debugging-port=9237 --remote-allow-origins=*";
  python("scripts/test-instance.py","start","--lane","a","--instance",instanceId,"--ticket",args.ticket,"--owner",args.owner,"--exe",resolve(args.exe));instance=true;
  let pages;for(let n=0;n<60;n++){try{pages=await(await fetch("http://127.0.0.1:9237/json/list")).json();if(pages.some(p=>p.type==='page'&&!p.url.includes('floating')))break;}catch{}await sleep(200);}
  const page=pages.find(p=>p.type==='page'&&!p.url.includes('floating'));ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((done,fail)=>{ws.onopen=done;ws.onerror=fail;});
  ws.onmessage=e=>{const r=JSON.parse(e.data),p=pending.get(r.id);if(!p)return;pending.delete(r.id);r.error?p.fail(Error(r.error.message)):p.done(r.result);};
  const old=api("GET","/v1/clipboard");if(old.device)api("PUT","/v1/clipboard/configuration",{device:old.device,enabled:false});
  const qr=await invoke("pairing_qr",{name:"Media Clipboard Test"});
  await evaluate("(()=>{const d=document.createElement('div');d.id='test-qr';d.style='position:fixed;inset:0;background:white;z-index:99999;display:grid;place-items:center';d.innerHTML="+JSON.stringify(qr.svg)+";document.body.append(d);})()");
  const screenshot=await command("Page.captureScreenshot",{format:"png",captureBeyondViewport:false});const qrPath=join(out,"qr.png");writeFileSync(qrPath,Buffer.from(screenshot.data,"base64"));
  push(qrPath,"media-qr.png");unlinkSync(qrPath);await evaluate("document.getElementById('test-qr').remove()");
  push(manifestPath,"media-fixtures.json");push(video,"media-source.mp4");device("shell","run-as","dev.linkos.app","rm","-f","files/media-report.json","files/media-host-ack");
  instrumentation=spawn(adb,["-s",serial,"shell","am","instrument","-w","-r","-e","class","dev.linkos.app.clipboard.MediaClipboardDeviceTest","dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner"],{cwd:root,windowsHide:true});
  const log=b=>{logs+=b;writeFileSync(join(out,"instrumentation.txt"),logs);};instrumentation.stdout.on('data',log);instrumentation.stderr.on('data',log);
  await phase("paired");native("copy-text");await phase("clipboard_independent");
  const phone=api("GET","/v1/status").devices.find(d=>d.connected);if(!phone)throw Error("No authenticated phone");api("PUT","/v1/clipboard/configuration",{device:phone.device_id,enabled:true});
  await phase("await_image");native("copy-png",png);await phase("await_video");native("copy-file",video);
  const imageReport=await phase("phone_image");let state=native("status");if(state.sha256!==imageReport.hash||state.dib_width!==9||Math.abs(state.dib_height)!==7)throw Error("Native Windows image paste formats/hash mismatch");ack("image");
  const videoReport=await phase("phone_video");state=native("status");if(state.sha256!==videoReport.hash)throw Error("Native Windows video file clipboard mismatch");ack("video");
  await phase("await_save");for(const path of [png,video,file])await waitTask(phone.device_id,path);
  await phase("await_bad_save");await waitTask(phone.device_id,bad,"failed");ack("bad");
  await phase("await_disabled");native("copy-png",png);ack("disabled");await phase("passed");
  await new Promise((done,fail)=>{if(instrumentation.exitCode!==null)return instrumentation.exitCode===0?done():fail(Error("Instrumentation failed"));instrumentation.once('exit',code=>code===0?done():fail(Error("Instrumentation failed")));});
  if(!/OK \(1 test\)/.test(logs)||/FAILURES|INSTRUMENTATION_FAILED/.test(logs))throw Error("JUnit did not pass");
  const finalShot=await command("Page.captureScreenshot",{format:"png",captureBeyondViewport:false});writeFileSync(join(out,"desktop.png"),Buffer.from(finalShot.data,"base64"));
  device("shell","screencap","-p","/data/local/tmp/"+tag+".png");device("pull","/data/local/tmp/"+tag+".png",join(out,"phone.png"));device("shell","rm","/data/local/tmp/"+tag+".png");
  writeFileSync(join(out,"summary.json"),JSON.stringify({passed:true,image_hash:manifest.image_hash,video_hash:manifest.video_hash,phone_image_hash:imageReport.hash,phone_video_hash:videoReport.hash,scope:"Actual EXE/pinnedTLS/API36/native formats and independent URI paste; actual desktop OLE drag and physical apps remain pending"},null,2));console.log("MEDIA INTEGRATION PASSED");
}finally{
  ws?.close();
  if(instrumentation&&instrumentation.exitCode===null){device("shell","am","force-stop","dev.linkos.app");await new Promise(done=>{instrumentation.once('exit',done);setTimeout(done,5000).unref();});}
  if(instance)python("scripts/test-instance.py","stop","--lane","a","--instance",instanceId,"--ticket",args.ticket,"--owner",args.owner);
  if(backed){native("restore",join(out,"clipboard-backup.json"));unlinkSync(join(out,"clipboard-backup.json"));}
  for(const path of [png,video,file,bad])if(existsSync(path))unlinkSync(path);
  device("shell","run-as","dev.linkos.app","rm","-f","files/media-qr.png","files/media-fixtures.json","files/media-source.mp4","files/media-host-ack","files/media-report.json");
}
