import {invoke,isTauri} from "@tauri-apps/api/core";
import {createPeerContext} from "./peer-context.mjs";
import "./task-relay.css";
type Link={id:string;peer_id:string;url:string;outgoing:boolean;status:string;received_at:number};
type File={id:string;device_id:string;name:string;direction:string;phase:string;purpose:string;updated_at:number};
export function mountTaskRelay(host:HTMLElement,context:ReturnType<typeof createPeerContext>,notice:(text:string)=>void){
  host.innerHTML=`<form class="relay-compose"><label>网页链接<input type="url" class="relay-input" placeholder="https://" required aria-label="接力网页链接"></label><button type="submit">发送到手机</button></form><p class="relay-state" role="status"></p><h2>最近链接</h2><div class="relay-links"></div><h2>收到的 PDF 和图片</h2><div class="relay-files"></div>`;
  const el=<T extends HTMLElement>(s:string)=>host.querySelector<T>(s)!;
  const drafts=new Map<string,string>();let selected=context.snapshot().selected,reading=false,disposed=false,sequence=0,key="",sending=false;
  const draft=el<HTMLInputElement>(".relay-input");
  function controls(){const peer=context.snapshot().devices.find(d=>d.device_id===selected);el<HTMLButtonElement>("button[type=submit]").disabled=!isTauri()||!peer?.connected||sending;el(".relay-state").textContent=peer?.connected?`接收手机 · ${peer.device_name}`:"连接手机后可发送链接";}
  const stop=context.subscribe(s=>{if(s.selected!==selected){drafts.set(selected,draft.value);selected=s.selected;draft.value=drafts.get(selected)??"";sequence++;key="";el(".relay-links").replaceChildren();el(".relay-files").replaceChildren();}controls();void refresh();});
  async function action(command:string,args:Record<string,unknown>){try{await invoke(command,args);}catch(e){notice(String(e));}}
  function empty(list:HTMLElement,text:string){const p=document.createElement("p");p.className="relay-empty";p.textContent=text;list.append(p);}
  function item(list:HTMLElement,title:string,status:string,button:string,open:()=>void,enabled=true){const row=document.createElement("article"),body=document.createElement("div"),name=document.createElement("p"),meta=document.createElement("small"),action=document.createElement("button");row.className="relay-row";name.textContent=title;name.title=title;meta.textContent=status;body.append(name,meta);action.type="button";action.className="secondary";action.textContent=button;action.disabled=!enabled;action.onclick=open;row.append(body,action);list.append(row);}
  el("form").onsubmit=async e=>{e.preventDefault();if(sending)return;const device=selected,url=draft.value;sending=true;controls();try{await invoke("relay_send",{device,url});if(selected===device&&draft.value===url)draft.value="";if(drafts.get(device)===url)drafts.delete(device);notice("正在发送链接");await refresh();}catch(error){notice(String(error));}finally{sending=false;controls();}};
  async function refresh(){if(!isTauri()||disposed||reading)return;reading=true;const device=selected,version=sequence;try{
    const [links,files]=await Promise.all([invoke<Link[]>("relay_status"),invoke<{tasks:File[]}>("transfer_status")]);if(disposed||version!==sequence)return;
    const shown=links.filter(r=>r.peer_id===device).sort((a,b)=>b.received_at-a.received_at).slice(0,20),received=files.tasks.filter(r=>r.device_id===device&&r.direction==="receive"&&r.phase==="completed"&&!r.purpose&&/\.(pdf|jpe?g|png|gif|webp|bmp|heic|heif|avif)$/i.test(r.name)).sort((a,b)=>b.updated_at-a.updated_at).slice(0,20);
    const next=JSON.stringify([device,shown,received]);if(next===key)return;key=next;const linkList=el(".relay-links"),fileList=el(".relay-files");linkList.replaceChildren();fileList.replaceChildren();
    for(const r of shown)item(linkList,r.url,r.outgoing?({sending:"发送中",delivered:"已送达手机",failed:"未送达"}[r.status]??r.status):"来自手机","打开链接",()=>void action("relay_open",{device:r.peer_id,id:r.id}),!r.outgoing||r.status==="delivered");
    for(const r of received)item(fileList,r.name,"已接收并校验","打开",()=>void action("transfer_open_file",{device:r.device_id,id:r.id}));
    if(!shown.length)empty(linkList,"暂无链接");if(!received.length)empty(fileList,"暂无 PDF 或图片");
  }catch{if(!disposed&&version===sequence){key="";el(".relay-links").textContent="接力记录暂不可用";el(".relay-files").replaceChildren();}}finally{reading=false;}}
  controls();if(!isTauri()){empty(el(".relay-links"),"连接设备后查看链接");empty(el(".relay-files"),"暂无 PDF 或图片");}const timer=setInterval(()=>void refresh(),1000);void refresh();window.addEventListener("beforeunload",()=>{disposed=true;sequence++;stop();clearInterval(timer);},{once:true});
}
