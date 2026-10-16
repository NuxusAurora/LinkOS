# Huawei 后台 Wi-Fi / 热点复测

2026-10-16：所属旧工作区释放，历史原文件已迁至上述稳定根，保持原相对路径；归档状态/清单及复跑限制见[归档记录](Seamless_Network_Recovery_Archive_2026-10-16.md)。本次没有重新执行功能测试。

## 版本与范围

用户接续原 USB 待连接任务，明确允许调试、开启后台胶囊/个人热点，并授权结束占用 LinkOS 端口的 WPS 云服务。被测实现 `ce5fa553c363efccaa6edf518ef2c0ad9efb8b7e`，候选 `3eeb3999810adb14ff20adc916a49cfa8dae1cd6`，独立 `codex/seamless-network-recovery`。本轮没有修改业务源码、协议或 UI。

实际目标 `3EV0225618004634` / Huawei PLA-AL10 / Android 12 API31 / user0；Windows 物理 WLAN。191 个源码/契约/配置输入逐项核对与第一阶段一致，LF 归一 SHA256 `c02164d2de7ea6d9b33751f438bb1469d6898acf105d059b5478d7d02179a0c7`。第一阶段自动、API36 与限定解耦证据沿用 [原记录](Seamless_Network_Recovery_2026-10-12.md)，本轮没有重跑构建或扩大解耦结论。

| 产物 | SHA256 |
| --- | --- |
| 手机同签名覆盖 APK | `0f0e22890ff45b37ec48b3ab788e2a80b4ec63f854dae842d8114627c6402063` |
| 保留的普通电脑 API EXE | `fe66c42f86b7af4337522e0c3c4be2caddbaf7b326d6b98ad2ee03da412f5b23` |

EXE 仍为 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`，本轮普通 PID39840；手机 APK 来自本设计 worktree 的 `android/app/build/outputs/apk/debug/app-debug.apk`。电脑内嵌手机升级 APK 没有重打包，不将本次 ADB 覆盖等同于产品升级按钮验收。

## 队列与部署

- 原 #264 来自已中断聊天；只读核实没有原 EXE、观察器、测试监听及 ADB forward/reverse 后，以 interrupted 关闭，没有依赖时间超时抢占。
- #265 同签名 `adb -s 3EV0225618004634 install -r <APK>` 覆盖成功，设备实际 APK 哈希已核对。手机原唯一可信电脑的编号/名称/公钥摘要 `80feb8e9c1ec06ac54631c79709635edd5f6e44bbbbdae5cc7f9a6aaf8a09ae8`、首次安装时间及其余偏好保持。用户在安装期间把 `background-enabled` 从 false 开为 true，辅助夹具的“所有偏好必须完全相同”断言因此失败；并非绑定/安装失败。该票如实 failed 释放，调整夹具只排除用户明确修改的背景开关，再取新票。
- 启动普通电脑时 53317 被 `wpscloudsvr.exe` / PID32128 的客户端连接占用，Wi-Fi API 返回409。用户明确授权后，#266 核对进程完整路径与端口所属，仅结束该 WPS 云服务；重新开启原 Wi-Fi 通道成功。没有终止其他 WPS 进程，没有修改 VPN/OEM/防火墙。
- #266 第二阶段全部计划执行完成，恢复与清理后 passed 释放。全程电脑使用 `scripts/desktop-api.py` 的真实 HTTP API，凭据不输出，没有 Computer Use。

## 实际结果

先记录普通 Wi-Fi 基线，再重复两轮 `CMCC-30-326-5G → 末光的移动设备 → CMCC-30-326-5G`。电脑仅临时关闭产品蓝牙通道；手机始终原 PID15409、Home 桌面、ChatService `isForeground=true`。实际物理 STA `wlan0`、热点 `wlan1` 与 VPN `tun0` 并存，系统配置未改。

切网使用原生 WLAN scan 与已保存配置的 `netsh wlan connect`；观察器每秒读取认证快照。恢复时要求当前 Wi-Fi 端点更新、原可信设备重新认证及新的 `last_seen`，并核对该普通 EXE PID 的实际 Established TCP。每段只发送一个专用消息，收到 delivered 后继续观察连续60秒；以下计时从发出 netsh 请求到首次观察到新认证，含系统换网和一秒采样误差，不是纯协议延迟。

| 场景 | 切网请求至新认证 | 恢复后的连续稳定 | 消息 delivered / 实际 TCP |
| --- | --- | --- | --- |
| 普通 Wi-Fi 基线 | 已连接起点 | 60.923秒 | 通过 |
| 第一次切热点 | 34.320秒 | 60.551秒 | 通过 |
| 第一次切回 Wi-Fi | 20.933秒 | 60.442秒 | 通过 |
| 第二次切热点 | 35.401秒 | 60.510秒 | 通过 |
| 第二次切回 Wi-Fi | 18.772秒 | 60.311秒 | 通过 |

五个电脑→手机专用消息均只有一条 delivered。用户在热点连接期间用后台胶囊发送“后台热点复测”，电脑真实 API 收到一次，确认手机→电脑方向。没有手改地址、点连接、重绑或重启手机应用来恢复网络。

电脑所有观察样本均一台原可信手机；手机安装前、安装后、第二次热点及最终 Room 快照均一台原可信电脑。手机稳定编号/公钥/名称及首次安装时间一致；实际原绑定认证支持原 Keystore 继续可用，没有导出密钥。电脑 DPAPI 原字节一致，可信编号/公钥/名称/权限一致，只有 last_seen 合法更新。

## 证据、复跑与清理

持久私有证据根：`D:/tool/LinkOS/.builds/old-worktree-release-20261016/seamless-network-recovery-preserved/.builds/background-retest-20261013/evidence`。`summary.json` 集中记录断言；`*-observe.jsonl`、`*-result.json`、`*-tcp.json`、`*-context.json` 对应每段原始观测；`phone-*-receipt.json`、`signer.json`、`source-check.json` 记录安装、可信及源码核对。数据库、APK、原偏好和身份备份留该忽略目录，不提交。

辅助命令在同根 `commands/retest.py`。先 FIFO 取号并明确上述真机，核对原安装/产物后执行 prepare/start/install；再次运行不能覆盖既有证据目录或重新安装已经更新的同版 APK。功能复跑执行 setup、`observe <唯一标签> [原已保存SSID]`、context；每段要求实际认证、TCP、消息回执及60秒稳定，最后 restore/final。电脑产品 API 是唯一控制入口，不以修改数据库替代用户设置或认证。新运行应分配新证据目录与票号。

观察器均正常退出，没有仪器测试包、测试实例、临时监听或 ADB forward/reverse。电脑已恢复原 Wi-Fi+蓝牙开启及原 CMCC 网络；手机保持用户开启的后台胶囊和热点。普通新版电脑/手机应用及既有 ADB 服务器留供用户使用。本轮独立 task-cache 未产生；接续原任务遗留的唯一 SQLite 临时 DLL 缓存核对绝对路径及归属后已清理，命令与必要证据持久保留。

## 限制与后续

本机后台自动换网与双向消息子范围通过，但恢复仍需约19–35秒，不能称为即时无感。锁屏、长时功耗、其他 OEM/网卡、文件、名称显示、投屏及其余异常矩阵没有在本轮复测；不将连接或构建结果当作视觉/动效验收。当前状态只维护 [RD-045/046](Real_Device_Pending.md)，历史 #253/#256 失败保留。
