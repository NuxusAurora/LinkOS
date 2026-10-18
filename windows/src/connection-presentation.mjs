/** @param {{devices:{connected:boolean,transport:string|null}[],detail:string}} state */
export function connectionLabel(state){
  const connected=state.devices.filter(d=>d.connected);
  if(!connected.length)return state.detail;
  const transports=[...new Set(connected.map(d=>d.transport).filter(Boolean))];
  return `${connected.length} 台设备已连接${transports.length?" · "+transports.join(" / "):""}`;
}
