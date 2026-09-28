# LinkOS 运行与验证

## 当前范围

Sprint 1–2：BLE 发现、扫码绑定、WSS 安全会话、可信记录和解绑。Sprint 1 真机结果见 `docs/verification/Sprint_1_2026-09-28.md`；Sprint 2 自动测试、USB 实机互通、相机扫码及 Wi-Fi 连接证据见 `docs/verification/Sprint_2_2026-09-28.md`。文件、剪贴板、输入和通知尚未实现。

## 目录与入口

功能更新前读取项目技能 `.agents/skills/linkos-feature-maintenance/SKILL.md`，其 `references/features.md` 覆盖所有现有功能和 V1 规划功能。根目录 `AGENTS.md` 是强制入口。新增或修改功能时同步更新对应指导的源码/资产路径、约束、运行与验证方法及证据状态；规划指导不授予后续 Sprint 实施权限。绑定专项更新步骤见 `references/pairing.md`。

| 路径 | 用途 |
| --- | --- |
| `docs/LinkOS_V1_Spec.md` | 审查后的完整 V1 规格 |
| `docs/plans/Sprint_1.md` / `docs/plans/Sprint_2.md` | 发现及绑定计划、模块职责和验收 |
| `protocol/discovery-v1.json` | Manufacturer Data 格式和两端共享测试向量 |
| `windows/src-tauri/src/main.rs` | Tauri 命令组合和退出清理 |
| `windows/src-tauri/src/bluetooth.rs` | WinRT Publisher 和真实状态回调 |
| `windows/src-tauri/src/protocol.rs` | 广播编码和协议测试 |
| `windows/src/main.ts` | 桌面发现页面 |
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

只预览网页：`rtk npm --prefix windows run dev`，地址 `http://127.0.0.1:1420`。普通浏览器没有原生蓝牙桥，按钮会禁用并明确显示预览状态；不能用于证明广播有效。关闭桌面客户端会释放 Publisher，不隐藏到托盘。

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

1. 两设备连接可互访的局域网。Windows 启动 `windows/src-tauri/target/release/linkos.exe`，滚动到“绑定与安全连接”，选择手机可访问的本机 IPv4，开启连接服务。只监听所选地址的 TCP 53317；不自动新增防火墙规则。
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

Windows 正式状态位于 `%LOCALAPPDATA%/dev.linkos.desktop/`：`identity.dpapi` 是当前 Windows 用户保护的私钥，`trusted_devices.json` 仅存公开身份与空业务权限。Android 正式 Room 库为应用私有 `linkos-trust.db`，Keystore alias 为 `linkos.identity.v1`。损坏/丢失时保留文件，服务失败关闭；不要以删除数据、自动重建密钥或放宽校验作为默认修复。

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
