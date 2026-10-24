# LinkOS 0.2.18/code21 · 2026-10-23

用户授权发布服务器。基线main3d519f6，复用本聊天空闲worktree建立codex/release-018；实现 `6d5e944ab2178c1ff12b6c09f1a1f17b0ecd4e0f`。仅原八处版本入口及公告源改变，包含c03621d连接处Wi-Fi/蓝牙切换；业务功能有效证据沿用Connection_Switch_2026-10-23的#977有效子范围/#978/#980，不把发布当作实体RD-094通过。不安装日常、发布GitHub或推送源码。

## 第一阶段

#986通过：核心149零失败、双APK和lint成功；Python发布12+差分5；Rust phone_update相关13、差分错误基线/截断1、最终Windows精确差分1通过（测试crate opt0，依赖release，仅功能不作性能主张）。TS/Vite及原build-release签名NSIS成功，优化release/custom-protocol构建11m07s，有既有unused/deprecation警告。原native源码未变，从#984已验证本地NSIS精确提取helper/DLL复用，候选包内逐字节核对一致。

官方LinkOS_API36/emulator-5580 Android16/API36实际安装本轮两APK：PackageDeltaDeviceTest真实0.2.17→0.2.18 APK重建/原签名集合1通过；联合设置页首次被SystemUI ANR对话框阻挡失败，XML确认后选择Wait，恢复后仅UpdateSettingsDeviceTest1重测通过并查看两截图。原release-delta测试目录及私有同名截图先保全，结束精确恢复；本轮fixture/输出已清、app与自启AVD已停止。Android包名/minSDK31/0.2.18-code21与原证书fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783保持。

原pinned更新公钥Ed25519+BLAKE2b数据/可信注释校验及篡改拒绝通过，受签版本0.2.18；NSIS包内EXE实际版本/隔离API GET /v1/update为0.2.18、更新禁用、无模拟在线设备，合作退出/API清单删除通过；EXE SHA55e6809078b3eac7650dc55f62b6da63c1912f469ea003d9dfae2d73f3a2d53e。使用显式--test-instance release018-20261023，不操作日常身份/绑定/收件。

544项受控运行/协议/脚本/公告输入按CRLF→LF规范化聚合SHA256 `3e1143ca171b86430d028deb5be8b097b0b31df97e163eb85d047f5a4a88d58d`，待导出/合后按同集核验。解耦复查通过：最终diff仅八处版本/发布指导和公告，不引入新依赖或业务状态；更新严格版本门槛经手机更新测试与包校验核验。

## 固定载荷

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.18_x64-setup.exe | 18580846 | `8ee7fb91b2ffeef9ef9209e308a056a411f8ae2f97f37c48c75e1c6cbe57368d` |
| LinkOS.apk | 39279259 | `cea0c9d141e26214514d9f25bf8988149f81096c38ef6c043f3b6d50a61dca6f` |
| windows-from-0.2.17.ldp | 18537140 | `82793b5406755543f1491c18e3f0d639fa445de2691d6ffadccb7646bffda4b8` |
| android-from-0.2.17.ldp | 592473 | `00f6ad36bac932fc8c3f31825508def7831e483c109b7fa387dba8826a1b002e` |

差分基线为正式0.2.17 NSIS SHA572b1025117527d67be39b7fdef43218eefee21d7b7c6d4556312c711690c27c、APK SHA bbcabed4c18b64918548b8c7f31a679caaded90ad6899dca630c7d4158030057；均从原不可变地址完整下载核对。双端Python重建逐字节等于目标；Windows差分18,537,140/完整18,580,846，Android592,473/完整39,279,259，均更小但不泛称大幅节省流量。正式公告采用旧页面SHA守卫下追加，移除新增article后旧页面逐字节一致；源docs/releases/0.2.18.md，双平台版本/下载链接一致，发布前后摘要记录在后续发布节。

当前：0.2.18/code21已正式发布服务器。实体RD-059/060/066更高版本网络更新/系统安装/拒绝中断，以及RD-094真实蓝牙/双端与OEM保持待用户集中真机测试。原始资料/缓存清理状态见下节。

## 正式发布与公告核验

#987原exporter按固定6d5e944及#986回执导出，通过receipt哈希、双端重建、publisher.validate和544输入未变核对。#988将main3d519f6精确快进42513585565337bff3402555d5d699768a70abc4，合后SHA/干净/544输入规范化摘要一致，立即释放。#989在释放合入票后，唯一一次SCP和原publisher发布0.2.18/code21及从0.2.17双端差分；原aurora-release锁/七目标备份/原子清单/旧正式载荷不可变规则保持，没有重发或覆盖旧版本。

对应Windows/Android公告在原页面SHA守卫下原子追加，源docs/releases/0.2.18.md与双平台包/版本/链接一致，移除新article后旧页逐字节保留。原页面SHA `05ddbabd42bed17c14c316a3010260b8fbcfdf391a7c358b1e75b9b7e496e1f4`，正式页面SHA `c6cf32ae9199c7aa767c02a1063482e7abdc7caf9d93f2099c36de73e9c0aae2`，Markdown工作区字节SHA `8c12dde96725a64a3226d078d3d926869fd67198deee81621dbd2db124d9addf`（规范化LF为 `682b6fb95bcc1d73e1ef47df8f67eceb689fd9e316a37e272f573fe69b7e5c79`）。公网完整页面字节与候选一致，只有一个0.2.18 article且下载指向Windows0.2.18与Android21；官网index→app.js?v=linkos-0.2.18→tools-view.js?v=linkos-0.2.18缓存链、LinkOS卡片/两平台下载/公告入口已核对。未声称公告浏览器视觉验收。

四份公网latest/delta JSON与候选完全一致。四公网完整载荷长度/SHA与上表一致；服务器四新载荷和旧0.2.17双完整包SHA核对通过。初次经本机代理的公网流读取超时；改为正常直连TLS后Android完整包及两差分全量SHA通过，Windows长连接再次超时，随后保留成功分段、仅恢复缺失的第5段（该段一次读取完成），18个206 Range顺序拼接后整体SHA8ee7fb91b2ffeef9ef9209e308a056a411f8ae2f97f37c48c75e1c6cbe57368d通过。只重做只读校验，无重复上传/部署。

下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.18/LinkOS-0.2.18-setup.exe) · [Android 12+](https://nuxusaurora.cn/updates/linkos/android/21/LinkOS.apk) · [更新公告](https://nuxusaurora.cn/projects/linkos/updates/)。未安装日常、发布GitHub或推送私有源码；真实更新/系统拒绝/中断、OEM与RD-094双端/蓝牙继续唯一清单待集中。

## 清理

服务器核对source/receipt/版本/上传全部SHA及公告SHA后，在同aurora-release锁内删除本轮两上传目录、发布备份/公告备份共27文件/77120123逻辑字节，四路径实际不存在；正式新旧载荷与公告保持。精确路径：/home/ubuntu/linkos-release-018-20261023、同名-announcement、/var/backups/nuxus-homepage/linkos-0.2.18-20261024051120与linkos-announcement-0.2.18-20261023。#989完成HTTP/SSH核验与清理后释放。

源worktree仍因本聊天主checkout保护保留，不绕过管理工具已明确的保护；本轮本地缓存/原始包/日志/截图/临时脚本/测试profile按下述实际结果清理。此前用户请求保留的本地0.2.17交付不属于本轮发布缓存，不扩展删除范围。

本地清理未完成：首次命令解析失败，随后递归清理被自动审批审查拒绝，未执行删除；保留 D:/tool/LinkOS/.builds/release-018-20261023、worktree 构建中间件及隔离测试 profile，后续按精确路径复核后清理。服务器清理结果不受影响。

2026-10-24 用户明确要求继续清理后完成：删除本轮 D:/tool/LinkOS/.builds/release-018-20261023、release018-20261023 隔离测试 profile，以及本worktree android/app/build、android/core/build、android/.gradle、android/.kotlin、windows/dist、windows/src-tauri/target、windows/src-tauri/gen，共9048文件、2576713561逻辑字节（约2.40GiB），逐路径确认不存在；原始包/日志/截图/回执随之删除，现不可用。删除前核对绝对路径、全部子项无重解析点/嵌套Git、无跟踪内容、无活动队列和依赖进程；解除两共享junction且共享目标及旧0.2.17用户交付目录仍在。未改源码、日常安装、服务器或实体验收结论。主checkout保护仍保留源worktree；本项取代上段本地清理未完成状态。未测量磁盘净空闲变化。
