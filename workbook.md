# Workbook

## task: shared-headphones-01a13497
- 负责人：当前共享耳机聊天，主代理
- 开始：2026-10-13T00:00:00-07:00
- 状态：主体已实施，准备第一阶段；用户选择双向可选、仅媒体声音混播，耳机AirPods Max（没有原生双源混播）。
- 为什么：耳机固定连接一端，另一端经可信 Wi-Fi 转发，避免蓝牙连接抢夺。
- 涉及范围：独立 codex/shared-headphones，main 基线3eeb3999810adb14ff20adc916a49cfa8dae1cd6；新增 audio-v1 契约、两端控制器/平台音频适配、共享耳机入口、回归及维护/运行/交接文档；不改通话、蓝牙配对及默认音频设备。
- 共享资源：Git refs、测试FIFO；.tools及windows/node_modules以junction复用主线依赖，Gradle/cargo下载缓存共享，测试全部使用全局独占票；输出在本worktree。实际测试取得资格后使用官方API36模拟器及隔离Windows实例，不操作生产手机/耳机。
- 独立缓存区：C:/Users/jacky/.codex/worktrees/shared-headphones/LinkOS/.builds/shared-headphones-20261013/task-cache；必要日志留同级，Rust/原生输出隔离在D:/tool/LinkOS/.builds/shared-headphones-20261013（C盘只剩约3.6GB，不使用其他任务target）。
- 当前改动/影响：新增协议/两端控制器/平台适配/UI/适用回归及维护指导；尚未运行验证，不声称功能通过。方案只复制系统允许的媒体声音，保留发送端播放；平台/实体AirPods听感边界见计划。
- 协作提示：保留现有换网等任务记录与所有其他worktree；主线不直接开发、不推送。职责/清理/兼容与验收写入docs/plans/Shared_Headphones.md。

## task: rediscovery-wifi-01a12f6e
- 负责人：当前Wi-Fi与热点切换复测聊天
- 开始：2026-10-12T05:35:00-07:00
- 状态：后台发现出口修复第一阶段#261通过，独立codex/seamless-network-recovery，基线main dc895eb；即将提交/登记真机清单，再验证Huawei后台切网。
- 为什么：用户要求Wi-Fi/热点切换自动恢复连接，并保持单一设备，实现无感连接体验。
- 涉及范围：Android可信发现/安全通道错误分类/自动重连与直接生命周期调用链，先定位后台失败边界，再以回归驱动最小修复；电脑使用既有API观察，不使用Computer Use。保持生产原身份、公钥、权限、显式暂停与撤销语义，不改OEM/VPN/防火墙；约定见docs/plans/Seamless_Network_Recovery.md。
- 共享资源：Huawei USB serial 3EV0225618004634、生产电脑53317/53318、真实WLAN/热点、蓝牙及桌面UI；每次实际操作持FIFO资格，保留身份/信任/权限。
- 独立缓存区：本worktree .builds/seamless-network-recovery-20261012/task-cache；命令/必要诊断/构建证据留同根。API基线证据仍留desktop-local-api worktree，私有数据不提交。
- 当前改动/影响：#249自动回归及#250 API36真实TLS/Keystore消息/单记录与发行EXE接口、重启身份/令牌和清理通过，源码摘要182ec669；测试profile/AVD/host/cache已清理。#247同网只读起点没有已认证连接、尚未切热点。生产为61bf93e APK/fe66c42f EXE及当前e1绑定；#253前台切网27–36秒、消息ack/两端1条，用户开启后台后热点110秒未认证，整票failed。原电脑通道已恢复，用户后台设置保留，自有观察器已结束；下一轮查清STA/热点并存和后台失败，不用Computer Use。证据集中docs/verification/Desktop_Local_API_2026-10-12.md。
- 协作提示：测试可能暂时切换网络及连接通道；不重新绑定、不清数据、不修改防火墙，其他worktree保留。

2026-10-12新版部署及手机旧重复电脑清理完成：#239完整发行构建/签名通过，#240普通两端覆盖及原数据保持，因物理Esc中断；#241/#243因USB不可用或掉线释放。#244通过实际产品界面仅移除离线旧c53070f1，保留与当前电脑公钥一致的e1b92a6f；冷重开后数据库与界面均一台电脑，自动恢复蓝牙认证，当前有效记录编号/公钥/名称/地址及电脑原手机信任/权限保持。用户表示没有重新绑定，新增记录创建过程未观察；不按名称/IP合并不同公钥。无业务代码修改，证据集中[部署诊断记录](docs/verification/Trusted_Discovery_Deploy_2026-10-12.md)。自有测试资源与task-cache已清理，命令/产物/必要私有备份保留D:/tool/LinkOS/.builds/trusted-discovery-deploy-20261012-01a12f6e；普通应用留运行，其他worktree保留。本任务活动登记结束，#245仅文档静态核对及本地提交，不推送；RD-045完整Wi-Fi/热点、双向业务及RD-043矩阵继续待用户集中真机测试。

2026-10-12集中真机#230局部通过、整票failed释放：拔USB原绑定真实LAN混合显示653.49秒、Home/其他App各>60秒及全屏通过；热点换网Wi-Fi不能恢复，用户转蓝牙并授权固定设备编号换网发现设计。停止/系统重授权及外设未完整测试。证据集中docs/verification/Real_Device_Acceptance_2026-10-12.md，RD-043失败待复测，其他状态按唯一清单保留。自有两观察进程exit0、task-cache清理，命令/私有证据留.builds/real-device-acceptance-20261011-01a12ed5；普通程序/ADB/其他worktree保留。#231仅文档维护，本任务活动登记已结束，不推送；新设计在独立worktree登记。

2026-10-11 Huawei后台投屏断开排查完成：用户将应用启动自动管理改为手动管理后恢复；真实Wi-Fi SocketException先于采集回收，电池白名单不替代厂商设置。实现5a478f0新增32项私有诊断及可选后台回归，#227第一阶段短矩阵/26.52fps、#228隐私/IO失败仪器2和构建/lint通过并清理，限定解耦复查通过。范围、失败、受测输入/产物及配置步骤见docs/verification/Screen_Background_Diagnostics_2026-10-11.md；RD-043完整矩阵待用户集中测试，RD-044原信任LAN认证/投屏子范围补记。自己AVD/仪器/隔离实例/reverse已结束、AVD信任原字节恢复；命令/证据/APK/私有回滚备份保留D:/tool/LinkOS/.builds/screen-background-fix-20261011，缓存清理回执与主线合入回执留同根。手机已拔USB留使用，电脑未替换，不推送。当前无本任务活动登记。

2026-10-11两端0.1.1部署及Huawei API31兼容修复完成：实现6d5b797，#221第一阶段/限定解耦通过并清理释放，#222固定候选2a9b0be快进main，#223实际产品按钮升级Huawei、同版检查、原包数据/信任摘要/启动及普通修复EXE部署收尾通过；#224仅文档收尾。原绑定实际Wi-Fi认证尚未建立，唯一RD-044记录部分通过，其余硬件/异常矩阵继续待用户集中验收。证据/失败更正/合入换行核对见[本轮记录](docs/verification/USB_Update_API31_2026-10-11.md)。自有测试资源与两处task-cache已清理核对，命令/回执/产物/备份保留D:/tool/LinkOS/.builds/usb-update-api31-20261011及首次usb-deploy证据根；普通电脑PID21636和手机PID7979留运行，其他worktree保留，不推送。本任务活动登记已移除。

2026-10-11下一版USB升级完成：实现932b7ca/0.1.1/code2，最终#214第一阶段通过并清理，#215固定候选98acdea已快进main，#216仅文档收尾。实际旧APK覆盖、用户/版本/数据标识/信任摘要及正常/720px界面通过，限定解耦复核通过；失败历史和合入换行差异/过早备注更正见docs/verification/Phone_App_Update_2026-10-11.md。唯一RD-044及继承硬件矩阵待用户集中真机测试。自己测试实例/reverse/AVD/端口/marker/手机缓存及测试bundle缓存、task-cache已清理核对；命令/产物/日志留D:/tool/LinkOS/.builds/phone-app-update-20261011，普通PID40800和实体手机未替换，分支/worktree保留，不推送。当前无本任务活动登记。

2026-10-11 已验证投屏版电脑替换完成：用户随后选择“先只替换电脑”，手机安装取消。#209 PC子范围通过，整票因原手机子范围取消按interrupted关闭；#210纯文档收尾。普通新版PID40800持续响应、生产身份/绑定字节不变、三文件及旧备份摘要一致；正常TEMP启动，自己的task-cache已清理并核对不存在。回执/命令/备份保留D:/tool/LinkOS/.builds/screen-deploy-20261011，准确状态及限制见docs/verification/Screen_Deploy_2026-10-11.md；RD状态不变，不推送。当前无本任务活动登记。

2026-10-11投屏恢复修复与main集成完成：实现770b9f0、最终第一阶段#205通过清理、#206固定候选8b99971快进主线、#207文档收尾。四项旧恢复时序回归、适用AVD完整短视频矩阵及目录/导航/相机TLS生命周期通过，范围限定解耦复核通过；初次失败及性能保留项见docs/verification/Screen_Recovery_Integration_2026-10-11.md。自己的task-cache已确认不存在，命令/日志/截图/产物和依赖目标保留；旧两个开发worktree未提交/暂存状态及diff摘要不变。本轮未重新部署，RD-043及RD-036–038按唯一清单待用户集中真机测试，不推送。当前无本任务活动登记。

此前构建/安装任务已结束。2026-10-11用户要求的EXE/APK构建及华为手机覆盖安装已完成，#198构建/签名/安装/启动通过，#199确认缓存清理并从正常环境恢复电脑实例，#200仅文档收尾。第一次文件占用失败及清理描述更正、当前产物/命令均记录在[交付证据](docs/verification/Build_Install_2026-10-11.md)。自有task-cache目录已确认不存在；APK/日志/命令副本保留artifacts/build-install-20261011，电脑和手机应用留运行供用户使用；功能/视觉待测状态保持，不推送。

2026-10-11用户单项手机APK安装已完成，FIFO #193安装/启动及设备APK哈希核对通过，#194仅文档收尾；状态与限制见docs/verification/Phone_APK_Install_2026-10-11.md。手机应用留运行，无测试宿主/reverse/临时缓存，无新增功能验收结论。

2026-10-08目录预算/内部外设页修复69f887c，第一阶段#190完成、同源#189回归复用，FIFO #191候选14b4dee已合入main；#192仅文档收尾。状态与保留项见HANDOFF、docs/verification/Peripheral_Session_Fixes_2026-10-08.md及唯一RD-036–038待测清单。

2026-10-08任务AVD/宿主/Java/端口/reverse及QR/私有身份已清理，专属task-cache已清理；新APK、命令副本/截图/日志留设计worktree artifacts/peripheral-session-fixes，独立cargo-target保留作构建产物及复跑依赖。当轮正式EXE/真手机未更新，历史#170/#171和2026-10-07证据/产物保留。不推送。

## 已提交投屏分支的历史交接

当前没有活动执行任务。2026-10-11第6步跨链结构复查已完成，P2旧recover Promise失败销毁新代decoder，结构未通过；#201现有player6项通过、deferred复现确认并failed释放。证据及修复/复验入口保存于docs/verification/Screen_Video_Structure_2026-10-11.md和来源JSON，交接/计划/维护/RD-043同步。本轮只文档、无临时缓存或残留进程，活动登记已清理。

第5步6268522/#186功能证据、两端产物SHA已重新核对保留，Huawei同5GHz、硬件/LAN/端到端/OEM仍待用户集中真机验收；结构修复需另行验证和更新候选。本轮没有修改实现或重建/安装。

原JPEG候选/main.rs旧补丁14份摘要保持原样，未通过/未提交，后续构建须排除。未操作普通客户端或安装真机、合入main、替换/推送。持久证据与本轮产物在 D:/tool/LinkOS/.builds/screen-video-acceptance-20261008；自己EXE/仪器/reverse/AVD/端口已结束，AVD通知/锁屏原状态恢复；临时干净副本/脚本/失败profile缓存已清理，日志/截图/XML/source摘要/APK/EXE保留。既有screen-video-stream cargo-target和worktree node_modules保留；本轮登记已结束。

### 本轮解耦约定（接手基线）

播放器独占decoder/epoch/恢复Promise；恢复失败只能操作所属epoch和generation，当前失败仍经原fail回调停止本request。Viewer只调用精确id命令，无协议/权限/预算变更。应用Runtime继续拥有前台Activity owner集合与500ms退出清理；ScreenActivity复用owner入口，采集active在系统授权/后台采集期间保留认证连接。系统适配不反向依赖UI；核对切页/旋转/停止/销毁和错误/迟到回调路径，回归及真实AVD集成分别验证。

2026-10-12固定编号发现与自定义名称完成：实现7b915ca，基线0263df5，最终第一阶段#234 core84/前端15/Rust5+73/双APK与lint/实际API36 B原绑定恢复与名称7+桥1+宿主1及两端名称预览通过，范围限定解耦复核通过。失败与环境恢复/来源/产物/清理见docs/verification/Trusted_Device_Discovery_2026-10-12.md；唯一RD-045及继承项待用户集中真机测试。原AVD信任偏好6文件逐字节恢复，自己EXE/AVD/host/reverse/端口/profile及task-cache已实际清理；命令/日志/产物留设计worktree的.builds/trusted-device-discovery-20261012，不替换普通客户端或手机、不推送。#236固定候选d2eb920已精确快进main、18受测输入核对匹配，#237仅文档收尾；回执保留证据根main-merge.json，当前无本任务活动登记。
