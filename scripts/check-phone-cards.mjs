// Browser fixture only; native API/telephony is validated separately.
import assert from "node:assert/strict";
import {createRequire} from "node:module";
import {mkdir,writeFile} from "node:fs/promises";
import path from "node:path";
const require=createRequire(import.meta.url);
const {chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||"playwright");
const [url,out]=process.argv.slice(2);if(!url||!out)throw Error("fixture URL and output required");
await mkdir(out,{recursive:true});
const browser=await chromium.launch({headless:true,channel:"msedge"});
const page=await browser.newPage({viewport:{width:380,height:620},reducedMotion:"reduce"});
const errors=[];page.on("pageerror",e=>errors.push(String(e)));const checks=[];
try{
 await page.goto(url);await page.waitForFunction(()=>window.centerFixture&&document.querySelector(".notification-status")?.textContent==="通知同步中");
 await page.evaluate(()=>window.centerFixture.state.items=[{id:"b".repeat(32),revision:"c".repeat(32),app:"电话",title:"测试来电",text:"测试联系人",call:"ringing",used:false,dismiss:false,result:"idle",actions:[{id:"d".repeat(32),label:"接听",kind:"button"},{id:"e".repeat(32),label:"拒接",kind:"button"}]}]);
 await page.waitForFunction(()=>document.body.dataset.mode==="peek");await page.locator("#preview-open").click();await page.locator(".notification-call").waitFor();
 assert.equal(await page.locator(".notification-call-state").textContent(),"来电");assert.ok((await page.locator(".notification-call").textContent()).includes("声音由手机处理"));assert.equal(await page.locator(".notification-call textarea").count(),0);
 const answer=page.getByRole("button",{name:"接听",exact:true});await answer.focus();await page.keyboard.press("Enter");await page.waitForFunction(()=>window.centerFixture.calls.some(c=>c.command==="notification_action"));
 assert.equal(await page.evaluate(()=>window.centerFixture.calls.filter(c=>c.command==="notification_action").length),1);checks.push("incoming call shows real buttons and phone audio; keyboard submits once");
 await page.evaluate(()=>Object.assign(window.centerFixture.state.items[0],{revision:"f".repeat(32),call:"ongoing",used:false,result:"idle",actions:[{id:"a".repeat(32),label:"挂断",kind:"button"}]}));
 await page.waitForFunction(()=>document.querySelector(".notification-call-state")?.textContent==="电话进行中");assert.equal(await page.getByRole("button",{name:"挂断",exact:true}).isEnabled(),true);checks.push("new phone revision replaces incoming controls with hangup without a fabricated timer");
 await page.screenshot({path:path.join(out,"phone-call-light.png")});
 await page.setViewportSize({width:320,height:480});await page.emulateMedia({colorScheme:"dark"});await page.evaluate(()=>{window.centerFixture.state.items[0].actions=[];window.centerFixture.state.items[0].title="很长的测试联系人".repeat(8);document.documentElement.style.setProperty("--text-size","22px");});
 await page.waitForFunction(()=>document.querySelector(".notification-actions")?.textContent.includes("请在手机处理"));assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);assert.equal(await page.locator(".notification-actions button").count(),0);await page.screenshot({path:path.join(out,"phone-call-dark-narrow.png")});checks.push("missing native button stays on phone; dark narrow large text does not overflow");
 await page.evaluate(()=>{window.centerFixture.state.ready=false;window.centerFixture.state.items=[];});await page.waitForFunction(()=>document.querySelectorAll(".notification-call").length===0);checks.push("disconnect removes stale call controls");
 assert.deepEqual(errors,[]);await writeFile(path.join(out,"result.json"),JSON.stringify({passed:true,checks}));console.log(JSON.stringify({passed:true,checks:checks.length}));
}catch(e){await page.screenshot({path:path.join(out,"failure.png")});throw e}finally{await browser.close()}
