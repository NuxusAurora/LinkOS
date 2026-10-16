# 通知同步与原通知操作：第一阶段

用户于2026-10-15明确授权直接回复和原通知按钮。基线main `a1bedd03bb3a959ff2e7688f5addb8421c48a728`，独立 `codex/notification-sync`。实现提交 `bbc59cac41f5537bdefa215610a7506ceca5446a`，唯一真机清单RD-048；本记录不包含日常部署或真实聊天应用通过结论。

## 交付行为

手机通知访问由用户在系统界面确认，总开关默认关闭，应用逐个选择；电脑独立选择一台可信手机。双端同意后同步当前活动通知、更新和撤销。电脑通知列表提供最多三个原通知动作、单个自由文本输入的直接回复及关闭；锁屏、已更新、已撤销、超时和关闭均拒绝旧操作。通知正文不落应用历史，无离线操作重放；疑似验证码另走原独立功能。回执submitted仅指原PendingIntent提交，不表示消息已送达。

维护和源码边界见[通知指导](../../.agents/skills/linkos-feature-maintenance/references/notifications.md)，设计见[Notifications](../plans/Notifications.md)。本机API与界面共用服务，沿用loopback/DPAPI/实例隔离。

## 验证环境和证据

官方 `LinkOS_API36_B`，实际目标始终显式 `emulator-5582`，WHPX/headless。磁盘配置为pixel_7、x86_64、`system-images/android-36/default/x86_64`（Android16/API36）。Windows在独立输出及`--test-instance notification-sync-320`验证，不使用普通身份/蓝牙。

持久证据根 `D:/tool/LinkOS/.builds/notification-sync-20261015`。源码摘要 `source-315.json` / `source-316.json` / `source-320.json`；最终相对320仅改变设置页仪器等待可访问树的夹具，所有生产输入一致。最终APK/EXE在 `outputs/`，完整字节/SHA见 `artifact-sha256.json`：

| 产物 | SHA256 |
| --- | --- |
| LinkOS.apk | c2df29605bec6b76090cf8f8d5379c9c4868f636b8f92a8951b7010d59746157 |
| LinkOS-test.apk | 162bf8b72fa8c617d30c3d8cec77a428e60db9c91eb1db40b59271639e3cb3ef |
| notificationFixture.apk（仅模拟器夹具） | 43f95e475f520498243ea0af56bec9926fd1784b21df4987cd0e257d6208d321 |
| linkos-debug.exe（验收用） | eefcd54561aeac7c444d9e39787d8a75583bb0df4f456be204f4739166c19ac0 |

EXE为debug验收产物，UI依赖本worktree Vite1420；没有构建新的完整发行组合或替换日常客户端。同版0.1.1/code2不能当作自动升级新版本，后续部署须重新准备完整同源发行包并取号。

## 第一阶段结果

| 范围 | 结果与准确证据 |
| --- | --- |
| Rust核心/协议/原生适配 | #316库5+程序95通过，10个明确ignored手动宿主未混作通过；`rust-test-316.log`。这些Rust输入至最终未变 |
| 前端 | #316原有15项通过；#320 TypeScript/Vite构建通过；通知隔离渲染夹具实际宽1000/窄480截图，HTML按纯文本、草稿保留、准确操作及禁用重复提交通过。`ui-result.json`、`windows-notifications*.png`。该夹具不进入产品导航/dist，不冒充在线设备 |
| Android核心/构建/lint | #320 core92通过；产品/仪器/独立通知夹具三个APK构建通过；lint 0错误、25警告、3提示。`android-test-320.log`及`android-compile.log` |
| 真实系统通知适配 | #320 `NotificationDeviceTest` 1通过：独立真实UID的fixture APK经NotificationManager发布；真实NLS收到更新/撤销，原PendingIntent与RemoteInput回传；重复/旧版本/撤销重发/中英文OTP/白名单撤回/关闭拒绝。`device-320/adapter.txt`。这里的传输是隔离组件夹具，不作TLS证据 |
| 真实认证TLS双端 | #320 `NotificationBridgeDeviceTest` 1 + Rust `android_notification_host` 1通过：真实Keystore/独立Room绑定和TLS，Windows选择该可信手机，经通知协议准确回复、原按钮、关闭；原生fixture实际收到回复文字/按钮/删除回调。`device-320/tls-device.txt`、`tls-host.log`、`bridge/passed.json` |
| 原生Windows EXE/API | #320 debug EXE启动；实际DPAPI认证loopback GET通知空态、拒绝未信任配置/操作、合作退出及清单撤销通过；测试实例不显示系统横幅。`native-api-result.json` |
| 原生手机设置/视觉 | #322 `NotificationSettingsDeviceTest` 1通过，真实Activity可访问标题与权限入口，截图已实际查看。`settings-322.txt`、`android-settings.png`；#320同生产代码证据保持。手机采用Compose语义色/文字、safeDrawing、48dp操作区和滚动列表；电脑沿用原字体/色彩、分隔列表、44px动作、窄屏换行和可见焦点。未预览深色/大字及真实应用通知 |

最终第一阶段由#322补齐设置UI，复用未变化输入的#320子范围及#316 Rust结果；不能把某一张失败票整票说成通过。业务、系统适配和可见界面的证据分别如上。

## 失败与修正保留

- #315：Rust两项夹具丢弃接收端导致发送失败，保留接收端后#316通过；Android仪器运行在目标UID，不能使用测试APK包名注册接收器，改为独立fixture APK发布真实通知。
- #316：首次模拟器尚在启动就安装，系统拒绝，未发生功能测试；后续加入明确boot_completed前提。仪器重启目标进程后NLS尚未绑定，单纯delay3秒无效；正常启动dumpsys确认服务可绑定，改为已授权时requestRebind并等待实际可用，#320原生/TLS通过。源码复核同时修正撤销后快速重发的旧卡片清理、PendingIntent签名采用稳定hashCode及有界SHA256、未允许应用不进入待发队列、英文code识别和失败保留草稿。
- #318：等待资格期间误启动自己编译和AVD，发现后停止精确进程37472/45232/39920/3560/47444并核对结束，未运行通知测试；撤票后才修改候选，再排#320。`queue-318-incident.json`保留，不以这次误启动作验证。
- #320：业务、原生适配、TLS和API通过，但设置UI仪器未等待可访问树导致null，整票failed；参考既有ClipboardDeviceTest的有界等待修正，仅重建测试APK，在#322通过。

## 解耦复核

本轮及直接调用链通过：core只依赖NotificationPort与既有会话契约，不导入app/UI；Android notifications包拥有监听、偏好、真实PendingIntent和发布泵，设置Activity只调用命令/读取状态。LinkRuntime仅负责路由及生命周期组合。Windows Hub不导入UI或原生Intent，只有认证会话可attach，Tauri与HTTP共用同一Hub；Toast是只消费快照的展示适配。按session的Guard、重连代际、关闭/撤权、取消泵和操作过期各自有明确所有者，未增加循环依赖或通知正文数据库。

保留必要的既有会话路由、身份/原子存储及ID校验函数依赖，未扩展重构聊天/文件/剪贴板；功能通过不代表全仓库解耦。协议向量、核心/原生/TLS、旧Guard及撤权用例提供边界证据；UI夹具和API不另建领域状态。

## 清理及限制

测试脚本保存并恢复原安装与监听权限；各票原始回执见对应device目录。#322安装前目标与测试包都不存在，已卸载自装包；fixture未进入生产手机。自己的AVD、宿主、Vite、EXE及API已结束，临时QR和手机报告已删除，正常设备和其他工作区未操作。末次观察到短暂退出中的emulator.exe11464，随后复查已不存在。

未执行真实手机/OEM/蓝牙/锁屏长时、真实第三方App回复/动作、正常Windows横幅/通知中心与深色大字完整矩阵。系统可能拦截敏感通知、后台Activity动作或回复；不能绕过限制。唯一待测项集中RD-048，不在交接重复维护。合入与缓存/worktree清理回执在本记录后续收尾补充。

## 同步最新main

实现bbc59ca、清单c12e91a之后，按`merge --no-commit --no-ff main`保留并合并main的两次清理文档提交（至0b69612）。HANDOFF/RUNBOOK/workbook三个顶部或追加区冲突逐项保留双方事实；其余清理记录原样进入。#324核对最终差异仅5个md，android/windows/protocol/scripts与c12e91a无差异、相对source-320仅已在#322通过的UI仪器变化，无残留冲突/空白错误，通过后提交合并结果 `e92fe22ba2180c4f4ae8fa2d8d34f0b8db65ebd2`。不重复运行未变化的业务测试，回执`main-sync-324.json`；RD-048继续绑定实现bbc59ca及该同源候选。


## main合入与归档收尾

#325将main从 `0b696120008dc9e705754209303030693fb0a771` 精确快进到固定候选 `b5f4a8f503a7bfa3396c565e1d54f862b4d2cc65`。在main实际checkout核对309个android/windows/protocol/scripts生产与测试输入，LF归一全部一致、Git干净，回执 `main-merge-325.json`。只复用对应源码的第一阶段证据，未增加真机结论，不推送。

Codex管理归档已完成，附件类型为archived_worktree，原identityKey `C:\Users\jacky\.codex\worktrees\notification-sync\LinkOS`；磁盘目录与Git worktree登记均已移除，main及其他工作区保留，main的node_modules链接目标仍在。后续需要源码时可从main新建工作区或用归档附件恢复，历史临时脚本中的旧绝对路径须调整。

必要四个产物及日志/摘要/截图保存在本证据根，清理前后完整SHA256一致。核对绝对路径限定在本任务根、无占用后，删除独占cargo-target 5418658732字节及localdata测试profile 14763997字节，合计约5.06GiB逻辑大小；回执 `cache-cleanup.json`。临时TLS宿主identity亦已删除，测试QR/手机报告/自装AVD应用/本轮进程已清理；共享Gradle/Cargo下载工具、正常用户身份/设备与其他缓存不动。

#326只维护本记录、HANDOFF、RUNBOOK与自己的workbook条目，静态核对、本地提交，不扩展功能/视觉验收。RD-048仍待用户集中真机测试；没有自动部署或发送真实联系人消息。
