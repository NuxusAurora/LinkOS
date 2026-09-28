# Handoff

## Completed

- 2026-09-28：用户将本轮范围明确收敛为规格审查 + Sprint 1，随后要求“做完一小步停下来”，准备断开手机。当前停止在可续做的源码检查点；不是 Sprint 1 完成验收。
- 已创建审查后的 `docs/LinkOS_V1_Spec.md`、共享发现报文/测试向量和 `docs/plans/Sprint_1.md`。
- 已写入 Tauri/Rust 广播后端、桌面 UI、Kotlin/Compose 扫描列表和纯 Kotlin 扫描状态机；原生源码尚未编译验证。
- 实际检查：`rtk npm test`（windows 目录）2/2 通过；`rtk npm run build` 的 TypeScript 检查和 Vite 构建通过。npm 安装审计当时报告 0 vulnerabilities。这些检查不证明原生蓝牙功能或视觉质量。
- 安装了仓库内便携 Rust stable 1.98.1 与经发布元数据 SHA-256 校验的 JDK 21，均在忽略的 `.tools/` 下；未改变系统 PATH。
- 本轮此前只读取过已连接手机的 Android API（31）和型号（PLA-AL10），未安装 APK、未进行 BLE 测试。用户提出断开后，不再访问手机。

## Next

1. 等待用户要求继续。首先读取本交接、RUNBOOK 和 Sprint 1 计划；无需重新实施已经存在的源码。
2. 执行 `scripts/dev.ps1 windows-check`，修复 Rust/WinRT 与 Tauri 编译问题（尚未开始此构建），再运行 Windows 真实广播验证。
3. 执行 `scripts/dev.ps1 android-check`，验证 AGP/Kotlin/JDK/SDK 组合、协议向量与扫描状态测试、APK 和 lint。检查 Platform 36 下载条件。
4. 阅读真实编译与测试结果后，补充 Windows 状态/资源清理和 Android 权限/生命周期测试；当前前端测试只有名称字节限制及状态文案覆盖。
5. 完成桌面与 Android 视觉检查；用户重新连接手机并允许继续后再做 RUNBOOK 真机验收。
6. 更新证据与状态。后续 Sprint 2–6 仅存在规格，不在本轮授权实现范围。

## Needs investigation

- WinRT crate 0.62 的事件处理器签名、异步操作 `.get()`、Tauri 配置及 Android 依赖版本都还没有经原生编译验证；不要把源码存在视作通过。
- Windows 实际硬件是否支持非连接广播尚未验证；Peripheral Role 只是诊断，最终以 Publisher 状态和手机实际接收为准。
- `neverForLocation` 在目标手机上是否过滤开发 Manufacturer Data 尚未验证。
- 扫描控制器写了自动停止、过期、去重、回调隔离和限流测试，但未运行。Android 权限永久拒绝/恢复、旋转与退后台路径需真机复查。

## Other

- 解耦复查当前仅为源码阅读：协议层不依赖 UI/蓝牙；Android Controller 使用 ScanSource 与时钟注入、StateFlow 只读输出；Windows UI 通过 Tauri 命令读快照。旧回调隔离和释放路径已写入，但尚无原生运行证据，结论保留。
- 无网络数据层、密钥或信任文件，不申请相机/文件/通知权限。BLE 元数据不可信；开发 Manufacturer ID 0xFFFF 不能用于生产发布。
- 前端 lockfile 已生成；Rust Cargo.lock 要在下次真实依赖解析后生成。构建产物、工具链、缓存均忽略。
- 本检查点仅本地提交，不推送、不发布。
