# 固定编号发现与自定义名称

## 双端改名自动同步（2026-10-19）

用户授权本机改名自动更新另一端。第一阶段#580及限定解耦通过；Rust136/core112/双APK/lint/Windows构建、API36真实TLS/ALPN/双向在线与离线恢复通过。实现、失败修正、版本摘要与实体限制集中[本轮记录](../../../../docs/verification/Device_Name_Sync_2026-10-19.md)，不能按旧自定义名称证据替代本轮实测。

- 纯协议入口：`PairingProtocol.encodeName/parseName/isName`、Rust `session_protocol::name_message/parse_name`；契约`protocol/pairing-v1.json`的name_sync及共享向量、`bluetooth-session-v1.json`可选ALPN。名称1–64 UTF-8字节、非空白且无控制字符，严格版本/类型/重复及未知字段；身份与签名转录保持原样。
- Wi-Fi能力通过固定身份TLS升级的`X-LinkOS-Name-Sync: 1`请求/回显；蓝牙通过原固定身份TLS的可选`linkos-name-sync-v1` ALPN。Android最低API31可使用API29起的SSLParameters/SSLEngine ALPN；媒体路径不协商名称。未协商不发送新帧，不扩展旧auth/ready字段；旧端降级行为和实体蓝牙限制须明确。
- Windows `SessionService::set_name`原子保存后更新Shared持有的watch；QR调用同入口。会话ready后发送当前名称，writer用原有有界写入时限处理watch变化，不重挂业务。reader仅由当前session定位原可信设备，复制原记录只改名称，TrustStore失败沿用全会话fault关闭。名称是低频可信元数据，保留原信任写入与撤销的同锁串行边界。
- Android `LinkRuntime.setDeviceName`用Mutex顺序commit，成功后更新Flow并调用`PairingController.ownNameChanged`；控制器只在ready且已协商连接发送，握手期间/离线改名由ready后的补发覆盖。接收路径校验当前代数/socket、调用原store.rename后刷新只读快照；SessionExtension.renamed经原路由器通知Transfer/Peripheral更新名称，不重启传输/采集。UI和系统适配器不写控制器内部状态。
- 名称由对端本机设置权威发布，原手机端“仅更改本机显示名称”的别名在下一次同步时会被替换；不把本地别名变更解释为远程改电脑系统名称。Room schema、身份、公钥、权限和网络选路不变。
- 复跑先FIFO：标准core/双APK/lint、Rust全回归和双端构建；`PairingControllerTest`名称/拒绝路径，Rust`session_name_tests`共享向量、双向在线/离线、持久化/会话/权限保持及ALPN新旧端组合；官方API36运行`DeviceNameSyncDeviceTest`配合ignored `android_name_sync_host`，再跑`PairingKeyDeviceTest`/原`DeviceNameDeviceTest`。宿主用LINKOS_BRIDGE_OUTPUT隔离，动态WSS/原始TLS端口；将bridge-name.json送入测试app私有files，所有ADB显式`-s emulator-5580`。真实Android蓝牙TLS适配器在TCP桥上测试不等于实体RFCOMM通过。

下文自定义名称仅下次认证同步、电脑名称保留旧本地名等描述为历史行为；新版本以本节与实际源码为准。

2026-10-13真机复测：#265同签名部署0f0e2289 APK，#266 Huawei后台STA/AP/VPN并存、原绑定两轮Wi-Fi/热点往返及双向消息子范围通过；原身份/信任与电脑通道恢复保持。计时、WPS端口冲突/用户授权、夹具失败与清理集中[证据](../../../../docs/verification/Background_Network_Retest_2026-10-13.md)。当前完整状态仍由RD-045/046维护，短时恢复不等于即时无感或长时/OEM/投屏通过；下文为历史各轮状态。

实现前边界及顺序见[设计](../../../../docs/plans/Trusted_Device_Discovery.md)。实现7b915ca，最终第一阶段#234及范围限定解耦复查通过；准确命令、摘要、失败/恢复与限制见[证据](../../../../docs/verification/Trusted_Device_Discovery_2026-10-12.md)。#239–240完整发行包已覆盖普通EXE/Huawei；#240测试被Esc中断，#241–243核对不同历史公钥、跨网络生产SPKI稳定。#244实际UI移除未连接旧c530记录，保留e1有效记录；冷启Room/页面1条、原蓝牙认证及电脑原信任权限保持通过，无源码修补。准确部署、辅助失败/修正及范围限制见[后续记录](../../../../docs/verification/Trusted_Discovery_Deploy_2026-10-12.md)，RD-045完整Wi-Fi/热点/业务及显示矩阵保持未完成范围。

- 固定server_id仍为SPKI SHA256；trusted-discovery-v1.json是UDP53318公开路由查询，不构成信任。Rust trusted_discovery.rs严格请求解析，Kotlin TrustedDiscoveryProtocol.kt严格回复/来源地址解析，共享向量覆盖非法版本、重复/未知字段、错误nonce/ID/端口。
- Android TrustedDiscoveryRoutes.kt负责物理出口选择（WIFI且非VPN Network及并存热点IPv4），TrustedDeviceClient.kt负责各出口UDP socket、1200ms总查询及完成/取消关闭；STA绑定物理Network，AP只绑定自身IPv4，不绑定蜂窝或VPN。PairingController既有resolver注入与认证/可信保存边界保持，详见本轮修复证据。
- Windows session.rs生产TCP绑定any，在accept处核对当前physical LAN及对应SAN，动态证书仍使用原DPAPI私钥；同一监听旧会话独立。UDP按当前物理网卡子网检查并保持原100ms限速/取消等待。loopback测试隔离不改变，AVD测试实例额外SAN10.0.2.2仅供模拟器宿主别名。
- device_name.rs原子保存电脑device-name.txt，二维码使用用户输入；set_device_name不改身份/信任并使旧QR失效。LinkRuntime手机名称保存在原linkos-chat preferences、commit成功后更新Flow，下次连接进入已签名auth。手机详情显示已保存名称；已认证对端提供更名后刷新，未认证广播不改名称。
- 不扩大到互联网中继/蓝牙媒体/远控。防火墙、热点客户端隔离、OEM路由及换网仍需真机。网络通信仍使用IP；IP不是身份依据。
- 重复记录诊断先比较原保存ID/公钥与生产TLS SPKI，区分相同身份多地址与不同历史身份；Room主键为deviceId、PairingScreen同样按ID列出。即使名称相同，不同公钥也不能按IP/名称自动授信合并。按授权处理旧项时先备份，产品详情核对可见身份及未连接状态再本机解除；保留当前有效记录和电脑原手机权限，不因通用离线删除提示撤销有效绑定。比较保留记录稳定字段、冷启原认证与实际单设备页面，不能要求有意删项后全列表摘要不变。
- 维护先改契约及双端向量测试，再改网络适配/选路；保持设备ID、公钥、代数取消、暂停/双关闭和信任故障拒绝。名称保持1–64UTF-8字节/无控制字符约束，不改Room schema。
- 按FIFO运行RUNBOOK中的标准npm/cargo/Gradle回归、PairingKeyDeviceTest实际平台UDP→原绑定WSS恢复及DeviceNameDeviceTest界面；证据根commands/check.ps1是本轮辅助脚本。core84/前端15/Rust5+73、API36 B平台桥1+宿主1和界面/系统7通过；原生1062×790长中文/空错误/保存重开已预览，窄窗、可信详情名称UI、DPI/IME及真实网络分开列为待测。无候选/异常/超时必须退出busy后允许下一轮，不能使未开启缓存路径的原蓝牙绑定一直忙碌。

2026-10-12后续#253通过新本机API观察前台Wi-Fi/热点认证及消息，两端记录各1条；用户开启后台、Home+ChatService运行后切热点超过110秒未恢复，完整网络范围failed。STA/热点并存的发现接口选择是待验证缺口，尚非已确证唯一根因；后续修复需保留TLS/pin/签名/暂停/撤销及生命周期边界。准确部署、计时/异常/清理见[本轮记录](../../../../docs/verification/Desktop_Local_API_2026-10-12.md)，实时状态只维护RD-045/046。

2026-10-12后续#255/256已捕获实际WIFI|VPN/tun0误选，修复与第一阶段#261证据见[后台恢复记录](../../../../docs/verification/Seamless_Network_Recovery_2026-10-12.md)。更新出口选择须同时保留并存STA/AP、排除VPN/蜂窝，验证多socket取消/单路失败/严格nonce和身份；真实后台热点仍按RD-045/046另验。

手机设备详情的标题只读显示可信设备当前名称。主业务会话继续交换已协商的 device_name，旧客户端缺少权威新名时保留已存名称。仅组网直连也会在身份认证后更新：Android 入站采用已签名的 mesh_resume.name，出站采用已认证直连邻居自己发出的单跳组网公告；转发公告、发现广播和二维码不覆盖已绑定名称。Windows 在验签、信任匹配及登记中继会话后记录 mesh_resume.name。复测 API36 AndroidPeerBluetoothDeviceTest（含双端蓝牙重连和组网的列表与 Room 名称）、ConnectionSwitchDeviceTest，以及 Windows real_tls_pair_replay_resume_revoke_and_shutdown。
