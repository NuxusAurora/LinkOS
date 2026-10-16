# 手机灵动岛扁平化（2026-10-07）

用户要求更扁、够放中间文字。实现 `3f84c5d8c8a59efebb9654b96a6c0a7f4ec53279`，独立 `codex/island-slim` / `C:/Users/jacky/.codex/worktrees/island-slim/LinkOS`；基线 main `f10f37de1a98707973b084ec07752defe6ce172e`。

## 改动与边界

`LongEdgeIslandView.setCompactBackground` 用 DrawableWrapper 缩小可见黑底及同一蓝边 Drawable，普通字号短轴约24dp，按字体高度/竖排最宽字形加8dp适配。左右变窄、上下变矮；窗口仍44dp，原11sp、64–128dp长度、省略与完整读屏状态沿用。大字体下仍可能按原长度上限省略长标签，不把省略文字当作裁坏字形。

ChatService仅改背景装配入口。静态解耦复查通过：View只依赖Android绘制接口及原IslandEdge；Service仍拥有真实状态/手势/草稿及Drawable清理，geometry/WindowManager/动画时钟、协议、认证、持久化及应用内胶囊均未修改。Wrapper沿用同一Drawable的可见性/回调链，不重新构造连接动画。

实际应用 activitykit 的紧凑状态与同一动画生命周期、widgetkit 的紧凑/展开分工及44dp触区、ios-hig-design 的系统字形/缩放/安全区、avoid-ai-design 的既有黑白/蓝线密度原则。没有新增Apple API或依赖。

## 第一阶段 · FIFO #168 passed

官方 LinkOS_API36，Android16/API36 AOSP x86_64，显式 `emulator-5580`，1080×2400 / 420dpi。测试时间为2026-10-07 18:59–19:15（America/Los_Angeles）。自行启动headless AVD，全部ADB操作带目标；保留已有电脑客户端PID9276。

- 隔离worktree构建 `:core:test :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest --no-daemon --offline --console=plain --max-workers=2 --project-cache-dir <独立缓存>/gradle-cache '-Pkotlin.compiler.execution.strategy=in-process'`，成功，85个任务全部执行；core61通过，lint0 errors / 18 warnings。
- Gradle下载/工具缓存复用main `.tools/gradle-home`，由全局独占票串行；项目缓存放任务临时目录，APK/build输出位于本worktree。JDK为主线 `.tools/java/jdk-21.0.12.1+1`，SDK为 `C:/Users/jacky/AppData/Local/Android/Sdk`。Windows PowerShell日志首次提前终止、随后未加引号的Kotlin参数被拆成任务；只修正临时调用脚本，最终构建完整通过，业务源码保持冻结。失败日志保留于下述artifact目录。
- 两APK显式安装成功。`adb -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner` 返回 `OK (14 tests)`：12项几何/窗口/文字及2项边线动效。新增文字用实际Bitmap检查4边×1/1.5/2倍字体，共12组，可见面窄于触区、字形像素留在背景内，普通厚度约24dp。
- 已查看实际悬浮窗四边截图：左/右竖排、上/下横排，文字居中、黑底和蓝边变薄。实际连续拖动换边正常；点击底部窗口内黑底外的原触区 `(554,2143)` 可以展开。展开四动作可达，输入专用 `slim-check`，收起/再展开保留草稿；结束清空草稿。
- IME几何回归通过；本轮未取得可见软键盘截图，不把文本输入截图称为实际软键盘避让通过。真实IME、OEM触控/后台及连接中/成功组合留第二阶段。
- 85份公开源码/协议/测试输入前后SHA完全一致；manifest摘要 `fc4dd08ca616cb5f2dbd6d8c1e554789324b7c20f42bb0a8d412c80ccc7f97fb`。提交内容与被测源码一致。

## 产物与清理

本worktree `artifacts/island-slim-20261007/` 保存日志、`summary.json`、前后源码摘要、12份Bitmap、四边实际截图、展开/草稿截图及本轮构建调用脚本。安装包 `LinkOS.apk` SHA256 `1735a7e9b9bff4f4365d399771f71ece5427ee791bfb5ddfae50b1884be2af36`；test APK SHA256 `a7f92438b6e8d25dd8a49caa59d37f55db54ea1b57b25c83e86cdc613d0a92eb`。产物/缓存不提交。

已清理应用测试图片/XML、停止应用和本次AVD，Gradle/Java进程退出；临时 `show_ime_with_hard_keyboard` 恢复0。未改屏幕旋转/系统字体、未建立reverse端口、未操作真手机。#168确认资源清理后passed释放。

## 第二阶段与主线

第二阶段唯一条目为 [RD-046](Real_Device_Pending.md)，待用户集中真机测试。编号已核对所有现有worktree，保留其RD-041–045。

main在交付前仍为基线且干净，但普通电脑客户端PID9276从main下固定输出运行。按项目占用规则保留独立分支/工作区，未申请合入票、未更新main或推送。关闭占用后核对最新main；若变化则在设计分支同步并复验，符合条件后另领main合入票快进固定候选。


## 2026-10-16归档后的历史产物位置

原 `C:/Users/jacky/.codex/worktrees/island-slim/LinkOS` 已由本聊天在FIFO #373管理归档，磁盘与Git登记移除，分支/提交保留。历史产物按原相对路径保全在 `D:/tool/LinkOS/.builds/old-worktree-release-20261016/island-slim-preserved`；例如旧安装包现为 `D:/tool/LinkOS/.builds/old-worktree-release-20261016/island-slim-preserved/artifacts/island-slim-20261007/LinkOS.apk`，SHA256保持上文值，Android outputs/reports与core test-results也按原路径保留。新集成版与#336/#338证据仍在 `.builds/integrate-island-slim-20261016`，未作为本轮部署。

80份保留原文件的SHA清单、归档后三项核对及临时登记未移除的异常集中见 [所属聊天归档补充](Old_Worktree_Release_2026-10-16.md) 和 `.builds/old-worktree-release-20261016/island-slim-receipt.json`。旧命令中的worktree路径只代表历史运行上下文；本轮不改变RD-046验收状态。
