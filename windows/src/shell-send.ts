import {invoke,isTauri} from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
import "./shell-send.css";
type FileRow={name:string;size:number;phase:string;bytes:number};
type Batch={id:string;phase:string;device:string;files:FileRow[];done:number;detail:string};
type Snapshot={configuration:{enabled:boolean;registered:boolean;available:boolean;detail:string};batch:Batch|null};
const bytes=(n:number)=>n>=1073741824?`${(n/1073741824).toFixed(1)} GB`:n>=1048576?`${(n/1048576).toFixed(1)} MB`:n>=1024?`${(n/1024).toFixed(1)} KB`:`${n} B`;
const phase:Record<string,string>={pending:"待发送",preparing:"准备中",waiting:"等待接收",transferring:"发送中",verifying:"校验中",completed:"已发送",failed:"失败",rejected:"未接收",cancelled:"已取消",not_sent:"未发送"};
/** Commands and snapshots only; presentation selection never changes the main device selection. */
export function mountShellSend(settings:HTMLElement,context:ReturnType<typeof createPeerContext>,notify:(text:string)=>void,ready=()=>true,call:typeof invoke=invoke,native=isTauri()){
  settings.innerHTML='<label class="shell-send-setting"><span>右键发送文件<small class="shell-send-setting-state"></small></span><input type="checkbox" role="switch" aria-label="右键发送文件"></label><p class="shell-send-setting-error" role="status" hidden></p>';
  const toggle=settings.querySelector<HTMLInputElement>("input")!,settingState=settings.querySelector<HTMLElement>("small")!,settingError=settings.querySelector<HTMLElement>("p")!;
  const dialog=document.createElement("dialog");dialog.className="shell-send-dialog";dialog.setAttribute("aria-labelledby","shell-send-title");
  dialog.innerHTML='<header><h2 id="shell-send-title">发送文件</h2><p class="shell-send-count"></p></header><ul class="shell-send-files" aria-label="所选文件"></ul><label class="shell-send-target">发送到<select aria-label="接收设备"></select></label><progress class="shell-send-progress" aria-label="文件发送进度" max="100" value="0" hidden></progress><p class="shell-send-note" role="status" aria-live="polite"></p><footer><button class="secondary shell-send-cancel">取消</button><button class="shell-send-confirm">发送</button></footer>';
  document.body.append(dialog);
  const list=dialog.querySelector<HTMLUListElement>("ul")!,select=dialog.querySelector<HTMLSelectElement>("select")!,count=dialog.querySelector<HTMLElement>(".shell-send-count")!,note=dialog.querySelector<HTMLElement>(".shell-send-note")!,progress=dialog.querySelector<HTMLProgressElement>("progress")!,confirm=dialog.querySelector<HTMLButtonElement>(".shell-send-confirm")!,cancel=dialog.querySelector<HTMLButtonElement>(".shell-send-cancel")!;
  let snapshot:Snapshot|null=null,disposed=false,reading=false,acting=false,configuring=false,alive=false,chosen="",batchId="",peerKey="",fileKey="",lastFocus:HTMLElement|null=null,error="";
  function render(){
    if(disposed)return;
    const cfg=snapshot?.configuration;
    toggle.disabled=!native||!alive||configuring||!cfg?.available;toggle.checked=Boolean(cfg?.enabled);
    settingState.textContent=!native?"电脑客户端可用":!alive?"暂不可用":cfg?.detail|| (cfg?.registered?"已开启":"已关闭");
    if(!snapshot?.batch){if(dialog.open){dialog.close();if(lastFocus?.isConnected)lastFocus.focus({preventScroll:true});}batchId="";return;}
    const b=snapshot.batch,peers=context.snapshot();
    if(batchId!==b.id){batchId=b.id;chosen=peers.selected;peerKey="";fileKey="";error="";}
    if(b.phase!=="pending"&&b.device)chosen=b.device;
    const key=JSON.stringify([peers.devices.map(p=>[p.device_id,p.device_name,p.connected]),chosen]);
    if(peerKey!==key){peerKey=key;select.replaceChildren(new Option("选择接收设备",""),...peers.devices.map(p=>{const option=new Option(p.device_name+(p.connected?"":" · 离线"),p.device_id);option.disabled=!p.connected;return option;}));if(chosen&&!peers.devices.some(p=>p.device_id===chosen)){const missing=new Option("接收设备已断开",chosen);missing.disabled=true;select.append(missing);}select.value=chosen;}
    const pending=b.phase==="pending",sending=b.phase==="sending",online=ready()&&peers.devices.some(p=>p.device_id===chosen&&p.connected);
    select.disabled=!pending||acting;confirm.hidden=!pending;confirm.disabled=!native||!alive||!online||acting;
    cancel.disabled=acting;cancel.textContent=sending?"取消发送":pending?"取消":"关闭";
    count.textContent=`${b.files.length} 个文件 · ${bytes(b.files.reduce((n,f)=>n+f.size,0))}`;
    const identity=JSON.stringify(b.files.map(f=>[f.name,f.size]));
    if(fileKey!==identity){fileKey=identity;list.replaceChildren(...b.files.map(f=>{const row=document.createElement("li"),info=document.createElement("span"),name=document.createElement("strong"),size=document.createElement("small"),state=document.createElement("span");name.textContent=f.name;name.title=f.name;size.textContent=bytes(f.size);info.append(name,size);state.className="shell-send-file-state";row.append(info,state);return row;}));}
    list.querySelectorAll<HTMLElement>(".shell-send-file-state").forEach((state,index)=>{const f=b.files[index];state.textContent=phase[f.phase]||"待发送";state.dataset.phase=f.phase;});
    progress.hidden=!sending;const total=b.files.reduce((n,f)=>n+f.size,0),done=b.files.reduce((n,f)=>n+(f.phase==="completed"?f.size:Math.min(f.bytes,f.size)),0);progress.value=total?Math.min(100,done/total*100):b.done/b.files.length*100;
    note.textContent=error||(!alive?"状态暂不可用，正在重连":pending?peers.devices.some(p=>p.connected)&&ready()?"": "连接设备后可发送":b.detail);
    if(!dialog.open&&!document.querySelector("dialog[open]")){lastFocus=document.activeElement instanceof HTMLElement?document.activeElement:null;dialog.showModal();if(pending)select.focus();else cancel.focus();}
  }
  async function refresh(){if(!native||disposed||reading)return;reading=true;try{const result=await call<Snapshot>("shell_send_status");if(!disposed){snapshot=result;alive=true;render();}}catch{if(!disposed){alive=false;render();}}finally{reading=false;}}
  async function action(command:string,args:Record<string,unknown>){if(acting||disposed)return;acting=true;error="";render();try{await call(command,args);}catch(e){if(!disposed)error=String(e);}finally{if(!disposed){acting=false;await refresh();render();}}}
  select.onchange=()=>{chosen=select.value;error="";render();};
  confirm.onclick=()=>{const b=snapshot?.batch;if(!b||confirm.disabled)return;void action("shell_send_confirm",{id:b.id,device:chosen});};
  async function close(){const b=snapshot?.batch;if(!b||acting)return;if(b.phase==="sending"){await action("shell_send_cancel",{id:b.id});return;}await action("shell_send_dismiss",{id:b.id});}
  cancel.onclick=()=>void close();dialog.addEventListener("cancel",event=>{event.preventDefault();void close();});
  toggle.onchange=async()=>{if(configuring)return;configuring=true;settingError.hidden=true;const enabled=toggle.checked;render();try{await call("shell_send_configure",{enabled});}catch(e){if(!disposed){settingError.textContent=String(e);settingError.hidden=false;notify(String(e));}}finally{if(!disposed){configuring=false;await refresh();}}};
  const unsubscribe=context.subscribe(render);render();void refresh();const timer=setInterval(()=>void refresh(),750);
  return{dispose(){disposed=true;clearInterval(timer);unsubscribe();toggle.onchange=null;dialog.remove();}};
}
