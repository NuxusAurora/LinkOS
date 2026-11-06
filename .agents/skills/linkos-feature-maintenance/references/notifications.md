# 通知同步与快捷操作

## 2026-11-06 回复入口与原通知投屏接续

本轮设计/解耦约定见`docs/plans/Notification_Reply_Completion.md`，实际阶段见`docs/verification/Notification_Reply_Completion_2026-11-06.md`。`PhoneNotificationActions.kt`合并原动作/Wearable扩展、去重并在三项预算前优先回复；只支持单一自由文本RemoteInput。`PhoneNotifications.kt`原监听器独占本地PendingIntent、签名和120秒一次性接续；NotificationController.peer()仅暴露就绪原会话。不能把无reply解释为所有机型/App都不支持。

无reply的原contentIntent Activity可在同电脑已认证宽带/交互投屏能力下作为原button显示“打开并投屏”，电话类别/旧式系统电话排除。LinkApplication组合私有ScreenActivity及无正文确认通知；ScreenActivity先系统确认/真实streaming再消费原动作，已有投屏复用，声音默认关闭。取消/原通知更新/撤权/换peer/断线使旧票失效；手动取消只重新公布原通知新revision供再次显式点击，不重试原Intent。失败仅停止自己新建投屏。禁止读取聊天树、自动发送或任意Intent/包名API。当前原button协议/UI/API可直接复用，协议只补兼容语义，无新消息或字段。普通无动作“仅查看”，锁定状态用“再点击操作”。

更新时按FIFO运行Node/TS、core/Rust、双APK/fixture/lint及通知四个浏览器脚本；`scripts/notification-device-test.py`现同时运行4项动作选择、原NLS/Wearable回复和原TLS回归，另起`android_notification_open_host`消费真实AVC并运行`NotificationOpenBridgeDeviceTest`：取消不打开、旧revision不采集、接受后原跨UID Activity、已有投屏不替换。独立CARGO_TARGET_DIR，显式emulator-5580/5582，原APK/监听/偏好恢复。媒体宿主不是Windows解码/物理输入验收；微信/QQ/OEM/中文/DPI仍第二阶段。 当前0.2.34/code37合并工作树#1392全部11项及适用自动回归通过，#1393确认最新主线运行输入未变并通过18项发布脚本回归；限定解耦通过，实体统一RD-116。原始包/日志/截图已清理，按源码配方重建，不引用旧证据目录为可用文件。

## 2026-10-28 悬浮面板紧凑顶栏

`windows/floating.html`移除独占一行的LinkOS品牌标题；三标签、空白拖动区`center-drag`和`collapse-center`在同一`.center-header`。`floating.css`顶栏8px上边距、整行底分隔，标签间距随可见宽度/偏好收缩，关闭触区保持44px，拖动空白区至少16px。不要只隐藏文字却保留旧标题行，也不要把拖动事件绑到整个header抢走标签/关闭操作。

业务状态、通知/聊天挂载、tab/pane ID、原生拖动/收起命令、偏好和销毁归属保持原实现；本轮没有增加API或修改协议。已读取HIG、widgetkit及其预览参考和avoid-ai-design，落实内容优先、尺寸适配及短操作。后续先FIFO运行前端测试/构建和check-notification-center、check-floating-appearance、check-notification-replies、check-notification-badge；以实际floating.html的既有IPC夹具核对浅深、320px窄窗/22px字号/150%间距及未读99+时三标签/关闭/拖动区域互不覆盖、键盘换页/收起。夹具不代表原生WebView/DPI，后者统一RD-065。本轮阶段见`docs/verification/Floating_Header_2026-10-28.md`。

安卓通知协同现随0.2.22/code25发布服务器；本轮未代装日常，实体RD-100仍待集中。版本/原签名/包与对应公告核验集中docs/verification/Release_0.2.22_2026-10-24.md，不将发布算作OEM或实际消息送达通过。

## Android 手机/平板通知协同（2026-10-24）

用户选择双向同步、原通知操作和回复；设计及直接调用链见`docs/plans/Android_Peer_Notifications.md`与`android-peers.md`通知节。NotificationController保留源端权限、敏感过滤和原动作幂等；RemoteNotifications/PeerNotificationSession只在新Android请求/回显能力后接收和分派。notification-v1新增Android-only mode语义说明，旧消息字段/共享向量及Windows行为不变，无需复制Rust Hub到系统适配器。

Android mode on可以表示仅接收（本机无NLS权限）；本机发布/执行仍需available。NLS失效clear旧源通知而不关闭接收，总开关off清空两侧。Native提醒通过本应用私有Receiver携带随机会话和原id/revision/action，回复使用用户输入；冷启动/旧会话/撤回不可执行。本机通知设置与设备页均保留总开关/逐应用控制，不持久化正文；原NLS排除LinkOS自身避免镜像环路。

接收页采用现有Compose主题/语义字号、纯文本分隔列表、48dp动作、safeDrawing/IME空间，状态明确idle/pending/submitted/unknown/locked/expired；没有RemoteInput不显示通用回复，不猜测实际送达。系统提醒使用private visibility及脱敏publicVersion，操作要求本机解锁；Android[原生通知动作](https://developer.android.com/reference/android/app/Notification.Action.Builder#setAuthenticationRequired(boolean))与[直接回复](https://developer.android.com/develop/ui/compose/notifications/create-notification)按系统机制处理。真实厂商/消息App/锁屏与送达仍需第二阶段，技术通过不替代用户观察。

本地无效回复置invalid短提示，不发帧/消耗原动作；pending/旧revision先校验，不允许错误回调覆盖已提交状态。更新时运行core RemoteNotificationsTest（含双向/旧端/版本/超时/限额/无效输入）与原通知向量；AndroidPeerNotificationDeviceTest为真实TLS+NLS+镜像PendingIntent/RemoteInput到独立UID原应用，NotificationDeviceTest仅系统适配夹具。UI测试必须等待新revision独有语义和编辑器关闭，不以主循环idle代替Compose帧；四配置实际预览，测试不建假在线设备。实现da65a87，#1093功能及#1097最终UI通过；准确失败/摘要/限制集中docs/verification/Android_Peer_Notifications_2026-10-24.md，实体RD-100。

## 2026-10-23 手机耳机电话卡片

e9481a8新增可协商call元数据，PhoneCallNotice/PhoneNotifications只保有原通知及原动作；Windows通知Hub拥有唯一条目/结果，calls只读API与UI复用它。电话在列表优先、原按钮44px，状态只来自通知，声音标手机；无按钮手机处理。锁屏例外只限精确标准CallStyle且可信来源/creator匹配，旧式电话和普通回复需解锁；持续通知24小时仍重验签名/权限。协议/旧端回退/Android旧式持续计时通知与完整重跑见[电话指导](phone-calls.md)，最终#953通过和实体RD-092集中Phone_Control_2026-10-23记录，不扩大原RD-091真实消息送达结论。

## 2026-10-23 简约面板与逐条回复结果

消息实现f618367，视觉b5a87ab。`notifications.rs`每条revision增加result，`expire_pending`在route/action/snapshot统一将10秒无回执标unknown并禁止重发，匹配原session/id/revision；旧revision更新同时取消旧pending，迟到回执不改新通知状态。`notification-reply.mjs`仅映射保守文案，submitted不表示送达；UI保留原revision草稿、即时发送防重复，无RemoteInput显示手机回复提示。不改手机notification-v1/Android执行器；桌面API快照附加字段见desktop-api-v1。

`floating.html`标题改LinkOS、页签精简；`notifications.ts`仅增加字段span/class及原生checkbox的switch语义，原查询入口及命令保持。共享`notifications.css`为主窗/浮窗提供细分隔、输入面、深色回复按钮与原生开关样式；`floating.css`只负责悬浮容器、字体/间距/浅深色及紧凑适配，保持小球透明几何、角标、外观偏好和36px聊天输入。中文实际字体Microsoft YaHei UI；不要恢复大标题/重复堆叠的设置行，保留44px操作及可滚动大字状态。

FIFO验证命令/通过与限制集中`docs/verification/Phone_Calls_Messages_2026-10-23.md`，#925消息、#927最终界面及#928主窗共享样式通过；实体送达/原生DPI归RD-091。构建和夹具不证明电话接听；Windows电话注册阻塞另见phone-calls.md。更新界面时复跑check-notification-center/replies/floating-appearance/notification-badge及主窗notification-preview，Vite cacheDir指向独立任务路径，不能共用可变构建输出。

## 2026-10-22 小球外观设置与移除关闭按钮

用户授权小球/展开窗口尺寸、字号、间距设置，以及去掉“关闭手机通知”。`floating.html`新增外观tab；`floating-appearance.mjs`独占字段范围/默认值/损坏偏好归一化，WebView localStorage键`linkos-floating-appearance-v1`仅保存呈现偏好，不保存通知正文。直径48–112px（透明原生窗口加32px）、面板宽320–640/高420–900、字号12–22px、间距50–150%；范围均为逻辑/CSS单位，实际可见区域受系统缩放/工作区限制。`floating.ts`组合表单/恢复默认、CSS变量与原有串行布局队列；input即时预览，change保存和提交尺寸，存储失败保留内存效果并短报错。外观页不清通知未读，仍仅通知页清。

`floating.rs::ball_layout`可选ballSize/panelWidth/panelHeight保持旧调用兼容，有限数值/范围校验后按监视器工作区钳制及原右下锚点定位。窗口最小尺寸80，正常启动仍96，页面加载后恢复保存值；不开放拖边缩放。CSS仅作用于悬浮WebView，保持系统字族/语义色、大字换行、可滚动设置和44px滑杆触区；聊天输入保持默认约36px，随字号增长。预览计时/未读、回复草稿、聊天传输与menu资源生命周期归属不变。`notifications.ts`共享列表去掉dismiss按钮及UI回调，主窗/浮窗均生效；原应用动作/回复仍保留，Hub/协议/API的既有dismiss契约不删除，不自动发送dismiss。

预览高度由floating.ts按小球窗口+184加上增大字号/间距余量计算，交给ball_layout可选previewHeight，Rust限制240–560；默认仍360×280。受屏幕限制时CSS max-height限定余下视口并允许预览纵向滚动，避免大字长通知顶部裁切。修改时同步字段边界及Rust校验；新增呈现项不依赖通知Hub、网络或其他窗口控制器。FIFO后运行`npm test`、`npm run build`、`cargo test ... floating::tests`、完整Windows编译，再以Vite提供`tests/notification-center-preview.html`执行`scripts/check-floating-appearance.mjs`、`check-notification-center.mjs`及`check-notification-badge.mjs`。覆盖偏好重载/损坏/恢复、窄窗大字、角标透明度、回复原动作/关闭按钮缺席。夹具须等待.notification-status就绪才点击，DOM出现不等于动态import已完成。原生窗口尺寸/跨屏/DPI与日常实际观感列入RD-065；本轮准确票据/版本/限制集中`docs/verification/Ball_Appearance_2026-10-22.md`。

## 2026-10-22 角标透明绘制与缩放

`floating.css`的chat-ball是min(96px,实际视口)透明画布，64px圆面用居中伪元素绘制，角标/红点相对圆心定位；focus/drag轮廓绘制于圆面。原生逻辑96px不保证CSS视口96px，本机缩放实测约81px；禁止以固定画布或深色矩形补裁切。改变圆面/角标前先FIFO运行`check-notification-badge.mjs`，覆盖81/96px、三个DPR、浅深色、2/99+/红点/展开与alpha，再查实际包内WebView浅底/透明截图。HIG/widgetkit落实紧凑可见尺寸和容纳边界，activitykit状态/计时仍由原控制器管理；无新增业务耦合。实现7d46c60/#872第一阶段，完整依据和限制见Release_0.2.14_2026-10-22.md；RD-065实体/DPI待集中。

## 2026-10-22 通知球右键模式

2026-10-22切换失效修复：菜单改名“纯净模式 / 详细模式”，详细模式仍保存receive以兼容旧偏好。Tauri 2.12的内联菜单项临时Rust wrapper释放会移除MenuChannels，即使菜单可见也不再分派点击；必须用CheckMenuItem.new/MenuItem.new显式创建、以资源引用组装Menu并保留到下一次弹出/窗口销毁，创建失败也释放已建资源。菜单ID使用notification前缀，避免托盘hide等ID冲突。夹具模拟此原生生命周期，并通过Channel的transformCallback/index消息链分派，不直接调用handler.onmessage绕过资源问题。#836已复现旧代码Missing native menu handler clean；修复验证与限制见docs/verification/Notification_Mode_Fix_2026-10-22.md。

`floating.ts`拥有纯呈现偏好 `linkos-notification-ball-mode`（WebView localStorage，默认receive，存储不可用时内存降级），不持久化正文/未读，不更改Hub/手机同步权限。小球contextmenu通过Tauri Menu显示互斥勾选的“纯净模式 / 详细模式”及“隐藏至托盘”；系统菜单不受96px小球窗口裁切。纯净只把未读数视觉降为红点、抑制自动八秒预览，仍允许显式单击阅读；切换立即清预览/计时并收回。详细模式保持原逻辑，不重播已接收旧revision。展开标题只留×（保留collapse-center ID）回小球，不隐藏；隐藏只在右键菜单或既有托盘/API执行。旧菜单和显式菜单项在下次弹出前释放，销毁释放菜单/计时/订阅。drag/drop、未读清除、回复/原通知操作保持原归属。

先FIFO运行原npm test/tsc/Vite及`check-notification-center.mjs`，覆盖模式勾选、红点、无自动展开、手动阅读、×不调用hide、偏好重载、接收恢复、清理预览和hide命令；浏览器夹具只替代native菜单IPC，不代表系统菜单视觉通过。真实系统右键菜单、托盘恢复/DPI列入RD-065集中验收。界面应用widgetkit紧凑/展开层级、activitykit切换计时清理/减少动效、HIG 44px×与语义标签、avoid-ai-design简短三操作；不扩展Apple API。

2026-10-21 预览更新闪动修复：`floating.ts`须先替换新预览，避免同快照先收起再展开；同mode不重复native布局，刷新8秒计时。实现9fb5b4f，#728复现/#729前端27与Edge9通过，实际桌面/手机待RD-065；维护步骤、边界和清理集中[通知中心记录](../../../../docs/verification/Phone_Notification_Center_2026-10-19.md)。

## 2026-10-19 悬浮手机通知中心

已包含于0.2.3/code6正式双端包：版本实现0793dff、#556回归及包验证、#558发布/公网SHA通过，准确字节与清理见`docs/verification/Release_0.2.3_2026-10-19.md`。真实软件通知、回复/关闭、桌面/DPI仍待RD-065，本轮没有代理日常安装或把空态API当业务通过。

设计见`docs/plans/Phone_Notification_Center.md`。入口`windows/src/floating.ts`/`.css`、`floating.html`、纯呈现`notification-center.mjs`；共享列表`notifications.ts`增加compact/onSnapshot，继续调用同一Hub和准确revision。Hub快照按最近更新优先。旧notification_toast.rs已移除，八秒小球预览取代系统横幅，不向Windows通知中心写正文。

每个当前revision维护内存未读，通知页展开才清，次级聊天不清。新通知/更新只预览一次；移除/断连/切手机清预览和旧标记，旧revision回复草稿失效。预览不set_focus；显式点击才移动焦点。小球/标题仍可拖动，拖入发送复用独立聊天视图。应用widgetkit/activitykit的紧凑/展开信息层级、终态清理、减少动态效果，HIG系统字体/语义色/44px操作目标；无Apple API依赖。

窗口/托盘/工作区尺寸/右下锚点由floating.rs负责。保留chat-ball标签和原命令兼容，ball_layout新增可选preview。GET/POST `/v1/ui/notification-center`只读可见/逻辑尺寸或open/collapse/hide，沿用DPAPI/loopback和实例隔离，不改手机权限。调用脚本desktop-api.py。

修改后先FIFO：npm test、前端build、cargo test --offline；`scripts/check-notification-center.mjs <Vite tests/notification-center-preview.html地址> <独立输出>`（LINKOS_PLAYWRIGHT_PATH指向已有Playwright，默认已有msedge，可用LINKOS_BROWSER_CHANNEL选择已有渠道）验证纯文本/准确revision回复和关闭/更新草稿/未读与断连/深色窄布局/八秒收起。夹具不进产品dist、不代表真实手机。另以custom-protocol EXE显式--test-instance运行，通过API检查展开/收起/隐藏和合作退出。864f9b9/#546第一阶段通过；Windows首次创建要同时显式min_inner_size并在build后set_size，避免默认131px宽度影响锚点。阶段/解耦/限制与清理集中`docs/verification/Phone_Notification_Center_2026-10-19.md`，实体RD-065。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

2026-10-18授权自动开启及全部普通应用：新版一次默认迁移、逐应用排除、旧端能力保护与Windows自动选择见[自动体验指导](automatic-experience.md)。本轮0.2.0/code3开发中，不能复用下述旧版证据宣称自动化已验收。

2026-10-15 用户授权通知同步、关闭、直接回复及原通知按钮。设计见 `docs/plans/Notifications.md`，验收以本轮证据及唯一真机清单为准，未验证不能标完成。

## 入口与边界

- `protocol/notification-v1.json`：严格4096字节平面JSON；字符串模式与yes/no；通知/版本/动作/请求均32位随机十六进制标识。三个动作槽，最多1024字节正文与回复；两端共享valid/invalid向量。
- Android core `NotificationController.kt`：SessionExtension在主线程处理，`NotificationPort`可替换；显式双端mode、权限状态、操作请求幂等64项及20帧/秒。`LinkRuntime`只组合路由和生命周期；通知启用且监听实际就绪时保持自动会话，仍尊重原暂停/断连策略。
- app `notifications/PhoneNotifications.kt`：独立偏好`linkos-notifications`，0.2.0按最新授权一次迁移至开启/全部普通应用，之后保留总开关与逐应用排除；明确configure仍支持测试/旧白名单。系统NLS仅由BIND_NOTIFICATION_LISTENER_SERVICE绑定。处理原生发布/更新/撤销，8帧/秒合并泵、最多100条内存通知。监听中断/关闭/选择改变立即清理。系统权限由用户手动确认，不能用已有短信权限替代。
- `NotificationSettingsActivity.kt`：手机设备页同步分组和设置页均可进入「通知同步」，系统权限入口、状态、应用复选。PhoneHeader统一返回；Compose语义色/字体、safe drawing、48dp操作行和LazyColumn。导航重组不改通知开关/白名单/授权；不向浮球/胶囊追加设置。第一阶段与真机状态见导航指导和Phone_Device_Layout证据；RD-049待真机验收。
- Windows `notifications.rs`：Hub拥有单一手机选择、内存列表、准确版本命令、10秒待回执/600秒动作时效、实例目录原子偏好。`session.rs`只在认证和未撤权会话内分派，Guard按session精确清理。当前展示为上方悬浮通知中心，旧系统横幅证据仅作历史。
- `windows/src/notifications.ts`/`.css`：独立「通知」导航，纯textContent，列表/回复/原按钮/关闭；不拼接通知HTML，不保留失效版本的回复草稿。应用内部按钮处理操作，系统横幅不携带凭据或动作参数。
- Tauri命令与本机API调用同一Hub；GET `/v1/notifications`，PUT `/v1/notifications/configuration`，POST `/v1/notifications/action`；调用`scripts/desktop-api.py`，沿用loopback、DPAPI、限额和实例隔离。

## 必须保持

1. BLE/名称/IP不产生权限。双方都开启才发送；手机应用选择与系统权限每次操作重新校验。自动默认只在协商能力或收到旧端明确notification_mode后发送，避免给不支持通知的旧端发新契约。
2. 本机保存PendingIntent，不通过协议接受/发送任意Intent、组件、包名指令。只支持原通知最多三个动作，直接回复必须单个自由文本RemoteInput；系统可能拒绝打开Activity或敏感操作，如实返回failed。
3. 每次更新换revision，发布泵等待期间旧版先失效；操作前重新读取活动通知、比较签名、确认未撤销、未消费、未过期。锁屏返回locked，不绕过解锁/原应用确认。
4. 同一revision最多执行一次，重复request复用原回执；请求冲突拒绝，不重试。`submitted`只表示PendingIntent提交，不能称消息送达；关闭通知同样只表示系统已收到关闭请求。
5. 不转发LinkOS自身、分组汇总、secret、疑似OTP，不绕过Android敏感脱敏。无正文日志、离线补发或通知数据库；重连仅重新读取仍活动通知。
6. 队列有界；溢出/发送失败不能继续保留可执行旧动作。撤权/断连/切换选择即时清列表和pending。旧Guard和回调只处理原session，不能破坏新连接。

## 更新与验证

先更新契约/共享向量，再改core/Hub、系统适配，最后组合/UI/API。协议与应用职责不倒置。通知测试必须与现有聊天/文件/剪贴板回归一同按FIFO执行；编译不代表实际监听或动作成功。

- core `NotificationControllerTest` 与 Rust `notifications_tests`：严格向量、默认关闭、模式协商、权限、幂等冲突、旧连接/撤权、准确版本及限速。
- 官方API36独立AVD：`NotificationDeviceTest`独立 notificationFixture APK（独立真实UID，测试后移除）实际NotificationManager/NLS/RemoteInput/PendingIntent验证发布/更新/撤销/回复/按钮/关闭/过滤/白名单；它的传输是隔离的适配夹具，不能称真实TLS双端集成。
- 系统横幅、真实应用回复/动作、OEM后台/锁屏/敏感通知/蓝牙是独立验收范围，按实际证据列入真机清单。
- 解耦复核检查core无Android/UI依赖，系统适配无UI依赖，UI/API共用Hub，断连/撤权与延迟泵取消归属清楚；不能以拆文件或测试通过替代此结论。

- 构建原生夹具：`:notificationFixture:assembleDebug`，仅测试使用，不随产品打包。`scripts/notification-device-test.py --ticket N --owner OWNER --serial emulator-5582 --out <独立证据目录>`复用当前活动票；显式恢复原APK、监听授权和测试偏好，删除私有QR。调用方负责启动/关闭本票AVD，cargo构建环境使用独立CARGO_TARGET_DIR。
