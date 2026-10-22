import {invoke,isTauri} from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";

type FileEntry={name:string;path:string;directory:boolean;size:number};
const size=(bytes:number)=>bytes>=1048576?`${(bytes/1048576).toFixed(1)} MB`:bytes>=1024?`${(bytes/1024).toFixed(1)} KB`:`${bytes} B`;

/** Local file metadata only. Transport remains owned by the existing chat/file sender. */
export function mountRecentFiles(host:HTMLElement,refresh:HTMLButtonElement,context:ReturnType<typeof createPeerContext>,send:(paths:string[])=>Promise<boolean>,notify:(text:string)=>void,ready=()=>true){
  let files:FileEntry[]=[],loading=false,sending=false,disposed=false,generation=0,loaded=false;
  let status="",truncated=false,renderKey="";
  function render(){
    if(disposed)return;
    const state=context.snapshot(),online=ready()&&state.devices.some(d=>d.device_id===state.selected&&d.connected);
    refresh.disabled=!isTauri()||loading;
    // Connection polling updates controls without replacing focused content.
    const key=JSON.stringify([files,status,truncated,loading]);
    if(key===renderKey){host.querySelectorAll<HTMLButtonElement>(".recent-send").forEach(button=>button.disabled=!isTauri()||!online||sending||loading);return;}
    renderKey=key;
    host.replaceChildren();host.setAttribute("aria-busy",String(loading));
    const note=document.createElement("p");note.className="recent-scope";note.setAttribute("role","status");
    note.textContent=status||(truncated?"桌面 / 文档 / 下载 · 已检索范围内最近 5 个":"桌面 / 文档 / 下载 · 最近 5 个");host.append(note);
    if(!files.length){const empty=document.createElement("p");empty.className="recent-empty";empty.textContent=loading?"正在读取最近文件…":status?"点击刷新重试":"没有最近文件";host.append(empty);return;}
    const list=document.createElement("div");list.className="recent-file-list";
    for(const file of files){
      const row=document.createElement("div");row.className="recent-file-row";
      const kind=document.createElement("span");kind.className="file-kind";kind.setAttribute("aria-hidden","true");kind.textContent=file.name.includes(".")?file.name.split(".").at(-1)!.slice(0,5).toUpperCase():"FILE";
      const info=document.createElement("div");info.className="recent-file-info";
      const title=document.createElement("strong");title.textContent=file.name;title.title=file.name;
      const detail=document.createElement("small");detail.textContent=size(file.size);info.append(title,detail);
      const button=document.createElement("button");button.className="recent-send secondary";button.textContent="发送";button.setAttribute("aria-label",`发送 ${file.name}`);button.disabled=!isTauri()||!online||sending||loading;
      button.onclick=async()=>{
        if(sending||button.disabled)return;const device=context.snapshot().selected;
        sending=true;render();
        try{if(context.snapshot().selected!==device)return;await send([file.path]);}catch(e){if(!disposed)notify(String(e));}finally{sending=false;render();}
      };
      row.append(kind,info,button);list.append(row);
    }
    host.append(list);
  }
  async function load(){
    if(!isTauri()||loading||disposed)return;loading=true;status="";const own=++generation;render();
    try{const result=await invoke<{files:FileEntry[];truncated:boolean}>("recent_files");if(disposed||own!==generation)return;files=result.files.filter(file=>!file.directory).slice(0,5);truncated=result.truncated;loaded=true;}
    catch{if(!disposed&&own===generation){files=[];status="最近文件读取失败";}}
    finally{if(!disposed&&own===generation){loading=false;render();}}
  }
  refresh.onclick=()=>void load();
  const unsubscribe=context.subscribe(()=>{render();if(!loaded)void load();});
  if(!isTauri()){status="请在电脑客户端查看最近文件";render();}
  return {update:render,dispose(){disposed=true;generation++;unsubscribe();refresh.onclick=null;}};
}
