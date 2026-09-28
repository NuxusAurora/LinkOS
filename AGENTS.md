# LinkOS

## 项目功能更新技能（必读）

- 本项目代理说明统一使用本文件 `AGENTS.md`，不另建 `agent.md`，避免规则分叉。
- 新增、修改、修复或重构任何功能前，读取 `.agents/skills/linkos-feature-maintenance/SKILL.md`，再按其索引读取对应功能指导。
- 所有功能都必须留下可供后续更新的 skill 指导，包括协议、状态机、系统适配、UI、持久化和开发工具；规划功能明确标记未实现。
- 每次功能变更同步维护对应指导：源码入口、依赖边界、关键约束、更新步骤、验证方法、当前证据与限制。新增功能在技能索引登记；删除或迁移功能同步移除旧入口。
- skill 是更新指导，不替代磁盘源码、协议契约、授权范围或验收证据。交付前检查指导覆盖本轮全部功能，并更新 `HANDOFF.md`、`RUNBOOK.md`。

## 项目基线

- 开发基线：`docs/LinkOS_V1_Spec.md`；当前授权 Sprint 1–3；用户另授权聊天、手机后台悬浮胶囊、电脑悬浮小球/拖入发送、最近 5 文件与目录浏览、仅蓝牙及可信设备免接收确认。具体范围见 `docs/plans/Chat_Bluetooth.md`；其他 Sprint 4–6 规划不构成授权。Sprint 3 本机 USB/Wi-Fi 双向 100 MiB 已通过。
- 先读 `HANDOFF.md`、`RUNBOOK.md` 和相关计划 `docs/plans/Sprint_1.md` / `docs/plans/Sprint_2.md` / `docs/plans/Sprint_3.md`。
- Android 原生 Kotlin / Compose；Windows Tauri 2 / Rust / TypeScript。
- BLE 发现是不可信输入，不能授予文件、剪贴板、通知或远控权限。
- 协议变更同时更新对应 `protocol/*-v1.json`、Rust/Kotlin 实现和交叉测试；BLE、绑定、文件、聊天、仅蓝牙契约分别为 discovery-v1、pairing-v1、transfer-v1、chat-v1、bluetooth-session-v1.json。
- 状态通过只读快照向 UI 暴露；系统适配器不依赖 UI。
- 不加入模拟在线设备，不把编译成功描述为真机成功。
- 不使用子代理，除非用户明确要求。
- 完成后更新交接、运行文档，验证并提交本轮相关文件；不推送。

## 默认测试策略

- 没有已连接、可用于本轮验收的手机时，默认暂缓测试（包括自动测试、真机测试和双端联调），先完成开发及必要的静态检查或编译构建。用户明确要求单独执行某项测试时，按该次要求处理。
- 无手机连接不作为启动设备测试脚本、反复等待/轮询手机、重启 ADB 或修复驱动的理由；不以模拟设备或历史真机结果代替本轮验收。
- 每轮交付主动提出后续测试需求：本轮受影响功能、准备条件、操作步骤/命令、通过标准及需要用户配合的操作；同步记录在 `HANDOFF.md`，标记“待用户后续联测”。清单格式与执行入口见 `RUNBOOK.md` 的“默认测试策略与后续联测”。
- 用户后续连接手机并开始联测时，按累计清单执行，逐项记录通过、失败或仍未测试；静态检查、构建、自动测试与真机/视觉结果分别报告，未测试功能不得声称验收通过。

## 默认 UI 设计技能

- 新增或修改 UI 时，默认读取并使用 `C:/Users/jacky/.codex/skills/ios-hig-design/SKILL.md`，指导卡片、字体、间距、颜色、层级和交互。
- 小组件式卡片、尺寸适配、刷新和交互状态设计，默认读取 `C:/Users/jacky/.codex/skills/widgetkit/SKILL.md` 及相关参考文件。
- 实时状态、倒计时、进度或灵动岛式展开/收起设计，默认读取 `C:/Users/jacky/.codex/skills/activitykit/SKILL.md` 及相关参考文件。
- 将适用原则落实到 Compose / Tauri；Apple API、Xcode 和 entitlements 要求仅适用于 Apple 平台，不改变技术栈或 Sprint 授权范围。
- 用户明确指定其他视觉方向时，以用户指示为准。技能缺失时报告缺失，不声称已经使用；恢复方法见 `RUNBOOK.md`。
