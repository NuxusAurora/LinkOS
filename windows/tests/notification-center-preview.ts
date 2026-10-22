// Renderer fixture only. No product import, simulated online device or phone permission bypass.
import type {Snapshot} from "../src/notifications";
const markup = new DOMParser().parseFromString(await (await fetch("/floating.html")).text(),"text/html");
document.body.innerHTML=markup.body.innerHTML;
document.body.querySelector("script")?.remove();
const state:Snapshot={device:"a".repeat(64),ready:true,detail:"通知同步中",items:[],pending:0};
const calls:{command:string;args:Record<string,unknown>}[]=[];
let next=1;
type NativeItem = {id?:string;text?:string;checked?:boolean;handler?:{id:number}};
let menuItems:NativeItem[]=[];
const resources = new Map<number,NativeItem>();
const handlers = new Map<string,{id:number}>();
const callbacks = new Map<number,(value:unknown)=>void>();
const messageIndexes = new Map<number,number>();
const faults={menuCreation:false};
Object.assign(window,{isTauri:true,__TAURI_EVENT_PLUGIN_INTERNALS__:{unregisterListener:()=>{}},__TAURI_INTERNALS__:{
  metadata:{currentWindow:{label:"chat-ball"},currentWebview:{label:"chat-ball"}},
  transformCallback:(callback:(value:unknown)=>void)=>{const id=next++;callbacks.set(id,callback);return id;},
  unregisterCallback:(id:number)=>{callbacks.delete(id);},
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
    if(command === "plugin:menu|new") {
      const options=args.options as NativeItem & {items?:([number,string]|NativeItem)[]};
      const rid=next++;
      const id=options.id??`native-${rid}`;
      if(args.kind === "Menu") {
        if(faults.menuCreation){faults.menuCreation=false;throw Error("测试菜单创建失败");}
        // Tauri 2.12 drops temporary inline wrappers after appending them;
        // their Drop removes MenuChannels. Only explicit resources keep handlers.
        menuItems=(options.items??[]).map(item=>Array.isArray(item)?resources.get(item[0])!:{...item,handler:undefined});
      } else {
        const item={...options,id,handler:args.handler as {id:number}};
        resources.set(rid,item);handlers.set(id,item.handler);
      }
      return [rid,id];
    }
    if(command === "plugin:resources|close") {
      const item=resources.get(args.rid as number);
      if(item?.id)handlers.delete(item.id);
      resources.delete(args.rid as number);return;
    }
    return null;
  },
},centerFixture:{state,calls,faults,get menuItems(){return menuItems;},selectMenu(id:string){
  const handler=handlers.get(id);
  if(!handler)throw Error(`Missing native menu handler ${id}`);
  const index=messageIndexes.get(handler.id)??0;
  messageIndexes.set(handler.id,index+1);
  callbacks.get(handler.id)!({index,message:id});
},get liveMenuItems(){return resources.size;}}});
await import("../src/floating");
