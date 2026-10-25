import {invoke,isTauri} from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
import "./album-backup.css";
type State={id:string;device:string;directory:string;phase:string;detail:string;total:number;completed:number;failed:number;cleaned:number;bytes:number;current:string;errors:string[];can_cleanup:boolean;listed:number;selected:number;pause_requested:boolean};
type Confirmation={token:string;count:number;bytes:number;directory:string};
type Row={id:string;name:string;mime:string;modified:number;size:number;selected:boolean};
type Page={entries:Row[];total:number;next:number|null;selected:number;selected_filtered:number};
const running=(s:State)=>["listing","backing_up","verifying","cleaning"].includes(s.phase);
export function mountAlbumBackup(host:HTMLElement,context:ReturnType<typeof createPeerContext>,notify:(text:string)=>void){
  host.innerHTML=`<h2>相册备份</h2><div class="album-actions"><button class="album-scan">读取相册</button><button class="album-start" hidden>选择位置并备份所选</button><button class="album-pause secondary" hidden>暂停</button><button class="album-resume secondary" hidden>继续</button><button class="album-cancel secondary" hidden>停止</button></div><p class="album-status" role="status" aria-live="polite">选择手机后可读取图片和视频</p><progress class="album-progress" hidden aria-label="相册备份进度"></progress><p class="album-current"></p><p class="album-directory"></p><section class="album-picker" hidden aria-label="选择备份范围"><div class="album-filters"><label>修改日期，从<input class="album-from" type="date"></label><label>至<input class="album-to" type="date"></label><button class="album-filter secondary">筛选</button></div><div class="album-actions"><button class="album-all secondary">全选筛选结果</button><button class="album-none secondary">取消筛选结果</button><span class="album-selection" role="status"></span></div><ul class="album-items"></ul><p class="album-empty" hidden>没有符合日期范围的项目</p><div class="album-pages"><button class="album-prev secondary">上一页</button><span class="album-page"></span><button class="album-next secondary">下一页</button></div></section><ul class="album-errors"></ul><button class="album-clean secondary" hidden>清理已备份的手机内容…</button><dialog class="album-confirm"><form method="dialog"><h3>清理手机原文件？</h3><p class="album-summary"></p><p class="album-location"></p><p>将永久删除对应的手机图片和视频，电脑备份保留。</p><div class="album-actions"><button value="cancel" autofocus class="secondary">保留手机原文件</button><button value="confirm" class="secondary album-delete">确认清理</button></div></form></dialog>`;
  const el=<T extends HTMLElement>(s:string)=>host.querySelector<T>(s)!;
  const button=(s:string)=>el<HTMLButtonElement>(s);
  let state:State|null=null,busy=false,disposed=false,offset=0,page:Page|null=null,catalogKey="",catalogRequest=0;
  const scan=button(".album-scan"),start=button(".album-start"),pause=button(".album-pause"),resume=button(".album-resume"),cancel=button(".album-cancel"),clean=button(".album-clean"),dialog=el<HTMLDialogElement>(".album-confirm");
  const from=el<HTMLInputElement>(".album-from"),to=el<HTMLInputElement>(".album-to");
  type ThumbnailTask={box:HTMLElement;image:HTMLImageElement;fallback:HTMLElement;entry:string;id:string;generation:number};
  let thumbnailGeneration=0,thumbnailBusy=false,thumbnailUnavailable=false,thumbnailQueue:ThumbnailTask[]=[];
  const thumbnailRows=new WeakMap<Element,ThumbnailTask>();
  const thumbnailObserver=new IntersectionObserver(entries=>{
    for(const entry of entries)if(entry.isIntersecting){const task=thumbnailRows.get(entry.target);if(task){thumbnailObserver.unobserve(entry.target);thumbnailQueue.push(task);}}
    void nextThumbnail();
  },{root:el(".album-items"),rootMargin:"120px"});
  function resetThumbnails(){thumbnailGeneration++;thumbnailQueue=[];thumbnailUnavailable=false;thumbnailObserver.disconnect();}
  async function nextThumbnail(){
    if(thumbnailBusy||disposed||thumbnailUnavailable)return;
    const task=thumbnailQueue.shift();if(!task)return;
    if(task.generation!==thumbnailGeneration||!task.box.isConnected){void nextThumbnail();return;}
    thumbnailBusy=true;
    const current=()=>!disposed&&task.generation===thumbnailGeneration&&state?.id===task.id&&state.phase==="selecting"&&context.snapshot().selected===state.device&&task.box.isConnected;
    try {
      const data=await invoke<string|null>("album_thumbnail",{query:{id:task.id,entry:task.entry}});
      if(!current())return;
      if(data===null){thumbnailUnavailable=true;thumbnailQueue=[];thumbnailObserver.disconnect();return;}
      if(!data.startsWith("data:image/jpeg;base64,")||data.length>44000)return;
      task.image.onload=()=>{if(current()){task.image.hidden=false;task.fallback.hidden=true;}};
      task.image.onerror=()=>{if(current()){task.image.hidden=true;task.fallback.hidden=false;}};
      task.image.src=data;
    }catch(e){
      if(current()&&String(e).includes("请在手机端共享文件夹中打开权限")){thumbnailUnavailable=true;thumbnailQueue=[];thumbnailObserver.disconnect();notify("请在手机端共享文件夹中打开权限");}
    }finally{thumbnailBusy=false;void nextThumbnail();}
  }
  const size=(n:number)=>`${(n/1024/1024).toFixed(1)} MB`;
  function range(){
    const low=from.value?new Date(`${from.value}T00:00:00`):null,high=to.value?new Date(`${to.value}T00:00:00`):null;
    to.setCustomValidity(low&&high&&low>high?"结束日期不能早于开始日期":"");
    if(!from.reportValidity()||!to.reportValidity())return null;
    if(high)high.setDate(high.getDate()+1);
    return {from:low?Math.floor(low.getTime()/1000):null,to:high?Math.floor(high.getTime()/1000):null};
  }
  function controls(){
    const selected=context.snapshot(),same=!!state&&state.device===selected.selected,selecting=state?.phase==="selecting",active=!!state&&(running(state)||state.phase==="paused"||selecting);
    scan.hidden=active;scan.disabled=busy||!selected.selected;
    start.hidden=!selecting;start.disabled=busy||!same||!state?.selected;
    pause.hidden=!state||!["listing","backing_up","verifying"].includes(state.phase);pause.disabled=busy||!!state?.pause_requested;
    resume.hidden=state?.phase!=="paused";resume.disabled=busy||!same;
    cancel.hidden=!active;cancel.disabled=busy;
    clean.hidden=!state?.can_cleanup||running(state)||selecting;clean.disabled=busy||!same;
    el(".album-picker").hidden=!selecting;
    for(const control of Array.from(el(".album-picker").querySelectorAll<HTMLInputElement|HTMLButtonElement>("input,button")))control.disabled=busy||!same;
    button(".album-prev").disabled=busy||offset===0;button(".album-next").disabled=busy||!page?.next;
  }
  function render(){if(!state)return;const s=state,listing=s.phase==="listing";
    el(".album-status").textContent=s.pause_requested&&s.phase!=="paused"&&s.phase!=="cleaning"?"正在暂停，等待当前项目完成校验":s.detail||"选择手机后可读取图片和视频";
    if(listing)el(".album-status").textContent+=` · 已读取 ${s.listed??0} 项`;
    else if(s.total)el(".album-status").textContent+=` · 已校验 ${s.completed}/${s.total} · 失败 ${s.failed}${s.cleaned?` · 已清理 ${s.cleaned}`:""}`;
    el(".album-current").textContent=s.current;el(".album-directory").textContent=s.directory?`保存位置：${s.directory}`:"";
    const progress=el<HTMLProgressElement>(".album-progress");progress.hidden=!s.id||s.phase==="selecting"||(s.phase==="paused"&&!s.total);progress.max=Math.max(1,s.total);
    progress.setAttribute("aria-label",listing?"正在读取相册":"相册备份进度");
    if(listing)progress.removeAttribute("value");else progress.value=s.completed+s.failed;
    el(".album-errors").replaceChildren(...s.errors.map(text=>{const li=document.createElement("li");li.textContent=text;return li;}));controls();
  }
  async function loadPage(){
    if(!state||state.phase!=="selecting")return;const dates=range();if(!dates)return;
    const id=state.id,key=JSON.stringify([id,offset,dates]),request=++catalogRequest;
    try{
      const result=await invoke<Page>("album_catalog",{query:{id,offset,...dates}});
      if(disposed||request!==catalogRequest||state?.id!==id||state.phase!=="selecting")return;
      page=result;catalogKey=key;state.selected=result.selected;
      resetThumbnails();
      const focus=(document.activeElement as HTMLInputElement|null)?.dataset.entry;
      el(".album-items").replaceChildren(...result.entries.map(row=>{
        const li=document.createElement("li"),label=document.createElement("label"),check=document.createElement("input"),text=document.createElement("span"),name=document.createElement("span"),meta=document.createElement("small");
        check.type="checkbox";check.checked=row.selected;check.dataset.entry=row.id;check.setAttribute("aria-label",row.name);
        check.onchange=()=>void command("album_select",{selection:{id,entries:[row.id],selected:check.checked}},true);
        name.textContent=row.name;meta.textContent=`${row.mime.startsWith("video/")?"视频":"图片"} · ${row.modified?new Date(row.modified*1000).toLocaleDateString():"日期未知"} · ${size(row.size)}`;
        const box=document.createElement("span"),image=document.createElement("img"),fallback=document.createElement("span");
        box.className="album-thumbnail";box.setAttribute("aria-hidden","true");image.alt="";image.hidden=true;image.decoding="async";image.width=56;image.height=56;
        fallback.textContent=row.mime.startsWith("video/")?"视频":"图片";box.append(fallback,image);text.className="album-row-text";
        thumbnailRows.set(box,{box,image,fallback,entry:row.id,id,generation:thumbnailGeneration});thumbnailObserver.observe(box);
        text.append(name,meta);label.append(check,box,text);li.append(label);return li;
      }));
      if(focus)el(".album-items").querySelector<HTMLInputElement>(`input[data-entry="${focus}"]`)?.focus();
      el(".album-empty").hidden=result.total!==0;el(".album-selection").textContent=`已选 ${result.selected} 项 · 筛选结果 ${result.total} 项`;
      el(".album-page").textContent=result.total?`${offset+1}–${Math.min(offset+100,result.total)} / ${result.total}`:"0 项";
      controls();
    }catch(e){if(request===catalogRequest)notify(String(e));}
  }
  async function refresh(){if(!isTauri())return;try{const next=await invoke<State>("album_status");if(state?.id!==next.id||next.phase!=="selecting")resetThumbnails();state=next;render();if(state.phase==="selecting"&&!catalogKey)await loadPage();}catch(e){notify(String(e));}}
  async function command(name:string,args:Record<string,unknown>,reload=false){
    if(busy)return;busy=true;controls();try{await invoke(name,args);await refresh();if(reload)await loadPage();}catch(e){notify(String(e));if(reload)await loadPage();}finally{busy=false;controls();}
  }
  scan.onclick=()=>{offset=0;page=null;catalogKey="";void command("album_scan",{device:context.snapshot().selected});};
  start.onclick=()=>{if(state)void command("album_begin",{id:state.id});};
  pause.onclick=()=>{if(state)void command("album_pause",{id:state.id});};
  resume.onclick=()=>{if(state)void command("album_resume",{id:state.id});};
  cancel.onclick=()=>{if(state)void command("album_cancel",{id:state.id});};
  button(".album-filter").onclick=()=>{offset=0;void loadPage();};
  button(".album-prev").onclick=()=>{offset=Math.max(0,offset-100);void loadPage();};
  button(".album-next").onclick=()=>{if(page?.next){offset=page.next;void loadPage();}};
  for(const [selector,selected] of [[".album-all",true],[".album-none",false]] as const)button(selector).onclick=()=>{const dates=range();if(state&&dates)void command("album_select_range",{selection:{id:state.id,...dates,selected}},true);};
  clean.onclick=async()=>{
    if(!state||busy)return;busy=true;controls();const id=state.id,device=state.device;
    try{
      const c=await invoke<Confirmation>("album_prepare",{id});el(".album-summary").textContent=`已校验 ${c.count} 项，共 ${size(c.bytes)}`;el(".album-location").textContent=`电脑备份：${c.directory}`;
      dialog.returnValue="cancel";dialog.showModal();await new Promise<void>(resolve=>dialog.addEventListener("close",()=>resolve(),{once:true}));
      if(dialog.returnValue==="confirm"&&context.snapshot().selected===device)await invoke("album_cleanup",{id,token:c.token});
    }catch(e){notify(String(e));}finally{busy=false;await refresh();controls();}
  };
  let thumbnailPeer="";
  const unsubscribe=context.subscribe(snapshot=>{if(dialog.open)dialog.close("cancel");const peer=snapshot.devices.find(p=>p.device_id===snapshot.selected),key=JSON.stringify([snapshot.selected,peer?.connected,peer?.transport]);if(key!==thumbnailPeer){thumbnailPeer=key;resetThumbnails();if(state?.device===snapshot.selected)catalogKey="";}controls();});
  let timer:ReturnType<typeof setTimeout>;const loop=async()=>{await refresh();if(!disposed)timer=setTimeout(loop,700);};void loop();controls();
  window.addEventListener("beforeunload",()=>{disposed=true;catalogRequest++;resetThumbnails();clearTimeout(timer);unsubscribe();},{once:true});
}
