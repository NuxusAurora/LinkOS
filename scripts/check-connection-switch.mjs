// Renderer fixture; no real phone, desktop API, identity, or Bluetooth adapter is used.
import assert from "node:assert/strict";
import {createRequire} from "node:module";
import {mkdir} from "node:fs/promises";
import path from "node:path";
import {pathToFileURL} from "node:url";
const require=createRequire(import.meta.url);
const {chromium}=require(process.env.LINKOS_PLAYWRIGHT_PATH||"playwright");
const root=path.resolve(process.argv[2]||"."),out=path.resolve(process.argv[3]||".builds/connection-switch");
const {createServer}=await import(pathToFileURL(path.join(root,"windows/node_modules/vite/dist/node/index.js")).href);
const html=`<!doctype html><html lang="zh"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width"><link rel="stylesheet" href="/src/style.css"><link rel="stylesheet" href="/src/modules.css"><link rel="stylesheet" href="/src/phone-shell.css"></head><body><main class="phone-shell"><div class="shell-content" id="fixture"></div></main><p id="notice"></p><script type="module">
window.isTauri=true;
window.fixture={calls:[],fail:false,delay:0,state:{running:true,server_id:'fixture',endpoint:'wss://192.168.1.2:53317/linkos',addresses:['192.168.1.2'],device_name:'界面测试电脑',devices:[{device_id:'fixture',device_name:'界面测试手机',connected:true,transport:'Wi-Fi'}],detail:'',qr_expires:null,wifi_running:true,bluetooth_running:true,wifi_endpoint:'wss://192.168.1.2:53317/linkos',bluetooth_endpoint:'bt://02:12:34:56:78:9A/linkos',key_attempts_remaining:null}};
window.__TAURI_INTERNALS__={invoke:async(name,args)=>{const f=window.fixture;if(name==='usb_status')return {phase:'idle',detail:'',devices:[],serial:''};if(name==='firewall_status')return {configured:true};if(name==='session_status')return structuredClone(f.state);f.calls.push({name,args});if(name!=='select_transport')throw Error(name);await new Promise(r=>setTimeout(r,f.delay));if(f.fail)throw Error('目标通道不可用');const bt=args.selection.transport==='bluetooth';f.state.devices[0].transport=bt?'蓝牙':'Wi-Fi';f.state.wifi_running=!bt;f.state.bluetooth_running=bt;return structuredClone(f.state);}};
const {mountPairing}=await import('/src/pairing.ts');mountPairing(document.querySelector('#fixture'),message=>document.querySelector('#notice').textContent=message);
</script></body></html>`;
const server=await createServer({root:path.join(root,"windows"),cacheDir:path.join(out,"vite-cache"),configFile:false,server:{host:"127.0.0.1",port:0},plugins:[{name:"connection-fixture",configureServer(s){s.middlewares.use((req,res,next)=>{if(req.url!=="/connection-fixture")return next();res.setHeader("Content-Type","text/html;charset=utf-8");res.end(html);});}}]});
await mkdir(out,{recursive:true});await server.listen();
const browser=await chromium.launch({headless:true,channel:"msedge"});
try {
 for(const width of [360,1000])for(const colorScheme of ["light","dark"]){
  const context=await browser.newContext({viewport:{width,height:900},colorScheme});const page=await context.newPage();const errors=[];page.on("pageerror",e=>errors.push(String(e)));
  await page.goto(`http://127.0.0.1:${server.httpServer.address().port}/connection-fixture`);
  const wifi=page.locator('#connect-wifi'),bt=page.locator('#connect-bluetooth');await wifi.waitFor();await page.waitForFunction(()=>!document.querySelector('#connect-wifi').disabled);
  assert.equal(await wifi.getAttribute('aria-pressed'),'true');
  await page.evaluate(()=>window.fixture.delay=300);await bt.click();assert.equal(await bt.isDisabled(),true);assert.equal(await wifi.isDisabled(),true);
  await page.waitForFunction(()=>!document.querySelector('#connect-bluetooth').disabled);
  assert.equal(await bt.getAttribute('aria-pressed'),'true');assert.equal(await wifi.getAttribute('aria-pressed'),'false');
  assert.deepEqual(await page.evaluate(()=>window.fixture.calls[0]),{name:'select_transport',args:{selection:{transport:'bluetooth',ip:null}}});
  await wifi.click();await page.waitForFunction(()=>!document.querySelector('#connect-wifi').disabled);assert.equal(await wifi.getAttribute('aria-pressed'),'true');
  await page.evaluate(()=>window.fixture.fail=true);await bt.click();await page.waitForFunction(()=>!document.querySelector('#connect-bluetooth').disabled);
  assert.equal(await wifi.getAttribute('aria-pressed'),'true');assert.match(await page.locator('#notice').innerText(),/目标通道不可用/);
  assert(await page.locator('#session-detail').innerText().then(t=>t.includes('Wi-Fi')));
  const bounds=await bt.boundingBox();assert(bounds.x>=0 && bounds.x+bounds.width<=width);
  for(const button of [wifi,bt]) {
   const contrast=await button.evaluate(e=>{const s=getComputedStyle(e);const lum=c=>{const v=c.match(/[\d.]+/g).slice(0,3).map(Number).map(x=>{x/=255;return x<=.04045?x/12.92:((x+.055)/1.055)**2.4;});return v[0]*.2126+v[1]*.7152+v[2]*.0722;};const a=lum(s.color),b=lum(s.backgroundColor);return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);});
   assert(contrast>=4.5,`Connection button contrast ${contrast}`);
  }
  assert.deepEqual(errors,[]);await page.screenshot({path:path.join(out,`desktop-${width}-${colorScheme}.png`),fullPage:true});await context.close();
 }
 console.log('PASS connection UI: four viewport/theme combinations, direct commands both ways, busy and failure retaining actual status');
} finally {await browser.close();await server.close();}
