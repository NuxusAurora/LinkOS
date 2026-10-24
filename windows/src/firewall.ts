import { invoke, isTauri } from "@tauri-apps/api/core";
import "./firewall.css";
type Snapshot = { configured: boolean; restricted: boolean; disabled: boolean; profiles: number };

export function mountFirewall(host: HTMLElement, notify: (message: string) => void) {
  host.classList.add("firewall-settings");
  host.innerHTML = `<h4>局域网防火墙</h4><p role="status" aria-live="polite">正在检查…</p><div class="firewall-actions"><button type="button" class="secondary" data-check>重新检查</button><button type="button" data-allow>授权放行</button></div>`;
  const status = host.querySelector("p")!;
  const check = host.querySelector<HTMLButtonElement>("[data-check]")!;
  const allow = host.querySelector<HTMLButtonElement>("[data-allow]")!;
  let busy = false;
  let disposed = false;
  const native = isTauri();
  async function update(authorize: boolean) {
    if (busy || !native || disposed) return;
    busy = true; check.disabled = allow.disabled = true;
    status.textContent = authorize ? "等待用户和 Windows 管理员授权…" : "正在检查…";
    try {
      const value = await invoke<Snapshot>(authorize ? "firewall_allow" : "firewall_status");
      if (disposed) return;
      status.textContent = value.disabled ? "Windows 防火墙未开启，连接仍可能受其他策略限制" : value.restricted ? "检测到系统策略或可能匹配的阻止规则，放行仍可能受限" : value.configured ? "TCP 53317、UDP 53318 已配置本地子网放行" : "尚未配置 LinkOS 端口放行规则";
      allow.textContent = value.configured ? "重新授权" : "授权放行";
    } catch (error) {
      if (disposed) return;
      status.textContent = "未确认放行状态，请重新检查";
      notify(String(error));
    } finally { busy = false; if (!disposed) check.disabled = allow.disabled = !native; }
  }
  check.addEventListener("click", () => void update(false));
  allow.addEventListener("click", () => void update(true));
  window.addEventListener("beforeunload", () => { disposed = true; }, { once: true });
  if (!native) { status.textContent = "请在 Windows 客户端检查"; check.disabled = allow.disabled = true; }
  else void update(false);
}
