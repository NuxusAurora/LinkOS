# 集中真机 ADB 预检 · 2026-09-29

## 候选与范围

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
