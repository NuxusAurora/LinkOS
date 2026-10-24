# APK 连接操作同行布局（2026-10-23）

实现 `78a40b4f17cf7593b6cfe3d33e339fcda1db49ee`，基线 `3c7deac7c1a743c2aaada42577432a0e2bf4dcf2`，独立 `codex/connection-inline`。用户要求 Wi-Fi/蓝牙在重新连接/正在连接右侧，同高且一行放下。

`PhoneLayout.kt::ConnectionTransportRow` 统一首页与 `PairingScreen` 设备管理布局：左侧重连动作/连接中/已连接，右侧两种通道；按钮48dp、8dp间隔，左侧弹性宽度，文本单行。原首页与管理重连启用条件分别保留；通道选中继续取认证快照，busy禁用。无协议、权限、持久化或连接控制器改动。

解耦约定与复查：只读PairingState及原回调→现有Runtime/Controller；新Row仅拥有布局，不启动网络、不持有任务/连接状态、不新增存储或服务。直接调用方首页与设备管理已核对，无反向依赖/共享可变状态；功能测试结果另记。

设计实际使用 ios-hig-design（语义色/短标签/触控）、widgetkit及widgetkit-advanced（紧凑布局/尺寸适配/明确操作）、activitykit及activitykit-patterns（真实快照状态/忙碌不可误操作）；avoid-ai-design按既有设计系统做局部核对，未新增装饰或介绍。仅迁移适用原则至Compose，不引入Apple API；不套用iOS平台API评分。

第一阶段通过：双APK独立编译；#1000/#1003 `:app:lintDebug` 成功（运行源码未变），#1006最终测试APK编译成功。官方 Android 16/API36 AOSP x86_64，LinkOS_API36/emulator-5580，1080×2400/420dpi。最终 `ConnectionSwitchDeviceTest` 两次浅色与一次显式确认系统uiMode=0x21的深色运行均 `OK (1 test)`：三按钮同顶/同高/不重叠，双向通道回调、忙碌禁用、320dp/1.3倍字体、已连Wi-Fi checked、设备管理同行通过。已查看深浅色首页窄屏/忙碌和管理截图；隔离UI夹具不写信任、不建立虚假在线会话。已连截图在等待checked刷新之前拍摄，仅是前一帧诊断图，不作为已连视觉证据；该状态由最终实际checked断言确认。夹具覆盖连接行，系统栏与完整Activity观感不在此截图结论内。

失败与更正：#1000新加isSelected断言失败；本地Material3 1.4.0字节码确认FilterChip为Checkbox，Compose UI 1.9.3委托将Selected映射checked。#1003首次被XML确认的System UI无响应弹窗挡住，选择Wait后同包重测，立即读checked仍失败；#1006补充有界等待实际checked后通过，确认另有快照切换/无障碍刷新时序，未改业务布局。早期标为dark的截图仍是浅色，不计深色；最终显式设置并核对0x21、冷启动后的深色截图才作为证据。失败票均已清理释放。

复跑：独立worktree以共享下载依赖、独立app/core build及本任务.builds目录执行 `:app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process`；FIFO后显式目标emulator-5580安装两APK，运行 `am instrument -w -r -e class dev.linkos.app.ui.ConnectionSwitchDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`。深色须核对实际uiMode，截图须查看而非只按文件名判定。

源码摘要：PhoneLayout.kt `882f29df2de5cf501d8bc6a6a82d2df38f3b8a70a5c6373a711f8a3a3828fe2f`；PairingScreen.kt `887e40b096fa4cc63994d6f1bb371973d323b62b246673de39b48a12f13cb624`；最终测试 `7f8bf7a70f76848de1104a14bde0d2a394034df08ce153754f590569738b1ea3`。APK SHA256 `c7a7e43fe4c6ec25da995363b2557bd50990f02064eaf3e7b43e2ea6a02eeee2`；测试APK `26409cfbe54f96fa7bba9feb07b4bd346468b2d34de7b282c33d6e3f87953cff`。

限定解耦复查通过：首页和管理只组合纯呈现Row、只读快照与原回调；各自原重连启用条件保留，无业务、权限、协议或资源生命周期耦合新增。真实蓝牙/双端/系统DPI及完整Activity观感仍待用户集中真机验收，见RD-094布局补充；不发布或替换日常安装。

收尾：本任务模拟器/测试/编译进程已结束、#1006已释放，设备自有截图与诊断已删，夜间原设置yes保持。本worktree的 `.builds/connection-inline`、Android app/core build、`.gradle`、`.kotlin`及误建的空`android/.builds`已逐项核对归属/无跟踪与重解析点后删除并确认不存在，共3645文件、147,254,595逻辑字节；原始APK/截图/日志/报告不再可用，保留本摘要和共享工具/下载依赖。

#1007已将固定候选574fc6e286e918b708aa57f14a962c6d59351033从3c7deac7c1a743c2aaada42577432a0e2bf4dcf2快进本地main，合后指针/干净状态及三份被测源码规范化内容一致，票已释放。合入前workbook仅CRLF变化、规范化与HEAD相同，刷新索引stat后无内容/暂存变化，没有丢弃他人内容。管理归档被“The task's primary checkout cannot be removed.”拒绝，未绕过保护；源码worktree `C:/Users/jacky/.codex/worktrees/connection-inline/LinkOS` 与分支保留，所有前述任务产物已清理。本轮不推送、不发布、不替换日常安装。
