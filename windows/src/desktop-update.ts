import {invoke,isTauri} from "@tauri-apps/api/core";
import {mountUpdateProgress,type UpdateProgressState} from "./update-progress";
import {mountReleaseNotes,releaseNoteText} from './release-notes.mjs';
import {bundledReleaseNotes} from './release-notes-source';
type Status=UpdateProgressState&{enabled:boolean;version:string;target_version?:string;notice?:number;notes?:string};
const working=(phase:string)=>['checking','downloading','rebuilding','verifying','installing'].includes(phase);
export function mountDesktopUpdate(host:HTMLElement,notify:(message:string)=>void){
  host.innerHTML='<section class="phone-update" aria-label="电脑应用更新"><div><h3>电脑应用更新</h3><p data-current-version>当前版本：读取中…</p><p data-update-status role="status">正在读取更新状态…</p><div data-update-progress></div></div><div class="update-actions"><button type="button" data-check-update>检查更新</button><button type="button" data-install-update hidden>更新</button><label><input type="checkbox" data-auto-update> 自动更新</label></div></section>';
  const targetNotes=document.createElement('section');targetNotes.className='target-release-notes';targetNotes.hidden=true;targetNotes.setAttribute('aria-label','本次更新');targetNotes.innerHTML='<h4 data-target-title></h4><p class="release-notes-body" data-target-notes></p>';host.querySelector('[data-update-progress]')!.after(targetNotes);
  const notes=document.createElement('div');host.append(notes);mountReleaseNotes(notes,bundledReleaseNotes);
  const status=host.querySelector<HTMLElement>('[data-update-status]')!,version=host.querySelector<HTMLElement>('[data-current-version]')!,check=host.querySelector<HTMLButtonElement>('[data-check-update]')!,install=host.querySelector<HTMLButtonElement>('[data-install-update]')!,toggle=host.querySelector<HTMLInputElement>('[data-auto-update]')!;
  const dialog=document.createElement('dialog');dialog.className='update-dialog';dialog.setAttribute('aria-labelledby','update-dialog-title');
  dialog.innerHTML='<h2 id="update-dialog-title">已检测到新版本</h2><p data-new-version></p><div class="update-dialog-notes"><h3>本次更新</h3><p class="release-notes-body" data-prompt-notes></p></div><div class="update-dialog-actions"><button type="button" data-later autofocus>稍后</button><button type="button" data-update>更新</button></div>';
  document.body.append(dialog);
  let disposed=false,busy=false,commandPending=false,shownNotice=0,latest:Status|undefined,promptVersion='';
  const progress=mountUpdateProgress(host.querySelector<HTMLElement>('[data-update-progress]')!);
  async function update(target:string){if(commandPending||!target)return;dialog.close();commandPending=true;install.disabled=true;check.disabled=true;try{await invoke('desktop_update_install',{version:target});}catch(error){notify(String(error));}finally{commandPending=false;void refresh();}}
  dialog.querySelector<HTMLButtonElement>('[data-later]')!.onclick=()=>dialog.close();
  dialog.querySelector<HTMLButtonElement>('[data-update]')!.onclick=()=>void update(promptVersion);
  async function refresh(){
    if(!isTauri()||disposed||busy)return;busy=true;
    try{const s=await invoke<Status>('desktop_update_status');if(disposed)return;latest=s;
      status.textContent=s.detail;version.textContent=`当前版本：${s.version}`;progress(s);toggle.checked=s.enabled;toggle.disabled=commandPending;
      const body=bundledReleaseNotes.find(note=>note.version===s.target_version)?.text||releaseNoteText(s.notes??'')||'本次更新暂无说明';
      targetNotes.hidden=!s.target_version;targetNotes.querySelector('[data-target-title]')!.textContent=`本次更新 · ${s.target_version??''}`;targetNotes.querySelector('[data-target-notes]')!.textContent=body;
      check.disabled=commandPending||working(s.phase);install.hidden=!s.target_version;install.disabled=check.disabled;
      const anotherDialog=Array.from(document.querySelectorAll('dialog[open]')).some(other=>other!==dialog);
      if(s.phase==='available'&&s.target_version&&(s.notice??0)>shownNotice&&!anotherDialog){shownNotice=s.notice!;promptVersion=s.target_version;dialog.querySelector<HTMLElement>('[data-new-version]')!.textContent=`LinkOS ${promptVersion}`;dialog.querySelector('[data-prompt-notes]')!.textContent=body;if(!dialog.open)dialog.showModal();}
      if(dialog.open&&s.phase!=='available')dialog.close();
    }catch{if(!disposed){status.textContent='更新状态暂不可用';progress({phase:'failed',detail:status.textContent});toggle.disabled=true;check.disabled=true;install.disabled=true;dialog.close();}}finally{busy=false;}
  }
  install.onclick=()=>void update(latest?.target_version??'');
  check.onclick=async()=>{if(commandPending)return;commandPending=true;check.disabled=true;try{await invoke('desktop_update_check');}catch(error){notify(String(error));}finally{commandPending=false;void refresh();}};
  toggle.onchange=async()=>{if(commandPending)return;commandPending=true;toggle.disabled=true;try{await invoke('desktop_update_configure',{enabled:toggle.checked});}catch(error){notify(String(error));}finally{commandPending=false;void refresh();}};
  if(!isTauri()){status.textContent='请在 LinkOS 中查看';version.textContent='当前版本：仅客户端内可用';toggle.disabled=true;check.disabled=true;}
  const timer=setInterval(()=>void refresh(),500);window.addEventListener('beforeunload',()=>{disposed=true;clearInterval(timer);dialog.remove();},{once:true});void refresh();
}
