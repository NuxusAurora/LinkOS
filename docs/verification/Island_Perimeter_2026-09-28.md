# 手机灵动岛四边与单实例验收（2026-09-28）

## 候选与环境

- 独立 worktree：`C:/Users/jacky/.codex/worktrees/island-perimeter-lock/New project 7`；分支 `codex/island-perimeter-lock`，main 基线 `9df91cf2c353eae50afa899302bd413f61ca1a70`。第一阶段通过后实现提交 `1550adeb43edbf495d646a44faeb1728fc1a07b9`，随后在唯一 [真机清单](Real_Device_Pending.md) 登记 RD-006/007/008/009/014/024 的新版本及新增 RD-025/026。
- Android Emulator 37.1.11，官方 `LinkOS_API36` / `emulator-5580`，Android 16/API36 AOSP x86_64、1080×2400、420dpi；全部 ADB 显式指定该模拟器。Windows 11 本机、JDK21、Gradle8.13、仓库配置 Rust/Node 工具链。构建/cache/产物在本 worktree 隔离，不覆盖 main 产物。
- 当前 Android/protocol/Rust 源码逐文件 SHA-256 清单 `artifacts/island-perimeter/tested-source-sha256.txt`，清单自身 SHA-256：`ad56217ec4e205f97fe72e6392d75a382717a47989fd05ff860d13cccb5c9059`；#20 结束前再次比对无差异。协议/core 与单实例源码未在后续 UI 修正中变化。
- APK：`android/app/build/outputs/apk/debug/app-debug.apk`，SHA-256 `f0fb715a01f2104ebe69ae5e2edf028d610c5ed58363ba460c8d8ab8816aa3aa`；测试 APK：`android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`，SHA-256 `a0a8d2b9d87974b9d0085839039fc4d2b62b4670cec99496afe3a46f7f3b529c`。
- 正式 EXE：`windows/src-tauri/target/release/linkos.exe`，SHA-256 `d163b7d4f2418e6123b7038b3e6eb666914c818a0925228e45cc36a09d03e893`；后续 Android 修正没有改变 Windows 源码，复用 #17/#18 证据。

## 静态与构建、自动回归

- FIFO #17：`scripts/dev.ps1 android-check`，core 36 项通过、APK 构建/lint 通过；lint 无错误。`windows-check` 前端 2 项、Rust 19 项通过、2 项忽略；单实例测试覆盖重复句柄、释放与实际子进程争用。Windows debug 构建通过。日志在 `artifacts/island-perimeter`。
- #18：正式 `windows-build` 完成，实际 release EXE 关闭主窗后首实例仍存活；第二实例退出0、未创建第二服务；结束本轮拥有的首进程后第三次启动成功。记录 `windows-release-runtime.txt`：first=34356、second=28652、restart=23756。debug 的对应检查同样通过。所有本轮 EXE 已结束，未终止用户进程。
- #20（04:27:21–04:34:48 UTC）：按资格串行 `android-check` 42s、`android-test-build` 15s 完成；复用未变更 core 回归；最终 lint XML 为0 errors/22 warnings/2 hints，最终 APK/test APK 均安装 Success；`adb -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`，OK(13 tests)。11 个几何/双窗/实际竖排字形断言，2 个边框时钟与 Bitmap 渲染测试；日志 `android-check-20.log`、`android-test-build-20.log`、`instrumentation-20.log`。这些证据不等于真实射频连接通过。

## 第一阶段实际界面与行为

- `ui20-default/expanded/top/right/bottom/left-bottom/landscape-expanded` 截图已查看：默认左边，厚44dp、文本自适应64–128dp；四个“等待连接”字完整竖排，顶部/底部横排。拖动依次跨四边，横竖屏重算且正文向内；展开四动作“＋ / 发送 / 收起 / 隐藏”完整，无原空历史占位及底部大块留白。
- `ui20-ime-repeat` 核对真实软键盘已显示（InputMethod 的 mIsInputViewShown=true），底部胶囊/正文随 IME 上移，四按钮完整位于键盘上方。最初 `ui20-ime` 捕获在硬键盘设置变化尚未稳定时，不作为键盘避让证据。
- 专用草稿 `LinkOS_Q20_DRAFT` 收起/再展开保留；展开中双击胶囊打开聊天页；dumpsys 的实际 MainActivity 历史记录仅1条，singleTask 复用。脚本最初用单空格匹配 Hist 导致断言失败，修正匹配多个空格后核对，仅为证据解析错误。`ui20-doubletap` / `activity-single-task-20.txt` 留存。
- “＋”打开系统文件选择器，取消返回；隐藏移除两浮窗、服务保留，HOME/返回主界面仍隐藏；通知“显示胶囊”恢复原位置与 `LinkOS_Q20_HIDE` 草稿。`ui20-file-picker/picker-cancel/hidden/notification-restored/hide-draft-restored/final` 留存。专用草稿已清空，没有用未连接状态声称消息或文件送达通过。
- 边线12个横/竖实际 Drawable Bitmap 已逐图查看，保存在 `border-frames-20`：未连接单短线带渐淡尾、连接中加速、成功轨迹增长、闭合、淡出、结束。时钟断言覆盖3600ms/950ms、切换头部连续、保留轨迹/完成一圈、150ms停留/1800ms淡出及同状态不重播。它是明确的渲染测试输入，未向 Runtime/发现列表注入假在线设备；真实握手与重连的动画衔接待第二阶段。

## 清理、解耦与限制

- 实现 `1550ade`、真机清单登记 `7f8bfaf`；清理后核对最新main为基线且干净、包含祖先关系，以 `git merge --ff-only codex/island-perimeter-lock` 合入至 `7f8bfaf`，main/设计分支指针一致。随后仅补合入记录，无业务源码变化，不推送。
- #17 为视觉精简而 interrupted；#18 因实际四字状态截断 failed，清理释放后修正像素向上取整与实际字形回归。#20 排队时曾误启动本地构建，立即终止本轮进程树、无 ADB 操作；该输出弃用，资格取得后重新串行构建验收。资格错误不算测试通过证据。
- #20：恢复原 rotation（auto=1/user=0）与硬键盘 IME（0）；专用草稿/设备临时 XML/边框图清理、应用 force-stop，本轮 Gradle/Kotlin/EXE 测试进程结束；reverse/crash buffer 空，原 AVD 保留运行。清理后 #20 passed 并释放。
- 实际应用 widgetkit 的紧凑摘要/正文分工、自适应尺寸与44dp动作；activitykit 的单一状态轨迹、连续切换、闭合后淡出及取消；ios-hig-design/avoid-ai-design 的小字号、收紧空白、既有纯黑/白/蓝层级。全部落实到 Android View/既有 Compose，不添加 Apple API。
- 依赖复查：纯几何与动效时钟不读取 Runtime/信任/协议；WindowManager 独占双窗/显示/IME资源；Service 拥有草稿与动作。Win32 锁在 UI/广播/身份初始化前获取，独立于业务、无磁盘锁文件。未改变权限、认证、传输或协议契约。
- 第二阶段待用户集中真机测试：真实连接/失败/快速重连、厂商后台、权限拒绝/撤回、关闭动画、不同字体/读屏、多指/折叠及物理显示输入矩阵。旧 #14/#15 真机结果属于历史48×190dp版本，不能替代本轮。Windows 本机同登录会话单实例实际通过；多用户会话各自可运行，重复启动此版不主动唤起已隐藏主窗，使用托盘打开。
