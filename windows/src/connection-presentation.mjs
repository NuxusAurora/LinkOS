/** @typedef {{connected:boolean,transport?:string|null,network_transport?:string|null}} Connection */
/** Presentation only. Commands still require their own authenticated business session. */
/** @param {Connection | undefined} peer */
export function visibleTransport(peer) {
  if (peer?.connected) return peer.transport ?? "读取中";
  return peer?.network_transport ?? null;
}

/** @param {{devices:Connection[],detail:string}} state */
export function connectionLabel(state){
  const routes=state.devices.map(visibleTransport).filter(Boolean);
  if(!routes.length)return state.detail;
  return `${routes.length} 台设备已连接 · ${[...new Set(routes)].join(" / ")}`;
}
