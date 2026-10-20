import "../src/style.css";
import {createPeerContext} from "../src/peer-context.mjs";
const device="a".repeat(64),other="b".repeat(64);
const rows:unknown[]=[];const pending:((v:unknown)=>void)[]=[];const calls:unknown[]=[];const shown:boolean[]=[];const notices:string[]=[];
const canvas=document.createElement("canvas");canvas.width=640;canvas.height=960;
const c=canvas.getContext("2d")!;c.fillStyle="#d2d4ce";c.fillRect(0,0,640,960);c.fillStyle="#303a32";c.fillRect(100,210,440,540);
const picture={mime:"image/jpeg",data:canvas.toDataURL("image/jpeg").split(",")[1],width:640,height:960};
const context=createPeerContext();context.update([{device_id:device,device_name:"测试手机 A",connected:true},{device_id:other,device_name:"测试手机 B",connected:true}]);
Object.assign(window,{isTauri:true,__photoRows:rows,__photoPending:pending,__photoPicture:picture,__photoCalls:calls,__photoShown:shown,__photoNotices:notices,__photoContext:context,__TAURI_INTERNALS__:{invoke:async(command:string,args:unknown)=>{
  if(command==="session_status")return {devices:context.snapshot().devices};
  if(command==="peripheral_devices")return {helper:true,camera:true,audio:[],detail:"测试组件"};
  if(command==="peripheral_status")return {devices:[device,other],requests:rows};
  if(command==="peripheral_photo_preview"){calls.push(args);return new Promise(resolve=>pending.push(resolve));}
  return null;
}}});
const {mountPeripherals}=await import("../src/peripherals");mountPeripherals(document.querySelector("#preview")!,message=>notices.push(message),context,()=>shown.push(true)).show("media");
