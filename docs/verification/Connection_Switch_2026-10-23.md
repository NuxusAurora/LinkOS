# 连接处直接切换 Wi-Fi / 蓝牙（2026-10-23）

实现 `c03621d`，基线 `ce699e09b9ca5aaa40c4aa737cfc5c60e771918e`，独立 codex/connection-switch。手机设备首页/设备管理直接选择通道；电脑设备连接状态旁直接选择，UI 与 PUT /v1/connection/transport 共用原业务服务。无需先手动断开再连接；系统蓝牙配对和权限仍保留。

## 实现及边界

Android PairingController.switchTransport 唯一拥有策略与安全会话交接，LinkRuntime 仅组合持久化、Activity 处理系统选择；缺地址/权限/取消选择不先断开。选择排他通道并持久化，原设置仍可恢复双开自动选路；新连接失败保留信任，明确失败/重试，不偷偷回退另一通道。电脑先启动目标 listener，成功后保存排他偏好、停止另一路；目标启动失败保留旧 listener/原偏好，保存失败旧 listener 保持但新 listener 可能已启动，以快照为准。电脑操作对整个实例生效，手机仍须开启目标通道且已有可用地址/系统配对；不能承诺双方配置相斥时单端操作成功。

切换重建认证会话，旧文件/投屏/声音等按原断连规则结束，不重放业务。没有线上协议新消息、信任迁移或系统权限扩张。API 保持 loopback/DPAPI/严格字符串枚举/字段拒绝及实例隔离。

## 第一阶段实际证据

- #975/#976 等待票主动撤回，用于静态修正/先做独立纯编译；原防火墙 #974 由原聊天按用户明确授权通知后自行安全释放，本任务未动他人票。
- #977：Android `:core:test` 149项零失败（含3个直接切换正常/异常回归），双APK与 `lintDebug` 成功，TS/Vite构建、Node connection-presentation 1项成功；官方 Android 16/API36 AOSP x86_64 AVD LinkOS_API36/emulator-5580 的 ConnectionSwitchDeviceTest 1项成功。native `cargo build --release --offline -j 2` 成功，有既有unused/deprecation警告，无自动修复。该票整体failed：浏览器脚本Windows ESM绝对路径失败；原release单测编译等待后被主动停止，无该次单测通过主张。
- #978：修正脚本 pathToFileURL 后，`cargo test --release --offline --config profile.release.package.linkos.opt-level=0 ... transport_selection -- --nocapture` 2项通过（测试应用crate opt0，依赖release；不用于性能主张），覆盖严格路由/未知字段与重复参数、隔离实例拒绝物理蓝牙时保留Wi-Fi和保存设置。Edge 360/1000×900、light/dark四组直接双向命令/busy禁用/失败保留实际通道通过。测试APK补齐根Surface背景后，API36 UI1先被系统SystemUI ANR对话框挡住失败，经XML确认并选择等待恢复，同APK重测 `OK (1 test)`，截图查看；不是产品代码错误修复。设备只渲染隔离UI夹具，不写信任/不构造实际在线设备。
- #979：补齐正式style/modules/phone-shell上下文后四组通过；截图复查发现深色hover浅底浅字，因此未将此图作为最终视觉结论。
- #980：仅新增按钮组 class/CSS 限定修复，最终TS/Vite与Edge四组、双向命令/busy/失败保持和两按钮文字对比度≥4.5通过，已查看深浅/宽窄图。Android/core/native运行源码未变，复用#977/#978对应证据；最终前端构建独立通过，不把先前native EXE当作包含最终CSS的安装包。
- 各票结束时浏览器/Vite/测试进程和本任务启动的模拟器停止；未操作真实手机、日常安装、发布或推送。原始截图/日志/报告及APK/EXE按任务规则收尾删除，只保留本记录摘要。

## 解耦复查

通过，范围限切换入口及直接调用链。Compose/Tauri不穿透领域可变状态；Android core不依赖UI/系统，generation/旧extension清理及认证沿用原控制器；Windows前端不串拼stop/start，Tauri/API均单向调用desktop_control→SessionService，复用其listener/偏好/清理。无新全局可变状态、反向依赖或跨业务重放。既有extension断连可能幂等回调两次，未将历史重构并入本轮。

设计应用：ios-hig-design沿用语义色/短标签/48dp手机触控；widgetkit将当前通道和选项紧邻设备卡、busy禁用；activitykit以认证快照显示当前状态、失败不提前成功；avoid-ai-design按既有组件做限定改动、无新装饰/介绍。Android截图仅验证设备卡内容与交互，夹具不等同完整Activity系统栏/DPI验收；真实观感留RD-094。

## 产物摘要（删除前记录）

- `android/app/build/outputs/apk/debug/app-debug.apk` SHA256 `f4f55956361a8a73dd328cd3294bb4ad16bd938f3f8aca36b2016836cd7371c6`
- `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` SHA256 `f8c43fc5f5c14586a1aca1e6d619d8cc4fa28420a4380d3ff8b4108b4154aa80`
- `.builds/connection-switch/cargo-target/release/linkos.exe` SHA256 `c636286d341ce9d0b2ca6500ddc5a786f9a3e589b0fba00347847b561062ffae`

第二阶段 RD-094 **待用户集中真机测试**。本轮不生成新正式版本/安装包、不替换日常应用，不能把模拟器/浏览器夹具算作真实蓝牙或双端联通通过。

## 收尾

测试脚本后续提交c664784仅把Vite cacheDir放入本任务输出；#981四组合及对比度再次通过。早期Vite依赖优化缓存可能写入共享node_modules/.vite，作为共享依赖缓存保留，不扩大清理。Gradle/Cargo共享下载依赖保持；本任务构建/日志目录曾被本次创建的Gradle/Kotlin daemon继承句柄占用，确认本轮父子PID33472/31492后停止，原Gradle命令最终返回0；先前票的“进程结束”仅对执行测试而言，此处补正后台编译进程实际结束时点。

本worktree的.builds、Android app/core build/.gradle/.kotlin、windows/dist已核不存在；APK/EXE/原始日志截图报告及临时状态已删除，原始文件不再可用。自有.tools与windows/node_modules junction已解除，共享目标仍在；第一次删除日志占用和Windows PowerShell5 junction删除异常后，仅处理本任务精确路径并核验最终结果。清理中未保存完整字节汇总，不报告精确释放量。workbook本任务活动条目已移除，其他记录保持；源码工作区合入后用管理归档，实际归档结果以本轮交付为准。

main合入#982通过：ce699e09b9ca5aaa40c4aa737cfc5c60e771918e以ff-only更新到固定e935a6284f4e8ad3f6d3c27cca575712b9e8c5d2，指针一致/干净/运行树diff为空，释放票后调用管理归档被“The task's primary checkout cannot be removed.”拒绝。未绕过保护；源码worktree C:/Users/jacky/.codex/worktrees/connection-switch/LinkOS 与分支codex/connection-switch保留，目录和Git登记仍在，所有前述自有构建产物/缓存已删除。未推送/发布/安装日常。
