# Handoff

## 2026-10-20 · 文档右键手机照片第一阶段通过

用户要求写文档时一级右键“插入手机照片”，并覆盖主流。独立codex/document-photo-insert实现Word/WPS COM、Chrome/Edge扩展/本机桥、Writer UNO包，复用现有系统拍照/DPAPI API。最终#646全组件构建/36桥回归/实际COM激活卸载、Chrome155与Edge155实际扩展/native/OS图片剪贴板/64×40解码及可信paste、原位置和各终止/错误目标拒绝通过，菜单/成片截图已看，限定解耦通过；Writer仅包/语法静态。真实Word/WPS/Writer、各在线服务和手机/OEM仍待集中，未安装日常/发布/推送。方案/范围见[维护](.agents/skills/linkos-feature-maintenance/references/document-photo.md)，准确摘要、失败及643排队误启动不计验收的更正集中[本轮记录](docs/verification/Document_Photo_Insert_2026-10-20.md)。

实现b6750748、真机登记7a3ab1c已由#649快进main，实际27输入/SHA/干净状态核对通过。真实场景统一[RD-073](docs/verification/Real_Device_Pending.md)。本任务2107文件/144813818逻辑字节包、profile、截图/原始证据及缓存已删除，原始文件不可用；管理worktree已归档且磁盘/Git登记移除。后续按源码重建集成包，不使用旧缓存路径。#651仅五文档收尾；未安装日常/发布/推送。

## 2026-10-20 · 苹果投屏交互对齐设计待确认

用户要求鼠标键盘、镜像内双向拖放和投屏声音达到苹果级别。基线9f06b454已核对实际投屏/共享声音互斥、viewer无输入/拖放和现有文件入口，免Root设计及系统差异集中[Interactive_Mirroring](docs/plans/Interactive_Mirroring.md)。新增无障碍/必要输入法设置、第三方App富内容能力与分享接续、Android锁屏边界需要一次设计确认后实施；这是规划，产品能力未变，没有构建/功能/设备/视觉/听感通过结论，也未改旧RD状态。#629仅main纯文档维护与静态核对；无worktree/缓存/安装或发布产物，不推送。后续从最新main创建codex/interactive-mirroring独立worktree，按计划先做能力验证再开发，不能把本轮当实现完成。

## 2026-10-20 · 系统相机组件已补齐

用户要求重新弹出管理员确认，#627 UAC通过，原install-camera.ps1/regsvr32退出0；Program Files实际注册DLL摘要与0.2.5一致，HKLM64本地CLSID路径正确。已完成此前#623取消留下的注册待办，真实媒体/手机功能仍按原唯一清单待集中。路径/SHA及三文件1538逻辑字节清理结果见[0.2.5补记](docs/verification/Release_0.2.5_2026-10-19.md)；#628仅文档收尾，无源码/服务器重发/推送。

## 2026-10-19 · 0.2.5/code8 已发布、电脑主程序已更新

818910c包含照片复制短提示；#618/#619第一阶段通过，#620固定307680b实际main核对，#621一次发布及四公网完整下载SHA通过，#623普通日常进程/API已为0.2.5、六持久文件及22收件保持。系统相机UAC返回取消，仍用原注册DLL；主程序安装成功与该未完成项分开记录。准确SHA、打包标记校验更正、票据与清理集中[本轮记录](docs/verification/Release_0.2.5_2026-10-19.md)。#624已合入发布记录；本地7896文件3816577791逻辑字节任务包/原始证据/缓存和服务器21文件74254971字节暂存/备份已删除，工作区已管理归档且磁盘/Git登记移除，原始文件不可用；#625仅五文档收尾。下一步按现有管理员脚本同步系统相机，并按唯一清单集中验收RD-059/060/066/072及原未通过项；不代理手机安装，不推送Git。

## 2026-10-19 · 照片复制成功短提示

实现a699d567009b6e9a943418bf4a1e2e55e49a9f59：复用已有拍照→电脑图片剪贴板，复制成功时成片状态/完成通知及手动复制提示统一为“已复制图片，可以粘贴”；失败保留真实错误。用户最新选择仅此短提示，未实现自动粘贴或新图片同步/分享入口。#615前端25/TS/Vite四入口及Edge宽窄成功/失败/手动复制/迟到与去重通过，截图已查看；限定解耦通过。原生/实体待[RD-072](docs/verification/Real_Device_Pending.md)，准确摘要、包装脚本末尾哈希命令失败的补核及清理见[文字记录](docs/verification/Photo_Copy_Notice_2026-10-19.md)。自有25文件/200175逻辑字节测试产物和缓存已删除，共享依赖保留；未替换日常安装、未发布、不推送。

## 2026-10-19 · 0.2.4/code7 已发布

实现20fe424包含最新已合入功能，#609前端25/Rust145/core119、签名双端完整包/实际差分及API36六项/隔离EXE通过；#611已核对固定bbef337合入main的406输入和四产物。#612一次发布成功，2026-10-19 08:32:09-07:00上线，两清单/两delta/四公网完整下载SHA通过，旧0.2.3不变；服务器所属暂存/回滚21文件74876114逻辑字节已清理，正式载荷保持。准确摘要、准备/读取与票据更正、大小/下载和限制集中[本轮记录](docs/verification/Release_0.2.4_2026-10-19.md)。#613发布文字已合入，12308文件/5643649823逻辑字节任务包/原始证据/缓存与独立profile已删除，工作区已管理归档并核对磁盘/Git移除，原始产物不可取用；#614仅文字收尾。实体更新与功能仍按唯一清单待集中；未代理日常安装，不推送Git。

## 2026-10-19 · 拍照实时画面与成片展示

原实现b0bca7e，最终运行集成4b849be：保留系统相机，Wi-Fi每次系统确认后电脑显示取景，拍完结束该投屏并前置主窗展示成片；仅蓝牙保留照片回传。#597自动/构建、#601实际API36系统相机AVC/原JPEG接收、主窗焦点/成片可见及拒绝/取消/精确停止/断连清理通过，限定解耦通过；实体待[RD-071](docs/verification/Real_Device_Pending.md)。准确失败修正、摘要与限制集中[文字记录](docs/verification/Photo_Live_Preview_2026-10-19.md)；已保留main53dc35a设备名/任一端操作，按用户追加明确两端先系统相机共享取景、确认才拍；#606最终前端25/Rust145/core119/API3/双APK/lint/正式EXE、API36组件4/单端TLS1/实际EXE1全部通过，成片无遮挡截图已查看。后来main8e1c93a仅四项文档收尾，静态同步且运行源码保持；协议只改两处描述，无字段/向量变化。未安装日常双端、发布或推送。

#607已将固定06116be合入main并核对406项实际输入；任务12616文件/4063996905逻辑字节缓存、包与原始证据已删除，工作区已管理归档且磁盘/Git登记移除，原始产物不可取用。共享依赖/日常安装保持；#608仅文字收尾，准确范围集中上述记录。

## 2026-10-19 · 任一端操作第一阶段通过

实现5427987，手机主动外设/任一端剪贴板开关、当时电脑无需手机快门直拍已接入（当前默认已按RD-071改为系统相机取景确认）；#598 API36组件12及真实TLS完整单端链路通过，未变#595前端25/Rust139/core116和原生EXE/API复用。限定解耦通过，失败与记载更正、摘要及视觉范围集中[本轮记录](docs/verification/Single_End_Controls_2026-10-19.md)，实体声音/清晰度/OEM等待唯一RD-070。集成157bb2c保留最新main5565ff5，#600前端25/Rust142/core119、双APK/lint/原生EXE/API及API36组件12+完整TLS通过；#604已将固定53dc35a快进main，398项实际输入与#600一致；12176文件/11,393,370,905逻辑字节已清理，独立工作区已管理归档并核对目录/Git登记移除，原始产物不可取用。#605仅文字收尾。未替换日常版本/发布，不推送。

## 2026-10-19 · 设备改名自动同步已合入并清理

实现622aee2，双端本机名保存后安全会话同步、ready补发和原可信名称持久化；#580 Rust136/core112/两APK/lint/原生构建及API36真实双向在线/离线/Room/TLS-ALPN通过，复用未变前端25与#572设置/配对码独立通过项，限定解耦通过。失败修正、摘要及复跑集中[本轮记录](docs/verification/Device_Name_Sync_2026-10-19.md)，实体待[RD-068](docs/verification/Real_Device_Pending.md)集中验收。未替换日常两端、未发布、不推送。

#593固定94c78d9已快进main并核对18项实际输入一致；#591实际清除9405字节可选Python缓存，#588错误passed备注已明确更正。任务8890文件/6,292,361,059逻辑字节已清理，工作区已管理归档且目录/Git登记移除，原始产物与证据不可再取用；源码及共享工具保留，复跑从源码重建。#596仅文字收尾。

## 2026-10-19 · 电脑聊天输入栏等高

711846d将＋/输入框/发送改为共享拉伸等高，保留两行及多行滚动。#567前端25/TS/Vite四入口及Edge16组宽窄/浅深/缩放、键盘通过，已看截图，限定解耦通过；#566仅验证启动目录错误已更正。#568固定54b87fe已快进main并核对9输入，31文件/493306逻辑字节临时产物已删除，工作区已管理归档并核对磁盘/Git登记移除。原生/DPI/真实联机待RD-067；准确范围/摘要/复跑与清理集中[文字记录](docs/verification/Chat_Compose_Height_2026-10-19.md)。未安装日常客户端、未发布、不推送；#569仅文字收尾。

## 2026-10-19 · 双端更新进度第一阶段通过

实现93e1990：手机/电脑更新页显示下载百分比和大小，差分/完整回退独立计数；检查/合成/校验/准备安装使用不定进度，USB准备/安装亦可见。#563最终Rust133及真实隔离EXE/API通过，未变Android/前端复用#562 core109/双APK/lint0错/API36五项、前端25与宽窄界面结果，限定解耦通过。失败修正、准确摘要与清理集中[本轮记录](docs/verification/Update_Progress_2026-10-19.md)；真实更新/安装待[RD-066](docs/verification/Real_Device_Pending.md)，未发布/替换日常两端、不推送。

#564固定159e0a3已快进main并核对14输入完全一致；测试包/缓存/原始证据2,686,100,090逻辑字节已清理，独立工作区管理归档及磁盘/Git登记移除。#565纯文字收尾，恢复测试须从源码重建。

## 2026-10-19 · 最新功能0.2.3/code6已发布并清理

实现0793dff包含通知中心864f9b9和摄像头翻转9c6e07e；#556两端回归、完整签名包/实际差分/签名、API36六项和隔离EXE/API通过，#557固定e1b0e62快进main，实际386输入及四载荷核对通过。#558一次发布成功、两清单/两delta及四公网下载大小/SHA匹配；发布前共享LinkOS引用丢失/404经只读确认，原发布器首次发布补回，旧0.2.2字节保持/下载恢复。准确摘要、准备脚本问题及限制集中[本轮记录](docs/verification/Release_0.2.3_2026-10-19.md)。本地11,487文件/4,958,929,677逻辑字节及服务器临时21文件/74,337,590字节已清理，工作区已管理归档并核对移除，原始证据不可用；正式载荷保留。#559文字收尾；本轮未代理日常安装，RD-059/060/064/065仍待用户集中真机验收，macOS等环境，不推送Git。

## 2026-10-19 · 电脑摄像头前后翻转已合入并清理

实现9c6e07e；#541 core109/双APK/lint及实际API36后前后同流/TLS/JPEG/生命周期通过，合并通知中心后#550前端25/API3/Rust5+126/TS/Vite及宽窄按钮7项通过。#553固定候选81ccd68已快进main，实际348输入/两契约核对通过并释放。实体待[RD-064](docs/verification/Real_Device_Pending.md)。#541误清除官方AVD测试数据，错误备注已撤回；用户确认后#547重建/启动/应用检查通过，旧数据未恢复。任务产物/缓存和失效旧RAM共8,164,584,286逻辑字节已清理，管理worktree已归档并核对移除，官方新userdata/共享工具保留；原始证据不可用。准确范围、摘要、解耦集中[验证记录](docs/verification/Camera_Flip_2026-10-18.md)，#555仅文档收尾。未发布/日常安装、不推送。

## 2026-10-19 · 悬浮手机通知中心已合入并清理

实现864f9b9；小球承接手机通知、未读/八秒预览/原回复与关闭，次级聊天/拖入保留。#546前端25/Rust130、Edge八项及真实隔离EXE窗口API通过，限定解耦通过。#548同源复核、#549快进aa7cb2d到main；合入后160字节一致/1换行同blob，549备注更正及规范化摘要集中[本轮记录](docs/verification/Phone_Notification_Center_2026-10-19.md)。已按新偏好清理5739文件/5.70GiB逻辑产物及三个测试profile，管理worktree已归档，原始文件不再可用；#551仅文字收尾。不推送，未安装日常或操作手机，实体待[RD-065](docs/verification/Real_Device_Pending.md)。

## 2026-10-19 · 工作区旧中间缓存清理

#536已删除10个旧Android中间目录及3个重复工具下载包，共3151文件/276.21MiB；820保留文件SHA一致，D盘观察增加281.75MiB。活动任务、安装工具、当前及差分基线候选保持，本轮未操作worktree/分支或执行功能验收。#539仅文档收尾；按新规则清理本轮原始审计文件，简短结论及精确范围集中[清理记录](docs/verification/Workspace_Cleanup_2026-10-19.md)。不推送。

## 2026-10-19 · 拍照修复原始产物已按用户授权清理

拍照修复8063233已在main，原工作区已归档。用户要求不再保留安装包/备份/原始验证证据，已删除本轮.builds/photo-recovery-20261018-01a152bb的140文件/125.69MiB；这些原始文件不能再引用为可用证据。简短历史结论集中[拍照记录](docs/verification/Photo_Provider_Recovery_2026-10-18.md)顶部；AGENTS“已完成任务的产物清理”规定后续默认清理，活动依赖/正式运行发布及用户数据排除。没有改业务实现、重测或安装。

## 2026-10-19 · 0.2.2 Windows/APK与差分已发布

实现228d4ed含8063233照片/更新provider隔离；#521 Rust5+122/core107/双APK/lint/签名NSIS、真实双端差分/签名、API36六项及隔离EXE/API通过，前端19/Python21同源复用。#530固定候选d611312快进main并实际378输入/交付SHA核对；#531一次发布0.2.2/code5成功，两清单/两delta元数据及四公网真实下载大小/SHA匹配。发布前共享Nginx缺LinkOS引用导致旧端点404，原发布器锁内补回引用，其他配置保留，旧0.2.1字节不变并恢复200。准确SHA/失败修正/备份与解耦集中[本轮记录](docs/verification/Release_0.2.2_2026-10-18.md)，稳定根.builds/release-022-20261018。

独占Cargo/Gradle/profile/AVD缓存及两个依赖junction已清理，58份发布/测试文件SHA保持；最终管理归档及磁盘/Git核对见同根cleanup-final.json。macOS按用户决定等待环境；RD-059/060本版系统更新仍待用户集中真机测试，本地修复手机因不匹配公开基线应完整回退。本轮不代理覆盖日常、不推送Git。

## 2026-10-18 · 系统相机保存卡住已恢复并实拍通过

8063233拆分照片/更新FileProvider组件；#514 Huawei和#515 API36复现authority错路。#516 core107/双APK/lint及Resolver/JPEG4项通过，限定解耦通过。#519已同签覆盖原Huawei，原安装时间/inode和7配置/信任文件SHA保持、原Wi-Fi恢复；取消重拍/系统确定后3072×4096原JPEG/实际CF_DIB+CF_HDROP匹配/图库无新增/私有清理通过。RD-063仅关闭所测子项，根因/摘要/旧AVD恢复失败更正集中[本轮记录](docs/verification/Photo_Provider_Recovery_2026-10-18.md)。手机本地修复仍0.2.1/code4，电脑未替换；已按用户授权通知0.2.2发布聊天纳入修复。main有他人camera-flip workbook未提交，保留已提交分支/worktree待干净主线FIFO快进；未推送/公开发布。证据根.builds/photo-recovery-20261018-01a152bb。

## 2026-10-18 · 日常电脑已更新为手机式界面，原绑定设置保留

用户明确授权日常电脑替换。#511按#506同源156输入构建release/custom-protocol并原样嵌入原0.2.1手机更新资源，隔离实际界面/API通过；#512原子替换当前用户LinkOS/linkos.exe，日常三入口/手机名/设置通过，清除检查参数后普通PID28232。原1条可信绑定、身份及61持久文件、17收件135,123,450字节全部前后SHA一致，原组件/卸载器/启动注册保持。旧2聊天/1任务是内存记录，已私有导出，重启列表为空；手机前后离线，无联机验收。准确SHA/步骤/备份/限制见[部署记录](docs/verification/Desktop_Phone_UI_Deploy_2026-10-18.md)，稳定根.builds/desktop-phone-ui-deploy-20261018；本地标记版本仍0.2.1，未重发公开包/推送，正式对外版本仍须递增。自有编译/profile缓存与依赖链接清理，构建worktree归档及磁盘/Git登记移除；RD-062仅关闭实测子范围，#513仅六文档收尾。

## 2026-10-18 · 电脑同手机布局第一阶段通过

实现464ab8a（含main b73d9b8）：电脑按PhoneLayout改为设备/聊天/设置底部入口、设备卡/四协同/同步短状态与独立详情，设置分组；多目标/草稿/业务所有权保持。#506前端19/TS/Vite、Rust122、Edge14组/浅深宽窄及实际嵌入前端Tauri测试EXE/API通过；#507升级脚本新旧导航静态兼容通过，限定解耦通过。#508候选23e07fb已快进main，实际156输入及脚本/EXE核对通过；独占构建/profile缓存与两个依赖junction清理，管理worktree归档、磁盘/Git登记移除。证据/失败修复/摘要及55保留文件集中[本轮记录](docs/verification/Desktop_Phone_UI_2026-10-18.md)，稳定根.builds/desktop-phone-ui-20261018；实体待RD-062，原业务矩阵保持。原生为custom-protocol开发验证程序，非正式安装包；未替换日常两端/发布/推送，后续正式包先递增版本。#509仅四文档收尾。

## 2026-10-18 · 投屏窗口画面占比第一阶段通过

实现4594ad2，独立codex/screen-fill-90：JPEG/AVC按手机比例适配普通窗口、取消底栏/边距、控制栏叠放并自动隐藏，保留完整画面/全屏/精确停止/焦点。#501当前两APK与实际API36 AVC生命周期OK1，横竖屏/全屏返回内容99.80%–99.95%；同源前端19/浏览器与Rust122/隔离EXE沿#499/#500，限定解耦通过。#502固定候选6da8067快进main，实际373输入/3载荷及两项换行差异核对通过；自有编译/AVD/profile缓存和依赖junction已清理、管理worktree归档并核对移除。失败修复、产物SHA、视觉范围及清理集中[本轮记录](docs/verification/Screen_Viewer_Fill_2026-10-18.md)，稳定根.builds/screen-fill-90-20261018-01a14e6b。实体RD-061待集中验收，日常两端0.2.1保持，未发布或替换/推送；#503仅四文档收尾，后续正式包先递增版本。

## 2026-10-18 · 手机已更新0.2.1，原绑定数据与双端重连通过

#496真实Huawei从手机网络更新缓存、本人系统授权/确认安装0.2.1/code4，实际APK与正式SHA一致；首次安装时间/inode515924保持，受控快照8/9原文件及4偏好保持，1条原电脑身份/公钥保留。电脑IP变化导致初期旧地址重试，未输入地址/重绑前应用自动发现并恢复；另一次实际断开冷启2.84秒原身份Wi-Fi重连、双向各1测试消息确认。电脑原身份/设置及信任权限保持，仅last_seen正常更新。两端现0.2.1、电脑普通PID15516/手机设备页保持连接。临时旧APK和496/493远端XML清理；必要私有备份/证据保留.builds/phone-upgrade-021-20261018-01a14e6b。[本轮记录](docs/verification/Phone_Update_0.2.1_2026-10-18.md)集中命令、自动地址恢复时序与限制；RD-059只关闭已测子项，后续差分及异常矩阵仍待测。#497仅六文档收尾，未改源码/构建/发布/推送。

## 2026-10-18 · 电脑已实际自动升级0.2.1，原绑定与设置保持

#493正式下载/可见等待门槛通过后因物理Esc中断；用户明确恢复仅电脑后，#494收起主窗，原更新器约33.33秒后安装重启。普通PID7676实际EXE/安装记录/API为0.2.1且current；原身份/可信绑定/连接/剪贴板/名称五文件逐字节一致，原1条绑定及NSIS缓存、组件/系统DLL核对通过。原手机前后离线，未验证实时重连；本轮未执行代理ADB/手机UI或手机安装，但电脑内置USB准备APK自动发生，手机界面报告仍0.2.0。收件目录16文件可读，摘要采于替换后，不冒充前后字节比较；非空历史未测。准确证据/中断/限制集中[本轮记录](docs/verification/Desktop_Update_0.2.1_2026-10-18.md)；RD-059仅关闭电脑已测子项，RD-060及手机继续待测。自有观察已结束、私有备份/证据保留.builds/upgrade-021-20261018-01a14e6b，#495仅文档收尾，不推送。

## 2026-10-18 · 0.2.1双端完整包与差分已发布

应用bf3f098/#486通过并由#487合入main；路由工具2dde072经#489的21项离线检查后由#490合入。#488完整包发布后补查差分404，曾过早写通过的备注已明确更正并保留历史；#491独立配置修复成功，已发布载荷不变，两端差分JSON及完整/差分四条公网下载均200、长度匹配。当前渠道0.2.1/code4；0.2.0首次升级用完整包，新版支持后续更小差分，实体安装仍待[RD-059–060](docs/verification/Real_Device_Pending.md)。43产物保留，自有编译/AVD/profile缓存清理，管理worktree归档并核对磁盘/Git登记移除。证据/签名/尺寸/失败及回执集中[本轮记录](docs/verification/Dual_Platform_Release_0.2.1_2026-10-18.md)，稳定根.builds/release-021-20261018-01a14e6b；#492仅文档收尾，未安装日常，不推送。

## 2026-10-18 · 体验简化已合入main

实现a41f875；主代理落实用户列出的八项繁琐点与新版三项疑点。#481发现窄屏折行/旧术语后清理修正，最终#482：前端18/Rust124/core106/两APK/lint/Vite、API36九项仪器、双目标呈现夹具和真实隔离EXE/API通过；限定解耦通过。#483固定候选3306d59快进main，实际361输入核对（8文件仅换行、Git blob一致）及29产物SHA保持。[本轮记录](docs/verification/UX_Simplification_2026-10-18.md)集中证据/失败/清理，稳定根.builds/ux-simplification-20261018-01a14e6b；实体待[RD-056–058](docs/verification/Real_Device_Pending.md)。自有测试资源、编译/AVD/profile缓存和两个依赖junction已清理，管理worktree已归档；日常0.2.0保持，未发布或推送，后续正式包须递增版本/code。

## 2026-10-18 · 双端0.2.0已安装，原子代理界面复查部分完成

#479已用#473正式NSIS/同签APK将日常两端更新至0.2.0/code3，系统摄像头DLL匹配；安装前后数据/信任保留、实际版本及原绑定Wi-Fi认证连接通过。手机主要入口已由同一子代理实时只读复查，Windows仅完成连接及更新可见范围，工具收到物理Escape后停止，整票interrupted；不能称两端全项完成。当前普通PID31904，逻辑安装目录LocalAppData/LinkOS、实际Codex路径重定向及未验证的登录启动边界，见[本轮记录](docs/verification/UI_Review_0.2.0_2026-10-18.md)。证据保留.builds/ui-review-020-20261018-01a14e6b，临时APK/远端XML清理，两端留运行；RD-054/055仅更新所测子项，其余仍待集中。未改运行源码、未推送。

## 2026-10-18 · 自动体验0.2.0已合入并发布Aurora

实现9a4bb97（0.2.0/code3），#473通过并登记[RD-052–055](docs/verification/Real_Device_Pending.md)，#474/#476快进main并实际核对输入/载荷通过；发布工具1f2fa86/#475九项回归通过。首次发布404并精确回滚；用户明确允许恢复一次后09:27:55Z部署成功，双端HTTPS清单通过，下载位于[nuxusaurora.cn](https://nuxusaurora.cn/#tools)。准确证据/失败/解耦/发布回执集中[本轮记录](docs/verification/Automatic_Experience_2026-10-18.md)；稳定证据及release-473在D:/tool/LinkOS/.builds/automatic-experience-01a14e05。自有测试资源/缓存及依赖junction清理，管理worktree归档结果见同根cleanup-final.json；共享依赖、日常PID31604与真实手机保持，未推送Git。旧版首次须安装0.2.0，系统通知访问/手机声音/安装确认仍保留；实体和下一版本安装待集中。

## 2026-10-18 · 媒体输出修复已合入main

#468原样保存既有workbook收尾，设计分支仅同步该文档；#469固定候选8d08c957已快进main。合入后在实际main核对78项源码输入及3个交付组件；一项既有CRLF差异经规范化和Git blob核实相同，运行代码未改，复用第一阶段#459/#465及真机#460/#467。当前稳定交付delivery-posix、手机原434；30分钟无安全锁熄屏双采集与本次语音试听通过，PIN锁/深度Doze/撤权及延迟回声等仍按RD-051待测。主代理限定解耦复查通过。管理工具因工作区归属另一聊天拒绝附属，保留已合入的干净worktree；不推送或重新部署。合入、核对及清理限制集中[本轮记录](docs/verification/Media_Output_Merge_2026-10-18.md)。

## 2026-10-17 · 长时熄屏与语音子项通过

c179e49摄像头POSIX帧替换修复，#465 Rust120项/系统相机120秒通过；#467 Huawei原434手机双采集熄屏1800秒、实际视频48814非黑样本及CABLE消费通过，mic90667包淘汰27。10秒样本无削波，用户试听“清楚连续，无明显杂音”。采集/消费者/helper/临时目录清理，身份/信任/设置保持，当时普通PID31604留用。USB充电/无安全锁，不代表深度Doze；详见[长时验收](docs/verification/Media_Lock_Audio_2026-10-17.md)与RD-051。当时main fe16623有他人workbook未提交，合入状态已由上节更新。

## 2026-10-17 · 媒体输出修复已部署并完成单项真机复测

实现3617b61/dad09d8/aab023b，最终第一阶段#459、Huawei第二阶段#460通过：麦克风7371包淘汰0，双采集前台/HOME各30秒，Windows虚拟相机前台/后台均完整10秒约23fps、非黑且变化；实际CABLE信号、精确停止、取消、断连及资源清理通过。原434手机不重装，电脑完整delivery-final5及注册DLL匹配，普通PID19488原Wi-Fi连接、身份/信任/设置保持。失败、准确摘要/命令和限定解耦集中[恢复记录](docs/verification/Media_Output_Recovery_2026-10-17.md)，唯一清单RD-051只关闭所测子范围；长时锁屏/撤权/主观视觉听感等仍待集中，photo/RD-047保持。

本分支codex/media-output-recovery已提交，worktree保留；main仍fe16623且有他人未提交workbook七行，未满足干净合入条件，未持合入票、不推送。干净main可用后按FIFO申请固定候选快进；若main前进先同步并按规则复验。测试票、采集、临时目录/测试profile和编译缓存均已清理，持久证据及原组件/配置备份仅本地ignored保存。

## 2026-10-17 · 实时摄像头局部通过，麦克风输出阻塞复现

#444在原434双端组合/Huawei API31完成第二阶段单项测试，332源码输入与434一致。摄像头约12fps输入、HOME30秒及实际rotation1期间持续、电脑精确停止/清理通过；Windows能枚举虚拟摄像头，但FFmpeg DirectShow两次超时，系统端实际画面未通过。麦克风CABLE Output实际10秒非静音信号通过，随后输出阻塞；前台且无FFmpeg的独立轮在549包同错，持续性失败，不能归因为仅后台或监听器。#444 failed清理释放，RD-051及关联项保留局部结论，photo和RD-047保持。证据、准确版本、限制及后续定位集中[本轮验收](docs/verification/Camera_Microphone_Real_Device_2026-10-17.md)。无业务修改/构建/安装；普通应用留用，不推送。

## 2026-10-16 · 系统相机真实对焦与成片子项通过

#436已将e006966快进main，实际332输入与#434一致。#437两端已更新phone-package-434/delivery-434，Huawei同签/首次安装时间和数据inode/停止时信任库和偏好保持；电脑普通PID24068身份/信任/配置保持，真实页面正常。用户在实际com.huawei.camera确认“现在清晰，对焦正常”；ADB快门及确认，3072x4096原JPEG送达、PIL完整解码、CF_DIB+CF_HDROP指向实际照片、全部MediaStore图片ID无新增、私有system-photo空且无采集服务。第一张成片仍模糊，未据取景直接认定成片通过；#438用户放稳后重新系统对焦/拍照，实际查看第二张键盘主体清晰，回传/clipboard正常且退出清理通过。**photo系统相机与成片子项通过**；原camera网络流/麦克风/后台及其他集中矩阵继续待测，不将此结论扩大。实现eb2384b；本轮未推送。

证据：`.builds/system-camera-photo-20261016/deploy-437`与`retest-438`，含私有备份、准确APK/配置回执、收件快照/图库与清理记录；隐私资料不提交。

## 2026-10-16 · 系统相机拍照第一阶段通过

实现eb2384bbe872c91a64d6f253f73d5ba62283d22a，基线main98b1218。#431全屏大小/流畅用户确认通过，但取景与成片都模糊，对焦子项失败；两端428保原身份配置更新，照片已送达/图片剪贴板就绪、采集退出，用户随后要求系统相机。新photo入口使用SystemPhotoActivity/TakePicture及单文件FileProvider授权；Camera2实时camera/microphone保持。#434最终两APK/lint/设备10、系统相机取消重拍/90与0旋转/实际TLS照片和图库/临时清理（设备1宿主1）通过；core98及Camera2回归设备1宿主1同源#433。正式custom-protocol配套phone-package-434/delivery-434已保存；332输入source-434.json、artifacts-434.json和系统相机截图在.builds/system-camera-photo-20261016。OEM对焦、回传、相册和原配置仍待真机，不以模拟器代替。限定解耦和主代理复查通过，不推送。

## 全屏相机第一阶段通过（2026-10-16）

全屏相机实现 f02228f62638c4883977a17a137519695c0d1b8a：第一阶段#428两APK/lint、8项设备测试、实际Camera2横竖屏全屏尺寸/旋转/HOME返回/拍照TLS与图库及临时清理（设备1/宿主1）通过；core98沿用同源#425，配套custom-protocol正式包已构建。428桌面页面检查因用户Esc停止，仅复用同源425页面证据。原生服务/协议/原JPEG与绑定配置不改；centerCrop仅本地取景，系统栏退出恢复。使用ios-hig-design/avoid-ai-design落实满屏画面、48dp操作与88dp快门，限定解耦及主代理复查通过。实体全屏视觉/流畅、横竖屏、快门/停止及系统栏待复验；原RD-051网络camera/麦克风矩阵仍待测。证据与摘要在.builds/camera-fullscreen-20261016（source-428.json329项、artifacts-428.json、portrait/landscape-428.png）；不推送。

## 直接取景实体通过，转全屏相机UI（2026-10-16）

#423手机已同签覆盖native APK(cb6992…)，原数据/绑定配置保持，原Wi-Fi照片送达。相机线程稳定约1–1.5%单核、独立gfx约29.6绘制/秒，用户实际观察确认“画面已经流畅”；ADB快门实际JPEG/图片文件剪贴板格式/图库无新增/临时清理通过，采集退出。用户新要求相机式全屏，须独立设计worktree实现并重新验证；电脑当前delivery-417/PID29788、手机phone-package-417。RD-051网络camera/后台/麦克风等仍待测，详情[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)。不推送。

## 已合入直接取景版，待USB完成手机更新（2026-10-16）

#420已将72fcb4c快进main，实际328输入与#418一致。#421电脑delivery-417更新到普通PID29788，身份/绑定/配置保持，实际页面正常；但手机ADB列表为空，preflight失败、没有安装或清数据动作，手机仍上一轮phone-package-407，直接取景实体未测。已请求用户USB重连，恢复后新票先preflight成功再同签覆盖phone-package-417、核对Wi-Fi原绑定及取景连续性/快门。准确状态见[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)开头。保留worktree与证据供续测，无活动测试票，不推送。

## 直接取景候选已完成第一阶段（2026-10-16）

实现94a6d87，基线f9b744a。#414用户明确按钮/滑动正常，仅取景不连贯；第三轮改直接Camera2/TextureView输出，原照片JPEG与网络媒体契约保持。#418最终328输入、输出/YUV7、扩展实际Camera2-TLS/采集中旋转/HOME隐藏返回/照片与目录全流程设备1宿主1、最终手机截图和正式电脑窗口/API通过；core98/lint同源415/417，限定解耦与主代理复查通过。RD-051仍失败待实体连续性复测，准确历史失败/产物/限制集中[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)。准备本地排队合入及保留原配置更新，不推送。

## 桌面页面恢复，第二轮相机实体待复测（2026-10-16）

#409已合入74403de并核对326输入；#410手机更新并保留数据，但直接Cargo包缺tauri/custom-protocol导致桌面访问devUrl失败，旧API冒烟不能证明页面通过。#411同源码正式特性重建，#412已保持原身份配置部署delivery-411并实际查看普通窗口，聊天页正常、原手机Wi-Fi已连接，PID29104；手机phone-package-407。RD-051仍待新版实体复测，详细纠错/证据在[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)开头。无采集残留，不推送。

## 相机性能第二轮候选（2026-10-16）

实现c3317d5，第一轮实体#404约20–31%单核但用户仍卡；#405采样定位旋转/JPEG，第二轮移除本地CPU位图旋转并隔离像素刷新。#407最终326输入、方向/YUV5、Camera2/TLS照片/生命周期设备1宿主1、原布局截图、内嵌新APK完整EXE和隔离启动通过；core98同源406，限定解耦/主代理复查通过。RD-051失败待新版实体复测，camera网络流与完整矩阵未通过。证据及原失败集中[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)。仅本地提交，准备排队合入、保持原配置覆盖复测，不推送。

## 相机预览负载优化第一阶段通过（2026-10-16）

实现6b97e5e，main基线51d28d5；原Huawei photo-only #400相机线程99-103%单核。按行YUV拷贝/照片预览跳过网络重编码/中间位图回收；#401 core98/两APK/lint0、YUV3、实际Camera2-TLS照片及导航取消设备1宿主1、完整内嵌新APK的EXE与隔离启动通过。限定解耦/主代理复查通过，真机RD-051及RD-036/041/049相机性能待复测；准确证据与微基准限制见[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)。准备合入并继续原集中验收，不推送。

## 集中真机局部通过，拍照整机卡顿待定位（2026-10-16）

#397已将API候选631e822快进main并核对322输入；#398普通电脑PID21816更新且原身份配置保持，真实Wi-Fi双向文件/实际Explorer定位与缺失拒绝/照片JPEG及剪贴板格式与图库无新增/共享目录60文件4页和fetch通过，原共享关闭已恢复。用户确认拍照时整个手机界面卡，性能子项失败、整票failed清理释放；投屏/胶囊/通知等继续待测。证据与未确证负载假设集中[本轮补充](docs/verification/Main_Dual_Deploy_2026-10-16.md#398-后续真机与拍照卡顿反馈)。先在独立worktree定位相机负载，不能把送达当流畅，不推送。

## 集中验收电脑API第一阶段通过（2026-10-16）

实现baca94a，独立codex/acceptance-desktop-api，基线e4d1da7；#395新API实际TLS双向1MiB连续两轮、错误pin及releaseEXE快照/拒绝/实例限制通过，Rust5+110/release同源#394。限定解耦/主代理复查通过；原失败/超时原因限制及命令集中[本轮证据](docs/verification/Acceptance_Desktop_API_2026-10-16.md)。RD-050及关联旧项待真机，准备排队合入再继续原集中验收，不推送。

## 最新main双端已更新，集中验收继续（2026-10-16）

基线1a34413，#390完整同源双端构建/core98/npm15/Rust5+107/API36UI24/真实TLS双向API桥及隔离releaseEXE通过；#391保留原绑定配置覆盖Huawei与普通电脑，原Wi-Fi认证/双向消息/手机到电脑3067字节哈希一致通过。完整集中验收未完成，#391 interrupted释放；需独立worktree补必要电脑API再继续。版本/首次环境失败/证据/备份及边界集中[本轮记录](docs/verification/Main_Dual_Deploy_2026-10-16.md)。普通新版留用，不推送。

## 手机升级与投屏恢复旧工作区已归档（2026-10-16）

所属聊天#380已管理归档phone-app-update与screen-recovery-fix；两个archived_worktree附件、磁盘/Git登记移除及原分支保留均已核对。必要ignored证据迁移并逐文件SHA确认，原D盘发行/日志/备份和共享工具保持；稳定位置及回执集中[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天已归档phone-app-update与screen-recovery-fix2026-10-16)。#386仅文档收尾，无新功能验收、构建、设备操作、部署、关机或推送。

## 电脑音频API旧工作区已归档（2026-10-16）

所属聊天#376已管理归档desktop-audio-api，附件已转为archived_worktree，磁盘目录和Git登记均已移除；干净旧HEAD4940497已在main，原分支/提交与可恢复快照保留。19份ignored文件补存、268份既有稳定文件SHA复核一致，共享工具保持。保存路径及回执集中[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#desktop-audio-api-所属聊天归档完成2026-10-16)；#384仅文档收尾，没有新增功能验收、设备操作、部署或推送。

## 共享耳机旧工作区已归档（2026-10-16）

所属聊天#375管理归档shared-headphones，附件已归档，旧磁盘目录/Git登记移除，干净808c40a在main、分支/提交保持。89份APK/报告/前端/截图/日志/摘要迁移后及归档后SHA一致；原D盘5项产物/回执保持，共享junction只解除自身，净逻辑回收约83.81MiB。新位置与回执见[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#shared-headphones-所属聊天归档完成2026-10-16)，历史共享耳机证据已更新引用。#383仅文档收尾，不续跑历史开发/测试/部署/关机待办，不新增功能验收或推送。

## USB升级API31旧工作区已归档（2026-10-16）

所属聊天#377管理归档usb-update-api31：干净旧HEAD2a9b0be已在最新main，附件已归档，磁盘/Git登记移除，分支和提交保留。20项ignored证据迁移、原D盘97项产物/备份SHA保持，共享junction仅解除自身。准确路径/回执见[旧工作区释放补充](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天后续完成usb-update-api31)。本次仅清理及文档，无构建/设备/部署/推送；历史未完成待办不续跑，其他任务保持。

## 后台换网旧工作区释放（2026-10-16）

所属聊天在#364已完成管理归档，seamless-network-recovery旧目录（约252.36MiB）和Git登记移除，分支/提交及可恢复附件保留。189份必要文件复制前后及归档后SHA全部一致，D盘约75.71MiB独立内容，稳定根 `.builds/old-worktree-release-20261016/seamless-network-recovery-preserved` 保留原相对路径。恢复入口、去重/空间口径与回执集中[归档记录](docs/verification/Seamless_Network_Recovery_Archive_2026-10-16.md)。本轮仅文档/归档核对，不继续历史开发/部署/测试，不新增功能验收，不推送。

## 旧worktree释放结果（2026-10-16）

所属screen-background-fix已由#369管理归档，附件/磁盘/Git移除及47项保全、稳定根85项原文件SHA核对通过；分支/提交保留，APK/日志/rollback仍在`.builds/screen-background-fix-20261011`，新增报告在其`worktree-preserved-20261016/`。详细回执集中[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天后续完成screen-background-fix)；只收尾归档，无构建/测试/设备/部署/关机/推送，不继续旧待办。下方14个为首次盘点历史。

#358已移除普通pairing-key worktree并核对磁盘/Git登记；348份必要产物/证据迁移且SHA一致，扣除保留副本净释放约1.71GiB。14个管理worktree逐个被跨聊天归属拒绝，仍保留约1.33GiB（不含共享链接目标），须由所属聊天归档。Windows长路径残留已清理，分支/提交和共享工具保持。旧pairing-key产物路径现指向`.builds/old-worktree-release-20261016/pairing-key-preserved/`，原相对路径不变。完整回执与限制见[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md)；#359只文档收尾，未部署/推送。

## 三个旧分支已合入main并清理（2026-10-16）

#354候选6f98c9e已快进main，实际320运行/测试输入匹配，三旧分支完整历史均包含。#355回收本轮约4.51GiB独占中间缓存，APK/日志/摘要/截图保留；本轮管理worktree已归档，磁盘/Git登记移除。#356只文档收尾，第一阶段证据与失败/视觉限制见[整合记录](docs/verification/Legacy_Three_Integration_2026-10-16.md)；第二阶段RD-036/037/038/041/042/046仍待用户集中真机测试。未部署/推送；其他旧worktree和历史证据保持。

## 三个旧分支整合第一阶段通过（2026-10-16）

用户要求的desktop-media-receive/island-clipboard/photo-transfer-fade已在独立整合分支保留历史合并，最终实现 `a17d50ad223d9d5423186878e6076d1ff4770a2e`；#348/#350/#351/#353自动、原生probe、API36真实认证剪贴板/Camera2照片、相册无新增/临时清理及两端终态检查通过。保留main新导航/扁平胶囊/通知音频投屏/4096分页/8秒定位与焦点。限定解耦及主代理代码复查通过；真机范围仅维护RD-036/037/038/041/042/046，未部署/推送。失败/源码/产物/视觉限制及main合入回执集中[整合记录](docs/verification/Legacy_Three_Integration_2026-10-16.md)。

## 三支顺序整合完成（2026-10-16）
三支已依次同步、复验并合入：#334 b3c2770、#338 59ccd77、#345 faab4b1；第一阶段通过，真机/原生验收仍按RD清单。#346回收约5.92GiB本轮独占中间缓存，161份保留证据SHA一致。三个干净且已合入的管理worktree因跨任务归属拒绝归档，仍保留；通知同步未操作，不推送或部署。当前产物路径、复跑限制及完整回执见[收尾记录](docs/verification/Sequential_Branch_Integration_2026-10-16.md)。

## 手机设备优先布局第一阶段通过（2026-10-16）

用户批准“设备优先”；#341已将候选e89108d从59ccd77快进main。最终#339两APK/lint0/API36 UI24通过，同源core98及实际TLS Camera2/分页/SAF/HOME设备1+宿主1沿用#337；限定解耦通过。相同页面浅深/窄大字/横竖实际IME沿用#335，胶囊#336。main实际140输入字节相同，gradlew.bat仅LF/CRLF，详见[布局证据](docs/verification/Phone_Device_Layout_2026-10-16.md)。管理worktree及自己的D盘独占缓存/宿主副本已清理，APK/截图/命令保持；#343仅文档收尾，不推送。日常手机未覆盖，RD-049待集中真机验收。

## 收件位置入口整合复验（2026-10-16）

实现7c85a80，已同步main59ccd77（含本轮前两支）；#340前端15/Rust5+107/调试EXE/实际Edge组件宽窄与快捷键、错误、减少动效和焦点通过，截图已查看，限定解耦通过。RD-042更新版本待用户集中真机测试，原生Explorer/真实收件未测。第一支#334、第二支#338已合入，管理归档受跨聊天归属限制，记录见[整合证据](docs/verification/Receive_Location_Integration_2026-10-16.md)。通知同步未操作，不推送。

## 胶囊扁平化同步复验（2026-10-16）

实现b211801，已同步main b3c2770；#336 core98/两APK/lint0、API36几何边线14/12组字号Bitmap、实际四边/44dp外缘触区展开及草稿保留通过，截图已查看，限定解耦通过。第二阶段RD-046后台胶囊子范围待集中真机测试。第一支#334已合入；详情及归档限制见[整合记录](docs/verification/Island_Slim_Integration_2026-10-16.md)。

## 功能隔离同步复验历史（已由#334合入）

实现0026831，main基线5cbe14a；#330第一阶段及限定解耦通过，#328同源Android98/两APK/lint0，#330前端15/Rust5+103/设备7+实际TLS仪器1与宿主1通过。目录采用主线4096字节分页，保留通知/音频/投屏；第二阶段按唯一真机清单待集中验收。详见[整合记录](docs/verification/Feature_Isolation_Integration_2026-10-16.md)。

## 通知同步与快捷操作，第一阶段通过（2026-10-15）

用户明确授权直接回复及原通知按钮；独立codex/notification-sync，基线a1bedd0。手机逐应用白名单/系统通知访问与双端开关，电脑通知列表/准确版本动作/回复/关闭及loopback API已实现。#322补齐手机设置UI，复用#320 core92/lint0/真实NLS与TLS三操作/隔离EXE API/前端宽窄预览及#316 Rust5+95，限定解耦复核通过；失败、队列误启动记录、源码/产物与清理集中[通知证据](docs/verification/Notifications_2026-10-15.md)。尚未构建完整发行组合或替换日常两端；真实应用/OEM/锁屏/横幅及深色大字只维护RD-048。实现bbc59ca、RD-048已提交；#325将候选b5f4a8f精确快进main，实际309个生产/测试输入与验证候选一致。管理worktree已归档、独占缓存约5.06GiB已清理，产物/证据保持；#326仅文档收尾，不推送。

## 遗留工作区收尾（2026-10-15）

#321已清理14份旧投屏失败候选并撤销screen-integration中断合并，两工作区干净、HEAD保持。共享耳机/Wi-Fi的两处遗留workbook事实集中保存并收尾；通知同步未操作。三个未合入分支当时因main普通程序占用搁置，现需同步最新main及复验，未擅自合入。详情与验证边界见[收尾记录](docs/verification/Worktree_Closeout_2026-10-15.md)；#323纯文档本地提交，不推送。

## 旧耳机构建缓存清理（2026-10-15）

FIFO #317 删除两批已结束耳机构建的 Cargo 中间目录，约3.10 GiB；124项保留文件SHA-256一致，日常发行组合、备份、证据及通知同步活动构建保留。详情见[清理补充](docs/verification/Cache_Cleanup_2026-10-13.md#2026-10-15-补充清理)。无功能或设备验收变动；#319仅文档收尾，不推送。

## 共享耳机用户实测通过，记录收尾（2026-10-15）

用户明确确认已自行测试通过并要求记录合并；RD-047本次共享耳机问题按用户验收通过关闭，取消此前间断诊断修复待办。实现92e3fbb已在main，无新业务代码待合入；#314仅文档维护、静态核对及本地提交，不推送。用户反馈原文、版本未重新核对及扩展矩阵限制集中见[专项补充](docs/verification/Shared_Audio_Matrix_2026-10-13.md#用户自行验收补充2026-10-15)，当前清单以[RD-047顶部](docs/verification/Real_Device_Pending.md)为准。下方#312失败及下一步描述是当时历史，不再表示当前待修复状态。

## 共享耳机双向长时测试完成，电脑耳机方向待修复复测（2026-10-13）

#312第二阶段已清理释放，整票failed：现有日常组合与原绑定保持；电脑声音到手机耳机的普通/Home/完整锁屏受控15分钟子范围及准确停止通过，手机声音到电脑耳机在三个场景均有听感间断。首次手机耳机名义锁屏被唤醒/停媒，未作完整通过，已另补完整5分钟；当前分项统一见[RD-047](docs/verification/Real_Device_Pending.md)，版本、反馈、命令与证据集中[专项记录](docs/verification/Shared_Audio_Matrix_2026-10-13.md)。普通PID23584留用，音频共享/服务/子进程及独占缓存已清理，本轮没有创建worktree。无业务代码改动，#313仅文档静态核对和本地提交，不推送。

下一步在独立worktree定位手机采集/确认窗口→Windows有界播放队列→原生render的丢帧或欠载位置，先补仅元数据诊断再决定修复；当前没有测得传输丢包率，约1%听感不能作网络统计。修复按第一阶段再重开RD-047对应真机项；小时级、其他媒体/OEM/异常及完整视觉仍未覆盖。旧#310短旋律及第一阶段证据保留，不与本轮不同方向的失败混为同一结论。

## 连续音频修复已部署，实体耳机旋律单项通过（2026-10-13）

实现92e3fbb，#308第一阶段及限定解耦复查通过；#309已将候选bcdba53快进main，并在main实际源码上重跑原生连续性测试通过。#310已保留原绑定部署helper6bb5c493（EXE e83d9ab7、Huawei APK c2417111不变），用户对15秒原创测试旋律确认“流畅，电脑无外放”；API准确停止、原静音/音量保持、手机服务及音频子进程清理通过。普通PID23584在稳定日常路径留用。准确来源、失败历史、命令、合入与清理回执集中[连续音频记录](docs/verification/Shared_Audio_Continuity_2026-10-13.md)，未覆盖矩阵仅维护[RD-047](docs/verification/Real_Device_Pending.md)。本任务约4.77GiB逻辑构建缓存及临时缓存已清理，必要产物/证据保持；管理工具因worktree归属原聊天拒绝转接，工作区保留待原聊天归档或归属恢复。无未完成代码，不推送。

## 共享耳机本机 API 与电脑静音，第一阶段通过（2026-10-13）

API实现a3950d1，静音修正3a3faea，独立codex/desktop-audio-api，基线fa14d136。五个音频接口与UI共用Hub；Windows采集Bridge持原生静音租约，停止/故障/父进程退出恢复原mute且不改音量/默认设备。#295 Rust5+89、虚拟WASAPI静音PCM/恢复/故障、实际API36认证回执及五API、npm15/build和发行EXE合作退出通过；限定解耦复核通过。当前发行e83d9ab7 EXE/5006821b helper，手机同源c2417111；准备同步最新main及单项真机复测。#287用户已听到手机AirPods提示音，但电脑也外放，整票failed；新版本尚无听感结论。准确输入、产物、失败与清理集中[本轮证据](docs/verification/Desktop_Audio_API_2026-10-13.md)，声音/异常/视觉只维护[RD-047](docs/verification/Real_Device_Pending.md)。用户已授权耳机连手机、同Wi-Fi、只在耳机播放及停止恢复；接口不足需补建并写md。不推送；全部合入且无依赖后归档本设计工作区并回收独占缓存。

## 电脑本机 API 旧工作区归档（2026-10-13）

#293 完成 Codex 管理归档，旧目录和 Git worktree 登记已移除，C 盘可用空间当轮观察增加约 5.34 GiB。此前复制且核对的 182 个原文件（343.28 MiB）随后按用户明确“这些都删了”“直接删除，我给你授权”全部删除；`D:/tool/LinkOS/.builds/desktop-local-api-20261012` 已不存在。源码/Git 可恢复归档、主目录日常程序和其他任务保持；当时 APK/EXE/原始验收备份已不再保留，后续复验重新构建取号。当前状态、删除回执及恢复边界集中[归档记录](docs/verification/Worktree_Archive_Desktop_Local_API_2026-10-13.md)。#299 仅文档收尾，本地提交，不推送。

## 原编号发现工作区已管理归档（2026-10-13）

trusted-device-discovery旧checkout已由Codex管理归档，目录及Git worktree登记移除；必要产物/验收证据迁移到D盘稳定根并通过102项摘要核对，C盘可用空间观察增加约4.50 GiB。归档回执、恢复入口、保留目录和静态核对见[归档记录](docs/verification/Trusted_Device_Discovery_Archive_2026-10-13.md)。仅维护文档，未改业务源码或新增功能验收，不推送。

## 旧构建缓存清理（2026-10-13）

#282 删除 110 个 Cargo 中间缓存目录，逻辑大小约 57.136 GiB；1794 项保留产物/证据摘要全部一致，当轮 D 盘实际可用空间增加约 48.545 GiB。活动构建、日常 EXE 配套、共享工具及全部 17 个额外 worktree 保留。#286 后续申请已取消，第二批计划未执行；管理归档权限、未合入/未提交及活动依赖条件详见[清理记录](docs/verification/Cache_Cleanup_2026-10-13.md)。#288 仅文档核对与本地提交，不推送，无新增功能验收结论。

## 双向可选共享耳机，第一阶段通过（2026-10-13）

实现70449ce，独立codex/shared-headphones，基线3eeb399；同步最新main文档后a1a4f93，运行源码摘要保持，#274复验通过。耳机固定连手机或电脑，另一端经可信Wi-Fi发送立体声PCM并在耳机端混播，独立音量、两端/通知停止；不管理蓝牙配对/默认设备。#273 core88/Rust5+84/双APK/lint0/API36十二项通过，#270/#272适用原生链路、短PCM双向认证与实际界面证据复用，限定解耦复核通过。准确产物/源码、失败修复、清理与保留项集中[验证记录](docs/verification/Shared_Headphones_2026-10-13.md)，第二阶段只维护[RD-047](docs/verification/Real_Device_Pending.md)。当前未部署日常手机/电脑，真实AirPods混播、延迟/路由/后台及活动视觉待验收；发行EXE/配套helper及同签名APK须按本实现构建，版本未递增，不把旧同版升级包当新实现。Windows共享所选播放端全部应用声音、发送端仍可能出声，私人通话先停止。必要证据保留，自己的测试/AVD资源及缓存已清理；#275已将固定候选808c40a精确快进main，合入回执及仅行尾差异核对见验证记录；#276仅文档收尾。不推送。

## 后台换网真机两轮通过（2026-10-13）

#265已同签名覆盖Huawei API31的0f0e2289 APK并保持原绑定；用户开启后台胶囊导致夹具全偏好比较失败、WPS占53317导致电脑Wi-Fi启动失败均如实保留。用户授权结束精确WPS云进程后，#266手机Home/ChatService、STA/AP/VPN并存及电脑蓝牙关闭条件下两轮真实Wi-Fi/热点往返、新认证/TCP/专用消息与每段60秒稳定通过；手机发送方向也收到一次。恢复仍约19–35秒。原Keystore可用、DPAPI字节/两端唯一信任及权限保持，电脑原网络/通道恢复，普通新版留用，测试资源释放。详细版本、命令、失败与清理见[本轮证据](docs/verification/Background_Network_Retest_2026-10-13.md)。业务源码未改，第一阶段/限定解耦沿用#261，长时/锁屏/OEM/文件/投屏及视觉继续[RD-045/046及继承项](docs/verification/Real_Device_Pending.md)；不推送。

## 后台发现出口修复，第一阶段通过（2026-10-12）

独立codex/seamless-network-recovery，基线dc895eb。#255/256实际发现查询绑定WIFI|VPN/tun0；已修复为非VPN物理Wi-Fi与并存热点各自IPv4查询。#258有效RED，#259 core84/双APK/lint0错误，#261官方API36 B平台5与原绑定UDP/Keystore/Room/TLS恢复/撤销1通过，限定解耦复查通过，清理完成。准确命令/摘要/失败夹具及限制见[证据](docs/verification/Seamless_Network_Recovery_2026-10-12.md)。手机新版未部署，真实后台复测仍待完成，状态只维护[RD-045/046](docs/verification/Real_Device_Pending.md)。电脑用本机API，不使用Computer Use，不推送。

## 电脑本机 API 已部署，后台切热点未恢复（2026-10-12）

实现13c860c，用户要求电脑API替代Computer Use。#249/#250自动回归、API36真实TLS/Keystore及发行EXE第一阶段通过，限定解耦复核通过；#252将候选a91ba63精确快进main，#253 fe66c42f普通EXE/桥/DLL已部署，原DPAPI/信任公钥/权限及电脑通道偏好保持，手机仍61bf93e APK未重装。API和前台Wi-Fi/热点消息子范围通过，两端各1条，无新增重复；前台恢复约27–36秒。用户开启后台后Home+ChatService运行时切热点超过110秒未认证，整票failed，不能称无感通过。下一步独立worktree查清STA/热点并存与后台恢复，保留安全及暂停语义。准确版本、失败、计时限制与清理集中[证据](docs/verification/Desktop_Local_API_2026-10-12.md)，状态只维护[RD-045/046](docs/verification/Real_Device_Pending.md)。自有观察器/测试资源已结束，正常API电脑及用户后台服务留用、电脑原通道已恢复；#254仅文档收尾，不推送。

## 换网新版已部署，手机旧重复电脑已清理（2026-10-12）

#239完整发行构建/同签名校验通过，#240已将a8df6e9 EXE及61bf93e APK覆盖日常电脑/Huawei API31，原DPAPI、信任及手机原安装/数据保持。#240 Esc/#241及#243 USB中断历史保留。#244已在产品UI核对并删除未连接的旧c53070f1本机记录，保留当前e1b92a6f；Room/实际页面只剩1台电脑、冷启原Keystore蓝牙认证恢复，电脑原身份/手机信任权限及保留记录字段保持。用户反馈未重新绑定，旧/新身份的创建过程未确证，不按名称/IP自动合并公钥。准确版本、辅助核对失败/修正、视觉和清理证据集中见[部署诊断记录](docs/verification/Trusted_Discovery_Deploy_2026-10-12.md)，唯一[RD-045及继承项](docs/verification/Real_Device_Pending.md)仍保留Wi-Fi/热点完整换网、双向业务、名称/显示和投屏未验收矩阵。无业务源码变更，task-cache已清理、活动登记结束、测试资源释放；普通新版留运行，#245只文档收尾，不推送。

下方“未部署”等描述保留各轮当时状态；当前部署以上节为准。

## 固定编号发现与自定义名称（2026-10-12）

实现7b915ca，独立codex/trusted-device-discovery，基线main0263df5；原server_id/公钥保留，UDP53318提供当前地址候选，原TLS/SAN/签名/ready验证后才更新端点。Windows当前物理LAN监听/SAN随地址更新；两端连接设置可保存本机名称，手机可信电脑详情可改本地显示名。手机名下次认证同步，电脑名用于新绑定，不覆盖手机原可信显示名。

最终第一阶段#234 core84、前端15、Rust5+73、双APK/lint0、隔离原生EXE、API36 B实际UDP/原绑定TLS/Room更名旧地址恢复1+宿主1及名称/系统仪器7通过；两端本机名称设置已实际预览，电脑中文长名/空错误/重开与身份字节保持通过。范围限定解耦复查通过。准确版本、失败历史、环境中断/恢复、来源、截图与限制集中见[本轮证据](docs/verification/Trusted_Device_Discovery_2026-10-12.md)；未部署普通EXE/真实手机，新版热点/物理网卡/OEM及显示矩阵按唯一[RD-045及继承项](docs/verification/Real_Device_Pending.md)待用户集中真机测试。

自己EXE/AVD/宿主/reverse/端口及测试profile/task-cache已清理，B原信任/偏好6文件逐字节恢复；命令/日志/产物/私有备份于2026-10-13迁移至D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved，102文件摘要一致，不提交生成物或私密数据。旧工作区的管理归档状态、稳定路径和回执见[归档记录](docs/verification/Trusted_Device_Discovery_Archive_2026-10-13.md)。FIFO #236已将候选d2eb920精确快进main，18个被测输入LF归一后匹配；#237仅文档收尾。准确合入回执见本轮证据，不推送。后续集中测试前构建完整发行EXE及同签名APK、核对原身份/数据与真实serial，不用本轮调试EXE替换完整发行包。

## 集中真机局部验收与热点换网设计（2026-10-12）

#230已failed释放：原绑定Huawei API31/0.1.1诊断APK及普通6d5b797 EXE，在拔USB真实LAN混合使用653.49秒、Home与普通App后台各>60秒及电脑全屏通过；用户换个人热点后Wi-Fi无法恢复，改用蓝牙。停止与换网重叠，不能独立认定完整停止/释放，重授权/锁屏/外设等未继续。版本SHA、实际命令、采样间隙和遮挡限制集中见[验收记录](docs/verification/Real_Device_Acceptance_2026-10-12.md)，当前状态仅维护[RD-043/044与原未通过项](docs/verification/Real_Device_Pending.md)。自有观察进程exit0、缓存清理，普通程序/ADB/其他worktree保留，未改业务或部署，不推送。

用户随后授权“按内置固定编号识别，换网络环境仍可核对并连接”，并追加自定义设备名称。该授权已在上节独立worktree实施；广播地址和名称不产生信任，原TLS pin/签名/授权不放宽。手机实际热点错误/保存端点尚未读取，不把旧IP推断当完整实机根因；原稳定性证据不覆盖新源码。

## Huawei后台投屏断开排查（2026-10-11，配置已恢复）

用户确认华为“应用启动管理”原为自动管理，改为手动管理后恢复。此前真实Wi-Fi投屏拔USB后台重复断开，SocketException先于采集回收，进程未死/电池白名单已放行。实现`5a478f0`仅保存32项私有诊断与可选Home/Settings回归，不改保活、协议或心跳；#227短视频26.52fps及后台各30秒通过，#228追加日志隐私/IO失败仪器2及构建/lint通过，范围限定解耦复查通过。观察器失败/旧ID不能阻断原释放；实际范围、失败与SHA集中见[本轮证据](docs/verification/Screen_Background_Diagnostics_2026-10-11.md)。

Huawei现为0.1.1/code2同签名诊断APK，绑定数据保持；普通电脑未替换，用户已拔USB留正常使用。恢复后未由ADB计时；原绑定真实LAN认证/投屏子范围已补到RD-044，后台配置单项记录在RD-043，完整长时/硬件/OEM矩阵继续按[唯一清单](docs/verification/Real_Device_Pending.md)待用户集中真机测试。自己AVD/测试实例/reverse/仪器已结束，AVD原信任字节恢复；证据、命令、APK与私有回滚备份保留在D:/tool/LinkOS/.builds/screen-background-fix-20261011，task-cache清理后留回执。本地提交/主线合入回执保存同目录main-merge.json，不推送。

## 两端0.1.1部署与USB升级API31修复（2026-10-11，已完成）

按“下一步”推进两端0.1.1部署时，Huawei API31包级firstInstallTime触发原解析器安全拒绝。独立codex/usb-update-api31，基线main3ddb3f2，修复6d5b797：当前用户块优先，兼容首个用户块之前的包级记录，空/重复与跨用户借用拒绝。#220有效红灯、#221前端15/Rust70+5、完整release及API36 B实际旧包升级/原用户与数据/信任摘要通过，249输入字节不变，范围限定解耦复查通过；资源已清理释放。来源/产物、失败与清理更正集中见[本轮证据](docs/verification/USB_Update_API31_2026-10-11.md)。

#222已将固定候选2a9b0be快进main并核对受测输入；#223部署修复EXE到固定普通路径，经产品“安装新版”将Huawei PLA-AL10升级为0.1.1/code2，同版不重复安装。原user/安装时间/数据目录、手机信任DB/WAL/SHM及电脑身份/信任摘要保持；用户重新连接解锁后手机启动通过。电脑正常环境PID21636响应，手机PID7979留运行，自有测试资源及两处task-cache已清理，#224仅文档收尾。唯一[RD-044](docs/verification/Real_Device_Pending.md)记录此次部分通过；连接页仍尝试Wi-Fi重连，原绑定/Keystore实际认证与硬件/异常矩阵待用户集中验收。其他worktree保持，不推送。以下为历史状态。

## 下一版 USB 手机应用升级（2026-10-11，已合入main）

独立codex/phone-app-update，基线main d6d73c20，实现932b7ca：0.1.1/code2完整EXE自带同签名APK及官方ADB，连接页检测唯一授权USB手机、自动传送、明确点击“安装新版”覆盖；绑定当前Android用户及原数据标识，拒绝同版/降级/目标变化，不改变旧v1连接协议。第一阶段最终#214通过并清理，前端15/Rust68+5/core78、构建/lint、实际API36 B旧包覆盖与数据/信任摘要及正常/720px UI预览通过。范围限定解耦复核通过，失败历史、实际证据及系统安装事务限制集中见[升级证据](docs/verification/Phone_App_Update_2026-10-11.md)。

FIFO #215已将干净main从d6d73c20精确快进到固定候选98acdeaaa0cfe1292a984c67e9401ae2e41e0075（实现932b7ca、清单/证据文档98acdea）；#216仅文档收尾。合入核对246个输入字节一致，3个既有文件仅换行差异，归一后全部一致、运行Git diff为空；#215备注提前声称249个字节相同，已在本批证据和merge-main.json明确更正。清单[RD-044及继承硬件条目](docs/verification/Real_Device_Pending.md)待用户集中真机测试。没有互联网更新服务器、没有替换普通电脑或实体手机；原PID40800留运行。自己的测试实例/reverse/AVD/端口、手机marker/缓存、测试bundle缓存和task-cache已清理并核对，命令/日志/产物保留；工作登记已清理，不推送。以下为各轮历史状态。

## 新版电脑程序已替换（2026-10-11）

按用户“先只替换电脑”，固定 EXE 已替换为第一阶段 #205 验证的 770b9f0 产物；新版 PID40800 主窗口持续响应，正常用户 TEMP 启动，生产身份/绑定文件字节不变，旧三文件备份核对通过。手机安装取消，实体手机仍为历史无投屏 APK。#209 的电脑子范围通过，原票因取消手机子范围按 interrupted 关闭；#210 仅文档收尾。回执、SHA、恢复路径及限制见[替换记录](docs/verification/Screen_Deploy_2026-10-11.md)。自己的 task-cache 已清理，普通应用留运行，无新增真机功能/视觉结论，RD 状态保持，不推送。下文部署描述是各轮历史状态。

## 投屏恢复修复与主线集成完成（2026-10-11）

实现770b9f0：合并已提交视频投屏与最新main，修复旧恢复Promise迟到失败误停新decoder；保留目录分页/外设页owner机制，修正Runtime订阅前初始化并纳入活动投屏保活。第一阶段最终#205通过并清理释放后提交；前端15/宿主6/Rust57+5/core78、构建/lint，以及API36 B适用仪器10、实际视频完整短矩阵1和相机TLS/生命周期仪器1+宿主1通过。范围限定解耦复核通过，失败历史、来源/产物和视觉限制集中见[集成证据](docs/verification/Screen_Recovery_Integration_2026-10-11.md)。

FIFO #206已将干净main从275380d97eb1da3fd81cbbc999c01bc2baee5e23精确快进至固定候选8b99971aff5de24af8047d2f87b2bdb6042b690b（实现770b9f0、清单/指导文档8b99971），被测运行源码diff为空；原普通EXE在ignored构建目录运行且不依赖主线源码，未覆盖产物或停止用户实例。#207仅文档收尾，不增加测试结论。task-cache已实际清理并核对不存在，命令/证据/产物及依赖目标保留，自己的测试进程/AVD/端口/reverse已结束。

该集成轮未重新部署；后续电脑替换见上节，手机仍为下节的无投屏版本。新版及RD-036–038直接生命周期复测按[唯一清单](docs/verification/Real_Device_Pending.md)，RD-043仍待用户集中真机测试。旧投屏worktree14份未提交候选及screen-integration暂存工作前后摘要不变，不推送。以下带日期段落描述各轮历史状态。

## EXE构建与手机安装（2026-10-11）

按用户要求从当前main既有源码完成固定EXE/桥接器/DLL和Android APK构建，华为PLA-AL10覆盖安装Success、MainActivity启动ok，设备APK哈希与本次产物一致，数据目录保持。最终普通电脑PID9424窗口响应正常，手机应用留运行。产物、SHA、命令及范围见[交付记录](docs/verification/Build_Install_2026-10-11.md)；APK在artifacts/build-install-20261011/LinkOS.apk，电脑仍用既有固定release路径。

#196因构建途中旧EXE重新启动锁定目标而失败，旧三文件保持完整；#198重试构建/安装通过。#199清理本次应用继承TEMP所占临时文件，重启到正常环境，缓存确认不存在，并更正#198过早报告清理完成的note。#200仅文档收尾，本地提交，不推送。190源码输入字节摘要前后一致；本轮没有新功能/视觉验收，RD-036–038继续待用户集中真机测试。

## 手机APK安装（2026-10-11，先前单项安装）

按用户单项要求，FIFO #193将2026-10-08目录预算/内部外设页修复APK覆盖安装到USB华为PLA-AL10，并启动MainActivity。安装Success、启动Status ok、设备base.apk SHA-256与原第一阶段产物一致；install -r保留应用数据目录。安装回执、路径及限制见[本次安装记录](docs/verification/Phone_APK_Install_2026-10-11.md)。手机应用留运行；没有功能或视觉验收、没有替换电脑EXE，唯一真机待测清单状态不变。#194仅文档收尾，本地提交，不推送。

## 目录预算与内部外设页修复（2026-10-08）

独立codex/peripheral-session-fixes，基线main333315c，实现69f887c：目录按完整JSON的4096字节分页，根层可继续加载；主页面/外设页面分别登记前台归属，后台胶囊关闭时切页和旋转保持会话，全部退后台后清理。

第一阶段#190通过；同运行源码#189 core63、前端2、Rust41（4手动宿主忽略）、两APK/lint0、官方API36 AVD目录/导航7通过；#190实际Camera2/TLS照片及内部页/旋转/SAF取消/返回/Home仪器1+宿主1通过。首次桥等待10s超时未复现，已保留阶段诊断与失败记录。解耦复查通过，范围/保留项和命令见[专项证据](docs/verification/Peripheral_Session_Fixes_2026-10-08.md)。

第二阶段只更新[RD-036–038待测版本](docs/verification/Real_Device_Pending.md)，待用户集中真机复测；旧#170失败证据保留。新APK及日志保留在设计worktree artifacts/peripheral-session-fixes，未更新真实手机或固定正式EXE；Windows需重建后验证根层“加载更多”，当前正式产物仍是2026-10-07版。第一阶段资源已清理释放，本地提交，不推送。

FIFO #191已将干净无占用main从333315c精确快进至候选14b4dee（实现69f887c、待测/指导文档14b4dee）。189个受测输入中185个字节一致、4个仅CRLF/LF差异；归一换行后全部一致，Git源码diff为空，详见专项证据的合入核对。#192仅保存本次合入和workbook清理，无新增测试结论。专属任务脚本缓存已清理，命令副本/产物/日志留设计worktree，构建依赖目标保留供复跑；分支与worktree保留，不推送。

## 集中真机验收（2026-10-08）

main `f10f37d`、2026-10-07 APK/EXE，物理USB HUAWEI PLA-AL10 / Android12 API31。#170真机Android仪器28/29通过，密码自动取消断言失败；安全桥接与双向100MiB USB转发各Android1+Rust宿主1通过，哈希一致。普通实例真实LAN双向消息/小文件、正确五位密码绑定、专用文件只读下载/另存及旧会话能力拒绝部分通过。运行源码189文件前后一致，没有功能修改或新增第一阶段结果。

失败与剩余范围只维护在[唯一清单本轮覆盖](docs/verification/Real_Device_Pending.md)：RD-038较大目录列表失败，疑似目录响应预算与4KiB发送限制冲突；RD-036–038在后台胶囊关闭时进入外设页断连。RD-035当前坐标手动取消/重开及真实UDP密码成功，但自动断言失败仍保留。照片未获手机确认/快门后正常等待超时，没有真实照片/系统粘贴证据；摄像头未注册，会议/音频/蓝牙及更多设备矩阵未测。

用户“没地方开启”已通过直接打开华为所有文件访问页处理：开关实际已开，appops/Environment API确认；没有用ADB授予特殊权限。临时后台/共享开关恢复原关闭，原可信记录保留，当前电脑endpoint更新为有效LAN地址。自有EXE/Java/端口/reverse/测试夹具/缓存清理后#170 failed释放；#171仅文档静态维护和本地提交，不推送。完整命令、产物摘要、截图、失败复现和清理见[实机记录](docs/verification/Real_Device_ADB_2026-10-08.md)。下一步先独立worktree修复目录预算和内部页生命周期，按第一阶段复验后重新登记/真机复测。

## 手机灵动岛更扁（2026-10-07）

实现 `3f84c5d8c8a59efebb9654b96a6c0a7f4ec53279`，独立 `codex/island-slim` / `C:/Users/jacky/.codex/worktrees/island-slim/LinkOS`，基线main `f10f37d`。后台胶囊可见黑底/蓝边由44dp收至约24dp，按字形/字号适当增加，原11sp与44dp触区保留。activitykit/widgetkit/ios-hig-design/avoid-ai-design原则已实际应用，View→Android Drawable边界复查通过；状态、窗口几何、协议及应用内胶囊未改。

第一阶段FIFO #168 passed：core61、API36几何/文字/边线14、12组字号/方向Bitmap、实际四边拖动/触区展开/收起草稿通过，lint0 errors / 18 warnings；输入前后85份源码摘要一致。已停止自己AVD/应用/Gradle并释放资格，临时缓存清理；实际软键盘显示/OEM/真实连接状态组合待第二阶段 [RD-046](docs/verification/Real_Device_Pending.md)。安装包在该worktree `artifacts/island-slim-20261007/LinkOS.apk`，命令、SHA及实际范围见 [专项记录](docs/verification/Island_Slim_2026-10-07.md)。实现后清单/记录另做文档提交，生成产物不提交。

下一步：用户集中真机验收RD-046。main干净且未前进，但普通电脑程序PID9276在main目录运行，因此保留本设计分支/工作区；未合入/未推送。待该占用结束后重新核对main与候选，按独立合入FIFO快进；若main变化先同步并做第一阶段复验。

## 新版本构建交付（2026-10-07）

已从干净 main `c82d5fff12d6cc574d45bbfbc0d38864c9720935` 构建 Windows 固定输出及 Android Debug APK，应用版本仍为 `0.1.0`。Windows 原生 DLL/桥接器、TypeScript/Vite、release 均成功；实际普通启动 PID15964、窗口句柄非零且响应正常。Android 首次因旧 C 盘增量缓存失败（#164），隔离本项目生成缓存后 #165 完整重建成功，lint 0 errors / 31 warnings / 3 hints，APK v2 签名校验通过。构建输入摘要前后一致，无功能源码或依赖修改。

电脑程序为 `.builds/phone-peripherals/cargo-target/release/linkos.exe`；手机安装包为 `artifacts/new-version-20261007/LinkOS.apk`。本地回执、日志和最终普通启动记录保存于该 artifacts 目录，详细摘要及命令见 [本次构建记录](docs/verification/New_Version_2026-10-07.md)。本次缓存和自己的 Java 守护进程已清理，生成产物不提交；纯文档维护票 #166 更新交接和运行说明并本地提交，不推送。

本轮只构建及核对启动/产物，未执行自动回归、模拟器、真机或视觉测试。原真机待测状态保留；后续用户集中验收继续按 [唯一清单](docs/verification/Real_Device_Pending.md) 取号执行，使用本次产物并记录实际版本。Wi-Fi 过滤实现 `1786c1f` 已在 main 中，本次 EXE 已包含；手机 LAN 连接仍按 RD-040 验收。

## 视频第6步独立结构复查（2026-10-11）

已完成主代理跨链复查，结论**未通过**：发现P2，`screen-video-player.mjs:72` 的旧recover Promise迟到失败会销毁已配置并接收首IDR的新代decoder。#201现有player回归6/6通过，纯fixture确认第2代被旧第1代失败清屏/停止，票以failed释放；职责/身份/有限预算的逐项证据和后续最小修复/两类回归见[复查记录](docs/verification/Screen_Video_Structure_2026-10-11.md)。

本轮只保存复查/交接文档，不修源码。第5步实现6268522及#179/#186证据、两端产物摘要已核对保留；[RD-043](docs/verification/Real_Device_Pending.md) Huawei同5GHz、硬件编解码、实体端到端/LAN及OEM/温度仍待用户集中验收。下一步修复该代际归属、按FIFO验证并更新候选后重查；当前不能标记第6步通过。

旧JPEG11修改/3未跟踪共14份摘要保持，仍因原第一阶段失败而未提交/交付。文档静态检查和本地提交按本轮范围完成；无本轮临时缓存或测试进程，未替换普通客户端、合入main或推送。下面第5步为历史功能通过状态。

## 视频管线第5步长时与异常（2026-10-08，本步通过）

本轮实现 **`626852225c1dadf12d6ec0ff9816772c619d5f66`**，版本登记见[RD-043](docs/verification/Real_Device_Pending.md)。纯Hub补持续慢消费压力恢复及IPC配置事件占槽背压；新增长时资源/延迟门槛和完整仪器矩阵，认证、系统授权与协议不变。

**#186 passed**并清理释放：正式动态603.1276秒、16,071不同画面、平均**26.65fps**，每窗25.30–27.54；PC本地p95前/后23.5/25.3ms，资源增量及有界队列通过。全部质量档/回升、方向、decoder/拥塞、零AU20秒、保护黑屏、两端/OS窗口/通知停止、真实锁屏、重授权/断连通过。同源#179宿主2/前端11/Rust56+5/core76及构建/release；最终仪器APK/lint0错误20 warnings。细节/来源/范围限定解耦通过/视觉结果见[第5步记录](docs/verification/Screen_Video_Acceptance_2026-10-08.md)。

第5步当时下一步为[视频计划](docs/plans/Screen_Video_Pipeline.md)第6步独立结构复查，当前复查结论见上方2026-10-11记录。[RD-043](docs/verification/Real_Device_Pending.md) Huawei同5GHz、实体端到端延迟、硬件加速、弱网/OEM/温度仍未验证。两端产物及持久证据在 `D:/tool/LinkOS/.builds/screen-video-acceptance-20261008`，保持设计分支。

原JPEG候选/main.rs旧补丁14份摘要保持，未混入构建或提交；自己的EXE/仪器/reverse/AVD及端口已清理，AVD原通知/锁屏设置已恢复。临时构建副本/脚本/失败profile缓存已清理，APK/EXE、日志、XML、截图及摘要保留。以下步骤1–4为历史。

## 视频管线第4步恢复与方向（2026-10-07，历史）

最终 **`379db01a1f7a14bb01ffe5de55919d336b186fc0`**（包含主体798707a），同一 `codex/phone-screen-mirroring` worktree。认证消费反馈/有限质量滞回，队列满、decoder错误或拥塞解除后的积压突发退休旧依赖，新配置+首IDR恢复；旋转/尺寸/质量使用同次授权的同一VirtualDisplay resize/setSurface。恢复3次/10秒，等新配置5秒、每代首IDR5秒；心跳不延长首IDR截止。

**#163 passed**：前端11/Rust54+5/core76、两APK/release/lint0错误20 warnings；API36 B真实仪器1、20秒不同绘制**26.37fps**，PC同端接收至绘制p95 **21.6ms**（非端到端）。方向gen1–3、decoder注入后gen4、真实650ms消费IPC使4Mbps降2Mbps、解除后突发恢复gen5、静态16秒、双端停止/清屏/新系统确认/断连通过。证据、摘要、失败修正、结构/技能复查及截图限制见[第4步记录](docs/verification/Screen_Video_Recovery_2026-10-07.md)。#162中间候选也通过，#157–161失败历史保留。

下一步[视频计划](docs/plans/Screen_Video_Pipeline.md)**第5步**：至少10分钟、资源/延迟稳定、低档尺寸/FPS与回升、零AU心跳及完整异常矩阵；第6步最终独立结构及[RD-043](docs/verification/Real_Device_Pending.md)用户Huawei同5GHz真机。当前短时AVD/注入不证明硬件/实体LAN/OEM。最终两端产物在 `D:/tool/LinkOS/.builds/screen-video-recovery-20261007`；旧第3步AVC开发候选不支持feedback，两端同步更新。

原JPEG/v2候选11修改/3未跟踪和main.rs旧screen_frame补丁完整保留、未提交。继续本设计worktree，从只含本轮修改及已提交基线的索引副本构建，不能打包全部dirty源码。自己的AVD/EXE/reverse/端口及临时副本/脚本/失败profile备份已清理，证据/APK/EXE/既有cargo缓存保留。普通PID6744/首版产物保留，未安装真机、合入main或推送。本节为当前状态，以下步骤1–3与JPEG为历史。

## 视频管线第3步正式媒体连接（2026-10-07，本步通过）

完成：实现 `1c81389a99aa09ca2a09fda63d5611fa30f2f1c6`，同一投屏设计worktree。ScreenActivity默认走单次系统授权→Surface AVC→身份/当前控制绑定的独立WSS→有限二进制Channel→WebCodecs；手机不等视频逐帧网络ACK。四AU/4 MiB本地窗口及TCP背压、单残片500ms、真实静态心跳、停止清屏与平台销毁。FIFO #156通过并清理释放，干净源码前端9、Rust51+5/core73、两APK/lint0错误（20 warnings）；API36 B真实生命周期仪器1及20秒不同绘制 **27.48fps**、PC接收至绘制p95 **19.7ms**，不是端到端延迟。实际截图已看，源/产物摘要、命令、失败修正与边界复查见 [第3步证据](docs/verification/Screen_Video_Stream_2026-10-07.md)。

未提交：原JPEG/v2候选11份修改/3份未跟踪文件仍完整保留，未通过性能门槛；本轮没有混入提交。main.rs旧screen_frame改动仍属于旧候选。最终验证从本轮Git索引导出干净副本，排除旧候选；不要把当前全部dirty源码构建算作干净交付。

下一步：[视频计划](docs/plans/Screen_Video_Pipeline.md) **第4步**，拥堵统计/码率滞回、失效依赖清理及IDR恢复、方向/尺寸代际与同一VirtualDisplay适配。当前队列满/解码异常/方向改变会明确结束，需新系统授权；还未做自适应或方向连续切换。第5步再做10分钟与完整异常矩阵，第6步最终结构/真机。Huawei硬件、电脑实际硬件解码和实体LAN仍待验证；[RD-043](docs/verification/Real_Device_Pending.md)登记本次开发版本及后续验收条件，待用户集中真机测试。

其他：持续产物/证据 `D:/tool/LinkOS/.builds/screen-video-stream-20261007`；复用此独立cargo-target可减少后续构建。临时干净副本/观察脚本/测试备份已清理，截图/日志/摘要/APK/EXE保留。普通PID6744/首版EXE保留，没有替换运行程序、合入main或推送。本节为当前状态，以下第1–2步和JPEG描述保留为历史。

## 视频管线第2步媒体契约（2026-10-07，通过）

实现 `b00c50ae19ca496899f51655d02f7d4f2bfd7dfb`，同一投屏worktree；独立 screen-media-v1/AVC 契约、Rust纯库和Kotlin模块，不接入生产路由。当前连接代际/请求绑定，协商有限预算，SPS/PPS/方向代际、IDR/序号/PTS校验，单访问单元2 MiB/块60,000/500ms残片清理。FIFO #150 Rust5/core75/两APK/lint0错误（34 warnings）及API36 ART共享向量1通过，源码和旧JPEG候选摘要未变化。解耦复查通过，详见 [本步证据](docs/verification/Screen_Media_Contract_2026-10-07.md)。

下一步为 [视频计划](docs/plans/Screen_Video_Pipeline.md) 第3步：正式身份绑定的持续媒体连接、有限流控和二进制推送/WebCodecs显示；第4–6步再处理恢复/长时/真机。协议通过不代表正式H.264已接入；首版 [RD-043](docs/verification/Real_Device_Pending.md) 待测保持，补记前置证据。旧JPEG/v2候选因性能门槛未通过保持未提交，本步未改它们。普通PID6744/首版产物保留，未合入main、未替换、未推送。测试AVD/文件/Gradle清理并passed释放；持久证据 `.builds/screen-media-contract-20261007` 仅作协议仪器产物。

## 视频管线第1步能力验证（2026-10-07，通过）

实现 `80319dd`，同一投屏worktree；FIFO #149通过并清理释放。测试APK真实系统拒绝/授权、MediaProjection→MediaCodec Surface AVC→真实Tauri WebCodecs/RAF显示、时长停止及资源释放；解析回归4、测试APK构建成功。API36 B软件编码 `c2.android.avc.encoder`，576×1280/30fps/4Mbps/0B帧/1秒GOP，6秒动态不同绘制29.47fps；20秒598编码/解码帧、574不同绘制。PC本地接收至绘制p50/p95为15.1/29.6ms，不是端到端延迟。实际截图已看，详情及解耦复查见 [能力证据](docs/verification/Screen_Video_Capability_2026-10-07.md)。

本轮仅提交隔离测试模块，正式客户端/生产协议/CSP未改；原JPEG未通过候选保留未提交，不混入本轮。原EXE/APK及普通PID6744保留；测试自身EXE/Node连接/reverse/B AVD/监听已清理。真机 [RD-043](docs/verification/Real_Device_Pending.md) 原首版实现不变，补记能力证据，继续待集中测试。电脑实际硬件解码、Huawei硬件/实体Wi-Fi、方向变化/异常恢复及10分钟尚未验收。

下一步按 [视频计划](docs/plans/Screen_Video_Pipeline.md) 第2步稳定独立媒体版本/能力协商、codec配置/代际/关键帧/时间戳及有限重组，Rust/Kotlin共享有效与非法向量；之后第3步接入正式身份绑定的持续媒体通道。未合入main、未替换运行程序、未推送。下节“步骤1尚未实施”描述是此前状态，已由本节取代。

## 投屏卡顿与厂商方案调研（2026-10-07，修复未通过）

用户反馈 Mate70 Pro 同 Wi-Fi 动画/滑动不流畅，追加要求参考大厂方案。已核对微软 Miracast、华为官方排查资料、Android API 和 scrcpy 官方架构；后续采用 Surface 视频编码、有限队列和低延迟播放的方案见 [Screen_Video_Pipeline](docs/plans/Screen_Video_Pipeline.md)。H.264 尚未实现，华为硬件/实体 LAN 和桌面硬件解码均未验证。

同一设计 worktree 中的未提交 JPEG/v2 候选：30fps 时隙、像素复用/条件 IPC。#146 B36 真实动态画面首版接收/不同图片加载6.63/5.65fps，候选13.23/13.31fps，未达18fps门槛。#147 TCP_NODELAY 单独试验无改善证据，已撤回；#148 Windows7/Rust45与release通过，测试APK因Gson编译依赖失败，未执行设备测试。清理释放后使用Android JSONObject修复测试报告，独立 assembleDebugAndroidTest成功，仅构建证据；诊断动态联调仍未执行。详见 [性能记录](docs/verification/Screen_Smooth_2026-10-07.md)。不提交未通过实现，不更新RD-043为新版本通过。

所有测试票已结束，无自有AVD/测试监听；本轮隔离输出位于`D:/tool/LinkOS/.builds/phone-screen-smooth`。原首版客户端在`D:/tool/LinkOS/.builds/phone-screen-mirroring/cargo-target/release/linkos.exe`运行（本轮核对PID6744），未覆盖产物、未安装物理手机、未合入main、未推送。下一步从视频方案步骤1验证真实编码→解码→显示能力，再稳定协议，不能继续把JPEG目标帧率当实际流畅度。

## 手机屏幕投屏（2026-10-07，第一阶段通过）

独立 `codex/phone-screen-mirroring`，实现 `624f814000415d2dd06a5b663da1153d42fb02af`，main 基线 `c82d5fff12d6cc574d45bbfbc0d38864c9720935`。手机选择可信电脑，每次系统确认后经 Wi-Fi 显示于独立电脑窗口；全屏、方向变化、两端停止和断连清屏。独立 screen 协议/控制器、MediaProjection 服务、接收Hub及窗口适配；只读快照、单次授权ID和一个在途帧，采集资源按ID关闭，停止前延迟UI响应丢弃。解耦复查通过；不增加音频、输入控制、录像或自动采集。

#142 已 passed 并清理释放：前端5、Rust44/4手动桥忽略，复用同源 core66/lint0错误；API36 B 的真实系统拒绝/授权、MediaProjection→固定证书TLS→原生画面、横竖/全屏、电脑停止、重新授权、手机停止和断连仪器1通过，截图已查看。详细失败历史、源码/产物摘要和命令见 [专项记录](docs/verification/Screen_Mirroring_2026-10-07.md)。唯一清单 [RD-043](docs/verification/Real_Device_Pending.md) 已登记；OEM/实体LAN/保护内容/通知及窗口关闭仍待用户集中验收。

APK `D:/tool/LinkOS/.builds/phone-screen-mirroring/LinkOS.apk`；EXE及同目录组件在该目录 `cargo-target/release/`。普通客户端 PID7744 在 main 固定输出运行，main干净且仍为基线；按占用规则保留设计分支，未合入 main、未替换正式程序、未安装物理手机、未推送。测试自身 EXE/reverse/二维码/报告/手机/AVD已清理，无测试监听；Windows仅残留零线程/零句柄的QEMU PID项，未动他人进程。

## 功能隔离修复（2026-10-07，第一阶段通过）

独立 `codex/feature-isolation`，main基线c82d5ff。修复会话对聊天后台依赖、两端慢文件I/O阻塞、Windows总锁/外设启动与销毁/读写互卡、本地拥塞终止重连、可选配置损坏阻断启动，以及联调发现的合法大目录4KiB发送限制。维护入口 `references/feature-isolation.md`，计划与边界见Feature_Isolation.md。

FIFO #143：core67/Rust48/前端2、两APK、lint0错误、独立原生/release成功；官方API36设备7、实际Camera2/TLS/照片/页面切换/HOME保活/50条14791字节目录与非法条目1、Rust宿主1通过。117源码摘要未变化；系统UI ANR修复环境后同源重跑，历史失败保留。详见 [专项证据](docs/verification/Feature_Isolation_2026-10-07.md)。测试资源已清理并passed释放，交付与证据已迁入主区稳定目录 `.builds/old-worktree-release-20261016/feature-isolation-preserved/artifacts/feature-isolation-delivery-20261007`。

实现已提交 `f5aaa6f993a04cc08258b652ee00a0787aea7298`；第二阶段见唯一清单 [RD-044–045](docs/verification/Real_Device_Pending.md)，待用户集中真机测试。主区main仍c82d5ff且干净，但普通EXE PID7744从固定输出运行，依占用规则保留分支；未合入、未替换普通EXE、未推送。后续main空闲时另取合入票，核对最新main和候选证据，必要时同步并复验。自己的测试临时缓存清理，持久交付目录保留。

## 接收文件位置快捷入口（2026-10-07，自动/浏览器通过）

实现`d2d6ab54e4f2cf9b17dcc0c52cdddf82246e460f`，独立`codex/receive-file-location`，main基线c82d5ff；完成收件弹层增加按钮及Alt+O，按设备/任务编号查询实际保存路径，由独立Shell适配选中文件。未改Android或协议。FIFO #134前端2、Rust44通过4手动桥接忽略、tsc/Vite及Edge headless点击/Alt+O/Enter/错误/状态/900与320px/减少动效/焦点通过，截图已查看；资源清理后passed释放并立即提交。解耦复查：UI只读快照和命令，Hub拥有任务，Tauri组合，Shell/COM/PIDL无UI反向依赖。

未合入或替换客户端：main保持c82d5ff，普通EXE PID7744仍从main固定目录运行，按占用规则保留设计分支。已登记[RD-042](docs/verification/Real_Device_Pending.md)，原生资源管理器实际选中、真实手机收件及DPI/多屏待用户集中真机测试。必要时先等main可用、核对最新提交与复验，再按独立main合入FIFO快进；没有推送。详细命令/摘要/失败与修正证据见[专项记录](docs/verification/Receive_File_Location_2026-10-07.md)。

## Wi-Fi 自动排除虚拟IP（2026-10-01）

独立codex/wifi-physical-address，基线main75b74ec，实现1786c1f。Windows通过GetIfEntry2硬件标志/Up状态/以太网或Wi-Fi类型过滤，旧保存虚拟地址自动回退到有效候选。FIFO #119前端构建成功、Rust40通过4手动桥接忽略；同源原生枚举仅192.168.43.93，排除Hyper-V172.24.144.1。解耦复查通过：系统过滤模块→session只读候选→原设置选择，无UI反向依赖或共享可变状态。详见docs/verification/Wifi_Physical_Address_2026-10-01.md；RD-041待集中真机测试。

历史交付时普通客户端PID9552从main下固定输出运行，保留设计分支；当时未替换EXE或修改手机endpoint。2026-10-07已核对 main `c82d5ff` 包含实现 `1786c1f`，并完成上述新版构建；旧手机地址仍需详情更新或重新扫码原身份绑定。本机自动枚举成功不等于手机LAN连接通过，RD-040状态不变。

<!-- 以下为旧分支当时记录；当前版本与状态以上方最新记录及本轮整合证据为准。 -->
## Windows组件安装与图片定位（2026-10-01）

实现 `2508017`，独立 `codex/desktop-media-receive`。摄像头注册及已签名VB-CABLE安装完成；修复系统路径、文件定位和注册后probe退出崩溃。FIFO#116：Rust38、系统剪贴板1、前端2、release/native通过；Explorer选中、文件粘贴哈希、Paint图片粘贴实测通过。固定EXE已覆盖并运行。证据见[Windows记录](docs/verification/Desktop_Media_Receive_2026-10-01.md)，真机子范围及版本见RD-036–038；手机离线，真实音视频和完整目录保留待测。正常用户程序仍运行，保留独立分支，未强行合入main/未推送。供应商要求安装音频驱动后重启，本轮未重启。

## 电脑固定输出替换（2026-10-01）

已完成：按用户要求复用本聊天worktree继续交付；构建实现8cdea8a默认覆盖原 `.builds/phone-peripherals/cargo-target/release/linkos.exe` 及桥接器/DLL，备份恢复、精确停机与自动启动，不改配对数据。#106因PowerShell日志将正常Info当异常而失败并恢复旧文件；修正后#107解析/原生/TypeScript/Vite/release通过，前端2同源复用，新PID30528路径正确且创建真实窗口。释放后立即提交；详见 [固定输出记录](docs/verification/Desktop_Replace_2026-10-01.md)。旧PID24860已停止，下面拍照段关于它仍运行、main未合入的描述是本次交付前状态，已失效。

主线：FIFO #108 将干净无占用main从b53db94精确快进至49dfcb1，包含拍照权限修复及固定构建；合入后HEAD和状态已核对。普通电脑程序随后从固定路径恢复供用户使用。无推送。

下一步：日常windows-build沿用固定目录；隔离测试显式target+BuildOnly。手机真实相机/权限/OEM及外设继续按RD-036–039集中验收，不把电脑启动结果当手机故障已真机修复。

## 拍照等待与全部权限（2026-10-01，第一阶段通过）

已完成：独立 codex/photo-folder-access，main基线 b53db94；实现8db3b20、排队缓存清理6d96087、目录边界c74a88f。JPEG等待15秒超时/中止恢复，权限统一申请，系统允许的共享存储默认向可信电脑只读开放。#103/104真实API36 Camera2→固定TLS→JPEG电脑保存通过；#105目录3项、构建/lint0通过，core61同源复用；UI/预览已查看。详细命令、产物SHA和限制见 [专项证据](docs/verification/Photo_Folder_Access_2026-10-01.md)。

下一步：安装本工作区 `artifacts/photo-folder-access-2026-10-01/LinkOS.apk`，按唯一清单RD-036–039做用户集中真机测试；“正在拍照”实际OEM不返回JPEG的原因仍需手机日志，15秒超时为源码级检查，未故意制造物理HAL停滞。当前普通电脑EXE PID24860仍运行，依项目占用规则保留独立分支，未合入main/未推送；main仍b53db94。所有本轮测试票已释放、自己的AVD/宿主/reverse/采集已清理。

## 旧产物清理（2026-10-01）
- 用户授权删除老版本和测试文件。FIFO #100 清理 12 个闲置目录/文件目标、16,370 个文件，共 8,154,713,796 字节（约 7.59 GiB）；明细在 ignored `artifacts/cleanup-20261001.json`。
- 删除 shared-clipboard 旧 target、island-clipboard 两个 APK、dual-transport 三个构建目录、旧 discoverable EXE 和五份 100 MiB 传输样本。历史文档引用这些产物仅作为原验收记录，已删除文件需重新生成。
- 保留运行中的 `.builds/pairing-key/cargo-target/release/linkos.exe` 及关联目录、phone-peripherals 最新外设构建、源码/测试脚本、日志/截图/摘要和真机待测清单。未停止程序，未删除 worktree 或开发工具。
- 本轮仅静态核对删除目标与 Git 差异；没有构建、虚拟机、真机或视觉测试，不改变验收状态。

## 当前 · 手机外设与只读目录（2026-09-29）

- 独立 `codex/phone-peripherals` / `C:/Users/jacky/.codex/worktrees/phone-peripherals/LinkOS` 从 main `5d04a0f` 开发。实现认证会话中的外设控制、手机确认与前台 Camera2/AudioRecord、电脑请求拍照、精确传输关联、校验后图片剪贴板、按电脑授权的只读 SAF 目录及按需打开电脑副本。
- Windows 原生组件使用独立 CLSID 和会话虚拟摄像头，音频接收写入用户接受的已签名虚拟音频设备。未安装组件时显示明确状态，不显示模拟设备；不自动改变系统默认设备。组件构建与管理员安装入口见 RUNBOOK。
- 本轮适用 UI 技能：ios-hig-design、widgetkit、activitykit、avoid-ai-design、transitions-dev。落实真实状态、确认/停止动作、间距层级、照片预览、只读提示和原有可折叠面板/减少动效。第一阶段 #97 已通过，复用同源 #95 的 Rust 36 / core 61 / 前端 2 / lint / 原生源和隔离 EXE 界面；B API36 仪器 10 + 实际 Camera2/TLS/照片接收 1、Rust 宿主 1 通过，资源已清理。实际两端截图、产物及限制见 [外设证据](docs/verification/Phone_Peripherals_2026-09-29.md)。Windows 系统外设安装、真实图片粘贴及手机硬件仍待集中真机验收。
- 实现已本地提交 `738083cf38593cdae1bd41674dfe1b975771ede6`；提交前只整理6份上游原生源行尾空白，归一后与被测源码一致，差异与摘要已记录。第二阶段唯一条目为 [RD-036–038](docs/verification/Real_Device_Pending.md)：系统音视频、拍照/系统粘贴、只读目录/电脑另存。清单另做文档提交，最终 main 合入按固定 SHA/FIFO 单独记录，不推送；历史其他失败/待测条目保留。
- 本地 main 已由 FIFO **#98** 从 `5d04a0faa0fcfe9387a56b443f0dd15d9fbb727d` 精确快进至清单候选 `2686e99e22e82f19213fdc6830b6ea044b463853`，HEAD 一致、工作区干净，Git 操作结束后 passed 释放。没有源码构建/预览占用；既有 `.builds/pairing-key/` 普通旧 EXE 与 A 模拟器保留。原始合入记录在设计 worktree `artifacts/phone-peripherals/main-integration-98.json`；#99 仅补写本文件、RUNBOOK 和专项证据。设计 worktree 保留新 APK 与原始验证证据；不推送，真实系统组件和 RD-036–038 继续按唯一清单验收。

<!-- 旧分支历史记录，当前整合版本以本轮证据为准。 -->
## 当前 · 灵动胶囊单击共享剪贴板（2026-09-29）

- 实现 `2cc9162aed2b8c8ac8e6df5ca28cc3abfc2e3a43`，独立 `codex/island-clipboard`，基线 main `5d04a0f`；工作区 `C:/Users/jacky/.codex/worktrees/island-clipboard/LinkOS`。其他应用复制后轻点收起胶囊，一次真实窗口焦点读取后立即释放，ACK 才显示“已同步到电脑”；没有新文本或共享关闭仍展开原聊天，保留草稿。无需回到主界面，仍需用户轻点，未接入 Shizuku。
- 第一阶段最终 FIFO #90 passed：headless API36_B 与实际隔离 EXE 认证、独立 UID 复制/后台拒读/单击原生同步/焦点返回/重复与草稿/拖动及关闭门控，以及双向剪贴板/SMS/关闭回归通过；39.551s / 1 项完整联调。#87 同源 core54、lint0错误/23警告与组件15通过；两 APK 构建通过，手机/Windows截图已实际核对。自有测试实例/B/reverse/构建进程清理，宿主文本恢复；保留原用户 EXE 与借用 A。夹具失败历史与摘要见 [专项证据](docs/verification/Island_Clipboard_Tap_2026-09-29.md)。
- [RD-036](docs/verification/Real_Device_Pending.md) 待用户集中真机测试，受影响 RD-033 的手机后台入口及 RD-025 的胶囊单击按本 APK 重开；真实 Huawei/IME/锁屏/权限/OEM 行为未测。main 干净且未前进，但用户普通 EXE PID39256 仍运行于 `.builds/pairing-key`，按根规则保留设计分支，尚未申请合入票或更新 main；不停止用户客户端、不推送。

- 可试用生产APK已保存在 `D:/tool/LinkOS/.builds/island-clipboard/app-debug.apk`，SHA256与被测worktree产物一致；test APK同目录另名，仅用于仪器。

## 当前 · 完整项目迁入 D 盘（2026-09-29）

- 实体主工作区为 `D:/tool/LinkOS`，迁移基线 main 为 `edeb9433bb4c4b1e9f934cc39a72d56025ae9c55`；源码、Git 历史、隐藏文件、便携工具、缓存、产物及验收记录一起保留。旧 C 盘根目录仅留 15 个映射，Git main 工作区指向 D 盘，现有聊天仍可通过旧路径访问。
- 用户授权删除不用的 worktree：已清理 9 个已合入、无进行中工作的工作区，分支引用未删除，验收 artifacts 和唯一未跟踪的 Python 缓存先保存。Codex 归档工具因未绑定当前聊天而拒绝，随后用 Git worktree 移除；Android 长路径残留在确认已取消登记后清理。
- 保留 `codex/pairing-key` / `bb420aa0` 于 `D:/tool/LinkOS/.worktrees/pairing-key/New project 7`，Git 登记已修复，旧路径为 junction。原 `D:/LinkOS-Builds` 集中至 `.builds/`，旧路径为 junction，#77 集成产物保留。
- 主目录 64,625 文件 / 13 链接、保留工作区 5,866 文件 / 4 junction 逐文件核对通过；构建缓存剩余复制的 20,142 文件 SHA-256 一致，最终库存 55,998 文件 / 12,087,427,547 字节与初始一致。迁移后复核 70,126 个应用/工具/产物文件通过，Git 完整性及全部分支/tag 引用核对通过；Windows target 压缩约节省 4.8 GiB。
- FIFO #85 仅维护 5 份迁移文档并静态核对、本地提交。本轮没有构建/虚拟机/真机/视觉复验，#83 的失败及未测项继续按唯一清单处理；后续操作用 RUNBOOK 新路径。见 [迁移记录](docs/verification/Project_Relocation_2026-09-29.md)；本地原始证据在 ignored `artifacts/project-relocation-2026-09-29/`。

## 当前 · 集中真机 ADB #83 已执行（2026-09-29）

- 无线目标已连接并确认 HUAWEI PLA-AL10 / Android 12 / API 31，安装了最终集成 #77 的两 APK。main `cc122099` 与产物工作区 `bb420aa0` 的差异仅为文档，三份产物 SHA-256 与 #77 一致；没有改运行源码。
- Android 仪器共 27 项：25 通过、2 失败。真实 Keystore/Room/TLS/错误 pin/重连/撤销通过；密码弹窗自动取消断言失败，但暂停既有设备自动重连后，当前坐标点击取消和重新打开清空通过，自动失败原因未确定。双向 100 MiB ADB 转发测试等待 240 秒超时，无完成/哈希证据。
- 用户确认电脑展开聊天窗标题可以手动拖动；隔离测试 EXE 的两模块、小球与展开面板已预览。跨屏/DPI、正式双端直连、蓝牙、相机、短信和其他未测矩阵不扩展为通过。唯一清单 RD-001 / RD-010 / RD-023 / RD-028 / RD-029 / RD-024 / RD-032 / RD-033 / RD-035 的本轮范围与全部剩余项见[记录](docs/verification/Real_Device_Pending.md)及[实机证据](docs/verification/Real_Device_ADB_2026-09-29.md)。
- #83 已按 failed 清理释放：自有 EXE/桥接宿主/采样进程退出、reverse 为空、临时文件及测试数据库清理、手机自动连接恢复；保留原 ADB/AVD 和更新后的正常手机应用。文档通过独立 #84 静态核对并本地提交，不推送。
- 下一步：先定位 100 MiB 中断与密码自动取消断言，修复须离开测试票、在独立设计工作区按第一阶段复验；随后用新版本重开对应条目。其余真实直连和硬件矩阵按唯一清单继续，不把本轮转发结果当成实体 LAN/RFCOMM 通过。

## 当前 · 集中真机 ADB 预检阻塞（2026-09-29）

- 用户已启动第二阶段集中真机测试；当前 main `ea5c4ff` 与最终集成 #77 的运行源码按 CRLF/LF 归一后一致，两 APK / EXE 摘要也一致。未重建产物，第一阶段仍按原范围复用。
- 无线目标 `10.234.96.191:5555` 在 #80、用户确认同网络后的 #81 均连接超时10060；两票已 `not-run` 释放。没有安装 APK 或执行真机功能/视觉测试。RD-001–035 本轮受连接环境阻塞，原条目及历史证据保留，详见[唯一清单](docs/verification/Real_Device_Pending.md)与[预检记录](docs/verification/Real_Device_ADB_2026-09-29.md)。
- 下一步：用户核对手机当前 Wi-Fi IP 与实际 ADB 连接端口；用户提示可能换了 IP，尚无新地址。收到最新地址后重新取号连接，明确核对物理型号/OS，再安装 #77 集成产物并验收适用条目。网络邻居缓存不能证明当前连通。

## 当前 · 五位数字密码绑定已合入main（2026-09-29）

- FIFO合入票#78将main从 `c14bc4924767ca1f00a54a4c2636d89aa17d3d91` 精确快进至固定候选 `bb420aa0f8524c0371ad7869264e64eaaad4b0ac`，HEAD一致、工作区干净且无LinkOS占用；已passed释放。#79只补记本文和[专项证据](docs/verification/Pairing_Key_2026-09-29.md)，运行源码与#77有效证据一致，未推送。
- 合入后的原始字节摘要检查曾失败，补查证实三份既有文件仅CRLF/LF不同，所有工作树文件按换行归一后与固定候选Git内容一致；补充记录纠正#78结束备注中过早写出的字节一致/回执已存说法。当前软件已包含密码绑定和主线剪贴板；RD-033/034/035及关联项目待用户集中真机测试，下方“准备合入”等描述为历史状态。

## 当前 · 五位密码与主线共享剪贴板最终集成（2026-09-29）

- 集成实现 `4e4c11e8af248f9937aa1971f533a0e9977ab527` 保留双方历史同步main `c14bc492`；LinkRuntime同时保留密码resolver和剪贴板路由，SessionService同时保留ClipboardHub与密码监听。下方独立实现及“准备同步”描述为历史状态。
- 第一阶段#77 passed：前端2/Rust31/core54/lint0、两APK/EXE、headless B5582界面/密码/迁移/剪贴板组件6、A5580两绑定桥各1、实际EXE+B双向原生剪贴板/SMS/关闭开关/宿主独立性与宽窄UI通过。已清理自有EXE/B/端口，保留借用A和无线真手机连接；[证据/产物摘要](docs/verification/Pairing_Key_2026-09-29.md)。RD-033/034/035及相关项待用户集中真机验收，当前准备按独立合入票快进main，不推送。

## 当前 · 五位数字密码绑定（2026-09-29）

- 实现 `e7238cf3105f3b530b99ca98830ed87e784419b3`，独立 `codex/pairing-key`；电脑添加手机显示5位数字/QR，手机密钥绑定，同Wi-Fi或系统已配对蓝牙；120秒、单次票据、每票最多5次查询，保留原安全认证。
- 第一阶段#76通过：core48/lint0/两APK、导航/输入/取消清空/迁移4、密码与原扫码桥各1、实际数字IME01234和取消重开；Windows同源#62前端2/Rust27/release/原生倒计时预览复用。失败记录、摘要及技能落实见[专项证据](docs/verification/Pairing_Key_2026-09-29.md)。RD-035待用户集中真机测试；当前准备同步最新main共享剪贴板并复验，不推送。

## 当前 · 共享剪贴板与新短信验证码已合入 main（2026-09-29）

- 独立 codex/shared-clipboard，基线 main ad5f8fb。两端独立开关、单可信手机选择、认证会话双向文本、前台/分享入口、受保护新短信数字码自动复制已实现；维护入口 clipboard.md、契约 clipboard-v1 与 RUNBOOK 已更新。
- 第一阶段最终 #70 passed 并清理释放：前端2/Rust27及EXE通过；Android同源复用#67 core50/APK/lint/组件4；实际EXE+headless API36_B完成独立性、双向原生剪贴板、新SMS/两个关闭开关和宽窄UI。详见 [专项证据](docs/verification/Shared_Clipboard_2026-09-29.md)。
- 实现 `f882e56`、清单 `0e611d1` 已通过FIFO合入票#72，将main从ad5f8fb精确快进至0e611d1；HEAD一致、工作区干净，无LinkOS进程占用，已passed释放。本票#74仅补记交接/运行/验证文档，不改变已测运行源码；未推送。
- 手机浅深/横竖与桌面宽窄已预览；唯一清单 [RD-033/034](docs/verification/Real_Device_Pending.md) 待用户集中真机测试。真实运营商/OEM/36.1敏感短信、硬件蓝牙与物理粘贴仍待验收。已测APK/EXE保留在shared-clipboard设计工作区，不能使用main忽略目录内的旧产物代替。

## 当前 · 电脑端精简已合入 main（2026-09-29）

- FIFO 合入票 #56 已将 main 从 c23dc43b389344706c6c198c0be3e271e600f209 快进至 17d9cdfb5c5ae3467f33dfdca65fcfc8b1dd924c；核对 HEAD 精确一致、工作区干净且无 LinkOS 进程，已 passed 释放。#57 仅补记本文与专项验证文档，不改变运行源码。前端 #55、浏览器 #51、同源后端/Android #50 证据有效；原生界面与真实收发 RD-032 仍待用户集中真机测试。未推送、未部署。下方旧候选/未合入描述为历史状态。

## 当前 · 电脑端内容精简（2026-09-28）

- 2026-09-29 最终同步 main c23dc43（多实例），实现提交 fdee101。FIFO #55 前端 2/2 与 tsc/Vite 通过；前端与 #51 完全同源，复用其浏览器视觉/折叠/草稿证据；Android、Rust、协议和脚本与 main c23dc43 同源，复用 #50 自动回归与 AVD 证据。进程退出后已释放票。RD-032 待用户集中真机测试，未重建/部署原生客户端。

- 最终集成实现f00a5d4保留main d77cdf6自动连接/删除附近广播/折叠设置与身份详情；#51前端2/2、tsc/Vite及浏览器设置/文件折叠、草稿、520px检查通过，Android与主线同源复用#44。电脑端清单为RD-032（RD-029蓝圈、RD-030自动连接），下方#35/#43为历史证据。随后同步926217d仅文档，运行内容不变。

- 已实现并本地提交 `0d2f8630c726a60dc684247c3e7d7f38de6f9ca4`（codex/desktop-simplify）：删除口号/英文编号/Sprint标记，压缩聊天、连接及收件说明，回收聊天可用高度。
- #35前端2/2、tsc/Vite及浏览器导航/折叠/草稿检查通过；520px无横向溢出。原生Windows/真实在线/DPI未测，详见 [证据](docs/verification/Desktop_Simplify_2026-09-28.md) 与唯一RD-032。
- 2026-09-29运行占用已解除，已同步main 8a052b4并在#43完成前端2/2与tsc/Vite复验，合并提交4d78dac。Windows与#35同源、Android与main #34同源，复用相应预览/AVD证据；待最新main干净并取得合入票后快进。原生与真实收发由用户集中验收，不推送。

## 当前 · 多实例已合入main（2026-09-29）

- 合入票#52将main从926217d083a31317522d207a53c2c2dd3230ac15快进至ce22b57e3cc1cb117a6eccf91b163fc0df56a944；核对HEAD精确一致、工作区干净、无EXE占用，已passed释放。保留主线自动连接与蓝圈，#50最终复验通过。
- 本轮后续仅用#53追加合入文档，不改变运行源码。下方旧候选/占用/未合入为历史；真机RD-031及相关项仍待集中验收，共享队列数据库仍v1、未部署/推送。独立worktree保留已测产物。

## 当前 · 多实例最终集成复验（2026-09-29）

- 集成19dc923保留自动连接与测试隔离：普通模式恢复通道，测试模式仅loopback、不恢复物理蓝牙，删除已由main移除的BLE广播入口。#50前端2/Rust23/core44、构建/lint0错误21警告、AVD17、真实EXE双向聊天/1MiB和配对桥接通过；已清理释放。
- 多实例真机项改为RD-031，保留主线RD-030自动连接和RD-029蓝圈；三项均待集中真机验收。当前同步main926217d纯文档，运行源码与#50一致，准备固定SHA合入。共享队列仍v1，未迁移；下方旧占用/候选描述为历史。

## 当前 · 多实例集成候选（2026-09-29）

- 用户要求合入；旧EXE已退出，main已前进至8a052b4。设计分支保留双方历史完成集成9fdb6bf；文档双方内容保留，重复编号调整为RD-031，主线蓝圈仍RD-029。
- #42 Android构建/lint、17项界面仪器、1项真实配对通过并清理释放；Windows/协议/启动器不变，复用#40/#41。真机RD-026/029/030/031待用户集中测试。详情见多实例验证文档。
- 下面原运行占用与未合入描述是历史交付状态；当前候选已包含最新main，准备快进。共享队列仍v1，暂未迁移，不推送。

## 当前 · 自动连接与界面精简已合入 main（2026-09-29）

- FIFO合入票#46将main从`956ab10`快进至`d77cdf63e4bb92e49d12792fc8cf20d243934c47`，核对HEAD精确一致、工作区干净且无EXE占用，已passed释放。后续纯文档记录票#49，仅更新本文件和专项验证。
- 已保留main应用内蓝圈与本轮自动连接/精简界面；第一阶段#44核心44项、模拟器17项、构建/lint通过，Windows同源复用#33。第二阶段RD-029/030待用户集中真机测试，未推送、未部署；下方“待合入/正在同步”为历史状态。

## 当前 · 自动连接与界面精简（2026-09-28）

- 2026-09-29合入复验完成：集成 `4b02767` 包含main `8a052b4`；FIFO #44 core44、APK/lint、模拟器17项及集成聊天画面通过，已清理释放。Windows未变复用#33；RD-030自动连接与RD-029蓝圈按新APK待真机验收。以下原“正在同步”记录已由本条完成状态替代。

- 独立codex/simplify-connection，基线main dd98a95。已移除附近扫描/广播运行入口与宣传说明，连接设置/设备详情按需展开；Android已保存身份串行自动重连、临时不可达重试/失败阻止/手动暂停，Windows启动恢复通道设置。
- 实现已本地提交 `849096a`。第一阶段#33通过：core44、前端2、Rust20（2 ignored）、模拟器仪器15项；APK/lint/release构建成功，手机横竖深浅与浏览器宽屏已预览。详细证据及限制见 [专项验证](docs/verification/Simplify_Connection_2026-09-28.md)。真实靠近、后台及原生Windows重启恢复登记 [RD-030](docs/verification/Real_Device_Pending.md)，待用户集中真机测试。2026-09-29用户要求合入；已解除客户端占用，正在同步main `8a052b4`及复验。自动连接清单原RD-029与主线蓝圈重号，现改为RD-030，蓝圈RD-029保留。


## 当前 · main 合入排队规则（2026-09-29）

- 同仓库多任务/分支/worktree 合入 main 复用现有 FIFO，单独领合入票；固定候选 SHA，轮到后重查主线，快进核对后释放。同步/复验先退票再排队；不同仓库隔离，纯文档 main 维护也纳入取号。
- 根规则、测试队列技能、worktree 合入指导、功能维护入口和 RUNBOOK 已同步。仅规则文档修改，静态核对覆盖双申请、主线分叉、失败/中断与跨仓库场景；未修改队列脚本，未执行并发合入实测、构建、虚拟机或真机测试。既有真机待测项不变。
- 本轮纯文档维护使用 FIFO #45，等待后取得 active/ready=true；起始 main `8a052b4dcda9799a39c8962df71d14b5fa69cca9` 未变，仅提交上述六份文档。差异空白检查及人工结构/引用核对通过；技能 quick_validate 因缺少 PyYAML 未运行成功，未因此安装依赖。最终提交与释放结果记录于 #45 note。

## 当前 · 应用内蓝圈已合入 main（2026-09-29）

- 用户确认 EXE 已停止后，只读核对无 linkos.exe、main 与设计工作区干净，队列无 active/waiting，#34 为 finished/passed。
- `git merge --ff-only codex/island-in-app-ring` 已将 main 从 `3e07561` 快进到 `8cfb9ec`，包含 `7d9359c`、`50f1480`、`8cfb9ec` 三个提交；无冲突。运行源码与已测实现一致，复用 #34 证据，本轮未重跑构建或设备测试。
- 本次仅追加合入记录；第二阶段 RD-029 仍待用户集中真机测试。设计工作区和忽略产物保留，未推送。下方原 EXE 阻塞描述为历史交付状态，现已解除。

## 当前 · 应用内灵动岛蓝圈（2026-09-28）

- 实现 `7d9359c`，独立 `codex/island-in-app-ring`，基线main `dd98a95`。LinkOS内顶部连接/传输胶囊复用蓝色渐淡拖尾，不依赖悬浮权限或后台开关；等待/连接中/成功闭合淡出与终态清除，原传输详情/取消保留。UI只读状态，协议/信任/连接核心未改。
- 第一阶段FIFO #34通过：官方API36 AVD/core36/lint0/两APK构建安装，显式Activity就绪后17项仪器全部通过，前后台蓝圈恢复及同源浅深色/横竖屏/关闭后台无悬浮权限实际预览完成。首次冷启读树时序、IME按键未完整呈现及横屏低高度正文裁切限制见 [验证记录](docs/verification/InApp_Island_Ring_2026-09-28.md)，不声明真实连接/文件成功。
- #34清理并passed释放，立即提交实现；保留双方历史同步最新main纯设计文档 `3e07561`，合并提交 `50f1480`，运行源码集合与已测一致。widgetkit紧凑/展开与activitykit连续转态原则实际落实，功能指导/RUNBOOK同步。
- 第二阶段使用唯一清单 [RD-029](docs/verification/Real_Device_Pending.md)：待用户集中真机测试。main当前3e07561虽干净，但该checkout客户端PID25172正在运行（非本轮启动）；依AGENTS暂留已验证设计分支，待运行占用释放后重查最新main再快进。设计worktree保留忽略产物/截图，不推送；条件与证据见验证记录。

## 当前 · 测试多实例已实现（2026-09-29）


- 独立 codex/parallel-test-instances，main 基线 3e07561。新增显式测试 ID、每实例锁/身份/信任/收件/WebView、动态 loopback 端口、测试 BLE/RFCOMM 拒绝；普通启动保持单实例。启动器按票和 PID 创建时间管理 EXE 与精确 reverse。
- 第一阶段 #40 双 AVD + 两个真实 EXE：配对/错误 pin、双向聊天/1 MiB 哈希、WebView 存储隔离、A 退出 B 存活及 A 重启通过；指定 serial 的 Sprint2 配对和 Sprint3 双向100 MiB通过。#41清理回归3项、队列9项通过；Windows前端2/Rust22与Android core36、构建/lint证据见 [本轮验证](docs/verification/Parallel_Test_Instances_2026-09-29.md)。
- #40/#41已清理释放：测试EXE/reverse/B模拟器/本轮构建守护进程退出；借用A与原正式EXE保留。正式身份/信任哈希未变。B AVD在D盘，命令见RUNBOOK。
- 队列v2实现完成且临时仓库迁移/并发/FIFO回归通过，共享库仍v1；主线及其他测试入口同步后才可空闲迁移。不得删库让旧脚本继续运行。并发的桌面交互、蓝牙和重构建仍按资源独占。
- 当前 main 3e07561 的 EXE PID25172仍运行；按项目规则保留设计分支，未改main、未结束该进程、未推送。待main无运行占用并再次核对最新提交后快进合入。
- 实现已提交 e0b4819；第二阶段唯一 [Real_Device_Pending](docs/verification/Real_Device_Pending.md) 新增RD-031并按本版重开RD-026相关Windows入口，待用户集中真机测试。真实蓝牙、真实USB/Wi-Fi、原生选择器/剪贴板和多登录会话尚未验收。

## 当前 · 聊天与连接两个模块（2026-09-28）

- Android / Windows 主导航只保留聊天、连接。聊天统一消息、图片/文件与收件记录/偏好；连接统一可信设备、双通道、扫码/二维码及附近发现/广播。传输确认与进度仍全局可见，协议/信任/业务状态机未改。手机切页和旋转保留草稿，键盘出现时收起导航/说明和空态，保留标题/设置/输入。
- 原实现 `affa4cc`、登记 `f796b72`；已在设计分支保留双方历史同步最新main `e7a8133`，集成实现 `fe35c6ae2dec0793714a3257d3c3ac798f1a06ef`。MainActivity 同时保留统一聊天与胶囊图片/文件 intent；两处内容冲突逐项解决。维护覆盖新modules指导、聊天/文件指导、计划、RUNBOOK与规范。
- 最终第一阶段 #27 通过：AndroidCheck/core36/lint0、两APK构建/安装、导航/几何/边线 `OK (15 tests)`；实际竖横屏可见LatinIME/旋转草稿/胶囊图片菜单、照片与文件选择器取消通过。Windows同源#24前端2/Rust19（2手工host ignored）及release构建复用，#27正式客户端两导航和跳转已实际核对；#19窄宽/折叠及#23深色附近历史保留。源/产物摘要、技能设计落实、失败及中断历史见 [模块验证](docs/verification/Two_Modules_2026-09-28.md)。
- #27 passed清理释放；自己的测试进程/EXE、草稿、XML和边线夹具已清理，模拟器本轮基线旋转0/0、硬键盘显示0、夜间no、后台true恢复，真实手机未操作。独立 `codex/two-modules` worktree保留源码及忽略证据，产物不提交。清单更新提交6c68db2后，核对main干净、无测试/运行占用且为候选祖先，本地 `merge --ff-only codex/two-modules` 已将main从e7a8133快进至6c68db2；两端指针一致且干净。随后仅补合入记录，运行源码未变、不推送；证据见模块验证。
- 待用户集中真机测试：唯一 [清单](docs/verification/Real_Device_Pending.md) 使用 RD-028（main附件菜单继续RD-027）；关联图片选择/后台/收件/蓝牙扫码等已有ID，真实在线收发、BLE/RFCOMM、相机、厂商后台和更多字体/读屏/IME未在本轮验证。

## 当前 · 灵动岛附件类型菜单（2026-09-28）

- 独立codex/chat-attachment-options，main基线b0ea690，实现f6df752。手机灵动岛＋展开图片/文件，再点收回；两项调用原系统选择器，保留悬浮草稿，收起/隐藏清空菜单。
- 第一阶段FIFO #25：core36、APK/lint（0错误/12警告）通过；API36实际菜单/两选择器/取消/非空草稿/收起重开/横竖屏通过；已清理并释放。证据 `docs/verification/Attachment_Options_2026-09-28.md`。
- 第二阶段RD-027及RD-025附件入口更新见 `docs/verification/Real_Device_Pending.md`，待用户集中真机测试；本轮未测真实连接/实收和厂商图库。

## 当前 · 灵动岛四边、拖尾与单实例（2026-09-28）

- 在独立 codex/island-perimeter-lock worktree，从 main 9df91cf2 开发。手机默认左边、拖遍四边、左右逐字竖排/上下横排；11sp/44dp厚度/64–128dp文本自适应，正文按内容测量。展开“＋ / 发送 / 收起 / 隐藏”；展开时双击胶囊进入软件，隐藏保留服务/位置/草稿，从通知恢复。
- 未连接带渐淡尾短线3600ms一圈、连接中950ms；成功保留轨迹跑完一圈闭合，150ms后1800ms淡出。Windows在业务/UI初始化前获取同登录会话命名内核锁，重复启动退出，进程退出自动释放；Android沿用singleTask。重复Windows启动不主动唤起隐藏主窗，托盘可打开。
- 第一阶段 #20：串行Android检查/测试APK构建通过，API36模拟器13项仪器通过；四边/文字/紧凑四动作/旋转/真实IME/草稿/双击/singleTask/文件取消/隐藏通知恢复已实际核对。未变更Windows源码复用#17的前端2/Rust19回归及#18的正式EXE重复启动/关闭主窗存活/结束后再启证据。源码/产物摘要、失败调查、清理及实际技能落实见 [验收记录](docs/verification/Island_Perimeter_2026-09-28.md)。
- #20清理并passed释放，设置恢复，专用草稿/临时文件/测试app/Gradle/Kotlin/EXE已结束，reverse/crash为空。维护指南覆盖四边、边线、手势、动作、单实例，RUNBOOK/计划同步。真实连接、权限/OEM/显示输入矩阵等继续在唯一 [Real_Device_Pending](docs/verification/Real_Device_Pending.md) 登记：实现1550ade已提交，RD-006/007/008/009/014/024按新版本重开，新增RD-025动作与RD-026单实例；旧长边真机证据不算本版通过。
- 已核对main仍为基线9df91cf2、干净且无本checkout应用/测试占用，设计分支包含最新main；本地 `git merge --ff-only codex/island-perimeter-lock` 将main快进到候选7f8bfaf（实现1550ade+真机登记7f8bfaf），两端指针一致、工作区干净。随后仅补本条合入记录，业务源码/产物未变，不推送。其他任务在独立worktree测试，未操作其模拟器/进程/源码。

## 当前 · 官方 Android 虚拟机已就绪（2026-09-28）

- 已安装官方 Emulator 37.1.11、命令行工具 23.0、Android 16/API36 AOSP x86_64 r2；三个 ZIP 与官方长度/SHA-1 一致。WHPX 可用，专用 AVD `LinkOS_API36` / `emulator-5580` 已启动，桌面“LinkOS 安卓虚拟机”快捷方式可复用。配置与日常入口见 RUNBOOK“Android 官方模拟器”，无需改 BIOS/驱动或重启。
- 本轮在 `codex/android-emulator` 独立 worktree 完成，测试前已同步 main `a27a5a4`（包含长边胶囊 `b616501`）；没有修改应用源码、协议、真实手机或正式信任。被测候选 `7253768` / 源码集合与两 APK 的 SHA-256、环境、操作及原始产物路径见 [环境验收](docs/verification/Emulator_2026-09-28.md)，验收文档提交 `33eb747`。
- FIFO #16：Gradle 构建/core/lint 完成，36 项 core 通过；AVD 安装两 APK Success，证书适配/错误分类/Room 迁移/长边与双窗仪器共 OK(14 tests)。lint 0 errors/22 warnings/2 hints。实际页面、竖屏胶囊/展开四动作/收起/沿边拖动、横屏顶部已逐图核对；没有完整 TLS 会话、文件送达或真实 Keystore 生命周期测试，Windows 回归此次未执行。
- 原旋转设置已恢复，仪器/Gradle 完成、crash buffer 与 reverse 均为空，无测试主机/临时设备文件遗留；#16 清理后 passed 并释放。专用虚拟机与 LinkOS 正常保留打开供用户继续使用。已清理本轮 ZIP/分片下载缓存，保留安装辅助元数据/脚本、APK、日志和截图于忽略目录，不提交。
- 后续第一阶段默认使用该 AVD，代理启动/安装/测试先取 FIFO，显式 `adb -s emulator-5580` 并使用所属 worktree 产物；现有 Sprint 设备脚本没有 serial 参数，多设备环境按 RUNBOOK 操作。两阶段新规则保留，虚拟机就绪信息已替代“安装中”当前状态。
- 待用户集中真机测试：唯一 [Real_Device_Pending](docs/verification/Real_Device_Pending.md) 追加本轮环境批次，关联 RD-001、RD-006～009、RD-014、RD-024 的已覆盖子项，不清除任何真机待测状态、不重复新增业务条目。真实 BLE/RFCOMM/USB/厂商后台等按清单条件由用户后续统一验收。
- 尚未解决的局部观察：横屏截图底层文件页下部未完整显示，本轮胶囊顶部定位已确认，不能称文件页完整横屏通过；后续页面适配任务先用此 AVD 复现。native sdkmanager 的列表查询停留于 bootstrap，该次进程已结束；AVD 创建/启动与应用验证不受影响，若后续需要查询/升级再检查工具日志。
- 初次交付时 main `a27a5a4` 干净、FIFO 空，进程列表曾出现该 checkout 的 release/linkos.exe（PID 27428/15864），因此暂留设计分支；进程存在不证明用户主动运行，也未确认启动归属。用户提出异议后的只读复查先只剩 15864，随后完整查询已无 linkos.exe，本任务未终止这些进程。
- 用户随后明确“可以直接提交”。重新核对两工作树干净、FIFO 空、main 仍为 `a27a5a4` 且为设计分支祖先；android/windows/protocol/scripts 无主线差异，Android/protocol 源码集合与 #16 一致。已在 main 执行 `git merge --ff-only codex/android-emulator`，从 `a27a5a4` 快进到 `2e92835`，环境/测试记录/唯一真机清单已进入主线。本次合入情况另补纯文档记录、静态核对并本地提交；未重复业务测试、未推送。

## 当前 · 手机灵动岛长边定位（2026-09-28）

- 用户最终选择竖屏左侧、横屏顶部，已替代附件的摄像头包裹/手动摄像头校准方向。胶囊 48×190 / 190×48dp，标签分别 -90°/横排；正文向屏幕内部展开、正常阅读并可滚动。沿边比例保留于 Service 实例，旋转/分辨率变化重算；草稿/通知/后台服务和既有蓝圈继续保留。
- 解耦：ChatService 拥有业务/草稿/标题手势；dynamicisland 拥有动态 WindowMetrics/Insets、纯几何、两窗注册/IME/显示监听、方向视图及可取消动画。窗口不拿 Runtime/协议/信任，core 无 UI 依赖。统一标准 Overlay 参数，无全屏透明窗/隐藏 API/辅助功能。系统状态栏仍由系统管理。
- #11/#12 定位并修复首帧前重复 addView 导致孤立胶囊：用注册集合管理窗口，首帧前刷新/销毁加入回归。#13 发现小正文窗 IME inset 被误用为屏幕高度，#14 已改用全屏 WindowMetrics IME；本台实际底部 963px，正文与四个按钮完整在键盘上方。
- #14 串行 android-build 35s、android-test-build 14s 成功，lint 0 errors/22 warnings/2 hints；USB 两 APK 安装 Success，instrumentation OK (8 tests)。Android 12/PLA-AL10 的竖屏左侧/两侧横屏顶部、文字方向、双窗展开收起、沿边拖动、外围导航、IME/草稿/清理、1080×2324 重算和关闭动画通过；截图已查看，编译与视觉分开登记。窄宽“＋文件”换行已改为单行，最终复验结果见 verification。
- 前 #8 窗口坐标修复、#9 摄像头/旧 5 用例、#10 仅构建属调查历史，不能当作最终长边验收。#9 并发共享构建曾产生 DEX 缺类，已串行 clean 重建检查并修复，未清用户数据。各失败/中断票均清理释放，无测试主机/reverse 新增；手机原尺寸/旋转/动画/日志设置恢复，专用草稿已清空。
- 最终 #15 android-build 47s/android-test-build 9s、USB install Success、OK (8 tests)；窄宽四标签单行/点击收起与正常动画多帧/胶囊锚点固定复验通过。最终产物与12个相关源码摘要见 verification。虚拟机第一阶段未执行，此次按用户已授权的有线真机专项执行，不写成模拟器通过。
- 实际应用 widgetkit/activitykit/ios-hig-design/avoid-ai-design 的尺寸分工、单一实时状态、纯黑底/既有蓝圈、稳定触区、取消/减少动画与可访问描述。维护覆盖新 references/island-overlay.md、聊天指导、索引、计划、RUNBOOK 和 docs/verification/Island_Long_Edge_2026-09-28.md。
- 本轮在原 checkout 完成已有未提交开发；用户已把该分支更名 main，新 worktree 规则明确不搬迁旧工作。其他任务的双通道和规则提交保留；仅提交本轮文件，不推送，生成产物/截图不提交。
- 实现已本地提交 b616501，随后仅补文档。待用户后续联测/集中真机测试：唯一清单 [Real_Device_Pending](docs/verification/Real_Device_Pending.md) 已关联实现/产物及 #14/#15，更新 RD-008/RD-009，新增 RD-024；原在线生命周期/蓝圈另见 RD-006/RD-007。此处只保留摘要，更多设备/可访问性/异常与在线组合未测不声称通过。

## 当前 · 虚拟机先测、提交后登记真机清单（2026-09-28）

- 用户指定两阶段：第一阶段用虚拟机测试，通过即本地提交；再编辑本次真机待测文档，后续由用户统一测试全部待测真机项目。已写入唯一代理规则 `AGENTS.md`，不另建 agent.md；同步测试队列技能/worktree 合入指导、功能维护索引及发现/聊天/双通道指导入口、RUNBOOK。取代此前无手机连自动测试也暂停、真机未验收阻塞合入的安排。
- 第一阶段保存工作树/暂存差异和源码/产物摘要，不要求预先提交实现；取号做可用虚拟机/模拟器及适用自动回归，通过清理释放后立即提交被测实现，再登记清单并另作文档提交。main 变化用 merge --no-commit --no-ff，解决后取号做第一阶段复验，通过再提交合并结果/更新真机版本；最终仍只 ff-only。第一阶段通过、候选包含 main 且清单完整时可合入，第二阶段待测继续保留；失败/仅构建不冒充通过。
- 唯一真机待测文档为 `docs/verification/Real_Device_Pending.md`：已迁移 RUNBOOK 20 项未完成功能矩阵，保留原条件/步骤/标准及历史部分通过结果，另补 3 项 Sprint 硬件/绑定异常/文件存储补测，编号 RD-001～RD-023。用户后续集中测试时按所有非通过项安排，逐项记录真实版本/设备/票号/证据及失败或阻塞原因；相关源码改变重开受影响项，保留旧证据。HANDOFF 此后只留摘要与 ID，不重复维护条目。
- 用户正在安装虚拟机；本轮仅文档规则维护，未启动虚拟机/模拟器、测试或设备操作，也未申请/更改测试票。现有 main 胶囊切口开发及另一 android-emulator worktree 均保留；不迁移或提交其他任务源码。期间并发工作区的 `ChatService.kt` 摘要发生变化，未回滚、改写或纳入本轮提交；本轮文档验收不为其源码变化提供测试结论。
- 文档 UTF-8/围栏/本地链接、两份技能简单元数据、20 条原矩阵条件/步骤/标准/历史结果迁移与 23 个 ID 完整性、两阶段顺序/无手机可测/未就绪不占票/main 并发复验场景及差异空白静态核对通过。未执行业务/虚拟机/真机或协作行为实测。标准技能验证器依赖 PyYAML，已知当前缺失，未将简单元数据核对称为其通过。
- 后续：虚拟机安装完毕后原设计任务确认实际环境与入口，取号执行第一阶段，通过提交后补实现 SHA/票号/产物摘要到对应批次。待用户集中真机测试：连接适用手机、两端新产物与专用测试数据，按 RD-001～RD-023 的条件、步骤、标准与用户配合逐项验收并留证；BLE/RFCOMM/厂商行为仍须真实目标。此次文档变更无需额外手机验收。

## 当前 · 指定现有开发为 main（2026-09-28）

- 用户明确“现在在改的那个当作 main”；已执行 `git branch -m main`，将当前 `codex/linkos-sprint1` 直接更名为本地主线。更名时 HEAD 保持 `9df3a7ef17eacd630679c6121462492e26306df5`，当前目录/worktree 原位保留，没有改写提交历史、切换文件或搬迁开发。
- 更名前后核对 branch/HEAD、Git porcelain 状态、暂存差异与 13 个未提交源码/计划文件 SHA-256：HEAD、暂存区和文件内容保持一致。既有 `ChatService.kt`、`ConnectionIslandDrawable.kt`、dynamicisland 源码/测试及 `Island_Cutout.md` 未提交工作保留，不纳入本轮文档提交。`AGENTS.md` 与 RUNBOOK 已登记当前 main 基线，前次规则维护记录的 main 缺失条件现已解决。
- 本轮仅做分支元数据与主线说明调整，不执行构建、自动/设备测试，不新增测试票、不操作现有票或设备；不改变原功能验收状态，不推送。文档差异空白与主线指向静态核对通过。
- 后续新设计从最新 main 的已提交版本建独立 worktree；当前未提交工作继续由原任务完成，不能从新 worktree 假定已包含，也不能在它仍占用 main checkout 时合入其他设计。
- 待用户后续联测：原累计功能及 worktree/main 并发流程清单保持有效，main 基线已明确；准备与步骤按 RUNBOOK“测试申请与排队”，连接可用手机、安排已授权设计工作区并取得 FIFO 后验证冲突处理/重新取号复验/最终快进。此次分支更名无需额外手机验收。

## 历史 · 新设计 worktree、取号与 main 合入规则（2026-09-28）

- 已更新 `AGENTS.md`、测试队列技能、功能维护索引/开发工具指导及 RUNBOOK，新增 `.agents/skills/linkos-test-queue/references/worktree-integration.md`。新设计进入已授权实施时先准备独立 `codex/<设计名>` worktree，在其中增改/构建/测试；同仓库仍共用原 SQLite FIFO，隔离产物不免除共享设备/端口取号。
- 默认先在设计分支 merge 最新 main，逐项解决内容及语义冲突，提交候选并保存 SHA、源码/产物摘要、环境与票号。main 在测试中前进时继续稳定候选，释放后同步，新候选重新取号复验；最终只在干净可用的 main checkout `merge --ff-only`。最后时刻无法快进则重新同步/复验，禁止覆盖主线或改写已共享/已验收历史。未测/失败的功能留在设计分支；纯文档证据可静态核对后关联原被测 SHA。
- 本轮为文档规则维护，未创建业务设计 worktree、未修改队列脚本/应用、未占号或执行应用/设备/合入实测。UTF-8、代码围栏、25 个本地链接、两份技能简单元数据、差异空白静态核对通过；7 类流程场景已静态检查，不作为协作行为验收。标准 `quick_validate.py` 实际尝试因缺少 PyYAML 未能运行，未安装依赖；静态元数据检查不宣称标准验证器通过。
- 当时 main 不存在，只有 `codex/linkos-sprint1`；期间其他任务提交双通道实现到该分支。该次规则维护没有自行创建/重命名 main 或搬迁既有开发；其他手机胶囊切口的未提交源码/计划继续保留，不计入该次提交。后续用户指定现有开发为 main 的操作见顶部记录；功能验收仍按各自证据判断。
- 待用户后续联测：按 RUNBOOK“测试申请与排队”新增的 worktree/main 并发场景执行。准备为确定的 main 基线、两个已授权工作区、独立产物目录及受影响功能可用手机；操作为候选取号→main 增加已验证提交→释放后 merge/解冲突→重新取号复验→main 快进，另覆盖最终前进/脏 checkout 拒绝。通过标准为单活动票/等待无写入、双方改动和产物保留、新候选有对应证据、main 只包含已验证候选。用户配合明确 main 基线、安排现有工作区并连接手机；不默认创建聊天或子代理。

## 当前 · Wi-Fi 与蓝牙独立开关和自动选路（2026-09-28）

- 源码已接入用户要求：两端 Wi-Fi/蓝牙独立开关，电脑真实双 listener 共存，手机持久开关和双地址，自动 Wi-Fi 优先/可用性回退，实际通道展示。采用固定吞吐优先策略，没有实时测速；蓝牙回退后保持该会话，下次自动连接再优先 Wi-Fi。中断文件重新发送，聊天不自动重发。
- 身份/TLS/应用认证/协议/持久化失败停止，不用换路绕过验证。auth 已发送不能在另一通道重用 pair token；绑定中改开关取消并重新扫码。Rust 共用单一信任/单次 ticket/16 入站名额；认证替换等旧 Hub guard 清理后挂新会话，单 listener 停止不清除另一通道。Room 1→2 只加 alternateEndpoint，注册非破坏迁移，保留原公钥/地址；双开 QR 需要两端升级，单通道兼容。
- 静态/构建：windows-compile 通过（tsc/Vite/cargo check --tests）；最终隔离 EXE release、Android core 测试源码/APK/测试 APK/lint 构建通过（1m50s；lint 0 errors / 22 warnings / 2 hints）。JSON 与差异空白静态检查通过，产物路径/摘要见 verification。新增 QR 交叉向量、策略/回退/取消/认证与协议拒绝、错误分类、双 listener TLS 组合和实际 Room 迁移测试源码，尚未执行自动/真机/视觉验收。
- 开始时 adb 无连接手机，按默认策略暂缓测试。期间其他胶囊切口任务修改 ChatService/ConnectionIslandDrawable/dynamicisland，且占用队列 #9；Windows 改用独立 target。Android 初次重定向时机过晚仍覆盖共享 APK，已报告并改用 beforeProject/全新 android-isolated 输出；重用混合 kapt 缓存的失败及最终结果见 verification。未操作设备或释放其票；产物全量并发源码精确对应未确认。相关源码/文档本地提交，其他开发和忽略产物保留，不推送。
- 维护覆盖 `references/transports.md`、绑定/聊天指导、技能索引、计划和 RUNBOOK。解耦复查通过本轮调用链：纯策略→单会话 Controller→系统适配，UI 仅读快照/命令；Runtime 拥有偏好/迁移；Rust 双任务各自取消、Shared 信任/名额唯一。行为时序仍待实际测试，结构检查不代替验收。
- 待用户后续联测：连接可用手机并安排 FIFO 资格；两端装新版、系统蓝牙配对/附近权限、同网 Wi-Fi 和专用附件，执行 RUNBOOK“双通道”矩阵。核对单开双开、优先/回退、关闭备用不影响当前、双关清理、双向消息/图片/附件哈希、旧绑定升级/开关重启、错误 pin/撤销/不确定 QR、窄窗大字体/读屏。通过标准及用户操作见表；本轮未测不得声称通过。

## 当前 · 小组件技能应用规则（2026-09-28）

- 已在 `AGENTS.md` 明确要求设备/悬浮卡片和电脑小球面板实际应用 `widgetkit`，手机胶囊及实时状态/进度/动效实际应用 `activitykit`；涉及两类时都使用，在 Compose / Tauri 中落实适用原则。
- 本轮仅修改文档规则，未修改或验收界面。文档差异和空白检查通过；既有开发改动保留。后续相关 UI 交付须记录读取技能、应用点和实际预览证据，未预览项标记待用户后续联测。

## 当前 · 手机灵动岛拖动与真正收起（2026-09-28）

- 已实现用户要求：按住胶囊或展开面板标题拖动，轻点展开/收起；展开操作按钮从“隐藏”改为“收起”，实际回到胶囊，入口继续显示。`ChatService.kt::headerGestures` 用系统 touchSlop 区分拖动与点击，多指/取消不误触，正文与操作区保持各自交互。
- Service 独占窗口位置和展开状态；`positionPanel/usableSize` 按 WindowMetrics、系统栏/切口及 IME 限制位置，布局/insets/配置变化重新限制。收起关闭键盘并保存草稿，保留位置、窗口、Drawable 和后台服务；＋文件也先收起。位置仅保存于本服务实例，不持久化。core/协议/认证/Windows 未变，结构复查未发现反向 UI 依赖。
- 测试队列 #7 取得资格后 android-build 成功（13s），lint 0 errors / 22 warnings / 2 hints；未运行 core 自动测试。新增标题触摸 ClickableViewAccessibility 提示（未拖动时显式 performClick，读屏仍待验收）、物理 Gravity.LEFT 的 RTL 提示及 ADJUST_RESIZE 过时 API 编译提示记录在证据，未宣称零警告。
- Wi-Fi ADB 安装 Success；PLA-AL10 / Android 12 竖屏真机胶囊和展开标题实际位移、拖完不误展开、收起仍显示胶囊、再展开草稿完整、右下边缘限制通过；dumpsys 确认 IME 不显示、ChatService 仍前台。本轮等待连接，没有重测在线聊天或蓝色外圈。已清理本次测试草稿与设备临时 PNG/XML，构建/ADB 操作完成后释放 #7，保留正式胶囊。详见 `docs/verification/Island_2026-09-28.md` 的同日追加小节。
- 维护技能、计划、RUNBOOK/验证记录已同步；本轮源码与文档本地提交，不推送。APK/截图/XML 等留在忽略目录。
- 待用户后续联测：横屏/大字体/不同 IME、更多边缘展开、多指取消、读屏点击，以及连接中拖动/收起再展开时外圈不重播。准备为新 APK、适用手机/系统设置、测试队列资格；连接动效另需已绑定电脑服务。步骤/标准/用户配合见 RUNBOOK“手机灵动岛拖动与收起”。固定展开高度超过可用高度时仍可能裁切，尚未完成该适配验收。

## 当前 · 手机灵动岛默认开启与连接外圈（2026-09-28）

- 已实现用户要求：手机胶囊默认开启；LinkRuntime 独占 `linkos-chat/background-enabled` 持久偏好（缺省 true）并保留手动关闭，实际服务运行另行暴露。MainActivity 前台恢复和原生权限流程，ChatScreen 未运行时可“授权并开启”；连接页同步修正后台行为提示。
- ChatService 根据真实 PairingState 驱动新 `chat/ConnectionIslandDrawable.kt`：连接中蓝色虚线沿轮廓移动，认证成功转蓝色实线停留 900ms、400ms 淡出外圈，胶囊入口保留；失败/断开取消，移除窗口停止 animator/回调，消息更新不重播。系统关闭动画使用静态虚线/实线后定时撤掉。无协议/信任/Windows 源码变更。
- 已使用 UI 指导与解耦/完成验证/交接指导；结构复查通过本轮调用链：Runtime 偏好/运行状态→Activity 系统授权→Service 窗口和订阅→Drawable 显示；动画不修改认证状态，core 无 UI 反向依赖。
- 测试队列 #5 已取得资格、结束后释放。android-build 成功，lint 0 errors / 20 warnings / 2 hints；本轮未运行 core 自动测试。Wi-Fi ADB 新 APK 安装 Success，PLA-AL10 实际默认开启/服务前台、TLS 1.3 / Wi-Fi 连接与退后台在线、成功蓝色实线淡出、关闭开关冷启动仍关闭通过；最终重新开启并恢复 Wi-Fi。握手很短，连续截图未捕获虚线运动帧，不宣称该视觉项通过；手机 screenrecord 不可用，使用屏幕截图。一次旧坐标点击未切换开关已排除，正式关闭证据使用更新界面后的操作。详见 `docs/verification/Island_2026-09-28.md`。
- #6 最终文案/过时 API 注解修正后 android-build 再次通过、Kotlin override 提示消除；Wi-Fi ADB 安装 Success，启动后实际前台服务确认。最终重装终结旧会话，手机现为默认开启/等待连接，电脑 Wi-Fi 服务保留，点已绑定电脑即可重连观察外圈。设备临时截图/XML 清理、构建/捕获进程结束后已释放 #6；不把 #5 的在线状态宣称为重装后的在线结果。
- 相关维护技能/计划/RUNBOOK/本交接已同步；源码与文档本地提交、不推送，APK/截图/XML/临时捕获脚本不提交。原电脑 Wi-Fi 服务恢复，真实信任保留，未重启 ADB/新增 reverse 或测试主机。
- 待用户后续联测：真实连接中的虚线流动、快速重连/失败清理、消息刷新/收起再展开、系统关闭动画、悬浮/附近设备拒绝或撤回、Android 13+ 通知、大字体/读屏/更多屏幕。准备为新 APK/安全连接服务/测试队列资格；步骤/标准/用户配合见 RUNBOOK “手机灵动岛默认开启与连接外圈”，用户保持方向稳定、观察连接过程并配合系统权限/动画设置；后续标题拖动/收起实现见顶部。

## 当前 · 测试申请与排队（2026-09-28）

- 用户要求项目默认启用测试申请技能：空闲立即测试，已有测试按 FIFO 排队，等待期间不改代码。已新增 `.agents/skills/linkos-test-queue/SKILL.md` 与 `scripts/reserve.py` / `scripts/check_queue.py`，根目录 `AGENTS.md` 默认入口、功能维护技能索引/开发工具指导、RUNBOOK 操作同步更新。
- 队列由 Git common-dir 内 SQLite 事务管理，共享同仓库各聊天及关联 worktree，持久记录票号/owner/范围/命令/HEAD/结果；只管理资格，不执行应用或更改代码。排队冻结由技能规则落实；未登记的外部测试须先核对并登记。中断占用保留，确认原测试及资源停止后才释放。已有无手机默认暂缓测试规则保留。
- 验证：Python 语法检查通过；工具自身 5 项回归全部通过，覆盖跨进程 FIFO、8 个并发申请仅一个活动、owner/取消/释放保护、重复申请幂等及关联 worktree 共享。首次 #1 回归有 4 项通过、并发项因 `queue.py` 遮蔽标准库失败，释放后将工具更名 `reserve.py`；重新申请 #2，5 项通过后清理释放，队列已为空。通用 `quick_validate.py` 在系统及内置 Python 中均缺少 PyYAML，未成功运行，以技能元数据/入口/引用的静态核对分别记录。本机一次只读 ADB 检查为 `device`，不等同于本轮应用验收；本轮未运行 LinkOS 业务回归/设备脚本。
- 解耦约定：队列脚本只依赖 Python 标准库/Git，独占申请状态；技能/调用者持有测试与代码冻结责任。应用模块不依赖队列工具，队列工具不启动应用、ADB 或测试；验证通过独立临时仓库进行，不改正式应用数据。
- 解耦复查通过（仅本轮工具及文档入口）：事务/状态读写集中在 `reserve.py`；`check_queue.py` 只从临时仓库调用工具 CLI，应用无反向依赖。Git/Python 是实际运行依赖，代码冻结依靠聊天遵守规则，不宣称脚本能拦截写入。
- 未提交的既有 Android `MainActivity.kt` / 新 `ImagePickerContract.kt`、Windows `floating.css` / `floating.ts` 属于其他开发，继续保留，不并入本轮提交。运行数据库与临时仓库不提交；本轮仅本地提交技能、工具和相关文档，不推送。
- 待用户后续联测：多聊天实际排队/代码冻结。准备、步骤、通过标准和用户配合见 RUNBOOK “测试申请与排队”；工具自身回归不能证明真实聊天在等待期间遵守代码冻结，也不能证明手机功能通过。

## 当前 · 展开悬浮窗拖动与手机相册入口（2026-09-28）

- 用户明确为电脑展开后的悬浮聊天窗无法拖动。已在 `windows/src/floating.ts/.css` 给顶部标题/连接状态区接入既有原生拖动命令，禁用该区文字选择；收起/隐藏与聊天控件独立。旧 EXE 已实际复现无位移和文字选中；新版自动拖拽未形成有效位移证据，用户手动确认仍待回复，不能宣称原生拖动验收通过。
- 手机图片入口改为 `transfer/ImagePickerContract.kt`：优先系统照片选择器，旧设备调用图库 ACTION_PICK；普通文件继续 OpenDocument。MainActivity 共用 Uri 发送回调，处理取消/启动失败，并保存选择器状态。没有新增存储权限、协议或信任格式改动。
- windows-build、android-build 通过；Android lint 0 errors / 19 warnings / 2 hints。按用户“用wifi adb”使用 `adb -e`，清理诊断日志后的最终 APK 已在 PLA-AL10 无线安装 Success。实际聊天＋→图片→华为图库所有照片/相册列表通过，一次短时取消后 TLS 1.3 / Wi-Fi 会话仍在；文件入口仍进入文件管理器。未运行自动测试；长时选图中会话离线、没有实收文件，期间多次旋转/切换外部应用，临时日志表明图库启动时 pickingFile=true、进程未退出，后来 SocketException，原因未确定。Wi-Fi ADB 并未断开；不将未完成发送/哈希描述为通过，未重启 ADB。
- 新测试排队规则出现后已读取并使用：#3 登记既有观察，停止只读 logcat 后以 interrupted 释放；#4 最终 APK 构建/无线安装完成并释放。临时日志已移除，PairingClient 无本轮改动；本轮未创建测试端口/reverse。
- 结构复查通过本轮调用链：浮窗 UI→原生窗口适配，app 图片选择契约→既有 Uri 适配/文件控制器；没有 core→Android/UI 反向依赖。详细证据与产物哈希见 `docs/verification/Floating_Gallery_2026-09-28.md`。
- 先前会话分派/蓝牙修复已由原工作提交 `61196a7`；本轮只提交上述 UI/选择器修复及对应指导，不混入其历史工作。APK/EXE、截图和临时脚本不提交。

待用户后续联测：新 EXE 手动拖动展开窗标题、核对收起/隐藏/消息选择/输入，补测小球拖动与跨屏/DPI；取得测试队列资格，用户保持手机方向/前台应用不变，通过 Wi-Fi ADB 联测图库停留至少 60 秒后用 `Pictures/LinkOS_Picker_Test/linkos-photo-picker.png` 选图发送并核对电脑保存 SHA-256、非空草稿取消、Android 13+ 照片选择器及重建/异常路径。若复现断连先留原因证据。步骤/标准/用户配合见 RUNBOOK 的“展开窗口拖动与手机相册选择”。

## 当前 · 开始真机联测与会话分派修复（2026-09-28）

- 用户已要求“开始测试”，本轮 PLA-AL10 / Android 12 手机通过 USB 可用，并确认电脑/手机已系统蓝牙配对；此前“先实现稍后测试”安排结束。完整结果与产物摘要见 `docs/verification/Chat_Bluetooth_2026-09-28.md` 的本轮联测小节；历史小节保留为当时记录，以本节为当前状态。
- Windows 前端 2 项、Rust 14 项通过（2 个设备主机默认忽略），TypeScript/Vite 通过。Android 最终 core 26 项通过、APK/lint 构建通过，lint 0 errors / 19 warnings / 2 hints。
- null host 修复后重跑 `scripts/sprint2-device-test.ps1`，instrumentation OK (1 test)、Windows host 1 passed，固定身份 WSS、错误 pin、实际 Keystore/Room、重连与撤销通过；脚本完成后 reverse 为空。
- `scripts/sprint3-device-test.ps1` 本轮 USB 隔离主机双向各 100 MiB，instrumentation OK (1 test)、Windows host 通过，实收 SHA-256 一致；端到端 3.3050 / 5.3223 MiB/s，手机 PSS 56718→79739 KiB。此脚本先于下述路由修复，且只组合文件扩展，不能证明聊天与文件共用会话的分派。
- 实际 Wi-Fi 双向聊天、手机退到桌面后胶囊双向收发/隐藏保留连接、最近 5 文件排序、主窗非空草稿取消原生文件选择均通过。320×560 浮窗长中文/英文多行文本实际送达，输入与两侧按钮可见；当前屏幕圆形四边完整。未据此验收真实 IME、多 DPI 或多显示器。
- 真机附件初测发现 `ChatProtocol.handles` 用绑定字段解析器提前读取文件 offer/ack，数值 size/offset 导致“字段类型无效”并关闭会话。已先新增混合聊天/文件回归复现失败，再改 `SessionRouter.controlType` 仅解析严格信封中的 type；各业务解析器仍完整校验自己的字段。新增严格信封/业务验证回归，未改变线协议、身份、文件状态机或 UI。
- 修复 APK 安装后，主窗近期文件→手机后台免确认、浮窗原生选择图片→手机、手机系统文件选择→电脑均完成，源/保存 SHA-256 一致、连接保持；手机收件图片通过系统 chooser 在图库实际打开。文本收件只核对 chooser，复制只点击未核对粘贴，不宣称完整通过。
- 仅蓝牙初测 RFCOMM connect 失败；临时允许 Windows 广播可发现后进入 TLS，暴露 Conscrypt 向三参数证书验证传 null host 的 NPE。新增 Android instrumentation 先 2 failures，修复为仅蓝牙空 expectedHost 接受 null 并继续完整证书验证后 OK (2 tests)。恢复原 Windows 广播方式也能认证/收发，试验广播改动与诊断日志均已撤回，初次 RFCOMM 失败原因仍未确定。
- 真正蓝牙通道已通过：手机 Wi-Fi 关闭、无 USB reverse、电脑无 53317 TCP 监听，双方 TLS 1.3 认证，双向文本和 131073 字节（三块）文件哈希一致；恢复原 Windows 广播方式后再次手机→电脑文件、电脑→手机图片通过，重名另存 `(1)`，原文件哈希保留；停止服务手机断开、信任保留。电脑 Wi-Fi 保持用于本聊天，两端同时关闭及其他蓝牙异常矩阵未测。
- 收尾时并发开发更新了界面源码及两端产物，保留这些改动、不重复构建。本轮完整证据对应 verification 中标识的修复版；新产物只额外核对正式客户端沿用原绑定重连 Wi-Fi/TLS 1.3、双向文本实际收到/已送达、reverse 为空，不将旧结果扩展为新增 UI 验收。收尾手机 Wi-Fi 已恢复、后台胶囊关闭、可信自动接收开启；电脑 Wi-Fi 服务与连接保持，悬浮窗隐藏。
- 生成 APK/EXE、截图、测试日志、临时诊断工具与测试文件留在忽略的 artifacts 或用户测试目录，不提交；正式密钥和信任记录保留。相关修复与指导本地提交，不推送。

待用户后续联测：两端同时关闭 Wi-Fi、蓝牙首次 QR/错误身份/关蓝牙/中断传输/大文件；复制后粘贴、2048 字节/断连草稿、真实 IME、横屏/大字体/权限撤回/通知停止；小球跨屏/DPI/托盘退出/拖入单与多文件；免确认开关持久化/逐次确认、PDF/无查看器、撤销/存储失败。胶囊前台可覆盖连接入口，先隐藏/关闭后可操作，尚未调整前台自动隐藏策略。准备条件和操作标准见 RUNBOOK 累计清单。

## 历史默认 · 无手机暂缓测试安排（2026-09-28）

- 用户要求已写入 `AGENTS.md` 的“默认测试策略”，具体流程和测试需求格式见 `RUNBOOK.md` 的“默认测试策略与后续联测”；功能维护技能同步引用。无已连接且可用于验收的手机时默认暂缓测试，继续开发及必要静态检查/构建，每轮主动提出清单，标记“待用户后续联测”。用户明确要求的单项测试按该次要求处理。
- 最近的规则文档提交 f57a18c 仅更新默认测试策略，当时保留既有开发源码；当前业务实现状态见下方追加功能。本轮新测试源码继续保留供用户后续联测执行，不因编译成功声称通过。
- 后续功能交付时，将具体测试需求按 RUNBOOK 格式追加到本文件，保留累计未完成项；用户连接手机并开始联测后逐项执行、登记结果，历史 Sprint 通过记录不作为新改动的验收证据。
- 此段保留当时的“先做实现，稍后再测”及无手机暂缓安排；最新规则已由用户两阶段要求取代，见顶部：无真手机不阻塞第一阶段，真机待测集中维护新清单，虚拟机未就绪则记录第一阶段待测。

## 当前 · 小球右侧/底部裁切修复（2026-09-28）

- 本机实际旧 EXE 复现用户指出的缺边：固定 64px 圆形加 9px 外边距超出收起窗口可用视口。此前蓝色/展开检查不能证明圆形在该环境完整；当前修复替代旧 82×82 配置，没有测量具体 DPI 值。
- `windows/src/floating.css` 将小球改为视口居中，直径取 64 CSS px 与视口宽/高减 24px 的最小值，清除按钮默认 padding，并留出四边及阴影空间；`windows/src-tauri/src/floating.rs::BALL_WINDOW_SIZE` 统一创建/收起为 96×96 逻辑窗口。展开仍为 320×560，蓝色沿用用户要求。
- `scripts/dev.ps1 windows-build` 通过（TypeScript/Vite、Rust release）。实际发布版启动时圆形完整；点击展开后输入/＋/发送按钮可见，收起后的 96×96 截图四边完整。没有运行自动测试或手机联测；其他显示缩放/显示器、未读点与拖入反馈尚未核对。
- 最新 EXE 已打开并保持小球收起，路径 `windows/src-tauri/target/release/linkos.exe`，SHA-256 `4363be66c945f8471364c526bc667ce0d235263cb44b0d92a61adb2732963387`。构建前关闭本聊天启动且没有活动连接的旧实例；真实绑定记录保留，产物不提交。
- 结构复查范围限 CSS 与原生窗口创建/收起：视觉布局由 CSS 管理，窗口边界由原生层管理，共用尺寸常量；未改变协议、认证、聊天或文件引擎。对应维护指导、RUNBOOK 和验证记录已同步，本轮相关文件本地提交，不推送。

待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 小球不同显示环境与状态 | 新 EXE、可用不同显示缩放/屏幕；启动→展开→收起、跨屏拖动、右侧/底部收起；在线手机发消息显示未读点、拖入文件 | 圆形四边完整，未读点/外圈不裁切，位置适配工作区，点击/拖入可用且文件实际收到 | 切换可用显示环境、连接手机并发送消息/核对收件；待用户后续联测 |

## 当前 · 聊天＋改用系统文件选择（2026-09-28）

- 按用户最新要求，电脑主窗/悬浮聊天＋保留最近 5 文件，下方“从文件管理器选择”弹出 Windows 原生文件选择窗口；应用内手写路径、上一级、目录列表和筛选已移除。入口 `windows/src/chat.ts/.css`、`windows/src-tauri/src/main.rs::send_file`；旧 browse_files 命令和 local_files::browse 已删除，近期排序测试保留。
- 原生选择器以当前 WebviewWindow 为父窗口，取消返回 false，成功入队返回 true（不表示传输完成）。UI 防止重复打开并固定打开时的接收设备；取消保持面板/草稿，确定后经 Hub 的唯一已认证连接与并发检查再发送。离线选取后提示连接，无离线队列。文件页既有调用方忽略 bool 后刷新，已检查兼容。
- windows-compile 通过（TypeScript/Vite、cargo check --tests，只编译测试源码），windows-build 通过。实际 EXE 检查了悬浮＋近期面板、原生对话框的地址栏/导航/搜索和取消返回：近期面板保留、按钮恢复可用，没有发送提示或可见任务。没有选文件发送、执行自动测试或手机联测；主窗发送、选择期间切换目标/断连、长路径、非空草稿取消和实际哈希核对仍待用户后续联测。
- 新 EXE 已打开，构建路径为 `windows/src-tauri/target/release/linkos.exe`；SHA-256 `868960afd41c19cb9708441103190d07d32053ce55088aad80b1f1b0541c2600`，产物不提交。构建前关闭上轮由本聊天启动且未开启连接服务的实例，真实绑定数据保留。
- 结构复查通过，范围限聊天附件入口→send_file→transfer::Hub 及原文件页调用方：UI 用快照/命令，原生层拥有选择器，Hub 保留授权/任务所有权；移除旧路径接口后无旧 UI 引用，没有新依赖或反向业务到 UI 引用。维护技能索引/指导、规格、计划与 RUNBOOK 已同步；本轮相关文件本地提交、不推送。

待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 聊天＋原生文件选择 | 新 EXE、在线手机、图片/文件和非空草稿；主窗/浮窗＋→从文件管理器选择→确定/取消；选择期间切换目标/断连、已有任务、长路径和重试 | 原生窗口可见；取消不产生任务/不丢草稿；发往打开时的目标，文件哈希一致；断连/忙碌明确提示且可恢复 | 连接手机核对收件，操作选文件/取消/设备切换/断连；待用户后续联测 |

## 当前 · 电脑悬浮界面微调（2026-09-28）

- 按用户要求将 `windows/src/floating.css` 的小球改为蓝色 `#0066cc`，拖入反馈为较深蓝色及外圈；`windows/src-tauri/src/floating.rs::ball_layout` 将展开宽度从 380 收至 320，高度 560，发送框随视口收窄。屏幕边缘定位复用当前 size.width/height，避免尺寸与定位参数分叉。
- `scripts/dev.ps1 windows-build` 最终通过（TypeScript/Vite、Rust release 构建）。初次因三个旧 LinkOS 实例占用 EXE 失败，确认没有可见窗口及 53317 活动连接后关闭旧实例，再构建成功。新版 EXE 位于 `windows/src-tauri/target/release/linkos.exe`；产物不提交。
- 本机实际 EXE 外观已检查：蓝色小球、320×560 展开窗口、收窄的输入框及＋/发送按钮完整可见、点击收起恢复 82×82 小球窗口。新版已打开，当前一个 LinkOS 进程、连接服务未开启。未执行自动测试或手机联测；多 DPI/显示器、IME/长消息和附件实际发送仍待用户后续联测。
- 结构复查通过，范围限本轮样式及 `floating.ts → ball_layout` 直接调用链：外观由 CSS 管理，原生窗口管理尺寸/位置，沿用现有命令；没有引入共享业务状态、额外依赖或业务层到 UI 的反向引用。维护指导和 RUNBOOK 已同步，本轮相关文件按项目规则本地提交，不推送。

待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 收窄后的悬浮发送框 | 新 EXE、在线手机；展开小球，输入长中文/英文、多行及 IME 文本、＋发送附件，在不同 DPI/显示器和屏幕边缘展开/收起 | 输入框与两侧按钮不裁切、文本在框内换行、消息/附件实际收到、窗口不超工作区 | 连接手机并核对收件、选择可用显示缩放环境；待用户后续联测 |

## Current · 聊天、悬浮与仅蓝牙扩展

- 用户要求的功能均已加入实现入口：双向聊天/手动复制、图片和文件附件；手机后台前台服务与展开胶囊；电脑可隐藏/拖动小球、托盘、点击聊天和拖入逐件发送；＋最近 5 文件及系统文件选择（同日后续替代传统目录浏览）；可信设备默认免逐次接收确认；手机收件列表直接点开；真正仅蓝牙 RFCOMM 固定身份 TLS 及原应用认证。
- 手机所有权迁至 LinkApplication/LinkRuntime，Activity/ViewModel 不再在后台服务活跃时关闭连接。最新胶囊“收起”保留入口、草稿和服务，通知可停止；强行停止/OEM 杀进程无持续收发保证。电脑关闭主窗驻留托盘，真正 Exit 清理服务。
- 自动接收保留密码学身份、撤销与文件 SHA-256 校验；Windows 旧空权限按本轮要求默认自动，关闭持久化 files_require_confirmation，旧客户端不可读取新标记。手机偏好默认自动，可关闭恢复原确认面板。未知设备不能自动接收。
- 聊天每设备内存 200 条、2048 字节、ACK 30 秒；未送达不自动重发/离线排队，退出进程丢弃，不读取短信或自动同步剪贴板。移除可信记录清除其内存聊天。仅蓝牙模式不建 IP listener，系统配对后仍严格验证原公钥。
- 收件列表只查询本包已发布文件，最近 50 个；图片/文档用合适查看应用直接打开，缺少应用明确提示。近期文件只读 Desktop/Documents/Downloads 元数据，20000 项/深度 6、跳过系统/重解析点，达到边界明确标记；用户点选/拖入才发送。
- 核对实际调用链的解耦复查通过，限本次改动与直接调用方：通用 SessionExtension/Router→业务控制器；Application 组合、Service 拥有悬浮资源；Rust RFCOMM 字节流→TLS/认证→独立 chat/transfer；UI 只消费快照/命令。平台行为仍待实机验证，不将结构复查等同功能验收。
- 阶段性历史检查为 Windows 前端 2 项、Rust 13 项通过/2 个设备主机忽略；Android core 21 项通过。这早于最终蓝牙与收尾。最终 windows-compile / windows-build / android-build 均通过（不执行测试）；APK lint 0 errors / 19 warnings / 2 hints，产物 SHA 见本轮 verification。新 APK 未安装；仅蓝牙/后台和最终 UI 未验收。
- 指导覆盖 `.agents/skills/linkos-feature-maintenance/references/chat-bluetooth.md` 及 files/pairing/features，RUNBOOK 登记入口和操作，计划/规格/协议同步。相关源码和文档本地提交，不推送，生成 EXE/APK、缓存、真实身份/信任和截图不提交。

## 待用户后续联测

完整准备条件/步骤/通过标准/用户配合表见 RUNBOOK 的“聊天、后台胶囊、小球与仅蓝牙”；下表是联测前历史累计清单，已执行子项见顶部本轮联测结果，剩余子项继续待用户后续联测：

| 功能/场景 | 准备条件与步骤 | 通过标准 | 用户配合 / 状态 |
| --- | --- | --- | --- |
| 最终自动回归及聊天/附件 | 新源码和构建，windows-check/android-check；Wi-Fi 双向聊天/复制、＋图片文件、超长/断连 | 检查通过、内容一致、状态真实、失败保留草稿、附件哈希一致 | 连接手机、输入与选择文件；待用户后续联测 |
| 后台胶囊 | 启用权限/服务，退主界面、拖动/输入/复制/附件、收起再展开、通知停止、权限撤回/IME/旋转/主题 | 实际双向后台收发，入口/草稿保留，停止清理，错误可恢复 | 允许必要系统权限和前后台操作；已测与待用户后续联测子项见顶部 |
| 小球/托盘/拖入/近期文件 | 新 EXE、在线手机，1/多文件拖入、系统文件选择/近期排序、多显示器/DPI、真正 Exit | 明确目标依次完成、失败停止、最新 5 文件正确、布局不裁切、Exit 清理 | 手机接收核对；待用户后续联测 |
| 可信免确认/收件点开 | 两端默认免确认、关闭后确认、重启保留、图片/PDF/缺少查看器、取消/重名/撤销 | 未知设备拒绝、哈希不绕过、直接打开或提示、未完成文件不发布 | 手机点开和解绑；待用户后续联测 |
| 仅蓝牙 | 系统配对、关闭两端 Wi-Fi，电脑仅蓝牙、手机选择/首次 QR、双向消息/附件、关蓝牙/撤销/错误 pin | endpoint bt://、无 IP 依赖、实际内容一致、失败清理且不降级 | 配对与网络开关；待用户后续联测 |

## 历史基线 · Sprint 3

- 2026-09-28 用户授权 Sprint 3，并明确双向文件 Android ↔ Windows、参考 iPhone / Mac 的灵动界面；Sprint 4–6 仍未授权。双向传输、逐次接收确认、电脑显式自动接收策略、系统选取、SHA-256 校验与不覆盖保存已实现。
- 两端文件页面、页签导航、真实进度胶囊展开/收起与取消、接收弹窗/底部面板已接入；桌面实际发布版空态和导航已目视检查，隔离浏览器夹具用于状态/动画/窄布局核对，正式客户端没有模拟在线设备。
- 自动检查：Windows 前端 2/2、Rust 11 passed / 2 ignored、TypeScript/Vite/release 构建通过；Android core 20/20、APK/lint 通过（0 errors / 17 warnings / 1 hint），测试 APK 构建通过。真实 TLS 集成验证双向 100000 字节、授权、重名、哈希失败、取消与撤销清理；Kotlin 引擎验证双向 200000 字节、存储错误恢复与旧断连隔离。新增收件设置在首次开启服务前保存/重载的回归。
- 用户随后连接 ADB 并授权操作手机：PLA-AL10 / Android 12 的 USB instrumentation OK (1 test)，双向各 100 MiB、实际保存哈希一致；无 reverse 的 Wi-Fi 正式客户端通过两端系统选择器双向各 100 MiB，实际保存哈希一致。深/浅主题、收件面板与真实进度胶囊已目视检查；修复根布局深色背景并重装 APK。指标与未测矩阵见 `docs/verification/Sprint_3_2026-09-28.md`。
- 新源码/协议/权限/持久化/生命周期/UI/开发工具的后续指导在 `.agents/skills/linkos-feature-maintenance/references/files.md`；配对指导、索引、规格与授权范围同步更新。真实密钥和绑定数据保留；未运行 ADB 修复、未改防火墙、未推送。
- Windows 服务和广播未开启，桌面预览已退出；53317 无 listener。构建 EXE/APK 位置见 RUNBOOK，产物/夹具视频/截图不提交。完成相关源码与文档后本地提交。

## Sprint 2 基线（本轮前）

- 2026-09-28：Sprint 2 已实现并完成本机验收：相机扫码绑定、固定身份 TLS 1.3 / WSS、DPAPI / Keystore、可信记录、重启重连及撤销。用户实际扫码成功；两端最终构建在无 USB reverse 的 Wi-Fi 下重连通过。详见 `docs/verification/Sprint_2_2026-09-28.md`。
- 最终检查：Windows 前端 2/2、Rust 7 passed / 1 ignored、TypeScript/Vite 和 release 构建通过；Android core 16/16、APK/lint 通过（0 errors / 17 warnings / 1 hint）；USB 真机 instrumentation 为 `OK (1 test)`。
- Android 真机遇到 OkHttp 证书链为空的问题，已补齐带 `@Keep` 的三参数信任检查入口，继续严格固定公钥和校验 SAN；手机状态栏对比度已修复并目视确认。
- 每个新增功能的源码入口、依赖、约束、更新步骤、验证与限制已登记在 `.agents/skills/linkos-feature-maintenance/references/pairing.md`；技能索引、RUNBOOK 与计划同步更新。后续功能仍标记未实现。
- 当前 Windows 连接服务与广播均停止，53317 无 listener；真实绑定记录保留。再次使用先在电脑开启连接服务，再在手机已绑定卡片点击“连接”。最新 APK 已安装，桌面最终 EXE 位于 RUNBOOK 指定位置。测试 reverse 已清理，没有重启 ADB 或新增防火墙规则。
- 本轮源码、协议、schema、指导及证据文档作为 Sprint 2 本地提交；不推送。缓存、APK/EXE、真实密钥、可信记录和截图不提交。

## Completed

- 2026-09-28 先前技能配置任务：新增项目内 `linkos-feature-maintenance` skill（`.agents/skills/linkos-feature-maintenance/SKILL.md`），覆盖发现、绑定/安全会话、UI、开发工具和后续 V1 规划功能；`AGENTS.md` 要求每次功能变更同步维护指导，`RUNBOOK.md` 登记入口。该配置任务未修改业务实现，当时 Sprint 2 尚在开发；最新状态见上方 Current。
- 该配置任务验证：skill 元数据结构、参考入口及核心源码/文档路径静态检查通过；静态场景审查覆盖发现更新、绑定协议变更和未授权后续功能。`git diff --cached --check` 通过。通用 `quick_validate.py` 因缺少 PyYAML 运行失败；未执行技能行为实验或业务构建。

- 2026-09-28：全局安装 `ios-hig-design`（wondelai/skills）、`widgetkit` 和 `activitykit`（dpearson2699/swift-ios-skills）到 `C:/Users/jacky/.codex/skills/`；三个 SKILL.md 已验证存在。`AGENTS.md` 已设为相关 UI 任务默认技能，恢复方法见 `RUNBOOK.md`。本轮仅安装与配置，没有重设计界面或改动 BLE 功能。

- 2026-09-28：Sprint 1 在本机 Windows 11 / Intel Bluetooth 与 PLA-AL10 / Android 12（API 31）组合完成 BLE 真机验收。手机实际显示 My PC、我的电脑（12 UTF-8 字节）、Windows 11 和 RSSI（观测约 -41～-47 dBm）。该记录仅证明 BLE 发现；Sprint 2 另有验证记录。
- ADB 已恢复；get-state 返回 device，APK 安装成功。只读诊断确认 WinUSB 接口已有标准 ADB GUID 和 RepairMarker=1。本轮没有重新写入注册表或重启 ADB 服务。
- 真机通过：Windows 广播重复启停、扫描去重、10 秒过期（捕获到 13 秒前/暂未发现）、30 秒自动停止、手动停止、退后台清理、旋转及恢复、高频重扫限流、扫描中关闭蓝牙及恢复、权限撤回/拒绝及从设置恢复。两端界面已目视检查。
- 修复真机发现的倒计时提示回跳：报文更新保留计时器当前提示，不再覆盖成固定 30 秒。回归先失败后通过；更新 APK 已重装并复验，系统记录扫描 30081ms 后结束。
- Windows：修正 windows-rs 0.62 的异步等待和事件回调签名；补齐桌面图标；排除 Vite 对 Rust 构建目录的监听，解决 EBUSY。生成 Cargo.lock，忽略 Tauri 自动生成的 schemas。
- Windows 实际检查：前端测试 2/2、TypeScript/Vite、Rust 协议测试 2/2、`windows-build` 均通过。调试版和独立发布版可运行。蓝牙关闭错误、用户开启蓝牙后的真实 Started 状态、调试版停止广播与按钮恢复已经验证；桌面视觉已查看。
- Android：SDK Platform 36 revision 2 / Build Tools 35.0.0 已按既有许可安装；Gradle 包超时后经官方地址续传并校验 SHA-256。构建脚本新增读取已有 HTTP(S)_PROXY 供 Gradle 使用，解决 Kotlin 编译器下载直连 GitHub 超时。
- Android 实际检查：`:core:test :app:assembleDebug :app:lintDebug` 再次成功；核心测试 9/9，lint 0 errors / 10 warnings。启动失败释放、停止失败回调隔离、旧错误隔离测试保留。最新 APK 已安装。
- 验证记录：`docs/verification/Sprint_1_2026-09-28.md`；生成截图与脱敏诊断保存在忽略的 `artifacts/2026-09-28/`。

## Next

1. 用户稍后提供手机并开始联测时，先核对当前构建，按上方累计清单执行自动回归与实际两端验收；发现问题逐项修复/记证据。此前 Sprint 3 USB/Wi-Fi 结果保留，不能替代新增行为。
2. 扩展设备矩阵时重复 `RUNBOOK.md` 的真机验收；当前结果不代表全部 Android 厂商/版本或 Windows 蓝牙驱动。

## Needs investigation

- 无适配器/不支持广播的硬件、Windows 广播中硬件异常中断尚未进行真机验证。
- 快速旋转会停止扫描，并可能触发已有 10 秒重扫间隔提示；等待后可重扫。这是当前生命周期与限流策略，本轮未改动。
- Android 新构建 lint 结果见当前 verification；Sprint 3 历史为 17 warnings / 1 hint、0 errors。持久化公开信任身份，已排除数据库与设置备份，避免 Keystore 私钥与恢复记录不一致。不为消除版本提示扩大依赖升级范围。
- Sprint 2 未测矩阵：更多 OS/厂商、横屏/最大字体/读屏、真机存储损坏/磁盘满、相机过期提示、离线撤销超时及异常网络。Sprint 3 已核对桌面窄布局并采用小块二进制文件消息；Android 限制仍发生在 OkHttp 完成组帧后，恶意巨帧网络层限制尚待加固。
- `neverForLocation` 在本机组合能接收当前广播；其他设备未验证。

## Other

- 解耦复查通过（限改动及直接调用链）：发现协议保持不变；配对协议独立。Controller 拥有状态及取消代数，UI 消费只读 StateFlow；Windows 系统适配器不依赖 UI，Tauri 组合依赖并返回快照。会话、身份、存储各有独立入口，最终复查见 Sprint 2 验证记录。
- 手机蓝牙、附近设备权限已开启；旋转设置恢复原值（自动旋转 1、user_rotation 0）。Windows 测试广播已停止。不要重跑已恢复的 ADB 修复；ADB 是共享服务。
- 手机 svc bluetooth 命令触发厂商 AppOps 异常并返回非零，但蓝牙实际完成切换；已通过界面和重新发现确认结果。异常栈来自 com.android.commands.svc，未观察到 LinkOS 崩溃。
- WSS/QR/信任及历史双向文件完成记录中的本机验收；聊天/后台悬浮/仅蓝牙等新增源码入口已实现、待联测，输入/通知镜像未实现。BLE 元数据不可信，0xFFFF 只用于内部开发测试。
- 工具链、构建缓存、APK/EXE、诊断、截图不提交；图标 PNG/ICO 是必需的源资产，应随 SVG 提交。
- 仅本地提交相关工作，不推送、不发布。

## 拍照不写相册与完成提示淡出（2026-10-01）
已完成：独立codex/photo-transfer-fade，基线75b74ec，实现14242ec；JPEG只用私有缓存发送，两端完成提示停留2.5秒后1.2秒淡出。#118Android61/构建lint、#120API36真实拍照桥及无相册/清理/提示消失、#121Windows淡出/恢复/失败与Rust36/前端2通过；初次失败及限制见docs/verification/Photo_Transfer_Fade_2026-10-01.md。
下一步：RD-041待用户集中真机测试；APK在设计worktree的android/app/build/outputs/apk/debug/app-debug.apk，未安装真手机/替换正式EXE；所有测试票已关闭，不推送。

最终集成：c641c2e已包含main c82d5fff；#124 Rust40/前端构建/浏览器完成隐藏与任务恢复/API36拍照桥两端各1通过，资源清理。唯一清单冲突保留双方并将拍照条目改为RD-041。main普通EXE仍运行，保持独立设计分支；下一步在main可用时另领合入票快进固定候选，真机安装/观感按RD-041集中验收。验证详情见Photo_Transfer_Fade_2026-10-01.md。


2026-10-16所属Wi-Fi旧工作区已按#361管理归档，附件/磁盘/Git登记核对完成；12份旧dist/gen SHA保留在.builds/old-worktree-release-20261016/wifi-physical-address-preserved，外部构建及共享依赖保持。#368仅文档收尾，无测试/部署/关机/推送；详情见docs/verification/Old_Worktree_Release_2026-10-16.md的wifi节。

## peripheral-session-fixes旧工作区已归档（2026-10-16）

所属聊天已按本次用户释放授权完成#379管理归档，附件archived_worktree、旧目录及Git登记移除均核对；09a1357及原分支保留。102项原产物/证据87,102,900字节SHA全部一致，保存于D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved（旧相对路径保持，外部探针在external-cargo-target）。两共享junction仅解除自身，独占原目标及中间缓存已回收。准确清单/回执、逻辑空间口径及历史路径映射集中[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#peripheral-session-fixes所属聊天归档完成379)。仅归档与文档核对，没有继续旧待办、操作日常两端或新增功能验收，不推送。


## island-slim旧工作区归档收尾（2026-10-16）

所属聊天已在FIFO #373管理归档island-slim，附件archived_worktree、原目录/Git登记移除，59ccd774分支/提交保留且已在main。80份历史原文件/87,188,663字节迁移并在归档前后SHA一致，稳定根为 `.builds/old-worktree-release-20261016/island-slim-preserved`；逐项回执、临时workbook登记匹配失败后保留在快照的异常，统一见 [释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md)。#381仅文档静态核对和本地提交；RD-046与已有功能验收保持，无新构建/设备/部署/推送。

2026-10-16所属聊天已管理归档feature-isolation旧worktree，磁盘/Git登记移除；历史产物与SHA迁移位置见 [旧worktree释放补充](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天已归档feature-isolation2026-10-16)。main已包含b3c2770；既有整合证据和真机待测状态保持，本次没有业务/功能验收或部署变更。


2026-10-16 Wi-Fi缓存续清：#388删除归档任务旧.builds/wifi-physical-address，新增5份必要诊断产物/源码/元信息迁至旧Wi-Fi保留根external-build，与原12份证据SHA均一致；净逻辑回收约7.05MiB。#389文档收尾，清单和引用集中docs/verification/Old_Worktree_Release_2026-10-16.md的Wi-Fi缓存续清节；无新测试/部署/关机/推送。
