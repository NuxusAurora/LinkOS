# 自动体验 0.2.0 / code3 · 第一阶段与发布记录

用户已授权共享耳机自动检测、全部普通应用通知自动同步、可信设备自动重连及 nuxusaurora.cn 发布。独立分支 `codex/automatic-experience`，基线 `0015accd050cf7671643ec770a996dfbf5649e41`。本记录只覆盖本轮及直接调用链。

## 第一阶段证据

证据根：`D:/tool/LinkOS/.builds/automatic-experience-01a14e05`。最终冻结 `source-frozen.json` 共353项，摘要 `bdb61565e7e8c8c0b514912df138eb4fe4c723c2fdc2939cf6cc8d6e41c609fa`；提交前逐文件核对，不以基线HEAD冒充未提交被测内容。原生日常EXE PID31604未停止或替换；真实手机未操作。

| 范围 | 实际命令与结果 |
| --- | --- |
| Rust | `cargo test --manifest-path windows/src-tauri/Cargo.toml`：lib5、main119通过，14项设备/专用测试默认ignored。日志 `rust-test-20261018-014244.log`（#471）；其后Rust/原生运行输入未变，`source-471.json`与最终摘要已逐路径比对 |
| Android core与构建 | #472 `:core:test` 106通过；#473 `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :notificationFixture:assembleDebug :app:lintDebug --no-daemon -Pkotlin.compiler.execution.strategy=in-process` 成功，日志 `android-check-20261018-020049.log`；最终core与#472相同 |
| 前端 | `npm test` 15通过（#471同源），最终 `npm run build` 由发布构建执行成功 |
| 发布及API脚本 | Python发布校验5、桌面API客户端3通过（#471同源）；不代表服务器已发布 |
| API36实际平台 | #473官方 `LinkOS_API36` / `emulator-5580`、Android16/API36 AOSP x86_64，使用本任务独立AVD data/cache/encryption文件。`notification-device-test.py --ticket 473 --owner automatic-experience-01a14e05 --serial emulator-5580 --out <证据根>/vm-473-retry`：原生通知1、自动默认2、自动设置1、真实pinned TLS通知桥1、通知设置1通过；宿主1通过。实际NLS通知、清除/回复/动作和旧版本动作失效复验，不是合成在线设备 |
| 音频平台 | 同票显式运行 `AudioShareDeviceTest` 的通知停止代际、协议向量、实际静音AudioTrack播放/释放、排除speaker/SCO及未连接Activity无服务5项通过；不运行要求用户批准采集的用例，不证明真实听感 |
| 签名及载荷 | #473 `build-release.ps1` 成功，最终 `release-473/LinkOS_0.2.0_x64-setup.exe`、`.sig`及同签code3 APK；`signed_installer_and_tamper_rejection -- --ignored` 实际运行1项通过，固定公钥与签名版本校验成功、改动1字节被拒绝；日志 `signed-20261018-020935.log` |
| 最终Windows EXE | `release-473/delivery/linkos.exe --test-instance experience-473` 实际启动，独立身份/状态/WebView/收件目录及动态端口；DPAPI loopback API的status/update/audio/notifications读取通过，任意URL/错误布尔被拒绝，测试实例拒绝启用安装；`desktop-473-api.json`、`desktop-473-process.json` |
| 视觉 | 查看真实API36更新页、通知页及稳定耳机页；查看最终WebView连接页。截图 `vm-473-retry/automatic-update-settings.png`、`android-settings.png`、`audio-stable.png`、`desktop-473.png`。未连接状态正确、自动开关可见、操作无裁切；早期即时耳机截图处于首帧未绘制完毕，稳定截图用于结论 |
| 清理 | `cleanup-473.json`：本票EXE/AVD退出，测试包卸载、reverse为空、宿主停止；原日常PID31604保留。最终源摘要复核无变化后关闭票 |

### 失败与定位保留

- #471 failed：核心暂停/恢复测试沿用旧5秒等待假设，实际恢复改为即时唤醒；修正断言同时验证4999/5001ms重试边界，重新取号。
- #472 failed：全应用 `allowed()` 与应用列表互调造成真实TLS联调栈溢出，改为直接枚举应用/排除项/NLS来源；打包工具跨C/D盘绝对资源路径解析失败，改为worktree内相对暂存。清理释放后修复并重新取号，未带失败结果提交功能。
- #473第一次UI子轮失败：模拟器System UI无响应弹窗遮挡窗口，`ui-diagnostic.png`及窗口焦点证实。关闭弹窗后同源码、同APK完成整条设备流程；没有为通过测试修改业务代码。

## 解耦与自查

主代理按计划审查最终diff及直接调用链，结论与功能测试分开：通知偏好由平台端/Hub拥有；纯耳机事件策略和更新元数据解析不依赖UI、网络或设备；平台回调只报告设备/唤醒原控制器；原会话与服务继续拥有音频资源、停止及代际。UI/API读取同一状态并调用同一服务，BLE不能授信。更新有独立状态/偏好、固定产品来源与签名/同签名验证；发布工具不依赖业务控制器，原Aurora客户端/账号/网关不改。

保留的直接依赖：Windows更新等待空闲时读取原Sessions及手机USB升级快照；Android耳机协调器读取屏幕采集忙碌状态以避免重复系统采集。它们是组合层有界只读依赖，未引入UI到系统适配器或纯策略的反向引用。原通知持久化初始化错误处理仍沿用既有生命周期；本轮不声称所有历史可选功能都完全隔离。

本轮实际使用 ios-hig-design、avoid-ai-design、widgetkit、activitykit：沿用现有Compose/Tauri组件，安全区、48dp操作、单一自动开关、短状态、未连接禁用和代际更新；未引入Apple API。维护指导覆盖通知、共享耳机、连接、更新、桌面API与发布入口。

## 实体限制及安装边界

真实耳机/听感、电脑与手机双向设备变化、物理靠近/真实蓝牙、重启/OEM后台、真实应用通知权限与安装/升级数据连续性仍待用户集中真机测试；唯一清单登记后关联本记录。未执行正式NSIS安装/卸载或下一版本自动替换，不以签名验证代替安装验收。Tauri更新默认保留安装目录外状态；普通卸载器允许用户显式选择删除应用数据，不能宣称所有卸载路径永不删除数据。

首次从旧版进入更新渠道需先安装0.2.0；Android通知访问、每次手机声音采集及APK安装仍需系统确认。所谓靠近是已绑定设备重新可达后自动连接，不承诺精确距离或系统强停后的后台唤醒。

## 提交、main与发布

实现 `9a4bb97cce40ce8e4da53da08ba8735b277788ac`，唯一真机清单提交d8acdd6（RD-052–055）。#474将main从0015acc快进至d8acdd6257f95c9a76de30fd0222c059967bf40f；实际main353输入核对通过，gradlew.bat/package-lock/session_protocol.rs的换行差异规范化相同，六个交付摘要保持。回执 `main-474.json`；未推送Git。

2026-10-18T09:22:15Z首次发布：上传成功，nginx配置检查成功；重载后立即读取Windows清单返回HTTP404，部署失败并执行回滚，没有成功回执。随后只读核对七个配置/清单/网页目标与备份逐字节一致或恢复原先不存在状态，两个暂存二进制与已验证包同SHA，`rollback-verified.json`。服务器留下不可替换的同字节暂存目录，公开LinkOS入口未上线；原Aurora入口/页面保持。失败日志 `deployment-publish.log`，上传目录 `/home/ubuntu/linkos-release-0-2-0-01a14e05`，备份 `/var/backups/nuxus-homepage/linkos-0.2.0-20261018092215`。没有自动重复部署。

重载后的立即404、有效配置和无权限错误提示就绪时序问题，这是推断，未再次修改服务器验证。发布工具独立修复 `1f2fa86`：重载后最多20秒只读等待精确清单；超时回滚并报告端点；显式 `--resume-staged` 仅接受文件集合和全部摘要完全相同的暂存版本，不覆盖任何已发布/变更字节。#475九项离线契约通过，`publication-475.json/log`绑定这两个修改文件；应用/安装包/协议仍复用#473证据。限定解耦复查：仅发布工具与其测试，未新增业务运行依赖。

恢复发布需用户明确确认一次重试，依据Aurora的 `win/docs/server-release-workflow.md` 第4–5节“异常时保留目录和回执，不自动重复部署”“上传或部署失败保留产物和回执并报告，不自动重试”。准备同签同字节恢复包与新工具后再确认；尚未上线，不将本地包或暂存目录当作已发布。

### 用户确认后的恢复发布成功

用户明确回复“允许恢复发布一次”。#476已将最终工具/文档候选d057a1c8fc670402f7d169018f5d168a34059fab快进main，实际核对两个工具摘要与#475一致、其余351输入与六个载荷保持#473，`main-476.json`。本地恢复包保留原Windows/Android清单（含pub_date）和全部安装包字节，仅替换已测发布工具与校验表。Windows本地调用Linux服务端校验工具时使用 `py -3.14 -X utf8 -B`，避免Windows默认GBK解析中文元数据；`recovery-package-verified.json`通过，不是业务包变更。

2026-10-18T09:27:55Z，唯一新上传目录 `/home/ubuntu/linkos-release-0-2-0-recovery-01a14e05`，显式 `--resume-staged` 部署退出0，**status=published**，Windows与Android清单HTTPS校验均通过。`publication-receipt.json`、`deployment-recovery-attempt.json`、`recovery-publish.log`保存成功回执；备份 `/var/backups/nuxus-homepage/linkos-0.2.0-20261018092755`。未覆盖既有版本字节、未改Aurora账号/网关或客户端更新目录；第一次失败回滚证据保留。

- 下载页：<https://nuxusaurora.cn/#tools>
- Windows：<https://nuxusaurora.cn/updates/linkos/windows/0.2.0/LinkOS-0.2.0-setup.exe>，SHA256 `e9a520d4262933f6c3d2caac2a3e4356b153658c6761b4e9c90621b213b81ec9`
- Android：<https://nuxusaurora.cn/updates/linkos/android/3/LinkOS.apk>，SHA256 `3e1ff01932a32124adfcf1f5f79eb4e597d8e41c6105e2dbff80d6aed9194e4e`

首次安装与下一版本真实自动替换仍按RD-055待验收；本次只发布，不安装日常两端。自有测试profile、Cargo/AVD缓存、失败候选/重复native缓存及两个依赖junction已清理，共享工具/依赖目标保持。发布包、签名、日志、截图、测试报告、源码/产物摘要保留稳定证据根；管理worktree归档结果以同根 `cleanup-final.json` 和任务artifact状态为准。签名私钥留在用户受限ACL目录，不在包/仓库。最终文档再按FIFO合入并静态核对，不重复未变化的业务测试，不推送Git。
