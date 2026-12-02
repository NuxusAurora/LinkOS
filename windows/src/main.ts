import {mountGames} from "./games";
import {mountReverseDesktop} from "./reverse-desktop";
import {mountOptionalModules} from "./optional-modules";
import "./style.css";
import {mountSystemSettings} from "./system-settings";
import {invoke,isTauri} from "@tauri-apps/api/core";
import {getCurrentWindow} from "@tauri-apps/api/window";
import {getCurrentWebviewWindow} from "@tauri-apps/api/webviewWindow";
import {mountRecentFiles} from "./recent-files";
import {mountShellSend} from "./shell-send";
import {createDeviceDrop} from "./device-drop.mjs";
import {mountNotifications} from "./notifications";
import "./notifications.css";
import "./transfer.css";
import {mountPairing} from "./pairing";
import {mountTransfers} from "./transfer";
import {mountChat} from "./chat";
import "./chat.css";
import "./modules.css";
import {mountAlbumBackup} from "./album-backup";
import {mountPeripherals} from "./peripherals";
import {mountScreen} from "./screen-panel";
import {mountAudioShare} from "./audio-share";
import {mountClipboard} from "./clipboard";
import {visibleTransport} from "./connection-presentation.mjs";
import {createPeerContext} from "./peer-context.mjs";
import "./screen.css";
import {mountPhoneUpdate} from "./phone-update";
import {mountDesktopUpdate} from "./desktop-update";
import "./phone-update.css";
import "./phone-shell.css";

// These outlines match PhoneSymbol in Android PhoneLayout.kt.
const paths:Record<string,string>={
  device:'<rect x="2" y="3" width="20" height="14" rx="2"/><path d="M12 17v4M7 21h10"/>',
  phone:'<rect x="6" y="2" width="12" height="20" rx="2"/><path d="M10 18h4"/>',
  chat:'<path d="M5 3h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2h-8l-4 4v-4H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z"/>',
  settings:'<path d="M3 6h4m3 0h11M3 12h12m3 0h3M3 18h5m3 0h10"/><rect x="7" y="4" width="3" height="4" rx="1"/><rect x="15" y="10" width="3" height="4" rx="1"/><rect x="8" y="16" width="3" height="4" rx="1"/>',
  audio:'<path d="M4 12V11a8 8 0 0 1 16 0v1"/><rect x="3" y="11" width="4" height="9" rx="2"/><rect x="17" y="11" width="4" height="9" rx="2"/>',
  camera:'<rect x="2" y="6" width="20" height="14" rx="2"/><path d="m8 6 1-3h6l1 3"/><circle cx="12" cy="13" r="4"/>',
  folder:'<path d="M2 6h7l2 3h11l-2 11H2Z"/>',
  clipboard:'<rect x="5" y="4" width="14" height="18" rx="2"/><rect x="9" y="2" width="6" height="4" rx="1"/><path d="M9 11h6M9 15h6"/>',
  bell:'<path d="m4 17 2-3V8a6 6 0 0 1 12 0v6l2 3ZM10 20a2 2 0 0 0 4 0"/>',
  back:'<path d="m15 5-7 7 7 7"/>',
  update:'<path d="M20 9a8 8 0 1 0 0 7M20 3v6h-6M12 7v6l3 2"/>'
};
function symbol(name:string){return `<svg class="shell-symbol" viewBox="0 0 24 24" aria-hidden="true">${paths[name]}</svg>`;}
function row(title:string,target:string,icon:string,value=""){return `<button class="shell-row" data-open="${target}">${symbol(icon)}<span>${title}</span><small>${value}</small><span class="shell-chevron" aria-hidden="true">›</span></button>`;}
const root=document.querySelector<HTMLDivElement>("#app")!;
root.innerHTML=`
  <main id="main" class="phone-shell">
    <section id="devices" class="shell-page" aria-label="设备">
      <header class="shell-header"><h1 tabindex="-1">设备</h1><button class="shell-text" data-add>＋ 添加手机</button></header>
      <div class="shell-content home-workspace">
        <div class="workspace-primary">
        <div class="home-device" aria-label="当前接收手机">
          <button class="device-summary" data-open="pairing-page">${symbol("phone")}<span><strong id="device-name">添加手机</strong><small class="current-device-status" role="status" aria-live="polite">扫码或输入五位配对码</small></span><span class="shell-chevron" aria-hidden="true">›</span></button>
          <label class="device-choice" hidden>当前手机<select id="current-device" aria-label="当前手机"></select></label>
          <div class="home-send"><button data-send="image">发图片和视频</button><button class="secondary" data-send="file">发文件</button></div>
          <p class="device-drop-status" role="status">连接手机后可拖入文件</p>
        </div>
        <div id="reverse-desktop"></div>
        <section class="home-recent" aria-labelledby="recent-title"><div class="workspace-heading"><h2 id="recent-title">最近文件</h2><button class="shell-text recent-refresh" aria-label="刷新最近文件">刷新</button></div><div id="home-recent-files"></div></section>
        <div class="shell-group home-files">${row("收到的文件","files","folder")}</div>
        </div>
        <div class="workspace-secondary">
        <h2 class="shell-section-title">手机协同</h2>
        <div class="home-tools">
          <button data-open="screen-tools">${symbol("device")}<span>屏幕投屏</span></button>
          <button data-open="audio-tools">${symbol("audio")}<span>共享耳机</span></button>
          <button data-open="peripherals">${symbol("camera")}<span>摄像头与麦克风</span></button>
          <button data-open="album-backup">${symbol("folder")}<span>相册备份</span></button>
          <button data-open="games">${symbol("device")}<span>游戏</span></button>
          <button data-open="folders">${symbol("folder")}<span>共享文件夹</span></button>
        </div>
        <h2 class="shell-section-title">同步</h2>
        <div class="shell-group">${row("共享剪贴板","clipboard-tools","clipboard","读取中")}${row("通知同步","notifications","bell","读取中")}</div>
        </div>
      </div>
    </section>
    <section id="conversation" class="shell-page" aria-label="聊天" hidden>
      <header class="shell-header"><h1 tabindex="-1">聊天</h1><button class="shell-text target-switch" data-select-device>选择手机</button></header><div class="shell-content"><div id="chat"></div></div>
    </section>
    <section id="settings" class="shell-page" aria-label="设置" hidden>
      <header class="shell-header"><h1 tabindex="-1">设置</h1></header>
      <div class="shell-content"><h2 class="shell-section-title">设备</h2><div class="shell-group">${row("设备管理","pairing-page","phone")}${row("连接方式与本机名称","connection-options","settings")}</div>
      <h2 class="shell-section-title">应用</h2><div class="shell-group">${row("手机应用更新","phone-update","phone")}${row("电脑应用更新","desktop-update","update")}</div><h2 class="shell-section-title">启动与控制</h2><div class="shell-group" id="system-settings"></div><h2 class="shell-section-title">可选组件</h2><div class="shell-group" id="optional-modules"></div><h2 class="shell-section-title">系统集成</h2><div class="shell-group" id="shell-send-settings"></div></div>
    </section>
    <section id="detail" class="shell-page" aria-labelledby="detail-title" hidden>
      <header class="shell-header detail-header"><button class="shell-back" aria-label="返回">${symbol("back")}</button><h1 id="detail-title" tabindex="-1"></h1><button class="shell-text target-switch" data-select-device>选择手机</button></header>
      <div class="shell-content detail-content"><div id="screen-tools" hidden></div><div id="audio-tools" hidden></div><div id="album-backup" hidden></div><div id="games" hidden></div><div id="peripherals" hidden></div><div id="files" hidden></div><div id="clipboard-tools" hidden></div><div id="notifications" hidden></div><div id="pairing-page" hidden><section id="pairing" class="pairing" aria-label="绑定与安全连接"></section></div><div id="phone-update" hidden></div><div id="desktop-update" hidden></div></div>
    </section>
  </main>
  <nav class="bottom-nav" aria-label="功能"><div class="shell-brand" aria-hidden="true"><span class="shell-brand-mark">L</span>LinkOS</div>${[["devices","设备","device"],["conversation","聊天","chat"],["settings","设置","settings"]].map(([view,title,icon])=>`<button data-view="${view}" ${view==="devices"?'aria-current="page"':''}>${symbol(icon)}<span>${title}</span></button>`).join("")}</nav>
  <div id="toast" class="t-toast toast" role="status" aria-live="polite"></div>`;
function el<T extends HTMLElement>(selector:string){return document.querySelector<T>(selector)!;}
const context=createPeerContext();
let disposeShellSend=()=>{};
const select=el<HTMLSelectElement>("#current-device");
let view="devices",returnView="devices",lastTrigger:HTMLElement|null=null;
let toastTimer:ReturnType<typeof setTimeout>,picking=false,available=false;
let updateRecent=()=>{};
function toast(message:string){clearTimeout(toastTimer);el("#toast").textContent=message;el("#toast").classList.add("is-open");toastTimer=setTimeout(()=>el("#toast").classList.remove("is-open"),4000);}
function navigate(next:string){
  view=next;for(const id of ["devices","conversation","settings","detail"])el(`#${id}`).hidden=id!==next;
  document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>{if(b.dataset.view===(next==="detail"?returnView:next))b.setAttribute("aria-current","page");else b.removeAttribute("aria-current");});
  window.scrollTo({top:0});el<HTMLElement>(`#${next} h1`).focus({preventScroll:true});
}
const titles:Record<string,string>={games:"游戏","album-backup":"相册备份","screen-tools":"屏幕投屏","audio-tools":"共享耳机",peripherals:"摄像头与麦克风",folders:"共享文件夹",files:"收到的文件","clipboard-tools":"共享剪贴板",notifications:"通知同步","pairing-page":"设备管理","connection-options":"连接方式与本机名称","phone-update":"手机应用更新","desktop-update":"电脑应用更新"};
function openTool(target:string,trigger:HTMLElement|null=null){
  if(view!=="detail")returnView=view;
  lastTrigger=trigger;const panel=target==="folders"?"peripherals":target==="connection-options"?"pairing-page":target;
  document.querySelectorAll<HTMLElement>(".detail-content > div").forEach(e=>e.hidden=e.id!==panel);
  if(panel==="pairing-page")el("#pairing-page").dataset.mode=target==="connection-options"?"connection":"manage";
  if(panel==="peripherals")peripherals.show(target==="folders"?"folders":"media");
  el("#detail-title").textContent=titles[target];
  el("#detail [data-select-device]").hidden=["games","pairing-page","connection-options","phone-update","desktop-update","screen-tools","audio-tools"].includes(target);
  navigate("detail");
  if(target==="connection-options"){
    const disclosure=el("#connection-options").closest<HTMLElement>(".t-acc")!;
    if(disclosure.dataset.open!=="true")disclosure.querySelector<HTMLButtonElement>("button")!.click();
    el("#computer-name").focus();
  }
}
document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>b.onclick=()=>navigate(b.dataset.view!));
document.querySelectorAll<HTMLButtonElement>("[data-open]").forEach(b=>b.onclick=()=>openTool(b.dataset.open!,b));
el(".shell-back").onclick=()=>{navigate(returnView);if(lastTrigger?.isConnected&&!lastTrigger.closest("[hidden]"))lastTrigger.focus();};
el("[data-add]").onclick=()=>{openTool("pairing-page",el("[data-add]"));el<HTMLButtonElement>("#qr-create").click();};
document.querySelectorAll<HTMLButtonElement>("[data-select-device]").forEach(b=>b.onclick=()=>{navigate("devices");if(!el(".device-choice").hidden)select.focus();else el(".device-summary").focus();});
function renderDevice(){
  const {devices,selected}=context.snapshot(),peer=devices.find(d=>d.device_id===selected);
  el("#device-name").textContent=peer?.device_name??"添加手机";
  el("#device-name").title=peer?.device_name??"添加手机";
  const route=visibleTransport(peer);
  el(".current-device-status").textContent=!available&&isTauri()?"连接状态暂不可用":route?`已连接 · ${route}`:peer?"未连接":"扫码或输入五位配对码";
  el(".device-choice").hidden=devices.length<2;
  document.querySelectorAll<HTMLElement>(".target-switch").forEach(b=>b.textContent=peer?.device_name??"选择手机");
  document.querySelectorAll<HTMLButtonElement>("[data-send]").forEach(b=>b.disabled=!isTauri()||!available||!peer?.connected||picking);
  el(".home-device").dataset.connected=String(available&&Boolean(route));
  el(".home-device").dataset.canDrop=String(available&&Boolean(peer?.connected));
  if(!el(".home-device").classList.contains("drag-over"))el(".device-drop-status").textContent=available&&peer?.connected?"拖入文件，发送到此手机":"连接手机后可拖入文件";
  updateRecent();
}
let peerKey="";
context.subscribe(({devices,selected})=>{
  const key=JSON.stringify(devices.map(d=>[d.device_id,d.device_name,visibleTransport(d)]));
  if(key!==peerKey){peerKey=key;select.replaceChildren(...devices.map(d=>new Option(d.device_name+(visibleTransport(d)===null?" · 离线":` · 已连接 · ${visibleTransport(d)}`),d.device_id)));}
  select.value=selected;renderDevice();
});
select.onchange=()=>context.select(select.value);
document.querySelectorAll<HTMLButtonElement>("[data-send]").forEach(b=>b.onclick=async()=>{
  const device=context.snapshot().selected;if(!device||picking||b.disabled)return;
  picking=true;renderDevice();try{if(await invoke<boolean>("send_file",{device,image:b.dataset.send==="image"}))toast("正在发送");}catch(e){toast(String(e));}finally{picking=false;renderDevice();}
});
function summary(target:string,label:string){el(`[data-open="${target}"] small`).textContent=label;}
mountPairing(el("#pairing"),toast);mountPhoneUpdate(el("#phone-update"),toast);mountDesktopUpdate(el("#desktop-update"),toast);
mountNotifications(el("#notifications"),toast,context,label=>summary("notifications",label));
mountTransfers(el("#files"),toast,context);
mountAlbumBackup(el("#album-backup"),context,toast);
const peripherals=mountPeripherals(el("#peripherals"),toast,context,()=>{
  openTool("peripherals");const position=()=>el("#peripherals .phone-photo").scrollIntoView({block:"start"});
  if(isTauri())void(async()=>{const window=getCurrentWindow();await window.show();await window.unminimize();await window.setFocus();requestAnimationFrame(position);})().catch(e=>{position();toast(String(e));});
  else position();
});
mountScreen(el("#screen-tools"),toast);mountAudioShare(el("#audio-tools"),toast);
mountClipboard(el("#clipboard-tools"),toast,context,label=>summary("clipboard-tools",label));
const chat=mountChat(el("#chat"),toast,false,undefined,()=>openTool("pairing-page"),context);
const recent=mountRecentFiles(el("#home-recent-files"),el<HTMLButtonElement>(".recent-refresh"),context,paths=>chat.dropped(paths),toast,()=>available);
updateRecent=recent.update;
const drop=createDeviceDrop({
  target:()=>{const peer=context.snapshot();return view==="devices"&&!document.querySelector("dialog[open]")&&available&&peer.devices.some(d=>d.device_id===peer.selected&&d.connected)?peer.selected:"";},
  bounds:()=>el(".home-device").getBoundingClientRect(),
  scale:()=>window.devicePixelRatio,
  highlight:active=>{el(".home-device").classList.toggle("drag-over",active);el(".device-drop-status").textContent=active?"松开发送到此手机":el(".home-device").dataset.canDrop==="true"?"拖入文件，发送到此手机":"连接手机后可拖入文件";},
  send:async(paths,device)=>{if(context.snapshot().selected!==device){toast("接收手机已变化，请重新拖入");return;}await chat.dropped(paths,true);},
  notify:toast
});
const stopDrop=isTauri()?getCurrentWebviewWindow().onDragDropEvent(event=>drop.handle(event.payload)).catch(e=>{toast(String(e));return()=>{};}):Promise.resolve(()=>{});
document.querySelectorAll<HTMLElement>(".t-acc").forEach(disclosure=>{
  const trigger=disclosure.querySelector<HTMLButtonElement>(".t-acc-head")!,panel=disclosure.querySelector<HTMLElement>(".t-acc-panel")!;
  trigger.onclick=()=>{const open=disclosure.dataset.open!=="true";disclosure.dataset.open=String(open);trigger.setAttribute("aria-expanded",String(open));panel.inert=!open;panel.setAttribute("aria-hidden",String(!open));};
});
let reading=false,disposed=false;
const reverseDesktop=mountReverseDesktop(el("#reverse-desktop"),toast);
const games=mountGames(el("#games"),toast);
const optionalModules=mountOptionalModules(el("#optional-modules"),toast);
const systemSettings=mountSystemSettings(el("#system-settings"),toast);
disposeShellSend=mountShellSend(el("#shell-send-settings"),context,toast,()=>available).dispose;
async function refreshDevices(){if(!isTauri()||reading)return;reading=true;try{const state=await invoke<{devices:{device_id:string;device_name:string;connected:boolean;transport:string|null}[]}>("session_status");if(!disposed){available=true;context.update(state.devices);renderDevice();}}catch{available=false;renderDevice();}finally{reading=false;}}
void refreshDevices();const timer=setInterval(()=>void refreshDevices(),750);
window.addEventListener("beforeunload",()=>{disposed=true;reverseDesktop.dispose();games.dispose();optionalModules.dispose();systemSettings.dispose();disposeShellSend();clearInterval(timer);clearTimeout(toastTimer);drop.dispose();recent.dispose();void stopDrop.then(stop=>stop());},{once:true});
