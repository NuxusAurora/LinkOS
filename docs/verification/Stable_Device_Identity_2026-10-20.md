# 原绑定固定身份与重启恢复（2026-10-20）

## 当前阶段

实现 `5ccbe801e03815fb4844bc485bcc3628dcd199a7`，基线 main `6572b4e`；#711 第一阶段通过，#713 已将固定候选 `e8530a30436f1740b9b3321a63e618ba43ba10ca` 快进合入main；尚未替换日常或发布，不推送。自然隔夜/系统重启/未来版本待RD-080集中真机。设计与解耦约定见[计划](../plans/Stable_Device_Identity.md)，源码/运行入口集中[维护指导](../../.agents/skills/linkos-feature-maintenance/references/desktop-runtime.md)。本轮独占原始证据/包/缓存已删除，后续按源码重建；实际运行数据与历史不同身份保持。

## 根因证据

- #702：同一受保护文件在 Rust rcgen/p256 与独立实现均导出 e1b92a6f…；实际日常 API/TLS 却为 c53070f1…。不能据此断言私钥文件被覆盖，初始“同一磁盘身份”的推断后来已被物理路径证据纠正。
- #703：原安装 EXE 的独立测试 profile 两次进程身份一致，未复现普通持久化失败。只覆盖该隔离范围。
- #704：日常通道重载后原手机自动恢复，无新扫码；指定历史 Huawei USB不可用，未操作真实手机ADB。#705–706：锁住工具看到的文件，日常服务仍能重载；API关闭Wi-Fi后该工具读到的配置仍为开启/旧IP，表明读写的不是同一物理文件。
- 工具 `CreateFileW` / `GetFinalPathNameByHandleW` 证实逻辑 `C:/Users/jacky/AppData/Local/dev.linkos.desktop/identity.dpapi` 实际映射到 Codex 包 `LocalCache/Local/dev.linkos.desktop/identity.dpapi`（e1b92a6f…，受保护文件 SHA `89f7543e94990f3860d25a3671a7a0c296e9b3c02b97640d6f4abba4575f6d14`）。即使 `GetPackageFullName` 返回无包，重定向仍存在。
- #707 红例：仅 desktop-app-policy=1 仍读取影子目录，按失败释放；没有修改生产密钥。#708 绿例：当前用户交互桌面父上下文 + 同策略，读取实际普通目录 c53070f1…，SHA `81e2e7658041cd4bae60bb2356edf55c1a2921009036015b2077f128530250ca`，与日常运行身份和实际IP一致。证实开发/维护启动与日常启动使用了两套物理状态；不是绑定隔天过期。

## 本轮实现

正式程序在身份/信任读取前规范化同用户桌面上下文，实际目录不符失败关闭，持有跨会话profile锁；所有业务组合使用同一状态目录。API客户端默认正式目录反重定向；提供有界独立维护启动工具。启动无网卡时只等待并恢复原Wi-Fi意图，不重置身份/蓝牙，不覆盖用户关闭与存储错误。TLS/签名/信任/撤销/Room/Keystore及协议字段保持。

## 验证与限制

静态 Python AST、前端构建与 `cargo check --tests --offline` 通过。自然隔夜、真实系统重启和下一版本安装不能由时间注入/覆盖同APK替代，统一登记第二阶段。

#709 未通过完整第一阶段：Rust164通过/20忽略、真实桌面Python2与前端27通过，Android core144、双APK与lint构建成功；旧API CLI精确请求回归因普通调用额外传入内部默认关键字参数而1项失败。按失败释放后恢复原调用形态，并补充锁文件物理路径校验/实际重定向拒绝回归。API36只确认官方设备API36和boot就绪，未执行设备仪器测试，已关闭自启模拟器和本任务完成构建的daemon；不得将此票称第一阶段通过。后续Android源码未变时可核对摘要复用其构建证据。

#711 最终第一阶段通过（2026-10-21 UTC）：

- 冻结466项构建/脚本输入，收尾重新计算全部一致，回执 SHA256 `3904570d40b495b79b3d91932fb8fcd29d35401493f8f628987eff184fa8b173`。Rust lib10 + main165通过/20忽略；实际桌面Python2、API客户端兼容3通过。前端27及构建复用#709同源证据；222项Android输入未变，复用core144/双APK/lint（0错误、39警告）。
- 官方 LinkOS_API36 / emulator-5580，Android16/API36：`scripts/identity-resume-device-test.py` 使用独立私有数据库/Keystore、实际UDP解析与固定TLS；3个Windows宿主进程、手机冷启动、控制器时钟+3天、同版本同APK `install -r`，身份与1条信任始终一致，错误pin拒绝。APK SHA256 `00a5364424f795fcb4510ca4bd267a1be3cc57045102b084e3675e41f3a645cd`；没有改生产手机绑定。
- 正式release构建和签名NSIS通过，显式执行 `desktop_update::tests::signed_installer_and_tamper_rejection` 通过。安装包 SHA256 `da75ca008ec78ccbcdfb84acf9f705e9b85fdd8f7df44c7dc775e810e571cad7`。从实际NSIS提取的EXE SHA256 `426a3e256fbc8602415c22e690caee0a04a22b8c5076fbae63fde61b9a8ba746`，确认NSS标记；原release与实际NSIS载荷在同一隔离profile共4次启动，身份一致。此证据不等于日常覆盖安装或未来版本升级。
- 默认API客户端通过正常桌面上下文读到日常c530身份及1台已认证手机。自有测试实例/宿主均已停止，自己启动的模拟器已关闭，#711 passed释放；ADB服务器、日常程序及其他任务资源保持。
- 主代理复核本轮直接调用链：运行时模块只处理同用户启动/物理路径/锁，不读身份；组合层统一状态目录，会话层保留Wi-Fi意图，UI只读；系统适配器不依赖UI。协议、DPAPI、固定证书/签名和撤销边界保持，未发现阻断性耦合问题。

部署注意：已发现的旧Codex影子安装EXE也可能早于本修复，后续替换日常时需同时核对实际和影子程序文件；不能移动/合并两边密钥或信任库。此次按用户最新“合入main”指示完成源码验收及本地合入，未发布服务器或替换日常安装。

## main 合入与收尾

#713（2026-10-21 02:36 UTC）在干净且无源码运行依赖的main checkout `D:/tool/LinkOS` 执行 `git merge --ff-only e8530a30436f1740b9b3321a63e618ba43ba10ca`，从 `6572b4eaa35efc75c5179313e82376241fdc2daa` 快进成功，随后释放。合入前466原始输入摘要一致；合入后HEAD/干净状态符合。票据收尾注释称466逐字节一致过早：稍后返回的检查发现 `android/gradlew.bat` 与 `windows/src-tauri/Cargo.toml` 仅CRLF/LF差异；逐项复核466项规范化换行后全部一致，没有语义变化，不增加业务验收范围。

合入后已删除本任务缓存 `D:/tool/LinkOS/.builds/stable-device-identity-20261020`（13,312文件、7,567,699,421逻辑字节）及Codex LocalCache下仅本轮已停止的 `LinkOS/TestInstances/identity-probe-20261020`、`stable-fix-711`（共363文件、24,361,666逻辑字节），原始日志/包/回执不再可用。另清理main已有可重建的单个未跟踪Python字节码（9,610字节）；合计13,676文件、7,592,070,697逻辑字节，不称精确净磁盘释放。删除前确认归属/无跟踪/无活动依赖/无重解析点，未删除生产密钥、信任、收件或其他任务资源。

共享 `.tools` / `windows/node_modules` 仅解除本轮junction，实际共享目标保持；本任务管理worktree已归档，磁盘目录及Git worktree登记均移除，源码提交及可恢复Git快照保留。#715仅四文档静态收尾，不新增测试结论。
