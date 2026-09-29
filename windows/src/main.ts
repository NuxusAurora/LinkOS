import { invoke, isTauri } from "@tauri-apps/api/core";
import { isActive, nameError, phaseLabel } from "./presentation.mjs";
import "./style.css";
import "./transfer.css";
import { mountPairing } from "./pairing";
import { mountTransfers } from "./transfer";
import { mountChat } from "./chat";
import "./chat.css";
import "./modules.css";

type Snapshot = { phase: string; detail: string; name: string; windowsVersion: number; discoveryId: string };
const root = document.querySelector<HTMLDivElement>("#app")!;
root.innerHTML = `
  <aside class="sidebar">
    <a class="wordmark" href="#main" aria-label="LinkOS 我的设备空间"><span class="logo" aria-hidden="true">L</span>LinkOS</a>
    <p class="sidebar-label">我的设备空间</p>
    <nav class="app-nav" aria-label="功能"><button data-view="conversation" class="nav-current" aria-current="page">聊天</button><button data-view="connection">连接</button></nav>
    <div class="sidebar-bottom"><span class="local-dot"></span>本地优先<br><small>你的设备，你的连接。</small><p>开发预览 · Sprint 3</p></div>
  </aside>
  <main id="main">
    <header><span class="eyebrow">LINKOS / 你的设备空间</span><span class="platform">WINDOWS CLIENT</span></header>
    <section id="conversation" aria-label="聊天">
      <div id="chat"></div>
      <div id="file-tools" class="t-acc" data-open="false">
        <button class="t-acc-head secondary" aria-expanded="false" aria-controls="file-tools-body">文件记录与接收设置<span class="t-acc-chevron"><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6.5L8 10.5L12 6.5"/></svg></span></button>
        <div id="file-tools-body" class="t-acc-panel" inert aria-hidden="true"><div class="t-acc-panel-inner"><div id="files"></div></div></div>
      </div>
    </section>
    <section id="connection" aria-label="连接" hidden>
    <h1>连接</h1>
    <section id="pairing" class="pairing" aria-label="绑定与安全连接"></section>
    <div id="nearby-tools" class="t-acc" data-open="false">
    <button class="t-acc-head secondary" aria-expanded="false" aria-controls="nearby-tools-body">附近可见与广播<span class="t-acc-chevron"><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6.5L8 10.5L12 6.5"/></svg></span></button>
    <div id="nearby-tools-body" class="t-acc-panel" inert aria-hidden="true"><div class="t-acc-panel-inner">
    <section class="device-panel" aria-labelledby="device-heading">
      <div class="computer" aria-hidden="true"><div class="monitor"><span>L</span></div><div class="stand"></div></div>
      <div class="device-info"><span class="eyebrow">当前电脑</span><h2 id="device-heading">My PC</h2><p id="os-label">Windows</p></div>
      <div id="status-pill" class="status-pill"><span class="status-dot"></span><span id="status-label">读取状态…</span></div>
    </section>
    <section class="controls" aria-labelledby="visibility-heading">
      <div class="section-heading"><div><h2 id="visibility-heading">附近可见</h2><p>广播名称会向附近的蓝牙设备公开。</p></div><span class="section-index">01 / DISCOVERY</span></div>
      <form id="broadcast-form">
        <label for="device-name">公开设备名称</label>
        <div class="input-row"><input id="device-name" name="deviceName" value="My PC" autocomplete="off" spellcheck="false" aria-describedby="name-help name-error"><button id="start" type="submit">开启广播</button><button id="stop" class="secondary" type="button" disabled>停止广播</button></div>
        <div class="field-meta"><span id="name-help">最多 12 字节，约 4 个汉字</span><span id="byte-count">5 / 12</span></div>
        <p id="name-error" class="error" role="alert"></p>
      </form>
      <div id="status-detail" class="status-detail" role="status" aria-live="polite">正在读取客户端状态…</div>
    </section>
    <p class="pairing-note">手机在连接页扫描附近设备。广播名称尚未验证身份，绑定仍需扫描二维码。</p>
    </div></div></div></section>
    <footer><span>文件在你的设备间直接传输。</span><span>本地连接 · Sprint 3</span></footer>
  </main>
  <div id="toast" class="t-toast toast" role="status" aria-live="polite"></div>`;

function el<T extends HTMLElement>(selector: string) { return document.querySelector<T>(selector)!; }
const input = el<HTMLInputElement>("#device-name");
const start = el<HTMLButtonElement>("#start");
const stop = el<HTMLButtonElement>("#stop");
let current: Snapshot | undefined;
let busy = false;
let toastTimer: ReturnType<typeof setTimeout>;
const desktop = isTauri();

function validate() {
  const error = nameError(input.value);
  el("#name-error").textContent = error;
  input.setAttribute("aria-invalid", String(Boolean(error)));
  el("#byte-count").textContent = `${new TextEncoder().encode(input.value).length} / 12`;
  start.disabled = !desktop || busy || Boolean(error) || isActive(current?.phase ?? "idle");
  stop.disabled = !desktop || busy || !isActive(current?.phase ?? "idle");
  input.disabled = busy || isActive(current?.phase ?? "idle");
}
function render(value: Snapshot) {
  current = value;
  el("#device-heading").textContent = value.name;
  el("#os-label").textContent = value.windowsVersion ? `Windows ${value.windowsVersion}` : "Windows · 版本未知";
  el("#status-label").textContent = phaseLabel(value.phase);
  el("#status-pill").dataset.phase = value.phase;
  el("#status-detail").textContent = value.detail;
  validate();
}
function toast(message: string) {
  clearTimeout(toastTimer);
  el("#toast").textContent = message;
  el("#toast").classList.add("is-open");
  toastTimer = setTimeout(() => el("#toast").classList.remove("is-open"), 4000);
}
async function refresh() {
  if (!desktop || busy) return;
  try { render(await invoke<Snapshot>("discovery_status")); }
  catch (error) { el("#status-detail").textContent = `状态读取失败：${String(error)}`; }
}
async function command(name: string, args?: Record<string, unknown>) {
  if (busy) return;
  busy = true; validate();
  try { render(await invoke<Snapshot>(name, args)); }
  catch (error) { toast(String(error)); }
  finally { busy = false; await refresh(); validate(); }
}
input.addEventListener("input", validate);
el("#broadcast-form").addEventListener("submit", event => {
  event.preventDefault();
  if (!nameError(input.value) && desktop && !start.disabled) void command("start_advertising", { name: input.value });
});
stop.addEventListener("click", () => void command("stop_advertising"));
if (desktop) {
  void refresh();
  const poll = setInterval(() => void refresh(), 750);
  window.addEventListener("beforeunload", () => clearInterval(poll), { once: true });
} else {
  render({ phase: "unavailable", name: "My PC", windowsVersion: 0, discoveryId: "", detail: "这是界面预览。请运行 LinkOS Windows 桌面客户端以使用真实蓝牙广播。" });
}
validate();
mountPairing(el("#pairing"), toast, () => input.value);
function navigate(view:string) {
  for(const id of ["conversation","connection"]) el(`#${id}`).hidden=id!==view;
  document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>{b.classList.toggle("nav-current",b.dataset.view===view);b.setAttribute("aria-current",b.dataset.view===view?"page":"false");});
}
document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach(b=>b.addEventListener("click",()=>navigate(b.dataset.view!)));
mountTransfers(el("#files"),toast);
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
