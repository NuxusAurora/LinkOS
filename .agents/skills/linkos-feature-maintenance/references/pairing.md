# 绑定与安全会话更新指导

2026-12-03 起按[手动连接规则](softbus-core.md)维护：未验证成功的设备切换要保留当前主会话，取消配对邀请只取消对应的新绑定。协议说明见 `pairing-v1.json/routing`。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

2026-10-07 会话所有权、慢操作/锁、合法拥塞与可选配置故障隔离更新见 [专项维护指导](feature-isolation.md)。本功能修改需核对其中对应入口、取消约束和回归；当前证据以 Feature_Isolation_2026-10-07 验证文档为准。

2026-09-29 新增 5 位数字密码作为扫码同级入口；共享票据、SPAKE2、UDP/RFCOMM 见 [密码绑定指导](pairing-key.md)。下文历史仅 QR 的入口说明以此补充为准；原 TLS、签名、持久化与可信边界保持。

2026-09-28 自动连接与精简更新优先于下文旧手动连接入口：见 [自动连接指导](automatic-connection.md)。Windows启动恢复通道偏好；Android运行期间对临时不可达串行重试，内部单轮换路规则保持。


2026-09-28 共存 listener、双地址 QR/Room 2、开关及选路见 [双通道指导](transports.md)，优先于本文历史单 endpoint/单 listener 描述。固定身份、签名及单次令牌约束继续保留。

适用于 Sprint 2；先读 `docs/plans/Sprint_2.md`、`protocol/pairing-v1.json` 和最近的 `docs/verification/Sprint_2_2026-09-28.md`。本文件路径相对仓库根目录。下面分别登记可独立修改的功能，不能仅凭源码存在声称已验收。

## 配对协议与共享向量

- 入口：`windows/src-tauri/src/session_protocol.rs`、`android/core/src/main/kotlin/dev/linkos/core/PairingProtocol.kt`；契约 `protocol/pairing-v1.json`。
- 身份：P-256 DER SubjectPublicKeyInfo 的 SHA-256 小写十六进制；Base64 必须标准、带填充。签名为 SHA256withECDSA / ASN.1 DER，不是 P1363。转录以 `LinkOS/auth/v1` 开头，字段按契约排列并保留末尾 LF；名称先 UTF-8 再 Base64。
- QR 是平面 JSON：v、name、server_id、endpoint、token、expires。地址接受 WSS/IPv4 或 bluetooth-session-v1 的 bt://大写单播 MAC/linkos；拒绝重复/未知字段、其他 scheme、域名、用户信息、查询串和非 `/linkos` 路径。有效期 120 秒；电脑还使用单调时钟约束 TTL，系统时间回拨不能延长服务端票据。
- 修改顺序：先更改契约和版本策略，再同时改两端编解码/校验/测试。不要单边改变 Base64、签名格式、字段顺序、时间单位或端口。新增算法必须显式版本化，不能自动降级。
- `scripts/generate-pairing-vectors.mjs` 会重写契约与随机公开测试向量，临时私钥不落盘；仅在有意更新向量时执行。普通验证运行两端 check。保留中文转录、签名篡改、mode/token/server_id 变更和挑战重放的反例。

## 电脑身份与 TLS 证书

2026-10-20正式启动上下文与实际目录校验见[桌面运行时](desktop-runtime.md)：逻辑AppData可能被包运行时重定向到独立密钥；必须在读取身份前规范化当前用户桌面上下文、校验物理目录并持有profile锁。测试实例不共享正式身份，历史不同公钥不按名称/IP合并。

- 入口：`windows/src-tauri/src/identity.rs`；由 Tauri 组合层传入应用本地数据目录。`identity.dpapi` 使用当前 Windows 用户 DPAPI；不得改成明文 PEM/JSON 或跨用户无保护密钥。
- 每次开启服务用原私钥生成带所选 IPv4 SAN 的自签证书；IP/证书可变，SPKI 身份不可静默变化。身份文件损坏，或已有信任文件但私钥缺失时失败关闭。
- `TLS_AES_256_GCM_SHA384`、TLS 1.3 在服务端配置层固定；不能为兼容设备而关闭验证或退到明文/TLS 1.2。
- 更新 DPAPI/证书库时验证同一用户重载身份一致、损坏文件拒绝、IP SAN 拒绝错误地址、TLS 1.2 握手失败。私钥格式迁移需先校验旧格式与持钥能力，原子写入新格式，保留可恢复旧文件；禁止自动删信任来“修好”启动。

## 可信记录与迁移

- Windows：`trust.rs`；`trusted_devices.json` version=1，最多 64 条，公开公钥与 ID 必须一致，不允许重复身份。本次用户授权可信设备默认自动接收：兼容空 permissions（自动）、仅 files_auto_receive 或仅 files_require_confirmation；其他/重复权限拒绝，resume 保留，解绑删除。旧版本不认识新关闭标记，勿用旧版本读取新数据。写 `.pending`、fsync，再通过 MoveFileExW 原子替换。修改时保持先写盘成功再发布内存快照。
- Android：`pairing/TrustDatabase.kt`；`linkos-trust.db` 的 Room schema 位于 `android/app/schemas/`。`PreserveTrustOnCorruption` 禁止 SQLite 默认删除损坏库；不要移除该 factory，也不要启用 destructive migration。
- Android `pairing/PhoneKey.kt`：正式 Keystore alias `linkos.identity.v1`。私钥不导出；已有可信记录时缺失 alias 必须报错。改变 alias 视为身份迁移，必须设计显式重新绑定流程。
- Android `res/xml/data_extraction_rules.xml` 排除数据库与设置的备份/设备迁移，避免恢复公开信任记录却没有对应 Keystore 私钥。增加其他存储域时同步检查备份策略。
- Schema 更新：增加 Room 版本与显式 Migration，提交导出 schema；测试升级前后 identity、公钥、endpoint 和 last_seen 一致，损坏迁移保持失败状态。Windows file version 同样不能当未知格式为“空列表”。
- 测试：Rust `corrupt_store_does_not_become_empty`、token/store 测试；Kotlin Controller 的损坏身份/写入失败测试；真机 `PairingDeviceTest` 验证 Room 关闭重开与 Keystore alias 重读。

## Windows 会话、二维码与撤销

- 入口：`session.rs` 的 `SessionService` / `Shared`；Tauri `main.rs` 只暴露 session_status、start_session、stop_session、pairing_qr、revoke_device 命令。
- `SessionService` 拥有 Wi-Fi 或 RFCOMM listener 与取消句柄；`Shared` 同一锁内消费令牌、保存信任和登记会话。认证前 15 秒、最多 16 个连接、全局 10 次/秒接入、认证/控制文本 4 KiB、45 秒空闲。二进制上限 65576 字节；认证后先 attach 文件/聊天，再发 ready，避免客户端立即发送的竞态。逐条校验会话，撤销先关闭文件保存许可与聊天。停止时取消并等待全部连接任务；蓝牙细节见 chat-bluetooth.md。
- 每个连接独立随机 challenge，签名验证先于信任写入；TLS CertificateVerify 提供电脑持钥证明。生成新 QR 使旧 token 失效，成功消费/解绑/停止同样清除。令牌只在 QR 图片显示，不进入日志。
- 撤销清除该设备所有 session_id，再落盘并广播状态变化；旧 session_id 即使遇到同一公钥重新绑定也不能恢复。处理撤销消息时再次检查 session_id，避免等待期间发生撤销/重绑的竞态。
- 存储写失败后 fault 拒绝所有认证，并唤醒已有连接关闭。扩展业务时，每条消息仍需检查会话、设备授权与撤销代数，不能把握手成功永久缓存为业务权限。
- `session_tests.rs` 含真实 loopback TLS/WebSocket：TLS 降级、错误 SAN、pair/resume、旧挑战、票据复用、撤销及停止。新增 listener/握手行为优先扩展此测试；硬件不参与这些断言。

## Android 连接状态与取消

- 入口：core `PairingController.kt`。接口 `ComputerStore`、`PhoneIdentity`、`PairingTransport`/`SecureConnection` 可替换；加密调度器和时钟可注入。测试使用同一个 TestCoroutineScheduler，不能让虚拟超时与真实 IO 调度混跑。
- 接收到匹配 server_id 的 ready 后才保存可信记录；保存成功才公开 connectedId。UI 消费只读 StateFlow，发现控制器不管理会话。
- `disconnect()` 先提升 generation，再取消任务、关闭连接；旧任务 finally 不得清空新连接。超时单独映射为明确提示，不能当作用户取消后留下“验证中”。
- LinkApplication/LinkRuntime 拥有资源，PairingViewModel 借用，不在 onCleared 断连/关库。MainActivity 普通 onStop 断开，选择器期间或已启用 ChatService 则保留；ScanContract 不添加 exported QR 注入入口。重连使用已保存公钥，更新 IP/蓝牙地址不改变身份。SessionExtension 可选通用生命周期与 removed 通知；配对不导入具体业务，持久化成功后 connected，旧 finally 不可影响新会话，移除可信记录后通知聊天清除该设备内存历史。
- 本机移除立即停止该会话。在线先尝试已认证 revoke/ack；超时或离线仍可本机删除，但提示电脑端仍需移除。后台 owner 和服务清理见 chat-bluetooth.md，前后台交接测试待后续联测。
- 测试入口：`PairingControllerTest.kt`；覆盖 ready 前不落盘、错误身份不发凭据、写盘失败不在线、超时结束 busy、断开释放与损坏记录关闭。

## Android 固定身份 TLS 适配

- 入口：`pairing/PairingClient.kt`。保留 OkHttp 默认 hostname verifier；PinnedTrust 验证精确 SPKI、自签名和有效期。禁止 TrustAll、空 checkServerTrusted 或 always-true hostname verifier。
- Android/OkHttp 通过反射使用三参数 `checkServerTrusted(chain, authType, host)` 清理证书链。本机实际发现：缺少此方法时，TLS 建连后 `peerCertificates` 为空，导致配对失败。保留 `@Keep` 与该验证入口，执行真实 Android 测试；仅 JVM 测试不覆盖此行为。
- Conscrypt 的无主机名蓝牙 SSLEngine 会向同一反射入口传 null host，Kotlin 参数必须可空。仅 `BluetoothClient` 注入的空 expectedHost 可将 null 规范为 ""；Wi-Fi expectedHost 保持精确 IPv4，不允许 null/空/其他地址。三参数入口仍调用完整二参数证书校验：精确 SPKI、自签名、有效期、密钥类型不变。`PinnedTrustDeviceTest` 通过反射覆盖 null host 和 Wi-Fi 地址拒绝；本轮先 2 failures，修复后真机 OK (2 tests)，有效证书实际蓝牙握手与双向消息/文件另经验证。不能用接受空 host 代替证书验证。
- 禁止重定向和隐式重试，握手后再次核对 TLS 1.3/AES-256 与 serverPublicKey。取消必须关闭 websocket、Channel、连接池和专属 executor。
- 当前应用层拒绝超过 4 KiB 的文本和超过 65576 字节的二进制完整消息，缓冲 Channel 上限 8；文件使用二进制小块与逐块 ACK。OkHttp 在回调前会重组帧，因此这不是恶意已固定身份服务端的严格流式内存上限；后续加固需要网络层消息上限，不得误报当前恶意输入峰值内存已受限。
- TLS 平台或 OkHttp 升级需重跑 `scripts/sprint2-device-test.ps1`；检查错误 pin、证书 SAN、Keystore 签名与 Room 恢复，不以构建代替互通。
- 此反射适配入口变化时，另外运行 `scripts/dev.ps1 android-test-build`、安装生成的 app/debug 与 androidTest/debug APK，再执行 `adb shell am instrument -w -e class dev.linkos.app.pairing.PinnedTrustDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`，要求 OK (2 tests)。测试使用空证书链验证地址分支仍进入证书拒绝，不读取或修改正式身份/信任；完整 WSS 回归用上述 Sprint 2 脚本。
- 本轮 null host 修复后 Sprint 2 真机 WSS 设备桥 OK (1 test)、Windows host 1 passed，固定身份、错误 pin、Keystore/Room、重连与撤销通过；收尾正式客户端沿用绑定 Wi-Fi/TLS 1.3 重连与双向消息也通过。产物版本、并发 UI 更新及证据界限见 `docs/verification/Chat_Bluetooth_2026-09-28.md`。

## 两端界面

- Windows `windows/src/pairing.ts` 只渲染快照并发命令；二维码来自 Rust 本地生成 SVG，通过图片 data URL 展示；设备名称用 textContent 防注入。`style.css` 管布局与最小操作尺寸。
- Android `ui/PairingScreen.kt` 只传递扫码/连接/更新地址/解绑意图。FlowRow 支持放大字体的操作换行；标题使用语义样式，状态不只靠颜色。
- 每次刷新不能重置 QR 截止时间。过期、被消费、服务停止或状态读取失败要清除 QR。设备卡片明确区分已绑定与已连接，不能补入模拟在线设备。
- 修改后分别查看桌面窄窗口、二维码完整静区、长名称，以及手机横竖屏/大字体、空列表、失败、连接和解绑状态。HIG/WidgetKit/ActivityKit 仅采用适用原则，不引入 Apple API 或改变 Compose/Tauri 技术栈。

## 设备桥测试工具

- `scripts/dev.ps1 android-test-build` 构建 Android instrumentation APK；`device-host` 只运行 `#[ignore]` 的 Rust 测试主机，使用 artifacts 下独立身份，不是生产入口。
- `scripts/sprint2-device-test.ps1` 检查 ADB、构建/安装两个 APK、添加仅 53317 的 USB reverse、启动隐藏测试主机、转交短时测试 QR、执行测试、finally 移除 reverse/QR。它不会重启 ADB 或操作用户正式信任库。生成证据在 `artifacts/sprint2-device/`，不提交。
- Android 测试使用独立临时 alias 和数据库，并在 finally 清理。修改脚本时保留输出检查：`am instrument` 即使命令退出成功也可能报告测试失败，必须匹配 `OK (1 test)`。
- USB reverse 通过只证明手机系统栈与 Rust 服务实际互通，不证明 Wi-Fi 路由、Windows 防火墙或相机扫码；这些单独记入验收。


2026-10-12固定身份换网发现与自定义名称见[可信设备指导](trusted-device-discovery.md)。实现7b915ca/#234第一阶段通过，发现只提供候选，原pin/SAN/签名/ready与持久化继续决定连接；RD-045待真机。手机详情只读显示可信对端名称，仅从已认证会话刷新。

首页右上扫码入口用 PhoneAction.ScanPairing 直接启动已注册的配对 CaptureActivity，数字码与出示码保留在设备管理添加入口。DeviceManagement 使用 DeviceListShape 的连续曲率列表。详情区和离线重新连接按钮并列，忙时重连单独禁用。DeviceDisconnectTimes 只保存实际观察到的在线转离线时间，未知断开时间仅显示已断开。API36 用 PeerPairingUiDeviceTest 和 ConnectionSwitchDeviceTest 复验直达扫码、热区和重连状态；设备列表的两张浅深色截图从应用私有目录读取。

设备详情只读显示对端名。新版以已认证主会话或组网直接邻居提供的名称更新可信记录，见[名称同步](trusted-device-discovery.md)。
