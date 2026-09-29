# 工作区迁移与路径维护

## 当前布局与依赖

- 主线实体路径为 `D:/tool/LinkOS`。源码入口和相对路径不变，便携工具为 `.tools/`，产物/证据为 ignored 目录。
- 保留集成工作区 `.worktrees/pairing-key/New project 7`：`codex/pairing-key` / `bb420aa0`；#77 EXE 在 `.builds/pairing-key/cargo-target/release/linkos.exe`，APK 在该工作区 `android/app/build/outputs/apk/`。
- `.builds/` 收纳原 `D:/LinkOS-Builds` 的 pairing-key/shared-clipboard 缓存。共享 Cargo/JDK/Rustup/Gradle 由 junction 连接，不是源码副本。
- 旧主根目录 `C:/Users/jacky/Documents/ChatGPT/New project 7` 因当前聊天占用，保留 9 个目录 junction 和 6 个文件符号链接，实体文件均在 D 盘。`.git/config.worktree` 的 main `core.worktree` 指向新目录；从旧目录执行 Git 也返回 D 盘。
- 原 pairing-key 工作区和 `D:/LinkOS-Builds` 各留 junction。现有聊天/历史脚本仍使用映射，使用方迁移前不能删除。`.git/info/exclude` 排除 `/.worktrees/` 与 `/.builds/`；完整保留 `.git` 才保留本机配置及共享 FIFO，clone 不等于完整迁移。

## 更新步骤与关键约束

1. 读 AGENTS/HANDOFF/RUNBOOK，检查主线及所有 worktree 的 SHA、未提交/未跟踪内容、进程、队列、空间。根据用户授权清理闲置工作区，保存进行中开发和仍需验收的产物。
2. 完整复制 hidden/ignored、空目录、时间戳、符号链接和 junction。Robocopy 可能报 1314 并留下空占位文件；按实际对象类型检查和恢复链接，不能把空文件算作复制成功。
3. 含共享 junction 的目录不要使用会遍历目标的递归 Move-Item。本轮该行为曾搬走共享 Cargo bin，已原生移回、恢复 junction 并最终复核全部原摘要。优先原生目录重命名，跨盘复制保留链接；目录占用时只处理项目进程/项目目录窗口，保留旧路径映射。
4. 删除旧实体前按相对路径、类型、大小、mtime 和逐文件 SHA-256 核对。部分同盘移动后检查合并库存及剩余复制文件；共享目标只搬一次，所有链接必须能解析。验证绝对清理路径，不能沿 junction 删除共享数据。
5. 修复新 worktree 双向 Git 登记，核对 HEAD/引用及统一的 Git common-dir，不重置 FIFO。清理已合入闲置工作区保留分支；Codex 归档工具需要当前聊天附件，不能使用时记录原因及用户的删除授权。长路径残留须先确认已取消 Git 登记。
6. 旧聊天、快捷方式或脚本仍使用的路径留映射，新脚本从仓库/PSScriptRoot 推导路径。构建/运行/设备操作继续遵守 FIFO；系统 SDK/AVD/个人应用状态沿用本机配置。
7. 同步本指导、RUNBOOK、HANDOFF 与迁移证据。纯文档维护持 main 文档票静态核对/提交；环境核对不代表构建、虚拟机、真机或视觉通过。

## 当前证据与限制

2026-09-29 主目录 64,625 文件 / 13 链接、保留工作区 5,866 文件 / 4 junction 全部核对；构建库 55,998 文件的数量/总字节一致，剩余复制的 20,142 文件 SHA-256 一致。目录操作后再按原摘要核对 70,126 个应用/工具/产物文件与 Cargo 链接，Git fsck 和引用检查通过。原始证据在 ignored `artifacts/project-relocation-2026-09-29/`，脱敏摘要见 `docs/verification/Project_Relocation_2026-09-29.md`。

本轮没有重建或运行第一/第二阶段功能测试；#83 的 100 MiB、密码取消失败和其他硬件未测矩阵继续由唯一真机清单管理。
