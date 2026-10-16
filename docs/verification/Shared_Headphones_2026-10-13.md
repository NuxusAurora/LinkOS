# 共享耳机：第一阶段与保留范围

2026-10-13，独立`codex/shared-headphones`，基线main `3eeb3999810adb14ff20adc916a49cfa8dae1cd6`。用户选择耳机所在端可选、音乐/视频/游戏同听，型号AirPods Max。实现提交`70449ce4d457ff6c8adfa359708f283bc9866392`；合并最新main文档`3e00203f6f76c42d0b39008dae233edd80035c25`后提交`a1a4f9312e71b54609e14e824abed8d7cc0c6876`，没有运行代码交集，workbook保留本任务登记及主线已完成任务历史。第一阶段通过，未部署日常手机/电脑，真实耳机与活动状态视觉待[RD-047](Real_Device_Pending.md)集中验收。

## 固定来源与产物

### 2026-10-16旧工作区归档与证据迁移

用户授权释放旧worktree，所属聊天#375重新核对干净HEAD `808c40a98d4e713803a8e599c513eccc359df0e2`已包含于当时最新main `798528134eb340d05b57fdd5f7cbe9a19da76094`，无相关运行进程/测试票或其他实际依赖后完成管理归档。附件为archived_worktree（`01a14470-2110-7ba3-a0b5-166d9f290868`），旧目录和Git worktree登记均移除，分支/提交保留；没有手删管理元数据。旧开发/构建/部署/真机/关机待办由本次收尾替代，本次不新增功能验收结论。

89份必要原文件共41,096,583字节保存在`D:/tool/LinkOS/.builds/old-worktree-release-20261016/shared-headphones-preserved/`，保持原相对路径，包含两APK、core.jar/测试与lint报告、前端dist和全部原.builds截图/日志/摘要/传输证据。复制前、复制后与归档后逐文件SHA256一致，下列两APK和helper历史摘要保持。以下旧worktree相对产物路径现均指向该保存根；旧C盘根只标识历史来源。ignored证据不能从Git归档恢复，须使用该保存目录；源码由本聊天归档附件恢复，必要时根据回执重建共享链接。旧产物不是当前main发行包。

原D盘`D:/tool/LinkOS/.builds/shared-headphones-20261013`的三个EXE/DLL、compile.cmd及main-merge.json共5项保持SHA；仅清除13份原生obj/lib/exp及5份Cargo中间元数据，共6,451,430字节。原Rust测试EXE等中间target现已回收，重跑须重新构建。两处.tools/node_modules junction先仅解除链接，D盘共享目标保留。旧工作区不跟随链接计122,528,809字节，扣除迁移副本并计入独占中间文件，净逻辑回收87,883,656字节（约83.81MiB）；不是磁盘空闲空间差测量，未计新回执/管理快照的小额开销。

逐项摘要、命令和回执位于保存根同级`shared-headphones-manifest.json`、`shared-headphones-archive.py`、`shared-headphones-receipt.json`。#383仅在main补记本次事实/引用并静态核对，文档基线`929c4476284f398691b7fcf6c636763c261a6946`；历史测试结论保留，后续真实音频结果以唯一RD-047及Shared_Audio_Matrix记录为准。未构建/功能测试、改设备、部署、关机、重启或推送，无新临时缓存。

### 首次验证的历史来源（产物位置按上节映射）

- worktree：`C:/Users/jacky/.codex/worktrees/shared-headphones/LinkOS`。运行源码集合`git ls-files -co --exclude-standard`下android/windows/protocol/scripts排序路径及逐文件SHA256的紧凑JSON摘要：`74d6d1d8d14d42bab1d89c53339a232ad53a6480eff828fcf09f01e21d43421b`。清单留`.builds/shared-headphones-20261013/source-digest.json`；#274合并后重新计算完全相同。本证据不把后续main源码变化自动视为已测。
- app Debug APK：`android/app/build/outputs/apk/debug/app-debug.apk`，SHA256 `c2417111e7089a5dff5370c157681f36e148bea04e876bb1bc955593ab1ce1bb`；测试APK：`android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`，SHA256 `d8939772f5171567ce075799a2840f6968a98de6a3e7e93a761eecd687854167`。
- 原生helper：`D:/tool/LinkOS/.builds/shared-headphones-20261013/native/linkos-media-bridge.exe`，SHA256 `b0db3feaf56c453f592c3c3457f5c3439f0d31de87dc65158255961b52f4e47a`。Rust测试EXE在同任务`cargo-target/debug/deps`；helper复制到测试EXE同级，未覆盖生产release产物。
- Windows前端使用本worktree的`windows/dist`。命令/结果、API36截图、来源及产物摘要保留本worktree`.builds/shared-headphones-20261013/`；`.tools`及node_modules复用主线依赖，Gradle/cargo下载缓存共享，所有测试均持全局独占票，Rust/原生输出隔离在上述D盘任务目录。

## 实际验证

| 层级 | 票与命令/目标 | 结果及范围 |
| --- | --- | --- |
| 静态/构建 | #270 `npm run build`，#273 `cargo test --manifest-path windows/src-tauri/Cargo.toml`，Gradle`:core:test :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest`，`git diff --check` | TS/Vite构建通过；Rust lib5+bin84通过，7项专用主机/原生测试默认ignored，未算自动通过；core88通过，双APK构建，lint0 errors/24 warnings/3 hints。新原生helper #270完整编译通过 |
| 原有前端回归 | #268 `npm test` | 屏幕媒体/其他既有15项通过；相关JS与测试文件未改变，后续新增共享耳机TS另经#270构建及实际预览，不把这15项称为音频听感测试 |
| API36平台/系统 | #273 官方`LinkOS_API36`/`emulator-5580`，Android16/API36 AOSP x86_64；`AudioShareDeviceTest`及PinnedTrust/TransportFailure/TrustMigration仪器 | `OK (12 tests)`：真实MediaProjection系统确认、48k立体声播放采集读出、撤回授权及AudioRecord释放，AudioTrack静音写入/释放、严格向量、排除扬声器/SCO、未连接入口不启动共享、真实PendingIntent跨代隔离，以及6项系统信任/错误/迁移回归。每次确认仅在本AVD完成，没有绕过系统授权。PCM读出不证明真实媒体内容或实体听感 |
| Android↔Windows真实认证 | #272 `scripts/shared-headphones-device-test.ps1 -Serial emulator-5580 -HostTestBinary <本任务Rust测试EXE>` | 仪器`OK (1 test)`及宿主`1 passed`，真实Keystore/Room/TLS pin与认证，两个方向最短32字节LPAU帧、累计ACK及显式停止，宿主两份资源回收。平台PCM注入只在测试替身中，不生成产品在线设备或声称实际耳机播放；后续变化仅通知Intent隔离及协议非执行status描述，传输/控制器源码不变，证据复用 |
| WASAPI实际链路 | #270 `scripts/shared-audio-native-check.py --helper <独立helper> --endpoint <实际CABLE Input id>` | 已安装VB-Audio虚拟render端的实际shared播放与loopback：合成48k双声道PCM，270帧，峰值241；无效endpoint拒绝。没有选AirPods/改变默认设备/注册驱动/播放用户媒体，不证明AirPods音质或延迟 |
| 原生桥生命周期 | #272 测试EXE `native_stream_trait_play_capture_and_failure_release --ignored --nocapture`，显式`LINKOS_AUDIO_ENDPOINT`为同一虚拟render端 | `1 passed`：真实Bridge的Stream播放、采集、helper故障检测、kill/wait/join回收，无递归调用或销毁死锁 |
| 合并后复验 | #274 runtime摘要核对，Cargo自动全回归及`:core:test --rerun-tasks` | 运行源码摘要完全不变，Rust5+84/core88再次通过。main增加的7份文档/登记已语义合并，无代码/环境变化，已有API36、APK与原生证据可复用 |

PowerShell记录Cargo进度时使用直接Cargo调用、真实退出码和测试结果；仅`dev.ps1`混合stderr重定向的失败不当作Rust测试失败或通过。Gradle按本机portable JDK21、GRADLE_USER_HOME执行，日志如上保留。票#273注记中的`751?`是摘要占位误写，真实摘要以本节及保存的source-digest.json/#274核对为准。

## 界面与状态

实际预览：#270在本地构建前端的浏览器中展开“音频设备”，两项明确endpoint选择、刷新、停止前换设备及Windows全应用声音说明均可见；浏览器显示未连接预览，不假冒Tauri/native能力。#272实际API36从主界面进入，分别选择电脑/手机，未连接禁用开始、无耳机提示与刷新、48dp按钮、安全区及滚动内容无遮挡；截图`windows-audio-preview.png`、`android-audio-computer.png`、`android-audio-phone.png`在证据根。

实际采用ios-hig-design的系统字体、主次层级、既有蓝色与白色、足够点击面积；widgetkit的明确方向/精简状态及空/禁用状态，activitykit的常驻通知方向/停止和终态撤下约定；avoid-ai-design按项目设计系统避免营销装饰、假数据、默认紫色主按钮。活动音量、生产通知操作/动效、深色/大字/读屏与真实耳机状态尚未视觉验收，保留至RD-047。

## 解耦复查

**通过，范围限定于本轮及直接调用链**：对照计划，检查最终diff、SessionRouter/LinkRuntime、Windows session/main注册、平台worker和取消/销毁路径；抽象替身控制器/Hub测试、真实TLS及native Stream故障回收分别提供证据，不把编译或拆文件单独当解耦证明。

- core/Hub拥有认证方向、随机会话id、序号/ACK、期限与只读快照；Android Activity/UI只发命令和系统授权，平台PlaybackCapture/service及native bridge拥有资源。平台层没有Compose/Tauri依赖，核心不引用投屏/外设；注入close/play及Access/Stream提供必要替换入口。
- 组合层各注册/分派一次，新增LPAU优先匹配；传输外层只管非空/上限，文件decoder仍保持自己的40字节头及最小payload，短音频不会反向依赖文件协议下限。变更不产生BLE权限或自动媒体握手。
- 停止/失联/撤销/错误按当前id结束；旧帧/授权/线程与通知token不改变新会话。播放器与采集队列有界，窗口满丢采集，Android播放丢旧/Windows管道丢新；不落盘、不保存/重放历史PCM。Hub持有资源，worker不回调Hub或持有其Arc；helper失败先kill/wait再join。
- 投屏互斥在app组合/授权处，core没有投屏依赖；接收可与投屏共存。资源与配置由每个Hub实例独立拥有，沿用SessionService隔离实例回归；Android每个进程仅一活动共享。真实耳机路由/厂商后台/锁屏的系统回收仍未验收，不扩展为跨平台全部解耦证明。

## 失败、修复与清理

#267等待时撤票修正系统授权等待不应套用网络超时；#268原生Windows `min`宏冲突、PS重定向/Android中断；#270 Kotlin Context接收者与nullable projection编译失败；#271 debug API33读取未加版本门槛、一个Shared测试夹具缺audio及Stream播放递归；#272所有计划检查通过后审查发现通知PendingIntent跨代复用，按整体failed关闭。修复均先清理/撤回或关闭票，再改代码重新取号；未把失败阶段声称为功能通过。最终#273/#274通过。

每轮已结束自己的build/仪器/host/helper及预览HTTP服务；只停止本任务启动的AVD，未重启共享ADB或触碰实体Huawei/日常EXE/AirPods。专用reverse已移除，协议/QR临时文件已清理，测试Keystore别名和Room库由仪器释放；task-cache完成后清理，持久构建/日志/截图/源码摘要保留。主线其他任务和worktree保持。

## 本地主线合入回执

#275在2026-10-13T10:51:07Z核对main干净、无Git操作/源码运行占用、候选及祖先关系后，`git -C D:/tool/LinkOS merge --ff-only 808c40a98d4e713803a8e599c513eccc359df0e2`，main从`3e00203f6f76c42d0b39008dae233edd80035c25`精确快进该固定候选，结束干净并passed释放。候选包含实现、同步main的合并及真机清单文档提交；第二阶段仍待RD-047，没有部署或推送。独立回执留`D:/tool/LinkOS/.builds/shared-headphones-20261013/main-merge.json`；#276只在main补记本回执及HANDOFF/workbook，不修改运行内容。

首次按字节比较主线checkout摘要未匹配，并非被测源码语义改变：逐一核对287份受测输入，8份既有文件只有CRLF/LF差异（LinkApplication、MainActivity、gradlew.bat、bluetooth-session-v1.json、Windows main/session/session_protocol/session_tests），其余字节一致，Git工作树干净。测试worktree原始摘要仍为`74d6d1d8d14d42bab1d89c53339a232ad53a6480eff828fcf09f01e21d43421b`，main checkout原始摘要为`4036a33a332a497d7f6dc1245b0eb74e1f85bd861b40f8aa601552b9c0519ea3`，双方逐文件LF归一后的相同摘要为`8dd637b76f434227472dc141a6325f5b185db7e8dda55e091ef8ac00bdca0d26`。该差异/路径均入回执，没有改写运行源码或将不同字节冒称完全相同；合入复用不受行尾影响的原第一阶段证据。

## 第二阶段与交付限制

唯一状态维护于RD-047：实际AirPods Max的两个方向媒体混播、音质/延迟、禁止采集应用、耳机断开与重连、锁屏/后台/OEM、切网/投屏互斥、活跃通知/音量/可访问性。当前功能不采集麦克风、不操作通话或蓝牙配对、不改变系统默认输出；Windows复制所选播放端全部应用声音，私人通话前必须停止。发送是播放副本，不能保证发送端静音或任意应用可采集，不能承诺游戏零延迟。原生AirPods设备切换与双路混播是不同能力，见[Apple设备切换说明](https://support.apple.com/en-nz/104988)。

部署前需构建本实现的发行EXE及配套helper/同签名APK，保持原身份、信任和数据；目前版本号未递增，不能把旧内嵌APK或升级按钮“同版”判断当作本实现已经部署。本轮只本地提交/按队列合入main，不推送、不更新日常安装。
