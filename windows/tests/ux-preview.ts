// This fixture is not imported by the production entry or used as a real online peer.
const a="a".repeat(64),b="b".repeat(64);
const devices=[{device_id:a,device_name:"测试手机 A",connected:true,transport:"Wi-Fi",permissions:[]},{device_id:b,device_name:"测试手机 B",connected:true,transport:"Wi-Fi",permissions:[]}];
let clipboard:string|null=a,notifications:string|null=a;
let sequence=0;const requests:Record<string,unknown>[]=[];const calls:{command:string;args:Record<string,unknown>}[]=[];
const sentTasks:Record<string,unknown>[]=[],callbacks=new Map<number,(event:unknown)=>void>(),events=new Map<string,number>();let callbackId=0;
Object.assign(window,{isTauri:true,__uxCalls:calls,__uxDevices:devices,__uxFailSession:false,__uxHideHistory:false,__uxFailRecent:false,__uxFailSend:false,
  __uxRecent:[{name:'项目说明.pdf',path:'C:\\Fixture\\项目说明.pdf',directory:false,size:204800},{name:'照片.png',path:'C:\\Fixture\\照片.png',directory:false,size:1048576}],
  __uxListenerCount:()=>events.size,__uxDrag:(type:string,position:{x:number,y:number},paths:string[]=[])=>callbacks.get(events.get(`tauri://drag-${type}`)??-1)?.({payload:{position,paths}}),
  __TAURI_EVENT_PLUGIN_INTERNALS__:{unregisterListener:(event:string)=>events.delete(event)},
  __TAURI_INTERNALS__:{metadata:{currentWindow:{label:'main'},currentWebview:{label:'main'}},transformCallback:(callback:(event:unknown)=>void)=>{callbacks.set(++callbackId,callback);return callbackId;},invoke:async(command:string,args:Record<string,unknown>={})=>{
  if(!command.endsWith("status")&&!command.endsWith("devices")&&command!=="recent_files")calls.push({command,args});
  switch(command){
    case 'plugin:event|listen':events.set(String(args.event),Number(args.handler));return args.handler;
    case 'plugin:event|unlisten':return;
    case "session_status":if((window as unknown as {__uxFailSession:boolean}).__uxFailSession)throw new Error("fixture session unavailable");return {devices,running:true,detail:"请先开启电脑蓝牙",addresses:["127.0.0.1"],device_name:"测试电脑",wifi_running:true,bluetooth_running:false,wifi_endpoint:"wss://127.0.0.1:53317/linkos",qr_expires:null};
    case "transfer_thumbnail":if(args.device===b)throw new Error("fixture unavailable");return {mime:"image/jpeg",data:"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",width:80,height:60};
    case "chat_status":return [];
    case "relay_status":return (window as unknown as {__relayRows?:unknown[]}).__relayRows??[];
    case "album_status":return {id:"",device:"",phase:"idle",detail:"未开始备份",total:0,completed:0,failed:0,cleaned:0,errors:[]};
    case "relay_send":case "relay_open":return;
    case "transfer_status":return {received_dir:"C:\\Fixture\\Received",tasks:(window as unknown as {__uxHideHistory:boolean}).__uxHideHistory?[]:[...devices.map((d,i)=>({id:String(i+1).repeat(32),device_id:d.device_id,device_name:d.device_name,name:`received-${i+1}.png`,history:Boolean((window as unknown as {__relayHistory?:boolean}).__relayHistory),direction:"receive",phase:"completed",size:10,bytes:10,elapsed_ms:100,updated_at:i+1,detail:"已接收",location:`C:\\Fixture\\Received\\received-${i+1}.png`})),...sentTasks]};
    case 'send_file_path':case 'save_file_path':{
      if((window as unknown as {__uxFailSend:boolean}).__uxFailSend)throw new Error('测试发送失败');
      sentTasks.push({id:(++sequence+10).toString(16).padStart(32,'0'),device_id:args.device,device_name:'测试手机',name:String(args.path).split('\\').at(-1),direction:'send',phase:'completed',size:10,bytes:10,elapsed_ms:100,updated_at:100+sequence,detail:'已发送',location:''});return;
    }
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
    case "recent_files":if((window as unknown as {__uxFailRecent:boolean}).__uxFailRecent)throw new Error('fixture recent unavailable');return {files:(window as unknown as {__uxRecent:unknown[]}).__uxRecent,truncated:false};
    default:return {};
  }
}}});
await import("../src/main");
