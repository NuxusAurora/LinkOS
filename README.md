# LinkOS

面向 Android 12+ 与 Windows 10/11 的个人设备协作项目。局域网优先，无云依赖。

当前为 **Sprint 1 开发检查点，尚未完成原生构建及真机验收**。已写入 Windows BLE 广播、Android 前台扫描及设备列表源码；绑定、文件、剪贴板、远控、通知留待后续 Sprint。

- 开发规格与审查：[docs/LinkOS_V1_Spec.md](docs/LinkOS_V1_Spec.md)
- 实施边界：[docs/plans/Sprint_1.md](docs/plans/Sprint_1.md)
- 环境、命令与验收：[RUNBOOK.md](RUNBOOK.md)
- 当前状态与续做入口：[HANDOFF.md](HANDOFF.md)

开发时使用 0xFFFF 内部测试 Manufacturer ID，不能作为生产分配发布。发现报文不可信，发现不表示绑定或连接。
