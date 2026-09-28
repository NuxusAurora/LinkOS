import { invoke, isTauri } from "@tauri-apps/api/core";
type Device={device_id:string;device_name:string;connected:boolean};
type Message={id:string;peer_id:string;text:string;outgoing:boolean;status:string;received_at:number};
type FileEntry={name:string;path:string;directory:boolean;size:number;modified:number};
type Task={id:string;device_id:string;name:string;phase:string;bytes:number;size:number;direction:string;updated_at:number};
const active=(t:Task)=>["preparing","waiting","offered","transferring","verifying"].includes(t.phase);
const parent=(path:string)=>path.replace(/[\\/]+$/," ").trim().replace(/[\\/][^\\/]*$/,"").replace(/^([A-Za-z]):$/,"$1:\\");
export function mountChat(host:HTMLElement,notify:(s:string)=>void,compact=false,onMessages?:(messages:Message[])=>void){
  host.classList.add("chat-window");
  host.innerHTML=`<header class="chat-header"><div><h2>设备聊天</h2><small class="chat-connection">正在读取连接…</small></div>${compact?'<button class="chat-collapse secondary" aria-label="收起聊天">⌄</button><button class="chat-hide secondary" aria-label="隐藏悬浮小球">×</button>':'<button class="show-ball secondary">悬浮小球</button>'}</header><label class="chat-peer-label">发送给 <select class="chat-peer" aria-label="聊天设备"></select></label>
    <div class="chat-messages" role="log" aria-label="聊天记录"></div><div class="chat-file-status" aria-live="polite"></div>
    <div class="attachment-panel" hidden><div class="attachment-title"><strong>最近改动</strong><button class="attachment-close secondary" aria-label="关闭文件面板">×</button></div><small class="recent-scope"></small><div class="recent-files"></div><div class="file-roots"></div><form class="path-form"><button class="path-up secondary" type="button" aria-label="上级文件夹">↑</button><input class="file-path" aria-label="文件夹路径" placeholder="输入文件夹路径"><button class="secondary">前往</button></form><input class="file-filter" aria-label="筛选当前文件夹" placeholder="筛选当前文件夹"><div class="browse-files"></div><button class="system-picker secondary">系统文件选择器</button></div>
    <form class="chat-compose"><button type="button" class="chat-attach secondary" aria-label="添加图片或文件">＋</button><textarea class="chat-draft" rows="2" aria-label="消息或验证码" placeholder="消息或验证码"></textarea><button class="chat-send" type="submit">发送</button></form><p class="chat-notice" role="status"></p>`;
  const el=<T extends HTMLElement>(s:string)=>host.querySelector<T>(s)!;
  let devices:Device[]=[];let selected="";let messages:Message[]=[];let messageKey="";let deviceKey="";let tasks:Task[]=[];let directory="";let browse:FileEntry[]=[];let uploading=false;
  const native=isTauri();
  function notice(text:string){el(".chat-notice").textContent=text;notify(text)}
  async function action(command:string,args?:Record<string,unknown>){try{return await invoke(command,args)}catch(e){notice(String(e));return undefined}}
  function controls(){const online=devices.some(d=>d.device_id===selected && d.connected);el<HTMLButtonElement>(".chat-send").disabled=!native||!online||!el<HTMLTextAreaElement>(".chat-draft").value.trim();el<HTMLButtonElement>(".chat-attach").disabled=!native;el<HTMLButtonElement>(".system-picker").disabled=!online;}
  const draft=el<HTMLTextAreaElement>(".chat-draft");draft.addEventListener("input",controls);
  el(".chat-compose").addEventListener("submit",async e=>{e.preventDefault();const text=draft.value;if(!text.trim())return;if(new TextEncoder().encode(text).length>2048){notice("消息最多 2048 字节");return}try{await invoke("chat_send",{device:selected,text});draft.value="";controls();await refresh()}catch(e){notice(String(e))}});
  draft.addEventListener("keydown",e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.isComposing){e.preventDefault();el<HTMLFormElement>(".chat-compose").requestSubmit()}});
  el<HTMLSelectElement>(".chat-peer").onchange=()=>{selected=el<HTMLSelectElement>(".chat-peer").value;messageKey="";renderMessages();controls()};
  if(!compact)el(".show-ball").onclick=()=>void action("show_chat_ball");
  function renderMessages(){const shown=messages.filter(m=>m.peer_id===selected);const key=JSON.stringify(shown);if(key===messageKey)return;messageKey=key;
    const log=el(".chat-messages");const nearBottom=log.scrollTop+log.clientHeight>=log.scrollHeight-80;log.replaceChildren();
    if(!shown.length){const empty=document.createElement("p");empty.className="chat-empty";empty.textContent="把消息、验证码或文件发到另一台设备。";log.append(empty)}
    for(const message of shown){const row=document.createElement("article");row.className=`chat-message ${message.outgoing?"outgoing":"incoming"}`;const content=document.createElement("p");content.textContent=message.text;const meta=document.createElement("div");const status=document.createElement("small");status.textContent=message.outgoing?({sending:"发送中",delivered:"已送达",failed:"未送达"}[message.status]??message.status):"收到";const copy=document.createElement("button");copy.className="secondary chat-copy";copy.textContent="复制";copy.onclick=()=>void action("copy_chat_text",{text:message.text});meta.append(status,copy);row.append(content,meta);log.append(row)}
    if(nearBottom)log.scrollTop=log.scrollHeight;
  }
  async function refresh(){if(!native)return;try{
    const [session,rows,files]=await Promise.all([invoke<{devices:Device[];endpoint:string}>("session_status"),invoke<Message[]>("chat_status"),invoke<{tasks:Task[]}>("transfer_status")]);
    devices=session.devices;messages=rows;tasks=files.tasks;
    if(!devices.some(d=>d.device_id===selected))selected=devices.find(d=>d.connected)?.device_id??devices[0]?.device_id??"";
    const key=JSON.stringify(devices)+selected;if(key!==deviceKey){deviceKey=key;const select=el<HTMLSelectElement>(".chat-peer");select.replaceChildren();for(const d of devices){const o=document.createElement("option");o.value=d.device_id;o.textContent=d.device_name+(d.connected?" · 已连接":" · 离线");select.append(o)}select.value=selected;}
    el(".chat-connection").textContent=devices.some(d=>d.connected)?`安全连接 · ${session.endpoint.startsWith("bt:")?"仅蓝牙":"Wi-Fi"}`:"等待手机连接";
    renderMessages();onMessages?.(messages);controls();
    const box=el(".chat-file-status");box.replaceChildren();const task=tasks.filter(t=>t.device_id===selected&&t.id).sort((a,b)=>a.updated_at-b.updated_at).at(-1);if(task){const title=document.createElement("span");title.textContent=`${task.name} · ${active(task)?Math.floor(task.bytes/Math.max(task.size,1)*100)+"%":({completed:"已完成",failed:"未完成",cancelled:"已取消",rejected:"未接收"}[task.phase]??task.phase)}`;box.append(title);if(active(task)){const cancel=document.createElement("button");cancel.className="secondary";cancel.textContent="取消";cancel.onclick=()=>void action("transfer_action",{device:selected,id:task.id,action:"cancel"});box.append(cancel)}}
  }catch(e){el(".chat-connection").textContent="连接状态不可用";devices=[];controls()}}
  async function sendPath(path:string){if(tasks.some(t=>t.device_id===selected&&active(t))){notice("当前文件传输结束后再发送");return}try{await invoke("send_file_path",{device:selected,path});el(".attachment-panel").hidden=true;notice("正在发送文件");await refresh()}catch(e){notice(String(e))}}
  function fileButton(file:FileEntry){const button=document.createElement("button");button.className="file-browser-row";const name=document.createElement("span");name.textContent=(file.directory?"▸ ":"")+file.name;const meta=document.createElement("small");meta.textContent=file.directory?"文件夹":`${(file.size/1048576).toFixed(1)} MB`;button.append(name,meta);button.title=file.path;button.onclick=()=>file.directory?void navigate(file.path):devices.some(d=>d.device_id===selected&&d.connected)?void sendPath(file.path):notice("先连接并选择接收手机");return button}
  function renderBrowse(){const filter=el<HTMLInputElement>(".file-filter").value.toLowerCase();const list=el(".browse-files");list.replaceChildren();for(const row of browse.filter(r=>r.name.toLowerCase().includes(filter)))list.append(fileButton(row));if(!list.childElementCount)list.textContent="此文件夹中没有匹配的文件";}
  async function navigate(path:string){try{browse=await invoke<FileEntry[]>("browse_files",{path});directory=path;el<HTMLInputElement>(".file-path").value=path;el<HTMLInputElement>(".file-filter").value="";renderBrowse()}catch(e){notice(String(e))}}
  async function attachments(){const panel=el(".attachment-panel");panel.hidden=!panel.hidden;if(panel.hidden)return;el(".recent-files").textContent="正在检索最近文件…";
    try{const recent=await invoke<{files:FileEntry[];roots:string[];truncated:boolean}>("recent_files");const list=el(".recent-files");list.replaceChildren();for(const file of recent.files)list.append(fileButton(file));if(!recent.files.length)list.textContent="没有可发送的最近文件";
      el(".recent-scope").textContent=`桌面 / 文档 / 下载 · ${recent.truncated?"已检索范围内的最近 5 个":"最近 5 个"}`;
      const roots=el(".file-roots");roots.replaceChildren();for(const path of recent.roots){const b=document.createElement("button");b.className="secondary";b.textContent=path.split(/[\\/]/).filter(Boolean).at(-1)??path;b.onclick=()=>void navigate(path);roots.append(b)}if(!directory&&recent.roots[0])await navigate(recent.roots[0]);
    }catch(e){notice(String(e));el(".recent-files").textContent="检索失败，可用下方系统选择器"}}
  el(".chat-attach").onclick=()=>void attachments();el(".attachment-close").onclick=()=>{el(".attachment-panel").hidden=true};el(".path-form").onsubmit=e=>{e.preventDefault();void navigate(el<HTMLInputElement>(".file-path").value)};el(".path-up").onclick=()=>void navigate(parent(directory));el<HTMLInputElement>(".file-filter").oninput=renderBrowse;el(".system-picker").onclick=()=>void action("send_file",{device:selected});
  async function dropped(paths:string[]){
    if(uploading){notice("拖入文件正在发送，请稍后");return false}if(!devices.some(d=>d.device_id===selected&&d.connected)){notice("先连接并选择接收手机");return false}if(paths.length>20){notice("每次最多拖入 20 个文件");return false}
    uploading=true;const recipient=selected;
    try{for(const path of paths){if(tasks.some(t=>t.device_id===recipient&&active(t)))throw new Error("当前手机已有文件任务，请完成后重试");const old=tasks.filter(t=>t.device_id===recipient).sort((a,b)=>a.updated_at-b.updated_at).at(-1)?.id;
      await invoke("send_file_path",{device:recipient,path});notice("已拖入文件，正在发送");const start=Date.now();let done=false;
      while(Date.now()-start<7200000){await new Promise(r=>setTimeout(r,500));tasks=(await invoke<{tasks:Task[]}>("transfer_status")).tasks;const current=tasks.filter(t=>t.device_id===recipient).sort((a,b)=>a.updated_at-b.updated_at).at(-1);
        if((!current||current.id===old)&&Date.now()-start>30000)throw new Error("文件任务未能开始，请重试");if(current&&current.id!==old&&!active(current)){if(current.phase!=="completed")throw new Error("文件未完成，剩余拖入文件已停止");done=true;break}if(!devices.some(d=>d.device_id===recipient&&d.connected))throw new Error("连接已断开，剩余文件未发送");}
      if(!done)throw new Error("等待文件超时");
    }notice("拖入的文件已全部发送完成");return true}catch(e){notice(String(e));return false}finally{uploading=false;await refresh()}
  }
  controls();void refresh();const timer=setInterval(()=>void refresh(),500);window.addEventListener("beforeunload",()=>clearInterval(timer),{once:true});
  return {dropped,refresh};
}
