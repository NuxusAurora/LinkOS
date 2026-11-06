// Browser fixture only; no actual phone, authenticated session or business message.
import assert from "node:assert/strict";
import {createRequire} from "node:module";
import {mkdir,writeFile} from "node:fs/promises";
import path from "node:path";
const require=createRequire(import.meta.url);
const {chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||"playwright");
const [url,out]=process.argv.slice(2);
if(!url||!out)throw Error("Usage: node scripts/check-notification-replies.mjs <fixture-url> <output-directory>");
await mkdir(out,{recursive:true});
const browser=await chromium.launch({headless:true,channel:process.env.LINKOS_BROWSER_CHANNEL||"msedge"});
const page=await browser.newPage({viewport:{width:380,height:600},reducedMotion:"reduce"});
const errors=[];page.on("pageerror",e=>errors.push(String(e)));
const checks=[];
const wait=expression=>page.waitForFunction(expression,undefined,{timeout:6000});
try{
  await page.goto(url);await wait(()=>window.centerFixture&&document.querySelector(".notification-status")?.textContent==="通知同步中");
  await page.evaluate(()=>window.centerFixture.state.items=[{id:"b".repeat(32),revision:"c".repeat(32),app:"消息应用",title:"消息",text:"约定的测试内容",used:false,result:"idle",dismiss:true,actions:[{id:"d".repeat(32),label:"回复",kind:"reply"}]}]);
  await wait(()=>document.body.dataset.mode==="peek");await page.locator("#preview-open").click();
  await page.locator(".notification-actions textarea").fill("测试回复");
  await page.evaluate(()=>{const form=document.querySelector(".notification-actions form");form.dispatchEvent(new Event("submit",{bubbles:true,cancelable:true}));form.dispatchEvent(new Event("submit",{bubbles:true,cancelable:true}));});
  await wait(()=>document.querySelector(".notification-actions textarea").disabled);
  assert.equal(await page.evaluate(()=>window.centerFixture.calls.filter(c=>c.command==="notification_action").length),1);
  assert.equal(await page.locator(".notification-actions textarea").inputValue(),"测试回复");checks.push("immediate repeated submit sends once and keeps draft");
  for(const [result,label,used] of [["pending","等待手机确认",true],["submitted","已提交给手机应用",true],["unknown","结果未知，请在手机核对",true],["failed","手机未能执行操作，请在手机核对",true],["expired","通知已更新或过期",true],["locked","请先解锁手机，再点击操作",false],["disabled","手机通知同步已关闭",false]]){
    await page.evaluate(({result,used})=>Object.assign(window.centerFixture.state.items[0],{result,used}),{result,used});
    await page.waitForFunction(label=>document.querySelector(".notification-result")?.textContent===label,label);
    assert.equal(await page.locator(".notification-actions textarea").isDisabled(),used);
    assert.equal(await page.locator(".notification-actions textarea").inputValue(),"测试回复");
    assert.equal(await page.evaluate(()=>window.centerFixture.calls.filter(c=>c.command==="notification_action").length),1);
  }
  checks.push("seven per-item results retain the draft, follow consumed state and never auto-resend");
  await page.evaluate(()=>{const row=window.centerFixture.state.items[0];row.revision="e".repeat(32);row.result="idle";row.used=false;});
  await wait(()=>document.querySelector(".notification-actions textarea").dataset.key.endsWith("e".repeat(32)));
  assert.equal(await page.locator(".notification-actions textarea").inputValue(),"");checks.push("new revision never inherits an old reply draft");
  await page.evaluate(()=>{window.centerFixture.state.items[0].actions=[];});
  await wait(()=>document.querySelector(".notification-actions")?.textContent.includes("仅查看"));
  assert.equal(await page.locator(".notification-actions textarea").count(),0);checks.push("read-only notifications do not suggest replying to ordinary information");
  await page.evaluate(()=>window.centerFixture.state.items[0].actions=[{id:"f".repeat(32),label:"打开并投屏",kind:"button"}]);
  await wait(()=>document.querySelector(".notification-actions button")?.textContent==="打开并投屏");
  assert.equal(await page.locator(".notification-actions textarea").count(),0);
  await page.locator(".notification-actions button").click();
  await wait(()=>window.centerFixture.calls.filter(c=>c.command==="notification_action").length===2);
  const opened=await page.evaluate(()=>window.centerFixture.calls.filter(c=>c.command==="notification_action").at(-1));
  assert.equal(opened.args.command.action,"f".repeat(32));assert.equal(opened.args.command.revision,"e".repeat(32));assert.equal(opened.args.command.text,"");
  checks.push("open fallback sends only the exact original action/revision without reply text");
  await page.setViewportSize({width:320,height:480});await page.emulateMedia({colorScheme:"dark"});
  await page.evaluate(()=>{const row=window.centerFixture.state.items[0];row.title="很长的测试通知标题".repeat(6);row.result="unknown";row.used=true;document.documentElement.style.setProperty("--text-size","22px");});
  await wait(()=>document.querySelector(".notification-result")?.textContent==="结果未知，请在手机核对");
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
  await page.screenshot({path:path.join(out,"reply-dark-narrow.png")});checks.push("narrow dark long-content result stays within viewport");
  await page.evaluate(()=>{window.centerFixture.state.ready=false;window.centerFixture.state.items=[];});
  await wait(()=>document.querySelectorAll(".notification-row").length===0);checks.push("disconnect clears rows and their feedback");
  assert.deepEqual(errors,[]);await writeFile(path.join(out,"result.json"),JSON.stringify({passed:true,checks,errors},null,2));
  console.log(JSON.stringify({passed:true,checks:checks.length}));
}catch(e){await page.screenshot({path:path.join(out,"failure.png")});throw e}finally{await browser.close()}
