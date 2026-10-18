# 实时媒体输出恢复（2026-10-17）

## 状态与版本

独立工作区 `C:/Users/jacky/.codex/worktrees/media-output-recovery/LinkOS`，分支 `codex/media-output-recovery`，基线 `fe1662320221faf13be59db864e24b00d49fa50c`。用户要求修复#444麦克风输出阻塞，再排查摄像头读帧超时，并在修复后复测。当前**第一阶段#449通过；尚未部署或完成第二阶段**。

必要源码、构建/测试日志、SHA与原始回执稳定保存在 `D:/tool/LinkOS/.builds/media-output-recovery-20261017-01a14d31`：`source-red/green/final.json`、`artifacts.json`、`first-stage-summary.json`、`delivery/`、原生回归和AVD日志。秘密、测试身份与QR不提交。Android源码逐项匹配434，复用已验证的phone-package-434及instrumentation-434，不重新安装日常手机或变更手机权限。

## 根因与修复

- 音频：旧四包sync_channel在一次Full就判定系统输出失败，无法容忍网络突发或短时writer调度停顿。#446使用暂停200ms后正常读取的独立helper，稳定复现与真机相同错误；同时原生helper以50包/秒持续接收1500包静音PCM，30秒最大管道写入16ms，证明此原生定速窗口没有持续阻塞，不能将所有Full都当作设备已坏。修订保留四包上限，淘汰最旧待播数据并计数，不阻塞共享网络reader；单次OS管道写入达到2秒仍失败，关闭清队列/唤醒writer，复用原helper回收。
- 摄像头：SimpleMediaSource::Start持源slim_mutex调用stream Start；stream持自身锁再调用父源GetSourceAttributes，重入非递归源锁。#446实际source启动回归停在START_SOURCE_BEGIN并15秒超时。修订在source初始化时将只读帧路径传入stream，启动不再回调源属性；#449实际Start立即返回并成功取得460800字节NV12二维样本，Stop及缺失/陈旧输入黑屏通过。
- 诊断：GET /v1/peripherals的请求行增加只读`audio_dropped_packets`，由原媒体桥拥有，经Hub保存累计值；不是音频播放ACK，也不自动证明听感。媒体协议、认证、用户确认、系统权限和默认音频设备不改。

## 第一阶段证据

| 票号 | 实际结果 |
| --- | --- |
| #446 | 旧代码失败基线：音频消费者短停顿导致Full失败；原生Start超时。测试进程清理后failed释放，随后才修改代码。 |
| #447 | Rust lib5/bin114通过，12个硬件/手动宿主忽略；含突发恢复、有界淘汰/计数、持续写入停滞、关闭清理唤醒回归。正式`tauri/custom-protocol` EXE构建成功；原生50包/秒定速写入通过。首次冷启动API36既有全屏viewport检查超时；原生测试对平面长度的错误断言也未通过，整票failed。 |
| #448 | 官方LinkOS_API36/emulator-5580，API36、read-only/headless/no-snapshot；完整原434 APK/仪器，等效权限准备并预热10项后，当前候选Rust宿主与实际Camera2/TLS照片/方向/HOME/目录和清理，设备1与宿主1通过。首轮冷启动失败原因未完全证明，保留原日志，不把随后通过改写为首轮通过。原生平面长度断言仍失败，整票failed并停AVD释放。 |
| #449 | 修正**测试口径**后，原生实际源Start/stream events/RequestSample/460800字节NV12二维黑屏内容/Stop，以及原有COM属性、JPEG缩放和陈旧帧黑屏均通过。生产DLL与Rust未因该测试调整改变，逐项摘要证明仅verify.cpp变化；因此复用同源#447/#448。正式EXE独立实例media-output-449b，认证API、动态loopback、空可信设备、连接停止和合作退出通过。 |

原生测试曾用IMFSample::GetTotalLength断言二维样本长度；它报告0，不足以证明视频为空。依据[Microsoft IMF2DBuffer文档](https://learn.microsoft.com/en-us/windows/win32/api/mfobjects/nn-mfobjects-imf2dbuffer)，改用GetContiguousLength/ContiguousCopyTo检查真实二维内容；**未擅自给生产缓冲区添加SetCurrentLength**。隔离EXE首次停止调用漏传契约要求的空JSON对象，正确返回400并合作退出；之后以正确`{}`参数在新独立实例通过，分别保留两份回执。

第一阶段命令入口是持久证据根的`run.py`与`avd.py`，所有ADB显式`-s emulator-5580`；无真机通过或视觉/听感结论。所有自有AVD/宿主/reverse/原生测试进程已停止。Android未改，原434的core98/lint和APK证据仍适用；未为了复述而重复构建Android。

## 限定解耦复查

本次范围通过：Bridge拥有四包队列、计数、writer与close，网络reader只短暂取得队列锁且不执行系统写入；关闭清空待播数据并唤醒worker，真正故障仍走Hub原stop/独立retire。统计通过原Hub快照流向API，无UI状态反写或新共享控制器。源初始化单向把不可变帧路径交给stream，移除启动时stream→source属性回调及重复加锁。未新增依赖包、媒体协议、授权或持久化格式。功能回归与上述结构结论分别成立；真实设备音质/帧消费者仍须第二阶段。

## 下一步

第一阶段后先提交本轮实现，再在唯一RD清单登记实现SHA。然后另取第二阶段票，保存原电脑身份/信任/偏好及旧三文件，部署`delivery/`完整EXE/helper/DLL，原手机434不变。验证前台/后台持续麦克风、audio_dropped_packets与Windows虚拟录音端实际电平；系统虚拟摄像头持续读取非陈旧真实手机帧，补双采集、停止/取消/断连及资源回收。当前未据源码或第一阶段关闭RD-051。

main既有未提交workbook七行来自其他任务，保留且不纳入本任务。合入仍须满足干净main/最新候选/共享FIFO条件；不推送。
