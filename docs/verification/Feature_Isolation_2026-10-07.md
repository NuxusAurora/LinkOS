# 功能隔离修复 · 2026-10-07

分支 `codex/feature-isolation`；基线 main `c82d5fff12d6cc574d45bbfbc0d38864c9720935`。用户授权修复本次审查发现的全部相互阻塞问题；未新增远控或手机写回权限。

## 修复与边界

- Android 按 Activity/采集服务实例持有会话，250ms 页面交接；关闭聊天后台仍能使用外设，最后持有者离开才暂停自动连接。用户主动断开/撤销仍立即执行。
- 两端文件创建、写入、同步和提交移出会话锁；取消/断开不等慢存储。迟到资源按原任务清理，不发布到替代连接，不删除他人的同名文件。
- Windows 业务命令使用独立 Hub；外设启动、销毁、磁盘输出和系统检测不占总会话锁。读写分开，输出有超时，撤销与入站读取不会被慢写阻塞。
- Android 合法入站突发使用有界背压；本地拥塞/发送失败视为可恢复运输故障，真实认证/畸形协议仍拒绝。
- 文件、剪贴板可选配置损坏只停用对应功能，保留原件；身份和信任仍严格失败关闭。
- 合法目录响应的完整信封上限65536字节，条目JSON60000字节、50条；仅手机到电脑的目录例外。普通控制、认证及电脑到手机仍4096字节。两端实现、WSS/RFCOMM与协议同步。

## 第一阶段证据

同仓库FIFO **#143**：2026-10-07 10:25:19–10:33:20 UTC，全局独占；结束前清理自己的宿主、AVD、ADB reverse，恢复测试存储app-op，确认构建及设备进程退出后 passed 释放。

| 检查 | 实际结果 |
| --- | --- |
| Gradle `:core:test :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest --console=plain --no-daemon` | core67通过；两APK成功；lint0错误、30Warning/3Hint（依赖升级提示、UseKtx/Compose装箱、ScopedStorage、自签TrustManager、Kapt等，未修改依赖） |
| `npm test`；`npm run build`；`cargo test --manifest-path src-tauri/Cargo.toml` | 前端2通过；TypeScript/Vite成功；Rust48通过、4手动桥接默认忽略 |
| `scripts/dev.ps1 windows-build -BuildOnly`，独立CARGO_TARGET_DIR，jobs2 | 原生桥接器/DLL与release EXE成功；3条既有Rust警告；未覆盖或停止普通客户端 |
| 官方 LinkOS_API36 / emulator-5580，Android16 API36 | PeripheralDeviceTest/PinnedTrustDeviceTest/TransportFailureDeviceTest共7通过；非法条目、未授权目录、断开画面、证书/网络分类 |
| `PeripheralBridgeDeviceTest` + 同源Rust `android_peripheral_host --ignored --nocapture`，动态127.0.0.1端口/显式reverse | Android1、Rust宿主1通过；实际Camera2→固定TLS→传输哈希→Windows文件；聊天后台关闭后的Main→Tools、HOME采集持有；50长文件名条目JSON **14791字节**成功；伪条目拒绝，连接仍存活 |

最终117个源码/协议文件原始SHA在测试前后完全一致；归一LF摘要见 `Feature_Isolation_Source_2026-10-07.json`，用于核对Git行尾规范化后同源。独立工具缓存使用主区便携Cargo/Gradle/JDK；产物全部在本worktree独立target/build，未使用其他任务的构建。

持久交付与原始日志、测试XML、lint、源码摘要、Cargo.lock、JPEG、实际预览截图：`.builds/old-worktree-release-20261016/feature-isolation-preserved/artifacts/feature-isolation-delivery-20261007/`。保存的verify.ps1是本次实际命令记录，其旧临时target位置已清理；复测按RUNBOOK重新分配独立缓存和测试票。截图camera-143.png已人工查看，确认Camera2预览及拍照动作可见；没有Windows原生外设/系统粘贴的视觉验收。

## 未通过的历史尝试

#132/136/139未运行并撤回；#137 core65/66和Rust44/45（测试异常身份断言及重复建目录夹具错误），Android构建/lint与前端通过，修正后#140 core66/Rust47/前端2通过。#140实际拍照已到达电脑，但宿主旧断言期望空授权根，与保留的存储app-op冲突；同轮发现目录发送4KiB不一致，释放后修复并重排#143。

#143首次设备UI/桥接失败：系统自身System UI ANR弹窗挡住应用，debug-143.png证实；保存失败日志，关闭该系统弹窗后，同一源码/两APK/宿主完整重跑7+1+1通过。没有把ADB退出码0或旧失败版本记作通过。

## 第二阶段限制

API36 Camera2为模拟器实际相机栈，不等于实体HAL/OEM成功。图片剪贴板使用prepared-image验证回调，**没有验证Windows OS粘贴**；虚拟摄像头/音频驱动未安装联调。真实蓝牙射频、厂商后台/权限、物理网络拥塞与慢存储须按唯一真机清单集中验收。

## 最终产物SHA256

- `LinkOS.apk`：`0ee65282ebb3f254ca8842d269a09ba24c3e423c9d9e9f34f46d5139b67b464a`，38089883字节。
- `LinkOS-test.apk`：`74672398aec6c4d08e72a7df4127dde8b72f2c46d97aac908e4f8ef2f55264ca`，1225266字节。
- `linkos.exe`：`3cff15b4b2e433ea497d7c8ef7e1fbc72be291f73623d5b70c42abf56576212a`，14518784字节。
- `linkos-media-bridge.exe`：`247505126ac34de2cc83d6ce7a5846a7c337bd938623e7a6d20b35e092fb346f`，35328字节。
- `LinkOSCameraSource.dll`：`31a0abc611f1c16f3e9bf1ee888eb1161ed604375f5a6788ab633bf1fff8947c`，130048字节。
- `received-photo.jpg`：`82c513838f7a6fb617a0b55770fd222f6718044a5de4b098f11e987f0867e271`，59280字节。
