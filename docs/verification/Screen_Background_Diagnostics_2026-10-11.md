# 手机后台投屏断开排查（2026-10-11）

用户的Huawei PLA-AL10 / Android12 API31在切到桌面或其他App后约10秒断开电脑连接。USB充电时不复现，拔USB后重复复现；设备使用真实Wi-Fi LAN，手机无ADB reverse，电脑地址来自WLAN网卡。用户确认LinkOS原为华为应用启动“自动管理”，改成“手动管理”后反馈“好了”。这次恢复依赖设备设置；没有修改投屏保活、协议、权限、心跳或超时。

## 首因证据与适用边界

- 手机进程存活，采集服务退出；系统MediaProjection stop发生在连接错误之后。屏幕当时未锁定，10分钟屏幕超时、stay-awake关闭；标准后台app-op允许、deviceidle白名单已包含本应用。
- 私有元数据第一次复现：media_bound=851297760ms，control_transport_failed=851305379ms（SocketException、非pong timeout），media_closed=851305383ms（TransportUnavailableException/SocketException），encoder_send_failed=851305387ms，controller_end=851305393ms，随后projection_stop/service_destroy。时间为Android单调时钟，不对应电脑墙钟。
- 首版只记录异常类别，不能从它推断具体errno、TCP对端或哪项厂商内部规则。第二版增加固定错误枚举、主动关闭标记及网络/电源状态；安装后用户先切手动管理，故没有捕获第二版失败。手机已拔USB，之后一次只读日志请求提示device not found，没有重启ADB或要求重接。
- 用户反馈说明启动管理设置是本机复现的关键条件。手动管理后的持续时长没有由ADB计时，不把该反馈扩大为10分钟、锁屏、温度、网络切换或完整OEM矩阵通过。华为官方把App launch与Battery optimization列为独立设置：[官方后台应用排查](https://consumer.huawei.com/en/support/content/en-us00428704/)。

## 实现与职责

基线main `6f12f691962ce8f04cd384aea10d8b6770e0634a`；设计工作区`C:/Users/jacky/.codex/worktrees/screen-background-fix/LinkOS` / `codex/screen-background-fix`。

`ScreenSessionDiagnostics.kt`用AtomicFile保存最多32条到应用私有`files/screen-session-diagnostics.json`，只在绑定、异常与结束写入。包含单调时间、固定事件/终态、异常类别与固定错误枚举、主动关闭、Wi-Fi/蜂窝/validated/notSuspended、交互/省电/充电布尔值及进程importance；不保存帧、身份、请求ID、地址、异常原文。原始SocketException消息只用于分类，不持久化。

平台组合根向纯Controller注入可选结束观察器、向PairingClient注入可选通用失败观察器；PairingClient不引用screen模块，局部AtomicBoolean仅标记自己的cancel/close，不改变传输行为。采集服务仍拥有投影/编码器/媒体协程，Runtime仍拥有连接活动原因，Windows Hub仍拥有媒体活性/队列。没有新增公共管理器、自动采集或资源锁。

## 验证、失败与来源

所有申请来自上述设计worktree，owner=`screen-background-fix-20261011`，共享schema v1全局FIFO，资源清理后释放。

| 票号 | 范围及结果 |
| --- | --- |
| #225 | 初次USB诊断设备不可用，not-run；仅结束自己阻塞的ADB读取，原ADB server未动 |
| #226 | core78/build/lint及AVD Home/Settings各30秒持续连接；20秒不同画面17.72fps低于24，整票failed，保留失败 |
| #227 | 第一版诊断core79（Controller4含观察器异常/旧请求回归）、两APK/lint0错误20警告3提示；API36 AOSP AVD B实际授权/拒绝、AVC→签名WSS→Tauri WebCodecs、Home/Settings各30秒、两端停止/重新确认/原控制断连通过。动态20.02秒不同26.519fps，本地receive→draw p95 21.1ms、pending最大4、decodeQueue最大0。并非端到端延迟或新版10分钟测试。用户拔USB再次复现，读到上述顺序；诊断子功能passed，不表示原故障已修复 |
| #228 | 第二版诊断两APK/lint通过；core79同源缓存复用。API36 B隐私/有界存储及IO失败不抛入传输清理仪器2通过（0.466s）。同签名Huawei install-r及MainActivity冷启动成功；用户确认手动管理后恢复。新增错误枚举只在失败记录中使用，未重跑#227短视频矩阵，不扩大其同源受测范围 |

环境：JDK21.0.12.1、SDK36、LinkOS_API36_B / emulator-5582，独立TEMP/TMP及输出；Gradle工具缓存复用。电脑运行源码未修改，实际AVD用既有同main基线的隔离EXE，测试实例动态端口/reverse，未替换普通电脑。

命令入口（先按测试技能取号）：

```powershell
rtk proxy python -B D:/tool/LinkOS/.builds/screen-background-fix-20261011/commands/run.py build network-diagnostics-build.txt
rtk proxy python -B D:/tool/LinkOS/.builds/screen-background-fix-20261011/commands/run.py start
rtk proxy python -B D:/tool/LinkOS/.builds/screen-background-fix-20261011/commands/run.py runtime <票号> diagnostics-runtime
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 shell am instrument -w -e class dev.linkos.app.screen.ScreenSessionDiagnosticsDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
rtk proxy python -B D:/tool/LinkOS/.builds/screen-background-fix-20261011/commands/run.py cleanup
```

复跑时run.py会在本任务根下创建task-cache；不要盲用命令副本安装真实手机或覆盖已有证据。实体同签名APK安装先单独取号、核对原签名与明确目标，以install-r保留数据；不清信任、降级或卸载。配置特殊权限由用户操作系统页。

持久根`D:/tool/LinkOS/.builds/screen-background-fix-20261011`：`diagnostics-runtime/result.json`、两轮build/instrument日志、`network-diagnostics-receipt.json`保存112输入文件SHA及当前APK SHA；`phone-diagnostics-v1.json`保留首因，`phone-diagnostic-install.txt`为第二次安装。当前物理手机0.1.1/code2诊断APK为`LinkOS-network-diagnostics.apk`，仪器APK仅AVD；普通电脑USB升级内嵌APK未重打包。回滚APK与原信任备份属于私有ignored证据，不进入Git。

## 限定解耦复查

通过：检查最终Android组合根、PairingClient关闭/取消/失败、Controller终态/旧ID与CaptureService回收，以及新增仪器/宿主选项调用链。平台诊断依赖由组合根注入，纯core没有Android/IO依赖；PairingClient没有screen依赖；观察器和私有IO失败均吞掉，原状态/释放路径保持。core回归证明旧ID不报告、当前失败即使观察器抛错仍关闭媒体/采集，仪器证明存储不可用不抛异常。诊断回调同步且仅离散事件写入；这一结构结论与AVD功能结果分别成立，不代表真实厂商功耗/调度验证。

下一步集中真机按RD-043补测手动后台管理状态下Home/其他App至少60秒、长时及原矩阵；停止/撤权/断网后核对资源清理与必要的新系统确认。

## 旧工作区归档补充（2026-10-16）

用户本次仅授权旧工作区释放，替代本聊天未结束的历史开发/构建/部署/真机测试/关机待办。所属聊天按FIFO #369用管理工具归档上述screen-background-fix工作区，附件、磁盘和Git登记移除已核对，分支/提交与可恢复快照保留。完整事实及范围见[释放记录](Old_Worktree_Release_2026-10-16.md#所属聊天后续完成screen-background-fix)，不新增功能验收结论。

两份APK、原日志/命令/rollback仍在本记录D盘稳定根；47项必要ignored文件保全且SHA一致，新增报告按原相对路径位于`worktree-preserved-20261016/`，清单/回执`worktree-archive-20261016.json`。历史commands/run.py等脚本的root及部分依赖指向旧工作区，仅保存当轮环境；以后明确需要复跑时从最新main准备可用隔离工作区并调整路径、重新取号，不直接执行旧路径或继续旧待办。本次没有启动该复跑。
