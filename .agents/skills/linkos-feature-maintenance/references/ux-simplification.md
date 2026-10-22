# 体验简化维护

2026-10-21 Windows主窗桌面适配及直接文件操作的当前指导见[电脑工作台](desktop-workspace.md)。宽屏左侧导航/双区内容，窄屏保留紧凑导航；覆盖下文2026-10-18“电脑同手机布局”的排版描述，唯一目标/模块只挂载一次/业务权限边界保持。手机布局未变。

2026-10-19任一端操作覆写历史双端启用提示：PhoneLayout/clipboard.ts显示“正在同步开关”，实际显式set与模式协商边界见clipboard.md“任一端开关”；PeripheralActivity提供手机主动入口并消费单次startId，无二次LinkOS采集确认，系统权限/快门/后台限制见phone-peripherals.md“任一端操作”。不恢复长介绍文案，不改变设备选择授权边界。

2026-10-18用户要求修订首次权限、同步状态、收件操作、电脑导航/多手机目标、音频术语、配对码/重连、通知列表和外设下一步。计划docs/plans/UX_Simplification.md；独立codex/ux-simplification，基线29cb9b5。以下是源码指导，验证状态按本轮HANDOFF/verification及唯一真机清单，不因条目存在而声称通过。

## 入口与边界

- PermissionSetup.kt只在用户选择功能后请求相机/麦克风、短信、文件访问或悬浮显示，不串联其他权限。MainActivity.onStart无首次授权；restoreBackground仅在原授权齐备且已有绑定时恢复，显式后台开关仍走原系统请求。外设begin、投屏MediaProjection和验证码权限继续各自原入口，设置页不保留“一次开启全部”。PeripheralActivity文件页只申请存储。
- PhoneLayout.kt的clipboardLabel由enabled/connected/peerEnabled派生四态；同步当前按钮要求两端就绪，后台操作提示与真实胶囊运行一致。没有改变clipboard-v1、开关默认值或后台读取权限。重连按钮直接调用原Controller.resume，不把地址编辑当必需流程。
- PairingScreen.kt及PairingController/PairingKeyProtocol/PairingKeyClient、Rust pairing_key.rs的可见错误统一“配对码”，保留真正加密密钥术语及协议字段。设备行直接重新连接；地址/身份与蓝牙手工选择放连接故障排查。手机外设空态指向“电脑LinkOS→设备→手机工具”；不能自动发起采集。
- PhoneNotifications.setAllowed(Set,Boolean)一次保存和刷新。all-app模式只改excluded，保留未来应用默认及其他例外；白名单模式只改集合。NotificationSettingsActivity的query/onlyEnabled只做界面过滤，批量操作使用点击当时可见包集合，不修改总开关或系统NLS授权。
- Windows主窗现按手机PhoneLayout.kt提供设备/聊天/设置三个底部入口；main.ts与phone-shell.css负责设备卡、双列四工具、同步行和有返回的单工具详情。仅多手机显示主页选择器，详情/聊天可返回主页换目标；设置用分组行打开设备管理、连接方式/名称和双端更新。peer-context.mjs仍只拥有呈现选择/不可变快照；chat/peripherals/notifications/clipboard/transfer消费同一目标，浮窗保留独立明确目标。模块只挂载一次，切页不创建会话/授予权限/停止任务。发送/文件/外设请求固定发起时ID，草稿和迟到目录结果继续按目标隔离。
- clipboard.ts独立呈现当前手机开关与Hub就绪状态，不再由聊天模块拥有设置。选择设备不调用enable；仅用户操作checkbox调用原授权命令。
- clipboard.ts/notifications.ts通过可选onSummary只读回调提供主页短状态；主窗不访问模块可变状态或额外轮询。peripherals.show仅设置media/folders呈现模式，不自动读目录/请求采集；原browse代际/快照/清理继续归模块。phone-shell.css限主窗，不覆盖悬浮/媒体窗口/传输胶囊生命周期。
- 主页发图片/发文件复用send_file；Tauri新增可选image参数，仅为系统选择器添加图片过滤。旧聊天/悬浮调用不传参数时仍可选全部文件。文件授权/校验与系统确认维持原路径，无网络协议/HTTP操作/持久化变更。
- peripherals.ts显示“手机麦克风→电脑”，唯一可用音频接收设备沿用原自动选择；多个设备不猜测，短状态提示高级设置。技术路由及组件诊断收在高级音频设置。目录请求代际和当前手机绑定，换目标清除旧UI，不取消别的手机任务。
- audio-share.ts的空选择明确显示自动选耳机/电脑播放设备，仍由原Hub根据真实设备决定；新增手机发起路径短提示。没有从PC发起采集、改变系统默认音频或自动回落扬声器。
- connection-presentation.mjs优先显示实际已连接设备及通道，原detail完整保留在连接设置的诊断。不能以可选蓝牙未开启覆盖已认证Wi-Fi状态，也不能修改底层认证/重试策略。
- transfer.ts的历史完成收件保留打开文件/所在文件夹，固定device/id；临时胶囊保持原生命周期并标出设备名。local_files复用media_bridge::open的执行文件/脚本/快捷方式仅定位保护。desktop_operations的Open/ReceivedFolder和Tauri共用原Hub完成收件/配置目录，不接受任意路径。新API为POST /v1/files/open和POST /v1/files/folder，契约及desktop-api.py同步。

## 更新与验证

电脑同手机布局的有界浏览器回归为windows/tests/desktop-shell.check.cjs；设置PLAYWRIGHT_MODULE（已装模块入口）、LINKOS_BROWSER（可选实际Edge路径）、LINKOS_UI_URL（任务独占Vite地址）和LINKOS_UI_OUTPUT（任务证据目录）后运行。覆盖三入口/一详情/返回焦点、目标草稿/历史/迟到结果、选择不授权、图片过滤参数、离线/未绑定/读取失败、浅深及360/720/1440宽度。fixture在线设备只存在明确测试页。另启动本轮隔离正式EXE验证真实空态；实体图片选择器/传输中切页等留真机清单。证据集中docs/verification/Desktop_Phone_UI_2026-10-18.md，不能以浏览器通过代替真机成功。

本轮第一阶段#506通过（19前端/122 Rust/14组浏览器及custom-protocol开发原生程序），实体待RD-062；此原生产物不是签名安装包。升级脚本phone-update-device-test.mjs已按新设置→手机更新导航，保留旧connection分支；#507仅静态核对，本轮没有执行其旧版本USB安装场景。后续改导航须同时搜索脚本直接选择器。

用户随后授权日常替换：#511同源完整release/custom-protocol、原配套APK资源和隔离验证，#512本机EXE替换/界面及原绑定/61持久文件/17收件前后核对通过，普通PID28232；完整回执/候选SHA/私有备份/本地版本边界见docs/verification/Desktop_Phone_UI_Deploy_2026-10-18.md。本次只本机更新，不重发已发布0.2.1。旧2聊天/1任务为内存历史，已导出但重启列表为空；手机离线，RD-062只关闭实际日常界面/保留状态子项，不能扩大为联机或DPI通过。

按FIFO冻结代码后运行前端peer-context/连接文案及已有回归、TypeScript/Vite、Rust全目标与文件API拒绝/任务授权、Android core/两APK/lint及API36 UXSettingsDeviceTest、ModuleNavigationDeviceTest、PhoneLayoutDeviceTest、NotificationSettingsDeviceTest。firstScreen测试必须在本任务清洁隔离AVD、未预授予采集/SMS/存储/悬浮权限时先运行，不能在已授权真手机运行此断言。

windows/tests/ux-preview.html是明确标记的界面夹具，用于两目标草稿/异步结果隔离、历史按钮、快捷导航和窄窗口/焦点；不进入正式入口、不证明真实多手机或文件Shell行为。另启动本worktree隔离正式EXE检查真实空态和界面加载。手机在官方AVD检查浅深/窄屏/权限与筛选实际操作。真实多手机/Explorer/音频/OEM仍第二阶段。

本轮不覆盖已发布0.2.0安装包或自动部署；正式发布后续补丁时必须递增版本与Android code并重新生成同签载荷，不能复用已发布版本路径。
