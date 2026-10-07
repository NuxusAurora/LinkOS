# Workbook

## task: feature-isolation-20261007
- 负责人：当前耦合修复聊天；不使用子代理。
- 开始/更新：2026-10-07T03:33:20-07:00
- 状态：第一阶段 #143通过；证据/产物已持久保存，准备立即提交及登记真机待测。
- 目的：修复外设依赖聊天后台、文件 I/O 阻塞会话、Windows 总锁牵连、本地拥塞停止重连、可选配置阻断启动五类问题。
- 范围：Android 生命周期/传输/网络适配；Windows 命令组合/外设/会话/文件/剪贴板；对应测试、维护指导、HANDOFF/RUNBOOK。
- 分支/基线：codex/feature-isolation；main c82d5fff12d6cc574d45bbfbc0d38864c9720935。
- 独立缓存：C:/Users/jacky/.codex/worktrees/feature-isolation/LinkOS/artifacts/feature-isolation-20261007；编译输出同目录，不覆盖正式 EXE/APK。
- 共享资源：测试队列、取得资格后的 API36 模拟器；其他测试票属于并发任务，不操作其资源；本轮复现票 #132 已撤回未执行。
- 构建依赖：只读复用主工作区 node_modules；FIFO 内复用 D:/tool/LinkOS/.tools 的 Cargo/Gradle 下载缓存和 JDK，所有 target/build 输出均隔离。
- 协作：保留其他 worktree 及正式客户端；等待/测试期间冻结代码；合入 main 另取票。
