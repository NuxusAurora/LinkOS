# LinkOS 软总线核心

设备首页本机连接开关通过 `LinkRuntime.setConnectionEnabled` 保存独立的 `device-connection-enabled` 偏好，并由 `PairingController` 拒绝已关闭状态下的连接、绑定和切换。运行时立即关闭 Wi-Fi 与蓝牙监听、活动会话和组网通道。开启时按保存的传输偏好和前后台条件恢复监听。系统无线电开关和设备信任记录仍由原入口管理。修改后运行 PairingControllerTest 的 masterSwitch 回归，以及 Android ConnectionSwitchDeviceTest 的实际监听启停回归。

2026-12-03 改为用户手动发起连接。启动、回前台、网络重新可用、会话中断都不得向已绑定设备拨号。旧的自动轮询和设备退避已移除。新连接在送出凭据前仍可尝试已启用的通道。设备选择期间保留原会话，通过认证后再替换主会话。

2026-10-28 用户授权本应用手机/电脑自动选路与断线恢复；设计见 `docs/plans/SoftBus_Core.md`。这是复用现有可信会话的首版，不宣称OpenHarmony互通或业务无损迁移。

## 入口与边界

- `android/core/.../SoftBusCore.kt`：可注入单调时钟，按身份+地址记录30秒失败降序；候选去重，近期失败地址排后，其余Wi-Fi优先。全部候选失败仍可尝试，不把健康记录当信任。
- `PairingController.kt` 管理手动连接、认证和取消。网络通知仅更新地址质量。MeshLinks 仅为显式选择或刚验证的设备建立组网链路。组内端点等待反向路由公告后建立，成员离开只清理其会话。
- `android/app/.../pairing/AutomaticConnection.kt`：网络可达/丢失/IP属性变化提交同一提示，系统适配不决定路由。不改变权限、无线电或启动系统配对。
- Windows 复用 `session.rs` Wi-Fi/RFCOMM listener、相同认证/业务 Hub 与有界替换清理；首版不更改线上帧或Rust实现，不需要新消息协商。协议 `pairing-v1.json/routing` 记录本地恢复策略，其余原向量和解析保留。
- 应用生命周期停止/显式断开/解绑取消原连接工作；后台延时由现有协程作用域拥有。已连接会话不探速、不主动抢占；身份/协议/存储/未知错误、发凭据后不确定状态继续停止该设备恢复。文件/消息/控制均不自动重放，业务扩展继续处理原断开通知。

## 更新步骤及验证

策略变动先更新SoftBusCoreTest与控制器软总线回归；测试注入调度器单调时间，不以墙钟模拟退避。保持 `now` 为PairingController最后一个参数，原调用者尾随lambda仍是协议秒时钟。读直接调用方/自动循环/代次取消，检查网络提示不清安全阻止、两实例状态隔离及设备遗忘。

先FIFO：`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`；官方API36/emulator-5580运行SoftBusDeviceTest及原PinnedTrustDeviceTest、TransportFailureDeviceTest、TrustMigrationDeviceTest。SoftBusDeviceTest只验证原生协程调度和取消，不冒充蓝牙或实际在线设备。真实热点换网/桌面重启/RFCOMM/OEM后台及真实业务重新可用登记唯一真机清单。

当前结果以 `docs/verification/SoftBus_Core_2026-10-28.md` 为准；未执行项不能标记通过。文件续传、消息去重重发、多路并发、无损链路切换均未实现。

### 混合链路中继

剪贴板和通知是首批中继业务。端点用本地可信设备公钥验证对方的临时 P-256 密钥，之后使用两把方向独立的 AES-GCM 会话密钥。Android 的 MeshControlSession 在握手、发送和接收阶段核对本地绑定，并复用 ClipboardProtocol 与 NotificationProtocol 解析文本控制帧。MeshForwarder 只依赖路径、密文及已认证邻居。授权与系统副作用仍由已有业务控制器负责。

双端握手、派生、帧长度和互操作向量集中在 protocol/mesh-crypto-v1.json。Android 入口是 MeshCrypto.kt、MeshControlSession.kt、MeshForwarder.kt，Windows 对应的 mesh_crypto.rs 与 mesh_endpoint.rs 进入实际会话。运行 Android :core:test 和 Windows cargo test --bin linkos。#1470 Windows 293 通过、31 忽略。#1471 Android 221 通过，其中四节点内存链路验证了双向业务帧、端点信任撤销和业务类型隔离。

Android MeshLinks 从 PairingController 的可信快照启动独立中继连接，复用 TLS 和签名校验，最多维护八个不同邻居。Wi-Fi 用协商标头，RFCOMM 用 ALPN，专用会话用 mesh_resume。撤销、停用或通道切换从中继删除受影响邻居。Windows session.rs 在签名及信任检查后交给 mesh_relay.rs，原业务 Hub 不持有中继连接。转发保持密文，只在解析固定头、限跳、去重和选择邻居时读取元数据。收到本机为目标的帧交给端点，引导签名协商并校验加密的会话就绪证明。

#1475 Windows 294 通过、31 忽略，实际 TLS/WebSocket 测到两条可信链路并行、未绑定拒绝、加密聊天帧转发、重复丢弃和撤销关闭。Android 首测撤销后客户端未及时收到连接结束，改由 AndroidPeerListener 的 IO 写线程发送 WebSocket 关闭帧。#1476 API36 emulator-5580 四项通过，含 Android 三个 Keystore 身份、两个真实回环 WSS、去重、撤销关链、统一二维码和蓝牙兼容回归。APK 532bf8c18b02，仪器包 1636c04ec1e3。

边界检查通过中继链路与既有业务 Hub 相互独立，信任由会话所有者验证，传输层不直接调用系统剪贴板、通知或聊天。普通可信设备连接在直连不可用时可回退到 MeshEndpoint 与 Windows mesh_endpoint 的端到端会话。Android 用受限 SessionRouter，Windows 复用剪贴板、通知和聊天 Hub，继续使用原开关及按设备授权。主动暂停、解除绑定或关闭通道会移除相应链路。中继端点用独立的握手、心跳和关闭记录。原直连身份或协议错误应停止设备连接。

#1479 API36 四个独立 Keystore 身份通过回环真实 WSS 形成中继。共享聊天分别送达两台并有独立回执，普通聊天、文本剪贴板和通知从现有业务入口传到对端。Android 核心 221 通过，仪器 6 通过，lint 和两 APK 通过。Windows Rust 294 通过、31 忽略，真实 TLS 覆盖密文转发以及业务、共享会话和回执。Windows 前端构建、单测、Edge 成员选择及送达状态夹具通过。Android APK 6925e27dbec2，仪器包 5fa79c23c039。实体蓝牙和 Wi-Fi 混合场景见唯一真机清单。

### 安卓多设备并行连接

PairingController 复用 TLS、二维码单次消费、签名与可信存储。已有常用会话或可信组网链路时，新增绑定完成后进入独立组网，保留原有连接。MainActivity 在系统扫码界面期间保留连接生命周期，结果或取消时释放。MeshLinks 持有最多八条不同邻居的链路，在撤销、通道关闭或连接结束时移除对应项。PairingState.onlineIds 只从真实认证链路和当前会话计算。

共享会话使用组网。文件、私聊、单设备剪贴板与通知及电脑协同由当前设备的业务会话处理。设备管理的“重新连接”使新邻居入网，“设为当前设备”选择单设备操作目标。全局暂停作用于整个本机网络。更新入口时用 AndroidMultiDeviceTest 检查扫码双方向、仅组网时出码、原会话连续收发、各台回执和单台掉线。实体混合射频见 RD-125。

## 全组网会话与剪贴板

MeshGroupRoutes / mesh_relay 仅在已认证邻居连接上交换短期可达身份，按指纹学习下一跳。组端点复用临时 ECDH、双方签名和方向独立的 AES-GCM 密钥；邻居离开时清除经其学习的路由，无持久绑定写入。MeshEndpoint、mesh_endpoint 的新组会话给聊天和剪贴板提供独立文本/有界二进制通道；私聊与外设沿用本机固定绑定校验。报文、分片、限额与版本见 protocol/mesh-crypto-v1.json 的 network_group_v2。回归覆盖 AndroidMultiDeviceTest 的星形非互绑叶节点和 Windows real_tls_pair_replay_resume_revoke_and_shutdown。设备类型取认证握手能力，首页优先在线电脑，聊天切换仅替换当前业务连接。

安卓 PairingState.connectedTransport 优先展示当前业务会话，再取直接邻居通道，最后取已认证共享端点的中继；临时消息不参与判断。groupOnline 仅将已有绑定投影至设备列表。Windows /v1/status 中 network_transport 取已认证邻居通道或多跳组端点，connected/transport 保留私聊业务能力，直连恢复自动优先。路由公告不会将设备标为已连接。检查 MeshBusinessDeviceTest、ConnectionSwitchDeviceTest、Rust real_tls_pair_replay_resume_revoke_and_shutdown 与 Windows connection-presentation.test.mjs。
