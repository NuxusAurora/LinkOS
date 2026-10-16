# Workbook

## task: archive-phone-screen-20261016-01a12b01
- 负责人：phone-app-update / screen-recovery-fix所属聊天，主代理。
- 状态：#372仅登记；本轮只释放旧工作区，替代历史开发/构建/部署/测试/关机待办。
- 范围：C:/Users/jacky/.codex/worktrees/phone-app-update/LinkOS（98acdea）与screen-recovery-fix/LinkOS（c3786f2），均干净、完整HEAD在main，无指向工作区/旧输出的运行进程；实际清理另取FIFO。
- 保留：D:/tool/LinkOS/.builds/old-worktree-release-20261016/phone-screen-preserved，按旧工作区名称及原相对路径保存ignored APK/报告/测试回执；SHA、归档/链接回执和命令保留同根。无临时缓存目录。
- 约束：共享.tools与windows/node_modules只解除junction本身，目标及既有D盘发行组合/截图/日志/备份保持；仅管理归档，不手删工作区/Git元数据，不操作日常两端，不新建worktree/分支/构建/测试，不推送。main只维护本任务必要事实，保留其他聊天记录。

2026-10-16 screen-background-fix所属归档完成：FIFO #369核对干净9e53f9c已在最新main，47项保全文件及稳定根85项原文件归档前后SHA一致，Codex archived_worktree、磁盘目录和Git登记移除确认，分支/提交保持。APK/日志/rollback保留D:/tool/LinkOS/.builds/screen-background-fix-20261011，新增45份报告/元数据350118字节位于worktree-preserved-20261016；回执与路径集中docs/verification/Old_Worktree_Release_2026-10-16.md。无临时缓存、业务修改或新构建/测试/设备/部署/关机/推送，不继续历史待办；活动登记结束，其他任务保持。

2026-10-16 seamless-network-recovery所属归档完成：#364核对干净3e00203已在main，189份必要产物/原日志/私有备份复制前后及归档后SHA256一致，稳定根D:/tool/LinkOS/.builds/old-worktree-release-20261016/seamless-network-recovery-preserved，重复APK仅保存根内部硬链接；原约252.36MiB目录及Git登记移除，Codex可恢复附件/分支保留，D盘独立内容约75.71MiB。回执/空间口径与恢复见docs/verification/Seamless_Network_Recovery_Archive_2026-10-16.md。无临时缓存，不触碰日常两端/其他任务，不继续旧开发/测试/关机；仅文档静态核对和本地提交，活动登记结束，不推送。

## task: archive-shared-headphones-20261016
- 负责人：共享耳机所属聊天01a13497，主代理。
- 状态：仅执行用户授权的旧worktree释放，历史开发/部署/测试待办由本次收尾替代；#363仅文档登记。
- 目的/范围：核对C:/Users/jacky/.codex/worktrees/shared-headphones/LinkOS干净、main包含提交及无进程/票/其他任务依赖，保存ignored APK/前端产物/截图/日志/摘要，再经管理工具归档；不触碰日常两端，不推送。
- 持久位置：D:/tool/LinkOS/.builds/old-worktree-release-20261016/shared-headphones-preserved；迁移摘要/归档回执同父目录shared-headphones-*；原D:/tool/LinkOS/.builds/shared-headphones-20261013必要产物/回执保持。无临时缓存目录。
- 协作：共享.tools与windows/node_modules junction只解除链接、不跟随目标；实际清理另取FIFO，main仅维护本任务必要记录/路径引用，不覆盖其他聊天条目。

2026-10-16 phone-device-layout-20261016收尾：#341候选e89108d已快进main，main140原始输入一致、gradlew.bat仅换行差异；#339两APK/lint0/UI24、core98和真实TLS设备1+宿主1沿用#337，限定解耦通过。RD-049待真机，未部署/推送；准确失败/来源/合入见docs/verification/Phone_Device_Layout_2026-10-16.md。管理worktree及D盘task-cache/独占宿主副本已移除，APK/证据/commands保持。#343仅文档收尾，活动登记结束，其他记录保持。

2026-10-15 notification-sync-20261015收尾：实现bbc59ca与RD-048已本地保存，#322补齐第一阶段、#324文档同步核对、#325候选b5f4a8f快进main并核对309输入一致。通知worktree已由管理工具归档，磁盘/Git登记移除；独占Cargo/test-profile逻辑5433422729字节（约5.06GiB）已清理，四个产物SHA保持。准确证据、失败与限制集中docs/verification/Notifications_2026-10-15.md；未部署日常两端，RD-048待用户集中真机测试。#326仅文档收尾，活动登记结束，保留其他记录，不推送。

2026-10-15 audio-user-acceptance-20261015收尾：用户自行实测确认共享耳机通过，RD-047本次间断问题关闭；已有92e3fbb在main，无新业务代码。#314限定文档静态核对与本地提交，起点ed88a26；反馈与证据边界集中docs/verification/Shared_Audio_Matrix_2026-10-13.md末节。未执行设备操作或新测试，无临时产物/缓存，活动登记结束，其他记录保持，不推送。

2026-10-13 shared-audio-matrix-20261013-01a138d4测试收尾：#312两方向各受控15分钟及手机耳机完整锁屏补测，电脑到手机耳机子范围通过，手机到电脑耳机三个场景间断待定位复测，整票failed已清理释放。没有业务源码/安装/产物变更，原绑定/配置保持；两次精确停止、手机音频服务/音频子进程回收、独占task-cache路径已不存在，普通23584留用，无本轮worktree。原始命令/反馈/元数据保留D:/tool/LinkOS/.builds/shared-audio-matrix-20261013-01a138d4；结果与后续范围见docs/verification/Shared_Audio_Matrix_2026-10-13.md及唯一RD-047。#313仅文档静态核对、本地提交；本任务活动登记结束，其他记录保持，不推送。

## task: desktop-audio-api-archive-20261016-01a13565

2026-10-16所属原聊天依用户授权仅执行旧工作区归档，替代本聊天历史开发/测试/部署待办。#362纯文档票登记，main已包含旧HEAD4940497及全部业务提交，旧工作区干净；下一票只核对进程/测试依赖、保存19份ignored文件约405KB及SHA，解除两处指向main共享工具的符号链接自身，再调用archive_worktree并核对附件/目录/Git登记。D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565原发行组合/日志/私有备份保留；独立记录沿用该目录，不新建临时缓存。不操作日常两端、不构建测试、不推送；结束后更新释放记录并关闭本登记，其他任务保持。

### 既有收尾记录

2026-10-13由聊天01a137cb恢复旧中断任务：#307确认原聊天中断且无相关进程后释放；92e3fbb连续音频修复、#308第一阶段及限定解耦通过，#309候选bcdba53合入main且main实际原生连续性复验通过。#310已保留原绑定部署新helper，用户确认15秒旋律流畅且电脑无外放，准确停止/原静音与音量保持/手机服务及子进程清理通过。证据与剩余RD-047范围集中docs/verification/Shared_Audio_Continuity_2026-10-13.md。任务无活动测试、无待完成代码；普通23584在稳定日常路径留用。本任务约4.77GiB逻辑构建缓存及两处task-cache已核对删除，必要发行组合/原始日志/私有恢复备份保留D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565。当前C:/Users/jacky/.codex/worktrees/desktop-audio-api/LinkOS归属原聊天，attach_worktree返回“This worktree is owned by another task.”，未管理归档或手工删除；待原聊天管理归档或工具允许转接后清理。其他任务记录保持，不推送。

2026-10-13 用户要求删除电脑API历史文件完成：#298撤回后依用户明确直接指令，原182项清单/字节/SHA256/无reparse及无占用核对通过，原D:/tool/LinkOS/.builds/desktop-local-api-20261012整个343.28 MiB目录已删除并核对不存在；D盘当轮可用空间观察增加343.63 MiB。主目录日常程序/源码、其他任务及Git归档保持；回执与当前恢复边界见docs/verification/Worktree_Archive_Desktop_Local_API_2026-10-13.md。#299仅文档收尾，无临时缓存，活动登记结束，本地提交，不推送。

2026-10-13 desktop-local-api旧工作区管理归档完成：a91ba63已在main，#293保存182个原文件（343.28 MiB）至D:/tool/LinkOS/.builds/desktop-local-api-20261012，复制前后及归档后SHA256全部一致。Codex可恢复归档附件、旧目录/Git登记移除已核对；C盘可用空间本次观察增加5.34 GiB，旧父目录只留0字节命名标记。生产PID12564及其他任务保持；无临时缓存、无业务源码/设备/功能验收变动。回执与恢复入口集中docs/verification/Worktree_Archive_Desktop_Local_API_2026-10-13.md，持久命令/清理回执在artifacts/worktree-archive-desktop-local-api-20261013。活动登记结束，文档本地提交，不推送。

2026-10-13 trusted-device-discovery旧工作区管理归档完成：HEAD d2eb920已在main；#292纯文档票下保存102个原文件至D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved，复制后和归档后摘要全部一致，Codex归档附件及目录/Git登记移除核对通过，C盘可用空间观察增加约4.50 GiB。具体回执、恢复入口和父目录命名标记保留见docs/verification/Trusted_Device_Discovery_Archive_2026-10-13.md。业务源码/设备/生产运行状态不改，无临时缓存，保留其他任务登记；本任务活动条目已移除，本地文档提交，不推送。

## task: cleanup-01a13584
- 负责人：当前清理聊天
- 开始：2026-10-13（原登记的具体开始时刻未核实）
- 更新：2026-10-13T07:32:53.424521-07:00
- 状态：主目录缓存清理完成，继续核对 worktree 缓存与系统加载问题
- 正在做：保存 #282 清理回执；#288 仅文档收尾，后续冷 worktree 缓存尚未执行。
- 为什么：用户要求清理旧构筑和不用的文件。
- 涉及范围：本次 Cache_Cleanup 验证记录、HANDOFF、RUNBOOK、自己的登记；ignored 构建输出。
- 共享资源：活动构建与共享工具缓存保留；已执行主目录旧 Cargo 中间缓存清理。
- 独立缓存区：原 task-cache 已核对并删除；脚本与回执移至 artifacts/cleanup-20261013-01a13584。
- 当前改动/影响：57.136 GiB 逻辑缓存删除，1794 项保留摘要一致；17 个 worktree 未归档/删除，#286 取消。
- 协作提示：保护其他任务/未合入或未保存工作。独立 Explorer 排查记录在 Codex maintenance 目录。

2026-10-13共享耳机第一阶段完成：独立codex/shared-headphones，基线3eeb399；实现70449ce，合并最新main文档后a1a4f93。#273/#274核心88、Rust5+84、双APK/lint与API36十二项通过；真实TLS双向短PCM、实际WASAPI虚拟端及native故障回收证据复用，限定解耦复查通过。两端未连接界面已实际预览，实体AirPods混播/听感/延迟/后台与活动状态视觉仍待唯一RD-047，未部署日常安装。自己仪器/host/helper/HTTP/AVD/reverse及task-cache已清理核对，必要日志/截图/摘要/产物留本worktree .builds/shared-headphones-20261013及D:/tool/LinkOS/.builds/shared-headphones-20261013。来源、失败历史、清理及限制见docs/verification/Shared_Headphones_2026-10-13.md；活动登记结束，#275已将固定候选808c40a精确快进main，合入回执及仅行尾差异核对见验证记录；#276仅文档收尾。不推送。

2026-10-13 USB接续后台复测完成：#264中断资源核实关闭，#265同签名覆盖/原绑定安装保持，用户背景开关与WPS端口冲突导致失败如实保留；#266经明确授权处理精确WPS云进程后，两轮真实后台Wi-Fi/热点往返与双向消息、每段60秒稳定通过。原身份/公钥/权限及单记录保持，原电脑网络/通道恢复，普通应用留用；无测试进程/forward/reverse，task-cache未产生，命令/私有证据留本worktree .builds/background-retest-20261013。业务源码未改，证据与剩余范围见docs/verification/Background_Network_Retest_2026-10-13.md及唯一RD-045/046；本任务及接续的原rediscovery活动登记结束，文档本地提交，不推送。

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

2026-10-12固定编号发现与自定义名称完成：实现7b915ca，基线0263df5，最终第一阶段#234 core84/前端15/Rust5+73/双APK与lint/实际API36 B原绑定恢复与名称7+桥1+宿主1及两端名称预览通过，范围限定解耦复核通过。失败与环境恢复/来源/产物/清理见docs/verification/Trusted_Device_Discovery_2026-10-12.md；唯一RD-045及继承项待用户集中真机测试。原AVD信任偏好6文件逐字节恢复，自己EXE/AVD/host/reverse/端口/profile及task-cache已实际清理；命令/日志/产物后于2026-10-13迁移至D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved，旧worktree管理归档见当轮记录；当时不替换普通客户端或手机、不推送。#236固定候选d2eb920已精确快进main、18受测输入核对匹配，#237仅文档收尾；回执保留证据根main-merge.json，当前无本任务活动登记。

2026-10-15 cleanup-01a14366结束：#317已清理两批旧耳机Cargo中间缓存10目录/7237文件/3328388693字节，124项保留SHA一致；日常发行组合、备份、证据、共享工具、通知同步及全部worktree保持。脚本/计划/回执持久保存在artifacts/cleanup-20261015-01a14366，无临时缓存和自有进程。详情集中docs/verification/Cache_Cleanup_2026-10-13.md补充节；#319纯文档核对提交，不推送。其他任务记录保持，本任务无活动登记。


2026-10-15 worktree-closeout-01a14366收尾：#321清理历史摘要一致的14份投屏失败候选、abort旧整合merge，两工作区干净且HEAD保持；#323保存并收尾两处遗留workbook，核对三个未合入分支的历史占用原因及现需同步复验条件。集中见docs/verification/Worktree_Closeout_2026-10-15.md，持久证据artifacts/worktree-closeout-20261015-01a14366。通知同步未操作；无临时缓存/自有后台进程，活动登记结束，不推送。


当前没有活动任务。

2026-10-16 sequential-integration-01a14366结束：三支#334/#338/#345已合入并完成复验及限定解耦复核；#346独占缓存清理、证据保持。管理worktree因跨任务归属保留待所属聊天归档，非未合入开发。详情见docs/verification/Sequential_Branch_Integration_2026-10-16.md；#347仅文档收尾，不推送/部署，通知同步未操作；本任务活动登记结束。

2026-10-16 legacy-three-integration-20261016结束：#354精确合入6f98c9e，main320输入匹配；#355回收约4.51GiB，管理worktree已归档。稳定产物和失败/清理回执见docs/verification/Legacy_Three_Integration_2026-10-16.md；#356仅文档收尾，真机清单待集中验收，未部署/推送；本任务活动登记关闭，其他记录保持。

2026-10-16 old-worktree-release-20261016结束：#358普通pairing-key已移除，348证据SHA一致迁移，净回收1.71GiB；14管理worktree工具归属拒绝，保留1.33GiB未擅删。详情见docs/verification/Old_Worktree_Release_2026-10-16.md；#359文档收尾，活动登记关闭，无临时缓存/自有进程，不部署/推送。

2026-10-16 wifi-archive-20261016结束：#361管理归档已完成，附件archived_worktree、磁盘/Git登记移除；12文件382096字节SHA一致保留，稳定目录.builds/old-worktree-release-20261016/wifi-physical-address-preserved。外部诊断/构建和共享node_modules目标保持。#368仅文档收尾，不测试/部署/关机/推送；详情见Old_Worktree_Release_2026-10-16.md。

## task: usb-update-api31-archive-01a12e5c
- 状态：仅归档本聊天usb-update-api31旧工作区；历史开发/部署/真机待办停止，不恢复。
- 目的与范围：保存旧ignored dist/gen/测试回执，核对main包含2a9b0be、无占用与链接依赖，再用管理工具归档；只维护必要清理文档，不构建/测试/部署/推送。
- 共享资源：FIFO、C:/Users/jacky/.codex/worktrees/usb-update-api31/LinkOS；node_modules junction只解除自身，不动phone-app-update共享目标。
- 稳定证据：D:/tool/LinkOS/.builds/old-worktree-release-20261016/usb-update-api31；现有USB升级产物/日志/备份继续保留D:/tool/LinkOS/.builds/usb-update-api31-20261011与usb-deploy-20261011-01a12e5c，无临时缓存。
- 协作：登记票#365；清理与文档收尾另取FIFO，保留其他任务的条目/锁/工作区。

## task: peripheral-session-archive-20261016
- 状态：登记后另取共享资源清理资格；开始/更新：2026-10-16T04:03:06.461649-07:00。
- 目的：按用户经原发起聊天授权，仅归档本聊天C:/Users/jacky/.codex/worktrees/peripheral-session-fixes/LinkOS；停止历史待办，不构建/测试/部署/关机/推送。
- 范围：核对main包含09a1357、干净与无依赖；迁移APK/截图/日志/报告及外部8个探针文件，逐项SHA；只解除两共享junction自身，使用管理archive_worktree并核对附件/磁盘/Git。
- 保留根：D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved；原相对路径保持，外部探针放external-cargo-target。无一次性缓存，commands/清单/回执持久保存于本根。
- 文档：后续仅更新本条登记、HANDOFF/RUNBOOK及Old_Worktree_Release、Peripheral_Session_Fixes、Phone_APK_Install、Real_Device_Pending的本任务归档引用；其他聊天记录、业务与日常两端保持。

## task: archive-feature-isolation-20261016-01a11591
- 状态：旧工作区释放，用户替代历史开发/部署待办；仅归档本聊天feature-isolation。
- 范围：C:/Users/jacky/.codex/worktrees/feature-isolation/LinkOS；必要ignored产物/证据SHA迁移、共享链接仅解除自身、管理归档；不改业务，不部署/测试/推送。
- 稳定证据：D:/tool/LinkOS/.builds/old-worktree-release-20261016/feature-isolation-preserved；收据/脚本同父目录feature-isolation-*；无临时缓存。
- 依赖：干净HEAD b3c2770已在main，无目标路径进程或本工作区活动测试；主区共享node_modules与既有集成证据保持。
- 协作：#367纯文档登记，后续清理和文档收尾另取号；仅更新本任务事实与证据引用。


2026-10-16 phone-screen-archive-20261016结束：FIFO #371已SHA保留66文件/40,724,319字节，管理归档phone-screen-mirroring；附件archived_worktree、磁盘/Git登记移除，分支/提交及共享工具保持。回收约70.8MB独占构建缓存，历史产物/回执稳定根见docs/verification/Old_Worktree_Release_2026-10-16.md补充节；无临时缓存/自有进程，不继续历史开发/测试/部署、不推送/关机。活动登记结束。
