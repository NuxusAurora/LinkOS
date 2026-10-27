// First-stage isolated EXE/page, real Chromium Web Audio and rendered PCM verification.
import {spawn,spawnSync} from 'node:child_process';
import {readFileSync,writeFileSync,mkdirSync,existsSync} from 'node:fs';
import {resolve,join,dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
import assert from 'node:assert/strict';
const root=resolve(dirname(fileURLToPath(import.meta.url)),'..');
const args=Object.fromEntries(process.argv.slice(2).reduce((out,s,i,a)=>{if(i%2===0)out.push([s.slice(2),a[i+1]]);return out;},[]));
for(const key of ['ticket','owner','output','exe'])assert.ok(args[key],`--${key} required`);
const q=spawnSync('py',['-3','-B','.agents/skills/linkos-test-queue/scripts/reserve.py','poll','--ticket',args.ticket,'--owner',args.owner],{cwd:root,encoding:'utf8',windowsHide:true});
assert.equal(q.status,0);assert.equal(JSON.parse(q.stdout).ready,true);
const output=resolve(args.output);mkdirSync(output,{recursive:true});
const edge=join(process.env['ProgramFiles(x86)'],'Microsoft/Edge/Application/msedge.exe');assert.ok(existsSync(edge));
const exe=spawn(resolve(args.exe),['--stdio-game-v1'],{cwd:root,windowsHide:true,stdio:['pipe','pipe','pipe']});
let browser,ws;const errors=[];let command;
const delay=ms=>new Promise(ok=>setTimeout(ok,ms));
try{
  const ready=await new Promise((ok,no)=>{let text='';exe.stdout.on('data',d=>{text+=d;const row=text.split('\n').find(s=>s.includes('"phase":"ready"'));if(row)ok(JSON.parse(row));});exe.once('error',no);setTimeout(()=>no(Error('EXE ready timeout')),15000).unref();});
  const url=`http://127.0.0.1:${ready.port}/#${ready.key}`;
  browser=spawn(edge,['--headless=new','--remote-debugging-port=0',`--user-data-dir=${join(output,'edge-profile')}`,'--no-first-run','--no-default-browser-check','--window-size=1280,900',url],{windowsHide:true,stdio:'ignore'});
  let port;for(let n=0;n<100;n++){const p=join(output,'edge-profile/DevToolsActivePort');if(existsSync(p)){port=readFileSync(p,'utf8').split('\n')[0];break;}await delay(100);}assert.ok(port,'Edge did not start');
  let page;for(let n=0;n<100;n++){const pages=await(await fetch(`http://127.0.0.1:${port}/json/list`)).json();page=pages.find(p=>p.type==='page'&&p.url.startsWith(`http://127.0.0.1:${ready.port}/`));if(page)break;await delay(100);}assert.ok(page);
  ws=new WebSocket(page.webSocketDebuggerUrl);await new Promise((ok,no)=>{ws.onopen=ok;ws.onerror=no;});let seq=0;const pending=new Map();
  ws.onmessage=e=>{const r=JSON.parse(e.data);if(r.method==='Runtime.exceptionThrown')errors.push(r.params.exceptionDetails.text);const p=pending.get(r.id);if(!p)return;pending.delete(r.id);r.error?p.no(Error(r.error.message)):p.ok(r.result);};
  command=(method,params={})=>new Promise((ok,no)=>{const id=++seq;pending.set(id,{ok,no});ws.send(JSON.stringify({id,method,params}));setTimeout(()=>{if(pending.delete(id))no(Error('CDP timeout'));},15000).unref();});
  const evaluate=async expression=>{const r=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});assert.ok(!r.exceptionDetails,JSON.stringify(r.exceptionDetails));return r.result.value;};
  await command('Runtime.enable');
  for(let n=0;n<100;n++){if(await evaluate('typeof document.querySelector("#add-bot")?.onclick==="function"'))break;await delay(100);}
  assert.equal(await evaluate('typeof document.querySelector("#add-bot")?.onclick'),'function','game module did not initialize');
  if(args.black==='yes')await evaluate(`window.__bulletPaint={fills:[],trails:[]};const p=CanvasRenderingContext2D.prototype;for(const name of ['beginPath','arc','fill','moveTo','stroke']){const original=p[name];p[name]=function(...a){if(name==='beginPath'){this.__arc=null;this.__move=null;}if(name==='arc')this.__arc={x:a[0],y:a[1],r:a[2]};if(name==='moveTo')this.__move={x:a[0],y:a[1]};if(name==='fill'&&this.__arc?.r===3)this.__bullet={...this.__arc,color:this.fillStyle};if(name==='stroke'&&this.__bullet&&this.__move?.x===this.__bullet.x&&this.__move?.y===this.__bullet.y){window.__bulletPaint.fills.push(this.__bullet.color);window.__bulletPaint.trails.push(this.strokeStyle);this.__bullet=null;}return original.apply(this,a);};}`);
  await evaluate(`window.__audio={starts:0,rms:0};const original=AudioBufferSourceNode.prototype.start;AudioBufferSourceNode.prototype.start=function(...a){window.__audio.starts++;const pcm=this.buffer?.getChannelData(0);if(pcm)window.__audio.rms=Math.sqrt(pcm.reduce((s,x)=>s+x*x,0)/pcm.length);return original.apply(this,a);};`);
  async function click(selector){const p=await evaluate(`(()=>{const r=document.querySelector(${JSON.stringify(selector)}).getBoundingClientRect();return{x:r.x+r.width/2,y:r.y+r.height/2}})()`);await command('Input.dispatchMouseEvent',{type:'mousePressed',button:'left',clickCount:1,...p});await command('Input.dispatchMouseEvent',{type:'mouseReleased',button:'left',clickCount:1,...p});}
  // Deterministic lobby setup through the real button handler; start/mute remain native
  // trusted mouse gestures to exercise Chromium's autoplay policy.
  await evaluate('document.querySelector("#add-bot").click();document.querySelector("#add-bot").click()');
  assert.equal(await evaluate('document.querySelectorAll("#seats select").length'),2);await delay(250);await click('#start');
  for(let n=0;n<100;n++){if(await evaluate('window.__audio.starts>1'))break;await delay(100);}
  const actual=await evaluate('({...window.__audio,status:document.querySelector("#status").textContent,players:document.querySelector("#players").textContent,hidden:document.hidden,sound:document.querySelector("#sound").textContent})');assert.ok(actual.starts>1&&actual.rms>.005,JSON.stringify(actual));
  await click('#sound');assert.equal(await evaluate('document.querySelector("#sound").textContent'),'音效 关');
  const before=await evaluate('window.__audio.starts');await delay(300);assert.equal(await evaluate('window.__audio.starts'),before);
  // Offline rendering starts only after the sources have been scheduled. The adapter exposes
  // a running control state while delegating every buffer/source/panner operation to real Web Audio.
  const render=await evaluate(`(async()=>{const {GameSound,SOUND_KINDS}=await import('/sound.mjs');const rows=[];for(const kind of SOUND_KINDS){const c=new OfflineAudioContext(2,22050*5,22050);const sound=new GameSound();sound.context={state:'running',decodeAudioData:(...a)=>c.decodeAudioData(...a),createBufferSource:(...a)=>c.createBufferSource(...a),createStereoPanner:(...a)=>c.createStereoPanner(...a)};await sound.load();sound.output=c.destination;sound.play([{kind,x:800}]);const buffer=await c.startRendering();const pcm=buffer.getChannelData(0);const rms=Math.sqrt(pcm.reduce((s,n)=>s+n*n,0)/pcm.length);if(!(rms>.001))throw Error(kind+' silent '+rms);rows.push({kind,rms,duration:sound.buffers.get(kind).duration});sound.stop();}return rows;})()`);
  assert.equal(render.length,14);
  if(args.arena==='yes'){
    await click('#lobby');await delay(100);
    assert.equal(await evaluate('document.querySelector("#map-select").options.length'),10);
    await evaluate('document.querySelector("#add-bot").click();document.querySelector("#add-bot").click()');
    assert.equal(await evaluate('document.querySelectorAll("#seats select").length'),4);
    const maps=[];
    for(let index=0;index<10;index++){
      const label=await evaluate(`(()=>{const s=document.querySelector('#map-select');s.value='${index}';s.dispatchEvent(new Event('change'));return s.selectedOptions[0].textContent;})()`);
      await delay(100);await click('#start');await delay(300);
      const state=await evaluate('({playing:!document.querySelector("#arena").hidden,players:document.querySelector("#players").children.length,map:document.querySelector("#map").textContent,text:document.querySelector("#players").textContent})');
      assert.equal(state.playing,true);assert.equal(state.players,4);assert.ok(state.map.includes(label));assert.ok(state.text.includes('命'));
      maps.push({label,...state});
      if(index===0||index===9){const shot=await command('Page.captureScreenshot',{format:'png'});writeFileSync(join(output,`arena-map-${index}.png`),Buffer.from(shot.data,'base64'));}
      if(index!==9){await click('#lobby');await delay(100);assert.equal(await evaluate('document.querySelector("#room-page").hidden'),false);}
    }
    const weapons=await evaluate("import('/weapons.mjs').then(m=>Object.keys(m.WEAPONS).length)");assert.equal(weapons,21);
    writeFileSync(join(output,'arena-result.json'),JSON.stringify({maps,weapons},null,2));
  }
  if(args.black==='yes'){
    for(let n=0;n<100;n++){if(await evaluate('window.__bulletPaint.trails.length>0'))break;await delay(100);}
    const paint=await evaluate('window.__bulletPaint');assert.ok(paint.fills.length>0&&paint.trails.length>0,'no live bullets rendered');assert.ok([...paint.fills,...paint.trails].every(c=>c==='#000000'),'bullet or trail was not black');writeFileSync(join(output,'bullet-paint.json'),JSON.stringify(paint));
    const shot=await command('Page.captureScreenshot',{format:'png'});writeFileSync(join(output,'black-bullets.png'),Buffer.from(shot.data,'base64'));
  }
  for(const width of [1280,800]){await command('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:false});await delay(200);assert.ok(await evaluate('document.documentElement.scrollWidth<=innerWidth'),'horizontal overflow');const shot=await command('Page.captureScreenshot',{format:'png'});writeFileSync(join(output,`sky-sound-${width}.png`),Buffer.from(shot.data,'base64'));}
  assert.deepEqual(errors,[]);writeFileSync(join(output,'sound-result.json'),JSON.stringify({actual,render,errors},null,2));
  console.log(`PASS: actual EXE route/page, trusted start -> ${actual.starts} real AudioBufferSource starts; mute stops playback; 14 OfflineAudioContext effects contain PCM; 1280/800 layout and no JS errors`);
}finally{
  ws?.close();exe.stdin.end();await Promise.race([new Promise(ok=>exe.once('exit',ok)),delay(2000)]);if(exe.exitCode===null)exe.kill();
  if(browser&&browser.exitCode===null){spawnSync('taskkill',['/PID',String(browser.pid),'/T','/F'],{windowsHide:true,stdio:'ignore'});}
}
