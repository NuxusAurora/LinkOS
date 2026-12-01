# 轻量任务接力

2026-10-24用户授权；方案docs/plans/Task_Relay.md。本功能是chat-v1文本和transfer-v1普通收件的呈现profile，不增加网络消息或离线队列。

## 入口与状态

- Kotlin core/TaskRelay.kt与Rust task_relay.rs校验HTTP/HTTPS，共享向量protocol/task-relay-v1.json。拒绝凭据、控制符、反斜杠、非浏览器协议和过长文本。浏览器分享“标题+链接”时提取合法链接。其他符合 chat-v1 的文本作为普通消息发送，链接打开操作仍调用 TaskRelay.url 复验。
- Android relay/TaskRelayActivity.kt：系统“LinkOS 发送到设备”与应用内任务接力共用 Activity。系统 SEND / SEND_MULTIPLE 接收不同 MIME，读取 EXTRA_STREAM 或 ClipData 中的 1–20 个 content URI，要求临时读授权，拒绝私有 provider 与不合规文件名。内容预览后按选定的可信设备 ID 发送。应用内任务接力继续接受网页链接。RelayShareModel只拥有批次Job/取消和临时URI引用，ViewModel保留旋转状态；关闭仅取消自己开始的文件。foregroundStarted(owner)维持批次生命周期，结束释放。
- ChatController.sendTo/TransferController.sendTo在原锁内核对预期设备。切换或断开后，批次不能转发到另一台设备。链接状态来自原ACK，发送接受不算已送达。
- Windows task-relay.ts/.css组合peer-context的relay_status及transfer_status快照，前20条链接、前20个完成的普通PDF/图片收件；按设备隔离草稿、迟到结果和操作ID，未变DOM不重建。链接历史只在聊天内存保留，文件使用原received_history，不能将全部收件称为接力专属历史。
- task_relay::open按device/id查聊天记录并复验URL，仅用户点击后由独立STA适配打开。撤销删除记录。文件复用received_location→local_files保护，执行类文件不在接力列表中。系统文本分享另有“LinkOS 共享剪贴板”。有活动投屏时可在直发页选“发送到镜像文件架”，由内部 MirrorShareActivity 再核对该次会话。

## 本机API

GET /v1/relay；POST /v1/relay/send {device,url}；POST /v1/relay/open {device,id}。原loopback/DPAPI认证、严格参数和实例隔离不变。Tauri与API复用task_relay及desktop_operations::open_link，无第二Hub。文件继续/v1/files/send和/v1/files/open；scripts/desktop-api.py已登记。

## 验证与更新

FIFO下Node/TS/Vite、Rust task_relay/desktop_operations及相关会话回归、core:test/双APK/lint。API36 TaskRelayDeviceTest检查分享输入、授权边界、重建不自动发送；TaskRelayBridgeDeviceTest通过隔离TLS身份实际发送链接/PDF/PNG及电脑API回链，双方ACK和最终落盘SHA须一致。Edge入口windows/tests/task-relay.check.cjs用原ux-preview显式夹具，覆盖设备隔离、精确打开、草稿、四种布局、键盘焦点和离线。

真实Chrome/相册/文件App分享、URI寿命、多件/断网、浏览器/PDF打开及OEM观感按唯一清单待集中；接收不自动打开。阶段/解耦以docs/verification/Task_Relay_2026-10-24.md为准，未形成证据不得称通过。修改URL策略同步共享向量、两端规则及适配器测试；增加类型不绕接收权限或引入任意路径。

直发入口维护时核对 Manifest 的 share filter、ShareInput、接收设备选择与 RelayShareModel.send。连接复用 PairingController.resume，聊天和文件分别使用各自的 sendTo，普通收件由原文件策略处理。单个文件完成后才进入下一件，部分完成后的失败提示重新分享余下文件。API 36 复跑使用 RUNBOOK “Android 系统分享直发”。模拟器证据与 OEM 待测范围见 RD-120。
