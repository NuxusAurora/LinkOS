# 新版本构建交付 · 2026-10-07

用户要求“构建新版本”。本轮从 `D:/tool/LinkOS` 的干净 main 构建已有代码，无新功能设计、源码/依赖修改、版本号递增或远端推送。时间按 America/Los_Angeles；构建开始 18:23:55 PDT，产物回执生成 18:33:08 PDT。

## 来源与范围

- 源码 HEAD：`c82d5fff12d6cc574d45bbfbc0d38864c9720935`，包含 Wi-Fi 物理网卡过滤实现 `1786c1f`。
- 对 Git 跟踪的 `windows/`、`android/`、`protocol/`、`scripts/` 逐文件 SHA256，以排序 JSON 计算输入摘要：`806c1428f7d1b3a8b1667dc1c428f1b4936de0ca612fae62ba1052b7889cb6ee`。构建前后逐文件摘要完全相同；文档提交不改变这些构建输入。
- 应用版本两端均 `0.1.0`；Android `versionCode=1`、min API31 / target API36，Debug 签名。Windows 为无安装器、无签名的 release EXE，原生组件不自动注册。
- 宿主：Windows 11 企业版 `10.0.26200`；项目便携 Rust MSVC/JDK21、Gradle8.13、Android Build Tools35.0.0。Rust 构建设 `CARGO_BUILD_JOBS=1`、`CARGO_BUILD_PIPELINING=false`。
- 已读取工作登记、功能维护的开发工具指导、队列/worktree规则、完成验证和交接技能；Android 缓存失败按 systematic-debugging 定位。没有 UI 源码改动或视觉验收。

## 构建与恢复证据

1. FIFO #164：`scripts/dev.ps1 windows-build`，清除继承的 `CARGO_TARGET_DIR`，按日常流程覆盖主工作区固定输出。原生 DLL/桥接器/验证器、TypeScript/Vite、Tauri release 成功，Rust应用编译2m36s、3项 unused/dead-code warnings。普通客户端实际 PID15964，路径正确、`Responding=true`、`MainWindowHandle=262442`。为释放资源和后续文档维护停止该实例。
2. 同票 `scripts/dev.ps1 android-build` 首次退出1：`:app:mergeLibDexDebug` 的 `DexingNoClasspathTransform` 将旧 `C:/Users/jacky/Documents/ChatGPT/New project 7/android/core/build/.../ComputerStore.class` 与当前 D 盘输出混用，报不同根路径。只读搜索同时发现项目执行历史及 lint/kapt 生成文件残留旧根路径。停止自己的 Gradle/Kotlin守护进程后，#164 如实 failed 释放。
3. FIFO #165：将本项目生成的 `android/.gradle/8.13`、`android/app/build`、`android/core/build` 移入 `D:/tool/LinkOS/.builds/new-version-20261007-01a1191a/quarantine/`，保留源码与共享 `.tools/gradle-home` 下载缓存。重新执行原 `scripts/dev.ps1 android-build`，55项任务全部执行，2m7s，退出0；此前 DEX 失败步骤成功。lint XML：0 errors / 31 warnings / 3 hints。
4. `apksigner.bat verify --verbose` 退出0，APK v2签名校验通过；`aapt dump badging` 核对包名 `dev.linkos.app` 和上述版本/API。复制至稳定交付路径，核对源码输入不变及下列产物摘要。
5. 自己的 Gradle与Kotlin守护进程已停止；确认无构建进程后，核对绝对路径并清理本任务隔离缓存。#165 passed 只代表此次编译/产物范围，随后 #166 按纯文档维护规则静态核对和本地提交。日常普通客户端最终启动状态以本地 `desktop-final.json` 为准。

原入口命令均加本机 `rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File` 前缀，从仓库根目录执行。完整命令范围、owner和前后状态在同仓库 FIFO 数据库中，owner为 `build-01a1191a-20261007`。独立 TEMP/TMP 位于上述任务缓存；构建必须使用的固定 Rust输出、前端dist、Android输出和Gradle home已在workbook登记并取号串行。

## 产物

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| `.builds/phone-peripherals/cargo-target/release/linkos.exe` | 14256128 | `37a8944c49e46e8e493b4458001736f7c0a9cdd1db60ade2174dff24959f7731` |
| 同目录 `linkos-media-bridge.exe` | 35328 | `859a41d42780872c6ad4955e8f9fb90d706e5a5b3279a7eb29bf3f5275f01bbd` |
| 同目录 `LinkOSCameraSource.dll` | 130048 | `9a33468ba4e72480d3349c8d1dcb364f365cfb12789a1a0786b7664e4fc1ddc4` |
| `artifacts/new-version-20261007/LinkOS.apk` | 37815907 | `9ead37e55859e3aa0e21a515f968a0d09ddbe36e9c628ac60ad0277512e032aa` |

持久原始证据位于 ignored `artifacts/new-version-20261007/`：`source-before.json`、`receipt.json`、`SHA256SUMS.txt`、`windows-build.log`、`android-build.log`、`android-build-retry.log`、lint报告、`apk-signature.log`、`apk-badging.txt`、普通进程记录。APK和这些生成证据不进入Git；本文件保存可供后续追溯的摘要。

## 验收限制与后续

- 静态/构建：Windows原生、前端、release；Android核心测试类编译、Debug APK、lint及签名检查通过。
- 第一阶段虚拟机/自动回归：本轮未执行。`android-build` 的 `:core:testClasses` 不运行测试，不能继承旧票作为本轮通过。
- 第二阶段真机/视觉：本轮未安装、测试或预览；实际普通电脑进程启动只证明可启动/响应。手机权限、OEM相机、蓝牙/网络、组件驱动和UI仍按既有 `Real_Device_Pending.md` 集中验收，本次构建不改变条目状态。
- 没有修改用户身份、配对数据、手机endpoint、系统默认设备、驱动注册或旧项目目录。后续安装/设备操作显式选择目标并重新取号。
