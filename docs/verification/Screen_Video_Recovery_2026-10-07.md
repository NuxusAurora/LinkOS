# 视频第4步：拥塞适应、关键帧恢复与方向代际

## 结果与版本

最终实现 **`379db01a1f7a14bb01ffe5de55919d336b186fc0`**，包含第4步主体 `798707aa9cfe26683d83b1cbf5dee07e7dbed92c`。分支 `codex/phone-screen-mirroring`，工作区 `C:/Users/jacky/.codex/worktrees/phone-screen-mirroring/LinkOS`，本轮基线 `81ced3e70c915f88375bc6702d2603fbc6cd6d59`；包含本地main基线 `c82d5fff12d6cc574d45bbfbc0d38864c9720935`。完成[视频计划](../plans/Screen_Video_Pipeline.md)第4步；第5步至少10分钟/完整异常矩阵与第6步最终结构/真机仍待执行。

最终 **FIFO #163 passed**：前端 **11**、Rust应用 **54**及纯库 **5**、core **76**通过；4项手动桥测试ignored。TypeScript/Vite、release、两APK构建成功；lint **0 errors / 0 fatal / 20 warnings**。新增回归包括滞回/质量上下限、首IDR要求、旧代际消费/请求、恢复次数、拥塞解除后的突发恢复、新代际预算重置、配置后没有首IDR仍在5秒截止。后者为纯层时间边界验证，不冒充实际网络丢包。

专用 `LinkOS_API36_B` / `emulator-5582`，Android16/API36 AOSP x86_64、WHPX、4GiB/2vCPU，无窗口；独立EXE `--test-instance lane-b`，动态loopback端口/ADB reverse，CDP9241。真实配对、系统取消/允许、MediaProjection/Surface AVC、身份绑定WSS、二进制Channel/WebCodecs播放，仪器 **1 passed**。

| 实际检查 | 最终证据 |
| --- | --- |
| 20.0215秒真实动态画面 | 接收597、解码598、绘制566、相邻不同绘制528；约29.82/29.87/28.27/**26.37fps**，达到24个不同画面/秒门槛。各侧快照独立取样，计数差不用于推断丢帧。 |
| PC本地接收至绘制 | 同一 `performance.now()`，p50/p95 **14.4/21.6ms**；不是手机到电脑端到端延迟。最大采样decodeQueueSize为0，最大跟踪时间戳3，无decoder终止错误。 |
| 方向/尺寸 | 同一请求/系统授权：576×1280 gen1 → 1280×576 gen2 → 576×1280 gen3，画布contain/控件几何通过。复用同一VirtualDisplay。 |
| decoder恢复 | CDP只让一次真实 `VideoDecoder.decode` 抛错，随后恢复原方法；gen4新配置/首IDR及实际绘制恢复，无第二次系统确认。 |
| 拥塞与解除 | 延迟20次真实 `video_consumed` IPC请求650ms，接收消费龄约659ms；手机 **4Mbps→2Mbps**。解除后积压突发触发有界IDR恢复，gen5继续播放。此为消费拥塞注入，不是实体弱网测量。 |
| 静态与生命周期 | gen5静态场景16秒保持streaming、无恢复积压；电脑停止/清屏、再次系统授权、手机停止、原控制断连及资源释放通过。AVD仍输出重复编码帧，此记录不单独证明零AU时的心跳路径。 |

已查看最终横屏截图及停止清屏，#162普通/全屏/停止截图补充相同前端版本的完整控件证据。CDP有时只捕获视频合成层，部分恢复/停止截图不包含工具栏；普通/全屏及横屏可见截图、实际DOM几何检查共同提供本次界面证据。未新增装饰动效，不将编译或几何断言当动画质量证明。

## 所有者、约束与复查

- core `ScreenVideoAdaptation.kt`只依赖输入队列字节、接收端本地消费龄及注入单调时钟。质量为4/2/1Mbps、1280/720上限30fps，再1Mbps、960/540上限24fps，最后0.6Mbps、640/360上限15fps；每秒采样，连续2次不健康降一档、至少保持5秒，12次健康升一档。尺寸/FPS只收窄协商值，16像素对齐。
- `ScreenVideoController.kt`拥有当前可信control/request/binding、质量/代际/首IDR/恢复期限。整AU入队前预算仍4MiB，满时不发送部分AU；暂停旧依赖、等待writer低于64KiB再重建。控制消息只传平台动作，纯层不取得Android资源。
- `ScreenVideoCaptureService.kt`仍由同一handler独占projection/display/codec/Surface；只首次创建VirtualDisplay，旋转/缩放/恢复detach旧Surface、释放旧codec、resize/setSurface新Surface，再按精确+1代际发送配置并请求同步帧。遵循[Android单次MediaProjection规则](https://developer.android.com/media/grow/media-projection)和[MediaCodec同步帧请求](https://developer.android.com/reference/android/media/MediaCodec#PARAMETER_KEY_REQUEST_SYNC_FRAME)。系统撤销/结束仍释放资源，不重用授权创建第二个display。
- Rust `screen_video.rs`纯Hub管理assembler、4AU/4MiB窗口、500ms残片期限和本地消费龄。每秒 `video_feedback` 使用原认证控制连接、相同id/binding/current generation，queue_ms整数0..15000；旧代际忽略，未来代际拒绝。接收突发超过两倍协商帧率预算时退休旧代际并恢复，不把网络到达速率直接当编码帧率。新配置重置预算。
- 2秒未消费/残片过期/decoder错误会请求 `video_keyframe`；恢复最多3次/10秒、等待新配置最多5秒，**每个新配置等待首IDR也最多5秒**，心跳不能延长这个期限。超限明确结束并需用户重新系统授权。普通已播放静态会话5秒Ping/15秒失联逻辑保留，心跳不计有效画面。
- `screen_video_window.rs`仅组合Tauri窗口/Channel，`video_recover`必须来自精确本次 `video-<id>`；Hub没有UI反向依赖。JS player拥有decoder、一个最新VideoFrame、有界时间戳/统计和RAF，epoch退休关闭旧帧/decoder/采样画面；迟到输出/error/consume不能修改新代际。viewer显示“正在恢复手机画面”并保留停止操作，实际新包才恢复画面。

结构复查：保持domain→adapter的正向依赖，未将MediaCodec、Tauri或UI引入纯策略；控制/文件/聊天契约和持久化未改，无无界媒体/回调缓存、输入/音频/录像/自动投屏。最终独立结构验收仍属第6步。本次扩展未发布的screen-media-v1开发契约；旧第3步候选不支持feedback，AVC两端须同步更新，旧JPEG兼容路径保留，不自动回退。

实际读取并应用ios-hig-design（状态层级、可达停止）、widgetkit及其参考（尺寸适配/单一状态、横竖完整比例）、activitykit及其参考（准备/恢复/播放/结束、退休画面清空）、avoid-ai-design（沿用系统字体/平色、画面优先）。Apple API不移植到Compose/Tauri。外部design-md/transitions-dev路径此前已确认缺失，本轮不声称使用；沿用现有设计系统。

## 构建、来源与持久证据

构建从仅本轮修改的Git索引导出干净副本，排除原JPEG/v2候选11修改/3未跟踪。最终索引树 **`8127a62244e1f0531c50a7ed9e89121548667a23`**，312份文件摘要 `source-163.json`；测试前后全部一致。旧候选全部摘要不变，main.rs只提交新恢复命令注册，旧screen_frame补丁仍未提交。清理释放后立即提交实现，再更新唯一[RD-043](Real_Device_Pending.md)。

持久根 `D:/tool/LinkOS/.builds/screen-video-recovery-20261007`：

| 最终产物 | SHA256 |
| --- | --- |
| `LinkOS.apk` | `4113b818193fc903a0cfc6f0ce0bed4b4356cab91e78eec52d931306358521e7` |
| `LinkOS-test.apk` | `34f248f8051e3187b8e4ad3211cbe6a727e877d4bbef6134cf7cf51c12e3f6a9` |
| `linkos.exe` | `6110f1995aa75a914431f83de50d9045c3025d8eeffa25edd8f4788164ae0249` |

保留 `run-163/result.json`、motion/status、congestion-status、instrumentation及截图；#159–162失败/中间通过记录、AVD/logcat、`artifacts-163.json`、source摘要、前端/Rust/Android/release日志、core XML及lint XML。投屏EXE本身无需外设桥/DLL，外设整包按RUNBOOK既有产物要求准备；原普通PID6744、其EXE和另一个媒体桥均未操作。临时干净副本/生成构建脚本/失败测试profile备份在保存必要证据后清理，既有cargo构建缓存保留。

实际命令与portable环境同[第3步](Screen_Video_Stream_2026-10-07.md)：`CARGO_HOME/RUSTUP_HOME`在项目`.tools`，`CARGO_TARGET_DIR=D:/tool/LinkOS/.builds/screen-video-stream-20261007/cargo-target`按FIFO串行复用；JDK21、offline Gradle与本机SDK。从干净副本执行npm test/build、cargo test、`cargo build --offline --release --bin linkos --features tauri/custom-protocol`；Android执行`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process --console=plain -I ../scripts/screen-video-stream.init.gradle`。最终#163全部回归/产物与实际联调同源。

```powershell
# 设计worktree，先取得该worktree的活动全局FIFO票；B已boot完成并安装本版两APK
rtk proxy node scripts/screen-video-device-test.mjs --ticket 163 --owner 01a116d7-ae7b-73d2-8483-47b4c250d3d5 --lane b --exe D:/tool/LinkOS/.builds/screen-video-recovery-20261007/linkos.exe --python-libs D:/tool/LinkOS/.builds/phone-screen-mirroring/test-libs --out D:/tool/LinkOS/.builds/screen-video-recovery-20261007/run-163 --seconds 20 --min-fps 24 --recovery true
```

票号仅为历史命令，重跑需重新申请。结束先清理自己的EXE/仪器/QR/阶段文件/reverse，调用方关闭本票AVD，核对进程和5582/5583/9241监听已消失、构建退出，才passed释放。全部ADB指定B，不重启ADB server、不操作真实手机。

失败与修正：#157两处Rust编译错误，#158策略测试漏了持续采样；释放后分别修正。#159尝试改写Tauri只读invoke而未真正注入延迟，改为保留payload/headers的实际fetch请求延迟并核对数量。#160静态阶段退出，#161保存末态确认“视频接收帧率超限”：拥塞解除积压突发触发旧终止分支；修正为有界恢复及新代际预算重置，#162全路径通过。#163增加首IDR截止纯回归并复验实际链路通过。失败时宿主强停会中断仪器finally；#160–162仅对本轮专用B失败绑定做成功备份后清理，未涉及生产信任或物理手机。

剩余：至少10分钟、质量低档尺寸/FPS切换与回升的完整运行矩阵、零AU/故障恢复、通知/系统停止/OS关窗、真实弱网/连续旋转/后台锁屏/保护内容。AVD为软件 `c2.android.avc.encoder`；Huawei硬件、PC实际硬件解码和实体5GHz Wi-Fi/温度/端到端延迟未证明，按RD-043待用户集中真机测试。未替换普通客户端、合入main或推送。
