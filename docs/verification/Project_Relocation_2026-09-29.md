# 完整项目迁移至 D 盘 · 2026-09-29

## 范围与版本

用户要求将完整项目迁至 `D:/tool`，另授权删除不用的 worktree。实体主目录现为 `D:/tool/LinkOS`；迁移前 main 为 `edeb9433bb4c4b1e9f934cc39a72d56025ae9c55`，保留集成分支为 `codex/pairing-key` / `bb420aa0f8524c0371ad7869264e64eaaad4b0ac`。运行源码/协议未改，本轮提交仅含 5 份迁移文档。

## 实际核对

| 内容 | 证据与结果 |
| --- | --- |
| 主目录复制 | hidden/ignored、工具、缓存、产物、空目录一起复制；64,625 文件、20,950 目录、13 Cargo 链接；类型/大小/mtime 及逐文件 SHA-256 一致，共 16,266,743,065 字节 |
| 保留 pairing-key | 5,866 文件、1,622 目录、4 junction，1,998,920,859 字节；逐文件 SHA-256 一致，迁入 `.worktrees/pairing-key/New project 7` 后 Git repair 成功，HEAD 不变 |
| 构建库 | 同盘移动及补充复制后 `.builds/` 的合并库存为 55,998 文件、17,954 目录、1 junction、12,087,427,547 字节，与初始一致；剩余复制的 20,142 文件 / 6,279,845,602 字节逐文件 SHA-256 一致 |
| 最终复核 | 目录操作后再按原摘要核对 70,126 个应用/工具/产物文件（18,262,672,993 字节）和 13 个 Cargo shim 链接，通过；排除授权更新的 Git 管理文件 |
| Git | `git fsck --full --no-dangling` 返回 0，清理前后全部 branch/tag 引用一致；main 指向 D 盘，最后仅剩 main 与 pairing-key 两个登记工作区 |
| 旧路径 | C 盘主根目录仅有 15 个 reparse 映射、无实体文件；旧 pairing-key 和 `D:/LinkOS-Builds` 为 junction，工具目标解析通过，共享 FIFO 保留原 SQLite |
| 空间 | 主线 Windows target 的 9,913,941,560 字节压缩存为 4,715,792,520 字节，SHA-256 不变。物理迁移完成时 C 可用 46,517,116,928 字节、D 可用 27,357,556,736 字节，此为当时快照 |

初次 Robocopy 对 13 个 Cargo 链接报 ERROR 1314：空占位文件已检查并重建链接，随后全文件核对通过。PowerShell Move-Item 遍历构建库 junction 并搬走共享 Cargo bin：已原生移回、恢复 junction，最终所有原摘要一致。资源管理器打开旧 release 目录阻止重命名，仅关闭该项目目录窗口后完成；旧主根目录由当前 Codex 进程占用，保留轻量映射。

## 闲置 worktree

清理 android-emulator、chat-attachment-options、desktop-simplify、island-in-app-ring、island-perimeter-lock、parallel-test-instances、shared-clipboard、simplify-connection、two-modules 共 9 个工作区，逻辑文件量约 21.49 GiB。清理前所有 HEAD 均是 main 祖先，无在用测试/运行进程、无待保存源码；唯一未跟踪项为 Python 缓存，已与各 artifacts 备份。分支引用未删除，pairing-key 及其 #77 产物保留。

Codex archive_worktree 返回未绑定当前任务；依照用户删除授权使用 Git worktree remove。Android 首次删除留下长路径残留，确认已取消 Git 登记后清理绝对目标；其余使用 Git `core.longpaths=true`。

## 文档票及验证边界

FIFO #85，owner `01a0ecc2-1c8c-7f83-838b-c027df8a1d30`，从 D 盘 main 取得 active/ready/返回码 0，起始 SHA 为上述 edeb9433。范围仅 HANDOFF、RUNBOOK、features、迁移指导及本文 5 份 Markdown，静态核对、staged diff whitespace 检查和本地提交后释放。

#85 已 passed 释放，实际文档提交为 `badfc8abeb43d7f21f97a4a6f51a0d619675a06b` 和 `d27f0af8ba5fb99d7ccb0413a64f58342c4f9f0c`。结束说明中的终点 `0533375` 是手写笔误；以 Git 提交及本文为准，原票据保留。#86 仅以纯文档维护票补记这项更正，静态核对并提交，不扩展验收范围。

没有构建、第一/第二阶段或视觉复验。#83 的 25 通过 / 2 失败与剩余矩阵不改变，继续以 Real_Device_Pending 为唯一真机清单；后续集中验收用保留工作区和 `.builds/pairing-key` 的 #77 集成产物。

本机 JSON 清点、SHA-256 JSONL、复制/压缩日志、退休 artifacts、映射和引用快照在 ignored `artifacts/project-relocation-2026-09-29/`，未加入提交。
