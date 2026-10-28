2026-10-28软总线首版覆盖下文固定5秒/总是Wi-Fi优先的旧策略：见[软总线维护](softbus-core.md)。近期失败地址30秒降序、每设备5/10/20/30秒退避、网络提示提前重试；安全阻止和已连会话保持。

# Wi-Fi / 蓝牙双通道维护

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
- 手机连接行布局：`ConnectionTransportRow` 供首页和设备管理复用，左侧重新连接/正在连接（已连时为状态），右侧 `ConnectionTransportPicker` Wi-Fi/蓝牙；同一Row、不换行，按钮统一48dp高，左侧弹性宽度、短标签单行，busy禁用。首页/管理保留各自原重连可用条件，通道选择仍只看认证快照。布局修改须检查320dp/1.3倍字体、正常/连接中/已连与深浅色；定向入口 `ConnectionSwitchDeviceTest`，准确证据见 `docs/verification/Connection_Inline_2026-10-23.md`。
- 手机 `PhoneLayout.kt::ConnectionTransportPicker` 同时供 DeviceHome 与 PairingScreen 使用；MainActivity 负责系统蓝牙选择/权限，LinkRuntime.switchTransport 持久化成功接受的选择，PairingController.switchTransport 独占策略和会话交接。选择 Wi-Fi/蓝牙是排他通道偏好，原设置页仍可恢复双开自动选路。busy 时禁用操作；缺蓝牙地址在系统已配对列表选择，取消/缺权限不先断开。目标不可用时保留信任、显示原控制器错误，不能悄悄换回另一通道。
- Windows `pairing.ts` 连接状态旁提供 Wi-Fi/蓝牙按钮；Tauri select_transport 与 PUT /v1/connection/transport 共用 desktop_control.select_transport，在 Sessions 锁内先启动目标 listener，成功后持久化排他偏好、停止另一路。目标启动失败保留旧 listener 和原偏好；保存失败时旧 listener 保持，新 listener 可能已开启，以快照为准。这是本电脑全局通道操作，手机必须允许目标通道且已有地址/权限/系统配对；并非给手机下发任意控制。运行/实际连接始终以只读快照为准，不提前显示切换成功。
- 沿用认证、generation、旧 extension 断开、传输/投屏等业务停止和不自动重放约束。没有协议线上新消息、信任迁移或免系统确认。桌面 API 复用 loopback/DPAPI/严格字段/实例限制，脚本 desktop-api.py 已列入路径。
- 解耦约定：UI 只发类型化命令；Android core 不依赖系统/Compose，app 只组合权限与持久化；Windows 选路留在 desktop_control，不在前端串行拼 stop/start，也不复制 SessionService 清理。直接调用链的失败/取消/忙碌及重复选路由定向回归核验。阶段结果集中 docs/verification/Connection_Switch_2026-10-23.md；真实蓝牙/双端/OEM待用户集中真机验收。

最终实现c03621d，#978/#980及#977有效子范围第一阶段/限定解耦通过；RD-094实体待集中。桌面新按钮的phone-shell.css限定规则保持深浅/hover及aria-pressed文字对比度；scripts/check-connection-switch.mjs带正式样式四组合及>=4.5检查。具体失败更正、命令和已清理原始证据见专项记录。
