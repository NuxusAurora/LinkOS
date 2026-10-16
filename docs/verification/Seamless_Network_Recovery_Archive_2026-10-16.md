# 后台换网工作区归档（2026-10-16）

## 范围与基线

用户授权所属聊天释放 `C:/Users/jacky/.codex/worktrees/seamless-network-recovery/LinkOS`，本次替代该聊天遗留开发/构建/部署/真机/关机待办。只保存证据并管理归档，不恢复旧待办，不构建、操作设备、部署、关机或推送。

工作区干净，HEAD `3e00203f6f76c42d0b39008dae233edd80035c25` 经 `git merge-base --is-ancestor` 确认已在 main；第一阶段/真机证据及结束记录分别见 [原实现验证](Seamless_Network_Recovery_2026-10-12.md)、[后台真机复测](Background_Network_Retest_2026-10-13.md)。旧 workbook 已记录任务结束。无对应进程、加载模块、未关闭测试票或其他运行依赖；没有 junction/符号链接，也没有需要保留的未提交业务修改。

#364 是独立纯文档维护/归档票，request/poll 的 active/ready 和退出0均已核对。请求说明起点2098cee、入队实际e5ebdb9；取得资格后 main 为 `913b767c92fdd8dc03bb012d407f24d4a001b81a`，期间只变工作登记，范围仍适用。仅修改本轮七个文档，不覆盖其他聊天记录。

## 必要文件迁移

稳定根：`D:/tool/LinkOS/.builds/old-worktree-release-20261016/seamless-network-recovery-preserved`。189份文件、逻辑 `193941479` 字节，复制前后各源文件/目标 SHA256 全部一致；保留原工作区相对路径：

- `.builds/seamless-network-recovery-20261012/`：原 RED/GREEN、构建/平台/失败日志、源码摘要、命令、AVD原信任偏好与真机准备备份。
- `.builds/background-retest-20261013/`：原后台两轮换网命令、观测/确认/TCP、摘要及原身份/信任/偏好/安装包私有备份。
- `android/app/build/outputs` 与 `reports`、`android/core/build/reports` 与 `test-results`：原双 APK、lint/核心回归报告及来源记录。

三个相同大 APK 通过**仅位于保存目录内部的 NTFS 硬链接**保留各自路径，共享一份原始内容。189路径的逻辑大小约184.96MiB，独立保存内容 `79384637` 字节（约75.71MiB），避免重复内容 `114556842` 字节；没有链接到源工作区、其他任务或共享工具。这是内容去重口径，不作为实测磁盘可用量差值。

清理命令/摘要/回执在同父目录 `seamless-network-recovery-archive/`：`preserve.py`、`before.json`、`manifest.json`、`preserve-summary.json`。manifest SHA256 `f5b1fe514f40a306cc996acd3776555fd6e9a4bd7aa9d7f02e3ae7a680580f99`。私有数据均留 Git 忽略目录，不提交；没有临时缓存目录。

历史辅助命令保留原字节，嵌入旧路径/已结束票号时先调整到恢复后的源码及本稳定保存根，重新取号再运行。旧电脑 API 宿主曾引用的 desktop-local-api 产物已按用户2026-10-13指令删除，本次没有恢复或重建它，也不从旧记录推定新测试通过。

## 管理归档

状态：管理归档完成。以本聊天 list_artifacts 的准确 identityKey 调用 archive_worktree，初次返回 queued；随后实际确认附件变为 `archived_worktree`（ID `01a1445d-f958-7e72-8b97-4b9de6de6c56`），原目录不存在，Git worktree 登记已移除。分支 `codex/seamless-network-recovery` 仍指向原完整HEAD，189份保存文件归档后再次核对SHA256全部一致。父目录只留工具的 `.codex-worktree-name`（0字节），不手改管理元数据；没有直接删除 checkout 或使用普通 Git remove 绕过管理工具。

`archive-request.json`、`archive-metadata.json`、`pre-archive.json`、`final-check.json` 保存调用、附件、依赖及实际结果。后续如需源码，以本聊天 `restore_worktree` 和准确身份键 `C:\Users\jacky\.codex\worktrees\seamless-network-recovery\LinkOS` 恢复；本轮没有执行恢复。ignored 历史文件仍从独立D盘稳定根取得。

原工作区不跟随链接总计 `264618348` 字节（约252.36MiB）、2751个文件。只回收该 checkout 的可重建 Gradle/编译中间产物及源码副本，main/分支/提交/共享工具和其他任务保持。源码由 Codex 归档恢复，ignored 历史文件从上述稳定目录取得。

本轮仅 Git 包含关系、路径/链接/依赖、摘要、文档及归档实际结果核对；未新增功能、视觉或真机验收结论。七份文档本地提交及 main 实际提交静态核对后释放 #364；最终提交/复核和释放回执留同证据目录 `completion.json`，不推送。无任务临时缓存残留，原共享工具/其他工作区保持。前述252.36MiB是旧目录逻辑大小；D盘保存75.71MiB独立内容，差额约176.65MiB只是独立内容口径，未用并发清理时的磁盘空闲差值冒充本任务回收量。
