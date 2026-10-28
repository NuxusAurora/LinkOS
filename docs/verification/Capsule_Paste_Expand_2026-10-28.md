# 胶囊无新剪贴板内容时展开聊天

实现 `bff437049f5f0bbae92414e7e7239c691322cac9`，独立分支 `codex/capsule-paste-expand`，基线main `7f9bdbed1de28e2974aa4a30be305ed5de82a7c5`。用户反馈持续“未粘贴”无法展开，当前要求取代2026-10-23手动空/重复仍保持收起的旧行为。

## 行为与边界

`ChatService`手动点击无新内容、空/不支持/读取失败或1200ms未获焦点时，释放短焦点并展开聊天；共享保持开启。展开前取消旧反馈，展开后点胶囊收起，草稿保留。新内容发送接受仍保持紧凑，成功仍仅由原ACK/媒体完成决定。自动复制失败不展开，隐藏/停止/锁屏后不能迟到展开。读屏动作注明无新内容时展开，尺寸、44dp触区及既有动画不改。

限定解耦复查通过：Service拥有用户展开/短焦点/反馈Job；AndroidClipboard继续拥有系统读取、Controller拥有去重/授权/epoch/ACK，窗口层只管理窗口。最终diff及直接调用链的取消、隐藏、销毁路径已检查，无跨模块可变状态、新依赖、协议/权限/持久化变化。新测试用明确适配socket，不能据此称实际电脑已认证/实收。超时、锁屏/OEM/真实IME属于源码检查和第二阶段，未模拟为设备通过。

实际读取并应用ios-hig-design、widgetkit及activitykit（含相关布局参考）：保留紧凑与展开分工、明确点击回退、展开优先及旧反馈清理、原触区与克制文字。API36展开/草稿实际截图已查看，正文/四操作/胶囊可达；没有改变外观或新增动效，不声称全OEM或动效质量验收。

## 第一阶段

官方 `LinkOS_API36` / `emulator-5580`，Android16/API36、1080×2400/420dpi，headless无Qt宿主剪贴板桥；全部ADB显式目标，仅自启AVD，不操作真实Huawei。JDK `D:/tool/LinkOS/.tools/java/jdk-21.0.12.1+1`、官方SDK和共享Gradle依赖只复用工具；所有项目输出在本设计worktree。

- #1321旧逻辑复现：`CopyGestureDeviceTest`准确失败 `no-op clipboard tap did not expand chat`，确认根因是ready分支无手动回退。core198/双APK/lint构建成功。
- #1322首次修复运行：18项15通过。回退已展开并保留草稿，但新增测试在240ms收起动画结束前断言；原ClipboardDeviceTest两项被正式0.2.31公告遮挡。截图确认，产品修复未再改变；仅改测试等待终态及关闭公告。
- #1323：18项17通过；CopyGesture在末尾“打开App”遇到同一公告，补同一前置处理。该票整体failed，不当作整轮通过；未变的ClipboardDeviceTest2、IslandGeometryDeviceTest12、IslandBorderDeviceTest2共16项通过证据复用。
- #1324：最终 `CopyGestureDeviceTest` **OK (2 tests)**，41.09秒；覆盖真实跨UID复制事件/原生焦点、自动成功与失败、共享保持开启的重复和空内容展开、反复收起/展开及草稿、手动新内容与ACK前后、关闭/打开App/隐藏不恢复。结合#1323同输入16项，18个相关设备用例均有通过证据，不宣称存在一次OK(18)的运行。
- 最终Gradle命令 `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --console=plain` 成功，core198无失败，lint0错误/56警告/6提示。增量未变输入复用有效结果；Windows/协议未改，不重建电脑端。
- 测试结束finally恢复后台/共享及系统无障碍设置；原overlay app-op为allow并保持。两App强停、自有Gradle已结束、设备本轮截图删除、自启AVD关闭，无测试端口或reverse。

四个变更运行/测试输入为 `ChatService.kt`、`CopyGestureDeviceTest.kt`、`ClipboardDeviceTest.kt`、`IslandClipboardScenario.kt`；按仓库相对路径排序，以 `path UTF-8 + NUL + 文件内容(CRLF归一LF)`串接SHA256：`87be8e0a021f8c33bdca1cad414ba9bb4272e83d7e0f04b82ef8c8561b81ccca`。主APK SHA256 `ecd7a7188d203dc4ba4f72ca6054a981812eec6c0ab8a6c65b2201a20f9e67e6`，最终测试APK `553ef419bd2767fed4255031a36d5d33b9bccacee65c11ca73314b5c24fdfa7d`，开发版本0.2.30/code33，未发布或安装日常手机。

首次AVD留有已卸载但保留数据的code34记录，普通安装被拒；仅对本AVD用debug `install -r -d`安装当前固定源码，数据未清除。首次目标尚未安装的instrumentation未执行，不算红灯复现。正式公告仅在测试中点“稍后”，不下载/升级测试版本。命令包装曾发生编码/引号错误，均未修改产品/共享数据，随后使用UTF-8读取及独立PowerShell构建脚本。

复跑：先FIFO取号，设置上述JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME，在本设计源码下运行Gradle命令；headless AVD启动就绪后显式安装双APK，授权原悬浮权限，执行：

```powershell
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.clipboard.CopyGestureDeviceTest,dev.linkos.app.clipboard.ClipboardDeviceTest,dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

按JUnit结果检查，不能仅看ADB退出码。真实已认证电脑的端到端IslandClipboardScenario本轮仅同步源码/编译，未运行；不扩大适配器测试证据。第二阶段按唯一清单RD-113，RD-089原Chrome自动触发/OEM限制继续待测。

## 合入与清理

核对本工作区精确绝对路径、Git未跟踪、无重解析点且自有App/AVD/Gradle均已结束后，删除 `android/.gradle`、`.kotlin`、`app/build`、`core/build` 及 `.builds/capsule-paste-expand-20261028`，5617文件/171651623逻辑字节；五个目录均已不存在，不等同测得物理净释放。APK、原始截图/日志/XML/报告及临时构建/清理脚本已不可用，按上述源码与命令可重新验证；共享工具和其他任务保持。自有workbook活动登记结束。

#1325将main从 `7f9bdbed1de28e2974aa4a30be305ed5de82a7c5` 快进到固定候选 `853a91c6103f40ad101ac9c82138e2c3538a4f5e`；main干净，完整树 `37a3eae955fc49dfd023225636f3c272f2b2d691`、四输入归一化摘要与已测版本一致，Git操作结束后立即释放。#1326仅本记录与HANDOFF文档收尾，未新增功能验收。未推送、发布或代装日常。

管理归档明确拒绝 `The task's primary checkout cannot be removed.`；因此保留干净源码 `C:/Users/jacky/.codex/worktrees/capsule-paste-expand/LinkOS`，未绕过工具强删。任务包/原始证据/缓存已按上述实际结果删除，无活动票或工作登记；其他任务与共享依赖保持。
