import {invoke,isTauri} from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
type State={device:string|null;ready:boolean;detail:string};
export function mountClipboard(host:HTMLElement,notice:(text:string)=>void,context:ReturnType<typeof createPeerContext>,onSummary?:(label:string)=>void){
  host.innerHTML='<h2>共享剪贴板</h2><label class="clipboard-choice"><input type="checkbox" class="clipboard-enabled">与当前手机共享</label><p class="clipboard-detail" role="status" aria-live="polite">请先连接手机</p><p class="tool-note">手机复制后轻点后台胶囊，或返回 LinkOS 同步。</p>';
  const toggle=host.querySelector<HTMLInputElement>("input")!,detail=host.querySelector<HTMLElement>(".clipboard-detail")!;
  let state:State={device:null,ready:false,detail:""},busy=false,reading=false,disposed=false;
  function render(){
    const {selected,devices}=context.snapshot();const peer=devices.find(d=>d.device_id===selected);
    toggle.checked=Boolean(selected)&&state.device===selected;toggle.disabled=!isTauri()||!peer?.connected||busy;
    detail.textContent=!peer?.connected?"连接当前手机后可开启":toggle.checked?state.detail:"当前手机未开启共享剪贴板";
    onSummary?.(!toggle.checked?"未开启":!peer?.connected?"等待连接":state.ready?"已就绪":"等待手机开启");
  }
  const unsubscribe=context.subscribe(render);
  async function refresh(){if(!isTauri()||reading)return;reading=true;try{state=await invoke<State>("clipboard_status");if(!disposed)render();}catch{detail.textContent="剪贴板状态不可用";toggle.disabled=true;onSummary?.("状态不可用");}finally{reading=false;}}
  toggle.onchange=async()=>{const device=context.snapshot().selected,enabled=toggle.checked;busy=true;render();try{await invoke("clipboard_enable",{device,enabled});}catch(e){notice(String(e));}finally{busy=false;await refresh();}};
  void refresh();const timer=setInterval(()=>void refresh(),750);window.addEventListener("beforeunload",()=>{disposed=true;clearInterval(timer);unsubscribe();},{once:true});
}
