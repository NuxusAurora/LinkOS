# USB 蓝牙兼容与 0.2.24/code27 · 2026-10-25

状态：实现 `0e2afea9329ee178d6f73d5e4e7a3baf7e20a0a9`，第一阶段最终 #1128 通过；0.2.24/code27已发布服务器，双平台公告/五公网JSON/四完整载荷SHA均核验通过，实体 USB 蓝牙 RD-102 待用户集中真机测试。

基线 main c1c96e6，本聊天独立 worktree `C:/Users/jacky/.codex/worktrees/usb-bluetooth-compat/LinkOS`，分支 `codex/usb-bluetooth-compat`。用户授权兼容台式机 USB 蓝牙并推送服务器，未提供适配器型号或实际错误；只能确认 WinRT 单入口和错误码丢失是现有兼容限制，不断言特定硬件根因。

实现及边界见 `docs/plans/USB_Bluetooth_Compatibility.md` 与功能维护的 `references/chat-bluetooth.md` USB 节。原 WinRT 通道优先，10秒启动超时/失败后自动尝试原生 RFCOMM；唯一有效经典无线电才发布地址，多适配器后备路径拒绝歧义。系统认证/加密与 LinkOS TLS/SPKI/挑战认证保持。BLE-only、第三方私有驱动、换适配器后的旧地址/系统配对和实际吞吐不作成功承诺。

解耦后置复核及代码审查：通过，限两种系统适配器与直接会话调用链。`rfcomm.rs`只组合两种系统适配器，`session.rs`只改变连接类型及满额关闭方式；字节流之后完全沿用原引导、TLS及认证路由。OS资源/SDP、缓冲、关闭分别由适配器所有者清理，未引入UI/业务反向依赖或重复持久状态。SDP仅注册成功才取得删除资格，停止/任务失败时注销；socket/WSA由所有权释放。新增对端EOF回归已发现并修正split半部生命周期问题；没有遗留可行动的本轮代码缺陷。真实驱动、配对和SDP仍未验证，不能以结构检查或TCP测试替代。

## 静态与构建

隔离 `cargo check --tests` 已通过。初轮发现测试对 DuplexStream 错用 split 方法及 Windows packed SOCKADDR 字段借用，两处已修正后通过；无运行测试票混用。构建缓存为 `D:/tool/LinkOS/.builds/usb-bluetooth-compat-20261025`，工具及Node依赖为本任务junction只读复用原安装。

## 第一阶段

最终#1128结果、正式产物、输入摘要与命令见下节；原生字节泵以真实Windows loopback TCP socket验证，不替代RFCOMM硬件。

## 第二阶段与发布

真实USB型号/驱动、系统配对与SDP、原WinRT/后备通道TLS、聊天/文件双向实收、插拔重启与多适配器场景待用户集中真机测试；已登记唯一清单RD-102。服务器已以原发布器及aurora-release锁执行，下载与同版本双平台公告均已核验；本轮不自动安装日常设备或推送Git源码。

## 最终第一阶段 #1128

从冻结修订内容运行 `cargo test --locked --offline --manifest-path windows/src-tauri/Cargo.toml`：lib10、bin256全部通过，24项专项默认ignored；其中正式签名/篡改拒绝与精确Windows差分2项后来使用实际候选和显式环境单独运行通过，没有把其余22项算通过。新增RFCOMM6项全部通过，包括唯一地址/拒绝歧义、原通道成功不启后备、失败错误码和真实Windows TCP socket的双向超过1MiB/背压/主动销毁/对端EOF；不代表蓝牙射频。

Node38、TS/Vite通过。Android `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process -I ../scripts/screen-video-stream.init.gradle` 最终通过；core180是同源#1127实际结果，最终任务up-to-date有效复用。lint XML为0 Error/53条Warning issue；没有修订无关警告。原生同源构建和实际COM Start/8帧312ms/Stop/JPEG失效验证复用#1127，native源码未变。

官方LinkOS_API36 / emulator-5580 / Android16 API36 / user0，当前同签0.2.24/code27 APK：PinnedTrust/TransportFailure/TrustMigration共6项、ReleaseNotes/UpdateSettings共3项及实际APK差分/完整原签名集合/目标匹配/篡改拒绝1项均通过。已查看真实更新页，显示0.2.24和USB兼容说明；12份APK公告与唯一Markdown源全字节一致。初次测试夹具setup误用run-as访问外部存储被权限拒绝，在任何旧目录变更前停止；核实原目录后改用既有shell组权限，同盘改名保全/恢复原release-delta。三张原私有截图以exec-out二进制流保存/恢复并逐字节核对；未重置AVD、重启共享ADB或操作真手机，自有AVD已关闭。

正式正常优化release构建4m24s，原签名与受签版本保持；7-Zip解开NSIS后包内EXE SHA `f06dd32341cdcf5bf9aa8afa41c3d46c983d2df3d030900be0778c1ac203cf6e`，两个native资源与本轮输出完全相同。包内主程序与delivery只有Tauri NSS/UNK标记差异，按原平台约定仅归一该标记后全字节一致。实际包内EXE以`--test-instance usbbt-r024`启动，API版本0.2.24、网络更新禁用/空设备、物理蓝牙409拒绝且Wi-Fi原端点保持；调用原停止连接后核对精确PID/路径并结束，仅清本实例。日常Windows/真实手机未安装。

602项源码/协议/脚本/公告归一化输入映射SHA `154b9ab1cdf02f4bb0e17812416cceff5fba3a10448d8fa91fcf7d494707a13f`，测试/构建/提交前一致；#1127映射`1b4fbc4c6a0e9220198f588f5468107e7ff338781afaa1c44a39a2ad200d545f`仅保留有效未变子范围。APK证书`fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`保持。精确0.2.23基线从服务器不可变载荷取回，与历史发布记录完整SHA一致，双端Python全字节重建一致。

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.24_x64-setup.exe | 19192573 | `a225d71ab2f0404c1e1538a52384af8fd12e56b37ce63dbcf731a8c268ee2865` |
| LinkOS.apk | 40994585 | `42e52d050ef443e8838388ebd0a37d9987f7aa0cdb41cdafa4103a58e9caf784` |
| windows-from-0.2.23.ldp | 19149106 | `04bf94126721b9cc073c0486dab4213937d6290889cae32001605814c83158f2` |
| android-from-0.2.23.ldp | 52643 | `a0fc76cd56ba4430ec9cbc2e7237c3777aff9697d47ab3697259eba5075019b0` |

Windows差分接近完整包，不宣称明显节省；Android差分约53KB。原始任务包/证据已按下节清理，不再可用；必要时从源码配方或不可变正式下载恢复。

## 初轮 #1127 与修订

#1127整体failed：Rust lib10通过，bin255通过/1失败/24 ignored；新增remote-close测试在2秒超时，定位为split DuplexStream另一半仍存活导致EOF未发布，已在释放票后增加写半部显式shutdown，不延长超时掩盖问题。Node37通过/1失败，最新公告缺已有跨平台公告测试要求的Wi-Fi标记，已补充实际功能边界（投屏/实时声音仍需Wi-Fi）。core180、双APK/lint及native COM Start/八帧312ms/Stop和JPEG失效检查通过；未启动AVD、日常设备或发布，无测试端口/设备改动。原包因公告变化不作为最终候选。另在WinRT发布前复用原endpoint契约拒绝驱动零值/非法地址，失败走后备而不发布错误QR。已由新票#1128复验通过。

## 合入与服务器发布 #1129–1131

#1129原package-release.py固定实现0e2afea与proof1128导出，四SHA、精确差分复建/原publisher.validate、Android六字段及唯一公告源一致。#1130将main从c1c96e6固定快进51af1a6b78a22366dc982fdd5a815d606e229ef0，合后指针/干净状态及602输入全部一致，立即释放main锁；发布不占main锁。

#1131唯一上传/home/ubuntu/linkos-release-usbbt-r024-20261025，原publish-linkos.py在aurora-release锁下一次返回published，Nginx语法/重载和清单/差分路由通过。沿用既有IP SSH主机信任与密钥，不增加或放宽host key。同锁公告辅助脚本仅插入0.2.24 article，旧页SHA `1adbed88f5cb84c958561712eef4ec41ad894ce8d977a5f6c32ee20d61f92bf7`守卫，移除新article全字节恢复旧页；新页SHA `9ab0f419e0a29e49072a28f263e0703be77d4c3f7014be5ff397e3b010c9a8c7`与公网正文一致。辅助脚本的本机预检最初因Linux fcntl顶层导入失败，改为仅main导入后静态预演通过；发生在任何服务器写入前，未重复发布。

五公网JSON（两latest/两delta/Windows不可变说明）、同版本双平台公告和官网index→app→tools版本链/下载入口逐项一致；四载荷均用1MiB有界206/Content-Range分段完整读取，全部SHA与上表一致。服务器新四载荷及旧0.2.23 NSIS/APK SHA均正确，旧包未覆盖。下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.24/LinkOS-0.2.24-setup.exe)、[Android 12+](https://nuxusaurora.cn/updates/linkos/android/27/LinkOS.apk)、[双平台公告](https://nuxusaurora.cn/projects/linkos/updates/)。日常手机/电脑未代理安装、未推送Git源码；USB实体RD-102和真实更新RD-059/060/066继续待集中，不把发布算实体通过。

## 清理

公网核验完，在aurora-release锁下再次确认当前版本/公告SHA/正式载荷存在，删除本次上传、公告辅助目录和本次发布备份，23文件79,522,686逻辑字节；正式新旧载荷保持。本地逐项核对精确绝对路径、归属、无Git跟踪/重解析点/活动进程后，删除本任务缓存、worktree自有Android/Gradle/Kotlin构建、dist/gen/target、local.properties和usbbt-r024隔离profile，16,612文件5,526,838,886逻辑字节，9个目录均确认不存在；两自有依赖junction入口移除，共享目标保持。原始包/回执/日志/截图/辅助脚本已不可用，仅保留本文必要文字/版本/票号/摘要/未测项。逻辑字节数不等于准确净磁盘释放量；日常安装、共享依赖/工具、他任务和用户资料保持。#1132仅六文档收尾快进main。管理归档工具返回primary checkout cannot be removed，故保留本聊天干净源码worktree，不绕保护手动删除；本任务全部生成物/独占缓存与活动workbook登记已清，其他记录保持。#1133仅三份文档记录此实际限制，无追加构建、安装、发布或Git推送。
