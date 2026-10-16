import { invoke } from "@tauri-apps/api/core";
type Action={id:string;label:string;kind:string};
type Item={id:string;revision:string;app:string;title:string;text:string;dismiss:boolean;actions:Action[];used:boolean};
type Snapshot={device:string|null;ready:boolean;detail:string;items:Item[];pending:number};
export function mountNotifications(root:HTMLElement,notice:(text:string)=>void){
  const native="__TAURI_INTERNALS__" in window;
  root.innerHTML=`<h1>通知</h1><div class="notification-settings"><label>手机<select aria-label="同步通知的手机"></select></label><label class="notification-toggle"><input type="checkbox">同步通知</label></div><p class="notification-status" role="status" aria-live="polite">通知同步已关闭</p><div class="notification-list"></div>`;
  const select=root.querySelector("select")!;const toggle=root.querySelector<HTMLInputElement>("input")!;
  const status=root.querySelector<HTMLElement>(".notification-status")!;const list=root.querySelector<HTMLElement>(".notification-list")!;
  const drafts=new Map<string,string>();let snapshot:Snapshot={device:null,ready:false,detail:"通知同步已关闭",items:[],pending:0};let signature="";let loading=false;
  function node<K extends keyof HTMLElementTagNameMap>(tag:K,text:string){const e=document.createElement(tag);e.textContent=text;return e}
  async function act(item:Item,action:string,text=""){
    if(!snapshot.device)return;const device=snapshot.device;
    try{await invoke("notification_action",{command:{device,id:item.id,revision:item.revision,action,text}});notice("操作已发送，等待手机确认");await refresh()}catch(e){notice(String(e))}
  }
  function render(){
    const next=JSON.stringify([snapshot.device,snapshot.ready,snapshot.items]);if(next===signature)return;signature=next;
    const focus=document.activeElement instanceof HTMLTextAreaElement?document.activeElement.dataset.key:undefined;
    const start=document.activeElement instanceof HTMLTextAreaElement?document.activeElement.selectionStart:0;
    list.replaceChildren();
    const keys=new Set(snapshot.items.map(i=>i.id+i.revision));for(const key of drafts.keys())if(!keys.has(key))drafts.delete(key);
    if(!snapshot.items.length){list.append(node("p",snapshot.ready?"暂无通知":"连接手机并开启通知同步"));return}
    for(const item of snapshot.items){
      const row=document.createElement("article");row.className="notification-row";row.append(node("small",item.app),node("h2",item.title),node("p",item.text));
      const buttons=document.createElement("div");buttons.className="notification-actions";
      for(const action of item.actions){
        if(action.kind==="reply"){
          const form=document.createElement("form");const input=document.createElement("textarea");const key=item.id+item.revision;
          input.rows=2;input.maxLength=1024;input.placeholder="回复";input.setAttribute("aria-label",`${item.app}：${action.label}`);input.dataset.key=key;input.value=drafts.get(key)||"";
          input.disabled=!snapshot.ready||item.used;input.oninput=()=>drafts.set(key,input.value);
          const button=node("button",action.label);button.disabled=input.disabled;
          form.append(input,button);form.onsubmit=e=>{e.preventDefault();if(!input.value.trim()){input.focus();return}if(new TextEncoder().encode(input.value).length>1024){notice("回复最多 1024 字节");return}void act(item,action.id,input.value)};
          buttons.append(form);
        }else{const button=node("button",action.label);button.className="secondary";button.disabled=!snapshot.ready||item.used;button.onclick=()=>void act(item,action.id);buttons.append(button)}
      }
      if(item.dismiss){const button=node("button","关闭手机通知");button.className="secondary";button.disabled=!snapshot.ready||item.used;button.onclick=()=>void act(item,"dismiss");buttons.append(button)}
      if(item.used)buttons.append(node("small","操作已提交或失效"));row.append(buttons);list.append(row);
    }
    if(focus){const input=Array.from(list.querySelectorAll("textarea")).find(e=>e.dataset.key===focus);if(input&&!input.disabled){input.focus();input.setSelectionRange(start,start)}}
  }
  async function refresh(){
    if(!native||loading)return;loading=true;
    try{
      const [value,session]=await Promise.all([invoke<Snapshot>("notification_status"),invoke<{devices:{device_id:string;device_name:string}[]}>("session_status")]);snapshot=value;
      const chosen=snapshot.device||select.value;const options=session.devices.map(d=>[d.device_id,d.device_name]);
      if(JSON.stringify(options)!==select.dataset.options){select.replaceChildren();for(const [id,name]of options){const option=node("option",name);option.value=id;select.append(option)}select.dataset.options=JSON.stringify(options)}
      if(Array.from(select.options).some(o=>o.value===chosen))select.value=chosen;
      toggle.checked=snapshot.device!==null;toggle.disabled=!select.value;select.disabled=toggle.checked;
      status.textContent=snapshot.ready?snapshot.detail:(snapshot.device?"等待手机开启通知同步":"通知同步已关闭");render();
    }catch(e){status.textContent=String(e)}finally{loading=false}
  }
  toggle.onchange=async()=>{const enabled=toggle.checked;toggle.disabled=true;try{await invoke("notification_enable",{device:select.value,enabled});await refresh()}catch(e){notice(String(e));await refresh()}};
  if(native){void refresh();const timer=setInterval(()=>void refresh(),750);window.addEventListener("beforeunload",()=>clearInterval(timer),{once:true})}
  else{select.disabled=true;toggle.disabled=true;status.textContent="未连接 · 界面预览";render()}
}
