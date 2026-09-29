# 五位数字密码绑定验证 · 2026-09-29

## 版本与范围

实现提交 `e7238cf3105f3b530b99ca98830ed87e784419b3`，分支 `codex/pairing-key`，基线 main `ad5f8fb7746c7009f16692dd8ebb5daadf5c4df5`。用户授权保留扫码、电脑显示密钥、手机在同 Wi-Fi / 蓝牙环境输入绑定，随后指定 **5 位数字**。行为与边界见 [计划](../plans/Pairing_Key.md)、[维护指导](../../.agents/skills/linkos-feature-maintenance/references/pairing-key.md)。

工作区 `C:/Users/jacky/.codex/worktrees/pairing-key/New project 7`。Rust 输出隔离到 `D:/LinkOS-Builds/pairing-key/cargo-target`；依赖缓存为该目录下独立 cargo/gradle-home，便携 Rust/JDK 21 只读复用。私有 Gradle Xmx1024m、workers2、in-process 限制峰值，不修改项目工具链配置。日志与截图在本工作区 `artifacts/`，产物、缓存和临时票据均未提交。

第一阶段官方 AVD `LinkOS_API36 / emulator-5580`，Android16 / API36 AOSP x86_64，已核对启动完成；所有 ADB 显式指定该目标。借用已有 AVD，清理时保留它运行；本轮没有操作真手机。

## 第一阶段通过证据

最终票 **#76 passed**：Android 核心48项、debug APK/lint、仪器APK构建、导航/密码输入/信任迁移 **OK(4 tests)**、真实密码绑定桥 **OK(1 test)**、原扫码绑定桥 **OK(1 test)**，以及数字软键盘、实际输入01234、取消再打开空草稿均通过。Windows/纯协议与 #62 完全同源，复用其前端2项、Rust27项（3手工host ignored）、tsc/Vite、cargo check --tests、release构建和原生预览；不把整张 #62 失败票记为通过。

- 被测运行/测试文件汇总 SHA-256：`22c3a23dc33faf0e95a3eb2397de6eab87de07545a7124f7008d3a27b2d6470f`。方法：Git tracked+非忽略新增 android/windows/protocol/scripts 文件，按路径排序，对 `path + NUL + 单文件SHA256 + LF` 汇总；逐文件摘要 `artifacts/key-checks/source.json`。释放前全部逐文件核对未变，随后立即提交实现。
- #62 windows-check：前端2/2，Rust27 passed /3 ignored；RFC9382与01234跨语言向量、真实UDP PAKE→原TLS→auth→单次消费/刷新/停止、错误密码/来源/额度、两行蓝牙字节流及旧TLS ClientHello保留通过。ignored 项不算硬件通过。
- #76 android-check、android-test-build：core48/48，构建成功，lint0 errors /21 warnings /2 hints；PairingKeyClient 无 lint issue。现有 allNetworks 等弃用编译警告保留，release有测试专用 unused/dead_code 警告。
- #76 `scripts/pairing-key-device-test.ps1 -Serial emulator-5580 -SkipBuild`：实际UDP直连Windows临时主机，错误密码拒绝、真实socket取消、SPAKE2双向确认/加密原QR、SPKI固定证书TLS、Keystore签名、Room持久化与重载、消费后拒绝、resume/revoke通过。测试注入UDP目标10.0.2.2，不证明实际路由器广播。
- #76 `scripts/sprint2-device-test.ps1 -Serial emulator-5580 -SkipBuild -HostPort 0`：原QR/固定证书/Keystore/Room认证回归通过。两脚本使用本工作区APK和上述隔离Cargo输出；主机临时身份/动态端口、done信号结束，private密码/QR文件和自有reverse均清理。
- #76 `ModuleNavigationDeviceTest,TrustMigrationDeviceTest`：01234前导零、非法字母与超长输入拒绝、实际取消/关闭/重新打开为空、原导航/草稿/设置及迁移通过。日志 `artifacts/key-checks/ui-instrumentation-76.txt`。
- 静态检查：git diff --check / staged diff --check通过；pairing-v1旧auth/QR属性与向量逐项保持。新协议/源码/状态/适配/UI/持久化边界和工具入口均在维护技能登记。

| #76 产物 | SHA-256 |
| --- | --- |
| android/app/build/outputs/apk/debug/app-debug.apk | 023fcdc6fb306f715e1f5ab973c60a8679d4c6fec6796fd80276c06912b42f5a |
| android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | 93643b9373992e5ad7b77e33e30e62ad629b6f92088f8c332c91ad3fc06db249 |
| D:/LinkOS-Builds/pairing-key/cargo-target/release/linkos.exe | d31b216e1dad7d9d4778659e749ffe1280b0524808c2258b48765a9d123ab6c6 |

## 实际界面与技能落实

- #62 原生EXE `--test-instance key-ui`，独立身份/状态/WebView/收件、loopback动态端口：实际5位密码、原二维码、120秒倒计时、重新生成、完整QR滚动、实际到期及关闭Wi-Fi后清空密码/QR均已核对。默认窗口1062×790；截图及可访问树在工具回执，未使用模拟在线设备或原生桥替身。
- #76 手机实际数字软键盘和01234截图已查看，输入、说明、绑定/取消可见，取消后重开空值XML断言通过。证据 `artifacts/key-checks/key76-ime.png`、`key76-ime.xml`、`key76-reopen.xml`。仅临时把 show_ime_with_hard_keyboard 从0改1，结束恢复0；背景胶囊未遮住输入和操作。
- 实际读取 avoid-ai-design：沿用系统字体与现有蓝白界面，只增加必要信息；ios-hig-design：原生数字输入和操作按钮；widgetkit及高级参考：紧凑信息层级、窄宽换行和滚动；activitykit及patterns：后端截止时间驱动倒计时、到期/消费/停止清空；transitions-dev accordion：保留inert/aria和reduced-motion。适用原则用于Compose/Tauri，不引入Apple API。
- 技术检查不证明其他字体/尺寸、旋转、OEM键盘、读屏或真实高DPI成功，这些仍在第二阶段。

## 失败与修复历史

- 首次隔离Android纯构建发生JVM内存不足；独立低峰值配置后完整构建成功，未修改产品代码绕过错误。
- #61 私有PowerShell记录管道把正常cargo stderr当终止错误；改Python子进程直接记录后测试正常。子进程结束后failed释放。
- #62 新UI断言未正确聚焦/同步而读取空值；原协议/自动/联调/PC检查通过，整票仍failed。曾直接运行旧PairingDeviceTest缺bridge夹具，后用正确sprint2脚本通过；不把无夹具结果算业务成功。
- #65 改聚焦后只读active root导致找不到编辑节点；#68等待票因完善测试取消，未执行。#69改多窗口/真实按键后输入及拒绝通过，但重开清空失败；实际普通点按清空与数字IME成功。#71实际取消和关闭等待仍失败，两绑定桥分别通过。
- #73清除无障碍缓存后仍失败，截图 `key-ui-failure-73.png` 确认无障碍非法文本修改后重开确有01234，排除纯缓存假设。API34起清缓存能力按 [Android官方API](https://developer.android.com/reference/android/app/UiAutomation#clearCache()) 核对；缓存清除不能替代产品状态修复。
- 产品修复：PairingScreen每次打开增加keyGeneration，密码/提交草稿用remember(keyGeneration)创建新状态，保留取消/成功清空和非持久化。#76同一异常用例及实际数字IME取消重开均通过。具体异步IME/Compose内部时序未做追踪，不把推测写作已证实原因。
- 每次失败先停止本轮进程/应用、清理reverse/私有夹具，释放后再改源码重排。最终#76确认所有自身主机/EXE/构建进程结束、App停止、reverse空、IME0恢复；原有AVD保留。未重启ADB、未触碰其他任务进程。

## 解耦与第二阶段

纯协议不依赖平台/UI/存储；PairingKeyClient只依赖系统网络/已配对蓝牙，不写信任；Controller注入resolver并进入原认证；Shared同锁拥有票据、额度与原子消费；UI发意图/读快照。Bouncy Castle仅轻量曲线API，不注册全局Provider；原TLS pin、Keystore、DPAPI和Room schema保持。密码不记录、持久化或写剪贴板。

真实Wi-Fi广播/防火墙/访客隔离、系统配对/RFCOMM射频、双通道并发消费、物理相机扫码/OEM/后台、旋转/大字体/读屏/高DPI等，统一登记 [RD-035](Real_Device_Pending.md)，状态 **待用户集中真机测试**。RFC/交叉向量和字节流验证不能替代独立密码学审计。最新main已前进至共享剪贴板版本，最终集成需保留双方历史并复验后按独立FIFO快进；下文追加实际集成结果。

## 最新main集成 · #77

集成实现 `4e4c11e8af248f9937aa1971f533a0e9977ab527`，保留双方历史合并main `c14bc4924767ca1f00a54a4c2636d89aa17d3d91`。逐项解决三处冲突：HANDOFF同时保留两项记录；Android LinkRuntime同时注入PairingKeyClient和Clipboard/Chat/Files路由；Windows SessionService同时初始化ClipboardHub与key_task。原认证锁、剪贴板关闭默认、撤权及两通道生命周期保持。AGENTS记录五位密码授权，两个契约及维护索引均保留。

- 冻结源码 SHA-256 `8e1c274d01155f6514a5e1d36b2572f0677540aae7a0e1a46ccf53b346835604`，方法同前。被测暂存树 `6aed7c6a29957993bd91c117988c1054c9d79ff1`，`artifacts/key-checks/merge-77-staged.diff` 保存完整合并差异；释放前逐文件摘要未变，立即提交合并结果。
- #77四个构建/检查入口均成功，Windows CARGO_BUILD_JOBS=1。前端2/2，Rust31 passed /3手动host ignored，core54/54；lint0 errors /23 warnings /2 hints。Windows EXE和两APK成功，弃用/测试专用编译警告保留。
- 票登记A上的6项组件计划，阅读主线Clipboard指导后实际把全部6项转到已声明的无窗口B，排除Qt宿主剪贴板同步干扰；没有修改冻结源码/测试和全局资源范围。实际目标为 `LinkOS_API36_B / emulator-5582`（Android16/API36 AOSP x86_64），本轮自有PID10736以 -no-window/-no-snapshot-load/-no-snapshot-save、4GiB/2vCPU启动，boot_completed=1后安装当前两APK。导航/01234/非法输入/取消重开、信任迁移、原生ClipData敏感标记/关闭/断连及设置 **OK(6 tests)**。日志 `ui-instrumentation-77-b.txt`；不宣称在A执行了这些6项。
- A `emulator-5580` 的密码桥与原扫码桥分别 **OK(1 test)**，同前命令，实际UDP-SPAKE2→原TLS/Keystore/Room→消费/重连/撤销以及旧QR路径通过。
- `node scripts/clipboard-device-test.mjs --ticket 77 --owner pairing-key-20260929 --lane b --python-libs artifacts/qr-libs --exe D:/LinkOS-Builds/pairing-key/cargo-target/release/linkos.exe`：实际EXE显式test-instance lane-b，经实际QR/TLS连接真实App；宿主独立性、手机→Windows/Windows→手机原生文本、新系统SMS数字码、关闭OTP与关闭共享全部通过，仪器 **OK(1 test)**，脚本退出0/result.passed=true。阶段 paired→clipboard_independent→await_pc→await_sms→await_disabled_sms→await_disabled_pc→passed。仅loopback/ADB reverse，不代表实体网络或运营商短信。
- 解码依赖从既有公开测试库复制到本工作区独立ignored目录，Pillow12.3.0/zxing-cpp3.1.1，未改其他worktree库；系统原有文本剪贴板仅保存在调用进程内存，finally恢复，未输出或写文件。
- `artifacts/shared-clipboard/windows-wide.png/windows-narrow.png` 实际原生宽屏和360×700 CSS viewport截图已查看，剪贴板控件/说明可达。360为压力预览，原生主窗最小宽度720；不计作物理DPI/读屏成功。密码UI同源复用#62/#76对应预览。
- 清理：脚本stop自有EXE/reverse并删临时QR/设备报告；A/B App停止、两者reverse空，A IME0；只关闭本轮启动的B，父进程也退出。无本轮EXE/主机/cargo/rustc/java/qemu5582进程。借用A与既有无线真手机ADB连接保留，未操作该手机。#77 **passed**释放。

| #77最终产物 | SHA-256 |
| --- | --- |
| android/app/build/outputs/apk/debug/app-debug.apk | 50df731a3c318e0f76bbc40857afa0fdd082b062124356e3b1a03666f2168006 |
| android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | 8357ba491c8b721902a60b56f12119fc3410e87a5d9edf6f6e5ed3c33f17eaeb |
| D:/LinkOS-Builds/pairing-key/cargo-target/release/linkos.exe | d923da5c655bd307e5cea8a2550ffcc4b8c1dc7ae6d2bdf4d9c2e8ffc25f70e1 |

RD-033/034/035及原绑定关联场景采用此集成版本待用户集中真机测试；保留历史证据。当前候选包含最新main，第一阶段完成，文档静态核对后申请独立main合入票；具体合入记录随后追加。

## 本地main合入 · #78 / 文档记录#79

- #78在active/ready=true/退出0后复核候选与main，main分支、干净checkout、无LinkOS占用、候选包含最新main与冻结源码均满足；执行固定SHA的 `git merge --ff-only bb420aa0f8524c0371ad7869264e64eaaad4b0ac` 成功，将main从 `c14bc4924767ca1f00a54a4c2636d89aa17d3d91` 精确快进到该候选。Git操作结束，HEAD一致、工作区干净。
- 合入后的逐文件原始字节比较断言失败；执行编排未在该工具退出1时停止，#78结束备注过早写了“逐文件字节一致/回执已存”。这里纠正并保留失败历史，不重写队列数据库。Git快进及精确HEAD核对本身成功。
- 随后只读补查：差异仅 `android/gradlew.bat`、`protocol/bluetooth-session-v1.json`、`windows/src-tauri/src/session_protocol.rs` 的CRLF/LF表示；测试worktree、main工作树和固定候选Git blob逐个换行归一后一致。main原始源码摘要 `6639a41dd0c8046c910c94492a14395cf074b9b28619774f50e052ffd21f5f1b`；共同LF归一摘要 `64ee0aa404a7fa6449c7b20e2937201ac4940ac22e7bce2f5334a5964fdc65fd`（按前述路径/单文件SHA方法，先仅替换CRLF为LF）。#77的8e1c274是被测设计worktree原始字节摘要，不能声称它等于main原始字节摘要。没有其他源码/语义差异，固定候选Git内容未改变，#77证据保持原范围。
- 补充回执之后保存到设计worktree `artifacts/key-checks/main-merge-78.json`，标明raw_sha256_check_failed、三份仅换行差异与git_blob_content_equal。#79以独立“main合入：纯文档维护”票，绑定起始main候选与允许的本文/HANDOFF范围，静态核对后本地记录；只更新文档，源码/产物和真机范围保持。
- 仅本地合入，未推送/发布/部署。已测APK/EXE保留在设计worktree与D盘独立输出，集中真机仍用本记录#77版本；RD-033/034/035继续待用户集中真机测试。
