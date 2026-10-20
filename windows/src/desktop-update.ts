import {invoke,isTauri} from "@tauri-apps/api/core";
import {mountUpdateProgress,type UpdateProgressState} from "./update-progress";
type Status=UpdateProgressState&{enabled:boolean;version:string};
export function mountDesktopUpdate(host:HTMLElement,notify:(message:string)=>void){
  host.innerHTML='<section class="phone-update" aria-label="电脑应用更新"><div><h3>电脑应用更新</h3><p data-current-version>当前版本：读取中…</p><p data-update-status role="status">正在读取更新状态…</p><div data-update-progress></div></div><div class="update-actions"><button type="button" data-check-update>检查更新</button><label><input type="checkbox" data-auto-update> 自动更新</label></div></section>';
  const status=host.querySelector<HTMLElement>('[data-update-status]')!,version=host.querySelector<HTMLElement>('[data-current-version]')!,check=host.querySelector<HTMLButtonElement>('[data-check-update]')!,toggle=host.querySelector<HTMLInputElement>('[data-auto-update]')!;
  let disposed=false,busy=false;
  const progress=mountUpdateProgress(host.querySelector<HTMLElement>('[data-update-progress]')!);
  async function refresh(){if(!isTauri()||disposed||busy)return;busy=true;try{const s=await invoke<Status>('desktop_update_status');if(!disposed){status.textContent=s.detail;version.textContent=`当前版本：${s.version}`;progress(s);toggle.checked=s.enabled;toggle.disabled=false;check.disabled=['checking','downloading','rebuilding','verifying','waiting_idle','installing'].includes(s.phase);}}catch{if(!disposed){status.textContent='更新状态暂不可用';progress({phase:'failed',detail:status.textContent});toggle.disabled=true;check.disabled=true;}}finally{busy=false;}}
  check.onclick=async()=>{check.disabled=true;try{await invoke('desktop_update_check');}catch(error){notify(String(error));}finally{void refresh();}};
  toggle.onchange=async()=>{toggle.disabled=true;try{await invoke('desktop_update_configure',{enabled:toggle.checked});}catch(error){notify(String(error));}finally{toggle.disabled=false;void refresh();}};
  if(!isTauri()){status.textContent='请在 LinkOS 中查看';version.textContent='当前版本：仅客户端内可用';toggle.disabled=true;check.disabled=true;}
  const timer=setInterval(()=>void refresh(),500);window.addEventListener('beforeunload',()=>{disposed=true;clearInterval(timer);},{once:true});void refresh();
}
