import { invoke, isTauri } from "@tauri-apps/api/core";
export type ScreenSnapshot={id:string;device:string;name:string;phase:string;detail:string;sequence:number|null;width:number;height:number;preview:string};
export function mountScreen(host:HTMLElement,notify:(text:string)=>void){
  host.innerHTML=`<section class="screen-panel" aria-label="屏幕投屏"><div><h3>屏幕投屏</h3><p class="screen-summary" role="status" aria-live="polite">在手机打开“屏幕投屏”，选择这台电脑后开始。</p></div><button class="secondary screen-stop" hidden>停止投屏</button></section>`;
  const detail=host.querySelector<HTMLElement>(".screen-summary")!,stop=host.querySelector<HTMLButtonElement>(".screen-stop")!;
  let current="",disposed=false,busy=false;
  async function update(){if(!isTauri())return;try {
    const row=await invoke<ScreenSnapshot>("screen_status");if(disposed)return;current=row.id;
    detail.textContent=row.name?`${row.name} · ${row.detail}`:row.detail;stop.hidden=!["starting","streaming"].includes(row.phase);stop.disabled=busy;
  }catch{detail.textContent="暂时无法读取投屏状态";}}
  stop.onclick=async()=>{busy=true;stop.disabled=true;try{await invoke("screen_stop",{id:current});}catch(e){notify(String(e));}finally{busy=false;await update();}};
  let timer:ReturnType<typeof setTimeout>;
  async function loop(){await update();if(!disposed)timer=setTimeout(loop,1000);}
  void loop();window.addEventListener("beforeunload",()=>{disposed=true;clearTimeout(timer);},{once:true});
}
