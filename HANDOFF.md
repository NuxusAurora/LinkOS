# Handoff

## 当前 · Wi-Fi 与蓝牙独立开关和自动选路（2026-09-28）

- 源码已接入用户要求：两端 Wi-Fi/蓝牙独立开关，电脑真实双 listener 共存，手机持久开关和双地址，自动 Wi-Fi 优先/可用性回退，实际通道展示。采用固定吞吐优先策略，没有实时测速；蓝牙回退后保持该会话，下次自动连接再优先 Wi-Fi。中断文件重新发送，聊天不自动重发。
- 身份/TLS/应用认证/协议/持久化失败停止，不用换路绕过验证。auth 已发送不能在另一通道重用 pair token；绑定中改开关取消并重新扫码。Rust 共用单一信任/单次 ticket/16 入站名额；认证替换等旧 Hub guard 清理后挂新会话，单 listener 停止不清除另一通道。Room 1→2 只加 alternateEndpoint，注册非破坏迁移，保留原公钥/地址；双开 QR 需要两端升级，单通道兼容。
- 静态/构建：windows-compile 通过（tsc/Vite/cargo check --tests）；最终隔离 EXE release、Android core 测试源码/APK/测试 APK/lint 构建通过（1m50s；lint 0 errors / 22 warnings / 2 hints）。JSON 与差异空白静态检查通过，产物路径/摘要见 verification。新增 QR 交叉向量、策略/回退/取消/认证与协议拒绝、错误分类、双 listener TLS 组合和实际 Room 迁移测试源码，尚未执行自动/真机/视觉验收。
- 开始时 adb 无连接手机，按默认策略暂缓测试。期间其他胶囊切口任务修改 ChatService/ConnectionIslandDrawable/dynamicisland，且占用队列 #9；Windows 改用独立 target。Android 初次重定向时机过晚仍覆盖共享 APK，已报告并改用 beforeProject/全新 android-isolated 输出；重用混合 kapt 缓存的失败及最终结果见 verification。未操作设备或释放其票；产物全量并发源码精确对应未确认。相关源码/文档本地提交，其他开发和忽略产物保留，不推送。
- 维护覆盖 `references/transports.md`、绑定/聊天指导、技能索引、计划和 RUNBOOK。解耦复查通过本轮调用链：纯策略→单会话 Controller→系统适配，UI 仅读快照/命令；Runtime 拥有偏好/迁移；Rust 双任务各自取消、Shared 信任/名额唯一。行为时序仍待实际测试，结构检查不代替验收。
- 待用户后续联测：连接可用手机并安排 FIFO 资格；两端装新版、系统蓝牙配对/附近权限、同网 Wi-Fi 和专用附件，执行 RUNBOOK“双通道”矩阵。核对单开双开、优先/回退、关闭备用不影响当前、双关清理、双向消息/图片/附件哈希、旧绑定升级/开关重启、错误 pin/撤销/不确定 QR、窄窗大字体/读屏。通过标准及用户操作见表；本轮未测不得声称通过。

## 当前 · 小组件技能应用规则（2026-09-28）

- 已在 `AGENTS.md` 明确要求设备/悬浮卡片和电脑小球面板实际应用 `widgetkit`，手机胶囊及实时状态/进度/动效实际应用 `activitykit`；涉及两类时都使用，在 Compose / Tauri 中落实适用原则。
- 本轮仅修改文档规则，未修改或验收界面。文档差异和空白检查通过；既有开发改动保留。后续相关 UI 交付须记录读取技能、应用点和实际预览证据，未预览项标记待用户后续联测。

## 当前 · 手机灵动岛拖动与真正收起（2026-09-28）

- 已实现用户要求：按住胶囊或展开面板标题拖动，轻点展开/收起；展开操作按钮从“隐藏”改为“收起”，实际回到胶囊，入口继续显示。`ChatService.kt::headerGestures` 用系统 touchSlop 区分拖动与点击，多指/取消不误触，正文与操作区保持各自交互。
- Service 独占窗口位置和展开状态；`positionPanel/usableSize` 按 WindowMetrics、系统栏/切口及 IME 限制位置，布局/insets/配置变化重新限制。收起关闭键盘并保存草稿，保留位置、窗口、Drawable 和后台服务；＋文件也先收起。位置仅保存于本服务实例，不持久化。core/协议/认证/Windows 未变，结构复查未发现反向 UI 依赖。
- 测试队列 #7 取得资格后 android-build 成功（13s），lint 0 errors / 22 warnings / 2 hints；未运行 core 自动测试。新增标题触摸 ClickableViewAccessibility 提示（未拖动时显式 performClick，读屏仍待验收）、物理 Gravity.LEFT 的 RTL 提示及 ADJUST_RESIZE 过时 API 编译提示记录在证据，未宣称零警告。
- Wi-Fi ADB 安装 Success；PLA-AL10 / Android 12 竖屏真机胶囊和展开标题实际位移、拖完不误展开、收起仍显示胶囊、再展开草稿完整、右下边缘限制通过；dumpsys 确认 IME 不显示、ChatService 仍前台。本轮等待连接，没有重测在线聊天或蓝色外圈。已清理本次测试草稿与设备临时 PNG/XML，构建/ADB 操作完成后释放 #7，保留正式胶囊。详见 `docs/verification/Island_2026-09-28.md` 的同日追加小节。
- 维护技能、计划、RUNBOOK/验证记录已同步；本轮源码与文档本地提交，不推送。APK/截图/XML 等留在忽略目录。
- 待用户后续联测：横屏/大字体/不同 IME、更多边缘展开、多指取消、读屏点击，以及连接中拖动/收起再展开时外圈不重播。准备为新 APK、适用手机/系统设置、测试队列资格；连接动效另需已绑定电脑服务。步骤/标准/用户配合见 RUNBOOK“手机灵动岛拖动与收起”。固定展开高度超过可用高度时仍可能裁切，尚未完成该适配验收。

## 当前 · 手机灵动岛默认开启与连接外圈（2026-09-28）

- 已实现用户要求：手机胶囊默认开启；LinkRuntime 独占 `linkos-chat/background-enabled` 持久偏好（缺省 true）并保留手动关闭，实际服务运行另行暴露。MainActivity 前台恢复和原生权限流程，ChatScreen 未运行时可“授权并开启”；连接页同步修正后台行为提示。
- ChatService 根据真实 PairingState 驱动新 `chat/ConnectionIslandDrawable.kt`：连接中蓝色虚线沿轮廓移动，认证成功转蓝色实线停留 900ms、400ms 淡出外圈，胶囊入口保留；失败/断开取消，移除窗口停止 animator/回调，消息更新不重播。系统关闭动画使用静态虚线/实线后定时撤掉。无协议/信任/Windows 源码变更。
- 已使用 UI 指导与解耦/完成验证/交接指导；结构复查通过本轮调用链：Runtime 偏好/运行状态→Activity 系统授权→Service 窗口和订阅→Drawable 显示；动画不修改认证状态，core 无 UI 反向依赖。
- 测试队列 #5 已取得资格、结束后释放。android-build 成功，lint 0 errors / 20 warnings / 2 hints；本轮未运行 core 自动测试。Wi-Fi ADB 新 APK 安装 Success，PLA-AL10 实际默认开启/服务前台、TLS 1.3 / Wi-Fi 连接与退后台在线、成功蓝色实线淡出、关闭开关冷启动仍关闭通过；最终重新开启并恢复 Wi-Fi。握手很短，连续截图未捕获虚线运动帧，不宣称该视觉项通过；手机 screenrecord 不可用，使用屏幕截图。一次旧坐标点击未切换开关已排除，正式关闭证据使用更新界面后的操作。详见 `docs/verification/Island_2026-09-28.md`。
- #6 最终文案/过时 API 注解修正后 android-build 再次通过、Kotlin override 提示消除；Wi-Fi ADB 安装 Success，启动后实际前台服务确认。最终重装终结旧会话，手机现为默认开启/等待连接，电脑 Wi-Fi 服务保留，点已绑定电脑即可重连观察外圈。设备临时截图/XML 清理、构建/捕获进程结束后已释放 #6；不把 #5 的在线状态宣称为重装后的在线结果。
- 相关维护技能/计划/RUNBOOK/本交接已同步；源码与文档本地提交、不推送，APK/截图/XML/临时捕获脚本不提交。原电脑 Wi-Fi 服务恢复，真实信任保留，未重启 ADB/新增 reverse 或测试主机。
- 待用户后续联测：真实连接中的虚线流动、快速重连/失败清理、消息刷新/收起再展开、系统关闭动画、悬浮/附近设备拒绝或撤回、Android 13+ 通知、大字体/读屏/更多屏幕。准备为新 APK/安全连接服务/测试队列资格；步骤/标准/用户配合见 RUNBOOK “手机灵动岛默认开启与连接外圈”，用户保持方向稳定、观察连接过程并配合系统权限/动画设置；后续标题拖动/收起实现见顶部。

## 当前 · 测试申请与排队（2026-09-28）

- 用户要求项目默认启用测试申请技能：空闲立即测试，已有测试按 FIFO 排队，等待期间不改代码。已新增 `.agents/skills/linkos-test-queue/SKILL.md` 与 `scripts/reserve.py` / `scripts/check_queue.py`，根目录 `AGENTS.md` 默认入口、功能维护技能索引/开发工具指导、RUNBOOK 操作同步更新。
- 队列由 Git common-dir 内 SQLite 事务管理，共享同仓库各聊天及关联 worktree，持久记录票号/owner/范围/命令/HEAD/结果；只管理资格，不执行应用或更改代码。排队冻结由技能规则落实；未登记的外部测试须先核对并登记。中断占用保留，确认原测试及资源停止后才释放。已有无手机默认暂缓测试规则保留。
- 验证：Python 语法检查通过；工具自身 5 项回归全部通过，覆盖跨进程 FIFO、8 个并发申请仅一个活动、owner/取消/释放保护、重复申请幂等及关联 worktree 共享。首次 #1 回归有 4 项通过、并发项因 `queue.py` 遮蔽标准库失败，释放后将工具更名 `reserve.py`；重新申请 #2，5 项通过后清理释放，队列已为空。通用 `quick_validate.py` 在系统及内置 Python 中均缺少 PyYAML，未成功运行，以技能元数据/入口/引用的静态核对分别记录。本机一次只读 ADB 检查为 `device`，不等同于本轮应用验收；本轮未运行 LinkOS 业务回归/设备脚本。
- 解耦约定：队列脚本只依赖 Python 标准库/Git，独占申请状态；技能/调用者持有测试与代码冻结责任。应用模块不依赖队列工具，队列工具不启动应用、ADB 或测试；验证通过独立临时仓库进行，不改正式应用数据。
- 解耦复查通过（仅本轮工具及文档入口）：事务/状态读写集中在 `reserve.py`；`check_queue.py` 只从临时仓库调用工具 CLI，应用无反向依赖。Git/Python 是实际运行依赖，代码冻结依靠聊天遵守规则，不宣称脚本能拦截写入。
- 未提交的既有 Android `MainActivity.kt` / 新 `ImagePickerContract.kt`、Windows `floating.css` / `floating.ts` 属于其他开发，继续保留，不并入本轮提交。运行数据库与临时仓库不提交；本轮仅本地提交技能、工具和相关文档，不推送。
- 待用户后续联测：多聊天实际排队/代码冻结。准备、步骤、通过标准和用户配合见 RUNBOOK “测试申请与排队”；工具自身回归不能证明真实聊天在等待期间遵守代码冻结，也不能证明手机功能通过。

## 当前 · 展开悬浮窗拖动与手机相册入口（2026-09-28）

- 用户明确为电脑展开后的悬浮聊天窗无法拖动。已在 `windows/src/floating.ts/.css` 给顶部标题/连接状态区接入既有原生拖动命令，禁用该区文字选择；收起/隐藏与聊天控件独立。旧 EXE 已实际复现无位移和文字选中；新版自动拖拽未形成有效位移证据，用户手动确认仍待回复，不能宣称原生拖动验收通过。
- 手机图片入口改为 `transfer/ImagePickerContract.kt`：优先系统照片选择器，旧设备调用图库 ACTION_PICK；普通文件继续 OpenDocument。MainActivity 共用 Uri 发送回调，处理取消/启动失败，并保存选择器状态。没有新增存储权限、协议或信任格式改动。
- windows-build、android-build 通过；Android lint 0 errors / 19 warnings / 2 hints。按用户“用wifi adb”使用 `adb -e`，清理诊断日志后的最终 APK 已在 PLA-AL10 无线安装 Success。实际聊天＋→图片→华为图库所有照片/相册列表通过，一次短时取消后 TLS 1.3 / Wi-Fi 会话仍在；文件入口仍进入文件管理器。未运行自动测试；长时选图中会话离线、没有实收文件，期间多次旋转/切换外部应用，临时日志表明图库启动时 pickingFile=true、进程未退出，后来 SocketException，原因未确定。Wi-Fi ADB 并未断开；不将未完成发送/哈希描述为通过，未重启 ADB。
- 新测试排队规则出现后已读取并使用：#3 登记既有观察，停止只读 logcat 后以 interrupted 释放；#4 最终 APK 构建/无线安装完成并释放。临时日志已移除，PairingClient 无本轮改动；本轮未创建测试端口/reverse。
- 结构复查通过本轮调用链：浮窗 UI→原生窗口适配，app 图片选择契约→既有 Uri 适配/文件控制器；没有 core→Android/UI 反向依赖。详细证据与产物哈希见 `docs/verification/Floating_Gallery_2026-09-28.md`。
- 先前会话分派/蓝牙修复已由原工作提交 `61196a7`；本轮只提交上述 UI/选择器修复及对应指导，不混入其历史工作。APK/EXE、截图和临时脚本不提交。

待用户后续联测：新 EXE 手动拖动展开窗标题、核对收起/隐藏/消息选择/输入，补测小球拖动与跨屏/DPI；取得测试队列资格，用户保持手机方向/前台应用不变，通过 Wi-Fi ADB 联测图库停留至少 60 秒后用 `Pictures/LinkOS_Picker_Test/linkos-photo-picker.png` 选图发送并核对电脑保存 SHA-256、非空草稿取消、Android 13+ 照片选择器及重建/异常路径。若复现断连先留原因证据。步骤/标准/用户配合见 RUNBOOK 的“展开窗口拖动与手机相册选择”。

## 当前 · 开始真机联测与会话分派修复（2026-09-28）

- 用户已要求“开始测试”，本轮 PLA-AL10 / Android 12 手机通过 USB 可用，并确认电脑/手机已系统蓝牙配对；此前“先实现稍后测试”安排结束。完整结果与产物摘要见 `docs/verification/Chat_Bluetooth_2026-09-28.md` 的本轮联测小节；历史小节保留为当时记录，以本节为当前状态。
- Windows 前端 2 项、Rust 14 项通过（2 个设备主机默认忽略），TypeScript/Vite 通过。Android 最终 core 26 项通过、APK/lint 构建通过，lint 0 errors / 19 warnings / 2 hints。
- null host 修复后重跑 `scripts/sprint2-device-test.ps1`，instrumentation OK (1 test)、Windows host 1 passed，固定身份 WSS、错误 pin、实际 Keystore/Room、重连与撤销通过；脚本完成后 reverse 为空。
- `scripts/sprint3-device-test.ps1` 本轮 USB 隔离主机双向各 100 MiB，instrumentation OK (1 test)、Windows host 通过，实收 SHA-256 一致；端到端 3.3050 / 5.3223 MiB/s，手机 PSS 56718→79739 KiB。此脚本先于下述路由修复，且只组合文件扩展，不能证明聊天与文件共用会话的分派。
- 实际 Wi-Fi 双向聊天、手机退到桌面后胶囊双向收发/隐藏保留连接、最近 5 文件排序、主窗非空草稿取消原生文件选择均通过。320×560 浮窗长中文/英文多行文本实际送达，输入与两侧按钮可见；当前屏幕圆形四边完整。未据此验收真实 IME、多 DPI 或多显示器。
- 真机附件初测发现 `ChatProtocol.handles` 用绑定字段解析器提前读取文件 offer/ack，数值 size/offset 导致“字段类型无效”并关闭会话。已先新增混合聊天/文件回归复现失败，再改 `SessionRouter.controlType` 仅解析严格信封中的 type；各业务解析器仍完整校验自己的字段。新增严格信封/业务验证回归，未改变线协议、身份、文件状态机或 UI。
- 修复 APK 安装后，主窗近期文件→手机后台免确认、浮窗原生选择图片→手机、手机系统文件选择→电脑均完成，源/保存 SHA-256 一致、连接保持；手机收件图片通过系统 chooser 在图库实际打开。文本收件只核对 chooser，复制只点击未核对粘贴，不宣称完整通过。
- 仅蓝牙初测 RFCOMM connect 失败；临时允许 Windows 广播可发现后进入 TLS，暴露 Conscrypt 向三参数证书验证传 null host 的 NPE。新增 Android instrumentation 先 2 failures，修复为仅蓝牙空 expectedHost 接受 null 并继续完整证书验证后 OK (2 tests)。恢复原 Windows 广播方式也能认证/收发，试验广播改动与诊断日志均已撤回，初次 RFCOMM 失败原因仍未确定。
- 真正蓝牙通道已通过：手机 Wi-Fi 关闭、无 USB reverse、电脑无 53317 TCP 监听，双方 TLS 1.3 认证，双向文本和 131073 字节（三块）文件哈希一致；恢复原 Windows 广播方式后再次手机→电脑文件、电脑→手机图片通过，重名另存 `(1)`，原文件哈希保留；停止服务手机断开、信任保留。电脑 Wi-Fi 保持用于本聊天，两端同时关闭及其他蓝牙异常矩阵未测。
- 收尾时并发开发更新了界面源码及两端产物，保留这些改动、不重复构建。本轮完整证据对应 verification 中标识的修复版；新产物只额外核对正式客户端沿用原绑定重连 Wi-Fi/TLS 1.3、双向文本实际收到/已送达、reverse 为空，不将旧结果扩展为新增 UI 验收。收尾手机 Wi-Fi 已恢复、后台胶囊关闭、可信自动接收开启；电脑 Wi-Fi 服务与连接保持，悬浮窗隐藏。
- 生成 APK/EXE、截图、测试日志、临时诊断工具与测试文件留在忽略的 artifacts 或用户测试目录，不提交；正式密钥和信任记录保留。相关修复与指导本地提交，不推送。

待用户后续联测：两端同时关闭 Wi-Fi、蓝牙首次 QR/错误身份/关蓝牙/中断传输/大文件；复制后粘贴、2048 字节/断连草稿、真实 IME、横屏/大字体/权限撤回/通知停止；小球跨屏/DPI/托盘退出/拖入单与多文件；免确认开关持久化/逐次确认、PDF/无查看器、撤销/存储失败。胶囊前台可覆盖连接入口，先隐藏/关闭后可操作，尚未调整前台自动隐藏策略。准备条件和操作标准见 RUNBOOK 累计清单。

## 当前默认 · 测试安排（2026-09-28）

- 用户要求已写入 `AGENTS.md` 的“默认测试策略”，具体流程和测试需求格式见 `RUNBOOK.md` 的“默认测试策略与后续联测”；功能维护技能同步引用。无已连接且可用于验收的手机时默认暂缓测试，继续开发及必要静态检查/构建，每轮主动提出清单，标记“待用户后续联测”。用户明确要求的单项测试按该次要求处理。
- 最近的规则文档提交 f57a18c 仅更新默认测试策略，当时保留既有开发源码；当前业务实现状态见下方追加功能。本轮新测试源码继续保留供用户后续联测执行，不因编译成功声称通过。
- 后续功能交付时，将具体测试需求按 RUNBOOK 格式追加到本文件，保留累计未完成项；用户连接手机并开始联测后逐项执行、登记结果，历史 Sprint 通过记录不作为新改动的验收证据。
- 此段历史安排为“先做实现，稍后再测”；当前已由用户“开始测试”取代，结果见顶部本轮联测小节。将来无可用手机时仍遵守默认暂缓规则。

## 当前 · 小球右侧/底部裁切修复（2026-09-28）

- 本机实际旧 EXE 复现用户指出的缺边：固定 64px 圆形加 9px 外边距超出收起窗口可用视口。此前蓝色/展开检查不能证明圆形在该环境完整；当前修复替代旧 82×82 配置，没有测量具体 DPI 值。
- `windows/src/floating.css` 将小球改为视口居中，直径取 64 CSS px 与视口宽/高减 24px 的最小值，清除按钮默认 padding，并留出四边及阴影空间；`windows/src-tauri/src/floating.rs::BALL_WINDOW_SIZE` 统一创建/收起为 96×96 逻辑窗口。展开仍为 320×560，蓝色沿用用户要求。
- `scripts/dev.ps1 windows-build` 通过（TypeScript/Vite、Rust release）。实际发布版启动时圆形完整；点击展开后输入/＋/发送按钮可见，收起后的 96×96 截图四边完整。没有运行自动测试或手机联测；其他显示缩放/显示器、未读点与拖入反馈尚未核对。
- 最新 EXE 已打开并保持小球收起，路径 `windows/src-tauri/target/release/linkos.exe`，SHA-256 `4363be66c945f8471364c526bc667ce0d235263cb44b0d92a61adb2732963387`。构建前关闭本聊天启动且没有活动连接的旧实例；真实绑定记录保留，产物不提交。
- 结构复查范围限 CSS 与原生窗口创建/收起：视觉布局由 CSS 管理，窗口边界由原生层管理，共用尺寸常量；未改变协议、认证、聊天或文件引擎。对应维护指导、RUNBOOK 和验证记录已同步，本轮相关文件本地提交，不推送。

待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 小球不同显示环境与状态 | 新 EXE、可用不同显示缩放/屏幕；启动→展开→收起、跨屏拖动、右侧/底部收起；在线手机发消息显示未读点、拖入文件 | 圆形四边完整，未读点/外圈不裁切，位置适配工作区，点击/拖入可用且文件实际收到 | 切换可用显示环境、连接手机并发送消息/核对收件；待用户后续联测 |

## 当前 · 聊天＋改用系统文件选择（2026-09-28）

- 按用户最新要求，电脑主窗/悬浮聊天＋保留最近 5 文件，下方“从文件管理器选择”弹出 Windows 原生文件选择窗口；应用内手写路径、上一级、目录列表和筛选已移除。入口 `windows/src/chat.ts/.css`、`windows/src-tauri/src/main.rs::send_file`；旧 browse_files 命令和 local_files::browse 已删除，近期排序测试保留。
- 原生选择器以当前 WebviewWindow 为父窗口，取消返回 false，成功入队返回 true（不表示传输完成）。UI 防止重复打开并固定打开时的接收设备；取消保持面板/草稿，确定后经 Hub 的唯一已认证连接与并发检查再发送。离线选取后提示连接，无离线队列。文件页既有调用方忽略 bool 后刷新，已检查兼容。
- windows-compile 通过（TypeScript/Vite、cargo check --tests，只编译测试源码），windows-build 通过。实际 EXE 检查了悬浮＋近期面板、原生对话框的地址栏/导航/搜索和取消返回：近期面板保留、按钮恢复可用，没有发送提示或可见任务。没有选文件发送、执行自动测试或手机联测；主窗发送、选择期间切换目标/断连、长路径、非空草稿取消和实际哈希核对仍待用户后续联测。
- 新 EXE 已打开，构建路径为 `windows/src-tauri/target/release/linkos.exe`；SHA-256 `868960afd41c19cb9708441103190d07d32053ce55088aad80b1f1b0541c2600`，产物不提交。构建前关闭上轮由本聊天启动且未开启连接服务的实例，真实绑定数据保留。
- 结构复查通过，范围限聊天附件入口→send_file→transfer::Hub 及原文件页调用方：UI 用快照/命令，原生层拥有选择器，Hub 保留授权/任务所有权；移除旧路径接口后无旧 UI 引用，没有新依赖或反向业务到 UI 引用。维护技能索引/指导、规格、计划与 RUNBOOK 已同步；本轮相关文件本地提交、不推送。

待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 聊天＋原生文件选择 | 新 EXE、在线手机、图片/文件和非空草稿；主窗/浮窗＋→从文件管理器选择→确定/取消；选择期间切换目标/断连、已有任务、长路径和重试 | 原生窗口可见；取消不产生任务/不丢草稿；发往打开时的目标，文件哈希一致；断连/忙碌明确提示且可恢复 | 连接手机核对收件，操作选文件/取消/设备切换/断连；待用户后续联测 |

## 当前 · 电脑悬浮界面微调（2026-09-28）

- 按用户要求将 `windows/src/floating.css` 的小球改为蓝色 `#0066cc`，拖入反馈为较深蓝色及外圈；`windows/src-tauri/src/floating.rs::ball_layout` 将展开宽度从 380 收至 320，高度 560，发送框随视口收窄。屏幕边缘定位复用当前 size.width/height，避免尺寸与定位参数分叉。
- `scripts/dev.ps1 windows-build` 最终通过（TypeScript/Vite、Rust release 构建）。初次因三个旧 LinkOS 实例占用 EXE 失败，确认没有可见窗口及 53317 活动连接后关闭旧实例，再构建成功。新版 EXE 位于 `windows/src-tauri/target/release/linkos.exe`；产物不提交。
- 本机实际 EXE 外观已检查：蓝色小球、320×560 展开窗口、收窄的输入框及＋/发送按钮完整可见、点击收起恢复 82×82 小球窗口。新版已打开，当前一个 LinkOS 进程、连接服务未开启。未执行自动测试或手机联测；多 DPI/显示器、IME/长消息和附件实际发送仍待用户后续联测。
- 结构复查通过，范围限本轮样式及 `floating.ts → ball_layout` 直接调用链：外观由 CSS 管理，原生窗口管理尺寸/位置，沿用现有命令；没有引入共享业务状态、额外依赖或业务层到 UI 的反向引用。维护指导和 RUNBOOK 已同步，本轮相关文件按项目规则本地提交，不推送。

待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 收窄后的悬浮发送框 | 新 EXE、在线手机；展开小球，输入长中文/英文、多行及 IME 文本、＋发送附件，在不同 DPI/显示器和屏幕边缘展开/收起 | 输入框与两侧按钮不裁切、文本在框内换行、消息/附件实际收到、窗口不超工作区 | 连接手机并核对收件、选择可用显示缩放环境；待用户后续联测 |

## Current · 聊天、悬浮与仅蓝牙扩展

- 用户要求的功能均已加入实现入口：双向聊天/手动复制、图片和文件附件；手机后台前台服务与展开胶囊；电脑可隐藏/拖动小球、托盘、点击聊天和拖入逐件发送；＋最近 5 文件及系统文件选择（同日后续替代传统目录浏览）；可信设备默认免逐次接收确认；手机收件列表直接点开；真正仅蓝牙 RFCOMM 固定身份 TLS 及原应用认证。
- 手机所有权迁至 LinkApplication/LinkRuntime，Activity/ViewModel 不再在后台服务活跃时关闭连接。最新胶囊“收起”保留入口、草稿和服务，通知可停止；强行停止/OEM 杀进程无持续收发保证。电脑关闭主窗驻留托盘，真正 Exit 清理服务。
- 自动接收保留密码学身份、撤销与文件 SHA-256 校验；Windows 旧空权限按本轮要求默认自动，关闭持久化 files_require_confirmation，旧客户端不可读取新标记。手机偏好默认自动，可关闭恢复原确认面板。未知设备不能自动接收。
- 聊天每设备内存 200 条、2048 字节、ACK 30 秒；未送达不自动重发/离线排队，退出进程丢弃，不读取短信或自动同步剪贴板。移除可信记录清除其内存聊天。仅蓝牙模式不建 IP listener，系统配对后仍严格验证原公钥。
- 收件列表只查询本包已发布文件，最近 50 个；图片/文档用合适查看应用直接打开，缺少应用明确提示。近期文件只读 Desktop/Documents/Downloads 元数据，20000 项/深度 6、跳过系统/重解析点，达到边界明确标记；用户点选/拖入才发送。
- 核对实际调用链的解耦复查通过，限本次改动与直接调用方：通用 SessionExtension/Router→业务控制器；Application 组合、Service 拥有悬浮资源；Rust RFCOMM 字节流→TLS/认证→独立 chat/transfer；UI 只消费快照/命令。平台行为仍待实机验证，不将结构复查等同功能验收。
- 阶段性历史检查为 Windows 前端 2 项、Rust 13 项通过/2 个设备主机忽略；Android core 21 项通过。这早于最终蓝牙与收尾。最终 windows-compile / windows-build / android-build 均通过（不执行测试）；APK lint 0 errors / 19 warnings / 2 hints，产物 SHA 见本轮 verification。新 APK 未安装；仅蓝牙/后台和最终 UI 未验收。
- 指导覆盖 `.agents/skills/linkos-feature-maintenance/references/chat-bluetooth.md` 及 files/pairing/features，RUNBOOK 登记入口和操作，计划/规格/协议同步。相关源码和文档本地提交，不推送，生成 EXE/APK、缓存、真实身份/信任和截图不提交。

## 待用户后续联测

完整准备条件/步骤/通过标准/用户配合表见 RUNBOOK 的“聊天、后台胶囊、小球与仅蓝牙”；下表是联测前历史累计清单，已执行子项见顶部本轮联测结果，剩余子项继续待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 最终自动回归及聊天/附件 | 新源码和构建，windows-check/android-check；Wi-Fi 双向聊天/复制、＋图片文件、超长/断连 | 检查通过、内容一致、状态真实、失败保留草稿、附件哈希一致 | 连接手机、输入与选择文件；待用户后续联测 |
| 后台胶囊 | 启用权限/服务，退主界面、拖动/输入/复制/附件、收起再展开、通知停止、权限撤回/IME/旋转/主题 | 实际双向后台收发，入口/草稿保留，停止清理，错误可恢复 | 允许必要系统权限和前后台操作；已测与待用户后续联测子项见顶部 |
| 小球/托盘/拖入/近期文件 | 新 EXE、在线手机，1/多文件拖入、系统文件选择/近期排序、多显示器/DPI、真正 Exit | 明确目标依次完成、失败停止、最新 5 文件正确、布局不裁切、Exit 清理 | 手机接收核对；待用户后续联测 |
| 可信免确认/收件点开 | 两端默认免确认、关闭后确认、重启保留、图片/PDF/缺少查看器、取消/重名/撤销 | 未知设备拒绝、哈希不绕过、直接打开或提示、未完成文件不发布 | 手机点开和解绑；待用户后续联测 |
| 仅蓝牙 | 系统配对、关闭两端 Wi-Fi，电脑仅蓝牙、手机选择/首次 QR、双向消息/附件、关蓝牙/撤销/错误 pin | endpoint bt://、无 IP 依赖、实际内容一致、失败清理且不降级 | 配对与网络开关；待用户后续联测 |

## 历史基线 · Sprint 3

- 2026-09-28 用户授权 Sprint 3，并明确双向文件 Android ↔ Windows、参考 iPhone / Mac 的灵动界面；Sprint 4–6 仍未授权。双向传输、逐次接收确认、电脑显式自动接收策略、系统选取、SHA-256 校验与不覆盖保存已实现。
- 两端文件页面、页签导航、真实进度胶囊展开/收起与取消、接收弹窗/底部面板已接入；桌面实际发布版空态和导航已目视检查，隔离浏览器夹具用于状态/动画/窄布局核对，正式客户端没有模拟在线设备。
- 自动检查：Windows 前端 2/2、Rust 11 passed / 2 ignored、TypeScript/Vite/release 构建通过；Android core 20/20、APK/lint 通过（0 errors / 17 warnings / 1 hint），测试 APK 构建通过。真实 TLS 集成验证双向 100000 字节、授权、重名、哈希失败、取消与撤销清理；Kotlin 引擎验证双向 200000 字节、存储错误恢复与旧断连隔离。新增收件设置在首次开启服务前保存/重载的回归。
- 用户随后连接 ADB 并授权操作手机：PLA-AL10 / Android 12 的 USB instrumentation OK (1 test)，双向各 100 MiB、实际保存哈希一致；无 reverse 的 Wi-Fi 正式客户端通过两端系统选择器双向各 100 MiB，实际保存哈希一致。深/浅主题、收件面板与真实进度胶囊已目视检查；修复根布局深色背景并重装 APK。指标与未测矩阵见 `docs/verification/Sprint_3_2026-09-28.md`。
- 新源码/协议/权限/持久化/生命周期/UI/开发工具的后续指导在 `.agents/skills/linkos-feature-maintenance/references/files.md`；配对指导、索引、规格与授权范围同步更新。真实密钥和绑定数据保留；未运行 ADB 修复、未改防火墙、未推送。
- Windows 服务和广播未开启，桌面预览已退出；53317 无 listener。构建 EXE/APK 位置见 RUNBOOK，产物/夹具视频/截图不提交。完成相关源码与文档后本地提交。

## Sprint 2 基线（本轮前）

- 2026-09-28：Sprint 2 已实现并完成本机验收：相机扫码绑定、固定身份 TLS 1.3 / WSS、DPAPI / Keystore、可信记录、重启重连及撤销。用户实际扫码成功；两端最终构建在无 USB reverse 的 Wi-Fi 下重连通过。详见 `docs/verification/Sprint_2_2026-09-28.md`。
- 最终检查：Windows 前端 2/2、Rust 7 passed / 1 ignored、TypeScript/Vite 和 release 构建通过；Android core 16/16、APK/lint 通过（0 errors / 17 warnings / 1 hint）；USB 真机 instrumentation 为 `OK (1 test)`。
- Android 真机遇到 OkHttp 证书链为空的问题，已补齐带 `@Keep` 的三参数信任检查入口，继续严格固定公钥和校验 SAN；手机状态栏对比度已修复并目视确认。
- 每个新增功能的源码入口、依赖、约束、更新步骤、验证与限制已登记在 `.agents/skills/linkos-feature-maintenance/references/pairing.md`；技能索引、RUNBOOK 与计划同步更新。后续功能仍标记未实现。
- 当前 Windows 连接服务与广播均停止，53317 无 listener；真实绑定记录保留。再次使用先在电脑开启连接服务，再在手机已绑定卡片点击“连接”。最新 APK 已安装，桌面最终 EXE 位于 RUNBOOK 指定位置。测试 reverse 已清理，没有重启 ADB 或新增防火墙规则。
- 本轮源码、协议、schema、指导及证据文档作为 Sprint 2 本地提交；不推送。缓存、APK/EXE、真实密钥、可信记录和截图不提交。

## Completed

- 2026-09-28 先前技能配置任务：新增项目内 `linkos-feature-maintenance` skill（`.agents/skills/linkos-feature-maintenance/SKILL.md`），覆盖发现、绑定/安全会话、UI、开发工具和后续 V1 规划功能；`AGENTS.md` 要求每次功能变更同步维护指导，`RUNBOOK.md` 登记入口。该配置任务未修改业务实现，当时 Sprint 2 尚在开发；最新状态见上方 Current。
- 该配置任务验证：skill 元数据结构、参考入口及核心源码/文档路径静态检查通过；静态场景审查覆盖发现更新、绑定协议变更和未授权后续功能。`git diff --cached --check` 通过。通用 `quick_validate.py` 因缺少 PyYAML 运行失败；未执行技能行为实验或业务构建。

- 2026-09-28：全局安装 `ios-hig-design`（wondelai/skills）、`widgetkit` 和 `activitykit`（dpearson2699/swift-ios-skills）到 `C:/Users/jacky/.codex/skills/`；三个 SKILL.md 已验证存在。`AGENTS.md` 已设为相关 UI 任务默认技能，恢复方法见 `RUNBOOK.md`。本轮仅安装与配置，没有重设计界面或改动 BLE 功能。

- 2026-09-28：Sprint 1 在本机 Windows 11 / Intel Bluetooth 与 PLA-AL10 / Android 12（API 31）组合完成 BLE 真机验收。手机实际显示 My PC、我的电脑（12 UTF-8 字节）、Windows 11 和 RSSI（观测约 -41～-47 dBm）。该记录仅证明 BLE 发现；Sprint 2 另有验证记录。
- ADB 已恢复；get-state 返回 device，APK 安装成功。只读诊断确认 WinUSB 接口已有标准 ADB GUID 和 RepairMarker=1。本轮没有重新写入注册表或重启 ADB 服务。
- 真机通过：Windows 广播重复启停、扫描去重、10 秒过期（捕获到 13 秒前/暂未发现）、30 秒自动停止、手动停止、退后台清理、旋转及恢复、高频重扫限流、扫描中关闭蓝牙及恢复、权限撤回/拒绝及从设置恢复。两端界面已目视检查。
- 修复真机发现的倒计时提示回跳：报文更新保留计时器当前提示，不再覆盖成固定 30 秒。回归先失败后通过；更新 APK 已重装并复验，系统记录扫描 30081ms 后结束。
- Windows：修正 windows-rs 0.62 的异步等待和事件回调签名；补齐桌面图标；排除 Vite 对 Rust 构建目录的监听，解决 EBUSY。生成 Cargo.lock，忽略 Tauri 自动生成的 schemas。
- Windows 实际检查：前端测试 2/2、TypeScript/Vite、Rust 协议测试 2/2、`windows-build` 均通过。调试版和独立发布版可运行。蓝牙关闭错误、用户开启蓝牙后的真实 Started 状态、调试版停止广播与按钮恢复已经验证；桌面视觉已查看。
- Android：SDK Platform 36 revision 2 / Build Tools 35.0.0 已按既有许可安装；Gradle 包超时后经官方地址续传并校验 SHA-256。构建脚本新增读取已有 HTTP(S)_PROXY 供 Gradle 使用，解决 Kotlin 编译器下载直连 GitHub 超时。
- Android 实际检查：`:core:test :app:assembleDebug :app:lintDebug` 再次成功；核心测试 9/9，lint 0 errors / 10 warnings。启动失败释放、停止失败回调隔离、旧错误隔离测试保留。最新 APK 已安装。
- 验证记录：`docs/verification/Sprint_1_2026-09-28.md`；生成截图与脱敏诊断保存在忽略的 `artifacts/2026-09-28/`。

## Next

1. 用户稍后提供手机并开始联测时，先核对当前构建，按上方累计清单执行自动回归与实际两端验收；发现问题逐项修复/记证据。此前 Sprint 3 USB/Wi-Fi 结果保留，不能替代新增行为。
2. 扩展设备矩阵时重复 `RUNBOOK.md` 的真机验收；当前结果不代表全部 Android 厂商/版本或 Windows 蓝牙驱动。

## Needs investigation

- 无适配器/不支持广播的硬件、Windows 广播中硬件异常中断尚未进行真机验证。
- 快速旋转会停止扫描，并可能触发已有 10 秒重扫间隔提示；等待后可重扫。这是当前生命周期与限流策略，本轮未改动。
- Android 新构建 lint 结果见当前 verification；Sprint 3 历史为 17 warnings / 1 hint、0 errors。持久化公开信任身份，已排除数据库与设置备份，避免 Keystore 私钥与恢复记录不一致。不为消除版本提示扩大依赖升级范围。
- Sprint 2 未测矩阵：更多 OS/厂商、横屏/最大字体/读屏、真机存储损坏/磁盘满、相机过期提示、离线撤销超时及异常网络。Sprint 3 已核对桌面窄布局并采用小块二进制文件消息；Android 限制仍发生在 OkHttp 完成组帧后，恶意巨帧网络层限制尚待加固。
- `neverForLocation` 在本机组合能接收当前广播；其他设备未验证。

## Other

- 解耦复查通过（限改动及直接调用链）：发现协议保持不变；配对协议独立。Controller 拥有状态及取消代数，UI 消费只读 StateFlow；Windows 系统适配器不依赖 UI，Tauri 组合依赖并返回快照。会话、身份、存储各有独立入口，最终复查见 Sprint 2 验证记录。
- 手机蓝牙、附近设备权限已开启；旋转设置恢复原值（自动旋转 1、user_rotation 0）。Windows 测试广播已停止。不要重跑已恢复的 ADB 修复；ADB 是共享服务。
- 手机 svc bluetooth 命令触发厂商 AppOps 异常并返回非零，但蓝牙实际完成切换；已通过界面和重新发现确认结果。异常栈来自 com.android.commands.svc，未观察到 LinkOS 崩溃。
- WSS/QR/信任及历史双向文件完成记录中的本机验收；聊天/后台悬浮/仅蓝牙等新增源码入口已实现、待联测，输入/通知镜像未实现。BLE 元数据不可信，0xFFFF 只用于内部开发测试。
- 工具链、构建缓存、APK/EXE、诊断、截图不提交；图标 PNG/ICO 是必需的源资产，应随 SVG 提交。
- 仅本地提交相关工作，不推送、不发布。
