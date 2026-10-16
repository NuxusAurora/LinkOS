# 投屏恢复修复与主线集成（2026-10-11）

2026-10-16路径更新：历史`C:/Users/jacky/.codex/worktrees/screen-recovery-fix/LinkOS`已由所属聊天管理归档，原分支/提交保留。其ignored的artifacts、Android outputs/reports/core测试结果、Windows dist按原相对路径保全于`D:/tool/LinkOS/.builds/old-worktree-release-20261016/phone-screen-preserved/screen-recovery-fix/`；下文既有D盘发行组合及证据路径保持。摘要和归档回执见[释放记录](Old_Worktree_Release_2026-10-16.md#所属聊天已归档phone-app-update与screen-recovery-fix2026-10-16)。此更新不增加旧版功能验收或部署结论，历史命令复跑需替换退役工作区路径并重新取号。

实现提交 `770b9f079a1d3e929a7d913d445c9a77c5da5391`，分支 `codex/screen-recovery-fix`，worktree `C:/Users/jacky/.codex/worktrees/screen-recovery-fix/LinkOS`。从 main `275380d97eb1da3fd81cbbc999c01bc2baee5e23` 合并已提交投屏分支 `98094d94f26a0d900aea1110bd17b70163f6812a`，保留双方历史。没有搬入 phone-screen-mirroring 的14份未提交 JPEG/v2 候选，也没有修改 screen-integration 的暂存工作；前后 HEAD/status/diff 摘要一致。

## 修复及复查结论

- `ScreenVideoPlayer.error()` 在 reset 之后捕获恢复所属 epoch；恢复 Promise 失败必须同时匹配当前 epoch、generation 且未 disposed，才能清屏并调用 fail。新代已接收 IDR、新配置还在等待 decoder support、显式销毁后的旧失败均忽略；当前恢复失败仍结束一次。没有改变媒体协议、权限、期限或缓存预算。
- 主线 Runtime 的 Activity owner 集合及500ms退出宽限保留，ScreenActivity 复用同一入口。活动投屏纳入连接活跃条件；owner 集合必须先于立即执行的 StateFlow 订阅初始化。目录分页、PeripheralActivity及其选择器归属与main一致，MainActivity只增加投屏入口。
- **范围限定解耦复查通过**：播放器独占 decoder/epoch/Frame；Viewer仅调用精确 request ID 的 recover/stop，Rust窗口授权及Hub仍核对请求/代际；Runtime拥有页面/服务/采集活跃条件和取消任务，PairingController只接收布尔值，系统适配不依赖UI。检查最终diff及直接调用方、configure/reset/consume/output/error/dispose、页面onStart/onStop/onDestroy与后台清理。四项新增时序回归和实际AVD停止/重新授权、外设切页/旋转/SAF/Home提供对应证据。
- 旧[结构复查](Screen_Video_Structure_2026-10-11.md)的P2在本版本关闭，其余历史复查证据按原范围保留。本轮由主代理复核，未委派；不把拆文件、接口或测试通过单独当成解耦证据。

## 第一阶段证据

持久证据/隔离输出根为 `D:/tool/LinkOS/.builds/screen-recovery-fix-20261011`。FIFO #203 RED 确认两项晚恢复失败回归在旧实现失败（8通过/2失败），清理释放后加guard。#204前端/宿主/Rust通过，但合并时Runtime初始化顺序导致AVD启动NPE，**failed**释放后修正；不能把#204算整轮通过。

最终 **#205 passed**，结束时间2026-10-11T13:20:42Z，资源清理后立即提交实现。官方 `LinkOS_API36_B` / `emulator-5582`，AOSP Android16/API36、WHPX/headless；没有操作物理手机。

| 检查 | 实际结果与证据 |
| --- | --- |
| 前端与宿主自动回归 | 前端15（player10）、宿主6通过；TypeScript/Vite构建通过。Windows源码与#204相同，复用frontend-test.log、host-tests.log、frontend-build.log及摘要 |
| Rust | 57应用测试+5纯媒体测试通过，4手动桥默认忽略；rust-test.log。同源复用#204，另实际执行下方外设桥宿主1 |
| Android/构建 | core78通过、两APK/release构建通过，lint0 errors/0 fatal、20 warnings；android-205.log、release-205.log及core TEST XML |
| 导航、状态、目录、协议、外设边界 | 适用仪器10项最终通过；android-instrumentation-205.log及instrumentation-corrected-205.log。65个中文长名文件完整分页、每帧≤4096B；跨电脑/撤权/保护目录边界与内部导航覆盖 |
| 实际视频矩阵 | video-matrix-final-205/result.json passed、仪器OK(1 test)，实际系统拒绝/授权→MediaProjection Surface AVC→身份绑定媒体WSS→二进制Channel→Tauri WebCodecs；20.0094秒不同画面26.14fps，本地receive→draw p95 22.2ms，解码最大队列0/本地pending最大3 |
| 视频异常/启停 | 同授权横竖切换、decoder错误后新IDR、实际consume IPC延迟降档、全部质量档及回升；最低档不同14.47fps、恢复顶档26.69fps；静态16秒、零AU20秒真实Ping/Pong、FLAG_SECURE中间区域亮度0；全屏、两端按钮/OS窗口/实际通知PendingIntent停止、实际Keyguard锁屏、新系统确认及控制断连通过 |
| 外设实际桥 | peripheral-prepared-205/bridge-device.txt OK(1 test)，bridge-host.txt宿主1通过：Camera2→固定TLS→JPEG传输哈希/接收提交；关闭后台胶囊时切页、旋转、SAF取消、返回保持连接，Home后释放；未写Windows图片剪贴板、未注册摄像头驱动 |

保留全部中间失败：导航初次遇首次启动相机权限提示、媒体向量文件未准备；准备测试APK输入并授予专用AVD权限后对应2项通过。AVD原来有名为Screen Test PC的loopback测试信任，先备份并临时隔离DB，不清生产身份。一次视频恢复后5.0158秒采样为23.92fps，低于24门槛，该次failed记录保留；在相同源码/门槛下完整矩阵复测通过，没有降低门槛。此短采样波动仍是性能保留项。

第一次外设桥在目录测试留下MANAGE_EXTERNAL_STORAGE allow状态时触发宿主“未授权目录根应为空”断言；恢复default后同源码桥通过。该桥要求无所有文件权限/SAF授权，不能与已授权全存储夹具混用。视频失败中断的本票临时绑定清掉后才重测，原备份不动。

本轮为**短时矩阵复验**，没有重跑600秒资源趋势。第5步#186的603秒数据仅作旧版本历史；本次20秒和PC本地延迟不能证明新版10分钟、实体LAN/端到端、弱网或硬件加速。

## 可复跑入口

先在所属worktree取得新FIFO票，隔离CARGO_TARGET_DIR/TEMP、APK/EXE输出，并显式操作目标AVD。日志和实际命令副本保存在上述证据根/commands；初始化仅用于仪器APK的 `scripts/screen-video-stream.init.gradle`。

```powershell
rtk proxy node --test windows/tests/presentation.test.mjs windows/tests/screen-viewer.test.mjs windows/tests/screen-video-player.test.mjs
rtk proxy node --test scripts/tests/screen-video-probe.test.mjs scripts/tests/screen-video-acceptance.test.mjs
rtk proxy cargo test --offline --manifest-path windows/src-tauri/Cargo.toml
# 在android目录，使用项目RUNBOOK配置的JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME
rtk proxy .\gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process --console=plain -I ../scripts/screen-video-stream.init.gradle
```

实际矩阵命令为 `rtk proxy node scripts/screen-video-device-test.mjs --ticket 205 --owner screen-recovery-fix-20261011 --lane b --exe D:/tool/LinkOS/.builds/screen-recovery-fix-20261011/cargo-target/release/linkos.exe --python-libs C:/Users/jacky/.codex/worktrees/island-clipboard/LinkOS/.tools/qr-libs --out D:/tool/LinkOS/.builds/screen-recovery-fix-20261011/video-matrix-final-205 --seconds 20 --min-fps 24 --recovery true --acceptance true --smoke true`。复跑必须替换为新票、新输出目录，不复用已结束票。桥接适配命令副本为commands/peripheral-bridge-prepared-205.py，绑定本worktree、动态端口与emulator-5582；保持原镜像隔离及清理步骤。

## 来源、产物及清理

242份运行输入在#205前后字节一致，映射文件SHA256 `901cfe31f1154d9d916ce3baeb90bb88a465e9c3ee4bdec5285c227bade7e138`。提交blob与受测字节一致；仅LinkApplication.kt、ScreenActivity.kt、gradlew.bat存在CRLF/LF差异，归一后全部一致。公开文件摘要及提交/产物关系见[来源JSON](Screen_Recovery_Integration_Source_2026-10-11.json)，原始工作树映射在证据根source-before-205.json/source-after-tests-205.json。

| 产物（证据根） | SHA256 |
| --- | --- |
| LinkOS.apk | 959bdd1a00307515ab4895800658e2606462fea53722f70a5457bcd5753a45ce |
| LinkOS-test.apk（仅专用AVD） | 38cc46d0796dffa5891fdf0d7dd312b3f6bb9a5b5062949d007f98010e282a05 |
| linkos.exe / cargo-target/release/linkos.exe | 937980a1c09aef382f7b84d935f4f2bb1666a7506fb33c28817a92bd965a48d7 |

电脑EXE旁保留同源原生桥接器/DLL，本轮未改其源码。已查看正式竖屏/横屏/全屏、恢复、停止清屏与保护黑屏截图；沿用ios-hig-design的信息层级/间距/可达控件、widgetkit的尺寸/禁用及终态、activitykit的恢复/停止状态、avoid-ai-design detect检查现有系统风格。没有新增视觉模板。截图显示画面比例contain、停止可达、结束清屏；部分全屏CDP截图仅画布，不冒充完整工具栏或OEM动效、读屏/大字验收。

原AVD测试信任DB三文件已原字节恢复，通知/disabled-keyguard与MANAGE_EXTERNAL_STORAGE默认值恢复，reverse为空；本票camera/mic临时grant已撤回（相机原拒绝有证据，麦克风原grant未提前记录），专用AVD后台胶囊保持仪器关闭状态。私有向量/QR/scene/相机截图、临时宿主身份已清理；自己EXE、仪器、宿主、Java、AVD及5582/5583/9241监听已结束。原生产电脑程序与实体手机未操作。持久日志、截图和APK/EXE/cargo依赖保留，task-cache已成功删除并核对不存在，命令副本先保存到commands。

## 第二阶段及主线合入

新版RD-043及直接受影响的RD-036–038生命周期版本登记在[唯一真机清单](Real_Device_Pending.md)，均**待用户集中真机测试**。Huawei同5GHz、真实手机/电脑硬件、实体端到端/温度、OEM后台和显示/辅助功能仍未验证。两端安装产物仍为早先无投屏版本；本轮没有重新部署或推送。

FIFO **#206 passed**：2026-10-11T13:28Z，在`D:/tool/LinkOS`以`git merge --ff-only 8b99971aff5de24af8047d2f87b2bdb6042b690b`将main从`275380d97eb1da3fd81cbbc999c01bc2baee5e23`快进到固定候选；main/设计工作区干净、候选包含最新main、与770b9f0被测运行源码diff为空。没有main源码构建/测试/dev server占用；旧普通EXE仅运行ignored独立构建产物，快进不覆盖该产物或身份。原始回执在证据根main-integration-206.json，Git结束并释放。**#207仅文档交接/登记清理**，不改变运行输入、不增加功能验收结论。
