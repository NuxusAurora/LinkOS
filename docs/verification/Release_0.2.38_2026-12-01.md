# LinkOS 0.2.38 / Android code41

正式候选 `7bc376e7c9bf698de65d7c63c8ab903c9b05bed5`，基线 `290112d`，包含可信设备直发和蓝牙扫码入口修复。Windows 包内配套 APK 为 code41。公告源见 [0.2.38](../releases/0.2.38.md)。

#1448 验证 Kotlin 214 项、Rust 301 项（另 30 项按环境忽略）、Python 发布与差分 21 项；公告新文件使用 CRLF，Node 首次 38/39。按仓库规范修正为 LF 后，#1449 Node 39/39、Edge 四布局、双 APK、lint 零错误（57 警告、6 提示）通过。API 36 / emulator-5580 从公开 0.2.37 同签覆装，应用内真实差分、公告、更新、系统分享、Android 双向逐字节核对、蓝牙二维码等 9 项通过。Windows 实际安装包签名、签名版本、篡改拒绝、0.2.37 差分重建通过，解包启动的隔离 EXE 显示主界面，API 报 0.2.38。维护边界检查覆盖版本字段、原签名、配套 APK 和唯一公告源。实体按 RD-118/120 和原更新清单验收。

| 载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| LinkOS_0.2.38_x64-setup.exe | 19596804 | a1bab84fd49be790b676022e2627f28c2a0b213eecb8d000579fd871a1558829 |
| LinkOS.apk | 41479719 | 98cf65b8e0e4406cad403e9174737fd12483fefb201515d2e9c6741f332ede9d |
| windows-from-0.2.37.ldp | 19553520 | 9eda6cb0d5e45c27ea921108d6055b5d27135350a142e8543bac8a30596014ef |
| android-from-0.2.37.ldp | 956550 | b9ab54548c920d665a804461a53e8c1884b9c2d5300afa3e037ab94f23461a02 |
