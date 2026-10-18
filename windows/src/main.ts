import "./style.css";
import { mountNotifications } from "./notifications";
import "./notifications.css";
import "./transfer.css";
import { mountPairing } from "./pairing";
import { mountTransfers } from "./transfer";
import { mountChat } from "./chat";
import "./chat.css";
import "./modules.css";
import { mountPeripherals } from "./peripherals";
import { mountScreen } from "./screen-panel";
import { mountAudioShare } from "./audio-share";
import "./screen.css";
import { mountPhoneUpdate } from "./phone-update";
import { mountDesktopUpdate } from "./desktop-update";
import "./phone-update.css";

const root = document.querySelector<HTMLDivElement>("#app")!;
root.innerHTML = `
  <aside class="sidebar">
    <a class="wordmark" href="#main" aria-label="LinkOS"><span class="logo" aria-hidden="true">L</span>LinkOS</a>
    <nav class="app-nav" aria-label="功能"><button data-view="conversation" class="nav-current" aria-current="page">聊天</button><button data-view="notifications">通知</button><button data-view="connection">连接</button></nav>
  </aside>
  <main id="main">
    <section id="conversation" aria-label="聊天">
      <div id="chat"></div>
      <div id="screen-tools"></div>
      <div id="audio-tools"></div>
      <div id="phone-tools" class="t-acc" data-open="false">
        <button class="t-acc-head secondary" aria-expanded="false" aria-controls="phone-tools-body">手机工具<span class="t-acc-chevron"><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6.5L8 10.5L12 6.5"/></svg></span></button>
        <div id="phone-tools-body" class="t-acc-panel" inert aria-hidden="true"><div class="t-acc-panel-inner"><div id="peripherals"></div></div></div>
      </div>
      <div id="file-tools" class="t-acc" data-open="false">
        <button class="t-acc-head secondary" aria-expanded="false" aria-controls="file-tools-body">文件与接收设置<span class="t-acc-chevron"><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6.5L8 10.5L12 6.5"/></svg></span></button>
        <div id="file-tools-body" class="t-acc-panel" inert aria-hidden="true"><div class="t-acc-panel-inner"><div id="files"></div></div></div>
      </div>
    </section>
    <section id="notifications" aria-label="通知" hidden></section>
    <section id="connection" aria-label="连接" hidden>
    <h1>连接</h1>
    <section id="pairing" class="pairing" aria-label="绑定与安全连接"></section>
    <div id="phone-update"></div>
    <div id="desktop-update"></div>
    </section>
  </main>
  <div id="toast" class="t-toast toast" role="status" aria-live="polite"></div>`;

function el<T extends HTMLElement>(selector: string) { return document.querySelector<T>(selector)!; }
let toastTimer: ReturnType<typeof setTimeout>;
function toast(message: string) {
  clearTimeout(toastTimer);
  el("#toast").textContent = message;
  el("#toast").classList.add("is-open");
  toastTimer = setTimeout(() => el("#toast").classList.remove("is-open"), 4000);
}
mountPairing(el("#pairing"), toast);
mountPhoneUpdate(el("#phone-update"), toast);
mountDesktopUpdate(el("#desktop-update"), toast);
function navigate(view:string) {
  for(const id of ["conversation","connection","notifications"]) el(`#${id}`).hidden=id!==view;
  document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>{b.classList.toggle("nav-current",b.dataset.view===view);b.setAttribute("aria-current",b.dataset.view===view?"page":"false");});
}
document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>b.addEventListener("click",()=>navigate(b.dataset.view!)));
mountNotifications(el("#notifications"),toast);
mountTransfers(el("#files"),toast);
mountPeripherals(el("#peripherals"),toast);
mountScreen(el("#screen-tools"),toast);
mountAudioShare(el("#audio-tools"),toast);
mountChat(el("#chat"),toast,false,undefined,()=>navigate("connection"));
document.querySelectorAll<HTMLElement>(".t-acc").forEach(disclosure=>{
  const trigger=disclosure.querySelector<HTMLButtonElement>(".t-acc-head")!;
  const panel=disclosure.querySelector<HTMLElement>(".t-acc-panel")!;
  trigger.onclick=()=>{
    const open=disclosure.dataset.open!=="true";
    disclosure.dataset.open=String(open);trigger.setAttribute("aria-expanded",String(open));
    panel.inert=!open;panel.setAttribute("aria-hidden",String(!open));
  };
});
