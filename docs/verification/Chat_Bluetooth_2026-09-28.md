# 聊天、后台悬浮与仅蓝牙：实现记录

## 本轮联测与缺陷修复（用户“开始测试”，2026-09-28）

手机为 PLA-AL10 / Android 12，通过 USB 可用。使用真实绑定和正式 Windows 客户端，不加入模拟在线设备；用户确认已系统蓝牙配对。以下结果替代旧小节中“最终未测试”的当前状态，旧记录保留为历史。

### 自动检查与 USB 基线

- `scripts/dev.ps1 windows-check`：前端 2 passed，TypeScript/Vite 通过，Rust 14 passed / 2 ignored（两个设备主机需要单独入口）。`android-check`：core 26 passed，Debug APK 与 lint 通过；lint 0 errors / 19 warnings / 2 hints。最后一次 core 为 UP-TO-DATE，引用本轮路由修复后实际执行的 26 项结果，之后 core 未再修改。
- `scripts/sprint3-device-test.ps1`：instrumentation OK (1 test)，Windows host 1 passed。USB reverse 下双向各 104857600 字节，实收 SHA-256 均为 `a772570f573ad404b04ac683c258453061bbe0c7f74f44dd49f677c7599bdea2`。手机→电脑 30257 ms / 3.3050 MiB/s，电脑→手机 18789 ms / 5.3223 MiB/s；手机 PSS 基线 56718、峰值 79739 KiB。吞吐是含准备/确认/保存的端到端值，不是蓝牙或纯链路速度。
- USB 脚本用独立信任/alias/收件夹，不读取正式身份；finally 清除专用 reverse/QR/夹具。此测试在混合会话修复之前，而且只组合文件扩展，不能覆盖聊天路由抢先解析文件的问题。修复后的实际客户端附件测试另列下方。
- `PinnedTrustDeviceTest` 新增两项 Android instrumentation 回归：原代码 2 failures，改正后 OK (2 tests)。通过反射模拟 Conscrypt 的 null host，断言蓝牙仍拒绝空证书链，Wi-Fi 的 null/空/其他 host 都按证书异常拒绝，正确 host 仍进入完整证书验证。此测试不替代真实有效证书握手，实际蓝牙/Wi-Fi另行验证。
- 证书修复后的 `scripts/sprint2-device-test.ps1`：instrumentation OK (1 test)，Windows android_bridge_host 1 passed，真实固定身份 WSS/Keystore/Room、错误 pin 拒绝、重连和撤销通过；正式身份/信任未改，脚本完成后 reverse 为空。

### 真机发现并修复的问题

1. 混合聊天与文件连接：电脑发送 74 字节 txt 时会话立即结束。`ChatProtocol.handles` 调用 `PairingProtocol.fields`，后者不接受文件 offer 的 size 或 ack 的 offset 数值；在分派前抛“字段类型无效”。先新增真实 SessionRouter 组合回归复现（25 tests / 1 failed），再以 `SessionRouter.controlType` 仅读 type 分派，业务解析仍完整校验。严格 JSON/4096 字节/重复顶层字段/type 字符串/单文档检查保留，另加非法信封与业务字段回归。修复后 core 26 通过，双向真机附件通过。
2. 蓝牙 TLS：Android Conscrypt 为无主机名 SSLEngine 反射调用三参数 `PinnedTrust.checkServerTrusted`，host 为 null；原非空 Kotlin 参数引发 NPE/SSLHandshakeException。改 host 为可空，仅在 expectedHost 为空的蓝牙入口将 null 规范成空；WSS 仍必须精确匹配，SPKI/自签名/有效期及握手后的身份复核保留。临时诊断日志已移除，未记录聊天、令牌或私钥。

初次 RFCOMM socket.connect 曾出现 read failed / socket closed or timeout，目标地址正确、discovery=false。临时对照微软广播示例的允许发现选项后进入 TLS；证书修复后恢复原 `StartAdvertising`，认证、手机→电脑 131073 字节文件和电脑→手机 PNG 均成功。因此未确定初次 RFCOMM失败原因，试验 Windows 改动已撤回，不将广播选项列为修复。后续复现先查 adapter/SDP/socket.connect 阶段，不能直接放宽身份/加密。[微软 RFCOMM 服务示例](https://github.com/microsoft/Windows-universal-samples/blob/main/Samples/BluetoothRfcommChat/cs/Scenario2_ChatServer.xaml.cs)仅用作对照依据。

### 实际客户端与外观

| 场景 | 结果与证据范围 |
| --- | --- |
| Wi-Fi 双向聊天 | 手机 ASCII 测试文本、电脑中文/English/数字实际收到，两端送达状态；无 USB reverse |
| 手机后台胶囊 | 允许悬浮权限、启用服务后回到桌面，电脑消息在胶囊收到，胶囊回复在电脑收到；隐藏后连接保留。修复后后台自动接收文件也通过 |
| 最近 5 文件与取消 | 生成六个已知时间顺序 txt，面板正确显示 6/5/4/3/2 和扫描边界提示；主窗草稿“取消附件后应保留的草稿 123456”在原生对话框取消后保留，无新增任务 |
| 修复后 Wi-Fi 附件 | 主窗近期 txt6→手机、浮窗原生选 PNG→手机、手机 OpenDocument txt6→电脑，均完成/免确认/连接保留/保存哈希一致 |
| 收件直接打开 | 手机点击 PNG→系统 chooser→图库，实际显示蓝底白色 L；txt 仅出现 chooser，未选择查看器 |
| 浮窗/小球 | 本机 96×96 圆形四边完整；320×560 长中文/英文多行换行，输入和两侧按钮可见，消息已送达。使用 set_value，不能据此证明真实 IME；其他 DPI/显示器未测 |
| 仅蓝牙 | Windows bt:// 服务，手机 Wi-Fi=0，电脑 53317 TCP 监听为空、reverse 为空；已有绑定认证 TLS 1.3 后双向文本送达，双向 131073 字节（三个块）文件保存哈希一致；手机收件约 1.1 秒，电脑回传保存约 3.9 秒，只是本次小文件界面耗时。停止服务后手机断开且保留信任。电脑 Wi-Fi用于本聊天，两端同时关闭尚未测 |

文件 SHA-256：txt6 `5d81805bd4d272e5673a4d1d7b653e5ec569108bec9e632f4e6600488fb7b2bd`；PNG `845460cd3691fd2523009dd382b6d8d10b27bf5c0a540945aa60b49dd981598e`；131073 字节 bin `dd84db969f4ff2abb79c8c2fbc06e8d8e02c46d6481c958e057f7ad7a24c58a7`。源在 Documents/LinkOS/TestSend，实收在两端 LinkOS/Received。截图与临时操作工具位于忽略的 `artifacts/chat-device/`，USB日志/benchmark在 `artifacts/sprint3-device/`；生成产物和真实信任不提交。

原 Windows 广播方式下再次手机→电脑 bin 生成 `linkos-bluetooth-131073 (1).bin`，原/新文件哈希均一致；电脑→手机 PNG生成 `linkos-chat-image (1).png`，原/新哈希同样一致，重名不覆盖通过。本轮修复版 APK SHA-256 `b1e476a53c5101fa8d40c864b2aad69e3b50e2ad21ffa21659a7cce09909b133`，EXE `b4459955580d8fe81e2415d5f25281bcd555aa00f9dfb2e97318d22282463bdf`。前一个仅路由修复版 APK 为 `be7395c64fcfd7b95b00a7fd08295a99cd4f9ee6004af02fd97850c3dbb85ab8`；修复版 APK 另加入 null host 修复。

收尾时并发开发更新了 MainActivity/图片选择器与 Windows 悬浮窗源码，并替换产物；保留其改动，不重复构建追赶版本。此时 APK SHA-256 为 `f4d505b34a959f4192012cf64bd9869b0c375f563d3b8e08433180f82f3ddb8f`（已核对手机实际安装 base.apk），EXE 为 `35f44a2349509998a0d425abdb7c87ac64a033486f1abc5753efdaecd7902629`。仅对这两个新产物追加正式客户端 Wi-Fi 收尾复测：沿用原信任记录建立 TLS 1.3，无 USB reverse；手机文本 `LinkOS-final-WiFi-20260928` 在电脑收到且手机显示已送达，电脑文本 `LinkOS 最终 Wi-Fi 复测：中文、English、123456。` 在手机收到且电脑显示已送达。手机证据 `artifacts/chat-device/wifi-final-received.png/.xml`；完整自动/附件/蓝牙结果仍归属前述本轮修复构建，未据此宣称新增界面改动验收通过。收尾 Wi-Fi/连接保持、手机后台胶囊关闭、可信自动接收开启，电脑悬浮窗隐藏。

未验收：复制后粘贴、超长/断连草稿与 ACK 超时实际体验；胶囊选择附件/通知停止/恢复/权限撤回/旋转/主题/真实 IME；托盘/拖入单多文件/不同 DPI 与屏幕边缘；免确认开关持久化、逐次确认、PDF/无查看器、撤销/满盘/权限失败；蓝牙首次 QR/错误身份/关蓝牙/断连传输/大文件与两端 Wi-Fi同时关闭。胶囊在前台可覆盖连接按钮，需先隐藏/关闭入口再操作，尚未调整前台自动隐藏策略。累计操作与标准见 RUNBOOK。

### 依赖边界复查

路由只拥有信封/type，完整协议校验仍在各业务解析器；无 PairingController→聊天/文件、core→Android/UI 的新反向引用。null host 适配属于 Android 证书系统入口，不迁移信任、不改变线协议、文件引擎或 UI。新增混合分派和反射证书测试分别覆盖其边界；构建与结构复查不替代上述实机/外观结果。

此前已实现用户追加的入口，以下为历史实现记录：双向聊天及手动复制、图片/文件附件、手机后台服务和悬浮胶囊、电脑托盘和可隐藏小球/拖入文件、最近改动 5 文件及目录浏览、可信设备默认自动接收、手机收件列表直接打开、RFCOMM 加密数据通道。

## 证据范围

- 以下是开始联测之前的历史证据。当时用户安排“先做实现，稍后再测”；当前用户已要求“开始测试”，已执行结果见顶部本轮联测小节。
- 此前已执行的阶段检查：聊天/自动接收策略加入后 Windows 前端 2 项、Rust 13 项通过，2 个设备主机测试忽略；Android core 21 项通过，APK 构建/lint 通过。上述结果早于最终蓝牙适配及收尾，不代表最终源码回归通过。
- 电脑阶段实际打开过主界面聊天与小球展开、收起、隐藏；最终自适应尺寸、附件面板和拖入发送尚未验收。手机新 APK 尚未安装，后台胶囊没有真机证据。
- 最终 windows-compile 通过：TypeScript/Vite、cargo check --tests；windows-build 通过并生成 release/linkos.exe。android-build 通过：core 测试源码编译、Debug APK、lint（0 errors / 19 warnings / 2 hints）。没有执行最终测试。
- lint 保留项：依赖/AGP 更新提示、SwitchIntDef、固定身份 CustomX509TrustManager、Kapt、UseKtx、状态装箱提示。没有 MissingPermission/ForegroundServicePermission/NewApi/NotificationPermission 报错；静态结果不代替权限与后台实机行为。
- 初版扩展构建 Windows EXE SHA-256：08ff1cb043f71f3d50f815776a25e81334bcf8bb8c9a8b3ba40dfb092f9a3903；Android APK SHA-256：11ea65b95d2d1b7c71bed9d74b818f03460e6b391be0f17e49f63ebb3e0905a0。产物忽略，不提交；电脑同日后续 UI 构建见下方悬浮外观小节。
- 已编译但待运行的新增覆盖包括共享蓝牙地址/帧上限/UTF-8/客户端掩码、聊天重复/ACK/超时、Kotlin 免 UI 接收、Rust 原始 TLS 无 HTTP 的认证/聊天/自动收件，以及最近修改排序。后者使用独立双工流/身份目录，不能证明物理 RFCOMM 或 Android Conscrypt。
- Sprint 3 历史 USB/Wi-Fi 双向 100 MiB 与主题证据保留在 `Sprint_3_2026-09-28.md`，不能替代本轮聊天、默认自动接收、后台或仅蓝牙验收。

## 电脑悬浮外观调整（同日后续）

- 用户要求小球为蓝色、悬浮发送框收窄。`floating.css` 小球颜色改为 `#0066cc`，拖入时较深蓝色；`floating.rs::ball_layout` 展开窗口由 380×560 改为 320×560，工作区定位使用当前尺寸。
- `scripts/dev.ps1 windows-build` 最终通过：TypeScript/Vite 和 Rust release 编译；初次失败原因是旧进程占用 EXE，关闭没有可见窗口及活动连接的旧实例后重建通过。没有运行自动测试或操作手机。
- `computer-use` 查看实际发布版：小球为蓝色，展开截图尺寸 320×560，发送框及＋/发送按钮完整可见；点击收起后的截图为 82×82，恢复蓝色小球。本机离线外观结果不证明双端收发、多 DPI/显示器或 IME/长内容输入。
- 悬浮外观调整版本 Windows EXE SHA-256：`3ce7d4e9e6fae161274695df6fb9f24eddd8cffaaf0bbe7c99b82a84c7a53522`，路径 `windows/src-tauri/target/release/linkos.exe`。该次新实例已打开，连接服务未开启；生成产物不提交。后续附件入口版本见下一节。
- 本轮结构复查限 CSS 及 `floating.ts → ball_layout`：窗口外观、尺寸/位置仍由各自现有入口负责，定位不再重复硬编码展开尺寸；没有新依赖或业务状态。多 DPI、IME、长消息/附件实际发送按 HANDOFF/RUNBOOK 的累计清单待用户后续联测。

## 聊天＋系统文件选择（同日后续）

- 用户要求路径选择采用系统文件管理器方式。主窗/浮窗共享＋保留最近 5 文件，替换下方应用内路径浏览为“从文件管理器选择”；旧 browse_files、local_files::browse 及相关 UI/样式移除，近期排序测试保留。
- windows-compile 通过：TypeScript/Vite、cargo check --tests；windows-build 通过并生成 EXE。均不执行自动测试。新 EXE SHA-256：`868960afd41c19cb9708441103190d07d32053ce55088aad80b1f1b0541c2600`。
- 本机实际 EXE / computer-use：悬浮＋显示真实近期文件和新按钮；点击后出现 Windows 原生“选择发送到手机的文件”对话框，系统地址栏、目录导航、搜索、文件名/类型和打开/取消可见。点击取消后返回近期面板，新按钮恢复可用，没有发送提示或可见任务；未确认选取或发送文件。
- 对话框是悬浮窗口的 owned modal，首次观察可能只看到父窗口；刷新父窗口状态后可见子对话框及独立截图。computer-use 的 list_windows 未单列该模态窗口，取消使用父状态中返回的模态截图坐标成功；不据此修改运行代码或绕过原生选择器。
- 解耦复查覆盖 chat.ts→main.rs::send_file→transfer::Hub，以及 transfer.ts 的原调用：原生层提供选择并以当前 WebviewWindow 为父窗口，UI 固定接收目标并处理 bool（false 取消，true 已入队），Hub 保留唯一认证连接、任务和并发约束。旧 browse 引用已从源码移除，没有新增依赖或反向引用。
- 未运行自动测试、手机联测或主窗实际发送；非空草稿取消、切换设备/断连、已有任务、长路径与实际收件哈希仍按 HANDOFF/RUNBOOK 清单待用户后续联测。新版已打开，构建产物不提交。

## 悬浮小球裁切修复（同日后续）

- 用户指出右侧和底部被截断，本机旧发布版实际截图复现；固定 64px 圆形与 9px 外边距超出实际可用视口。此前外观检查只记录蓝色和展开/收起，不能证明完整圆形；具体 DPI 未测量。
- `floating.css` 使用 fixed/inset/margin:auto 居中，圆形直径为 `min(64px, 100vw - 24px, 100dvh - 24px)`，移除默认 padding、调整阴影留白。`floating.rs::BALL_WINDOW_SIZE` 同时用于创建与收起，逻辑窗口从 82×82 调为 96×96；展开仍为 320×560。
- `scripts/dev.ps1 windows-build` 通过：TypeScript/Vite、Rust release；没有运行自动测试或手机联测。新 Windows EXE SHA-256：`4363be66c945f8471364c526bc667ce0d235263cb44b0d92a61adb2732963387`。
- computer-use 实际发布版：启动小球蓝色圆形完整；点击后展开截图 320×560，输入/＋/发送按钮可见；点击收起后截图 96×96，圆形四边完整，右侧和底部缺边已消失。新版保持收起供用户查看，产物/截图不提交。
- 复查限 CSS 与原生创建/收起的窗口尺寸：两个原生入口共用常量，CSS 按视口约束，仍沿用原有展开/拖动命令；没有新增依赖或业务状态。其他 DPI/显示器、跨屏/屏幕边缘拖动、未读点及拖入反馈待用户后续联测，清单见 HANDOFF/RUNBOOK。

## 边界复查

- Kotlin PairingController 只依赖通用 SessionExtension；SessionRouter 路由聊天/文件。ChatController、TransferController 和 BluetoothStreams 位于 core，不导入 Android/Compose；Application 组合所有权，Activity/Service 消费只读状态。
- Windows RFCOMM 适配只提供有界字节流；SessionService 复用 TLS 身份、应用认证和撤销，chat/transfer 独立拥有状态。文件浏览只读取本地元数据，点选或拖入才发送。
- 可信自动接收仅在认证会话内生效。身份验证、撤销、文件大小/名称/连续偏移/哈希/发布与不覆盖仍保留。手机打开文件由本地用户点击，临时只读 Uri 授权；不自动执行收到的文件。
- 蓝牙仅改变传输字节流与地址。BLE 发现不产生信任；Classic RFCOMM 要求系统蓝牙配对，随后固定公钥 TLS 1.3 和原应用签名认证。没有明文降级或模拟在线设备。
- 检查范围内结构约定通过：系统与业务模块没有反向 UI 依赖，状态修改经命令，取消/解绑通过通用接口清理；保留现有 Android WSS 的 OkHttp 组帧限制与组合层平台依赖，实际取消/系统权限行为仍未验证。
- 聊天每端每设备最多 200 条，仅内存；ACK 是收件进入对方内存，30 秒无 ACK 或断连标记未送达，没有持久历史/离线队列。复制只响应用户操作。

## 待用户后续联测

累计场景、准备条件、步骤及标准见 HANDOFF 和 RUNBOOK 的“聊天、后台胶囊、小球与仅蓝牙”。重点是关闭 Wi-Fi 后的真实双向聊天/附件、退主界面后台收发、输入法/权限/服务停止、拖入与最近文件、文件打开、可信自动接收及撤销清理。未完成这些测试前不得将本轮标记为设备验收通过。
