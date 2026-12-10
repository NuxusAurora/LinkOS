/** Tauri scopes file drag events to the current webview.
 * @param {{target:()=>string,highlight:(active:boolean)=>void,send:(paths:string[],device:string)=>Promise<unknown>,notify:(message:string)=>void}} ports
 */
export function createDeviceDrop(ports){
  /** @type {string|null} */
  let recipient=null;
  let disposed=false;
  const clear=()=>{recipient=null;ports.highlight(false);};
  return {
    /** @param {{type:string,paths?:string[]}} event */
    handle(event){
      if(disposed)return;
      if(event.type==="leave"){clear();return;}
      const target=ports.target();
      if(event.type==="enter"){recipient=target;ports.highlight(Boolean(recipient));return;}
      if(event.type==="over"){ports.highlight(Boolean(recipient)&&recipient===target);return;}
      if(event.type!=="drop")return;
      const selected=recipient;clear();
      if(selected===null)return;
      if(!selected){ports.notify("先连接并选择接收手机");return;}
      if(selected!==target){ports.notify("接收手机已变化，请重新拖入");return;}
      if(!event.paths?.length||event.paths.length>20){ports.notify("每次拖入 1–20 个文件");return;}
      void ports.send([...event.paths],selected).catch(error=>{if(!disposed)ports.notify(String(error));});
    },
    dispose(){disposed=true;clear();}
  };
}
