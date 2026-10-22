# Explorer 右键发送验证

后续日常替换：2026-10-22 #785已从已验证集成主线重建并替换电脑，原数据保持，正常安装路径右键注册及新API就绪；未执行真实Explorer发送或手机收件，RD-085仍待集中，详见[替换记录](Daily_Desktop_Replace_2026-10-22.md)。下文“未安装日常”保留为开发交付时点事实。

## 当前状态

主体实现 `029bbd80de7be48c05da640e0619b96b6c7c9f14`，集成 `863e2fa8460fdf92be133ba33637526637708e1a`，起点 `7481d3f3762efb7cf1f46376c1c876efc2e085a5`，分支 `codex/shell-send`。#780最终第一阶段、#781纯文档同步核对及#782固定 `7eb0df6405dc1a26a0f34d654bda855b6f4734e4` 快进main/合并后核对均通过。未安装日常、发布或推送；真实菜单/手机/DPI/安装卸载集中RD-085。

## 已测和输入

环境为Windows11企业版10.0.26300/build26300、系统Edge和Tauri嵌入WebView，显式唯一test-instance。本轮无Android生产改动，未启动AVD或操作真实手机。

- #768：Node31、TS/Vite、Rust library10+main180通过，20项既有设备测试忽略；完整custom-protocol EXE及实际嵌入WebView/native15通过。覆盖真实Shell IDataObject/Factory多选/中文空格/COPY、严格路由/DPAPI、一次确认/固定目标、独占取消/断线停止、槽位失败、广播溢出后终态保留。
- #771：Node31/Rust190/TS/Vite/完整EXE再次通过。#775相对它仅CSS变化，158项输入逐项核对，Node/Rust证据继续适用。
- #775：Edge21全部通过，覆盖1060/320px确认框、长名省略、焦点、目标固定/断线不回退、取消/关闭/Escape、终态、开关和stale提示；TS/Vite/同源完整EXE通过。native15再次通过：冷启多选暂存、热转交复用PID/身份、离线失败无回退、取消清除。浏览器/Vite/EXE结束，实例stopped、API描述符移除后释放票。
- #775源码158项CRLF→LF摘要 `5422d1aba87420cddc1a1f13ffced97bfcbba3c4da55c1a8c600d6cbd68b1ac5`；实际EXE SHA256 `2420bbd0b17d4c6070c7f5cc76ee3cf8b6402258c0767350652d93ea2dab96d8`，编译版本0.2.11，尚不代表最新main集成版。

配方：npm test/build、cargo test --offline、cargo build --bin linkos --features tauri/custom-protocol --offline；独立target，DEV/TEST_DEBUG=0，Vite/Playwright缓存与输出独立。复跑脚本见维护指导，夹具不算手机实收。

## 失败与修正

#757只登记workbook并提交7481d3f；#766等待期间静态发现tracked预留前失败可能缺少本ID终态，主动撤票，补原连接live/有界快照及回归。#768/#771均如实failed：旧全局li>span的圆圈/grid和place-items污染文件行，计算样式定位后两次修正，#775通过。Vite首次预扫描相对input路径错误，改独立configFile=false和单夹具入口。首次纯编译配方被PowerShell5 stderr/Stop中止，调整退出判定后通过，不算测试证据。

## 解耦和界面

限定解耦复核通过：Shell只输出选择，注册只管理自己HKCU/偏好；launch只做参数和认证转交，desktop_runtime/身份前单实例保持；批次只拥有内存路径/固定目标/取消/结果，transfer仍唯一拥有可信连接/字节协议。Engine写单条tracked快照，Handle只读并释放自己token，终态不被后续任务覆盖；UI仅命令/快照，dispose解除订阅/轮询。main/commands为必要组合层，系统适配器不反向依赖UI；镜像既有广播消费保留。

实际读取HIG/components、avoid-ai-design、WidgetKit/design patterns和advanced、ActivityKit/progress patterns；确认框落实主次操作、44px触区、灰白蓝token、紧凑层级、窄窗/长名、原生progress与文字终态/stale。Apple原生API不适用。集成阶段补查窄屏设置开关flex-basis及暗色对比度，不把这些算入本次浅色确认框21项通过。

## 后续与保留

真实Explorer菜单/跨进程COM激活/实际收件/DPI/升级卸载待集中。原始证据、缓存和测试profile已清理，不能再读取原始日志/截图/EXE；复验按受控源码和配方重建。

## main集成与最终第一阶段

保留双方历史合并main `9c4dd3c1c5c3203d234ca1f3e490134a2126de10`，逐项解决9处文件冲突：API保留main全部契约并只增6条Shell路由，CLI/命令/handler合并双方入口；保留媒体save分流及其两项回归、tracked快照回归和所有独立记录。补齐窄屏开关flex-basis、深浅色名称/按钮/终态配色，并让更新提示与发送确认双向避让，不提前消费更新notice或自动安装。

#779实际Node31、Rust library10+main182=192（20设备测试忽略）、TS/Vite/完整EXE及更新确认避让回归通过；Edge26通过后人工暗色像素审查仍发现旧li>span灰色污染名称，本票如实failed。#780只改CSS和对应断言后，Edge27/深浅色截图、按钮对比度/文件名主色、42px开关、双向模态避让、原更新确认回归、TS/Vite/同源EXE/native15全部通过。#779 note和#780 command写成185/195是计数笔误，#780释放备注已明确更正为10+182=192；不能按错误数扩大通过范围。

最终159项规范化输入摘要 `4380105926245d48fd8ae43aa61de590daed63ebd163532bb259af07afa5eb16`；0.2.12实际EXE SHA256 `dad079b52a4a232b6346b33dd0a6ea3196032f23f970f859ae12d262c81a40c6`。相对#779仅CSS/断言变化，Node/Rust及Android证据未失效；Android逐字节等于已验main，复用#770，不重跑无关Android构建/设备。测试浏览器/Vite/EXE已退出、API移除后释放，再立即提交集成863e2fa。后置限定解耦复核保持通过，新增通用dialog呈现约束只在UI层，不连接更新与传输领域状态。

随后main `dfa1b23ee9a929347fa5d9cc04d2ef3a90e1a5da`相对9c4dd3c只改HANDOFF/RUNBOOK/Requirements/更新验证/workbook；合并保留新需求登记和已完成更新记录，移除被main替代的旧状态。#781核对159项运行输入/实际EXE/Android/API契约及CLI/文档链接/冲突/diff-check均通过，提交纯文档合并7eb0df6，不新增业务/设备测试。

#782在干净可用的D:/tool/LinkOS/main将dfa1b23快进到固定7eb0df6405dc1a26a0f34d654bda855b6f4734e4；实际main159项运行输入和EXE保持上述摘要，Android等于已验主线，原API契约完整并增6条Shell路由，main恰为候选且干净后立即释放。普通已安装进程仅在用户安装目录，任务EXE均已停止；无新增设备验收。

## 产物清理与收尾

已核对归属、停止状态、Git跟踪与重解析点后，删除本任务dist/gen、三个唯一测试profile和D:/tool/LinkOS/.builds/shell-send-20261021，共6069文件、2379562852逻辑字节（不等于实测磁盘净释放量）。node_modules junction只移除本任务入口，共享目标/vite包仍存在；构建、原始日志/截图、测试报告和临时配方均不再可用。管理工作区C:/Users/jacky/.codex/worktrees/shell-send/LinkOS已归档，artifact为archived_worktree，磁盘目录/Git worktree登记均已移除；分支/Git恢复快照与共享依赖保留。源码checkout回收不另报未知字节数。

#783仅六个文档/工作登记收尾，记录实际合入与清理并移除自己的活动条目；其他记录保持，无额外安装、发布、业务复测或推送。
