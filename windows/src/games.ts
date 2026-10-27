import {invoke,isTauri} from '@tauri-apps/api/core';
type State={installed:boolean;active:boolean;phase:string;detail:string;version?:string|null};
/** Catalog/install state only. Game rules, map and rendering are downloaded separately. */
export function mountGames(root:HTMLElement,notify:(s:string)=>void,call:typeof invoke=invoke,native=isTauri()){
 root.innerHTML='<section class="shell-group"><div class="shell-send-setting"><span><strong>空岛枪战</strong><small role="status" aria-live="polite">未下载</small></span><div class="adb-actions"><button data-game="install">下载游戏</button><button data-game="open" hidden>创建房间</button><button class="secondary" data-game="update" hidden>更新</button><button class="secondary" data-game="stop" hidden>停止</button><button class="secondary" data-game="uninstall" hidden>卸载</button></div></div><p role="alert" class="shell-send-setting-error" hidden></p></section>';
 let state:State={installed:false,active:false,phase:'idle',detail:''},busy=false,disposed=false;
 const status=root.querySelector<HTMLElement>('[role=status]')!,error=root.querySelector<HTMLElement>('[role=alert]')!;
 function render(){if(disposed)return;status.textContent=(busy?'正在处理…':state.detail||(state.installed?'已下载':'未下载'))+(state.installed&&state.version?` · ${state.version}`:'');root.querySelectorAll<HTMLButtonElement>('[data-game]').forEach(b=>{const a=b.dataset.game!;b.hidden=a==='install'?state.installed:a==='open'?!state.installed||state.active:a==='stop'?!state.active:!state.installed;b.disabled=busy||state.phase==='updating'||!native||(a==='update'&&state.active);});}
 async function action(a:string){if(busy||disposed)return;busy=true;error.hidden=true;render();try{state=await call<State>('game_action',{action:a});notify(a==='update'?(state.detail||'游戏已更新'):a==='uninstall'?'游戏已卸载':a==='install'?'游戏已下载':a==='stop'?'游戏已停止':'正在创建房间');}catch(e){if(!disposed){error.textContent=String(e);error.hidden=false;}}finally{busy=false;render();}}
 root.querySelectorAll<HTMLButtonElement>('[data-game]').forEach(b=>b.onclick=()=>{void action(b.dataset.game!);});
 async function refresh(){if(!native||busy||disposed)return;try{state=await call<State>('game_status');render();}catch(e){if(!disposed){error.textContent=String(e);error.hidden=false;}}}
 render();void refresh();const timer=setInterval(()=>void refresh(),1000);return{dispose(){disposed=true;clearInterval(timer);}};
}
