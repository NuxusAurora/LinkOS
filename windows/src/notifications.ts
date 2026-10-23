import { invoke } from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
import {replyStatus} from "./notification-reply.mjs";
type Action={id:string;label:string;kind:string};
export type Item={id:string;revision:string;app:string;title:string;text:string;dismiss:boolean;actions:Action[];used:boolean;result?:string;call?:"ringing"|"ongoing"|"unknown"|null};
export type Snapshot={device:string|null;ready:boolean;detail:string;items:Item[];pending:number};
type Options={compact?:boolean;onSnapshot?:(snapshot:Snapshot)=>void};
export function mountNotifications(root:HTMLElement,notice:(text:string)=>void,context?:ReturnType<typeof createPeerContext>,onSummary?:(label:string)=>void,options:Options={}){
  const native="__TAURI_INTERNALS__" in window;
  root.innerHTML=`<h1>通知</h1><div class="notification-settings"><label class="notification-device-label"><span class="notification-field-label">手机</span><select aria-label="同步通知的手机"></select></label><label class="notification-toggle"><span>同步通知</span><input type="checkbox" role="switch" aria-label="同步通知"></label></div><p class="notification-status" role="status" aria-live="polite">通知同步已关闭</p><div class="notification-list"></div>`;
  const select=root.querySelector("select")!;const toggle=root.querySelector<HTMLInputElement>("input")!;
  if(options.compact)root.querySelector("h1")!.hidden=true;
  const status=root.querySelector<HTMLElement>(".notification-status")!;const list=root.querySelector<HTMLElement>(".notification-list")!;
  if(context)select.closest("label")!.hidden=true;
  const drafts=new Map<string,string>();const sending=new Set<string>();let snapshot:Snapshot={device:null,ready:false,detail:"通知同步已关闭",items:[],pending:0};let signature="";let loading=false;let disposed=false;
  function node<K extends keyof HTMLElementTagNameMap>(tag:K,text:string){const e=document.createElement(tag);e.textContent=text;return e}
  async function act(item:Item,action:string,text=""){
    if(disposed||!snapshot.ready||!snapshot.device || (context && context.snapshot().selected!==snapshot.device))return;const device=snapshot.device;const key=item.id+item.revision;
    if(item.used||sending.has(key))return;sending.add(key);render();
    try{await invoke("notification_action",{command:{device,id:item.id,revision:item.revision,action,text}});if(!disposed)notice("操作已发送，等待手机确认");await refresh()}catch(e){if(!disposed)notice(String(e))}finally{sending.delete(key);if(!disposed){render();void refresh();}}
  }
  function render(){
    const selected=context?.snapshot().selected??select.value;
    const peer=context?.snapshot().devices.find(d=>d.device_id===selected);
    onSummary?.(!selected||selected!==snapshot.device?"未开启":context&&!peer?.connected?"等待连接":snapshot.ready?"已就绪":"等待手机授权");
    const matches=!context||selected===snapshot.device;
    const next=JSON.stringify([selected,snapshot.device,snapshot.ready,snapshot.items,[...sending]]);if(next===signature)return;signature=next;
    const focus=document.activeElement instanceof HTMLTextAreaElement?document.activeElement.dataset.key:undefined;
    const start=document.activeElement instanceof HTMLTextAreaElement?document.activeElement.selectionStart:0;
    list.replaceChildren();
    if(!matches){list.append(node("p","当前手机未开启通知同步"));return;}
    const keys=new Set(snapshot.items.map(i=>i.id+i.revision));for(const key of drafts.keys())if(!keys.has(key))drafts.delete(key);
    if(!snapshot.items.length){list.append(node("p",snapshot.ready?"暂无通知":"连接手机并开启通知同步"));return}
    for(const item of snapshot.items){
      const row=document.createElement("article");row.className="notification-row";row.append(node("small",item.app),node("h2",item.call&&!item.title.trim()?(item.call==="ringing"?"未知来电":"电话"):item.title),node("p",item.text));
      if(item.call){row.classList.add("notification-call");const state=node("strong",item.call==="ringing"?"来电":item.call==="ongoing"?"电话进行中":"通话通知");state.className="notification-call-state";row.prepend(state);row.append(node("small","声音由手机处理"));}
      const busy=sending.has(item.id+item.revision);
      const buttons=document.createElement("div");buttons.className="notification-actions";
      for(const action of item.actions){
        if(action.kind==="reply"){
          const form=document.createElement("form");const input=document.createElement("textarea");const key=item.id+item.revision;
          input.rows=2;input.maxLength=1024;input.placeholder="回复";input.setAttribute("aria-label",`${item.app}：${action.label}`);input.dataset.key=key;input.value=drafts.get(key)||"";
          input.disabled=!snapshot.ready||item.used||busy;input.oninput=()=>drafts.set(key,input.value);
          const button=node("button",action.label);button.disabled=input.disabled;
          form.append(input,button);form.onsubmit=e=>{e.preventDefault();if(!input.value.trim()){input.focus();return}if(new TextEncoder().encode(input.value).length>1024){notice("回复最多 1024 字节");return}void act(item,action.id,input.value)};
          buttons.append(form);
        }else{const button=node("button",action.label);button.className="secondary";button.disabled=!snapshot.ready||item.used||busy;button.onclick=()=>void act(item,action.id);buttons.append(button)}
      }
      if(item.call){if(!item.actions.some(a=>a.kind==="button"))buttons.append(node("small","请在手机处理"));}
      else if(!item.actions.some(a=>a.kind==="reply"))buttons.append(node("small","请在手机回复"));
      const feedback=busy?"等待手机确认":replyStatus(item);
      if(feedback){const label=node("small",feedback);label.className="notification-result";label.setAttribute("role","status");buttons.append(label)}row.append(buttons);list.append(row);
    }
    if(focus){const input=Array.from(list.querySelectorAll("textarea")).find(e=>e.dataset.key===focus);if(input&&!input.disabled){input.focus();input.setSelectionRange(start,start)}}
  }
  async function refresh(){
    if(!native||loading||disposed)return;loading=true;
    try{
      const [value,session]=await Promise.all([invoke<Snapshot>("notification_status"),invoke<{devices:{device_id:string;device_name:string}[]}>("session_status")]);if(disposed)return;snapshot=value;
      const chosen=context?context.snapshot().selected:snapshot.device||select.value;const peers=session.devices.map(d=>[d.device_id,d.device_name]);
      if(JSON.stringify(peers)!==select.dataset.options){select.replaceChildren();for(const [id,name]of peers){const option=node("option",name);option.value=id;select.append(option)}select.dataset.options=JSON.stringify(peers)}
      if(Array.from(select.options).some(o=>o.value===chosen))select.value=chosen;
      toggle.checked=Boolean(chosen)&&snapshot.device===chosen;toggle.disabled=!chosen;select.disabled=toggle.checked;
      status.textContent=toggle.checked?snapshot.detail:"当前手机未开启通知同步";render();options.onSnapshot?.(snapshot);
    }catch(e){if(disposed)return;snapshot={device:null,ready:false,detail:String(e),items:[],pending:0};render();status.textContent=String(e);options.onSnapshot?.(snapshot);onSummary?.("状态不可用")}finally{loading=false}
  }
  const unsubscribe=context?.subscribe(state=>{toggle.checked=Boolean(state.selected)&&snapshot.device===state.selected;toggle.disabled=!state.selected;status.textContent=toggle.checked?snapshot.detail:"当前手机未开启通知同步";signature="";render();void refresh();});
  toggle.onchange=async()=>{const enabled=toggle.checked,device=context?.snapshot().selected??select.value;toggle.disabled=true;try{await invoke("notification_enable",{device,enabled});await refresh()}catch(e){notice(String(e));await refresh()}};
  let timer:ReturnType<typeof setInterval>|undefined;
  function dispose(){disposed=true;clearInterval(timer);unsubscribe?.();drafts.clear();sending.clear()}
  if(native){void refresh();timer=setInterval(()=>void refresh(),750);window.addEventListener("beforeunload",dispose,{once:true})}
  else{select.disabled=true;toggle.disabled=true;status.textContent="未连接 · 界面预览";render()}
  return {refresh,dispose};
}
