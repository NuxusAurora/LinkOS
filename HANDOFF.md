# Handoff

## Completed

- 2026-09-28：新增项目内 `linkos-feature-maintenance` skill（`.agents/skills/linkos-feature-maintenance/SKILL.md`），覆盖发现、绑定/安全会话、UI、开发工具和后续 V1 规划功能；`AGENTS.md` 要求每次功能变更同步维护指导，`RUNBOOK.md` 登记入口。本轮未修改业务实现；Sprint 2 已有未提交开发文件，不能视为完整交付或真机验收。
- 本轮验证：skill 元数据结构、参考入口及核心源码/文档路径静态检查通过；静态场景审查覆盖发现更新、绑定协议变更和未授权后续功能。`git diff --cached --check` 通过。通用 `quick_validate.py` 因缺少 PyYAML 运行失败；未执行技能行为实验或业务构建，本轮不改变运行代码。

- 2026-09-28：全局安装 `ios-hig-design`（wondelai/skills）、`widgetkit` 和 `activitykit`（dpearson2699/swift-ios-skills）到 `C:/Users/jacky/.codex/skills/`；三个 SKILL.md 已验证存在。`AGENTS.md` 已设为相关 UI 任务默认技能，恢复方法见 `RUNBOOK.md`。本轮仅安装与配置，没有重设计界面或改动 BLE 功能。

- 2026-09-28：Sprint 1 在本机 Windows 11 / Intel Bluetooth 与 PLA-AL10 / Android 12（API 31）组合完成 BLE 真机验收。手机实际显示 My PC、我的电脑（12 UTF-8 字节）、Windows 11 和 RSSI（观测约 -41～-47 dBm）。仅证明 BLE 发现；Sprint 2–6 未实施。
- ADB 已恢复；get-state 返回 device，APK 安装成功。只读诊断确认 WinUSB 接口已有标准 ADB GUID 和 RepairMarker=1。本轮没有重新写入注册表或重启 ADB 服务。
- 真机通过：Windows 广播重复启停、扫描去重、10 秒过期（捕获到 13 秒前/暂未发现）、30 秒自动停止、手动停止、退后台清理、旋转及恢复、高频重扫限流、扫描中关闭蓝牙及恢复、权限撤回/拒绝及从设置恢复。两端界面已目视检查。
- 修复真机发现的倒计时提示回跳：报文更新保留计时器当前提示，不再覆盖成固定 30 秒。回归先失败后通过；更新 APK 已重装并复验，系统记录扫描 30081ms 后结束。
- Windows：修正 windows-rs 0.62 的异步等待和事件回调签名；补齐桌面图标；排除 Vite 对 Rust 构建目录的监听，解决 EBUSY。生成 Cargo.lock，忽略 Tauri 自动生成的 schemas。
- Windows 实际检查：前端测试 2/2、TypeScript/Vite、Rust 协议测试 2/2、`windows-build` 均通过。调试版和独立发布版可运行。蓝牙关闭错误、用户开启蓝牙后的真实 Started 状态、调试版停止广播与按钮恢复已经验证；桌面视觉已查看。
- Android：SDK Platform 36 revision 2 / Build Tools 35.0.0 已按既有许可安装；Gradle 包超时后经官方地址续传并校验 SHA-256。构建脚本新增读取已有 HTTP(S)_PROXY 供 Gradle 使用，解决 Kotlin 编译器下载直连 GitHub 超时。
- Android 实际检查：`:core:test :app:assembleDebug :app:lintDebug` 再次成功；核心测试 9/9，lint 0 errors / 10 warnings。启动失败释放、停止失败回调隔离、旧错误隔离测试保留。最新 APK 已安装。
- 验证记录：`docs/verification/Sprint_1_2026-09-28.md`；生成截图与脱敏诊断保存在忽略的 `artifacts/2026-09-28/`。

## Uncommitted

- 进入本轮前已存在 Sprint 2 的构建配置、Rust/Kotlin 绑定实现、配对协议、向量生成器和计划改动；保留在工作树，本轮文档提交不包含这些业务开发文件。AGENTS 中既有的 Sprint 2 授权及配对契约规则也保留为未提交改动。

## Next

1. 当前授权 Sprint 1–2（2026-09-28 已授权 Sprint 2，见 AGENTS 和 `docs/plans/Sprint_2.md`）。继续以磁盘源码确认 Sprint 2 实施进度，完成两端接入及验证；Sprint 3–6 仍需用户扩展授权。
2. 扩展设备矩阵时重复 `RUNBOOK.md` 的真机验收；当前结果不代表全部 Android 厂商/版本或 Windows 蓝牙驱动。

## Needs investigation

- 无适配器/不支持广播的硬件、Windows 广播中硬件异常中断尚未进行真机验证。
- 快速旋转会停止扫描，并可能触发已有 10 秒重扫间隔提示；等待后可重扫。这是当前生命周期与限流策略，本轮未改动。
- Android lint 保留 10 项警告：7 项依赖/工具版本建议，另有 ScanCallback IntDef 数值、Android 12 备份规则、KTX Uri 用法。当前没有持久业务数据；不为消除更新提示扩大依赖升级范围。
- `neverForLocation` 在本机组合能接收当前广播；其他设备未验证。

## Other

- 解耦复查通过（限本轮及直接调用链）：协议格式未变；倒计时与扫描窗口仍由 Controller 拥有，UI 消费只读 StateFlow，ScanSource/时钟注入、generation 隔离和停止清理保持不变。Windows 系统适配器不依赖 Tauri/UI，UI 通过命令读快照。
- 手机蓝牙、附近设备权限已开启；旋转设置恢复原值（自动旋转 1、user_rotation 0）。Windows 测试广播已停止。不要重跑已恢复的 ADB 修复；ADB 是共享服务。
- 手机 svc bluetooth 命令触发厂商 AppOps 异常并返回非零，但蓝牙实际完成切换；已通过界面和重新发现确认结果。异常栈来自 com.android.commands.svc，未观察到 LinkOS 崩溃。
- 没有 WSS/QR/信任/文件/剪贴板/输入/通知功能。BLE 元数据不可信，0xFFFF 只用于内部开发测试。
- 工具链、构建缓存、APK/EXE、诊断、截图不提交；图标 PNG/ICO 是必需的源资产，应随 SVG 提交。
- 仅本地提交相关工作，不推送、不发布。
