import "../src/style.css";
import "../src/phone-shell.css";
import "../src/modules.css";
const state={value:{configured:false,restricted:false,disabled:false,profiles:4},fail:false,pending:false,calls:[] as string[],notices:[] as string[],resolve:null as null|(()=>void)};
Object.assign(window,{isTauri:true,__firewall:state,__TAURI_INTERNALS__:{invoke:async(command:string)=>{
 state.calls.push(command);if(state.pending)await new Promise<void>(resolve=>state.resolve=resolve);
 if(state.fail)throw "已取消防火墙授权";return structuredClone(state.value);
}}});
const {mountFirewall}=await import("../src/firewall");mountFirewall(document.querySelector("#preview")!,message=>state.notices.push(message));
