// Explicit browser fixture, never imported by production.
import "../src/style.css";
const device="a".repeat(64),camera="1".repeat(32);
const rows=[{id:camera,device,op:"camera",entry:"",phase:"streaming",detail:"后置摄像头正在使用",entries:[],next:null,location:"",clipboard:false,packets:10,preview:""}];
const calls:unknown[]=[];
Object.assign(window,{isTauri:true,__flipRows:rows,__flipCalls:calls,__TAURI_INTERNALS__:{invoke:async(command:string,args:Record<string,unknown>={})=>{
  if(command==="session_status")return {devices:[{device_id:device,device_name:"测试手机",connected:true,transport:"Wi-Fi"}]};
  if(command==="peripheral_devices")return {helper:true,camera:true,audio:[{id:1,name:"测试音频端"}],detail:"测试组件"};
  if(command==="peripheral_status")return {devices:[device],requests:rows};
  if(command==="peripheral_request") {calls.push(args);if(args.op==="camera_flip"){const id=String(calls.length+1).repeat(32);rows.push({...rows[0],id,entry:camera,op:"camera_flip",phase:"starting",detail:"正在翻转摄像头"});return id;}return camera;}
  return null;
}}});
const {mountPeripherals}=await import("../src/peripherals");
mountPeripherals(document.querySelector("#preview")!,()=>{}).show("media");
