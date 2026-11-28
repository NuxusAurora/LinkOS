# LinkOS 0.2.36 / Android code39

正式候选 `b8efb2e5840280b2b1a888b94a125e7c89865c1e`，基线 main `37f590b920074ed4c82a72f3853a5b3896f8f719`。包含两台 Android 设备通过蓝牙绑定与重连，Windows 安装包内置同版 Android 更新包。公告唯一源为 [0.2.36](../releases/0.2.36.md)。

## 发布前验证

- #1425 固定版本输入通过。Kotlin 214、Rust 291（另 30 项环境专用用例按既有配置跳过）、Node 39、Python 26 项通过。Windows C++ 组件、TypeScript/Vite、NSIS 和原签名通过。Android 双 APK 构建成功，lint 0 错误、57 警告、6 提示。
- Android Studio Emulator 37.1.11 / AOSP Android 16 x86_64、`emulator-5580`。从公开 0.2.35 同签覆装到 0.2.36，关闭 Wi-Fi 的 `AndroidPeerBluetoothDeviceTest` 通过。恢复 Wi-Fi 后 `PackageDeltaDeviceTest`、`ReleaseNotesDeviceTest`、`UpdateSettingsDeviceTest` 共 4 项通过。实际重建 APK、原证书集合、包名/code39、错误摘要清理、公告与设置通过。测试包 SHA-256 `2eea1778f1442b026c6b0469a57145ac54681f242ee54f237dbc5ff049dc256c`。
- Windows 用 Rust 实际验证 Tauri 原签名、签名版本、篡改拒绝及精确 0.2.35 差分重建。包内 EXE SHA-256 `6fd10a1f70ceb263072a570f51762225bdb3fff98b6022e3b3b7c577e705e3dd`，和原二进制仅 Tauri NSIS 标记 `UNK→NSS` 三字节不同。按实际提取 EXE 启动，隔离实例的 state 目录内 `/v1/update` 报 0.2.36 且更新禁用。两原生组件字节一致，测试实例和本轮 AVD 均已停止。首次比较要求 EXE 完全相同和读取隔离实例外层状态目录的判定已纠正。
- 限定解耦检查通过。版本字段、内置手机包与公告继续走原构建工具，双端签名、差分及官网发布器职责无扩张。被测 9 个发版输入清单 SHA-256 `ee930c70313f7cd2f9d6679c332824e94e573baee4d17677218a7d12c02d44fe7`。

| 载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| LinkOS-0.2.36-setup.exe | 19565851 | 8825ddea6affa1a44b22ef2f8f1fe042862cdae432d6fbb847c6a60319099e07 |
| LinkOS.apk | 41478115 | 59667a136a1bde9cb598908e97d8078a50dcf581767b546ce0f963253606ffb2 |
| windows-from-0.2.35.ldp | 19522529 | 6fc5942427acadd46f4f6da9f815f56de3c133c86849e51335264daa7716af41 |
| android-from-0.2.35.ldp | 861190 | d7478f770a5503deb48ee35fd8c11864ac89561d91a695534a4e606eb502e97c |

精确公开 0.2.35 基线完整 SHA-256 为 Windows `cda893cf0730c33797f113700deeb963f915fd8e7c46d045295034c7ea982109`、Android code38 `9aef7c7eed448084ddee6a3e7da71eb09202dc82a48802f244e25310508dd5fd`。

## 官网状态

- #1426 导出包并完成私有暂存。整包下载超时后，使用 HTTPS 分段验证完整基线。暂存上传遇到连接中断及尾部重复写入，后续每次使用独立传输文件、按 SHA-256 逐块读取并封存已匹配前缀。服务器从精确公开 0.2.35 双端重建安装包，并由原发布器校验完整文件集合。
- #1427 固定 `8aef245` 快进本地 main。#1428 于 2026-11-28 使用原主发布器和公告发布器各一次，均成功。公网 5 份 JSON 清单、两完整包与两差分的全部字节 SHA-256，以及主页版本化入口、两下载链接和新旧公告通过。公告页 SHA-256 `928027869a77a64622233d851cf914298103298109f5404010cf3f921cc7f1a0`，原公告页 `ff79df4810849204d94a4e06c637244e905e760442bc1308b5bec8d499c52e73`。
- 下载：[Windows x64](https://space.nuxusaurora.com/updates/linkos/windows/0.2.36/LinkOS-0.2.36-setup.exe) · [Android 12+](https://space.nuxusaurora.com/updates/linkos/android/39/LinkOS.apk) · [官网公告](https://space.nuxusaurora.com/projects/linkos/updates/)。
- 清理：服务器删除本轮专用私有暂存、分片和回滚副本 93 文件、169,494,780 逻辑字节。本机先清理 9,877 文件、2,526,257,598 逻辑字节的独立构建和测试目录。自动审批未允许删除剩余发布缓存，当前保留 135 文件、104,946,956 逻辑字节，目录为本轮 worktree 的 `.builds/release-036-20261128`。共享依赖只解除联接，正式下载载荷保留。

真机蓝牙及实体手机覆盖更新以 [RD-118](Real_Device_Pending.md#rd-118-两台-android-蓝牙配对与重连2026-11-28) 和原更新清单 RD-059/060/066 为准。
