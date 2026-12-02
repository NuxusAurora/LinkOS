import {invoke,isTauri} from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
type State={device:string|null;group_enabled:boolean;ready:boolean;detail:string};
export function mountClipboard(host:HTMLElement,notice:(text:string)=>void,context:ReturnType<typeof createPeerContext>,onSummary?:(label:string)=>void){
  host.innerHTML='<h2>共享剪贴板</h2><label class="clipboard-choice"><input type="checkbox" class="clipboard-enabled">与组网设备共享</label><p class="clipboard-detail" role="status" aria-live="polite">请先连接手机</p><p class="tool-note">手机复制后轻点后台胶囊，或返回 LinkOS 同步。</p>';
  const toggle=host.querySelector<HTMLInputElement>("input")!,detail=host.querySelector<HTMLElement>(".clipboard-detail")!;
  let state:State={device:null,group_enabled:false,ready:false,detail:""},busy=false,reading=false,disposed=false;
  function render(){
    const {devices}=context.snapshot();
    toggle.checked=state.group_enabled;toggle.disabled=!isTauri()||devices.length===0||busy;
    detail.textContent=state.ready?state.detail:state.group_enabled?"等待开启共享的组网设备":"共享剪贴板已关闭";
    onSummary?.(!toggle.checked?"未开启":state.ready?"已就绪":"等待连接");
  }
  const unsubscribe=context.subscribe(render);
  async function refresh(){if(!isTauri()||reading)return;reading=true;try{state=await invoke<State>("clipboard_status");if(!disposed)render();}catch{detail.textContent="剪贴板状态不可用";toggle.disabled=true;onSummary?.("状态不可用");}finally{reading=false;}}
  toggle.onchange=async()=>{const {selected,devices}=context.snapshot();const device=selected||devices[0]?.device_id,enabled=toggle.checked;busy=true;render();try{await invoke("clipboard_enable",{device,enabled});}catch(e){notice(String(e));}finally{busy=false;await refresh();}};
  void refresh();const timer=setInterval(()=>void refresh(),750);window.addEventListener("beforeunload",()=>{disposed=true;clearInterval(timer);unsubscribe();},{once:true});
}
