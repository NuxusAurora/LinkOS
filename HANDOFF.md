# Handoff

## 当前默认 · 测试安排（2026-09-28）

- 用户要求已写入 `AGENTS.md` 的“默认测试策略”，具体流程和测试需求格式见 `RUNBOOK.md` 的“默认测试策略与后续联测”；功能维护技能同步引用。无已连接且可用于验收的手机时默认暂缓测试，继续开发及必要静态检查/构建，每轮主动提出清单，标记“待用户后续联测”。用户明确要求的单项测试按该次要求处理。
- 最近的规则文档提交 f57a18c 仅更新默认测试策略，当时保留既有开发源码；当前业务实现状态见下方追加功能。本轮新测试源码继续保留供用户后续联测执行，不因编译成功声称通过。
- 后续功能交付时，将具体测试需求按 RUNBOOK 格式追加到本文件，保留累计未完成项；用户连接手机并开始联测后逐项执行、登记结果，历史 Sprint 通过记录不作为新改动的验收证据。
- 当前用户最新安排“先做实现，稍后再测”：不等待/轮询手机，不安装、不操作手机或继续运行自动测试；仅必要编译/静态检查。此前阶段已执行的测试如实另记，不代表最终源码回归结果。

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
- 手机所有权迁至 LinkApplication/LinkRuntime，Activity/ViewModel 不再在后台服务活跃时关闭连接。隐藏胶囊仍运行，从通知恢复/停止；强行停止/OEM 杀进程无持续收发保证。电脑关闭主窗驻留托盘，真正 Exit 清理服务。
- 自动接收保留密码学身份、撤销与文件 SHA-256 校验；Windows 旧空权限按本轮要求默认自动，关闭持久化 files_require_confirmation，旧客户端不可读取新标记。手机偏好默认自动，可关闭恢复原确认面板。未知设备不能自动接收。
- 聊天每设备内存 200 条、2048 字节、ACK 30 秒；未送达不自动重发/离线排队，退出进程丢弃，不读取短信或自动同步剪贴板。移除可信记录清除其内存聊天。仅蓝牙模式不建 IP listener，系统配对后仍严格验证原公钥。
- 收件列表只查询本包已发布文件，最近 50 个；图片/文档用合适查看应用直接打开，缺少应用明确提示。近期文件只读 Desktop/Documents/Downloads 元数据，20000 项/深度 6、跳过系统/重解析点，达到边界明确标记；用户点选/拖入才发送。
- 核对实际调用链的解耦复查通过，限本次改动与直接调用方：通用 SessionExtension/Router→业务控制器；Application 组合、Service 拥有悬浮资源；Rust RFCOMM 字节流→TLS/认证→独立 chat/transfer；UI 只消费快照/命令。平台行为仍待实机验证，不将结构复查等同功能验收。
- 阶段性历史检查为 Windows 前端 2 项、Rust 13 项通过/2 个设备主机忽略；Android core 21 项通过。这早于最终蓝牙与收尾。最终 windows-compile / windows-build / android-build 均通过（不执行测试）；APK lint 0 errors / 19 warnings / 2 hints，产物 SHA 见本轮 verification。新 APK 未安装；仅蓝牙/后台和最终 UI 未验收。
- 指导覆盖 `.agents/skills/linkos-feature-maintenance/references/chat-bluetooth.md` 及 files/pairing/features，RUNBOOK 登记入口和操作，计划/规格/协议同步。相关源码和文档本地提交，不推送，生成 EXE/APK、缓存、真实身份/信任和截图不提交。

## 待用户后续联测

完整准备条件/步骤/通过标准/用户配合表见 RUNBOOK 的“聊天、后台胶囊、小球与仅蓝牙”；所有下列项当前为待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 最终自动回归及聊天/附件 | 新源码和构建，windows-check/android-check；Wi-Fi 双向聊天/复制、＋图片文件、超长/断连 | 检查通过、内容一致、状态真实、失败保留草稿、附件哈希一致 | 连接手机、输入与选择文件；待用户后续联测 |
| 后台胶囊 | 启用权限/服务，退主界面、输入/复制/附件、隐藏恢复、通知停止、权限撤回/IME/旋转/主题 | 实际双向后台收发，停止清理，错误可恢复 | 允许必要系统权限和前后台操作；待用户后续联测 |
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
