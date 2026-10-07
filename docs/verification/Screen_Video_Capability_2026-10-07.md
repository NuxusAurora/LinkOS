# AVC 视频管线能力探针 · 第1步

2026-10-07，用户授权开始 `Screen_Video_Pipeline` 的第1步。实现 `80319dd`，独立 `codex/phone-screen-mirroring`，原 main 基线 `c82d5fff12d6cc574d45bbfbc0d38864c9720935`。本轮只新增测试能力探针，正式投屏仍使用 JPEG；原未提交 JPEG/v2/诊断候选保留，未纳入本轮提交或声明通过。

## 结果及范围

FIFO **#149 passed**（owner `screen-video-capability-20261007`，全局独占 v1，2026-10-07 12:14:24–12:18:35 UTC / 美国洛杉矶 05:14–05:18）。专用 `LinkOS_API36_B` / `emulator-5582`，Android 16 / API36 / AOSP x86_64，WHPX、4 GiB、2核、1080×2400、headless GPU auto。没有操作真实手机。

| 检查 | 实际结果 |
| --- | --- |
| Node 有界包/Annex B/配置回归 | 4通过：分段/合包、超长/残片、尺寸/SPS/PPS/字节类型、关键帧标志/时间戳/NAL边界 |
| opt-in 测试 APK | `assembleDebugAndroidTest` 成功，58秒；已核对测试 overlay 和生产 manifest 分离 |
| 系统拒绝 | 真实系统弹窗取消后没有媒体连接/采集 |
| 编码 | MediaProjection → 单个 VirtualDisplay → MediaCodec 输入Surface；`c2.android.avc.encoder`，`hardwareAccelerated=false`、`softwareOnly=true` |
| 实际配置 | 576×1280（按720/1280上限及16像素对齐），4Mbps、30fps及Surface输入帧率上限、0 B帧、1秒GOP；实际SPS为 `avc1.42c01f` |
| 实际播放 | 原首版真实 Tauri WebView / Edge154，安全上下文；WebCodecs 接受上述真实AVC输出并绘制，无decoder错误 |
| 6秒动态采样 | 6.0052秒：接收30.1394fps、解码30.1405fps、绘制及采样像素不同画面29.4745fps |
| 整次运行 | 20.0013秒，598编码/接收/解码帧，574绘制及不同画面、24个被下一输出替换的未绘制VideoFrame，20关键帧、1,686,769视频字节 |
| 有界资源 | Node IPC最大在途2（上限16），最大访问单元21,622字节（上限1MiB）；decoder最大待绘制/解码映射3，最终0 |
| PC本地接收至绘制 | p50=15.1ms、p95=29.6ms；同一WebView `performance.now`，不包含手机采集/传输/CDP送达前时间，不是端到端延迟 |
| 停止与清理 | 时长结束后Android服务不再存在；decoder closed、VideoFrame关闭、pending=0；自身EXE/Node socket/ADB reverse/B AVD关闭，5582/5583/9241监听为0，原普通客户端PID6744保留 |
| 视觉 | 实际查看 `webview-avc-motion.png`，系统真实投屏标记、移动色块/计时/二进制格、画面比例及绘制计数可见；仅测试场景，非产品UI验收 |

`prefer-hardware`、`no-preference`、`prefer-software` 的配置支持查询均为true；实际选用 `prefer-hardware`。**这不证明电脑实际硬件解码**。模拟器软件编码不证明华为硬件编码。后续正式链路仍须核验硬件路径、实体网络、方向变化/异常恢复及不少于10分钟的运行门槛。

## 探针与解耦复查

- `android/app/src/androidTest/.../VideoProbeActivity.java` 只绘制真实动态场景并请求新的系统授权；`VideoProbeService.java` 独占projection/display/encoder/surface/工作线程，单次授权只创建一次VirtualDisplay；配置变化以替换Surface/resize实现。方向变化实现路径本轮未实测，不作为通过项。
- `android/app/src/videoProbe/AndroidManifest.xml` 经 `scripts/screen-video-probe.init.gradle` 显式选择，仅影响测试APK；正式APK没有探针Activity/service或新权限。测试Java只依赖Android/Java，未依赖目标APK的Kotlin/Gson运行时；没有新增依赖。
- `scripts/lib/screen-video-probe.mjs` 拥有临时测试包边界；包长/残片/元数据/像素/SPS/PPS/NAL/时间戳在送decoder前校验。测试最多1个socket、1MiB访问单元、16个CDP调用、12个decodeQueue和64个时间映射；超预算即失败，不静默丢差分帧后继续解码。
- `scripts/lib/screen-video-webcodecs.mjs` 拥有decoder及一个最新VideoFrame，RAF绘制并立即关闭，停止丢弃迟到输出并清空订阅/资源；16×16实际绘制像素摘要只比较相邻画面，不以序号/静态心跳计数。
- `scripts/screen-video-probe.mjs` 检查当前worktree全局活动票、明确专用B目标；绑定127.0.0.1随机端口、短期随机令牌、ADB reverse、CDP注入测试数据，清理自己的连接和测试实例。**这是能力测试通道，不是正式身份认证或媒体契约**；没有修改CSP、生产协议、Hub、文件/聊天、持久化或正式投屏UI。
- 结构复查结论：本轮测试模块依赖单向、状态/资源归属清楚，生产领域层不反向引用探针。保留项是测试通过CDP将编码字节复制入WebView，不能据此证明未来推送IPC/WSS的性能或授权安全。

## 命令和证据

先从本worktree按测试队列申请全局独占票，代码冻结后执行：

```powershell
rtk proxy node --test scripts/tests/screen-video-probe.test.mjs
# 设置既有JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME，从android目录：
rtk proxy ./gradlew.bat :app:assembleDebugAndroidTest --no-daemon '-Pkotlin.compiler.execution.strategy=in-process' --console=plain -I ../scripts/screen-video-probe.init.gradle
# 在同票启动专用B、明确其boot_completed=1，安装原首版应用与探针测试APK：
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 install -r D:/tool/LinkOS/.builds/phone-screen-mirroring/LinkOS.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 install -r -t D:/tool/LinkOS/.builds/screen-video-capability-20261007/LinkOS-video-probe-test.apk
rtk proxy node scripts/screen-video-probe.mjs --ticket <活动票> --owner <owner> --exe D:/tool/LinkOS/.builds/phone-screen-mirroring/cargo-target/release/linkos.exe --out <隔离证据目录> --seconds 20
```

持久原始证据在 `D:/tool/LinkOS/.builds/screen-video-capability-20261007/`：`run-149/result.json`、`run-149/webview-avc-motion.png`、`android-build-149.txt`、`probe-149.txt`、`source-before.json`、`artifacts-149.json`、AVD日志及启动归属记录。测试前后8个新增源码文件SHA256一致。源摘要清单及原JPEG差异备份保留；临时启动/构建包装脚本清理。

- 测试APK SHA256：`b62a8fbba9b06cae40267eccd11cb82c0c4ca757ccccd820c48893c1d8f21971`。
- 复用首版APK：`15b4f877cba0426dcc1d7e5dab63cd558def8f65b43f060db5d25323467e9547`；复用EXE：`6b80794d8365d88a0471f4c8df3bae60fe196abc85d9b96ecc08396e246757d5`。与首版已保存摘要一致，本轮未覆盖产物或重建正式客户端。

最初生成临时构建包装命令时PowerShell引用错误，未运行Gradle；改为保存独立 `.ps1` 后成功执行，未修改冻结候选源码。该包装错误不计为编译/功能结果。

第1步已建立实际编码/播放能力证据。下一步是方案第2步：新媒体版本/能力协商、codec配置/代际/关键帧/时间戳/有限重组、两端有效与非法共享向量。步骤2–6未实施；RD-043继续待用户集中真机测试，正式版本仍为首版 `624f814`。
