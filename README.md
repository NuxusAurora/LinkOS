# LinkOS

面向 Android 12+ 与 Windows 10/11 的个人设备协作项目。局域网优先，无云依赖。

## 下载与更新

[GitHub Releases](https://github.com/NuxusAurora/LinkOS/releases) 提供公开的版本说明和安装包，无需登录 Space。请在对应版本的 Assets 下选择 Windows x64 安装程序（`.exe`）或 Android 安装包（`.apk`），可用同一版本的 `SHA256SUMS.txt` 核对文件。

GitHub 和官网的发布进度可能不同。已安装 LinkOS 的用户可在应用内选择「检查更新」。[官网 0.2.46 下载与更新说明](docs/releases/0.2.46.md)包含两台 Windows 电脑直接互传文件的使用方法。

## 开发与验证

早期版本的 BLE 发现、扫码绑定和 WSS 安全会话验证见 [Sprint 2 验证记录](docs/verification/Sprint_2_2026-09-28.md)。

- 开发规格与审查：[docs/LinkOS_V1_Spec.md](docs/LinkOS_V1_Spec.md)
- 实施边界：[docs/plans/Sprint_1.md](docs/plans/Sprint_1.md)
- 绑定计划：[docs/plans/Sprint_2.md](docs/plans/Sprint_2.md)
- 功能更新技能：[linkos-feature-maintenance](.agents/skills/linkos-feature-maintenance/SKILL.md)
- 环境、命令与验收：[RUNBOOK.md](RUNBOOK.md)
- 当前状态与续做入口：[HANDOFF.md](HANDOFF.md)

开发时使用 0xFFFF 内部测试 Manufacturer ID，不能作为生产分配发布。发现报文不可信，发现不表示绑定或连接。
