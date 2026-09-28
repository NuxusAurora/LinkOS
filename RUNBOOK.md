# LinkOS 运行与验证

## 当前范围

Sprint 1：Windows BLE 广播与 Android 限时前台扫描。当前停在源码检查点，原生构建、蓝牙运行和视觉效果尚未验证。后续功能尚未实现。

## 目录与入口

| 路径 | 用途 |
| --- | --- |
| `docs/LinkOS_V1_Spec.md` | 审查后的完整 V1 规格 |
| `docs/plans/Sprint_1.md` | 本轮计划、模块职责和验收 |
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

`windows-check` 依次执行前端测试、TypeScript/Vite 构建、Rust 测试；目前只单独执行过前两项。`windows-build` 尚未验证。构建输出：`windows/dist/`、`windows/src-tauri/target/release/linkos.exe`。未配置安装包或签名。

只预览网页：`rtk npm --prefix windows run dev`，地址 `http://127.0.0.1:1420`。普通浏览器没有原生蓝牙桥，按钮会禁用并明确显示预览状态；不能用于证明广播有效。关闭桌面客户端会释放 Publisher，不隐藏到托盘。

## Android 开发环境

JDK 21、Android SDK Platform 36、Build Tools 36.x、Gradle Wrapper 8.13；最低 API 31 / target API 36。
设置 `ANDROID_HOME` 或不提交的 `android/local.properties` 中的 `sdk.dir`。便捷脚本默认使用 `%LOCALAPPDATA%/Android/Sdk`。本机目前只确认装有 Platform 36.1 与 Build Tools 36.0.0；未验证 Gradle 是否能根据现有许可下载 Platform 36。

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
```

脚本运行 `:core:test :app:assembleDebug :app:lintDebug`，Gradle 缓存放在 `.tools/gradle-home`。首次运行需下载 Gradle 与 Maven 依赖。SDK 许可未接受或下载失败时停止并记录原因，不跳过检查。

输出与报告：

- APK：`android/app/build/outputs/apk/debug/app-debug.apk`
- 核心测试：`android/core/build/reports/tests/test/index.html`
- Android lint：`android/app/build/reports/lint-results-debug.html`

Gradle Wrapper 源码来自 Gradle v8.13.0 官方仓库；发行包 SHA-256 已固定在 properties，Wrapper JAR SHA-256 应为 `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f`。

## BLE 验收（尚未执行）

1. 构建通过后，用户重新连接手机并确认继续真机验证；当前用户要断开手机，不继续访问它。
2. 启动 Windows 客户端，公开名称设为 `My PC`，点击开启广播。必须观察真实 `Started` 状态；`Waiting`、`Aborted` 不算成功。
3. 安装 APK、打开 App，在系统提示中授予附近设备权限；拒绝时应显示可恢复提示。无 BLE 或蓝牙关闭时不崩溃。
4. 扫描窗口内看到 `My PC`、Windows 版本、RSSI；中文 `我的电脑` 可测试完整 12 字节边界。
5. 手机持续扫描中停止电脑广播，10 秒后显示“暂未发现”；30 秒扫描结束后显示“上次扫描结果 / 扫描已停止”，不能继续声称实时在线。
6. 测试重复启动/停止、退后台、蓝牙关闭、权限拒绝/撤回和高频重新扫描；后台无无限扫描。
7. 记录设备型号、OS、驱动、结果与截图；不记录手机序列号或个人数据。生成证据放 `artifacts/`，不提交缓存和生成产物。

公共广播可能被伪造；本轮没有 WSS、QR、信任、文件、剪贴板、输入或通知能力。0xFFFF 是内部测试 ID，正式分发前必须更换方案或合法分配。

## 界面参考

本机设计参考：`D:/Code/codex/codex-study/awesome-design-md/design-md/apple/DESIGN.md`，只借鉴中性色、蓝色操作和间距。Toast 使用 `D:/Code/codex/codex-study/awesome-design-md/.agents/skills/transitions-dev/22-toast.md`，保留减少动态效果支持。
