// Browser renderer/IPC fixture only; never an authenticated phone or native resize claim.
import assert from "node:assert/strict";
import {createRequire} from "node:module";
import {mkdir,writeFile} from "node:fs/promises";
import path from "node:path";
const require=createRequire(import.meta.url);
const {chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||"playwright");
const [url,out]=process.argv.slice(2);
await mkdir(out,{recursive:true});
const browser=await chromium.launch({headless:true,channel:"msedge"});
const page=await browser.newPage({viewport:{width:380,height:600},reducedMotion:"reduce"});
const errors=[];page.on("pageerror",e=>errors.push(String(e)));
async function ready(){await page.waitForFunction(()=>document.querySelector(".notification-status")?.textContent==="通知同步中");}
async function open(){await page.goto(url);await ready();await page.locator("#chat-ball").click();await page.locator("#appearance-tab").click();}
async function set(id,value){await page.locator(`#appearance-${id}`).evaluate((e,v)=>{e.value=String(v);e.dispatchEvent(new Event("input"));e.dispatchEvent(new Event("change"));},value);}
try {
  await open();
  for(const [id,value] of Object.entries({ballSize:112,panelWidth:320,panelHeight:420,fontSize:22,spacing:150}))await set(id,value);
  await page.waitForFunction(()=>JSON.parse(document.documentElement.dataset.layout).panelHeight===420);
  assert.deepEqual(await page.evaluate(()=>JSON.parse(document.documentElement.dataset.layout)),{expanded:true,preview:false,ballSize:144,panelWidth:320,panelHeight:420,previewHeight:464});
  await page.setViewportSize({width:320,height:420});await page.emulateMedia({colorScheme:"dark"});
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
  await page.locator("#appearance-reset").scrollIntoViewIfNeeded();
  await page.screenshot({path:path.join(out,"appearance-dark-large.png")});
  await page.reload();await ready();await page.locator("#chat-ball").click();await page.locator("#appearance-tab").click();
  assert.equal(await page.locator("#appearance-fontSize").inputValue(),"22");
  assert.equal(await page.locator("#appearance-spacing").inputValue(),"150");
  await page.locator("#notifications-tab").click();
  await page.evaluate(()=>window.centerFixture.state.items=[{id:"a".repeat(32),revision:"b".repeat(32),app:"抖音",title:"落 [互相关注]",text:"推荐了视频：这是长通知内容，用来核对换行、字号和内容间距。".repeat(3),dismiss:true,used:false,actions:[]}]);
  await page.waitForSelector(".notification-row");
  assert.equal(await page.getByRole("button",{name:"关闭手机通知",exact:true}).count(),0);
  assert.equal(await page.locator(".notification-row h2").evaluate(e=>getComputedStyle(e).fontSize),"22px");
  assert.equal(await page.locator(".notification-row").evaluate(e=>getComputedStyle(e).paddingTop),"24px");
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
  await page.screenshot({path:path.join(out,"notifications-dark-large.png")});
  await page.locator("#collapse-center").click();
  await page.evaluate(()=>window.centerFixture.state.items[0].revision="c".repeat(32));
  await page.waitForFunction(()=>document.body.dataset.mode==="peek");
  for(const height of [279,394]) {
    await page.setViewportSize({width:272,height});
    const bounds=await page.locator("#notification-preview").boundingBox();
    assert.ok(bounds.y>=0&&bounds.y+bounds.height<=height);
  }
  await page.screenshot({path:path.join(out,"preview-large.png")});
  await page.locator("#preview-open").click();await page.setViewportSize({width:320,height:420});
  await page.locator("#appearance-tab").click();await page.locator("#appearance-reset").click();
  await page.waitForFunction(()=>JSON.parse(document.documentElement.dataset.layout).panelWidth===380);
  assert.equal(await page.locator("#appearance-fontSize").inputValue(),"14");
  await set("ballSize",48);await page.locator("#collapse-center").click();await page.setViewportSize({width:68,height:68});
  const ball=await page.locator("#chat-ball").evaluate(e=>({w:e.getBoundingClientRect().width,circle:getComputedStyle(e,"::before").width}));
  assert.equal(ball.w,68);assert.equal(ball.circle,"48px");
  await page.reload();await ready();assert.equal(await page.locator("#appearance-ballSize").inputValue(),"48");
  await page.evaluate(()=>localStorage.setItem("linkos-floating-appearance-v1","broken"));await page.reload();await ready();
  assert.equal(await page.locator("#appearance-ballSize").inputValue(),"64");
  assert.deepEqual(errors,[]);
  await writeFile(path.join(out,"result.json"),JSON.stringify({passed:true,checks:["five settings and bounded native payload","large text/narrow dark scrolling","persist/reload/reset/corrupt storage","dismiss absent","small ball geometry","large preview fits scaled and constrained viewport"],errors},null,2));
} finally {await browser.close();}
