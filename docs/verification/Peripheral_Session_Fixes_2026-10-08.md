# 目录文本预算与内部外设页生命周期

2026-10-16归档补充：所属聊天已通过#379管理归档旧checkout；本文原artifacts、Android outputs/reports/test-results及Windows dist/gen现按原相对路径保存在D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved，外部Rust残留探针在同根external-cargo-target。102个原文件SHA保持，源码/原验证结果不变。本文命令与旧路径记录当时上下文；管理回执、恢复边界及当前读取位置见[释放记录](Old_Worktree_Release_2026-10-16.md#peripheral-session-fixes所属聊天归档完成379)。

## 版本与变更

基线main `333315c8621201750a9dd4a3df0b46c2c008ac8b`，独立分支`codex/peripheral-session-fixes`，工作区`C:/Users/jacky/.codex/worktrees/peripheral-session-fixes/LinkOS`。实现`69f887cb14522b1a322f956c4fd7956895c20c0b`；仅修复#170复现的大目录失败与关闭后台胶囊时进入外设页断连。

旧listingFits按entries 60000B估算，PairingClient/BluetoothClient实际send≤4096B，且旧估算不含外层。#187红灯7项中2项失败，证明原代码会接受超大目录响应。现在同一JSON编码器计算完整UTF-8帧，预留最大next字段并限制50项；两种目录适配器复用预算，roots也分页，电脑根层“加载更多”消费roots offset。Rust收取控制文本同样限制4096，共享listing向量同步两端/生成器。未扩大传输帧上限、权限或能力范围。

LinkRuntime按页面owner集合计算前台，MainActivity和PeripheralActivity在start/stop/destroy分别登记/释放；系统选择器/授权期间暂留各自owner。全部页面离开且ChatService未运行时500ms后关闭，页面重建/新页面或服务开始取消旧关闭任务。PairingController仍只接收活跃布尔值，采集仍需手机确认。

## 第一阶段证据

官方LinkOS_API36 / emulator-5580，AOSP Android16/API36，1080×2400/420dpi，WHPX，headless。共享队列v1，全部测试全局独占，产物在本worktree；Rust独立`D:/tool/LinkOS/.builds/peripheral-session-fixes/cargo-target`，从现有目标复制已编译依赖后只写独立目录；Gradle下载/工具缓存复用D:/tool/LinkOS/.tools/gradle-home，在FIFO内串行。

| 票/范围 | 结果与证据 |
| --- | --- |
| #187红灯 | PeripheralControllerTest 7项、2个预期失败；完整帧预算及超大列表发送前拒绝断言。日志red-core.txt。初始PowerShell组合命令变量展开错误导致登记未及时完成，按既有占用补登记；后续延后生成的#188未执行测试，以not-run关闭，保留队列审计 |
| #189静态/自动/构建 | core **63/63**、前端2/2、Rust41/41（4手动宿主ignored），两APK构建；lint0 errors/18 warnings/3 hints。原票note core65为计数笔误，以XML统计63为准。android-check/frontend-test/frontend-build/rust-test日志 |
| #189 AVD目录/导航 | PeripheralDeviceTest 2、SharedStorageDeviceTest 2、ModuleNavigationDeviceTest 3，OK(7 tests)；65个真实共享存储文件连续分页、完整响应≤4096B、不丢/重复，跨电脑/撤权/失效/越界链接保护、导航/草稿/密码取消通过 |
| #189实际桥 | Rust宿主照片哈希/解码/原子接收、无授权roots及伪造capability拒绝通过；Android仪器后续10s等待超时，没有阶段标识，故本票failed。bridge-host-189.txt/bridge-device-189.txt/bridge-logcat.txt保留 |
| #190最终复验 | 仅Android桥测试加入等待阶段及快照诊断，运行源码未变；重新仪器APK/lint成功。实际Camera2/pinned TLS/JPEG传输仪器OK(1 test)，宿主1 passed；背景胶囊关闭、主页→外设页、旋转、SAF选择器/取消、返回、再次进入都保持认证连接；Home离开全部页面后断开/采集释放。bridge-device.txt/bridge-host.txt；#190 passed |

首次桥超时在诊断版本中未复现，不能确认原等待阶段或声称消除了该间歇超时根因。保留awaitStep阶段诊断供后续定位；最终通过仅覆盖上表实际行为。#189其他已通过项目的运行代码在#190未变，因此按相同输入范围复用。

实际命令从本worktree执行，先取号；任务命令副本保存在本地artifacts/peripheral-session-fixes/commands，不提交缓存脚本：

```powershell
rtk proxy python -B .agents/skills/linkos-test-queue/scripts/reserve.py request --owner peripheral-session-fixes-20261008 --scope "第一阶段：目录分页与生命周期" --command "两端回归、emulator-5580目录/真实TLS桥"
# 设置本项目便携JAVA_HOME/ANDROID_HOME/GRADLE_USER_HOME后，在android目录：
rtk proxy ./gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --console=plain --offline --no-daemon
# Windows目录，独立CARGO_TARGET_DIR及现有便携Rust：
rtk proxy npm.cmd test
rtk proxy npm.cmd run build
rtk cargo test --manifest-path src-tauri/Cargo.toml --offline
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 install -r -g android/app/build/outputs/apk/debug/app-debug.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 install -r -t android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 shell appops set dev.linkos.app MANAGE_EXTERNAL_STORAGE allow
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.peripherals.PeripheralDeviceTest,dev.linkos.app.peripherals.SharedStorageDeviceTest,dev.linkos.app.ui.ModuleNavigationDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 shell appops set dev.linkos.app MANAGE_EXTERNAL_STORAGE default
# 隔离LINKOS_BRIDGE_OUTPUT、PORT=0，读取实际QR端口后同端口reverse；QR私有交付，不打印。
rtk cargo test --manifest-path windows/src-tauri/Cargo.toml --offline android_peripheral_host -- --ignored --nocapture
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.peripherals.PeripheralBridgeDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

## 摘要与清理

#189 git跟踪android/windows/protocol/scripts共189文件SHA映射摘要`bfa7ea0787ae3f15797c367cb1f55935f41806bbf2a405764b291e2c66e48c7d`。最终映射`c8c35a8e95bbd07eb1ed3630dcc0258476a79d91a09ba49b4295f809e7b51d95`，唯一差异为PeripheralBridgeDeviceTest诊断；方法为逐文件SHA→按路径排序紧凑JSON→SHA256。原始before/final映射及summary.json在本地artifacts。

应用APK SHA256 `99a9464c16409e9ce95f124845c955e810e40bc855c76911bcd6826098fdb3bb`；最终仪器APK `ea90953cd51f7d1d30454e373cba4f1b849805c163e5c0f90fe39d96f232ecc5`。保留LinkOS.apk、LinkOS-androidTest.apk及截图/日志/照片接收回执，临时接收JPEG已清理；Windows只构建前端和Rust测试程序，未构建/替换正式EXE，真手机未安装。原2026-10-07正式程序及手机绑定未动。

每张测试票释放前结束自有Gradle/Java、Rust宿主及专用AVD，app force-stop，reverse为空，模拟器MANAGE_EXTERNAL_STORAGE恢复原default，二维码/临时宿主身份/设备QR/JPEG清理。只保留本轮忽略的截图/日志/接收回执，不提交密钥/二维码/生成输出。#190清理后立即提交实现。

## 结构与预览复查

解耦检查**通过（本轮范围）**：协议core统一预算/编码，不依赖Android系统/页面；SAF和共享存储适配器保持能力/权限归属。PhonePeripherals只组合roots分页/系统访问；WindowsUI只请求/读快照，没有手机原始路径。LinkRuntime拥有页面集合与延迟关闭Job，两个页面在销毁移除自己的owner；后台服务独立更新running；PairingController未新增Activity依赖。最终diff及直接调用方、取消/销毁/重建/服务停止路径已检查，真实TLS仪器验证退出清理。保留应用组合层既有Runtime组织与选择器暂留；系统选择器期间Home/锁屏、权限系统页/OEM进程杀死组合仍需真机覆盖。

UI使用ios-hig-design的原有语义字体/系统控件和导航上下文，avoid-ai-design以inside-design-system局部检查；根层复用原“加载更多”，没有新增装饰/布局。实际查看手机外设空态和真实模拟器相机预览，按钮与状态可达；页面可滚动。Windows布局未变，根层多SAF/卷的原生持续点击未预览。ActivityKit的终态/取消清理原则用于退出会话及采集的验证，未加入Apple API或改动胶囊动画。

第二阶段为[RD-036–038](Real_Device_Pending.md)待用户集中真机测试：华为原失败目录、真实相机快门/照片粘贴、驱动/会议、物理蓝牙、系统权限/提供器/多电脑和显示矩阵。模拟器Camera2与本机TLS不等于实体硬件/网络/剪贴板通过。

## 本地主线合入

文档候选`14b4dee18a3fefdfc0f5f67cb858e907d64ce4d6`包含实现69f887c、最终第一阶段证据及RD-036–038清单；FIFO #191 active/ready后重查main干净、无运行占用且为候选祖先，在D:/tool/LinkOS执行`git merge --ff-only 14b4dee18a3fefdfc0f5f67cb858e907d64ce4d6`，main由333315c精确快进为该候选，前后工作区干净，passed释放。

主线189个受测输入中185个原始字节摘要等于source-final.json，4个仅CRLF/LF差异：android/gradlew.bat、protocol/bluetooth-session-v1.json、protocol/peripheral-v1.json、windows/src-tauri/src/session_protocol.rs。设计worktree的189个文件仍与原始受测摘要一致；仅将CRLF归一为LF后，main与设计worktree全部一致。`git diff 69f887c HEAD -- android windows protocol scripts`为空；逐文件证据保存在忽略的artifacts/peripheral-session-fixes/main-input-comparison.json，保留原始受测摘要。没有为摘要一致而修改源码行尾，复用原第一阶段范围；没有新增设备测试或发布。

#192仅维护本节、HANDOFF和workbook记录，静态核对后本地提交，不推送。自有任务脚本缓存已移至忽略的commands证据并清理，独立cargo-target保留作项目构建产物/复跑依赖，不混入提交；设计分支/worktree保留。
