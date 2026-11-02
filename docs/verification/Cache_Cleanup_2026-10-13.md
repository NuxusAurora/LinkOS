# 旧构建缓存清理（2026-10-13）

## 2026-11-02 用户授权的旧产物清理

- 用户要求“LinkOS核对完清理”。核对主线 e0b0de1、workbook、项目队列、当前进程、源码/构建入口和历史专项记录；FIFO #1366 active/ready 后执行，删除回执无失败，核对后 passed 释放；#1367 仅文字收尾，不运行产品测试。
- 从 38 组已完成任务产物中删除 1,435 个精确目标、8,070 个文件，共 7,269,795,574 逻辑字节（6.771 GiB）。逐目标重核绝对路径、祖先及后代无重解析点/嵌套仓库、Git无跟踪内容、进程无引用、清单元数据未变化后使用 PowerShell LiteralPath 删除；全部目标确认不存在。
- 保留待续 main-dual-deploy-20261016、arena-shooter-delivery-20261027、old-worktree-release-20261016 旧源码/备份、pairing-key 共享缓存与junction、.tools、默认 phone-peripherals 构建入口、旧投屏未解决资料、配置/身份备份及 D:/LinkOS-Test-AVDs。477 个被保护文件（含实际 C 盘日常 EXE）SHA-256 前后一致；其他工作区和登记未删除。已完成 vivo-inbox-a5 的纯编译目标本轮已清理，取代旧记录中“缓存待清”的该项状态，其他旧登记原样保留。
- 清理前后 D 盘空闲量增加 7,027,949,568 字节（6.545 GiB）；硬链接及并发写入使其不等于逻辑字节。期间磁盘另有较大变化，不能归因于本任务。
- 删除范围内的原始日志、截图、旧载荷、测试报告和临时脚本已不可复查；只保留本节简短文字事实，后续按源码/配方重建。未构建、安装、发布、推送或重跑历史功能/真机验收；现用安装、生产数据、签名密钥和服务器载荷未改。临时清单/回执/脚本及本任务登记在最终核对后删除。


## 2026-10-15 补充清理

用户授权核对旧构建和备份，确认不影响当前任务和日常使用后直接清理。main基线a1bedd03bb3a959ff2e7688f5addb8421c48a728；#317等待通知同步#316结束后取得active/ready资格，清理脚本成功结束并释放；#319负责纯文档静态核对及本地提交，不推送。

仅删除以下两个profile的`.fingerprint`、`build`、`deps`、`examples`、`incremental`，共10目录、7237文件、3328388693字节（约3.10 GiB）：

- `.builds/shared-headphones-20261013/cargo-target/debug`
- `.builds/shared-headphones-deploy-20261013-01a13565/release-package/cargo-target/release`

这些是旧耳机任务已结束后的可再生编译中间缓存。删除前验证目标绝对路径位于本项目`.builds`且无重解析点；两批根目录中非删除文件及日常`.builds/phone-peripherals/cargo-target/release`文件共124项SHA-256前后全部一致，10个目标删除后不存在。D盘可用空间本轮观察增加3036590080字节（约2.83 GiB），不将并发磁盘变化视为精确物理回收量。持久脚本、逐路径计划、保留摘要、回执在`artifacts/cleanup-20261015-01a14366/`。

保留通知同步活动构建、pairing-key的Cargo/Gradle工具缓存、日常EXE/DLL/helper、旧APK/EXE顶层交付、验收日志截图与备份。备份中含身份/回滚恢复材料及历史证据，未能确认无用途，不删除。所有worktree及其未提交源码保持；本轮未尝试跨聊天管理归档。旧共享耳机任务已结束依据workbook及Shared_Headphones/Shared_Audio_Continuity交接；队列与进程检查未发现目标目录被编译/测试使用。此前缓存清理记录的保留状态是历史，本节更新这两个目录的当前状态。

本轮只验证清理及保留文件完整性，未启动或停止日常程序，未执行功能、第一阶段虚拟机、第二阶段真机或视觉测试，也未改变其验收结论。

本记录仅描述缓存维护，不增加功能、虚拟机、真机或视觉验收结论。清理基线 main 为 `fa14d1368950339a20149e761dfd386974f85308`，主目录 `D:/tool/LinkOS`；用户授权清理旧构建和不用的文件。

## 已执行与核对

FIFO #282 已取得资格、执行并按实际缓存清理范围 passed 释放。仅删除旧 Cargo target 的 debug/release 下 `.fingerprint`、`build`、`deps`、`examples`、`incremental`，共 110 个目录、101389 个文件、61349340299 字节（57.136 GiB 逻辑大小）。其中 `.builds` 为 51584873955 字节（48.042 GiB），`windows/src-tauri/target` 为 9764466344 字节（9.094 GiB）。没有失败，删除目标全部确认不存在。

保留文件逐项 SHA-256 核对 1794 项，变化 0。包含顶层 EXE/DLL/PDB/APK、原生配套文件、验收日志/截图/摘要、身份及回滚备份；未删除共享 Cargo/Gradle 工具缓存或源码。日常 EXE 所在 `.builds/phone-peripherals/cargo-target/release` 的顶层文件保持。活动任务的 `desktop-audio-api-20261013-01a13565`、`shared-headphones-deploy-20261013-01a13565`、`shared-headphones-20261013` 三个构建根整体排除。

当轮 D 盘可用空间由 8876523520 增至 61001363456 字节，增加约 48.545 GiB；逻辑大小与磁盘实际占用不同，后续并发构建也会改变可用空间。

逐路径计划、执行回执及保留摘要集中于 ignored `artifacts/cleanup-20261013-01a13584/`：`main-plan.json`、`main-preserved-before.json`、`main-receipt.json`、`main-verification.json`。这里的保留摘要核对不等同于重新运行历史功能测试。

## 尚未执行及保留条件

17 个额外 worktree 均未归档或删除。清理前盘点有 13 个 HEAD 已包含于 main、4 个未合入、6 个存在未提交或未跟踪改动；分类会重叠，实际状态以再次清理时的 Git 和活动记录为准。详细路径、完整 SHA 和变化见上述证据根 `worktrees-before.json`。

- `desktop-audio-api` 有活动开发/测试依赖；`shared-headphones` 的工具目录还有 Java 进程依赖，均保留。
- `feature-isolation`、`island-slim`、`receive-file-location`、`screen-integration` 的 HEAD 尚未被 main 包含；未提交/暂存开发和其他任务记录全部保留。
- 这些目录源于 Codex 管理。当前清理聊天的 `list_artifacts` 没有附属 worktree，管理归档工具不能替其他聊天归档；没有用直接目录删除或强制 Git 删除绕过它。迁移到 `.worktrees/pairing-key/New project 7` 的旧工作区也不能仅凭当前位置当作普通 worktree 删除。
- FIFO #286 的后续申请已取消，未执行任何 worktree 删除或第二批缓存清理。`worktree-caches-plan.json` 和 `worktree-caches-preserved-before.json` 只是未执行计划，不能作为清理回执。

下一步须先重新核对任务归属、主线祖先、脏工作区、进程、测试票与必要产物；由有相应附属权限的聊天使用管理归档工具。必要证据和交付文件先保存到稳定位置，保留共享工具和活动缓存；Windows 递归清理核对最终绝对路径与重解析点，不能跟随 junction 删除共享目录。

## 文档与限制

FIFO #288 仅维护本记录、HANDOFF、RUNBOOK 与当前任务 workbook。未修改业务代码、协议、真机待测清单或验收状态；本地文档提交，不推送。资源管理器“此电脑”加载缓慢的独立系统排查保存在 `C:/Users/jacky/.codex/maintenance/explorer-thispc-20261013/`，尚不能据此认定与本次缓存删除有因果关系。
