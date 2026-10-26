# LinkOS 可选手机手柄

独立 Windows 进程，只有此 Cargo 项目依赖 `vigem-client`。手机端是 `android/gamepad` 独立 APK，包名 `dev.linkos.gamepad`。主程序的 `android/app` 没有 `:gamepad` 依赖，Tauri 主程序也没有该SDK依赖；两端默认不下载、不自动启动。

用户在各端“设置 → 可选组件”主动下载/安装；手机系统确认后“打开手柄”，可信Wi-Fi电脑已安装组件时点“开始”。双摇杆、方向键、ABXY、LB/RB、模拟LT/RT、L3/R3、选择/菜单。退出、失焦、后台、断线、移除组件及500ms无输入均停止，重连不恢复控制。

Windows 组件依赖已安装的 [ViGEmBus官方驱动](https://docs.nefarius.at/Downloads/)。该驱动[已停止维护](https://docs.nefarius.at/projects/ViGEm/End-of-Life/)，首次需要用户自行在系统中确认安装。LinkOS不捆绑/静默安装或卸载共享驱动。驱动适配仅在此目录，后续替换无需改主程序/手机UI。

在独立输出构建 `cargo build --manifest-path modules/gamepad/Cargo.toml --release`；Android `gradlew :gamepad:assembleDebug :gamepad:assembleDebugAndroidTest`，正式APK必须与主程序同签。`scripts/package-gamepad.ps1` 以同签主APK为参照，将两组件准备为独立载荷并用既有更新密钥签署Windows清单；不上传、不混入主安装包。协议见 `protocol/optional-module-v1.json`，维护见 `.agents/skills/linkos-feature-maintenance/references/phone-gamepad.md`。

当前开发中，下载源尚未发布；缺少载荷显示不可用，不把源码/编译当作已安装或游戏验收。
