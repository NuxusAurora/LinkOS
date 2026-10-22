# vivo 对标：电脑工作台首个增量

## 已完成与版本

日期2026-10-21（America/Los_Angeles）。用户要求先文档列明能做/受限项，再逐项推进便捷与美观。计划为`docs/plans/Vivo_Experience_Alignment.md`。基线main `aebd0744225a434003bbd1c86d5291d6a2222a12`，开发分支`codex/vivo-workspace`；实现提交`686861613018ea96ad766387b3b595f9af6a7637`合并保留main `af923c3d7018d6b9992009e8efd8e62c49a90e6f`的0.2.11发布/版本变更。

本增量覆盖A1–A3与A5的基础列表：宽屏左导航/双区工作台、窄屏紧凑导航、设备卡原生拖入适配、最近五文件直接发送、收件按最新排序与文字终态。新增模块只持有呈现状态，复用原唯一目标和文件发送器。长设备名两行截断保留全文提示；状态轮询保留键盘焦点，窗口卸载停止批量后续排队并解除原生监听。

## 第一阶段实际证据

- 环境：本机Windows、Node/TypeScript/Vite、Edge headless；无Android代码/协议变更，本轮未启动AVD、操作ADB或真实手机，未构建新EXE/APK。
- #736：Node31、TS/Vite所有前端入口和Edge19通过；目视发现长名需限行，不能将本票算作最后版本完整证据。
- #737：同步main0.2.11、长名限行及卸载保护后Node31、TS/Vite、Edge21通过。结构复查发现新增recent列表在每750ms状态轮询时重建，影响键盘焦点。
- #738：补焦点断言后，Edge在`desktop-shell.check.cjs:30`稳定复现1000ms后焦点丢失（false不等于true），该票failed。Node31/构建仍通过。根因是`renderDevice→recent.update→replaceChildren`；改为元信息签名未变时只更新按钮状态。
- #739：最终Node31/TS/Vite全部入口/Edge22通过，退出0；覆盖三导航/唯一目标与草稿隔离、切页不授权、设备卡物理坐标/DPI换算与落点/目标变化拒绝、最近文件发送/失败恢复/名称文本安全/空态、收件降序与终态、键盘焦点、卸载后批次剩余停止与四个原生监听清理、360/720/1440宽度、长名/125%缩放、深浅色与减少动态效果。主代理查看宽窄、深浅及有文件截图。夹具均明确标记测试数据，事件回调与路径为夹具，不证明真实OLE或在线实收。
- 最终被测72项前端/测试/配置输入的LF规范化集合SHA256：`9f6bd447a612a646d78f990216ff2e8a9a8bfe311d5d22652d0aa768ae108f85`。#739释放备注中“128项”为笔误，实际72项，以此处及当时摘要为准。文档变更不扩大该证据范围。
- 命令：设计worktree的Windows目录`npm test`、`npm run build`、隔离Vite5197和`node tests/desktop-shell.check.cjs`，PLAYWRIGHT_MODULE/LINKOS_BROWSER/LINKOS_UI_URL/LINKOS_UI_OUTPUT显式指向共享只读依赖与本任务输出。自有Vite及Edge均已退出，各票已释放。

## 解耦与设计复查

限定范围结论：通过。检查main/recent/device-drop/chat/transfer及直接调用链。主窗只组合已有模块，未新增网络/文件状态机；peer-context继续唯一选择，卡片拖入锁定当前拖动手机，最近文件发送同步进入既有发送器；系统路径仍由原文件引擎校验。模态打开时拒绝卡片拖入。recent生命周期及原生监听都有销毁处理；为新主窗批量入口补齐chat发送器卸载保护，已用真实前端夹具验证。既有Hub/协议/Android权限/只读目录与持久化不变。未审计全仓库历史耦合。

实际应用ios-hig-design的层级/键盘操作、widgetkit的宽窄尺寸与短状态、activitykit的活动/终态与销毁、avoid-ai-design应用组件模式：左对齐/行布局/少量信号色，未加入营销说明、虚构设备、强制装饰字体或玻璃渐变。技术检查与截图检查分别记录；原生Windows/DPI/真手机仍RD-082。

## 后续

RD-082登记当前版本的真实Explorer拖入、多件忙碌/断连/落点、最近文件、DPI/键盘与原生观感，状态待用户集中真机测试。原有投屏/声音/后台与剪贴板未测项不因本轮通过而关闭。

A4右键发送未实现。只读追踪确认普通启动参数只接受`--test-instance`，重复普通进程只做单实例拒绝；已有`/v1/files/send`要求明确可信device/path，尚无向现有主窗交付待选文件的接口。下一增量需实现有界本机转交与同主窗的目标确认，再接可关闭的用户级Shell注册/卸载；不能仅注册一条EXE命令后误称右键已能用。此处是实施依赖，不能称公共API技术上做不到。

手机原位写回、云中转/自动图库采集、多应用独立窗口等边界以计划表为准。本轮未部署、发布或推送。

## 合入与清理

最终结果：#751将固定`2e5d1f71489c98b8947b3724f469b11cf94f40ce`由main `bac2b62b9c3278736fef3118b1e773110b08d017`快进，合后main恰为候选、工作区干净，72项LF规范化摘要一致；票已立即passed释放。之后main仅新增其他任务媒体相册修复的workbook登记`e2d4ad3`，本轮纯文档收尾按#754读取最新状态并保留该登记，不将本轮结果扩展为其后续源码验证。

缓存清理在合入锁释放后执行：核对精确绝对路径、无跟踪内容/重解析点/活动占用/5197监听，删除本任务`.builds/vivo-workspace-20261021`的31文件634076逻辑字节与worktree `windows/dist`的17文件164894逻辑字节；另删除自有清理脚本1文件3069字节，共49文件802039逻辑字节，不宣称等量净磁盘释放。自有node_modules junction仅解除自身，主目录共享依赖仍存在。管理归档附件已为archived_worktree，`C:/Users/jacky/.codex/worktrees/vivo-workspace/LinkOS`磁盘目录与Git worktree登记均已移除，Git分支/可恢复快照保留；源码已在main。

原始截图、source.json、浏览器报告和dist已删除，不再可取；本文72项摘要/票号及验证结论保持。没有新EXE/APK、安装/发布/推送，RD-082及原实体项继续待集中；A4下一步从main创建/复用其新任务工作区，当前并未实现。

### 2026-10-21 恢复合入

用户要求main空闲后按流程合入。恢复时main `bac2b62b9c3278736fef3118b1e773110b08d017`干净、FIFO空闲；新增仅公告发布器/测试和相关文档。按默认`merge --no-commit --no-ff main`同步，维护索引/HANDOFF/RUNBOOK三处新增段落冲突逐项保留双方；不改变任何Windows/Android/protocol内容。同步提交`59a903487ae552d911fa90b7f13996feb059125f`。

#750对合并工作树核对72项LF规范化摘要仍为本文`9f6bd447...108f85`、Windows/Android/protocol与#739已测树无差异，并新跑Node31通过。公告发布器变化无客户端调用交集，复用#739 TS/Vite/Edge22证据，不重复构建或设备/视觉测试；不增加真机通过范围。Node已退出且票已释放，RD-082补记同步版本，固定候选按新的main合入票办理。

### 上次等待记录（历史）

候选`670ed00c64e228aacf0bad7c0c0ed164dc5b88f8`包含实现与本记录/唯一清单。#741取得main合入资格后，核对目标main仍`af923c3d7018d6b9992009e8efd8e62c49a90e6f`，但主目录workbook有其他`release-announcements-20261021`任务未提交活动登记；按规则未执行Git快进，票以not-run释放，无合入Git操作遗留。不stash、不提交或覆盖该任务登记，不能称本轮已进入main。

设计分支/管理worktree保留等待主线干净；自有Vite/浏览器均退出，没有活动测试/合入票。任务缓存`D:/tool/LinkOS/.builds/vivo-workspace-20261021`（摘要/截图/复跑配置）与worktree dist暂留供未合入候选继续核对，共享node_modules仅本任务junction，目标未复制。主线条件满足后：先核main是否前进，必要时同步与按影响复验，再另领main合入票；快进并校验72项源摘要后释放票，更新记录，再清理独占缓存/dist并管理归档。当前未完成合入，不提前归档或删除仍需核对的摘要。任务完成时原始证据按既有规则删除，本文保留文字结论。
