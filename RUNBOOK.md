# LinkOS 运行与验证

## 当前范围

Sprint 1–3：BLE 发现、扫码绑定、WSS 安全会话、可信记录、解绑及双向文件互传。Sprint 1/2 结果见各自验证文件；Sprint 3 自动检查与本机 USB/Wi-Fi 双向 100 MiB、两端系统选择器、手机深/浅主题证据见 `docs/verification/Sprint_3_2026-09-28.md`。新增聊天/后台悬浮/仅蓝牙授权范围见 `docs/plans/Chat_Bluetooth.md`；输入与通知镜像未授权。

## 默认测试策略与后续联测

2026-09-28 用户指定：没有已连接、可用于本轮验收的手机时，默认暂缓测试，提出测试需求，待用户后续集中联测。此策略适用于本文各 Sprint 与功能维护指导的验证步骤；用户明确要求单独执行的测试按该次要求处理。

1. 无手机时继续开发和必要的文档/静态检查或编译构建；`windows-check`、`android-check` 包含自动测试，默认暂缓，不能当作单纯构建命令使用。设备脚本、安装、双端联调和手机视觉检查也暂缓。不反复等待/轮询设备，不自动重启 ADB 或修复驱动。文档静态检查不属于运行应用测试。
2. 每轮交付在回复和 `HANDOFF.md` 中提出本轮测试需求，标记“待用户后续联测”。已有未完成项保留，重复项合并；本轮未测试的实现与历史通过的设备结果分开记录。
3. 用户后续连接手机并开始联测后，先确认当前源码/构建和手机可用状态，再按累计清单运行相关自动测试、设备脚本与手动验收。仅运行本轮相关检查，逐项记录通过、失败或仍未测试，并写入对应 `docs/verification/` 证据文件及 `HANDOFF.md`。

测试需求使用以下格式，内容按实际改动填写，不把未实现功能写成可测：

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 本轮受影响功能及关键异常路径 | 手机、连接方式、权限、构建产物、测试文件等 | 可复现的操作顺序或本文对应命令 | 可观察的界面/连接/保存/清理结果 | 接线、授权、扫码、前后台切换等实际所需操作 | 待用户后续联测；执行后登记结果与证据路径 |

没有执行的测试明确写“未测试”；编译成功只证明构建，不证明双端互通、手机行为或视觉质量。单纯文档规则更新只需文档静态核对，无需安排手机联测。

## 目录与入口

功能更新前读取项目技能 `.agents/skills/linkos-feature-maintenance/SKILL.md`，其 `references/features.md` 覆盖所有现有功能和 V1 规划功能。根目录 `AGENTS.md` 是强制入口。新增或修改功能时同步更新对应指导的源码/资产路径、约束、运行与验证方法及证据状态；规划指导不授予后续 Sprint 实施权限。绑定专项更新步骤见 `references/pairing.md`。

| 路径 | 用途 |
| --- | --- |
| `docs/LinkOS_V1_Spec.md` | 审查后的完整 V1 规格 |
| `docs/plans/Sprint_1.md` / `docs/plans/Sprint_2.md` / `docs/plans/Sprint_3.md` | 发现、绑定及文件计划、模块职责和验收 |
| `protocol/discovery-v1.json` | Manufacturer Data 格式和两端共享测试向量 |
| `windows/src-tauri/src/main.rs` | Tauri 命令组合和退出清理 |
| `windows/src-tauri/src/bluetooth.rs` | WinRT Publisher 和真实状态回调 |
| `windows/src-tauri/src/protocol.rs` | 广播编码和协议测试 |
| `windows/src/main.ts` | 桌面文件/连接/发现导航及页面挂载 |
| `android/app/src/main/java/dev/linkos/app/MainActivity.kt` | 权限和前台生命周期入口 |
| `android/app/src/main/java/dev/linkos/app/bluetooth/AndroidBleScanner.kt` | Android BLE API 适配 |
| `android/core/src/main/kotlin/dev/linkos/core/DiscoveryController.kt` | 扫描窗口、去重、过期、节流和回调隔离 |
| `android/app/src/main/java/dev/linkos/app/ui/DiscoveryScreen.kt` | Compose 设备列表 |
| `scripts/dev.ps1` | 本地构建便捷入口 |
| `scripts/repair-adb-interface.ps1` | 单个 Huawei/Honor WinUSB ADB 接口的只读诊断及可回退修复 |
| `windows/vite.config.ts` | 排除 Rust 构建目录的前端文件监听配置 |
| `windows/app-icon.svg` / `windows/src-tauri/icons/` | 桌面图标源文件与构建所需 PNG/ICO |

## Windows 开发环境

需要 Node.js 20.19+ 或 22.12+、Rust stable MSVC、Visual Studio C++ Build Tools、Windows SDK、WebView2。原生后端只面向 Windows。

本机已发现 VS 18 BuildTools。便携 Rust 安装在 `.tools/cargo` 和 `.tools/rustup`，便携 JDK 21 在 `.tools/java`；未修改系统 PATH。这些目录不提交，新机器可安装相应工具链后使用同样源码。RTK 为本机 shell 约定；没有 RTK 的普通环境可去掉命令的 `rtk` / `rtk proxy` 前缀。

从仓库根目录：

```powershell
rtk npm --prefix windows ci
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-dev
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
```

`windows-check` 依次执行前端测试、TypeScript/Vite 构建、Rust 测试；本机均已通过。`windows-build` 也已通过，生成可独立启动的 `windows/src-tauri/target/release/linkos.exe`。前端输出为 `windows/dist/`。未配置安装包或签名。提交的 `Cargo.lock` 固定了本次验证所用 Rust 依赖。

图标按 Android 现有图形制作。重新生成：`rtk npm --prefix windows run tauri -- icon app-icon.svg --output ../artifacts/generated-icons`，再将其中的 `icon.ico` 与 `icon.png` 复制至 `windows/src-tauri/icons/`。Tauri 的 `gen/` 与编译缓存忽略，不提交。

只预览网页：`rtk npm --prefix windows run dev`，地址 `http://127.0.0.1:1420`。普通浏览器没有原生桥，文件发送/目录选择及蓝牙按钮禁用并明确显示预览状态；不能用于证明广播或传输有效。关闭桌面客户端会释放 Publisher/连接及文件任务，不隐藏到托盘。

## Android 开发环境

JDK 21、Android SDK Platform 36、AGP 默认 Build Tools 35.0.0、Gradle Wrapper 8.13；最低 API 31 / target API 36。
设置 `ANDROID_HOME` 或不提交的 `android/local.properties` 中的 `sdk.dir`。便捷脚本默认使用 `%LOCALAPPDATA%/Android/Sdk`。本机已根据现有许可自动安装 Platform 36 revision 2 与 Build Tools 35.0.0。

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
```

脚本运行 `:core:test :app:assembleDebug :app:lintDebug`，Gradle 缓存放在 `.tools/gradle-home`。2026-09-28 Sprint 2 最终核心测试 16/16；APK 构建通过；lint 为 0 errors / 17 warnings / 1 hint，分类及保留原因见 Sprint 2 验证记录。`DiscoveryTest.packetsPreserveTheCountdownAndDoNotExtendTheScan` 覆盖持续报文不重置倒计时提示或扫描截止时间；修复位于 `DiscoveryController.kt`，Compose 继续读取现有只读状态。

首次运行需下载 Gradle 与 Maven 依赖。脚本将已有 `HTTPS_PROXY`（优先）/ `HTTP_PROXY` 的无凭据 HTTP 代理地址传给 Gradle；Java 不会自动读取这些 shell 变量。需要代理认证时，用本机私有 Gradle 配置，不能提交凭据。本轮 Kotlin 编译器依赖跳转 GitHub 的直连超时在传入代理后恢复。Wrapper 首次下载独立于 Gradle 构建；本轮超时的发行包使用官方地址续传后按 properties 中的 SHA-256 校验完成。SDK 许可未接受或下载失败时停止并记录原因，不跳过检查。

输出与报告：

- APK：`android/app/build/outputs/apk/debug/app-debug.apk`
- 核心测试：`android/core/build/reports/tests/test/index.html`
- Android lint：`android/app/build/reports/lint-results-debug.html`

Gradle Wrapper 源码来自 Gradle v8.13.0 官方仓库；发行包 SHA-256 已固定在 properties，Wrapper JAR SHA-256 应为 `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f`。

## ADB 连接诊断

此前 ADB 列表为空时，Windows 识别 PLA-AL10 和标准 FF/42/01 WinUSB ADB Interface，问题码 0，但缺少 DeviceInterfaceGUID(s)。2026-09-28 用户完成修复后，get-state 已返回 device；只读脚本确认标准 GUID `{F72FE0D4-CBCB-407D-8814-9ED673D0DD6B}` 与 RepairMarker=1，APK 安装及调试正常。保持 USB 调试开启和数据连接稳定；无需再执行修复。

`scripts/repair-adb-interface.ps1` 无开关时只读检查；`-Apply` 需要管理员，仅允许一个已连接、VID 12D1 的标准 ADB WinUSB 接口，且拒绝覆盖已有注册值。它补充标准 ADB GUID 并重启该接口；`-Undo` 仅撤回该脚本标记的改动。不安装驱动，不读取手机数据，不输出序列号。已验证非管理员拒绝写入、接口不存在拒绝执行和修复后只读检查；本轮未执行回退。

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/repair-adb-interface.ps1
# 以下命令须在管理员 PowerShell 中运行：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/repair-adb-interface.ps1 -Apply
# 如需回退：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/repair-adb-interface.ps1 -Undo
```

依据：[Microsoft WinUSB 注册说明](https://learn.microsoft.com/en-us/windows-hardware/drivers/usbcon/winusb-installation)、[Android 官方 ADB USB 描述符中的 GUID](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/android13-qpr3-c-s11-release/daemon/usb_ffs.cpp)。ADB 37.0.1 的新旧 USB 后端及独立官方 36.0.2 均曾检查，未解决本轮症状；版本切换不能替代正确的接口注册。ADB 服务由所有本机调试会话共享，诊断时避免并发重启。

## BLE 真机验收（本机组合已执行）

1. 先确认 ADB 返回 device，再安装并启动客户端。若 adb 未加入 PATH，从仓库根目录执行：

   ```powershell
   rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" get-state
   rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" install -r android/app/build/outputs/apk/debug/app-debug.apk
   rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" shell am start -W -n dev.linkos.app/.MainActivity
   ```
2. 启动 Windows 客户端，公开名称设为 `My PC`，点击开启广播。必须观察真实 `Started` 状态；`Waiting`、`Aborted` 不算成功。
3. 安装 APK、打开 App，在系统提示中授予附近设备权限；拒绝时应显示可恢复提示。无 BLE 或蓝牙关闭时不崩溃。
4. 扫描窗口内看到 `My PC`、Windows 版本、RSSI；中文 `我的电脑` 可测试完整 12 字节边界。
5. 手机持续扫描中停止电脑广播，10 秒后显示“暂未发现”；30 秒扫描结束后显示“上次扫描结果 / 扫描已停止”，不能继续声称实时在线。
6. 测试重复启动/停止、退后台、蓝牙关闭、权限拒绝/撤回和高频重新扫描；后台无无限扫描。
7. 记录设备型号、OS、驱动、结果与截图；不记录手机序列号或个人数据。生成证据放 `artifacts/`，不提交缓存和生成产物。

本机实测：中英文名称与 Windows 11 正确，RSSI 约 -41～-47 dBm；停止广播后捕获“13 秒前 / 暂未发现”；最新 APK 的系统扫描记录为 30081ms。退后台后 started/stopped 计数相等。快速旋转可触发 10 秒限流提示，稍后可重新扫描；原旋转设置已恢复。

PLA-AL10 的附近设备权限在应用信息 → 其他权限 → 附近设备中恢复；返回 LinkOS 后自动扫描。测试蓝牙开关优先使用手机设置：该设备的 `svc bluetooth` 虽完成切换，命令进程仍会因厂商 AppOps 异常退出，必须独立核对实际状态。

公共广播可能被伪造；BLE 发现不授予 Sprint 2 的信任或任何业务权限。0xFFFF 是内部测试 ID，正式分发前必须更换方案或合法分配。

## Sprint 2 使用与入口

1. 两设备连接可互访的局域网。Windows 启动 `windows/src-tauri/target/release/linkos.exe`，点击左侧“安全连接”，选择手机可访问的本机 IPv4，开启连接服务。只监听所选地址的 TCP 53317；不自动新增防火墙规则。
2. 点击“生成绑定二维码”；手机打开“安全连接”→“扫码绑定”，按系统提示允许相机后扫描。二维码 120 秒有效、只能消费一次；重新生成立即使旧码失效。
3. 两端都显示安全会话已连接才算成功。蓝牙发现与 Wi-Fi 连接独立；手机退后台会断开，返回后在已绑定电脑卡片点击“连接”。
4. 地址变化时，电脑停止并在新 IPv4 开启服务；手机“更新地址”输入 `wss://新IPv4:53317/linkos` 后连接。仍核对原电脑公钥，不因地址变化自动接受新身份。
5. 双端提供解除绑定。在线手机解绑会请求电脑同时撤销；离线仅移除本机并提示在电脑移除。电脑解绑使该手机全部旧会话失效。二维码或连接失败时检查有效期、两端时间、所选网卡、AP 隔离、防火墙和 VPN；不得关闭证书验证来排障。

| 功能 | 入口与所有者 |
| --- | --- |
| 字段、签名转录与共享向量 | `protocol/pairing-v1.json`、Rust `session_protocol.rs`、Kotlin core `PairingProtocol.kt` |
| Windows DPAPI / TLS | `windows/src-tauri/src/identity.rs` |
| Windows 原子信任存储 | `windows/src-tauri/src/trust.rs` |
| Windows listener / QR / 认证 / 撤销 | `windows/src-tauri/src/session.rs`，由 `main.rs` 注册 Tauri 命令 |
| Windows 绑定界面 | `windows/src/pairing.ts`、`style.css`，由 `main.ts` 挂载 |
| Android 状态与生命周期 | core `PairingController.kt`、app `pairing/PairingViewModel.kt`、`MainActivity.kt` |
| Android Keystore / Room / TLS | app `pairing/PhoneKey.kt`、`TrustDatabase.kt`、`PairingClient.kt` |
| Android 扫码与界面 | `MainActivity.kt` 的 ScanContract、`ui/PairingScreen.kt` |
| 持久化 schema / 备份排除 | `android/app/schemas/`、`android/app/src/main/res/xml/data_extraction_rules.xml` |
| 维护和升级方法 | `.agents/skills/linkos-feature-maintenance/references/pairing.md` |

Windows 正式状态位于 `%LOCALAPPDATA%/dev.linkos.desktop/`：`identity.dpapi` 是当前 Windows 用户保护的私钥，`trusted_devices.json` 仅存公开身份与显式授权策略（旧记录空权限；Sprint 3 可仅含 files_auto_receive）；`transfer-settings.json` 存收件目录。Android 正式 Room 库为应用私有 `linkos-trust.db`，Keystore alias 为 `linkos.identity.v1`。损坏/丢失时保留文件，服务失败关闭；不要以删除数据、自动重建密钥或放宽校验作为默认修复。

## Sprint 2 验证

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
# 已连接并授权 USB 调试的手机：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint2-device-test.ps1
```

Windows check 包含 7 项 Rust 测试（其中真实 TLS 集成测试覆盖多个认证/撤销场景）和 2 项既有前端测试；另有 1 个手动设备主机测试默认忽略。Android core 共 16 项测试。设备脚本构建、安装测试 APK，通过 USB reverse 的 53317 验证真实 Android Keystore、Room 和固定身份 WSS，最终必须有 `OK (1 test)`；该测试不会读取或删除正式可信记录。输出位于忽略的 `artifacts/sprint2-device/`，临时 QR 与 reverse 在结束时清理。APK 可保留供重跑；正式 APK 不包含测试主机或 QR 注入入口。

`scripts/dev.ps1 android-test-build` 仅构建 `app-debug.apk` 和 `app-debug-androidTest.apk`；`device-host` 是设备脚本调用的独立测试主机。`scripts/generate-pairing-vectors.mjs` 会改写共享契约与公开向量，普通验证不要执行。Room schema 是版本化源契约，需提交；测试日志、设备截图、QR、DPAPI 和产物不提交。

手动验收：实际扫码、过期/旧码拒绝、双方状态、手机前后台、两端退出再启动与重连、任一端解绑、旧连接关闭、错误地址恢复。USB 测试不证明局域网路由或相机；每种证据单独记入验证文件。图形或扫描失败时先诊断当前接口，不重跑已完成的 ADB 驱动修复。

Android/OkHttp 适配注意：`PinnedTrust` 三参数 `checkServerTrusted` 由 Android 反射调用，必须保留 `@Keep`。缺失时本机出现已完成 TLS 但 `peerCertificates` 为空的失败；修复后真实手机互通通过。仍使用默认 IP SAN 验证与严格 SPKI/self-signature/validity 检查。依赖升级必须复验此路径。

## 界面参考

相关 UI 任务默认使用以下全局技能，触发规则见 `AGENTS.md`：

- `C:/Users/jacky/.codex/skills/ios-hig-design/SKILL.md`：整体苹果风格设计。
- `C:/Users/jacky/.codex/skills/widgetkit/SKILL.md`：小组件卡片、尺寸、刷新和交互状态。
- `C:/Users/jacky/.codex/skills/activitykit/SKILL.md`：实时活动、进度、倒计时和灵动岛式呈现。

2026-09-28 已使用 Codex skill-installer 安装。技能在用户全局目录，不随项目提交；下一轮对话可发现新技能。其他机器可用 Skills CLI 恢复：

```powershell
rtk npx skills add wondelai/skills --skill ios-hig-design -a codex -g -y
rtk npx skills add dpearson2699/swift-ios-skills --skill widgetkit --skill activitykit -a codex -g -y
```

确认三个 `SKILL.md` 存在，并在新对话中确认技能可见。只采用适用设计原则，实现仍使用 Compose / Tauri。此前技能安装步骤没有修改界面；Sprint 2 已将这些原则用于绑定页，并按 `avoid-ai-design` 复查本轮新增 UI。

本机设计参考：`D:/Code/codex/codex-study/awesome-design-md/design-md/apple/DESIGN.md`，只借鉴中性色、蓝色操作和间距。Toast 使用 `D:/Code/codex/codex-study/awesome-design-md/.agents/skills/transitions-dev/22-toast.md`，保留减少动态效果支持。

## Sprint 3 使用与入口

1. 用 Sprint 2 步骤建立安全连接。默认进入“文件互传”；手机底部可切换“文件 / 连接 / 发现”。在线状态来自认证会话，BLE 信号不授予文件权限。
2. 手机→电脑：点已连接电脑的“选择文件发送”，在系统文件选择器选取图片、视频、PDF、ZIP 或其他文件；电脑弹窗明确“接收”后开始。可在电脑对某已绑定手机显式开启“自动接收此手机”，默认关闭，可撤回且重连保留。
3. 电脑→手机：在文件页选择已连接手机，再点“选择文件发送”，用原生文件选择器选文件；手机底部请求点“接收”后开始。手机每次接收均确认。
4. 顶部黑色进度胶囊显示真实字节、百分比与耗时，可展开/收起及取消；对端完成长度/SHA-256 校验与保存后才显示完成。传输期间保持手机 LinkOS 在前台；进入系统文件选择器短暂保留连接，普通后台断开。
5. Windows 默认 Documents/LinkOS/Received，可点“更改”选择目录；Android 存 Download/LinkOS/Received。重名另存，不覆盖、不自动打开/执行。2 GiB 上限、64 KiB 分块、每连接一个任务、Windows 同时最多两个。取消/断连需重新选文件发送。

| 功能 | 源码与所有者 |
| --- | --- |
| 文件契约 / 共享向量 | `protocol/transfer-v1.json`、Rust `transfer_protocol.rs`、Kotlin core `TransferProtocol.kt` |
| Windows 流式任务 / 校验 / 原子保存 / 目录设置 | `windows/src-tauri/src/transfer.rs`，由 `session.rs` 注册认证后的连接生命周期 |
| Windows 原生文件/目录选择 / 命令 | `windows/src-tauri/src/main.rs`（rfd）、`trust.rs`（独立自动接收权限） |
| Android 文件状态机与可替换流 | `android/core/src/main/kotlin/dev/linkos/core/TransferController.kt`，`PairingController.kt` 的可选 SessionExtension |
| Android SAF / MediaStore | `android/app/src/main/java/dev/linkos/app/transfer/AndroidFileAccess.kt`、`MainActivity.kt`、`pairing/PairingViewModel.kt` |
| 桌面页面 / 动画 / 接收弹窗 | `windows/src/transfer.ts`、`transfer.css`、`main.ts` |
| 手机页面 / 胶囊 / 收件底部面板 | `android/app/src/main/java/dev/linkos/app/ui/TransferScreen.kt`，MainActivity 挂载 |
| 隔离 UI 状态夹具 | `windows/tests/transfer-preview.html` / `.ts`，仅开发环境，明确显示测试标签 |
| 自动测试 / 真机测试 | `session_tests.rs`、两端 TransferProtocol/TransferController 测试；Android app `androidTest/.../transfer/TransferDeviceTest.kt` |
| 维护与迁移指导 | `.agents/skills/linkos-feature-maintenance/references/files.md` |

UI 动效使用 transitions-dev 的 01-card-resize、06-modal 和 Apple 活动/组件原则；网页遵守 prefers-reduced-motion，Compose 遵守系统动画缩放。字体、状态语义和按钮尺寸继续用系统主题。两端视觉证据分别记录，手机深/浅主题与实际收件/传输已目视检查。

## Sprint 3 验证

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-test-build
# 手机连上并已授权 USB 调试，桌面连接服务停止、53317 空闲后：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint3-device-test.ps1
```

本轮自动测试：Windows 前端 2/2、Rust 11 passed / 2 ignored；Android core 20/20，APK/lint 通过（0 errors / 17 warnings / 1 hint）；测试 APK 构建通过。两个 ignored 为需设备参与的测试主机。Windows 实际发布版已查看空态与页签；浏览器状态夹具核对等待、进度展开/收起、完成、错误与接收焦点。更多结果见 Sprint 3 验证文件。

设备脚本使用 `scripts/make-transfer-fixture.mjs` 生成 4 秒、恰好 104857600 字节的合法 MP4（需要 ffmpeg/ffprobe；本机 PATH 已有）；测试 `transfer-host` 仅监听 loopback，通过 USB reverse 双向传送并核对实际保存内容。Android 使用独立测试数据库/Keystore alias 与专用 TestReceived 目录，不读取正式绑定；最终必须匹配 OK (1 test) 和 Windows SHA-256。脚本安装 APK，finally 清理专用 QR/reverse/私有测试文件；不重启 ADB、不修改防火墙。生成内容在忽略的 `artifacts/sprint3-device/`：benchmark.mp4、benchmark.json（两向耗时、端到端平均 MiB/s、基线/峰值 PSS KiB）、windows-memory.csv（200ms WorkingSet/Private 采样）及日志。采样峰值不等于瞬时峰值；端到端吞吐包含准备/确认/保存，不作为网络带宽承诺。

用户随后连接 ADB：USB instrumentation OK (1 test)，双向各 100 MiB、实际保存哈希一致；无 reverse 的真实 Wi-Fi 正式客户端通过 SAF / Windows 原生选择器双向各 100 MiB、哈希一致。手机深/浅主题、收件面板和真实进度已目视检查；MainActivity 的根 Surface 修复深色背景，更新 APK 已安装。夜间模式恢复 yes。详细耗时/内存与证据见验证文件；长名称/空文件/拒绝/取消/断网/撤权/磁盘满、手机横屏/大字体/读屏与减少动态效果仍需扩展真机矩阵，不能以自动脚本替代。

界面夹具：启动 Vite 后打开 `http://127.0.0.1:1420/tests/transfer-preview.html`，用“测试状态”切换与操作。仅提供固定数据，正式 index 不导入，生产 dist 不包含夹具。任何夹具状态不能作为在线/互通证据。

限制：Android OkHttp 在回调前组帧，应用帧限制不能保证恶意已信任电脑的巨帧内存上限；Windows 强杀/掉电可能留下 .partial，当前不自动扫描删除用户目录。普通取消/断连的清理已自动测试，真实删除失败/满盘与掉电仍待验证。
