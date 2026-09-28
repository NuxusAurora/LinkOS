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
- 最新 Windows EXE SHA-256：`3ce7d4e9e6fae161274695df6fb9f24eddd8cffaaf0bbe7c99b82a84c7a53522`，路径 `windows/src-tauri/target/release/linkos.exe`。新实例已打开，连接服务未开启；生成产物不提交。
- 本轮结构复查限 CSS 及 `floating.ts → ball_layout`：窗口外观、尺寸/位置仍由各自现有入口负责，定位不再重复硬编码展开尺寸；没有新依赖或业务状态。多 DPI、IME、长消息/附件实际发送按 HANDOFF/RUNBOOK 的累计清单待用户后续联测。

## 边界复查

- Kotlin PairingController 只依赖通用 SessionExtension；SessionRouter 路由聊天/文件。ChatController、TransferController 和 BluetoothStreams 位于 core，不导入 Android/Compose；Application 组合所有权，Activity/Service 消费只读状态。
- Windows RFCOMM 适配只提供有界字节流；SessionService 复用 TLS 身份、应用认证和撤销，chat/transfer 独立拥有状态。文件浏览只读取本地元数据，点选或拖入才发送。
- 可信自动接收仅在认证会话内生效。身份验证、撤销、文件大小/名称/连续偏移/哈希/发布与不覆盖仍保留。手机打开文件由本地用户点击，临时只读 Uri 授权；不自动执行收到的文件。
- 蓝牙仅改变传输字节流与地址。BLE 发现不产生信任；Classic RFCOMM 要求系统蓝牙配对，随后固定公钥 TLS 1.3 和原应用签名认证。没有明文降级或模拟在线设备。
- 检查范围内结构约定通过：系统与业务模块没有反向 UI 依赖，状态修改经命令，取消/解绑通过通用接口清理；保留现有 Android WSS 的 OkHttp 组帧限制与组合层平台依赖，实际取消/系统权限行为仍未验证。
- 聊天每端每设备最多 200 条，仅内存；ACK 是收件进入对方内存，30 秒无 ACK 或断连标记未送达，没有持久历史/离线队列。复制只响应用户操作。

## 待用户后续联测

累计场景、准备条件、步骤及标准见 HANDOFF 和 RUNBOOK 的“聊天、后台胶囊、小球与仅蓝牙”。重点是关闭 Wi-Fi 后的真实双向聊天/附件、退主界面后台收发、输入法/权限/服务停止、拖入与最近文件、文件打开、可信自动接收及撤销清理。未完成这些测试前不得将本轮标记为设备验收通过。
