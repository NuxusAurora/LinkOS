import { invoke, isTauri } from "@tauri-apps/api/core";
import "./peripherals.css";
type Entry={id:string;name:string;directory:boolean;size:number;mime:string;modified:number};
type Result={id:string;device:string;op:string;phase:string;detail:string;entries:Entry[];next:number|null;location:string;clipboard:boolean;packets:number;preview:string};
type Device={device_id:string;device_name:string;connected:boolean;transport:string|null};
type Availability={helper:boolean;camera:boolean;audio:{id:number;name:string}[];detail:string};
const terminal=(r:Result)=>["completed","failed","stopped"].includes(r.phase);
export function mountPeripherals(host:HTMLElement,notify:(message:string)=>void) {
  host.innerHTML=`<div class="phone-tools-header"><h2>手机工具</h2><label>手机<select class="phone-device" aria-label="使用手机工具的设备"></select></label></div>
    <div class="phone-actions"><button data-op="photo">手机拍照</button><button data-op="camera" class="secondary">使用摄像头</button><button data-op="microphone" class="secondary">使用麦克风</button><button data-op="roots" class="secondary">打开手机文件夹</button></div>
    <div class="phone-audio"><label>虚拟音频输出端<select class="phone-audio-device" aria-label="虚拟音频输出端"></select></label><button class="secondary phone-refresh">刷新组件</button></div>
    <p class="phone-system-note"></p><p class="phone-live" role="status" aria-live="polite">连接支持手机工具的新版本 LinkOS 手机</p>
    <img class="phone-preview" alt="手机摄像头实时画面" hidden><div class="phone-running"></div>
    <div class="phone-browser" hidden><div class="phone-folder-nav"><button class="secondary phone-back">返回</button><span class="phone-path"></span><button class="secondary phone-folder-refresh">刷新文件夹</button></div><p class="phone-readonly">文件按需下载到电脑。修改另存电脑，手机原件保留。</p><div class="phone-entries"></div><button class="secondary phone-more" hidden>加载更多</button></div>
    <div class="phone-deliveries"></div>`;
  const el=<T extends HTMLElement>(selector:string)=>host.querySelector<T>(selector)!;
  const select=el<HTMLSelectElement>(".phone-device"),audio=el<HTMLSelectElement>(".phone-audio-device");
  let supported:string[]=[],deviceOptions="",results:Result[]=[],availability:Availability={helper:false,camera:false,audio:[],detail:"正在检测系统外设组件…"};
  let crumbs:{id:string;name:string}[]=[],entries:Entry[]=[],next:number|null=null,browseRequest="",busy=false;
  const expectedOpen=new Set<string>(),observed=new Set<string>();
  function textOption(value:string,text:string){const option=document.createElement("option");option.value=value;option.textContent=text;return option;}
  function controls(){
    host.querySelectorAll<HTMLButtonElement>("[data-op]").forEach(b=>{const op=b.dataset.op!;b.disabled=!select.value || !supported.includes(select.value) || busy || (op==="camera" && !availability.camera) || (op==="microphone" && !audio.value);});
    el(".phone-system-note").textContent=availability.detail+(availability.audio.length?"；会议软件的麦克风请选择对应录音端（例如 CABLE Output）。":"；麦克风需要安装已签名虚拟音频设备（例如 VB-CABLE）。");
  }
  async function request(op:string,entry="",offset=0){
    if(!isTauri()){notify("手机工具需要在 LinkOS 桌面客户端使用");return "";}
    return invoke<string>("peripheral_request",{device:select.value,op,entry,offset,audio:audio.value?Number(audio.value):null});
  }
  async function browse(op:string,entry="",offset=0){
    busy=true;controls();try{browseRequest=await request(op,entry,offset);if(offset===0)entries=[];el(".phone-live").textContent="正在读取手机文件夹…";}catch(e){notify(String(e));busy=false;controls();}
  }
  function renderEntries(){
    el(".phone-browser").hidden=false;el(".phone-path").textContent=["手机共享文件夹",...crumbs.map(c=>c.name)].join(" / ");el<HTMLButtonElement>(".phone-back").disabled=crumbs.length===0;
    const list=el(".phone-entries");list.replaceChildren();
    if(entries.length===0){const p=document.createElement("p");p.textContent="没有文件。首次使用请在手机“手机外设与共享文件夹”中选择共享目录。";list.append(p);}
    for(const row of entries){
      const button=document.createElement("button");button.className="phone-entry secondary";const name=document.createElement("span");name.textContent=row.name;const meta=document.createElement("small");meta.textContent=row.directory?"文件夹":`${Math.ceil(row.size/1024).toLocaleString()} KB · 打开电脑副本`;button.append(name,meta);
      button.onclick=async()=>{try{if(row.directory){crumbs.push({id:row.id,name:row.name});await browse("list",row.id);}else{const id=await request("fetch",row.id);expectedOpen.add(id);el(".phone-live").textContent="正在下载，校验完成后打开电脑副本…";}}catch(e){notify(String(e));}};list.append(button);
    }
    el(".phone-more").hidden=next===null;
  }
  function renderResults(){
    const mine=results.filter(r=>r.device===select.value),running=mine.filter(r=>!terminal(r) && ["camera","microphone","photo","fetch"].includes(r.op));
    const target=el(".phone-running");target.replaceChildren();
    for(const row of running){const line=document.createElement("div");line.className="phone-task";const text=document.createElement("span");text.textContent=row.detail;const stop=document.createElement("button");stop.className="secondary";stop.textContent="停止";stop.onclick=()=>request("stop",row.id).catch(e=>notify(String(e)));line.append(text,stop);target.append(line);}
    const frame=mine.find(r=>r.op==="camera" && r.phase==="streaming" && r.preview),image=el<HTMLImageElement>(".phone-preview");image.hidden=!frame;if(frame)image.src=`data:image/jpeg;base64,${frame.preview}`;else image.removeAttribute("src");
    const saved=el(".phone-deliveries");saved.replaceChildren();for(const r of mine.filter(r=>r.location).slice(-5)){const line=document.createElement("div");line.className="phone-task";const text=document.createElement("span");text.textContent=r.detail;line.append(text);for(const [label,folder] of [["打开文件",false],["所在文件夹",true]] as const){const b=document.createElement("button");b.className="secondary";b.textContent=label;b.onclick=()=>invoke("peripheral_open",{id:r.id,folder}).catch(e=>notify(String(e)));line.append(b);}if(r.op==="photo"){const b=document.createElement("button");b.className="secondary";b.textContent="复制照片";b.onclick=()=>invoke("peripheral_copy_photo",{id:r.id}).then(()=>notify("已复制到图片剪贴板")).catch(e=>notify(String(e)));line.append(b);}saved.append(line);}
    for(const r of mine.filter(terminal)){if(observed.has(r.id))continue;observed.add(r.id);if(r.op==="photo" || r.op==="fetch" || r.phase==="failed")notify(r.detail);if(expectedOpen.delete(r.id) && r.phase==="completed" && r.location)invoke("peripheral_open",{id:r.id,folder:false}).catch(e=>notify(String(e)));}
    const row=mine.find(r=>r.id===browseRequest);if(row && terminal(row)){busy=false;browseRequest="";if(row.phase==="completed"){entries.push(...row.entries);next=row.next;renderEntries();}else{el(".phone-live").textContent=row.detail;}controls();}
  }
  async function update(){if(!isTauri())return;try{
    const [sessions,snapshot]=await Promise.all([invoke<{devices:Device[]}>("session_status"),invoke<{devices:string[];requests:Result[]}>("peripheral_status")]);supported=snapshot.devices;results=snapshot.requests;
    const connected=sessions.devices.filter(d=>d.connected);const signature=JSON.stringify(connected.map(d=>[d.device_id,d.device_name]));
    if(signature!==deviceOptions){deviceOptions=signature;const current=select.value;select.replaceChildren(...connected.map(d=>textOption(d.device_id,d.device_name)));if(connected.length===0)select.append(textOption("","没有已连接手机"));else if(connected.some(d=>d.device_id===current))select.value=current;if(select.value!==current){crumbs=[];entries=[];browseRequest="";busy=false;el(".phone-browser").hidden=true;}}
    controls();renderResults();
  }catch(e){el(".phone-live").textContent=String(e);}}
  async function refresh(){if(isTauri())try{availability=await invoke<Availability>("peripheral_devices");const value=audio.value;audio.replaceChildren(textOption("","选择虚拟音频输出端"),...availability.audio.map(d=>textOption(String(d.id),d.name)));if(availability.audio.some(d=>String(d.id)===value))audio.value=value;else if(availability.audio.length===1)audio.value=String(availability.audio[0].id);controls();}catch(e){notify(String(e));}}
  host.querySelectorAll<HTMLButtonElement>("[data-op]").forEach(b=>b.onclick=async()=>{try{if(b.dataset.op==="roots"){crumbs=[];await browse("roots");}else{await request(b.dataset.op!);el(".phone-live").textContent="请求已发送，请在手机确认或拍照";}}catch(e){notify(String(e));}});
  el(".phone-back").onclick=()=>{crumbs.pop();const parent=crumbs.at(-1);browse(parent?"list":"roots",parent?.id);};
  el(".phone-folder-refresh").onclick=()=>{const parent=crumbs.at(-1);browse(parent?"list":"roots",parent?.id);};
  el(".phone-more").onclick=()=>{const parent=crumbs.at(-1);if(next!==null)browse(parent?"list":"roots",parent?.id,next);};
  select.onchange=()=>{crumbs=[];entries=[];browseRequest="";busy=false;el(".phone-browser").hidden=true;controls();renderResults();};audio.onchange=controls;el(".phone-refresh").onclick=refresh;
  controls();void refresh();void update();let timer:ReturnType<typeof setTimeout>;const loop=async()=>{await update();timer=setTimeout(loop,700);};timer=setTimeout(loop,700);window.addEventListener("beforeunload",()=>clearTimeout(timer),{once:true});
}
