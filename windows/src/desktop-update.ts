import {invoke,isTauri} from "@tauri-apps/api/core";
import {mountUpdateProgress,type UpdateProgressState} from "./update-progress";
type Status=UpdateProgressState&{enabled:boolean;version:string};
export function mountDesktopUpdate(host:HTMLElement,notify:(message:string)=>void){
  host.innerHTML='<section class="phone-update" aria-label="电脑应用更新"><div><h3>电脑应用更新</h3><p data-update-status role="status">正在读取更新状态…</p><div data-update-progress></div></div><label><input type="checkbox" data-auto-update> 自动更新</label></section>';
  const status=host.querySelector<HTMLElement>('[data-update-status]')!,toggle=host.querySelector<HTMLInputElement>('[data-auto-update]')!;
  let disposed=false,busy=false;
  const progress=mountUpdateProgress(host.querySelector<HTMLElement>('[data-update-progress]')!);
  async function refresh(){if(!isTauri()||disposed||busy)return;busy=true;try{const s=await invoke<Status>('desktop_update_status');if(!disposed){status.textContent=s.detail;progress(s);toggle.checked=s.enabled;toggle.disabled=false;}}catch{if(!disposed){status.textContent='更新状态暂不可用';progress({phase:'failed',detail:status.textContent});toggle.disabled=true;}}finally{busy=false;}}
  toggle.onchange=async()=>{toggle.disabled=true;try{await invoke('desktop_update_configure',{enabled:toggle.checked});}catch(error){notify(String(error));}finally{toggle.disabled=false;void refresh();}};
  if(!isTauri()){status.textContent='请在 LinkOS 中查看';toggle.disabled=true;}
  const timer=setInterval(()=>void refresh(),500);window.addEventListener('beforeunload',()=>{disposed=true;clearInterval(timer);},{once:true});void refresh();
}
