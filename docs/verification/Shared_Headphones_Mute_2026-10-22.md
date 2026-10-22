# 共享耳机来源设备静音

实现 `15688ba`，基线 `5d818c3`。用户明确要求两个方向：电脑声音到手机耳机时沿用 Windows 采集端静音租约；手机声音到电脑耳机时新增手机媒体静音，停止后恢复原静音状态。未安装日常双端、未发布或推送。

文档候选`d4832a608a9b221783ad24540aac9def8261a7cb`已于#873从`5d818c3d7b1b3171e9e912d7262484629537b5ce`快进main；main干净，实际8个Android输入摘要与#870完全一致，随即释放合入票。#874仅本文件记录收尾，不新增功能测试结果。

任务结束已删除独占`android/app/build`、`android/core/build`、`android/notificationFixture/build`、`android/.gradle`及空`.kotlin`：共4473文件、154,523,351逻辑字节，删除后不存在。清理前核对绝对路径、无Git跟踪文件及重解析点；共享Gradle/SDK/JDK保持。自有workbook活动条目已移除，管理worktree已归档，附件类型archived_worktree、原目录不存在且Git worktree登记移除；源码/提交/恢复快照保留。原始APK/报告/缓存已不可用，不宣称该逻辑字节数等于实际磁盘净释放量。

## 实现与解耦

`MediaMuteLease.kt` 仅由 `AudioShareService` 的手机发送分支持有；先建立系统采集，再持有媒体静音租约，采集初始化失败不修改声音。服务销毁即使采集关闭异常也尝试释放；原本已静音保持原状，不写媒体音量数值，不动铃声/闹钟/通话或默认音频设备。用户自行取消静音时结束释放不会再次静音。单进程重复租约拒绝，持久标记写入失败回滚。

应用启动的组合入口只尝试恢复上次遗留租约。Android 强杀进程无法保证立即运行清理，需要下次启动 LinkOS 才尝试恢复；恢复失败保留标记。不宣称系统/OEM或强杀场景已经实测。Windows 的独立原生守护与管道租约保持原实现。

限定解耦复查通过：静音与恢复属于 app 平台适配器，core、线协议、UI、共用 `PlaybackRecorder` 和投屏调用链未改；Service 是资源所有者，Application 仅组合启动恢复。测试用独立 UID 的 notificationFixture 合成音，不读取或保存用户 PCM，不产生假在线设备。

## 第一阶段

FIFO #870 通过；#866/#868/#869均在等待时撤回，未冒充测试。官方 LinkOS_API36 / emulator-5580，Android 16 / API36 AOSP x86_64。本任务启动 headless AVD，系统采集对话框明确选择整个屏幕并确认；仅测试模拟器。

- Gradle `:app:assembleDebug :app:assembleDebugAndroidTest :notificationFixture:assembleDebug :app:lintDebug --offline --console=plain --no-daemon` 通过，lint 0 Error/Fatal、43 Warning。两APK和独立夹具均由该 worktree 构建。
- `AudioShareDeviceTest#mediaMuteRestoresAndPreservesOriginalMute` 通过：实际媒体静音、结束恢复、重复关闭、音量值保持和原本静音保持。
- `AudioShareDeviceTest#mutedPhoneStillCapturesExternalSyntheticMedia` 通过：先启动 `dev.linkos.notificationfixture/.AudioToneActivity` 的独立合成媒体源；静音前采集峰值 >100，取得手机媒体静音并排空旧缓冲后采集峰值仍 >100；系统撤回后采集释放且恢复非静音。不是静音 PCM 假通过，也不代表物理扬声器听感。
- 既有 `actualStereoAudioTrackSharedPlaybackAndRelease`、`headphoneSelectorNeverIncludesSpeakerOrSco`、`notificationStopTokensDoNotChangeOtherGenerations` 3项通过。
- `:core:test --tests dev.linkos.core.AudioShareControllerTest` 4项通过，0失败/错误/跳过。

8个本轮Android源码文件（含测试/Manifest）按路径排序，以 `路径:文件SHA256\n` 拼接后的SHA256：`fcfdc56b6b770ac3ac16d18a59f68a5ff3f62d3fa55f56c9ec17febf20d94e94`。Windows源码未改，本轮只静态检查原采集分支持有 `MuteLease`、原状态恢复及销毁路径，未新增 Windows 听感结果。

测试结束已停止夹具与模拟器 LinkOS、删除模拟器临时XML并关闭本任务启动的AVD；Gradle进程结束后释放票。原始构建/测试产物按任务规则清理，不作为长期证据保留；仅本文文字结论有效。

## 第二阶段

新增静音范围重开 RD-047；历史用户确认的连续性通过保留，不能当作本次手机静音验收。具体准备、步骤和通过标准只维护在 [真机待测清单](Real_Device_Pending.md)，状态为待用户集中真机测试。Huawei/OEM对媒体静音和采集的行为、真实AirPods双向听感、后台/锁屏、断连/停止、用户音量操作与异常退出恢复尚未验收。
