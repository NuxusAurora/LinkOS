import { invoke, isTauri } from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
type Device={device_id:string;device_name:string;connected:boolean;transport?:string|null};
type Message={id:string;peer_id:string;text:string;outgoing:boolean;status:string;received_at:number};
type SharedChat={members:string[];online:string[];messages:Message[]};
type FileEntry={name:string;path:string;directory:boolean;size:number;modified:number};
type Task={id:string;device_id:string;name:string;phase:string;bytes:number;size:number;direction:string;updated_at:number};
const active=(t:Task)=>["preparing","waiting","offered","transferring","verifying"].includes(t.phase);
export function mountChat(host:HTMLElement,notify:(s:string)=>void,compact=false,onMessages?:(messages:Message[])=>void,onConnection?:()=>void,context?:ReturnType<typeof createPeerContext>){
  host.classList.add("chat-window");
  host.innerHTML=`<header class="chat-header"><div><h2>聊天</h2><small class="chat-connection">正在读取连接…</small></div>${compact?'<button class="chat-collapse secondary" aria-label="收起聊天">⌄</button><button class="chat-hide secondary" aria-label="隐藏悬浮小球">×</button>':'<button class="show-ball secondary">悬浮小球</button>'}</header><label class="chat-peer-label">发送给 <select class="chat-peer" aria-label="聊天设备"></select></label>
    <div class="chat-messages" role="log" aria-label="聊天记录"></div><div class="chat-file-status" aria-live="polite"></div>
    <div class="attachment-panel" hidden><div class="attachment-title"><strong>最近文件</strong><button class="attachment-close secondary" aria-label="关闭文件面板">×</button></div><small class="recent-scope"></small><div class="recent-files"></div><button type="button" class="system-picker secondary">选择文件</button></div>
    <div class="chat-screenshot" hidden>截图.png <button type="button" class="secondary">移除</button></div><form class="chat-compose"><button type="button" class="chat-attach secondary" aria-label="添加图片、视频或文件">＋</button><textarea class="chat-draft" rows="1" aria-label="消息或验证码" placeholder="输入消息"></textarea><button class="chat-send" type="submit">发送</button></form><p class="chat-notice" role="status"></p>`;
  host.insertAdjacentHTML("beforeend", `<dialog class="chat-members"><form method="dialog">
    <h3>共享会话成员</h3><p>在对方设备上也选中本机即可共享新消息。</p>
    <div class="chat-member-options"></div><p class="chat-member-error" role="status"></p>
    <div class="chat-member-actions"><button class="secondary" value="cancel">取消</button><button type="button" class="chat-member-save">保存</button></div>
    </form></dialog>`);
  const el=<T extends HTMLElement>(s:string)=>host.querySelector<T>(s)!;
  if(!compact){
    el(".chat-header h2").textContent="聊天";
    const connect=document.createElement("button");connect.className="secondary chat-connect";connect.textContent="连接设备";
    connect.onclick=()=>onConnection?.();el(".chat-header").append(connect);
    el(".chat-file-status").hidden=true;
  }
  let devices:Device[]=[];let selected="";let messages:Message[]=[];let messageKey="";let deviceKey="";let tasks:Task[]=[];let uploading=false;let picking=false;let disposed=false;
  let shared=false;
  let group:SharedChat={members:[],online:[],messages:[]};
  const groupBar=document.createElement("div");groupBar.className="chat-shared-controls";
  groupBar.innerHTML='<button class="secondary chat-shared-toggle" aria-pressed="false">共享会话</button><button class="secondary chat-show-members" hidden>成员</button>';
  el(".chat-peer-label").before(groupBar);
  const drafts=new Map<string,string>();
  const screenshots=new Map<string,File>();
  const native=isTauri();
  function changeRecipient(value:string){
    if(value===selected)return;
    const input=el<HTMLTextAreaElement>(".chat-draft");if(!shared)drafts.set(selected,input.value);selected=value;if(!shared)input.value=drafts.get(value)??"";
    messageKey="";renderMessages();controls();
  }
  const unsubscribe=context?.subscribe(state=>changeRecipient(state.selected));
  function notice(text:string){el(".chat-notice").textContent=text;notify(text)}
  async function action(command:string,args?:Record<string,unknown>){try{return await invoke(command,args)}catch(e){notice(String(e));return undefined}}
  function controls(){const screenshot=!shared&&screenshots.has(selected);el(".chat-screenshot").hidden=!screenshot;const online=shared?group.online.length>0:devices.some(d=>d.device_id===selected && d.connected);el(".chat-shared-toggle").setAttribute("aria-pressed",String(shared));el(".chat-show-members").hidden=!shared;el(".chat-attach").hidden=shared;if(shared)el(".attachment-panel").hidden=true;el<HTMLButtonElement>(".chat-send").disabled=!native||!online||uploading||(!screenshot&&!el<HTMLTextAreaElement>(".chat-draft").value.trim());el<HTMLButtonElement>(".chat-attach").disabled=!native;el<HTMLButtonElement>(".system-picker").disabled=!native||picking||uploading;}
  const draft=el<HTMLTextAreaElement>(".chat-draft");draft.addEventListener("input",controls);
  const draftKey=()=>shared?"shared":selected;
  el<HTMLButtonElement>(".chat-shared-toggle").onclick=()=>{
    drafts.set(draftKey(),draft.value);
    shared=!shared;
    draft.value=drafts.get(draftKey())??"";
    messageKey="";
    renderMessages();
    controls();
    void refresh();
  };
  const membersDialog=el<HTMLDialogElement>(".chat-members");
  membersDialog.setAttribute("aria-label","共享会话成员");
  el<HTMLButtonElement>(".chat-show-members").onclick=()=>{
    const options=el(".chat-member-options");
    options.replaceChildren();
    for(const device of devices){
      const label=document.createElement("label");
      const input=document.createElement("input");
      input.type="checkbox";input.value=device.device_id;
      input.checked=group.members.includes(device.device_id);
      label.append(input,document.createTextNode(device.device_name));
      options.append(label);
    }
    el(".chat-member-error").textContent="";
    membersDialog.showModal();
  };
  el<HTMLButtonElement>(".chat-member-save").onclick=async()=>{
    const chosen=Array.from(membersDialog.querySelectorAll<HTMLInputElement>("input:checked"),input=>input.value);
    if(chosen.length>8){el(".chat-member-error").textContent="最多选择八台设备";return;}
    try{await invoke("shared_chat_select",{devices:chosen});membersDialog.close();await refresh();}
    catch(error){el(".chat-member-error").textContent=String(error);}
  };
  draft.addEventListener("paste",event=>{
    if(shared)return;
    const image=Array.from(event.clipboardData?.items??[]).find(item=>item.type==="image/png")?.getAsFile();
    if(!image)return;
    event.preventDefault();
    if(!selected){notice("先选择接收设备");return}
    if(image.size>16*1024*1024){notice("截图最大 16 MB");return}
    screenshots.set(selected,image);controls();
  });
  el(".chat-screenshot button").onclick=()=>{screenshots.delete(selected);controls()};
  el(".chat-compose").addEventListener("submit",async e=>{e.preventDefault();const text=draft.value,recipient=selected;const image=screenshots.get(recipient);
    if(uploading)return;
    if(shared){
      if(!text.trim()||new TextEncoder().encode(text).length>2048)return;
      try{await invoke("shared_chat_send",{text});if(shared&&draft.value===text)draft.value="";if(drafts.get("shared")===text)drafts.delete("shared");await refresh();}
      catch(error){notice(String(error));}
      return;
    }
    if(image){
      uploading=true;controls();
      try{
        await invoke("chat_send_screenshot",await image.arrayBuffer(),{headers:{"x-device":recipient}});
        if(screenshots.get(recipient)===image)screenshots.delete(recipient);
        notice("截图已发送");
      }catch(error){notice(String(error))}
      finally{uploading=false;controls()}
      return;
    }
    if(!text.trim())return;if(new TextEncoder().encode(text).length>2048){notice("消息最多 2048 字节");return}try{await invoke("chat_send",{device:recipient,text});if(selected===recipient && draft.value===text)draft.value="";if(drafts.get(recipient)===text)drafts.delete(recipient);controls();await refresh()}catch(e){notice(String(e))}});
  draft.addEventListener("keydown",e=>{if(e.key==="Enter"&&!e.shiftKey&&!e.isComposing){e.preventDefault();el<HTMLFormElement>(".chat-compose").requestSubmit()}});
  el<HTMLSelectElement>(".chat-peer").onchange=()=>{const next=el<HTMLSelectElement>(".chat-peer").value;if(context)context.select(next);else changeRecipient(next);};
  if(!compact){el(".show-ball").textContent="通知小球";el(".show-ball").onclick=()=>void action("show_chat_ball");}
  function renderMessages(){
    const sharedRows=new Map<string,Message[]>();
    if(shared)for(const row of group.messages){
      const id=row.outgoing?"own:"+row.id:row.peer_id+":"+row.id;
      const prior=sharedRows.get(id);if(prior)prior.push(row);else sharedRows.set(id,[row]);
    }
    const shown=shared
      ?Array.from(sharedRows.values()).map(rows=>{
        const row=rows[0]!;
        const status=row.outgoing?`${rows.filter(item=>item.status==="delivered").length} / ${rows.length} 台已送达`:
          (devices.find(item=>item.device_id===row.peer_id)?.device_name??"对端");
        return {...row,status};
      }).sort((a,b)=>a.received_at-b.received_at)
      :messages.filter(m=>m.peer_id===selected);
    const key=JSON.stringify(shown);if(key===messageKey)return;messageKey=key;
    const log=el(".chat-messages");const nearBottom=log.scrollTop+log.clientHeight>=log.scrollHeight-80;log.replaceChildren();
    for(const message of shown){const row=document.createElement("article");row.className=`chat-message ${message.outgoing?"outgoing":"incoming"}`;const content=document.createElement("p");content.textContent=message.text;const meta=document.createElement("div");const status=document.createElement("small");status.textContent=shared?message.status:message.outgoing?({sending:"发送中",delivered:"已送达",failed:"未送达"}[message.status]??message.status):"收到";const copy=document.createElement("button");copy.className="secondary chat-copy";copy.textContent="复制";copy.onclick=()=>void action("copy_chat_text",{text:message.text});meta.append(status,copy);row.append(content,meta);log.append(row)}
    if(nearBottom)log.scrollTop=log.scrollHeight;
  }
  async function refresh(){if(!native||disposed)return;try{
    const [session,rows,files]=await Promise.all([invoke<{devices:Device[];endpoint:string}>("session_status"),invoke<Message[]>("chat_status"),invoke<{tasks:Task[]}>("transfer_status")]);
    if(disposed)return;devices=session.devices;messages=rows;tasks=files.tasks;
    if(shared)group=await invoke<SharedChat>("shared_chat_status");
    if(disposed)return;
    el(".chat-peer-label").hidden=shared||Boolean(context)||devices.length===0;
    if(context){context.update(devices);changeRecipient(context.snapshot().selected);}
    else if(!devices.some(d=>d.device_id===selected))changeRecipient(devices.find(d=>d.connected)?.device_id??devices[0]?.device_id??"");
    const key=JSON.stringify(devices)+selected;if(key!==deviceKey){deviceKey=key;const select=el<HTMLSelectElement>(".chat-peer");select.replaceChildren();for(const d of devices){const o=document.createElement("option");o.value=d.device_id;o.textContent=d.device_name+(d.connected?" · 已连接":" · 离线");select.append(o)}select.value=selected;}
    const peer=devices.find(d=>d.device_id===selected && d.connected);
    el(".chat-connection").textContent=shared?`${group.online.length} / ${group.members.length} 台在线`:peer?`已连接 · ${peer.transport ?? "读取通道中"}`:"等待手机连接";
    renderMessages();onMessages?.(messages);controls();
    const box=el(".chat-file-status");box.replaceChildren();if(shared)return;const task=tasks.filter(t=>t.device_id===selected&&t.id).sort((a,b)=>a.updated_at-b.updated_at).at(-1);if(task){const title=document.createElement("span");title.textContent=`${task.name} · ${active(task)?Math.floor(task.bytes/Math.max(task.size,1)*100)+"%":({completed:"已完成",failed:"未完成",cancelled:"已取消",rejected:"未接收"}[task.phase]??task.phase)}`;box.append(title);if(active(task)){const cancel=document.createElement("button");cancel.className="secondary";cancel.textContent="取消";cancel.onclick=()=>void action("transfer_action",{device:selected,id:task.id,action:"cancel"});box.append(cancel)}}
  }catch(e){if(disposed)return;el(".chat-connection").textContent="连接状态不可用";devices=[];controls()}}
  async function sendPath(path:string){if(!devices.some(d=>d.device_id===selected&&d.connected)){notice("先连接并选择接收手机");return}if(tasks.some(t=>t.device_id===selected&&active(t))){notice("当前文件传输结束后再发送");return}try{await invoke("send_file_path",{device:selected,path});el(".attachment-panel").hidden=true;notice("正在发送文件");await refresh()}catch(e){notice(String(e))}}
  function fileButton(file:FileEntry){const button=document.createElement("button");button.className="file-browser-row";const name=document.createElement("span");name.textContent=file.name;const meta=document.createElement("small");meta.textContent=`${(file.size/1048576).toFixed(1)} MB`;button.append(name,meta);button.title=file.path;button.onclick=()=>void sendPath(file.path);return button}
  async function attachments(){const panel=el(".attachment-panel");panel.hidden=!panel.hidden;if(panel.hidden)return;el(".recent-files").textContent="正在检索最近文件…";
    try{const recent=await invoke<{files:FileEntry[];truncated:boolean}>("recent_files");const list=el(".recent-files");list.replaceChildren();for(const file of recent.files)list.append(fileButton(file));if(!recent.files.length)list.textContent="没有可发送的最近文件";
      el(".recent-scope").textContent=`桌面 / 文档 / 下载 · ${recent.truncated?"已检索范围内的最近 5 个":"最近 5 个"}`;
    }catch(e){notice(String(e));el(".recent-files").textContent="检索失败，可从文件管理器选择"}}
  async function pickFile(){
    if(picking||uploading)return;const recipient=selected;if(tasks.some(t=>t.device_id===recipient&&active(t))){notice("当前文件传输结束后再发送");return}
    picking=true;controls();
    try{const sent=await invoke<boolean>("send_file",{device:recipient});if(sent){el(".attachment-panel").hidden=true;notice("正在发送文件")}}
    catch(e){notice(String(e))}finally{picking=false;await refresh()}
  }
  el(".chat-attach").onclick=()=>void attachments();el(".attachment-close").onclick=()=>{el(".attachment-panel").hidden=true};el(".system-picker").onclick=()=>void pickFile();
  async function dropped(paths:string[],saveToPhone=false){
    if(disposed)return false;
    if(shared){notice("请切换到单设备聊天发送文件");return false;}
    if(uploading){notice("拖入文件正在发送，请稍后");return false}if(!devices.some(d=>d.device_id===selected&&d.connected)){notice("先连接并选择接收手机");return false}if(paths.length>20){notice("每次最多拖入 20 个文件");return false}
    uploading=true;const recipient=selected;
    try{for(const path of paths){if(disposed)return false;if(tasks.some(t=>t.device_id===recipient&&active(t)))throw new Error("当前手机已有文件任务，请完成后重试");const old=tasks.filter(t=>t.device_id===recipient).sort((a,b)=>a.updated_at-b.updated_at).at(-1)?.id;
      await invoke(saveToPhone?"save_file_path":"send_file_path",{device:recipient,path});if(disposed)return false;notice(saveToPhone?"正在保存到手机":"已拖入文件，正在发送");const start=Date.now();let done=false;
      while(Date.now()-start<7200000){await new Promise(r=>setTimeout(r,500));if(disposed)return false;tasks=(await invoke<{tasks:Task[]}>("transfer_status")).tasks;if(disposed)return false;const current=tasks.filter(t=>t.device_id===recipient).sort((a,b)=>a.updated_at-b.updated_at).at(-1);
        if((!current||current.id===old)&&Date.now()-start>30000)throw new Error("文件任务未能开始，请重试");if(current&&current.id!==old&&!active(current)){if(current.phase!=="completed")throw new Error("文件未完成，剩余拖入文件已停止");done=true;break}if(!devices.some(d=>d.device_id===recipient&&d.connected))throw new Error("连接已断开，剩余文件未发送");}
      if(!done)throw new Error("等待文件超时");
    }notice(saveToPhone?"已保存到手机":"拖入的文件已全部发送完成");return true}catch(e){notice(String(e));return false}finally{uploading=false;await refresh()}
  }
  if(!native){el(".chat-connection").textContent="未连接 · 界面预览";el(".chat-peer-label").hidden=true;}
  controls();void refresh();const timer=setInterval(()=>void refresh(),500);window.addEventListener("beforeunload",()=>{disposed=true;clearInterval(timer);unsubscribe?.();},{once:true});
  return {dropped,refresh};
}
