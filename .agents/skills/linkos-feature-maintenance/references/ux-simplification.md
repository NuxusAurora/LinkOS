# 体验简化维护

2026-10-18用户要求修订首次权限、同步状态、收件操作、电脑导航/多手机目标、音频术语、配对码/重连、通知列表和外设下一步。计划docs/plans/UX_Simplification.md；独立codex/ux-simplification，基线29cb9b5。以下是源码指导，验证状态按本轮HANDOFF/verification及唯一真机清单，不因条目存在而声称通过。

## 入口与边界

- PermissionSetup.kt只在用户选择功能后请求相机/麦克风、短信、文件访问或悬浮显示，不串联其他权限。MainActivity.onStart无首次授权；restoreBackground仅在原授权齐备且已有绑定时恢复，显式后台开关仍走原系统请求。外设begin、投屏MediaProjection和验证码权限继续各自原入口，设置页不保留“一次开启全部”。PeripheralActivity文件页只申请存储。
- PhoneLayout.kt的clipboardLabel由enabled/connected/peerEnabled派生四态；同步当前按钮要求两端就绪，后台操作提示与真实胶囊运行一致。没有改变clipboard-v1、开关默认值或后台读取权限。重连按钮直接调用原Controller.resume，不把地址编辑当必需流程。
- PairingScreen.kt及PairingController/PairingKeyProtocol/PairingKeyClient、Rust pairing_key.rs的可见错误统一“配对码”，保留真正加密密钥术语及协议字段。设备行直接重新连接；地址/身份与蓝牙手工选择放连接故障排查。手机外设空态指向“电脑LinkOS→设备→手机工具”；不能自动发起采集。
- PhoneNotifications.setAllowed(Set,Boolean)一次保存和刷新。all-app模式只改excluded，保留未来应用默认及其他例外；白名单模式只改集合。NotificationSettingsActivity的query/onlyEnabled只做界面过滤，批量操作使用点击当时可见包集合，不修改总开关或系统NLS授权。
- Windows main.ts提供设备/聊天/通知/设置，顶部当前手机与固定侧栏；设备工具直接可见。peer-context.mjs只拥有呈现选择/不可变快照，不拥有连接或功能权限。chat/peripherals/notifications/clipboard/transfer消费该上下文；浮窗仍明确显示自己的发送给选择。消息草稿按手机保留，发送/文件/外设请求固定发起时的ID；换设备不能把旧结果或草稿呈给新设备。
- clipboard.ts独立呈现当前手机开关与Hub就绪状态，不再由聊天模块拥有设置。选择设备不调用enable；仅用户操作checkbox调用原授权命令。
- peripherals.ts显示“手机麦克风→电脑”，唯一可用音频接收设备沿用原自动选择；多个设备不猜测，短状态提示高级设置。技术路由及组件诊断收在高级音频设置。目录请求代际和当前手机绑定，换目标清除旧UI，不取消别的手机任务。
- audio-share.ts的空选择明确显示自动选耳机/电脑播放设备，仍由原Hub根据真实设备决定；新增手机发起路径短提示。没有从PC发起采集、改变系统默认音频或自动回落扬声器。
- connection-presentation.mjs优先显示实际已连接设备及通道，原detail完整保留在连接设置的诊断。不能以可选蓝牙未开启覆盖已认证Wi-Fi状态，也不能修改底层认证/重试策略。
- transfer.ts的历史完成收件保留打开文件/所在文件夹，固定device/id；临时胶囊保持原生命周期并标出设备名。local_files复用media_bridge::open的执行文件/脚本/快捷方式仅定位保护。desktop_operations的Open/ReceivedFolder和Tauri共用原Hub完成收件/配置目录，不接受任意路径。新API为POST /v1/files/open和POST /v1/files/folder，契约及desktop-api.py同步。

## 更新与验证

按FIFO冻结代码后运行前端peer-context/连接文案及已有回归、TypeScript/Vite、Rust全目标与文件API拒绝/任务授权、Android core/两APK/lint及API36 UXSettingsDeviceTest、ModuleNavigationDeviceTest、PhoneLayoutDeviceTest、NotificationSettingsDeviceTest。firstScreen测试必须在本任务清洁隔离AVD、未预授予采集/SMS/存储/悬浮权限时先运行，不能在已授权真手机运行此断言。

windows/tests/ux-preview.html是明确标记的界面夹具，用于两目标草稿/异步结果隔离、历史按钮、快捷导航和窄窗口/焦点；不进入正式入口、不证明真实多手机或文件Shell行为。另启动本worktree隔离正式EXE检查真实空态和界面加载。手机在官方AVD检查浅深/窄屏/权限与筛选实际操作。真实多手机/Explorer/音频/OEM仍第二阶段。

本轮不覆盖已发布0.2.0安装包或自动部署；正式发布后续补丁时必须递增版本与Android code并重新生成同签载荷，不能复用已发布版本路径。
