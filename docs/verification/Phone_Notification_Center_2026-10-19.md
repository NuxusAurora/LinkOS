# 悬浮手机通知中心 · 2026-10-19

实现`864f9b9e7bffb2f01616953ec008f294c89248d6`，独立`codex/phone-notification-center`，基线`7c402ad4056a49d8e2a2ba33a84e85c3b0e0ac9b`。用户要求手机应用同步通知从电脑小球呈现；未安装日常客户端、未操作真实手机、未发布或推送。

## 已验证

最终第一阶段FIFO **#546**：Windows NT 10.0.26300.0；前端25/25、Rust库5及主程序125通过，原配置15项设备/专项测试忽略；TypeScript、Vite、offline custom-protocol原生构建通过。命令为`node --test tests/*.test.mjs`、`tsc --noEmit`、`vite build`、`cargo test --offline`、`cargo build --offline --features tauri/custom-protocol`，工作目录分别windows与仓库根的对应manifest。

已安装Edge的隔离无头浏览器实际执行`scripts/check-notification-center.mjs`八项：空态、来信预览不执行HTML/不抢焦点、未读与准确revision回复/消费禁用、更新清旧草稿/关闭通知、320×480深色滚动、聊天页可见未读、断连清空、八秒收起仍保留未读。实际查看380×600浅色、320×480深色及360×280预览；系统字体、语义色、44px按钮、紧凑/展开层级、减少动态效果来自已读取的ios-hig-design、widgetkit、activitykit及参考，avoid-ai-design按现有应用组件约束使用中性列表、局部蓝色操作与功能性动效。未发现本轮通用模板装饰问题。浏览器夹具只有测试数据，不代表手机已联通。

真实EXE使用`--test-instance notify-center-c-20261019`独立身份/状态/WebView/动态端口；原DPAPI客户端GET/POST `/v1/ui/notification-center`验证：初始及收起96×96、展开/再次恢复380×600、hide实际不可见、无手机时通知列表为空；runtime合作退出0。浏览器、Vite、原生进程均已停止。未使用Android模拟器：本轮只改Windows呈现及其本机API，手机采集/协议未变；实体手机软件与OEM矩阵另见RD-065。

被测161个Windows/协议/两脚本输入，按路径排序拼接`path + 空格 + 文件SHA256 + LF`的摘要为`3386ef41dad87d9790bcf6d1c3bfa775406102fcc11bac7bba918d87923e6f36`。测试EXE SHA256为`bc0bc4453285331c3bfc5574899aa1877244856c6592fdd1fe19e98c03060fd5`。

## 失败与修正

#538回归/构建通过，但预置Chromium缺失，改用已有Edge；#542等待时撤回补聊天标签未读数；#543测试脚本动态导入就绪等待不足，修正后#544浏览器八项通过。#544/#545原生创建被Windows默认最小track宽度钳为131×96；核对Tao首次WM_GETMINMAXINFO早于窗口状态，最终显式min_inner_size并在创建后重设大小，由#546实际验证96×96。各次失败均停止本轮资源后释放，无队列内改代码。HTTP action额外拒绝对象形式，严格只接受三个字符串值。

## 解耦复核

**通过，范围限本次直接调用链。** notifications Hub仍独占可信手机/内存通知/版本动作/超时；通知中心模型只保存呈现差分；共享列表视图只读快照并调用原通知命令。浮窗只组合独立通知与聊天视图，保留聊天自己的文件发送/生命周期；计时器、事件监听及销毁清理由各挂载拥有者负责。系统窗口适配不依赖UI实现，HTTP只解码受限类型，main组合到窗口适配，不持Sessions锁操作窗口。无新共享可变业务状态或反向循环；不复制手机权限/动作策略。

## 后续与清理

实体软件通知、锁屏/后台、物理鼠标/DPI/多屏与拖入发送待用户集中验收，唯一条目RD-065。功能指导集中`.agents/skills/linkos-feature-maintenance/references/notifications.md`；从源码重新构建复验，不将旧版本真机证据直接当成本版通过。

#548同步main d20b4e9仅五份文档，保留双方交接/运行章节，161运行输入与#546相同。#549将固定候选`aa7cb2ddec3de74590f7cc031f842aab8785e04e`快进main。合入后首次逐字节断言因既有`windows/src-tauri/src/session_protocol.rs`换行差异失败；549结束备注误写“161逐SHA匹配”，在#551更正为：**160项字节一致，1项LF规范化内容与Git blob一致**，该blob为`1616a1b15faec2880d6c7aa0026c3ad415d6a37c`。实际main的161输入LF规范化聚合为`546ce8a6831e2aa3764481eca2c4c3d4f9ab485715ca0a2fb4a6f9dc00fc3087`，与被测源相同；无需重复业务测试。Git操作结束后已释放合入资格，不推送。

按用户新清理偏好，已删除任务根`D:/tool/LinkOS/.builds/phone-notification-center-20261019`（5267文件/6087274771逻辑字节）、worktree的windows/dist（16文件/140445字节）、三个独占`%LOCALAPPDATA%/LinkOS/TestInstances/notify-center[-b|-c]-20261019`（各152文件，共30017159字节）。总计**5739文件/6117432375逻辑字节，约5.70GiB**；未测量净磁盘增量。原始EXE、截图、日志、清单及临时脚本已不可用；必要测试配方仍在源码。

清理前核对精确路径/无跟踪内容/无重解析点/三个profile合作停止和无实际依赖；只解除自有.tools与node_modules junction，共享目标保持。管理worktree`C:/Users/jacky/.codex/worktrees/phone-notification-center/LinkOS`已归档，archived_worktree附件、磁盘及Git登记移除均核对；共享Git源码/可恢复快照继续保留。#551仅文字收尾，移除本任务workbook活动项。日常客户端、真实手机、用户数据/密钥与其他任务保持。

## 2026-10-21 通知预览更新闪动修复

实现 9fb5b4f，基线 1c8a013。用户确认闪动位于电脑右下角小球/预览。旧代码在当前预览revision失效且同快照有新revision时，先setMode(ball)再setMode(peek)，每次更新引发两次native尺寸/位置调整；同模式也重复调整。#728在Edge夹具连续3次更新复现：ball_layout累计7次，预期仅初次1次。修复后新内容直接替换预览，同模式返回既有layout；断连/移除仍清内容并收起，8秒计时每次新预览刷新。

第一阶段#729：前端27项、tsc/Vite构建及Edge9项通过（新增连续revision更新零额外ball_layout；原纯文本/焦点、回复/关闭、旧草稿失效、窄屏深色、断连和8秒收起）。静态截图已查看。浏览器native命令由夹具记录，不代表真实Tauri/Windows桌面或手机通过；本轮无Android改动，未启动AVD、未构建完整EXE、未安装日常或发布。

限定解耦复查通过：仅floating组合层消费只读快照并管理mode/layout/timeout；Hub、协议、手机NLS及动作revision校验无变化；setMode同模式仍清定时器，showPreview重新设置8秒，unload继续清理。应用widgetkit/activitykit的稳定紧凑布局/内容就地更新与终态清理，HIG与avoid-ai-design按现有布局窄范围审查，无视觉重设计。

后续实体桌面/真实应用连续更新、多屏DPI与动画按RD-065集中验收。Vite和Edge已退出；25文件230768逻辑字节的任务构建/原始截图和报告已删除，原始证据不再可用；共享node_modules保持。
