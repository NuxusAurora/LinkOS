# LinkOS 0.2.35 / Android code38

候选源码 19f84cc1ea6a0d83f85d6c34d9f322def631100a，基线 main d7130c1。包含单文件 100 GB 与电脑通知快捷回复、经手机确认的投屏接续。公告唯一源为 [0.2.35](../releases/0.2.35.md)。

## 发布前验证

- 第一阶段 #1415 通过。官方 LinkOS_API36 / emulator-5580，Android 16 AOSP x86_64。PackageDeltaDeviceTest、ReleaseNotesDeviceTest、UpdateSettingsDeviceTest 共 4 项通过，实际 0.2.34→0.2.35 差分重建 APK、原签名集合、包名、版本/code38 与错误摘要清理通过。
- #1414 的生产源码输入摘要 fdc3cef3477b12349321b6510e813df9fb0e26f30259ddb43e918be78531187d 与 #1415 相同。应用 APK、NSIS 和两差分字节一致。Rust 291 项、Kotlin 212 项、Node 39 项和 Python 发布/路由/差分/公告 26 项通过。双 APK、TypeScript/Vite、原生组件、签名 NSIS 构建成功。Android lint 为 0 错误、57 警告和 6 提示。
- Windows 由正式签名安装器提取运行。包内 EXE SHA-256 5c14075a223bc7fe073e51d16425611848dc328fb26e9dfb66e24b9dc1ade835，隔离实例的 /v1/update 报 0.2.35 且测试自动更新禁用。两原生组件与构建输出相同。产品 Rust 实测签名版本、篡改拒绝和精确差分重建各 1 项通过。
- #1413 的公告回归要求 Wi-Fi 关键词，补充实际支持的连接方式后重跑。#1414 外部目录夹具引发 EACCES，公告和设置其余 3 项通过。#1415 仅将 APK 差分夹具移到应用私有 files/release-delta，使用 ADB run-as 写入已验证的 base.apk、delta.json、from-0.2.34.ldp。最终仪器 APK SHA-256 5cbbd20fc2e80c8f821a026bba399fd1d337030e1c4ea06bc662a5aca44e8496。测试应用、模拟器、Windows 隔离实例均已停止。
- 限定解耦检查通过。版本只由既有构建配置负责，签名及差分继续由既有构建/校验工具负责；发布使用固定候选和原网站发布器。

| 载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| LinkOS_0.2.35_x64-setup.exe | 19539304 | cda893cf0730c33797f113700deeb963f915fd8e7c46d045295034c7ea982109 |
| LinkOS.apk | 41412048 | 9aef7c7eed448084ddee6a3e7da71eb09202dc82a48802f244e25310508dd5fd |
| windows-from-0.2.34.ldp | 19495949 | 766e7e9f5e8c2a13cb78c68661aedce36735b87ad6cda02f72cd6844c111b325 |
| android-from-0.2.34.ldp | 715698 | 0ea8af08ab6ff5adea14df3fafa5526cae4966f6c39ec67e053a615c72abd0e5 |

精确旧版基线下载自官网。Windows 0.2.34 SHA-256 bd695d5399ad9f27edeb49a3244a73823a6f55dbccf1269377bffa2223e9bcd1，Android code37 SHA-256 b7c63299c7554b650e305c83304067ea924342bc0126e947fc75ecabc1c67d06。

## 官网状态

0.2.35 候选待发布。实体更新、实际跨设备通知投屏、100 GB 完整实传以唯一真机清单 RD-059/060/066/116/117 为准。两端日常安装版未代装。
