import {invoke} from '@tauri-apps/api/core';
import {mirrorPoint,textChunks} from './mirror-input.mjs';
export type MirrorRow={id:string,active:boolean,pointer:boolean,keyboard:boolean,content:boolean,editor:number,generation:number,detail:string,audio:boolean,volume:number,sound:{phase:string,detail:string},files:{id:string,name:string}[],batch:{id:string,active:boolean,done:number,total:number,detail:string},transfer?:{phase:string,bytes:number,size:number}};
export function installMirrorInput(id:string,canvas:HTMLCanvasElement,editor:HTMLTextAreaElement,row:()=>MirrorRow|undefined,presented:()=>{generation:number,at:number}|null,report:(s:string)=>void){
  let disposed=false,held=false,point:{x:number,y:number}|null=null,queued=0,chain=Promise.resolve(),composing=false,editorToken=0,compositionEditor:number|undefined;
  const live=()=>{const r=row(),p=presented();return !!r?.active&&r.id===id&&p?.generation===r.generation&&performance.now()-p.at<800;};
  const locate=(x:number,y:number)=>mirrorPoint(canvas.getBoundingClientRect(),canvas.width,canvas.height,x,y);
  const send=(op:string,fields:Record<string,unknown>={})=>{
    const r=row();if(!r||!live()||queued>=8)return;
    const request={id,generation:r.generation,op,...fields};queued++;
    chain=chain.then(async()=>{if(!disposed && live() && row()?.generation===request.generation)await invoke('mirror_input',{request});}).catch(e=>report(String(e))).finally(()=>queued--);
  };
  const release=()=>{held=false;point=null;if(!disposed)void invoke('mirror_release',{id}).catch(()=>{});};
  canvas.addEventListener('pointerdown',e=>{if(e.button!==0||!live()||!row()?.pointer)return;const p=locate(e.clientX,e.clientY);if(!p)return;e.preventDefault();editor.focus({preventScroll:true});editorToken=row()?.editor??0;held=true;point=p;canvas.setPointerCapture(e.pointerId);send('down',p);});
  canvas.addEventListener('pointermove',e=>{if(held){const p=locate(e.clientX,e.clientY);if(!p){release();return;}point=p;}});
  canvas.addEventListener('pointerup',e=>{if(!held)return;const p=locate(e.clientX,e.clientY)??point;held=false;point=null;if(p)send('up',p);if(canvas.hasPointerCapture(e.pointerId))canvas.releasePointerCapture(e.pointerId);});
  canvas.addEventListener('pointercancel',release);canvas.addEventListener('lostpointercapture',()=>{if(held)release();});
  let last='',lastAt=0;
  const timer=setInterval(()=>{if(!live()){if(held)release();return;}if(held&&point){const key=JSON.stringify(point);if(key!==last||performance.now()-lastAt>250){send('move',point);last=key;lastAt=performance.now();}}},34);
  canvas.addEventListener('wheel',e=>{if(!live()||!row()?.pointer)return;const p=locate(e.clientX,e.clientY);if(!p)return;e.preventDefault();const factor=e.deltaMode===1?16:e.deltaMode===2?600:1;const dx=Math.round(Math.max(-1,Math.min(1,e.deltaX*factor/600))*1_000_000),dy=Math.round(Math.max(-1,Math.min(1,e.deltaY*factor/600))*1_000_000);if(dx||dy)send('scroll',{...p,dx,dy});},{passive:false});
  const flush=()=>{if(composing)return;const value=editor.value,token=compositionEditor??editorToken;editor.value='';compositionEditor=undefined;if(!value)return;const r=row();if(!r?.keyboard||token!==r.editor){report('手机输入框已变化，请重新点击');return;}for(const text of textChunks(value))send('text',{text,editor:token});};
  editor.addEventListener('focus',()=>{editorToken=row()?.editor??0;});
  editor.addEventListener('beforeinput',()=>{if(!composing && compositionEditor===undefined)editorToken=row()?.editor??0;});
  editor.addEventListener('compositionstart',()=>{composing=true;compositionEditor=row()?.editor??0;});
  editor.addEventListener('compositionend',()=>{composing=false;queueMicrotask(flush);});
  editor.addEventListener('input',()=>{if(!composing)queueMicrotask(flush);});
  editor.addEventListener('keydown',e=>{
    if(e.key==='Escape'){e.preventDefault();release();editor.blur();return;}
    if(e.isComposing||composing)return;
    const r=row();if(!r?.keyboard||!live())return;
    const key=(e.ctrlKey||e.metaKey)?({a:'selectAll',c:'copy',x:'cut'} as Record<string,string>)[e.key.toLowerCase()]:['ArrowUp','ArrowDown','ArrowLeft','ArrowRight','Backspace','Delete','Enter','Tab','Home','End'].includes(e.key)?e.key:undefined;
    if(key){e.preventDefault();send('key',{key,editor:r.editor});}
  });
  editor.addEventListener('blur',()=>{editor.value='';composing=false;compositionEditor=undefined;release();});
  window.addEventListener('blur',release);document.addEventListener('visibilitychange',release);
  return {ready:live,navigate:(key:string)=>send('navigate',{key}),release,locate,dispose:()=>{release();disposed=true;clearInterval(timer);window.removeEventListener('blur',release);document.removeEventListener('visibilitychange',release);}};
}
