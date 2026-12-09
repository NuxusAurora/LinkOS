2026-11-05 USB 调试模式新增独立宽带路由，原 Wi-Fi 能力判定允许已认证 USB，保留各功能系统确认/权限与断开清理；入口与两阶段证据统一见 [USB 有线连接](usb-wired.md)。手机连接处改为48dp的三项菜单（Wi-Fi/蓝牙/USB），取代旧双 FilterChip；UI 显示实际通道。实体 USB/媒体观感仍待集中。

2026-10-28软总线首版覆盖下文固定5秒/总是Wi-Fi优先的旧策略：见[软总线维护](softbus-core.md)。近期失败地址30秒降序、每设备5/10/20/30秒退避、网络提示提前重试；安全阻止和已连会话保持。

# Wi-Fi / 蓝牙双通道维护

## 2026-12-08 无线切换与聊天连续性

- `PairingController.kt` 保留同一已绑定设备的主连接，待目标通道验证公钥、完成挑战并收到 `ready` 后交接。Android 接收方先写出并冲刷 `ready`，旧通道在交接后最多留 3 秒供发起方收尾，期间不再分发业务。连接状态只发布当前已认证通道。手动连接有已知蓝牙地址时，蓝牙可与 Wi-Fi 发现和打开并行，一次只在选中通道发送身份认证。
- Windows `session.rs` 在异种无线通道完成验证及写出 `ready` 后切换设备状态，并原子换绑 `chat.rs` 的出站队列。旧会话释放业务守卫，旧套接字等待对端关闭最多 3 秒。蓝牙、Wi-Fi 和信任记录的原有启用策略及协议字段沿用。
- Android `PeerSessionRouter` 和 `SessionRouter` 分发同设备连接替换。聊天模块只接管发送绑定和旧回执状态。待回执的旧消息沿用失败状态，其余会话模块按各自生命周期清理。目标不可达时可继续用仍在线的原通道。
- 在队列下运行 Android `:core:test :app:assembleDebug :app:assembleDebugAndroidTest`、API36 的 `AndroidPeerBluetoothDeviceTest` 与 `TransportFailureDeviceTest`，以及 Windows `cargo test --bin linkos`。实体射频与旧版矩阵见 [RD-138](../../../../docs/verification/Real_Device_Pending.md#rd-138--wi-fi-与蓝牙切换待用户集中真机测试)。

2026-10-07 会话所有权、慢操作/锁、合法拥塞与可选配置故障隔离更新见 [专项维护指导](feature-isolation.md)。本功能修改需核对其中对应入口、取消约束和回归；当前证据以 Feature_Isolation_2026-10-07 验证文档为准。

## 自动排除虚拟网卡（2026-10-01）

`windows/src-tauri/src/lan_addresses.rs` 独占IPv4枚举与网卡过滤，`session::addresses()`只调用它。Windows用if-addrs的IPv4 interface index查询GetIfEntry2，仅保留HardwareInterface位0、OperStatusUp、Type=6/71的物理以太网/Wi-Fi；排除虚拟、隧道、断开及回环/link-local/组播/广播/未指定地址。查询失败或缺失index拒绝该候选，不回退虚拟IP。不依赖名称或私网前缀；真实172网段仍允许。多物理接口按IPv4数值排序，不自动判断手机所在子网。

connection_settings::address仍优先已保存且有效的候选；旧虚拟地址不在候选中即回退，重新启动Wi-Fi监听时保存新选择。运行中的旧监听不会被源码变更热迁移，手机旧endpoint不会自动更新。更新时维护Cargo的IpHelper/Ndis features、纯过滤测试及保存地址回退测试；按FIFO运行cargo test，另用同源诊断程序检查本机真实枚举。证据：[Wi-Fi虚拟地址修复](../../../../docs/verification/Wifi_Physical_Address_2026-10-01.md)，手机连接/重启待RD-040。协议/密钥/蓝牙不变。

2026-09-28 自动连接与精简更新优先于下文旧手动连接入口：见 [自动连接指导](automatic-connection.md)。Windows启动恢复通道偏好；Android运行期间对临时不可达串行重试，内部单轮换路规则保持。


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
2. 第一阶段先申请 FIFO，在可用虚拟机/模拟器做适用功能测试及 windows-check/android-check 等自动回归；无真手机不阻塞，虚拟机安装中/不可用则记录第一阶段待测，只做必要静态/隔离编译。共享产物被验收时仍须取号。
3. 第一阶段新增回归覆盖 QR、四种开关、优先/回退、认证失败、auth 后不复用 token、断开换路、取消和 listener 单停。Rust dual_routes_share_trust_replace_stale_session_and_stop_independently 用 TLS/TCP/有界字节流验证组合，不证明实际 RFCOMM/系统配对；通过并清理后提交实现、登记真机待测文档，真实双开/回退/蓝牙和厂商行为由用户第二阶段集中验收。
4. 可在适用模拟器执行的迁移/分类 instrumentation 纳入第一阶段；安装两 APK 后用显式目标 adb -s <模拟器标识> shell am instrument -w -e class dev.linkos.app.pairing.TrustMigrationDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner，要求 OK (1 test)。临时 v1 DB→Room 2/双地址保存重启，不访问正式信任；真实手机升级/系统栈兼容继续留第二阶段，模拟器结果不代替。
   TransportFailureDeviceTest 同一 runner/class 参数入口，要求 OK (3 tests)，检查网络、嵌套证书和协议/UTF-8 分类，不执行真实连接。
5. 真机矩阵步骤按 RUNBOOK“双通道”，待测状态统一维护 `docs/verification/Real_Device_Pending.md`；用户后续集中验收时取号逐项执行并登记。编译、自动、虚拟机、真机/视觉证据分别记录；同步本指导/索引及 HANDOFF 摘要，不推送。


2026-10-12动态物理LAN监听/当前地址SAN及UDP53318可信编号路由提示见[可信设备指导](trusted-device-discovery.md)，实现7b915ca/#234第一阶段通过。测试实例额外10.0.2.2 SAN仅AVD使用，不能用于生产；设备身份仍为原公钥，IP只作为路由。RD-045真实热点/跨网卡/防火墙待测，旧版启动时固定IP说明作为基线。

# 目录消息的出站上限

普通认证、控制及手机目录响应的完整UTF-8信封均为4096字节；目录通过next偏移分页。Android `SessionTextLimits` 同时约束Wi-Fi与蓝牙出站，入站也保持原限制。修改须同步peripheral-v1、bluetooth-session-v1及两端边界回归，不能恢复历史65536/60000大页例外。2026-10-16整合证据见Feature_Isolation_Integration_2026-10-16；旧#143仅为历史。

## 连接处直接切换（2026-10-23）
- 手机首页用当前设备卡和管理入口呈现状态。DeviceManagementScreen 在当前设备卡显示 ConnectionTransportPicker，离线设备逐台重连，其他设备的高级通道选择位于详情。只读连接状态来自 PairingState。保留 48dp 操作区、语义标签和窄屏换行。复验入口 ConnectionSwitchDeviceTest，证据见 Android_Multi_Device_2026-12-01。
- 手机 `PhoneLayout.kt::ConnectionTransportPicker` 通过 MainActivity/LinkRuntime 调用 PairingController；选择目标时启用目标并保留另一通道的原开关，优先尝试目标，临时不可达回退已启用路线。地址缺失仍由用户从系统配对列表选择；取消和权限失败不先断开。原信任校验、单会话和业务不重放不变。
- Windows `desktop_control::select_transport` 启动目标监听并保留备用监听及原开关；对已认证会话发送协商过的切换请求，实际通道以状态快照为准。旧手机未协商能力时明确提示不支持；手机关闭目标通道时不会被远端启用。
- 能力协商和固定消息见 `protocol/pairing-v1.json`；TLS pin、信任与启用策略不因此改变。旧版对端不会收到新消息。先覆盖真实TLS/Wi-Fi协商、蓝牙ALPN、关闭目标、旧端、断连清理与单会话，再按队列执行模拟器及真机矩阵。
- 状态归属：策略与连接代次在 PairingController；通道监听与请求在 SessionService；UI 只发类型化命令和显示实际只读状态。更新时同步 `desktop-api-v1.json`、功能指导与 RUNBOOK。本轮组合第一阶段和限定解耦通过，准确范围及失败更正见 docs/verification/Transport_Selection_2026-10-28.md；实体射频/OEM不以模拟器代替。

最终实现c03621d，#978/#980及#977有效子范围第一阶段/限定解耦通过；RD-094实体待集中。桌面新按钮的phone-shell.css限定规则保持深浅/hover及aria-pressed文字对比度；scripts/check-connection-switch.mjs带正式样式四组合及>=4.5检查。具体失败更正、命令和已清理原始证据见专项记录。
