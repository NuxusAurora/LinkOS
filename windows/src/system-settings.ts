import {invoke,isTauri} from "@tauri-apps/api/core";
import "./system-settings.css";
type Startup={enabled:boolean;available:boolean;registered:boolean;detail:string};
type Adb={enabled:boolean;phase:string;detail:string;active:string;devices:{serial:string;name:string;state:string}[]};
type Snapshot={startup:Startup;adb:Adb};
/** UI owns drafts only. OS registration, device validation and processes belong to native services. */
export function mountSystemSettings(root:HTMLElement,notify:(message:string)=>void,call:typeof invoke=invoke,native=isTauri()){
  root.innerHTML=`<label class="shell-send-setting"><span>开机自启动<small data-startup-state></small></span><input data-startup type="checkbox" role="switch" aria-label="开机自启动"></label>
  <label class="shell-send-setting"><span>ADB 控制<small data-adb-state></small></span><input data-adb type="checkbox" role="switch" aria-label="ADB 控制" aria-controls="adb-control-options"></label>
  <div id="adb-control-options" class="adb-options" hidden>
    <div class="adb-actions"><button type="button" class="secondary" data-action="prepare">准备组件</button><button type="button" class="secondary" data-action="refresh">刷新设备</button></div>
    <label class="adb-field">控制设备<select aria-label="ADB 控制设备"><option value="">选择设备</option></select></label>
    <div class="adb-actions"><button type="button" data-action="start">开始控制</button><button type="button" class="secondary" data-action="stop">停止控制</button></div>
    <details><summary>无线 ADB</summary><form data-pair><label class="adb-field">配对地址<input name="address" placeholder="192.168.1.2:37111" aria-label="无线 ADB 配对地址" required maxlength="21" autocomplete="off" spellcheck="false"></label><label class="adb-field">配对码<input name="code" type="password" inputmode="numeric" pattern="[0-9]{6}" minlength="6" maxlength="6" aria-label="无线 ADB 配对码" required autocomplete="off"></label><button class="secondary" type="submit">配对</button></form>
    <form data-connect><label class="adb-field">连接地址<input name="address" placeholder="192.168.1.2:40555" aria-label="无线 ADB 连接地址" required maxlength="21" autocomplete="off" spellcheck="false"></label><button class="secondary" type="submit">连接</button></form></details>
  </div><p class="shell-send-setting-error" role="status" aria-live="polite" hidden></p>`;
  const find=<T extends HTMLElement>(s:string)=>root.querySelector<T>(s)!;
  const startup=find<HTMLInputElement>("[data-startup]"),adb=find<HTMLInputElement>("[data-adb]"),options=find<HTMLElement>(".adb-options"),select=find<HTMLSelectElement>("select"),error=find<HTMLElement>("p"),pair=find<HTMLFormElement>("[data-pair]"),connect=find<HTMLFormElement>("[data-connect]");
  let snapshot:Snapshot|null=null,disposed=false,reading=false,busy=false,alive=false,deviceKey="";
  function render(){
    if(disposed)return;const s=snapshot?.startup,a=snapshot?.adb,enabled=Boolean(a?.enabled),ready=Boolean(a&&["ready","running"].includes(a.phase));
    startup.checked=Boolean(s?.enabled);startup.disabled=!native||!alive||busy||!s?.available;
    adb.checked=enabled;adb.disabled=!native||!alive;adb.setAttribute("aria-expanded",String(enabled));options.hidden=!enabled;
    find<HTMLElement>("[data-startup-state]").textContent=!native?"电脑客户端可用":!alive?"暂不可用":s?.detail||(s?.registered?"已开启":"已关闭");
    find<HTMLElement>("[data-adb-state]").textContent=!native?"电脑客户端可用":!alive?"暂不可用":a?.detail||(enabled?"已开启":"已关闭");
    const devices=a?.devices||[],key=JSON.stringify(devices);
    if(key!==deviceKey){deviceKey=key;const chosen=select.value;select.replaceChildren(new Option("选择设备",""),...devices.map(d=>{const option=new Option(`${d.name} · ${d.serial}${d.state==="device"?"":d.state==="unauthorized"?" · 待手机授权":" · 离线"}`,d.serial);option.disabled=d.state!=="device";return option;}));select.value=devices.some(d=>d.serial===chosen&&d.state==="device")?chosen:"";}
    select.disabled=busy||!alive||!ready||Boolean(a?.active);
    root.querySelectorAll<HTMLButtonElement>("[data-action]").forEach(b=>{const action=b.dataset.action;b.disabled=!alive||(action==="stop"?!a?.active&&a?.phase!=="preparing":busy||(action==="prepare"?a?.phase==="preparing"||Boolean(a?.active):!ready||(action==="start"?Boolean(a?.active)||!select.value:false)));});
    for(const form of [pair,connect])form.querySelectorAll<HTMLInputElement|HTMLButtonElement>("input,button").forEach(e=>e.disabled=busy||!alive||!ready||Boolean(a?.active));
  }
  async function refresh(){if(!native||disposed||reading)return;reading=true;try{const next=await call<Snapshot>("system_settings_status");if(!disposed){snapshot=next;alive=true;}}catch{if(!disposed)alive=false;}finally{reading=false;render();}}
  async function run(command:string,args:Record<string,unknown>){if(disposed||busy)return;busy=true;error.hidden=true;render();try{await call(command,args);}catch(e){if(!disposed){error.textContent=String(e);error.hidden=false;notify(String(e));}}finally{busy=false;if(!disposed){await refresh();render();}}}
  async function cancel(command:string,args:Record<string,unknown>){error.hidden=true;try{await call(command,args);}catch(e){if(!disposed){error.textContent=String(e);error.hidden=false;}}finally{if(!disposed)await refresh();}}
  startup.onchange=()=>void run("system_startup_configure",{enabled:startup.checked});
  adb.onchange=()=>{if(!adb.checked){pair.reset();void cancel("adb_control_configure",{enabled:false});}else{void run("adb_control_configure",{enabled:true});}};
  select.onchange=render;
  root.querySelectorAll<HTMLButtonElement>("[data-action]").forEach(b=>b.onclick=()=>void (b.dataset.action==="stop"?cancel:run)("adb_control_action",{action:b.dataset.action,serial:b.dataset.action==="start"?select.value:null}));
  pair.onsubmit=e=>{e.preventDefault();const data=new FormData(pair),code=String(data.get("code")||"");(pair.elements.namedItem("code") as HTMLInputElement).value="";void run("adb_control_action",{action:"pair",address:String(data.get("address")||"").trim(),code});};
  connect.onsubmit=e=>{e.preventDefault();void run("adb_control_action",{action:"connect",address:String(new FormData(connect).get("address")||"").trim()});};
  render();void refresh();const timer=setInterval(()=>void refresh(),1000);
  return{dispose(){disposed=true;clearInterval(timer);pair.reset();startup.onchange=null;adb.onchange=null;select.onchange=null;pair.onsubmit=null;connect.onsubmit=null;root.querySelectorAll<HTMLButtonElement>("[data-action]").forEach(b=>b.onclick=null);}};
}
