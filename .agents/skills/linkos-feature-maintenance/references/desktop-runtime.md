# 正式桌面运行时、固定身份与开机恢复

2026-10-20 用户要求修复重启、隔天、更新后设备变成第二条。设计/根因见 `docs/plans/Stable_Device_Identity.md`，版本/票号/实际验证与限制集中 `docs/verification/Stable_Device_Identity_2026-10-20.md`；未记录通过的范围不能称已完成。

## 根因与存储约束

Codex/MSIX 桌面运行时可让逻辑 `LocalAppData/dev.linkos.desktop` 指向包 `LocalCache/Local` 中的另一份状态。`GetPackageFullName` 无包也不能证明没有重定向；仅比较逻辑路径、文件时间或 SHA 可能一直在比较影子副本。#707 证明只设 desktop-app-policy 不足，#708 当前用户交互桌面父上下文 + 同策略才读取实际原 c530 身份；e1 是独立历史影子身份，不能按名称/IP 自动合并、授信或删除。

- `windows/src-tauri/src/desktop_runtime.rs`：Windows 参数编码、内部启动标记、当前桌面 PID/同用户 SID、parent-process + desktop-app-policy 属性列表、句柄 RAII、实际目录校验及 `desktop-profile.lock` 生命周期。只重启自身，无 shell、不提权、不使用其他用户；物理路径不符或锁冲突失败关闭，创建任何私钥前停止。
- `main.rs`：先解析/验证参数；正式启动在任何身份读取前规范化上下文一次，子进程才取得单实例锁。Tauri setup 只解析一次状态目录并持有 profile guard，原 Session/Hub/API/双端更新复用该目录。测试实例继续原隔离目录/锁/loopback，不复用正式身份。
- `identity.rs`、`trust.rs`：原 DPAPI、SPKI、严格信任、损坏/私钥缺失失败关闭不变。此修复不迁移、重新生成或合并两套历史身份，不放宽 pin 或绑定票据。
- 正式安装与后续更新必须从正常用户桌面上下文执行；签名、版本、安装器及文件预算仍归原更新模块。影子安装的版本信息不等于真实日常 EXE 已更新。

## 工具与 API

`scripts/lib/desktop_runtime.py` 与 Rust 使用相同的当前桌面/同 SID/无继承句柄策略。`scripts/standalone-process.py --wait --timeout 120 -- <绝对EXE> <参数...>` 用于已授权安装/维护；默认隐藏启动，不经过命令 shell，不转发调用方句柄。子程序将结果写到明确的输出文件；`--wait` 返回真实退出码，超时不自动重试或终止可能已生效的写操作。

`scripts/desktop-api.py` 将默认正式目录的原请求统一交给正常桌面子进程，校验实际清单路径并使用一次性有界结果文件返回；合并目录句柄可能看似正常，不能只据目录判断。原 loopback、DPAPI/Bearer、无代理/重定向及 body/response 上限保持。显式测试 profile 留在原测试上下文。不要绕过 API 操作产品，也不要把读取私钥当作日常状态 API；诊断只记录公开指纹/路径，不输出密钥或令牌。

## 网络与生命周期

`SessionService::restore_channels_at` 只在开机无地址时设置 `waiting_for_wifi`；组合层每三秒调用 `recover_deferred_wifi`，地址出现后尝试一次原通道启动。手动关闭清除此意图；已运行不重复开服务，存储/身份/端口错误不无限重试，蓝牙不进重试循环，独立蓝牙错误不被 Wi-Fi 恢复清除。平台地址通过已有 `addresses()` 边界输入，测试可注入晚到地址。

Android 自动恢复仍由 `PairingController`、Keystore 和 Room 拥有。已可信恢复不携带二维码 token，因此超过120秒或跨天不会要求重绑；身份/协议/存储错误仍阻止自动重试，用户暂停/通道关闭/撤销保持。

## 验证入口

先按 FIFO 冻结代码；源码变化需释放再修复重新排队。

- Rust `desktop_runtime::tests`：参数/Unicode/反斜线、真实桌面子进程和物理路径、互斥/释放；`session::tests::boot_without_network...` 与 `deferred_boot...` 覆盖延迟网卡、原密钥不变及用户关闭/丢钥拒绝。运行原 session/identity/API 与全回归。
- `py -3 -B scripts/check-desktop-runtime.py`：真实 Windows 子进程、合成 profile、两次启动和参数往返；不读取生产密钥。
- Android core `originalTrustAutomaticallyResumesAfterColdStartAndSeveralDaysWithoutPairingToken`：新控制器及三天时钟偏移，仍同一可信记录和 resume。
- `scripts/identity-resume-device-test.py --ticket <票> --owner <owner> --host-exe <本轮Rust测试EXE> --apk <本轮APK> --test-apk <本轮测试APK> --output <独占证据目录>`：只允许官方 `emulator-5580`，真实 Keystore/Room/TLS，三次宿主进程、手机冷启及一次同APK覆盖安装，独立测试 DB/alias 与错误 pin 拒绝，结束清理。三天是控制器时钟注入，不能称真实隔夜；同版本 install-r 不等于下一版本正式 NSIS/APK 更新。
- 实际正式 EXE 验收须核对桌面上下文下的真实 EXE SHA/版本、实际数据目录、原 DPAPI 与信任权限，观察已认证原手机自动恢复。自然次日、开机/OEM、下一版本正式安装仍进唯一真机清单，不能拿影子文件或构建通过替代。

## 0.2.17 普通电脑实际安装补记

用户授权保留绑定设置更新电脑；#972已通过原API明确check/install一次、实际差分/签名NSIS与正常桌面安装重启，原身份/1绑定/9持久配置及87收件SHA保持。安装后必须同时核对正常桌面物理数据路径、API与安装记录版本、实际EXE与正式NSIS提取摘要，以及update-cache/current-installer.exe与正式完整包摘要；不能仅据launcher PID或逻辑AppData路径判定。备份限当前用户/SYSTEM ACL，收件基线必须使用实际files.received_dir，所有JSON显式UTF-8；原始资料按完成清理规则删除。完整准确证据/限制集中docs/verification/Desktop_Update_0.2.17_2026-10-23.md；原手机离线，不能推广为重连/蓝牙/防火墙UAC通过，无运行源码/协议改变。
