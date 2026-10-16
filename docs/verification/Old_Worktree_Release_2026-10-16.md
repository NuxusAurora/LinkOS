# 旧worktree释放（2026-10-16）

用户明确要求释放上一轮检查出的15个旧worktree。开始main为253cf5b；#357仅登记，#358执行清理，#359仅文档收尾。读取project-workbook与worktree生命周期/队列规则，主代理独立执行。没有业务源码/协议/权限变更，无构建、设备或功能验收；此记录不扩展旧真机结果。

## 已移除普通pairing-key

管理工具确认 `The checkout exists but is not a managed worktree.`；路径 `D:/tool/LinkOS/.worktrees/pairing-key/New project 7` 是普通Git worktree。清理前干净，HEAD bb420aa0f8524c0371ad7869264e64eaaad4b0ac已是main祖先，历史#77验证及#78合入/行尾核对见Pairing_Key_2026-09-29；没有活动测试票或指向目录的运行进程。保持分支与Git提交，不删main。

从旧目录迁移 artifacts、Android outputs/reports/core test-results及Windows dist到 `.builds/old-worktree-release-20261016/pairing-key-preserved/`，348文件/163,937,317字节，逐文件SHA256与原文件一致。包括历史截图/日志/回执/备份和APK；不把旧APK冒充最新main安装包。旧产物路径以后按此相对路径恢复，原Windows发行EXE的独立外部输出未删除。

原目录不跟随链接计1,998,920,827字节；先解除4个.tools junction，仅移除链接自身，未删除指向的Cargo/Gradle/JDK/Rustup共享目标。`git worktree remove`无force完成Git登记移除，但Windows长路径使部分磁盘文件残留并退出1；确认登记已无目标/.git已不存在、目标绝对路径精确匹配、没有链接、main仍包含原HEAD和迁移哈希有效后，以extended-path删除普通残留目录。最终磁盘与Git登记均移除。

扣除迁移副本，净逻辑回收 **1,834,983,510字节，约1.71GiB**；不是磁盘空闲空间前后差测量。原始清理回执和348文件摘要为 `.builds/old-worktree-release-20261016/pairing-key-receipt.json`，没有新建临时产物目录，持久证据按项目保留。

## 未能归档的14个管理worktree

逐个调用attach_worktree，全部返回 `This worktree is owned by another task.`。未接管成功，未调用普通Git删除绕过管理归属，也没有修改这些目录。全部git status干净；13个HEAD已进入main，screen-integration仅有35c9867工作登记提交未进入main，业务集成早已由screen-recovery-fix完成。只读盘点不代表所属聊天已释放依赖，后续由各自所属聊天核对并归档。

| 工作区 | 当前不跟随共享链接的字节数 |
| --- | --- |
| desktop-audio-api | 3,457,342 |
| feature-isolation | 174,477,333 |
| island-slim | 151,784,176 |
| peripheral-session-fixes | 153,626,511 |
| phone-app-update | 106,792,353 |
| phone-screen-mirroring | 113,865,958 |
| receive-file-location | 3,879,341 |
| screen-background-fix | 111,071,966 |
| screen-integration | 107,955,801 |
| screen-recovery-fix | 110,128,698 |
| seamless-network-recovery | 264,618,348 |
| shared-headphones | 122,528,809 |
| usb-update-api31 | 3,013,226 |
| wifi-physical-address | 2,227,109 |

合计1,429,426,971字节，约1.33GiB；不包含junction指向的共享依赖。明细保存在 `.builds/old-worktree-release-20261016/managed-worktrees.json`。跨聊天拒绝是工具归属限制；没有自动批准拒绝或用户授权缺失，不通过改本地数据库或删Git元数据绕过。

## 当前状态

main与运行输入保持，清理没有部署、推送或改动日常两端。必要产物/历史证据保持，唯一真机待测清单未改。当前只剩14个管理worktree加main；本轮登记关闭。其余管理目录需要所属聊天继续归档，本轮未宣称已释放全部旧worktree。

## 所属聊天后续完成：seamless-network-recovery

#364已由所属聊天管理归档，旧目录及Git worktree登记均移除，可恢复附件和原分支/提交保留。189份必要文件迁至`.builds/old-worktree-release-20261016/seamless-network-recovery-preserved`，复制前后及归档后SHA256一致；大型重复APK只在该保存根内部硬链接去重，独立内容约75.71MiB。原目录约252.36MiB，其他工作区/共享工具保持；本轮不构建、不操作设备、不继续历史待办。详情与回执见[所属归档记录](Seamless_Network_Recovery_Archive_2026-10-16.md)。此段仅更新该一个工作区，前文14个是#359结束时盘点，不代表当前剩余数量。


## 所属聊天后续完成：wifi-physical-address

登记#360、归档#361、文档#368。归档前工作区干净，HEAD c82d5fff12d6cc574d45bbfbc0d38864c9720935已被最新main包含；无目标目录运行进程或测试票依赖。管理工具archive_worktree返回queued后，list_artifacts已变archived_worktree，磁盘目录及Git worktree登记均已移除；分支/提交与可恢复快照保留。

12份ignored前端dist/Tauri gen文件共382096字节迁至D:/tool/LinkOS/.builds/old-worktree-release-20261016/wifi-physical-address-preserved，原相对路径保持，逐文件SHA256一致，清单receipt.json。原工作区不跟随链接2227109字节，扣除保留文件为1845013字节（约1.76MiB，非实际磁盘空间差测量）。仅解除windows/node_modules junction自身，共享目标D:/tool/LinkOS/windows/node_modules保持。D:/tool/LinkOS/.builds/wifi-physical-address外部历史诊断/构建目录保留，本次未扩大回收范围。

无业务变更/新测试/部署/关机/推送，历史开发及关机待办由本次清理指令替代。前文14个为#359时盘点，此段只更新wifi一个工作区。旧Wi-Fi专项记录中的worktree来源路径现已归档，旧dist/gen按本保存根原相对路径定位，不当作最新安装包。

## 所属聊天后续完成：screen-background-fix

FIFO #369在所属聊天核对并归档`C:/Users/jacky/.codex/worktrees/screen-background-fix/LinkOS`。最新main在取得资格时为b0bb92506ee21556208a7d78681635325c12cf90，已包含干净旧HEAD9e53f9c381f00d6fb34b5b37781757306c15680e及本轮业务提交；历史#229 main合入/实际源码核对证据保持。没有指向旧工作区的运行进程、活动测试依赖或链接；旧实例marker已标stopped，不据此操作任何当前设备/端口。

47项ignored输出/报告共40064376字节完成保全：两份APK复用`D:/tool/LinkOS/.builds/screen-background-fix-20261011/LinkOS-network-diagnostics.apk`及`LinkOS-network-diagnostics-test.apk`的既有相同SHA副本，45份报告/输出元数据/历史已停止marker按原相对路径补存至同根`worktree-preserved-20261016/`，新增350118字节。47项及稳定根原有85个文件归档前后SHA256全部一致；原日志、命令和rollback私有备份保持。完整路径/字节/SHA及归档回执为同根`worktree-archive-20261016.json`、`worktree-archive-tool-20261016.json`。

archive_worktree返回queued后，list_artifacts确认archived_worktree，磁盘目录及Git登记均已移除；分支codex/screen-background-fix与提交/可恢复快照保留。旧目录逻辑大小111071966字节（约105.93MiB），不把它当作磁盘空闲空间实测。未跟随或删除共享目标；主目录、日常两端和其他任务保持。本次只有文档/文件摘要/归档状态静态核对，无业务变更、构建、功能/真机测试、部署、关机或推送。前文14个是#359结束时历史盘点，此段只更新本工作区。


## 所属聊天补充：phone-screen-mirroring 已归档（FIFO #371）

本次用户要求仅释放旧工作区，替代本聊天历史未完成的开发/构建/部署/真机待办。取得 #371 active/ready 后重查 main `0db8d2e80bd1783a5c76fb92adc9fe7f03a45863`，旧工作区干净，HEAD `98094d94f26a0d900aea1110bd17b70163f6812a` 已为 main 祖先；无运行进程或活动测试依赖。未继续旧开发、无业务改动/构建/设备或功能验收。

归档前迁移 **66文件/40,724,319字节** 至 `D:/tool/LinkOS/.builds/old-worktree-release-20261016/phone-screen-mirroring-preserved/`，保留原相对路径。包括两APK与输出元数据、manifest/lint/core测试报告及结果、core.jar、Windows dist/gen和历史lane-b回执。迁移前后及归档后逐项SHA256一致；该目录下APK为历史版本，不作为最新main发行包。凡历史记录引用旧worktree这些产物，以此稳定根加原相对路径查阅。

只解除旧工作区 `.tools` 和 `windows/node_modules` 两个junction自身，未跟随目标删除；主工作区共享工具/依赖的哨兵文件SHA仍一致。Codex `archive_worktree`返回queued后，确认本聊天附件成为`archived_worktree`（附件ID `01a14468-9d9d-73b2-984a-fe95cade044e`），原磁盘目录与Git worktree登记均移除，`codex/phone-screen-mirroring`分支仍指向原HEAD。原目录不跟随链接113,865,958字节，其中2,042份构建缓存70,771,366字节随管理归档回收；没有清理D盘现有投屏交付包/历史证据或共享工具。非磁盘空闲空间差测量。

逐文件摘要、旧/新路径、共享链接及归档后核验集中在 `.builds/old-worktree-release-20261016/phone-screen-mirroring-receipt.json`。本节仅追加所属工作区释放事实；原14项跨聊天拒绝为当时历史状态，其他所属聊天归档结果分别记录。main只维护本节和workbook，不部署、不推送、不关机或重启。

## 所属聊天后续完成：usb-update-api31

登记票#365、本地登记提交6f52e35；#377取得共享清理及纯文档资格时，main为798528134eb340d05b57fdd5f7cbe9a19da76094。所属旧工作区C:/Users/jacky/.codex/worktrees/usb-update-api31/LinkOS干净，完整HEAD 2a9b0be868f1170b67261a2684f8ed8d00bf638e已是main祖先；原#221第一阶段及#222合入/实际输入核对证据保留。本次无指向该工作区的运行进程、活动测试票或其他工作区链接依赖；不继续历史开发、部署或真机待办。

归档前把20个ignored文件共401410字节迁移到D:/tool/LinkOS/.builds/old-worktree-release-20261016/usb-update-api31/preserved/，按原相对路径保存windows/dist、windows/src-tauri/gen/schemas及artifacts/test-instances/lane-b.json；逐项复制前后与归档后SHA256一致。历史APK/EXE、截图、日志、命令及备份原已在D:/tool/LinkOS/.builds/usb-update-api31-20261011和usb-deploy-20261011-01a12e5c，原97个文件归档前后摘要全部一致，继续保留。历史命令中的旧C盘工作区是来源记录，不能直接当作现存运行入口。

仅以原路径解除windows/node_modules junction自身，未跟随删除phone-app-update的共享目标，其哨兵摘要保持。archive_worktree返回queued后，list_artifacts确认archived_worktree（附件01a14472-b47f-72b0-bfd5-06436a782821），旧目录和Git worktree登记均已移除，codex/usb-update-api31分支仍指向原HEAD。旧目录不跟随链接3013226字节，扣除迁移文件后逻辑净额2611816字节（约2.49MiB，不计新增回执，非磁盘空闲空间实测）；未清理D盘交付组合或历史备份。

逐文件SHA、链接及进程/队列核对、管理回执和归档后证据集中在上述稳定根preflight.json、managed-archive.json、archive-postcheck.json，复核脚本archive-check.py同目录保留，无一次性缓存。main本次仅维护清理文档，日常两端/共享工具/其他任务保持；无业务改动、新构建、功能或真机测试、部署、关机、重启或推送。前文14个是#359结束时历史盘点，此段只更新usb-update-api31一个工作区。

## peripheral-session-fixes所属聊天归档完成（#379）

所属聊天按用户本次释放授权收尾，替代未结束的旧待办。#366仅登记，本地提交67835bc；#379取得资格后重读最新main a87ba039a650e0f645e97780ca6dcecb7be22e95。旧checkout干净，HEAD09a1357262502e8f81c4dccf964781883d7185ca已是main祖先；无指向旧checkout或独占外部目标的运行进程，历史活动记录已结束，没有本任务测试/构建票或其他实际运行依赖。

管理工具对本聊天附件归档返回queued；随后已核对附件类型为archived_worktree（01a14476-7a10-72d0-a2d0-15dee01919b5）、C:/Users/jacky/.codex/worktrees/peripheral-session-fixes/LinkOS磁盘目录不存在、Git worktree登记移除。原codex/peripheral-session-fixes分支及09a1357提交保留；不是手工删除Git元数据。

102个原文件、87,102,900字节迁移到D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved，复制前后及归档后逐项SHA256全部一致。其中旧checkout94个文件保持原相对路径，包括artifacts/peripheral-session-fixes中的APK/仪器APK/截图/日志/命令/摘要、Android outputs/reports/test-results及Windows dist/gen；外部Rust目标剩余8个探针/调试符号及元数据保全在external-cargo-target，原.builds/peripheral-session-fixes/cargo-target确认移除。旧APK99a9464c、仪器包ea90953c均为历史测试产物，没有用于本次部署。

旧checkout不跟随链接计153,626,511字节，外部原目标7,643,423字节；扣除原文件保留副本，净逻辑回收约74,167,034字节（70.73MiB，未计新清单/回执元数据），不是实测磁盘空闲差。只解除.tools与windows/node_modules两个junction自身，未遍历或删除共享目标；共享D盘工具和依赖仍在。Android中间缓存随管理归档回收，无新的临时缓存。

本项原始保全清单preserved-manifest.json、管理附件回执archive-ui.json、归档回执archive-receipt.json及commands位于上述稳定根。历史文档旧工作区路径仅代表当时运行上下文；读取保留产物按稳定根对应原相对路径，原始日志/回执内容未改。日常两端、其他任务、业务源码、协议和真机待测状态保持；本轮只做归档及文档静态核对，本地提交，不构建/测试/部署/关机/重启/推送。


## island-slim所属聊天归档完成（#373，文档#381）

本聊天已按本次释放指令终止历史待办并完成管理归档。旧HEAD `59ccd7748f58a2eac5f33ca86e85e71e87a5c18b`、分支 `codex/island-slim` 保留且已被最新main包含；#338的主线324份输入核对及#336复验见Sequential_Branch_Integration与Island_Slim_Integration记录，本轮不新增功能验收。迁移时main为 `798528134eb340d05b57fdd5f7cbe9a19da76094`，文档维护时重查为 `ed69bf717ff03ecbcf464702a1d7a9f5bae101ee`。

旧目录初始干净，无相关运行进程、活动测试或其他实际运行依赖，未发现junction/符号链接。80个必要原文件共87,188,663字节（约83.15MiB）迁移至 `D:/tool/LinkOS/.builds/old-worktree-release-20261016/island-slim-preserved`，保持原相对目录结构，包含旧artifacts APK/截图/日志/摘要及Android outputs/reports/core test-results；复制前后和归档后逐文件SHA256一致。历史APK不是最新main安装包；既有D盘 `.builds/integrate-island-slim-20261016` 证据保持。逐项清单及回执在 `.builds/old-worktree-release-20261016/island-slim-receipt.json`。

archive_worktree返回queued后，确认本聊天附件为archived_worktree（01a1446c-3f88-7283-bfb4-01a768fc9de7）、原C盘目录不存在、Git worktree登记移除。原中间缓存随管理归档回收，无新临时缓存；未删除分支、提交或共享工具，没有使用普通Git remove或手删管理元数据。

收尾异常如实保留：归档前移除本任务临时workbook登记时，LF标记匹配断言失败且未执行写入；后续归档仍被调用。因此不能声称归档前完全干净，可恢复快照中保留本轮临时登记，业务源码无未保存改动。主线本段及workbook结束记录为当前收尾事实，不延续快照内旧任务状态。前文14个工作区是#359时历史盘点，本段仅更新island-slim。

#373已清理释放，#381只追加本项清理事实和产物引用并静态核对、本地提交；未构建、功能/真机测试、部署、替换日常两端、关机、重启或推送。

## receive-file-location 所属聊天归档完成（2026-10-16）

- 清理票 #374；归档前 HEAD `faab4b1910eb9a11de0de6b1dcd16462841f5cc9` 已是当时 main `798528134eb340d05b57fdd5f7cbe9a19da76094` 的祖先，工作区干净，无本任务运行/测试依赖；本次未继续历史开发、真机测试或部署待办。
- 29份 ignored 原文件共 **503,223字节** 迁移到 `D:/tool/LinkOS/.builds/old-worktree-release-20261016/receive-file-location-preserved/`，原相对路径保持；包含历史截图/日志/脚本、windows/dist与生成schema。逐文件SHA256在复制后和归档后均一致。`RECOVERY.txt` 说明恢复映射，回执及摘要在同级 `receive-file-location-receipt.json`。旧产物仅作历史证据，不是当前main发行包。
- 仅解除本工作区 `windows/node_modules` junction自身；D盘共享目标及TypeScript package.json摘要保持。Codex `archive_worktree` 返回queued后，已确认附件为archived_worktree（ID `01a1446e-39ac-79b3-a456-447f49970d50`），磁盘目录与Git worktree登记均移除；原分支/提交保留，没有手删Git元数据或绕过管理。
- 原目录不跟随共享链接为476文件/3,879,341字节；扣除保留原文件的逻辑差为 **3,376,118字节，约3.22MiB**，不是磁盘空闲空间差，且未扣除新回执/恢复说明的小额开销。既有D盘集成产物/备份与共享工具保持。
- #382仅维护本文与原收件证据路径，main文档开始提交为 `da606feac1ec828a56b07f9c84a5e5648395de2b`；无业务源码、权限、协议、构建、功能验收、日常两端替换、关机/重启或推送，RD-042状态保持。其他聊天的清理事实与工作登记保留。

## shared-headphones 所属聊天归档完成（2026-10-16）

清理票#375，旧目录`C:/Users/jacky/.codex/worktrees/shared-headphones/LinkOS`初始干净，HEAD `808c40a98d4e713803a8e599c513eccc359df0e2`已是清理时最新main `798528134eb340d05b57fdd5f7cbe9a19da76094`的祖先。没有相关运行进程/Java、活动测试票或其他实际依赖；本轮仅旧工作区释放，历史开发/部署/测试/关机待办不续跑。

89份必要原文件共41,096,583字节迁移到`D:/tool/LinkOS/.builds/old-worktree-release-20261016/shared-headphones-preserved/`，保持原相对路径，包含两APK、core.jar/报告/测试结果、Windows dist及原.builds全部截图/日志/摘要/传输证据。复制前、复制后和归档后SHA256完全一致。原D盘`shared-headphones-20261013/native`的三个EXE/DLL、compile.cmd与main-merge.json共5项SHA保持；旧产物不作为当前main发行包。

仅解除工作区内.tools及windows/node_modules两个junction自身，D盘共享目标保持；原D盘任务目录13份obj/lib/exp及5份Cargo中间元数据共6,451,430字节按核实绝对路径清除，无共享目标或他人缓存删除。旧工作区不跟随链接计122,528,809字节，扣除迁移副本并计上述独占缓存，净逻辑回收87,883,656字节（约83.81MiB），不是磁盘可用空间差测量，未计新回执/管理快照小额开销。

archive_worktree返回queued后，已核对本聊天附件转为archived_worktree（`01a14470-2110-7ba3-a0b5-166d9f290868`），指定磁盘目录和Git worktree登记均移除，分支/提交保持；未使用普通Git remove、手删管理目录/元数据或修改app数据库。保存根同级`shared-headphones-manifest.json`与`shared-headphones-receipt.json`为逐项摘要/回执，`shared-headphones-archive.py`保留实际命令。源码从本聊天归档附件恢复，ignored产物从保存根按原相对路径恢复；共享链接映射在回执中。

#363只登记，#383只补写本任务事实/引用、清理自身workbook条目及静态核对后本地提交，文档开始main为`929c4476284f398691b7fcf6c636763c261a6946`。未修改业务/协议/权限或功能验收状态，没有构建、功能/真机测试、日常两端替换、设备操作、关机、重启或推送；无临时缓存，其他任务记录保持。

## desktop-audio-api 所属聊天归档完成（2026-10-16）

#362仅登记，#376取得active/ready及退出码0后执行本工作区收尾。归档前`C:/Users/jacky/.codex/worktrees/desktop-audio-api/LinkOS`干净，旧HEAD `49404971f1245e294c08e97d4eeba4d9780be05f`已为当时最新main `798528134eb340d05b57fdd5f7cbe9a19da76094`祖先，没有相关运行进程或其他测试票依赖。历史音频实现/验收已由main保存；本次授权替代本聊天历史开发、构建、部署、真机测试及关机待办，不继续执行它们。

19份ignored Windows dist/gen文件共404,946字节，按原相对路径补存至`D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565/archived-worktree-files-20261016/`；迁移前后与归档后逐文件SHA256一致。该稳定根既有268份发行组合、APK、命令、日志、截图及私有恢复备份的SHA归档前后也全部一致；原`delivery`、`resume-01a137cb/delivery`等路径未搬动。旧生成文件和历史APK/EXE不作为最新main发行包。#376结束备注将既有文件数误写343，以本回执的268项清单及实际逐项核验为准，另有19份新迁移文件。

先核实并只解除本工作区`.tools`与`windows/node_modules`两个符号链接自身，D盘main共享目标目录保持同一身份且仍存在。Codex `archive_worktree`返回queued后，`list_artifacts`确认本聊天附件变为`archived_worktree`（ID `01a14471-2487-7060-b40b-1b48916b9f61`）；磁盘旧目录及Git worktree登记均已移除，`codex/desktop-audio-api`仍指向原HEAD，可恢复快照保留。没有普通Git remove、手删管理元数据或app数据库操作。

原目录不跟随链接计421文件/3,457,342字节；扣除迁移副本的逻辑差额为3,052,396字节（约2.91MiB），不是磁盘可用空间差测量，未计管理快照和新回执开销。原根与resume子目录的Cargo target/task-cache在本轮前已不存在，本轮没有再次将历史约4.77GiB回收量计作新增释放。完整文件SHA/路径、链接、占用核对及归档后回执为同稳定根`worktree-archive-20261016.json`，实际命令为`commands/archive-worktree-20261016.py`。

#384只在main维护本节、HANDOFF/RUNBOOK引用及本任务workbook收尾，开始main为`db0e93616fccf2c3a851d7a68e66a6745875dd1b`，静态核对后本地提交；没有业务源码/协议/权限变更、构建、功能验收、设备操作、日常两端替换、关机、重启或推送。唯一真机清单未改，无临时缓存，其他聊天事实及登记保持。前文14项是#359时的历史盘点，本节仅更新desktop-audio-api一个工作区。

## 所属聊天已归档：feature-isolation（2026-10-16）

本聊天依用户旧工作区释放指令收尾，替代历史开发/部署待办。#367仅登记；清理FIFO #378，由本聊天管理附件归档 C:/Users/jacky/.codex/worktrees/feature-isolation/LinkOS。完整HEAD b3c27704d6ad834eadb19f12e51ef90c8ed2a509 已在归档时最新main；此前#334已合入并核对324个运行输入，证据见Sequential_Branch_Integration_2026-10-16.md/Feature_Isolation_Integration_2026-10-16.md。本次只做静态/资源检查，不新增功能验收。

归档前确认干净、无源路径进程、本工作区无活动测试/依赖。迁移artifacts、Android outputs/reports/core test-results与reports、Windows dist/gen至 D:/tool/LinkOS/.builds/old-worktree-release-20261016/feature-isolation-preserved/，保持原相对路径：**120文件/95870941字节**，复制前后及归档后逐项SHA256完全一致；10月7日六个交付项与原artifact-hashes.json一致。旧APK/EXE是历史证据，不当作最新main安装组合；原始日志/verify.ps1里的路径保留原值以保留摘要，当前恢复位置以本节及更新后的引用为准。

仅解除旧windows/node_modules junction自身，D:/tool/LinkOS/windows/node_modules目标保持。旧WIL缓存包与主区共享包SHA一致，主区工具不改；没有删除外部.builds/integrate-feature-isolation-20261016整合证据。管理工具归档后，附件为archived_worktree，磁盘目录与Git worktree登记均已移除，可恢复Git快照及codex/feature-isolation分支/提交保留；未手删checkout/Git元数据。

旧目录无跟随链接的逻辑大小 **174477333字节**；稳定证据迁移占用另列如上，不将该数当作净磁盘空闲增量。准确逐文件摘要/链接/时间/main回执为 .builds/old-worktree-release-20261016/feature-isolation-receipt.json，管理返回保存在同目录feature-isolation-archive-response.json，归档附件证据为feature-isolation-archived-artifact.json，脚本同目录。无一次性缓存；本任务workbook活动登记结束。只更新本任务证据路径和归档事实，其他任务/业务/真机状态/日常两端保持，不构建、不部署、不关机、不推送。

#385仅文档收尾，起始main 4065819eb24ba7ac6e88f0b27a50ba2d599da521；限定六份文档的本任务事实/路径静态核对并本地提交。登记移除仅本任务六行，保留其他聊天追加的结案记录；没有改变验收结论。

## 所属聊天已归档：phone-app-update与screen-recovery-fix（2026-10-16）

owner `archive-phone-screen-20261016-01a12b01`，#372仅登记，#380执行保全及管理归档，#386仅文档收尾。归档时两树均干净，完整HEAD已在当时最新main `ed69bf717ff03ecbcf464702a1d7a9f5bae101ee`，无指向旧工作区/输出的运行进程或其他测试票依赖；本次指令替代历史开发、构建、部署、真机测试及关机待办，没有继续旧待办。

| 工作区（均在C:/Users/jacky/.codex/worktrees下） | 保留分支/HEAD | 源文件逻辑字节（不跟随链接） | 新保全文件/字节 | 结果 |
| --- | --- | --- | --- | --- |
| phone-app-update/LinkOS | codex/phone-app-update / 98acdeaaa0cfe1292a984c67e9401ae2e41e0075 | 106,792,353 | 60 / 38,479,671 | 管理附件archived_worktree，目录及Git登记移除 |
| screen-recovery-fix/LinkOS | codex/screen-recovery-fix / c3786f20c892798e663747a77b048726883d598c | 110,128,698 | 62 / 39,824,456 | 管理附件archived_worktree，目录及Git登记移除 |

保全根为 **D:/tool/LinkOS/.builds/old-worktree-release-20261016/phone-screen-preserved/**，各工作区文件分别放在同名子目录，保持原相对路径。包括artifacts实例回执、Android app outputs/reports、core reports/test-results及Windows dist；122份文件复制前后及归档后逐文件SHA256一致，共78,304,127字节。原D盘`.builds/phone-app-update-20261011`与`.builds/screen-recovery-fix-20261011`发行组合、APK、截图、日志、备份及命令不搬动，238份文件归档前后SHA全部一致；这些历史产物不作为最新main安装组合。

仅用`Directory.Delete(path,false)`解除4个`.tools`/`windows/node_modules` junction自身，未遍历删除目标；D盘main共享目录仍在。两次`archive_worktree`返回queued后，实际确认本聊天两个附件均为archived_worktree，磁盘目录和Git worktree登记均移除，可恢复快照及原分支/提交保留；没有普通Git remove、手删checkout/Git元数据或app数据库操作。

两源目录合计216,921,051逻辑字节，扣除新保全副本为 **138,616,924字节，约132.2MiB净逻辑回收**；不是磁盘空闲空间前后差，不计少量回执/管理快照元数据开销。持久根内`preservation.json`列逐文件摘要与原路径，`external-files.json`为原外部238项清单，`junctions.json`、`archive-tools.json`及`verification.json`记录链接、管理附件与最终核对，commands保留实际命令。无临时缓存目录，原独占构建中间文件随管理归档释放，历史证据与共享工具保持。

#386开始main为`e4951927966759a5e5e6092f4f949b35f5f337ac`，只追加本次事实及两份旧验证文档的路径映射，并移除本任务活动登记，保留其他聊天记录；文档在main实际提交静态核对，不执行新构建/功能测试、设备操作、日常两端替换、关机、重启或推送。唯一真机清单和历史验收结论不改；前文14项为首次盘点，本节只更新本聊天负责的2项。


## Wi-Fi 独占构建缓存续清（2026-10-16）

用户另明确要求清理本任务剩余独占构建缓存。#387仅登记、#388清理、#389文档收尾。原D:/tool/LinkOS/.builds/wifi-physical-address仅剩11文件共7650824字节，无junction/符号链接或来自该目录的运行进程，无活动依赖；main已包含原业务，不恢复旧开发/部署/关机待办。

先将同源诊断linkos-lan-probe.exe、probe/Cargo.toml、Cargo.lock、src/main.rs与cargo-target/.rustc_info.json共5份257118字节，按原相对路径迁入.builds/old-worktree-release-20261016/wifi-physical-address-preserved/external-build。原源码仍保留当时path导入作为来源，不声称能在旧worktree删除后直接重编；复跑须以历史提交恢复来源或按最新main准备。调试符号PDB、depfile、锁与Cargo标记均为可再生缓存，未作为历史功能证据。

SHA256逐项匹配后，仅对已核对绝对路径D:/tool/LinkOS/.builds/wifi-physical-address用原生PowerShell Remove-Item -LiteralPath -Recurse删除；清理后原目录不存在，新增5份与此前12份保留文件全部SHA复核通过。完整删除前文件清单、大小/哈希、迁移范围及成功回执见保留根cache-cleanup-receipt.json。净逻辑回收7393706字节，约7.05MiB（不含回执本身，不是磁盘空闲空间差测量）。前文外部目录保留是当时状态，现由本节更新。共享工具、日常客户端、原分支/归档快照及其他任务保持；无新功能测试/构建/部署/关机/推送。
