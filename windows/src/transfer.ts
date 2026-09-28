import { invoke, isTauri } from "@tauri-apps/api/core";

type Device = {device_id:string;device_name:string;connected:boolean;permissions:string[]};
type Task = {id:string;device_id:string;device_name:string;name:string;direction:string;phase:string;size:number;bytes:number;elapsed_ms:number;updated_at:number;detail:string};
type Files = {received_dir:string;tasks:Task[]};
const active = (t:Task) => ["preparing","waiting","offered","transferring","verifying"].includes(t.phase);
const size = (b:number) => b>=1048576 ? `${(b/1048576).toFixed(1)} MB` : b>=1024 ? `${(b/1024).toFixed(1)} KB` : `${b} B`;
const phone = `<svg viewBox="0 0 80 80" aria-hidden="true"><rect x="25" y="11" width="30" height="58" rx="8"/><path d="M34 18h12M36 62h8"/></svg>`;

export function mountTransfers(host:HTMLElement,notify:(s:string)=>void,onConnection:()=>void) {
  host.innerHTML=`<div class="transfer-heading"><div><h1>文件互传</h1><p>从你的设备，到你的设备。</p></div><button id="connect-devices" class="secondary">连接设备</button></div>
    <div class="airdrop-stage"><div class="airdrop-rings" aria-hidden="true"><i></i><i></i><i></i></div><div class="self-device"><div class="computer" aria-hidden="true"><div class="monitor"><span>L</span></div><div class="stand"></div></div><strong>这台电脑</strong><small>Windows · 本地互传</small></div></div>
    <div class="transfer-section-title"><h2>我的手机</h2><span id="file-device-count">已绑定设备</span></div><div id="file-devices" class="file-devices"></div>
    <div id="file-empty" class="file-empty"><strong>把手机带到这里。</strong><p>在电脑开启连接服务，用手机扫描绑定二维码。<br>连接后，选择一个文件发送。</p><button id="file-empty-connect" class="secondary">绑定手机</button></div>
    <div class="send-bar"><div><strong id="send-to">选择一台已连接的手机</strong><small>图片、视频、文档与其他文件 · 最大 2 GiB</small></div><button id="choose-send" disabled>选择文件发送</button></div>
    <div class="received-settings"><div><h3>收件文件夹</h3><p id="received-path">正在读取…</p></div><button id="choose-folder" class="secondary">更改</button></div>
    <div id="file-history" class="file-history" aria-live="polite"></div><p class="file-note">可信设备默认自动接收，可关闭。手机启用后台聊天后，离开主界面仍保持连接。</p>`;
  const island=document.createElement("aside");island.className="transfer-island t-resize";island.hidden=true;island.dataset.expanded="true";
  island.innerHTML=`<button class="island-toggle" aria-expanded="true"><span class="island-mark">L</span><strong id="island-title"></strong><span id="island-percent"></span></button><div class="island-expanded"><p id="island-file"></p><progress id="island-progress" max="100" value="0" aria-label="文件传输进度"></progress><div class="island-meta"><span id="island-bytes"></span><span id="island-time"></span></div><p id="island-detail"></p><button id="island-cancel" class="island-cancel">取消传输</button></div>`;
  document.body.append(island);
  const spacing=new ResizeObserver(()=>document.documentElement.style.setProperty("--activity-space",island.hidden?"0px":`${island.getBoundingClientRect().height+32}px`));
  spacing.observe(island);
  const modal=document.createElement("dialog");modal.className="receive-dialog t-modal";modal.setAttribute("aria-labelledby","receive-title");
  modal.innerHTML=`<div class="receive-device">${phone}</div><h2 id="receive-title">收到文件</h2><p id="receive-from"></p><div class="receive-file"><strong id="receive-name"></strong><span id="receive-size"></span></div><p id="receive-location"></p><div class="receive-buttons"><button id="receive-reject" class="secondary" autofocus>拒绝</button><button id="receive-accept">接收</button></div>`;
  document.body.append(modal);
  const el=<T extends HTMLElement>(id:string) => document.getElementById(id) as T;
  let devices:Device[]=[];let tasks:Task[]=[];let selected="";let deviceKey="";let historyKey="";let busy=false;let focused:Task|undefined;let offered:Task|undefined;let terminalKey="";let collapse:ReturnType<typeof setTimeout>|undefined;let closeTimer:ReturnType<typeof setTimeout>|undefined;
  const native=isTauri();
  function expand(value:boolean) {island.dataset.expanded=String(value);island.querySelector("button")!.setAttribute("aria-expanded",String(value));}
  island.querySelector("button")!.addEventListener("click",()=>expand(island.dataset.expanded!=="true"));
  function closeModal() {modal.classList.remove("is-open");modal.classList.add("is-closing");clearTimeout(closeTimer);const ms=matchMedia("(prefers-reduced-motion: reduce)").matches?0:parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--modal-close-dur"))||150;closeTimer=setTimeout(()=>{modal.close();modal.classList.remove("is-closing");},ms);}
  function controls() {el<HTMLButtonElement>("choose-send").disabled=!native || busy || !devices.some(d=>d.device_id===selected && d.connected) || tasks.some(t=>t.device_id===selected && active(t));el<HTMLButtonElement>("choose-folder").disabled=!native||busy;host.querySelectorAll<HTMLInputElement>(".auto-receive input").forEach(input=>input.disabled=busy);}
  async function command(name:string,args?:Record<string,unknown>) {if(busy)return;busy=true;controls();try {await invoke(name,args);}catch(e) {notify(String(e));}finally {busy=false;controls();await refresh();}}
  async function decision(action:string) {if(!offered)return;const task=offered;await command("transfer_action",{device:task.device_id,id:task.id,action});}
  el("connect-devices").onclick=onConnection;el("file-empty-connect").onclick=onConnection;
  el("choose-send").onclick=()=>void command("send_file",{device:selected});el("choose-folder").onclick=()=>void command("choose_received_dir");
  el("receive-accept").onclick=()=>void decision("accept");el("receive-reject").onclick=()=>void decision("reject");
  modal.addEventListener("cancel",e=>{e.preventDefault();void decision("reject");});
  el("island-cancel").onclick=()=>{if(focused)void command("transfer_action",{device:focused.device_id,id:focused.id,action:"cancel"});};
  function render(nextDevices:Device[],files:Files) {
    devices=nextDevices;tasks=files.tasks;
    if(!devices.some(d=>d.device_id===selected))selected=devices.find(d=>d.connected)?.device_id??"";
    const key=JSON.stringify(devices)+selected;
    if(key!==deviceKey) {
      deviceKey=key;const list=el("file-devices");list.replaceChildren();
      for(const d of devices) {
        const wrapper=document.createElement("div");wrapper.className="file-device";
        const button=document.createElement("button");button.className="device-select";button.setAttribute("aria-pressed",String(selected===d.device_id));button.disabled=!d.connected;
        const avatar=document.createElement("span");avatar.className="device-avatar";avatar.innerHTML=phone;
        const name=document.createElement("strong");name.textContent=d.device_name;const status=document.createElement("small");status.textContent=d.connected?"已连接 · 可以互传":"已绑定 · 等待手机连接";
        button.append(avatar,name,status);button.onclick=()=>{selected=d.device_id;deviceKey="";render(devices,files);};
        const auto=document.createElement("label");auto.className="auto-receive";const checkbox=document.createElement("input");checkbox.type="checkbox";checkbox.checked=!d.permissions.includes("files_require_confirmation");checkbox.disabled=busy;
        checkbox.onchange=()=>void command("file_auto_receive",{id:d.device_id,enabled:checkbox.checked});auto.append(checkbox,document.createTextNode("自动接收此手机"));wrapper.append(button,auto);list.append(wrapper);
      }
    }
    el("file-empty").hidden=devices.length>0;el("file-device-count").textContent=`${devices.filter(d=>d.connected).length} 台已连接`;
    const recipient=devices.find(d=>d.device_id===selected);el("send-to").textContent=recipient?`发送到 ${recipient.device_name}`:"选择一台已连接的手机";
    el("received-path").textContent=files.received_dir;
    focused=tasks.filter(t=>t.id).sort((a,b)=>Number(active(b))-Number(active(a)) || b.updated_at-a.updated_at)[0];
    if(focused) {
      const t=focused;island.hidden=false;
      el("island-title").textContent=({preparing:"准备发送",waiting:"等待接收",offered:"收到文件请求",transferring:t.direction==="send"?"正在发送":"正在接收",verifying:"正在校验",completed:"传输完成",failed:"传输未完成",cancelled:"已取消",rejected:"未接收"} as Record<string,string>)[t.phase]??t.phase;
      el("island-file").textContent=t.name;el("island-detail").textContent=t.detail;const percent=t.size?Math.min(100,Math.floor(t.bytes/t.size*100)):t.phase==="completed"?100:0;
      el("island-percent").textContent=t.phase==="completed"?"✓":["transferring","verifying"].includes(t.phase)?`${percent}%`:"";
      el<HTMLProgressElement>("island-progress").value=percent;el("island-bytes").textContent=`${size(t.bytes)} / ${size(t.size)}`;el("island-time").textContent=`${(t.elapsed_ms/1000).toFixed(1)} 秒`;
      el("island-cancel").hidden=!active(t)||t.phase==="offered";
      const stateKey=t.id+t.phase;if(stateKey!==terminalKey) {terminalKey=stateKey;clearTimeout(collapse);expand(true);if(!active(t))collapse=setTimeout(()=>expand(false),2500);}
      island.dataset.phase=t.phase;
    }
    const offer=tasks.find(t=>t.phase==="offered");
    if(offer) {
      el("receive-title").textContent="接收文件";el("receive-from").textContent=`${offer.device_name} 想与你分享一个文件`;el("receive-name").textContent=offer.name;el("receive-size").textContent=size(offer.size);el("receive-location").textContent=`保存到 ${files.received_dir}`;
      offered=offer;if(!modal.open) {clearTimeout(closeTimer);modal.classList.remove("is-closing");modal.showModal();void modal.offsetWidth;modal.classList.add("is-open");}
    } else if(modal.open && !modal.classList.contains("is-closing")) {offered=undefined;closeModal();}
    const history=tasks.filter(t=>t.id&&!active(t));const h=JSON.stringify(history);if(h!==historyKey) {historyKey=h;const list=el("file-history");list.replaceChildren();for(const t of history) {const row=document.createElement("div");row.className="transfer-history-row";const title=document.createElement("strong");title.textContent=t.name;const detail=document.createElement("small");detail.textContent=`${t.detail} · ${size(t.size)} · ${(t.elapsed_ms/1000).toFixed(1)} 秒`;row.append(title,detail);list.append(row);}}
    controls();
  }
  async function refresh() {if(!native)return;try {const [session,files]=await Promise.all([invoke<{devices:Device[]}>("session_status"),invoke<Files>("transfer_status")]);render(session.devices,files);}catch {devices=[];controls();el("file-device-count").textContent="状态读取失败";}}
  if(!native) {el("received-path").textContent="请在 Windows 桌面客户端中查看";el("file-device-count").textContent="界面预览";}
  controls();void refresh();const timer=setInterval(()=>void refresh(),500);
  window.addEventListener("beforeunload",()=>{spacing.disconnect();clearInterval(timer);clearTimeout(collapse);clearTimeout(closeTimer);},{once:true});
}
