# 通知回复完善验证（2026-11-06）

- 基线：main `eea401c64752201693e712815ef606d7a5ce6f13`；独立`codex/notification-reply-completion`。
- 状态：#1389第一阶段通过；等待与最新main同步/必要复验及合入。未安装日常、发布或推送；实体微信/QQ未验收。
- 前置#1377只证明预期回归复现：Node原3项通过，新锁屏文案回归1项预期失败（实际错误为“再点击回复”）；无设备/端口资源。票的passed表示复现目标达成，不代表功能修复通过。
- #1378整体failed：Node39/core211/Rust通知13、TS/Vite、双APK/fixture/lint（0错误57警告）、浏览器四组通过；API36动作选择4中1失败，无标准状态字段的CATEGORY_CALL误获打开入口。已按类别及原电话适配分类排除，修正后重新取号；NLS/TLS后续当票未执行。脚本恢复原APK与监听，自有AVD/进程已停止。PowerShell5把cargo进度stderr当异常导致首次Rust包装退出，实际cargo未开始；改用Python直接调用同一隔离cargo，13项通过，不属于源码测试失败。Python首次相对cargo查找失败后按已核实绝对cargo路径执行。
- #1380等待期间静态复查补充精确投屏ID绑定，先撤票再改动并重新排队；本票无构建或设备操作，不当作已验证。
- #1381整体failed：修正版双APK/fixture/lint及Rust通知13通过，API36动作筛选4通过。追加Wearable监听测试误取前序关闭通知的未消费`dismissed`广播（已有测试未核对DeleteIntent），改为逐项确认/消费该回执后再检查回复，不以清空队列掩盖结果。NLS后续/TLS未通过。另AVD现有code37拒绝code36安装；保全原包后仅专用AVD临时降级，最终恢复原app/test并核code37及监听/偏好，关闭自有AVD。脚本补严格qemu检查及仅专用AVD允许debug降级/原包恢复，不能用于真手机。
- #1383整体failed：动作选择4、实际NLS/Wearable/原动作1、默认2、设置1通过；chat5/transfer25（另1忽略）/clipboard15（另1忽略）通过。旧TLS测试的PairingClient协商所有当前能力，但独立PairingController仅接入NotificationController，模块/游戏初始公告会被当通知解析而断开，等待peer-on8秒超时；改用runtime.controller现有完整路由，并等待测试peer实际移除，未改产品协议来容忍未知帧。投屏尚未测。APK/lint与未变产品证据可复用；宿主/监听已清，额外从受保护原包恢复AVD37及测试包后关闭自有AVD。原脚本将pm path错误与未安装混同，已改为先严格查询精确包清单、已装包必须成功取得单个原APK再变更。
- #1385等待票在执行前撤回，为两项完整路由联调临时关闭并恢复本AVD App自动更新偏好，隔离同时进行的0.2.34正式发布提示；无产品更新逻辑变更，无本票测试运行。
- #1386等待票在执行前撤回，失败清理改为Windows仅按自有cargo PID结束整个宿主子进程树，不只结束包装器；无本票运行。
- #1387整体failed但有效子范围：完整路由实际NLS/TLS回复/按钮/关闭通过；新桥接取消不打开、取消后新revision、旧通知拒绝采集、系统确认后真实AVC及原Activity首次打开通过。第二次复用已有投屏，Android ActivityTaskManager明确START result=2把既有FixtureConversationActivity任务带回前台；夹具仅onCreate广播opened导致line83误判无新广播，改为onResume回执并核实际可见正文，不在产品强建第二个Activity。此轮启动前严格包清单为空，结束按空状态移除本轮新装包/恢复监听；原生宿主树查询0，自有AVD40220已停止。原生Windows解码/物理输入与OEM仍未测。
- 设计、源入口和解耦约定集中[计划](../plans/Notification_Reply_Completion.md)与[维护](../../.agents/skills/linkos-feature-maintenance/references/notifications.md#2026-11-06-回复入口与原通知投屏接续)。最终测试票/源码摘要/实现及真机条目待本轮实际结果补充。

## 第一阶段最终结果 #1389

官方LinkOS_API36 / emulator-5580，Android16/API36 AOSP x86_64。独立分支冻结25项改动输入，LF归一文件摘要映射集合SHA256 `d10f4365b64ba79d7f619241019824cffe06e90b510f9b5b08ec3405d012ac2e`，测试后逐项一致。Node39、四组浏览器、core211、Rust通知13以及chat5/transfer25/clipboard15复用#1378/#1381/#1383未变子范围（transfer/clipboard各另1忽略，不算通过）；双APK/fixture与lint0错误通过。

运行命令：独立环境下`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :notificationFixture:assembleDebug :app:lintDebug --offline --no-daemon --max-workers=2`；Cargo `--bin linkos`的notifications/chat/transfer/clipboard过滤；npm test、TS/Vite及check-notification-center/floating-appearance/replies/badge。Vite缓存、Rust target及记录全部位于本任务独立缓存；共享Gradle/Cargo下载缓存按工具锁复用，node_modules仅junction复用。

`scripts/notification-device-test.py --ticket 1389 --owner notification-reply-completion-20261106 --serial emulator-5580 --out <独立目录>`：动作选择4、实际NLS/Wearable/原回复/按钮/关闭1、自动默认2、设置1、完整路由TLS1、通知打开/投屏TLS1、通知设置1，共11项通过。后两项媒体宿主消费实际AVC，系统同意/取消通过真实对话框，没有注入投屏token或假在线设备。取消只恢复新revision供显式点击；旧通知不采集；首次原contentIntent跨UID打开及已存在页面重新可见、原投屏ID不替换均通过。

产物SHA256：主APK `c2015d938c7549016396dac5e20fc84420b2c17eecd592708a6da28e5b0aa637`；测试APK `d831b067698489beb4efbf7ef882e33036d519409d19c36156eda9db8a648846`；fixture `061f53e2e84cee3440384706baefa26d769108b5491f8cd7204f4b044a8e2288`。当前code36基线，后续main已有0.2.34，不能以此APK称为最新主线产物。

实际查看了浅色回复、深色大字窄窗及手机投屏确认页截图：HIG层级/44px与48dp触区、WidgetKit紧凑/展开适配、ActivityKit真实状态/取消和迟到回调清理落实于通知列表/悬浮面板/ScreenActivity。原应用截图可见原生夹具窗口与投屏指示，正文合成截图不作为真实消息App视觉验收。应用原有设计系统，没有移植Apple API。Windows原生WebView/DPI、实际解码/物理输入与微信/QQ/OEM待第二阶段。

限定解耦复核通过：core仅增加就绪peer只读查询；原动作、签名、一次性票由通知适配器拥有；LinkRuntime以peer/精确projection-id查询及私有展示/清理回调组合，系统适配不导入ScreenActivity或Compose；UI只调用有界查询/消费/取消和原投屏命令。旧revision/断线/失权/取消不复活旧Intent，失败仅停自己创建的精确投屏ID。未新增任意Intent/包名API、循环依赖或跨功能共享可变状态。

本轮启动前严格包清单为空，脚本按原状态移除本轮新安装包并恢复监听；更新偏好与临时peer在测试finally恢复/移除。自有宿主进程树原生查询0，AVD1256及qemu关闭后才以passed释放。

## 最新主线合并工作树复验

保留双方历史同步main `f7d8b271243c6af852845e37a38fab5c55577020`（0.2.34/code37），#1392第一阶段通过后立即提交合并结果 `d26137d635a2cd99c074e84974decc8ea40b9886`。51个变动输入的LF归一文件摘要映射集合SHA256为 `98e274ed3d3b17a2f929c1988350d43bdbfd760560297981d9dd9f1ed6db9919`，测试前后相同。

#1392重新通过Node39、TypeScript/Vite、core211、双APK/fixture构建与lint零错误、Rust通知13/chat5/transfer25/clipboard15（transfer/clipboard各一个手工桥忽略），以及官方API36上全部11项真实NLS/TLS/MediaProjection仪器测试。浏览器四组复用未变输入的先前通过结果。沿用上述命令，设备脚本票号1392、输出子目录device-merged。新版APK SHA256 `0c76a9b320f71542a979571f7ad7f0835e2097101c4fdab0fa356328f094e245`，测试APK及fixture摘要与#1389相同。安装前严格包清单为空，结束恢复该原状态及监听/偏好，宿主树进程0，自有AVD44180/qemu停止后释放票。

随后同步main `3d153d14fed3ec53132ce23d686787e616752345`，运行时与发布资源共361个文件逐个原始SHA256完全一致，未改变#1392的应用输入或上述APK。#1393通过release-publication13与update-routes5项本地回归，无设备操作或外部发布；释放后提交 `a9ec311` 保留最新发布收尾记录。真实Windows解码/输入、微信/QQ/OEM、消息送达和DPI仍为RD-116待用户集中真机测试。未发布、未替换日常安装、未推送Git。

## 产物清理

所有测试票释放、无任务进程依赖后，核对精确绝对路径、Git无跟踪及无重解析点，删除本任务 .builds/notification-reply-completion-20261106 与工作树的 ndroid/.gradle、三个模块build、windows/dist、windows/src-tauri/gen，共11324文件、6834950966逻辑字节。另仅解除自有windows/node_modules junction，共享目标及Gradle/Cargo下载依赖保持。所有目标已核对不存在；原始截图、日志、报告、包、备份及摘要清单已不可用，仅保留本文文字结论/摘要及源码测试配方。未测量实际磁盘净释放量。合入后调用管理工具归档，返回The task's primary checkout cannot be removed，未绕过保护；保留无生成物的源码worktree，Git登记仍在。

## 本地交付

#1394在2026-11-06T11:41Z将干净main从 3d153d14fed3ec53132ce23d686787e616752345 以 git merge --ff-only 46084f894649bd6cfad9a8dbd01b86d2966037e3 快进到该固定候选，核对精确HEAD/干净工作树后释放。#1395只维护本文、HANDOFF及workbook的收尾事实，运行代码未变，不新增功能/真机通过结论。实体RD-116待集中；本轮未发布、未替换日常安装、未推送。
