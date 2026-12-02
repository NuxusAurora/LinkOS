import { mountFirewall } from "./firewall";
import {mountUsb} from "./usb";
import { invoke, isTauri } from "@tauri-apps/api/core";
import {connectionLabel,visibleTransport} from "./connection-presentation.mjs";

type Device = { device_id: string; device_name: string; connected: boolean; network_transport?: string | null; transport: string | null };
type SessionSnapshot = { running: boolean; server_id: string; endpoint: string; addresses: string[]; device_name:string; devices: Device[]; detail: string; qr_expires: number | null; wifi_running: boolean; bluetooth_running: boolean; wifi_endpoint: string; bluetooth_endpoint: string; key_attempts_remaining: number | null };
type Qr = { svg: string; expires: number; key: string };

export function mountPairing(host: HTMLElement, notify: (message: string) => void) {
  host.innerHTML = `<p id="session-detail" role="status" aria-live="polite">正在读取连接…</p>
    <div class="pairing-actions transport-switch" role="group" aria-label="切换连接方式"><button id="connect-wifi" class="secondary" disabled>Wi-Fi</button><button id="connect-bluetooth" class="secondary" disabled>蓝牙</button><button id="connect-usb" class="secondary" aria-expanded="false" aria-controls="usb-panel">USB</button></div>
    <section id="usb-panel" aria-label="USB 有线连接" hidden></section>
    <div class="trusted-panel"><h3>已绑定设备</h3><div id="trusted-devices">正在读取…</div></div>
    <div class="pairing-actions"><button id="qr-create" disabled>添加手机</button></div>
    <div id="qr-panel" hidden><p id="qr-hint" role="status"></p><div class="key-pairing"><h3>在手机输入 5 位配对码</h3><div id="pairing-key" aria-label="配对码"></div><p>同一 Wi-Fi，或已在系统中配对蓝牙。也可以扫码绑定。</p></div><img id="pairing-qr" alt="使用手机 LinkOS 扫码绑定" width="320" height="320" hidden></div>
    <div class="t-acc" data-open="false"><button class="t-acc-head secondary" aria-expanded="false" aria-controls="connection-options">连接设置<span class="t-acc-chevron"><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6.5L8 10.5L12 6.5"/></svg></span></button>
    <div id="connection-options" class="t-acc-panel" inert aria-hidden="true"><div class="t-acc-panel-inner">
    <label for="computer-name">电脑名称</label><input id="computer-name" value="我的电脑" maxlength="64" autocomplete="off"><button id="computer-name-save" class="secondary">保存名称</button>
    <label for="local-ip">Wi-Fi 地址</label><select id="local-ip" aria-label="电脑的局域网地址"></select>
    <div class="transport-options"><label><span>Wi-Fi</span><input id="wifi-enabled" type="checkbox" role="switch" aria-label="开启 Wi-Fi 连接服务"><small id="wifi-status">读取中</small></label><label><span>蓝牙</span><input id="bluetooth-enabled" type="checkbox" role="switch" aria-label="开启蓝牙连接服务"><small id="bluetooth-status">读取中</small></label></div>
    <div id="firewall-settings"></div><p>蓝牙首次使用需在系统设置中配对。</p><p id="connection-diagnostic" role="status"></p>
    </div></div></div>`;
  const el = <T extends HTMLElement>(id: string) => host.querySelector<T>(`#${id}`)!;
  mountFirewall(el("firewall-settings"), notify);
  mountUsb(el("usb-panel"),notify);
  el("connect-usb").addEventListener("click",()=>{const panel=el("usb-panel");panel.hidden=!panel.hidden;el("connect-usb").setAttribute("aria-expanded",String(!panel.hidden));});
  const ip = el<HTMLSelectElement>("local-ip");
  const qrImage = el<HTMLImageElement>("pairing-qr");
  let snapshot: SessionSnapshot | undefined;
  let busy = false;
  let expiry = 0;
  let lastDevices = "";
  let loadedName = false;
  const native = isTauri();
  function clearQr() { expiry = 0; qrImage.hidden = true; qrImage.removeAttribute("src"); el("pairing-key").replaceChildren(); el("qr-hint").textContent = ""; el("qr-panel").hidden = true; }
  function controls() {
    const wifi = el<HTMLInputElement>("wifi-enabled"), bluetooth = el<HTMLInputElement>("bluetooth-enabled");
    if (snapshot) { wifi.checked = snapshot.wifi_running; bluetooth.checked = snapshot.bluetooth_running; }
    wifi.disabled = !native || busy || !snapshot || (!snapshot.wifi_running && !ip.value);
    bluetooth.disabled = !native || busy || !snapshot;
    for(const [id,transport] of [["connect-wifi","Wi-Fi"],["connect-bluetooth","蓝牙"]]) {
      const button=el<HTMLButtonElement>(id);
      button.disabled=!native || busy || !snapshot || (transport==="Wi-Fi" && !snapshot.wifi_running && !ip.value);
      button.setAttribute("aria-pressed",String(!!snapshot?.devices.some(d=>d.connected && d.transport===transport)));
      button.textContent=busy?"切换中…":transport;
    }
    el<HTMLButtonElement>("qr-create").disabled = !native || busy || !snapshot?.running;
    el<HTMLButtonElement>("computer-name-save").disabled=!native || busy || !snapshot;
    el<HTMLInputElement>("computer-name").disabled=!native || busy;
    el("qr-create").textContent = expiry ? "重新生成" : "添加手机";
    ip.disabled = busy || !snapshot || snapshot.wifi_running;
    host.querySelectorAll<HTMLButtonElement>("[data-revoke]").forEach(b => b.disabled = busy);
  }
  function render(value: SessionSnapshot) {
    snapshot = value;
    if(!loadedName){el<HTMLInputElement>("computer-name").value=value.device_name;loadedName=true;}
    const addresses = value.addresses.join(",");
    if (ip.dataset.addresses !== addresses) {
      const selected = ip.value; ip.replaceChildren();
      for (const address of value.addresses) { const option = document.createElement("option"); option.value = address; option.textContent = address; ip.append(option); }
      if (value.addresses.includes(selected)) ip.value = selected;
      ip.dataset.addresses = addresses;
    }
    if(value.wifi_running && value.wifi_endpoint) ip.value = new URL(value.wifi_endpoint).hostname;
    el("session-detail").textContent = connectionLabel(value);
    el("connection-diagnostic").textContent = value.devices.some(d=>d.connected)?`连接诊断：${value.detail}`:"";
    el("wifi-status").textContent = value.wifi_running ? "已开启" : "已关闭";
    el("bluetooth-status").textContent = value.bluetooth_running ? "已开启" : "已关闭";
    if (!value.running || value.qr_expires !== expiry) clearQr();
    const devices = JSON.stringify(value.devices);
    if (devices !== lastDevices) {
      lastDevices = devices; const list = el("trusted-devices"); list.replaceChildren();
      if (!value.devices.length) list.textContent = "还没有绑定手机";
      for (const device of value.devices) {
        const row = document.createElement("div"); row.className = "trusted-row";
        const text = document.createElement("div"); const name = document.createElement("strong"); name.textContent = device.device_name;
        const route=visibleTransport(device);
        const status = document.createElement("small"); status.textContent = route ? `已连接 · ${route}` : "未连接";
        text.append(name,status);
        const remove = document.createElement("button"); remove.className = "secondary"; remove.textContent = "解除绑定"; remove.dataset.revoke = device.device_id;
        remove.addEventListener("click", () => void command("revoke_device", { id: device.device_id }));
        const details = document.createElement("details"); const summary = document.createElement("summary"); summary.textContent = "详情";
        const identity = document.createElement("small"); identity.textContent = `身份 ${device.device_id.slice(0,12)}`;
        details.append(summary, identity, remove); row.append(text,details); list.append(row);
      }
    }
    controls();
  }
  async function refresh() {
    if (!native || busy) return;
    try { render(await invoke<SessionSnapshot>("session_status")); }
    catch { snapshot = undefined; clearQr(); el("session-detail").textContent = "无法读取安全连接状态，请等待恢复"; el("wifi-status").textContent = "状态未知"; el("bluetooth-status").textContent = "状态未知"; controls(); }
  }
  async function command(name: string, args?: Record<string, unknown>) {
    if (busy) return; busy = true; controls();
    try {
      if (name === "pairing_qr") {
        clearQr();
        const qr = await invoke<Qr>(name,args); expiry = qr.expires;
        for (const group of qr.key.split("-")) { const text = document.createElement("span"); text.textContent = group; el("pairing-key").append(text); }
        el("qr-hint").textContent = "120 秒后失效，请勿分享";
        qrImage.src = `data:image/svg+xml;base64,${btoa(qr.svg)}`; qrImage.hidden = false; el("qr-panel").hidden = false;
      } else render(await invoke<SessionSnapshot>(name,args));
    } catch (error) { notify(String(error)); }
    finally { busy = false; controls(); await refresh(); }
  }
  el<HTMLInputElement>("wifi-enabled").addEventListener("change", event => void command((event.target as HTMLInputElement).checked ? "start_session" : "stop_wifi_session", { ip: ip.value }));
  el("connect-wifi").addEventListener("click",()=>void command("select_transport",{selection:{transport:"wifi",ip:ip.value || null}}));
  el("connect-bluetooth").addEventListener("click",()=>void command("select_transport",{selection:{transport:"bluetooth",ip:null}}));
  el<HTMLInputElement>("bluetooth-enabled").addEventListener("change", event => void command((event.target as HTMLInputElement).checked ? "start_bluetooth_session" : "stop_bluetooth_session"));
  el("qr-create").addEventListener("click", () => void command("pairing_qr", { name: el<HTMLInputElement>("computer-name").value }));
  el("computer-name-save").addEventListener("click",()=>void command("set_device_name",{name:el<HTMLInputElement>("computer-name").value}));
  ip.addEventListener("change", controls);
  const timer = setInterval(() => {
    const remaining = expiry - Math.floor(Date.now()/1000);
    if (expiry && remaining <= 0) clearQr();
    el("qr-hint").textContent = expiry ? (snapshot?.key_attempts_remaining === 0 ? "配对码查找次数已用完，请重新生成；二维码仍可使用" : `${remaining} 秒后失效，请勿分享`) : "";
    void refresh();
  },1000);
  window.addEventListener("beforeunload", () => clearInterval(timer), { once:true });
  if (!native) { el("session-detail").textContent = "界面预览：请使用 Windows 桌面客户端开启连接服务"; el("trusted-devices").textContent = "预览中不读取可信设备"; }
  controls(); void refresh();
}
