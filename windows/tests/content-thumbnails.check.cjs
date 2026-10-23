const {chromium}=require(process.env.PLAYWRIGHT_MODULE||'playwright');
const assert=require('node:assert/strict');
(async()=>{
 const browser=await chromium.launch({headless:true,executablePath:process.env.LINKOS_BROWSER});
 try{
  const page=await browser.newPage();await page.goto(`${process.env.LINKOS_UI_URL}/tests/ux-preview.html`);
  const result=await page.evaluate(async()=>{
   const {createInboxThumbnails}=await import('/src/inbox-content.ts');
   const parent=document.createElement('section');parent.style.cssText='position:fixed;inset:0;z-index:10000;background:white;overflow:auto';document.body.append(parent);
   let running=0,max=0,calls=0;const resolvers=[];
   const loader=createInboxThumbnails(task=>{calls++;running++;max=Math.max(max,running);return new Promise((res,rej)=>resolvers.push(()=>{running--;task.name==='missing.docx'?rej('Office缩略图需要Office预览组件或LibreOffice'):res({mime:'image/jpeg',data:'invalid',width:1,height:1});}));});
   const node=name=>{const n=document.createElement('span');n.style.cssText='display:block;height:30px';parent.append(n);loader.attach(n,{id:name,device_id:'phone',name,direction:'receive',phase:'completed',location:'received',updated_at:1});return n;};
   const names=['page.pdf','word.docx','sheet.xlsx','slides.pptx','movie.mp4','missing.docx'];const nodes=names.map(node);
   await new Promise(r=>setTimeout(r,200));const firstCalls=calls;
   for(let i=0;i<8;i++){resolvers.splice(0).forEach(r=>r());await new Promise(r=>setTimeout(r,100));}
   const error=nodes.at(-1).title;const before=calls;
   loader.reset();const old=node('late.pdf');await new Promise(r=>setTimeout(r,100));loader.reset();old.remove();const fresh=node('fresh.pdf');resolvers.splice(0).forEach(r=>r());await new Promise(r=>setTimeout(r,100));
   const retired=old.querySelector('img')===null;
   loader.dispose();resolvers.splice(0).forEach(r=>r());await new Promise(r=>setTimeout(r,100));const disposed=fresh.querySelector('img')===null;parent.remove();
   return {max,firstCalls,before,error,retired,disposed};
  });
  assert.equal(result.max,2);assert.equal(result.firstCalls,2);assert.equal(result.before,6);assert.match(result.error,/Office.*LibreOffice/);assert(result.retired);assert(result.disposed);console.log('PASS 6 document/video formats, two concurrent, missing component, generation and dispose');
 }finally{await browser.close();}
})().catch(e=>{console.error(e);process.exitCode=1;});
