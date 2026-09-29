# 聊天 / 连接导航维护

范围与解耦约定：[两个模块计划](../../../../docs/plans/Two_Modules.md)。用户已授权把旧四入口统一为两个主模块；不是合并协议或业务状态机。

## 入口与边界

- Android `MainActivity.kt`：默认 tab=0 聊天、tab=1 连接，SaveableStateHolder 按页面保存草稿/列表/地址编辑；通知和胶囊的 chat intent 进入 tab=0。pickImage/pickFile 一次性消费后复用对应系统选择器，不能恢复旧聊天索引3或丢掉图片类型。`ui/ChatScreen.kt` 统一消息和收到文件，＋选择图片/文件；设置对话框保留后台胶囊和全局可信自动接收。传输活跃时禁止再开附件。`ui/TransferComponents.kt` 仅保留 fileSize/DeviceGlyph/TransferIsland/ReceiveFileSheet。
- `ui/PairingScreen.kt` 的同一 LazyColumn 调用 `DiscoveryScreen.kt::discoveryItems`，绑定设备与附近设备分别使用稳定 key。后者不嵌套无限高度列表、不覆盖系统深色主题、不授予信任。
- Windows `src/main.ts` 仅切换 conversation/connection，两个页面持续挂载，草稿和选择设备不会因导航销毁。`src/chat.ts` 是唯一主窗发送设备/＋附件入口，与浮窗共享既有 Hub；浮窗 compact 行为不变。主窗连接按钮跳转连接页。
- `src/transfer.ts` 接收设置/目录/终态文件记录、全局 island/dialog 持续挂载，切换模块不隐藏接收确认。没有独立设备选择或选择发送按钮；未完成任务的取消仍来自全局进度。不能将全局 modal 放入隐藏模块。
- `src/modules.css` 负责主窗适配和 t-acc 展开面板。折叠体同步 aria-hidden/inert/aria-expanded，禁止键盘焦点进入隐藏内容，保留减少动画。600px 以下导航仍可见。
- Android 主窗显式 adjustResize，键盘留白由 MainActivity 根 Column 统一消费；ChatScreen 输入行不重复加 IME padding。键盘出现时暂收起底部导航和聊天说明，保留标题/设置、输入及发送，键盘退出后恢复两导航。这样横屏输入仍有可用空间；勿恢复为仅输入行加留白导致整个窗口平移。

## 更新与验证

1. 调整入口先读当前 MainActivity/main.ts 和直接调用方；保留旧会话/可信记录/接收策略、唯一发送目标、选择器取消、活跃任务限制。勿将 UI 重组延伸为协议/Runtime 改造。
2. 切页必须保留草稿。通知/胶囊打开聊天及＋文件需进入新聊天模块；重建时 tab/草稿恢复。扫描重扫/停止、系统蓝牙设置、通道开关、扫码/二维码及解除绑定仍可找到。
3. 按 FIFO 运行适用 windows-check/android-check，在所属 worktree 构建 APK/EXE；AVD `emulator-5580` 的 `ui.ModuleNavigationDeviceTest` 验证两入口/草稿/设置/chat intent，无模拟在线设备。人工预览文件/广播面板、窄宽、竖横屏、主题和 IME；无需在正式 UI 塞入假设备。
4. 文件收件确认、目录更改、逐设备自动接收、消息/文件实际送达和真实 BLE/扫码/后台组合按唯一真机清单补测；空态和构建不证明数据链路通过。

最新集成实现 fe35c6a 已保留 main e7a8133 的胶囊附件菜单；第一阶段 #27 的15项仪器、竖横屏可见IME/草稿、照片与文件选择取消及Windows原生模块预览通过，Windows同源回归复用#24。输入时也隐藏空态提示，避免横屏消息区显示半行说明。完整证据与未测范围见 `docs/verification/Two_Modules_2026-09-28.md`，第二阶段唯一条目为 RD-028；交付时同步 HANDOFF/RUNBOOK 及真机待测版本。

## 电脑端简洁文案（2026-09-28）

- `windows/src/main.ts`只保留LinkOS、聊天/连接导航、操作区及必要说明；不恢复侧栏/页脚口号、Sprint或英文编号标签。`style.css`删除对应失效样式，`modules.css`拥有导航间距及释放后的聊天高度。
- `pairing.ts`保留双通道开关/地址/失败提示、二维码有效期与勿分享、断开重发提示及设备ID用于同名辨认；`chat.ts`共享主窗/浮窗的短标题、空态和“最近文件 / 选择文件”，不要改事件入口；`transfer.ts`仅压缩设置说明。
- 维护只读快照→呈现的方向；保留DOM ID、草稿、全局进度/确认及轮询清理。修改后取号运行windows目录npm test/build，预览两个导航和折叠、切页草稿、520px窄宽；正式EXE与真实在线状态另外验收。
- 本轮证据见 `docs/verification/Desktop_Simplify_2026-09-28.md`，前端与浏览器通过，原生/真机未测；唯一条目RD-029。不要把浏览器预览当作Windows虚拟机或原生验收。
