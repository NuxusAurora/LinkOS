// Renderer-only fixture: verify transparent paint bounds without a real phone.
import assert from "node:assert/strict";
import {createRequire} from "node:module";
import {mkdir,writeFile} from "node:fs/promises";
import path from "node:path";
const require=createRequire(import.meta.url);
const {chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||"playwright");
const [url,out]=process.argv.slice(2);
if(!url||!out)throw Error("Usage: check-notification-badge.mjs <fixture-url> <output>");
await mkdir(out,{recursive:true});
const browser=await chromium.launch({headless:true,channel:process.env.LINKOS_BROWSER_CHANNEL||"msedge"});
const results=[];
try{
 for(const viewportSize of [81,96])for(const deviceScaleFactor of [1,1.5,2.5])for(const colorScheme of ["light","dark"]){
  const context=await browser.newContext({viewport:{width:viewportSize,height:viewportSize},deviceScaleFactor,colorScheme,reducedMotion:"reduce"});
  const page=await context.newPage(),errors=[];page.on("pageerror",e=>errors.push(String(e)));
  await page.goto(url);await page.waitForSelector(".notification-status",{state:"attached"});
  await page.waitForFunction(()=>document.querySelector("#chat-ball").onclick);
  for(const count of [2,100]){
   await page.evaluate(count=>{window.centerFixture.state.items=Array.from({length:count},(_,i)=>({id:i.toString(16).padStart(32,"0"),revision:"b".repeat(32),app:"Test",title:"Badge test",text:"",dismiss:false,used:false,actions:[]}));},count);
   await page.waitForFunction(count=>document.querySelector("#notification-count").textContent===(count>99?"99+":String(count)),count);
   await page.locator("#preview-close").evaluate(e=>e.click());await page.waitForFunction(()=>document.body.dataset.mode==="ball");
   const metrics=await page.evaluate(()=>{const b=document.querySelector("#chat-ball"),n=document.querySelector("#notification-count"),r=b.getBoundingClientRect(),t=n.getBoundingClientRect(),face=getComputedStyle(b,"::before");return {button:{x:r.x,y:r.y,w:r.width,h:r.height},badge:{x:t.x,y:t.y,w:t.width,h:t.height},background:getComputedStyle(b).backgroundColor,faceSize:[face.width,face.height]};});
   assert.equal(metrics.button.w,viewportSize);assert.equal(metrics.button.h,viewportSize);
   assert(metrics.badge.x>=metrics.button.x&&metrics.badge.y>=metrics.button.y&&metrics.badge.x+metrics.badge.w<=viewportSize&&metrics.badge.y+metrics.badge.h<=viewportSize,"Badge must be inside the transparent button paint bounds");
   assert.equal(metrics.background,"rgba(0, 0, 0, 0)");assert.deepEqual(metrics.faceSize,["64px","64px"]);
   await page.mouse.move(97,97);
   const png=await page.screenshot({omitBackground:true});
   const alpha=await page.evaluate(async bytes=>{const image=await createImageBitmap(new Blob([new Uint8Array(bytes)],{type:"image/png"}));const canvas=new OffscreenCanvas(image.width,image.height),c=canvas.getContext("2d");c.drawImage(image,0,0);return [[0,0],[image.width-1,0],[0,image.height-1],[image.width-1,image.height-1]].map(([x,y])=>c.getImageData(x,y,1,1).data[3]);},Array.from(png));
   assert.deepEqual(alpha,[0,0,0,0],"Transparent corners must stay transparent, with no dark fill");
   if(viewportSize===96&&deviceScaleFactor===2.5&&colorScheme==="dark"&&count===2){
    await writeFile(path.join(out,"badge-transparent.png"),png);
    await page.evaluate(()=>document.documentElement.style.background="#d5e4ed");await page.screenshot({path:path.join(out,"badge-on-light.png")});
    await page.evaluate(()=>document.documentElement.style.background="conic-gradient(#eee 25%,#a8bac8 0 50%,#eee 0 75%,#a8bac8 0) 0 0 / 8px 8px");await page.screenshot({path:path.join(out,"badge-on-checker.png")});
    await page.evaluate(()=>document.documentElement.style.background="");
   }
   results.push({viewportSize,deviceScaleFactor,colorScheme,count,metrics,alpha});
  }
  await page.evaluate(()=>{document.querySelector("#notification-count").classList.add("dot");});
  assert.deepEqual(await page.locator("#notification-count").evaluate(e=>{const r=e.getBoundingClientRect();return [r.width,r.height,r.x>=0&&r.y>=0&&r.right<=innerWidth&&r.bottom<=innerHeight];}),[12,12,true]);
  await page.locator("#chat-ball").click();await page.waitForFunction(()=>document.body.dataset.mode==="center");
  assert.equal(await page.locator("#notification-count").isVisible(),false);
  assert.deepEqual(errors,[]);await context.close();
 }
 await writeFile(path.join(out,"badge-results.json"),JSON.stringify(results,null,2));
 console.log("PASS badge paint bounds/transparency: 81/96px, 3 scales, light/dark, 2/99+, dot and expanded state");
}finally{await browser.close();}
