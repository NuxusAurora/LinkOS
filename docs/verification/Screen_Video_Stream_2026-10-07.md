# 视频第3步：正式持续媒体连接与推送显示

## 结果与版本

实现 **`1c81389a99aa09ca2a09fda63d5611fa30f2f1c6`**，分支 `codex/phone-screen-mirroring`，工作区 `C:/Users/jacky/.codex/worktrees/phone-screen-mirroring/LinkOS`，本步起点 `883b07d01f075e38383a0a110b1f1ed1f08a1953`。完成 [视频计划](../plans/Screen_Video_Pipeline.md) 第3步：真实系统授权后 Surface AVC 编码，复用可信身份建立独立媒体 WSS，有限队列及二进制 Channel/WebCodecs 播放；没有视频逐帧网络 ACK、JPEG 解码/Base64 或媒体取图轮询。

FIFO **#156 passed**，官方 `LinkOS_API36_B` / `emulator-5582`，Android 16/API36。20.0172秒真实动态内容：接收/解码604、绘制590、相邻不同绘制550，分别约 **30.17 / 29.47 / 27.48fps**，达到本步24个不同画面/秒门槛。不同画面按实际canvas像素缩采样哈希统计，心跳/序号不计。PC本地收到单元至绘制 p50/p95 **11.1/19.7ms**，使用同一 `performance.now()`；不是手机至电脑端到端延迟。无decoder错误，最大待输出时间戳3、采样最大decodeQueueSize为0；不能把采样值当内部解码绝无等待。

真实系统取消不采集、授权后实际播放、全屏及恢复后几何边界、电脑按钮停止清屏、再次系统授权、新请求、手机停止、原控制断连和采集服务退出，仪器 **1 passed**。追加仅截图检查的3秒运行，采用CDP `fromSurface:false`，同一生命周期仪器1通过；这次显式 `--min-fps 0` 不提供性能门槛证据。普通窗口、全屏、动态内容和停止截图已查看，完整手机比例及导航栏可见。CDP默认surface截图部分帧未包含工具栏，viewport模式的普通窗口截图补足证据，宿主此后固定使用viewport模式。

本步只通过短时功能/界面第一阶段；第4步拥堵自适应/IDR恢复/方向代际、第5步10分钟及完整异常矩阵、第6步最终结构复查和实体Huawei/LAN仍未完成。模拟器日志实际编码器为 `c2.android.avc.encoder`，软件编码；`prefer-hardware` 查询/偏好不证明电脑真正硬件解码。真机统一 [RD-043](Real_Device_Pending.md)，状态待用户集中真机测试。未安装物理手机、未替换普通EXE、未合入main或推送。

## 源码隔离与产物

进入时已有11份修改和3份未跟踪JPEG/v2候选，性能未通过。本步没有覆盖或提交它们。`main.rs`只选择本步注册/状态/停止补丁，旧 `screen_frame(after_sequence)` 仍未提交。

最终从Git索引导出309份文件至任务独立 `clean-source`，只包含本步26份实现文件和已提交基线，旧 `protocol/screen-v2.json`、旧测试manifest/ScreenMotionActivity不在该副本。在这个副本完成构建/回归，再从设计worktree申请票并运行真实宿主。#156冻结索引树 `6f9927a611926db1433e538bbaa06440489352cc`，`clean-source-156.json`记录文件SHA256；冻结期间全部摘要不变。#155至#156仅宿主可见几何检查与canvas CSS变更，Android/Rust源码不变，复用#155相关回归/APK。

释放后宿主仅将截图参数固定为已经追加实测的 `fromSurface:false`。与成功viewport检查脚本逐行比较，除等价绝对root声明外完全相同；此更改不影响APK/EXE或20秒播放统计。实现提交未包含旧JPEG候选。后续文档提交只更新协议说明元数据，控制/协商/包/轨迹向量不变。

持久产物/证据根 `D:/tool/LinkOS/.builds/screen-video-stream-20261007`：

| 产物 | SHA256 |
| --- | --- |
| `LinkOS.apk` | `c166225c723fb26a977244de642496378b65729b028f2c656b99454f8fc731e2` |
| `LinkOS-test.apk` | `4c712a83db04fdcf601ea8429fc242ba0cf1cb4e683c69263bad171fce68bf30` |
| `cargo-target/release/linkos.exe` | `db5ec415d1e039d8cefd57393c42c4f355bf43dd770727aa08853b0cb69631a3` |

`run-156/result.json`、`motion.json`、`motion-status.json`、`instrumentation.txt`和截图为最终功能/性能证据；`run-156-viewport`为追加截图证据。`frontend-156.log`/`frontend-build-156.log`/`release-156.log`、`android-155.log`/`rust-155.log`、AVD/media日志、`artifacts-156.json`及clean-source摘要保留。干净构建副本、生成/观察脚本、测试状态备份属于临时缓存，核对并保存结果后清理；APK/EXE、构建缓存与验证证据保留用于后续步骤。

## 实际命令与结果

从设计worktree使用 `reserve.py request/poll`，owner `01a11670-bf39-7530-beb8-1b14de415ec2`；schema v1全局FIFO，取得 `active/ready=true` 后开始。构建副本由该worktree当前索引导出，不能取未提交JPEG源码作为交付基线。

```powershell
# 干净构建副本 windows 目录
rtk proxy npm test
rtk proxy npm run build
# 同一副本根；环境为portable Cargo/Rustup及任务独立target
rtk proxy cargo test --offline --manifest-path windows/src-tauri/Cargo.toml
rtk proxy cargo build --offline --release --bin linkos --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml
# 同一副本 android 目录；portable JDK/Gradle与本机Android SDK
rtk proxy .\gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon "-Pkotlin.compiler.execution.strategy=in-process" --console=plain -I ../scripts/screen-video-stream.init.gradle
```

环境：`CARGO_HOME=D:/tool/LinkOS/.tools/cargo`，`RUSTUP_HOME=D:/tool/LinkOS/.tools/rustup`，`CARGO_TARGET_DIR=D:/tool/LinkOS/.builds/screen-video-stream-20261007/cargo-target`；`JAVA_HOME=D:/tool/LinkOS/.tools/java/jdk-21.0.12.1+1`，`GRADLE_USER_HOME=D:/tool/LinkOS/.tools/gradle-home`，`ANDROID_HOME=C:/Users/jacky/AppData/Local/Android/Sdk`。复用已有node_modules只读依赖，不重复安装。

干净版本前端 **9 passed**，Rust纯协议 **5 passed**、应用 **51 passed / 4手动桥ignored**，core **73 passed**；TypeScript/Vite/release及两APK构建成功，lint **0 errors / 0 fatal / 20 warnings**。包括原绑定/文件/聊天回归；不代表实体BLE或手动桥通过。

同票启动专用B，显式 `adb -s emulator-5582` 确认boot_completed=1并安装两份干净APK。宿主入口：

```powershell
rtk proxy node scripts/screen-video-device-test.mjs --ticket 156 --owner 01a11670-bf39-7530-beb8-1b14de415ec2 --lane b --exe D:/tool/LinkOS/.builds/screen-video-stream-20261007/cargo-target/release/linkos.exe --python-libs D:/tool/LinkOS/.builds/phone-screen-mirroring/test-libs --out D:/tool/LinkOS/.builds/screen-video-stream-20261007/run-156 --seconds 20 --min-fps 24
```

宿主要求本worktree全局活动票、专用B无生产信任、CDP9241空闲。使用 `test-instance.py` 的lane-b独立身份/状态/动态端口及ADB reverse；二维码实际配对，系统按钮实际点击，不预授予采集、不伪造帧或在线设备。独立签名媒体连接期间 `session_status` 保持原控制身份，只有一个已连接设备；媒体不作为第二个控制会话。

结束删除自身QR/阶段文件、关闭测试APK/EXE/CDP连接并清理reverse。调用方关闭本票启动的AVD，等待其实际进程退出，确认5582/5583/9241无监听及构建进程结束后passed释放。普通PID6744及原媒体桥保留。所有ADB显式B目标，不重启ADB server、不操作真实手机。

## 所有者与依赖复查

| 层/入口 | 所有者及边界 |
| --- | --- |
| core `ScreenVideoController.kt` | 当前可信控制handle、目标、请求/binding、协商、顺序、发送预算和只读StateFlow；仅依赖纯协议/传输接口与按ID停止注入，无Android/UI |
| app `ScreenVideoCaptureService.kt` | 单次系统授权、前台通知、一个projection/display、encoder/input Surface、worker与IO任务；销毁串行释放，迟到回调核对请求；无持久录像 |
| app `VideoConnection.kt` / `PairingClient.kt` | 复用TLS1.3证书pin/IP SAN及PhoneKey挑战签名，`/linkos/media`仅resume，原控制不替换；退出关闭自己的socket |
| Rust `screen_video.rs` | 当前控制session/可信device、selected/request/binding、assembler、有限IPC窗、活性；无Tauri/窗口引用；Guard按精确session/transport撤销 |
| Rust `session.rs` / `screen_video_window.rs` / `main.rs` | 会话认证/撤权、二进制Channel及窗口组合；仅本次 `video-<id>` 能订阅/消费/停止，媒体不广播；主页面仅状态摘要 |
| `screen-video-player.mjs` / viewer | decoder、一个最新VideoFrame、有限时间戳/Promise队列、RAF、清屏与取消；真实输出尺寸核对配置，旧代际/结束后回调立即close；canvas和16×16采样画布都清除 |

能力只能收窄；手机整AU及分块header入队前合计≤4 MiB，单AU≤2 MiB。接收单残片≤2 MiB/500ms，IPC≤4个AU/4 MiB、消费超时2秒，输入socket等待本地空间形成TCP背压。此消费反馈只在PC本地释放窗口，手机不会等待逐帧网络ACK。静态活性由5秒Ping判断，15秒失联结束；JS decoder输入≤8、跟踪时间戳≤32、最新decoded frame只有1个。无界队列未引入；依赖帧不任意丢弃。过载/解码/超时明确结束，恢复仍需新系统授权；自适应及IDR恢复留第4步。

UI实际应用已读取的ios-hig-design（安全边距、层级、48dp手机操作）、widgetkit（设备选择卡片单状态、窄宽自适应及明确停止）、activitykit（真实准备/播放/结束状态、停止清画面、无虚假进度）、avoid-ai-design（沿用系统字体/平色和画面优先，无新增装饰动效）。电脑44px操作、可见焦点、contains比例及减弱动效规则沿用screen.css。指定design-md和transitions-dev外部路径当前不存在，没有声称使用这些文件；沿用已有项目视觉系统，Apple原生API不移植。

## 失败与修正记录

- #151：前端/Rust/core检查通过，APK编译发现AuthMessage.token必填；失败释放后修正。
- #152：生产EXE初次缺少 `tauri/custom-protocol`，打开开发URL失败；明确启用后重新构建。同票B旧测试绑定阻止前置条件，专用测试profile重置；第一次备份导出失败，旧测试状态未保留。未涉及实体手机或普通电脑数据。之后实际播放通过，动态Activity在测试APK因未exported启动失败；清理失败释放后修正仅测试manifest。
- #153：20秒不同画面27.61fps；结束采集后可关闭控制并重置为idle，测试精确等待stopped超时。改为不活动且服务已退出，finally等待测试可信记录实际删除。
- #154：突发输入时媒体中断，原接收错误被Guard覆盖为通用关闭；观察到已解码17、最大待输出3。修正有界IPC窗口的socket背压与按transport保留错误原因；不是无限扩大队列。后续干净#155/#156均完成播放/生命周期。失败时停止宿主会中断仪器finally，残留专用测试绑定需在新运行前备份并重置；后续profile导出备份成功，备份为临时测试数据。
- #155：干净全回归/真实生命周期通过，25.34fps；视觉检查发现canvas intrinsic sizing可裁切，整体票failed释放后修正contain与几何检查。#156通过最终复验。所有旧失败记录保留，不重新标passed。

当前仍未验证：Huawei硬件配置/实体Wi-Fi、10分钟资源与延迟稳定、真实弱网拥堵/恢复、方向连续切换、锁屏/OEM后台、保护内容、通知/系统停止及OS窗口关闭完整矩阵。已实现窗口关闭按ID停止，不能以源码检查冒充实际OS关窗通过。
