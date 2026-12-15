# Windows 电脑直连文件互传

2026-12-12 实现 `fa0b18f7`。仅同一可互访的 IPv4 局域网，两端需要含此实现的 Windows 客户端。从正式版 0.2.46 起提供，0.2.45 及之前的版本需要升级。使用和复验见 [RUNBOOK](../../../../RUNBOOK.md#两台-windows-电脑直接互传)，第一阶段结果和实体限制见 [RD-142](../../../../docs/verification/Real_Device_Pending.md#rd-142-windows-电脑直连互传待用户集中真机测试)。

## 更新边界

- 对照 `protocol/desktop-peer-v1.json`。现有 Windows 主机的五位码邀请由 `session.rs` 管理。发起端 `pairing_key.rs` 的 Initiator、Confirmed 复用原 SPAKE2 密码派生、点校验、确认及解密，单播到用户输入的地址。地址只提供路由，不能据此建立信任。保持前导零、单次票据、现有五次尝试和 120 秒窗口。不记录配对码或票据。
- `session.rs` 的 Wi-Fi 监听按精确路径分流。子模块 `desktop_peer.rs` 只接受局域网地址，TLS 1.3 固定 SPKI 并校验证书签名，Auth 签名使用独立电脑域。手动连接任务由 SessionService 持有，等待网络时释放外层锁，停止 Wi-Fi 取消并回收。入站任务归监听器。连接到达就绪状态才完成发起请求，Active、文件 Guard、撤销观察和心跳负责清理。不要把网络恢复或设备列表刷新做成拨号触发器。
- `trust.rs` 在同一个 TrustStore 校验身份、总数及权限，电脑单独写入 trusted_computers.json，记录 pc_address。原手机文件格式不变，不允许两种身份互换。同步检查 `identity.rs` 身份丢失保护和 `runtime_config.rs` 测试实例路径限制。电脑只挂载 `transfer.rs` 的普通文件通道，使用已有窗口、连续流、自动接收偏好与 SHA-256 校验。禁止手机能力、媒体保存扩展和中继业务通过该连接。电脑直连未协商断点续传。
- `pairing.ts`、`device-management.css` 处理配对、手动更新地址和定向发文件。主窗、聊天附件、最近文件、资源管理器与拖放使用当前目标 ID，电脑图片和视频按普通文件处理。检查 `main.ts`、`chat.ts`、`transfer.ts`、`shell-send.ts`、`main.rs` 的调用。共享会话附件仍由共享入口发起。勿把电脑显示为可私聊手机。
- Tauri 和本机接口共用同一服务。修改命令时同步 `desktop_control.rs`、`local_api.rs`、`protocol/desktop-api-v1.json`、`scripts/desktop-api.py` 及拒绝测试。API 仅沿用原 loopback 认证，不传自选端口、URL、密钥或文件夹。检查电脑连接结果与公开状态相同地去除公钥。Android 的手机接口和报文不变。
