# 轻量任务接力

2026-10-24用户授权；方案docs/plans/Task_Relay.md。本功能是chat-v1文本和transfer-v1普通收件的呈现profile，不增加网络消息或离线队列。

## 入口与状态

- Kotlin core/TaskRelay.kt与Rust task_relay.rs校验HTTP/HTTPS，共享向量protocol/task-relay-v1.json。拒绝凭据、控制符、反斜杠、非浏览器协议和过长文本。手机分享允许两行“标题+链接”，多链接或多段混合文本拒绝；不拉网页。
- Android relay/TaskRelayActivity.kt：系统分享“LinkOS 接力”及首页同步行。ShareInput仅接受1–20个带只读临时授权的content URI或一个链接，拒绝本包私有provider；先展示文件名并验证PDF/图片扩展，再由用户发送。RelayShareModel只拥有批次Job/取消和临时URI引用，ViewModel保留旋转状态；关闭仅取消自己开始的文件。foregroundStarted(owner)维持批次生命周期，结束释放。
- ChatController.sendTo/TransferController.sendTo在原锁内核对预期电脑，异步分享不能转发到新电脑。链接状态来自原ACK，发送接受不算已送达。
- Windows task-relay.ts/.css组合peer-context的relay_status及transfer_status快照，前20条链接、前20个完成的普通PDF/图片收件；按设备隔离草稿、迟到结果和操作ID，未变DOM不重建。链接历史只在聊天内存保留，文件使用原received_history，不能将全部收件称为接力专属历史。
- task_relay::open按device/id查聊天记录并复验URL，仅用户点击后由独立STA适配打开。撤销删除记录。文件复用received_location→local_files保护，执行类文件不在接力列表中。原手机剪贴板分享入口和镜像分享保持。

## 本机API

GET /v1/relay；POST /v1/relay/send {device,url}；POST /v1/relay/open {device,id}。原loopback/DPAPI认证、严格参数和实例隔离不变。Tauri与API复用task_relay及desktop_operations::open_link，无第二Hub。文件继续/v1/files/send和/v1/files/open；scripts/desktop-api.py已登记。

## 验证与更新

FIFO下Node/TS/Vite、Rust task_relay/desktop_operations及相关会话回归、core:test/双APK/lint。API36 TaskRelayDeviceTest检查分享输入、授权边界、重建不自动发送；TaskRelayBridgeDeviceTest通过隔离TLS身份实际发送链接/PDF/PNG及电脑API回链，双方ACK和最终落盘SHA须一致。Edge入口windows/tests/task-relay.check.cjs用原ux-preview显式夹具，覆盖设备隔离、精确打开、草稿、四种布局、键盘焦点和离线。

真实Chrome/相册/文件App分享、URI寿命、多件/断网、浏览器/PDF打开及OEM观感按唯一清单待集中；接收不自动打开。阶段/解耦以docs/verification/Task_Relay_2026-10-24.md为准，未形成证据不得称通过。修改URL策略同步共享向量、两端规则及适配器测试；增加类型不绕接收权限或引入任意路径。
