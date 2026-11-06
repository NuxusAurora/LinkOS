# USB 调试有线连接

2026-11-05 用户选择 USB 调试方案，已授权实施。基线 main a547a4c，开发分支 codex/usb-wired。

电脑连接页新增 USB 入口，用户准备固定官方 ADB 组件、刷新并显式选择 USB 设备，再建立有线连接。首次扫描 USB 专用二维码完成 LinkOS 绑定；以后可在手机连接方式中选择 USB。系统 USB 调试和 LinkOS 认证相互独立，设备序列号不等于 LinkOS 身份。不修改系统 USB 模式、不启用无线调试、不加入任意 shell/路径 API、不自动安装日常应用。

## 接口与解耦约定

- `usb_connection.rs` 拥有有界 ADB 操作、指定设备、reverse 租约、取消和监视；`usb_commands.rs` 连接 Tauri/本机 API 与服务。组件准备复用固定官方适配器，由工具层串行提取，USB 不依赖投屏控制开关。
- `SessionService` 增加独立 loopback/动态端口 listener，复用身份、信任、容量、认证和业务 Hub。Wi-Fi/蓝牙/USB listener 分别退出，仅回收自己的会话；UI 消费实际快照。
- 手机固定端点 `usb://127.0.0.1:53319/linkos` 在适配层转为同地址 WSS，保持 TLS1.3、IP SAN、公钥 pin 和应用签名认证；只有明确 USB 扫码或手动选择才启用 USB 路由。保留现有 LAN/蓝牙持久记录，USB 地址不能从 LAN 发现获得。
- 主会话和 `/linkos/media` 共用同一 reverse。既有视频、声音、文件窗口和反向电脑能力将 USB 视为宽带通道，保留各自授权/确认与停止边界。
- `reverse --no-rebind` 拒绝已有映射；关闭、拔线、失败、退出只移除仍匹配本任务目标端口的映射，绝不 `--remove-all`/`kill-server`，不改变共享 ADB 信任。一个桌面实例同时管理一个显式 USB 设备，不自动抢占现有映射或自动选中设备。

## 验证与交付

1. 协议共享向量覆盖固定 USB 端点、非法主机/端口/路径、不同通道组合及旧 QR；核心策略覆盖显式开启/选择、身份失败不回退、取消与记录保留。
2. FIFO 下完成相关 Rust/Kotlin/前端回归、双端构建与 API36/emulator-5580 实际 reverse/TLS/文件及 UI 测试。模拟器使用隔离 EXE `--test-instance usb-wired`，只接受指定官方模拟器，不连接物理手机。
3. 对照解耦约定检查状态写入、依赖方向、锁与退出/取消路径。通过并清理释放后提交实现，追加唯一真机清单，再依 FIFO 快进 main；不发布、不推送。
4. 真正 USB 数据线/驱动、OEM 后台、拔插和各媒体的视觉听感留第二阶段用户集中验收，不以编译或模拟器宣称实体通过。

当前：第一阶段 #1373 及 #1370/#1371 有效子范围通过；实体 USB/媒体观感待用户集中验收，准确结果集中 docs/verification/USB_Wired_2026-11-05.md。
