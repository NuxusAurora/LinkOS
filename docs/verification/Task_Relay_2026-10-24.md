# 轻量任务接力 · 2026-10-24

这是 0.2.20 时的历史验收。专用任务接力已移除，此文命令仅适用于历史提交。现行系统分享见 [维护指导](../../.agents/skills/linkos-feature-maintenance/references/direct-share.md)。

实现b956a86d7c31cdcf87452179982a6a64ccd6bf75，基线main606cede8c157f2e4a409a215412e3fb7705bc045；独立codex/task-relay。用户授权实施；未替换日常安装、发布或推送。

## 交付

手机系统分享→“LinkOS 接力”，查看接收电脑、链接或文件名后发送；一个HTTP/HTTPS链接或1–20个PDF/图片，不要求剪贴板开关或投屏。两端设备页有任务接力；电脑可发链接回手机，接收端点击打开。电脑还展示当前手机已完成的普通PDF/图片收件并复用原系统打开。普通聊天完整链接也会列出。

这是chat-v1/transfer-v1的呈现profile，无新网络消息或离线队列。链接历史沿用聊天内存，文件沿用持久收件；不恢复第三方草稿/滚动/编辑状态，不自动打开内容或读取网页。旧端按普通聊天/文件接收。

## 第一阶段证据

最终#1034 passed。Windows本机隔离构建/EXE及官方AOSP Android16/API36 LinkOS_API36、emulator-5580；无实体手机操作。

- #1033未变Node38项通过并复用；#1034 TS/Vite、Rust230通过/23按条件忽略、core153通过、双APK及lint0错误/48警告通过。新relay位置仅UseKtx建议，未消除全库历史警告。
- TaskRelayDeviceTest两项通过：分享输入/授权/私有provider/超量拒绝、真实Activity审阅与重建不自动发送。
- TaskRelayBridgeDeviceTest一项通过：隔离Keystore/Room的真实TLS，Android MediaStore URI选择→原文件通道PDF/PNG→电脑最终SHA一致，手机链接及电脑认证HTTP API回链双向ACK。专用host复用真实SessionService/LocalApi，不是模拟在线设备。该测试不等于生产ShareModel完整点击路径或OEM外部provider授权验收。
- Edge task-relay.check.cjs：设备隔离、精确打开ID、链接发送、草稿、轮询焦点、离线禁用及1100/360宽深浅四布局通过，四张截图已查看。
- tauri/custom-protocol完整EXE与同源原生配套媒体组件构建通过；check-task-relay-native.mjs真实IPC/API、空态、离线禁用与失效记录拒绝通过，原生截图已查看。Android原生深色分享页截图已查看。
- 831项冻结源码输入最终SHA逐项一致。APK SHA49553a47132d007473e611d5811501262ec56dc87e6cb45e3ada561c7e3be55a；EXE SHAa89d5e3f5acb52dc1fc0cbd57cda4f56061d888959c23e3ac776f63f713e4288。PDF夹具SHA前缀d959b8e1597e39a2，PNG f3070d7810b94e43，完整摘要由双方实测逐字一致。

## 失败与更正

#1033 failed：Rust resolve的&str错误返回不匹配String签名；浏览器断言通过但旧ux-preview缺album字段，使截图有无关提示。释放后修正类型及夹具、区分历史收件，另修草稿清理竞态、文件名约束与链接/文件进度区分，#1034复验通过。初次EXE未附媒体组件的提示，在同票构建原配套组件后原生复查消失；不把早期结果当最终通过。

## 解耦与设计

本次及直接调用链审查通过：Chat/Transfer继续拥有会话/ACK/文件状态和存储；sendTo在原锁内核对预期电脑。纯TaskRelay规则无状态；Android ViewModel仅持有本批次/URI，退出只取消自己文件、终态释放前台owner；WindowsUI只读组合，API/Tauri共用记录查找和STA打开，无第二Hub/数据库或反向UI依赖。主代理复查最终diff、切换、迟到结果、撤销及销毁。原单连接/文件引擎限制保留，不扩大为全仓库结论。

实际使用ios-hig-design的层级/语义色/系统操作、avoid-ai-design的既有系统内局部行布局、widgetkit的尺寸适配及activitykit的来源/ACK/终态分离；手机48dp、电脑44px，不加装饰动画。Apple专用API与原生iOS评分不适用。

## 复跑

独立worktree/输出，复用现有JAVA21/AndroidSDK/Gradle/Cargo/Node依赖，独立CARGO_TARGET_DIR；先FIFO。运行Node/TS/Vite/cargo test、core:test/双APK/lint及两项TaskRelayDeviceTest。Windows cargo build --features tauri/custom-protocol，并用scripts/build-media-bridge.ps1构建同源配套组件。

真实联调：继承同一Cargo环境运行scripts/task-relay-device-test.py --ticket <票> --owner <owner> --out <独立目录> --serial emulator-5580，要求全局独占票、AVD已就绪并安装两个同源APK；动态reverse/QR/报告由脚本清理，仪器删除自有媒体及隔离身份。Vite独立端口配置PLAYWRIGHT_MODULE/LINKOS_BROWSER/LINKOS_UI_URL/LINKOS_UI_OUTPUT后运行windows/tests/task-relay.check.cjs。配置LINKOS_PYTHON到现有解释器，运行node scripts/check-task-relay-native.mjs <本轮EXE> <独立输出>，只操作自己的test-instance。

## 第二阶段与清理

RD-096待用户集中真机测试：真实Chrome/图库/文件App外部URI权限与寿命、生产点击流程、多件/断网/切换、实际默认浏览器/PDF打开、OEM后台与DPI。测试host/EXE/reverse/Vite/构建均已结束，自启AVD已关闭并核进程退出。任务包/原始截图日志报告/构建缓存与两个测试profile已按下方结果清理；共享依赖、普通运行实例和用户数据保留。worktree合入后按管理工具归档。

清理完成：10,003个自有文件、2,783,627,114逻辑字节；本任务缓存/安装包/原始资料、工作区构建输出及两个测试profile均已删除，两处依赖junction仅解除链接，共享目标保持。未测量净磁盘释放量；原始包、日志、截图、报告已不可用，复核需按源码重建。更正此前PowerShell5编码导致的乱码占位段落。
合入：#1035已将固定04fef4cea49d8eb2718e6631b0b1a3840668b5df快进main，完整SHA、候选树相等及干净状态核验后已释放。管理工具归档返回 The task's primary checkout cannot be removed，故干净源码工作区C:/Users/jacky/.codex/worktrees/task-relay/LinkOS保留，Git登记仍在，未手工绕过保护；大文件缓存已清。#1036仅本文及HANDOFF静态收尾，无功能或安装变化，不推送。
