// Actual packaged EXE + old APK on the explicitly reserved dedicated emulator.
import {spawnSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync} from 'node:fs';
import {resolve,dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
const root=resolve(dirname(fileURLToPath(import.meta.url)),'..');
const args=Object.fromEntries(process.argv.slice(2).reduce((r,v,i,a)=>{if(i%2===0)r.push([v.slice(2),a[i+1]]);return r},[]));
for(const key of ['ticket','owner','exe','old-apk','out'])if(!args[key])throw Error('Missing --'+key);
const serial='emulator-5582',port=9243,out=resolve(args.out),adb=resolve(process.env.LOCALAPPDATA,'Android/Sdk/platform-tools/adb.exe');
mkdirSync(out,{recursive:true});
function run(file,a){const r=spawnSync(file,a,{cwd:root,encoding:'utf8',windowsHide:true,timeout:240000});if(r.status!==0)throw Error(r.stderr||r.stdout||'Command failed');return r.stdout.trim();}
const device=(...a)=>run(adb,['-s',serial,...a]);
const queue=JSON.parse(run('python',['-B','.agents/skills/linkos-test-queue/scripts/reserve.py','status']));
const ticket=queue.tickets.find(t=>String(t.ticket)===args.ticket&&t.owner===args.owner);
if(!ticket?.ready||ticket.state!=='active'||resolve(ticket.worktree)!==root)throw Error('Active ticket for this worktree required');
if(queue.schema_version===2&&!ticket.resources.includes('global-exclusive'))throw Error('Reserve all required test resources');
const testArgs=['--lane','b','--ticket',args.ticket,'--owner',args.owner];
const pause=ms=>new Promise(r=>setTimeout(r,ms));
const fatal=message=>Object.assign(Error(message),{fatal:true});
async function wait(fn,name,ms=60000){const end=Date.now()+ms;while(Date.now()<end){try{const v=await fn();if(v)return v;}catch(e){if(e.fatal)throw e;}await pause(250);}throw Error('Timeout: '+name);}
async function client(page){
  const ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((done,fail)=>{ws.onopen=done;ws.onerror=fail;});
  let seq=0;const pending=new Map();ws.onmessage=e=>{const r=JSON.parse(e.data),p=pending.get(r.id);if(p){pending.delete(r.id);r.error?p.fail(Error(r.error.message)):p.done(r.result);}};
  const command=(method,params={})=>new Promise((done,fail)=>{const id=++seq;pending.set(id,{done,fail});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))fail(Error('CDP timeout'));},15000).unref();});
  async function evaluate(expression){const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});if(r.exceptionDetails)throw Error(r.exceptionDetails.exception?.description??r.exceptionDetails.text);return r.result.value;}
  const invoke=(name,a={})=>evaluate('window.__TAURI_INTERNALS__.invoke('+JSON.stringify(name)+','+JSON.stringify(a)+')');
  async function screenshot(name){const r=await command('Page.captureScreenshot',{format:'png',captureBeyondViewport:false,fromSurface:false});writeFileSync(resolve(out,name),Buffer.from(r.data,'base64'));}
  return {ws,command,evaluate,invoke,screenshot};
}
function metadata(){
  const text=device('shell','dumpsys','package','dev.linkos.app'),user=Number(device('shell','am','get-current-user'));
  const lines=text.split(/\r?\n/).map(s=>s.trim()),start=lines.findIndex(s=>s.startsWith(`User ${user}:`));
  if(start<0)throw Error('Current Android user metadata missing');
  const next=lines.slice(start+1).findIndex(s=>s.startsWith('User ')),section=lines.slice(start,next<0?lines.length:start+1+next);
  const value=(rows,key)=>rows.find(s=>s.startsWith(key+'='))?.slice(key.length+1);
  const record={user,versionCode:Number(value(lines,'versionCode')?.split(' ')[0]),versionName:value(lines,'versionName'),firstInstall:value(section,'firstInstallTime'),dataInode:lines[start].match(/\bceDataInode=(\d+)\b/)?.[1]};
  if(!record.versionCode||!record.versionName||!record.firstInstall||!record.dataInode||record.dataInode==='0'||!lines[start].split(/\s+/).includes('installed=true'))throw Error('Incomplete version/data metadata');
  return record;
}
const evidence={ticket:Number(args.ticket),serial,stage:'first phase USB update + actual desktop UI',scope:[]};
let instance=false,original=false,main;
const save=()=>writeFileSync(resolve(out,'result.json'),JSON.stringify(evidence,null,2));
try{
  if(device('shell','getprop','sys.boot_completed')!=='1')throw Error('Dedicated AVD not booted');
  const originalPath=device('shell','pm','path','dev.linkos.app').split(/\r?\n/).find(s=>s.startsWith('package:'))?.slice(8);if(!originalPath?.startsWith('/data/app/'))throw Error('Missing original AVD app');
  device('pull',originalPath,resolve(out,'original-avd.apk'));original=true;evidence.original=metadata();
  device('shell','am','force-stop','dev.linkos.app');
  const installed=device('install','-r','-d',resolve(args['old-apk']));if(!installed.includes('Success'))throw Error('Old fixture install failed');
  device('shell','run-as','dev.linkos.app','sh','-c',"'printf usb-update-fixture > files/phone-update-check'");
  const marker=()=>device('shell','run-as','dev.linkos.app','sha256sum','files/phone-update-check').split(' ')[0];
  const trust=()=>{try{return device('shell','run-as','dev.linkos.app','sha256sum','databases/linkos-trust.db').split(' ')[0];}catch{return null;}};
  evidence.before=metadata();evidence.markerBefore=marker();evidence.trustBefore=trust();if(evidence.before.versionCode!==1)throw Error('Fixture is not old APK/code1');
  try{await fetch('http://127.0.0.1:'+port+'/json/list');throw Error('CDP occupied');}catch(e){if(e.message==='CDP occupied')throw e;}
  process.env.LINKOS_UPDATE_TEST_SERIAL=serial;process.env.WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS=`--remote-debugging-port=${port} --remote-allow-origins=*`;
  run('python',['scripts/test-instance.py','start',...testArgs,'--exe',resolve(args.exe)]);instance=true;
  const page=await wait(async()=>((await(await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(p=>p.type==='page'&&!p.url.includes('floating'))),'main WebView');
  main=await client(page);await main.evaluate("if(document.querySelector('[data-view=settings]')){document.querySelector('[data-view=settings]').click();document.querySelector('#settings [data-open=phone-update]').click();}else{document.querySelector('[data-view=connection]').click();}");
  evidence.ready=await wait(async()=>{const s=await main.invoke('phone_update_status');if(s.phase==='failed'||s.phase==='unavailable')throw fatal(s.detail);return s.phase==='ready'?s:false;},'old APK detected and prepared',180000);
  if(metadata().versionCode!==1)throw Error('Preparation silently installed APK');
  await wait(()=>main.evaluate("!document.querySelector('#update-install').hidden"),'install action');
  await main.evaluate("document.querySelector('.phone-update').scrollIntoView({block:'center'})");await main.screenshot('windows-ready.png');
  await main.command('Emulation.setDeviceMetricsOverride',{width:720,height:760,deviceScaleFactor:1,mobile:false});await main.screenshot('windows-ready-720.png');
  if(!await main.evaluate("document.documentElement.scrollWidth<=innerWidth+1"))throw Error('Narrow UI horizontal overflow');
  evidence.scope.push('old APK detection; automatic verified USB transfer; no automatic installation; visible install action; 720px layout');
  await main.evaluate("document.querySelector('#update-install').click()");
  evidence.installed=await wait(async()=>{const s=await main.invoke('phone_update_status');if(s.phase==='failed')throw fatal(s.detail);return ['installed','latest'].includes(s.phase)&&s.current==='0.1.1'?s:false;},'explicit update completed',180000);
  evidence.after=metadata();evidence.markerAfter=marker();evidence.trustAfter=trust();
  if(evidence.after.versionCode!==2||evidence.after.user!==evidence.before.user||evidence.after.firstInstall!==evidence.before.firstInstall||evidence.after.dataInode!==evidence.before.dataInode||evidence.markerAfter!==evidence.markerBefore||evidence.trustAfter!==evidence.trustBefore)throw Error('Version/data/trust preservation failed');
  let rejected=false;try{await main.invoke('phone_update_install',{offer:evidence.ready.offer});}catch{rejected=true;}if(!rejected)throw Error('Stale install offer accepted');
  await main.invoke('phone_update_refresh');await wait(async()=>!(await main.invoke('phone_update_status')).offer,'same version cannot reinstall');
  await pause(1200);await main.screenshot('windows-installed.png');
  const launched=device('shell','am','start','-W','-n','dev.linkos.app/.MainActivity');if(!launched.includes('Status: ok'))throw Error('Updated phone did not launch');
  await pause(2500);const pid=device('shell','pidof','dev.linkos.app');if(!/^\d+( \d+)*$/.test(pid))throw Error('Updated app exited');
  evidence.appPid=pid;evidence.scope.push('real package replacement to code2; firstInstallTime/inode/marker/trust DB unchanged; stale offer rejected; same version no reinstall; new MainActivity started');
  evidence.passed=true;
}catch(e){evidence.passed=false;evidence.error=e.stack;throw e;}
finally{
  const failures=[];
  main?.ws.close();
  if(instance){try{run('python',['scripts/test-instance.py','stop',...testArgs]);evidence.instanceStopped=true;}catch(e){failures.push(e.stack);}}
  if(original){try{
      device('shell','am','force-stop','dev.linkos.app');
      const restored=device('install','-r','-d',resolve(out,'original-avd.apk'));if(!restored.includes('Success'))throw Error('Original AVD APK restore failed');
      device('shell','run-as','dev.linkos.app','rm','-f','files/phone-update-check');evidence.restored=metadata();
      if(evidence.restored.versionCode!==evidence.original.versionCode||evidence.restored.user!==evidence.original.user||evidence.restored.firstInstall!==evidence.original.firstInstall||evidence.restored.dataInode!==evidence.original.dataInode)throw Error('AVD restoration metadata changed');
      evidence.originalRestored=true;
    }catch(e){failures.push(e.stack);}}
  if(failures.length){evidence.cleanupErrors=failures;evidence.passed=false;}
  save();
  if(failures.length)throw Error('Cleanup incomplete: '+failures.join('\n'));
}
