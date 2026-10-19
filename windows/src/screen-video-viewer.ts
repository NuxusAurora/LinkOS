import {Channel,invoke,isTauri} from '@tauri-apps/api/core';
import {ScreenVideoPlayer} from './screen-video-player.mjs';
import './screen.css';
import './screen-video.css';
import {createViewerChrome} from './screen-chrome';
const disposeChrome=createViewerChrome(document.querySelector<HTMLElement>('.screen-viewer')!);
const id=new URLSearchParams(location.search).get('id')??'';
const canvas=document.querySelector<HTMLCanvasElement>('#screen-video')!;
const empty=document.querySelector<HTMLElement>('#screen-empty')!;
const status=document.querySelector<HTMLElement>('#screen-state')!;
const stop=document.querySelector<HTMLButtonElement>('#screen-stop')!;
let disposed=false,poll:ReturnType<typeof setTimeout>,processing=Promise.resolve();
const player=new ScreenVideoPlayer({Decoder:globalThis.VideoDecoder,Chunk:globalThis.EncodedVideoChunk,canvas,
  consume:(generation,sequence)=>invoke('video_consumed',{id,generation,sequence}),fail:e=>void end(String(e)),
  recover:async generation=>{canvas.hidden=true;empty.hidden=false;empty.textContent='正在恢复手机画面';await invoke('video_recover',{id,generation});},
  raf:requestAnimationFrame.bind(window),cancel:cancelAnimationFrame.bind(window),now:()=>performance.now()});
// Only explicit test introspection exposes counters; no frames or identity are added to global state.
Object.defineProperty(window,'__screenVideoMetrics',{get:()=>({...player.metrics,disposed:player.disposed,pending:player.received.size,at:performance.now()})});
function clear(detail:string){player.dispose();canvas.hidden=true;empty.hidden=false;empty.textContent=detail;}
async function end(detail:string){if(disposed)return;disposed=true;clearTimeout(poll);clear(detail);status.textContent=detail;stop.disabled=true;await invoke('video_stop',{id}).catch(()=>{});}
async function update(){
  if(disposed)return;
  try{const row=await invoke<{id:string,name:string,phase:string,detail:string}>('video_status');if(disposed)return;if(row.id!==id || !['starting','streaming'].includes(row.phase)){await end(row.detail||'投屏已结束');return;}document.querySelector('h1')!.textContent=row.name?`${row.name}的屏幕`:'手机屏幕';status.textContent=row.detail;}
  catch{await end('视频连接不可用，请重新开始');return;}
  if(!disposed)poll=setTimeout(update,350);
}
async function start(){
  if(!isTauri() || !isSecureContext || typeof VideoDecoder==='undefined'){await end('此电脑暂不支持视频解码，请更新客户端或系统');return;}
  const onFrame=new Channel<ArrayBuffer|Record<string,unknown>>();
  let waiting=0;
  onFrame.onmessage=data=>{
    if(disposed)return;
    if(++waiting>5){void end('视频显示队列已满，请重新开始');return;}
    processing=processing.then(async()=>{if(disposed)return;if(data instanceof ArrayBuffer){if(player.feed(data)){canvas.hidden=false;empty.hidden=true;}}else if(data.type==='video_reset'){player.reset(Number(data.generation));canvas.hidden=true;empty.hidden=false;empty.textContent='正在恢复手机画面';}else{await player.configure(data);}}).catch(e=>player.error(e)).finally(()=>{waiting--;});
  };
  try{await invoke('video_subscribe',{id,onFrame});void update();}catch(e){await end(String(e));}
}
stop.onclick=()=>void end('电脑已停止投屏，可在手机重新开始');
document.querySelector<HTMLButtonElement>('#screen-fullscreen')!.onclick=()=>void invoke('video_fullscreen',{fullscreen:null}).catch(e=>{status.textContent=String(e)});
window.addEventListener('keydown',e=>{if(e.key==='Escape')void invoke('video_fullscreen',{fullscreen:false}).catch(()=>{});});
window.addEventListener('beforeunload',()=>{disposed=true;clearTimeout(poll);disposeChrome();clear('');},{once:true});
void start();
