# vivo A5 收件内容与图片缩略图

2026-10-22（America/Los_Angeles）。用户授权继续A5；基线b5d9706，设计分支codex/vivo-inbox-a5，已在本任务worktree同步main c2d3f07的0.2.13版本及发布准备记录，保留双方历史。计划见`../plans/Inbox_Content_A5.md`。最终第一阶段#822通过；实体仍待用户集中验收。

## 范围

文件记录优先，原生details折叠接收设置；文件名搜索、全部/已接收筛选；内容缩略图、类型、来源/大小、文字终态及原打开/定位。现有JPEG/PNG/GIF首帧/WebP/BMP有界显示副本，其他类型仅类型标识并可系统打开。不会为PDF/Office/视频生成内容缩略图，不执行SVG或远程内容。

`transfer::Hub.thumbnail`按device/id解析完成receive任务，拒绝重解析点；复用photo_preview解码/方向修正/原件不改，最长边160px。Tauri与POST `/v1/files/thumbnail`调用同一服务，loopback/DPAPI/测试实例隔离沿用既有实现。UI可见行懒加载、两并发与60项内存缓存，轮询不重复解码，generation拒绝切换后迟到回调。

## 验证过程

#817等待时静态发现图片显示失败后类型标识丢失，撤票修复再取#818。#818 Node31、TS/Vite、Rust lib10+主集185通过/20 ignored，新增浏览器检查及原工作台Edge22通过。首次构建命令嵌套PowerShell的退出码变量被错误转义，未依赖该条件宣称通过，已单独核对Node日志31/0及TS/Vite输出；后续使用直接命令与明确退出码。

#818截图发现720px搜索标签换行、深色hover对比度不足，停止Vite/浏览器/测试后以interrupted释放。随后修正标签布局与hover，接收设置改为折叠、测试占位图换成可辨识JPEG。#821因main前进撤票；首次merge拒绝覆盖本任务未提交的workbook/技能索引，未发生覆盖。仅暂存自己的文档增量到独占缓存、还原这两文件到自身HEAD，同步main后精确恢复增量，保留最新主线文档。最终#822排队。

## 解耦复查

本次及直接调用链静态复查通过：UI→Tauri/HTTP→desktop_operations→同一Hub路径解析→photo_preview；系统解码不依赖UI，任务/持久化/信任仍由原服务拥有。无第二套传输Controller；DOM/observer/队列/缓存由呈现模块管理，重绘退役行、销毁停止调度，文件原件不重写。保留既有transfer.ts的轮询与任务呈现组合，不扩展为全库重构。功能/视觉结果单列，不以结构检查替代实测。

## 后续

实现已于#822释放后提交9cbb16c，唯一真机清单RD-088已登记；真实手机收件、系统关联、DPI及大批量滚动集中验收。未安装日常、未发布或推送本轮功能。

## 最终第一阶段 #822

Node31/0、TS、Vite生产构建；Rust release/custom-protocol lib10+主集185通过（20个实体/发布专用ignored），release EXE完整构建通过，既有unused/dead_code警告未改。Edge新增收件检查及原工作台22项通过，逐张查看360/720/1440与深色截图：收件行/按钮可见、图像保持比例、标签不换行、深色hover对比正常，折叠设置可用。实际仅Windows浏览器夹具和本地有界解码，不启动Android AVD，不视为手机实收或native WebView/DPI通过。

命令：windows目录`node --test tests/*.test.mjs`、`node node_modules/typescript/bin/tsc --noEmit`、`node node_modules/vite/bin/vite.js build --configLoader runner`；设置独立CARGO_TARGET_DIR后`cargo test --release --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml`及对应`cargo build`。Vite configFile:false于127.0.0.1:1447；PLAYWRIGHT_MODULE使用当前runtime的playwright、LINKOS_BROWSER为系统Edge，LINKOS_UI_URL与LINKOS_UI_OUTPUT独立，运行两check.cjs。所有进程/Vite已退出后释放#822。

171项运行输入规范化摘要`0dce5331e28aa2a66022c7305851eaaf7976442047146f77b280ab8a780f30bb`，测试前后均一致；EXE SHA256 `58625161a1022aa2a605ba54e52c451831d629bcdd388eed4f9d89aaee139a58`，22,730,240字节。原始证据/构建仅在任务缓存，收尾按规则删除，届时仅本文文字保留。

后续同步main af0f1d2仅七份发布/交接文档，运行输入未变化时复用#822，最终集成核对另记。

#824同步复核通过：main af0f1d2仅七文档，171项运行输入与#822完全一致，复用原阶段证据，无新运行/设备进程。RD-088仍待集中。

## 合入与收尾

#825将main af0f1d24d978812e6f86fc5d154d49b357a507a7快进到固定dc0fa5e8f1003d639175b0d46d1b579f93762f86，main干净且171项运行输入与#822一致后立即释放。仅本地合入，未推送/发布/替换日常。

缓存删除命令被执行环境自动安全审查拒绝，仅返回`blocked by policy`，未提供更具体原因，未绕过重试。独占缓存`D:/tool/LinkOS/.builds/vivo-inbox-a5-20261022`仍保留4264文件、1,887,410,441逻辑字节（包含原始截图/日志/EXE/target），待后续获准清理；不宣称已释放这些空间。Codex管理归档成功，附件为archived_worktree，任务checkout磁盘路径与Git worktree登记均移除，里面的dist/自身依赖junction随归档移除，主目录共享依赖仍在。原始证据仅暂留上述缓存，后续删除时需更新可用性。本轮#826仅三份收尾文档，不改变运行输入。
