# Sprint 3 · 双向文件互传

2026-09-28 用户授权开始 Sprint 3，并明确扩展为 Android ↔ Windows 双向发送；视觉参考 iPhone / Mac AirDrop。Sprint 4–6 仍未授权。

## 交付与设计

- 设备选择 → 系统文件选择 → 对端接收确认 → 真实进度 → 校验完成。Windows 收件目录默认 Documents/LinkOS/Received，可通过系统目录选择器修改。Android 使用 Download/LinkOS/Received，MediaStore pending 文件校验后发布。
- 接收请求单次授权；Windows 可显式为某可信手机启用自动接收，默认关闭。绑定本身不授予文件权限；手机每次接收均确认。
- Apple 参考落实为系统字体、中性色、蓝色操作、设备轮廓、收件浮层；顶部黑色进度胶囊在紧凑/展开状态切换，弹性动效用于明确状态变化，尊重减少动态效果，保留 Compose/Tauri。
- 文件上限 100 GB，64 KiB 二进制分块，逐块 ACK/背压，每连接一个任务，Windows 最多两个任务。不做断点续传；断连/取消删除未完成文件，重试重新选择发送。

## 解耦约定

- `protocol/transfer-v1.json` 拥有线协议与共享向量；Rust `transfer_protocol.rs`、Kotlin core `TransferProtocol.kt` 纯校验，不依赖 UI、BLE、存储。
- Windows `transfer.rs` 拥有任务、目录设置、临时文件、校验和清理；会话只认证并路由受限消息。Tauri 注册命令、调用系统选择器并提供只读快照。
- Android core `TransferController.kt` 拥有状态机和任务；流来源/收件目的地通过可替换的文件适配边界注入。`PairingController` 通过可选会话扩展接口路由消息，不反向依赖文件控制器。app 组合 Keystore/Room/网络/SAF/MediaStore，UI 只读状态、发送意图。
- 发送源仅来自用户选择；远端名称不能成为路径。拒绝穿越、绝对路径、设备名与控制字符；重名生成新名称，绝不覆盖、自动打开或执行。
- 取消、撤销、服务停止、离开前台时关闭流并清理临时文件；旧任务不能更新新会话。系统文件选择器期间允许短暂保留会话，普通后台仍断开。
- 配对契约和发现协议保持兼容；旧客户端不能发送文件。Windows 信任格式兼容旧记录，新增文件自动接收权限显式校验，重连保持已授权策略。

## 实施步骤与验收

1. 更新授权记录；建立协议、恶意输入和跨语言测试。
2. 实现 Windows 任务、原子保存、目录选择和独立授权；真实 TLS 集成覆盖双向、拒绝、取消、撤权及断线。
3. 实现 Android 状态机、系统选择器和 pending 保存；覆盖背压、哈希错误、取消清理、旧任务隔离。
4. 实现两端互传页面、收件确认和可展开的动态进度；实际预览核对空态、等待、传输、完成、错误、窄布局和大字体。
5. 运行 windows-check/build、android-check；USB 真机测试双向 100 MiB 哈希、耗时、吞吐及内存；Wi-Fi 与系统选择器交互单独记录。
6. 按最终调用链复查依赖、授权和清理，更新功能技能、RUNBOOK、HANDOFF、验证记录，检查 staged diff 并本地提交，不推送。

## 当前进度

双向协议、传输引擎、SAF / MediaStore / 原生选择器、单次接收授权、电脑自动接收策略和两端动态界面已实现。两端自动检查与构建通过；PLA-AL10 / Android 12 的 USB 与无 reverse Wi-Fi 双向各 100 MiB 哈希一致、系统选择器和手机深/浅主题补测通过。其他设备/大字体/横屏/满盘等仍未测。后续用户另授权聊天、后台悬浮、仅蓝牙及可信设备免确认，见 Chat_Bluetooth.md。实际证据及限制见 `docs/verification/Sprint_3_2026-09-28.md`。
