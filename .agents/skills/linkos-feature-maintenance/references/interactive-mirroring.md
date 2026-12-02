2026-11-05 USB 调试模式新增独立宽带路由，原 Wi-Fi 能力判定允许已认证 USB，保留各功能系统确认/权限与断开清理；入口与两阶段证据统一见 [USB 有线连接](usb-wired.md)。手机连接处改为48dp的三项菜单（Wi-Fi/蓝牙/USB），取代旧双 FilterChip；UI 显示实际通道。实体 USB/媒体观感仍待集中。

# 投屏交互、声音与文件交付

2026-10-20已随服务器0.2.6/code9发布，#668打包/更新第一阶段及#670公网载荷核对见Release_0.2.6记录；原交互/App/Explorer/听感仍RD-074–078待集中，发布不代替实体验收。

用户2026-10-20接受[免Root设计](../../../../docs/plans/Interactive_Mirroring.md)及公共API边界。核心d88fe857/集成c0050bf，第一阶段#657及合并媒体剪贴板后的#662/#663适用复验通过，最终桌面反馈/遮挡已验证；实际版本、摘要和结论集中[验证记录](../../../../docs/verification/Interactive_Mirroring_2026-10-20.md)，实体矩阵唯一RD-074–078。不能称为苹果完全等效：手机源App先显式分享给LinkOS，再从电脑镜像文件架拖出；Android锁屏停止，目标App须支持MIME。

## 源码与依赖

- 协议：`protocol/mirror-control-v1.json`、`mirror-audio-v1.json`，Kotlin `MirrorProtocol.kt`/`MirrorAudioProtocol.kt`及Rust `mirror_protocol.rs`/`mirror_audio_protocol.rs`共用向量。只在已认证Wi-Fi控制会话显式请求/回显X-LinkOS-Mirror:1后协商；音频另有当前父会话绑定的签名TLS连接。旧端继续纯观看，BLE不授信。
- Android core `MirrorController.kt`拥有能力、会话/几何/编辑器代际、速率、交付及取消；`ScreenVideoController.kt`只暴露只读绑定并注入结束回调。app `mirror/AndroidMirrorInput.kt`、`MirrorAccessibilityService.kt`、`MirrorImeService.kt`负责系统手势和编辑器；不读/导出界面树、输入框正文。Android 无障碍列表显示「LinkOS控制」，名称来自 `res/values/mirror_strings.xml` 的 `mirror_control_name`。改显示名称时沿用原服务组件，核对 APK 的 manifest 资源引用和系统设置列表。`LinkRuntime.kt`组合所有适配，不让core依赖UI。
- `screen/ScreenVideoCaptureService.kt`唯一拥有MediaProjection/VirtualDisplay；`mirror/MirrorAudioSender.kt`借用projection，`audio/PlaybackRecorder.kt`只拥有AudioRecord，不能停止父projection。原共享声音独立拥有的wrapper仍走原互斥路径，照片预览不协商控制/声音。声音失败不切换麦克风、不更改系统默认输出。
- Android `MirrorFiles.kt`复用TransferController/AndroidFileAccess完成文件，`MirrorContentProvider.kt`仅临时只读内容，`MirrorDeliveryActivity.kt`通知点击后系统分享，`MirrorShareActivity.kt` 仅由普通分享页的“发送到镜像文件架”打开，核对传入的活动镜像会话并要求显式点击发送。系统入口见[设备直发](direct-share.md)。全部在app/mirror；公开收件和临时授权分开，取消不删除正式收件。
- Windows `mirror.rs`纯Hub依赖只读视频绑定；`mirror_audio_sink.rs`注入输出Factory、独立有界工作线程，`mirror_drag.rs`提供Shell IDataObject/CF_HDROP原生复制。`mirror_commands.rs`组合原文件引擎、批次/回执、精确窗口；`session.rs`做签名会话分派，`main.rs`组合。慢文件/COM/音频工作不持Sessions全局锁。`transfer.rs`的tracked handle只取消自己的当前请求，所有终态Engine.clear必须清令牌。
- 窗口`screen-video-viewer.ts`/`mirror-interaction.ts`/`mirror-input.mjs`：只对实际当前可见帧、等比画面内容区操作；菜单/黑边拒绝拖入，失焦/恢复/旋转释放手势，中文组合保留开始时编辑器token。音频时间线由`screen-video-player.mjs`实际绘制回调更新，不能用收包代替显示。
- 本机API由`local_api.rs`严格解码至相同mirror_commands/Hub；契约`desktop-api-v1.json`和`scripts/desktop-api.py`同步。Tauri变更命令只允许当前video-ID窗口，快照隐藏原始文件路径。

## 不可破坏的边界

控制文本≤2048 UTF8字节，帧≤4096，控制≤90/s/队列≤16；精确预算以协议为准。ID/绑定、序号、几何/编辑器token、实际显示时钟都要检查，恢复与锁屏/撤权/断连清指针、音频、批次和窗口画面。输入仅镜像焦点，系统快捷键不全局截取。声音PCM48k/双声道16位、每包≤40ms、独立有界队列，超时/旧代际丢弃，不补播积压。

电脑文件最多20件串行复用transfer-v1校验；内容提供器≤64MiB/件、总≤256MiB/20件、空闲10分钟清理、URI只读，不暴露收件目录/任意路径。commitContent只能当前声明MIME的编辑器，接受只表示“已交给应用，尚未发送”。切换编辑器不转送新App；批次取消带原batch，迟到回执不能完成重试。分享组只开一次系统选择；权限拒绝明确已保存。手机导出不从像素猜文件/遍历App数据，Windows只拖已校验收件，取消不删除收件。

## 更新与验证

先协议/共享向量和纯状态机，再平台适配，最后组合根/窗口/API；新动作不得通过通用Intent或ADB逃逸。修改录音必须复查projection唯一所有权、generation与MONOTONIC时基；修改文件复查取消令牌所有终态、旧batch/旧编辑器拒绝、Provider跨UID只读和TTL；修改窗口检查高DPI坐标、遮挡、组合输入及失焦释放。

按共享FIFO冻结源码后执行Rust/core/Node/Python客户端、TS/Vite、双APK/lint；Android设备入口`MirrorInputDeviceTest`、`MirrorCaptureDeviceTest`、`MirrorBridgeDeviceTest`，独立测试APK UID的`MirrorSourceActivity`提供可验证编辑器/媒体。构建测试场景使用`scripts/screen-video-stream.init.gradle`，它替换androidTest manifest，修改时须在videoStream清单保留普通剪贴板测试页及新增场景，不能只同步默认androidTest清单，宿主`scripts/mirror-device-test.mjs --python <Python> --exe <嵌入前端EXE> --ticket <票> --owner <owner> --out <独立输出> --seconds 20`；600秒按影响选用。必须精确serial、独立test-instance和原生媒体helper，测试前备份/结束逐字节恢复AVD身份/权限/输入法，不覆盖日常安装。复跑从源码重建，不依赖旧临时路径。

#657：Rust10+150、core126、Node33、API客户端3、构建/lint通过；API31/36真实连续手势/Unicode/IME各OK1，API31同projection采集OK1，API36真实TLS/系统授权/原生EXE/跨UID内容与双向原件SHA及20/600秒流程通过。600秒29.326fps、绘制队列≤4、恢复/错误0；本地解码尾部P95 22.3ms仅此段，PCM队列非零不等于听感。实际Explorer拖放、Windows物理输入法、高DPI、多App兼容、OEM后台/网络、声学同步和端到端延迟仍按RD-074–078集中真机验收。适用解耦审查与功能证据分别记录，不把编译或测试场景视作苹果级体验验收。
