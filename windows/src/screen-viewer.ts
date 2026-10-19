import { invoke, isTauri } from "@tauri-apps/api/core";
import "./screen.css";
import type { ScreenSnapshot } from "./screen-panel";
import { createViewerChrome } from "./screen-chrome";

const disposeChrome=createViewerChrome(document.querySelector<HTMLElement>(".screen-viewer")!);
const id=new URLSearchParams(location.search).get("id")??"";
const image=document.querySelector<HTMLImageElement>("#screen-image")!;
const empty=document.querySelector<HTMLElement>("#screen-empty")!;
const status=document.querySelector<HTMLElement>("#screen-state")!;
const stop=document.querySelector<HTMLButtonElement>("#screen-stop")!;
const fullscreen=document.querySelector<HTMLButtonElement>("#screen-fullscreen")!;
let sequence:number|null=null,ended=false,disposed=false,stopping=false,generation=0;
function clear(detail:string){image.hidden=true;image.removeAttribute("src");empty.hidden=false;empty.textContent=detail;sequence=null;}
async function update(){
  if(disposed || stopping || ended)return;
  const requestGeneration=generation;
  if(!isTauri()){status.textContent="投屏需要在 LinkOS 桌面客户端使用";fullscreen.disabled=true;return;}
  try {
    const row=await invoke<ScreenSnapshot>("screen_frame",{id});
    if(disposed || stopping || requestGeneration!==generation)return;
    const active=["starting","streaming"].includes(row.phase);
    ended=!active;stop.disabled=!active;
    document.querySelector("h1")!.textContent=row.name?`${row.name}的屏幕`:"手机屏幕";
    status.textContent=row.detail;
    if(active && row.preview){
      if(sequence!==row.sequence){image.src=`data:image/jpeg;base64,${row.preview}`;sequence=row.sequence;}
      image.hidden=false;empty.hidden=true;
    }else clear(row.detail);
  }catch{if(disposed || requestGeneration!==generation)return;clear("画面连接不可用，请检查 LinkOS 连接");status.textContent="无法读取投屏状态";}
}
image.onerror=()=>{clear("画面无法显示，请停止后重新开始");};
stop.onclick=async()=>{
  generation++;stopping=true;stop.disabled=true;clear("正在停止投屏…");
  try {await invoke("screen_stop",{id});ended=true;status.textContent="电脑已停止投屏";clear("投屏已结束，可在手机重新开始");}
  catch(e){status.textContent=String(e);stop.disabled=false;}finally {stopping=false;}
};
fullscreen.onclick=()=>void invoke("screen_fullscreen",{fullscreen:null}).catch(e=>{status.textContent=String(e)});
window.addEventListener("keydown",event=>{if(event.key==="Escape")void invoke("screen_fullscreen",{fullscreen:false}).catch(()=>{});});
let timer:ReturnType<typeof setTimeout>;
async function loop(){await update();if(!disposed && !ended)timer=setTimeout(loop,125);}
void loop();
window.addEventListener("beforeunload",()=>{disposed=true;clearTimeout(timer);disposeChrome();clear("");},{once:true});
