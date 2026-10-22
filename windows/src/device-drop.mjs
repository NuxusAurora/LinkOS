/** Native positions are physical webview coordinates; DOM bounds are CSS pixels.
 * This adapter owns only hit testing and a drag's recipient, never file transport.
 * @param {{target:()=>string,bounds:()=>{left:number,top:number,right:number,bottom:number},scale:()=>number,highlight:(active:boolean)=>void,send:(paths:string[],device:string)=>Promise<void>,notify:(message:string)=>void}} ports
 */
export function createDeviceDrop(ports){
  let recipient="",disposed=false;
  const clear=()=>{recipient="";ports.highlight(false);};
  return {
    /** @param {{type:string,position?:{x:number,y:number},paths?:string[]}} event */
    handle(event){
      if(disposed)return;
      if(event.type==="leave"){clear();return;}
      const bounds=ports.bounds(),scale=ports.scale();
      const point=event.position;
      const hit=Boolean(point&&Number.isFinite(scale)&&scale>0&&point.x/scale>=bounds.left&&point.x/scale<=bounds.right&&point.y/scale>=bounds.top&&point.y/scale<=bounds.bottom);
      const target=ports.target();
      if(event.type==="enter"){recipient=hit?target:"";ports.highlight(Boolean(recipient));return;}
      if(event.type==="over"){
        // Once acquired, a drag keeps its original target even if the UI changes.
        if(!recipient&&hit)recipient=target;
        ports.highlight(hit&&Boolean(recipient)&&recipient===target);return;
      }
      if(event.type!=="drop")return;
      const selected=recipient;clear();
      if(!hit||!selected)return;
      if(selected!==target){ports.notify("接收手机已变化，请重新拖入");return;}
      if(!event.paths?.length||event.paths.length>20){ports.notify("每次拖入 1–20 个文件");return;}
      void ports.send([...event.paths],selected).catch(error=>{if(!disposed)ports.notify(String(error));});
    },
    dispose(){disposed=true;clear();}
  };
}
