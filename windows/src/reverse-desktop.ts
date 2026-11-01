import {invoke,isTauri} from "@tauri-apps/api/core";
export function mountReverseDesktop(host:HTMLElement,notify:(s:string)=>void){
  host.innerHTML=`<section class="screen-panel" aria-label="手机使用此电脑"><div><h3>手机使用此电脑</h3><p role="status" aria-live="polite">尚未开始</p></div><button class="secondary" hidden>停止控制</button></section>`;
  const text=host.querySelector("p")!,stop=host.querySelector("button")!;let disposed=false,reading=false,busy=false,id="";
  async function update(){if(disposed||reading||!isTauri())return;reading=true;try{const s=await invoke<{id:string;active:boolean;detail:string}>("reverse_desktop_status");if(disposed)return;id=s.id;text.textContent=s.detail||"尚未开始";stop.hidden=!s.active;stop.disabled=busy;}catch{if(!disposed){text.textContent="电脑控制状态不可用";stop.disabled=true;}}finally{reading=false}}
  stop.onclick=async()=>{const current=id;if(busy||!current)return;busy=true;stop.disabled=true;try{await invoke("reverse_desktop_stop",{id:current});}catch{notify("停止失败，请重试");}finally{busy=false;void update()}};
  void update();const timer=setInterval(()=>void update(),500);return{dispose(){disposed=true;clearInterval(timer);stop.onclick=null}};
}
