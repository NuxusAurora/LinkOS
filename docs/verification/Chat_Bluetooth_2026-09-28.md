# 聊天、后台悬浮与仅蓝牙：实现记录

本轮实现用户追加的全部入口：双向聊天及手动复制、图片/文件附件、手机后台服务和悬浮胶囊、电脑托盘和可隐藏小球/拖入文件、最近改动 5 文件及目录浏览、可信设备默认自动接收、手机收件列表直接打开、RFCOMM 加密数据通道。

## 证据范围

- 用户最新安排为“先做实现，稍后再测”。手机断开后不再安装、不启动设备脚本、不轮询 ADB；后续自动测试与双端/视觉验收按 AGENTS 默认策略延期。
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
