# 2026-10-08 集中真机验收

本轮第二阶段有部分通过和可复现失败，不能标记整批验收通过。用户授权“已连接adb，开始验收”；范围从[唯一清单](Real_Device_Pending.md)的全部未通过项建立，按现有设备与用户操作条件执行。没有修改功能源码、协议、测试源码或驱动注册；没有使用子代理或推送。

## 版本、设备与资格

- 被测 main：`f10f37de1a98707973b084ec07752defe6ce172e`，工作区 `D:/tool/LinkOS`，开始时干净。运行输入与 2026-10-07 构建基线 `c82d5fff12d6cc574d45bbfbc0d38864c9720935` 相同；本轮 189 个 android/windows/protocol/scripts 已跟踪输入文件逐文件 SHA256 前后一致。当前映射摘要 `3926f3a6982c3f96502bddcac8d1ad8ad012493f80f4e8cdacd385272104f4c2`，算法/文件集合以本地 source-digest.json 为准，不与历史不同格式的映射摘要混算。
- 物理 USB ADB：`3EV0225618004634`，HUAWEI PLA-AL10，Android 12 / API31，1316×2832 / 560dpi，非模拟器。所有设备操作显式指定该 serial，没有重启 ADB 或修复驱动。
- 实体 LAN：手机 `10.234.49.17/16`，Windows WLAN `10.234.160.127/16`；桌面候选只列后者，排除本机 Hyper-V、VPN/虚拟及 APIPA 地址。
- 队列 schema v1/global-exclusive。恢复前票 #169：原 screen-integration 聊天已中断，构建日志已结束，进程/端口核对无占用，按 interrupted 关闭；保留该 worktree 所有改动，没有把其构建或投屏功能当作本轮 main 验收。
- 本轮 #170，owner `real-device-01a11aa8-20261008`，08:41:04–09:21:56 UTC；代码冻结，结束清理后 **failed** 释放。#171 仅维护本文、唯一清单、HANDOFF、RUNBOOK 和 workbook，静态核对并本地提交，不增加业务测试结果。
- 本地原始证据：`artifacts/real-device-2026-10-08/`（ignored）；缓存 `.builds/real-device-20261008-01a11aa8` 已清理。产物保留，日志、截图和摘要不提交。

| 产物 | 路径 | SHA256 |
| --- | --- | --- |
| 应用 Debug APK，0.1.0/code1 | artifacts/new-version-20261007/LinkOS.apk；标准 app-debug.apk 同字节 | 9ead37e55859e3aa0e21a515f968a0d09ddbe36e9c628ac60ad0277512e032aa |
| 本轮仪器 APK | android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | 2bf8a5f6971e935300d0b854a715669d3002af15104e93983c44030c27c66d62 |
| Windows release EXE | .builds/phone-peripherals/cargo-target/release/linkos.exe | 37a8944c49e46e8e493b4458001736f7c0a9cdd1db60ade2174dff24959f7731 |

已安装应用在本轮开始即与交付 APK 一致。桥接脚本按既有入口重新安装同版应用与本轮仪器包，正式可信记录保留。EXE 同目录的媒体桥接器与 DLL 保留；本轮没有注册摄像头组件。

## 构建与第一阶段

`rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-test-build` 成功（73 tasks，29 executed/44 up-to-date）。TEMP/TMP 指向本任务缓存，持独占票使用项目 Gradle 输出；应用 APK 摘要未变。日志 android-test-build.log 有 kapt 参数提示，本轮没有重跑完整 lint、core 或 Windows 自动回归。

没有启动 AVD，也没有新增第一阶段通过结论。运行源码未变，既有第一阶段证据仍按原范围引用[构建记录](New_Version_2026-10-07.md)、[Wi-Fi 过滤验证](Wifi_Physical_Address_2026-10-01.md)、[拍照/权限验证](Photo_Folder_Access_2026-10-01.md)及清单关联记录。构建与既有 AVD 结果均不代替下列真机证据。

## 第二阶段实际命令与结果

ADB 路径：`C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe`。以下命令从项目根执行，ADB 示例均带实际 serial：

```powershell
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell am instrument -w -r -e class dev.linkos.app.pairing.TrustMigrationDeviceTest,dev.linkos.app.pairing.TransportFailureDeviceTest,dev.linkos.app.pairing.PinnedTrustDeviceTest,dev.linkos.app.peripherals.PeripheralDeviceTest#unknownCapabilitiesAndUnissuedTreePermissionsAreRejected dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell am instrument -w -r -e class dev.linkos.app.ui.ModuleNavigationDeviceTest,dev.linkos.app.ui.InAppIslandDeviceTest,dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest,dev.linkos.app.clipboard.ClipboardDeviceTest#settingsAreAccessibleAndRemainOffByDefault dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell am instrument -w -r -e class dev.linkos.app.peripherals.SharedStorageDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint2-device-test.ps1 -Serial 3EV0225618004634 -SkipBuild
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint3-device-test.ps1 -Serial 3EV0225618004634 -SkipBuild
```

两桥接宿主使用既有 `.builds/wifi-physical-address/cargo-target`，CARGO_BUILD_JOBS=1、CARGO_BUILD_PIPELINING=false，项目便携 Rust 环境；SkipBuild 仍会构建/启动 Rust 宿主。测试临时身份与正式用户身份隔离。

| 真机仪器组 | 结果 | 证据 |
| --- | --- | --- |
| 临时 Room 迁移1、故障分类3、证书/地址固定2、未授权目录能力1 | 7/7 | system-instrumentation.txt |
| 模块导航3、应用内岛2、几何11、边线2、剪贴板设置1 | 18/19；密码取消断言失败 | ui-instrumentation.txt、key-ui-failure.png |
| 系统共享存储只读、跨设备拒绝、撤销、保护路径/规范化越界 | 1/1 | shared-storage-instrumentation.txt |
| Sprint 2 真实 Keystore/临时 Room/固定 TLS/错误 pin/重连/双方撤销 | Android 1/1，Rust 宿主1/1 | sprint2-wrapper.log、sprint2-instrumentation.txt、sprint2-host.log |
| Sprint 3 双向 100 MiB 实际文件校验 | Android 1/1，Rust 宿主1/1 | sprint3-wrapper.log、sprint3-instrumentation.txt、sprint3-host.log、sprint3-benchmark.json |

Android 合计 **29 项，28 通过/1 失败**，另有 Rust 手动桥接宿主2项通过。不能依据 adb/am 的进程退出码0忽略 `FAILURES!!!`。仪器里的参数化几何/Canvas/反射/临时数据库测试不等于完整实体手势、传感器或多厂商矩阵。

Sprint 3 每向 104857600 字节，双方实际保存内容 SHA256 `a772570f573ad404b04ac683c258453061bbe0c7f74f44dd49f677c7599bdea2`。手机→PC 24409ms（4.10 MiB/s）；PC→手机18430ms（5.43 MiB/s）；手机基线 PSS 68879 KiB，峰值79952 KiB。本轮未复现 #83 的240秒超时，没有源码修复，不能声称历史超时原因已定位。Sprint 2/3 分别使用临时 reverse 64044/59516，finally 删除；**这些吞吐结果属于 USB ADB 转发，不属于直连 LAN**。

## 普通实例、真实 LAN 与只读下载

因测试实例禁止物理蓝牙/只提供 loopback，本轮硬件联测在全局独占资格下使用普通实例，保留原用户身份。自有 PID29468，临时 WebView CDP 仅监听 loopback9248；通过实际 Tauri 命令和 ADB 当前界面操作，没有模拟在线设备。另一次普通 EXE 启动 PID26932 退出0，原实例继续运行及联通；这只覆盖本登录会话重复启动，跨会话/不同目录等仍待测。

手机已有两条“我的电脑”。保留另一身份 e1b92a6f…的记录；与桌面 c53070f1…匹配的记录从 `wss://192.168.43.93:53317/linkos` 改为当前 `wss://10.234.160.127:53317/linkos`，重试成功。该更新保留供用户在当前网络继续使用，没有解除用户绑定。实际会话 transport=Wi-Fi；真实 LAN 期间 reverse 列表为空。

- PC→手机 `LinkOS RD170 PC to phone LAN ✓ 2026-10-08` 显示 delivered，手机→PC测试文本显示 received/已送达。
- PC→手机中文名 `rd170-lan-中文.txt`，64字节，正式接收目录实际落盘且哈希一致。
- 手机专用 `zz-LinkOS-RD170/rd170-phone-original.txt` 经根节点/目录能力/fetch 下载至电脑正式收件目录，64字节；手机源与电脑收件 SHA256 均为 `81a244431b892eb61792e49b004b49cf3875b7b56ffea25c3ce7ff03ab27f484`。编辑另存电脑副本后原件哈希仍相同；副本摘要 `7faeed8a248ff8864ddebfe9cb3982980ead646b91cda96a87c3308d8a44efd1`。
- 真实 UDP 五位密码：桌面生成单次票，自动输入真实手机界面并点击绑定，同一正式身份重新认证成功；桌面 qr_expires/key_attempts_remaining 变为 null，绑定后测试消息再次 delivered。密码/QR未写入证据文件。这里只验证一次正确 Wi-Fi 查询/消费，没有测错误/过期/耗尽/物理并发或 RFCOMM。
- 新认证会话使用上一会话文件 capability 被拒绝（“条目已失效，请刷新文件夹”）；关闭“向这台电脑共享所有目录”后 roots 返回空。不同真实电脑、SAF/cloud provider 与下载中撤销等仍未执行。

证据：lan-desktop-status.json、reconnect-now.json、physical-key-result.json、key-chat-old-capability-result.json、test-file-fetched.json、read-only-hashes.json、sharing-disabled-photo-final.json。协议传输和哈希通过不等于选择器、文件关联、剪贴板粘贴或更多显示环境通过。

## 失败、超时与重测入口

### RD-035：自动取消断言失败，手动当前坐标正常

ModuleNavigationDeviceTest 第119/152行断言 `Password dialog did not close after tapping Cancel`，同 #83 历史失败。测试前在旧进程暂停自动连接，但仪器启动重建 Application；失败截图背景为“暂停连接”，暂停没有跨进程保持，不能宣称自动测试运行在持续暂停状态。

本轮正常进程内，读取最新 XML 坐标：打开密钥弹窗、输入 `01234`（前导0保留）、隐藏键盘、点击当前取消、再次打开，弹窗确实关闭且 editable 内容为空。证据 manual-key-01234.xml、manual-key-cancelled.xml、manual-key-reopened.xml。这是 ADB 当前坐标操作，非用户手指操作；自动断言失败原因仍未定位，不能据此改为自动通过或确定产品按钮故障。

### RD-038：较大的目录列表失败

系统共享存储 roots 成功；list offset0 与25均返回 `手机目录读取失败，请重新授权或重试`。offset40返回23个条目并 completed，无 next；对应完整 peripheral_listing JSON 为3555字节。专用夹具子目录一条列表/fetch成功，权限和文件读取并非全面不可用。

只读源码定位：SharedStorageFolders 按50项/`PeripheralProtocol.listingFits`（entries允许60000字节）分页，而 PairingClient 的实际文本 send 要求不超过4096字节，PeripheralController.listing 还会添加外层 JSON。**响应大小与会话发送限制不一致是强相关推断**；本轮没有底层异常栈或修改源码，尚不把它当成已证实/已修复根因。

复测需在独立修复 worktree 对齐实际帧预算与分页契约，先第一阶段覆盖接近预算/超预算/长名/分页无遗漏，再以本机较大的根列表及 >50条专用夹具复验。不要通过继续开启权限来掩盖同一错误。

### RD-036–038：后台关闭时进入外设页断连

原手机后台胶囊开关=false，无 ChatService。真实 LAN 已连接后从聊天打开“手机外设与共享文件夹”，外设页变成“尚未连接电脑/连接已断开”，电脑同样 connected=false；重复观察一致。临时开启后台胶囊后 ChatService 实际运行，进入同页保持可信会话，根列表和专用文件下载可执行。

源码链支持该触发条件：MainActivity.onStop 调用 foregroundStarted(false)；LinkRuntime 仅以主 Activity 前台或 ChatService running 计算 active；PairingController.setAutomaticActive(false) 关闭连接。PeripheralActivity 未纳入该前台归属。**后台关闭时内部外设页的会话生命周期验收未通过**，不是单纯系统权限拒绝；临时开启后台只作为本轮继续测试条件。

后续按前台 Activity/后台服务职责修复，不强制用户开启悬浮胶囊才能拍照或浏览目录。修复后先做第一阶段生命周期回归，再测后台关/开、内部页面切换、系统选择器与后台实际停止。

### RD-037：未确认拍照正常超时，成功流程未测

桌面请求 photo `a338a34a349e01bbafcb4ffb7b41a4ec`，手机显示“打开拍照界面”，已向用户发出实际确认/快门操作提示。没有收到完成回复，未自动点击传感器确认或快门。请求最终 failed，detail=`手机请求或媒体输入超时，已停止`，无文件/剪贴板提交，没有启动 CaptureService。此结果仅覆盖等待用户确认超时退出，**不是物理 Camera2 不返回 JPEG 的15秒超时复现，也不是拍照成功**。

等待期间 fetch 返回“已有同类请求，请完成或停止后重试”；photo 终态后重新 fetch 正常完成。用户可在下一张真机票重新请求并确认/拍照，核对真实照片、相册、电脑图片/文件粘贴与后台入口。

## 权限、系统组件、视觉与未执行范围

用户回复“没地方开启”后，实际打开系统页面：

```powershell
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell am start -W -a android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION -d package:dev.linkos.app
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell cmd appops get dev.linkos.app MANAGE_EXTERNAL_STORAGE
```

华为 AppManageExternalStorageActivity 真实显示蓝色开启开关；appops为 `Uid mode: MANAGE_EXTERNAL_STORAGE: allow`，外设页和 SharedStorageDeviceTest 的 Environment API 也确认已开。没有用 ADB 授予或切换特殊权限。先前将 dumpsys 中 manifest 的 granted=false 当作特殊权限未开不准确，已向用户纠正；真实状态不能仅凭该字段判断。系统特殊权限仍需用户确认。

电脑组件检测：媒体 helper可用，虚拟音频输出列出 CABLE Input/CABLE In 16ch；camera=false，提示未注册。没有安装/注册、启动音视频采集或进行会议/录音；真实摄像头/麦克风、声音/回声/延迟均未通过。Windows 蓝牙当前不可用，detail为请先开启电脑蓝牙；本轮没有切换系统蓝牙/Wi-Fi、建立 RFCOMM 或做多硬件射频矩阵。

只读 UI 审查使用 ios-hig-design、widgetkit、activitykit 和 avoid-ai-design detect 的适用原则。实际预览 desktop-lan.png、desktop-floating-expanded.png、periph-request.png、key-ui-failure.png 和系统权限页：本显示环境下主窗/浮窗消息、状态、输入和主要按钮可见，外设页请求/共享层级可读；手机左侧后台胶囊遮住了外设页局部文字，仍需四边/拖动复核。没有改 UI，也没有把截图静态外观或 Canvas 仪器当作完整动效/真实触控验收；IME、大字体、横屏、读屏、跨屏/DPI仍保留。

RD-002–005双通道完整矩阵、RD-008–012/015–018/025–027选择器/手势/显示、RD-020/021真实蓝牙多硬件、RD-031测试并存/跨登录会话、RD-033系统双向复制粘贴、RD-034运营商新SMS、RD-036会议/录音等未执行部分，逐项状态见唯一清单本轮覆盖表。没有读取短信或主动覆盖原剪贴板；没有把 AVD SMS/模拟 socket 结果算作这些项目通过。本轮 main 未包含独立投屏工作区代码，投屏不在本轮产物的可验收功能中。

## 清理与后续

- 手机后台胶囊、当前电脑所有目录共享恢复原false；Wi-Fi/蓝牙策略、共享剪贴板与OTP保持原设置，自动连接恢复可运行。保留有效的新 LAN endpoint 和原身份。ChatService/CaptureService无运行，临时 reverse空，未停 ADB server。
- Windows 先停止会话、再结束本票 PID29468及其 WebView；本票 Java/Kotlin守护 PID27136/2152结束。stop_session会持久化关闭两通道，退出后已恢复启动前 wifi=true/bluetooth=true/ip空的连接偏好，客户端不再运行。端口9248/53317/53318及宿主动态端口无占用。
- 自有手机夹具/收件、测试截图/临时 XML、电脑64字节收件、两份100MiB样本、桥接临时身份和任务缓存删除；保留交付应用、仪器APK、EXE/媒体组件与本地脱敏证据。清理命令中的 Windows Get-FileHash不可用产生提示；删除仅指向本轮固定路径，夹具/收件哈希已在传输步骤核对，最终存在性/进程/资源独立复查，不把该命令退出0当成逐文件哈希检查成功。
- resource-release-check.json核对189源码一致且无自有测试进程/端口；device-cleanup-settings.json、final-cleanup.json记录恢复/删除结果。#170 failed释放，#171只记录文档，最终提交以 Git 为准。
- 功能验收：部分通过、有失败及未执行；本轮无功能 diff，未新增解耦通过结论。后续修复需要独立 worktree、解耦约定与复查、第一阶段重新取号/通过，再更新对应真机版本，不持本票修复。
