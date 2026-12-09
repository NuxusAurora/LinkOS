# LinkOS 0.2.43 / Android code46

候选源码 `4d30a69249e901597244301202ba7f2a17c9b6a9`，包含无线通道交接和蓝牙聊天。Windows USB 升级目标与 Android code46 一致。签名仍使用既有 Android 签名身份和 Windows 更新公钥。

- #1597 通过 Android 核心 215 项、双 APK、API36 从 0.2.42/code45 同签覆盖后的更新仪器 4 项，及 Windows Node 40 项、TypeScript/Vite、USB 升级 Rust 8 项、Python 21 项。Android 与 Windows 均从正式 0.2.42 载荷重建新签名包。Windows 实际差分在生产 Rust 解析器上通过，篡改后签名拒绝。
- 签名 NSIS 内 EXE SHA-256 为 `f9078a6927ce6e59ad7a710f2a39c93732d8c8aa6fefc32fdfa45f1f9da7e6cb`，隔离 API 返回 0.2.43。与未打包 EXE 的三字节差异为 Tauri 写入的 NSIS 类型标记。
- 精确旧包经源站原有中继读出并核对 0.2.42 发布记录 SHA-256。公网全量和若干范围请求遇到超时，已基于正确旧包完成候选重建。实体换路按 [RD-138](Real_Device_Pending.md#rd-138--wi-fi-与蓝牙切换待用户集中真机测试) 验收。

| 签名候选载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| Windows NSIS | 20468694 | `4ef8661840007c78b7eb768bf5121337410a54d253cfd5e15bbedaef6197a915` |
| Android APK | 42583663 | `790bfc72b0878d3443c865eb3d990c38343664401cff695e9befb34cb2d364df` |
| Windows 0.2.42 差分 | 20425734 | `e3c43ce663488e9464dd8133ff711120d45d4480369a1bd4603fbbc2783e1d2e` |
| Android 0.2.42 差分 | 598535 | `fbb35883956a50de5f76fb30bc2288a406a936a1fa59fb97c84803efbafb47c5` |

#1598 将已测试的候选快进至本地 main。#1599 经现有 LA2 SSH 中继将差分传至 `jackysvr1` 私有目录 `/home/jacky/linkos-release-043-20261208`，以源站正式 0.2.42 文件重建双端完整包并核对全部 11 项 SHA-256。正式发布和公网核验待源站 sudo 授权。构建、下载副本及隔离测试资料已清理 11,733 个文件、2,708,679,149 逻辑字节，发布目录和脚本保留用于续接。
