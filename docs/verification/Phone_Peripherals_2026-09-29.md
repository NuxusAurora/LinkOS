# 手机外设与只读目录验证（2026-09-29）

## 结论与候选

第一阶段在测试票 **#97** 通过，清理后于 `2026-09-29T14:33:52Z` 释放。正式功能源码与 #95 一致，因此复用 #95 的自动回归、构建、原生源和真实 Windows EXE 界面证据；#97 重新执行最终 Android 仪器用例及实际照片桥接。提交前另清理 6 份引入的微软示例源码的行尾空白，空白归一后与被测文件完全一致，没有新增行为变更或重新运行测试。第二阶段尚未执行，不能将本轮结果解释为真实系统摄像头、麦克风或剪贴板粘贴已经验收。

- 工作区 `C:/Users/jacky/.codex/worktrees/phone-peripherals/LinkOS`，分支 `codex/phone-peripherals`。
- 基线 main：`5d04a0faa0fcfe9387a56b443f0dd15d9fbb727d`。
- 实现提交：`738083cf38593cdae1bd41674dfe1b975771ede6`；第一阶段通过并释放后提交实现，再以独立文档提交登记 [RD-036–038](Real_Device_Pending.md)。main 合入票另外绑定完整候选，不以测试票代替。
- #97 冻结摘要：247 文件，SHA-256 `b7f81672a99cf70fd122c3dd8b5de6cc1f9c24cf810e4435d629ae91db19b587`，记录 `artifacts/phone-peripherals/candidate-7.json`。
- 被测运行与构建输入摘要：185 文件，SHA-256 `84bc234239a779fee03d161a5c0ea4ca5b29abc1b15c166b8d6814c3f121f45a`，逐文件记录 `artifacts/phone-peripherals/runtime-hashes-97.json`。释放后的交接与指导补充属于文档变更。
- 提交前静态检查发现上游示例有行尾空格及末尾空行；仅清理 6 个原生源码文件，逐文件比较去行尾空白/统一换行后的全部内容相等，其余 179 文件的原始字节摘要一致。原件及前后摘要见 `pre-whitespace-source/`、`whitespace-normalization.json`。最终 185 文件摘要 `e19f73494eb63fd6c4fc85334a413e4283626e19f450a2404d91e0ec51273c56`，算法为排序紧凑 UTF-8 JSON 路径→文件摘要映射的 SHA-256，见 `runtime-hashes-final.json`；不将格式整理描述为新一轮测试。
- #95→#97 仅修改两份 Android 仪器测试（FolderFailure 断言、稳定截图、显式 Unit）和验证文档；Android 正式源码/core、Windows/Rust/native/frontend、协议均未改变。
- 原始日志、截图、摘要保存在本 worktree `artifacts/phone-peripherals/`（忽略目录）；发布输出隔离在 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/`，APK 在本 worktree `android/app/build/outputs/apk/`。

## 本地 main 合入记录

- 合入票 **#98**，owner `phone-peripherals-20260929`，`2026-09-29T14:50:18Z` 取得 active/ready，`2026-09-29T14:52:12Z` passed 释放。票绑定候选完整 SHA、来源分支/worktree、目标 main checkout、申请时 main SHA、第一阶段证据和 RD 条目。
- 持票重查 main 为 `5d04a0faa0fcfe9387a56b443f0dd15d9fbb727d`、候选为 `2686e99e22e82f19213fdc6830b6ea044b463853`、双方 checkout 干净、main 为祖先；最终 185 运行文件与提交前摘要一致。没有活动 cargo/rustc/原生桥接/预览进程。普通 EXE PID 31132 使用独立 `.builds/pairing-key/` 产物，Codex 工具内核与既有 A 模拟器均保留，不依赖待合入源码。
- 在 `D:/tool/LinkOS` 执行 `git merge --ff-only 2686e99e22e82f19213fdc6830b6ea044b463853`，退出 0；main 恰为候选，工作区干净。Git 操作已结束后记录并释放；没有 push、部署或新增测试。
- 原始记录在设计 worktree `artifacts/phone-peripherals/main-integration-98.json`。第一阶段范围仍为 #97 / 同源 #95 与本文件列明的空白整理核对；第二阶段 RD-036–038 仍待用户集中验收。
- 后续 **#99** 仅静态维护 `HANDOFF.md`、`RUNBOOK.md` 和本文件，记录已完成的合入；其文档提交不改变运行源码/产物，不增加测试通过范围。合入 SHA 为本次时间点，后来 main 的其他提交不能自动继承本轮证据。

## 静态、构建与自动回归

| 范围 | 实际结果 | 票号与证据 |
| --- | --- | --- |
| TypeScript / Vite / 前端回归 | 编译成功，2 项通过 | #95，`frontend-95.log`；正式 Tauri release 构建退出 0，`windows-build-final.log` |
| Rust release 回归 | 36 passed，0 failed，4 ignored | #95，`rust-95.log`；忽略项未作为自动通过，照片宿主在 #97 单独执行 |
| Kotlin core / Android 构建 | 61 项通过，11 份 JUnit suite 无失败；应用/仪器 APK 与 lint 成功 | #95，`android-check-95.log` 与构建日志、core/build/test-results |
| 原生 COM 源 | 显式加载 DLL/激活源/属性/描述符/JPEG 缩放/无图及过期黑帧通过，进程退出 0 | #95；同源早期成功输出 `native-93.txt`；无需注册 COM，不证明会议软件识别成功 |
| Windows 真实 EXE | 隔离实例展开、刷新与组件检测正常；无手机时动作禁用；未安装组件时显示提示 | #95，`windows-native-95.png` / `.txt`；无模拟 IPC |

主要命令（在设计 worktree，使用项目便携工具链）：

```powershell
rtk proxy cargo test --release --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml
rtk proxy powershell -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
rtk proxy powershell -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
rtk proxy D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/linkos-native/linkos-media-verify.exe <发布DLL> <本票JPEG>
```

Rust 使用 `CARGO_BUILD_JOBS=1`、`CARGO_BUILD_PIPELINING=false`、`RUST_TEST_THREADS=2`，构建和虚拟机顺序执行；`CARGO_TARGET_DIR` 为上述隔离目录。原生 helper 实际只发现 Realtek 物理播放端，Rust 适配器没有向 UI 提供该端；本轮未安装音频驱动、注册摄像头或重启系统。

## 第一阶段：虚拟机与照片桥接

- 目标：`LinkOS_API36_B` / **emulator-5582**，AOSP x86_64 / Android 16 API 36，1080×2400；启动参数含 `-gpu software -memory 2048 -cores 2 -no-window -no-audio -no-snapshot-load -no-snapshot-save`。所有 ADB 操作显式 `-s emulator-5582`，没有操作真实手机或既有 A 模拟器。
- #97：`PeripheralDeviceTest` 2、`PinnedTrustDeviceTest` 2、`TransportFailureDeviceTest` 3、`TrustMigrationDeviceTest` 1、`ModuleNavigationDeviceTest` 所选 2 方法，共 **10 项通过**，`emulator-smoke-97.log`。未执行历史 keyDialog 方法。
- `PeripheralBridgeDeviceTest` **1 项通过**、Rust `android_peripheral_host` **1 项通过 / 退出 0**，`bridge-97-android.log` / `bridge-97-host.log`。初次 boot 未完成时设备 offline，没有启动用例；等待 boot_completed=1 后正确安装与运行，保留 preboot 日志。
- 实际 Camera2 打开模拟器相机；手机界面确认后明确点击快门，JPEG 通过固定证书 TLS 和既有文件接收器进行 SHA-256 校验与原子落盘。模拟器预览是像素测试图案，不能证明物理相机画质、方向、音质或厂商后台行为。
- JPEG：`bridge-97/Received/LinkOS_1790692208482_468590.jpg`，59280 字节，SHA-256 `98caf9dc4267e653d2b2ffddbfe0ca4b5d569c047a91ee7c53c635447f969331`。
- Rust 宿主的 PhotoAccess 测试适配器实际解码图片并记录提交回调，**没有写入 Windows 系统剪贴板**。原生图片预处理另有真实 JPEG/损坏文件/无效 HWND 回归；系统图片/文件粘贴留待第二阶段。
- 目录桥接验证了未授权时 roots 为空、伪造 entry 被拒绝及撤销/停止清理。实际 SAF 提供器的授权、多目录、分页、大文件、撤销及文件打开/电脑另存完整流程留待第二阶段。

宿主运行方式：

```powershell
# 设置 LINKOS_BRIDGE_OUTPUT 为本票独立目录，LINKOS_BRIDGE_PORT=0
rtk proxy D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/deps/linkos-5ff89d8c310fcecf.exe android_peripheral_host --ignored --nocapture --test-threads=1
rtk proxy adb -s emulator-5582 reverse --no-rebind tcp:49842 tcp:49842
```

本票实际 endpoint 为 `wss://127.0.0.1:49842/linkos`。使用宿主生成的私有 QR（未输出内容）复制到仪器应用 `files/peripheral-qr.json`；完成后写宿主目录 `done`，等待宿主正常退出 0。动态端口后续以实际 endpoint 为准，不更改 QR 主机字段。

## 界面证据与限制

- `android-disconnected-96.png`：稳定渲染后断开界面，设备/授权说明及禁用共享入口可见。
- `android-camera-97.png`：真实 Android 界面与相机预览、隐私绿点、停止/取消/快门按钮均可见；下方共享目录可滚动。没有将空白的 `android-disconnected-95.png` 计为通过。
- `windows-native-95.png`：实际 Windows EXE 手机工具面板与缺少系统组件提示；检查了展开、刷新、无手机禁用状态。
- `windows-tools-wide.jpg`：浏览器宽面板实际预览；720×620 的 DOM 宽度无横向溢出，但缩放截图发生捕获异常，**最小窗口完整视觉仍待验证**。
- UI 采用项目既有风格；实际读取 ios-hig-design、widgetkit、activitykit、avoid-ai-design 与 transitions-dev，落实信息层级、尺寸适配、明确启停状态、惯性展开、减少动态效果及可访问性原则；不把编译/DOM 检查当作完整视觉或动效验收。

## 清理与冻结核对

- owner：`phone-peripherals-20260929`。#97 测试宿主 PID 24740 正常退出；本票 reverse 49842 移除并核对为空，私有宿主身份/QR 删除，验证图片和结果保留。
- B 模拟器 PID 30056 已 force-stop 应用并 emu kill，模拟器与自有清理 helper 结束；#95 隔离 Windows EXE PID 52268 通过测试实例 stop-request 退出；浏览器页关闭并恢复 viewport，预览服务器端口 1427 已关闭。
- 最终进程检查只保留既有普通 EXE PID 31132、A 模拟器 PID 33084 / qemu 32460；没有终止他人进程。49842/1427 无监听。
- 仪器删除了本票确切文件名的 MediaStore 照片和测试可信设备。最终冻结检查没有源码变化，清理后 #97 passed 释放。

## 最终产物 SHA-256

完整路径与大小见 `artifacts/phone-peripherals/outputs-97.json`。

| 产物 | SHA-256 |
| --- | --- |
| app-debug.apk | `2f4c56490fd5a0875fe8a8fbf3f4f114217ea9b60dceed2d0259f2fd76664537` |
| app-debug-androidTest.apk | `018a3c275c9fe254bf300cc962aa3bf3037845f46d263ba06dc722964d1543fe` |
| linkos.exe | `31070e43566740c5655db100f420b1a53a09c631a734e9a0909a02008e8f08d9` |
| LinkOSCameraSource.dll | `13eeacdacff7d7786ae586111c818e846bc4385144fad1178baec1c12a8ff448` |
| linkos-media-bridge.exe | `1d0f69c8dfb728665a19383f55d8f5657aa0817c902bf9d70897456fbe4142f6` |

## 中间失败记录（保留，不计完整通过）

- **#91 failed**：Kotlin/lint/前端通过；原生断言通过，但提前卸载 DLL 导致退出 AV，已修正 MF 队列和源关闭后卸载。PowerShell stderr 重定向中断 Rust；清理后释放。
- **#92 failed**：原生退出 0、AVD 8 项通过；并行编译发生 `memory allocation of 2096640 bytes failed` 及 core 元数据错误，Rust 回归未执行。独立 rustc 探针正常，工具链 rustc/cargo 1.98.1；改为单任务关闭流水线、顺序构建。续接确认本票进程结束后释放。
- **#93 interrupted**：正式 Tauri/前端/原生通过；发现目录响应必须按 JSON 转义后的字节量分页，清理后撤票修改；未完成第一阶段。
- **#94 failed**：Rust 35 通过、1 失败、4 忽略；夹具丢弃外设通道 receiver 导致 Closed，修正为保留并断言实际请求。未运行 Android；清理后释放。
- **#95 failed**：Rust36/core61/前端2/构建/lint/原生/实际 EXE 通过；AVD 9 通过/1 失败（旧断言不接受新 FolderFailure）。空白截图无效；更新仪器断言及稳定截图等待，正式源码不变；清理后释放。
- **#96 failed**：AVD 10 通过且稳定断开界面可见；照片仪器在 JUnit 初始化时因协程推断非 void 返回失败，未进入相机/传输。改为显式 Unit；reverse57133、宿主/B39680、身份/QR 清理后释放。

## 依赖边界与第二阶段

core 协议与状态机不依赖 Android/UI；系统适配器由 LinkApplication 注入；Windows 会话授权与接收器通过 request/transfer ID 关联，UI 仅命令与只读快照；桥接组件不依赖 UI。公开目录使用每电脑独立 READ grant 和会话能力 ID，电脑编辑另存本地，无远程写入口。当前沿用单文件串行传输引擎，媒体流需要 Wi-Fi，会话撤销/权限撤回均检查实际活动状态。

系统摄像头注册及会议使用、已签名音频驱动/音质/延迟、手机物理传感器/方向/后台限制、Windows 图片与文件粘贴、文件关联打开、SAF 完整授权/分页/大文件/撤销及电脑另存均待用户集中真机验收。唯一状态登记在 [Real_Device_Pending.md](Real_Device_Pending.md)；不复用历史设备通过证据作为本轮成功。
