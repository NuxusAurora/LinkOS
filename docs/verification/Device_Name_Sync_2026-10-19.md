# 设备名称自动同步 · 2026-10-19

用户要求电脑或手机改名后自动在另一端更新。独立codex/device-name-sync，初始main基线9d0f5ca6b4cf475ed5c34269e3abbc786e79f5a9；测试前已合入main e4983d5afdef191fe13d408b8dd07c77589c545e的聊天输入栏修订，保留双方历史。

实现`622aee26dd3e5910b0f29d9d126f4d40d4624719`；第一阶段清理释放后已立即本地提交，实体范围另登记[RD-068](Real_Device_Pending.md)。

## 实现与边界

LinkOS设置里的本机名称成功保存后，经当前已认证会话发送`device_name`。电脑用watch保存当前名称并合并未发送的中间值；手机本机保存由Mutex顺序提交后更新Flow和发送。每次认证ready后补发当前名称，覆盖握手中/离线改名。对端仅按当前会话的原身份修改可信名称，ID、公钥、授权、last_seen及地址不因名称消息改变；不会重连或重新挂载业务控制器。

Wi-Fi只在固定身份TLS WebSocket升级中请求/回显`X-LinkOS-Name-Sync: 1`，蓝牙用固定身份TLS的可选`linkos-name-sync-v1` ALPN；媒体连接不启用。未协商时维持原auth/ready和帧类型；手机名称仍由原签名auth在重连时更新电脑。双端升级后才具备完整实时同步。名称保持1–64 UTF-8字节、非空白、无控制字符，严格字段/类型/重复字段/版本校验；非法帧关闭对应会话、存储故障沿用失败关闭。名称源于设备自身，手机端原“仅更改本机显示名称”的本地别名会在下一次对端名称同步时被覆盖；本轮不提供远程修改对端系统名称。

入口：Rust `session_protocol.rs`的名称编解码、`session.rs`的能力协商/watch/当前会话可信名称写入及`set_name`/QR复用；Kotlin `PairingProtocol.kt`的编解码、`PairingController.kt`的名称元数据/当前代数检查、`SecureConnection.nameSyncV1`、两传输适配器、`LinkApplication.setDeviceName`。`SessionExtension.renamed`经原SessionRouter单向通知Transfer/Peripheral快照，只刷新名称。Room schema和信任格式不变。

## 第一阶段

- #570：前端25/TS/Vite、core112、两APK、lint通过；Rust测试编译失败，一个原Shared夹具漏初始化新名称watch。未安装测试包、未启动宿主；任务AVD已正常退出，清理释放failed。随后补齐夹具，并将名称类型识别放入纯PairingProtocol，避免PairingController反向依赖业务路由器。
- #572：Rust5+131/core112、双APK、lint0错误/33警告及嵌入前端的Windows原生构建通过；API36名称同步/设置/配对码各OK(1 test)，配对码Windows宿主OK1，设置截图已实际查看。但名称宿主在手机快速最终断开时漏看短暂在线状态、100秒超时，整票failed；手机实际原/在线/离线名称与Room恢复断言已通过，不能据此把该宿主标记成功。外部PowerShell助手还因ExitCode空值误报已通过的配对码宿主失败，已从宿主真实`test result: ok. 1 passed`核对更正。
- 清理释放#572后，仅修订测试：离线恢复后手机先发确认名称，宿主核对新会话/持久化后回发最终名称，手机收到才断开。测试助手以进程已退出且真实宿主测试总结判定；原仅测试authenticated包装器标cfg(test)，移除新增生产死码警告，不改生产同步逻辑。#580最终复验排队中，未通过整轮前不提交/合入。

最终#580已通过：Rust5+131通过/17项明确忽略（名称Android宿主另显式运行并OK1）；core112沿用同源有效结果、双APK/lint0错误/33警告和Windows嵌入前端原生构建通过（6项既有警告）。官方LinkOS_API36、Android16/API36、emulator-5580的修订DeviceNameSyncDeviceTest OK(1 test)，宿主OK1并正常退出3.51秒；实际平台SSLEngine/ALPN、WSS固定身份、Keystore签名、Room在线名称/离线重连持久化及双端确认通过。前端25/TS/Vite复用#570未变输入；#572原设置UI和配对码/真实宿主的独立通过项保留，未把失败的旧名称宿主算作成功。全部构建/宿主/仪器退出，任务AVD正常停止、reverse/测试私有夹具已清理后释放。

最终18项源码/协议/回归输入规范化LF后SHA映射的规范JSON摘要：`39c3175d25233a5ab7c5e9ba62b7904cc47d5d82b118ed40327669b1a42c0d24`；原字节映射摘要`232df377a820b927439a7767cd793fdbc077212ceaba6205222199c10b190b36`。APK `54891ef76869831b808cd64382224f759e2ba8051859bd29555da238f6fbde01`，仪器APK `92ca204a58d976ec267e42ea11bf73eb159322d7edaa2ccad4d9eaa82c6d5a35`，EXE `d299a54e781a92a92934628f8507920dcb8b7411a6ee1a04b4a6930cdb84306a`。开发测试包仍0.2.3/code6，不是公开同版本载荷，正式发布须递增版本/code。

## 解耦约定与复查

通过，范围限名称存储→安全会话→可信快照及直接消费者。检查了原Tauri名称/QR命令、手机设置回调与Room改名、writer/reader撤销和代数/存储失败路径。会话层独占能力协商、当前连接和有界名称消息；原存储层独占持久化；UI仅读快照。纯协议不依赖系统/UI/业务路由器，适配器只提供已协商能力；SessionExtension单向改名通知仅更新Transfer/Peripheral快照。没有新增业务重挂、全局事件总线或跨功能控制器调用。Windows低频信任名称写入保留与撤销同锁的原原子信任边界，失败沿用fault关闭；本轮不扩大为信任存储重构。现有已捕获的Windows业务历史记录仍保留捕获时名称，设备列表/目标名称从可信快照更新。

## 合入、清理与后续

#585取得main合入资格后，目标main e4983d5仍有未跟踪`scripts/__pycache__/desktop-api.cpython-312.pyc`，严格干净条件不满足，merge检查在执行前退出并以not-run释放，主线未改。随后有界扫描确认目录仅1文件/9405字节、无链接/保护项/跟踪内容；对应受跟踪scripts/desktop-api.py的SHA256为896b0f536980518b450e07ff8197900ec9331507e5277aa52ef801d123d7fac3。Bundled CPython3.12.14验证字节码magic、源时间戳/大小、编译来源文件名及精确重编译对象一致，证明它是可再生的可选模块缓存，不是唯一源代码/身份/用户数据。后由独立#591完成清理，再申请合入，清理不占main合入票。

#588更正：缓存清理脚本在任何删除前因本机PowerShell缺少Get-FileHash退出1，实际删除0字节；代理错误地提交了passed结束回执，该票不能作为清理成功证据。队列CLI不支持回改已关闭票，未手改数据库；以本段及纠正票#591明确覆盖错误备注。#591先遇到PS原生命令传Python `-c`时引号丢失，仍在删除前退出；随后保持Git代码和清理范围不变，将Python校验与原生PowerShell操作分开执行。两步均实际退出0，精确路径/祖先无重解析点、无Git跟踪，独占文件打开成功，实际删除9405字节及空父目录、核对不存在且源SHA保持，main恢复干净；只有#591是实际清理通过依据。

#593于2026-10-19T14:00Z将main从e4983d5afdef191fe13d408b8dd07c77589c545e仅以ff-only推进到固定候选94c78d912dfdab81018f01a08fb4bbdda567ab37，实际main18项源码/协议/回归输入规范化LF后逐项SHA与#580被测输入一致，HEAD和干净状态核对通过后立即释放。没有在合入票内构建、测试、安装或清理。

合入释放后已核对无自有运行进程/开放票、路径归属、无Git跟踪/链接及完整产物范围，删除8890文件、6,292,361,059逻辑字节：D:/tool/LinkOS/.builds/device-name-sync-20261019（Cargo目标、测试APK/EXE/隔离身份、临时脚本和原始回执/截图），以及原工作区的Android build/.gradle/.kotlin、前端dist、Tauri gen。两个依赖junction只解除自身，D:/tool/LinkOS/.tools与windows/node_modules保留。加上独立#591实际清理的9405字节，本轮有记录的产物删除为8891文件、6,292,370,464逻辑字节；该数不包含工作区源码checkout的管理移除。2026-10-19T14:00:55Z至14:02:30Z观察C盘空闲增加147,726,336字节、D盘增加5,127,639,040字节，期间有并发任务及存储机制影响，不作为本任务独占净释放量。

管理工具已将C:/Users/jacky/.codex/worktrees/device-name-sync/LinkOS归档为archived_worktree，实际目录与Git worktree登记均已移除；Git源码、提交和可恢复快照保留。原始验证资料/测试包/临时辅助脚本已删除，不能继续引用旧输出路径；复跑按已提交测试和维护指导重新生成。#596仅更新本轮文字记录、运行入口与交接并删除本任务workbook活动条目，不增加功能/真机验收结论。

实体Wi-Fi/蓝牙两端改名、长中文边界、退后台、断线重连、重启持久化和当前版本矩阵集中[RD-068](Real_Device_Pending.md)待用户验收。没有发布或替换日常两端，不推送Git；任务输出目录已清理，仅保留本轮文字摘要与源码。
