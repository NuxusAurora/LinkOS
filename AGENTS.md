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
