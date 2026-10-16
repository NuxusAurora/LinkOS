# Workbook

当前没有活动任务。

## task: sequential-integration-01a14366
- 状态：同步最新main并解决冲突，依次复验/合入feature-isolation、island-slim、receive-file-location。
- 范围：本分支与main交集，保留通知实现；不操作通知同步任务。
- 缓存/证据：D:/tool/LinkOS/.builds/integrate-feature-isolation-20261016；FIFO后测试。
- 解耦约定：保留main新增通知/发现/投屏/音频组合，隔离分支只调整会话owner、I/O与失败边界；不恢复过期大目录协议，采用main现行4096字节分页。

