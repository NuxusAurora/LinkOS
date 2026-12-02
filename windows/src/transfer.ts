import { invoke, isTauri } from "@tauri-apps/api/core";
import {createInboxThumbnails,fileType} from "./inbox-content";
import {bindFailureSwipe} from "./transfer-failure-swipe";
import {createPeerContext} from "./peer-context.mjs";

type Device = {device_id:string;device_name:string;connected:boolean;permissions:string[];speed_detail?:string|null};
type Task = {id:string;device_id:string;device_name:string;name:string;direction:string;phase:string;size:number;bytes:number;elapsed_ms:number;updated_at:number;detail:string;location:string;retryable?:boolean;history?:boolean};
type Files = {resume_enabled?:boolean;received_dir:string;tasks:Task[];detail?:string|null};
const active = (t:Task) => ["preparing","waiting","offered","transferring","verifying"].includes(t.phase);
const size = (b:number) => b>=1048576 ? `${(b/1048576).toFixed(1)} MB` : b>=1024 ? `${(b/1024).toFixed(1)} KB` : `${b} B`;
const phone = `<svg viewBox="0 0 80 80" aria-hidden="true"><rect x="25" y="11" width="30" height="58" rx="8"/><path d="M34 18h12M36 62h8"/></svg>`;

export function mountTransfers(host:HTMLElement,notify:(s:string)=>void,context?:ReturnType<typeof createPeerContext>) {
  host.innerHTML=`<details class="inbox-settings"><summary>接收设置</summary><div class="transfer-section-title"><span id="file-device-count">已绑定设备</span></div><div id="file-devices" class="receive-policies"></div>
    <label><input id="resume-files" type="checkbox"> 大文件断点续传（64 MiB 起，下一次传输生效）</label><div class="received-settings"><div><h3>收件文件夹</h3><p id="received-path">正在读取…</p></div><button id="open-folder" class="secondary">打开文件夹</button><button id="choose-folder" class="secondary">更改</button></div>
    </details><div class="inbox-toolbar"><h3>文件记录</h3><label>范围<select id="history-scope"><option value="all">全部记录</option><option value="received">已接收</option></select></label><label class="inbox-search">搜索文件<input id="history-search" type="search" placeholder="文件名" maxlength="200"></label><span id="history-count"></span></div><p id="history-error" role="status" hidden></p><div id="file-history" class="file-history" aria-live="polite"></div><p class="file-note">单个文件最大 100 GB。关闭自动接收后，每次询问。</p>`;
  const island=document.createElement("aside");island.className="transfer-island t-resize";island.hidden=true;island.dataset.expanded="true";
  island.innerHTML=`<button class="island-toggle" aria-expanded="true"><span class="island-mark">L</span><strong id="island-title"></strong><span id="island-percent"></span></button><div class="island-expanded"><p id="island-file"></p><progress id="island-progress" max="100" value="0" aria-label="文件传输进度"></progress><div class="island-meta"><span id="island-bytes"></span><span id="island-time"></span></div><p id="island-detail"></p><button id="island-location" class="island-cancel" hidden aria-keyshortcuts="Alt+O" title="打开文件位置（Alt+O）">打开文件位置</button><button id="island-cancel" class="island-cancel">取消传输</button></div>`;
  document.body.append(island);
  const spacing=new ResizeObserver(()=>document.documentElement.style.setProperty("--activity-space",island.hidden?"0px":`${island.getBoundingClientRect().height+32}px`));
  spacing.observe(island);
  const modal=document.createElement("dialog");modal.className="receive-dialog t-modal";modal.setAttribute("aria-labelledby","receive-title");
  modal.innerHTML=`<div class="receive-device">${phone}</div><h2 id="receive-title">收到文件</h2><p id="receive-from"></p><div class="receive-file"><strong id="receive-name"></strong><span id="receive-size"></span></div><p id="receive-location"></p><div class="receive-buttons"><button id="receive-reject" class="secondary" autofocus>拒绝</button><button id="receive-accept">接收</button></div>`;
  document.body.append(modal);
  const el=<T extends HTMLElement>(id:string) => document.getElementById(id) as T;
  let devices:Device[]=[];let tasks:Task[]=[];let deviceKey="";let historyKey="";let busy=false;let focused:Task|undefined;let offered:Task|undefined;let terminalKey="";let collapse:ReturnType<typeof setTimeout>|undefined;let closeTimer:ReturnType<typeof setTimeout>|undefined;
  const native=isTauri();
  const thumbnails=createInboxThumbnails(task=>invoke("transfer_thumbnail",{device:task.device_id,id:task.id}));
  let query="",scope="all";
  const filterHistory=()=>{query=el<HTMLInputElement>("history-search").value.trim().toLocaleLowerCase();scope=el<HTMLSelectElement>("history-scope").value;historyKey="";render(devices,latestFiles);};
  el("history-search").oninput=filterHistory;el("history-scope").onchange=filterHistory;
  let latestFiles:Files={received_dir:"",tasks:[]};
  let dismiss:ReturnType<typeof setTimeout>|undefined;let dismissedKey="";
  const failedKey = (t: Task) => JSON.stringify([t.device_id, t.id, t.phase]);
  const hiddenFailures = new Set<string>();
  const resetSwipe = bindFailureSwipe(island,
    () => focused?.phase === "failed" && !island.hidden ? failedKey(focused) : undefined,
    key => {
      hiddenFailures.add(key);
      island.hidden = true;
      document.documentElement.style.setProperty("--activity-space", "0px");
    });
  function expand(value:boolean) {island.dataset.expanded=String(value);island.querySelector("button")!.setAttribute("aria-expanded",String(value));}
  island.querySelector("button")!.addEventListener("click",()=>expand(island.dataset.expanded!=="true"));
  function closeModal() {modal.classList.remove("is-open");modal.classList.add("is-closing");clearTimeout(closeTimer);const ms=matchMedia("(prefers-reduced-motion: reduce)").matches?0:parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--modal-close-dur"))||150;closeTimer=setTimeout(()=>{modal.close();modal.classList.remove("is-closing");},ms);}
  function controls() {el<HTMLButtonElement>("choose-folder").disabled=!native||busy;el<HTMLButtonElement>("open-folder").disabled=!native||busy||!latestFiles.received_dir;el<HTMLButtonElement>("island-location").disabled=!native||busy;host.querySelectorAll<HTMLInputElement>(".auto-receive input").forEach(input=>input.disabled=!native||busy);host.querySelectorAll<HTMLButtonElement>(".history-action").forEach(b=>b.disabled=!native||busy);}
  async function command(name:string,args?:Record<string,unknown>) {if(busy)return;busy=true;controls();try {await invoke(name,args);}catch(e) {notify(String(e));}finally {busy=false;controls();await refresh();}}
  async function decision(action:string) {if(!offered)return;const task=offered;await command("transfer_action",{device:task.device_id,id:task.id,action});}
  el<HTMLInputElement>("resume-files").onchange=()=>void command("file_resume_setting",{enabled:el<HTMLInputElement>("resume-files").checked});
  el("choose-folder").onclick=()=>void command("choose_received_dir");
  el("open-folder").onclick=()=>void command("open_received_dir");
  el("receive-accept").onclick=()=>void decision("accept");el("receive-reject").onclick=()=>void decision("reject");
  modal.addEventListener("cancel",e=>{e.preventDefault();void decision("reject");});
  el("island-cancel").onclick=()=>{if(focused)void command("transfer_action",{device:focused.device_id,id:focused.id,action:"cancel"});};
  el("island-location").onclick=()=>{if(focused?.direction==="receive"&&focused.phase==="completed"&&focused.location)void command("transfer_open_location",{device:focused.device_id,id:focused.id});};
  const locationShortcut=(event:KeyboardEvent)=>{
    if(event.code!=="KeyO"||!event.altKey||event.ctrlKey||event.metaKey||event.shiftKey||event.repeat||!native||busy||island.hidden||el("island-location").hidden||modal.open)return;
    event.preventDefault();expand(true);el<HTMLButtonElement>("island-location").click();
  };
  window.addEventListener("keydown",locationShortcut);
  function render(nextDevices:Device[],files:Files) {
    el<HTMLInputElement>("resume-files").checked=Boolean(files.resume_enabled);
    devices=nextDevices;tasks=files.tasks;latestFiles=files;
    const selected=context?.snapshot().selected;
    const shownDevices=selected===undefined?devices:devices.filter(d=>d.device_id===selected);
    const key=JSON.stringify(shownDevices);
    if(key!==deviceKey) {
      deviceKey=key;const list=el("file-devices");list.replaceChildren();
      for(const d of shownDevices) {
        const wrapper=document.createElement("div");wrapper.className="receive-policy";
        const name=document.createElement("strong");name.textContent=d.device_name;
        const auto=document.createElement("label");auto.className="auto-receive";const checkbox=document.createElement("input");checkbox.type="checkbox";checkbox.checked=!d.permissions.includes("files_require_confirmation");checkbox.disabled=busy;
        checkbox.onchange=()=>void command("file_auto_receive",{id:d.device_id,enabled:checkbox.checked});auto.append(checkbox,document.createTextNode("自动接收此手机"));wrapper.append(name,auto);list.append(wrapper);
        if(d.speed_detail!=null){
          const button=document.createElement("button");button.className="secondary";button.textContent="局域网测速";
          button.onclick=()=>void command("lan_speed_start",{device:d.device_id});wrapper.append(button);
          if(d.speed_detail){const result=document.createElement("p");result.style.whiteSpace="pre-line";result.textContent=d.speed_detail;wrapper.append(result);}
        }
      }
    }
    if(!shownDevices.length)el("file-devices").textContent="绑定手机后可设置自动接收。";
    el("file-device-count").textContent=selected===undefined?`${devices.filter(d=>d.connected).length} 台已连接`:shownDevices[0]?.device_name??"尚未选择手机";
    el("received-path").textContent=files.received_dir;
    el("history-error").hidden=!files.detail;el("history-error").textContent=files.detail??"";
    focused=tasks.filter(t=>t.id&&!t.history).sort((a,b)=>Number(active(b))-Number(active(a)) || b.updated_at-a.updated_at)[0];
    if (hiddenFailures.size) {
      const currentFailures = new Set(tasks.filter(t => !t.history && t.phase === "failed").map(failedKey));
      for (const key of hiddenFailures) if (!currentFailures.has(key)) hiddenFailures.delete(key);
    }
    if(focused) {
      const t=focused;const stateKey=failedKey(t);
      if(stateKey!==terminalKey){dismissedKey="";resetSwipe();}
      island.hidden=stateKey===dismissedKey || hiddenFailures.has(stateKey);
      island.querySelector("button")!.title=t.phase==="failed"?"左右划动或按 Esc 关闭提示":"";
      if(t.phase==="failed")island.querySelector("button")!.setAttribute("aria-keyshortcuts","Escape");
      else island.querySelector("button")!.removeAttribute("aria-keyshortcuts");
      el("island-title").textContent=({preparing:"准备发送",waiting:"等待接收",offered:"收到文件请求",transferring:t.direction==="send"?"正在发送":"正在接收",verifying:"正在校验",completed:"传输完成",failed:"传输未完成",cancelled:"已取消",rejected:"未接收"} as Record<string,string>)[t.phase]??t.phase;
      el("island-file").textContent=t.name;el("island-detail").textContent=`${t.device_name} · ${t.detail}`;const percent=t.size?Math.min(100,Math.floor(t.bytes/t.size*100)):t.phase==="completed"?100:0;
      el("island-percent").textContent=t.phase==="completed"?"✓":["transferring","verifying"].includes(t.phase)?`${percent}%`:"";
      el<HTMLProgressElement>("island-progress").value=percent;el("island-bytes").textContent=`${size(t.bytes)} / ${size(t.size)}`;el("island-time").textContent=`${(t.elapsed_ms/1000).toFixed(1)} 秒`;
      el("island-cancel").hidden=!active(t)||t.phase==="offered";
      const canLocate=t.direction==="receive"&&t.phase==="completed"&&Boolean(t.location);
      el("island-location").hidden=!canLocate;
      if(stateKey!==terminalKey) {
        terminalKey=stateKey;clearTimeout(collapse);clearTimeout(dismiss);
        island.classList.remove("is-fading");island.inert=false;expand(true);
        if(t.phase==="completed")collapse=setTimeout(()=>{
          // Keep the main branch's longer location action and keyboard/hover lease.
          if(island.matches(":hover, :focus-within"))return;
          island.classList.add("is-fading");island.inert=true;
          const ms=matchMedia("(prefers-reduced-motion: reduce)").matches?0:1200;
          dismiss=setTimeout(()=>{if(terminalKey!==stateKey)return;dismissedKey=stateKey;island.hidden=true;document.documentElement.style.setProperty("--activity-space","0px");},ms);
        },canLocate?8000:2500);
        else if(!active(t))collapse=setTimeout(()=>{if(!island.matches(":hover, :focus-within"))expand(false);},2500);
      }
      island.dataset.phase=t.phase;
    } else {resetSwipe();clearTimeout(collapse);clearTimeout(dismiss);terminalKey="";island.hidden=true;island.classList.remove("is-fading");island.inert=false;}
    const offer=tasks.find(t=>t.phase==="offered");
    if(offer) {
      el("receive-title").textContent="接收文件";el("receive-from").textContent=`${offer.device_name} 想与你分享一个文件`;el("receive-name").textContent=offer.name;el("receive-size").textContent=size(offer.size);el("receive-location").textContent=`保存到 ${files.received_dir}`;
      offered=offer;if(!modal.open) {clearTimeout(closeTimer);modal.classList.remove("is-closing");modal.showModal();void modal.offsetWidth;modal.classList.add("is-open");}
    } else if(modal.open && !modal.classList.contains("is-closing")) {offered=undefined;closeModal();}
    const history=tasks.filter(t=>t.id&&!active(t)&&(selected===undefined||t.device_id===selected||(!t.device_id&&t.direction==="receive"))&&(scope!=="received"||(t.direction==="receive"&&t.phase==="completed"))&&t.name.toLocaleLowerCase().includes(query)).sort((a,b)=>b.updated_at-a.updated_at);const h=JSON.stringify(history);if(h!==historyKey) {historyKey=h;thumbnails.reset();const list=el("file-history");list.replaceChildren();el("history-count").textContent=`${history.length} 项`;if(!history.length)list.textContent=query||scope!=="all"?"没有匹配的文件":"还没有文件记录";for(const t of history) {const row=document.createElement("div");row.className="transfer-history-row";const heading=document.createElement("div");heading.className="history-heading";const title=document.createElement("strong");title.textContent=t.name;const state=document.createElement("span");state.className="history-state";state.dataset.phase=t.phase;state.textContent=({completed:t.direction==="send"?"已发送":"已接收",failed:"未完成",cancelled:"已取消",rejected:"未接收"} as Record<string,string>)[t.phase]??t.phase;heading.append(title,state);const detail=document.createElement("small");detail.textContent=`${t.device_id?`${t.direction==="send"?"发送到":"来自"} ${t.device_name}`:"来源未记录"} · ${t.detail} · ${size(t.size)}${t.history?"":` · ${(t.elapsed_ms/1000).toFixed(1)} 秒`}`;title.title=t.name;const thumbnail=document.createElement("div");thumbnails.attach(thumbnail,t);const content=document.createElement("div");content.className="inbox-content";const kind=document.createElement("span");kind.className="inbox-kind";kind.textContent=fileType(t.name);content.append(heading,kind,detail);row.append(thumbnail,content);
      if(t.retryable && t.phase==="failed"){
        const retry=document.createElement("button");retry.className="secondary history-action";retry.textContent="重传";
        retry.onclick=()=>void command("transfer_action",{device:t.device_id,id:t.id,action:"retry"});content.append(retry);
      }
      if(t.direction==="receive" && t.phase==="completed" && t.location){
        const reveal=()=>void command("transfer_open_location",{device:t.device_id,id:t.id});
        const fileButton=document.createElement("button");
        fileButton.className="received-file-name";fileButton.textContent=t.name;
        fileButton.setAttribute("aria-label",`在文件夹中显示 ${t.name}`);fileButton.onclick=reveal;
        title.replaceWith(fileButton);
        row.onclick=event=>{if(event.target instanceof Element && !event.target.closest("button"))reveal();};
        const actions=document.createElement("div");actions.className="history-actions";for(const [label,name]of [["打开文件","transfer_open_file"],["所在文件夹","transfer_open_location"]]){const button=document.createElement("button");button.className="secondary history-action";button.textContent=label;button.onclick=()=>void command(name,{device:t.device_id,id:t.id});actions.append(button);}content.append(actions);}
      list.append(row);}}
    controls();
  }
  async function refresh() {if(!native)return;try {const [session,files]=await Promise.all([invoke<{devices:Device[]}>("session_status"),invoke<Files>("transfer_status")]);render(session.devices,files);}catch {devices=[];controls();el("file-device-count").textContent="状态读取失败";}}
  if(!native) {el("received-path").textContent="请在 Windows 桌面客户端中查看";el("file-device-count").textContent="界面预览";el("file-devices").textContent="绑定手机后可设置自动接收。";el("file-history").textContent="还没有文件记录";}
  const unsubscribe=context?.subscribe(()=>{deviceKey="";historyKey="";render(devices,latestFiles);});
  controls();void refresh();const timer=setInterval(()=>void refresh(),500);
  window.addEventListener("beforeunload",()=>{thumbnails.dispose();window.removeEventListener("keydown",locationShortcut);spacing.disconnect();clearInterval(timer);clearTimeout(collapse);clearTimeout(dismiss);clearTimeout(closeTimer);unsubscribe?.();},{once:true});
}
