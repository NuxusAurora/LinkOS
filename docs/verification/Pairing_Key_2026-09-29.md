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
