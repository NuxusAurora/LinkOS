# Workbook

## task: 01a12e5c-a871-74c3-aaa0-270709c4bc9f

- 负责人：继续 LinkOS 下一步
- 开始：2026-10-11T21:28:41-07:00
- 更新：2026-10-11T21:28:41-07:00
- 状态：进行中；登记票 #217，随后另取部署票
- 正在做：按上一轮下一步同步已验证0.1.1完整EXE；核对USB华为手机可用性，通过产品升级入口准备并覆盖旧APK，保留原数据与绑定。
- 为什么：main已包含932b7ca，但普通电脑与实体手机尚未部署该版本；用户要求继续下一步。
- 涉及范围：固定release三文件、生产状态只读摘要；预计HANDOFF.md、RUNBOOK.md、升级维护索引/指导、唯一真机清单及本轮部署证据。不改功能源码。
- 共享资源：D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release；普通LinkOS实例；USB目标3EV0225618004634；所有设备/启动操作另取FIFO。
- 独立缓存区：D:/tool/LinkOS/.builds/usb-deploy-20261011-01a12e5c/task-cache；持久回执、命令和旧三文件备份保留同级commands及previous-release。
- 当前改动/影响：仅工作登记；复用#214产物并逐一验证SHA，不重建、不清生产数据；当前进程检查未发现运行中的linkos/ADB/AVD/构建或测试宿主。
- 协作提示：主线起点a5c4f2b；其他worktree及旧未提交候选只读保留；不推送。缺手机仅暂缓手机升级，继续电脑替换与交接。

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
