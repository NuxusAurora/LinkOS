# LinkOS

- 开发基线：`docs/LinkOS_V1_Spec.md`；当前授权范围：Sprint 1。
- 先读 `HANDOFF.md`、`RUNBOOK.md` 和 `docs/plans/Sprint_1.md`。
- Android 原生 Kotlin / Compose；Windows Tauri 2 / Rust / TypeScript。
- BLE 发现是不可信输入，不能授予文件、剪贴板、通知或远控权限。
- 协议变更同时更新 `protocol/discovery-v1.json`、Rust/Kotlin 实现和交叉测试。
- 状态通过只读快照向 UI 暴露；系统适配器不依赖 UI。
- 不加入模拟在线设备，不把编译成功描述为真机成功。
- 不使用子代理，除非用户明确要求。
- 完成后更新交接、运行文档，验证并提交本轮相关文件；不推送。

## 默认 UI 设计技能

- 新增或修改 UI 时，默认读取并使用 `C:/Users/jacky/.codex/skills/ios-hig-design/SKILL.md`，指导卡片、字体、间距、颜色、层级和交互。
- 小组件式卡片、尺寸适配、刷新和交互状态设计，默认读取 `C:/Users/jacky/.codex/skills/widgetkit/SKILL.md` 及相关参考文件。
- 实时状态、倒计时、进度或灵动岛式展开/收起设计，默认读取 `C:/Users/jacky/.codex/skills/activitykit/SKILL.md` 及相关参考文件。
- 将适用原则落实到 Compose / Tauri；Apple API、Xcode 和 entitlements 要求仅适用于 Apple 平台，不改变技术栈或 Sprint 授权范围。
- 用户明确指定其他视觉方向时，以用户指示为准。技能缺失时报告缺失，不声称已经使用；恢复方法见 `RUNBOOK.md`。
