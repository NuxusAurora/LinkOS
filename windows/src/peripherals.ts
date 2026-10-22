import { invoke, isTauri } from "@tauri-apps/api/core";
import "./peripherals.css";
import {createPeerContext} from "./peer-context.mjs";
type Entry={id:string;name:string;directory:boolean;size:number;mime:string;modified:number};
type Result={id:string;device:string;op:string;entry?:string;phase:string;detail:string;entries:Entry[];next:number|null;location:string;clipboard:boolean;packets:number;preview:string};
type Device={device_id:string;device_name:string;connected:boolean;transport:string|null};
type Availability={helper:boolean;camera:boolean;audio:{id:number;name:string}[];manual_audio?:{id:number;name:string}[];detail:string};
type PhotoPreview={mime:string;data:string;width:number;height:number};
const terminal=(r:Result)=>["completed","failed","stopped"].includes(r.phase);
export function mountPeripherals(host:HTMLElement,notify:(message:string)=>void,context?:ReturnType<typeof createPeerContext>,onPhoto?:()=>void) {
  host.innerHTML=`<div class="phone-tools-header"><h2>手机工具</h2><label>手机<select class="phone-device" aria-label="使用手机工具的设备"></select></label></div>
    <div class="phone-actions"><button data-op="photo">手机拍照</button><button data-op="camera" class="secondary">使用摄像头</button><button data-op="microphone" class="secondary">使用麦克风</button><button data-op="roots" class="secondary">打开手机文件夹</button></div>
    <p class="phone-route">手机麦克风 → 电脑</p><p class="phone-system-note"></p>
    <div class="phone-driver-help" hidden><p>仅“手机作为电脑麦克风”需要虚拟音频驱动；其他功能无需此驱动，可以跳过。</p><p>推荐使用 VB-CABLE，也可自行安装其他虚拟音频驱动，在高级音频设置中选择其接收端。</p><div class="phone-driver-actions"><button class="secondary phone-driver-website">VB-CABLE 官网下载</button><button class="secondary phone-driver-refresh">安装后重新检测</button></div></div>
    <details class="phone-advanced"><summary>高级音频设置</summary><div class="phone-audio"><label>接收手机声音的设备<select class="phone-audio-device" aria-label="接收手机声音的设备"></select></label><button class="secondary phone-refresh">重新检测</button></div><p class="phone-audio-note"></p></details>
    <p class="phone-live" role="status" aria-live="polite">连接当前手机后可使用</p>
    <img class="phone-preview" alt="手机摄像头实时画面" hidden><div class="phone-running"></div>
    <div class="phone-browser" hidden><div class="phone-folder-nav"><button class="secondary phone-back">返回</button><span class="phone-path"></span><button class="secondary phone-folder-refresh">刷新文件夹</button></div><p class="phone-readonly">文件按需下载到电脑。修改另存电脑，手机原件保留。</p><div class="phone-entries"></div><button class="secondary phone-more" hidden>加载更多</button></div>
    <section class="phone-photo" hidden aria-labelledby="phone-photo-title"><h3 id="phone-photo-title">收到的照片</h3><p class="phone-photo-status" role="status"></p><button class="phone-photo-open secondary" aria-label="打开照片原图" hidden><img class="phone-photo-image" alt="手机拍摄并已保存到电脑的照片"></button><button class="phone-photo-retry secondary" hidden>重新显示</button></section>
    <div class="phone-deliveries"></div>`;
  const el=<T extends HTMLElement>(selector:string)=>host.querySelector<T>(selector)!;
  const select=el<HTMLSelectElement>(".phone-device"),audio=el<HTMLSelectElement>(".phone-audio-device");
  if(context)select.closest("label")!.hidden=true;
  let supported:string[]=[],deviceOptions="",results:Result[]=[],availability:Availability={helper:false,camera:false,audio:[],detail:"正在检测系统外设组件…"};
  let crumbs:{id:string;name:string}[]=[],entries:Entry[]=[],next:number|null=null,browseRequest="",busy=false,generation=0;
  const expectedOpen=new Set<string>(),observed=new Set<string>();
  const flipping=new Map<string,string>();
  let photoId="",photoEpoch=0;
  function clearPhoto(){photoEpoch++;photoId="";el(".phone-photo").hidden=true;el(".phone-photo-open").hidden=true;el<HTMLImageElement>(".phone-photo-image").removeAttribute("src");}
  async function loadPhoto(row:Result){
    const epoch=++photoEpoch;photoId=row.id;const version=generation;
    let announce=!observed.has(row.id);
    const present=()=>{if(announce && epoch===photoEpoch && version===generation){announce=false;onPhoto?.();}};
    el(".phone-photo").hidden=false;el(".phone-photo-open").hidden=true;el(".phone-photo-retry").hidden=true;
    el<HTMLImageElement>(".phone-photo-image").removeAttribute("src");el(".phone-photo-status").textContent="正在显示照片…";
    el(".phone-photo-retry").onclick=()=>void loadPhoto(row);
    try{
      const preview=await invoke<PhotoPreview>("peripheral_photo_preview",{id:row.id});
      if(epoch!==photoEpoch || version!==generation)return;
      const image=el<HTMLImageElement>(".phone-photo-image");
      image.onload=()=>{if(epoch===photoEpoch){el(".phone-photo-status").textContent=row.clipboard?"已复制图片，可以粘贴":row.detail;el(".phone-photo-open").hidden=false;present();}};
      image.onerror=()=>{if(epoch===photoEpoch){el(".phone-photo-status").textContent="照片无法显示，可打开原图";el(".phone-photo-retry").hidden=false;present();}};
      image.src=`data:${preview.mime};base64,${preview.data}`;
      el(".phone-photo-open").onclick=()=>invoke("peripheral_open",{id:row.id,folder:false}).catch(e=>notify(String(e)));
    }catch(e){if(epoch===photoEpoch && version===generation){el(".phone-photo-status").textContent=String(e);el(".phone-photo-retry").hidden=false;present();}}
  }
  function textOption(value:string,text:string){const option=document.createElement("option");option.value=value;option.textContent=text;return option;}
  function controls(){
    host.querySelectorAll<HTMLButtonElement>("[data-op]").forEach(b=>{const op=b.dataset.op!;b.disabled=!select.value || !supported.includes(select.value) || busy || (op==="camera" && !availability.camera) || (op==="microphone" && !audio.value);});
    el(".phone-system-note").textContent=!availability.helper?"手机工具组件不可用":audio.value?"麦克风接收端已选择":!availability.audio.length?"未识别到虚拟音频驱动":"请在高级音频设置选择接收声音的设备";
    el(".phone-driver-help").hidden=!availability.helper || availability.audio.length>0 || !!audio.value;
    el(".phone-audio-note").textContent=availability.detail+"；VB-CABLE 仅为推荐，也可手动选择其他虚拟驱动的接收端。会议软件中请选择该驱动对应的录音端。";
  }
  async function request(op:string,entry="",offset=0){
    if(!isTauri()){notify("手机工具需要在 LinkOS 桌面客户端使用");return "";}
    return invoke<string>("peripheral_request",{device:select.value,op,entry,offset,audio:op!=="camera_flip" && audio.value?Number(audio.value):null});
  }
  async function browse(op:string,entry="",offset=0){
    const version=generation;busy=true;controls();try{const id=await request(op,entry,offset);if(version!==generation)return;browseRequest=id;if(offset===0)entries=[];el(".phone-live").textContent="正在读取手机文件夹…";}catch(e){if(version===generation){notify(String(e));busy=false;controls();}}
  }
  function renderEntries(){
    el(".phone-browser").hidden=false;el(".phone-path").textContent=["手机共享文件夹",...crumbs.map(c=>c.name)].join(" / ");el<HTMLButtonElement>(".phone-back").disabled=crumbs.length===0;
    const list=el(".phone-entries");list.replaceChildren();
    if(entries.length===0){const p=document.createElement("p");p.textContent="没有共享文件。请在手机“设备 → 共享文件夹”中允许文件访问或选择文件夹。";list.append(p);}
    for(const row of entries){
      const button=document.createElement("button");button.className="phone-entry secondary";const name=document.createElement("span");name.textContent=row.name;const meta=document.createElement("small");meta.textContent=row.directory?"文件夹":`${Math.ceil(row.size/1024).toLocaleString()} KB · 打开电脑副本`;button.append(name,meta);
      button.onclick=async()=>{const version=generation;try{if(row.directory){crumbs.push({id:row.id,name:row.name});await browse("list",row.id);}else{const id=await request("fetch",row.id);if(version!==generation)return;expectedOpen.add(id);el(".phone-live").textContent="正在下载，校验完成后打开电脑副本…";}}catch(e){if(version===generation)notify(String(e));}};list.append(button);
    }
    el(".phone-more").hidden=next===null;
  }
  function renderResults(){
    const mine=results.filter(r=>r.device===select.value),running=mine.filter(r=>!terminal(r) && ["camera","microphone","photo","fetch"].includes(r.op));
    const target=el(".phone-running");target.replaceChildren();
    for(const [target,id] of flipping)if(id && mine.some(r=>r.id===id && terminal(r)))flipping.delete(target);
    for(const row of running){const line=document.createElement("div");line.className="phone-task";line.dataset.taskOp=row.op;const text=document.createElement("span");text.textContent=row.detail;line.append(text);
      if(row.op==="camera"){
        const pending=flipping.has(row.id) || mine.some(r=>r.op==="camera_flip" && r.entry===row.id && !terminal(r));
        const flip=document.createElement("button");flip.className="secondary phone-camera-flip";flip.textContent=pending?"翻转中…":"翻转";flip.setAttribute("aria-label","切换前后摄像头");flip.disabled=row.phase!=="streaming" || pending;
        flip.onclick=async()=>{if(flipping.has(row.id))return;const version=generation;flipping.set(row.id,"");renderResults();try{const id=await request("camera_flip",row.id);if(version===generation)flipping.set(row.id,id);}catch(e){if(version===generation){flipping.delete(row.id);notify(String(e));}}renderResults();};line.append(flip);
      }
      const stop=document.createElement("button");stop.className="secondary";stop.textContent="停止";stop.onclick=()=>request("stop",row.id).catch(e=>notify(String(e)));line.append(stop);target.append(line);}
    const frame=mine.find(r=>r.op==="camera" && r.phase==="streaming" && r.preview),image=el<HTMLImageElement>(".phone-preview");image.hidden=!frame;if(frame)image.src=`data:image/jpeg;base64,${frame.preview}`;else image.removeAttribute("src");
    const photo=mine.filter(r=>r.op==="photo" && r.phase==="completed" && r.location).at(-1);
    if(photo && photo.id!==photoId)void loadPhoto(photo);else if(!photo && photoId)clearPhoto();
    const saved=el(".phone-deliveries");saved.replaceChildren();for(const r of mine.filter(r=>r.location).slice(-5)){const line=document.createElement("div");line.className="phone-task";const text=document.createElement("span");text.textContent=r.detail;line.append(text);for(const [label,folder] of [["打开文件",false],["所在文件夹",true]] as const){const b=document.createElement("button");b.className="secondary";b.textContent=label;b.onclick=()=>invoke("peripheral_open",{id:r.id,folder}).catch(e=>notify(String(e)));line.append(b);}if(r.op==="photo"){const b=document.createElement("button");b.className="secondary";b.textContent="复制照片";b.onclick=()=>invoke("peripheral_copy_photo",{id:r.id}).then(()=>notify("已复制图片，可以粘贴")).catch(e=>notify(String(e)));line.append(b);}saved.append(line);}
    for(const r of mine.filter(terminal)){if(observed.has(r.id))continue;observed.add(r.id);if(r.op==="photo" || r.op==="fetch" || r.op==="camera_flip" || r.phase==="failed")notify(r.op==="photo" && r.phase==="completed" && r.clipboard?"已复制图片，可以粘贴":r.detail);if(expectedOpen.delete(r.id) && r.phase==="completed" && r.location)invoke("peripheral_open",{id:r.id,folder:false}).catch(e=>notify(String(e)));}
    const row=mine.find(r=>r.id===browseRequest);if(row && terminal(row)){busy=false;browseRequest="";if(row.phase==="completed"){entries.push(...row.entries);next=row.next;renderEntries();}else{el(".phone-live").textContent=row.detail;}controls();}
  }
  async function update(){if(!isTauri())return;try{
    const [sessions,snapshot]=await Promise.all([invoke<{devices:Device[]}>("session_status"),invoke<{devices:string[];requests:Result[]}>("peripheral_status")]);supported=snapshot.devices;results=snapshot.requests;
    const connected=sessions.devices.filter(d=>d.connected),choices=context?sessions.devices:connected;const chosen=context?.snapshot().selected;const signature=JSON.stringify(choices.map(d=>[d.device_id,d.device_name]))+chosen;
    if(signature!==deviceOptions){deviceOptions=signature;const current=select.value;select.replaceChildren(...choices.map(d=>textOption(d.device_id,d.device_name)));if(choices.length===0)select.append(textOption("","没有已连接手机"));else if(chosen!==undefined)select.value=chosen;else if(choices.some(d=>d.device_id===current))select.value=current;if(select.value!==current)resetTarget();}
    controls();renderResults();
  }catch(e){el(".phone-live").textContent=String(e);}}
  async function refresh(){if(isTauri())try{availability=await invoke<Availability>("peripheral_devices");const value=audio.value,manual=availability.manual_audio??[];audio.replaceChildren(textOption("","选择虚拟音频输出端"),...availability.audio.map(d=>textOption(String(d.id),d.name)));if(manual.length){const group=document.createElement("optgroup");group.label="其他输出（仅选择虚拟驱动接收端）";group.append(...manual.map(d=>textOption(String(d.id),d.name)));audio.append(group);}if([...availability.audio,...manual].some(d=>String(d.id)===value))audio.value=value;else if(availability.audio.length===1)audio.value=String(availability.audio[0].id);controls();}catch(e){notify(String(e));}}
  host.querySelectorAll<HTMLButtonElement>("[data-op]").forEach(b=>b.onclick=async()=>{const version=generation;try{if(b.dataset.op==="roots"){crumbs=[];await browse("roots");}else{await request(b.dataset.op!);if(version===generation)el(".phone-live").textContent=b.dataset.op==="photo"?"正在打开手机相机":"正在开启手机采集";}}catch(e){if(version===generation)notify(String(e));}});
  el(".phone-back").onclick=()=>{crumbs.pop();const parent=crumbs.at(-1);browse(parent?"list":"roots",parent?.id);};
  el(".phone-folder-refresh").onclick=()=>{const parent=crumbs.at(-1);browse(parent?"list":"roots",parent?.id);};
  el(".phone-more").onclick=()=>{const parent=crumbs.at(-1);if(next!==null)browse(parent?"list":"roots",parent?.id,next);};
  function resetTarget(){generation++;clearPhoto();crumbs=[];entries=[];browseRequest="";busy=false;flipping.clear();expectedOpen.clear();el(".phone-browser").hidden=true;el(".phone-live").textContent="选择操作即可开始";controls();renderResults();}
  select.onchange=()=>{context?.select(select.value);resetTarget();};audio.onchange=controls;el(".phone-refresh").onclick=refresh;
  el(".phone-driver-refresh").onclick=refresh;
  el<HTMLButtonElement>(".phone-driver-website").onclick=async()=>{const button=el<HTMLButtonElement>(".phone-driver-website");if(button.disabled)return;button.disabled=true;try{await invoke("peripheral_driver_website");}catch(e){notify(String(e));}finally{button.disabled=false;}};
  const unsubscribe=context?.subscribe(state=>{if(select.value===state.selected)return;const peer=state.devices.find(d=>d.device_id===state.selected);select.replaceChildren(textOption(state.selected,peer?.device_name??"尚未连接"));resetTarget();});
  controls();void refresh();void update();let timer:ReturnType<typeof setTimeout>;let disposed=false;const loop=async()=>{await update();if(!disposed)timer=setTimeout(loop,700);};timer=setTimeout(loop,700);window.addEventListener("beforeunload",()=>{disposed=true;clearTimeout(timer);unsubscribe?.();},{once:true});
  return {show(mode:"media"|"folders"){host.dataset.mode=mode;}};
}
