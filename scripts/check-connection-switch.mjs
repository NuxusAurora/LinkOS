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
const html=`<!doctype html><html lang="zh"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width"><link rel="stylesheet" href="/src/style.css"><link rel="stylesheet" href="/src/modules.css"><link rel="stylesheet" href="/src/phone-shell.css"></head><body><main class="phone-shell"><div class="shell-content"><div id="pairing-page" data-mode="manage"><section class="pairing" id="fixture"></section></div></div></main><p id="notice"></p><script type="module">
window.isTauri=true;
window.fixture={calls:[],fail:false,failRead:false,delay:0,state:{running:true,server_id:'fixture',endpoint:'wss://192.168.1.2:53317/linkos',addresses:['192.168.1.2'],device_name:'界面测试电脑',devices:[{device_id:'fixture',device_name:'界面测试手机',connected:true,transport:'Wi-Fi',last_seen:1796905366},{device_id:'other-fixture',device_name:'离线测试手机',connected:false,transport:null,last_seen:1796818966}],detail:'',qr_expires:null,wifi_running:true,bluetooth_running:true,usb_running:false,wifi_endpoint:'wss://192.168.1.2:53317/linkos',bluetooth_endpoint:'bt://02:12:34:56:78:9A/linkos',key_attempts_remaining:null}};
window.__TAURI_INTERNALS__={invoke:async(name,args)=>{
  const f=window.fixture,s=f.state;
  if(name==='usb_status') return {phase:'idle',detail:'尚未连接',devices:[],serial:''};
  if(name==='firewall_status') return {configured:true};
  if(name==='session_status'){if(f.failRead)throw Error('fixture unavailable');return structuredClone(s);}
  f.calls.push({name,args});
  switch(name) {
    case 'select_transport': {
      await new Promise(r=>setTimeout(r,f.delay));
      if(f.fail)throw Error('目标通道不可用');
      const bt=args.selection.transport==='bluetooth';
      s.devices[0].transport=bt?'蓝牙':'Wi-Fi';
      s.wifi_running=!bt;
      s.bluetooth_running=bt;
      break;
    }
    case 'stop_wifi_session': s.wifi_running=false;s.devices[0].connected=false;s.devices[0].transport=null;break;
    case 'start_session': s.wifi_running=true;break;
    case 'start_bluetooth_session': s.bluetooth_running=true;break;
    case 'stop_bluetooth_session': s.bluetooth_running=false;break;
    case 'connect_pc': {
      const r=args.request;
      if(r.action==='pair') s.devices.push({device_id:'pc',device_name:'测试电脑',pc_address:r.address,connected:true,transport:'Wi-Fi'});
      else Object.assign(s.devices.find(d=>d.device_id===r.device),{connected:true,transport:'Wi-Fi',pc_address:r.address});
      break;
    }
    case 'send_file':return true;
    case 'copy_chat_text': return;
    case 'pairing_qr': s.qr_expires=Math.floor(Date.now()/1000)+120;return {svg:'<svg xmlns="http://www.w3.org/2000/svg"/>',expires:s.qr_expires,key:'12345'};
    case 'revoke_device': s.devices=s.devices.filter(d=>d.device_id!==args.id);break;
    default: throw Error(name);
  }
  s.running=s.wifi_running||s.bluetooth_running||s.usb_running;
  if(!s.running)s.qr_expires=null;
  return structuredClone(s);
}};
const {mountPairing}=await import('/src/pairing.ts');mountPairing(document.querySelector('#fixture'),message=>document.querySelector('#notice').textContent=message);
</script></body></html>`;
const server=await createServer({root:path.join(root,"windows"),cacheDir:path.join(out,"vite-cache"),configFile:false,server:{host:"127.0.0.1",port:0},plugins:[{name:"connection-fixture",configureServer(s){s.middlewares.use((req,res,next)=>{if(req.url!=="/connection-fixture")return next();res.setHeader("Content-Type","text/html;charset=utf-8");res.end(html);});}}]});
await mkdir(out,{recursive:true});await server.listen();
const browser=await chromium.launch({headless:true,channel:"msedge"});
try {
 for(const width of [360,1000])for(const colorScheme of ["light","dark"]){
  const context=await browser.newContext({viewport:{width,height:900},colorScheme});const page=await context.newPage();const errors=[];page.on("pageerror",e=>errors.push(String(e)));
  await page.goto(`http://127.0.0.1:${server.httpServer.address().port}/connection-fixture`);
  const manager=page.locator('.device-management');
  const routeSettings=page.locator('.t-acc');
  const wifi=page.locator('#connect-wifi'),bt=page.locator('#connect-bluetooth');
  await page.waitForFunction(()=>document.querySelector('#manage-wifi')?.disabled===false);
  const selected=page.locator('#manage-name'),offline=manager.getByRole('button',{name:/离线测试手机/});
  assert.equal(await selected.innerText(),'界面测试手机');
  assert.equal(await page.locator('#manage-status').innerText(),'已连接（Wi-Fi）');
  assert.match(await page.locator('#manage-last-seen').innerText(),/2026/);
  const columns=await page.locator('.manage-columns').evaluate(e=>getComputedStyle(e).gridTemplateColumns.split(' ').length);
  assert.equal(columns,width===360?1:2);
  await offline.focus();
  await page.keyboard.press('Enter');
  assert.equal(await offline.getAttribute('aria-pressed'),'true');
  assert.equal(await selected.innerText(),'离线测试手机');
  assert.equal(await page.locator('#manage-connect-help').isVisible(),true);
  await page.evaluate(()=>window.fixture.state.devices[1].device_name='离线测试手机 B');
  await page.waitForFunction(()=>document.querySelector('#manage-name').textContent.endsWith(' B'));
  assert.equal(await page.evaluate(()=>document.activeElement.dataset.device),'other-fixture');
  assert.deepEqual(await page.evaluate(()=>window.fixture.calls),[]);
  await page.screenshot({path:path.join(out,`manage-${width}-${colorScheme}.png`),fullPage:true});
  await page.locator('#manage-copy').click();
  assert.deepEqual(await page.evaluate(()=>window.fixture.calls.at(-1)),{name:'copy_chat_text',args:{text:'other-fixture'}});
  await page.locator('#manage-revoke').click();
  const dialog=page.getByRole('dialog');
  assert.match(await dialog.innerText(),/离线测试手机 B/);
  assert.equal(await page.evaluate(()=>document.activeElement.textContent),'取消');
  await page.keyboard.press('Escape');
  await dialog.waitFor({state:'hidden'});
  assert.equal(await page.evaluate(()=>window.fixture.calls.filter(c=>c.name==='revoke_device').length),0);
  await page.locator('#connect-usb').click();
  assert.equal(await page.locator('#usb-panel').isVisible(),true);
  assert.equal(await page.evaluate(()=>window.fixture.calls.some(c=>c.name==='usb_action')),false);
  await page.locator('#connect-usb').click();
  const manageWifi=page.locator('#manage-wifi'),manageBluetooth=page.locator('#manage-bluetooth');
  assert.equal(await manageBluetooth.getAttribute('aria-pressed'),'true');
  await manageBluetooth.click();
  await page.waitForFunction(()=>document.querySelector('#manage-bluetooth').getAttribute('aria-pressed')==='false');
  await manageWifi.click();
  await page.waitForFunction(()=>document.querySelector('#session-detail').textContent==='所有连接方式均已关闭');
  assert.equal(await page.locator('#qr-create').isDisabled(),true);
  await manageWifi.click();
  await page.waitForFunction(()=>!document.querySelector('#qr-create').disabled);
  assert.equal(await page.evaluate(()=>window.fixture.calls.some(c=>c.name==='select_transport')),false);
  await page.locator('#qr-create').click();
  await page.locator('#pairing-qr').waitFor();
  assert.equal(await page.locator('#pairing-key').innerText(),'12345');
  await page.evaluate(()=>{window.fixture.state.devices[0].connected=true;window.fixture.state.devices[0].transport='Wi-Fi';});
  await page.waitForFunction(()=>document.querySelector('#connect-wifi').getAttribute('aria-pressed')==='true');
  await routeSettings.evaluate(el=>{
    el.closest('#pairing-page').dataset.mode='connection';
    el.dataset.open='true';
    const panel=el.querySelector('#connection-options');
    panel.inert=false;
    panel.setAttribute('aria-hidden','false');
  });
  await wifi.waitFor();
  assert.equal(await wifi.getAttribute('aria-pressed'),'true');
  await page.evaluate(()=>window.fixture.delay=300);await bt.click();assert.equal(await bt.isDisabled(),true);assert.equal(await wifi.isDisabled(),true);
  await page.waitForFunction(()=>!document.querySelector('#connect-bluetooth').disabled);
  assert.equal(await bt.getAttribute('aria-pressed'),'true');assert.equal(await wifi.getAttribute('aria-pressed'),'false');
  assert.deepEqual(await page.evaluate(()=>window.fixture.calls.find(c=>c.name==='select_transport')),{name:'select_transport',args:{selection:{transport:'bluetooth',ip:null}}});
  await wifi.click();await page.waitForFunction(()=>!document.querySelector('#connect-wifi').disabled);assert.equal(await wifi.getAttribute('aria-pressed'),'true');
  await page.evaluate(()=>window.fixture.fail=true);await bt.click();await page.waitForFunction(()=>!document.querySelector('#connect-bluetooth').disabled);
  assert.equal(await wifi.getAttribute('aria-pressed'),'true');assert.match(await page.locator('#notice').innerText(),/目标通道不可用/);
  assert(await page.locator('#session-detail').textContent().then(t=>t.includes('Wi-Fi')));
  const bounds=await bt.boundingBox();assert(bounds.x>=0 && bounds.x+bounds.width<=width);
  for(const button of [wifi,bt]) {
   const contrast=await button.evaluate(e=>{const s=getComputedStyle(e);const lum=c=>{const v=c.match(/[\d.]+/g).slice(0,3).map(Number).map(x=>{x/=255;return x<=.04045?x/12.92:((x+.055)/1.055)**2.4;});return v[0]*.2126+v[1]*.7152+v[2]*.0722;};const a=lum(s.color),b=lum(s.backgroundColor);return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);});
   assert(contrast>=4.5,`Connection button contrast ${contrast}`);
  }
  await routeSettings.evaluate(el=>{el.closest('#pairing-page').dataset.mode='manage';});
  assert.equal(await selected.innerText(),'离线测试手机 B');
  await page.locator('#manage-revoke').click();
  await dialog.locator('#manage-revoke-confirm').click();
  await page.waitForFunction(()=>document.querySelector('#manage-name').textContent==='界面测试手机');
  assert.deepEqual(await page.evaluate(()=>window.fixture.calls.filter(c=>c.name==='revoke_device')),[{name:'revoke_device',args:{id:'other-fixture'}}]);
  await page.evaluate(()=>window.fixture.failRead=true);
  await page.waitForFunction(()=>document.querySelector('#session-detail').textContent==='无法读取连接状态');
  assert.equal(await page.locator('#manage-selected').isVisible(),false);
  assert.equal(await manageWifi.isDisabled(),true);
  await page.evaluate(()=>{window.fixture.failRead=false;window.fixture.state.devices=[];});
  await page.waitForFunction(()=>document.querySelector('#trusted-empty').textContent==='还没有绑定设备');
  assert.equal(await page.locator('#manage-empty').innerText(),'绑定设备后可查看详情');
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  await page.locator('#pc-add').click();
  assert(await page.locator('#pc-address').evaluate(e=>e===document.activeElement));
  await page.locator('#pc-address').fill('192.168.1.21');
  await page.locator('#pc-code').fill('01234');
  await page.locator('#pc-code').screenshot({path:path.join(out,`code-${width}-${colorScheme}.png`)});
  await page.locator('.trusted-panel').screenshot({path:path.join(out,`pc-${width}-${colorScheme}.png`)});
  await page.locator('#pc-code').press('Enter');
  await page.locator('#pc-send').waitFor();
  assert.equal(await page.locator('#pc-code').inputValue(),'');
  await page.locator('#pc-send').click();
  assert.deepEqual(await page.evaluate(()=>window.fixture.calls.find(c=>c.name==='send_file').args),{device:'pc'});
  await page.evaluate(()=>Object.assign(window.fixture.state.devices[0],{connected:false,transport:null}));
  await page.locator('#pc-host').waitFor();
  await page.locator('#pc-host').fill('192.168.1.22');
  await page.locator('#pc-reconnect').click();
  await page.locator('#pc-send').waitFor();
  assert.deepEqual(await page.evaluate(()=>window.fixture.calls.filter(c=>c.name==='connect_pc').map(c=>c.args.request)),[
    {action:'pair',address:'192.168.1.21',code:'01234'},{action:'connect',device:'pc',address:'192.168.1.22'}
  ]);
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  assert.deepEqual(errors,[]);
  await context.close();
 }
 console.log('PASS device management and route switching: four viewport/theme combinations, selection, focus, pairing, copy, USB disclosure, revoke, empty and read failure states');
} finally {await browser.close();await server.close();}
