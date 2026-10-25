# Android 双端通知协同（进行中）

用户本聊天反馈“测试成功，继续添加现有功能”，随后明确选择通知同步、原通知操作和回复。该回执只确认前轮安卓互连总体试用成功；未提供实际安装SHA或逐项步骤，不据此把RD-098后台/锁屏/网络异常等全部关闭。新通知协同尚未验证，不算用户已测内容。

基线main946cae8d1d019b7af707fd4683cb32e4add92b82，沿codex/android-peers工作区C:/Users/jacky/.codex/worktrees/android-peers/LinkOS继续。任务缓存D:/tool/LinkOS/.builds/android-peer-notifications-20261024；设计/解耦约定见docs/plans/Android_Peer_Notifications.md，维护见android-peers.md通知节和notifications.md新节。

当前已接入：新peer通知能力协商、保留源NotificationController的双向路由、RemoteNotifications内存接收/请求状态、可选系统提醒与不导出原动作回调、对端通知Compose页。保留系统NLS/提醒授权、单应用选择、敏感过滤、来源端原通知/锁屏/RemoteInput重验；不新增任意Intent或自动回复。此段只记录源码接入，不能当成功证据。

#1086第一阶段等待时撤回，静态复查修正跨core模块nullable标题/正文的Compose参数；未构建或测试。接续第一阶段范围：core全回归、双APK/独立UID notificationFixture及lint；官方API36/5580的真实双身份TLS通知→本地镜像PendingIntent/RemoteInput→逆向TLS→来源原应用，原NLS与互连回归；手机深浅/平板横屏/窄屏大字的纯呈现与操作/实际截图。应用内列表与可选系统提醒为独立呈现，系统提醒仅10条有界镜像；所有真实小米/vivo、OEM后台/锁屏及生产消息实际送达另列第二阶段。

#1087首轮构建在core RemoteNotifications.kt:56失败：nullable revision相等不能证明old非空，已改显式old非空判断；未修改协议或放宽版本检查。该轮368输入摘要a35a66c34c147003cf52678344c9d86ca621bf9deba81d08c31512bb925ebb4d。未安装APK/fixture、未动NLS或显示/网络设置，自身AVD和Gradle已停，failed释放后修正并重新申请；尚无通过结论。

#1090：177项核心回归、双APK/独立fixture及lint通过；官方API36真实TLS/NLS/镜像PendingIntent/RemoteInput回原应用1项及原通知/互连3项通过。原进程在会话恢复前已退出，未保存设备快照/未安装，原票重启同一候选完成构建；输入摘要53c1a0cb3cdb584901e33199bef57a1e1aadb633d866803b20547f239a6dcc5a。UI测试在ACTION_SET_TEXT失败，定位为Compose说明子节点而非可编辑祖先（与现有DeviceName测试一致）；尚未视觉验收。通知访问原关闭/提醒原开启，fixture原已安装且开启提醒、1080x2400/420dpi/font1.0/深色、Wi-Fi原关闭，均已恢复；自有AVD退出、Gradle结束后failed释放。补本地无效回复反馈（不发帧、不消耗动作、不覆盖pending），增加核心及原生超长回复断言，并修测试输入节点。

#1093：368输入d6e4f983daee804bd44ee781d657f24238bf660801168bcb020a1d0697bf6667；178核心/双APK/fixture/lint及API36原生四项（含超长本地反馈、不消耗、改后回复）通过。浅色手机/横屏平板UI通过并实际预览；深色手机首次及窄屏在revision更新后立即第二次点击时无障碍performAction返回false，深色同源重跑通过。定位main-loop idle不保证新的Compose语义帧，测试改为等待新revision独有标题并断言取消后编辑器真正消失。产品源码未改，不需要重复178核心/原生四项；下票补测试APK/lint与四配置UI。原NLS关闭/提醒开启、fixture原无、显示/字体/深浅均恢复、Wi-Fi一直关闭；AVD进程退出、Gradle结束后failed释放。
