# 手机复制操作触发胶囊同步

2026-10-23用户授权：无障碍识别复制后，仅现有胶囊短暂获得焦点同步文本、读取结束立即释放、不打开主界面。独立分支 `codex/clipboard-copy-focus`，基线 `8fe8155df474956b212703c56c9475e9626199ec`。不修改协议、Windows、身份或已确认的连接体验，不替换日常或发布。

解耦约定：无障碍只提供无正文、无重放的复制信号；ChatService拥有焦点和终止；AndroidClipboard和原Controller保留正文、共享授权、去重及ACK。无障碍观察不启动投屏、不新增节点树读取权。自动路径不调用openChat/startActivity，不展开或恢复隐藏胶囊。

实现提交 `d1b5de1dc14b8221824ffe3ee8bb9f3adc2e46b6`；第一阶段 #901 已通过并释放。维护入口为 `.agents/skills/linkos-feature-maintenance/references/clipboard.md` 的“无障碍复制触发胶囊”章节。

## 第一阶段与准确范围

- 官方 LinkOS_API36 / emulator-5580，Android16/API36，headless、无Qt宿主剪贴板桥；只启动/操作本轮AVD，不操作真实手机。JDK `D:/tool/LinkOS/.tools/java/jdk-21.0.12.1+1`，ANDROID_HOME为本机官方SDK，复用 `D:/tool/LinkOS/.tools/gradle-home` 依赖，所有项目生成物在设计worktree。
- `android/gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --console=plain` 成功。core144无失败；lint0错误、43警告及6提示（含已有弃用等），不是零警告。
- 安装本worktree双APK，`adb -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.clipboard.CopyGestureDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`：OK(2 tests)。原生实际焦点、跨UID复制事件及ClipData通过；共享使用明确的协议适配socket，不是认证电脑实收。
- 识别拒绝覆盖粘贴、已复制提示、选择变化、自身、密码、过期、重复；真实按钮复制后发送一次、返回来源App且LinkOS `read()` 拒读；相同文本不回传；无新复制且旧剪贴板为不同未发送文本仍拒发；关共享/隐藏不发、不恢复隐藏。自动路径全程不展开聊天编辑器，手动未共享时仍可展开/隐藏。
- `ClipboardDeviceTest#nativeClipboardWriteSensitivityAndProtocolGates`：OK(1 test)，保留原文本写入、敏感标记、防回传和关闭/断连门控，结束清空本轮AVD原生剪贴板。
- 实际截图已查看：来源App保持可见，左侧仅紧凑胶囊“剪贴板同步中”，未出现LinkOS主界面/聊天面板。此帧在适配器注入ACK后尚未重绘，不冒称已预览完成状态；注入ACK不代表真实电脑确认。应用widgetkit的紧凑信息优先级、activitykit的真实状态/终态与独立焦点生命周期、ios-hig-design的克制反馈；不变更原布局/动效。

9个变更运行/测试入口（LinkApplication、ClipboardCopyGesture、AndroidClipboard、ChatService、MirrorAccessibilityService、两资源、ClipboardSourceActivity、CopyGestureDeviceTest）按相对路径排序、`path UTF-8 + NUL + 原字节`串接SHA256：`6756ef963a18f17e50776084f6428c9769de3e913271564b972406e2509da2a1`。主APK SHA256 `46d6e2b7048705fa95c3176092ea36136b71f4070339ba8df3629266746f5ad3`，测试APK `a63082c3673f19d53831652c662b8efc26b59aab29a912932b655f65dc8d2617`。

## 失败与恢复

#900测试适配器误将SecureConnection.receive写为SessionFrame，真实接口要求String，测试APK编译失败，未跑设备；主APK/core已完成，清理释放后仅修正测试及加强旧内容/隐藏用例，重排#901。首条构建命令曾因嵌套PowerShell环境变量展开丢失而进入错误Gradle下载，停止自身wrapper后用单引号完整环境命令恢复；模拟器不支持-no-clipboard，改用headless避开Qt桥。

#901首次设备子运行的完整路径在启动MainActivity等待处失败，模拟器冷启已存在SystemUI/phone ANR，非复制断言失败；读取层级确认SystemUI对话框，选择Wait，主窗可正常启动后同APK完整重跑OK(2)，未改代码。首次安装请求发生于系统package服务尚未启动，待boot_completed=1后安装成功。所有失败保留为历史，不能用adb退出码0掩盖JUnit失败。

## 解耦与限制

限定解耦复查通过：事件筛选/延迟归无障碍服务；组合层只持单次监听者；ChatService拥有1200ms超时、取消和真实窗口焦点；AndroidClipboard校验新plain-text并复用Controller授权/epoch/去重/ACK。网络发送仍为原有有界异步队列；焦点不等待网络确认。未新增core到app/UI反向依赖、页面抓取、协议/持久格式或全局轮询。关闭、锁屏、失焦、拖动、隐藏、服务和无障碍销毁路径经源码复查；实体锁屏/OEM/真实IME和跨网络链路仍不能以本次适配器结果代替。

仅精确中英文复制按钮/有限控件类。无障碍事件是复制意图线索，并非所有App的复制完成证明；新剪贴板时间戳门控防止发送明显旧内容。自绘菜单、其他语言、键盘快捷键及OEM事件缺失仍可能需轻点胶囊。新增范围集中RD-089，待用户集中真机测试；不重开用户已确认的无关连接体验。

测试后停止本轮目标/测试App、恢复overlay app-op原default及无障碍原设置，清本轮设备截图/XML/剪贴板，关闭自启AVD；无自有测试端口。

## 合入与收尾

#902将main从 `8fe8155df474956b212703c56c9475e9626199ec` 快进到固定候选 `a72b1d3e7677947d936b8a47cc8cd55d41cbdac9`，实际HEAD、干净状态及运行输入diff一致后立即释放。测试候选未发生运行内容变化，复用#901；#903仅本记录/HANDOFF/workbook纯文档收尾，无新增功能验收，不推送、不部署/发布。

合入释放后，核对精确绝对路径、无Git跟踪/重解析点及自有进程已结束，删除本worktree的android/.gradle、.kotlin、app/build、core/build与本轮日志等4414文件/150,700,678逻辑字节；此前已预览的XML/截图2文件82,162字节及错误wrapper产生的用户默认.gradle中精确zip.part/zip.lck两文件728,901字节亦删除。共4418文件/151,511,741逻辑字节（不等同测得物理净回收）。共享D:/tool/LinkOS/.tools依赖、日常安装/数据和其他任务保留。

管理worktree已归档，附件为archived_worktree，原目录不存在且Git worktree登记已移除；保留Git恢复快照。原始日志、截图、报告和本轮APK已不可用，后续按上述源码与命令重新构建。真实手机/常用App/电脑实收仍待RD-089。
