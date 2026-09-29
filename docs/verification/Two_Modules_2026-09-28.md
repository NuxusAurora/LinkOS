# 聊天 / 连接两个模块验证

## 候选与范围

- 用户要求合并互传/聊天及附近/连接；两端只保留聊天与连接。功能设计、资源归属及维护入口见 [计划](../plans/Two_Modules.md) 和 [维护指导](../../.agents/skills/linkos-feature-maintenance/references/modules.md)。没有修改协议、信任、系统传输适配或业务状态机。
- 基线 main/HEAD `9df91cf2c353eae50afa899302bd413f61ca1a70`，分支 `codex/two-modules`，工作区 `C:/Users/jacky/.codex/worktrees/two-modules/New project 7`。取号时实现尚未提交，票据 HEAD 不是被测源码的完整版本；忽略目录 `artifacts/two-modules/source*.json` 保存实际文件摘要，`source.diff` 保存工作树差异。
- #19 源码集合 SHA-256 `4997aafc74e138e5b1e235241fef8924b37914b1dc5cd9ac8674ccb8bde1c340`。#21 仅导航测试辅助查询改为递归遍历无障碍节点，集合 `a6eaeae5ce2c2d83605262d0a571b38d79bb2a212d0faee504e982251f7c8e14`；Android 主程序、core、Windows、协议内容与 #19 一致。

## 静态与构建

- 所有输出在所属 worktree；依赖工具链复用主 checkout 的便携 Java21/Gradle/Cargo 缓存，Android SDK 使用官方安装。忽略目录 `artifacts/two-modules/build.ps1` 设置 JAVA_HOME/GRADLE_USER_HOME/CARGO_HOME/RUSTUP_HOME 与本工作区 CARGO_TARGET_DIR。
- WindowsCompile：`npm run build`（tsc/Vite）与 `cargo check --tests` 成功；最终 WindowsCheck 重建成功。`npm run tauri -- build --no-bundle` release EXE 构建成功。
- AndroidCompile：初次移除旧 TransferScreen 时误删共享 DeviceGlyph 所需 Canvas/Stroke 导入，编译明确失败；恢复导入后重新构建成功。不是功能验收证据。
- #19 AndroidCheck：`:core:test :app:assembleDebug :app:lintDebug` 成功；lint 0 errors / 22 warnings / 2 hints。`:app:assembleDebug :app:assembleDebugAndroidTest` 成功。

## 第一阶段结果

环境为官方 AVD `LinkOS_API36` / `emulator-5580`，Android16/API36 AOSP x86_64；Windows 为本机 WebView2/Tauri release 与 Codex 内置浏览器预览，不是手机真机。

- #19 WindowsCheck：`npm test` 2 passed；Rust 16 passed、2 ignored（手工 Android bridge/transfer host）。Android core XML 汇总 36 tests、0 failures、0 errors。实际命令/输出见 `windows-check.log`、`android-check.log`、`windows-build.log`。
- #19 浏览器预览端口1482：两个导航入口、聊天→连接设备跳转、附近广播/文件记录折叠面板实际展开、切页保留 `module draft 123`、折叠语义属性核对通过。1280 默认及520窄宽截图已查看；窄宽 DOM document/client 宽度505/505，无横向溢出，两导航可见。错误日志为空。证据 `windows-preview.png`、`windows-narrow.png`。
- #19 本工作区 release EXE：主窗实际显示两个导航、统一聊天输入/＋入口、文件记录展开入口，点击连接设备后显示绑定、双通道及附近广播入口；原生截图实际核对。未开启真实通道或连接正式设备。
- #19 模拟器两 APK 安装 Success；ModuleNavigationDeviceTest 两用例均在启动后未找到“消息输入”，手工显式 am start 后实际聊天 UI 正常。logcat 显示 Activity 启动成功，旧文字搜索未返回 Compose 描述节点；修正测试遍历后重新取号，失败不会记成通过。
- #19 全部构建/测试结束，自己的 release EXE、Vite1482和测试浏览器标签已关闭，端口无监听；未修改模拟器主题/旋转，清理后以 failed 释放。
- #21 测试 APK 构建成功；递归查询找到输入描述，聊天 intent 用例通过，草稿用例因为描述包装节点没有 ACTION_SET_TEXT 失败。实际 XML 包含同坐标的独立 EditText；测试改为操作唯一 editable 节点，未修改业务。清理后 failed 释放。
- #22 两用例 OK(2 tests)，浅色聊天/连接/设置、深色聊天实际截图核对；后台偏好临时关闭以检查底层页面，原偏好随后恢复。可见 AOSP LatinIME 下发现窗口平移导致标题出屏，截图 `android-ime-final22.png`，该轮 failed 释放。键盘未显示的早期截图不算 IME 通过；测试草稿、主题、硬键盘显示设置及临时 XML 清理/恢复。
- 修复为 MainActivity 显式 adjustResize、根统一 IME 留白，输入时收起两导航/说明，保留标题、设置和输入动作。#23 集合 SHA-256 `9a6b94c5914d2e121349fcb8aec1295e82f26c354eb26b5715b416972fb324f2`，结束摘要一致；AndroidCheck/core36/lint0与两 APK 构建成功，安装 Success、导航 OK(2 tests)。实际浅色竖屏及横屏可见 LatinIME下标题/设置/输入可访问；旋转保留 `module_visual_123`，收键盘恢复导航；深色连接页可滚动到完整附近区域，重扫/蓝牙设置可见。截图 `android-ime-visible23.png`、`android-landscape-keyboard23.png`、`android-dark-nearby-full23.png` 已查看。横屏输入时消息区高度很小，列表通过自身滚动呈现，不将此扩展为其他 IME/字体通过。
- #23 清理后 passed 并释放：Gradle/仪器完成，无主机/预览；测试草稿清空，夜间模式no、旋转1/0、show_ime_with_hard_keyboard=0、后台偏好true恢复，自动接收偏好未改；自己的临时 XML已删除、reverse为空，专用 AVD正常保留。
- #23 APK SHA-256 `2432a1fddc8f1c61838bdd9015b726e836699e4de68ce2531909d42ca8bf5235`；测试 APK `c0c46f6d7b0d8422314933a2ddced2c30d8c59ae4873cab06c91a49149b7c668`；Windows EXE `5fcc77b2e6692dbec2b1624ce1448e48f81eae906d5398c91c8b4c959436b712`。路径为本工作区 android/app/build/outputs/apk/debug、apk/androidTest/debug 与 windows/src-tauri/target/release；忽略原始证据不提交。
- 测试期间 main 已前进到 `b0ea690`（包含手机胶囊及 Windows 单实例）；现有未提交 UI 改动与主线指导重叠，先完成稳定候选第一阶段并提交，再在设计分支同步 main、重新取号做最终集成复验。旧票不证明合并树已通过。

## 解耦复查与设计应用

- 导航只组合已有 Controller 快照/命令；发现仍不可信，core/系统适配无 UI 依赖。Android discoveryItems 使用连接页单一 LazyColumn，无嵌套滚动宿主；各页 SaveableStateHolder 保存草稿和地址。Windows 页面保持挂载，聊天为唯一主窗发送目标；transfer.ts 保留收件策略/记录与全局确认/进度，不再维护另一套选择目标。
- 实际读取 ios-hig-design/avoid-ai-design 的层级、语义颜色、系统字体、触区和焦点规则；widgetkit 的尺寸分工应用于设备信息，activitykit 的紧凑/展开与单一实时状态用于保留的全局传输状态。Windows 按 transitions-dev accordion 使用250ms语义时长、aria-expanded、inert、aria-hidden及减少动画；没有引入 Apple API 或改变技术栈。

## 第二阶段与限制

真实 BLE/RFCOMM、相机扫码、消息/文件送达与哈希、文件选择器/收件打开、权限与厂商后台组合、大字体/读屏/更多 IME 未在本轮真机验证。空态预览和构建不证明这些功能通过。第一阶段完成并提交后，在唯一 [真机待测清单](Real_Device_Pending.md) 登记新版本与正常/异常步骤；不重复维护另一份待测矩阵。

## 历史：#24 同步 main 的中断候选

- 实现 `affa4cc`、真机登记 `f796b72` 已提交。随后 merge --no-commit --no-ff main `b0ea690aa2c90eaccd5d28d1b1b8ab5e8639de23`，保留两端历史及新的胶囊/单实例源码。HANDOFF内容冲突保留双方完整小节；自动合并的维护索引/聊天指导/RUNBOOK/唯一真机清单已逐项核对。输入时额外隐藏空态提示，避免横屏狭小消息区出现半行说明。
- #24 被测合并工作树集合 SHA-256 `bc1a8ec5aa842ca1766920e42e775d723ff742d0c81e834b10c17752a2e2b2e7`，HEAD仍为 `f796b72`，尚未提交合并。WindowsCheck：前端2/Rust19 passed、2手工host ignored；tsc/Vite及release构建成功。AndroidCheck/core36及debug APK/lint成功。
- Computer Use读取窗口时收到“Computer Use was stopped by the user with the physical Escape key.”，本轮立即停止后续界面控制；只收尾已有构建。最终测试APK、模拟器15项仪器与原生客户端冒烟未执行，不借用#23证明新合并树通过。
- 已启动构建/测试全部exit0，未启动本轮原生EXE/预览或设备操作，AVD设置未改；#24以interrupted清理释放。该轮不作为最终通过证据；后续 #27 的最新主线同步与复验见下节。

## 最新 main 集成复验：#27 通过

- main 已新增附件菜单到 `e7a8133b5424d0c8fa46cf516c409d98bf5d7e44`。保存完整旧合并树的补丁及自己的四个文件后，撤销尚未提交的 #24 合并，再 `merge --no-commit --no-ff main`。HANDOFF 保留双方记录；MainActivity 保留两模块默认聊天/SaveableStateHolder，并融合 pickImage/pickFile 的一次性 intent 消费，聊天 intent 使用新索引0。保留键盘输入时隐藏空态的细化。
- 合并实现提交 `fe35c6ae2dec0793714a3257d3c3ac798f1a06ef`；被测源码集合 SHA-256 `2f0268169b145a9c06d9e38299145e8850a1e7179c03e203740221c7a68f085e`，测试前后完全一致。票据 HEAD `f796b72` 仅为取号时基线，实际待提交合并树的源码/补丁保存在本 worktree 的 `artifacts/two-modules/source.json`、`merge-e7-staged.patch`；源码与提交相同。
- FIFO #27 第一阶段，目标仍为官方 API36/Android16 AOSP x86_64 `LinkOS_API36` / `emulator-5580`。AndroidCheck `:core:test :app:assembleDebug :app:lintDebug` 与 AndroidTestBuild 成功；core XML 36 tests、0 failures/errors，core源码未变、Gradle有效缓存复用；lint 0 errors / 22 warnings / 2 hints。两APK显式安装 Success；ModuleNavigationDeviceTest 2、IslandGeometryDeviceTest 11、IslandBorderDeviceTest 2，实际 `OK (15 tests)`，日志 `android-integration27.log`。
- 实际浅色竖屏/横屏可见 AOSP LatinIME：聊天标题/设置与输入动作均可访问，输入时没有半行空态；旋转保留 `module27_draft`。证据 `android-ime-visible27.png`、`android-landscape-keyboard27.png`；初次键盘尚未绘制的 `android-ime27.png` 不作为可见IME证据。横屏消息区依然很小，其他字体/输入法留第二阶段。
- 实际胶囊展开＋显示图片/文件，点击图片打开系统照片选择器，取消后回到统一聊天并保留草稿；从连接页发出真实文件 intent 打开 DocumentsUI，取消也回聊天并保留草稿。截图/XML `android-island-menu27`、`android-photo-picker27`、`android-photo-cancel27`、`android-file-picker27`、`android-file-cancel27`；这只验证入口和取消，没有选中文件或执行真实发送。
- Windows全部源码/协议/core/scripts与 #24 被测摘要逐文件一致，因此复用前端2/Rust19 passed（2手工host ignored）及 release 构建，不重复运行未受影响回归。#27 在本 worktree 的 release EXE 实际查看两个导航、聊天统一输入/＋/收件折叠入口，点击连接设备显示绑定/双通道及附近广播入口；已查看原生截图，不开启真实通道。
- #27 正常清理后 passed 释放：自己的EXE、Gradle、仪器及ADB客户端停止；测试草稿通过仅重启专用模拟器应用清空，临时 XML与12个边线测试夹具已提取到本worktree并从设备清理。按本轮实际基线恢复旋转0/0、硬键盘显示0、夜间no，后台true未改；自动接收未改，reverse为空；专用 AVD 正常保留、真实手机与其用户连接未操作。前序 #26 实际任务已中断且idle、安装/仪器/EXE未启动；核对无相关进程后仅按中断恢复规则关闭遗留活动票，保留其真机连接，不记真机通过。
- 最终 APK SHA-256 `729f8cd27c9a5185325a6c26e1668c3931267944c4ac49e5b2b5b4568c4be388`；测试APK `a3a598cb26fe164e979fc91fcf68f74e2109547f3a4f26dfb3c38227216e4343`；Windows EXE `bd03e07ec6a18cb9b7ad11b859130f4a794f983cdbe8c3d05ead9629b6993edd`。产物路径为本 worktree 的 `android/app/build/outputs/apk/debug/app-debug.apk`、`apk/androidTest/debug/app-debug-androidTest.apk` 与 `windows/src-tauri/target/release/linkos.exe`；摘要原件 `products27.json`。
- main 已独立为附件菜单登记 RD-027；本任务原未合入分支的同号条目调整为唯一 RD-028，保留两项内容。真实在线/硬件/权限/OEM/显示输入场景继续待用户集中真机测试；最终版本已登记唯一清单，不把 #27 扩展为真机通过。

## 本地 main 合入记录

#27释放后立即提交集成实现fe35c6a，再提交最终真机版本/证据6c68db243751955dada86d0963ad0e6d32d482be。核对main仍为e7a8133、checkout干净、队列为空、没有本checkout应用或测试进程，候选包含main；在原main checkout执行 `git merge --ff-only codex/two-modules` 成功，main与设计分支同指6c68db2，两工作区干净。此后只补本文及HANDOFF合入记录并同步main，运行源码/产物保持#27的摘要，不需要重复业务测试，不推送。实现与原始证据仍保留在设计worktree。
