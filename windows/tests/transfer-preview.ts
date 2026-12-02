// Development-only fixture. Vite's production entry is index.html; no fixture is imported by src.
import "../src/style.css";
import "../src/transfer.css";
import {mountTransfers} from "../src/transfer";
const device={device_id:"fixture-device",device_name:"测试手机 · 长名称 Android",connected:true,permissions:[] as string[]};
let sequence=0, nextId=0;
let task={id:"a".repeat(32),device_id:device.device_id,device_name:device.device_name,name:"旅行视频与照片 2026.mp4",direction:"send",phase:"idle",size:104857600,bytes:0,elapsed_ms:8400,updated_at:0,detail:"安全连接已就绪"};
const phase=document.querySelector<HTMLSelectElement>("#phase")!;
function update(value:string) {task={...task,id:task.phase==="idle"&&value!=="idle"?(++nextId).toString(16).padStart(32,"0"):task.id,phase:value,bytes:value==="completed"?task.size:value==="transferring"?39321600:0,direction:value==="offered"?"receive":"send",updated_at:++sequence,detail:({waiting:"等待对方接收",offered:"请求向你发送文件",transferring:"正在发送",completed:"发送完成 · 校验一致",failed:"连接已断开，未完成文件已清理",cancelled:"传输已取消"} as Record<string,string>)[value]??"安全连接已就绪"};}
phase.onchange=()=>update(phase.value);
Object.assign(globalThis,{isTauri:true,__TAURI_INTERNALS__:{invoke:async(command:string,args?:Record<string,unknown>)=>{
  if(command==="session_status")return {devices:[device]};
  if(command==="transfer_status")return {received_dir:"C:\\Users\\Test\\Documents\\LinkOS\\Received",tasks:task.phase==="idle"?[]:[task]};
  document.querySelector("#action")!.textContent=command+" "+JSON.stringify(args??{});
  if(command==="transfer_action")update(args?.action==="accept"?"transferring":args?.action==="reject"?"rejected":"cancelled");
  if(command==="send_file")update("waiting");
  if(command==="file_auto_receive")device.permissions=args?.enabled?["files_auto_receive"]:[];
}}});
mountTransfers(document.querySelector("#files")!,message=>{document.querySelector("#action")!.textContent=message;});
