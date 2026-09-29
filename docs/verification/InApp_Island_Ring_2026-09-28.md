# 应用内灵动岛蓝圈验证（2026-09-28）

## 版本与范围

- 用户要求在 LinkOS 内也有蓝圈。无文件任务时，顶部黑色胶囊显示真实等待/连接中/已连接状态；点击打开连接页。传输时保留详情、百分比、取消入口并使用同一拖尾；完成闭合淡出，失败/拒绝/取消清除装饰。
- 设计工作区 `C:/Users/jacky/.codex/worktrees/island-in-app-ring/New project 7`，分支 `codex/island-in-app-ring`，main 基线 `dd98a9503cfc42ffe5c4e016d6629793347ca6a3`。第一阶段通过、清理并释放后立即提交实现 `7d9359c`。
- 随后保留双方历史合并 main `3e07561583fc3b6a409404dab177ff78946ea743`，合并提交 `50f14806ceb58937caae6832693b6ca44f8d673f`。主线只新增测试多实例设计文档/指导，尚未实施；合并前后 Android/protocol 源码集合相同，按纯文档规则复用本轮证据，不重复业务测试。现行共享 FIFO 不变。
- 75 个 Android/protocol 源文件逐文件 SHA-256 后，以按路径排序的 JSON 再聚合：`7cb1ddeb2f5914036a346270ad111271f31e06dae4e7ac005148a2609f3d83ca`。忽略目录中的 `receipt.py`、`source-next-before.json`、`source34-after.json`、`source-merged.json` 保留摘要算法与明细，测试期间和合并后均一致。

## 第一阶段

共享 FIFO #34，owner `island-in-app-ring-01a0ebb9`：2026-09-29 UTC 06:31:30 取得 active/ready=true，06:37:15 清理后 passed 释放。官方 `LinkOS_API36` / `emulator-5580`，Android16/API36 AOSP x86_64，Emulator37.1.11，1080×2400/420dpi。使用本设计工作区独立 Gradle 输出，复用主项目 JDK21/Gradle 缓存；所有 ADB 命令明确 `-s emulator-5580`，没有操作真实手机。

实际构建命令（在 `android/`，设置现有 JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME）：

```powershell
rtk proxy .\gradlew.bat :core:test :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest --console=plain --no-daemon '-Pkotlin.compiler.execution.strategy=in-process'
```

`artifacts/island-in-app-ring/build34.log`：BUILD SUCCESSFUL，39s，85 tasks；core 36 tests、0 failures/errors/skipped；lint 0 errors、12 warnings、2 hints。未改 Windows 或协议，未重复 Windows 构建/联调。

安装所属工作区 debug/test APK，均 Success；显式 `am start -W` 确认页面启动后完整回归：

```powershell
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 install -r android/app/build/outputs/apk/debug/app-debug.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 install -r -t android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 shell am start -W -n dev.linkos.app/.MainActivity --ez chat true
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.ui.InAppIslandDeviceTest,dev.linkos.app.ui.ModuleNavigationDeviceTest,dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

`instrumentation34-ready.log`：OK (17 tests)，10.369s；应用内2、模块导航2、几何11、边线2。新增测试从真实未连接 Runtime 启动，核对前台蓝色像素及250ms位移、点击可点击祖先进入扫码绑定；没有注入在线设备。780×440 View 直接渲染只验证展开尺寸/终态清除，既有边线 Bitmap 只证明视觉算法，不证明真实连接或传输。

产物位于上述设计工作区：

| 产物 | SHA-256 |
| --- | --- |
| `android/app/build/outputs/apk/debug/app-debug.apk` | `3b81f7ef53fe677e2604e42e71b596c7b6f104e9aaa7705439ebb29c56ef1149` |
| `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | `9b08891aeb79881ea5b0a25ea9a9ff90babab8774d2906cbc8cc1a4db285cec4` |

## 实际视觉与限制

截图/日志在工作区忽略目录 `artifacts/island-in-app-ring/`，不提交 APK、缓存或测试输出。#30/#32 与 #34 的应用 APK 摘要相同，修订仅测试驱动，故复用同源实际截图：

- `foreground-light.png`、`no-overlay-background-off.png` 已逐图查看：应用顶部蓝色拖尾存在；关闭后台开关并拒绝悬浮权限后，顶部仍可见，侧边胶囊消失。结束已恢复原后台true与悬浮allow。
- `foreground-dark-keyboard.png`、`foreground-landscape.png` 已查看：深色背景/横屏胶囊边线、文字及最大520dp宽度正常。横屏低高度下聊天空态正文部分裁切，是观察限制，未扩展修改页面。
- `keyboard32.png` 及 IME 状态证明输入法已请求显示（mInputShown=true/mImeWindowVis=3），顶部蓝圈仍可见；实际截图未完整呈现键盘按键，因此不声称完整 IME 视觉通过，不借用历史版本结果。更多 IME/大字体/读屏留真机验收。
- #34 实际启动→HOME→返回，`foreground-resumed34.png` 已查看，蓝色拖尾恢复；17项自动回归也验证前台运动。没有真实握手/在线设备/文件任务，业务转态与展开交互仍在第二阶段。

## 排错与清理历史

- 开始时历史 #28 属于已中断的桌面启动诊断。只读线程/进程证据确认其测试与命令已结束，保留常驻 AVD，按原 owner interrupted 关闭遗留资格；未执行其未完成的 GPU 重启。
- #29 因 PowerShell 未把 Gradle `-P` 属性作为完整参数传入而构建失败；没有安装/仪器，进程结束后 failed 释放。修订隔离辅助脚本为完整引号。
- #30 构建/core/lint通过，17项16通过；新测试假设 native stateDescription 可直接读到，实际节点为null，失败。可见文本、蓝色运动截图正常；清理释放后改测真实可见状态文本。
- #32 等待时误启动一次自己的构建，立即只终止本轮33152及其8924/33528子进程，未动前序任务。该输出不作验收证据。随后实际取得 #32 资格再构建，17项16通过；直接点击描述子节点失败，XML证明可点击祖先存在，实际点击胶囊进入连接页正常。清理释放后测试改走可点击祖先。
- #34 首次完整仪器17项16通过，前台测试在5秒内未读到岛节点；源码Unicode和实际页面均正常，crash为空。显式 `am start -W` 后2项诊断通过，再完整重跑17项全部通过。保留 `instrumentation34.log`、`diagnostic34.log`、`instrumentation34-ready.log`；本证据的启动条件是先确认Activity就绪，首次冷启读树时序仍是测试驱动限制，不抹去失败历史。
- #34 完成后删除本轮12个边线夹具与XML、卸载test包、停止本轮app进程；无reverse/crash。后台true、悬浮allow、夜间no、旋转自动1/用户0、硬键盘显示0恢复；专用草稿为空，原信任/数据未清除。本轮无daemon构建和instrument进程已结束，无自身测试服务/端口；常驻官方 AVD保留。一次只读进程查询引号错误产生诊断输出，随后正确过滤查询确认无本worktree Java/ADB/Node残留，错误查询已结束。

## 依赖边界与技能落实

变更仅在 MainActivity/UI/native Drawable；界面读 PairingState/TransferState，装饰层独占帧动画/可见/释放，纯 IslandBorderMotion 复用。没有修改core、协议、系统连接适配器或信任策略，没有UI反向依赖；Native View不接管输入/读屏。静态diff/源码边界核对及构建通过，暂存diff whitespace检查通过。

实际读取并应用 `avoid-ai-design`（既有黑白蓝局部调整）、`ios-hig-design`（安全区、至少48dp触区、文字状态）、`widgetkit`（紧凑状态/展开详情、实际bounds和尺寸适配）、`activitykit`（同一状态源、连续轨迹/终态清理、减少动画与可见生命周期）。对应 SKILL.md 来源分别为 `C:/Users/jacky/.agents/skills/avoid-ai-design/` 及 `C:/Users/jacky/.codex/skills/{ios-hig-design,widgetkit,activitykit}/`。仅落实Compose适用原则，没有加入Apple API。维护索引、island/chat/files指导、计划、RUNBOOK已覆盖本轮入口、约束、更新与验证。

第二阶段 [RD-029](Real_Device_Pending.md) 待用户集中真机测试，覆盖真实连接/传输、失败/重连、减少动画、字体/IME/读屏及厂商前后台。第一阶段不代替真机成功。

## main 合入条件

2026-09-29 后续合入：用户确认 EXE 已停止，重新查询无 linkos.exe；main/设计工作区干净，队列无 active/waiting，#34 finished/passed。main 仍为 `3e07561` 且是候选祖先，执行 `git merge --ff-only codex/island-in-app-ring` 成功，main 精确指向 `8cfb9ec1802f3ba2d38962cf78cad5ca1bde2f54`。`git diff 7d9359c codex/island-in-app-ring -- android windows protocol scripts` 为空，复用上述源码摘要及第一阶段证据；候选 diff whitespace 检查通过。随后只追加合入文档，不修改运行源码，不重跑构建/设备测试。RD-029 仍待用户集中真机测试，未推送。以下保留原交付时的阻塞历史。

交付前 main 仍为 `3e07561`，设计分支已包含该提交；main checkout无未提交工作。只读进程查询发现 PID25172 正在运行 `C:/Users/jacky/Documents/ChatGPT/New project 7/windows/src-tauri/target/release/linkos.exe`，非本轮启动，归属未确定。依根目录AGENTS“main checkout…仍被测试/运行占用时，保留设计分支并报告条件”，暂未快进main，没有结束该进程。实现/验证/真机登记均保留在设计分支；客户端自然退出后应重新核对main及占用，若main前进则按合入指导同步和必要复验，再只快进已验证候选。没有推送。
