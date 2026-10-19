// Renderer fixture only. No product import, simulated online device or phone permission bypass.
import type {Snapshot} from "../src/notifications";
const markup = new DOMParser().parseFromString(await (await fetch("/floating.html")).text(),"text/html");
document.body.innerHTML=markup.body.innerHTML;
document.body.querySelector("script")?.remove();
const state:Snapshot={device:"a".repeat(64),ready:true,detail:"通知同步中",items:[],pending:0};
const calls:{command:string;args:Record<string,unknown>}[]=[];
let next=1;
Object.assign(window,{isTauri:true,__TAURI_INTERNALS__:{
  metadata:{currentWindow:{label:"chat-ball"},currentWebview:{label:"chat-ball"}},
  transformCallback:()=>next++,unregisterCallback:()=>{},
  invoke:async(command:string,args:Record<string,unknown>={})=>{
    if(!command.endsWith("status"))calls.push({command,args});
    if(command === "notification_status")return structuredClone(state);
    if(command === "session_status")return {devices:[{device_id:state.device,device_name:"测试手机",connected:true,transport:"Wi-Fi"}]};
    if(command === "chat_status")return [];
    if(command === "transfer_status")return {tasks:[]};
    if(command === "notification_action"){
      const action=args.command as {id:string;revision:string};
      const row=state.items.find(i=>i.id===action.id&&i.revision===action.revision);
      if(row)row.used=true;return "f".repeat(32);
    }
    if(command === "ball_layout"){
      document.documentElement.dataset.layout=JSON.stringify(args);return;
    }
    if(command === "plugin:event|listen")return next++;
    return null;
  },
},centerFixture:{state,calls}});
await import("../src/floating");
