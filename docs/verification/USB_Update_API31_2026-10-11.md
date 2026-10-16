# 0.1.1 USB部署与Huawei API31解析修复

用户“下一步”承接两端同步0.1.1的顺序。独立codex/usb-update-api31，基线main `3ddb3f254b53a84eb6c3ed3abac83449d5f9a3fe`；修复实现 `6d5b797`。先部署#214包时发现真实Huawei Android12/API31的安装时间在包级而非用户块，产品安全拒绝、没有安装APK；本轮在系统元数据适配边界兼容该实际格式，不改变升级状态机、UI、Android APK或连接协议。

## 第一阶段与产物

- #220有效红灯：实际Huawei格式回归在旧解析器报“无法核对原安装记录”。最初Python无法解析cargo路径只是运行器配置错误，不是回归红灯；改用已有cargo绝对路径后得到实际失败。测试结束并释放后才修改源码。
- **#221 passed**：前端15、Rust主程序70及库5通过，4个手动设备宿主仍忽略；TypeScript/Vite与完整Tauri release通过，保留4条既有release警告。新增包级/用户块优先、跨用户不借用、空/重复拒绝回归。源码249个输入在第一阶段前后字节一致，集合摘要 `653e75e396e6925d9d054c7c6f37860e423c45083874acecc146e36ca5f0a897`。
- 官方AVD LinkOS_API36_B / emulator-5582 / API36 x86_64，完整EXE显式 --test-instance lane-b。实际旧APK自动传送后仍code1，真实“安装新版”动作后code2/0.1.1；user0、firstInstallTime、inode557305、marker及信任DB摘要相同，旧offer拒绝、同版不重复安装，新MainActivity启动。720px布局无水平溢出为现有仪器检查，截图保留；本轮没有新增设计或全DPI视觉结论。
- 原AVD APK与安装记录恢复，sync后关闭自有AVD；本轮EXE/reverse/CDP9243与5582/5583监听、测试bundle清理并核对。第一次清理读取无BOM UTF8 JSON时被Windows PowerShell默认编码拒绝；显式UTF8后实际清理通过，错误不计为清理成功。当时task-cache保留供后续真机部署；最终两处缓存清理见下节。

原始命令、日志、输入/产物摘要、device-221/result.json、phase1-cleanup.json与限定范围结构复查统一保留 `D:/tool/LinkOS/.builds/usb-update-api31-20261011`。运行器将Rust输出隔离到cargo-target，复用只读既有工具、固定配套APK/官方ADB，以及字节未变的原生桥接器/DLL；实际release命令为node调用该worktree已有Tauri CLI `build --no-bundle`，不启动普通客户端。Android相关输入未变，core78/签名/打包拒绝证据沿用#214批次，不声称本轮重跑。

| 产物 | SHA256 |
| --- | --- |
| cargo-target/release/linkos.exe | 76856e916490c39d7dc3eb90b089e527481309f7567625c057633a51da85a35b |
| cargo-target/release/linkos-media-bridge.exe | a7c9073a59f24e24c1247bf687bba9cb4c25881132d23cad5f0ed245eb8a2920 |
| cargo-target/release/LinkOSCameraSource.dll | 333bf63594e4e917709dfab4acff3d9eb53fbc3ea58566cedadee85b2716776b |
| 既有phone-app-update-20261011/phone-package/LinkOS.apk | 9605c488d120be42647366e0833c80d0be966e225a0b71ab0a49fd7b07b528a6 |

## 首次电脑部署与失败记录

#217只登记任务并本地提交。#218将#214已验证0.1.1三文件备份并替换固定release，PID27148窗口响应、电脑identity.dpapi/trusted_devices.json字节不变；Huawei USB目标3EV0225618004634已授权，但升级状态waiting“无法核对原安装记录”。真实metadata为user0/inode515924、包级firstInstallTime=2026-09-28 19:15:11，旧APK code1/0.1.0，SHA ea5b8298a2862323cd8ead4d4ef43b3235f4904c33ad14e9491ca4ca10781f91；没有进行APK传送/安装。

#218收尾嵌套shell命令在执行前因引号错误退出，而票据note提前写了已正常重启/端口关闭，此备注不准确。#219恢复资格后实际精确停止PID27148、正常环境重启为PID11004，重新核对release/旧备份及电脑身份信任摘要。第一次重启回执将PID0的TIME_WAIT当作占用而拒绝；最终验证以无Listen为准通过，desktop-normal.json明确更正。失败与更正保留，不扩大为真机升级通过。

首次部署回执、原三文件备份与命令在 `D:/tool/LinkOS/.builds/usb-deploy-20261011-01a12e5c`；该时点普通电脑为#214包PID11004、手机仍旧版；后续已在独立#223完成修复包部署与真实升级，见下节。

## main合入与真实USB部署

#222独立main合入票取得资格后，将干净main从3ddb3f254b53a84eb6c3ed3abac83449d5f9a3fe快进到固定候选2a9b0be868f1170b67261a2684f8ed8d00bf638e（实现6d5b797、登记文档2a9b0be）。被测249输入有246个字节一致，android/gradlew.bat、protocol/bluetooth-session-v1.json、windows/src-tauri/src/session_protocol.rs仅既有CRLF/LF差异，归一后内容一致。merge-main.json及Git运行源码diff核对后释放；未推送。

**#223部署/升级/启动子范围passed**：固定三个release文件先备份原#214产物，再部署上表修复EXE；临时调试普通PID34124用于实际连接页“安装新版”按钮。真实USB目标3EV0225618004634 / HUAWEI PLA-AL10 / Android12 API31 / user0。产品状态ready（0.1.0→0.1.1）→installed；刷新为latest且offer0。未用独立adb install替代产品按钮，也没有降级、卸载或清数据。覆盖后的设备APK摘要与上表9605c...一致；原firstInstallTime=2026-09-28 19:15:11、ceDataInode515924及user0不变。

安装前手机force-stop稳定摘要，覆盖后、重开前原信任DB/WAL/SHM三个文件逐字节摘要相同：DB为9f7c4afded5d52bd7e829dd43e47315cf98ee1e85ad5a0a0374418802dafde23，WAL为e79f54536ba310cdd76c38019a992f4b63011f8c2172cb183e0838ea361db1f7，SHM为d8b743fcfc486d820f51b641e1a172204dda27b43a763e4cea4909ccfb3e7e03。电脑生产identity.dpapi/trusted_devices.json在替换、正常重启和最终收尾前后字节相同。此为数据/可信记录保持证据，不替代Keystore实际认证或聊天/文件内容校验。

覆盖核对完成后USB设备断开，首次am start/pidof报device not found，未计启动成功。用户随后明确“已重新连接并解锁”，显式同serial重新启动MainActivity返回Status ok，应用PID7979；后续重复启动回执和原绑定列表状态保存phone-startup.json/phone-connection-final.json。连接页出现“正在连接并验证 · Wi-Fi”，两个既有设备记录均显示“未连接”，因此**原绑定实际认证尚未通过**，未改地址、重新绑定或清信任。没有执行全清单真机验收。

精确停止临时PID34124，从普通TEMP且无调试变量重启固定EXE为PID21636，窗口持续响应；release/备份及身份信任摘要核对通过。CDP9243/9244/9245与自有AVD5582/5583均无监听，测试实例/reverse/AVD已关闭；手机传送临时APK和自己的UI XML确认不存在，ADB服务保留，普通两端应用留运行。两处task-cache实际清理后核对不存在，命令副本、截图、日志、回执、产物及旧三文件备份保留。最终delivery-final.json通过后才释放#223；#224只维护七份相关文档和本地提交，不增加测试结论。

固定普通EXE路径为 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`；此次部署/前后metadata/产品按钮、正常启动和收尾回执在证据根final-deploy，备份在final-deploy/previous-release，持久命令在commands及final-deploy/commands。phone-metadata.py所有ADB显式-s；phone-startup-smoke.py只提取连接状态标签，不保存聊天正文；final-delivery-check.ps1仅复核，不重启应用。可复跑验证须新票，不能直接重跑replace/restart/install脚本覆盖当前普通实例。

## 解耦与第二阶段

解耦复查通过，范围为Usb.package→parse_package→Phone、Engine明确安装/重新核对及退出/清理调用链。新增纯解析函数仅在现有系统适配器内，优先当前用户块，包级兼容只读首个User块之前，所选范围空/重复拒绝；无跨用户字段借用。Backend、只读Snapshot、固化资源、状态拥有者及UI依赖方向不变，没有新增外部依赖或共享状态。证据为最终diff、调用方及review-final.md；功能测试不代替结构判断。

真实产品升级、数据/信任记录保持和手机启动已有#223子范围证据；原绑定/Keystore实际认证尚未建立，唯一条目 **RD-044** 按本修复版本记录部分通过并继续待用户集中真机测试。多设备/用户切换、空间不足、安装拒绝、拔插/传送中断、跨DPI/读屏及原投屏/外设硬件范围保持待用户集中验收。系统安装事务提交后仍不能保证取消会撤销安装，不自动回滚、降级或清数据。不推送。

## 旧工作区归档补充（2026-10-16）

#377由所属聊天完成管理归档，原C:/Users/jacky/.codex/worktrees/usb-update-api31/LinkOS及Git登记已移除，codex/usb-update-api31分支/2a9b0be提交保留且main包含。20项ignored dist/gen/历史实例回执已按原相对路径保存至D:/tool/LinkOS/.builds/old-worktree-release-20261016/usb-update-api31/preserved；本页所述D盘两个证据根原97个文件摘要保持。历史命令仍记录当时C盘来源，后续不能直接沿用旧工作区或已结束票号执行。详细SHA/归档/共享链接保持证据见[释放补充](Old_Worktree_Release_2026-10-16.md#所属聊天后续完成usb-update-api31)。本次没有业务修改或重新构建/测试/部署，不增加或撤销历史功能验收结论，也不继续旧待办。
