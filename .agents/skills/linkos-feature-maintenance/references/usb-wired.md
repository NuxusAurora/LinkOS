# USB 调试有线连接

2026-11-05 用户选择 USB 调试方案，设计 `docs/plans/USB_Wired.md`；第一阶段最终 #1373 及 #1370/#1371 有效子范围通过；不代表已发布、安装或实体 USB 通过。

## 源码与所有权

- Windows `usb_connection.rs` 独占显式设备选择、固定官方 ADB 准备、reverse 租约/取消/监视，`usb_commands.rs` 供 Tauri 与 `GET /v1/usb`、`POST /v1/usb/{prepare,refresh,start,stop,qr}` 复用，严格拒绝多余字段。`usb.ts` 仅表单和状态，每秒读快照，不自动扫描设备。
- `SessionService::start_usb/stop_usb/usb_qr` 独立 loopback 动态端口、共享原身份/可信存储和认证/业务 Hub；USB 不开启或改变 LAN/蓝牙监听偏好。`session_protocol::broadband` 将 USB 纳入原宽带能力；不能泛化为蓝牙允许媒体。
- 手机 `UsbTransport.kt` 约束唯一 `usb://127.0.0.1:53319/linkos`，`PairingClient` 仅在适配层转 WSS，并保持 TLS1.3、IP SAN、自签、公钥 pin。`PairingController::switchUsb` 明确选择已信任身份，USB QR 扫描明确启用 USB，不以 USB 调试身份代替 LinkOS 信任。`TransportPolicy` 按三种通道分组，保留已有两列可信记录，不删除 LAN/蓝牙地址。
- Compose 首页与管理页共用48dp连接方式菜单，Wi-Fi/蓝牙/USB 三项；名称显示实际已认证通道，busy 禁用。USB 就绪和实际连接分开呈现，不用隧道状态声称在线。

## 约束和更新步骤

1. 保持 USB 为用户显式选择，不自动选中唯一手机，不启用无线调试/任意 shell/路径/Root。正式排除模拟器和 TCP/mDNS 设备；测试只接官方 emulator-5580/5582。USB 功能不依赖独立 scrcpy 控制开关，不自动启动控制。
2. `reverse --no-rebind tcp:53319 tcp:<本实例动态端口>`；停止只删仍匹配指定设备/固定手机端口/自有目标的条目。已有第三方映射拒绝接管；不调用 remove-all/kill-server。拔线或清理失败停止本地 listener，保留待清理租约供重新接线后停止；不把失败当成功。
3. 固定官方工具版本/哈希和有界进程复用 `adb_control_tools`，prepare 在工具层串行以避免与 scrcpy 控制并发提取；退出/取消回收自有异步任务和 listener，不能销毁别的通道会话。
4. 修改协议同步 `pairing-v1.json`、`desktop-api-v1.json`、Kotlin/Rust 和共享 QR 向量。旧客户端不支持 USB QR 时须更新，不改变旧 Wi-Fi/蓝牙 QR。身份/证书/协议失败不跨路重试，文件/消息不自动重放。

## 验证

先同仓库 FIFO。Kotlin `UsbTransportTest` 与 `PairingControllerTest` USB 子项、共享 QR、旧选路和媒体控制器；Rust `usb_connection::tests`/`usb_commands::tests`/`session::tests::usb_tests` 及原会话/媒体回归；前端 TS/Vite、原连接切换和 USB panel 的深浅/窄屏状态；双 APK/lint、API36 `UsbConnectionDeviceTest` 读取 EXE 的 USB QR 实际 reverse/TLS/pin拒绝/双向1MiB与SHA，`ConnectionSwitchDeviceTest` 菜单/禁用/320dp大字。

真实数据线/驱动/OEM后台/拔插、实体媒体听感/视觉与原系统确认留唯一真机清单。本轮准确命令、票号、结果和清理集中 `docs/verification/USB_Wired_2026-11-05.md`（验证时建立）。
