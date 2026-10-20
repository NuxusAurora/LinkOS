# 投屏交互开发记录（第一阶段通过，实体待集中）

用户已明确接受免Root方案与拖放边界；设计见../plans/Interactive_Mirroring.md。原开发工作区C:/Users/jacky/.codex/worktrees/interactive-mirroring/LinkOS已归档，分支codex/interactive-mirroring，基线34186fc17d48f302e6202a2bb4878e0cb2b9bfbf。核心d88fe857及集成c0050bf已提交，#657/#662/#663适用第一阶段通过，#664/#665已本地合入并复核；未安装/发布，实体与平台差异见末节。

## 能力验证

- #631：core123/双APK通过；API36 AOSP x86_64、官方LinkOS_API36/emulator-5580，真实系统确认后单MediaProjection同时创建AudioRecord和VirtualDisplay/ImageReader，MONOTONIC音/图时间戳及系统撤权/释放仪器1通过。仅说明公共接口组合可用，未测实际媒体内容/同步听感。Rust向量include路径错误与输入夹具target36读取受限导致整票failed。
- #632：修正为../../../protocol路径，Rust9通过，含Kotlin/Rust共用36向量和真实Shell IDataObject/CF_HDROP中文路径、原文件四字节保持检查；不代表Explorer实际拖放。core123与双APK通过。输入已可提交中文/ZWJ emoji/字母，但连续手势move被拒，failed。
- #633：IME编辑器失焦与指针资源分离后，仍出现down1/move0/up0/cancellation1。AOSP MotionEventInjector明确对空续接events.isEmpty返回false；根因为静止续接无MOVE/UP。该轮双APK通过、输入未通过，failed。
- #634：静止时保留原continuation stroke，等待位移或抬起后再发送；实际API36仪器OK1，中文/emoji/英文、IME能力、静止180ms后一次完整down/move/up及失效命令拒绝通过。双APK构建通过；相关未变core/Rust/单projection证据复用。仅输入适用能力子范围通过，完整功能第一阶段仍待测。

每票均先冻结候选、结束后关闭仪器/编译/AVD/watchdog再释放。每次恢复原AVD17私有文件并逐项SHA核对；IME/无障碍设置由测试finally恢复；未操作真手机、日常电脑及其身份。私有回滚包/构建/原始日志在任务独占D:/tool/LinkOS/.builds/interactive-mirroring-20261020，任务进行中需要复用，最终无依赖后删除。

已核对关键输入适配SHA da4ead95d905e16bc02f9ba5b25e35ae2c5a0e28e86380aadfde7f81172eab61、IME efa22cced6ee2d9aa8b8d5b65278385222e938c4aaeed44ea30501f953476300、PlaybackRecorder adcc94a8e3be08792b76f0df776aa6d947025d78df59aee5a118f224fc20da69；后续修改须按受影响范围复验，不自动延用本轮结果。

## 历史集成开发与中间回归（当时未完整通过）

已在独立分支接入协商/代际/编辑器标识、持续手势与组合输入、单projection借用录音、签名独立音频连接、默认输出播放与时间线、文件批次/IME内容/显式手机分享/原生文件架、同业务本机API。批次取消通知手机，迟到回执绑定原批次；公开收件保留、临时只读内容限制64MiB/件和256MiB/20件。新增源码、契约与适配仍未提交实现。

- #642/#645/#647等待票在修正导出分享显式操作、既有TLS测试组合根、IME标识衔接时撤回，未启动测试。
- #648：core125、前端27、TS通过；Rust147通过/1新增夹具失败/18忽略。夹具提前丢弃视频控制接收端导致recover请求失败，已修正；补齐取消/迟到回执隔离后重新取号。无AVD或EXE启动。
- #652：Rust库10/主程序149通过、18忽略，core126、TS/Vite四入口、双APK与原生媒体组件构建通过；lint因MirrorImeService缺父类调用失败。独立官方API31 rev5 AOSP x86_64/emulator-5584，同projection真实系统确认与MONOTONIC/撤权/释放仪器OK1；输入仪器中文与IME内容已到达，但外部只读检查错误使用UiAutomation不支持的管道，整项失败，连续手势未在此新夹具执行。
- #652 API36官方AVD与隔离EXE真实TLS、系统确认、原生WebView指针/中文/ZWJ emoji、跨测试APK UID的commitContent原始68字节读取与写入拒绝到达；公开文件回传在20秒超时，整轮未通过。定位为Windows tracked send完成分支未清取消令牌，旧SendHandle释放后误取消随后的接收；统一完成清理并补零字节真实双向传输回归。Host脚本退出判定遗漏signalCode，原EXE实际已退出但finally误报超时，已修正为保留原错误并独立清理reverse。

#652结束已关闭仪器、专用AVD及watchdog和自有EXE/媒体子进程、移除本次reverse，恢复API36原17私有文件（回滚tar706560字节，SHA256 8d2cfe3dee776ffe6709a987aad953021967fd7230ac766b52945564b6008976）并逐项SHA及原IME/无障碍/录音/通知权限核对。日常电脑PID11624未替换或停止。原始回滚/构建/临时profile仍为活动任务依赖，最终无依赖后删除。

## #657 第一阶段

冻结运行输入440项（排除导入产生的pycache），聚合SHA256 f13a1dbf1e98ae4b92dc9ff631fef0445abd28985a90a71f2923134b04da03b8；验证后摘要一致。Rust库10/主程序150通过、18保留忽略，core126、前端及脚本33、本机API客户端3、TS/Vite、双APK/lint和嵌入前端EXE通过。EXE SHA256 29f995d8106f81c2d19c04b27e12af34047b357e0f2d1090178eba8571662aa6，原生媒体组件复用#652相同源码构建。

API31 rev5 AOSP x86_64/emulator-5584与API36官方AVD/emulator-5580，输入/IME/中文与ZWJ emoji、真实持续拖动、失效拒绝、MIME、shell UID只读URI与同UID写入拒绝仪器各OK1；真实跨测试APK UID的68字节MIME读取和写拒绝另外在完整桥接验证。API31单projection证据复用未变#652Recorder。API36隔离EXE真实系统确认、签名TLS与WebCodecs、PC指针/输入、双向原文件SHA、显式手机发送、默认输出非零PCM、音量/静音、旋转、PC停止/清画面/重启/锁屏整流程20秒与600秒各OK1。普通日常进程与真手机未操作。

600秒阶段17604次实际绘制，平均29.326帧/秒，最大待解码4、恢复0、错误0；本地接收至解码/绘制样本尾部P95 22.3ms，仅此段计时，不能当端到端。声音通道15224帧进入播放队列、15221非零、13丢弃、最大软件时钟偏差146378us；不是声学同步/听感通过，也不据此宣称物理P95≤100ms。预热后的PC私有内存约498.2→514.5→513.8MB，Android PSS99623→99989→100550KiB，进程12，句柄4556→4731→4699；未见持续无界增长。额外将真实系统设置页静止，约2秒12次无持触的move命令均由当前画面接纳，之后恢复实际运动画面，非模拟在线设备。

已查看实际竖屏、横屏和操作菜单截图：主停止可达、菜单/文件名/音量完整，信息来自真实快照；运行时353×784逻辑视口无横向溢出。两阶段均为测试专用应用和独立profile；所有原始证据为活动任务临时依赖。

#657已清理仪器、EXE/媒体子进程、AVD/watchdog和自有reverse，删除闲置的第一次短测profile183文件/10009674逻辑字节以复用同名测试实例；恢复当时AVD原17私有文件（tar104960字节，SHA256 81b72bd5b609b1ba0bb75463942408ca0ef8ff8b9e3a389fdeb0b34e2eb819b4）并逐项SHA及原权限/设置核对，任务只读内容缓存已清。此前#652备份不替代本轮较新的原状态。

当时后续（已按下文完成）：保存已验实现，登记唯一真机清单，核对最新main及最终交互反馈/菜单边界，复验后合入。真正Explorer交互、实体端到端性能、第三方App矩阵和听感仍未验证；功能维护、HANDOFF/RUNBOOK最终覆盖及解耦后置结论在最终集成收尾同步。

## main媒体剪贴板集成与#662

先将仅文档撤回main593bd7b合并为71cc915，核心运行源码沿用#657；随后保留main0a89404的双向媒体剪贴板，逐项解决content协商、用途/租约与tracked发送的冲突，保留两类输入、独立签名能力、所有终态Engine.clear及双方回归，未恢复文档照片集成。最终桌面修订仅遮挡拒绝拖入、有效帧检查和实际交付结果/短错误保留。

#662冻结449项SHA256 fa3f5995ecdcb33e078807ba81bd043916e4eb1b608d1a2e1217f5fbaea34ee1，测试后相同；Rust库10/主157（18忽略）、core130、Node33、API客户端3、启动器5、TS/Vite、双APK/lint/嵌入前端EXE通过。EXE 2a76af80b4e31791129dcf4b98b66516e4c98c77dc9e7136ecf45d1686c9a5e5；APK 3e4a12dc76f4ed384ab806aaad9d78e8d2384cc678600a6e2e1196f0ce12eef7；仪器ab2eeb1560ea9ed4299d0b638b51e7d0692ef4c637a4db8f5525b5b83f8d979d。

API36实际EXE完整20秒镜像流程OK1，双向SHA/跨UID内容、非零默认输出、旋转/PC停止/重启/锁屏通过；最终批次准确为“内容已插入，尚未发送”，实际WebView菜单/工具栏elementFromPoint均非画布。已查看真实菜单截图，44px目标/文件名/音量/交付短状态完整；原生Explorer/真正OS拖入仍未测。合并未改API31输入/Recorder和音频/编码算法，保留#657对应源版本的API31与600秒限定证据，不声称本合并版本重跑600秒或实体。

同票媒体剪贴板实际TLS图片已到Android，但独立UID粘贴页ActivityNotFound而失败：opt-in videoStream manifest替换默认androidTest清单，漏掉新ClipboardPasteActivity。整票如实failed；释放后只补测试清单的原剪贴板两页与通知声明，产品源码不变，再领票复验媒体及镜像场景兼容。

#662仪器、EXE34908/媒体子进程、AVD25988/watchdog与自有reverse均清理，宿主剪贴板由原宿主finally恢复。恢复当时AVD17私有文件，tar104960字节SHA256 4178794a180ee831da36ce93e5554d6a530f58b6b16dbc08e85d01590ef17b8b，逐文件SHA/原IME/无障碍/录音及通知权限核对；普通日常PID11624保持。原始文件待活动任务依赖解除后统一删除。

## #663最终集成与限定解耦审查

实现集成c0050bf79749753a0aa5626673fc34af5f6e72f6。仅补测试manifest后，449项聚合SHA256 2debad2c9994e6e5c07165179b71e6694e00ddf8c837168d3abca7e979df9f7d，测试前后一致；EXE/APK与#662逐字节相同，新仪器APK SHA256 81a8edb591f866adc3d70e87ee873cb65f0ca5dfc7970ccaf170973b0497eab0。#663重建仪器/lint通过，复用#662相同产品源码的Rust10+157/core130/Node33/API3/启动器5/TS/Vite/双端构建；完整实际媒体剪贴板PNG/MP4双向、原生DIB及文件hash、独立UID粘贴、三保存位置、损坏拒绝/关闭保护OK1，完整镜像20秒再OK1，批次真实结果和菜单遮挡检查均通过。

已恢复本票AVD17文件及系统设置/权限，tar87552字节SHA256 25b2c8373b2e4de09f411af4596b3d29b8ee7e674cf5e9a0b61998b95faf393b；逐文件SHA一致。媒体宿主finally恢复原宿主剪贴板，所有仪器/测试EXE/媒体子进程/AVD40064/watchdog及自有reverse退出，日常PID11624保持。#663已passed释放；#662失败只因缺测试页，不能隐去该历史。

限定解耦后置复核（主代理逐项源码审查，与测试分别）：纯MirrorController/协议不依赖Android UI；Rust Hub不依赖Tauri，平台输入、Provider、音频sink和Shell拖放由组合根注入。MediaProjection唯一归视频服务、Recorder只借用并关AudioRecord；声音建桥在全局认证锁外，文件/COM慢操作不持Sessions锁。ID/父绑定/几何/编辑器代际及batch在命令、迟到回执、取消和销毁重复核验；公开收件不随取消删除，临时Provider按只读/预算/期限管理。合并保留content媒体用途/租约与镜像tracked取消令牌，所有完成/失败统一清理；两类实际TLS流程均复验。没有扩大到其他模块重构，未发现本轮直接调用链的未解决依赖问题；这不是独立外部安全审计。

随后同步main3d146c266e3e109f468272194f099a95bed6cec8，仅媒体任务收尾四文档，无产品输入变化；449项摘要仍与#663一致，原文档照片功能撤回、RD-073及媒体RD-079均保留。实体/实际Explorer拖入拖出、常用App/Windows IME、高DPI/OEM网络/真实音视频听感和外部校准指标仍待RD-074–078；媒体交集RD-079追加本次版本证据而不改为实体通过。

界面实际应用ios-hig-design/avoid-ai-design/widgetkit/activitykit的适用原则：画面优先和单层短菜单、44px触区、窄窗限高/焦点、动态状态来自只读快照、失焦/代际变化释放，减少动效与终态清画面。#657/#662原生横竖/菜单实际查看，物理读屏/输入法/动效及听感仍待集中。未修改日常安装或发布、未推送。

## 本地main合入与清理

#664取得独立main合入资格后，将3d146c266e3e109f468272194f099a95bed6cec8以ff-only快进到固定候选c6a5cdea172de7ea245bda85109816f61208bcdb。合并后原始文件字节摘要7d1f6a03456f7b4d14e53e322db8273d02f9a55420f5965413441ba258caa7d7与被测工作区2debad2c不同，检查失败，票如实failed释放，没有回退/覆盖main。逐项核对449输入发现仅31文件LF/CRLF，规范化后全部相同，两checkout的Git树a4f9a645f6687564c34f4900ea3a73dd7cf021cb完全相同；#665重新取得资格，确认main恰为候选且干净、已验工作区原始摘要不变、协议JSON/新指导链接/唯一RD及撤回状态核对通过，passed立即释放。没有以换行差异冒充产品变更或重跑完整测试。

资格释放后核对无活动依赖、Git跟踪文件或重解析子项，删除D:/tool/LinkOS/.builds/interactive-mirroring-20261020的包/中间件/独立API31下载与AVD/回滚备份/日志截图/XML及临时脚本；原worktree内android/.gradle、app/build、core/build、windows/dist、src-tauri/gen、.builds、artifacts同步删除。六个独占profile（mirror-652/657/662/663及media-clip-1792493337809/1792493575781）由runtime实际EXE路径/PID退出/instance.lock无占用确认后删除。两个共享junction只移除入口，D:/tool/LinkOS/.tools与windows/node_modules保持；15个明确目标已逐项核实不存在。

清理脚本在所有删除完成后，PowerShell5对Hashtable的Measure-Object汇总失败，任务缓存文件数/总逻辑字节数未被保留下来；本轮不估算或宣称精确总释放量。另行核对余下checkout634文件/4830688逻辑字节，管理工具归档后磁盘目录不存在、Git worktree登记移除、附件已为archived_worktree；Git共享历史/可恢复快照保留。此前#657另已删除183文件/10009674逻辑字节，不与本轮未知缓存总数混算。所有历史原始证据/备份路径现均不可用，仅保留本文版本/票号/摘要/结论与未测范围；后续从源码重新构建验证。

#666仅main四文档收尾及移除本任务活动登记，不新增产品/设备通过结论，不安装日常版本、不推送或发布。实体继续唯一RD-074–078，媒体交集仍RD-079。
