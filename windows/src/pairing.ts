import { mountFirewall } from "./firewall";
import {mountUsb} from "./usb";
import { invoke, isTauri } from "@tauri-apps/api/core";
import {visibleTransport} from "./connection-presentation.mjs";
import "./device-management.css";

type Device = { pc_address?:string; device_id: string; device_name: string; connected: boolean; network_transport?: string | null; transport: string | null; last_seen?: number };
type SessionSnapshot = { running: boolean; addresses: string[]; device_name:string; devices: Device[]; detail: string; qr_expires: number | null; wifi_running: boolean; bluetooth_running: boolean; usb_running: boolean; wifi_endpoint: string; key_attempts_remaining: number | null };
type Qr = { svg: string; expires: number; key: string };
const computerIcon = '<svg viewBox="0 0 24 24" aria-hidden="true"><rect x="2" y="4" width="20" height="13" rx="2"/><path d="M12 17v4m-5 0h10"/></svg>';
const phoneIcon = '<svg viewBox="0 0 24 24" aria-hidden="true"><rect x="6" y="2" width="12" height="20" rx="2"/><path d="M10 18h4"/></svg>';
const lastSeenFormat = new Intl.DateTimeFormat("zh-CN", { dateStyle: "medium", timeStyle: "short" });

function deviceStatus(device: Device) {
  const route = visibleTransport(device);
  return route ? `已连接（${route}）` : "未连接";
}

export function mountPairing(host: HTMLElement, notify: (message: string) => void) {
  host.innerHTML = `<div class="device-management">
    <div class="device-transports" role="group" aria-label="连接方式">
      <button type="button" id="manage-wifi" class="secondary" aria-pressed="false" disabled>Wi-Fi</button>
      <button type="button" id="manage-bluetooth" class="secondary" aria-pressed="false" disabled>蓝牙</button>
      <button type="button" id="connect-usb" class="secondary" aria-expanded="false" aria-controls="usb-panel" disabled>USB</button>
    </div>
    <p id="session-detail" role="status">正在读取连接…</p>
    <section id="usb-panel" class="manage-surface" aria-label="USB 有线连接" hidden></section>
    <div class="manage-columns">
      <section class="trusted-panel manage-surface" aria-labelledby="trusted-heading">
        <h2 id="trusted-heading">已绑定设备</h2>
        <p id="trusted-empty">正在读取…</p>
        <ul id="trusted-devices" aria-labelledby="trusted-heading"></ul>
        <button type="button" id="qr-create" class="secondary" aria-expanded="false" aria-controls="qr-panel" disabled>显示配对码</button>
        <div id="qr-panel" hidden><p id="qr-hint"></p><div class="key-pairing"><h3>在另一台设备输入配对码</h3><div id="pairing-key" aria-label="配对码"></div><p><span id="pc-local"></span>手机也可以扫码绑定。</p></div><img id="pairing-qr" alt="使用手机 LinkOS 扫码绑定" width="320" height="320" hidden></div>
        <button type="button" id="pc-add" class="secondary" aria-expanded="false" aria-controls="pc-pair">连接电脑</button>
        <form id="pc-pair" class="pc-fields" hidden>
          <p>两台电脑连接同一局域网，开启 Wi-Fi 服务。在对方电脑点「显示配对码」。</p>
          <label>对方 IPv4 地址<input id="pc-address" required maxlength="15" autocomplete="off" placeholder="192.168.1.20"></label>
          <label>五位配对码<input id="pc-code" required inputmode="numeric" autocomplete="off" maxlength="5" pattern="[0-9]{5}"></label>
          <button id="pc-submit" type="submit">配对并连接</button>
        </form>
        <p id="pc-feedback" role="status"></p>
        <aside class="manage-tips" aria-labelledby="manage-tips-heading">
          <h3 id="manage-tips-heading">连接建议</h3>
          <dl><dt>Wi-Fi</dt><dd>两台设备使用同一网络。</dd><dt>蓝牙</dt><dd>先在系统设置中配对。</dd><dt>USB</dt><dd>连接数据线，在手机确认 USB 调试。</dd></dl>
        </aside>
      </section>
      <section class="manage-surface manage-detail" aria-label="设备详情">
        <p id="manage-empty" tabindex="-1">正在读取设备详情…</p>
        <div id="manage-selected" hidden>
          <h2 id="manage-name"></h2>
          <p id="manage-status" class="manage-device-status" role="status"></p>
          <p id="manage-connect-help">在手机的 LinkOS 中选择这台电脑连接。</p>
          <form id="pc-resume" class="pc-fields" hidden>
            <label>对方 IPv4 地址<input id="pc-host" required maxlength="15" autocomplete="off"></label>
            <button id="pc-reconnect" type="submit">重新连接</button>
          </form>
          <button type="button" id="pc-send" hidden>发文件</button>
          <dl class="manage-facts">
            <dt>设备 ID</dt><dd><code id="manage-identity"></code><button type="button" id="manage-copy" class="secondary" aria-label="复制设备 ID">复制</button></dd>
            <dt>上次连接</dt><dd id="manage-last-seen"></dd>
          </dl>
          <div class="manage-danger"><p>解除绑定后，需要重新配对才能连接。</p><button type="button" id="manage-revoke" class="secondary">解除绑定</button></div>
        </div>
      </section>
    </div>
    <dialog id="manage-revoke-dialog" class="manage-dialog" aria-labelledby="manage-dialog-heading" aria-describedby="manage-dialog-description">
      <h2 id="manage-dialog-heading">解除绑定</h2>
      <p id="manage-dialog-description"></p>
      <form method="dialog"><button class="secondary" value="cancel" autofocus>取消</button><button class="secondary manage-confirm" id="manage-revoke-confirm" value="revoke">解除绑定</button></form>
    </dialog>
    </div>
    <div class="t-acc" data-open="false"><button class="t-acc-head secondary" aria-expanded="false" aria-controls="connection-options">连接设置<span class="t-acc-chevron"><svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6.5L8 10.5L12 6.5"/></svg></span></button>
    <div id="connection-options" class="t-acc-panel" inert aria-hidden="true"><div class="t-acc-panel-inner">
    <label for="computer-name">电脑名称</label><input id="computer-name" value="我的电脑" maxlength="64" autocomplete="off"><button id="computer-name-save" class="secondary">保存名称</button>
    <label for="local-ip">Wi-Fi 地址</label><select id="local-ip" aria-label="电脑的局域网地址"></select>
    <div class="transport-options"><label><span>Wi-Fi</span><input id="wifi-enabled" type="checkbox" role="switch" aria-label="开启 Wi-Fi 连接服务"><small id="wifi-status">读取中</small></label><label><span>蓝牙</span><input id="bluetooth-enabled" type="checkbox" role="switch" aria-label="开启蓝牙连接服务"><small id="bluetooth-status">读取中</small></label></div>
    <div class="pairing-actions transport-switch" role="group" aria-label="切换已连接设备的通道"><button id="connect-wifi" class="secondary" disabled>切换至 Wi-Fi</button><button id="connect-bluetooth" class="secondary" disabled>切换至蓝牙</button></div>
    <div id="firewall-settings"></div><p>蓝牙首次使用需在系统设置中配对。</p><p id="connection-diagnostic" role="status"></p>
    </div></div></div>`;
  const el = <T extends HTMLElement>(id: string) => host.querySelector<T>(`#${id}`)!;
  mountFirewall(el("firewall-settings"), notify);
  mountUsb(el("usb-panel"),notify);
  const usbToggle = el<HTMLButtonElement>("connect-usb");
  usbToggle.addEventListener("click", () => {
    const panel = el("usb-panel");
    panel.hidden = !panel.hidden;
    usbToggle.setAttribute("aria-expanded", String(!panel.hidden));
  });
  const ip = el<HTMLSelectElement>("local-ip");
  const qrImage = el<HTMLImageElement>("pairing-qr");
  const qrButton = el<HTMLButtonElement>("qr-create");
  const list = el("trusted-devices");
  const revoke = el<HTMLButtonElement>("manage-revoke");
  const revokeDialog = el<HTMLDialogElement>("manage-revoke-dialog");
  let snapshot: SessionSnapshot | undefined;
  let busy = false;
  let reading = false;
  let revision = 0;
  let expiry = 0;
  let lastDevices = "";
  let selected = "";
  let revokeTarget = "";
  let loadedName = false;
  const native = isTauri();
  const pickDevice = () => snapshot?.devices.find(device => device.device_id === selected);
  function clearQr() {
    expiry = 0;
    qrImage.hidden = true;
    qrImage.removeAttribute("src");
    el("pairing-key").replaceChildren();
    el("qr-hint").textContent = "";
    el("qr-panel").hidden = true;
    qrButton.setAttribute("aria-expanded", "false");
  }
  function controls() {
    const wifi = el<HTMLInputElement>("wifi-enabled"), bluetooth = el<HTMLInputElement>("bluetooth-enabled");
    if (snapshot) { wifi.checked = snapshot.wifi_running; bluetooth.checked = snapshot.bluetooth_running; }
    wifi.disabled = !native || busy || !snapshot || (!snapshot.wifi_running && !ip.value);
    bluetooth.disabled = !native || busy || !snapshot;
    const wifiToggle = el<HTMLButtonElement>("manage-wifi");
    const bluetoothToggle = el<HTMLButtonElement>("manage-bluetooth");
    wifiToggle.disabled = wifi.disabled;
    bluetoothToggle.disabled = bluetooth.disabled;
    wifiToggle.setAttribute("aria-pressed", String(Boolean(snapshot?.wifi_running)));
    bluetoothToggle.setAttribute("aria-pressed", String(Boolean(snapshot?.bluetooth_running)));
    usbToggle.disabled = !native;
    usbToggle.dataset.enabled = String(Boolean(snapshot?.usb_running));
    usbToggle.setAttribute("aria-label", snapshot?.usb_running ? "USB 已开启，查看连接设置" : "USB 连接设置");
    for(const [id,transport] of [["connect-wifi","Wi-Fi"],["connect-bluetooth","蓝牙"]]) {
      const button=el<HTMLButtonElement>(id);
      button.disabled=!native || busy || !snapshot || (transport==="Wi-Fi" && !snapshot.wifi_running && !ip.value);
      button.setAttribute("aria-pressed",String(!!snapshot?.devices.some(d=>d.connected && d.transport===transport)));
    }
    for (const id of ["pc-submit","pc-reconnect","pc-send"]) el<HTMLButtonElement>(id).disabled = !native || busy || !snapshot?.wifi_running;
    el<HTMLButtonElement>("pc-add").disabled = busy;
    qrButton.disabled = !native || busy || !snapshot?.running;
    el<HTMLButtonElement>("computer-name-save").disabled=!native || busy || !snapshot;
    el<HTMLInputElement>("computer-name").disabled=!native || busy;
    qrButton.textContent = expiry ? "重新生成配对码" : "显示配对码";
    ip.disabled = busy || !snapshot || snapshot.wifi_running;
    revoke.disabled = busy || !pickDevice();
    el<HTMLButtonElement>("manage-copy").disabled = !pickDevice();
    el<HTMLButtonElement>("manage-revoke-confirm").disabled = busy || !snapshot?.devices.some(device => device.device_id === revokeTarget);
  }
  function renderSelection() {
    const device = pickDevice();
    list.querySelectorAll<HTMLButtonElement>("[data-device]").forEach(button => {
      button.setAttribute("aria-pressed", String(button.dataset.device === selected));
    });
    el("manage-empty").hidden = !!device;
    el("manage-selected").hidden = !device;
    if (!device) return;
    const status = el("manage-status");
    const label = deviceStatus(device);
    el("manage-name").textContent = device.device_name;
    if (status.textContent !== label) status.textContent = label;
    const connected = Boolean(visibleTransport(device));
    status.dataset.connected = String(connected);
    el("manage-connect-help").hidden = connected || !!device.pc_address;
    el("pc-resume").hidden = !device.pc_address || device.connected;
    el("pc-send").hidden = !device.pc_address || !device.connected;
    const host = el<HTMLInputElement>("pc-host");
    if(host.dataset.peer !== device.device_id || device.connected){
      host.dataset.peer = device.device_id;
      host.value = device.pc_address ?? "";
    }
    if(device.pc_address) status.textContent = "电脑 · " + device.pc_address + " · " + label;
    el("manage-identity").textContent = device.device_id.slice(0, 12);
    const date = new Date((device.last_seen ?? 0) * 1000);
    el("manage-last-seen").textContent = date.getTime() > 0 ? lastSeenFormat.format(date) : "暂无记录";
  }
  function renderDevices(devices: Device[], empty: string) {
    el("trusted-empty").hidden = devices.length > 0;
    el("trusted-empty").textContent = empty;
    el("manage-empty").textContent = devices.length ? "选择设备查看详情" : empty === "还没有绑定设备" ? "绑定设备后可查看详情" : empty;
    if (snapshot && !pickDevice()) selected = devices[0]?.device_id ?? "";
    const key = JSON.stringify(devices.map(device => [device.device_id, device.device_name, device.pc_address, deviceStatus(device)]));
    if (key !== lastDevices) {
      const focusedDevice = list.contains(document.activeElement) ? (document.activeElement as HTMLButtonElement).dataset.device : undefined;
      lastDevices = key;
      list.replaceChildren(...devices.map(device => {
        const row = document.createElement("li");
        const button = document.createElement("button");
        button.type = "button";
        button.className = "secondary manage-device";
        button.dataset.device = device.device_id;
        button.innerHTML = `${device.pc_address ? computerIcon : phoneIcon}<span class="manage-device-label"><strong></strong><small class="manage-device-status"></small></span>`;
        const name = button.querySelector("strong")!;
        name.textContent = device.device_name;
        name.title = device.device_name;
        const status = button.querySelector("small")!;
        status.textContent = (device.pc_address ? device.pc_address + " · " : "") + deviceStatus(device);
        status.dataset.connected = String(Boolean(visibleTransport(device)));
        row.append(button);
        return row;
      }));
      if (focusedDevice) {
        const buttons = Array.from(list.querySelectorAll<HTMLButtonElement>("[data-device]"));
        (buttons.find(button => button.dataset.device === focusedDevice) ?? buttons[0] ?? qrButton).focus({preventScroll: true});
      }
    }
    renderSelection();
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
    el("pc-local").textContent = value.wifi_running && ip.value ? "本机 IPv4 地址 " + ip.value + "。" : "";
    const enabled = [value.wifi_running && "Wi-Fi", value.bluetooth_running && "蓝牙", value.usb_running && "USB"].filter(Boolean);
    const status = enabled.length ? `已启用：${enabled.join("、")}` : "所有连接方式均已关闭";
    if (el("session-detail").textContent !== status) el("session-detail").textContent = status;
    el("connection-diagnostic").textContent = value.detail;
    el("wifi-status").textContent = value.wifi_running ? "已开启" : "已关闭";
    el("bluetooth-status").textContent = value.bluetooth_running ? "已开启" : "已关闭";
    if (expiry && (!value.running || value.qr_expires !== expiry)) clearQr();
    renderDevices(value.devices, "还没有绑定设备");
    controls();
  }
  async function refresh() {
    if (!native || busy || reading) return;
    reading = true;
    const requestedRevision = revision;
    try {
      const value = await invoke<SessionSnapshot>("session_status");
      if (requestedRevision === revision) render(value);
    } catch {
      if (requestedRevision !== revision) return;
      snapshot = undefined;
      clearQr();
      el("session-detail").textContent = "无法读取连接状态";
      el("wifi-status").textContent = "状态未知";
      el("bluetooth-status").textContent = "状态未知";
      el("connection-diagnostic").textContent = "";
      renderDevices([], "设备状态暂不可用");
      controls();
    } finally {
      reading = false;
    }
  }
  async function command(name: string, args?: Record<string, unknown>) {
    if (busy) return;
    revision++;
    busy = true;
    controls();
    try {
      if (name === "pairing_qr") {
        clearQr();
        const qr = await invoke<Qr>(name,args); expiry = qr.expires;
        for (const group of qr.key.split("-")) { const text = document.createElement("span"); text.textContent = group; el("pairing-key").append(text); }
        el("qr-hint").textContent = "120 秒后失效，请勿分享";
        qrImage.src = `data:image/svg+xml;base64,${btoa(qr.svg)}`; qrImage.hidden = false; el("qr-panel").hidden = false;
        qrButton.setAttribute("aria-expanded", "true");
      } else {
        render(await invoke<SessionSnapshot>(name,args));
        if (name === "revoke_device") {
          const next = list.querySelector<HTMLButtonElement>('[aria-pressed="true"]') ?? el("manage-empty");
          next.focus({preventScroll: true});
        }
      }
    } catch (error) { notify(String(error)); }
    finally { busy = false; controls(); await refresh(); }
  }
  function setWifi(enabled: boolean) {
    return enabled ? command("start_session", { ip: ip.value }) : command("stop_wifi_session");
  }
  function setBluetooth(enabled: boolean) {
    return command(enabled ? "start_bluetooth_session" : "stop_bluetooth_session");
  }
  list.addEventListener("click", event => {
    const button = (event.target as HTMLElement).closest<HTMLButtonElement>("button[data-device]");
    if (!button?.dataset.device || !snapshot) return;
    selected = button.dataset.device;
    renderSelection();
  });
  el("manage-wifi").addEventListener("click", () => {
    if (snapshot) void setWifi(!snapshot.wifi_running);
  });
  el("manage-bluetooth").addEventListener("click", () => {
    if (snapshot) void setBluetooth(!snapshot.bluetooth_running);
  });
  el("manage-copy").addEventListener("click", async () => {
    const device = pickDevice();
    if (!device) return;
    try {
      await invoke("copy_chat_text", { text: device.device_id });
      notify("已复制设备 ID");
    } catch (error) { notify(String(error)); }
  });
  revoke.addEventListener("click", () => {
    const device = pickDevice();
    if (!device || busy) return;
    revokeTarget = device.device_id;
    revokeDialog.returnValue = "";
    el("manage-dialog-description").textContent = `解除与「${device.device_name}」的绑定？再次连接时需要重新配对。`;
    controls();
    revokeDialog.showModal();
  });
  revokeDialog.addEventListener("close", () => {
    const id = revokeTarget;
    revokeTarget = "";
    if (revokeDialog.returnValue === "revoke" && snapshot?.devices.some(device => device.device_id === id)) {
      void command("revoke_device", { id });
    }
  });
  el<HTMLInputElement>("wifi-enabled").addEventListener("change", event => void setWifi((event.target as HTMLInputElement).checked));
  el("connect-wifi").addEventListener("click",()=>void command("select_transport",{selection:{transport:"wifi",ip:ip.value || null}}));
  el("connect-bluetooth").addEventListener("click",()=>void command("select_transport",{selection:{transport:"bluetooth",ip:null}}));
  el<HTMLInputElement>("bluetooth-enabled").addEventListener("change", event => void setBluetooth((event.target as HTMLInputElement).checked));
  const pcCode = el<HTMLInputElement>("pc-code");
  const pcPanel = el<HTMLFormElement>("pc-pair");
  const pcFeedback = el("pc-feedback");
  function showPair(open:boolean) {
    pcPanel.hidden = !open;
    el("pc-add").setAttribute("aria-expanded",String(open));
    if(open) el("pc-address").focus();
    else pcCode.value = "";
  }
  el("pc-add").onclick=()=>{pcFeedback.textContent="";showPair(pcPanel.hidden);};
  async function connectPc(pair:boolean) {
    if (busy || !snapshot?.wifi_running) return;
    const address=el<HTMLInputElement>(pair?"pc-address":"pc-host").value.trim();
    const request=pair ? {action:"pair",address,code:pcCode.value} : {action:"connect",address,device:selected};
    if(!/^([0-9]{1,3}\.){3}[0-9]{1,3}$/.test(address) || address.split(".").some(part=>Number(part)>255)){
      notify("请输入有效的 IPv4 地址");return;
    }
    revision++;busy=true;controls();
    pcFeedback.textContent="正在连接电脑…";
    try {
      const value=await invoke<SessionSnapshot>("connect_pc",{request});
      selected=value.devices.find(d=>d.pc_address===address&&d.connected)?.device_id??selected;
      showPair(false);render(value);
      notify("电脑已连接，可以发送文件");
    } catch(error){notify(String(error));}
    finally{busy=false;pcFeedback.textContent="";controls();await refresh();}
  }
  pcPanel.onsubmit=event=>{event.preventDefault();void connectPc(true);};
  el<HTMLFormElement>("pc-resume").onsubmit=event=>{event.preventDefault();void connectPc(false);};
  el("pc-send").onclick=async()=>{
    const device=pickDevice();
    if(!device?.pc_address || !device.connected || busy)return;
    busy=true;controls();
    try{if(await invoke<boolean>("send_file",{device:device.device_id}))notify("正在发送文件");}
    catch(error){notify(String(error));}
    finally{busy=false;controls();await refresh();}
  };
  qrButton.addEventListener("click", () => void command("pairing_qr", { name: el<HTMLInputElement>("computer-name").value }));
  el("computer-name-save").addEventListener("click",()=>void command("set_device_name",{name:el<HTMLInputElement>("computer-name").value}));
  ip.addEventListener("change", controls);
  const timer = setInterval(() => {
    const remaining = expiry - Math.floor(Date.now()/1000);
    if (expiry && remaining <= 0) clearQr();
    el("qr-hint").textContent = expiry ? (snapshot?.key_attempts_remaining === 0 ? "配对码查找次数已用完，仍可扫码绑定" : `${remaining} 秒后失效，请勿分享`) : "";
    void refresh();
  },1000);
  window.addEventListener("beforeunload", () => clearInterval(timer), { once:true });
  if (!native) {
    el("session-detail").textContent = "连接服务需使用 Windows 客户端";
    renderDevices([], "无法在浏览器中读取设备");
  }
  controls(); void refresh();
}
