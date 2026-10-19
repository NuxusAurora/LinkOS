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

合入与产物清理待本轮收尾记录；按新偏好删除本任务无依赖的包、测试profile、截图/日志、构建缓存及worktree，只保留本文简短文字与源码测试配方。
