import {invoke,isTauri} from "@tauri-apps/api/core";
type Snapshot={phase:string;detail:string;devices:{serial:string;name:string;state:string}[];serial:string};
type Qr={svg:string;expires:number};
export function mountUsb(host:HTMLElement,notify:(message:string)=>void){
  host.innerHTML=`<p>连接数据线，在手机开启 USB 调试并确认授权。</p><p role="status" aria-live="polite" data-usb-status>尚未连接</p>
    <div class="pairing-actions"><button class="secondary" data-usb="prepare">准备组件</button><button class="secondary" data-usb="refresh">刷新设备</button></div>
    <label for="usb-device">USB 设备</label><select id="usb-device" aria-label="USB 设备"><option value="">请选择设备</option></select>
    <div class="pairing-actions"><button data-usb="start">连接 USB</button><button class="secondary" data-usb="stop">停止</button><button class="secondary" data-usb="qr">首次绑定</button></div>
    <p data-usb-qr-hint hidden></p><img data-usb-qr alt="使用手机 LinkOS 扫码绑定 USB" width="280" height="280" hidden>`;
  const select=host.querySelector<HTMLSelectElement>("select")!,status=host.querySelector<HTMLElement>("[data-usb-status]")!;
  const qr=host.querySelector<HTMLImageElement>("[data-usb-qr]")!,hint=host.querySelector<HTMLElement>("[data-usb-qr-hint]")!;
  let busy=false,value:Snapshot|undefined,expires=0,devices="";
  const native=isTauri();
  function clearQr(){qr.hidden=true;qr.removeAttribute("src");hint.hidden=true;hint.textContent="";expires=0;}
  function controls(){
    const working=busy || ["preparing","busy"].includes(value?.phase??"");
    const active=value?.phase==="active";
    host.querySelectorAll<HTMLButtonElement>("[data-usb]").forEach(button=>{
      const action=button.dataset.usb;
      button.disabled=!native || busy || (action!=="stop" && (working || !value || (active && action!=="qr"))) || (action==="start" && !select.value) || (action==="qr" && !active);
    });
    select.disabled=!native || working || active;
  }
  function render(next:Snapshot){
    value=next;status.textContent=next.detail;
    const key=JSON.stringify(next.devices);
    if(key!==devices){devices=key;const previous=select.value;select.replaceChildren(new Option("请选择设备",""));
      for(const d of next.devices){const option=new Option(`${d.name} · ${d.serial}${d.state==="device"?"":d.state==="unauthorized"?" · 待手机授权":" · 离线"}`,d.serial);option.disabled=d.state!=="device";select.append(option);}
      if(next.devices.some(d=>d.serial===previous && d.state==="device"))select.value=previous;
    }
    if(next.phase!=="active")clearQr();controls();
  }
  async function refresh(){if(!native || busy)return;try{render(await invoke<Snapshot>("usb_status"));}catch{value=undefined;status.textContent="USB 状态未知";clearQr();controls();}}
  async function action(action:string){if(busy)return;busy=true;controls();try{
    if(action==="qr"){clearQr();const result=await invoke<Qr>("usb_action",{action});expires=result.expires;qr.src=`data:image/svg+xml;base64,${btoa(result.svg)}`;qr.hidden=false;hint.hidden=false;}
    else {clearQr();render(await invoke<Snapshot>("usb_action",{action,serial:action==="start"?select.value:null}));}
  }catch(error){notify(String(error));}finally{busy=false;await refresh();controls();}}
  host.querySelectorAll<HTMLButtonElement>("[data-usb]").forEach(button=>button.addEventListener("click",()=>void action(button.dataset.usb!)));
  select.addEventListener("change",controls);
  const timer=setInterval(()=>{if(expires){const remaining=expires-Math.floor(Date.now()/1000);if(remaining<=0)clearQr();else hint.textContent=`${remaining} 秒后失效；已绑定可在手机选择 USB`;}void refresh();},1000);
  window.addEventListener("beforeunload",()=>{clearInterval(timer);clearQr();},{once:true});
  if(!native)status.textContent="USB 连接需使用 Windows 客户端";
  controls();void refresh();
}
