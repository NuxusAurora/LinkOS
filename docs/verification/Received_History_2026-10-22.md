# 收件历史持久化

2026-10-22（America/Los_Angeles）。用户要求历史跨重启保留文件及缩略图，承接日常A5更新；基线00bbd4c，分支codex/inbox-history，已同步main9a3bd8c的紧凑聊天输入栏，保留双方内容。设计/解耦前置约定见`../plans/Received_History.md`。

## 实现范围

版本1 received-history.json独立存储已完成普通收件的元数据；原文件提交后、completed事件/ACK前，通过spawn_blocking串行原子保存，状态/会话锁不持有磁盘I/O。快照合并实时任务与历史、按device/id去重，不再被同会话下一份文件覆盖。恢复的history=true行不进入活动岛，不重放完成提示；历史不伪造传输耗时。

首次无历史存储时补录当前已配置收件文件夹直接普通文件，跳过隐藏/system/partial/重解析点/子目录；发送方无法恢复的项明确来源未记录（device为空），跨当前设备筛选展示，不伪造设备或授予网络权限。之后更改收件目录仍保留旧位置，移动/删除原文件保留记录，打开/预览失败明确返回；缩略图按原路径安全解码，不缓存像素或改原件。保留已有32MiB/25MP等图像界限。API仅三个本地读操作open/reveal/thumbnail允许空device，并精确匹配已存历史ID；其他操作仍要求可信设备ID。

最多10000条/16MiB元数据，读取有界且严格版本/字段/ID/路径校验；超限明确提示，不自动删除旧历史。损坏/无权限/重解析存储保留原文件、不自动覆盖；写失败保持已收文件及内存记录，快照detail显示错误。HTTP客户端既有1MiB响应界限保留，大规模历史可能需要未来分页；本轮未扩展分页。

## 验证与修正

#833等待期间静态复查补录未来时间边界，撤票修正；#834 Node31/TS/Vite及Edge收件/工作台22通过，Rust新增存储/两实收测试通过，但旧directory_setting_persists_before_first_session清理步骤没有删除新增历史文件而报DirectoryNotEmpty，释放failed。按实际原因补充该测试对历史存在的断言及清理；同时允许本机文件名超过网络offer名称上限（不改协议），去掉历史行虚构的0.0秒。#837因main合入紧凑输入框撤票同步；临时精确保管自己两个文档增量、同步后恢复，未覆盖其他任务。

最终#839：Node31/0、TS、Vite四入口生产构建；Rust release/custom-protocol lib10+主集191通过（20个实体/发布专用ignored）；release EXE完整构建通过（8条既有warning）。存储测试覆盖旧目录补录/去重、同ID不同设备、改目录/缺失文件、损坏不覆写、写失败原件保留、本机长名称；真实Engine同一安全会话连续两次同名PNG收件后重建Hub，恢复两个文件（含same (1).png）、正确设备/路径及160×80缩略图。

Edge原inbox-content及desktop-shell22通过；`scripts/check-inbox-history-native.mjs`对真实隔离EXE连续两次冷启动同一profile，恢复两个旧文件/稳定ID/图片缩略图，删掉TXT后第二次启动仍有记录，打开报409（预期），无完成岛重放；逐张查看两次原生WebView截图。测试目录没有helper，已有“请构建共享音频组件”toast不作为本轮业务错误或日常组件损坏；不将该验证扩展为真手机新收件、系统DPI或声音验收。所有浏览器/Vite/测试进程停止后释放。

命令：windows目录`node --test tests/*.test.mjs`、`node node_modules/typescript/bin/tsc --noEmit`、`node node_modules/vite/bin/vite.js build --configLoader runner`；独立CARGO_TARGET_DIR运行`cargo test --offline --release --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml`及对应`cargo build --bin linkos`。临时Vite configFile:false于1448；PLAYWRIGHT_MODULE/LINKOS_BROWSER/LINKOS_UI_URL/LINKOS_UI_OUTPUT独立后运行两check.cjs；真实EXE脚本参数为本worktree、独立target/release/linkos.exe与独占native输出。

173项规范化运行输入摘要`08d2772b8884245f7728045c2e13a8d04e85982f487c7a441bdfd1df566e82d7`，测试前后相同。第一阶段EXE22,831,616字节，SHA256 `7ae574f8afa40da32adabf0a8d6e063b142627188099384275c072e5361251b0`；不作为含配套资源的日常交付摘要。

## 限定解耦复查

通过：新增Store只依赖标准文件/原子写/边界常量，独立拥有版本、持久条目和错误；Hub只组合实时状态与Store，按保存路径解析动作，无UI/网络反向依赖。磁盘保存不持有Hub状态/会话锁，写失败不回滚已收原件；恢复行不发progress广播。UI只消费只读history/detail与原命令，缓存/observer生命周期沿用A5。Tauri/HTTP复用相同Hub，实例根限制仍在路径返回处执行。检查范围仅本次及直接调用链；不是全仓库零耦合结论。

## 后续

实现已于#839释放后提交cf800421323cb9be8aa44e393376dd432daf1f1b，唯一真机清单RD-088历史范围与交接已更新，准备按FIFO合入main；承接上一轮授权更新日常电脑并核对真实旧文件补录与重启。用户真实观感、后续新手机收件及OEM异常仍集中验收。不发布/推送或更新手机。
