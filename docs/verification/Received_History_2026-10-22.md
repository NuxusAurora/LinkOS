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

实现已于#839释放后提交cf800421323cb9be8aa44e393376dd432daf1f1b，唯一真机清单RD-088历史范围与交接已更新，已按下述票据合入main并更新日常电脑、核对真实旧文件补录与重启。用户真实观感、后续新手机收件及OEM异常仍集中验收。不发布/推送或更新手机。

## 集成与日常更新

#842取得合入资格发现main已前进至c66af17，未改main，以not-run释放。设计分支同步仅五份安装收尾文档；HANDOFF/RUNBOOK逐段保留本轮实现与前轮日常记录。#844逐项确认173运行输入与#839一致，复用原阶段证据，集成提交87facde6cb0add94946cc19fd4af7c21b32ce33b。#846将main c66af17197a1c2a93958e787b7591b515391c179快进固定87facde，并核main干净/173输入一致后释放。

#848仅在锁外进行已授权日常更新。普通桌面上下文从原phone-update缓存读取官方0.2.13/code16 APK，与已发布SHA256 14b8521f141e2ea7f59901c02ee3c3bc0f7f81cce0518bdd3788b49cc0f9fde4一致；原package-phone-update验证包名/min31/签名后嵌入，未更新或发送手机。相同worktree/独立target重新release构建，173源码不变、仅正式配套资源环境变化。唯一Tauri类型标记UNK→NSS保持原更新通路。实际交付/安装EXE71,512,064字节，SHA256 d88881c14ab3b3415968152f495fb1a398e7dc634786a26799932254c9c8d876，版本仍本地0.2.13，未改公开载荷。

普通桌面API核对无聊天/传输/投屏/采集/更新忙碌，先建立当前用户/SYSTEM私有ACL备份目录，再按进程句柄验证精确安装路径/PID并停止原49340。备份48个持久文件、29个收件及旧EXE逐项SHA一致后，仅原子替换主EXE并正常启动；WebView及原安装组件原位保留，不改系统驱动/摄像头注册。

实际正常第一PID18792，首次补录29条历史；再次停止并冷启后PID51636，物理路径C:/Users/jacky/AppData/Local/LinkOS/linkos.exe、实际SHA与候选一致。29条记录的device/id保持，received-history.json SHA256 da809456d27f9879fa7688f6fdcd19bde19a5ceacae2c2ebb16e0ed86f6558e9跨重启不变；从真实旧图片请求160×120 JPEG副本，原图SHA不变，第二次启动后同一条目再请求成功。原29文件153,223,842字节路径/大小/SHA、48持久文件和4个安装组件/卸载器保持，trusted_devices仅last_seen正常变化、去除该字段后对象相同，原身份/1绑定/权限及自动更新enabled保持。第二次启动立即读状态时手机暂未连，随后API确认原1台手机已连接，非新配对。未宣称用户已视觉认可或覆盖新的真实手机连续收件/OEM/DPI全部矩阵；RD-088只追加这些实际Windows子范围通过，余项仍待集中。

本轮应用ActivityKit的终态/实时活动生命周期原则：恢复的历史只进入内容列表，不重新创建传输活动，两个真实EXE冷启动确认活动岛隐藏；Apple API不适用于Tauri。HIG/widgetkit/avoid-ai-design沿用A5内容优先、紧凑列表/焦点与既有样式，不新增装饰或长引导。

## 清理

#848释放后仅正常日常程序继续运行，构建/测试/浏览器/维护helper均已结束。核对精确归属、无活动依赖/重解析点和Git跟踪后清理：独占缓存4303文件2,703,963,566字节、worktree dist17文件191,622字节、gen4文件309,822字节、已停止history-0124f407-0d6 profile196文件9,056,036字节，以及#834失败测试遗留linkos-settings-39984的1个空历史文件26字节，合计4521文件2,713,521,072逻辑字节，五目标均确认不存在。首次将D盘缓存交给C盘worktree做Git检查报outside repository，随后改用main检查缓存、worktree检查自身输出，确认无跟踪删除。唯一node_modules junction先解除，主目录共享依赖保持；不报告磁盘净释放量。

Codex管理归档成功，附件为archived_worktree，任务checkout磁盘路径与Git worktree登记均移除；源码/测试/恢复快照保留。原始截图/日志/临时备份/EXE/target/配套APK副本已删除，不再可用，本文留简短证据。旧vivo-inbox-a5缓存不属于本轮，沿用其既有待清理记录，未绕过旧策略拒绝。实际日常程序、received-history.json、原用户文件与身份保持，不发布/推送。#852仅维护交接及清理文字，运行输入不变。
