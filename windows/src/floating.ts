import { invoke } from "@tauri-apps/api/core";
import { getCurrentWebviewWindow } from "@tauri-apps/api/webviewWindow";
import { listen } from "@tauri-apps/api/event";
import { Menu } from "@tauri-apps/api/menu";
import { mountChat } from "./chat";
import { mountNotifications, type Item, type Snapshot } from "./notifications";
import { createNotificationCenter } from "./notification-center.mjs";
import "./chat.css";
import "./notifications.css";
import "./floating.css";

const el = <T extends HTMLElement>(selector:string) => document.querySelector<T>(selector)!;
const ball = el<HTMLButtonElement>("#chat-ball");
const panel = el("#floating-center");
const preview = el("#notification-preview");
const badge = el("#notification-count");
const notice = (text:string) => { el("#center-notice").textContent = text; };
const center = createNotificationCenter();
let mode:"ball"|"peek"|"center" = "ball";
let tab:"notifications"|"chat" = "notifications";
let previewItem:Item|null = null;
let timeout:ReturnType<typeof setTimeout>|undefined;
let layout = Promise.resolve();
let disposed = false;
let dragged = false;
let pointer:{x:number;y:number}|undefined;
const preferenceKey = "linkos-notification-ball-mode";
let reception:"clean"|"receive" = "receive";
try { if (localStorage.getItem(preferenceKey) === "clean") reception = "clean"; } catch { /* Storage is optional. */ }
let unreadCount = 0;
let contextMenu:Menu|undefined;
let openingMenu = false;
document.body.dataset.reception = reception;

function updateBadge(count:number) {
  unreadCount = count;
  badge.textContent = count > 99 ? "99+" : String(count);
  badge.hidden = count === 0;
  el("#center-unread").textContent=badge.textContent;
  el("#center-unread").hidden=count===0;
  ball.setAttribute("aria-label", count ? `手机通知中心，${count} 条未读通知` : "打开手机通知中心");
  ball.title = count ? `${count} 条未读手机通知` : "手机通知中心";
  badge.classList.toggle("dot",reception === "clean");
}
function setMode(next:typeof mode) {
  clearTimeout(timeout);
  // Content updates keep the current native geometry and opening animation.
  if (next === mode) return layout;
  mode = next;
  panel.hidden = next !== "center";
  preview.hidden = next !== "peek";
  ball.hidden = next === "center";
  document.body.dataset.mode = next;
  ball.setAttribute("aria-expanded", String(next === "center"));
  if (next === "center" && tab === "notifications") { center.read();updateBadge(0); }
  // Serialize native resizes so a late preview cannot reopen a collapsed center.
  layout = layout.then(async () => {
    if (!disposed) await invoke("ball_layout",{expanded:next === "center",preview:next === "peek"});
  }).catch(notice);
  return layout;
}
function chooseTab(value:typeof tab) {
  tab = value;
  el("#notifications-pane").hidden = value !== "notifications";
  el("#chat-pane").hidden = value !== "chat";
  for (const button of Array.from(document.querySelectorAll<HTMLButtonElement>("[data-tab]"))) {
    button.setAttribute("aria-selected",String(button.dataset.tab === value));
    button.tabIndex = button.dataset.tab === value ? 0 : -1;
  }
  if (value === "notifications" && mode === "center") { center.read();updateBadge(0); }
}
function openCenter() {
  clearPreview();
  chooseTab("notifications");
  void setMode("center").then(() => el<HTMLButtonElement>("#collapse-center").focus());
}
function clearPreview() {
  previewItem=null;
  for(const selector of ["#preview-app","#preview-title","#preview-text"])el(selector).textContent="";
}
function showPreview(item:Item) {
  previewItem = item;
  el("#preview-app").textContent = item.app;
  el("#preview-title").textContent = item.title;
  el("#preview-text").textContent = item.text;
  void setMode("peek");
  timeout = setTimeout(() => { clearPreview();void setMode("ball"); },8000);
}
const notifications = mountNotifications(el("#notifications-pane"),notice,undefined,undefined,{
  compact:true,
  onSnapshot(value:Snapshot) {
    const state = center.sync(value,mode === "center" && tab === "notifications");
    updateBadge(state.unread);
    const stale=previewItem && (!value.ready || !value.items.some(item=>item.id===previewItem!.id&&item.revision===previewItem!.revision));
    if (mode === "center") return;
    // Replace an outdated preview directly; never queue ball -> peek for one snapshot.
    if (state.latest && reception === "receive") showPreview(state.latest);
    else if(stale){clearPreview();if(mode === "peek")void setMode("ball");}
  },
});
// Composition only: chat retains its own state, commands and file-drop lifecycle.
const chat = mountChat(el("#chat-pane"),notice,true);
el("#chat-pane .chat-collapse").hidden = true;
el("#chat-pane .chat-hide").hidden = true;
ball.onclick = () => { if (dragged) { dragged = false;return; }openCenter(); };
el("#preview-open").onclick = openCenter;
el("#preview-close").onclick = () => { clearPreview();void setMode("ball"); };
el("#collapse-center").onclick = () => { void setMode("ball").then(() => ball.focus()); };
function hideToTray() {
  clearPreview();void setMode("ball").then(() => invoke("hide_chat_ball")).catch(notice);
}
function chooseReception(value:typeof reception) {
  reception = value;
  document.body.dataset.reception = value;
  try { localStorage.setItem(preferenceKey,value); } catch { /* Keep the in-memory preference. */ }
  clearPreview();void setMode("ball");updateBadge(unreadCount);
}
ball.oncontextmenu = event => {
  event.preventDefault();pointer = undefined;
  if (openingMenu) return;
  openingMenu = true;
  void (async () => {
    await contextMenu?.close();contextMenu = undefined;
    const menu = await Menu.new({items:[
      {id:"clean",text:"纯净模式",checked:reception === "clean",action:() => chooseReception("clean")},
      {id:"receive",text:"接收模式",checked:reception === "receive",action:() => chooseReception("receive")},
      {item:"Separator"},
      {id:"hide",text:"隐藏至托盘",action:hideToTray},
    ]});
    if (disposed) { await menu.close();return; }
    contextMenu = menu;
    await menu.popup();
  })().catch(error => notice(String(error))).finally(() => { openingMenu = false; });
};
for (const button of Array.from(document.querySelectorAll<HTMLButtonElement>("[data-tab]"))) {
  button.onclick = () => chooseTab(button.dataset.tab as typeof tab);
  button.onkeydown = event => {
    if (event.key === "ArrowLeft" || event.key === "ArrowRight") {
      event.preventDefault();chooseTab(tab === "notifications" ? "chat" : "notifications");
      el<HTMLButtonElement>(`[data-tab="${tab}"]`).focus();
    }
  };
}
el("#center-drag").onpointerdown = event => {
  if (event.button !== 0) return;
  event.preventDefault();void invoke("drag_chat_ball").catch(notice);
};
ball.onpointerdown = event => { if (event.button === 0) { dragged = false;pointer = {x:event.clientX,y:event.clientY}; } };
ball.onpointermove = event => {
  if (pointer && Math.hypot(event.clientX-pointer.x,event.clientY-pointer.y) > 8) {
    pointer = undefined;dragged = true;void invoke("drag_chat_ball").catch(notice);
  }
};
ball.onpointerup = ball.onpointercancel = () => { pointer = undefined; };
const keydown = (event:KeyboardEvent) => { if (event.key === "Escape") {clearPreview();void setMode("ball");} };
window.addEventListener("keydown",keydown);
const unlisten = getCurrentWebviewWindow().onDragDropEvent(event => {
  const value = event.payload;
  ball.classList.toggle("drag-over",value.type === "over" || value.type === "enter");
  if (value.type === "drop") { chooseTab("chat");void setMode("center");void chat.dropped(value.paths,true); }
}).catch(error => { notice(String(error));return () => {}; });
const unlistenControl = listen<string>("notification-center",event => {
  if(event.payload === "open") openCenter();
  else if(event.payload === "collapse" || event.payload === "hide") { clearPreview();void setMode("ball"); }
}).catch(error => { notice(String(error));return () => {}; });
window.addEventListener("beforeunload",() => {
  disposed = true;clearTimeout(timeout);notifications.dispose();
  void contextMenu?.close().catch(() => {});
  window.removeEventListener("keydown",keydown);void unlisten.then(stop => stop());
  void unlistenControl.then(stop => stop());
  center.sync({device:null,ready:false,items:[]});
},{once:true});
updateBadge(0);
