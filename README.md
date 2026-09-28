# LinkOS

面向 Android 12+ 与 Windows 10/11 的个人设备协作项目。局域网优先，无云依赖。

当前范围为 **Sprint 1–2**：BLE 发现、扫码绑定、WSS 安全会话、可信记录与解绑。Sprint 1 已有本机真机验收；Sprint 2 的自动测试、USB 真机互通、实际扫码及 Wi-Fi 重启重连已通过，覆盖范围见 [验证记录](docs/verification/Sprint_2_2026-09-28.md)。文件、剪贴板、远控与通知尚未实现。

- 开发规格与审查：[docs/LinkOS_V1_Spec.md](docs/LinkOS_V1_Spec.md)
- 实施边界：[docs/plans/Sprint_1.md](docs/plans/Sprint_1.md)
- 绑定计划：[docs/plans/Sprint_2.md](docs/plans/Sprint_2.md)
- 功能更新技能：[linkos-feature-maintenance](.agents/skills/linkos-feature-maintenance/SKILL.md)
- 环境、命令与验收：[RUNBOOK.md](RUNBOOK.md)
- 当前状态与续做入口：[HANDOFF.md](HANDOFF.md)

开发时使用 0xFFFF 内部测试 Manufacturer ID，不能作为生产分配发布。发现报文不可信，发现不表示绑定或连接。
