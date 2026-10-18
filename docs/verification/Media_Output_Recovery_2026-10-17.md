# 实时媒体输出恢复（2026-10-17）

最新候选为delivery-final5/artifacts-final5.json/source-final5.json，最终第一阶段#459通过；下方#449/456及其待测状态保留为过程证据。最终实体复测继续。

## #457–459 持续替换竞争

#457保原配置部署dad09d8后，真实手机画面首次非黑（36样本、YAVG70.05–72.66），但150输入包时“无法替换本机存储”，实际只消费1.64秒，整票failed。SHCreateStreamOnFileEx的共享模式不含FILE_SHARE_DELETE，解码持有文件时阻止producer原子替换。改为CreateFileW共享READ/WRITE/DELETE，最多2MiB完整内存快照，先关文件再WIC解码；缺失/陈旧/错误仍黑屏，不重试放宽权限。随机目录另改用16字节CSPRNG的32位hex，避免原base64中的路径分隔符。#458 Rust119与同源原生生命周期/节流/黑屏通过，但延长测试前发现stderr须并发有界读取，故interrupted清理释放后调整测试。#459 Rust119、显式Bridge→注册FrameServer在持续替换期间10秒非黑输出及32hex/目录清理、正式custom-protocol EXE隔离API/合作退出0通过；注册DLL匹配731e8e3c…，原生复用同源#458，Android复用同源#448。真实手机/HOME/双采集仍须最终实体票，不把短窗口画面当持续通过。

解耦补充：内存快照只在Windows媒体源内部，文件句柄在解码前释放；producer继续独占原子替换，无新重试控制器、共享锁或协议变化。帧内存输入上限2MiB；测试stderr独立有界drain，不把测试管道堵塞误当生产故障。

## 状态与版本

独立工作区 `C:/Users/jacky/.codex/worktrees/media-output-recovery/LinkOS`，分支 `codex/media-output-recovery`，基线 `fe1662320221faf13be59db864e24b00d49fa50c`。用户要求修复#444麦克风输出阻塞，再排查摄像头读帧超时，并在修复后复测。当前**最终第一阶段#456通过；#450麦克风子范围通过；追加摄像头路径修复待最终真机复测**。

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

## #450–456 真实消费者发现与追加修复（取代上节旧下一步）

- #450麦克风前台60秒、HOME60秒、双采集30秒持续，最终12908包、淘汰10包（约0.077%）；CABLE Output实际10秒峰值−2.88dB、RMS−20.81dB、463050样本。用户已发声，仅统计电平。电脑精确停止camera后microphone继续，手机停止全部采集后无服务/helper。相机0帧/I/O error，整票failed，不能据FFmpeg退出0通过。
- #451查明注册表COM路径是ProgramFiles副本，仍为旧SHA dab0198f…；先前遗漏更新。FrameServer首样本看门狗0xc00d4e24。MFTrace自动提权后没有有效消费者回执，不算通过；诊断结束。
- #452备份后通过既有install-camera.ps1更新实际注册DLL，匹配8ea738d3…；超时消除，但10秒2859样本全部YAVG16，手机实时JPEG均值约125，仍failed。麦克风请求在相机预览页未确认而超时，未算双采集通过。
- #453临时、显式启用的独立ETW仅记录帧路径/读取阶段：FrameServer对实际持续存在的AppData帧路径GetFileAttributesExW返回80070003。自有ETW/采集/消费者清理后释放票；临时诊断补丁仅保存在ignored证据，已从最终源码移除。
- #454独立原生测试把受控JPEG放在自有ProgramData目录，补LOCAL_SERVICE RX，同一消费者得到813非黑样本/YAVG77.875。测试图不算手机验收；helper/设备/测试目录全部清理。
- 最终CameraDirectory由Bridge持有：SHGetKnownFolderPath定位ProgramData，每次128位随机目录，create_dir拒绝既有路径；任何图像写入前移除继承DACL，仅当前用户/SYSTEM/管理员可写、LOCAL_SERVICE只读。失败或Drop只删除自己的frame.jpg、frame.pending及空目录，不扫描或放宽私有目录。原身份/信任位置不变，实例按采集随机目录隔离。RequestSample增加最多34ms本地节流，避免数百fps重复解码；停止最多等待一个本地帧间隔，不等待网络。
- #455 Rust119和原生Start/460800字节二维帧/黑屏/8样本375ms通过；新增真实系统回归发现SID筛选误含前缀S，启动前拒绝且空目录回收，整票failed。关闭票后修正。
- #456 Rust lib5/bin114通过，13硬件项默认忽略；显式运行新增camera_frames_reach_system_consumer_and_clean_up，真正Bridge→受限随机ProgramData→注册FrameServer→FFmpeg至少8个非黑样本→目录删除通过。原生源码与#455相同；正式custom-protocol release及media-output-456独立认证API/loopback/空设备/停止连接/合作退出0通过。Android未改，复用#448 API36，不重建或重装手机。

最终候选delivery-final3/与artifacts-final3.json，源码source-final3.json、阶段摘要first-stage-final3-summary.json。提交追加实现、更新RD后，另取实体票保原配置部署；必须核对注册位置DLL，不能只更新EXE旁副本。

追加限定解耦通过：临时公共目录/清理由Windows Bridge拥有，不回写UI或手机；可见目录只有短时授权帧，服务只有RX。原生节流限定单流、单帧间隔，不引入全局计时器/后台任务或反向源回调。目录、会话控制与音频队列各自保有资源责任。真实听感、长时锁屏/撤权和完整厂商矩阵仍未覆盖。
