# Android 系统分享直发

从浏览器、相册或文件管理器的系统分享菜单选择「LinkOS 发送到设备」。文本进入聊天，文件进入普通收件。确认接收设备和内容后显式点击发送，每批最多 20 个文件。现有系统分享组件保留 `relay/TaskRelayActivity.kt` 的 Android 注册名，Activity 只处理 `ACTION_SEND` 与 `ACTION_SEND_MULTIPLE`。

- `ShareInput` 解析 EXTRA_STREAM、ClipData 或 EXTRA_TEXT。文件须为带临时读授权的外部 content URI，校验文件名并显示预览。核心 `SharedWebLink` 从浏览器的标题与正文中提取单个合规 HTTP(S) 链接，其余合规文本作为普通消息。URL 向量是 Android 单元测试资源 `direct-share-urls.json`，网络继续使用 chat-v1、transfer-v1。
- `DirectShareModel` 管理这一次分享的临时 URI、前台生命周期、旋转和批次取消。接收设备来自已绑定列表，重连走 `PairingController.resume`，聊天与文件控制器在发送前校验实际认证的设备 ID。文本送达取原 ACK，文件逐件等待完成，取消只清理本批正在发送的文件。部分完成后提示重新分享剩余文件。
- 投屏活动期间可以选择「发送到镜像文件架」，内部 `MirrorShareActivity` 独立校验当前镜像会话。系统「LinkOS 共享剪贴板」入口独立。
- 电脑通过原聊天和收件界面接收。Windows 本机 API 用 `GET/POST /v1/chat` 读取或发送聊天文本，文件继续走 `/v1/files` 及其子接口。

按测试队列运行 Android 核心、双 APK 和 lint，在 API36 运行 `DirectShareDeviceTest` 及 `DirectSharePeerDeviceTest`。电脑联调使用隔离 Rust 测试宿主 `android_direct_share_host` 与 `scripts/direct-share-device-test.py` 校验真实 TLS 中聊天 ACK 和 PDF/PNG 收件 SHA。命令见 [RUNBOOK](../../../../RUNBOOK.md#android-系统分享直发)。实体机与 OEM 分享菜单见 [RD-120](../../../../docs/verification/Real_Device_Pending.md#rd-120-android-系统分享直发及双向收件)。
