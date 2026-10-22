# 应用内虚拟音频驱动入口（2026-10-22）

基线 main `940e0f8bff356c0f83d63316be0bdd781e09cfa1`；独立分支 `codex/audio-driver-entry`，实现 `e3518622c86645df8c1510de2b1ef235a3e93824`。用户要求首次跳过安装器推荐后，仍可在应用缺少驱动提示旁前往官网下载并重新检测；VB-CABLE仅为推荐，其他兼容虚拟驱动可自行接入。最新应用/安装器文案：“仅‘手机作为电脑麦克风’需要虚拟音频驱动；其他功能无需此驱动，可以跳过。”共享耳机原 WASAPI 不依赖此驱动。

## 实现与解耦约定

- `peripherals.ts/css` 在 helper 可用且无已识别/手选接收端时显示推荐说明、官网下载按钮及重检；多个已识别接收端仅要求高级设置选取。用户显式点击才请求打开固定官网。使用原生按钮、44px操作高度、既有语义颜色/焦点/换行，应用 ios-hig-design 和 avoid-ai-design 的组件原则，不加装饰卡片。
- `audio_driver_help.rs` 只打开固定 `https://vb-audio.com/Cable/`，独立 STA COM 线程使用 ShellExecuteW，作用域释放 COM；不收URL、不下载、安装、提权或改默认设备，失败返回含地址的短错误。Tauri与POST `/v1/peripherals/driver-website` 共用服务，HTTP严格空对象；GET `/v1/peripherals/devices`只读返回同一系统快照。[Microsoft ShellExecuteW 文档](https://learn.microsoft.com/en-us/windows/win32/api/shellapi/nf-shellapi-shellexecutew) 的 COM 要求用于本次实现。
- `media_bridge.rs` 将已识别虚拟接收端保持在 `audio`，其他已枚举输出放 `manual_audio`。UI不自动选择manual；高级设置明确“仅选择虚拟驱动接收端”，兼容性以系统实际打开48kHz/16bit/单声道结果为准，不保证任意驱动可用。
- manual_audio使用带高位的名称+当前WinMM索引摘要token；启动重新枚举核对并拒绝碰撞、索引复用/变号和未知原始编号。旧选择变化明确要求重检，不误回落另一个输出。Token仅为本机选项身份，不授予手机/会话权限；手机仍不接受此类未识别接收端。
- `peripherals.rs` 仅允许显式本地桌面选择将其他ID交给系统适配器；适配器重新检查实际端点。手机传入ID/隐式选择仍受原虚拟列表约束，其他接收端不记为手机自动偏好。无新增手机协议/权限，无共享耳机改动。Hub锁内不枚举系统设备。

## 第一阶段结果与复跑

最终 FIFO #809：Windows 宿主自动回归及隔离 EXE 通过。Node31，Rust lib10 + main184 passed / 20 ignored，TS/Vite 与 custom-protocol release EXE；驱动分类8项、退出码及实际 NSIS 宏编译/静默/已装/未知分支通过。NSIS mock 查询异常仍输出既有 `Invalid parameter(s) QUERY` 噪声，退出码20及预期 catch 通过；首次误用不支持的 `-Help` 参数仅参数解析失败，改按脚本参数运行后通过。

Edge headless 使用真实 peripherals.ts/css 组件、Tauri 命令夹具（不是在线手机）：缺失文案、无自动打开/无普通输出自动选择、显式官网调用/失败可重试、高位uint32手选、刷新保留/移除、多已装端不提示下载均通过；360×740/760×900截图已逐张查看，无横向溢出/文字截断，操作≥44px。系统深色偏好下仍为既有浅色样式，不声称实现或通过深色主题。

最终实际 EXE `--test-instance audio-driver-entry`：隔离 API 真实枚举 helper=true / 2个已识别 / 1个其他输出，高位 token 有效；任意 url body 拒绝400；空对象调用固定官网返回 accepted，ShellExecuteW 成功。浏览器页面内容与实际点击观感未检查，accepted 不等于供应商下载完成。测试进程 PID14896 与 Vite1439 已停止后释放票。首次嵌套 PowerShell 双引号导致启动命令变量被展开、未启动程序；改为单引号后正常运行，未改产品源码。

命令：从 windows 运行 `node node_modules/typescript/bin/tsc --noEmit`、`node node_modules/vite/bin/vite.js build --configLoader runner`、`npm test`；仓库根设置独立 CARGO_TARGET_DIR 后 `cargo test --release --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml` 与对应 `cargo build`。编译有既有 dead_code 警告，最终无错误。原生 helper/DLL 同源复用 #802 独立构建。Playwright 由临时 Vite configFile:false、root=windows、端口1439启动测试页；设置 PLAYWRIGHT_MODULE、LINKOS_BROWSER、LINKOS_UI_URL、LINKOS_UI_OUTPUT 后运行 `node windows/tests/audio-driver-help.check.cjs`。NSIS 用 `powershell -File scripts/test-audio-driver.ps1 -OutputDirectory <新独立目录>`。所有测试/构建先取 FIFO。

15项变更源码逐文件 SHA 清单的摘要 `a7f561b85a36aeef746f3152c60a42b3cec097d820cbdac1e8d273824fd25727`（原始字节，含当时CRLF）；实现提交保存规范化源码。限定解耦后审通过：UI 仅快照/显式命令；系统适配拥有端点/固定网址；HTTP 与 Tauri 同服务且不持 Sessions/Hub 锁做系统枚举；手选不扩大手机信任、不写自动偏好；无共享耳机/Android协议改动。供应商安装/重启、无驱动环境完整签名安装器、真实浏览器及 DPI、其他厂商驱动实际收音/格式与听感仍按唯一 RD-087 待用户集中真机测试。本轮不需要 Android 变更或 AVD 测试，未声称虚拟机或实体手机功能通过。

本轮不安装/卸载驱动、不替换日常应用、不发布/推送。依赖junction仅指向既有D盘node_modules/.tools；共享Cargo下载缓存可写元数据/锁，构建/浏览器/截图输出独占 `D:/tool/LinkOS/.builds/audio-driver-entry-20261022`。

首次#802：TS/Vite、Node31、Rust lib10/主测试集204（含ignored实体项）、release和native构建、驱动入口及照片浏览器回归、NSIS夹具通过。Vite首次从仓库根调用因既有相对input找不到index.html，改为windows目录执行后通过；无源码修复。静态审查发现手选WinMM索引热插拔复用风险，未执行实际EXE验收，按interrupted释放再补身份token。截图逐张检查，360/760宽无截断、按钮≥44px；系统深色偏好下应用沿用既有浅色主题，不声称深色主题通过。后续以最终票和候选为准。

#805同源回归/高位token/实际EXE枚举及固定官网打开通过后，发现多个已识别端时误显示缺失建议，按interrupted释放再修正隐藏条件并补测试；最终 #809 覆盖修正与最新文案、STA COM。最终实现均以 #809 为准。

集成 `45f1b18` 同步 main `c871c1afab52b5fd394b5f13b6ec7c6e18ae48d0`：主线新增通知球前端与日常部署文档，5个顶部文档冲突逐项保留双方记录，无产品源码冲突。#813重新 Node31/TS/Vite、驱动组件/通知球13项 Edge 以及包含新页面的正式 custom-protocol EXE 构建通过。Rust、protocol、安装器与API客户端相对 e351862 无差异，复用 #809 后端/真实EXE/NSIS证据；无Android变化。208项受控 windows/protocol/相关构建与API脚本按路径排序、文件 CRLF→LF 后 SHA256，再对紧凑键排序JSON作SHA256：`94ebafc9b9d7b4598a12fed69226d8be0a7af94c2d6df56b5c2b8476ac0f79a6`。资源停止后已释放票；文档相对路径及冲突标记静态核对通过。

## 合入与清理

#814 从 `c871c1afab52b5fd394b5f13b6ec7c6e18ae48d0` 将固定候选 `05fa3d21ac65d405238a547e204b1f3cb4686230` 快进本地 main，实际 HEAD/干净状态/上述208项输入摘要一致，Git结束后立即释放；未推送/发布/安装。

自有 EXE/Vite/Edge 测试均停止、无活动依赖后，精确核对归属/跟踪/重解析点并删除 `.builds/audio-driver-entry-20261022`、worktree 的 `windows/dist` 及隔离 `AppData/Local/LinkOS/TestInstances/audio-driver-entry`：4482文件、1,831,894,682逻辑字节；另一个自有 `scripts/__pycache__/desktop-api.cpython-314.pyc` 为14,206逻辑字节，共1,831,908,888逻辑字节（不是实测磁盘净释放量）。两条 `.tools`/`windows/node_modules` junction仅解除自身，共享D盘目标保持。原始日志/截图/清单/包已不可用，后续按源码与配方重建。

管理工具已归档 `C:/Users/jacky/.codex/worktrees/audio-driver-entry/LinkOS`，archived_worktree附件、磁盘目录不存在及Git worktree登记移除均核对；源码分支/可恢复Git快照保持。日常安装、原VB-CABLE、用户数据和共享工具保持。#815仅三文档收尾/静态检查，移除本任务活动登记，不扩大测试通过范围。
