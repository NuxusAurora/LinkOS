// Contract fixtures only. This page is never included by the production entry.
import "../src/style.css";
import "../src/phone-shell.css";
import {mountShellSend} from "../src/shell-send";
import {createPeerContext} from "../src/peer-context.mjs";
const context=createPeerContext();const a="a".repeat(64),b="b".repeat(64);
const peers=[{device_id:a,device_name:"测试手机 A",connected:true},{device_id:b,device_name:"测试手机 B",connected:true}];context.update(peers);
let state:any={configuration:{enabled:true,registered:true,available:true,detail:""},batch:null},fail=false;
const calls:any[]=[];
const call=async<T>(command:string,args?:Record<string,unknown>):Promise<T>=>{calls.push({command,args});if(fail)throw Error("测试连接中断");if(command==="shell_send_status")return structuredClone(state);if(command==="shell_send_confirm"){state.batch.phase="sending";state.batch.device=args!.device;}if(command==="shell_send_cancel"){state.batch.phase="cancelled";state.batch.detail="已取消，剩余文件未发送";}if(command==="shell_send_dismiss")state.batch=null;if(command==="shell_send_configure"){state.configuration.enabled=args!.enabled;state.configuration.registered=args!.enabled;}return {accepted:true} as T;};
const mounted=mountShellSend(document.querySelector("#settings")!,context,()=>{},()=>true,call,true);
(window as any).fixture={set(value:any){state.batch=value;},peers(value:any){context.update(value);},fail(value:boolean){fail=value;},calls,dispose:mounted.dispose,a,b};
