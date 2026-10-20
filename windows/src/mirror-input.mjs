/** Coordinates cover only the visible source image, never the letterbox. */
/** @param {{width:number,height:number,left:number,top:number}} rect @param {number} width @param {number} height @param {number} x @param {number} y */
export function mirrorPoint(rect,width,height,x,y) {
  if(width<=0||height<=0||rect.width<=0||rect.height<=0)return null;
  const scale=Math.min(rect.width/width,rect.height/height),w=width*scale,h=height*scale;
  const left=rect.left+(rect.width-w)/2,top=rect.top+(rect.height-h)/2;
  if(x<left||x>left+w||y<top||y>top+h)return null;
  return {x:Math.round((x-left)/w*1_000_000),y:Math.round((y-top)/h*1_000_000)};
}
/** Split at Unicode scalar boundaries; surrogate halves never go over the wire. */
/** @param {string} text @param {number} limit */
export function textChunks(text,limit=2048) {
  const result=[];let chunk='',bytes=0;const encoder=new TextEncoder();
  for(const c of text.replaceAll('\0','')){const n=encoder.encode(c).length;if(bytes+n>limit){result.push(chunk);chunk='';bytes=0;}chunk+=c;bytes+=n;}
  if(chunk)result.push(chunk);return result;
}
