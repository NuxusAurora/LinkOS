# LinkOS 0.2.30/code33（2026-10-28）

实现 `b2e6ead44dea8c4f6b4c78e702392eb72bfcd3ac`，基线main `3a92352aa9ea08d51938d96dadc35a05eb6b3a5f`，独立codex/release-030。仅原八版本入口及唯一公告源递增，包含已验收软总线核心da28b92；游戏/手柄独立组件沿用原正式分发。本轮用户要求更新最新构筑，执行双端完整/差分构建与原发布器发布，不代装日常、不推送Git。

## 第一阶段

- #1280有效子范围：Android core196、双APK与lint成功（0 error/56 warning/6 hint），Node38、Python主发布器13/公告3/差分5通过；原build-release.ps1完成原签名NSIS、手机原签名集合及code33/版本0.2.30校验。Windows使用独立cargo-target，release优化构建完成，native helper/DLL来自已核对正式0.2.29安装包，未变输入复用。
- 精确基线0.2.29：Windows NSIS SHA256 `e150dd4a7a232a877f192763197f86515178bb4607b597fb98ed36f8214dac81`，Android code32 `c577b3ac90e03909bc531d90aec986ef1cd104062d17eebf2dd9bcb84b78e3f2`；经已知SSH主机获取并核历史正式摘要。域名SSH尚无对应known_hosts记录，按DNS解析改用已登记的同一IP111.229.103.70，未跳过主机密钥验证。
- Rust phone_update8、update_delta2（含实际候选重建）、原pinned公钥签名与篡改拒绝1通过；测试应用crate仅opt0以减少重复优化，正式发布EXE为原优化构建。release测试EXE为GUI子系统，直接PowerShell调用可能异步，最终两类以Start-Process -Wait/明确ExitCode/日志确认，不把空LASTEXITCODE当通过。
- 官方LinkOS_API36 / Android16 AOSP x86_64 / emulator-5580：ReleaseNotesDeviceTest2、UpdateSettingsDeviceTest1、SoftBusDeviceTest1通过；实际PackageDeltaDeviceTest1重建原签名APK、目标包名/code33/版本、原签名集合及篡改拒绝通过，共5项。仅操作此AVD，结束清理自己的release-delta目录并停止App/自有AVD，无真手机或日常安装操作。
- 双端Python实际差分逐字节重建等于目标。Windows差分接近完整包，不宣称显著节流；APK差分583834字节。
- #1280整体failed：临时smoke脚本错误要求build-release导出的原EXE与NSIS内EXE完全相同。核实两者同为75670016字节，仅偏移69646938–69646940的三字节Tauri打包标记UNK→NSS不同，正式构建日志也记录NSIS补丁。未修改产品或重新打包。释放票后修正临时验证脚本，以实际NSIS提取EXE验收。
- #1281补验通过：实际包内EXE SHA256 `9933bd143bd1c0e6276ffe86edb8a6c4616910b5608b42863408eb318f28a324`，独立`release-030-1280`实例实际API报告0.2.30且更新禁用；runtime/进程/EXE摘要相符，精确stop-request退出。复用#1280未变输入的有效子范围，组合第一阶段通过，未将failed票整体算通过。
- 714发布输入（含docs/releases）实际SHA集合摘要 `3f949bce2d3cfee258eddb1e37b9fc57c3ad64d0305192190d8b4976dc4ca35a`，补验前后逐项一致。版本/公告之外业务运行内容沿用#1274，后续纯文字不扩展实体结论。

| 候选 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows安装包0.2.30 | 19363465 | cfd2609b1c6ac269a7b8bcf0f5473a0c344591ba80388fafbf6971b2eb8328f5 |
| Android APK/code33 | 41228257 | a9a4ce4c6ed1fb869e248e04a11a024f262bcb92217a0df06e4232259d1b2d3a |
| Windows差分from0.2.29 | 19320071 | 0c38ed96abe5ef168d6942904ee501547fa34ba03d8d994e141ce5d682a35581 |
| Android差分from0.2.29 | 583834 | db4ada2f173f44e0980f6f3b79a763fd610bb0c19061231f95d5daffe34ab80a |

## 边界与待测

限定解耦复查通过：本轮仅原版本字段、公告和既有打包/发布组合；版本门槛同步，签名、公钥、Android六字段与原客户端更新确认保持。未引入新的业务依赖、认证、权限或远端写入接口。真实系统覆盖安装/拒绝/中断/OEM仍RD-059/060/066，软总线真实热点/RFCOMM/后台恢复仍RD-111待用户集中真机测试；本轮不把构建、差分重建或发布当作实体安装通过。

## 导出与发布

发布准备时第一阶段已通过，计划原package-release绑定实现b2e6ead/#1281和精确0.2.29，固定导出/合入后，原publisher与同版双平台公告各执行一次。公告唯一源docs/releases/0.2.30.md，下载包与公告须完整核验后才记发布完成。

固定导出：#1282原package-release成功，绑定b2e6ead/#1281并再次重建两差分；其后本地Linux publisher的默认read_text在Windows按GBK读取中文失败。旧#1282回执误登记passed且note提前声称validate/归档完成，明确更正：只有export子范围有效，后两项以#1283实际结果为准。#1283按维护指导使用py -X utf8，strict validate退出0；固定归档61367894字节、SHA256 ee19b7396f2d85422ea1dc3ade5a1a85f363aa2446cb27144b263ad2e4f5292d。未修改发布源码或载荷。

## 正式发布结果

#1284固定候选3f5463ef0aa29da9663a7d00c5ce10c24c6e1288快进main，714输入规范LF摘要9f99e2c56799866962a331d7dc1b6c97e610a0f0c6b4ba479e5bff54f48d196d一致，主线干净后立即释放。#1285服务器归档完整SHA与固定导出一致，原publish-linkos.py与publish-linkos-notes.py各执行一次且均published。

公网五JSON（两latest、两delta、Windows不可变版本latest）、四载荷完整读取SHA与上表一致；官网index→app→tools的0.2.30双平台链接正确，规范公告article与同源notes逐字相符，Windows x64/Android code33一致。公告页SHA256 b144f0c2ee029bca816b74b79936be3f58c4aa94cff64eccc4b126e9a403faa5，旧页61d76730779b895bc128ac58556f13335f96ce7134451e4573dcb9c3b8fb1928保持为前序。未将HEAD或服务器磁盘存在替代完整公网校验。

同aurora-release锁下删除本轮上传目录、归档、公告/部署/清理脚本与精确linkos-0.2.30-20261028093341备份，共25文件141993123逻辑字节，6目标实际不存在，16个正式新旧载荷和页面摘要前后保持；正式发布载荷保留。

下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.30/LinkOS-0.2.30-setup.exe) / [Android 12+](https://nuxusaurora.cn/updates/linkos/android/33/LinkOS.apk) / [双平台更新公告](https://nuxusaurora.cn/projects/linkos/updates/)。本轮未代装日常、未推送Git或发布GitHub；实体待测状态保持。本地任务包/缓存收尾另记实际结果。

## 本地收尾

本地10262文件2682281690逻辑字节的任务完整包/基线/差分/NSIS提取/回执/原始资料/构建中间件及缓存、release-030-1280隔离profile已删除，8目标实际不存在；两依赖junction已解除，共享.tools/node_modules保持。旧softbus worktree已管理归档并移除Git登记，磁盘只剩被进程占用的空LinkOS目录（非源码/缓存），普通空目录删除失败已保留，不强删或停其他进程；可恢复快照保留。当前release-030管理归档因primary checkout保护拒绝，保留干净源码。逻辑字节并非实测净磁盘释放量，原始包与证据已不可读取，后续按源码/正式不可变URL重建。

#1286保存发布结果，#1287仅文档清理与活动登记结束，运行输入保持不变。正式服务器新旧载荷、用户数据/密钥/日常安装及其他活动任务保持；无Git推送或GitHub发布。
