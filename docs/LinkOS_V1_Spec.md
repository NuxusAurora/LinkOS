# Project LinkOS · V1 开发规格

审查日期：2026-09-28。目标：Android 手机与 Windows 电脑在本地网络协作，无账号、无云依赖。
2026-09-28 用户授权 Sprint 1–3 双向文件，并追加聊天、手机后台胶囊、电脑小球/拖入、最近 5 文件/目录浏览、手机收件打开、可信自动接收与仅蓝牙。其余 Sprint 4–6 是未授权规划。各项实际验收以 docs/verification 和 HANDOFF 为准；本轮按用户要求先实现，稍后联测。

## 1. 审查结论

方向可行，但原规格尚缺少发现报文、网络寻址、身份认证和平台权限边界。以下修订纳入基线：

| 原假设 | 审查后约束 |
| --- | --- |
| 所有 Windows 蓝牙都能广播 | 必须探测适配器并读取 Publisher 的真实状态；支持 BLE 不等于驱动允许广播。失败时明确报错，不伪造在线状态。 |
| 直接广播名称 / Service UUID | Windows Publisher 保留这些 AD 类型。Sprint 1 使用 Manufacturer Specific Data；名称以 UTF-8 最多 12 字节发送。 |
| RSSI 等于距离 | 仅显示强/中/弱信号与 dBm，不计算物理位置或米数。原“距离：近”验收改为“信号：强”。 |
| 扫描到设备即已连接 | 分开描述发现、已绑定、已认证会话。Sprint 1 只能显示“最近发现/暂未发现/扫描已停止”。 |
| 禁止所有明文 | BLE 发现元数据是公开且可伪造的，用户选择广播名称；不含密钥、文件或业务内容。后续配对与业务数据必须加密。 |
| 公钥交换即可信 | Sprint 2 必须校验二维码携带的证书/公钥指纹、一次性随机令牌、有效期及持钥证明；不能信任来自 BLE 的身份。 |
| WebSocket 自动安全 | 仅允许 WSS；TLS 1.3（AES-256-GCM 密码套件）提供传输加密，不另行发明 AES 协议。禁止跳过证书校验。 |
| BLE 自动导向 WiFi | 两设备先接入可互访的局域网；二维码提供初始地址，后续 mDNS/已知地址发现提供候选端点，仍需校验已绑定身份。AP 隔离、VPN、防火墙会影响连接。 |
| 无条件后台自动连接 | 受 Android 后台执行、用户授权和厂商省电策略限制。Sprint 1 只在前台限时扫描；后续再实现合规的用户启动连接服务。 |
| Android 双向无感剪贴板 | Android 10+ 限制后台读取；V1 电脑→手机为主，手机→电脑仅前台或显式分享；后台接收体验需真机验证，不依赖 root/ADB 特权。 |

## 2. 支持与技术栈

当前界面只有“聊天 / 连接”两个主模块：消息、图片和文件互传统一在聊天；附近发现、绑定、安全会话与通道设置统一在连接。进度/接收确认保持全局展示，已有可信记录和协议边界不随导航合并。具体入口见 `docs/plans/Two_Modules.md`。

- Android 最低 API 31（Android 12），目标/编译 API 36（Android 16）；不使用 API 36.1 专属 API。
- Windows 10 22H2 / 11；标准桌面权限、WebView2、支持 BLE 广播的适配器与驱动。
- BLE 只发现；WiFi/LAN 或 Classic RFCOMM 固定身份 TLS 承载业务。仅蓝牙模式不需要 IP/Wi-Fi，V1 不建立 WiFi Direct 热点。
- Android：Kotlin、Compose、Coroutines；Room 随 Sprint 2 的信任持久化引入。
- Windows：Tauri 2、Rust；界面使用 TypeScript + Vite。
- `android/` 与 `windows/` 独立构建；`protocol/` 保存共享契约与测试向量。

## 3. 分 Sprint 交付与验收

### Sprint 1 · 发现

Windows 用户设置公开名称并开启/停止广播。Android 首次打开请求附近设备权限，授权后自动扫描 30 秒；支持手动重新扫描和停止，离开前台停止扫描。列表显示名称、Windows 版本、原始 RSSI、强/中/弱信号、最近发现时间。

广播键是本次 Windows 进程的随机 64 位 discovery_id，不是永久身份。按此键去重；10 秒无新报文标记“暂未发现”，60 秒清除。扫描停止后必须显式标记结果不是实时状态。扫描错误、无适配器、蓝牙关闭、权限拒绝均有可恢复界面；限制高频重扫。

验收：同一房间、电脑广播成功、手机授权后，30 秒窗口内出现实际电脑名称、正确 Windows 类型和 RSSI；停止电脑广播后在持续扫描中状态过期；停止/退后台不再继续扫描。只证明 BLE 可见，不证明局域网连接。

### Sprint 2 · 绑定与安全会话

二维码包含协议版本、Windows 公钥/证书指纹、候选 WSS 地址、随机一次性令牌、过期时间。必须证明双方持有私钥，令牌短时有效且只消费一次，提供撤销绑定。重启后恢复可信记录，变更密钥不能静默重新信任。

Android Room 保存 device_id、device_name、public_key、last_seen；私钥放 Android Keystore。Windows `trusted_devices.json` 只保存公开身份和授权策略，私钥使用 DPAPI/系统保护。信任文件损坏时失败关闭。候选 IP、mDNS 和 BLE 名称不是身份依据。

验收涵盖重启识别、过期/复用二维码、错误指纹、重放、未知设备拒绝、撤销后现存连接失效。

### Sprint 3 · 双向文件互传（历史本机验收通过，扩展待联测）

Android Storage Access Framework / Windows 原生文件选择器选择用户文件；图片、视频、PDF、ZIP、普通文件统一走双向流式分块传输。按用户追加授权，认证可信设备默认自动接收，可关闭恢复逐文件确认，身份与 SHA-256 检查保持。Windows 目录为用户 Documents/LinkOS/Received，可配置；Android 使用 MediaStore 的 Download/LinkOS/Received，用户可在本应用列表直接点开，不自动执行文件。顶部进度胶囊可展开/收起，显示真实字节、进度与耗时，完成后收起；保留 Compose / Tauri 技术栈。

契约为 `protocol/transfer-v1.json`：包含 id、名称、长度、SHA-256、分块偏移、确认、取消和错误。100 GB 上限、64 KiB 二进制分块、逐块 ACK；每连接一个任务，Windows 最多两个任务；决定超时 120 秒、块超时 30 秒。不做断点续传。拒绝路径穿越、保留设备名、绝对路径；重名不覆盖；临时文件校验后发布，取消/断连清理。Android OkHttp 在应用回调前组帧，不能把合法分块的缓冲限制当成恶意服务端的严格内存上限。

验收：100 MiB 视频哈希一致；显示耗时、平均吞吐和内存峰值，不预先承诺网速；取消、重名、断网、磁盘满、恶意路径测试。

### 用户追加 · 聊天与轻量后台入口（源码已实现，待联测）

双向文本聊天，手动复制消息/验证码，＋图片/文件。手机通过用户前台启动的 connectedDevice 服务与悬浮权限保持连接，灵动岛式胶囊可展开输入/收发/复制、隐藏并从通知恢复；强行停止或 OEM 杀进程不保证继续。电脑用可隐藏/拖动小球，关闭主窗口驻留托盘，点开聊天、拖入文件按明确在线目标依次发送；真正退出在托盘。

电脑＋面板上方为 Desktop/Documents/Downloads 已检索范围内最近修改 5 个文件（20000 项/深度 6）；同日后续按用户要求，下方“从文件管理器选择”弹出 Windows 原生文件选择窗口，由系统提供目录导航、地址栏与搜索。取消不创建任务；本地点击/拖入才读取并发送。手机列出本应用最近 50 个已保存收件，用户点击后用合适查看器直接打开，缺少应用明确提示。

仅蓝牙契约 bluetooth-session-v1：系统配对的 Classic RFCOMM，TLS 1.3/AES-256 与固定 SPKI，再复用原签名认证/撤销、chat-v1、transfer-v1；帧直接走 RFC6455，不进行 HTTP Upgrade、不建 IP listener。蓝牙选择/地址只提供候选，不产生信任或免密码学验证。聊天内存历史每设备 200 条，2048 字节文本、20 条/秒、ACK 30 秒；不自动读取短信/剪贴板、不保存历史、不离线排队。

入口、约束与待测试清单见 `docs/plans/Chat_Bluetooth.md`、RUNBOOK 和对应维护指导；本轮实现不构成设备验收通过。

### 用户追加 · 文本剪贴板与新短信验证码（2026-09-29 已授权，源码已实现）

Windows 监听文本变化，用户显式开启后向可信设备发送；限制长度，事件去重与环路抑制。Android 前台可读取，接收/写入的后台效果单独验证。敏感文本可暂停，不持久化历史。

双方开启后通过认证会话共享文本，Windows 仅为选中的一台可信手机开启。Android 手机→电脑采用前台/返回 LinkOS 或系统分享路径；另有独立 RECEIVE_SMS 开关，将受保护新短信送达事件中的唯一4–8位数字验证码写入手机并共享到电脑。只发送码值，标记敏感，不读取历史或所有应用通知。SMSC 发送时间不当作本地收到时间，验证码有效期由签发方判断；系统敏感短信限制可能阻止自动接收。完整契约为 clipboard-v1，入口与验收边界见 `docs/plans/Shared_Clipboard.md`、剪贴板维护指导与专项验证文档。

验收：电脑复制→手机粘贴；重复事件不循环；开关关闭立即停止。Android 不依赖默认输入法或 root 来绕开平台限制。

### Sprint 5 · 远控（待实施）

Android 触控板相对移动、左键点击、文本输入；Windows SendInput。电脑端显式开启且显示活跃状态，提供紧急停止；身份和权限校验先于输入注入，限速并限制键码。断连释放按键，不承诺 UAC 安全桌面或更高完整性进程控制。

### Sprint 6 · 通知（2026-10-15追加授权，第一阶段通过、真机待测）

用户在 Android 系统设置手动开启 NotificationListenerService，选择允许同步的应用；默认关闭，不转发全部通知或疑似 OTP。2026-10-15 用户明确追加直接回复、原通知操作按钮及关闭手机通知授权，取代原仅显示限制。仅在双端同意的可信认证会话内传输，版本绑定/有界/不重试/无离线内容历史；系统解锁和敏感通知限制保持。设计、解耦约定与验收见 Notifications.md 和通知维护指导。

## 4. 非目标

iOS、云盘、账号、平板副屏、电话、耳机切换、密码管理、QUIC、WebRTC 不属于 V1。
Sprint 1 不建立 TCP/WebSocket 监听，不生成密钥或信任文件，不申请相机/文件/通知权限。

## 5. Sprint 1 发现与隐私

具体字节格式见 `protocol/discovery-v1.json`。测试使用 Bluetooth SIG 的 0xFFFF 内部测试 Manufacturer ID，仅用于开发和设备互通验证；发布前必须取得合法 Company Identifier 或改用经验证的平台发现方案，不能将该 ID 当作生产分配。

名称不自动取计算机用户或主机信息，默认 `My PC`；最长 12 UTF-8 字节，拒绝空名称和控制字符。固定名称仍可能被追踪，UI 提示名称对附近设备可见。随机 discovery_id 每次启动更新；不广播永久硬件地址、密钥或网络凭据。

Android 使用 BLUETOOTH_SCAN + BLUETOOTH_CONNECT，声明 neverForLocation；不推断物理位置。不授予后台定位；部分设备可能过滤某些广播，需设备矩阵验证。

## 6. 参考依据

- [Windows BLE Publisher 的保留类型和广播限制](https://learn.microsoft.com/en-us/uwp/api/windows.devices.bluetooth.advertisement.bluetoothleadvertisementpublisher?view=winrt-26100)
- [Windows 适配器 Peripheral Role 能力](https://learn.microsoft.com/en-us/uwp/api/windows.devices.bluetooth.bluetoothadapter.isperipheralrolesupported?view=winrt-19041)
- [Android 附近设备权限与 neverForLocation](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)
- [Android 限时 BLE 扫描](https://developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices)
- [Android 后台剪贴板限制](https://developer.android.com/about/versions/10/privacy/changes#clipboard-data)
- [Android connectedDevice 前台服务要求](https://developer.android.com/develop/background-work/services/fgs/service-types#connected-device)
- [Android 16 SDK / API 36](https://developer.android.com/about/versions/16/setup-sdk)
- [SendInput 的 UIPI 限制](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-sendinput)
