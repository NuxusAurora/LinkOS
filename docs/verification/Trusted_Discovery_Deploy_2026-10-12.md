# 换网发现新版部署与重复绑定诊断（2026-10-12）

完整发行包已构建并覆盖部署到日常 Windows 和 Huawei。#244已通过产品入口移除手机未连接的旧c53070f1记录，保留当前e1b92a6f绑定；数据库及实际界面均只剩1条，冷启动后原Keystore/公钥认证的蓝牙连接恢复，电脑原身份/手机信任权限保持。重复旧记录清理子范围通过，双向消息/文件、投屏及完整Wi-Fi/热点换网矩阵仍未完成验收；#240被用户物理Esc中断，#241/#243 USB中断历史保留。

## 来源、构建与部署

- 实现 `7b915caa4f36c04c62e09801f4509359250b17a1`；复用干净设计 worktree `C:/Users/jacky/.codex/worktrees/trusted-device-discovery/LinkOS` / `codex/trusted-device-discovery`，HEAD `d2eb920a8f970de695bd54eda378759d11914e4e`。main 起始 `f12c141a58f86e07ccbf6a8fd4149c097c59cd15`，#238 登记后的 `6662186b65370c950c4aa4998ff871d2097f0a98` 只改 workbook。运行源码没有修改。
- #239 完整构建及签名/清理子范围 passed。`commands/build.ps1` 调用项目 `scripts/build-phone-update.ps1`，ReferenceApk 使用同机已部署诊断 APK。Android APK/lint、TypeScript/Vite、优化 Rust release、原生桥/DLL及 APK/官方 ADB 内嵌打包成功；不把本票当作新的虚拟机或真机功能通过。
- 258 个 android/windows/protocol/scripts 受测输入按 LF 归一后，设计 worktree 与 main 一致、构建前后一致，记录 `source-before.json` / `source-after.json`。第一阶段只复用相同运行源码的 #234 [既有证据](Trusted_Device_Discovery_2026-10-12.md)，本轮未重跑 core/前端/Rust/AVD 回归。
- 构建输出隔离在 `D:/tool/LinkOS/.builds/trusted-discovery-deploy-20261012-01a12f6e`。临时 Java/Gradle 工具 junction 仅指向既有 main 工具缓存；自有 Gradle PID 核对后停止，junction 已移除，其他工具/ADB保留。准确命令副本在该根 `commands/`，摘要在 `artifacts.json`。

| 产物 | SHA256 |
| --- | --- |
| `phone-package/LinkOS.apk` | `61bf93e9cc107f7fbf984efa776736ce48a1061e3b7b3d6fdd7bab0c1264cf1f` |
| `cargo-target/release/linkos.exe` | `a8df6e9c89acea8861551d508621c401a28f5257660dc4015da3f64abef8333f` |
| `linkos-media-bridge.exe` | `6deb639aa2f3dad461f82482b2579b74f62dad9fc58e187a1c872aa529f1a52b` |
| `LinkOSCameraSource.dll` | `7191f24c760c2b3b852383ca79fec9f4af980e2c9260ce8f20fa2a9ef3621203` |

#240 取得全局独占资格后备份三个旧 release 文件，再覆盖固定 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release`；普通 PID26364 从正常 TEMP 启动并响应，无 test-instance/CDP。电脑 `identity.dpapi` 与启动前信任字节保持，后续只读核对 DPAPI 仍相同。`desktop-deployed.json`、旧三文件/摘要保留在 ignored 证据根。

真实手机 Huawei PLA-AL10 / Android12 API31、serial `3EV0225618004634`、user0；`adb -s SERIAL install --user 0 -r` 返回 Success、MainActivity 启动 Status ok。APK 与原已安装包签名一致，覆盖后 base.apk 摘要与上表一致；原 firstInstallTime `2026-09-28 19:15:11`、ceDataInode `515924` 及启动前 Room DB/WAL/SHM 三文件字节保持。`phone-deployed.json` / 私有备份记录准确结果。版本仍 0.1.1/code2，是用户授权的同签名同版本覆盖；没有提升版本号、降级、卸载或清数据，不当作产品自动升级报价。

## 第二阶段实际观察

用户选择保留现有名称。用户确认两端同 Wi-Fi、前台准备后，手机显示“设备暂不可达，等待重连”，电脑可信手机显示未连接；Windows TCP53317/UDP53318正在监听，目标程序 Public 入站 TCP/UDP规则为 Allow。手机 ping 电脑无回复只证明该 ICMP探测失败，不单独认定客户端隔离或防火墙原因。没有 ADB reverse，不能把 USB 调试连接算作业务连接。

用户开启个人热点后，实际电脑 WLAN 为192.168.43.93、手机 wlan1 为192.168.43.1；尚未核对认证成功即收到用户物理 Esc。立即停止 UI输入，短命令/UDP套接字/uiautomator临时文件已清理，无自有测试实例、reverse、CDP或观察后台；普通更新应用留运行。#240按 interrupted释放，没有发送测试消息/小文件、投屏系统授权/停止或其他 Wi-Fi验收结论。

随后用户反馈“可以了”，最终澄清重复只出现在手机端。#241只读诊断时 USB inventory为空、指定serial不存在，当前手机数据库未读取；本票以 interrupted结束，等待用户重新连接后另领票继续。

已取得的局部证据：

- 普通电脑同一 PID26364/TCP监听，在热点192.168.43.93和随后普通 Wi-Fi10.234.20.120上，TLS1.3证书SAN随地址变化，SPKI身份均为 `e1b92a6f…`；DPAPI字节仍与部署前相同，电脑可信手机仍1条。
- 手机部署前私有快照只有1条 `c53070f1…`，“我的电脑”，旧WSS端点及蓝牙备选；其公钥摘要与记录ID一致。与生产证书的EC公钥点直接比较也不同，并非相同公钥不同DER编码。
- 原编号不匹配当前服务身份能解释旧记录为什么得不到对应发现回复，但还不能代替当前两条记录和重新绑定过程的核对。不得仅按名称、IP或用户可见“同一电脑”自动合并不同公钥、放宽 pin或删除另一条可信记录。
- TLS探针仅读取生产证书并比较公开SPKI，不发送WebSocket认证、凭据或业务消息，不改信任；准确脚本及脱敏结果在 `commands/duplicate-check.py`、`duplicate-241-*.json`。本地UDP辅助探针使用旧ID未得到回复，不能据此判定发现服务损坏，也不证明跨设备LAN不通。

## 失败、界面与范围限制

### 当前重复记录已清理（#243–244）

用户重新连接USB，明确反馈没有重新扫码/密钥绑定。#243读取Huawei user0当前Room，两条记录均通过完整性/ID公钥核对：旧c53070f1与当前e1b92a6f，名称都是“我的电脑”，蓝牙备选地址相同；e1公钥与当前生产TLS证书一致，旧公钥不同。部署前旧记录已存在，新增记录的创建过程没有观察证据，不将用户“未重绑”改写成手动绑定，也不据此假定后台自动授信。随后USB再次消失，前台检查在发送输入前失败，本票interrupted释放。

用户再次确认接好并保持USB、同意处理旧项后，#244先私有备份当前两条记录，实际连接页显示第一条旧记录“未连接”、第二条当前记录“已连接 · 蓝牙”。展开第一条详情，核对可见身份前缀 `c53070f110db003a`；辅助输入脚本每次重新读取前台和UI，只有指定旧身份可见且其状态未连接才允许点击唯一“解除绑定”。使用现有产品入口本机删除，没有数据库直接改写、扫码/密钥绑定或电脑撤销操作；当前连接保留。

清理后，原e1记录的ID、公钥、名称、主/备地址逐字段与清理前保持，仅允许lastSeen按认证更新。电脑DPAPI、原手机ID/公钥/接收权限保持、信任列表仍1条。随后 `adb -s SERIAL shell am force-stop dev.linkos.app` / `am start -W -n dev.linkos.app/.MainActivity` 冷启动，Status ok；手机自动恢复e1对应蓝牙原认证，Room再次核对只剩1条，实际连接页也只有一台“我的电脑 · 已连接 · 蓝牙”。最终截图已查看。当前连接证明保留的Keystore与电脑原手机公钥仍能完成签名认证，不是仅数据库条数判断。

准确操作/快照/截图保留在证据根 `action-244-*.json`、`duplicate-244-current/after/reopened-*.json`、`phone-cleanup244-*-private.xml/png`；`commands/cleanup-result.py` 比较清理前/后/冷启三份数据库、PC稳定字段及UI，`duplicate-cleanup-result-244.json`全部断言通过。首次冷启核对误用旧“全部信任不变”辅助断言，因本轮授权删除旧项而失败；改为保留e1逐字段一致、旧项消失和电脑信任不变，属于核对假设修正，不是应用回归失败。前台检查首次使用 `dumpsys window windows`未取得全局焦点而安全拒绝输入，改用 `dumpsys window`后有效；未放宽前台保护。

产品本机离线删除的通用提示会要求同时移除电脑端手机；本次当前有效绑定仍在线，不执行该提示对应的电脑撤销。重开后提示恢复为实际蓝牙连接状态。后续维护应区分移除旧电脑身份与当前电脑有效身份，不按同名/IP合并不同公钥。

自有短命令/证书套接字/远端UI临时XML结束；task-cache解析绝对路径核对在本任务根下后删除，回执确认不存在，非LinkOS系统快设的两份自有快照已删除。私有可恢复备份、命令、产物及必要证据保留。#244 passed只覆盖旧重复记录清理、持久化/冷启原认证蓝牙和单设备界面；普通两端留运行，无测试实例/reverse/CDP或后台观察占用。#245仅静态文档收尾、本地提交，不推送。

首次电脑部署辅助脚本因本机无 `Get-FileHash` 在替换前退出，旧电脑文件未改；手机安装命令已经成功执行。改用.NET SHA256后，重新核对原包/信任，完整替换与启动通过。构建清理脚本首次因数组嵌套未取到junction路径，修正后准确移除自己的junction；旧失败不隐去，不计为业务故障。

UI采用既有 ios-hig/avoid-ai-design detect、widgetkit/activitykit适用层级与状态原则，只观察已部署的聊天/连接页，未改UI。#240电脑1062×790连接/聊天离线状态、手机聊天等待状态实际查看；#244手机旧记录详情及冷启后的单设备蓝牙在线页实际查看，控件未见裁切。名称修改、热点在线、窄窗/DPI/IME/大字/读屏及投屏动效未验收。用户同步操作曾使状态过期：Windows输入被工具拒绝；一次Android点击后发现其他App前台，立即停止并删除自己的该次非目标截图/树，随后辅助脚本增加包过滤。不用该次截图作LinkOS视觉证据。

本轮无业务diff，协议/存储/生命周期约束没有新增变化；这里只读追踪了Identity、PairingController、Room主键与PairingScreen。固定ID及公钥决定可信记录，UI按ID读取，地址不决定记录主键；没有新增解耦审查通过结论，既有#234限定复查按原范围保留。

## 恢复步骤

1. 再次出现重复时另取FIFO，明确serial与当前用户，先比较每条记录及生产SPKI；不同公钥不能直接后台合并。只处理已核对的不再使用的旧记录，保留当前有效绑定和可恢复备份。
2. 若发现源码缺陷，先释放诊断票，再在设计worktree修复、第一阶段复验/登记后重新部署；不为本次历史数据清理生成无依据的源码补丁。
3. 双向专用消息/小文件、热点→普通Wi-Fi的无重绑Wi-Fi恢复及投屏每次系统确认/两端停止仍按唯一 [RD-045/继承项](Real_Device_Pending.md)继续，逐项记录真实版本及结果；冷启蓝牙认证通过只证明其对应子范围。

私有数据库/身份备份、APK/EXE、命令和观察回执保留ignored证据根，task-cache已清理，当前任务活动登记结束。#242为等待期间文档登记，#245为清理完成后收尾，均不增加未覆盖网络/业务/投屏测试结论。
