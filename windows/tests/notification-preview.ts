// Isolated renderer fixture, never included in product navigation or dist.
import "../src/style.css";
import "../src/notifications.css";
import { mountNotifications } from "../src/notifications";
const item={id:"b".repeat(32),revision:"c".repeat(32),app:"通知测试",title:"<img src=x onerror=alert(1)> 收到一条消息",text:"这是一条用于验证换行与长文字的通知。\n支持直接回复，也可以使用原通知按钮。",dismiss:true,used:false,actions:[{id:"d".repeat(32),label:"回复",kind:"reply"},{id:"e".repeat(32),label:"标为已读",kind:"button"}]};
const state={device:"a".repeat(64),ready:true,detail:"通知同步中",items:[item],pending:0};
const calls:unknown[]=[];
Object.assign(window,{__TAURI_INTERNALS__:{invoke:async(command:string,args:unknown)=>{
  calls.push({command,args});if(command==="session_status")return {devices:[{device_id:state.device,device_name:"测试手机"}]};
  if(command==="notification_status")return structuredClone(state);
  if(command==="notification_action"){state.items[0].used=true;return "f".repeat(32)};
  return null;
}},notificationFixture:{state,calls}});
mountNotifications(document.querySelector("#fixture")!,text=>{document.body.dataset.notice=text});
