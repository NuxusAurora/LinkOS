# Handoff

## 当前默认 · 测试安排（2026-09-28）

- 用户要求已写入 `AGENTS.md` 的“默认测试策略”，具体流程和测试需求格式见 `RUNBOOK.md` 的“默认测试策略与后续联测”；功能维护技能同步引用。无已连接且可用于验收的手机时默认暂缓测试，继续开发及必要静态检查/构建，每轮主动提出清单，标记“待用户后续联测”。用户明确要求的单项测试按该次要求处理。
- 本轮仅更新项目规则与维护文档，未运行应用测试、构建或手机操作；本轮没有新增需手机验证的业务行为。文档 diff 与规则一致性已静态核对；通用 `quick_validate.py` 因当前 Python 缺少 PyYAML 未能运行，未据此声称完整 skill 校验通过。
- 后续功能交付时，将具体测试需求按 RUNBOOK 格式追加到本文件，保留累计未完成项；用户连接手机并开始联测后逐项执行、登记结果，历史 Sprint 通过记录不作为新改动的验收证据。
- 本轮开始时工作树已有聊天、Android 生命周期/文件适配及 Windows 会话/可信策略等源码和协议改动，属于既有开发工作；保留且不纳入本轮文档提交，也不据此认定这些功能完成。

## Current · Sprint 3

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

1. Sprint 3 USB/Wi-Fi 双向 100 MiB 与系统选择器补测已通过；用户新授权两端聊天小窗、手机退主界面后台悬浮胶囊、仅蓝牙模式及可信设备自动接收，进入后续实现。其余 Sprint 4–6 功能没有自动授权。
2. 扩展设备矩阵时重复 `RUNBOOK.md` 的真机验收；当前结果不代表全部 Android 厂商/版本或 Windows 蓝牙驱动。

## Needs investigation

- 无适配器/不支持广播的硬件、Windows 广播中硬件异常中断尚未进行真机验证。
- 快速旋转会停止扫描，并可能触发已有 10 秒重扫间隔提示；等待后可重扫。这是当前生命周期与限流策略，本轮未改动。
- Android 当前 lint 为 17 warnings / 1 hint、0 errors，分类见 Sprint 2 验证记录。持久化公开信任身份，已排除数据库与设置备份，避免 Keystore 私钥与恢复记录不一致。不为消除版本提示扩大依赖升级范围。
- Sprint 2 未测矩阵：更多 OS/厂商、横屏/最大字体/读屏、真机存储损坏/磁盘满、相机过期提示、离线撤销超时及异常网络。Sprint 3 已核对桌面窄布局并采用小块二进制文件消息；Android 限制仍发生在 OkHttp 完成组帧后，恶意巨帧网络层限制尚待加固。
- `neverForLocation` 在本机组合能接收当前广播；其他设备未验证。

## Other

- 解耦复查通过（限改动及直接调用链）：发现协议保持不变；配对协议独立。Controller 拥有状态及取消代数，UI 消费只读 StateFlow；Windows 系统适配器不依赖 UI，Tauri 组合依赖并返回快照。会话、身份、存储各有独立入口，最终复查见 Sprint 2 验证记录。
- 手机蓝牙、附近设备权限已开启；旋转设置恢复原值（自动旋转 1、user_rotation 0）。Windows 测试广播已停止。不要重跑已恢复的 ADB 修复；ADB 是共享服务。
- 手机 svc bluetooth 命令触发厂商 AppOps 异常并返回非零，但蓝牙实际完成切换；已通过界面和重新发现确认结果。异常栈来自 com.android.commands.svc，未观察到 LinkOS 崩溃。
- WSS/QR/信任及双向文件已实现且完成本机 USB/Wi-Fi 双向 100 MiB；聊天/后台悬浮/仅蓝牙为新授权待实现范围，输入/通知镜像未实现。BLE 元数据不可信，0xFFFF 只用于内部开发测试。
- 工具链、构建缓存、APK/EXE、诊断、截图不提交；图标 PNG/ICO 是必需的源资产，应随 SVG 提交。
- 仅本地提交相关工作，不推送、不发布。
