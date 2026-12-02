import { invoke } from "@tauri-apps/api/core";

type Mode = "off" | "source" | "sink";
type Member = {id:string;name:string;mode:Mode;sink:string;volume:number};
type Status = {mode:Mode;ready:boolean;sink:string;detail:string;members:Member[];headphone_volume:number|null};
type Action = {action:"set_mode";mode:Mode} | {action:"source_volume";device:string;value:number} | {action:"headphone_volume";value:number};

export function mountGroupAudio(host:HTMLElement,notify:(text:string)=>void){
  host.innerHTML=`<label>本机参与组网共享<select aria-label="本机参与组网共享">
    <option value="off">关闭</option><option value="source">将电脑声音发到耳机</option><option value="sink">在本机耳机中混播</option>
  </select></label><p class="audio-status" role="status"></p><div class="group-sources"></div>`;
  const mode=host.querySelector("select")!;
  const detail=host.querySelector("p")!;
  const sources=host.querySelector<HTMLElement>(".group-sources")!;
  const sliders=new Map<string,{label:HTMLLabelElement;caption:HTMLSpanElement;input:HTMLInputElement}>();
  let active=false,busy=false,revision=0;
  const volumeRow=(key:string,title:string,value:number,change:(v:number)=>Action)=>{
    let row=sliders.get(key);
    if(!row){
      const label=document.createElement("label"),caption=document.createElement("span"),input=document.createElement("input");
      input.type="range";input.min="0";input.max="100";
      input.oninput=()=>{caption.textContent=`${input.getAttribute("aria-label")} · ${input.value}%`;};
      input.onchange=()=>{void act(change(Number(input.value)));};
      label.append(caption,input);sources.append(label);row={label,caption,input};sliders.set(key,row);
    }
    row.input.setAttribute("aria-label",title);
    if(document.activeElement!==row.input){row.input.value=String(value);row.caption.textContent=`${title} · ${value}%`;}
  };
  const paint=(state:Status)=>{
    active=state.mode!=="off";mode.value=state.mode;
    const target=state.members.find(p=>p.id===state.sink);
    detail.hidden=!state.detail;
    detail.textContent=target?`${state.detail} · ${target.name}`:state.detail;
    const visible=new Set<string>();
    if(state.mode==="sink" && state.ready){
      if(state.headphone_volume!==null){
        visible.add("local");
        volumeRow("local","本机耳机音量",state.headphone_volume,value=>({action:"headphone_volume",value}));
      }
      for(const peer of state.members.filter(p=>p.mode==="source" && p.sink===state.sink)){
        visible.add(peer.id);
        volumeRow(peer.id,peer.name,peer.volume,value=>({action:"source_volume",device:peer.id,value}));
      }
    }
    for(const [id,row] of sliders){if(!visible.has(id)){row.label.remove();sliders.delete(id);}}
  };
  const update=async()=>{
    const start=revision;
    const state=await invoke<Status>("group_audio_status");
    if(!busy && start===revision)paint(state);
  };
  const act=async(action:Action)=>{
    if(busy)return;
    busy=true;mode.disabled=true;revision++;
    try{paint(await invoke<Status>("group_audio_action",{action}));}catch(e){notify(String(e));}
    finally{busy=false;mode.disabled=false;await update().catch(()=>{});}
  };
  mode.onchange=()=>{void act({action:"set_mode",mode:mode.value as Mode});};
  return {update,enabled:()=>active};
}
