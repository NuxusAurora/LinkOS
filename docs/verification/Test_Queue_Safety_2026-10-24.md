# 测试队列规则与配套脚本改进 · 2026-10-24

实现 `4077ae4743c22c13cd5a38ed23141529c77c4b7c`，基线 `b54f54eb03b5003c61a6272eb785d24172244997`；同步main `62c948e8302fa597422e2925bab2c26a80412dde`后的集成 `61f933b9257abca2e6b6de7deb1dda699bab3db4`。用户授权本地合入main，不推送；#1079已固定候选 `1de23e7f680d3a21c7155c9f40ebeb209c95e48c` 快进合入，main指针/干净工作区/六脚本LF摘要与#1078一致，Git操作结束即passed释放。

## 变更与边界

- `reserve.py`独占SQLite队列状态。新增独立外部阻塞，保留票号/FIFO/既有活动票，停止新授予及ready；关闭必须核对停止及owner/worktree。原票清理/关闭可继续，不自动终止任何进程。
- 外部阻塞期间存储schema3保存原1/2调度模式，让旧入口拒绝；事务触发器拒绝旧连接新授予。最后阻塞关闭原子恢复原模式，元数据损坏拒绝运行；未自动迁移生产v1为v2。
- poll/cancel/finish核对worktree；跨工作区仅显式原owner/原路径/停止证明及说明的关闭恢复，不转移/授予测试资格。main scope拒绝分项资源申请。
- v1/v2授予条件、操作→资源表及示例、实际可用`py -3`入口集中在队列技能；AGENTS/RUNBOOK/维护索引同步。槽位启动器保留原活动票stop，拒绝阻塞下start；single-end/task-relay设备入口补ready门禁。

## 第一阶段证据

环境：本机Windows，Python 3.14.6（`py -3`），Git 2.55.0.windows.2。仅临时Git仓库/合成票据/自有Python子进程；无需AVD或业务双端构建，未操作设备、系统剪贴板、蓝牙或日常客户端。

FIFO #1074等待期间静态复查发现两个直接调用方漏查ready，主动cancel后修正并重新取号。#1075首轮16项队列回归有2个清理错误：测试SQLite事务上下文未关闭句柄；8项启动器回归有1个测试失败：修改状态后mock仍返回旧JSON。两运行器/自有子进程结束后释放failed，清理22文件/67,114逻辑字节。之后补显式closing及刷新mock，不在活动票内修复。

#1077完整重跑通过：`check_queue.py` **16/16**（37.903秒），`scripts/check-test-instance.py` **8/8**（0.490秒）；结束时独立TEMP为空，运行器及其子进程退出，票已passed释放。六个脚本的文件名+LF归一化内容按下列顺序拼接SHA-256为 `73be9e4eb914ae6fdf6251a08ca4f0281e5f8733269579ba7ae69af87f8dbe66`，测试前后相同：

1. `.agents/skills/linkos-test-queue/scripts/reserve.py`
2. `.agents/skills/linkos-test-queue/scripts/check_queue.py`
3. `scripts/test-instance.py`
4. `scripts/check-test-instance.py`
5. `scripts/task-relay-device-test.py`
6. `scripts/single-end-device-test.ps1`

执行：`rtk proxy py -3 -X utf8 -B`运行上述两个回归入口；通过包装器将TEMP/TMP及tempfile.tempdir限定为本worktree的 `.builds/test-queue-safety`。回归在自己的临时Git仓库做迁移/阻塞，不修改生产队列模式。Python AST、`git diff --check`、队列技能相对链接及官方quick_validate通过；validator需`-X utf8`，未指定时其默认GBK读取中文失败，未改动全局validator。

同步main时仅合入其他任务7份文档，无冲突，双方内容保留。#1078在合并待提交工作树完整复验：队列16/16（37.767秒）、启动器/调用方8/8（0.447秒），六脚本摘要仍为上值；TEMP为空、运行器与自有子进程已结束，passed释放后立即提交集成61f933b。

## 静态场景与解耦复查

普通单票继续v1 FIFO；不同槽位在v2按资源/容量授予；main始终全局独占。复杂情况覆盖多外部阻塞、跨worktree共享、最后关闭恢复、损坏元数据及旧入口拒绝。授权边界为只记录观察到的占用、不停止他人进程、恢复仅关闭；真实占用不明时保留阻塞。以上为静态场景核对；自动回归不等于多聊天/真实设备验收。

限定解耦复查通过：队列只依赖标准库/Git，状态写入集中在SQLite事务；启动器和设备驱动经CLI只读快照/poll消费资格，应用无反向依赖。停止证据仍归调用方，owner是协作标识而非认证凭据；旧进程已开始的操作不能被队列强制撤回。

## 第二阶段与清理

本轮仅开发工具，未新增业务/设备能力；唯一真机清单登记该工具变更，不新增实体功能验收，不关闭任何历史RD条目。生产外部占用及多聊天中断恢复未实机演练，不能为演练人为留下未登记测试。

失败轮22文件/67,114逻辑字节临时仓库已删除，原始文件不可用；两次通过轮临时仓库自动清理，独立TEMP空目录已删除，无安装包/额外备份。`archive_worktree`按精确附件路径归档时被primary checkout保护拒绝，不绕过保护手动删除；干净源码worktree `C:/Users/jacky/.codex/worktrees/test-queue-safety/LinkOS` 和分支保留，任务缓存已不存在，Git历史保持。#1080仅main四文档静态收尾及移除本任务workbook活动登记，不增加业务/设备证据，不推送。
