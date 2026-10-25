import "../src/style.css";
import "../src/phone-shell.css";
import "../src/shell-send.css";
import {mountSystemSettings} from "../src/system-settings";
const state={value:{startup:{enabled:true,registered:true,available:true,detail:""},adb:{enabled:false,phase:"idle",detail:"",active:"",devices:[] as {serial:string;name:string;state:string}[]}},calls:[] as {command:string;args:any}[],fail:false,pending:false,resolve:null as null|(()=>void),disposed:false};
const call=async(command:string,args:any={})=>{
  // This page is a UI fixture. It never runs ADB or registers startup entries.
  state.calls.push({command,args:command==="adb_control_action"&&args.action==="pair"?{...args,code:"[redacted]"}:args});
  if(command==="system_settings_status")return structuredClone(state.value);
  if(state.pending)await new Promise<void>(r=>state.resolve=r);
  if(state.fail)throw "连接失败，请重试";
  if(command==="system_startup_configure"){state.value.startup.enabled=args.enabled;state.value.startup.registered=args.enabled;}
  if(command==="adb_control_configure"){state.value.adb.enabled=args.enabled;state.value.adb.phase=args.enabled?"ready":"idle";state.value.adb.active="";}
  if(command==="adb_control_action"){
    if(args.action==="refresh")state.value.adb.devices=[{serial:"fixture-usb",name:"测试 USB 手机",state:"device"},{serial:"fixture-pending",name:"测试待授权",state:"unauthorized"}];
    if(args.action==="start"){state.value.adb.phase="running";state.value.adb.active=args.serial;}
    if(args.action==="stop"){state.value.adb.phase="ready";state.value.adb.active="";}
  }
  return {};
};
const mounted=mountSystemSettings(document.querySelector("#system-settings")!,()=>{},call as any,true);
Object.assign(window,{__settings:state,__disposeSettings:()=>{mounted.dispose();state.disposed=true;}});
