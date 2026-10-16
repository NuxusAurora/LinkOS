# 灵动胶囊单击剪贴板 · 第一阶段

## 版本与范围

- 用户授权“先按这个执行试一下”：外部应用复制后轻点胶囊，一次获得真实窗口焦点、读取并发送后释放，不打开主 Activity。复制后自动触发未实现：普通无焦点应用无法收到该复制的剪贴板变化回调，不能把可见悬浮服务当成读取权限。见 [Android 10+ 限制](https://developer.android.com/about/versions/10/privacy/changes#clipboard-data) 与 [Android 12 ClipboardService 的回调权限过滤](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/android12-release/services/core/java/com/android/server/clipboard/ClipboardService.java)。
- 工作区 `C:/Users/jacky/.codex/worktrees/island-clipboard/LinkOS`，分支 `codex/island-clipboard`，基线 main `5d04a0faa0fcfe9387a56b443f0dd15d9fbb727d`；实现提交 `2cc9162aed2b8c8ac8e6df5ca28cc3abfc2e3a43`。协议、core 和 Windows 运行源码未修改。
- 最终测试前未提交的 android/windows/protocol/scripts 文件集合，逐路径原始 SHA-256 后以 `路径+NUL+摘要+LF` 聚合：`2b03c426e3dcf2d0a6d9ca2e39199d229c43c50d2fc15f27f045ea389d57212b`，完整清单在 ignored `artifacts/island-clipboard/run-90/source.json`。取号后及提交前检查一致；#87 到 #90 只修测试夹具，生产源码未变。

## 环境与命令

- FIFO schema1 全局独占，owner `island-clipboard-20260929`，最终票 #90；失败票 #87/#88/#89 均先清理释放再修复、重新取号。共享数据库在 Git common-dir。
- Windows 本机，JDK21.0.12.1、Gradle8.13、Node24.18、Python3.14.6；二维码测试库 Pillow/zxing-cpp 位于本 worktree ignored `.tools/qr-libs`。生产应用未新增依赖。
- 官方 AOSP Android16/API36，headless `LinkOS_API36_B` / `emulator-5582`，`-no-window -no-snapshot-load -no-snapshot-save`，避免 Qt 宿主剪贴板桥。原 A5580 和用户普通 EXE 未停止；全程显式指定 B。B 的 overlay 默认值测试前为 default，测试时 allow、结束恢复 default。
- Windows 测试仅启动显式 lane-b 隔离实例，实际 EXE 生成 QR，经应用真实身份/固定证书 TLS 认证；ADB reverse 连接 loopback，不代表物理 USB/Wi-Fi 或蓝牙验收。EXE 与 #77 的 Windows 完全同源且摘要一致，复用原产物。

```powershell
rtk proxy powershell -NoProfile -File scripts/dev.ps1 android-check
rtk proxy powershell -NoProfile -File scripts/dev.ps1 android-test-build
rtk proxy powershell -NoProfile -Command '& "C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe" -s emulator-5582 shell am instrument -w -r -e class "dev.linkos.app.clipboard.ClipboardDeviceTest,dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest" dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner'
rtk proxy node scripts/clipboard-device-test.mjs --ticket 90 --owner island-clipboard-20260929 --lane b --island true --exe D:/tool/LinkOS/.builds/pairing-key/cargo-target/release/linkos.exe --python-libs .tools/qr-libs
```

AVD 启动、安装与权限操作均在活动测试票内；后续运行必须申请自己的新票，不能复用 #90。

## 实际结果

| 层级 | 结果与证据 |
| --- | --- |
| #87 静态/构建/自动 | android-check BUILD SUCCESSFUL；core54，失败/错误/跳过均0；lint0错误、23警告；生产 APK 与 test APK 构建成功。日志 android-check.txt / android-test-build.txt |
| #87 AVD组件 | ClipboardDeviceTest 2、IslandGeometryDeviceTest 11、IslandBorderDeviceTest 2，共15项，8.521s / OK15。原始 components.txt；生产内容在 #90 未变，复用此范围 |
| #90 测试构建 | 修正夹具后 android-test-build BUILD SUCCESSFUL45s；android-test-build-90.txt |
| #90 实际认证联调 | instrumentation39.551s / OK1，Node退出0、result.json passed=true。真实 EXE/Android 原生双向文本、新系统 SMS、OTP关闭、共享关闭和宿主独立性通过 |
| #90 胶囊场景 | test APK独立UID10151、LinkOS UID10150；外部复制成功后 LinkOS无焦点原生读取为null，Windows文本不变；真实轻点胶囊后Windows原生收到新文本，协议ACK成功、外部应用重新为活动窗口、无LinkOS编辑器。重复值展开原聊天，草稿保留；拖动/关闭共享后的新复制均未同步 |
| #90 视觉核对 | 已查看 island-before-tap.png、island-after-tap.png、island-chat-fallback.png：左边紧凑竖排、成功摘要、收起保持、展开草稿/四动作无裁切；Windows wide/narrow截图可读。单一API36竖屏结果，不代表四边/横屏/大字/物理触摸矩阵 |

系统日志记录紧凑窗口 flags 从296切为131360，再回到296；一次观察为11:43:57.373→11:43:57.693。此约320ms是日志观察，不是保证的焦点持有上限。代码在实际读取后解除可焦点参数，等待焦点上限1200ms；ACK等待不持有焦点。读取后系统可显示“LinkOS pasted from your clipboard”提示，截图中实际存在。

## 夹具失败历史

- #87：`Instrumentation.sendPointerSync` 只允许注入目标应用UID，无法点击独立复制应用。错误为 targeted input event injection not directed at UID10150；改用 [官方跨应用 UiAutomation.injectInputEvent](https://developer.android.com/reference/android/app/Instrumentation#getUiAutomation())。此前已到达真实认证/双向原生路径，不算胶囊通过。
- #88：API36外部夹具的内容被系统标题栏遮挡，复制按钮触摸未执行；胶囊读取重复旧值后展开聊天，等待新ACK超时。保留原截图/XML/窗口日志；移除标题栏、应用系统栏insets、增加“已复制”检查。
- #89：上述insets回调在独立test进程触发 `NoClassDefFoundError kotlin.jvm.internal.Intrinsics`，test APK依赖原target进程库，不能在独立UID进程借用。复制 Activity 改成仅平台API的Java类，不增加生产依赖；#90验证通过。
- 三轮原始证据保存在 artifacts/island-clipboard/run-87、run-88、run-89。本轮未根据夹具失败猜改生产焦点逻辑。

## 产物

| 文件 | SHA-256 |
| --- | --- |
| `C:/Users/jacky/.codex/worktrees/island-clipboard/LinkOS/android/app/build/outputs/apk/debug/app-debug.apk` | `f802689719b08852c15054b2f663d7d0c9b404d5ca77d94bd17d72757eb61ae1` |
| 同worktree `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | `12dbd226a1f7f2f18bd0f00aa1e084464260e03c86bc25f15bd11653d91775a2` |
| `D:/tool/LinkOS/.builds/pairing-key/cargo-target/release/linkos.exe`，复用#77 | `d923da5c655bd307e5cea8a2550ffcc4b8c1dc7ae6d2bdf4d9c2e8ffc25f70e1` |

正式试用只安装生产 APK；独立复制夹具仅在 test APK 中，生产清单没有新增 Activity/读取权限。EXE未重建，其旧设置提示仍列返回/分享入口；新手机胶囊路径可与该EXE直接工作。

两 APK 已另存 `D:/tool/LinkOS/.builds/island-clipboard/app-debug.apk` 与 `app-debug-androidTest.apk`，复制后核对上述SHA256相同。该目录仅为本设计产物，不覆盖旧#77；用户试用安装前者。

## 维护、边界与清理

- 窗口层只持有焦点参数/几何资源，View仅报告焦点；Service拥有显式单击、超时、一次读取与安全反馈。AndroidClipboard不导入UI、不修改Activity.focused；Controller继续独占授权/去重/ACK，协议不变。diff检查与自审未发现阻塞性依赖问题。
- 实际使用 widgetkit 的紧凑/展开分工、既有44dp触区和按文本限长，activitykit 的单一安全状态/ACK终态/结束回原状态，ios-hig-design 的层级/可访问描述，以及avoid-ai-design保留项目黑白/蓝线视觉；未引入Apple API。几何与边线组件回归通过，截图核对范围如上。
- 结束后测试实例/reverse/CDP已清理，B5582及本 worktree Gradle/Kotlin后台进程确认退出；恢复宿主原文本，不保存/打印宿主用户正文。QR/设备阶段报告和marker删去。原用户普通 EXE PID39256、借用 A5580保留。#90清理后passed释放，随后立即提交实现。
- 用户普通 EXE仍位于main目录的`.builds/pairing-key`运行；主线干净、SHA未变，但按AGENTS占用规则尚未合入，设计分支保留，未推送。可用时另领绑定固定候选SHA的main合入票。
- 第二阶段 [RD-036](Real_Device_Pending.md) 待用户集中真机测试；真实 Huawei/浏览器/微信、输入法原已显示时的保留、横竖四边/大字/读屏/减少动画、锁屏/焦点竞争/1200ms超时/悬浮权限撤回/隐藏/服务销毁/OEM杀后台及断连失败未完整覆盖。这里不把无聊天编辑器当成已验证所有IME行为，不把旧#83手机结果用于新APK。
