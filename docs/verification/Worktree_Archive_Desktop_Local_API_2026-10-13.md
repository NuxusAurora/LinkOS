# 电脑 API 工作区管理归档（2026-10-13）

## 当前状态：用户追加删除历史文件

用户随后明确“这些都删了”，并在排队说明后再次要求“直接删除，我给你授权”。其直接指令优先于本次等待约定：撤回 #298 等待申请，先登记并立即删除唯一目标 `D:/tool/LinkOS/.builds/desktop-local-api-20261012`；共享耳机测试及其工作区/产物不操作。删除完成后另取 #299 纯文档票收尾。下文迁移/保存过程是当时事实，当前不再保留这批原文件。

删除前重新验证绝对路径位于已指定 `.builds` 下且等于唯一目标、所有目录/文件无 reparse point、清单与实际均 182 文件、无新增/缺失项、总计 `359955799` 字节且每项 SHA256 与原 manifest 一致；进程/加载模块无目标路径占用。采用同一 PowerShell 内的原生 `Remove-Item -LiteralPath`，未跨 shell 拼接或扩大范围。2026-10-13T08:10:21-07:00 确认目标目录不存在，D 盘当轮可用空间观察增加 `360321024` 字节（约 343.63 MiB）。

此批调试符号、EXE/helper/DLL/旧回退程序、双 APK、原辅助命令、日志、平台报告、原始验收及身份/信任/偏好备份全部删除。主目录日常 PID12564/程序路径、业务源码、其他 worktree/测试产物及 Codex 源码归档保持。极小的既有迁移摘要清单和本次清理回执 `artifacts/worktree-archive-desktop-local-api-20261013/delete-receipt.json` 保留，用于说明删了什么；其中没有复制这批产物或私有数据。

Git 管理归档仅恢复源码快照，不恢复这批已删除的 ignored 原始记录；后续构建/功能复验从源码重新执行并取号。HANDOFF、RUNBOOK、原 API 记录和 workbook 已按当前可用性更新；本轮只文件/摘要/占用/路径及文档静态核对，无构建、设备或新的功能/视觉验收，不推送。

## 范围与核对

用户明确授权归档 `C:/Users/jacky/.codex/worktrees/desktop-local-api/LinkOS`，停止此前功能任务；只清理该 checkout 及其无依赖的独占缓存。使用本聊天 `list_artifacts` 返回的准确 identityKey 调用管理归档，保留可恢复 Git 快照。业务源码、设备、主线合入及推送不在本轮范围。

旧 HEAD `a91ba63d0a75793b7e25e4d332a871309524602f` 经 `git merge-base --is-ancestor` 确认已包含于 main。申请时 main 为 `56eb83e8c95a0f630cb72969ec758bda5a04525f`；#293 取得 active/ready 且退出 0 后重查为 `5f7a8a93b796d588bae19a942e22d46069213f9e`，期间只前进了 #292 归档文档，范围仍适用、工作树干净。旧工作树唯一未跟踪项为 `scripts/__pycache__/desktop-api.cpython-312.pyc`，属于生成字节码；没有未保存的业务修改。

旧 workbook 的 rediscovery 活动登记属于旧提交快照；以最新 main 的 #265/#266 完成记录、原 #264 已 interrupted 关闭以及实际进程/票据核对为依据确认结束，未按时间推断。所有未关闭票的 worktree/命令均无该路径依赖；相关其他聊天在执行其他工作区开发或清理，无此路径运行依赖。进程命令/加载模块未命中旧路径，相机 COM 登记未指向该工作区。日常 LinkOS 位于主目录，继续保留。

## 文件保存

归档工具不保存 ignored 文件，因此先保存 182 个文件，共 `359955799` 字节（343.28 MiB），每项源文件复制前/复制后与目标 SHA256 均一致。五项发行 EXE、helper、相机 DLL 与双 APK 也核对原 `artifacts-sha.json` 成功。

持久根为 `D:/tool/LinkOS/.builds/desktop-local-api-20261012`：

- `cargo-target/release`：原发行 EXE、helper/DLL、调试符号和来源记录。
- `cargo-target/debug/deps`：原实际测试宿主 EXE 和调试符号；`cargo-target/linkos-native` 保留原 native helper/DLL 与编译命令。
- `android/app/build/outputs`、`android/app/build/reports`、`android/core/build/reports`、`android/core/build/test-results`：双 APK、构建来源、lint 和核心回归报告。
- `commands`、根目录日志/摘要、`real-device`、`avd-original-private`、`bridge-attempt2`、`historical-artifacts`：原始命令、成功/失败观测、身份/信任/偏好备份和必要私有验收输出。
- `frontend-dist`：当时前端打包结果。

命令及清理回执位于 `D:/tool/LinkOS/artifacts/worktree-archive-desktop-local-api-20261013`：`preserve.py`、`before.json`、`manifest.json`、`preserve-summary.json`。manifest SHA256 为 `b33d59f18b7155b206f6fd3cc4d4ec2a1a199e9223f12067f2afb21ee0b40f2f`。两处均是既有 Git 忽略位置，私有凭据/备份未提交。

可重建的 Cargo 依赖库/对象/build/incremental、Gradle 中间产物、node_modules 和工作区独有 WIL 依赖副本随管理归档清除；共享工具和依赖仍保留 main。原目录逻辑大小 `5662266816` 字节（5.27 GiB），含 13525 个文件；扣除本次稳定保存副本后逻辑净回收约 4.94 GiB。实际磁盘空闲量还受其他聊天并发操作影响，以最终回执分开记录。

历史辅助脚本原字节保留：需要重新运行时，把嵌入的旧 worktree 源码入口映射到可恢复 checkout 或当前 main，把 `.builds/desktop-local-api-20261012` 映射到上述稳定根；Android 产物路径以保存位置为准。不要直接执行历史部署脚本，也不把旧测试结果当新源码通过；仍先读项目指导并申请实际测试票。

## 管理归档与收尾

状态：管理归档完成。工具初次返回 `queued`，随后实际检查确认旧根目录不存在、`git worktree list --porcelain` 已无该登记，`list_artifacts` 出现 `archived_worktree` 附件 `01a135c2-2dad-7a90-ae29-785bde51544c`，身份键保持 `C:\Users\jacky\.codex\worktrees\desktop-local-api\LinkOS`。未因 queued 提前声称完成，也未重发归档。原生成字节码已在路径核对后删除；没有直接递归删除 checkout、强制 git remove 或手改管理元数据。

归档后再次核对 182 项保存文件 SHA256 全部一致，日常程序 PID 12564/主目录路径与操作前一致。原父目录 `C:/Users/jacky/.codex/worktrees/desktop-local-api` 只留工具的 `.codex-worktree-name`（0 字节），不手改命名元数据。其他工作区保持。

2026-10-13T07:55:37-07:00 最终回执观察 C 盘可用空间增加 `5734522880` 字节（约 5.34 GiB），D 盘减少 `360955904` 字节（約 344.23 MiB，含保存文件/目录）；这两项是前后观测，机器并发活动可能影响差值。被删除的是 C 盘约 5.27 GiB 逻辑旧工作区，D 盘仅保留上述 343.28 MiB 文件，没有把 5 GiB 缓存迁移到 D 盘。

`archive-request.json` 保存工具调用回执，`archive-attachment.json` 保存实际归档附件，`pre-archive-audit.json` 和 `final-check.json` 保存包含关系/占用/目录与 Git 登记/摘要/空间核对。无需恢复 ignored 文件时，后续以本聊天 `restore_worktree` 和上述准确身份键恢复可编辑的 detached HEAD 快照；需要当时产物时另使用 D 盘保存位置。恢复操作仍按新任务授权执行，本轮未实际恢复。

交接/RUNBOOK/原 API 验证记录的证据位置已更新；workbook 的本轮活动登记移除，保留其他任务条目。文档按 #293 限定五个文件本地提交；最终提交 SHA 记录于该票结束备注及忽略目录 `completion.json`，不推送。

本轮只进行文件/摘要、Git 包含关系、进程/票据、文档路径和 diff 的静态检查，不构建、不安装、不运行设备测试，也不新增功能/视觉/解耦验收结论。第一次保存辅助程序的路径资格比较未归一 Windows 分隔符，安全检查在复制前拒绝；改为解析 Path 后同票保存成功，未影响业务源码或产物。
