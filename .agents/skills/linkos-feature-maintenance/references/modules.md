# 聊天 / 连接导航维护

设备首页读取 LinkRuntime 的本机名称，左侧显示移动设备图标；右侧开关控制本机 LinkOS 会话。附件继续由 PairingState.preferredOnline() 选定远端并显示“发送至”名称。设备管理只列绑定设备，连接帮助在传输选项之后。DeviceDisconnectTimes 缓存已认证在线设备的移动类型和实际断开时刻，以便离线时继续显示正确图标；蓝牙手机使用已保存的 Android 对等端点识别。ConnectionSwitchDeviceTest 验证本机卡片、远端收件对象、图标、帮助顺序和开关恢复。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

## 2026-10-16 手机设备优先导航

用户批准“设备优先”预览并授权实施；设计与解耦约定见 [手机布局计划](../../../../docs/plans/Phone_Device_Layout.md)。手机新入口为设备/聊天/设置，以下两个模块描述仅为旧版基线；Windows导航不在本轮范围。

- MainActivity默认设备tab0，聊天tab1、设置tab2；PhoneAction只作页面及既有Activity分派，PhoneSetting只映射原Runtime命令。PhoneLayout.kt消费不可变快照，无Runtime/Controller依赖；chat/pickImage/pickFile与分享intent明确定位聊天。SaveableStateHolder按tab/page保存草稿和列表状态，根统一IME inset，输入时隐藏导航。
- DeviceHome 用真实快照呈现当前设备卡、两个发送动作和“管理全部设备”。DeviceManagement.kt 独立呈现本机状态、逐台通道和重连、详情、帮助及传输设置。PairingScreen 处理扫码、数字码和显示二维码。首页同步开关复用 Runtime 设置，点击标签可进入原设置页。设备首页、设备管理、添加页和聊天的 PhoneTheme 使用黑白灰底色，主要操作及开启的开关复用原版 LinkOS 蓝色，适配系统浅色与深色。界面分别显示未连接、当前设备和组网在线。
- PhoneSettings统一本机名、剪贴板/OTP、通知入口、自动接收、通道、后台和权限。系统确认由Activity原适配器处理，权限返回刷新快照；开关不等于采集授权。消息/文件分段归ChatScreen，移除旧聊天全局偏好对话框。
- 主窗全局收件确认/传输保持；投屏、音频及外设active时跨主导航可停止，取消仍调用准确会话ID或原CaptureService停止路径。后台悬浮胶囊视觉与行为不在本轮重做。
- PeripheralActivity明确section=capture/folders，通知无extra默认capture；onNewIntent及旋转保留/切换分区，系统选择器owner逻辑保持。ScreenActivity默认当前可信连接，只有更换电脑展开候选。

验证入口：ModuleNavigationDeviceTest、PhoneLayoutDeviceTest、DeviceNameDeviceTest与PeripheralBridgeDeviceTest（相机后先进入共享文件夹，再开SAF），加core/APK/lint与实际浅深/横竖/IME/大字体预览。#339最终两APK/lint0/UI24通过；同源core98及真实TLS Camera2/分页/SAF/HOME设备1/宿主1沿用#337；同UI视觉#335与最终截图，限定解耦通过，证据Phone_Device_Layout_2026-10-16。PhoneTheme统一蓝色及容器；通知未就绪/后台偏好与运行分别显示。RD-049仍待用户集中真机测试，无日常部署。

2026-10-07 会话所有权、慢操作/锁、合法拥塞与可选配置故障隔离更新见 [专项维护指导](feature-isolation.md)。本功能修改需核对其中对应入口、取消约束和回归；当前证据以 Feature_Isolation_2026-10-07 验证文档为准。

范围与解耦约定：[两个模块计划](../../../../docs/plans/Two_Modules.md)。用户已授权把旧四入口统一为两个主模块；不是合并协议或业务状态机。

## 入口与边界

- Android `MainActivity.kt`：默认 tab=0 聊天、tab=1 连接，SaveableStateHolder 按页面保存草稿/列表/地址编辑；通知和胶囊的 chat intent 进入 tab=0。pickImage/pickFile 一次性消费后复用对应系统选择器，不能恢复旧聊天索引3或丢掉图片类型。`ui/ChatScreen.kt` 统一消息和收到文件，＋选择图片/文件；设置对话框保留后台胶囊和全局可信自动接收。传输活跃时禁止再开附件。`ui/TransferComponents.kt` 仅保留 fileSize/DeviceGlyph/TransferIsland/ReceiveFileSheet。
- `ui/PairingScreen.kt` 仅显示已绑定设备，详情与连接设置按需展开；附近列表和发现适配已移除，自动连接归Controller。见 [自动连接指导](automatic-connection.md)。
- Windows `src/main.ts` 仅切换 conversation/connection，两个页面持续挂载，草稿和选择设备不会因导航销毁。`src/chat.ts` 是唯一主窗发送设备/＋附件入口，与浮窗共享既有 Hub；浮窗 compact 行为不变。主窗连接按钮跳转连接页。
- `src/transfer.ts` 接收设置/目录/终态文件记录、全局 island/dialog 持续挂载，切换模块不隐藏接收确认。没有独立设备选择或选择发送按钮；未完成任务的取消仍来自全局进度。不能将全局 modal 放入隐藏模块。
- `src/modules.css` 负责主窗适配和 t-acc 展开面板。折叠体同步 aria-hidden/inert/aria-expanded，禁止键盘焦点进入隐藏内容，保留减少动画。600px 以下导航仍可见。
- Android 主窗显式 adjustResize，键盘留白由 MainActivity 根 Column 统一消费；ChatScreen 输入行不重复加 IME padding。键盘出现时暂收起底部导航和聊天说明，保留标题/设置、输入及发送，键盘退出后恢复两导航。这样横屏输入仍有可用空间；勿恢复为仅输入行加留白导致整个窗口平移。

## 更新与验证

1. 调整入口先读当前 MainActivity/main.ts 和直接调用方；保留旧会话/可信记录/接收策略、唯一发送目标、选择器取消、活跃任务限制。勿将 UI 重组延伸为协议/Runtime 改造。
2. 切页必须保留草稿。通知/胶囊打开聊天及＋文件需进入新聊天模块；重建时 tab/草稿恢复。暂停/恢复、详情重试、系统蓝牙设置、通道开关、扫码/二维码及解除绑定仍可找到。
3. 按 FIFO 运行适用 windows-check/android-check，在所属 worktree 构建 APK/EXE；AVD `emulator-5580` 的 `ui.ModuleNavigationDeviceTest` 验证两入口/草稿/设置/chat intent，无模拟在线设备。人工预览文件/广播面板、窄宽、竖横屏、主题和 IME；无需在正式 UI 塞入假设备。
4. 文件收件确认、目录更改、逐设备自动接收、消息/文件实际送达和真实 BLE/扫码/后台组合按唯一真机清单补测；空态和构建不证明数据链路通过。

最新集成实现 fe35c6a 已保留 main e7a8133 的胶囊附件菜单；第一阶段 #27 的15项仪器、竖横屏可见IME/草稿、照片与文件选择取消及Windows原生模块预览通过，Windows同源回归复用#24。输入时也隐藏空态提示，避免横屏消息区显示半行说明。完整证据与未测范围见 `docs/verification/Two_Modules_2026-09-28.md`，第二阶段唯一条目为 RD-028；交付时同步 HANDOFF/RUNBOOK 及真机待测版本。

## 电脑端简洁文案（集成自动连接后）

- main.ts保留LinkOS和聊天/连接两导航，不恢复已删除的附近广播、口号或Sprint标签；modules.css保留导航间距、短标题和主线新增的设置/设备详情折叠布局。
- pairing.ts遵守主线自动连接指导：电脑名称在设置编辑，设备身份/解绑在详情，添加手机才显示二维码；倒计时使用短句并保留勿分享提示。chat.ts主窗/浮窗共享“聊天 / 最近文件 / 选择文件 / 输入消息”，空消息区按主线留白；transfer.ts仅压缩接收说明。
- UI依旧使用快照/命令；不改变轮询、清理、二维码生命周期和自动连接策略。更新后FIFO运行npm test/build，预览主导航/连接设置/文件折叠与切页草稿、窄宽；原生与真实连接按RD-032集中验收。
- 历史与新集成证据见docs/verification/Desktop_Simplify_2026-09-28.md；浏览器不等于Windows原生或真机验收。
