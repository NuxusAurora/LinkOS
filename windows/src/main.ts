import "./style.css";
import {invoke,isTauri} from "@tauri-apps/api/core";
import {mountNotifications} from "./notifications";
import "./notifications.css";
import "./transfer.css";
import {mountPairing} from "./pairing";
import {mountTransfers} from "./transfer";
import {mountChat} from "./chat";
import "./chat.css";
import "./modules.css";
import {mountPeripherals} from "./peripherals";
import {mountScreen} from "./screen-panel";
import {mountAudioShare} from "./audio-share";
import {mountClipboard} from "./clipboard";
import {createPeerContext} from "./peer-context.mjs";
import "./screen.css";
import {mountPhoneUpdate} from "./phone-update";
import {mountDesktopUpdate} from "./desktop-update";
import "./phone-update.css";

const root=document.querySelector<HTMLDivElement>("#app")!;
root.innerHTML=`
  <aside class="sidebar">
    <a class="wordmark" href="#main" aria-label="LinkOS"><span class="logo" aria-hidden="true">L</span>LinkOS</a>
    <nav class="app-nav" aria-label="功能"><button data-view="devices" class="nav-current" aria-current="page">设备</button><button data-view="conversation">聊天</button><button data-view="notifications">通知</button><button data-view="connection">设置</button></nav>
  </aside>
  <main id="main">
    <header class="current-phone"><label>当前手机<select id="current-device" aria-label="当前手机"><option value="">尚未绑定手机</option></select></label><span class="current-device-status" role="status" aria-live="polite">等待手机连接</span><button class="secondary" data-manage>管理设备</button></header>
    <section id="devices" aria-label="设备">
      <h1>设备</h1>
      <nav class="device-shortcuts" aria-label="手机协同"><button class="secondary" data-tool="screen-tools">屏幕投屏</button><button class="secondary" data-tool="audio-tools">共享耳机</button><button class="secondary" data-tool="peripherals">手机工具</button><button class="secondary" data-tool="files">收到的文件</button><button class="secondary" data-tool="clipboard-tools">共享剪贴板</button></nav>
      <div id="screen-tools" class="device-tool"></div><div id="audio-tools" class="device-tool"></div>
      <div id="peripherals" class="device-tool"></div><div id="files" class="device-tool"></div><div id="clipboard-tools" class="device-tool"></div>
    </section>
    <section id="conversation" aria-label="聊天" hidden><div id="chat"></div></section>
    <section id="notifications" aria-label="通知" hidden></section>
    <section id="connection" aria-label="设置" hidden><h1>设置</h1><h2>连接与绑定</h2><section id="pairing" class="pairing" aria-label="绑定与安全连接"></section><div id="phone-update"></div><div id="desktop-update"></div></section>
  </main>
  <div id="toast" class="t-toast toast" role="status" aria-live="polite"></div>`;
function el<T extends HTMLElement>(selector:string){return document.querySelector<T>(selector)!;}
let toastTimer:ReturnType<typeof setTimeout>;
function toast(message:string){clearTimeout(toastTimer);el("#toast").textContent=message;el("#toast").classList.add("is-open");toastTimer=setTimeout(()=>el("#toast").classList.remove("is-open"),4000);}
function navigate(view:string){
  for(const id of ["devices","conversation","connection","notifications"])el(`#${id}`).hidden=id!==view;
  document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>{b.classList.toggle("nav-current",b.dataset.view===view);b.setAttribute("aria-current",b.dataset.view===view?"page":"false");});
  window.scrollTo({top:0});
}
const context=createPeerContext();
const select=el<HTMLSelectElement>("#current-device");let peerKey="";
context.subscribe(({devices,selected})=>{
  const key=JSON.stringify(devices.map(d=>[d.device_id,d.device_name,d.connected]));
  if(key!==peerKey){peerKey=key;select.replaceChildren(...devices.map(d=>new Option(d.device_name+(d.connected?" · 已连接":" · 离线"),d.device_id)));if(!devices.length)select.append(new Option("尚未绑定手机",""));}
  select.value=selected;select.disabled=!devices.length;
  const peer=devices.find(d=>d.device_id===selected);
  el(".current-device-status").textContent=peer?.connected?`已连接 · ${peer.transport??"正在读取通道"}`:peer?"手机离线，请在手机打开 LinkOS":"等待手机连接";
});
select.onchange=()=>context.select(select.value);
document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>b.onclick=()=>navigate(b.dataset.view!));
el("[data-manage]").onclick=()=>navigate("connection");
document.querySelectorAll<HTMLButtonElement>("[data-tool]").forEach(button=>button.onclick=()=>{navigate("devices");el(`#${button.dataset.tool}`).scrollIntoView({block:"start",behavior:matchMedia("(prefers-reduced-motion: reduce)").matches?"instant":"smooth"});});
mountPairing(el("#pairing"),toast);mountPhoneUpdate(el("#phone-update"),toast);mountDesktopUpdate(el("#desktop-update"),toast);
mountNotifications(el("#notifications"),toast,context);mountTransfers(el("#files"),toast,context);mountPeripherals(el("#peripherals"),toast,context);
mountScreen(el("#screen-tools"),toast);mountAudioShare(el("#audio-tools"),toast);mountClipboard(el("#clipboard-tools"),toast,context);
mountChat(el("#chat"),toast,false,undefined,()=>navigate("connection"),context);
document.querySelectorAll<HTMLElement>(".t-acc").forEach(disclosure=>{
  const trigger=disclosure.querySelector<HTMLButtonElement>(".t-acc-head")!,panel=disclosure.querySelector<HTMLElement>(".t-acc-panel")!;
  trigger.onclick=()=>{const open=disclosure.dataset.open!=="true";disclosure.dataset.open=String(open);trigger.setAttribute("aria-expanded",String(open));panel.inert=!open;panel.setAttribute("aria-hidden",String(!open));};
});
let reading=false;
async function refreshDevices(){if(!isTauri()||reading)return;reading=true;try{const state=await invoke<{devices:{device_id:string;device_name:string;connected:boolean;transport:string|null}[]}>("session_status");context.update(state.devices);}catch{el(".current-device-status").textContent="连接状态暂不可用";}finally{reading=false;}}
void refreshDevices();const timer=setInterval(()=>void refreshDevices(),750);window.addEventListener("beforeunload",()=>clearInterval(timer),{once:true});
