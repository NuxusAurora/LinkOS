import { invoke } from "@tauri-apps/api/core";
import { getCurrentWebviewWindow } from "@tauri-apps/api/webviewWindow";
import { mountChat } from "./chat";
import "./floating.css";
import "./chat.css";
const ball=document.querySelector<HTMLButtonElement>("#chat-ball")!;const panel=document.querySelector<HTMLElement>("#floating-chat")!;let expanded=false;let seen="";let dragged=false;
async function toggle(value:boolean){try{await invoke("ball_layout",{expanded:value});expanded=value;ball.hidden=value;panel.hidden=!value;if(value)seen="";}catch(error){ball.title=String(error)}}
ball.onclick=()=>{if(dragged){dragged=false;return}void toggle(true)};
const chat=mountChat(panel,text=>{ball.title=text;ball.setAttribute("aria-label",text)},true,messages=>{const last=messages.filter(m=>!m.outgoing).at(-1);document.querySelector<HTMLElement>("#chat-dot")!.hidden=expanded||!last||last.id===seen;if(expanded&&last)seen=last.id});
const dragHandle=panel.querySelector<HTMLElement>(".chat-header > div")!;
dragHandle.title="拖动此处移动聊天窗口";
dragHandle.addEventListener("pointerdown",event=>{
  if(event.button!==0)return;
  event.preventDefault();
  void invoke("drag_chat_ball").catch(error=>{dragHandle.title=String(error)});
});
panel.querySelector<HTMLElement>(".chat-collapse")!.onclick=()=>void toggle(false);panel.querySelector<HTMLElement>(".chat-hide")!.onclick=async()=>{await toggle(false);await invoke("hide_chat_ball")};
let pointer:{x:number;y:number}|undefined;ball.onpointerdown=e=>{if(e.button===0){dragged=false;pointer={x:e.clientX,y:e.clientY}}};ball.onpointermove=e=>{if(pointer&&Math.hypot(e.clientX-pointer.x,e.clientY-pointer.y)>8){pointer=undefined;dragged=true;void invoke("drag_chat_ball")}};ball.onpointerup=()=>{pointer=undefined};
void getCurrentWebviewWindow().onDragDropEvent(event=>{const value=event.payload;if(value.type==="drop"){ball.classList.remove("drag-over");void chat.dropped(value.paths).then(ok=>{if(!ok)void toggle(true)})}else if(value.type==="over"||value.type==="enter")ball.classList.add("drag-over");else ball.classList.remove("drag-over")});
