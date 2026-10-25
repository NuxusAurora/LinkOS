# 设置开机自启动与 USB/无线 ADB 控制

- 请求：电脑设置增加开机自启动与ADB控制；用户确认包括USB和无线ADB投屏/鼠标键盘。基线main `3d624ea4c2122b493b13508a520b4b9c3c6a4175`，独立分支`codex/startup-adb-control`。
- 状态：第一阶段有效子范围通过，最终收尾票#1119；未更新日常安装/发布/推送，实体与实际键鼠未验收，见待测RD-101。
- 实现提交：`b85bfbefb40d12b85a6e12854dce757e699bc6f0`；唯一实体清单RD-101另作纯文档提交，保留明确实现版本，不把后续文档SHA当源码构建SHA。
- 入口、解耦约定及恢复命令集中[维护指导](../../.agents/skills/linkos-feature-maintenance/references/startup-adb-control.md)。
- 功能行为：startup保留历史默认、关闭持久；ADB缺省关闭，用户准备/刷新/选择/开始，无线显式配对与连接；关闭和退出结束自有控制，系统调试信任保持。未提供任意命令/路径或自动配对/控制。
- 静态/构建：TS/Vite、custom-protocol真实嵌入EXE通过（#1119）；最终EXE SHA256 `8b98bf3464b816a007d553c385052d6f10552d60d40ba5d7ea697ca839a0b5a1`。最终15项本轮代码/协议/脚本/测试输入摘要 `a2c8556b418d605d739519f96f250dcfb869a8420e381df41598db381083847e`。首次check的BOOL命名空间、Result/Arc所有权编译问题均已修复。既有未用代码警告保持，不运行无关重构。
- 自动回归：#1116 Node38通过；#1117 Rust库10+业务250通过、24项既有条件忽略；最后仅解锁判定改变后#1118相关5项通过，其余相同输入范围复用。包含偏好跨重启、独立HKCU测试键只删自身值、未授权/测试目标隔离、HTTP客户端独立线程加密provider、子进程取消及严格路由。#1119 Edge完整交互、未授权选项不可选、配对码清空、错误恢复、开始/停止、卸载后无轮询、360px/浅深/减少动态/44px触区和深色hover通过，截图已实际查看。
- 原生/API/虚拟机：Windows隔离`--test-instance startup-adb-test`（测试身份/动态端口）、官方LinkOS_API36 / emulator-5580 / Android16 API36。#1117实际固定官方scrcpy3.3.3 ZIP下载/公布SHA、提取、ADB设备枚举和真实SDL视频画面通过；关闭开关/退出均停止自有scrcpy。#1118在最终后端复验视频运行、无PIN熄屏自动停止、熄屏/关闭时拒绝开始、未知字段/任意shell路由拒绝、测试实例拒绝物理无线配对，以及开启偏好跨冷启但无自动下载/枚举/控制通过。服务为本次实现，最终#1119仅改CSS并重建嵌入资源，沿用不变后端结果。
- 失败与更正：#1116下载线程因reqwest rustls-no-provider缺默认provider而panic、准备态未回收；修复显式ring初始化及线程失败回收，#1117真实下载通过。Playwright `isDisabled()`对原生option返回false但DOM disabled/`:disabled`为true，改用实际DOM判定。#1117发现无PIN设备熄屏仍showing=false，最终同时要求SCREEN_STATE_ON/INTERACTIVE_STATE_AWAKE，#1118正反路径通过。早期夹具未带phone-shell而深色未生效，#1118修正；实际视觉又发现深色hover白底白字，#1119局部样式与对应断言通过。#1117释放后emu kill已返回但qemu31516延迟退出，曾用外部阻塞#1暂停授予；确认精确PID已不存在后解除，未继续业务测试，不将停止请求当实际退出。
- 限制：桌面实际鼠标/键盘输入未形成可靠通过证据（原生捕获/前台窗口在交互中变化，已停止该输入尝试）；不得把scrcpy默认支持、画面显示或模拟夹具当作实际输入通过。实体USB授权/物理链路、无线系统配对/连接/换端口、OEM keyguard输出兼容、中文IME/分辨率/DPI及自然登录启动均待RD-101。手机侧未改源码，不构建/覆盖APK。
- 解耦复查：通过，限startup→注册表/偏好、Hub→固定工具适配器、Tauri/API→同一服务及设置UI直接调用链。UI仅草稿/快照，状态/取消/线程/PID归Hub，Run项归Startup；与LinkOS会话/投屏/信任存储无反向引用，不添加通用shell/路径或隐式设备选择。必要保留全局Windows用户ADB服务与系统调试密钥，不假称关闭开关撤销系统授权。
- 设计实际应用：已读ios-hig-design及components、avoid-ai-design及目录/方向参考，按现有设置分组、系统字族/语义色、44px控件、标签可点、键盘焦点、减少动态与可折叠无线字段落实；限定适配评分8/10，独立屏幕阅读器/真实高DPI与OEM输入未验收。无新增装饰或长引导文案。
- 复跑：先FIFO；`npm test`/`npm run build`、`cargo test --offline --manifest-path windows/src-tauri/Cargo.toml`与`cargo build --offline --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml`，CARGO_TARGET_DIR独立；Playwright入口/环境见维护指导。正式实例只操作实际手机，测试实例仅显示官方AVD，不能拿私有网实体地址绕过测试边界。
- 合入：#1120将固定候选`49e5b4aa479b777b5d1cac8e398f009e5c252275`从main `3d624ea4c2122b493b13508a520b4b9c3c6a4175`快进合入；实际main指针、干净状态和全部22个改动文件按Git清洁过滤后的blob逐项一致，未重跑无关构建，合入锁已立即释放。#1121只做四文档收尾，不改变受测代码。
- 清理：已删除D:/tool/LinkOS/.builds/startup-adb-control-20261024（8291文件/8,131,719,754逻辑字节）、本任务Windows虚拟化隔离profile及官方组件副本（217文件/33,143,704字节）、本任务windows/dist（17文件/241,283字节），合计8525文件/8,165,104,741逻辑字节；逐项不存在已核验，原始包/截图/日志/清单/诊断脚本不再可用。只解除自有.tools/node_modules junction，共享目标保持；日常安装/用户数据/真实手机未清理。无自有客户端/scrcpy/模拟器/Vite占用。管理归档返回“The task's primary checkout cannot be removed.”，因此C:/Users/jacky/.codex/worktrees/startup-adb-control/LinkOS的干净小型源码与Git登记保留，不通过手工删除绕过保护；实现和实体清单已在main，活动workbook登记已移除。
- 第二阶段：自然登录启动、系统启动禁用、实体USB授权、Android11+无线配对/换端口/网络、厂商锁屏/输入/Unicode/显示比例统一进入Real_Device_Pending。未测不作通过。
