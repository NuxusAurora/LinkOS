# 0.2.1 双端完整包、差分与 Aurora 发布

用户本轮明确授权EXE/APK发布Aurora、完整打包与差分、两端均可更新。主代理在codex/dual-platform-delta实施，基线main3ffde12bc51900db830872a302ee4ffdbefeaea7；版本0.2.1 / Android code4。未委派代码，不替换日常两端、不推送Git。边界见[计划](../plans/Dual_Platform_Delta.md)和[维护指导](../../.agents/skills/linkos-feature-maintenance/references/package-delta.md)。

稳定证据根D:/tool/LinkOS/.builds/release-021-20261018-01a14e6b；精确命令/环境在run.py、各模式JSON/log及外部操作脚本，368项应用阶段输入在source-app-486.json，最终工具阶段370项在source-frozen.json。发布前正式0.2.0两端清单与远端/本地两基线SHA一致，publication-baseline.json；不使用本地未发布的UX开发APK作旧基线。

## 实现与兼容

完整签名NSIS（含同签手机APK、官方ADB和原生组件）及APK继续原清单。新九字段delta.json仅置于各自目标版本不可变目录，旧Android严格六字段latest.json不加字段。差分协议linkos-copy-v1用gzip COPY/DATA，只重建私有候选，不patch运行程序/用户数据；先核对base/patch/header/target大小和SHA，最多131072操作/350MiB，Android最终APK仍200MiB。

手机基线为已安装sourceDir，重建后仍检查包/版本/完整原签名集并由系统安装器确认。电脑使用可选完整NSIS缓存，安装器POSTINSTALL复制自身到LocalAppData/dev.linkos.desktop/update-cache/current-installer.exe；缓存缺失/错误或差分非更小即完整包。重建结果仍经过Tauri pinned key、可信版本和安装校验，保留主窗收起/连续空闲30秒及业务门槛。差分失败只回退一次完整下载；关闭自动/取消后不因差分失败继续全量下载。

0.2.0没有新解析器，首次升级走兼容完整包；0.2.1支持后续匹配且更小的差分。当前0.2.0→0.2.1差分已生成并作为真实重建验证，不代表旧版已通过差分安装。NSIS本身压缩导致电脑差分与完整包接近，准确大小以最终candidate-checked.json为准，不能宣传与手机相同的节省比例。

## 第一阶段证据与失败

- #485：前端18、Python差分5/发布11、Rust5+120（15手动项忽略）、core107、两APK/lint、签名NSIS、实际双端差分逐字节重建和minisign篡改拒绝通过。API36首轮APK仪器因shell创建外部夹具目录为shell归属而EACCES，记录vm-instrument-fixture-permission-failure.log；仅纠正独立官方AVD夹具目录UID归属，并恢复adbd普通模式后，相同源码两项仪器通过，无需授予应用存储权限。更新设置截图已查看。自查需补关闭自动更新后的回退门槛，清理后failed释放，再修整重排；旧报告/产物元数据保留phase-485。
- #486：最终只变更AppUpdates.kt和desktop_update.rs关闭/取消门槛；reused-evidence.json核对其余366输入与#485相同，前端/Python/协议证据复用。Rust125、core107、两APK/lint/TypeScript/Vite、完整签名NSIS、实际两端包重建、NSIS签名可信版本/篡改拒绝各1、API36两项及真实隔离EXE ux-486通过；自有AVD/native/构建及监听清理后passed释放。关闭门槛按直接调用链静态复核，真实取消/关闭矩阵留第二阶段。最终368输入原样，产物/报告摘要在artifacts.json与final-input-proof.json；证据清单初次因Windows分隔符键名失败，修正本地记录路径后完整核对，不涉及产品或测试源码。

| 最终包 | 完整字节 | 差分字节 | 说明 |
| --- | ---: | ---: | --- |
| Windows NSIS | 17617457 | 17573353 | 只减少44104字节，约0.25%；保留紧凑完整包，不宣传大幅节省 |
| Android APK | 38824220 | 785659 | 差分约完整包2.02%；实际重建并核对包/原签名集合 |

官方LinkOS_API36/API36 x86_64，明确emulator-5580，独立data/cache/key；不操作物理serial。PackageDeltaDeviceTest用正式0.2.0APK和当前实际patch重建，核对原签名集合/版本与SHA，错误target拒绝清候选；UpdateSettingsDeviceTest实际打开更新/耳机设置且未连接不启动音频。它们不等于系统安装已执行。原生helper/DLL复用#473未改源码交付，构建时逐字节复制，不注册新驱动。

## 限定解耦审查

纯转换模块不导入Android/业务控制器/UI或网络；更新协调器拥有下载/私有partial/缓存选择，原PM/Tauri保留最后验证与安装。安装器只拥有可选基线缓存，损坏不影响业务状态；无用户数据/信任迁移。发布工具只扩展LinkOS固定文件集及既有不可变目录/锁/精确回滚，无其他产品/网关依赖。按直接调用链审查通过；保留原Windows空闲组合层读取Sessions和USB升级快照，未审查全仓库历史耦合。

## 实体、main及发布边界

真实NSIS安装/缓存落盘和下一版网络差分、Android系统安装确认/未知来源/中断/拒绝/OEM、原身份/信任与后台行为仍须唯一真机清单登记。签名与逐字节重建不冒充安装通过。

后续清理、实现提交、真机条目、固定SHA main合入、精确包回执和一次Aurora部署结果在本节收尾记录；发布失败保留目录/回执并停止，不自动重试。公开0.2.0路径及其他Aurora客户端/网关不覆盖。

第一阶段清理释放后立即提交实现bf3f0986d6c2b965b782df06fbb48e7d1f59a0fc，再单独登记RD-059–060；RD-056–058以本版包满足准备前置，未测状态保持。

## 首次发布成功与差分公网检查更正

#487固定候选59d0a226f2d6aa10bad33b53aaa68cfb764d887d已快进main，实际368输入/43产物通过，11文件仅换行且Git blob一致。#488精确包回执/本机校验及一次部署退出0，status=published，0.2.1/code4，服务器自身两latest清单通过；备份/回执publication-receipt.json，远端/home/ubuntu/linkos-release-0-2-1-01a14e6b。

**更正#488备注**：补充公网检查在delta.json返回404后，finish仍被调用并误写“差分JSON/四HEAD通过”。该记录不准确，票库历史保留，本节和后续修复票记录纠正；实际两个完整包HEAD200/长度匹配，两个差分JSON404，差分公网交付尚未通过。根因为nginx旧白名单只有完整EXE/APK，未包含新文件名，不是重建或签名问题。后续只补静态入口与发布后置检查，应用/已发布版本文件不重建、不覆盖。

#489离线修复验证通过：实际nginx规则六路径映射/拒绝、发布必须检查两delta JSON和两patch HEAD、错误状态/大小/有界失败5项，加既有发布11/差分5共21项。小修复包静态validate、AST及旧配置前缀/指纹检查通过；370最终工具输入，只有两server文件改变及两个新server/test入口，Android/Windows运行源码/协议和43产物保持#486；route-tools-489.json。窄范围解耦复核只涉及静态下载/发布后置检查，不改变更新客户端、清单或安装包。此时只验证工具，线上修复须另票取得资格；不重跑原版本发布。

## 最终公网交付与收尾

#490将固定工具候选2dde072d5e813780af8ee52b1836766f74deaa05快进main，实际370输入/43产物一致，11文件仅换行且Git blob相同；main-routes-490.json。#491单独执行受约束的nginx配置修复，2026-10-18T13:31:50Z回执status=routes_repaired、published_packages_unchanged=true，备份/var/backups/nuxus-homepage/linkos-routes-0.2.1-20261018133150；route-repair-receipt.json。只补差分下载白名单，原六不可变载荷及两latest字节保持，未重复发布或覆盖0.2.1。

修复后独立公网检查禁重定向，两delta.json与本地精确元数据一致、两个完整包和两个patch HEAD均200且长度匹配；published-assets.json。当前下载入口为[工具页](https://nuxusaurora.cn/#tools)：

- Windows：[完整安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.1/LinkOS-0.2.1-setup.exe)、[0.2.0→0.2.1差分](https://nuxusaurora.cn/updates/linkos/windows/0.2.1/from-0.2.0.ldp)。
- Android：[完整APK](https://nuxusaurora.cn/updates/linkos/android/4/LinkOS.apk)、[0.2.0→0.2.1差分](https://nuxusaurora.cn/updates/linkos/android/4/from-0.2.0.ldp)。

上述完整/差分生成、跨语言重建、签名与模拟器证据不代替真实系统安装。0.2.0首次升级走完整包，支持差分的0.2.1须等待后续更高已验证版本才能验收真实网络差分安装。RD-059–060仍待用户集中真机测试；未替换日常安装、未操作真实手机、未推送Git。

自有Cargo/Gradle/AVD/profile及重复未交付候选清理，两个自有依赖junction仅解除自身，共享目标保持；cleanup-cache.json。管理worktree已归档，C:/Users/jacky/.codex/worktrees/ux-release-021/LinkOS磁盘目录及Git登记均已移除，分支/提交保留。release-final、checked-deltas、verified-tests、原upload-0.2.1与独立route-repair包、全部必要日志/截图/回执保留稳定根；清理后43项保留产物逐项SHA核对。#492限定五份文档静态核对与本地收尾提交，不执行新测试、部署、安装或推送；最终SHA、输入/产物核对和归档结果记cleanup-final.json。#488过早通过备注的更正及#491最终通过事实均保留。
