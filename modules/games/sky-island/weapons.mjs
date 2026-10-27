// Provisional profiles: the supplied recording does not identify every original gun.
// Rules live here; the room bridge and phone do not interpret weapon internals.
export const WEAPONS = Object.freeze({
  rifle: Object.freeze({label:'步枪', rate:5, damage:20, speed:1300, secondary:'grenade'}),
  rapid: Object.freeze({label:'冲锋枪', rate:9, damage:11, speed:1200, secondary:'burst'}),
  heavy: Object.freeze({label:'重型枪', rate:2, damage:35, speed:1450, secondary:'rocket'}),
  scatter: Object.freeze({label:'散弹枪', rate:2, damage:12, speed:1000, pellets:5, secondary:'spread'}),
  pistol: Object.freeze({label:'手枪', rate:4, damage:22, speed:1250, secondary:'burst'}),
  revolver: Object.freeze({label:'左轮', rate:2.5, damage:38, speed:1400, secondary:'spread'}),
  compact: Object.freeze({label:'短枪', rate:7, damage:13, speed:1050, secondary:'grenade'}),
  smg: Object.freeze({label:'轻型冲锋枪', rate:10, damage:9, speed:1100, secondary:'burst'}),
  tactical: Object.freeze({label:'战术冲锋枪', rate:8, damage:13, speed:1300, secondary:'spread'}),
  burst: Object.freeze({label:'点射步枪', rate:6, damage:17, speed:1350, secondary:'burst'}),
  carbine: Object.freeze({label:'卡宾枪', rate:6.5, damage:16, speed:1320, secondary:'grenade'}),
  marksman: Object.freeze({label:'精确步枪', rate:3, damage:30, speed:1500, secondary:'burst'}),
  sniper: Object.freeze({label:'狙击枪', rate:1.2, damage:55, speed:1650, secondary:'spread'}),
  longshot: Object.freeze({label:'远射枪', rate:1.5, damage:48, speed:1600, secondary:'grenade'}),
  compactScatter: Object.freeze({label:'短管散弹枪', rate:2.5, damage:10, speed:900, pellets:5, secondary:'spread'}),
  pump: Object.freeze({label:'泵动散弹枪', rate:1.5, damage:15, speed:1050, pellets:5, secondary:'burst'}),
  assault: Object.freeze({label:'突击步枪', rate:7, damage:15, speed:1350, secondary:'rocket'}),
  drum: Object.freeze({label:'鼓式机枪', rate:8, damage:12, speed:1180, secondary:'grenade'}),
  machine: Object.freeze({label:'轻机枪', rate:9, damage:10, speed:1230, secondary:'burst'}),
  cannon: Object.freeze({label:'重炮', rate:1, damage:60, speed:900, secondary:'rocket'}),
  arc: Object.freeze({label:'脉冲枪', rate:3.5, damage:26, speed:980, secondary:'spread'}),
});
export const CRATE_WEAPONS = Object.freeze(Object.keys(WEAPONS).filter(id=>id!=='rifle'));
