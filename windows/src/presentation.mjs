/** @param {string} name */
export function nameError(name) {
  if (!name.trim()) return "请输入公开设备名称";
  if (/[\u0000-\u001f\u007f-\u009f]/u.test(name)) return "名称不能包含控制字符";
  if (new TextEncoder().encode(name).length > 12) return "最多 12 个 UTF-8 字节，例如 12 个英文或 4 个汉字";
  return "";
}

/** @param {string} phase */
export function phaseLabel(phase) {
  return /** @type {Record<string, string>} */ ({
    idle: "尚未开启", starting: "正在启动", advertising: "正在广播", waiting: "等待系统资源",
    stopping: "正在停止", stopped: "已停止", error: "需要处理", unavailable: "请打开桌面客户端",
  })[phase] ?? "未知状态";
}

/** @param {string} phase */
export function isActive(phase) {
  return ["starting", "advertising", "waiting", "stopping"].includes(phase);
}
