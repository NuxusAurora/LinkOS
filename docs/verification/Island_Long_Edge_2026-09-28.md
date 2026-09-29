# Android 长边灵动岛 · 2026-09-28

## 范围与版本

实现提交 `b6165010f21a4ed414d42169806fd38fcaf4f6fb`；随后仅补文档及统一待测登记，源码摘要再次核对未变。

- 用户最初要求摄像头包裹，后改为长边并明确“竖屏左侧、横屏顶部”。本轮使用用户指定的有线 ADB `-d`，不用 Wi-Fi ADB；保留正式信任/数据，未重启 ADB、清应用或创建测试主机/reverse。
- 原 checkout 的既有未提交开发持续完成。用户期间将原分支更名 main；新 worktree 规则明确不搬迁旧工作。#15 申请时基线 `1822a89ab43cb6189669a3a378680b7808521584`，本轮相关未提交 Kotlin 单独保存摘要，不用队列 HEAD 冒充已提交源码。
- 虚拟机第一阶段未执行。此为用户已授权的本台真实设备专项验收；不把真机结果写成模拟器通过，不补跑无关双通道/core 回归。自动设备回归与真机视觉分别列出。
- 设备 PLA-AL10 / Android 12(API31)，1316×2832、560dpi；切口 Rect(512,0,804,138)，状态栏 138px。本机结果不扩展到其他 Android/OEM/折叠屏。
- 最终 APK `android/app/build/outputs/apk/debug/app-debug.apk` SHA-256：`675598754523547bfaf721616172269786bf33bcf2052c3aef5521e0a5a78c8e`。
- 测试 APK `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` SHA-256：`da3a069645b43702ffac825011f86a972af5257b8d83e339374a833ebd0efd9e`。
- 12 个本轮 Kotlin（ChatService、ConnectionIslandDrawable、dynamicisland 的 9 个源码及设备测试）摘要保存在忽略的 `artifacts/island-cutout/long-edge-source-sha.json`。Windows 相对路径→文件 SHA-256 字典按 `json.dumps(data,sort_keys=True).encode()` 再 SHA-256 为 `06013a4423c541b9de6edaaa1abef2fdd9d96e9809cf13b943a9a86c5b185217`；提交后仅补文档，不改被测源码。

## 构建与自动设备回归

FIFO owner island-cutout-01a0eae2。最终 #15：

| 检查 | 实际结果 |
| --- | --- |
| `scripts/dev.ps1 android-build` | BUILD SUCCESSFUL 47s；仅编译 core testClasses，没有运行 core 测试 |
| app lint | 0 errors / 22 warnings / 2 hints；不是零警告，ADJUST_RESIZE/scaledDensity 的过时 API 等提示保留 |
| 串行 `android-test-build` | BUILD SUCCESSFUL 9s；不与上一构建并发 |
| USB install -r app/test APK | 两次 Success |
| `am instrument -w -e class dev.linkos.app.dynamicisland.IslandGeometryDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner` | **OK (8 tests)**，0.167s；以 OK 判定，不只看 adb exit code |

8 项：竖屏安全边界、两种横屏侧切口、向内展开的连续几何边界、IME 限制、旋转/分辨率比例、沿边钳制/无效比例、窄视口/大密度、真实 WindowManager 首帧前刷新/开关/销毁无重复注册或残窗。最后一项修复实际运行失败，需已授悬浮权限。

## 本台运行与实际截图

#14 完成方向/输入/键盘/拖动/关闭动画矩阵；之后只改变动作水平 padding 和单行/省略，#15 重建/重装、重跑 8 项并复验正常展开/窄宽动作/收起。窗口/几何/输入与草稿逻辑未变；不声称 #15 再跑了整个跨设备矩阵。

| 场景 | 实际证据与结果 |
| --- | --- |
| 竖屏左侧、标签 -90° | 胶囊请求/实际 `(28,1153) 168×665`；全触区中心轻点成功。截图 long-edge-portrait.png，避开顶部状态栏/摄像头 |
| 双窗向右展开 | 正文 `(210,890) 1078×1190`，胶囊保持原位置；四动作与输入可见，实际收起移除正文窗，胶囊与 foreground ChatService 保留 |
| 常规展开动画 | #15 final-animation.log 包含正文宽 `1→386→535→…→1078`、高 `665→853→…→1190`；胶囊集合仅 `(28,1153,168,665)`，正文左边 210 不变。证明多帧/锚点稳定，不作为帧率/流畅度测评 |
| 输入/IME/草稿 | 华为系统 IME 全屏 bottom=963，正文 `(210,408) 1078×1190`、胶囊 `(28,671) 168×665`；截图 long-edge-ime.png 中输入与四动作完整在键盘上方。专用草稿收起再展开完整，最终清空；mInputShown=false |
| 胶囊沿边拖动与外围 | 竖屏 y1153→368，不误展开；横屏沿 x 拖动，固定顶部。外围聊天 tab 实际切换；Service 持续前台，不占全屏透明触摸窗 |
| 横屏 90°与270° | 2832×1316，标签横排、TOP；切口分别移左/右，胶囊避开。90°实例 `(368,166) 665×168`；270°拖动后 `(831,166) 665×168`。正文向下展开，实际滚动后输入/四动作可见；截图 landscape/landscape-expanded |
| 分辨率与单行动作 | 1080×2324，实时重算、窄正文受可用宽度限制；#15 四标签“＋文件/发送/复制/收起”完整单行，触区高168px，UI XML与截图 final-narrow核对，实际点收起成功；输入为空 |
| 系统关闭动画 | #14 临时 animator_duration_scale=0，展开直接终态 `(210,706) 1078×1190`，收起成功；恢复1.0 |
| 清理与恢复 | #15 后仅胶囊窗 `(28,1153)168×665`，ChatService isForeground=true；无运行 GradleWrapper/instrument/持续捕获。物理尺寸1316×2832、accel rotation=1、user_rotation=0、animation=1.0、日志 tag 空均恢复；设备本次 PNG/XML 删除，正式后台胶囊保留 |

实际使用 widgetkit/activitykit/ios-hig-design/avoid-ai-design：紧凑标签与展开正文分工、尺寸限制/滚动、纯黑底及原连接蓝圈、48dp触区/状态描述、可取消/减少动画。读取了对应 SKILL 和 widgetkit-advanced/activitykit-patterns 的 Dynamic Island 参考；实现仍为 Android Kotlin/View，未引入 Apple API。

## 失败与历史边界

- #8：旧请求 y140/实际y278 → 新请求/实际y0，证明官方窗口坐标设置有效；系统状态栏仍在 Overlay 上方。
- #9：旧摄像头/两窗及旧5项回归通过；点击入口只剩状态栏下小条，用户改长边。错误并发共享 Gradle 构建曾使 APK DEX 缺 LinkApplication，串行 clean/app+test/lint 重建、检查 DEX、重装后修复，未删用户数据。
- #10：动画只构建，用户改目标后未安装/验收，以 interrupted 清理释放。
- #11 failed：位置正确、7项过，但首次布局前重复 addView 触发失败后残窗；#12 Probe 确認触摸到达而 panel 被清空，释放后改注册集合并去掉 Probe。#13 的 8 项与点击通过，发现 rootWindowInsets 的局部 IME 被误用于全屏，按钮被键盘覆盖，票 failed；#14 改全屏 WindowMetrics 后运行矩阵通过。
- #14 窄宽“＋文件”换行由 #15 单行/padding 收尾。#14/#15 均清理并 passed 释放。失败/中断不改写为通过，不把历史摄像头用例当最终长边回归。

后续真机状态统一维护 `Real_Device_Pending.md` 的 RD-008/RD-009/RD-024，在线生命周期/蓝圈原项目另见 RD-006/RD-007；RUNBOOK 提供命令/标准。本轮未测项不扩展为通过。
