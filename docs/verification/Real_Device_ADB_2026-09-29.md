# 集中真机 ADB 验收 · 2026-09-29

## 第二次启动 · #83 实际测试

用户重新提供同一地址 `10.234.96.191:5555` 后，本次 connect 返回 connected；本批 main 为 `cc12209929e6a4d8059394737491cb013cabc5a4`，产物工作区/候选仍为 `C:/Users/jacky/.codex/worktrees/pairing-key/New project 7` / `bb420aa0f8524c0371ad7869264e64eaaad4b0ac`，实现为 `4e4c11e8af248f9937aa1971f533a0e9977ab527`。git diff 仅列五份文档，两工作树起止均干净；下方三份产物摘要再次核对与第一阶段 #77 一致。第一阶段证据沿原范围复用，未重新运行整套单元回归或构建 APK/正式 EXE。

设备经显式目标 getprop 确认：HUAWEI PLA-AL10，Android 12 / API 31，ro.kernel.qemu 为空；1316×2832、560 dpi，字体比例 1、动画 1/1/1、user_rotation=0 / accelerometer_rotation=1。更新安装两 APK 成功；versionName=0.1.0 / versionCode=1，原数据保留。本批仅这一台物理手机；模拟器未参与本批验收。

共享 FIFO schema v1，owner `real-adb-20260929-01a0-run2`，#83 在 active/ready 后于 10:24:53–10:37:34 UTC 执行，代码冻结；结果 **failed**。本地独立证据在 main 的 ignored `artifacts/real-device-2026-09-29/run-83/`。

### 自动仪器与实际范围

| 入口 | Android 项数/结果 | 证据范围 |
| --- | --- | --- |
| TrustMigrationDeviceTest / TransportFailureDeviceTest / PinnedTrustDeviceTest | 6/6 通过 | 临时真实 Room v1→v2、保留记录/双地址；故障分类；平台证书反射地址拒绝。不是硬件双通道选路验收 |
| ModuleNavigationDeviceTest | 2/3 通过 | 两模块/草稿/设置及聊天 Intent 通过；密码取消断言失败 |
| InAppIslandDeviceTest | 2/2 通过 | 真机前台蓝圈像素运动/连接入口、装饰边界和终态清除；无真实在线传输状态通过声明 |
| IslandGeometryDeviceTest / IslandBorderDeviceTest | 13/13 通过 | 11 项布局/窗口注册及两项绘制；大量几何输入是测试参数，不能据此声称物理屏幕旋转、折叠、四边实际手势或不同 OEM 全部通过 |
| ClipboardDeviceTest#settingsAreAccessibleAndRemainOffByDefault | 1/1 通过 | 设置可达；未改原剪贴板、未跑 socket 替身或 SMS 测试 |
| sprint2-device-test.ps1 / PairingDeviceTest | 1/1 通过，Rust 宿主另 1 通过 | 手机真实 Keystore、临时 Room、固定 TLS、错误 pin 拒绝、持久化重连、双方撤销；localhost+ADB reverse 路径 |
| sprint3-device-test.ps1 / TransferDeviceTest | 0/1，失败 | 100 MiB 双向测试等待 240000 ms 超时；runner 总时长 297.105 s。没有完成指标或收件哈希证据 |

Android 合计 **27 项：25 通过、2 失败**。系统组输出 OK (6 tests)，界面组 19 项/1 failure；两桥接分别 OK (1 test) 与 FAILURES。原始 instrumentation、宿主日志已保存在 run-83 的 system-instrumentation.txt、ui-instrumentation-final.txt、sprint2-*、sprint3-*；界面记录保留最终失败输出，不以 ADB 退出码 0 判断通过。

实际入口（均显式物理 serial；桥接从产物 worktree 运行）：

```text
adb -s 10.234.96.191:5555 shell am instrument -w -r -e class dev.linkos.app.pairing.TrustMigrationDeviceTest,dev.linkos.app.pairing.TransportFailureDeviceTest,dev.linkos.app.pairing.PinnedTrustDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
adb -s 10.234.96.191:5555 shell am instrument -w -r -e class dev.linkos.app.ui.ModuleNavigationDeviceTest,dev.linkos.app.ui.InAppIslandDeviceTest,dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest,dev.linkos.app.clipboard.ClipboardDeviceTest#settingsAreAccessibleAndRemainOffByDefault dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
scripts/sprint2-device-test.ps1 -Serial 10.234.96.191:5555 -SkipBuild
scripts/sprint3-device-test.ps1 -Serial 10.234.96.191:5555 -SkipBuild
```

### 失败、人工复核与边界

- 密码测试失败为 `Password dialog did not close after tapping Cancel`。失败图中弹窗仍在，输入为专用 01234。正常页面存在已绑定设备的自动重连周期，初次点密钥按钮时它会处于 disabled/busy；暂停重连后，以新 UI XML 的当前位置输入 01234、点击取消，弹窗确实关闭，重新打开文本为空，再次取消成功；结束恢复自动连接。manual-key-ime.xml / manual-cancel.xml / manual-reopened.xml 留证。自动取消失败没有通过重测，也尚未证明产品取消逻辑有缺陷；重连、键盘移动或测试时序的因果仍待定位。
- 文件曾观察到电脑专用 Received 下一个 3,670,016 字节 partial，随后目录为空；最后脚本超时失败。100 MiB 夹具 SHA256 为 `a772570f573ad404b04ac683c258453061bbe0c7f74f44dd49f677c7599bdea2`。未观察到完成/回传，不宣称双向吞吐或哈希通过。不能仅凭慢速/超时认定网络或协议根因。
- 第一遍 Sprint 2 脚本未继承 D 盘 target，触发了新的 debug 编译；未形成设备结果，确认所属隐藏宿主 PID 33368 后终止其进程树，脚本以未就绪失败退出。设置 CARGO_TARGET_DIR 和 CARGO_BUILD_JOBS=1 后，复用 D 盘已验证缓存，第二遍宿主及真实手机桥接通过。没有把编译输出算成实机通过。
- 启动独立正式产物 `--test-instance real-83`（自有 PID 3216），用 computer-use 观察原生聊天/连接页及小球/展开面板；没有复制正式身份。圆形可见、展开输入和动作可见。自动标题拖动前后窗口矩形相同，随后用户明确回答“可以移动”；仅人工拖动的当前显示环境通过，跨屏/DPI/边缘和在线组合待测。自动操作记录在 desktop-observation.md；人工答复记录在本段及对话中。
- 五位密码桥接脚本固定模拟器地址 10.0.2.2，剪贴板脚本固定 AVD/SMS 注入，本批未绕过约束使用。实体 UDP/RFCOMM 密码、正式 LAN/蓝牙聊天/共享剪贴板、运营商 SMS、相机/选择器、权限撤回/厂商后台和更多显示矩阵均未执行。

### 清理与记录

脚本及所有自有桥接宿主、cargo/采样进程退出；自有 EXE PID 3216 核对命令后停止，未结束其他客户端。物理 serial 的 reverse --list 为空；临时 QR、100 MiB 源、测试指标、专用临时数据库、设备截图/XML 已清理，专用接收目录为空。密码弹窗关闭，最终 XML 确认没有“恢复自动连接”暂停状态；原字体/方向/动画设置不变，没有授予 SMS 权限或改剪贴板。保留原 ADB 服务、已有 AVD、无线连接与更新后的正常手机应用。

#83 已 failed 释放。#84 仅维护 HANDOFF、RUNBOOK、本证据及唯一清单，静态核对后本地提交，不改运行源码、不推送。下一步先定位文件中断和密码自动测试失败；任何修复另按设计 worktree / 第一阶段规则执行，再重开受影响真机条目。

## 历史预检 #80 / #81 · 候选与范围

用户授权开始集中真机ADB验收，读取唯一清单全部未通过条目 RD-001–035。main为 `ea5c4ffee0b14004bd6d244ac19200c99ec4fc47`，被测产物所在工作区为 `C:/Users/jacky/.codex/worktrees/pairing-key/New project 7` / `codex/pairing-key` / `bb420aa0f8524c0371ad7869264e64eaaad4b0ac`，对应最终集成实现 `4e4c11e8af248f9937aa1971f533a0e9977ab527`。

已逐文件比较Git追踪的 android/windows/protocol/scripts，main与产物工作区仅做CRLF→LF归一后没有差异；产物实际SHA256与第一阶段#77相同。没有重新构建；原第一阶段证据仍限于[原验证范围](Pairing_Key_2026-09-29.md)。

| 产物 | 实际 SHA-256 |
| --- | --- |
| pairing-key工作区 android/app/build/outputs/apk/debug/app-debug.apk | 50df731a3c318e0f76bbc40857afa0fdd082b062124356e3b1a03666f2168006 |
| 同工作区 android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk | 8357ba491c8b721902a60b56f12119fc3410e87a5d9edf6f6e5ed3c33f17eaeb |
| D:/LinkOS-Builds/pairing-key/cargo-target/release/linkos.exe | d923da5c655bd307e5cea8a2550ffcc4b8c1dc7ae6d2bdf4d9c2e8ffc25f70e1 |

## 连接证据

- SDK ADB：`C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe`。`rtk proxy <ADB> devices -l`只列出emulator-5580；`mdns services`无无线服务。当前真实Android型号、OS/API、应用版本尚未经ADB确认。
- Windows只读枚举识别PLA-AL10、WinUSB ADB Interface、PnP问题码0；`scripts/repair-adb-interface.ps1`无开关检查的DeviceInterfaceGUIDs、DeviceInterfaceGUID及RepairMarker为空。没有修改注册或驱动。
- 用户选择无线ADB，提供 `10.234.96.191:5555`。电脑WLAN地址 `10.234.71.83/16`，Find-NetRoute选中直连 `10.234.0.0/16`。
- #80、用户确认同网络后的#81，实际命令均为 `rtk proxy <ADB> connect 10.234.96.191:5555`，输出cannot connect及Windows超时10060。进程退出码0并不表示连接成功。
- #80额外TCP检查：socket.connect_ex、5秒超时，返回10035，未建立连接；一次ICMP请求超时。ICMP结果不能单独判断手机是否在线。只读Get-NetNeighbor存在该IP条目，后续文本状态为Stale；缓存条目不证明当前主机或5555端口可达。
- 用户随后提示手机可能已换IP。地址过期、ADB服务未监听、网络过滤等具体原因尚未确定，需手机当前地址/开启状态才能继续定位。

## 票号、结果与清理

owner统一为 `real-adb-20260929-01a0`，共享队列schema v1；#80 / #81各自在active、ready=true、退出0后尝试连接，代码保持冻结。

两票均 **not-run**：未安装APK、未执行真机功能仪器或视觉/收发验收。连接命令已结束，没有启动测试主机/EXE或新增reverse；保留原有模拟器及ADB服务。没有重启ADB、切换手机设置或修复USB注册。独立本地证据位于main的ignored目录 `artifacts/real-device-2026-09-29/preflight.json`、`attempt-80.json`、`attempt-81.json`，不入Git。

## 后续

用户确认手机当前Wi-Fi IP及实际ADB连接端口后，重新申请第二阶段测试票，连接成功并核对物理型号/系统后，安装上述#77集成产物，按唯一清单逐项记录适用测试。真实相机、运营商短信、射频/OEM、显示/辅助功能及异常环境需要各自条件和实际证据；本次没有形成任何真机通过记录。

本次文档在独立纯文档维护票#82下静态核对并本地提交，不改运行源码、不推送。
