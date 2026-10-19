import {invoke,isTauri} from "@tauri-apps/api/core";
import {mountUpdateProgress} from "./update-progress";
type Status={phase:string;detail:string;phone:string;current:string;target:string;offer:number};
export function mountPhoneUpdate(host:HTMLElement,notify:(text:string)=>void){
  host.innerHTML=`<section class="phone-update" aria-label="手机应用升级"><div><h3>手机应用升级</h3><p id="update-version">配套手机版本</p><p id="update-detail" role="status" aria-live="polite">用 USB 连接手机，电脑会准备配套新版。</p></div><div class="update-actions"><button id="update-install" hidden>安装新版</button><button id="update-check" class="secondary">重新检查</button></div><details><summary>首次连接</summary><p>在手机开启 USB 调试，连接数据线，并允许此电脑调试。检测与传送会自动完成；点击安装后保留原有绑定和数据，系统要求确认时请在手机完成。</p></details></section>`;
  const version=host.querySelector<HTMLElement>("#update-version")!,detail=host.querySelector<HTMLElement>("#update-detail")!,install=host.querySelector<HTMLButtonElement>("#update-install")!,check=host.querySelector<HTMLButtonElement>("#update-check")!;
  const progressHost=document.createElement('div');detail.after(progressHost);const progress=mountUpdateProgress(progressHost);
  let offer=0,pendingInstallOffer=0,busy=false,disposed=false,requesting=false;
  async function refresh(){
    if(disposed||requesting||!isTauri())return;requesting=true;
    try{const s=await invoke<Status>("phone_update_status");if(disposed)return;offer=s.offer;
      if(s.phase!=="ready"||s.offer!==pendingInstallOffer)pendingInstallOffer=0;
      version.textContent=s.phone?`${s.phone} · 当前 ${s.current}${["installed","latest"].includes(s.phase)?"":` → 新版 ${s.target}`}`:`配套手机版本 ${s.target}`;
      detail.textContent=s.detail;progress(s);install.hidden=s.phase!=="ready";install.disabled=busy||!s.offer||pendingInstallOffer===s.offer;check.disabled=busy||pendingInstallOffer!==0||["preparing","installing","checking"].includes(s.phase);
    }catch{if(!disposed){offer=0;detail.textContent="升级状态暂不可用，请重新检查。";progress({phase:'failed',detail:detail.textContent});install.hidden=true;check.disabled=busy;}}finally{requesting=false;}
  }
  async function command(name:string,args?:Record<string,unknown>){if(busy||disposed||pendingInstallOffer)return;busy=true;install.disabled=true;check.disabled=true;
    if(name==="phone_update_install")pendingInstallOffer=offer;
    try{await invoke(name,args);}catch(e){pendingInstallOffer=0;notify(String(e));}finally{busy=false;await refresh();}}
  install.onclick=()=>void command("phone_update_install",{offer});check.onclick=()=>void command("phone_update_refresh");
  const timer=setInterval(()=>void refresh(),1000);window.addEventListener("beforeunload",()=>{disposed=true;clearInterval(timer);},{once:true});
  if(!isTauri()){check.disabled=true;detail.textContent="请在 Windows 完整发布版中使用 USB 升级。";}
  void refresh();
}
