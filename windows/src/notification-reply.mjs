// Presentation labels only. Request/session/revision validation belongs to the Hub.
/** @param {{result?:string,used:boolean,call?:string|null}} item */
export function replyStatus(item) {
  if(item.call && item.result==="locked")return "请先解锁手机，再点击操作";
  if(item.call && item.result==="submitted")return "已请求手机处理";
  const labels = {
    idle:"", pending:"等待手机确认", submitted:"已提交给手机应用", dismissed:"已请求关闭通知",
    locked:"请先解锁手机，再点击操作", disabled:"手机通知同步已关闭", expired:"通知已更新或过期",
    failed:"手机未能执行操作，请在手机核对", unknown:"结果未知，请在手机核对",
  };
  if (item.result && Object.hasOwn(labels,item.result)) return labels[/** @type {keyof typeof labels} */(item.result)];
  return item.used ? "操作已提交或失效" : "";
}
