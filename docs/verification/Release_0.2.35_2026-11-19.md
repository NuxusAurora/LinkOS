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

0.2.35/code38 已于 2026-11-19 发布至 space.nuxusaurora.com。#1416 将候选 aeac926 快进本地 main。#1417 使用原发布器与公告发布器各一次，均返回 published。

- 整包上传慢，改在私有暂存目录分段续传已验证的两份差分。断点继续前比对已收前缀的 SHA-256。服务端使用精确的公开 0.2.34 完整包装配新版，校验首页上架前的文件集合与四个载荷的完整 SHA-256，结果与上表一致。
- 公网读取 5 个 JSON 清单并与导出元数据逐项比对。完整读取两个安装包和两个差分的全部内容，核对大小和 SHA-256。首页应用入口、版本化下载卡、两条下载链接及新旧公告通过。正式公告磁盘 SHA-256 ff79df4810849204d94a4e06c637244e905e760442bc1308b5bec8d499c52e73，旧公告源 d750f5335df3a86d60c643361755eedc904771690527882b9efe62798aa88753。
- 双端下载见[Windows x64](https://space.nuxusaurora.com/updates/linkos/windows/0.2.35/LinkOS-0.2.35-setup.exe)和[Android 12+](https://space.nuxusaurora.com/updates/linkos/android/38/LinkOS.apk)，另见[官网公告](https://space.nuxusaurora.com/projects/linkos/updates/)。
- 服务器验证后移除本任务专属暂存、分片、验收脚本及回滚备份，共 43 个文件、101505156 逻辑字节。正式新旧载荷仍可按版本下载。
- 实体更新、实际跨设备通知投屏、100 GB 完整实传以唯一真机清单 RD-059/060/066/116/117 为准。两端日常安装版未代装。
- 本地删除 9745 个文件、2573907736 逻辑字节的任务缓存、安装包副本、原始证据和 Windows 隔离状态。两个依赖联接仅解除联接。原始资料已清理，以上摘要保留。

## 2026-11-22 日常 Windows 安装

- FIFO #1421 将正常电脑从 0.2.33 覆盖更新至 0.2.35。旧版应用内仍查旧域名的 0.2.33 清单，先用本机 API 确认状态，随后安装新站的正式 NSIS。公网整包下载超时后从官网源站读取同一正式载荷，完整长度、上表 SHA-256 与清单中的 Tauri 更新签名均通过。
- 通过 `scripts/standalone-process.py` 在正常 Windows 用户会话，用原安装路径和 `/S /UPDATE` 覆盖安装。安装退出码 0，已重启。正常 EXE SHA-256 命中发布前记录，安装登记及本机 API 均为 0.2.35。新版使用 `space.nuxusaurora.com`，应用内重新检查成功，自动更新开关仍开启。
- 已确认本机身份、1 个原配对、原设置、91 条完成记录，以及收件目录现存的 2 个文件保留。该次操作验证了电脑安装和更新检查。手机未操作，100 GB 双端传输仍按 RD-117 验收。
- 本机任务缓存 `.builds/desktop-install-035-20261122` 已移除，含 16 文件共 52,478,091 逻辑字节。正常安装载荷和状态保留。
