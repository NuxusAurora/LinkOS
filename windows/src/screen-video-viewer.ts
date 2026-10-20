import {Channel,invoke,isTauri} from '@tauri-apps/api/core';
import {ScreenVideoPlayer} from './screen-video-player.mjs';
import './screen.css';
import './screen-video.css';
import {createViewerChrome} from './screen-chrome';
import {getCurrentWebview} from '@tauri-apps/api/webview';
import {installMirrorInput,type MirrorRow} from './mirror-interaction';
const disposeChrome=createViewerChrome(document.querySelector<HTMLElement>('.screen-viewer')!);
const id=new URLSearchParams(location.search).get('id')??'';
const canvas=document.querySelector<HTMLCanvasElement>('#screen-video')!;
const empty=document.querySelector<HTMLElement>('#screen-empty')!;
const status=document.querySelector<HTMLElement>('#screen-state')!;
const stop=document.querySelector<HTMLButtonElement>('#screen-stop')!;
let disposed=false,poll:ReturnType<typeof setTimeout>,processing=Promise.resolve();
let mirror:MirrorRow|undefined,lastPresented=0,unlisten:(()=>void)|undefined;
let videoDetail="",notice="",noticeUntil=0;
function report(detail:string){if(disposed)return;notice=detail;noticeUntil=performance.now()+3000;if(status.textContent!==detail)status.textContent=detail;}
const player=new ScreenVideoPlayer({Decoder:globalThis.VideoDecoder,Chunk:globalThis.EncodedVideoChunk,canvas,
  presented:(generation,timeUs)=>{if(performance.now()-lastPresented>80){lastPresented=performance.now();void invoke('mirror_presented',{id,generation,timeUs}).catch(()=>{});}},
  consume:(generation,sequence)=>invoke('video_consumed',{id,generation,sequence}),fail:e=>void end(String(e)),
  recover:async generation=>{canvas.hidden=true;empty.hidden=false;empty.textContent='正在恢复手机画面';await invoke('video_recover',{id,generation});},
  raf:requestAnimationFrame.bind(window),cancel:cancelAnimationFrame.bind(window),now:()=>performance.now()});
// Only explicit test introspection exposes counters; no frames or identity are added to global state.
Object.defineProperty(window,'__screenVideoMetrics',{get:()=>({...player.metrics,disposed:player.disposed,pending:player.received.size,at:performance.now()})});
const interaction=installMirrorInput(id,canvas,document.querySelector<HTMLTextAreaElement>('#mirror-editor')!,()=>mirror,()=>player.lastPresented,report);
const menu=document.querySelector<HTMLDetailsElement>('#mirror-menu')!,mode=document.querySelector<HTMLSelectElement>('#mirror-mode')!,volume=document.querySelector<HTMLInputElement>('#mirror-volume')!,shelf=document.querySelector<HTMLElement>('#mirror-files')!,batch=document.querySelector<HTMLElement>('#mirror-batch')!,cancel=document.querySelector<HTMLButtonElement>('#mirror-cancel')!;
document.querySelectorAll<HTMLButtonElement>('[data-nav]').forEach(b=>{b.onclick=()=>interaction.navigate(b.dataset.nav!);});
volume.oninput=()=>void invoke('mirror_volume',{id,value:Number(volume.value)}).catch(e=>{report(String(e))});
cancel.onclick=()=>{if(mirror?.batch.active)void invoke('mirror_cancel_files',{id,batch:mirror.batch.id}).catch(e=>{report(String(e))});};
function showMirror(row:MirrorRow){mirror=row;menu.hidden=!row.active||row.id!==id;if(menu.hidden)return;document.querySelector<HTMLElement>('#mirror-control')!.textContent=row.pointer?(row.keyboard?'控制已就绪':'鼠标已就绪，请选择手机输入法'):'控制已暂停';document.querySelector<HTMLElement>('#mirror-sound')!.textContent=row.sound.detail||({off:'声音未共享',waiting:'等待声音',ready:'声音已连接',playing:'声音播放中',stopped:'声音已停止',failed:'声音不可用'} as Record<string,string>)[row.sound.phase]||'';volume.disabled=!row.audio;
  document.querySelectorAll<HTMLButtonElement>('[data-nav]').forEach(b=>{b.disabled=!row.pointer;});mode.querySelector<HTMLOptionElement>('option[value="content"]')!.disabled=!row.content;
  batch.textContent=row.batch.detail+(row.batch.total?` · ${row.batch.done}/${row.batch.total}`:'')+(row.transfer?.phase==='transferring'?` · ${Math.round(100*row.transfer.bytes/Math.max(1,row.transfer.size))}%`:'');cancel.hidden=!row.batch.active;
  const existing=new Map(Array.from(shelf.querySelectorAll<HTMLButtonElement>('button')).map(b=>[b.dataset.file,b]));for(const f of row.files){if(existing.has(f.id)){existing.delete(f.id);continue;}const b=document.createElement('button');b.dataset.file=f.id;b.textContent=f.name;b.title='拖到电脑文件夹';b.onpointerdown=e=>{if(e.button!==0)return;e.preventDefault();interaction.release();void invoke('mirror_drag',{id,file:f.id}).catch(error=>{report(String(error))});};shelf.append(b);}existing.forEach(b=>b.remove());
}
function clear(detail:string){player.dispose();canvas.hidden=true;empty.hidden=false;empty.textContent=detail;}
async function end(detail:string){if(disposed)return;interaction.dispose();disposed=true;unlisten?.();clearTimeout(poll);clear(detail);status.textContent=detail;stop.disabled=true;menu.hidden=true;await invoke('video_stop',{id}).catch(()=>{});}
async function update(){
  if(disposed)return;
  try{const row=await invoke<{id:string,name:string,phase:string,detail:string}>('video_status');if(disposed)return;if(row.id!==id || !['starting','streaming'].includes(row.phase)){await end(row.detail||'投屏已结束');return;}document.querySelector('h1')!.textContent=row.name?`${row.name}的屏幕`:'手机屏幕';videoDetail=row.detail;}
  catch{await end('视频连接不可用，请重新开始');return;}
  try{const row=await invoke<MirrorRow>('mirror_status');if(!disposed)showMirror(row);}catch{interaction.release();mirror=undefined;menu.hidden=true;}
  const detail=performance.now()<noticeUntil?notice:(mirror?.active&&mirror.id===id?mirror.detail:'')||videoDetail;if(status.textContent!==detail)status.textContent=detail;
  if(!disposed)poll=setTimeout(update,mirror?.active?100:350);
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
  try{await invoke('video_subscribe',{id,onFrame});unlisten=await getCurrentWebview().onDragDropEvent(event=>{if(event.payload.type!=='drop'||!mirror?.active||mirror.id!==id)return;const p=event.payload.position;const x=p.x/devicePixelRatio,y=p.y/devicePixelRatio;if(!interaction.ready()||!interaction.locate(x,y)||document.elementFromPoint(x,y)!==canvas)return;interaction.release();void invoke('mirror_files',{request:{id,paths:event.payload.paths,mode:mode.value,editor:mode.value==='content'?mirror.editor:0}}).catch(e=>{report(String(e))});});void update();}catch(e){await end(String(e));}
}
stop.onclick=()=>void end('电脑已停止投屏，可在手机重新开始');
document.querySelector<HTMLButtonElement>('#screen-fullscreen')!.onclick=()=>void invoke('video_fullscreen',{fullscreen:null}).catch(e=>{report(String(e))});
window.addEventListener('keydown',e=>{if(e.key==='Escape')void invoke('video_fullscreen',{fullscreen:false}).catch(()=>{});});
window.addEventListener('beforeunload',()=>{interaction.dispose();disposed=true;unlisten?.();clearTimeout(poll);disposeChrome();clear('');},{once:true});
void start();
