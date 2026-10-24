# Wi-Fi 传输窗口优化（2026-10-24）

基线 main `328f348`，分支 `codex/transfer-window`，worktree `C:/Users/jacky/.codex/worktrees/transfer-window/LinkOS`，独立输出 `D:/tool/LinkOS/.builds/transfer-window-20261024`。用户明确授权优化吞吐；范围和解耦约定见 [设计](../plans/Transfer_Window.md)。

实现 `d2735f8b58c497eab228511b6cc7032702b23622`，第一阶段 #1050 已通过并释放；实体统一 RD-097 待用户集中真机测试。后续日常双端已由#1058同版本本地覆盖，见[安装记录](Transfer_Deploy_2026-10-24.md)；未发布或推送。

## 验证目标

- Kotlin/Rust 同一 ACK 边界向量；双端窗口上限、累计确认、尾块/空文件、非法 ACK、旧模式、取消/断线、SHA 失败与存储回滚。
- Rust 实际双引擎 4MiB、每次 ACK 处理额外 10ms 的受控延迟基准，比对相同文件的新旧耗时/ACK 数；此环境不代表实体网络。
- TLS upgrade 精确值/缺省/未知值/媒体隔离及未认证不能附着业务；Android core、双 APK 与 lint。
- 官方 Android 16/API36 x86_64 `LinkOS_API36` / `emulator-5580`，真实 TLS 签名认证、明确新能力协商、双向各 100MiB、最终 SHA-256。

## 第一阶段 #1050 结果

- `cargo test --offline --locked --manifest-path windows/src-tauri/Cargo.toml --lib -- --nocapture`：10 通过。传输/会话实际在 bin 目标，因此另执行同参数 `--bin linkos`：236 通过、23 个显式忽略设备主机/专项用例；窗口、旧模式、错误确认、实际 TLS header 精确/缺省/未知值/媒体隔离均通过。
- `android/gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=2 --console=plain --init-script ../scripts/screen-video-stream.init.gradle`：Kotlin 158 通过；双 APK/lint 成功，保留已有 deprecated 等警告。
- 官方 Android 16/API36 AOSP x86_64，`LinkOS_API36` / `emulator-5580`，本轮启动并关闭。`scripts/sprint3-device-test.ps1 -Serial emulator-5580 -SkipBuild`：实际客户端协商窗口、TLS 签名认证和真实 Android 存储双向100MiB，`TransferDeviceTest` **OK (1 test)**。手机→电脑3614ms / 27.6702MiB/s；电脑→手机3842ms / 26.0281MiB/s，最终字节/SHA一致。这是模拟器/ADB reverse 链路，不是实际 Wi-Fi 测速。
- Rust双引擎同一4MiB文件，每次ACK处理人为追加10ms：旧模式1652ms/64 ACK，新模式401ms/16 ACK，约4.12倍。只检查累计确认带来的处理收益，不是无线RTT模型或500Mbps保证。
- 模拟器PSS基线70078KiB、采样峰值176576KiB，含测试/应用运行时分配；不把1MiB协议在途上限等同进程内存上限。

环境复用 `D:/tool/LinkOS/.tools/cargo`、`.tools/rustup`、`.tools/java/jdk-21.0.12.1+1`、`.tools/gradle-home`；`CARGO_TARGET_DIR=D:/tool/LinkOS/.builds/transfer-window-20261024/cargo-target`，DEV/TEST debug=0、incremental=0。Android build位于本worktree；设备原始输出位于本worktree的 `artifacts/sprint3-device/emulator-5580`。首次Android日志目录不存在，命令未执行，目录就绪后原命令成功；首次模拟器启动外层PowerShell引号错误发生于启动前，随后正确启动一次，未重启ADB或操作实体。

关键摘要：100MiB文件SHA `a772570f573ad404b04ac683c258453061bbe0c7f74f44dd49f677c7599bdea2`；APK SHA `08451a46b6aa760baf390faf12fb0077b2588dccc30567b54d9723048e17bb71` / 39384519字节；测试APK SHA `be2fe21c62b40c1e01ef575aed3b7e048c0c3d47893c32a435fa289e50be47d4` / 2370112字节。冻结源清单SHA `fcd6fb7c55e6736b9c38be42bafbd399e3a16fd37afec6f521304b1a059bcc61`，结束核对无变化。

## 结构审查与限制

主代理依 `requesting-code-review` 读取相对基线的完整变更及适配/路由/存储调用链，未留需修复的问题。解耦检查**通过（限本轮）**：纯ACK规则不依赖UI/业务；适配器仅提供能力；Engine独占偏移/流/生命周期；原媒体、相册和剪贴板复用传输，队列有界、最终SHA/commit/complete及授权不变。

第二阶段 RD-097：真实Wi-Fi吞吐、新旧端混搭、蓝牙及厂商后台/混合业务待用户集中真机测试；不借历史结果通过。无UI改动，不新增视觉验收结论。

## 同步、合入与清理

测试期间main由328f348前进至093bb49，仅发布交接文档变化。保留双方交接/发布和RD条目，三个文档冲突已按实际状态逐项解决。#1052同步复核通过：相对d2735f8的 `android/windows/protocol/scripts` 全部运行输入无差异；Rust窗口过滤13、Kotlin窗口/协议/媒体10通过，双APK/lint/API36复用#1050同源证据。受控基准复跑1161→359ms，约3.23倍，说明绝对耗时受主机负载影响。合并提交 `1ad49285b15b26af73af39516079d2a8e000e146`；无新增功能代码，实体版本仍d2735f8。

#1054将main从 `093bb49446cc74dd2b9e61a6885cfc43367256a5` 精确快进至候选 `1fdbc4f03221adf5548bdbdbed28acef02996831`，核对指针/干净状态及全部运行输入与#1050/#1052一致后立即释放。#1056仅静态文档收尾，不增加实体或视觉结论。原开发轮不推送、不安装日常、不发布；后续#1058双端本地覆盖见上述安装记录，新模式仍须同一可信Wi-Fi会话。

合入后核对精确绝对路径、无Git跟踪内容/重解析点及活动进程依赖，已删除8330文件、2140200063逻辑字节：`D:/tool/LinkOS/.builds/transfer-window-20261024`，以及该worktree下 `artifacts`、`android/.gradle`、`android/.kotlin`、`android/app/build`、`android/core/build`、`windows/src-tauri/gen`，逐项确认不存在。全部任务安装包/100MiB夹具/原始日志报告与源摘要清单已删除，不再可用；只保留本文关键摘要和源码配方，后续验证须重建。共享工具依赖、生产身份/收件及日常安装保持。

Codex管理归档调用返回 `The task's primary checkout cannot be removed.`，故源码worktree及其Git登记保留，未绕过保护手动删除；工作区保持干净，生成物已清空。自身workbook活动条目结束移除，保留其他任务记录。
