import {invoke,isTauri} from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
import "./album-backup.css";
type State={id:string;device:string;directory:string;phase:string;detail:string;total:number;completed:number;failed:number;cleaned:number;bytes:number;current:string;errors:string[];can_cleanup:boolean};
type Confirmation={token:string;count:number;bytes:number;directory:string};
const running=(s:State)=>["listing","backing_up","verifying","cleaning"].includes(s.phase);
export function mountAlbumBackup(host:HTMLElement,context:ReturnType<typeof createPeerContext>,notify:(text:string)=>void){
  host.innerHTML=`<h2>相册备份</h2><div class="album-actions"><button class="album-start">选择位置并备份</button><button class="album-cancel secondary" hidden>停止</button></div><p class="album-status" role="status" aria-live="polite">选择手机后可备份图片和视频</p><progress class="album-progress" hidden aria-label="相册备份进度"></progress><p class="album-current"></p><p class="album-directory"></p><ul class="album-errors"></ul><button class="album-clean secondary" hidden>清理已备份的手机内容…</button><dialog class="album-confirm"><form method="dialog"><h3>清理手机原文件？</h3><p class="album-summary"></p><p class="album-location"></p><p>将永久删除对应的手机图片和视频，电脑备份保留。</p><div class="album-actions"><button value="cancel" autofocus class="secondary">保留手机原文件</button><button value="confirm" class="secondary album-delete">确认清理</button></div></form></dialog>`;
  const el=<T extends HTMLElement>(s:string)=>host.querySelector<T>(s)!;
  let state:State|null=null,busy=false,disposed=false;
  const start=el<HTMLButtonElement>(".album-start"),cancel=el<HTMLButtonElement>(".album-cancel"),clean=el<HTMLButtonElement>(".album-clean"),dialog=el<HTMLDialogElement>(".album-confirm");
  const size=(n:number)=>`${(n/1024/1024).toFixed(1)} MB`;
  function controls(){const selected=context.snapshot();start.disabled=busy || !!state&&running(state) || !selected.selected;clean.disabled=busy || !state || state.device!==selected.selected;}
  function render(){if(!state)return;const s=state;
    el(".album-status").textContent=s.detail || "选择手机后可备份图片和视频";
    el(".album-current").textContent=s.current;
    el(".album-directory").textContent=s.directory?`保存位置：${s.directory}`:"";
    const progress=el<HTMLProgressElement>(".album-progress");progress.hidden=!s.id;progress.max=Math.max(1,s.total);progress.value=s.completed+s.failed;
    if(s.total)el(".album-status").textContent+=` · 已校验 ${s.completed}/${s.total} · 失败 ${s.failed}${s.cleaned?` · 已清理 ${s.cleaned}`:""}`;
    cancel.hidden=!running(s);clean.hidden=!s.can_cleanup || running(s);
    const errors=el(".album-errors");errors.replaceChildren(...s.errors.map(text=>{const li=document.createElement("li");li.textContent=text;return li;}));controls();
  }
  async function refresh(){if(!isTauri())return;try{state=await invoke<State>("album_status");render();}catch(e){notify(String(e));}}
  start.onclick=async()=>{if(busy)return;busy=true;controls();const device=context.snapshot().selected;try{await invoke("album_start",{device});await refresh();}catch(e){notify(String(e));}finally{busy=false;controls();}};
  cancel.onclick=()=>{if(state)void invoke("album_cancel",{id:state.id}).then(refresh).catch(e=>notify(String(e)));};
  clean.onclick=async()=>{
    if(!state || busy)return;busy=true;controls();const id=state.id,device=state.device;
    try{
      const c=await invoke<Confirmation>("album_prepare",{id});
      el(".album-summary").textContent=`已校验 ${c.count} 项，共 ${size(c.bytes)}`;el(".album-location").textContent=`电脑备份：${c.directory}`;
      dialog.returnValue="cancel";dialog.showModal();
      await new Promise<void>(resolve=>dialog.addEventListener("close",()=>resolve(),{once:true}));
      if(dialog.returnValue==="confirm" && context.snapshot().selected===device)await invoke("album_cleanup",{id,token:c.token});
    }catch(e){notify(String(e));}finally{busy=false;await refresh();controls();}
  };
  const unsubscribe=context.subscribe(()=>{if(dialog.open)dialog.close("cancel");controls();});
  let timer:ReturnType<typeof setTimeout>;const loop=async()=>{await refresh();if(!disposed)timer=setTimeout(loop,700);};void loop();controls();
  window.addEventListener("beforeunload",()=>{disposed=true;clearTimeout(timer);unsubscribe();},{once:true});
}
