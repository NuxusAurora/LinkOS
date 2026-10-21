# 功能维护指导

以下源码路径相对项目根目录。本文件记录更新约束；具体参数以协议及当前源码为准，构建命令及输出以 `RUNBOOK.md` 为准。

以下验证均遵守 AGENTS / RUNBOOK 两阶段策略：先在设计 worktree 取号执行虚拟机/模拟器及相关自动回归，通过清理后立即提交实现，再登记 `docs/verification/Real_Device_Pending.md` 并提交文档；第二阶段由用户后续集中验收清单全部未通过真机项。无真手机不阻塞第一阶段；虚拟机安装中/不可用时记录第一阶段待测，不占票。任何阶段测试前按 [测试队列技能](../../linkos-test-queue/SKILL.md) 取得资格，等待冻结代码，结束/失败清理释放；静态/构建、自动、虚拟机与真机结果分别记录。

## 发现（历史）

独立附近扫描/广播已按用户要求移除，当前自动连接和界面维护见 [自动连接指导](automatic-connection.md)。保留 `protocol/discovery-v1.json`、Windows `protocol.rs`、Android core 纯编解码/DiscoveryController 及其历史测试，没有 app 运行时入口，不重新接入发现列表或授予信任。

## 绑定与安全会话

先读 `docs/plans/Sprint_2.md`、`protocol/pairing-v1.json`。入口：Windows `windows/src-tauri/src/{session_protocol,identity,trust,session,main}.rs`；Android core `PairingProtocol.kt`、`PairingController.kt`；系统适配 `android/app/src/main/java/dev/linkos/app/pairing/{PhoneKey,TrustDatabase,PairingClient,PairingViewModel}.kt`；共享测试 `android/core/src/test/kotlin/dev/linkos/core/PairingProtocolTest.kt`。

详细更新步骤见 [绑定专项指导](pairing.md)，按协议、身份、持久化、Windows 会话、Android 状态机、TLS 适配、UI 和设备测试工具分别维护。UI 已接入；实际测试结果见 `docs/verification/Sprint_2_2026-09-28.md`，不得引用 Sprint 1 证据证明配对成功。

- 协议拥有字段、签名转录、指纹和严格校验；固定公钥身份与证书校验均不可跳过。WSS / TLS 1.3 套件、地址格式和超时限制以契约为准。
- Windows Identity 管 DPAPI 私钥和证书；TrustStore 管公开信任记录；SessionService 管 listener、短时一次性二维码、连接和撤销。Android Keystore 管私钥、Room 管公开电脑身份，Controller 组合可替换存储/身份/传输，UI 读取只读 StateFlow。
- 二维码过期、重新生成、停止和消费后失效；令牌消费及持久化并发边界必须审查。令牌和认证消息不能进入日志或文档证据。
- 重连验证已保存身份与新挑战；密钥丢失、损坏信任数据和写入失败须明确失败，不能静默重建身份或清空信任。存储 schema 改动明确迁移及失败行为，禁止破坏式重建已有信任。
- 撤销立即关闭相关连接；离线本地删除提示另一端仍需移除。手机灵动岛默认开启，前台退出仅在 ChatService 实际运行时保留，否则按原生命周期断开；取消后旧任务不得写回在线状态。限制连接数、消息大小、认证/空闲超时；可信文件默认自动接收，可关闭回到逐次确认，不顺带授权后续能力。

检查 `scripts/generate-pairing-vectors.mjs` 后才决定是否重新生成向量：它生成随机公开测试材料并写契约，不是只读验证命令。变更契约时同步 Rust/Kotlin 向量测试。执行两端 check 并按 Sprint 2 验收检查错误指纹、TLS 1.2、过期/复用令牌、重放、未知设备、存储失败、重启恢复、撤销及退后台。完整交付还需真机扫码、重连和界面验证；缺少结果时保留开发中标记。

## 界面

2026-09-28 两端主导航合并为“聊天 / 连接”：统一消息/附件、收件记录和连接/发现入口。组合入口及更新/验证约束见 [两个模块指导](modules.md)；独立互传页面已移除，Android 公用进度/接收组件迁至 `ui/TransferComponents.kt`。不要恢复第二个发送设备状态或旧四导航。

入口：`windows/src/{main.ts,pairing.ts,chat.ts,transfer.ts,presentation.mjs,style.css,transfer.css,modules.css}`、`android/app/src/main/java/dev/linkos/app/ui/{PairingScreen,ChatScreen,TransferComponents}.kt`、`MainActivity.kt` 及对应 ViewModel。设计技能入口由 AGENTS 指定，修改 UI 时读取适用技能；实现保持 Compose / Tauri。聊天附件、全局进度及接收确认详见 [文件指导](files.md)。

修改卡片、层级、间距和交互时同时检查窄窗口、长中英文名称、字体缩放、加载/禁用/错误/空列表/历史结果。实时计时由业务 Controller/服务拥有；显示不能把发现包装成认证连接。新增绑定 UI 须显式调用前台生命周期清理，过期二维码清除，不把令牌作为文本显示。网页预览无原生 BLE 桥，不能冒充在线设备。

执行呈现测试、TypeScript/Vite 或 Android 构建/lint；外观改变在实际 Tauri / Compose 中目视检查并记录。静态和编译检查不证明视觉质量。

## 开发工具

2026-10-20正常桌面上下文、AppData重定向排查、正式EXE/数据物理路径、`standalone-process.py`维护启动及API默认目录处理见[桌面运行时指导](desktop-runtime.md)。从Codex直接读版本/SHA可能读到包LocalCache副本，不能据此证明日常安装正确；不复制生产私钥到仓库，不自动合并不同历史公钥。

2026-10-11 后续按用户选择仅部署已验证投屏版电脑 EXE，手机安装取消：[替换证据](../../../../docs/verification/Screen_Deploy_2026-10-11.md)。复用第一阶段准确产物时先比对来源及完整相邻三文件摘要；只停止路径/创建时间核对过的旧实例，成功备份后复制改变文件，从正常用户 TEMP 启动，核对响应及生产身份/绑定原字节。保留旧三文件用于失败恢复，不以当前版本号0.1.0代替哈希；部署/启动不改变真机功能验收状态。

2026-10-11既有源码EXE/APK构建、USB安装及实际启动核对见[交付记录](../../../../docs/verification/Build_Install_2026-10-11.md)。固定EXE被构建途中重新启动的旧实例占用时保留日志、核对旧文件哈希并如实释放失败票，再排队按原入口重试；不在活动票中修改工具源码。独立TEMP构建后，自动启动的普通客户端/WebView也可能继承该目录并锁住临时文件；清理前核对本次进程归属，从正常环境重启，限定删除绝对目标并验证目录不存在。缓存删除的非终止错误不能按成功退出码忽略，其他应用/WebView不受此流程清理。构建/安装不改变唯一真机清单的功能验收状态。

2026-10-01：`scripts/dev.ps1 windows-build` 默认通过Git common-dir使用主工作区 `.builds/phone-peripherals/cargo-target`，覆盖已有release三份程序并启动。构建层拥有精确路径停机、临时备份、失败恢复与启动生命周期，不读取业务状态、不改用户数据；显式target+BuildOnly保留隔离测试，运行中的测试目标拒绝覆盖。共享产物/进程操作先取号。更新时验证默认路径、退出码、恢复旧文件、构建及真实启动；Windows PowerShell5正常stderr不能作为编译失败。命令见RUNBOOK，证据见 `docs/verification/Desktop_Replace_2026-10-01.md`。

实体工作区现为 `D:/tool/LinkOS`，便携工具、ignored 产物及保留的集成 worktree 已一起迁入，旧路径以映射兼容。目录迁移、共享工具 junction、Git common-dir/FIFO、闲置工作区保存与清理见 [工作区迁移指导](workspace-relocation.md)，当前路径/命令见 RUNBOOK，证据见 `docs/verification/Project_Relocation_2026-09-29.md`。含 junction 的目录采用原生目录重命名或保留链接的复制，避免递归 Move-Item 遍历共享目标。

Android 官方模拟器配置与启动/安装/仪器测试入口见 `RUNBOOK.md` 的“Android 官方模拟器”。本机专用 AVD 使用 `LinkOS_API36` / `emulator-5580`，与真实手机并存时必须显式 `adb -s`；现有 Sprint 设备桥脚本没有序列号参数，不能在多设备环境直接运行。维护时核对稳定版模拟器、镜像来源/校验、加速可用性、AVD 配置及实际产物 SHA-256；本地 SDK、AVD、下载与截图不提交。模拟器是运行真实应用的测试环境，不向业务状态注入在线设备或信任；系统仿真蓝牙结果不得扩展为电脑真实射频互通。后续增加镜像/设备测试时同步本节、技能索引、RUNBOOK 和 HANDOFF，保留 FIFO 与真机待测边界。

入口：`scripts/dev.ps1`、`scripts/repair-adb-interface.ps1`、`scripts/generate-pairing-vectors.mjs`、`scripts/sprint2-device-test.ps1`、`scripts/sprint3-device-test.ps1`、`scripts/make-transfer-fixture.mjs`、`scripts/sample-transfer-memory.ps1`、`windows/vite.config.ts`、两端构建配置/锁文件、`windows/app-icon.svg` 和 `windows/src-tauri/icons/`。设备桥的独立身份、临时 QR、清理和结果判定见 [绑定专项指导](pairing.md) 与 [文件指导](files.md)。

- 构建脚本保留非零退出失败、便携工具链与代理无凭据约束；依赖更新检查双方工具版本兼容，锁文件随必要依赖变化更新。修改 Vite 监听规则保留 Rust 输出目录排除。
- 图标源及必需 PNG/ICO 可提交；APK/EXE、缓存、诊断、截图放忽略的输出目录。向量不得包含生产私钥或真实令牌。
- ADB 修复是独立工具：默认只读，Apply/Undo 的设备筛选、管理员及回退标记不可放宽。当前设备已修复；不能为了应用更新重跑修复或并发重启共享 ADB。
- 测试协调入口 `.agents/skills/linkos-test-queue/{SKILL.md,scripts/reserve.py,scripts/check_queue.py}`：队列脚本独占管理 SQLite 申请状态，依赖 Python 标准库/Git，不依赖 Android/Windows 应用实现，也不启动测试或更改代码；等待者遵守技能的代码冻结规则。新设计的独立 worktree、候选/产物证据、main 更新后的 merge/复验和最终 `--ff-only` 见 [worktree 合入指导](../../linkos-test-queue/references/worktree-integration.md)，脚本不自动创建分支或合并。修改时保留事务 FIFO、单活动/owner 约束、跨 worktree 的 Git common-dir 路径、异常保留及确认停止后释放；自身回归先申请资格，在临时仓库执行，协作/真机未测项见 HANDOFF。

按 RUNBOOK 执行受影响的脚本/构建，并记录退出结果；检查脚本失败路径和产物路径是否仍正确。环境改动与应用功能验收分别记录。

## 共享文本剪贴板与新短信验证码

2026-09-29 用户追加授权，实际源码和独立开关已实现，验收状态见专项证据与唯一真机清单。协议、Controller/Hub、Win32/Android 适配、受保护新短信入口、设置 UI、持久化和测试工具入口见 [剪贴板专项指导](clipboard.md) 与 `docs/plans/Shared_Clipboard.md`。不扩大到通知镜像或短信历史读取；手机后台复制仍遵守前台/显式分享限制。

## 通知同步与快捷操作（2026-10-15）

用户明确授权直接回复和原通知动作，已实现；第一阶段证据见 `docs/verification/Notifications_2026-10-15.md`。入口、协议、状态/权限/持久化、UI、系统适配及回归见[通知指导](notifications.md)。取代旧仅显示规划，不扩大为任意Intent或手机远控；真实应用/OEM/系统横幅仍按RD-048验收。

## 后续功能

下列全部为规划。先读 `docs/LinkOS_V1_Spec.md` 对应 Sprint；实施前确认用户已扩大授权。当前无已交付源码/运行入口，不创建假功能或声称已有验收。获授权后为实际模块补充独立指导、协议、两端入口、授权开关和证据，并登记技能索引。

| 功能 | 更新必须保留的约束 | 后续验证重点 |
| --- | --- | --- |
| 远控（Sprint 5） | 电脑显式授权与活跃提示、紧急停止；认证后 SendInput；限速/键码限制；断连释放按键；遵守 UIPI | 相对移动/点击/文本输入；撤权和断连立即停止；卡键、限速、普通权限边界 |
| mDNS | 仅候选地址，继续验证已绑定身份，不能从 BLE 获取信任 | 地址变化、伪造候选、AP 隔离、防火墙和设备矩阵 |

新业务与发现/会话保持边界：会话认证只是前提，每类业务独立授权、状态与系统适配器；撤销和断连必须触发对应资源清理。

## 双向文件（Sprint 3）

已授权并实现，更新入口、状态机、接收策略、系统适配、动态 UI、保存设置与工具见 [文件专项指导](files.md)。历史 Sprint 3 USB/Wi-Fi 双向 100 MiB 已有证据；本轮 USB 双向 100 MiB、正式 Wi-Fi/蓝牙附件和默认免确认已实际验证，其他子项见最新 verification 的未测矩阵。

## 聊天与后台/仅蓝牙扩展

独立 Wi-Fi/蓝牙开关、共享双监听、QR 双地址、Room 迁移和自动选路入口见 [双通道专项指导](transports.md) 及 `docs/plans/Dual_Transport.md`；验证以 `docs/verification/Dual_Transport_2026-09-28.md` 为准。

用户另授权并已加入源码的聊天、手机后台胶囊、电脑小球/托盘/拖入、最近 5 文件与系统文件选择、收件直接打开、可信自动接收和 RFCOMM 见 [聊天与蓝牙指导](chat-bluetooth.md)。2026-09-28 后续按用户要求将＋面板手写路径浏览迁为 Windows 原生文件选择器，近期列表保留；旧 browse_files 接口已移除。该指导覆盖协议、状态、所有权、系统权限、UI、持久化、工具与待测项；2026-09-29 自动文本剪贴板与新短信码另外授权，见上节，不把手动复制的旧证据当作其自动同步通过，也不扩大到通知镜像。
- 本轮“开始测试”发现并修复混合会话数值字段误解析及 Conscrypt null host；分派回归、Android 反射证书回归、完整 WSS 设备桥和部分 Wi-Fi/后台/蓝牙实机通过，证据见 `docs/verification/Chat_Bluetooth_2026-09-28.md`。保持业务解析与系统证书适配边界，未测项不扩展为全矩阵通过。
