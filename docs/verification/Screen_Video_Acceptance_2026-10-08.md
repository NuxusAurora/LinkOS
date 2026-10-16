# 视频第5步：10分钟运行与异常验收

## 结果与版本

本步第一阶段 **FIFO #186 passed**，清理释放后提交。分支 `codex/phone-screen-mirroring`，工作区 `C:/Users/jacky/.codex/worktrees/phone-screen-mirroring/LinkOS`；测试基线 `39dd9d9e8f40214bda9d97a43dfdeef595235dc0`，本轮实现提交固定版本见唯一[RD-043](Real_Device_Pending.md)。完成[视频计划](../plans/Screen_Video_Pipeline.md)第5步；第6步独立结构复查及用户集中Huawei真机验收仍待执行。

生产修复的同源 **#179**：宿主统计2、前端11、Rust应用56及纯库5、core76通过，4项手动外设桥测试ignored；TypeScript/Vite、release、两APK构建成功，lint **0 errors / 0 fatal / 20 warnings**。之后只更新测试仪器/宿主；最终 **#186** 测试APK/lint通过，相同生产APK/EXE运行完整matrix smoke及正式 **771.04秒仪器1 passed**，其中持续动态窗口 **603.1276秒**。不以编译或短时smoke替代长时验收。

环境：专用 `LinkOS_API36_B` / `emulator-5582`，Android16/API36 AOSP x86_64，WHPX，4GiB/2vCPU；软件编码 `c2.android.avc.encoder`。独立EXE `--test-instance lane-b`、动态loopback端口、ADB reverse、CDP9241，真实Tauri WebView/WebCodecs及系统MediaProjection授权。没有操作物理手机或普通客户端。模拟器/转发不证明Huawei硬件、电脑实际硬件解码、实体5GHz Wi-Fi或OEM后台结果。

## 长时动态画面

| 测量 | #186 正式结果 |
| --- | --- |
| 603.1276秒计数 | 接收18,084、解码18,083、绘制17,162、相邻不同画面16,071；**26.6461个不同画面/秒**，门槛24。快照先后独立，不据计数差推断丢帧。 |
| 所有采样窗口 | 每约30秒记录，实际窗口包含取样耗时；不同画面 **25.2998–27.5390fps**，每窗均≥24。静态重复帧和心跳不计有效动态画面。 |
| PC本地接收至绘制 | `performance.now()` 同端计时，最后2048项滑动记录；前/后四分之一窗口p95的中位数 **23.5/25.3ms**。末窗p95 25.3ms；不是手机到电脑端到端延迟。 |
| 队列 | 动态阶段快照在途AU≤1、完整AU缓冲0；decoder队列最大0、待跟踪时间戳最大4，末态0。维持4AU/4MiB、decoder≤8、时间戳≤32、延迟记录≤2048约束；没有decoder终止错误。 |

Windows资源包括精确本轮EXE及其WebView子进程，Android用目标包 `dumpsys meminfo` 的TOTAL PSS。剔除第一分钟初始化，对剩余样本的前/后三分之一分别取中位数：

| 资源 | 前段 | 后段 | 增量 | 增量预算 |
| --- | --- | --- | --- | --- |
| PC Private bytes | 458,502,144（437.26MiB） | 474,267,648（452.30MiB） | 15,765,504（15.04MiB） | max(32MiB, 前段20%)=91,700,429 bytes |
| Android PSS | 90,943KiB | 92,019KiB | 1,076KiB | max(32MiB, 前段20%)=32,768KiB |
| 句柄 | 4,283 | 4,251 | -32 | max(80, 前段10%)=428.3 |
| 线程 | 237 | 229 | -8 | max(12, 前段10%)=23.7 |

资源增量均在预算内；延迟预算为后段p95≤max(100ms, 前段+30ms)。原始working set、累计CPU秒及进程数也保留在samples中。结论仅覆盖这次约10分钟及指定预算，不声称内存零增长或无限期运行无泄漏。

## 实际异常矩阵

正式运行在10分钟动态窗口之后完成下列检查；同候选smoke也完整通过。

| 场景 | 方法与结果 |
| --- | --- |
| 系统拒绝/允许 | 真实系统确认取消后双方idle；重新点击/系统允许后实际AVC播放。没有注入授权或信任。 |
| 全屏/方向 | 原生全屏/退出、DOM几何；同request/同次授权由576×1280→1280×576→576×1280，新代际继续绘制。 |
| decoder错误 | 一次真实VideoDecoder.decode抛错后恢复原方法；旧依赖退休、新配置/首IDR及绘制恢复，无第二次系统授权。 |
| 消费拥塞/积压解除 | 延迟真实video_consumed fetch 650ms并核对次数，反馈降码率；解除后积压突发恢复。随后240ms持续消费延迟经过全部质量档位，保留实际JSON样本。是消费拥塞注入，不是实体丢包/弱网测量。 |
| 最低档/回升 | 0.6Mbps/15fps，实际288×640，6.0245秒 **14.6070不同fps**（低档门槛12）；960/24fps中间档存在。解除后回4Mbps/30fps、长边1280，5.0173秒 **26.5083不同fps**。 |
| 静止16秒 | Activity当前intent及报告确认still=true，保持streaming；状态栏仍可能产生重复AU，不以此单独证明零AU。 |
| 零AU 20秒 | 仅测试APK在自身适配边界抑制二进制AU，保留原认证WSS/真实PingPong；接收/解码/绘制增量均0，持续streaming且抑制计数>0。恢复只在有序新配置前切回原适配器，首IDR继续播放。 |
| FLAG_SECURE | 当前Activity报告secure=true且实际窗口flag=true，等实际新帧绘制后检查画布中央60%平均RGB亮度 **0**，截图确认为黑屏；解除后普通动态画面恢复。 |
| 电脑按钮/手机页面停止 | 实际控件停止，decoder销毁、画布隐藏，采集服务释放；再次开启必须再次系统确认。 |
| 系统关窗口 | EnumWindows匹配精确标题并核对所属EXE绝对路径，发正常WM_CLOSE；窗口消失，手机非active且service消失，Hub stopped。没有结束其他窗口。 |
| 通知停止 | 真实前台通知7401、实际“停止投屏”PendingIntent；服务结束、decoder/画布清理。没有直接调用Controller.stop代替此动作。 |
| 系统锁屏 | 临时启用AVD滑动锁屏，系统sleep键后实证KeyguardLocked=true，系统MediaProjection回调结束采集并清屏；唤醒/解锁后重新系统确认。原锁屏disabled=true和通知permission=false均已恢复。 |
| 控制断连 | 关闭原认证控制连接，媒体/采集资源释放、Hub stopped；晚帧不重新显示。 |

纯回归另外覆盖身份/当前控制绑定、连接替换、错/旧代际消费、有限重组/超长/非法包、队列预算、首IDR5秒期限（心跳不能延长）、恢复次数、迟到decoder输出释放及unsupported配置。纯测试/时间边界不冒充真实第二设备、网络丢包或OEM结果；实体忙碌、解绑、权限撤回、网络/设备/API/辅助功能矩阵继续按RD-043执行。

## 修复与维护边界

本轮生产修改仅 `windows/src-tauri/src/screen_video.rs`：

- 持续慢消费仍不断响应时，原2秒未消费超时不会触发，TCP媒体积压使真实Pong不能及时读取。Hub新增本地 `pressure_since`；播放态消费龄≥180ms持续≥2秒、距离上次恢复≥5秒时，经原有依赖退休/请求关键帧路径恢复。配置清零压力/旧消费龄，继续遵守3次/10秒、配置/首IDR各5秒和15秒活性期限；不扩大reader缓存或放宽心跳。
- IPC四槽包含Config等事件，不能只按inflight AU计数决定能否读下一包。`capacity()` 同时检查subscriber剩余槽，仍保持4AU/4MiB；恢复时仅排空合法退休包。新增真实Config+3AU占槽回归。

两项回归分别 **#175/#178 RED → #176/#179 GREEN**。功能指导覆盖Hub新状态/阈值、槽预算和下面测试入口；协议与两端认证/权限/持久化契约未改。

测试入口：`ScreenVideoBridgeDeviceTest.kt`、`ScreenVideoMotionActivity.java`；宿主 `scripts/screen-video-device-test.mjs`；统计/Windows进程资源/正常窗口关闭分别为 `scripts/lib/screen-video-acceptance.mjs`、`screen-video-resources.ps1`、`screen-video-close-window.py`，门槛回归 `scripts/tests/screen-video-acceptance.test.mjs`。Motion Activity用CLEAR_TOP+SINGLE_TOP与onNewIntent同步场景，记录实际still/secure/flag，不能假定NEW_TASK会重新创建Activity。反射替换仅限测试APK自己Controller的lock/media，恢复仅在仍为自己的delegate时执行，不能覆盖新的会话；原身份和WSS仍在使用。宿主保存并恢复AVD通知/滑动锁屏设置，不修改生产权限行为。

本次解耦复查 **通过（范围限定）**：对最终diff及 `session.rs` capacity调用链、Hub配置/恢复/结束、测试delegate恢复/宿主finally逐项核对。领域Hub仍只持有协议/队列/本地单调时间，不依赖Tauri/UI或Android；窗口/网络适配仍向既有Hub边界调用。新状态随配置/退休/销毁清理，未新增媒体所有者、无界队列、持久身份或UI反向依赖。证据为源diff、两项回归、完整运行中退出/重授权/断连与资源预算。此结论和功能通过分别成立；第6步跨全链的独立最终复查未执行。

UI只读审查实际使用ios-hig-design（层级/停止可达及accessibility参考）、widgetkit（尺寸/比例/状态及参考）、activitykit（播放/恢复/结束状态及参考）、avoid-ai-design detect（原字体/平色/画面优先）。本轮不改生产UI；已查看正式普通/横屏、保护黑屏、停止清屏截图，实际全屏/几何断言通过。CDP部分截图只有视频合成层、缺工具栏；完整保护截图和DOM证据补充该限制。大字/读屏/DPI与OEM动效仍待RD-043，不以静态/编译代替视觉验收。

## 来源、重跑与清理

干净构建从HEAD导出再覆盖本轮8个源码/测试文件；原14份JPEG候选/main.rs旧补丁摘要不变，未打包或提交。`source-186.json`记录317份构建/宿主输入，测试前后全一致（`source-after-186.json`）。#179生产自动回归/产物保持不变，#186只重建最终仪器；源码和产物均有摘要，不把HEAD本身当dirty源码证据。

持久根 `D:/tool/LinkOS/.builds/screen-video-acceptance-20261008`：

| 最终产物 | SHA256 |
| --- | --- |
| LinkOS.apk | e6c5bb22a76f29729a930ff04f29e7c094f80da044ab739e2acb424f56f920b8 |
| LinkOS-test.apk | d75fca0a57d515684d1a80814c3fd24caf23a89321da0b35f61557872f94314c |
| linkos.exe | f250911dee1f8dbe7a1b3ed7ca0a0e66498f1a8a31495efd68fe09a4c3b33250 |

保存 `run-186/result.json`、`long-run-samples.json`、`long-run.json`、quality/congestion记录、instrumentation、截图、source/artifacts摘要、#179回归/构建日志、#186仪器构建、core XML与lint XML、AVD/logcat及失败smoke证据。临时干净副本/构建脚本/失败profile备份清理；既有 `.builds/screen-video-stream-20261007/cargo-target` 保留，只按FIFO串行复用。

构建环境沿用[第3步](Screen_Video_Stream_2026-10-07.md)：portable CARGO_HOME/RUSTUP_HOME、JDK21/本机SDK、offline Gradle；干净windows目录npm test/build、`cargo test --offline`、`cargo build --offline --release --bin linkos --features tauri/custom-protocol`；Android `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process --console=plain -I ../scripts/screen-video-stream.init.gradle`。最终仪器更新后重建测试APK并lint；不混入未通过JPEG候选。

```powershell
# 新活动全局票，专用B已boot并安装最终两APK；宿主从设计worktree运行
rtk proxy node --test scripts/tests/screen-video-acceptance.test.mjs
rtk proxy node scripts/screen-video-device-test.mjs --ticket <活动票> --owner <owner> --lane b --exe D:/tool/LinkOS/.builds/screen-video-acceptance-20261008/linkos.exe --python-libs D:/tool/LinkOS/.builds/phone-screen-mirroring/test-libs --out <独立证据目录> --seconds 600 --min-fps 24 --recovery true --acceptance true
```

`--acceptance true` 默认拒绝不足600秒且要求recovery；诊断矩阵可加 `--smoke true --seconds 20`，结果标记matrix smoke，不能冒充10分钟。仪器motion期限为seconds+120，其余阶段180秒。全部ADB显式B；只允许空的专用测试信任配置，失败残留须确认属于自己、成功备份后清理，不重启ADB或处理物理手机信任。

结束顺序：宿主等待仪器退出、停止自己的测试EXE/reverse、移除QR/报告/信号，恢复原通知及非安全锁屏状态；调用方关闭本票B，确认EXE/仪器/构建/qemu退出及5582/5583/9241监听消失才释放。最终全部完成。没有合入main或推送，没有替换普通APK/EXE。

失败保留：#172/173生成SDK路径冒号转义与lint旧缓存；#174慢消费Pong积压→生产压力恢复修复；#175 RED/#176 GREEN；#177配置槽漏计→#178 RED/#179 GREEN；#179零AU结束后旧序号缺口→新配置前切回；#180/181场景intent未生效→实际模式报告/onNewIntent及启动标志；#182宿主window_close信号遗漏；#183通知权限前提缺失；#184本轮失败绑定残留被空配置guard拦住；#185 AVD禁用锁屏导致熄屏非锁屏；#186补齐并恢复测试前提后smoke及完整长时矩阵通过。宿主失败清理强停会生成“Process crashed”仪器结束信息，不能据该字符串推断生产崩溃；实际异常以对应日志/原始JUnit为准。
