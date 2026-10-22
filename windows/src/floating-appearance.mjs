export const appearanceKey = "linkos-floating-appearance-v1";
export const appearanceFields = Object.freeze({
  ballSize: {label:"小球直径",min:48,max:112,step:4,value:64,unit:"px"},
  panelWidth: {label:"窗口宽度",min:320,max:640,step:20,value:380,unit:"px"},
  panelHeight: {label:"窗口高度",min:420,max:900,step:20,value:600,unit:"px"},
  fontSize: {label:"文字大小",min:12,max:22,step:1,value:14,unit:"px"},
  spacing: {label:"内容间距",min:50,max:150,step:10,value:100,unit:"%"},
});
/** @param {unknown} input */
export function normalizeAppearance(input) {
  const source = input && typeof input === "object" ? /** @type {Record<string,unknown>} */(input) : {};
  return Object.fromEntries(Object.entries(appearanceFields).map(([key,field]) => {
    const value=source[key];
    return [key,typeof value === "number" && Number.isFinite(value)
      ? Math.min(field.max,Math.max(field.min,Math.round((value-field.min)/field.step)*field.step+field.min)) : field.value];
  }));
}
/** @param {Pick<Storage,"getItem">} storage */
export function loadAppearance(storage) {
  try { return normalizeAppearance(JSON.parse(storage.getItem(appearanceKey)||"null")); }
  catch { return normalizeAppearance(null); }
}
