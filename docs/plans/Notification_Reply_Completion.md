# 电脑通知回复完善（2026-11-06）

用户要求继续完善当前通知全部显示手机回复的问题。已观察日常电脑快照中微信/QQ无可回复动作，GBox有一条reply；快照不能证明源App完全不提供回复。源码另确认仅取普通动作/前三个，会遗漏后置或Wearable扩展回复。

## 行为与边界

1. Android通知适配器合并原生及系统Wearable动作，去重，优先原电话控制、单一自由文本回复，再取最多三项。仍不猜多输入字段，不构造业务消息。
2. 没有快捷回复且存在原contentIntent Activity时，在同一已认证、支持交互投屏的宽带电脑会话提供“打开并投屏”。沿用notification-v1原button槽/随机动作ID，不新增通用Intent、包名或路径API；旧电脑仍可调用原通知动作接口。
3. 首次点击在手机展示既有ScreenActivity及系统投屏确认。声音默认关闭，控制开关和系统无障碍/输入法确认保持。投屏真正streaming且页面可见后才执行原contentIntent；已有同电脑投屏复用，不替换。用户在电脑实际会话内输入/点击发送。
4. 本地一次性随机接续票最多一张，120秒有效，绑定原通知对象/revision/签名及精确当前peer；更新、撤销、失权、断连、改选或取消使之失效。手动取消仅为仍有效的原通知重新发布新revision，供用户再次点击；不会重试外部操作。发送前重查真实活动通知与手机锁定状态。失败只停本页新建投屏，不停止原已有投屏。submitted只说明请求已提交，不代表消息送达或投屏已授权。
5. 不能直接前置时提供不含原通知正文的手机确认通知。未开放系统通知且不能前置时如实失败。仅蓝牙/旧端不提供投屏接续。普通无动作通知显示“仅查看”，其余显示实际动作；锁屏提示统一为“再点击操作”。

## 解耦约定

NotificationController只增加就绪会话peer查询；PhoneNotificationActions拥有Android动作筛选。PhoneNotificationListener独占原PendingIntent、签名和一次性接续。PhoneNotifications仅暴露有界查询/消费/取消；LinkRuntime组合投屏就绪查询、私有页面/提示通知。ScreenActivity沿用唯一ScreenVideoController和采集服务，不新增媒体状态机。UI/API仍通过原Hub快照及动作命令，状态不由标签授信。投屏/通知核心不导入彼此实现；调用根连接适配器。收尾对最终diff、旧回调、撤销及资源清理单独复核。

## 实施及验证

- 补通知筛选、原通知接续、前端提示和相应回归；同步协议语义及维护入口。
- 按FIFO运行Node/TS/Vite、core、Rust通知及TLS宿主构建、两APK/fixture/lint；浏览器核对回复和原button精确revision、无自动发送、浅深窄窗/字号。
- 专用API36实际NLS/RemoteInput/Wearable和真实TLS/MediaProjection系统同意、取消、旧revision拒绝、原应用跨UID Activity及复用已有投屏。媒体测试宿主消费实际AVC，不能称原生Windows解码或真机输入观感通过。
- 微信/QQ原应用实际回复、OEM后台启动/通知跳转、原生Windows输入/中文及DPI列第二阶段，沿唯一清单登记。无发布/日常安装/推送。
