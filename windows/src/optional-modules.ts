import {invoke,isTauri} from "@tauri-apps/api/core";
type State={installed:boolean;active:boolean;phase:string;detail:string};
/** Optional install actions only. No controller UI or gamepad state is bundled here. */
export function mountOptionalModules(root:HTMLElement,notify:(s:string)=>void,call:typeof invoke=invoke,native=isTauri()){
  root.innerHTML=`<div class="shell-send-setting"><span>手机手柄<small role="status" aria-live="polite"></small></span><div class="adb-actions"><button type="button" data-module="install">下载组件</button><button type="button" class="secondary" data-module="setup" hidden>组件设置</button><button type="button" class="secondary" data-module="stop" hidden>停止</button><button type="button" class="secondary" data-module="uninstall" hidden>卸载</button></div></div><p class="shell-send-setting-error" role="alert" hidden></p>`;
  let disposed=false,busy=false,state:State|null=null;
  const status=root.querySelector("small")!,error=root.querySelector<HTMLParagraphElement>("p")!;
  function render(){if(disposed)return;status.textContent=busy?"正在处理…":!native?"电脑客户端可用":state?.detail||(state?.installed?"已安装":"未安装");root.querySelectorAll<HTMLButtonElement>("[data-module]").forEach(b=>{const action=b.dataset.module;b.hidden=action==="install"?Boolean(state?.installed):action==="stop"?!state?.active:!state?.installed;b.disabled=busy||!native;});}
  async function refresh(){if(disposed||!native||busy)return;try{state=await call<State>("optional_module_status");render();}catch{status.textContent="暂不可用";}}
  async function act(action:string){if(busy||disposed)return;busy=true;error.hidden=true;render();try{state=await call<State>("optional_module_action",{action});notify(action==="uninstall"?"手柄组件已卸载":action==="install"?"手柄组件已安装":action==="setup"?"组件设置已打开":"手柄已停止");}catch(e){error.textContent=String(e);error.hidden=false;}finally{busy=false;render();}}
  root.querySelectorAll<HTMLButtonElement>("[data-module]").forEach(b=>b.onclick=()=>{const action=b.dataset.module!;if(action==="uninstall"&&!window.confirm("卸载电脑手柄组件？"))return;void act(action);});
  render();void refresh();const timer=setInterval(()=>void refresh(),1500);
  return{dispose(){disposed=true;clearInterval(timer);root.querySelectorAll<HTMLButtonElement>("[data-module]").forEach(b=>b.onclick=null);}};
}
