# 0.1.1 USB 手机应用升级 · 第一阶段

2026-10-16路径更新：历史`C:/Users/jacky/.codex/worktrees/phone-app-update/LinkOS`已由所属聊天管理归档，原分支/提交保留。其ignored的artifacts、Android outputs/reports/core测试结果、Windows dist按原相对路径保全于`D:/tool/LinkOS/.builds/old-worktree-release-20261016/phone-screen-preserved/phone-app-update/`；下文既有D盘发行组合及证据路径保持。摘要和归档回执见[释放记录](Old_Worktree_Release_2026-10-16.md#所属聊天已归档phone-app-update与screen-recovery-fix2026-10-16)。此更新不增加旧版功能验收或部署结论，历史命令复跑需替换退役工作区路径并重新取号。

实现提交 `932b7caebc4993a04cfd3df73ac428dac66408df`；独立分支 codex/phone-app-update，工作区 C:/Users/jacky/.codex/worktrees/phone-app-update/LinkOS，main基线 `d6d73c20c0acff1e0b5f0f521bddc0c1997c6e7a`。用户要求下一版自动准备并提供安装、先USB；APK随完整EXE发布并通过USB传送，没有互联网更新服务器。设计与边界见[计划](../plans/Phone_App_Update.md)，更新入口见[维护指导](../../.agents/skills/linkos-feature-maintenance/references/phone-app-update.md)。未部署到普通电脑或实体手机。

## 已通过范围与证据

最终FIFO **#214 passed**，owner phone-app-update-20261011；249个运行/测试/构建输入字节摘要前后一致：`a003f35a12e01e4dfa4d0bf3537f6aac6e49bae3af1a5473f72e232c58df1d43`。原始记录统一保留 **D:/tool/LinkOS/.builds/phone-app-update-20261011**；source-before.json/source-after-214.json、*-result.json、日志、device-214/result.json、visual-metrics.json、review-final.md及cleanup回执。提交后只修改指导/证据，不改变被测运行输入。

| 层级 | 实际结果 |
| --- | --- |
| 静态与构建 | TypeScript/Vite、Node仪器语法、PowerShell入口语法、Rust release、原生桥接器/DLL、Android APK/lint通过；lint 0 Fatal/0 Error/33 Warning，现有警告保留 |
| 自动回归 | #214前端15、Rust主程序68+宿主5通过，4个需手动设备宿主忽略；新增11项覆盖明确安装/只准备、目标与用户变化、版本不降级、失败显式重试、数据目录异常、断线、factory恢复/关闭、坏缓存修复和系统元数据解析 |
| 同源复用 | #211/#212 Android core 15 suites/78 tests/0失败；#213三项打包拒绝（旧版本、仪器错误包名、重新签名的不兼容APK）均在输出前失败。相关Android/打包源码、参考证书与APK输入未变；#214再次APK/lint/配套打包成功 |
| 专用虚拟机 | 官方AVD LinkOS_API36_B，emulator-5582，Android16/API36/x86_64；实际完整EXE --test-instance lane-b，通过明确测试serial选择该AVD，普通实例忽略测试serial |
| 实际旧包升级 | 历史实际APK ea5b8298…/0.1.0/code1；自动传送后版本仍为1，按钮可见；实际按钮点击后pm install -r升级为0.1.1/code2。Android user0、firstInstallTime、ceDataInode=557305、专用marker和既有信任DB摘要前后相同（DB在应用启动前核对）；旧offer拒绝，同版offer=0，新MainActivity实际启动且进程保持 |
| 实际界面 | 原生WebView正常宽度准备/完成截图已预览。720×760补查真实按钮区域，DOM宽720/scrollWidth705、安装按钮top687.45/bottom729.61且启用；列布局改单列，文字和按钮可达，无水平溢出。非全部DPI/读屏矩阵 |

界面实际应用ios-hig-design的字体/间距和主动作层级、widgetkit的紧凑信息/窄宽适配、activitykit的真实阶段和终态、avoid-ai-design现有设计系统内调整：沿用颜色与边界线，不加额外装饰卡片、假百分比或ETA。正常宽度动作并排，窄宽动作在状态文字下方；安装等待期间禁用重复动作。首次USB说明折叠，aria-live播报状态。截图windows-ready.png、windows-installed.png及 **windows-ready-720-controls.png**已实际看过；最初720截图未显示按钮，不能单独作为动作可见性证据，补查命令在commands/visual-update.mjs。

## 命令与产物

按RUNBOOK从被测worktree取FIFO，再执行scripts/dev.ps1 windows-check/android-check、scripts/build-phone-update.ps1 BuildOnly隔离入口；所有工具调用与环境保存在commands/run-check.py、run-release.py、package-negative.py、start-avd.ps1。最终设备命令：

```powershell
rtk proxy node scripts/phone-update-device-test.mjs --ticket 214 --owner phone-app-update-20261011 --exe D:/tool/LinkOS/.builds/phone-app-update-20261011/cargo-target/release/linkos.exe --old-apk D:/tool/LinkOS/artifacts/build-install-20261011/LinkOS.apk --out D:/tool/LinkOS/.builds/phone-app-update-20261011/device-214
```

完整产物在上述输出目录，release三文件须保留在同目录；APK和官方ADB/NOTICE已嵌入EXE，运行时不要求安装SDK。包名dev.linkos.app/code2/0.1.1/min31，当前同Debug签名证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`；新旧签名比对通过，不能任意更换签名密钥。

| 路径（相对输出目录） | SHA256 |
| --- | --- |
| phone-package/LinkOS.apk | 9605c488d120be42647366e0833c80d0be966e225a0b71ab0a49fd7b07b528a6 |
| cargo-target/release/linkos.exe | 0018ffa7b41e2bed7fbd20f4d4b4fa8bad30e744e579996997fb8da787c5714e |
| cargo-target/release/linkos-media-bridge.exe | a7c9073a59f24e24c1247bf687bba9cb4c25881132d23cad5f0ed245eb8a2920 |
| cargo-target/release/LinkOSCameraSource.dll | 333bf63594e4e917709dfab4acff3d9eb53fbc3ea58566cedadee85b2716776b |

完整资源/大小见release-artifacts.json和phone-package/manifest.json，manifest的编译bundle ID为8cc991cd602e777d3e0b59df94de929e257a351216bb6e17a7221a077a9d6e70。旧fixture完整SHA见历史Build_Install记录。

## 失败历史与清理

#211 OUT_DIR拼接少分隔符导致Rust/release编译失败；#212 USB子进程Result错误类型推断失败。均先结束检查/本票AVD并failed释放，再修复/重排；原日志保留attempt-211/212。

#213构建/自动检查通过，但真实dumpsys把ceDataInode放在User0行内，旧解析安全拒绝且旧包准备等待超时；未执行产品传送/安装。旧仪器也遗漏了dataInode字段，**该票不能作为目录编号保持证据**。修复控制器用户身份、系统User行解析与仪器字段必需校验，再#214复测；保留attempt-213及device-213。

#214首个仪器预检pm path返回空（尚未备份/改包/启动实例），dumpsys仍有installed/code1/目录编号但无versionName；确切原因未定位，不归因于产品升级。仅从自己上一轮核对过的原AVD APK（959bdd1a…）执行install -r恢复，sync后重跑完整仪器通过，没有卸载/清数据/重启ADB/改驱动。预检失败单独保留device-214/preflight-failed.json。

仪器恢复原AVD APK code1/0.1.0、原user/firstInstallTime/inode，删除自己的marker；补充视觉实例只准备未安装，停止时固定手机APK已清理，远程存在性检查退出1确认不存在。结束前再次核对原pm path/版本/编号并sync，再关闭本票AVD。两个自有EXE/reverse、CDP9243、5582/5583和AVD已结束，测试profile既有状态不删除；自己编译bundle缓存已精确清理。正常电脑PID40800持续运行，不操作实体手机。task-cache及负签名临时密钥/副本已实际清理并确认不存在，必要命令/截图/日志/产物和构建依赖目标保留。

## 解耦与保留项

主代理按最终diff及调用链复核 **通过（限本次约定）**：组合层→Updater/Backend、USB→固化资源；UI仅快照与当前offer，无UI反向依赖、协议修改或信任存储耦合。worker拥有状态/取消/资源清理，模块初始化失败不使会话功能退出；factory替换/关闭与失败回归验证该边界。详细证据见review-final.md，功能结果不代替结构判断。

系统安装事务提交后，取消/超时无法保证撤销系统安装，重连只读实际版本，不自动回滚/重装/降级。断线无法清理手机APK时，下次同配套版本才能复用/清理；跨版本遗留文件不承诺自动清理。ADB服务保留。AVD不能验证USB线缆/驱动授权、Huawei OEM安装确认、生产绑定/Keystore实际可用性、多设备、磁盘满和跨DPI/读屏；列入唯一 **RD-044**，待用户集中真机测试。旧投屏/外设测试范围和状态保留；0.1.1只更改Android版本号，不能把本次升级成功当作这些硬件功能已验收。不推送、发布或替换普通客户端。

## main合入与最后核对

独立合入FIFO #215已把干净可用main从`d6d73c20c0acff1e0b5f0f521bddc0c1997c6e7a`精确快进到固定候选`98acdeaaa0cfe1292a984c67e9401ae2e41e0075`；实现932b7ca、真机清单/证据98acdea，包含申请时最新main。普通实例只依赖ignored冻结EXE，无主线源码进程占用，没有停止或替换它；不推送。

原commands/merge-main.py的快进成功，但后置“249个输入字节完全一致”断言遇到3个既有换行差异而退出1，merge-main.json当时未写出；#215 note提前写了全部字节一致，此描述**不准确**。#216只读复核：246个字节完全相同，android/gradlew.bat、protocol/bluetooth-session-v1.json、windows/src-tauri/src/session_protocol.rs仅CRLF/LF不同，归一后249个内容全部一致；实现到候选的运行Git diff为空。准确记录现存merge-main.json，核对命令commands/verify-merge.py；保留原断言脚本，不抹除失败。#216仅文档收尾，无新业务/设备/视觉结论，清理自己的活动登记，分支和worktree保留供后续升级维护。
