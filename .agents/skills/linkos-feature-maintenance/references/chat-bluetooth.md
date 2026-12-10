# 聊天、悬浮入口、收件打开与仅蓝牙维护

2026-12-08 同一已认证设备在 Wi-Fi 和蓝牙间切换时，聊天在线状态跟随会话。连接替换后保留已送达记录，旧会话仍待回执的消息标记未送达。复验入口见[双通道指导](transports.md#2026-12-08-无线切换与聊天连续性)。

聊天页打开与默认显示设备不会发起连接。手动切换设备才调用连接控制器；AndroidMultiDeviceTest 覆盖一台等待文件确认时其他两台完成收件。

2026-10-28手机胶囊共享就绪但无新可同步内容时，手动点击恢复展开聊天，无需关闭共享；草稿/收起保持。入口与边界集中[剪贴板指导](clipboard.md#无新内容时展开聊天2026-10-28)，阶段与真机限制以对应验证记录/唯一清单为准。

2026-10-22悬浮窗口新增外观页，浮窗聊天字号/消息内边距/消息间距由floating.css局部变量覆盖；主窗chat.css与聊天业务保持。默认输入约36px，用户增大字号时输入和发送控件同步增高。尺寸/持久化/预览及验证维护集中[通知指导](notifications.md#2026-10-22-小球外观设置与移除关闭按钮)，原生/DPI仍RD-065；旧固定尺寸说明按默认/历史解释。

36px版已交付日常：实现7f77676、main42c126e；#859必要构建/主窗浮窗定向8组通过，#861普通PID29192实际EXE及原数据/29收件历史ID保持、手机重连通过。本轮原始资料/包/备份已删、worktree归档，复跑入口和准确摘要见[记录](../../../../docs/verification/Chat_Slim_36_2026-10-22.md)；采用用户明确的36px紧凑尺寸，不恢复为旧44px，系统DPI/实体仍RD-067。

2026-10-22当前输入栏36px：用户明确再次压扁，chat.css输入框/按钮同为36px、上距6px、输入框圆角10px，字号/行高保持；`.chat-window .chat-compose button`覆盖主窗默认44px，空提示继续不占位。此版取代下方44px尺寸约束，旧记录仅属历史。入口、更新步骤、#859主窗/浮窗宽窄浅深/多行/错误8组及最终日常状态集中[记录](../../../../docs/verification/Chat_Slim_36_2026-10-22.md)，实体/DPI仍RD-067；不改业务状态/键盘/发送/附件或生命周期。

2026-10-22下方留白当前交付：实现1892259/集成cbbbd99，#853必要构建及宽窄浅深空/错误/清空四组通过；#857已更新日常电脑0.2.13，原绑定/收件/历史ID及手机重连保持，缓存/工作区已清理归档。使用ios-hig-design与avoid-ai-design保留既有44px控件、widgetkit精简空状态占位；无新业务依赖。准确摘要、更新步骤、验证与限制集中[记录](../../../../docs/verification/Chat_Bottom_Gap_2026-10-22.md)，RD-067/DPI待集中，非大量回归或实体发送验收。

2026-10-22输入栏下方留白：共享chat.css使用`.chat-notice:empty`仅将空提示min-height/margin归零，不使用display:none，保留提示节点及有错误时原显示；悬浮面板保留约10px底部安全间距，44px控件不变。入口、更新步骤、定向空/错误/清空四组与最终电脑更新状态见[本轮记录](../../../../docs/verification/Chat_Bottom_Gap_2026-10-22.md)；实体/DPI仍RD-067，不能用空状态尺寸结果代替真实发送。

2026-10-22当前聊天栏：chat.css统一44px border-box、上间距8px、20px行高与框内滚动，chat.ts默认rows=1；主窗/浮窗复用，保持草稿/键盘/发送/附件及生命周期归属。此版取代下方2026-10-19两行高度约束；旧版验证仅作历史。实现4d3a8cf、main9a3bd8c、#832必要构建/Edge宽窄浅深四组通过，#838已更新日常电脑且原数据/手机重连通过。实体/DPI仍RD-067；用户明确省略大量回归，复跑与摘要集中[本轮记录](../../../../docs/verification/Chat_Flatter_2026-10-22.md)。

2026-10-19输入栏等高：`windows/src/chat.css`的`.chat-compose`必须stretch拉伸，按钮最小高度44px；两行textarea与＋/发送共享上下边缘，主窗/浮窗复用。保持chat.ts草稿/键盘/发送/附件及生命周期归属，不用固定单行高度裁掉多行。更新时检查浅深/宽窄/缩放、多行滚动与禁用/键盘状态；实现711846d、#567前端25/构建/Edge16组及限定解耦通过，实体/系统DPI待RD-067；具体步骤与边界见[文字记录](../../../../docs/verification/Chat_Compose_Height_2026-10-19.md)。

2026-10-19电脑小球默认改为手机通知中心；当前窗口/未读/预览入口见[通知指导](notifications.md)。聊天保留为次级页，拖入发送复用mountChat，主聊天页/手机胶囊保持原职责。旧悬浮聊天布局说明仅用于历史版本。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

2026-10-08：应用前台会话改为MainActivity/PeripheralActivity分别登记owner，销毁必须释放；ChatService实际running仍是独立保活条件。内部页切换、配置重建及系统选择器不能由某一页面的onStop覆盖其他owner；全部离开且无服务500ms后关闭。实现/回归与限制集中见[外设生命周期指导](phone-peripherals.md#2026-10-08-目录帧预算与内部页会话)，不改变胶囊视觉、后台偏好或采集权限。

<!-- 旧分支历史记录，当前整合版本以本轮证据为准。 -->
2026-09-29 胶囊单击已增加共享就绪时的一次焦点读取：新复制文本同步后立即释放窗口焦点并保持收起；无新文本或共享关闭保留原展开聊天/草稿。维护以 [剪贴板](clipboard.md) 与 [窗口](island-overlay.md) 指导为准，入口 ChatService.expandOrSyncClipboard；不能将后台服务可见等同持续剪贴板读取权。第一阶段#90及限制见 `docs/verification/Island_Clipboard_Tap_2026-09-29.md`，真机RD-036待集中验收。

应用内顶部现在在无传输时显示连接灵动岛，传输时显示原详情；两者复用后台蓝色拖尾，且不依赖悬浮权限或后台服务开关。装饰、真实状态映射/终态清除、生命周期清理与验证入口见 [应用内蓝圈](island-overlay.md#应用内蓝圈2026-09-28)。后台双窗/草稿/信任与协议保持独立。

2026-09-28 当前手机灵动岛＋不再直接选文件，而是正文内展开图片/文件；状态归ChatService，选择后收起/复用MainActivity，照片/文件契约和业务发送不变。菜单/草稿/取消/旋转更新步骤及证据见island-overlay.md和 `docs/verification/Attachment_Options_2026-09-28.md`，真机RD-027待集中测试。

Wi-Fi/蓝牙独立开关、同时监听、双地址保存和自动选路以 [双通道专项指导](transports.md) 为准；本节保留各业务与平台适配约束。新增双通道的本轮编译证据见 `docs/verification/Dual_Transport_2026-09-28.md`，旧版单通道真机结果不证明新选路矩阵已通过。

2026-09-28 用户追加授权，已实现源码与运行入口；历史自动回归与部分 Wi-Fi 真机/视觉验证通过，仅蓝牙及剩余矩阵按 verification 登记。先读 `docs/plans/Chat_Bluetooth.md`、`docs/verification/Chat_Bluetooth_2026-09-28.md`、RUNBOOK 对应操作。当前按 AGENTS 两阶段策略：第一阶段取号做虚拟机/模拟器与 windows-check/android-check 等相关自动回归，通过后提交并登记 `docs/verification/Real_Device_Pending.md`；真蓝牙/厂商后台等留第二阶段，用户后续统一真机验收。无真手机不阻塞第一阶段；虚拟机未就绪只做静态/隔离编译并记录待测。
本机模拟器的配置与显式 ADB 目标见 RUNBOOK“Android 官方模拟器”；系统仿真蓝牙不替代电脑真实 RFCOMM/系统配对。

## 聊天协议与状态

两端 UI 现统一为“聊天 / 连接”两个模块，入口与切页/草稿约束见 [两个模块指导](modules.md)。附件从聊天＋发送，Windows 收件设置/文件记录为同页展开面板，Android 后台/自动接收为聊天设置对话框；附近发现与绑定共用连接页。协议/Hub/Controller 不随导航合并。

- 契约 `protocol/chat-v1.json`；Rust `chat.rs`，Kotlin core `ChatController.kt`。文本最多 2048 UTF-8 字节，完整控制帧 4096；id 128 位随机数/32 小写十六进制；拒绝未知/重复字段、错误类型、空白、非法 Unicode 和控制字符（允许换行/Tab）。两端读取共享向量。
- 每设备 200 条内存记录，重启丢弃；20 条/秒入站；同 id 同文本重复入站只 ACK，不重复记录，冲突拒绝。ACK 仅代表对方内存收到，30 秒无 ACK/断连转未送达，不自动重发、不保存验证码、不读取短信或系统剪贴板。复制必须来自本地点击。
- Kotlin ChatController 拥有 StateFlow，只通过 send/connected/frame/disconnected/expire 修改；Application 每秒驱动 expire。SessionRouter 通用分派，不让 PairingController 导入聊天/文件。`controlType` 只读取严格 JSON 信封的 type，保留 4096 字节、重复顶层字段、字符串类型和单文档限制；不得在 handles 中调用绑定字段解析器，否则文件 size/offset 数值会提前失败。完整字段校验由 ChatProtocol/TransferProtocol 负责，不能以分派通过代替业务验证。混合 offer/聊天/chunk/ack 及严格信封回归在 ChatControllerTest；本轮先复现失败，再修复并真机验证双向附件。Windows Hub 独立拥有队列/状态，认证后 attach；设备同时有多条会话时发送拒绝，解绑清除聊天历史并关闭旧会话。
- 修改协议同时改共享契约、两端解析与 `ChatControllerTest.kt` / `chat::tests`。核对重复/限长/ACK/超时/断连、未认证拒绝，以及 session_tests 的真实 TLS 聊天路径。本轮 Windows 前端 2/Rust 14（忽略 2 设备主机）、Android core 26 通过；实际 Wi-Fi 聊天/后台/附件及尚未测试子项见最新 verification。

## Android 后台与悬浮胶囊

当前定位/窗口以 [四边灵动岛指导](island-overlay.md) 为准：默认左边，左右逐字竖排、上下横排，紧凑尺寸/四动作/展开双击/隐藏恢复/连续成功拖尾见Island_Perimeter计划与证据。服务/业务/偏好约束继续保留。下列旧尺寸、虚线和固定长边手势为历史实现描述，已由专项指导替代，不作为当前版本行为或验收。

2026-10-07扁平呈现：ChatService.showPanel调用LongEdgeIslandView.setCompactBackground装配原ConnectionIslandDrawable；可见短轴约24dp，窗口/触区仍44dp，字号变化按字形增加厚度。不要把视觉尺寸写入Service状态或geometry，不重新生成动画Drawable；维护/第一阶段#168/真机RD-046见专项指导及Island_Slim_2026-10-07记录。

- `LinkApplication.kt` / LinkRuntime 拥有 Room、Keystore、连接、文件、聊天、作用域和只读偏好/收件/后台状态；PairingViewModel 借用 Runtime，onCleared 不销毁连接。`linkos-chat/background-enabled` 默认 true，`backgroundEnabled` 表示用户偏好，`background` 单独表示前台服务实际运行；主界面开关和通知“停止连接”保存用户关闭选择，服务被系统销毁不篡改偏好。Activity 离开仅在没有实际后台服务且不处于选择器/授权期间时断开。
- `chat/ChatService.kt` 拥有 connectedDevice 前台服务、常驻通知和 WindowManager TYPE_APPLICATION_OVERLAY。MainActivity 前台 `restoreBackground` 在默认开启且权限齐备时启动；首次缺悬浮权限调用系统授权，拒绝后该 Activity 不反复弹出，聊天页保留“授权并开启灵动岛”。附近设备、悬浮与 Android 13+ 通知权限走原生流程，通知拒绝仍可运行服务；待授权和已尝试状态保存到 savedInstanceState。MainActivity singleTask/onNewIntent 复用入口，避免浮窗反复创建 Activity。
- `chat/ConnectionIslandDrawable.kt` 仅负责背景与蓝色边框：Service 将 PairingState.busy/connectedId 映射为 CONNECTING/CONNECTED/IDLE。连接中使用闭合圆角 Path + DashPathEffect 的 phase 沿轮廓移动；认证成功后实线停留 900ms、400ms 淡出外圈，胶囊入口保留。失败/断开立即清除外圈；消息刷新不重启动效，拖动/收起/展开复用原 Drawable，不重播成功。系统动画关闭时显示静止虚线/短暂实线，900ms 后直接清除；removePanel/onDestroy 取消 ValueAnimator 和定时回调。尺寸/蓝色/时序在该 Drawable，不能把视效写进 core 或修改认证状态。文本状态和 stateDescription 同步，收起标题至少 44dp 可点。
- 胶囊竖屏 48×190dp、横屏 190×48dp；正文单独窗口最多 320×340dp、受全屏安全/IME 区域限制并可滚动。展开可读/输入/发送/复制/+文件、允许键盘焦点；外围由原应用接收。收起隐藏 IME、保存草稿并动画移除正文窗，保留胶囊/沿边比例/Drawable/服务。＋文件先收起再打开主界面，通知停止仍取消窗口/协程和业务连接。
- headerGestures 只消费胶囊/标题，使用 pointer/raw 坐标、touchSlop/performClick，多指/取消不产生点击；IslandWindowManager.moveBy 只改沿长边比例。位置本服务保存，重启中点；动态 WindowMetrics/Insets/全屏 IME、显示/insets/配置变化重算，RTL 转换 START 偏移。不能把几何/手势放进 Controller/core，或把收起改回 removePanel。
- START_NOT_STICKY，不自动开机、不绕过用户强行停止。系统/OEM 强杀、权限撤回、断连时不能承诺后台持续在线。修改服务前核对 FGS 类型/权限、开始必须来自前台、onDestroy 清理和输入法布局；这些需实际 Android 版本/OEM 验收。

更新默认偏好/外圈/窗口时按 RUNBOOK 构建及同仓库 FIFO；独立代码/产物规则按测试技能。连接核对默认开关→虚线→认证实线→淡出、重连/失败取消、冷启动关闭、权限与减少动画；长边交互按专项指导核对两向拖/标题、草稿/IME/边缘/外围、字体/读屏/多指。正文超过可用区域改为受限滚动，不能恢复固定高度裁切。历史默认开关/实际 Wi-Fi 实线淡出/旧自由拖动证据 `docs/verification/Island_2026-09-28.md` 保留；本轮长边证据见 Island_Long_Edge_2026-09-28.md，最新真机状态统一在 Real_Device_Pending 的 RD-006/RD-007/RD-008/RD-009/RD-024，未测项不算通过。

## Windows 托盘、小球、拖入与系统文件选择

- 2026-10-20：小球Drop新增save用途，图片/视频保存手机相册、普通文件保存Download/LinkOS；主窗附件仍普通收件。旧版需更新才能接受新用途，具体入口/拒绝/验证见[文件指导](files.md#小球拖入保存与媒体用途2026-10-20)。下文历史“拖入发送”按该覆盖解释；小球尺寸、目标固定、顺序/20项/失败停余项不变。
- 2026-09-28 展开窗拖动修复：`floating.ts` 给 `.chat-header > div` 的左键 pointerdown 调用 `drag_chat_ball`，`floating.css` 为该区域设置移动光标、禁用选择和 44px 最小高度；只在浮窗挂载，不能把整个聊天面板设为拖动区而抢走按钮、消息选择或输入。原生 label 校验继续保留；收起小球的阈值拖动不变。旧 EXE 已实际复现标题选中但窗口不移动，windows-build 通过；新版手动原生拖动仍待用户确认，自动拖拽未形成有效位移证据。更新后核对标题/连接状态拖动、收起/隐藏、原有小球拖动、DPI/跨屏和屏幕边缘。证据见 `docs/verification/Floating_Gallery_2026-09-28.md`。
- 原生 `floating.rs` 创建 chat-ball Webview 与托盘：默认显示小球，关闭主窗隐藏并保留进程；托盘恢复主窗、显示/隐藏小球或真正退出。真正 Exit 由 main.rs 清理广播、连接/引擎及 RFCOMM。隐藏持续至进程退出，不新增自启动。
- `floating.html` / `src/floating.ts/.css` 小球逻辑窗口 96×96，`floating.rs::BALL_WINDOW_SIZE` 同时用于创建和收起；蓝色 `#0066cc`（拖入时 `#0057b3` 并显示外圈）。按钮在实际视口内居中，直径取 64 CSS px、视口宽减 24、视口高减 24 的最小值，为四边与阴影留出空间；不要恢复固定 9px 外边距加 64px 尺寸，已有本机右侧/底部裁切证据。聊天窗 320×560，发送框随视口自适应；工作区边缘定位复用当前尺寸的 width/height，改尺寸时不能另留旧宽度。支持原生拖动，拖动不误触展开。窗口操作命令核对 chat-ball label。多页 Vite 打包只包括正式 index/floating，不加入开发夹具。
- `src/chat.ts/.css` 主窗/浮窗复用同一组件和后端消息快照，支持设备选择、Enter 发送/ShiftEnter 换行、IME、防超长、复制、附件、真实文件状态。每 500ms 刷新，textContent 渲染远端文本；短展开动画服从 reduced-motion。最终布局和键盘/大字体待测。
- 原生 Drop paths 才触发发送，目标固定为拖入时已选在线且唯一安全连接的手机；一次最多 20 文件、逐个等待校验完成。失败/断连停止剩余，不保留离线队列；失败展开聊天显示提示。Hub send_pending 原子位阻止主窗/浮窗并发重复队列，断连旧任务必须终结，不能阻塞后续重连。
- `local_files.rs` 只读元数据：Desktop/Documents/Downloads，最多扫描 20000 项、深度 6；跳过隐藏/系统/重解析点及构建目录，选修改时间最新 5 个；达到边界标 truncated。＋面板保留最近文件，下方“从文件管理器选择”调用 Windows 原生文件选择器。2026-09-28 按用户最新要求移除手写路径/目录/筛选 UI 及 `browse_files` 命令和旧 browse 实现；目录导航、地址栏与搜索由系统选择器负责。
- `main.rs` 命令 recent_files/send_file_path/send_file；`send_file` 将当前 WebviewWindow 设为 rfd 父窗口，异步选择后经 Hub request 入队，返回 true；取消返回 false、不创建任务。`chat.ts::pickFile` 防止重复打开，固定打开时的接收设备，只有 true 才收起面板/提示发送；取消保留面板和草稿，离线选取后明确报错、没有离线队列。Hub 仍检查唯一已认证连接、活跃任务与 send_pending；点选/拖入后才读取发送内容，远端不能指定本地路径。`local_files::tests::latest_files` 保留近期排序覆盖，自动运行遵守默认测试策略。
- copy_chat_text 只处理有效聊天文本，Win32 Clipboard 正确交接全局内存，错误释放，只有用户点击才调用。近期元数据读取使用 spawn_blocking，不阻塞主线程。
- 修改后先编译；悬浮外观改动用实际 EXE 核对启动及展开后收起的小球四边完整、320×560 展开窗口、输入框与两侧按钮不裁切。后续联测核对托盘 true Exit、隐藏/恢复、多显示器/DPI、屏幕边缘拖动、未读点/拖入外圈、长路径、最近排序、拖入 1/多文件与传输取消/错误。不要用浏览器夹具证明原生 Drop/TLS 传输。
- 2026-09-28 同日后续裁切修复：旧 82×82 窗口实际复现右侧/底部缺边；改为共享 96×96 窗口及视口自适应居中后，`windows-build` 通过，本机实际 EXE 启动与展开后收起的蓝色圆形完整，展开仍为 320×560。证据见 HANDOFF 与 `docs/verification/Chat_Bluetooth_2026-09-28.md` 的裁切修复小节；未测其他 DPI/显示器、未读点/拖入状态或手机实际发送，不将本次结果扩展到这些场景。
- 系统选择入口变更先用 windows-compile/windows-build 编译，再用实际 EXE 核对＋近期面板、“从文件管理器选择”与原生对话框显示/取消。手机联测须覆盖主窗/浮窗正常选择发送、取消、选择期间切换设备/断连、已有任务与长路径；取消不误报发送，发送到打开时的目标且哈希一致，失败能重试。

## 可信自动接收与手机直接打开

- 认证仍强制进行，用户免的是逐文件确认。Windows TrustStore version=1 接受空 permissions（旧数据按本次用户授权解释为自动）、仅 files_auto_receive 或仅 files_require_confirmation；关闭保存后一项，重连保留。更旧客户端不认识关闭标记，不能将新信任存储交给旧版本启动。
- Android linkos-chat SharedPreferences 中 auto-receive 默认 true；偏好在 LinkRuntime 和接收 offer 时读取，关闭后显示原底部确认面板。此版本手机是全局可信接收策略，Windows 是逐设备；均只对认证会话生效，未知设备拒绝。
- 文件状态机、限长/路径/offset/SHA-256、不覆盖、发布和撤销清理仍遵循 files.md。自动接收产生 accept 后才创建/传输，不免密码学检查。
- AndroidFileAccess.received 查询仅本包、Received 目录、已发布的 MediaStore 条目，最近 50 个；完成接收刷新，只读列表统一用于 ChatScreen。MIME 从扩展名推断，旧 octet-stream 文件同样推断。
- 用户点击后 MainActivity ACTION_VIEW + 临时只读 Uri 权限，图片也由合适查看器直接显示；无可处理应用给出易懂提示。Manifest 的 queries 只用于判断查看应用存在。不会自动执行/打开，也不读取其他应用文件。

## 仅蓝牙：真正加密数据通道

Windows 的 WinRT 输出通过 `rfcomm_winrt.rs` 小块写入 RFCOMM。驱动报告部分写入时从已写偏移续写，遇到零进展或实际错误结束。输入泵遇到 EOF 通知会话。TLS、传输帧大小和 ACK 由原会话与传输引擎维护。复跑 `short_socket_writes_send_the_unwritten_suffix` 和 `raw_tls_without_http_sends_and_receives_full_file_chunks_and_keeps_chat`。真实驱动表现、双向实收和原生拖放登记在 [RD-139](../../../../docs/verification/Real_Device_Pending.md#rd-139--windows-蓝牙传输与主窗口拖放待用户集中真机测试)。

- 契约 `protocol/bluetooth-session-v1.json`，Classic RFCOMM UUID `4c696e6b-4f53-4001-8001-000000000001`。地址严格为 bt://大写单播非零MAC/linkos；PairingProtocol/session_protocol 两端共享合法/非法向量，QR 支持此地址。
- Windows `rfcomm.rs`统一字节连接边界，原WinRT provider/listener/event token由`rfcomm_winrt.rs`拥有；BindServiceNameWithProtectionLevelAsync 使用 BluetoothEncryptionWithAuthentication，StopAdvertising/解绑事件/Close 在 Drop；读写泵与 DuplexStream 有界，任一失败关闭 socket，Guard abort 两泵。session.rs 仅蓝牙启动不监听 TCP/IP；Wi-Fi 与蓝牙监听可同时开启，共享身份、信任、一次性票据和全局 16 个名额，单独停止一个通道不清除另一通道的会话。
- Android `pairing/BluetoothClient.kt` 从 BluetoothSocket 流接入 core `BluetoothTlsStream`；Socket connect/读写在 IO，取消直接 close 中断阻塞。TLS 1.3 + TLS_AES_256_GCM_SHA384、固定 SPKI、自签名与有效期必须保留；蓝牙没有 IP SAN，地址不能当信任依据。证书后仍使用原挑战/签名/一次性票据认证。
- Android Conscrypt 向 PinnedTrust 的三参数反射入口传 null host（无主机名 SSLEngine）。host 参数须可空，仅蓝牙空 expectedHost 将 null 当空并继续完整证书验证；WSS 仍精确匹配地址。`PinnedTrustDeviceTest` 先失败再通过 OK (2 tests)，有效证书蓝牙实际握手/双向消息/三块附件通过；修改后还须 Sprint 2 完整 WSS 设备桥回归，详见 pairing.md。
- TLS 后直接 RFC6455 帧，无 HTTP Upgrade；Android 客户端加掩码，服务器不加掩码；只接受 FIN/无扩展/正确 opcode、长度与 UTF-8。TLS record 18432、完整文本 4096、二进制 65576，分配前检查；队列上限 8、15 秒 Ping。BluetoothStreams 为通用流/SSLEngine 适配，不依赖 Android/业务 UI。
- Android 选择系统已配对电脑，再用已存公钥 resume；同时保存 Wi-Fi 与蓝牙地址，按独立开关筛选候选并优先 Wi-Fi。首次可扫码绑定蓝牙地址或双地址。系统蓝牙配对按 OS 要求只做一次；应用可信接收不取消 OS 配对。Room v1→v2 为新增 alternateEndpoint 的保留数据迁移。
- 构建通过不能证明驱动、SDP 发现、Conscrypt SSLEngine、系统配对与真实吞吐。本轮手机 Wi-Fi关闭、reverse为空、电脑无 TCP服务监听，实际双向消息/131073 字节附件和电脑→手机图片通过，停止服务后断连/信任保留；重名另存且哈希一致。电脑 Wi-Fi用于本聊天，两端同时关闭仍待测；首次 QR/错误 pin/权限撤回/蓝牙关闭/撤销/中断传输/大文件等仍待用户后续联测。
- 初次 RFCOMM connect 失败时，临时尝试微软样例的允许发现广播；随后进入 TLS。修复 null host 后恢复原 StartAdvertising 也认证/收发成功，未能确定初次失败原因；试验改动与诊断日志撤回，不把广播选项宣称为修复。后续若复现，先按阶段收集 adapter/SDP/socket.connect 证据，不削弱加密或直接反复重新配对。

平台依据：[Android SSLEngine](https://developer.android.com/reference/javax/net/ssl/SSLEngine)、[BluetoothSocket close 中断](https://developer.android.com/reference/android/bluetooth/BluetoothSocket)、[Windows RFCOMM 广告](https://learn.microsoft.com/en-us/uwp/api/windows.devices.bluetooth.rfcomm.rfcommserviceprovider.startadvertising)。


2026-10-22 聊天栏已压至44px、默认一行；实现4d3a8cf，#832必要构建及Edge浅深/宽窄四组通过，未跑大量回归。主窗/浮窗共用；多行滚动、发送/草稿边界保持。合入/电脑安装与清理集中docs/verification/Chat_Flatter_2026-10-22.md；实体/DPI仍RD-067。

## 2026-10-24 胶囊面板打开应用

ChatService.renderPanel原44dp收起操作改为打开，无障碍名称打开LinkOS；复用openChat(showChat=false)只负责主界面接续，取消短焦点/收面板和草稿归属不变，其他附件仍showChat=true，标题/胶囊原收起手势保持。适用HIG/widgetkit/activitykit原则为明确操作、单一触控目标及状态接续，不使用Apple API。FIFO后CopyGestureDeviceTest验证按钮语义、点击进入MainActivity及再回胶囊，实际预览/限制集中docs/verification/Transfer_Stream_2026-10-24.md；不以静态改字当视觉/行为通过。

cd8a50b/#1069实际API36原生两项及面板预览通过；用户本轮仅更新电脑，手机未安装，本按钮尚未在其日常手机生效，实体RD-099待集中。

## USB 外接蓝牙兼容（2026-10-25）

- `rfcomm.rs`限定10秒尝试原WinRT路径，失败后尝试`rfcomm_native.rs`，两阶段错误保留HRESULT/Winsock码。普通成功路径不启动第二个listener；不切换系统无线电、不自动重绑或改驱动。
- 原生通过BluetoothFindFirstRadio/FindNextRadio枚举经典无线电，仅唯一有效单播48位地址时允许发布；多无线电明确拒绝歧义，由Windows停用不需的适配器。只兼容Windows提供经典RFCOMM的USB/内置设备，不承诺BLE-only及第三方私有栈。
- Winsock强制SO_BTH_AUTHENTICATE和SO_BTH_ENCRYPT，动态channel与原UUID的SDP注册；注册成功后才拥有删除资格。accept任务持有广告，失败/停止时注销；Socket拥有WSA引用、shutdown/closesocket，Bridge取消两泵，128KiB缓冲/64KiB块、部分send与非阻塞背压。
- session只将Connection交给bridge，保持原16名额、bootstrap、TLS1.3/SPKI、挑战/签名/一次票据和业务路由。没有新协议字段、持久信任或UI状态机。
- 回归入口cargo test rfcomm::（真实Windows TCP socket验证字节泵、非真实射频）、原session/transport测试与API36 PinnedTrustDeviceTest/TransportFailureDeviceTest；签名更新按package-delta指导。
- 设计docs/plans/USB_Bluetooth_Compatibility.md；准确票号/源码/发布与未测集中docs/verification/USB_Bluetooth_Compatibility_2026-10-25.md，实体USB/配对/SDP/插拔/双向实收待唯一清单。

原生泵在对端EOF时显式shutdown Duplex写半部，不能只drop split半部使会话等待；WinRT公布地址前复用原endpoint严格校验，非法驱动地址进入后备。官方API语义参考https://learn.microsoft.com/en-us/windows/win32/bluetooth/bluetooth-and-socket-options 与 https://learn.microsoft.com/en-us/windows/win32/bluetooth/bluetooth-and-wsaqueryset-for-set-service 。

Windows 主窗和小球共用 chat.ts 输入框。PNG paste 按收件人暂存，可移除；发送调用 chat_send_screenshot，限制 16 MiB，使用 send_tracked 跟踪普通附件并在终态释放临时目录。文字仍走 chat_send。

### 多设备共享会话消息

此前 #1472、#1479 验证过手动选成员的文本共享，当前版本已改为全组网自动参与。私聊消息仍按原设备保存。

Android SharedChat.kt 和 Windows shared_chat.rs 面向本次已认证的全部在线组端点发送文本与文件，入网后自动参与。私聊和共享草稿独立。每台收件端经独立 transfer-v1 工作器处理任意格式的普通文件，包括无扩展名文件，沿用名称、容量、确认、非覆盖保存和 SHA-256 校验；未绑定的新组网来源收到普通文件时显式确认。Windows 批次固定发送时的会话，终态逐台展示。调试用本机认证 API 为 GET/POST /v1/chat/shared 和 POST /v1/chat/shared/file（绝对文件路径）。Android ChatScreen + MainActivity、Windows chat.ts 的附件入口均可选择系统文件。协议回归见 MeshBusinessDeviceTest、AndroidMultiDeviceTest 及 Windows real_tls_pair_replay_resume_revoke_and_shutdown。

聊天页连接卡显示当前设备和真实的待连目标/通道，取消只发本地连接命令。已有会话仍可发送。消息、共享会话和收到的文件各有页签，草稿和附件入口沿既有权限边界。布局、取消、已连接和禁用输入的定向入口为 ChatConnectionLayoutDeviceTest。


手机两种会话的「＋」提供拍照、图片和视频、文件。MainActivity 在启动选择器或拍摄页前固定会话与收件设备，并保存状态供 Activity 重建。非导出的 ChatCaptureActivity 在预览快门点按拍照、长按录像、松开结束，支持重拍与确认。首次录像按需申请麦克风权限，拒绝后可录无声视频。ChatCaptureSession 独占本次预览相机与录制器，后台或取消时释放并丢弃未完成内容。ChatCamera 在缓存内按拍摄 UUID 校验 JPEG 或 MP4 后交给原收件设备；最后一个发送工作器释放后删除临时文件。回归入口为 ChatConnectionLayoutDeviceTest 与 ChatCameraDeviceTest，后者使用带摄像头的模拟器检查快门、原始媒体和多收件人释放。

### 仅蓝牙发送私聊与共享消息

已绑定设备的私聊沿当前可信业务会话发送。Android 的 `ChatController` 和 Windows 的 `chat::Hub` 共用 chat-v1 收件回执；发送入口不要求 Wi-Fi。两条通道均开启时沿实际选中的连接发送，也可在设备的连接方式切到蓝牙。断开后未确认的消息标为失败，切换通道不会自动重发。系统蓝牙配对、附近设备权限和可信身份验证仍适用。

共享会话独立于当前私聊对象。Android `MeshLinks` 按启用的通道建立已绑定邻居连接，蓝牙握手协商 mesh 后再由 `SharedChat` 对各在线组端点发送。Windows `serve_bluetooth` 同样把协商的组网能力交给认证会话路由。用 API36 的 `AndroidPeerBluetoothDeviceTest` 复测关闭 Wi-Fi 策略时的两端私聊、共享文本及各自回执。该测试用本地字节流承载生产蓝牙 TLS/分帧；实体 RFCOMM 射频和 Windows 适配器需另测。

安卓聊天设备栏由 ChatScreen.kt 的 ChatPeerSwitcher 展开。整块顶部 Surface 可切换，正在连接时保留独立取消按钮。顶部即当前项，列表复用同一设备卡，以同一圆角容器连续列出其余已绑定设备（含离线）。共享会话只从页签进入。列表限高可滚动；选中卡按实测坐标移到顶部，列表淡出收起，动画结束重新核对绑定后才切换草稿和会话。返回键可收起。仪器 ChatConnectionLayoutDeviceTest 从图标侧点击，核对离线、已连接与共享会话切换。

### 安卓私聊复制与媒体多选

`ChatScreen.kt` 中的 `ChatBubble` 在消息正文末尾右侧叠放复制按钮。`PhoneLayout.kt` 的 `PhoneSymbol("copy")` 绘制两个方框，按钮使用「复制消息」无障碍名称。右侧避让防止长消息遮挡图标。私聊收件由顶部设备栏标识，私聊发件的送达状态和共享会话的发送者信息沿现有位置显示。更新样式时复用 `onCopy`，由现有应用入口写入剪贴板。消息收发和回执仍由聊天控制器负责。#1617 在 Android 16 深色环境检查了短句、多行末尾与复制回调，实体尺寸和主题见 RD-140。

`MainActivity` 在打开图片和视频选择器前固定私聊或共享会话的收件人。媒体多选的批次生命周期、原始 URI 与逐项回执见 [文件传输](files.md#安卓媒体多选)。
