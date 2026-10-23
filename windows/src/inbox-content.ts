export type InboxTask={id:string;device_id:string;name:string;direction:string;phase:string;location:string;updated_at:number};
type Preview={mime:string;data:string;width:number;height:number};
export const fileType=(name:string)=>name.includes('.')?name.split('.').pop()!.slice(0,10).toUpperCase():"文件";
const previewType=(name:string)=>/\.(jpe?g|png|gif|webp|bmp|pdf|docx?|xlsx?|pptx?|odt|ods|odp|mp4|m4v|mov|mkv|avi|webm|wmv|3gp)$/i.test(name);
type CachedPreview={url:string;error?:string};

// Presentation-only: no host paths are accepted by the loader. Two decodes at a time,
// visible rows only, bounded display copies, and no callbacks into retired rows.
export function createInboxThumbnails(load:(task:InboxTask)=>Promise<Preview>) {
  const cache=new Map<string,CachedPreview>();
  let generation=0,running=0,disposed=false;
  const queue:{task:InboxTask;node:HTMLElement;key:string;generation:number}[]=[];
  const pending=new Map<Element,{task:InboxTask;key:string}>();
  const observer=new IntersectionObserver(entries=>{
    for(const entry of entries)if(entry.isIntersecting){
      const item=pending.get(entry.target);observer.unobserve(entry.target);pending.delete(entry.target);
      if(item)queue.push({...item,node:entry.target as HTMLElement,generation});
    }
    pump();
  },{rootMargin:'120px'});
  function show(node:HTMLElement,{url,error}:CachedPreview){
    if(!url){node.title=error||'缩略图不可用，请打开文件查看';if(error?.includes('需要Office'))node.textContent='缺少组件';node.removeAttribute('aria-hidden');node.setAttribute('role','img');node.setAttribute('aria-label',node.title);return;}
    const fallback=node.textContent;
    const image=document.createElement('img');image.alt='';image.src=url;image.decoding='async';
    image.onerror=()=>{node.textContent=fallback;node.title='缩略图不可用，请打开文件查看';};
    node.replaceChildren(image);node.title='';
  }
  function pump(){
    while(!disposed&&running<2&&queue.length){
      const item=queue.shift()!;if(item.generation!==generation)continue;
      running++;
      void load(item.task).then((p):CachedPreview=>({url:p.mime==='image/jpeg'&&p.data.length<=700000?`data:image/jpeg;base64,${p.data}`:''}),
        (e):CachedPreview=>({url:'',error:typeof e==='string'?e.slice(0,160):'缩略图不可用，请打开文件查看'}))
        .then(preview=>{
          if(disposed||item.generation!==generation)return;
          cache.set(item.key,preview);while(cache.size>60)cache.delete(cache.keys().next().value!);
          if(item.node.isConnected)show(item.node,preview);
        }).finally(()=>{running--;pump();});
    }
  }
  return {
    reset(){generation++;queue.length=0;pending.clear();observer.disconnect();},
    attach(node:HTMLElement,task:InboxTask){
      node.className='inbox-thumbnail';node.textContent=fileType(task.name);node.setAttribute('aria-hidden','true');
      if(task.direction!=='receive'||task.phase!=='completed'||!task.location||!previewType(task.name))return;
      const key=JSON.stringify([task.device_id,task.id,task.updated_at]);
      if(cache.has(key))show(node,cache.get(key)!);
      else {pending.set(node,{task,key});observer.observe(node);}
    },
    dispose(){disposed=true;this.reset();cache.clear();}
  };
}
