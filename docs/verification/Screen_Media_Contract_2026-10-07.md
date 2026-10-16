# 视频第2步 · 独立媒体契约

2026-10-07，用户“下一步开始”承接视频计划。同一 `codex/phone-screen-mirroring`，起点 `587d65c614a4d22b2ac86658704e737777a4ac4f`；main仍 `c82d5fff12d6cc574d45bbfbc0d38864c9720935`。实现 `b00c50ae19ca496899f51655d02f7d4f2bfd7dfb`，第一阶段票 **#150 passed** 并释放。没有接入正式持续媒体通道，没有改变采集、界面或正在运行的客户端。

## 实现

`protocol/screen-media-v1.json`、Kotlin `ScreenMediaProtocol.kt`、Rust纯库 `lib.rs` / `screen_media.rs`：独立video_*协商/配置/停止/关键帧控制和64字节LPSV包头，拒绝混版、重复/额外字段、错会话/请求、重放、乱序与超限。配置独立承载SPS/PPS、方向和无B帧要求；代际从1精确递增，每代序号从0、PTS严格递增，首帧必须IDR。协商选择只能收窄能力。

每块最多60,000字节，每访问单元最多2 MiB；只有一个未完成单元、连续offset、完全一致的片元数据。500ms从首片起算且不续期；错误/超时清空残片，必须新代际配置+IDR恢复。旧本地transport handle不能修改当前流。正式适配器负责系统每次授权和认证连接：包中的binding/id不能授信，停止/撤权/断连须销毁assembler。

NAL只检查包络/头和最多256条，不证明熵编码码流或SPS真实尺寸有效；第3步必须验证codec支持、实际输出尺寸和有界decoder队列，并在同一有序媒体流先交付配置后交付首帧。不能把两条连接的发送顺序当作到达顺序。本轮不注册生产会话分派，不重用现有JPEG字段，不自动降级绕过权限。

## 第一阶段 #150

| 层级 | 实际结果 |
| --- | --- |
| Rust纯库 | 5项通过：共享控制/协商、包往返、状态轨迹、2 MiB关键帧和非法NAL/API预算；未运行原生窗口/生产流 |
| Kotlin/JVM | core75项，0失败/错误，其中本轮5项。suite含旧JPEG候选回归，不因此验收其性能 |
| Android构建/lint | 两APK成功；lint0错误、34 warnings。未安装物理手机 |
| 官方AVD | LinkOS_API36_B / emulator-5582，Android16 AOSP、API36配置；ART同源向量为 `OK (1 test)`。fingerprint为 `Android/sdk_phone64_x86_64/emu64x:16/BE2A.250530.026.D1/13818094:userdebug/test-keys` |
| 向量 | 5有效/39非法控制、7协商、19包头/分片、26状态轨迹，覆盖超时、代际/旋转、重放/乱序、PTS回退、旧会话无修改及清理 |
| 源码 | 7份新增源码/契约测试前后摘要一致；11份旧修改与3份未跟踪文件摘要全部不变；只提交本轮新增文件 |

持久证据 `D:/tool/LinkOS/.builds/screen-media-contract-20261007`：rust/android/device-150日志、AVD日志、source-before/artifacts/summary JSON、lint.xml和两APK；[本轮源码摘要](Screen_Media_Contract_Source_2026-10-07.json)。复用本设计 `.builds/phone-screen-smooth/cargo-target` 的debug测试缓存，未覆盖release；Gradle依赖缓存为 `.tools/gradle-home`。app/core build在本worktree；两APK含磁盘保留的未通过JPEG候选，仅作为本次协议仪器产物，不作为正式客户端交付。

先按共享FIFO取号；配置项目portable Cargo/Rustup/JDK21、SDK、GRADLE_USER_HOME和本设计隔离target，从worktree执行：

```powershell
rtk proxy cargo test --offline --manifest-path windows/src-tauri/Cargo.toml --lib
# android目录
rtk proxy .\gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --console=plain
# 同票启动B、boot_completed=1后，显式目标安装两APK
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 install -r android/app/build/outputs/apk/debug/app-debug.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 push protocol/screen-media-v1.json /data/local/tmp/screen-media-contract-150.json
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 shell run-as dev.linkos.app mkdir -p files
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 shell run-as dev.linkos.app cp /data/local/tmp/screen-media-contract-150.json files/screen-media-v1.json
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 shell am instrument -w -r -e class dev.linkos.app.screen.ScreenMediaDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

结束删除设备两份向量，force-stop自有app/test并 `adb -s emulator-5582 emu kill`；最终emulator/qemu无进程。一次清理预检getprop遇到ADB5037超时，后续同目标命令成功、模拟器确认退出；没有kill-server/restart或真机操作。本轮Gradle daemon停止，构建/测试命令均退出。没有EXE/媒体监听/reverse，普通PID6744保留。

## 解耦复查与限制

本轮范围通过：纯模块只依赖标准库/JSON，无UI、MediaCodec、网络、生产Controller/Hub引用。协商是值函数，assembler独占残片/序号，local transport由适配器传入，时间是调用参数，输出所有权移交调用方。追踪configure/accept/expire/close、错误和旧会话路径，无共享全局可变状态或无界缓存。生产适配器仍须提供真实授权、认证和销毁生命周期；`close()`只关闭当前代际，不能替代断连时销毁对象。

无UI修改，本轮无视觉/动效验收。正式推流/TLS身份媒体连接、真实codec与输出尺寸、拥堵/静态活性、方向切换、10分钟及Huawei/LAN仍未验收。旧JPEG性能失败保持。RD-043只补本步前置证据，首版真机待测版本不改；第3–6步通过后再登记正式视频版本。未合入main、未替换程序、未推送。
