# Android 双端通知协同

2026-10-24用户反馈安卓互连试用成功，并选择下一批通知同步、原通知操作与回复。基线946cae8，沿codex/android-peers独立工作区推进。旧RD-098仅补总体试用回执，不据此关闭全部异常矩阵。

## 行为与兼容

- 两台新版安卓以`X-LinkOS-Peer-Notifications: 1`显式请求并回显能力，才注册双向通知路由。旧安卓不回显时不发送通知新流量；Windows原experience、mode与单向发布行为不变。通知帧继续使用notification-v1，无任意Intent或新消息类型。
- 安卓双向模式下notification_mode表示本机通知总开关（同时同意接收和在有NLS权限时发布）；接收不要求本机NLS权限。源NLS失效发送clear并使旧动作失效，接收仍可继续；总开关关闭发送off并清两侧列表。只在新能力下改变模式语义。
- 本机NotificationController/PhoneNotifications继续采集、敏感过滤、逐应用控制、重验原PendingIntent/RemoteInput并执行；新RemoteNotifications只持当前peer/session/revision的内存列表和待回执。PeerNotificationSession只分派方向、模式及限速，不持信任或系统Intent。
- 设备页新增“对端通知”，显示纯文本列表、原操作及回复；沿现有Compose语义色/字体、分隔行、48dp触区及安全边距。草稿只在当前revision内存，更新/撤回/切peer销毁；不保存正文。系统提醒适配只投递LinkOS自己的通知，原采集过滤排除本应用防循环；系统提醒权限独立，未获允许时应用内列表仍可用。
- 系统提醒仅镜像最近有限条目，队列合并且有界；本地原按钮/直接回复的PendingIntent只携带随机session/id/revision/action，显式且不导出接收器。本机解锁后才操作，冷启丢失内存或旧回调不执行；来源端仍重新检查权限、原通知、版本、锁屏及消费状态。submitted仅表示已提交，10秒无回执unknown且不自动重发；locked/disabled允许用户明确重试，其余同revision消费一次。

## 解耦约定与验证

网络能力协商只在既有连接接口/适配器；UI仅状态和命令；原采集器不依赖新UI或接收器。系统镜像适配订阅只读快照，负责自己的channel/通知/有界泵，关闭与断连取消自己的通知和回调。取消旧连接不能清新连接，接收总开关动作即时读取原配置，防止异步快照迟到执行。

先写core反例：双向mode/无本机权限仍接收、无能力旧端无流量、更新/撤销/断连旧动作拒绝、同revision双击、超时未知/迟到ACK、限额和敏感输入；协议共享向量保持兼容。第一阶段FIFO下core全回归、双APK/lint/fixture构建，API36真实TLS两个身份双向通知/操作回执；原生NLS/独立UID fixture验证RemoteInput/原按钮/过滤/权限，系统镜像通知及不导出回调，页面深浅/平板/窄屏大字实际预览。沿用聊天/文件/剪贴板互连必要回归。

通过释放后立即提交实现，再以准确SHA登记新真机项并更新用户回执；包含最新main复验后排队快进，不发布/推送。小米/vivo真实通知App、后台/锁屏/系统提醒及原应用实际收到回复留第二阶段；界面/功能与解耦结论分别记录。交付清理无依赖构建/原始资料，仅保留必要文本和用户实际需用的APK。
