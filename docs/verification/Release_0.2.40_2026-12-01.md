# LinkOS 0.2.40 / Android code43

实现提交 `c1365632091caf0a08ff984bd348ac99925c6d1c`，功能基线 `45bdccc7`。变更包含 Android 多设备连接、三页布局与两端按次传输启用续传。双端公告来自 [0.2.40](../releases/0.2.40.md)。

## 第一阶段

#1515 在官方 LinkOS_API36 / emulator-5580 上将公开 0.2.39 同签覆装为 0.2.40。Android 核心 223 项、双 APK、lint 和 8 项更新仪器测试通过，覆盖真实差分还原及签名集合、更新同意、进度和公告。Windows 前端 39 项、Vite 构建通过，Rust 原固定公钥验签及篡改拒绝、从准确旧安装包重建目标两项通过。NSIS 提取后以隔离实例启动，包内 EXE 和本机更新 API 均返回 0.2.40。Python 公告、发布、路由及差分回归通过。此前 #1513 已验证三页界面和组网业务。发布身份、签名及更新协议沿用原实现。两蓝牙加两 Wi-Fi 混合链路和大文件真实掉线恢复仍见 RD-123、RD-125。

| 载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| LinkOS_0.2.40_x64-setup.exe | 19863477 | cdf204d9fdac0d3cff775f0a69f06f00c1c839b65126b5a60e9c6c0a05c5a27c |
| LinkOS.apk | 41825731 | 0c2270bf36c8988db98193ac675560dad7413cf1c7ab9568c38fac3221bb04fd |
| windows-from-0.2.39.ldp | 19820274 | 1af36e797912b20bd84ae04682e585764143b58eae860cc01d3034242add133a |
| android-from-0.2.39.ldp | 1559164 | 6af7b005466a66ef97330f04a60dfb2018175f511fa5c219d9b7a4d5e960feae |
