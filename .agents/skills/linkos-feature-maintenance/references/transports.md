# Wi-Fi / 蓝牙双通道维护

2026-09-28 用户授权独立开关、同时开启及自动选路。计划 `docs/plans/Dual_Transport.md`；本轮证据 `docs/verification/Dual_Transport_2026-09-28.md`。设备/视觉验收待用户后续联测；历史仅蓝牙结果不证明双通道行为。

## 入口与状态

| 层 | 入口与所有者 |
| --- | --- |
| 契约 | pairing-v1.json 可选 alternate_endpoint/routing/qr_vectors；bluetooth-session-v1.json RFCOMM 共存 |
| Android core | TransportPolicy.kt 候选排序/异常类型；PairingController.kt 单会话/generation/认证/开关/回退/双地址 |
| Android 适配 | PairingClient.kt WSS；BluetoothClient.kt RFCOMM/TLS；TransportFailure.kt 网络/证书错误分类，不修改策略 |
| 持久化 | TrustDatabase.kt Room 2/MIGRATION_1_2；LinkApplication.kt 注册迁移及 linkos-chat/wifi-enabled、bluetooth-enabled（缺省 true） |
| Android UI | ui/PairingScreen.kt 开关/实际通道/双地址；MainActivity.kt::chooseBluetooth 系统已配对地址；ChatScreen.kt 自动连接/蓝牙地址 |
| Windows | session.rs 两个 ServiceTask、一个 Shared/单次 ticket/16 个共享名额；SessionPeer/Active 实际通道与清理回执；rfcomm.rs 独占 provider/listener |
| 命令/UI | main.rs start_session/start_bluetooth_session/stop_wifi_session/stop_bluetooth_session/stop_session；src/pairing.ts 开关/QR；chat.ts 主窗/浮窗 peer.transport |

以上 Kotlin app 路径均在 android/app/src/main/java/dev/linkos/app/，core 在 android/core/src/main/kotlin/dev/linkos/core/，Rust 在 windows/src-tauri/src/。

## 关键约束

- 开关控制应用，不切换系统无线电。手机持久化偏好，电脑显式开启监听；仅蓝牙不启动 TCP，仅 Wi-Fi 不启动 RFCOMM。关闭备用通道保留当前会话，双关不连接。
- 固定吞吐优先 Wi-Fi→蓝牙，实际尝试连接；没有测速、条带传输或后台探测。可用性失败/超时且未发送 auth 时回退；已认证通道断开，对尚未尝试的备用通道 resume 一次，无无限重连。蓝牙回退后保持连接，下一次自动连接重新优先 Wi-Fi。
- 证书/身份/应用认证/协议/持久化错误停止；未知异常不能都算网络错误。适配报告 TransportUnavailableException/SessionAuthenticationException/SessionProtocolException，core 再核对公钥。ProtocolException、CharacterCodingException、消息/队列超限和 RFC6455 协议拒绝码均终止；业务文件写盘错误不能换路。
- auth 发送后不能换路重用 pair token；结果不确定时重新生成 QR。首次绑定中改开关取消并提示重新扫码。切换结束旧业务；文件重新选择发送，消息不自动重发。
- 两 listener 共享信任/ticket/16 入站名额，各自 JoinSet 退出不能 sessions.clear()。认证替换删除旧 session 并发 changes，等待最多 3 秒 Active.ended；Hub guard 清理后挂新会话。全停/单停分别处理，拓扑改变使 QR 失效。
- 双开 QR 主 Wi-Fi/备用蓝牙，单通道省略备用字段；拒绝同 scheme、非法/空/null/重复/未知字段。共享 qr_vectors。旧严格客户端需升级才能读双开 QR，旧单通道 QR 继续可读。
- Room 1→2 只 ADD COLUMN alternateEndpoint TEXT NOT NULL DEFAULT ''，保留公钥、旧地址和记录；成功认证后保存双地址，规范主 Wi-Fi/备用蓝牙。更新一种地址不抹另一种，禁止 destructive migration 或替换密钥。
- UI 从 activeEndpoint/SessionPeer.transport 展示真实通道，不从默认监听地址推断。系统蓝牙地址仍只是候选，继续固定身份验证；UI 不改内部状态。

## 更新与验证

本轮已读 ios-hig-design、avoid-ai-design、widgetkit/SKILL.md 与 widgetkit-advanced.md、activitykit/SKILL.md 与 activitykit-patterns.md、transitions-dev/SKILL.md 与 27-toggle.md。落实到现有 Compose/Tauri：紧凑设备卡片/聊天提示突出实际通道，详细地址放次级；48dp/44px 操作区、开关语义标签、换行和焦点；展示准备/连接/终止状态，状态读取失败清除 QR 并标记未知，视图不发网络探测。采用原生开关，不添加自定义动效。尚未实际预览，布局、读屏与视觉待联测，不声称视觉评分或 Apple API 验收。

1. 修改 QR 同步两端解析/向量；修改保存格式同步 schema/迁移/设备回归。对照计划复查所有权、取消/拒绝路径和 UI 单向依赖。
2. 按 AGENTS 最新授权，主机自动测试与官方 AVD 可覆盖的 Room/系统 TLS/Wi-Fi 网络项目默认继续执行并取号；无可用设备时暂缓设备测试，真实蓝牙双 listener/选路回退/断网与手机硬件矩阵保留真机联测。纯编译可用 windows-compile、android-build、android-test-build；共享产物被验收时排队，或使用不覆盖其产物的隔离纯编译。
3. 有可用手机后申请 FIFO，运行 windows-check/android-check。新增回归覆盖 QR、四种开关、优先/回退、认证失败、auth 后不复用 token、断开换路、取消和 listener 单停。Rust dual_routes_share_trust_replace_stale_session_and_stop_independently 用 TLS/TCP/有界字节流验证组合，不证明实际 RFCOMM/系统配对。
4. 安装 androidTest，执行 adb shell am instrument -w -e class dev.linkos.app.pairing.TrustMigrationDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner，要求 OK (1 test)。临时 v1 DB→Room 2/双地址保存重启，不访问正式信任。现有系统栈回归仍保留。
   TransportFailureDeviceTest 同一 runner/class 参数入口，要求 OK (3 tests)，检查网络、嵌套证书和协议/UTF-8 分类，不执行真实连接。
5. 真机矩阵按 RUNBOOK“双通道”，分别记录编译、自动、设备、视觉证据；同步本指导/索引、RUNBOOK/HANDOFF，再提交相关源码文档，不推送。
