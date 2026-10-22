// Explicit presentation fixture; never imported by production or used as device evidence.
import '../src/style.css';
import '../src/phone-update.css';
const desktop={enabled:true,phase:'downloading',detail:'正在下载新版',version:'0.2.4',downloaded:37*1024*1024,total:100*1024*1024,target_version:null as string|null,notice:0};
const phone={phase:'preparing',detail:'正在传送手机新版',phone:'测试手机',current:'0.2.3',target:'0.2.4',offer:0};
Object.assign(window,{isTauri:true,__updateChecks:0,__updateInstalls:[] as string[],__updateConfigurations:[] as boolean[],__updates:{desktop,phone},__TAURI_INTERNALS__:{invoke:async(command:string,args:any)=>{
  if(command==='desktop_update_status')return desktop;
  if(command==='desktop_update_check'){(window as any).__updateChecks++;return null;}
  if(command==='desktop_update_install'){(window as any).__updateInstalls.push(args.version);desktop.phase='installing';return null;}
  if(command==='desktop_update_configure'){desktop.enabled=args.enabled;(window as any).__updateConfigurations.push(args.enabled);return desktop;}
  if(command==='phone_update_status')return phone;
  return null;
}}});
const {mountDesktopUpdate}=await import('../src/desktop-update');
const {mountPhoneUpdate}=await import('../src/phone-update');
mountDesktopUpdate(document.querySelector('#desktop')!,()=>{});mountPhoneUpdate(document.querySelector('#phone')!,()=>{});
