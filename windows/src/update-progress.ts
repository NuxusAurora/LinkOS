export type UpdateProgressState={phase:string;detail:string;downloaded?:number;total?:number|null};
const active=new Set(["checking","downloading","preparing","rebuilding","verifying","installing"]);
const complete=new Set(["ready","waiting_idle"]);
function size(bytes:number){return bytes<1024*1024?`${(bytes/1024).toFixed(0)} KB`:`${(bytes/1024/1024).toFixed(1)} MB`;}

/** Presentation only; counters and stage transitions belong to each updater. */
export function mountUpdateProgress(host:HTMLElement){
  host.innerHTML='<div class="update-progress" hidden><progress max="1"></progress><p class="update-progress-value"></p></div>';
  const row=host.firstElementChild as HTMLElement,bar=row.querySelector('progress')!,label=row.querySelector('p')!;
  return (state:UpdateProgressState)=>{
    row.hidden=!active.has(state.phase)&&!complete.has(state.phase);
    bar.setAttribute('aria-label',state.detail);
    const done=Number.isFinite(state.downloaded)?Math.max(0,state.downloaded!):0;
    const total=Number.isFinite(state.total)&&state.total!>0?state.total!:null;
    if(state.phase==='downloading'&&total!==null){
      bar.value=Math.min(1,done/total);
      label.textContent=`${Math.min(100,Math.floor(done/total*100))}% · ${size(done)} / ${size(total)}`;
    }else if(complete.has(state.phase)){
      bar.value=1;label.textContent='下载完成';
    }else{
      bar.removeAttribute('value');label.textContent=state.phase==='downloading'&&done>0?`已下载 ${size(done)}`:'';
    }
    label.hidden=!label.textContent;
    if(label.textContent)bar.setAttribute('aria-valuetext',label.textContent);else bar.removeAttribute('aria-valuetext');
  };
}
