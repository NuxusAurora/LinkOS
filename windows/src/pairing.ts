import { invoke, isTauri } from "@tauri-apps/api/core";

type Device = { device_id: string; device_name: string; connected: boolean; transport: string | null };
type SessionSnapshot = { running: boolean; server_id: string; endpoint: string; addresses: string[]; devices: Device[]; detail: string; qr_expires: number | null; wifi_running: boolean; bluetooth_running: boolean; wifi_endpoint: string; bluetooth_endpoint: string };
type Qr = { svg: string; expires: number };

export function mountPairing(host: HTMLElement, notify: (message: string) => void, computerName: () => string) {
  host.innerHTML = `<div class="section-heading"><div><h2>绑定与安全连接</h2><p>Wi-Fi 和蓝牙可分别开关，也可同时开启。蓝牙需先在系统设置中配对。</p></div><span class="section-index">02 / CONNECTION</span></div>
    <label for="local-ip">电脑的局域网地址</label><div class="input-row"><select id="local-ip" aria-label="电脑的局域网地址"></select><button id="session-stop" class="secondary" disabled>全部关闭</button></div>
    <div class="transport-options"><label><span>Wi-Fi</span><input id="wifi-enabled" type="checkbox" role="switch" aria-label="开启 Wi-Fi 连接服务"><small id="wifi-status">已关闭</small></label><label><span>蓝牙</span><input id="bluetooth-enabled" type="checkbox" role="switch" aria-label="开启蓝牙连接服务"><small id="bluetooth-status">已关闭</small></label></div>
    <p class="pairing-note">双开时手机优先连接 Wi-Fi，不可用时尝试蓝牙。关闭当前通道会断开该会话，中断的文件需重新发送。</p>
    <p id="session-detail" role="status" aria-live="polite">正在读取安全连接状态…</p>
    <div class="pairing-layout"><div><button id="qr-create" class="secondary" disabled>生成绑定二维码</button><p id="qr-hint">二维码仅用于绑定，120 秒内有效。请勿分享给他人。</p><img id="pairing-qr" alt="使用手机 LinkOS 扫描此二维码绑定电脑" width="320" height="320" hidden></div>
    <div class="trusted-panel"><h3>已绑定的手机</h3><div id="trusted-devices">尚未读取可信设备</div><p class="pairing-note">连接后可聊天和双向发送文件，可信设备默认自动接收。</p></div></div>`;
  const el = <T extends HTMLElement>(id: string) => host.querySelector<T>(`#${id}`)!;
  const ip = el<HTMLSelectElement>("local-ip");
  const qrImage = el<HTMLImageElement>("pairing-qr");
  let snapshot: SessionSnapshot | undefined;
  let busy = false;
  let expiry = 0;
  let lastDevices = "";
  const native = isTauri();
  function clearQr() { expiry = 0; qrImage.hidden = true; qrImage.removeAttribute("src"); }
  function controls() {
    const wifi = el<HTMLInputElement>("wifi-enabled"), bluetooth = el<HTMLInputElement>("bluetooth-enabled");
    if (snapshot) { wifi.checked = snapshot.wifi_running; bluetooth.checked = snapshot.bluetooth_running; }
    wifi.disabled = !native || busy || !snapshot || (!snapshot.wifi_running && !ip.value);
    bluetooth.disabled = !native || busy || !snapshot;
    el<HTMLButtonElement>("session-stop").disabled = !native || busy || !snapshot?.running;
    el<HTMLButtonElement>("qr-create").disabled = !native || busy || !snapshot?.running;
    ip.disabled = busy || !snapshot || snapshot.wifi_running;
    host.querySelectorAll<HTMLButtonElement>("[data-revoke]").forEach(b => b.disabled = busy);
  }
  function render(value: SessionSnapshot) {
    snapshot = value;
    const addresses = value.addresses.join(",");
    if (ip.dataset.addresses !== addresses) {
      const selected = ip.value; ip.replaceChildren();
      for (const address of value.addresses) { const option = document.createElement("option"); option.value = address; option.textContent = address; ip.append(option); }
      if (value.addresses.includes(selected)) ip.value = selected;
      ip.dataset.addresses = addresses;
    }
    el("session-detail").textContent = value.detail + (value.running ? ` · ${value.endpoint}` : "");
    el("wifi-status").textContent = value.wifi_running ? `已开启 · ${value.wifi_endpoint}` : "已关闭";
    el("bluetooth-status").textContent = value.bluetooth_running ? `已开启 · ${value.bluetooth_endpoint}` : "已关闭";
    if (!value.running || value.qr_expires !== expiry) clearQr();
    const devices = JSON.stringify(value.devices);
    if (devices !== lastDevices) {
      lastDevices = devices; const list = el("trusted-devices"); list.replaceChildren();
      if (!value.devices.length) list.textContent = "还没有绑定手机";
      for (const device of value.devices) {
        const row = document.createElement("div"); row.className = "trusted-row";
        const text = document.createElement("div"); const name = document.createElement("strong"); name.textContent = device.device_name;
        const status = document.createElement("small"); status.textContent = `${device.connected ? `安全会话已连接 · ${device.transport ?? "读取通道中"}` : "已绑定 · 未连接"} · ${device.device_id.slice(0,12)}`;
        text.append(name,status);
        const remove = document.createElement("button"); remove.className = "secondary"; remove.textContent = "解除绑定"; remove.dataset.revoke = device.device_id;
        remove.addEventListener("click", () => void command("revoke_device", { id: device.device_id }));
        row.append(text,remove); list.append(row);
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
        const qr = await invoke<Qr>(name,args); expiry = qr.expires;
        qrImage.src = `data:image/svg+xml;base64,${btoa(qr.svg)}`; qrImage.hidden = false;
      } else render(await invoke<SessionSnapshot>(name,args));
    } catch (error) { notify(String(error)); }
    finally { busy = false; controls(); await refresh(); }
  }
  el<HTMLInputElement>("wifi-enabled").addEventListener("change", event => void command((event.target as HTMLInputElement).checked ? "start_session" : "stop_wifi_session", { ip: ip.value }));
  el<HTMLInputElement>("bluetooth-enabled").addEventListener("change", event => void command((event.target as HTMLInputElement).checked ? "start_bluetooth_session" : "stop_bluetooth_session"));
  el("session-stop").addEventListener("click", () => void command("stop_session"));
  el("qr-create").addEventListener("click", () => void command("pairing_qr", { name: computerName() }));
  ip.addEventListener("change", controls);
  const timer = setInterval(() => {
    const remaining = expiry - Math.floor(Date.now()/1000);
    if (expiry && remaining <= 0) clearQr();
    el("qr-hint").textContent = expiry ? `请用手机 LinkOS 扫码 · ${remaining} 秒后失效` : "二维码仅用于绑定，120 秒内有效。请勿分享给他人。";
    void refresh();
  },1000);
  window.addEventListener("beforeunload", () => clearInterval(timer), { once:true });
  if (!native) { el("session-detail").textContent = "界面预览：请使用 Windows 桌面客户端开启连接服务"; el("trusted-devices").textContent = "预览中不读取可信设备"; }
  controls(); void refresh();
}
