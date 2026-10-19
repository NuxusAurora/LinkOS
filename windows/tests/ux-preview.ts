// This fixture is not imported by the production entry or used as a real online peer.
const a="a".repeat(64),b="b".repeat(64);
const devices=[{device_id:a,device_name:"测试手机 A",connected:true,transport:"Wi-Fi",permissions:[]},{device_id:b,device_name:"测试手机 B",connected:true,transport:"Wi-Fi",permissions:[]}];
let clipboard:string|null=a,notifications:string|null=a;
let sequence=0;const requests:Record<string,unknown>[]=[];const calls:{command:string;args:Record<string,unknown>}[]=[];
Object.assign(window,{isTauri:true,__uxCalls:calls,__uxDevices:devices,__uxFailSession:false,__uxHideHistory:false,__TAURI_INTERNALS__:{invoke:async(command:string,args:Record<string,unknown>={})=>{
  if(!command.endsWith("status")&&!command.endsWith("devices")&&command!=="recent_files")calls.push({command,args});
  switch(command){
    case "session_status":if((window as unknown as {__uxFailSession:boolean}).__uxFailSession)throw new Error("fixture session unavailable");return {devices,running:true,detail:"请先开启电脑蓝牙",addresses:["127.0.0.1"],device_name:"测试电脑",wifi_running:true,bluetooth_running:false,wifi_endpoint:"wss://127.0.0.1:53317/linkos",qr_expires:null};
    case "chat_status":return [];
    case "transfer_status":return {received_dir:"C:\\Fixture\\Received",tasks:(window as unknown as {__uxHideHistory:boolean}).__uxHideHistory?[]:devices.map((d,i)=>({id:String(i+1).repeat(32),device_id:d.device_id,device_name:d.device_name,name:`received-${i+1}.png`,direction:"receive",phase:"completed",size:10,bytes:10,elapsed_ms:100,updated_at:i+1,detail:"已接收",location:`C:\\Fixture\\Received\\received-${i+1}.png`}))};
    case "clipboard_status":return {device:clipboard,ready:false,detail:"请在手机开启共享剪贴板"};
    case "clipboard_enable":clipboard=args.enabled?String(args.device):null;return;
    case "notification_status":return {device:notifications,ready:false,detail:"等待手机授权通知访问",items:[],pending:0};
    case "notification_enable":notifications=args.enabled?String(args.device):null;return;
    case "peripheral_status":return {devices:[a,b],requests};
    case "peripheral_devices":return {helper:true,camera:true,audio:[{id:1,name:"测试接收设备"}],detail:"测试组件就绪"};
    case "peripheral_request":{const id=(++sequence).toString(16).padStart(32,"0");if(args.op==="roots")setTimeout(()=>requests.push({id,device:args.device,op:"roots",phase:"completed",detail:"已读取",entries:[{id:"f".repeat(32),name:"A 的文件夹",directory:true,size:0,mime:"",modified:0}],next:null,location:"",clipboard:false,packets:0,preview:""}),900);return id;}
    case "audio_status":return {id:"",name:"",anchor:"",phase:"idle",detail:"未共享",playback:"",capture:"",volume:70};
    case "audio_devices":return [];
    case "screen_status":return {id:"",device:"",name:"",phase:"idle",detail:"在手机“设备 → 屏幕投屏”选择电脑后开始",preview:""};
    case "phone_update_status":return {phase:"disabled",detail:"测试夹具不安装手机应用",target:"0.2.0",current:"0.2.0",offer:0,devices:[]};
    case "desktop_update_status":return {version:"0.2.0",enabled:false,phase:"idle",detail:"测试夹具不安装更新"};
    case "recent_files":return {files:[],truncated:false};
    default:return {};
  }
}}});
await import("../src/main");
