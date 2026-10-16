# 聊天 / 连接导航维护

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
