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

#1426 导出包与服务器私有暂存通过。整包下载超时后用 HTTPS 分段校验完整基线。暂存上传发生连接中断和尾部重复，使用独立尝试文件逐块校验并封存已匹配前缀，完成后从服务器精确的公开基线重建双端包，并由原发布器校验全部文件。待正式发布。本地已删除测试与构建中间产物 9,877 个文件、2,526,257,598 逻辑字节。发布完成后清理剩余包与暂存。

真机蓝牙及实体手机覆盖更新以 [RD-118](Real_Device_Pending.md#rd-118-两台-android-蓝牙配对与重连2026-11-28) 和原更新清单 RD-059/060/066 为准。
