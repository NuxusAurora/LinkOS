# 电脑本机 API 验证与普通部署

## 2026-10-13 证据位置更新

本轮历史 worktree 为下文记录的 `desktop-local-api`；#293 已将必要原产物、命令、日志和私有备份逐文件迁移到 `D:/tool/LinkOS/.builds/desktop-local-api-20261012`，182 项 SHA256 核对一致。下文证据根及 `real-device` 现以该稳定绝对路径为准，双 APK 单独保存在该根 `android/app/build/outputs/apk`，测试宿主仍在 `cargo-target/debug/deps`。管理归档状态/恢复入口见[归档记录](Worktree_Archive_Desktop_Local_API_2026-10-13.md)。原命令保留当时路径以便溯源，复跑须先调整历史路径并取号；本次未执行功能测试，历史验收结论不扩展。

用户2026-10-12要求电脑LinkOS提供API，并明确不用Computer Use；继续Wi-Fi/热点无感恢复与单设备目标。实现`13c860c95c8ca535316497905af26f69d519ff1d`位于`codex/desktop-local-api`，worktree `C:/Users/jacky/.codex/worktrees/desktop-local-api/LinkOS`，基线main `7b28a5fddab1c44588436b9f4d1c2d758cdcaa4b`。第一阶段通过后，#252将候选`a91ba63d0a75793b7e25e4d332a871309524602f`精确快进main，#253已部署普通电脑。**API部署、前台消息和单设备子范围通过；后台切热点未恢复，不能称无感连接通过。** 真实证据见末节，不由模拟器结果推定。

API复用现有SessionService/Chat：GET状态与最近200条聊天、PUT Wi-Fi/蓝牙通道、POST停止/可信设备消息。127.0.0.1动态端口、每进程256位随机令牌、当前用户DPAPI清单；严格Host/Bearer，拒绝Origin/重复字段/长度歧义/过限，不提供配对、撤销、权限、任意执行或采集。手机协议及Android生产代码未改。源码、契约、调用和维护入口集中[专用指导](../../.agents/skills/linkos-feature-maintenance/references/desktop-local-api.md)。

## 来源、环境与命令

同源被测工作树摘要`182ec6692068bd1c7fd9cfd51b70f81861b0f65903dbd89f6b476502195bcfd1`，266个Windows/Android/protocol/scripts输入，逐文件SHA256再汇总，LF归一；`source-before.json`与`source-after.json`一致。未把票据HEAD当成未提交实现摘要。

证据根`.builds/desktop-local-api-20261012`，独立cargo-target；临时task-cache测试结束已清理。portable Cargo/Rust来自main `.tools`，JDK21.0.12.1+1及Gradle共享依赖，npm11.16/node24.18。API36 B为官方Android16 AOSP x86_64，AVD `LinkOS_API36_B`/`emulator-5582`，Emulator37.1.11，D盘专用AVD。全部设备命令显式B，没有操作实体手机。

辅助命令保存在证据根`commands/check.ps1`、`run.py`、`bridge.py`、`exe-smoke.py`、`source.py`；不提交含临时端口/私有二维码或身份的输出。实际入口：

```powershell
rtk proxy python -B .builds/desktop-local-api-20261012/commands/run.py test
rtk proxy python -B .builds/desktop-local-api-20261012/commands/run.py android
rtk proxy python -B .builds/desktop-local-api-20261012/commands/bridge.py 250
rtk proxy python -B .builds/desktop-local-api-20261012/commands/run.py release
rtk proxy python -B .builds/desktop-local-api-20261012/commands/exe-smoke.py 250
```

test调用Python客户端测试、npm test、cargo test；android执行`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon -Pkotlin.compiler.execution.strategy=in-process`。release调用`dev.ps1 -Task windows-build -BuildOnly`，显式独立CARGO_TARGET_DIR及原已验证签名phone-package，包含原生桥/DLL、Tauri前端及custom-protocol发行EXE。`-BuildOnly`未替换或启动普通电脑程序。

## 结果与失败历史

| FIFO/范围 | 实际结果 |
| --- | --- |
| #248编译准备 | npm ci/build及cargo check --tests通过；发现ring旧比较函数deprecated后，在测试/AVD启动前not-run释放并换稳定HMAC验证，未将此编译当成最终行为测试 |
| #249自动回归 | Python客户端2、前端15、Rust library5+binary77通过，5个手动宿主ignored；Android core84无失败、双APK及lint通过，lint0 errors/21 warnings。当前API新增4个Rust测试包含真实TCP拒绝/取消、DPAPI、令牌多实例/重启、真实隔离服务通道与身份保持 |
| #249平台宿主尝试 | 辅助脚本错用LINKOS_BRIDGE_ROOT，而既有bridge_root读取LINKOS_BRIDGE_OUTPUT；宿主写到默认artifacts路径，辅助就绪检查失败，尚未启动instrument。宿主120秒超时并自清理，票如实failed释放；原B信任偏好恢复，host/B/端口已结束。不是手机认证失败 |
| #250同源平台重试 | 改正辅助env，运行已编译宿主测试EXE，避免与release构建的Cargo锁冲突。DesktopApiDeviceTest专用Room与Keystore真实TLS首次绑定，HTTP GET状态看到1个已认证Wi-Fi设备且无public_key；手机phone-api送达，HTTP POST api-reply被手机收到并由宿主看到送达回执。instrument1+host1退出0，原B信任偏好逐字节恢复，API清单删除 |
| #250发行构建 | 初次WIL下载网络失败。复制本机同版本包后独立校验固定SHA256 `b3e3ac9077c4f5f96bd8f90785bcae47bac6ba9688d896cd04422c8972ec5b2b`，原构建脚本再次校验；不改版本/锁文件。原生三组件/TS/Vite/Tauri release通过，Rust4个既有unused警告 |
| #250真实发行EXE | `--test-instance api-check-20261012`启动，实际main组合发布可调用API。关闭/恢复Wi-Fi、全停、隔离蓝牙与离线聊天409、重启令牌轮换、身份编号及identity.dpapi原字节保持通过。使用runtime精确PID/started_unix_ms合作退出，两轮exit0，runtime stopped/清单删除/原端口关闭；生产身份/信任文件摘要未变 |

客户端测试验证非loopback清单在解密/网络前拒绝、重定向不转发凭据。Rust拒绝测试覆盖错误token、Origin、Host、重复HTTP/JSON字段、未知字段、无效长度、chunked、过大body、HTTP版本/绝对路径/query、跨实例/旧令牌；错误请求不会调用后端。部分界限由解析器测试与代码检查验证，未把模拟器说成真实蓝牙或恶意网络全矩阵。

前期有一次只读PowerShell查询外层变量转义错误、Get-FileHash在该shell不可用；改用单引号完整命令及Python hashlib核对。未改变应用状态；不将失败输出包装为成功哈希检查。

## 产物SHA256

发行文件在证据根`cargo-target/release`，APK仅为B测试构建，未覆盖真手机：

| 文件 | SHA256 |
| --- | --- |
| linkos.exe | fe66c42f86b7af4337522e0c3c4be2caddbaf7b326d6b98ad2ee03da412f5b23 |
| linkos-media-bridge.exe | e5c8987a4edbee858ac9ff28ec48b027c9645e2b827a75a9560407fe51fdc7db |
| LinkOSCameraSource.dll | b941596a3bb7f174c60a703c26d662e9b634a5cb7233224e038b7b98918d7762 |
| app-debug.apk | 1d12f9bfa86a40d0a8986331dbe9abb40c1f1882b7f067e00a13671f079246c2 |
| app-debug-androidTest.apk | 856828c4de24f1d2f32172d7cfa2d2e6ec87ea60f62b633cb40acec9026bf77c |

## 限定解耦复查及清理

结论：**通过，本次diff和直接调用链范围**。HTTP层只管理解析/监听/令牌/有界子请求，以注入handler调用desktop_control；后者单向调用原SessionService/Chat，没有第二份连接/信任状态。Tauri五个通道命令同样调用共享适配，现有媒体/外设/文件调用只改变Sessions的共享所有权类型。DPAPI提取保留原加密格式，身份和API共同依赖无应用状态的下层函数；atomic_write只复用存储工具，不访问TrustStore。API启动失败不阻断原服务；退出先API取消/JoinSet回收、再updater/会话清理，drop也发取消。代码审查未发现本轮需修复的行为或安全问题；独立于功能通过作此结论。

证据为最终diff/新文件/直接调用方、4个API socket/共享服务测试、原TLS/双通道/隔离生命周期回归、真实API36消息和发行EXE两轮合作退出。未引入UI依赖到HTTP/系统适配、未向测试复制生产信任或私钥。取消中途的既有后端偏好写入仍采用原服务行为；HTTP不自动重试修改请求。

#250 passed前实际确认自身host/发行测试EXE/B AVD及5582/5583已结束，无ADB reverse；专用Room/Keystore由instrument finally删除，原B数据库/偏好逐字节核对恢复。自己的api-check profile和task-cache在验证绝对路径及非重解析点后移除，确认不存在；命令/日志/构建产物/必要私有备份保留证据根。普通应用及其他worktree未操作。

UI未新增/修改，未作本轮视觉/动效验收。实体蓝牙、OEM前后台、Wi-Fi/热点切换、真实消息/小文件及旧显示矩阵仍按唯一[真机清单](Real_Device_Pending.md)后续验证；本地API通过不能消除RD-045网络待测或RD-043历史热点失败。

## 普通部署及真实切网 #251–254

#251备份原普通EXE/桥/DLL及电脑身份、信任、连接偏好、名称，停止旧PID26364并确认53317/53318释放。#252干净main从7b28a5f精确快进上述a91ba63，同源输入保持。#253将上表三件Windows发行产物逐件SHA核对后部署至`D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release`，正常PID25204启动；实际API只监听`127.0.0.1:50792`（本次动态值，调用方不写死），清单/令牌未打印。手机仍Huawei PLA-AL10/API31、serial `3EV0225618004634`、61bf93e同签名0.1.1/code2 APK，没有重装、清数据或重绑。

真实证据保存在上述worktree `.builds/desktop-local-api-20261012/real-device`；同根commands的deploy/observe/switch-observe/phone-trust/background-receipt/deployment-receipt辅助脚本被忽略，不代替已提交调用客户端。每秒API状态及专用消息ack，明确serial的活动/服务/网络，Room/WAL稳定只读副本互相核对；私有信任副本/历史聊天/凭据不提交。测试暂通过API关闭电脑蓝牙以排除兜底，手机通道不改。

电脑原e1b92a6f…身份DPAPI与备份原字节相同，原可信手机5f15809d…编号/名称/公钥/权限保持。手机所有实际读取阶段Room quick_check正常、电脑记录1条，编号/名称/公钥稳定摘要均`0f76a78ba7adf788041c38d51d19a393a844d37d9a4ded748ff4f88081b151eb`；电脑每秒快照也始终1条。没有新增重复设备证据，未按名字/IP合并公钥。

| 范围 | 实际结果与计时限制 |
| --- | --- |
| 普通Wi-Fi起点 | 电脑10.234.20.120、手机10.234.49.17，同SSID CMCC-30-326-5G。起点手机前台com.gbox.android，45秒无认证；只用ADB将现有MainActivity带回前台，观察开始后1.078秒Wi-Fi认证、消息delivered，不是换网总延迟 |
| 用户第一次热点 | 用户确认“末光的移动设备”为热点；实际TCP Established电脑192.168.43.93/手机192.168.43.1，手机保存新路径，消息delivered、60秒已认证观察，两端各1条。观察在用户完成后开始，首样本已在线，不能把0.234秒说成切网延迟 |
| 第一次切回Wi-Fi | 每秒看到电脑地址更新，但USB掉线；重接时手机在USB设置页，现有LinkOS带回前台后另一观察器2.141秒恢复并送达。连续观察316.859秒间隔包含前后台与用户等待，不算纯网络耗时或后台通过 |
| 前台重切热点/普通Wi-Fi | 只用已保存两个netsh profile，无点连接/改地址/重绑。从新电脑地址出现到认证分别27.156及35.515秒，消息均delivered、手机保存新路径、两端各1条。Wi-Fi观察末尾在用户开启后台设置期间再次离线，不声称连续稳定30秒 |
| 用户开启后台 | 原background-enabled=false；用户在聊天页开启后发送“后台切网测试”，API看到incoming received。手机留Huawei桌面，开关true、ChatService isForeground=true，初始Wi-Fi已认证，不只是根据开关推定服务运行 |
| 后台热点失败 | 手机wlan0/Wi-Fi及wlan1/192.168.43.1热点并存，服务仍运行、全局restrict-background disabled。电脑实际切到192.168.43.93后，另110秒逐秒观察仍无Wi-Fi认证/无专用消息；Room原电脑1条。后台恢复失败，未改VPN/防火墙/OEM策略 |

辅助netsh报告热点不可用时，手机TetheredState仍在；Windows原生WlanScan返回0、有界等待后扫描重新出现该SSID，再切换成功。只说明本次刷新后网络可见，不推定热点曾关闭。[Microsoft WlanScan](https://learn.microsoft.com/en-us/windows/win32/api/wlanapi/nf-wlanapi-wlanscan)是调用依据；没有Computer Use。另一次只读命令误附无参数Get-Content，exit1无状态修改，已改用有效源码读取；文档补丁一度因行匹配失败整体未写入，核对diff为空后重做。

当前TrustedDeviceClient选首个Wi-Fi network且只查询其interfaceName，缺少热点与STA并存路径；这是下一轮需验证的发现边界缺口，**尚未证明是后台失败唯一根因**。原15秒WebSocket ping、备用蓝牙及5秒重试会影响等待；尚无实际控制通道异常栈，不把源码时序当作已证实根因。下一轮补有针对性诊断/回归，保留pin/签名/暂停/撤销语义。

#253整票failed关闭，API子范围通过保留。自有观察器exit0，无测试实例/AVD/宿主/reverse；手机临时XML已移除。API恢复电脑原Wi-Fi/蓝牙设置，connection-settings.json逐字节等于备份，电脑回普通Wi-Fi；三产物/DPAPI/可信公钥权限再次核对。普通PID25204及用户主动开启的后台服务留用，最终快照当时离线，不虚报恢复。备份/证据/产物保留，task-cache已清理；#254仅文档维护，不新增运行结论。不推送。真实小文件、完整OEM/锁屏/功耗/投屏/显示矩阵继续维护唯一RD-045/046等清单。
