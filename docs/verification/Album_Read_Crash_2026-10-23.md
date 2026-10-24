# 点击读取相册导致电脑退出

实现 `0b47e469dd7b002e1c9fe48e3cec295e2d4f5b82`，基线 `3c7deac`，独立分支 `codex/album-read-crash`。用户确认入口是电脑“读取相册”。

## 原因与修复

旧普通0.2.18的Windows事件多次报告同地址 `0xc0000409`。正常桌面上下文的隔离EXE通过真实Tauri `album_scan` IPC重现，日志定位 `album_backup.rs:77`：`there is no reactor running`，随后UI回调不可展开panic导致abort，退出码3221226505。

Hub的scan/begin/start/cleanup四个启动改用 `tauri::async_runtime::spawn`，不再要求调用线程已有Tokio上下文。Hub仍唯一持有状态、文件、取消及清理token，协议、系统确认、默认保留及副本/源校验不变。没有UI或手机源码变化。

## 第一阶段与更正

- #997等待时修正新native脚本map参数错误，先撤票，未执行测试。
- #998相册Rust **9**项（含普通线程读取/所选备份/独立确认清理/旧全量入口）、本机API **5**项、Node **36**项、TS/Vite通过。优化release/custom-protocol成功，10个既有warning。全票记failed：原生脚本将取消提示误限定为“已停止”，现有逻辑也会返回“已取消”，line40超时；进程停止并释放后修正断言。
- 首次直接从打包宿主启动进程读到重定向AppData中的旧副本/旧界面；随后通过现有 `scripts/lib/desktop_runtime.py::launch` 在正常桌面启动Node及隔离EXE，才取得真实旧版崩溃证据。重定向副本不算日常安装。
- #1001最终隔离EXE内嵌WebView **3**组通过：同步IPC读取返回批次；离线15秒就绪失败显示错误但进程不退出；重试/取消正常，完成和清理均0。明确离线，不伪造在线手机。仅native断言改变，Rust/生产前端未变，复用#998有效子项。
- 原packager核对正式0.2.18/code21 APK包名、min31及原证书；完整39,279,259字节/SHA `cea0c9d141e26214514d9f25bf8988149f81096c38ef6c043f3b6d50a61dca6f`，未安装手机。唯一Tauri包类型标记UNK→NSS保持原NSIS更新方式。

最终EXE **72,556,032字节**，SHA256 `14441284f2e78ceeb9dff6635d5413285f831cc5eba64a5ee56fdbc80b9b7c9f`；相册源码规范化LF摘要 `0df2c5c97712741d9a301a60deec322e4357361674b837f694b1f12a182a2c43`。

## 本地修复安装

#1001原生检查通过后替换普通 `C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`，仍为0.2.18本地修复版；旧正式EXE SHA55e68090。实际业务PID **41896**，物理路径、完整候选SHA及正确 `GET /v1/status` 核对通过，原1绑定/1手机自动重连，相册cleaned=0。未调用用户相册读取/清理，不把重连当成完整备份通过。

安装辅助第一次因不存在的transfer-settings.json在替换前停止；核对源码后使用系统Documents下默认收件目录。随后完成替换，但就绪检查误用不存在的 `/v1/state` 而报失败；没有重复安装，通过正确 `/v1/status` 和单独只读检查确认运行。原8份持久文件中**7份逐字节相同**，trusted_devices.json唯一变化为 `/devices/0/last_seen`，身份、公钥、权限、名称和绑定保持。辅助结果初写“8份逐字节保持”过宽，以此处7份加信任记录仅时间变化为准。

原收件历史87条的全部路径与大小和安装前备份记录一致，实际收件87文件均在；未完成逐文件安装前后SHA对照，不声称该项通过。安装仅替换EXE，其他helper/DLL及用户相册/F:/111备份没有写入操作。

## 解耦与未测

本次及直接调用链复核通过：运行时派发属于应用基础设施，Hub不依赖窗口、DOM或前端状态，UI/API复用同一Hub；四个入口由无运行时线程回归覆盖，后台终态、取消和一次性确认仍按原路径。未增加第二份状态或新协议/权限。没有视觉改版，不把native行为检查作为视觉验收。

第一阶段通过。完整用户相册读取、日期选择/暂停、长视频、系统删除授权继续[RD-090](Real_Device_Pending.md)待用户集中真机测试。仅本地修复，不发布服务器、不改版本、不推送。main有他人workbook未提交时保留分支，不覆盖或提交他人登记。

## 收尾

#1004申请将固定c5baf1d快进main；等待时复核main仍有phone-headphones-first及connection-inline的workbook未提交登记，因此撤回，没有执行合入。实现与交接已本地提交，保留 `codex/album-read-crash` 和源码worktree，待main干净、包含最新主线且按规则复核/取号后合入；不归档未合入的工作区，不覆盖他人登记。本任务的main/worktree活动登记已移除。

已在正常桌面及重定向上下文核对并删除本轮7个album-runtime/album-diagnose测试profile，共1162文件、60,122,951逻辑字节。随后核对精确绝对路径、Git未跟踪、无运行依赖/重解析点，删除 `D:/tool/LinkOS/.builds/album-read-crash-20261023`（含构建、APK/EXE、私有备份、日志及原始资料）、本worktree的windows/dist、windows/src-tauri/gen、scripts/lib/__pycache__；五个目标加依赖junction均已核实不存在。共享node_modules目标保持。删除脚本同缓存一起移除，最终汇总输出未返回，故不声称上述其余目录的精确字节或物理净释放量。原始证据/候选包不再可用，后续按源码重建。

普通实际安装、原手机与87收件/F:/111用户备份不在清理范围；没有源码推送或服务器发布。

## 2026-10-24 · 同步main后合入续接

用户要求等待其他任务完成后合入。复核main `980204d44dbb2ed2660e9ee28b258cb03e96c5fe`已干净、FIFO空闲且无源目录构建/运行占用；新增内容仅为Android连接行及其记录。按规则在原分支执行 `merge --no-commit --no-ff main`，逐项保留HANDOFF/RUNBOOK顶端的相册修复与连接行两份摘要，其余自动合并后检查。集成提交 **3647a81a2d9cd9a10cc824c1c0d69dec6f035fe3** 保留双方历史。

候选Windows、scripts、protocol三个Git树与已验7b38515分别精确相同：`f95a73bd832d47b2956302441e9e0079cd5a852b`、`1764c16d0db1f93d5b602e130d5fd20098ec92e0`、`aaa686794add4baaba86c58d1e93480c67dce4af`；Android树 `daa2ae4afd37cc23027a361b944518f7d14f6f76`与已验main980204d/#1006精确相同。因此复用#998/#1001有效构建/Rust证据及原Android布局证据，不做重复完整构建或手机安装。

#1009正常桌面隔离EXE原生IPC读取/离线失败/重试/取消三组通过，实际EXE完整SHA仍14441284，测试进程已合作退出；Node32通过但两个测试文件因上轮已清理的node_modules入口缺typescript而失败，整票failed。关闭票后恢复既有共享依赖junction，不安装新依赖、不改锁文件或源码，#1010 **Node36全部通过**，四个运行输入树在测试期间保持一致。相册Hub职责与运行时边界复核通过；Android上游内容保持，没有引入跨功能引用或第二份状态。第一阶段范围通过，实际用户相册/RD-090待测状态不变。

#1011已将main从980204d精确快进到固定 **b257a026c9bb9ce8043582065724dc9285b9affd**；合后HEAD、干净状态、包含原修复0b47e46及新main、四个运行输入树一致均核对通过，Git操作结束后立即释放票。后续仅文字收尾，不重复业务测试、发布、推送或替换日常EXE。

本轮正常桌面测试profile `album-runtime-46d70b71` 已按精确路径、进程结束和无重解析点核对后删除，173文件/8,129,823逻辑字节；独占缓存 `D:/tool/LinkOS/.builds/album-read-crash-merge-20261024` 的9文件/5,380逻辑字节也已核对无Git跟踪/重解析点后删除。合计182文件/8,135,203逻辑字节，目录均实际不存在，原始记录不可用；共享依赖junction已解除且共享目标保持，未测量物理净释放量。源码工作区已干净且main包含本轮提交，调用管理归档返回 `The task's primary checkout cannot be removed.`；未绕过保护，保留本聊天源码worktree与分支，其余本轮产物已清理。
