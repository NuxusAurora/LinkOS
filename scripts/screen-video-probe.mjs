// Step 1 only: actual MediaProjection/AVC -> bounded localhost probe -> CDP -> real Tauri WebCodecs.
// This deliberately does not implement the production authenticated media contract.
import {spawnSync} from 'node:child_process';
import {createServer} from 'node:net';
import {randomBytes,createHash} from 'node:crypto';
import {readFileSync,writeFileSync,mkdirSync} from 'node:fs';
import {resolve,dirname} from 'node:path';
import {fileURLToPath} from 'node:url';
import {PacketReader,configuration,nalUnits} from './lib/screen-video-probe.mjs';
import {installVideoProbe} from './lib/screen-video-webcodecs.mjs';

const root=resolve(dirname(fileURLToPath(import.meta.url)),'..');
const args=Object.fromEntries(process.argv.slice(2).reduce((rows,key,index,all)=>{if(index%2===0)rows.push([key.slice(2),all[index+1]]);return rows;},[]));
if(!args.ticket || !args.owner || !args.exe || !args.out)throw Error('--ticket --owner --exe --out required');
const seconds=Number(args.seconds??20);
if(!Number.isInteger(seconds)||seconds<8||seconds>660)throw Error('Invalid --seconds');
const serial='emulator-5582',cdpPort=9241,out=resolve(args.out);
const adb=resolve(process.env.LOCALAPPDATA,'Android/Sdk/platform-tools/adb.exe');
const token=randomBytes(32).toString('hex');
mkdirSync(out,{recursive:true});
const run=(file,params)=> {
  const result=spawnSync(file,params,{cwd:root,windowsHide:true,encoding:'utf8',timeout:60000});
  if(result.status!==0)throw Error(result.stderr||result.stdout||String(result.error));
  return result.stdout.trim();
};
const device=(...params)=>run(adb,['-s',serial,...params]);
const sleep=ms=>new Promise(done=>setTimeout(done,ms));
const queue=JSON.parse(run('python',['-B','.agents/skills/linkos-test-queue/scripts/reserve.py','status']));
const ticket=queue.tickets.find(row=>String(row.ticket)===args.ticket && row.owner===args.owner);
if(!ticket?.ready || resolve(ticket.worktree)!==root || (queue.schema_version===2&&!ticket.resources.includes('global-exclusive')))throw Error('Active global-exclusive ticket for this worktree required');
if(device('get-state')!=='device' || device('shell','getprop','sys.boot_completed')!=='1' || device('shell','getprop','ro.kernel.qemu')!=='1')throw Error('Dedicated B AVD is not ready');
const leaseArgs=['--lane','b','--ticket',args.ticket,'--owner',args.owner];
const result={ticket:Number(args.ticket),serial,step:1,transport:'test-only ADB reverse TCP + CDP; production WSS not exercised',
  started:new Date().toISOString(),head:run('git',['rev-parse','HEAD']),exeSha256:createHash('sha256').update(readFileSync(args.exe)).digest('hex'),
  configs:[],host:{received:0,bytes:0,maxIpcQueue:0,maxAccessUnit:0},samples:[],errors:[],passed:false};
let leaseAttempted=false,websocket,receiver,reversePort,bridge,configured,lastPts=-1,authenticated=false,connectionSeen=false;
let chain=Promise.resolve(),queued=0,terminal=false,pc;
const server=createServer();
const clients=new Set();
function fail(error) { if(result.errors.length<8)result.errors.push(String(error));terminal=true; }
async function wait(fn,label,timeout=45000) {
  const until=performance.now()+timeout;
  while(performance.now()<until) { const value=await fn();if(value)return value;if(result.errors.length)throw Error(result.errors[0]);await sleep(200); }
  throw Error('Timeout: '+label);
}
async function cdp(page) {
  websocket=new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((done,reject)=>{websocket.onopen=done;websocket.onerror=reject;});
  const pending=new Map();let sequence=0;
  websocket.onmessage=event=>{const data=JSON.parse(event.data);const request=pending.get(data.id);if(!request)return;pending.delete(data.id);data.error?request.reject(Error(data.error.message)):request.done(data.result);};
  websocket.onclose=()=>{for(const request of pending.values())request.reject(Error('CDP closed'));pending.clear();};
  async function command(method,params={}) {
    return new Promise((done,reject)=> {const id=++sequence;pending.set(id,{done,reject});websocket.send(JSON.stringify({id,method,params}));
      setTimeout(()=>{if(pending.delete(id))reject(Error('CDP timeout: '+method));},15000).unref();});
  }
  async function evaluate(expression) {
    const response=await command('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});
    if(response.exceptionDetails)throw Error(response.exceptionDetails.exception?.description??response.exceptionDetails.text);
    return response.result.value;
  }
  async function screenshot(name) {const response=await command('Page.captureScreenshot',{format:'png'});writeFileSync(resolve(out,name),Buffer.from(response.data,'base64'));}
  return {evaluate,screenshot};
}
async function pages() { return await(await fetch(`http://127.0.0.1:${cdpPort}/json/list`,{signal:AbortSignal.timeout(3000)})).json(); }
function launch() {
  device('shell','am','start','-W','-n','dev.linkos.app.test/dev.linkos.app.screen.VideoProbeActivity',
    '--ei','port',String(reversePort),'--es','token',token,'--ei','seconds',String(seconds));
}
async function consent(accept) {
  await wait(async()=> {
    device('shell','uiautomator','dump','/data/local/tmp/linkos-video-probe-ui.xml');
    const xml=device('shell','cat','/data/local/tmp/linkos-video-probe-ui.xml');
    const rows=xml.match(/<node\b[^>]*>/g)??[];
    const pattern=accept?/^(Start now|Start|Share screen|Share|Allow)$/i:/^(Cancel|Deny|Don't allow)$/i;
    const row=rows.find(node=>pattern.test(node.match(/text="([^"]*)"/)?.[1]??'') && node.includes('enabled="true"'));
    if(!row)return false;
    const bounds=row.match(/bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"/);
    if(!bounds)return false;
    device('shell','input','tap',String(Math.round((Number(bounds[1])+Number(bounds[3]))/2)),String(Math.round((Number(bounds[2])+Number(bounds[4]))/2)));
    return true;
  },accept?'real system permission approval':'real system permission denial',15000);
}
async function packet(row) {
  if(row.type===0 && row.value.type==='hello') {
    if(authenticated || row.value.token!==token)throw Error('Invalid temporary probe token');
    authenticated=true;return;
  }
  if(!authenticated)throw Error('Media before temporary probe handshake');
  if(row.type===0) {
    const next=configuration(row.value);
    if(next.generation!==(configured?.generation??0)+1)throw Error('Invalid codec generation');
    configured=next;lastPts=-1;
    result.configs.push({...row.value,codec:next.codec});
    await pc.evaluate(`window.__videoProbe.configure(${JSON.stringify({codec:next.codec,codedWidth:next.codedWidth,codedHeight:next.codedHeight,generation:next.generation})})`);
  } else if(row.type===1) {
    if(!configured || row.pts<=lastPts)throw Error('Media config/order violation');
    if(row.flags===1 && !nalUnits(row.data).some(nal=>nal.type===5))throw Error('Key frame missing IDR');
    lastPts=row.pts;
    const data=row.flags===1?Buffer.concat([configured.csd,row.data]):row.data;
    result.host.received++;result.host.bytes+=row.data.length;result.host.maxAccessUnit=Math.max(result.host.maxAccessUnit,row.data.length);
    await pc.evaluate(`window.__videoProbe.feed(${row.flags},${row.pts},${JSON.stringify([...data])})`);
  } else if(row.type===2) { result.android=row.value;terminal=true; }
  else throw Error('Android encoder: '+row.value.error);
}
server.on('connection',socket=> {
  if(receiver) {socket.destroy();return;}
  receiver=socket;clients.add(socket);connectionSeen=true;
  const parser=new PacketReader();let timeout=setTimeout(()=>{if(!authenticated)socket.destroy(Error('Probe handshake timeout'));},5000);timeout.unref();
  socket.setTimeout(15000,()=>socket.destroy(Error('Probe partial/stream timeout')));
  socket.on('data',data=> {
    try {
      for(const row of parser.push(data)) {
        if(++queued>16)throw Error('Probe IPC queue exceeds budget');
        result.host.maxIpcQueue=Math.max(result.host.maxIpcQueue,queued);
        chain=chain.then(()=>packet(row)).catch(error=>{fail(error);socket.destroy();}).finally(()=>queued--);
      }
    } catch(error) { fail(error);socket.destroy(); }
  });
  socket.on('error',fail);
  socket.on('end',()=>{try{parser.end();}catch(error){fail(error);}});
  socket.on('close',()=>{clearTimeout(timeout);clients.delete(socket);});
});
try {
  try {await pages();throw Error('CDP port is already in use');} catch(error) {if(error.message==='CDP port is already in use')throw error;}
  process.env.WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS=`--remote-debugging-port=${cdpPort} --remote-allow-origins=*`;
  leaseAttempted=true;run('python',['scripts/test-instance.py','start',...leaseArgs,'--exe',resolve(args.exe)]);
  pc=await cdp(await wait(async()=>(await pages()).find(page=>page.type==='page'&&!page.url.includes('floating')),'leased real Tauri WebView'));
  result.webview=await pc.evaluate(`(${installVideoProbe.toString()})()`);
  if(!result.webview.secureContext || !result.webview.videoDecoder)throw Error('WebCodecs missing/unsafe context');
  await new Promise((done,reject)=>{server.once('error',reject);server.listen(0,'127.0.0.1',done);});
  reversePort=server.address().port;
  device('reverse','--no-rebind',`tcp:${reversePort}`,`tcp:${reversePort}`);bridge=true;
  launch();await consent(false);await sleep(1000);
  if(connectionSeen)throw Error('Denied capture unexpectedly opened a media connection');
  result.denial=true;
  launch();await consent(true);
  await wait(async()=> (await pc.evaluate('window.__videoProbe.snapshot()')).drawn>=10,'actual decoded AVC drawn',20000);
  await sleep(1500);
  const start=await pc.evaluate('window.__videoProbe.snapshot()'),receiveStart=result.host.received,at=performance.now();
  await sleep(Math.min(6000,(seconds-4)*1000));
  const end=await pc.evaluate('window.__videoProbe.snapshot()'),receiveSeconds=(performance.now()-at)/1000;
  result.samples.push({seconds:(end.at-start.at)/1000,receivedFps:(result.host.received-receiveStart)/receiveSeconds,
    decodedFps:(end.decoded-start.decoded)/((end.at-start.at)/1000),drawnFps:(end.drawn-start.drawn)/((end.at-start.at)/1000),
    differentFps:(end.different-start.different)/((end.at-start.at)/1000)});
  await pc.screenshot('webview-avc-motion.png');
  await wait(()=>terminal,'encoder duration/stop',seconds*1000+10000);await chain;await sleep(300);
  result.decoder=await pc.evaluate('window.__videoProbe.snapshot()');
  if(result.errors.length || result.decoder.errors.length || !result.android || result.android.reason!=='duration'
    || result.decoder.different<20 || result.decoder.decoded<20 || result.configs.length<1)throw Error('Capability playback/cleanup did not pass');
  const latencies=[...result.decoder.latencyMs].sort((a,b)=>a-b);
  result.decoder.receiveToDrawMs={p50:latencies[Math.floor(latencies.length*0.5)]??null,p95:latencies[Math.floor(latencies.length*0.95)]??null};
  delete result.decoder.latencyMs;
  result.stop=await pc.evaluate('window.__videoProbe.stop()');
  if(result.stop.decoderState!=='closed'||result.stop.pending!==0)throw Error('Decoder resources not released');
  const services=device('shell','dumpsys','activity','services','dev.linkos.app.test');
  if(services.includes('VideoProbeService'))throw Error('MediaProjection service still active after duration');
  result.serviceStopped=true;result.passed=true;
  console.log(JSON.stringify({passed:true,encoder:result.configs[0].encoder,hardwareAccelerated:result.configs[0].hardwareAccelerated,samples:result.samples,decoder:result.stop}));
} catch(error) {
  fail(error);process.exitCode=1;console.error(String(error));
} finally {
  if(pc) { try {await pc.evaluate('window.__videoProbe?.stop()');}catch{} }
  try {device('shell','am','force-stop','dev.linkos.app.test');device('shell','rm','-f','/data/local/tmp/linkos-video-probe-ui.xml');}catch(error){result.cleanupError=String(error);process.exitCode=1;}
  if(bridge) {try{device('reverse','--remove',`tcp:${reversePort}`);}catch(error){result.cleanupError=String(error);process.exitCode=1;}}
  for(const socket of clients)socket.destroy();
  if(server.listening)await new Promise(done=>server.close(done));
  if(websocket)websocket.close();
  if(leaseAttempted) {try{run('python',['scripts/test-instance.py','stop',...leaseArgs]);}catch(error){result.cleanupError=String(error);process.exitCode=1;}}
  result.ended=new Date().toISOString();writeFileSync(resolve(out,'result.json'),JSON.stringify(result,null,2));
}
