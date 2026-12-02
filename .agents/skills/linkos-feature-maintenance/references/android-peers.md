# Android 手机与平板互连

安卓通知协同现随0.2.22/code25发布服务器；版本/原签名/对应公告核验见docs/verification/Release_0.2.22_2026-10-24.md。未代装日常，RD-100仍待用户集中真机测试，原互连总体回执不外推为通知送达或OEM通过。

用户于2026-10-24确认可信绑定、聊天、文件/图片/视频互传及共享剪贴板。设计/解耦约定：`docs/plans/Android_Peers.md`；契约：`protocol/pairing-v1.json`的android_peer；当前阶段以交接和唯一真机清单为准。

## Android 蓝牙配对与重连（2026-11-28）

修正后的 `PairingClient.open` 先识别仅限二维码的蓝牙邀请标识，再对真实地址执行通用校验。正式入口的权限拒绝仪器用例与既有 TLS 字节流用例均需运行。添加设备可在本机蓝牙未就绪时显示二维码；连接仍依赖双端权限、系统配对和蓝牙通道。控制器在弹窗打开时轮换 120 秒单次令牌，监听丢失时更新令牌，关闭、离开页面或退后台撤销邀请。UI 只读取快照。Wi-Fi 邀请仍依赖有效的本机地址。

两端 LinkOS 均需包含支持版本。先在 Android 系统设置中配对两台设备，授权 LinkOS「附近设备」并开启蓝牙通道。一端在「添加设备」显示「蓝牙二维码」，另一端用「扫码绑定」。实体与测试结果见 HANDOFF 和唯一真机清单。

- `AndroidPeerBluetoothListener` 随 `LinkRuntime` 和蓝牙开关监听，仅接收已系统配对的 RFCOMM 对端。监听 UUID 由原身份指纹确定，QR 使用独立的临时 `bt://bonded/linkos-peer` 标识；`AndroidPeerBluetoothClient` 有界尝试系统已配对设备，拿到匹配的 TLS pin 后才交给 Controller。
- `AndroidPeerBluetoothSession` 用 `BluetoothTlsStream` 和已有帧编解码，使用专用 Android ALPN 和原身份根签发的内存 TLS 叶证书。系统观察到的蓝牙远端地址用于回连，可信库仅保存经 challenge/auth/ready 验证后的地址。两端无 Wi-Fi 时也无需交换 Wi-Fi 端点。已有 Wi-Fi 端点可与真实蓝牙回连地址共存。
- `PairingController` 仍是单一信任与业务会话所有者。关闭蓝牙、撤销权限或退出活动 owner 让蓝牙适配器关闭选定的 socket。停用邀请对应的通道会撤掉该二维码。Android 蓝牙会话和 Android Wi-Fi 会话使用相同的受限业务分派。
- 回归入口为 core `PeerPairingTest` 和 API36 `AndroidPeerBluetoothDeviceTest`。后者使用真实 Keystore/Room 与生产蓝牙 TLS/帧、以 TCP 回环代替 RFCOMM 字节流，覆盖错 pin、签名配对、实际保存地址、聊天、重连和双端解绑。真机还要覆盖关闭 Wi-Fi 后的系统配对、扫码、断开重连和权限/蓝牙关闭。

## 通知协同追加（2026-10-24）

用户反馈互连总体试用成功，下一批选择通知同步/原按钮/回复。设计`docs/plans/Android_Peer_Notifications.md`；维护同时查`notifications.md`新节。PeerWebSocket/PairingClient只在请求且回显X-LinkOS-Peer-Notifications:1时提供peerNotificationsV1。Android路由新增PeerNotificationSession，旧peer不注册实际发布源，不发送通知；原Windows路由不变。不可直接把所有外设路由向安卓开放。

RemoteNotifications独占对端内存100条及20个pending，按peer/随机epoch/id/revision校验；断连/off/撤回/清空丢弃内容和pending，unknown不重试，locked/disabled仅允许用户再次明确点击。原NotificationController保持本机权限/动作执行，在新协商Android模式下mode是总同意，NLS未授权仍可接收，NLS失效发送clear但mode保持总开关，旧Windows语义不变。来源端仍过滤敏感/本应用并重新检查原通知/权限/锁屏。

app RemoteNotificationAlerts只订阅快照，最多10条系统提醒/250ms合并泵，以完整epoch+id作为tag避免hash冲突。生成的本地显式PendingIntent经过不导出Receiver再调用core精确命令；本机解锁检查、源码原PendingIntent/RemoteInput都保留。不写通知正文到磁盘；新进程清掉自己旧tag。提醒权限只决定系统呈现，应用内列表独立可用；Activity和设备页只展示快照/用户动作。所有UI/系统动作字段均来自当前版本，不能恢复旧revision草稿。

测试入口：core RemoteNotificationsTest与原NotificationControllerTest/PeerWebSocketTest；app AndroidPeerNotificationDeviceTest用两个Keystore/Room、生产TLS和真实NLS、独立UID notificationFixture，再通过本机镜像PendingIntent/RemoteInput逆向TLS到原应用，验证无重复/旧回调/过滤/单应用关闭/断开及无效回复本地反馈。RemoteNotificationUiDeviceTest是纯呈现夹具，不插可信库；等待实际语义帧/编辑器关闭，按FIFO验证手机/平板/窄屏大字及实际截图，再清理本轮截图。旧AndroidPeerDeviceTest/NotificationDeviceTest继续回归。实现da65a87，#1093功能及#1097最终UI通过，实体RD-100待集中；准确证据/失败/限制见docs/verification/Android_Peer_Notifications_2026-10-24.md。

整合main的transfer-window时保留客户端请求/回显能力；安卓监听端本轮不回显该可选能力，双向沿兼容逐块模式，不能把一端开启窗口造成16帧突发与8帧有界队列冲突。通用连接/二维码错误/本机名称与无障碍连接动作使用“设备/对端”；电脑专属 5 位码仍明确电脑。

## 入口与归属

- core `PairingController`复用唯一可信库和选中会话；`PeerPairingTicket`持有短期二维码令牌及单调过期；incoming和主动连接共用receiveSession、解绑及名称同步。旧Room schema2表名不代表限制对端平台。`PeerSessionRouter`只按已协商能力选原桌面路由或安卓的聊天/文件/剪贴板路由。
- `PeerTlsCertificate.chain/identity`通过PhoneIdentity.sign生成短期IP SAN叶证书及pathLen0的原身份根；app `PhoneKey.tls`只在RAM生成P-256 TLS密钥，原Keystore别名/私钥/授权不变，仅签署证书，禁止导出或替换原身份。客户端验证两张证书、原根公钥pin、签名/有效期/用途/数值IP SAN；仍把原身份公钥交给Controller。Windows 蓝牙单自签证书与 Android 专用蓝牙双证书链各走对应 TLS 验证入口。接收端专用BCJSSE context/bctls1.86（与core BC族相同），不全局注册provider；保持TLS1.3/AES256，握手后再次核对实际协议/套件。不要用启用TLS1.2、取消hostname校验、扩展旧Keystore密钥摘要权限来绕过系统适配。客户端仅在能力回显后发送peer_endpoint。
- app `AndroidPeerListener`只负责Wi-Fi IPv4 TCP53317和UDP53318路由提示、TLS/WebSocket有界I/O；监听随LinkRuntime原前后台owner和Wi-Fi偏好启停，网络地址变化重建证书。正式不监听loopback；测试构造参数可指定两个loopback地址/独立身份，不是产品假在线设备。
- `PeerWebSocket`校验HTTP/协商和masked final帧；不提供通用HTTP、任意路径、媒体socket或分片功能。最多2个socket、20次TLS连接/分钟、15秒认证、8帧输出/8帧输入；EOF、超长、错误掩码、队列满及取消关闭原socket；writer在IO，不阻塞主线程。
- PairingScreen/PeerPairingDialog与MainActivity仅显示快照及发命令：添加设备→显示二维码；另一端扫码。二维码不进SavedState/Room/日志。安卓主机提供 Wi-Fi 与蓝牙二维码；5 位码仍用于电脑。
- 新链接的peer_endpoint只能指向观察到的TCP源IPv4；只有签名/票据或原可信公钥验证后才写入。UDP只提供路由提示。两端同时连接按低fingerprint作为发起方选路；一个已有无关设备不会被入站替换。暂停/新选择/关通道的generation变化阻止迟到认证。
- 继续复用AndroidFileAccess/MediaStore目的地、原接收开关与AndroidClipboard焦点/锁屏限制。Android接收路由不启用通知、外设、投屏、声音或远控；主设备页在安卓会话隐藏电脑协同/通知入口。应用设置保留本机原偏好。

## 更新与验证

先改契约/协商与两端兼容，再改监听与组合层；不要把accept写进UI或绕过PairingController写Room。变更取消/选路须核对feature-isolation指导。新业务只注册明确协议路由，禁止恢复安卓通配分派到外设。

按共用FIFO，在所属worktree执行core:test、assembleDebug、assembleDebugAndroidTest、lintDebug；API36明确目标运行pairing.AndroidPeerDeviceTest、ui.PeerPairingUiDeviceTest及PinnedTrustDeviceTest、原ClipboardDeviceTest native单项。AndroidPeerDeviceTest用两个临时Keystore别名/独立内存Room和生产TLS双角色、真实MediaStore，验证双向聊天、普通大文件/图片/视频、剪贴板协议、错pin、断开重连、双方解绑；临时身份和输出finally清理。需预先提供私有files/album-test.mp4有效短视频夹具，不将包或凭据提交。

核心反例：PeerPairingTest/PeerWebSocketTest及原PairingControllerTest、TransferControllerTest、ClipboardControllerTest；身份链须拒绝错pin、伪造叶、伪造根、过期、缺根、多证书和倒序。构建依赖新增bctls-jdk18on1.86/bcutil1.86，首次联网解析后可离线复现；仅排除Android不用的重复OSGi manifest。UI仪器需在真实添加页生成并从实际截图解码QR；窄屏/平板横屏/大字/深浅色的截图只作临时视觉证据，交付后清理。

BCJSSE适配必须向SSLContext.init显式传入Android平台SecureRandom（null会查找不存在的DEFAULT算法），KeyManager只接受EC或EC/secp256r1；保留并合并重复LICENSE.md。OkHttp发送撤销回执后必须有界flush再关闭，避免硬取消丢失ACK；native覆盖两端发起解绑及监听重建/换RAM密钥后原pin重连。二维码编码必须显式UTF-8，实际截图解码须与原邀请全文一致，断言不得输出令牌。官方AVD若Wi-Fi关闭先记录并临时开启，结束恢复原值；系统ANR或更新弹窗阻挡时记录并关闭后同源复验。

incoming认证Job由Controller登记；解绑先取消并join迟到可信库写入，再删除信任，防止撤销后复活。claim前完成快照读取，claim后至会话发布不挂起。自动拨号保留pending incoming并用已认证同peer身份及稳定fingerprint仲裁；显式暂停/取消/关闭owner仍取消pending。对应非可取消存储及双向拨号竞态有core反例。

真机集中验收：小米手机/vivo平板两端都装新APK，同Wi-Fi互换显示/扫码角色，绑定、双向聊天/文件/相册媒体/剪贴板开关、锁屏/后台/网络恢复/解绑。AP隔离与OEM权限不以loopback测试代替；本轮不声称可绕过系统剪贴板限制。

系统分享可将本机文字、链接、单件或多件文件送到已绑定的 Android 设备。入口及批次维护见[设备直发](direct-share.md)，收件沿用本节的可信会话和 AndroidFileAccess。

## Android Wi-Fi 五位码

PairingController 在 Wi-Fi 二维码邀请生成时同时签发随机五位码，关闭时一并撤销。PeerCodeDiscovery 在原 UDP 53318 监听内处理有界 SPAKE2 消息，复用 PairingKeyProtocol 双向证明与加密邀请，一票五次启动。PairingKeyClient 完成查找后走原 TLS pin、签名、Room 信任与单次令牌流程。蓝牙二维码和 Windows 数字码仍走原入口。API36 AndroidPeerDeviceTest 在两个独立身份间用五位码配对，再验证双向数据、重连和撤销。

### 统一配对二维码
手机的「显示二维码」按当前通道创建一次性邀请。Wi-Fi 可用且蓝牙开启时，LAN 为 endpoint，alternate_endpoint 为 Android 蓝牙邀请标记。PairingProbe 并发打开两条启用的链路并核对设备指纹，凭据只提交给选定链路。PeerPairingTicket 固定票据可接受的传输方式，蓝牙邀请标记不得写入可信地址。在 PairingControllerTest 复测取消、身份错误、慢 Wi-Fi 和重连；API36 PeerPairingUiDeviceTest 从屏幕图像解码。#1467 通过，实体双无线并发待集中验收。
