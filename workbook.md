# Workbook

## task: desktop-audio-api-20261013-01a13565
- 接手：2026-10-13T21:52:00-07:00，聊天01a137cb-f505-7452-86e0-02c2f7a29706按用户“开始”恢复原中断任务；旧聊天中断且相关应用/测试/模拟器进程均已结束，#307按interrupted关闭。保留全部未提交修复与原证据，不将旧green失败当通过。当前先复核连续音乐回归、静音租约及工具环境，再重新取号验证、提交/按队列合入、部署并接续真实音乐复测。
- 接手独立缓存区：D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565/resume-01a137cb/task-cache；必要命令/证据保留同级resume-01a137cb，原证据不覆盖。当前main410a767，解耦约定沿用下方连续音乐边界；不推送。
- 负责人：当前共享耳机部署聊天
- 开始：2026-10-13T06:34:00-07:00
- 状态：连续音乐修复92e3fbb已提交，#308第一阶段通过并清理；登记真机清单及文档后排队合入、main合入后检测和真实音乐复测
- 正在做：扩展Windows本机API的共享耳机状态、设备枚举、配置、音量及精确会话停止；补齐缺少必要API时实施并记录的项目规则。
- 为什么：用户明确要求用API自动化，缺少对应API时创建并写入md；完成后接续已授权RD-047联测。
- 涉及范围：protocol/desktop-api-v1.json、local_api/desktop_control/main、相关Rust与Python客户端测试、scripts/desktop-api.py、AGENTS、维护指导、计划与交接/真机清单；追加audio_bridge及原生共享音频静音租约。
- 基线：main fa14d1368950339a20149e761dfd386974f85308；独立codex/desktop-audio-api。
- 共享资源：FIFO、工具下载缓存；构建及APK/EXE输出隔离。普通旧API EXE暂留用，手机已c2417111；用户确认耳机连手机且两端已连同一Wi-Fi。
- 独立缓存区：D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565/task-cache
- 解耦约定：HTTP只管有界认证/严格参数与分派；desktop_control单向调用现有Hub/原生枚举，Tauri复用同一适配。Hub独占方向/会话/配置/资源。阻塞枚举与停止不持Sessions锁，失败、超时及退出须回收所属子进程；旧id不能停止新共享。无新采集启动、自动系统确认、绑定/权限授予或默认设备改变。
- 追加约定（真实反馈接手）：用户明确要求电脑发送时只在耳机播放、停止后恢复。静音限当前明确capture endpoint，由Windows Bridge拥有独立原生静音租约，不新增Hub/UI/HTTP可变状态。原生适配只改变mute位，先返回原值再执行静音，父进程管道关闭或退出自动恢复；启动失败、采集故障、停止与销毁均释放，尊重用户主动取消静音。播放方向不持静音租约；无蓝牙配对、默认设备、麦克风或音量更改。自动回归及实际WASAPI验证恢复/故障/父进程退出；听感单独验收。
- 连续音乐接手约定：基线410a767；先测Windows原生PCM分片、Hub四包窗口与确认延迟，定位丢弃/缺帧。适配层拥有有界PCM组帧，Hub独占网络确认窗口；保留48k/立体声/PCM16、7680字节上限、四包与3秒超时，不把缓冲/确认状态放入UI或HTTP。新增连续合成声音及延迟ACK回归，不落盘用户音乐；必要修改范围限音频直接调用链，既有静音/停止/身份/系统音量保持。
- 验证：API实现a3950d1，静音修正3a3faea；最终#295 Rust5+89、虚拟WASAPI静音PCM/恢复/故障、API36真实TLS及五音频操作、前端15/build、发行EXE合作退出及清理通过。精确证据及失败/调度修正见docs/verification/Desktop_Audio_API_2026-10-13.md。#287耳机收到但电脑同时外放，新版真实AirPods继续第二阶段。
- 协作提示：保留其他worktree，源码修改前释放#277已完成；完成本地提交和排队快进main，不推送。前轮部署证据集中D:/tool/LinkOS/.builds/shared-headphones-deploy-20261013-01a13565。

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
