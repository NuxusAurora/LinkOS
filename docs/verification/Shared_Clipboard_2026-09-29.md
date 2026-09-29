# 共享剪贴板与新短信验证码验证 · 2026-09-29

## 版本与范围

实现提交 `f882e56c04881256959d3764672b8e05dac4646c`；后续清单文档提交不改变被测运行内容。第二阶段独立登记RD-033（共享）与RD-034（新短信码）。

- 用户授权连接后双向共享文本、新收到短信验证码自动复制；计划 [Shared_Clipboard](../plans/Shared_Clipboard.md)。基线 main `ad5f8fb7746c7009f16692dd8ebb5daadf5c4df5`，分支 `codex/shared-clipboard`。
- 工作区 `C:/Users/jacky/.codex/worktrees/shared-clipboard/New project 7`。所有本轮源码、APK、EXE、证据在此设计工作区；Rust target 独立迁到 `D:/LinkOS-Builds/shared-clipboard/target`，原 target 为 junction，解决 C 盘空间不足。没有操作真手机，没有推送。
- 最终被测源码摘要 `ab4bc41adb0340372aebed484e32ca49f0e2ca3956447bc884d9156fec3114da`：`artifacts/shared-clipboard/source-ticket70.json` 保存运行/测试文件逐个 SHA-256，汇总为其 files 对象的紧凑 JSON SHA-256。提交前核对逐个文件未变；后续纯文档补记不改变运行内容。实现提交在唯一真机清单登记。

| 产物（相对设计工作区） | SHA-256 |
| --- | --- |
| windows/src-tauri/target/release/linkos.exe | ef1f1f40baf28dd02a923e460cc81166243177e3f72e053ccf620d2ee51a6f97 |
| android/app/build/outputs/apk/debug/app-debug.apk | 8c7a2ba2e08959a0023e5f9a9a5e1b7f59a2d8a71af1567a5ea65f43f9dce092 |
| android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | 413d44b2bcbeeb4d7f2cbb848499cdd281a934d028e60e28c3b79510bc4872ed |

## 静态、构建与自动回归

- FIFO #70：`scripts/dev.ps1 windows-check` 前端 **2通过**、tsc/Vite 通过、Rust **27通过 / 2 ignored / 0失败**；`CARGO_BUILD_JOBS=1` 的 `windows-build` 成功。现有 dead_code 警告不作为失败；ignored 项不算通过。
- FIFO #67：`android-check` 核心 **50通过 / 0失败**，debug APK、lint 成功；`android-test-build` 成功。本轮 #70 Android/协议源码与 #67 逐文件相同，复用该自动/构建和原生组件证据，未重复构建。
- 日志 `artifacts/shared-clipboard/{windows-check,windows-build}-ticket70.log`、`{android-check,android-test-build}-ticket67.log`。共享契约 `protocol/clipboard-v1.json` 的有效/无效向量由两种语言测试使用；覆盖长度/字段、协商、防回环/去重、关闭/断连、失败写入/ACK超时、撤权存储失败与多手机隔离。

## 第一阶段：实际应用与系统 API

Android Emulator 37.1.11，官方 Android 16 / API36 AOSP x86_64，专用 `LinkOS_API36_B / emulator-5582`。代理取得全局活动票后以 `-no-window -port 5582 -no-snapshot-load -no-snapshot-save` 启动自有 B；A 为借用模拟器，保留运行。

1. #67 安装本工作区两个 APK；运行 `ClipboardDeviceTest,ModuleNavigationDeviceTest`，**OK (4 tests)**。原生 ClipData/敏感标记、关闭与断连、防回传、设置可访问性及导航/草稿通过。组件测试的独立 socket 明确属于适配测试，不算真实在线设备。
2. #70 `node scripts/clipboard-device-test.mjs --ticket 70 --owner shared-clipboard-20260929 --lane b --python-libs <现有Pillow/zxing-cpp目录>`，启动本工作区实际 EXE，显式 `--test-instance lane-b`，独立身份/状态/WebView/动态端口，经实际 QR、固定身份与 TLS 认证连接真实 Android 应用。
3. 开始时复位 Windows 持久化共享选择；双方协议共享未启用时写 Windows 预检文本，手机未收到。**剪贴板独立性预检通过**，排除模拟器 Qt 宿主共享冒充 LinkOS 同步。
4. 双方启用后，手机复制中英文文本→Windows 原生剪贴板；Windows 复制→手机原生剪贴板；文本和送达 ACK 一致。
5. `adb -s emulator-5582 emu sms send ...` 产生系统新短信，真实 `OtpSmsReceiver` 接收；只提取数字码，写手机并到达 Windows 原生剪贴板。随后关闭 OTP，再发另一码不覆盖；关闭共享，再复制 Windows 文本不覆盖手机。实际应用仪器 **OK (1 test)**，脚本退出码 **0**。
6. 阶段依次 `paired → clipboard_independent → await_pc → await_sms → await_disabled_sms → await_disabled_pc → passed`。日志 `instrumentation.txt`、结果 `result.json`、摘要 `receipt-ticket70.json` 在 artifacts/shared-clipboard。

这是本地 EXE + Android 模拟器、ADB reverse 的真实 loopback TLS 验证；**不算实体 Wi-Fi/USB/蓝牙或真实运营商短信通过**。

## 实际界面检查与技能应用

- 手机浅/深色、竖屏设置实际截图已查看；横屏滚动能到达短信开关，“完成”保持固定。共享关闭时短信开关禁用。图 `android-settings-{light,dark,landscape,landscape-scroll}.png`；UI源码未在 #64 后改变，复用其实际预览。
- #70 实际 Windows WebView 宽屏和 360×700 CSS viewport 已查看，复选框/文字同行、说明换行、没有该设置的横向挤压。图 `windows-{wide,narrow}.png`。360 是 WebView 压力预览，原生主窗最小宽度仍720；不宣称真实高 DPI/读屏已验收。
- 实际读取 `C:/Users/jacky/.agents/skills/avoid-ai-design/SKILL.md`、`C:/Users/jacky/.codex/skills/ios-hig-design/SKILL.md`：复用原字体、颜色与层级，设置放在现有聊天设置中，使用 Compose 原生 Switch、滚动对话框和语义标签，不增加装饰性卡片。
- 实际读取 `D:/Code/codex/codex-study/awesome-design-md/.agents/skills/transitions-dev/SKILL.md` 及 toggle/accordion 参考：桌面44px操作行，可访问展开状态、200ms展开、reduced-motion；固定18px复选框，不继承窄屏 input 的100% flex-basis。截图在动画结束后采集；连续运动、物理输入/DPI留真机验收。
- 实际读取 `C:/Users/jacky/.codex/skills/activitykit/SKILL.md` 与 activitykit-patterns：共享状态仅显示结果，不显示验证码；10秒ACK过期显示重新复制，关闭/断连清理并更新终态。应用适用呈现原则，不接入 Apple API；本轮不修改设备卡片、悬浮小球或胶囊布局。

## 解耦与权限复查

交付前依 decoupling-check 核对最终差异：Kotlin core 不导入 app/Android/UI；ClipboardPort 和 Rust Access 隔离系统 API；native_clipboard 不拥有会话或 UI；会话认证后才附加/分派此业务；UI只读状态、发送命令，快照不含正文。复用现有 Chat 文本与 Transfer ID 验证函数属于显式纯校验依赖，不依赖其业务状态。Windows 原生写入期间持有认证锁，撤权失败进入故障状态；系统监听/定时器由应用生命周期拥有。短信入口仅受保护新送达事件和 RECEIVE_SMS，不查询收件箱、不接入通知监听。

## 修复与不计入最终通过的记录

- #58 仅自动回归，后续修复前清理释放；#59 未执行。#60 自动/构建通过，但有窗口 A 的敏感标记失败，EXE又遇内存/磁盘不足；整轮失败，不能当作原生成功。
- #63 等待期间误启动过本轮进程，发现后立即停止自有进程和 B；所有这些输出排除。`queue-incident.json` 留存；之后仅在 active/ready=true/退出0后执行。
- #64 双向原生文本通过，但 SMSC 发送时间比本地接收时间晚约1小时，被错误时间过滤拒绝。保留 `sms-time-ticket64.json`、`instrumentation-ticket64.txt`；修复为受保护的新送达事件定义“新收到”，不以运营商发送时间判断接收时间。
- #67 功能全部通过，360px预览发现通用 input flex-basis 挤压复选框；修复后 #70 完整原生复验及视觉通过。历史图/日志保留 `ticket67-*`。
- #70 最终所有计划测试通过；脚本关闭自有 EXE/reverse，删除临时 QR/手机报告；调用方关闭自有 B，确认无本轮 EXE/B进程后 passed 释放。没有关闭借用 A，没有重启 ADB。

## 第二阶段与限制

状态：**待用户集中真机测试**，条目及实现版本以 [唯一清单](Real_Device_Pending.md) 为准。真实蓝牙/网络、手机后台/锁屏/OEM存活、真实短信权限/过滤、Windows history/cloud标记支持、物理复制粘贴/读屏/DPI待验证。Android 10+ 前台/默认输入法才可读系统剪贴板，普通 LinkOS 后台复制需返回应用或显式分享；见 [Android官方限制](https://developer.android.com/about/versions/10/privacy/changes#clipboard-data)。RECEIVE_SMS 的安装器限制及36.1敏感短信权限边界见 [官方权限参考](https://developer.android.com/reference/android/Manifest.permission)。验证码是否有效由签发方判断，LinkOS不读取历史，也不保证系统拦截的短信可被接收。

## main 合入记录

2026-09-29 09:38:22 UTC，owner shared-clipboard-20260929、FIFO #72 active/ready=true/退出0；重查两个工作区干净、无LinkOS进程占用，候选包含最新main。于主线checkout执行 `git merge --ff-only 0e611d1f8c8c77bf81422acd53869bcf36265096`，main从 `ad5f8fb7746c7009f16692dd8ebb5daadf5c4df5` 精确快进至该候选；核对HEAD一致、工作区干净，Git操作结束，passed释放。独立回执 `artifacts/shared-clipboard/merge-ticket72.json` 在设计工作区保留。#74仅允许在main补记HANDOFF/RUNBOOK/本文，静态核对并本地提交；运行源码/产物未变，复用#70/#67证据。RD-033/034仍待真机；未推送，未替换用户已安装客户端。
