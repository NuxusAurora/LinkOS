# 手机屏幕投屏

## 视频第2步维护入口（2026-10-07）

实现b00c50a，`protocol/screen-media-v1.json`、core `ScreenMediaProtocol.kt`、Rust `screen_media.rs`及纯库lib.rs。纯层拥有协商值和assembler残片；无平台/UI/生产Controller/Hub依赖，local transport和时间由适配器传入。LPSV64字节、AVC Annex B、连接binding/请求ID、严格代际/序号/PTS、首IDR；接收能力只能收窄，单AU2 MiB、块60,000、连续offset且不交错，首片500ms到期。非法输入清空残片并要求新配置+IDR；不同local transport拒绝且不改状态。协议字段不授信。

后续修改先更新唯一协议及共享向量，再两端模块/回归；config/NAL这里只验证包络，不能把通过当作码流解码或SPS实际尺寸有效。第3步需在正式认证/每次系统授权后构造assembler，在同一有序媒体流按配置→首IDR交付，限制发送/完成AU/decoder队列，查询真实codec支持和实际输出尺寸；即使没有后续包也定时调用expire清理失联残片，静态画面活性由单独心跳判断。停止/断连/撤权销毁对象，`close()`只关闭可恢复代际，不能留作授权对象；不自动JPEG回退，不把测试通道改为生产认证。

验证按FIFO执行Rust `cargo test --lib`、core:test及两APK/lint；B5582显式安装，唯一JSON推入app私有files，`ScreenMediaDeviceTest`消费同源5有效/39非法控制、7协商、19包、26轨迹。命令/清理见RUNBOOK及 `docs/verification/Screen_Media_Contract_2026-10-07.md`；#150 Rust5/core75/lint0/ART1通过，未测试UI/视频播放。正式步骤3–6未接入；首版RD-043待测版本保持，本步只补前置证据，JPEG旧失败不重算通过。

## 首版与第1步历史

用户另要求参考大厂解决卡顿。官方调研与视频链路规划见 `docs/plans/Screen_Video_Pipeline.md`：MediaProjection → MediaCodec Surface/H.264 → 有限媒体队列 → 电脑低延迟解码/推送显示。正式 H.264 链路尚未接入，硬件编解码能力未验证；不要把规划的流控/新通道套用到现有 JPEG 契约。当前 JPEG 候选动态约13fps，第一阶段未通过，仍未提交或交付；下述v2/诊断入口为未提交候选源码，首版有效证据仍只适用v1。

2026-10-07视频步骤1能力探针 `80319dd` / FIFO #149通过，见 `docs/verification/Screen_Video_Capability_2026-10-07.md`。入口为androidTest的VideoProbeActivity/VideoProbeService、`android/app/src/videoProbe/AndroidManifest.xml`、`scripts/screen-video-probe.init.gradle`及`screen-video-probe.mjs`/`scripts/lib/screen-video-*.mjs`。显式init脚本仅选择测试manifest；正式APK/生产协议不变。采集资源归服务，临时包预算归Node，decoder/一个最新VideoFrame归WebView；模块不依赖生产Controller/Hub，不借用Kotlin运行时。修改时同步有界解析回归、真实系统拒绝/授权、实际AVC播放/不同画面和停止释放；脚本要求本worktree全局活动票及专用B，通过test-instance隔离。测试入口/产物在RUNBOOK，不得把CDP/loopback令牌当正式身份认证媒体通道。当前约29.47fps仅为20秒软件编码能力探针；真实硬件、WSS/LAN、方向变化及10分钟门槛未验证，步骤2–6未接入，JPEG旧失败结果不因此重算通过。

用户2026-10-07授权首版：选择已绑定电脑、Wi-Fi画面显示、系统每次确认、两端停止。仅屏幕；无输入控制/音频/录像/自动采集。#142第一阶段通过，证据见 `docs/verification/Screen_Mirroring_2026-10-07.md`，真机按唯一清单集中验收。

2026-10-07用户反馈Mate70 Pro同Wi-Fi动画/滑动不流畅。修复开发中：screen-v2采集/显示目标30fps，工作耗时包含在帧间隔内；电脑保留v1的8fps/16次解码预算，v2使用60次预算容忍抖动。新手机需新版电脑，旧电脑不支持时不能当作网络问题。新证据在 `docs/verification/Screen_Smooth_2026-10-07.md`，首版证据不证明30fps或实体LAN性能。

新增入口：`protocol/screen-v2.json`及两端共享向量；版本绑定单次start、状态/ACK、帧和stop，不允许混版。控制器仍拥有认证状态，采集服务独占并回收复用的行对齐/裁剪像素缓冲和最新JPEG；等待ACK覆盖最新原始画面，允许发送才编码，最终静态变化不丢失。尺寸变化/结束回收像素，单个在途包、64000载荷、1280/720尺寸不变。慢网络不排队，不把30fps目标当保证。

viewer按33.333ms时隙扣除IPC耗时，`screen_frame(id,afterSequence)`/Hub.frame只传新JPEG；`unchanged=true`保留已有图，stale/停止为false并清图。只读状态不先clone再clear大图。保留停止代际和卸载清理；平台服务和Hub不反向依赖UI，未修改其他功能/身份/持久化。

性能联调：仅测试APK中的ScreenMotionActivity绘制真实动态场景，经系统采集发送，未注入伪造线上帧。脚本测6秒接收序号速率、原生img实际load数及不同JPEG数，`motion.json`留证；新版默认至少18不同画面/秒，旧版比较显式`--min-fps 0`仅作基线。测试Activity位于androidTest，不进入应用APK；exported入口仅存在测试APK，结束force-stop测试包。不能拿序号心跳/重复JPEG当流畅性证明。

诊断所有者：ScreenController.performance返回独立ScreenPerformance计数快照，worker用work记录采集/编码耗时、控制器按同一单调时钟记录ACK耗时；不更新UI StateFlow，下一次prepare清零，旧ID不能污染。Hub的只读本地Snapshot含decoded/decode_us，不属于网络契约。脚本按动态阶段计数差计算采集/编码/ACK/解码均值，旧版无接口为null。只保存非敏感数值，不写系统/用户数据，不把诊断作为性能通过。场景Java仅依赖Android类，独立测试APK不能借用目标APP的Kotlin运行时。

## 入口与依赖

- `protocol/screen-v1.json` 与 Kotlin `ScreenController.kt` / Rust `screen.rs`：独立 LPSC/JSON 契约和两端共享向量。SessionRouter/session.rs 在文件之前分派；认证成功才 attach，断连/revoke 的 Guard/扩展清理。
- Kotlin ScreenController 拥有目标电脑、请求ID、单次授权状态、序号/在途帧和只读 StateFlow。`prepare` 对当前 Wi-Fi 认证连接绑定请求；连接变化清除；`activate` 仅接收相同待授权ID。系统采集关闭通过注入的 ID 限定停止广播，不依赖页面。
- Android `screen/ScreenActivity.kt` 选择已绑定电脑，复用 PairingController.resume；系统 ActivityResult 后启动 `ScreenCaptureService.kt`。服务声明 mediaProjection FGS，在 getMediaProjection 前进入前台；不存 token，不重启自动采集；通知/页面停止。
- LinkRuntime 通过独立屏幕页可见计数及 screen.active 的去重观察聚合连接活动原因。授权弹窗和采集不依赖 ChatService；结束恢复原策略。不要在所有 idle/connected 状态更新时关闭手动连接，也不要让另一页面的 onStop 覆盖屏幕页活动。
- ScreenCaptureService 独占一个 VirtualDisplay、两个图像缓冲和一个最新JPEG；handler串行转换/尺寸变化/销毁。14+ onCapturedContentResize 复用 resize/setSurface，不重复 createVirtualDisplay；31–33 配置变化同路处理。
- Rust screen::Hub 只有认证会话和单个活跃投屏。`screen_window.rs` 独立适配窗口，main.rs注入/命令/关闭；WebView只消费快照。`screen-viewer.ts` 显示独立窗口；`screen-panel.ts` 主窗摘要/停止；窗口 capabilities 仅本地 screen-*。

## 关键约束

1. 不从绑定/蓝牙发现获得屏幕权限；手机用户每次系统确认。授权期间换电脑/断连使旧ID失效；拒绝不会发送 screen_start。
2. 首版只 Wi-Fi，不改变身份/绑定/摄像头/文件契约。连接时不自动发送新协议，新电脑不向旧手机发未知控制；两端升级才支持投屏，旧电脑收到用户主动 screen_start 可能拒绝并断连。
3. 一次只向一台电脑发送；电脑同时最多一个投屏，其他手机收到失败。帧必须属于同一认证会话与请求ID；二进制尺寸/序号/时间/JPEG逐项检查，JPEG解码前限制像素。
4. 首版v1的8fps及16次/秒解码预算保留；v2按上文30fps时隙/60次解码预算维护。质量或尺寸降低以适配单个现有WSS消息，不增加无界分块缓存。仅一个媒体包在途，收到对应ACK才发下一个；等待ACK保留最新原始画面，静态复用JPEG保持活性。
5. 无新包2秒不显示旧帧，10秒停止。两端停止/窗口关闭/撤权/断连/退出清空画面并关闭平台资源。晚到旧帧不恢复显示，旧回调/旧窗口不停止新请求。screen-viewer 以 generation 丢弃停止前未完成的读取及错误；开始停止即增加代际，结束不继续轮询。新窗口按本次投屏ID创建，测试必须按ID选择，不能取任意旧 screen.html 页。
6. 不落盘/保存屏幕/写剪贴板；仅隔离测试保存证据。受保护内容尊重系统屏蔽；显示失败不进行权限绕过。

## 更新和验证

修改契约 -> 两端纯层/共享向量 -> 平台适配 -> UI/入口。维护方不能把实际投屏改为摄像头或按最近图片猜测。每次核查单次授权、跨会话拒绝、停止/新会话代际和handler清理。

先按FIFO领票：`scripts/dev.ps1 windows-check` / `android-check` / `android-test-build`；EXE用独立 CARGO_TARGET_DIR + windows-build -BuildOnly。ScreenControllerTest、screen_tests覆盖向量、授权/ACK、目标/蓝牙、尺寸/非法JPEG、断连/撤权/超时/帧清空；复用已有绑定、聊天和文件回归。

实际联调 `scripts/screen-device-test.mjs --ticket <活动票> --owner <owner> --lane b --exe <本worktree隔离EXE> --python-libs <Pillow/zxingcpp目录> --out <任务独立证据目录>`。仅专用AVD，boot_completed=1、两APK已安装且无生产信任；测试使用真实系统确认及真实身份配对。脚本通过 test-instance.py 显式隔离 lane-b，CDP9241只用于自己EXE；清理自身EXE/reverse/QR/报告，不关闭他人进程。调用方关闭自己启动的AVD后释放票。

验收正常/异常：拒绝不采集、实际JPEG到原生窗口、静态/动态画面、横竖屏、全屏/缩放、两端停止、重新确认新ID、断连清空；真实手机/OEM、保护内容、Wi-Fi延迟/后台/锁屏进入唯一真机清单，不把模拟器或构建当真机通过。

当前证据：前端5（含停止后延迟帧/错误及退出）、Rust44通过4手动桥忽略、core66、APK/lint0错误；B36实际授权/拒绝/MediaProjection/WSS/独立原生窗口/横竖/全屏/两端停止/重新授权/断连仪器1通过。实际窗口及手机画面截图已查看；未测试真实手机、真实LAN、保护应用、通知停止和OS窗口关闭，第二阶段覆盖。测试选择器须忽略系统按钮标签大小写、等 ActivityResult 终态和按钮启用，拒绝权限预授予或伪造在线设备。

UI落实：ios-hig清晰层级/安全边距/48dp控件；widgetkit单状态/单动作/窄宽自适应；activitykit真实就绪/流式/结束及旧帧清除；avoid-ai-design沿用现有设计系统，以画面为中心、平色/系统字体/可见焦点。指定transitions-dev及design-md目录缺失，未声称使用；本轮无装饰动画。
