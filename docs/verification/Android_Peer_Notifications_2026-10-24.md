# Android 双端通知协同

用户本聊天反馈“测试成功，继续添加现有功能”，随后明确选择通知同步、原通知操作和回复。该回执只确认前轮安卓互连总体试用成功；未提供实际安装SHA或逐项步骤，不据此把RD-098后台/锁屏/网络异常等全部关闭。新通知协同尚未由用户实机验证，不算用户已测内容。

基线main946cae8d1d019b7af707fd4683cb32e4add92b82，沿codex/android-peers工作区C:/Users/jacky/.codex/worktrees/android-peers/LinkOS继续。任务缓存D:/tool/LinkOS/.builds/android-peer-notifications-20261024；设计/解耦约定见docs/plans/Android_Peer_Notifications.md，维护见android-peers.md通知节和notifications.md新节。

当前已接入：新peer通知能力协商、保留源NotificationController的双向路由、RemoteNotifications内存接收/请求状态、可选系统提醒与不导出原动作回调、对端通知Compose页。保留系统NLS/提醒授权、单应用选择、敏感过滤、来源端原通知/锁屏/RemoteInput重验；不新增任意Intent或自动回复。此段只记录源码接入，不能当成功证据。

#1086第一阶段等待时撤回，静态复查修正跨core模块nullable标题/正文的Compose参数；未构建或测试。接续第一阶段范围：core全回归、双APK/独立UID notificationFixture及lint；官方API36/5580的真实双身份TLS通知→本地镜像PendingIntent/RemoteInput→逆向TLS→来源原应用，原NLS与互连回归；手机深浅/平板横屏/窄屏大字的纯呈现与操作/实际截图。应用内列表与可选系统提醒为独立呈现，系统提醒仅10条有界镜像；所有真实小米/vivo、OEM后台/锁屏及生产消息实际送达另列第二阶段。

#1087首轮构建在core RemoteNotifications.kt:56失败：nullable revision相等不能证明old非空，已改显式old非空判断；未修改协议或放宽版本检查。该轮368输入摘要a35a66c34c147003cf52678344c9d86ca621bf9deba81d08c31512bb925ebb4d。未安装APK/fixture、未动NLS或显示/网络设置，自身AVD和Gradle已停，failed释放后修正并重新申请；尚无通过结论。

#1090：177项核心回归、双APK/独立fixture及lint通过；官方API36真实TLS/NLS/镜像PendingIntent/RemoteInput回原应用1项及原通知/互连3项通过。原进程在会话恢复前已退出，未保存设备快照/未安装，原票重启同一候选完成构建；输入摘要53c1a0cb3cdb584901e33199bef57a1e1aadb633d866803b20547f239a6dcc5a。UI测试在ACTION_SET_TEXT失败，定位为Compose说明子节点而非可编辑祖先（与现有DeviceName测试一致）；尚未视觉验收。通知访问原关闭/提醒原开启，fixture原已安装且开启提醒、1080x2400/420dpi/font1.0/深色、Wi-Fi原关闭，均已恢复；自有AVD退出、Gradle结束后failed释放。补本地无效回复反馈（不发帧、不消耗动作、不覆盖pending），增加核心及原生超长回复断言，并修测试输入节点。

#1093：368输入d6e4f983daee804bd44ee781d657f24238bf660801168bcb020a1d0697bf6667；178核心/双APK/fixture/lint及API36原生四项（含超长本地反馈、不消耗、改后回复）通过。浅色手机/横屏平板UI通过并实际预览；深色手机首次及窄屏在revision更新后立即第二次点击时无障碍performAction返回false，深色同源重跑通过。定位main-loop idle不保证新的Compose语义帧，测试改为等待新revision独有标题并断言取消后编辑器真正消失。产品源码未改，不需要重复178核心/原生四项；下票补测试APK/lint与四配置UI。原NLS关闭/提醒开启、fixture原无、显示/字体/深浅均恢复、Wi-Fi一直关闭；AVD进程退出、Gradle结束后failed释放。

## 第一阶段与解耦结论

实现da65a874f4a5ff17a518fd7541805de5bdfb91c9。#1097测试APK/lint及四配置UI均通过：1080x2400/420dpi深浅、2560x1600/320dpi横屏浅色、840x1800/420dpi/font1.5深色，均实际查看截图，标题/正文/原按钮可读，换版草稿消失、明确回复与取消成立。368输入前后同1f0819bdd4df2bf44d7cbf2d721ba4333a14d1bc845bff9f40f6844bc2281961，与#1093只差UI测试文件，产品代码一致，因此沿用178核心、原生四项和产品构建结果；不是重复执行这些业务。原显示已恢复；本轮未改通知权限/fixture/Wi-Fi，自有AVD/Gradle均确认退出后passed释放。

限定解耦静态复核通过：RemoteNotifications无Android/UI/存储依赖，准确peer/epoch/revision及有界pending归属；PeerNotificationSession只组合原发布源与接收域；系统适配器仅持自己的提醒/泵，通过注入open回调与UI解耦，显式不导出PendingIntent回调回到统一动作验证；原PhoneNotifications继续拥有授权/敏感过滤/原通知与Intent重验。关闭/断连取消旧内容，旧连接清理不影响新连接。此结论是依赖边界审查，独立于功能/截图证据。

已实际读取并应用ios-hig-design、widgetkit、activitykit及avoid-ai-design：通知列表沿Compose语义字体/颜色、分隔行与48dp动作、安全区/IME与窄屏换行；设备入口保持短计数，pending/submitted/unknown/invalid采用短状态，不重试或宣称送达。API36截图不证明OEM视觉/后台；RD-100登记准确实现及真机正常异常路径。

同步main bcab421bad4d55ed27368f8fd81847a7589f9e81（0.2.21/code24）保留双方历史；HANDOFF/RUNBOOK只为顶部摘要冲突，逐段保留通知与发布两项；其余自动合并。保留main发布版本、公告及Windows版本入口，不将本地测试包当官网正式载荷。产品通知源码不变，仍须复验合并后的APK/通知原生链路与页面，当前未报告最终合入。

## 最终集成与用户安装包

集成提交`7d0f76f8de8901aeb7a40583194de42d4224fe49`。#1100合并工作树369输入前后同`f35b0d19d011b703a65c16d1d6cdc20355300533809764f7ce45916b5dd7b15c`，实际执行`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :notificationFixture:assembleDebug :app:lintDebug --offline --no-daemon --max-workers=2 --console=plain --project-cache-dir <本任务缓存>/gradle-project`通过；核心178零失败/错误，lint无error、52 warning与6 hint（不声称全零警告）。JAVA_HOME=D:/tool/LinkOS/.tools/java/jdk-21.0.12.1+1，ANDROID_HOME=C:/Users/jacky/AppData/Local/Android/Sdk，GRADLE_USER_HOME=D:/tool/LinkOS/.tools/gradle-home；工作树android目录及独立输出，不占其他任务产物。

官方AVD LinkOS_API36/API36/emulator-5580，以`adb -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.notifications.AndroidPeerNotificationDeviceTest,dev.linkos.app.pairing.AndroidPeerDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`实际三项通过；UI同入口class换RemoteNotificationUiDeviceTest一项通过并实际查看最终截图。通知包含无效超长输入仅本地反馈、修改后回复到独立UID原应用、重复/旧版/断连回调拒绝和敏感/自身过滤。原NotificationDeviceTest适配夹具沿#1093、四种尺寸/深浅/大字沿#1097，源代码不变，不声称最终票重复执行未变子集。Windows只继承已验收main的版本/发布文件，未重构Windows或改通知消息字段/共享向量；本轮没有重新运行Windows全量构建。

系统原NLS关闭、POST_NOTIFICATIONS开启、fixture原无；原1080x2400/420dpi/font1.0/深色恢复，临时fixture卸载，Wi-Fi始终保持原关闭。自有AVD/Gradle已确认退出后#1100 passed释放；未操作实体/日常安装或真实消息应用。

仅保留用户自行安装依赖`C:/Users/jacky/Downloads/LinkOS-0.2.21-Android-Notifications-da65a87.apk`，40991146字节；包名dev.linkos.app、0.2.21/code24、minSDK31/Android12+，ZIP CRC通过，签名v2验证通过、原证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`。完整APK SHA256 `ddedd6e78e587a40317a5d0f964a5a85ae01b6433f72cce450d53d49e84ebd25`；复制后与#1100实际安装/测试APK逐字节一致。两端均覆盖此包可沿原绑定试用；实体尚未执行，RD-100保持待用户集中真机测试。不修改版本号冒充新正式发布，不上传官网、不替换正式载荷、不推送。

## main 合入与空间收尾

#1102绑定候选`6cc4a1bbf94655f1f758baca3d82f1bbf7f7dcfe`、目标D:/tool/LinkOS/main与申请main`bcab421bad4d55ed27368f8fd81847a7589f9e81`；active/ready后重查双方指针、main干净/无源码运行依赖，`git merge --ff-only <固定候选>`成功。合后main恰等候选、工作区干净，369个被测输入逐一按CRLF归一化SHA核对相同，沿#1100摘要f35b0d19；Git结束即passed释放。该票只证明合入，不新增实体成功结论。

无依赖后删除本worktree的android/app/build（4104文件154123839字节）、core/build（1041文件7375034字节）、notificationFixture/build（147文件5569833字节）及空android/.kotlin；任务缓存D:/tool/LinkOS/.builds/android-peer-notifications-20261024（64文件11340045字节）已删。总5356文件、178408751逻辑字节，精确目标均核不存在；未测量文件系统实际净释放。缓存首次按worktree查Git因位于主仓库之外而安全拒绝，改用所属D:/tool/LinkOS核无跟踪后删除，未扩大路径。删除前已核无重解析点/跟踪内容/活动依赖。原始日志、截图、XML、清单、备份与临时脚本已不可用；必要文字结论/源码测试保留。

Downloads用户安装依赖仍40991146字节且完整SHA复核一致；共享Java/SDK/Gradle缓存、其他任务产物和旧安装包保持。Codex管理归档明确拒绝“The task's primary checkout cannot be removed.”，未强行删除，干净已合入源码worktree保留。#1103仅限定HANDOFF/RUNBOOK/workbook/本记录四文档静态收尾并结束活动登记，无日常/实体安装、发布或推送。
