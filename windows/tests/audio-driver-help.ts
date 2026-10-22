import "../src/style.css";
const state={availability:{helper:true,camera:true,audio:[] as {id:number;name:string}[],manual_audio:[{id:2147483655,name:"Other Virtual Receiver"}],detail:"摄像头组件可用"},failWebsite:false,calls:[] as {command:string;args:unknown}[],notices:[] as string[]};
const device="a".repeat(64);
Object.assign(window,{isTauri:true,__driverState:state,__TAURI_INTERNALS__:{invoke:async(command:string,args:unknown)=>{
  state.calls.push({command,args});
  if(command==="session_status")return {devices:[{device_id:device,device_name:"测试手机",connected:true}]};
  if(command==="peripheral_status")return {devices:[device],requests:[]};
  if(command==="peripheral_devices")return structuredClone(state.availability);
  if(command==="peripheral_driver_website"){if(state.failWebsite)throw "无法打开浏览器，请访问 https://vb-audio.com/Cable/";return null;}
  if(command==="peripheral_request")return "b".repeat(32);
  return null;
}}});
const {mountPeripherals}=await import("../src/peripherals");
mountPeripherals(document.querySelector("#driver-preview")!,text=>state.notices.push(text)).show("media");
