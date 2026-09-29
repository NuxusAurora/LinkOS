# 测试多实例第一阶段验收 · 2026-09-29

## 候选与边界

独立分支 codex/parallel-test-instances，worktree C:/Users/jacky/.codex/worktrees/parallel-test-instances/New project 7，main 基线 3e07561583fc3b6a409404dab177ff78946ea743。测试使用本worktree未提交稳定候选；应用源码自#40开始未再改变，#41仅补启动器失败保留lease与清理回归。提交后以Git版本及以下摘要关联证据。

实现：显式测试ID配置/命名锁/跨登录会话目录锁；每实例state/webview/received/fixtures；loopback动态端口及真实二维码；BLE/RFCOMM拒绝；收件限制；脱敏runtime清单与合作退出；基于票/进程创建时间的启动器和精确reverse；两个bridge脚本强制Serial并使用动态端口和独立输出；队列v2显式迁移/资源FIFO/容量2。

解耦检查：运行配置仅在组合入口注入，SessionService与Hub不依赖队列/测试脚本/UI；配置不改变协议或绕过TLS/信任；UI通过原只读快照读取状态。队列仅管理资格，启动器负责资源生命周期；业务代码不读取票库。主窗测试模式显式builder创建，浮窗使用相同实例WebView目录。实际读取并应用ios-hig-design/widgetkit/avoid-ai-design于既有窗口的可识别标题与一致尺寸/布局，未新增卡片、实时动效或改变技术栈；截图仅证明本次桌面内容与交互，无新视觉设计验收声明。

## 实际结果

| 检查 | 证据与结论 |
| --- | --- |
| Windows | #38 windows-check：前端2通过，Rust22通过/2个手动桥接host ignored；release构建通过。Rust覆盖非法ID/目录句柄释放、两套真实TLS服务/不同身份/端口/信任、聊天与收件目录隔离。 |
| Android | #36 core36通过；APK/lint通过（0 errors、22 warnings）；#40 android-test-build通过。应用源码未变，更新测试APK仅修正错误pin异常断言。 |
| 队列 | #41 check_queue.py：9/9通过，包含v1并发原子取号、关联worktree、owner、取消、v2空闲迁移/备份/历史、别名冲突、全局屏障、多资源FIFO与容量2。临时仓库完成后清理。 |
| 启动器 | #41 check-test-instance.py：3/3通过；已退出但仍持有Windows进程句柄、已退出EXE的映射清理、模糊pending映射保留资格；失败启动不自动把lease标记完成。 |
| 实际两路并发 | #40 A=LinkOS_API36/emulator-5580，B=LinkOS_API36_B/emulator-5582；均Android16/API36 AOSP x86_64。真实release EXE lane-a/b分别PID26204/10504，端口61765/58183；ParallelInstanceDeviceTest同时运行并各自OK (1 test)，55.7s/56.954s（包含等待界面回传时间）。 |
| 认证/聊天/文件 | 两路分别真实二维码配对，错误SPKI pin被SessionAuthenticationException拒绝；phone-a/b送达，EXE界面发送reply-a/b送达；各自双向1MiB文件逐字节/SHA-256一致，无跨lane收件。未使用免认证入口或假在线设备。 |
| WebView/状态隔离 | 实际WebView进程参数分别指向lane-a/webview/EBWebView与lane-b/webview/EBWebView；每实例main/floating共用本实例localStorage，A/B marker互不相见并已删除。身份/信任文件摘要不同，正式身份/信任前后摘要相同。 |
| 生命周期 | 同ID第二进程退出0；非法../escape退出2；普通无参数受控两次启动仅第一份保留，第二份退出0。停止A后B真实端口可连接；A重启PID20104/端口51214，正常清理。 |
| 既有桥接回归 | #40 sprint2-device-test.ps1 -SkipBuild -Serial emulator-5580：OK (1 test)，真实Keystore/Room/固定TLS/恢复/撤销；sprint3-device-test.ps1 -SkipBuild -Serial emulator-5582：OK (1 test)，双向100MiB哈希一致。 |
| UI | 实际主窗两套配对/聊天/附件发送及传输完成截图已查看。CDP仅通过本次子进程WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS开启9223/9224，退出后结束；没有系统级调试设置。 |

100MiB SHA-256：a772570f573ad404b04ac683c258453061bbe0c7f74f44dd49f677c7599bdea2。模拟器桥接测得手机到PC 38781ms、PC到手机16303ms，仅为此虚拟环境单次结果，不代表真机吞吐或并发加速倍数。旧内存采样器按测试进程名汇总，多桥接host时不能作为单槽内存证据。

## 原始证据与摘要

本worktree忽略目录 artifacts/parallel-verification：instrument-a.txt、instrument-b.txt、android-report-a.json/b.json、dual-runtime-results.json、isolated-state-hashes.json、webview-processes.json、chat-a.png/b.png、normal-profile-before.json、source-hashes-final.json、artifact-hashes-final.json。桥接日志在artifacts/sprint2-device/emulator-5580与sprint3-device/emulator-5582。二维码JSON/截图已清理，不提交运行态身份、令牌或产物。source-hashes-final.json覆盖相关源码的SHA-256清单，其自身摘要为 b9e3d3c1c2981099f921fd9ca427bfa38a2cf541b8cac7642a430c8900f22ce6。

| 产物 | SHA-256 |
| --- | --- |
| windows/src-tauri/target/release/linkos.exe | b9b0924fd3761545d7f38490896c4a3029c7aae3887bf3ec1c1cf6b6fe7b838f |
| android/app/build/outputs/apk/debug/app-debug.apk | 3687b2306c1b4ecddf7aa87d2d888bfd818f9437fa47136b25110c181fcc69b2 |
| android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | 6ee681494d48b3ab0ea6ec36a41cf2713c65b827d1e70e21026faee565915030 |

## 调查历史与清理

- #36失败：进程退出但Windows句柄仍被父进程保留，QueryFullProcessImageName返回WinError31；修正为先查GetExitCodeProcess并在查询失败后复查，补回归。
- #37失败：只修改WindowConfig.data_directory不能隔离Tauri自动创建主窗，实际WebView启动报ERROR_INVALID_STATE；从本地Tauri源码确认转换未传递该字段，测试模式改为显式builder.data_directory，在#38/#40实际进程和存储检查通过。
- #38失败：真实配对通过，错误pin正确拒绝，但沿用旧测试捕获IOException，而现实现映射为SessionAuthenticationException；修正两处断言后#40通过。#38释放记录过早写入“B已清理”，首次adb命令PATH失败，随后立即以绝对路径完成B关闭；无他人测试插入，记录此操作偏差，不作为推荐流程。
- #39 not-run：UTF-8编辑预检发现未完成，未启动测试资源，关闭票后完成修改。
- #40与#41最终passed。两测试EXE、精确reverse、B模拟器、桥接host、自己Gradle/Kotlin进程结束；设备测试报告/二维码与临时夹具入口清理。借用A模拟器、原正式EXE PID25172保留，未操作真手机、未重启ADB。测试profile中的合成fixtures/收件和信任保留供追踪，不复制正式身份。

## 尚未启用或覆盖

共享队列库仍schema v1，本轮只在临时仓库验证v2迁移/调度。需所有使用中的checkout同步入口/规则且无开放票/外部测试后显式迁移；保留备份。当前main EXE PID25172仍运行，按项目规则未快进合入，未强停或覆盖其产物；main仍3e07561。独立分支包含最新main，可在主线空闲后重查并快进。

真实蓝牙、真实USB/Wi-Fi、OEM后台、更多硬件、跨Windows登录会话、多EXE原生文件选择器/剪贴板/输入组合尚未验收；该实例模式不是OS沙箱。未跑串行对照基准，不宣称具体加速比例。启动器status是最后快照，不单独证明存活；所有实际操作仍核对票、PID及资源。真机项在实现提交后登记唯一Real_Device_Pending清单，状态待用户集中真机测试。


## 2026-09-29 合入前集成复验

用户要求合入时main已前进到8a052b4，且旧EXE已退出。设计分支用merge --no-commit --no-ff main保留双方历史，逐项合并HANDOFF/RUNBOOK两段文档；主线RD-029保留给应用内灵动岛，多实例改用RD-030。合并实现提交9fdb6bf。

FIFO #42通过：android-check成功，core36复用未变源码缓存（0失败）；lint0错误/22警告/2提示；android-test-build成功；API36 emulator-5580安装两APK成功，应用内灵动岛/导航/几何/边线instrumentation OK (17 tests)，sprint2-device-test.ps1 -SkipBuild -Serial emulator-5580真实固定TLS/Keystore/Room/恢复/撤销OK (1 test)。实际截图merge42-screen.png已查看，顶部蓝色拖尾与聊天入口正常；不扩展为更多显示条件或真机成功。

Windows、scripts、protocol、android/core与b226576运行源码无差异，复用#40/#41两实例和100MiB证据；本次没有重新运行双实例矩阵。Android新产物摘要：
- APK：94bf544811f37c7b020d1a7da59f9986ee2cf3e2c373e1ff8f76f30dfbaa09a0
- 测试APK：98a533d36c74b2b2fbfc2b27ee0e8ab8e74e8aff301b807f2a942f5ef36c3849

源码、产物清单与日志保存在本worktree artifacts/parallel-verification/merge42-*。桥接host/reverse/本轮启动的app/Gradle/Kotlin已清理，借用模拟器A保留；#42 passed释放。真机RD-026/029/030按集成提交9fdb6bf继续待用户集中测试，历史证据保留。共享队列仍v1，本次合入不执行数据库迁移。


合入期间main新增956ab10纯文档排队规则，已保留双方文档并同步。运行源码与9fdb6bf完全一致，复用#42及#40/#41，不重复业务测试；最终main操作另领固定候选合入票。首次快进因主线文档未提交被Git拒绝，无文件覆盖。


## 自动连接主线集成 · 最终#50

#48等待期间main先合入自动连接d77cdf6，已撤回该票再同步。解决main.rs/session.rs实际语义冲突：保留main连接设置恢复，但仅普通模式调用restore_channels；测试模式仍主动启动loopback动态端口，不恢复蓝牙；保留已删除的广播入口为删除状态。connection-settings.json加入测试路径重解析检查。集成实现19dc923。main926217d仅追加文档，随后同步不改变运行源码。

#50：Windows前端2/Rust23通过（手动host2 ignored）、release成功；Android核心44通过，APK/测试APK成功，lint0错误21警告2提示。API36 emulator-5580仪器17项通过；两个新EXE lane-a/b PID29400/3552并存、不同身份/端口、两者物理蓝牙请求均被拒绝、A退出后B可连接。A与模拟器真实二维码配对、错误pin、双向聊天/1MiB逐字节通过；另Sprint2真实Keystore/Room/TLS/恢复/撤销1项通过。主窗连接页和聊天发送实际截图已预览。此前双AVD和100MiB作为历史证据保留，本次未重跑两AVD完整矩阵。

原始证据artifacts/parallel-verification/merge50-*；临时二维码/设备报告、两EXE/reverse/桥接host/本轮app/Gradle/Kotlin清理，借用A保留，#50 passed释放。
- EXE SHA256：35f673217ff7bea818c0c358609c7ecc527ee411df6b8ea306af5100ae578eda
- APK：42d59a92bb3bfcaeec6b83b858f97ce697a64212ec8844df70b6775ebb2a29e3
- 测试APK：6c5f19a2ed9feb33d7811c12696af82544ba7a78cdd669f78fdbdd12fb79cbc4

多实例原RD-030再调整为RD-031，保留main RD-030自动连接与RD-029蓝圈。上述历史编号按本段最终映射理解。最终真机项按19dc923更新，全部待用户集中验收；共享队列仍v1。


## 最终合入记录

2026-09-29合入票#52（owner parallel-test-instances）取得active后，复核目标main干净、无linkos.exe、候选包含最新main；执行固定SHA的git merge --ff-only ce22b57e3cc1cb117a6eccf91b163fc0df56a944。main从926217d083a31317522d207a53c2c2dd3230ac15快进至该SHA，HEAD一致、工作区干净。Git完成，#52 passed释放；未推送、未改产物、未迁移共享队列。后续#53仅追加三份交接/运行/验证文档，运行源码仍与19dc923/#50一致。
