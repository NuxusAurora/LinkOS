---
name: linkos-test-queue
description: LinkOS 新设计的 worktree 隔离开发、两阶段测试取号与 main 合入指导。先在虚拟机及自动回归通过后提交并登记真机待测清单，再由用户集中真机验收；两阶段共用 FIFO，排队冻结代码。
---

# LinkOS 测试申请与排队

## 运行入口

先验证解释器：Windows 执行 `rtk proxy py -3 --version`，本机已确认 Python 3.14.6；以下统一使用 `py -3`。队列需要支持 SQLite `Connection.serialize()` 的 Python 3.11+ 和 Git；其他环境把 `py -3` 替换为实际验证可用的 Python 绝对路径或 `python3`。若 `python` 命中 Microsoft Store 别名，不重复运行或自动安装。脚本调用子脚本使用 `sys.executable`，不另猜解释器。

## v2 按资源并发（显式迁移后生效）

`status` 返回 schema_version；v1 仍按下面的全局串行流程。新版入口兼容 v1，不自动升级。无活动/等待票且核对外部占用后，执行 `reserve.py migrate --confirm-idle`，保留带时间戳的 v1 数据库备份和历史票号。旧 worktree 脚本会拒绝 v2；先同步新版入口和规则，不能删除数据库恢复运行。

v2 的 request 可重复指定 `--resource slot:a` / `slot:b`、`desktop-ui`、`bluetooth-adapter`、`build-heavy` 或 `device:<serial>`、`instance:<id>`。默认不传资源仍是 global-exclusive，与全部票冲突。槽位别名统一展开到对应 AVD 和实例。最多两张活动票；相交资源按 FIFO，互不相交可并发，全局独占等待票阻止后来票越过。一次申请原子取得全部资源，活动票不得追加资源；先清理释放再调整范围。status 的 blocked_by 比全局 position 更能表达阻塞原因。

代码冻结、owner/工作区校验、失败释放、无超时自动回收及两阶段验收沿用下文。并发票不得操作未申请的桌面、蓝牙、设备或构建资源；声明 build-heavy 的构建串行。脚本只协作调度，不自动检测外部应用。启动器 `scripts/test-instance.py` 需要当前 worktree 的 active 票和槽位，负责本槽 EXE/reverse 的就绪及清理；AVD 先在同票下启动。参考 [多实例维护指导](../linkos-feature-maintenance/references/parallel-testing.md)。

### 操作与必需资源（v2）

按整张票实际操作取并集，不能只申其中一步；资源不明使用 `global-exclusive`。v1 只使用全局独占，不传分项资源。

| 操作 | 必需资源 |
| --- | --- |
| AVD a/b 启动、安装、仪器测试及配套 EXE/reverse | `slot:a` / `slot:b`（两端联调同时申请两项） |
| 真实设备安装/ADB/仪器测试 | `device:<实际serial>`；当前解析器仅接收小写/数字等格式，不支持的真实serial使用全局独占，不改写serial大小写 |
| 桌面点击、窗口视觉检查、系统剪贴板 | `desktop-ui`，另加实际设备/槽位 |
| 真实蓝牙操作 | `bluetooth-adapter`，另加实际设备；普通实例未隔离时用全局独占 |
| 本票内的重型构建 | `build-heavy`，另加后续测试所用资源；独立纯编译按触发边界处理 |
| 独立实例 | `instance:<id>`；使用槽位启动器仍需对应 `slot`，自定义身份沿用全局独占限制 |
| main 合入、main 纯文档维护、无法完整声明的共享操作 | `global-exclusive`（省略资源也等价）；不得用分项资源申请 main 票 |

v2 示例：`rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py request --owner "chat-id" --scope "第一阶段：槽位a仪器测试及桌面剪贴板" --command "实际测试入口及emulator-5580" --resource slot:a --resource desktop-ui`。槽位 b 不含桌面操作时可独立申请 `--resource slot:b`；不相交且有容量时无需等待全局队首。

由项目根目录 `AGENTS.md` 默认启用。路径相对仓库根目录，所有聊天及关联 Git worktree 使用同一队列；不派生子代理。

## 设计隔离与主线合入

新设计进入已授权实施时，先按 [worktree 与 main 合入指导](references/worktree-integration.md) 建立独立设计分支和 worktree，所有增改及测试均从该工作区进行。它与其他 worktree 共用本技能队列，不能另建票库或跳过取号。第一阶段在虚拟机/模拟器及相关自动回归通过后立即提交实现，再登记 [真机待测清单](../../../docs/verification/Real_Device_Pending.md) 并提交文档；候选包含最新 main 且第一阶段通过即可 `--ff-only` 合入，第二阶段由用户后续统一真机验收。main 变化先在设计分支同步、第一阶段复验并更新待测版本，不以未测真机阻塞已满足条件的合入。

## 触发与边界

- 向同仓库 main 合入也必须使用本 FIFO 单独领号，scope 标明 `main 合入`；候选冻结、资格检查、释放与恢复见 [合入取号规则](references/worktree-integration.md#main-合入取号)。测试票与合入票先后申请，不同时持有；纯文档无需业务测试，但更新 main 仍须取得合入资格。不同仓库保持隔离。
- 下文的禁止 merge/改代码适用于测试票与所有等待票；活动合入票仅允许将申请绑定的候选 SHA 快进到 main，以及记录本次合入；纯文档维护票按合入指导限定范围编辑、核对并提交。不得借合入票开发功能、同步候选或执行测试。合入票的 `passed` 只代表合入成功，不是测试通过证据。
- 需要实际执行任一阶段的自动测试、虚拟机/模拟器或真机测试、手动功能/视觉验收、双端联调或队列工具自身回归时，先按本技能提交申请；`windows-check` / `android-check` 和设备脚本均包含测试。scope/command 明确阶段与实际目标，不能将模拟器票的 passed 当成真机验收。
- 无真手机不阻塞第一阶段；真机验收仅在用户后续集中测试或明确单项要求、目标真机可用时执行。虚拟机安装中/不可用时不占票，记录“第一阶段待虚拟机”，不反复轮询或启动设备测试；测试可用状态按真实检查记录。只读检查、文档静态核对、纯编译不自动入队；若覆盖他人共享 APK/EXE、操作端口或设备也先申请。
- 本机官方 AVD 的启动、安装、视觉检查与仪器测试共用本队列；所有 ADB 操作明确指定目标。设备配置和启动入口见 RUNBOOK“Android 官方模拟器”。
- “申请”是登记队列，不是再次向用户征求许可。现有授权内的测试，轮到后直接执行。
- 本技能是协作约定，不是代码写入拦截器。未登记的外部测试不会被脚本自动识别；不能用空队列证明机器没有测试。

## 提交申请

1. 在设计 worktree 完成实现及与当前 main 的必要同步，保存稳定候选；第一阶段测试前不要求提交本轮实现。记录基线 HEAD、未提交/暂存差异、相关源码摘要、工作区/分支、main SHA、测试阶段、命令/范围、产物位置/摘要与环境。脚本只记录 HEAD，不能代表未提交被测源码，验收者另保存证据；合并待提交的工作树也遵循此规则。第一阶段通过并清理释放后才提交被测实现/合并结果，再登记真机清单。一次申请只覆盖本轮必要测试。选择稳定且唯一的 owner（聊天 ID 或一次生成的 UUID），后续沿用。
2. 读取队列 `status`，并核对现有测试日志/进程和其他聊天的占用信息。发现未登记的已运行测试，按下节登记外部阻塞，不能用普通等待票代表已取得占用。不要启动新测试或擅停原进程；无法确认结束时保留阻塞。既有活动票只允许协调停止/清理，不在阻塞期间开始下一条测试。
3. 使用项目内工具提交申请，填写真实命令描述（不写凭据、二维码或个人数据）：

```powershell
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py status
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py request --owner "chat-id" --scope "第一阶段：本轮虚拟机与自动回归" --command "scripts/dev.ps1 windows-check；android-check；实际虚拟机测试入口和目标"
```

命令从被测 worktree 根目录执行；从其他目录调用时，使用脚本的实际路径，并在 action 前加 `--project "被测 worktree 的绝对路径"`，不能误登记为 main 工作区。

申请原子分配递增 `ticket`。v1 在无活动票且自己为队首时授予；v2 在无冲突活动票、无冲突前序等待票且容量可用时授予。外部阻塞存在时两版均不授予。返回 `state=active`、`ready=true`、退出码 **0** 才执行；等待返回 `state=waiting`、`ready=false`、退出码 **2**。已有活动票遇外部阻塞仍保留 active，但 ready=false，request/poll 返回2。报告票号、资源/blocked_by、冻结状态；position仅为全局位置。相同owner、工作区、范围/命令和资源重复申请返回原票，不同申请先关闭旧票。

## 外部占用阻塞与恢复

```powershell
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py block-external --owner "observer-unique-id" --note "实际PID、启动时间、设备/端口与发现来源；不含秘密"
# 记录返回的block编号；不是测试票，不授予执行资格。
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py unblock-external --block 1 --owner "observer-unique-id" --note "已核对原进程及资源停止的具体证据" --confirm-stopped
```

阻塞记录在同一SQLite事务中创建，保留既有活动/等待票和FIFO顺序，暂停所有新授予及活动票的ready。相同观察者/工作区/说明重试幂等；不同占用用独立owner，全部阻塞关闭后才恢复。创建阻塞后应读取status确认，不能把单次只读预检当作绝对无竞态保证；脚本不终止已运行测试。当前槽位启动器拒绝start，但允许原活动票stop以清理精确实例。其他消费者收到ready=false应停止新增工作，清理仍以原票/进程归属核验。

为防旧worktree脚本忽略阻塞，开放阻塞期间持久化 `user_version=3` 拒绝旧入口；`status.schema_version`仍报告原调度模式1/2，`storage_schema_version=3`和`external_blocks`说明安全阻塞。新版脚本可查询、关闭原票及解除阻塞；最后一个阻塞关闭后原子恢复原schema，不自动迁移v1→v2。中断不自动解除；元数据损坏报错，不删库。旧脚本报未知schema时改用新版脚本并明确 `--project`，不得重置数据库。生产阻塞只用于真实发现的占用，不为演练创建。

## 排队与代码冻结

- 从提交申请到取得资格，**不新增、编辑、删除、格式化、生成或还原本轮代码**，包括测试源码、配置、依赖、协议和影响构建的资源；不通过其他聊天代改，不切分支、不拉取/合并。只允许只读查看、等待、查询队列及保存独立测试记录。代码冻结是本申请者的约定，不假定其他开发工作已经停止。
- 等待时不能先运行测试、安装/覆盖待验收产物、占用端口、改设备状态、重启 ADB 或启动冲突构建。
- 使用短工具调用查询自己的申请；间隔约 15–30 秒，单次等待不超过 60 秒，维持必要进度沟通。不因等待过久插队，也不重复创建票号：

```powershell
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py poll --ticket 2 --owner "chat-id"
```

- **只有 `state=active`、`ready=true` 且退出码 0 才能启动测试**；status或全局位置不能授予资格。v1由队首poll取得资格；v2由满足资源FIFO及容量的等待票poll取得资格，新申请不能越过与它冲突的前序等待票。
- 如果需要改代码/范围或用户取消，先 `cancel` 自己的等待申请，再恢复开发；改完重新申请并排到队尾。取消是明确撤回申请，不能把等候时间当成取消或授权：

```powershell
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py cancel --ticket 2 --owner "chat-id" --note "撤回申请，修改实现后重新排队"
```

## 执行、释放与中断恢复

1. 取得资格后核对设计 worktree 的实际源码/产物及本阶段目标状态；虚拟机/真机均明确设备标识，不用自动选“唯一设备”混淆阶段。其他 worktree 的 main 前进不改变当前被测候选，不因此中断已有测试；清理释放后再按合入指导同步与第一阶段复验。若本 worktree 被改，记录实际摘要及证据范围，不用旧产物结果声称当前改动通过。如需修复/合并，先清理关闭票，再开发、重新排队。
2. 执行原测试，保留原命令、参数、环境与退出判定。测试期间保持被测代码稳定；排队工具只分配资格，不执行测试，也不管理设备。
3. 全部测试及后台主机结束、测试端口/reverse/临时资源清理后，登记真实结果并释放；失败也要释放，不能占着资格修代码：

```powershell
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py finish --ticket 2 --owner "chat-id" --result passed --note "实际结果及证据路径；测试进程和资源已清理" --confirm-stopped
```

`result` 可用 `passed`、`failed`、`interrupted`、`not-run`。`passed` 只证明该票的阶段、版本及范围，不自动合并或代表另一阶段；第一阶段通过后提交并登记真机清单，第二阶段条目保持待测，直至真实验收。`--confirm-stopped` 是执行者根据进程/清理证据声明，不要求用户再次批准；不能提前声明。取得资格但尚未执行时使用 `not-run`。

脚本调用进程退出不会自动释放，因为测试可能跨多次工具调用。中断/聊天关闭留下的等待票或活动票不按时间失效；不要删除数据库或覆盖别人申请。恢复时核对票号、owner、原测试进程及子进程、端口/设备状态：确认已停止后，等待票用 `cancel`，活动票用 `finish --result interrupted --note "原占用、确认已停止的证据" --confirm-stopped`。确实仍在运行时保留占用。

request重试及poll/cancel/finish、外部阻塞关闭均核对owner与原工作区，owner只是协作标识，不是认证凭据。原worktree不可用时，可从同仓库现有worktree运行新版脚本：仅cancel/finish/unblock-external支持 `--recover-from "票据记录的原worktree绝对路径" --confirm-stopped --note "停止证据及恢复原因"`；仍须原owner，记录原路径和实际恢复工作区，不授予/转移票据。poll不支持恢复越权。未核实停止不得使用恢复例外。

## 维护与验证

- 状态归属：`scripts/reserve.py` 独占管理队列，SQLite `BEGIN IMMEDIATE` 保护分配/转换，v1 唯一索引保证一个活动申请；v2 在同一写事务内检查容量与资源冲突；两版均以唯一索引保证每 owner 一个未关闭申请。只依赖 Python 标准库和 Git；不导入应用模块，不修改业务源码，不运行应用/ADB/测试进程。
- 持久化：`git rev-parse --git-common-dir` 下 `linkos-test-queue/queue.sqlite3`，同仓库 worktree 共享，同机不同仓库隔离；不提交数据库。记录 HEAD 不是未提交源码摘要，验收者另保存本轮实际源码/产物证据。锁冲突、数据库损坏、未知 schema 均报错退出，不重置队列。
- 命令必须从当前项目运行，或在 action 前加 `--project "仓库或 worktree 路径"`。退出码 1 为运行错误，参数错误也可能返回 2，必须同时检查 JSON `ready`/`state`，不能只看退出码。
- 更新工具时保留 FIFO、事务、owner 校验、重复申请幂等、停止确认与同仓库共享路径；同步根目录规则、功能维护索引、`RUNBOOK.md` / `HANDOFF.md`。
- 自身回归入口 `scripts/check_queue.py` 在临时Git仓库验证v1单活动/v2双活动容量、资源FIFO/全局屏障、并发请求、迁移、幂等、外部阻塞/旧入口拒绝/最后关闭恢复、owner/跨worktree拒绝与显式关闭恢复；`scripts/check-test-instance.py`覆盖阻塞下拒绝启动、允许原活动票清理。也须先通过本项目队列取得资格：

```powershell
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/check_queue.py
```

结果与限制见 `HANDOFF.md` 的“测试申请与排队”；协作聊天实际等待和手机联调不得仅凭这些工具回归宣称通过。
