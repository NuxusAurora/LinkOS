# 摄像头实时共享与麦克风真机验收（2026-10-17）

## 当前结果

用户明确要求先测试摄像头实时共享和麦克风，并随后授权代理用 ADB 操作手机应用内确认。第二阶段 FIFO **#444 以 failed 结束**：摄像头输入、短时后台、旋转期间传输和电脑停止清理子项通过；Windows 虚拟摄像头实际消费未取得帧证据；麦克风曾经送达 Windows 虚拟录音端，但持续输出两次失败。不能关闭 RD-051 或相关 RD-036/049/050 的完整音视频矩阵。此前系统相机 photo 和用户已确认的 RD-047 共享耳机结果保持。

本轮没有修改业务源码、重新构建、覆盖安装、修改驱动或推送。#445 仅用于文档静态核对与本地提交；不新增功能通过证据。

## 版本、环境与证据

- 源码 main：`d499355ceed577d61ea746f193de1ff9aba9ae76`；系统相机实现 `eb2384bbe872c91a64d6f253f73d5ba62283d22a` 已包含。当前 332 项生产/测试输入按 LF 归一后与 `source-434.json` 全部一致。
- 实际组合：`phone-package-434` / `delivery-434`。已安装手机 APK、电脑 EXE/helper/DLL SHA256 均与 `artifacts-434.json` 一致；没有仅按相同版本号推断。
- 手机：Huawei PLA-AL10，API31；ADB 每条命令显式使用 `-s 3EV0225618004634`。电脑：Windows 11，build 26300；Python 3.12.14。
- 手机 APK：`61658b6a4fc7706105beb72ed8be8180c59033b27a05285f0189b52b5a4f4dee`；电脑 EXE：`79146d0f5c50db2ed8374d7684e2de0e3984c24d59e78ff9224a7467baa185ec`。
- 证据稳定根：`D:/tool/LinkOS/.builds/camera-microphone-20261017-01a14d31`。入口 `acceptance.py`；结果 `summary.json`、`source-comparison-434.json`、`final-invariants.json`、各阶段 API/服务/进程快照与 FFmpeg 统计。身份、设备信息及包含其他应用历史的系统日志仅留 ignored 私有证据，不提交。

第一阶段复用完全同源的 #433/#434 已有结果；本轮没有重跑模拟器、自动回归或构建。技术统计不替代图像视觉、声音听感、延迟及会议软件验收。

## 预检与恢复

发现原全局独占 #442 未释放。读取原聊天 `01a14558-fa1f-7880-aa7a-585925189897`，其状态 idle、最后测试 turn interrupted、最后 API 命令已完成；核对无原 LinkOS、媒体桥、ADB 或 background-acceptance 测试进程后，按遗留中断恢复关闭 #442。未因时间长自动抢占活动测试。#443 仅登记本轮 workbook，之后重新取得 #444 的 active/ready 资格。

开始时电脑应用未运行、USB 无目标，先核对完整已安装电脑组合后正常启动。用户接回 USB 后，手机版本正确，但当时前台为微信且 LinkOS 进程未运行。通过导出的 MainActivity 打开应用后，原可信 Wi-Fi 认证恢复；没有重新绑定、修改网络或权限。摄像头/麦克风请求通过认证本机 API 发起，应用内“开始使用”按钮按实时 UI XML 定位后由 ADB 点击；本轮未遇到需要绕过的系统权限提示。

测试启动器的两处限制如实保留：初始辅助脚本将状态中的 `Wi-Fi` 误写成 `wifi`，断言在请求前停止，随后以实际状态调用同一 API；尝试 ADB 直接打开非导出的 PeripheralActivity 被系统拒绝，随后通过导出的 MainActivity 返回，未绕过组件边界。这些不计作产品故障。

## 摄像头结果

| 子范围 | 实际结果 |
| --- | --- |
| 手机确认、认证 Wi-Fi 输入 | 请求 `53652e3d9959688405f7de44b288258d` 进入 streaming，前台约 12 秒内 packets 216→264→314→362，约 12 帧/秒。手机 CaptureService 为前台服务。 |
| HOME 后短时持续性 | 独立 30 秒观察 packets 703→824→944→1064，未断开。只证明此轮短窗口。 |
| 横屏期间传输 | 保存原旋转设置，临时锁定 rotation=1；实际 SurfaceOrientation=1。8 秒 packets 1851→1899→1948，仍 streaming。没有取得输出画面方向的视觉证据。 |
| Windows 组件与枚举 | helper `--probe` 退出 0；DirectShow 实际枚举到 `LinkOS Phone Camera (Windows 虚拟摄像头)`。 |
| Windows 实际读帧 | FFmpeg 打开上述精确名称、输出到 null；首次 25 秒超时，独立诊断轮 12 秒也超时且未获 stderr/帧证据。该路径未通过；尚不能区分 DirectShow 消费兼容性、激活阻塞或媒体源缺陷。没有据枚举成功声称系统摄像头画面通过。 |
| 电脑停止与清理 | API 按准确 request ID 停止，终态 stopped，最终 packets=2102；CaptureService 退出、桥接进程结束、`state/camera` 无临时帧。 |

原手机旋转设置 `accelerometer_rotation=1`、`user_rotation=0` 已逐项恢复并读取复核。本轮未保存摄像头画面。

## 麦克风结果

实际 helper 枚举音频端 1 为 CABLE Input；请求将音频发送到该虚拟播放端，未选择真实扬声器或改变系统默认设备。Windows 消费端明确为 `CABLE Output (VB-Audio Virtual Cable)`。

1. 请求 `a1656dccf1fba067dab6e761c33a9353` 经手机应用内确认后 streaming；前台 10 秒 packets 1371→1622→1874，约每秒 50 包。
2. 用户按提示对手机发声。FFmpeg 在实际 CABLE Output 读取 10 秒并丢弃音频，仅保存 astats：463050 samples，整体峰值约 -30.31 dB、RMS 约 -59.89 dB，消费者退出 0。这证明本轮虚拟录音端收到非静音数据，不证明语音内容正确、音质、无回声或低延迟。
3. 首轮随后在 HOME 切换附近进入 failed，packets=2166，准确错误为“音频输出阻塞，请停止后重试”；手机采集服务随失败退出。首次失败与切后台接近，不据此认定为 OEM 后台杀进程。
4. 为排除仅由监听程序或后台引起，重新从原绑定恢复，保持应用前台，不启动 FFmpeg 消费者。新请求 `c0a837a5bd4f68d762c637243460c1d3` 已确认 streaming；再次检查时在 packets=549 出现相同输出阻塞错误，第二轮尚未执行 HOME。**前台、无外部消费者也能复现，持续麦克风验收失败。**

源码 `windows/src-tauri/src/media_bridge.rs` 使用 `sync_channel(4)`，音频 `try_send` 返回 Full 时产生上述准确错误；因此本轮已定位错误来自 Windows 音频输出队列饱和。使队列饱和的驱动/管道/调度或网络突发时序尚未定位，没有直接扩大队列、丢包或放宽预算作为修复。

## 清理、限制与下一步

结束时三项请求均为终态；手机无 CaptureService，电脑无媒体桥和 FFmpeg 进程，摄像头临时目录为空。ADB 临时 XML 已删除，未产生 task-cache 或录音文件；普通应用与 ADB 保留可用。电脑 DPAPI 身份、偏好配置摘要保持，API server ID、可信手机 ID 与授权字段保持。`trusted_devices.json` 字节摘要在认证后发生变化，开始前未保存全文，不能据此声称信任文件逐字节相同，也未擅自回滚动态记录。

未执行完整同时采集、手机侧停止/取消、撤权/断连、锁屏长时/OEM、Windows 会议软件或主观画质/声音矩阵。麦克风后台样本已处于 failed，不将其记录为后台通过。RD-051 保持“部分通过；系统摄像头消费待定位；麦克风失败待修复复测”，其余未覆盖项待用户集中真机测试。

后续先在独立设计 worktree 定位 Windows 麦克风输出积压，分别记录输入到达、队列深度/写入耗时与 helper/waveOut 完成时序，保留有界队列及失败清理；补可重现回归和第一阶段后再做实体复测。摄像头另用有界的 Media Foundation 消费者或明确支持该虚拟源的会议应用复核实际帧，不把当前 DirectShow 超时直接归因为某一模块。需要新增测试源码或修复时须关闭原票、冻结新候选并重新取号。

复测电脑操作仍优先使用 `scripts/desktop-api.py`；API request 的 `op=camera/microphone/stop`、`audio=1` 需根据**当次**设备枚举复核，不将本机当前音频索引硬编码为长期配置。手机确认仍走实际产品界面；已授权 ADB 操作不等于取消系统权限门控。
