# 安卓后台文件传输系统实时通知（2026-12-01）

实现 `c0a294d7c24119113c490226ccac52fd2063b2dd`，基线 `6327fc599769a835bec9b0c5766f3b1d764400f4`。第一阶段 #1503 被测树 `1c6dbabfbd90483be198535cc3c67b653e00c8d8`。

## 第一阶段

- `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug` 通过。核心 221 项，lint 0 错误。调试 APK SHA-256 `96c071095740b469167c3f01db31bda04f864fd50ab37a3b8de58cd629a8684e`，测试 APK `94e650766941c46d03147d68f6b5d57c2d49df82534b0adf7f0598223c7d5c01`。
- 在官方 AOSP x86_64 `LinkOS_API36` / `emulator-5580`（Android 16，`BE2A.250530.026.D1`）运行 `SystemTransferIslandDeviceTest`、`IslandGeometryDeviceTest`、`IslandBorderDeviceTest` 和 `InAppIslandDeviceTest#transferDecorationFitsExpandedBoundsAndClearsOnTerminalFailure`，共 19 项通过。覆盖用户发起与手动接受的快照、Android 进度样式和请求参数、HyperOS 模板数据、系统拒绝时回退。快照夹具只进呈现适配器，未创建在线设备或发起真实传输。
- #1496 在同一 AVD 桌面实际验证了四边胶囊从通知恢复、展开和收起。该票整体失败，后续通过 AndroidX 常量修正 lint，并调整仪器范围。旧应用内连接岛测试对应的 `ConnectionIsland` 在基线已经没有调用方。本轮复验保留实际传输卡片的装饰测试。#1490、#1493 的编译问题已修正，#1492、#1500、#1502 在等待期间撤回。
- 当前 AOSP 镜像对 LinkOS 返回 `canPostPromotedNotifications=false`，系统设置无对应入口。#1503 验证了 AndroidX 请求数据与实际系统拒绝后的回退。已开放 Live Updates 的 Android 设备和获批的小米签名包的实际上岛、进度更新、点击和结束待 [RD-128](Real_Device_Pending.md#rd-128-安卓系统实时传输通知2026-12-01)。

## 限定解耦

通过。`TransferController` 在现有只读快照标注用户发起来源，业务的可信会话、接收和校验仍由原控制器处理。`ChatService` 持有显隐与销毁，系统通知适配只接收通用阶段和进度，厂商识别与模板独立于窗口和协议。隐藏、终态及服务停止均进入通知清理路径，窗口仍独立处理排字、位置、拖动和输入。ActivityKit 与 WidgetKit 的呈现原则用于压缩摘要，收起态保留阶段与一项关键数值，点击进入原传输详情。
