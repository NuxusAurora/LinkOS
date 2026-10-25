# LinkOS 0.2.22/code25 · 2026-10-24

用户要求推送服务器。基线main `fd2566bd6e90ed638f176954a3d33cd6b4c62298`，沿用本相册独立工作区 `codex/album-read-failure`。本轮仅同步原八处版本入口与唯一公告源；包含相册权限/缩略图、共享页稳定/采集分离及main已验安卓通知协同。功能证据分别#1109、#1104、#1100，实体RD-090/100不因发布而通过。

解耦约定与后置范围：版本仍由既有构建字段/清单提供，公告只读打包；更新状态、签名、差分、安装系统确认和原子发布/回滚仍归原模块/工具，不引入新业务状态或依赖。复用功能证据，只执行发布必要的两端构建/原签名、精确0.2.21双端差分、API36更新和包内入口验证，不重复完整功能验收。

服务器预检当前0.2.21/code24，原下载路径不可覆盖；准备0.2.22/code25。任务缓存 `D:/tool/LinkOS/.builds/release-022-20261024`。状态：准备验证，尚未发布；不自动安装日常、不发布GitHub、不推送源码。

#1111首轮Node37/38：最新公告Wi-Fi条件断言失败，关闭票后补充准确的Wi-Fi预览条件，未改业务代码。有效子范围core180、双APK/testAPK/lint零Error及原生COM/实际Start取帧Stop通过；所有子进程结束后failed释放。新公告需重新入包并核验，原生未变化可保留该子范围，不将整票计为通过。

## 第一阶段完成

实现 `49205e70eb2a7e04306d189ef6e8d493ad1fc52f`。#1112通过：Node38、公告3/发布13/差分5、核心180、双APK/testAPK、lint零Error/53 Warning；原生同源复用#1111。正常优化release签名NSIS构建8m13s，原公钥/受签版本/篡改拒绝、手机更新门槛及实际Windows差分等Rust更新15项全部通过（含两项显式ignored专项，0未执行）。测试主包opt0/依赖release仅用于行为检查，正式NSIS仍正常优化。

API36 `LinkOS_API36`/`emulator-5580`：ReleaseNotesDeviceTest/UpdateSettingsDeviceTest共3项，0.2.21→0.2.22实际APK差分、原完整签名集合和篡改拒绝1项通过；查看实际0.2.22更新页截图。10份assets/releases与唯一源逐字节相同。NSIS提取EXE/API实际0.2.22、独立实例r022-package/禁网络更新/无模拟设备，以及两原生资源SHA与本轮native一致通过。包内EXE SHA `267b963da50864da6aeac449f67236f7cfd47cd7499002ee86acead7880bca62`；APK原证书fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783。

被测600项归一化源码/协议/脚本/公告输入映射SHA `23943e76ba5a11b000d79a8be07135732e23d500794036b770f8b7be6a8f3245`，构建/提交前复核不变。模拟器原release-delta同盘改名保全并恢复，本次夹具/截图已清，原WiFi关闭/font1.0/night yes/1080×2400/420dpi保持；AVD、包内EXE(PID7124)/WebView、构建与测试进程结束后释放。未操作实体或日常安装。

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.22_x64-setup.exe | 19081633 | `f6a9699fdbdd657a7a2121d0cea605304da0f9092630e66b42c2568a3c703aa9` |
| LinkOS.apk | 40992979 | `a105de4188a090848f324448547c8d49aeaed8bedd4198bf31a9d4c76468942c` |
| windows-from-0.2.21.ldp | 19038107 | `aef0540ee3e7841268a617fb1a7fea081c911a84de44d03a14ba1b7233143862` |
| android-from-0.2.21.ldp | 989099 | `3bcd62474b506972e0127dc7d6e221023b209d6fcddb2e155d3d3f5c4af4c11a` |

精确公开基线NSIS SHA `25c34de1c307345f95495a87a922e2eccea4a06e55b9f3d641bcb7cd63cd03cb`、APK SHA `c4c2c27bb85dc09a917177936d3d49c665849685e3adbd424f8e505eb1e96606`，从原服务器不可变0.2.21/code24路径取回并与历史记录核对；Python两端逐字节重建通过。Android匹配原包可用约0.99MB差分，Windows差分接近完整包，不宣称明显节省。

限定解耦后置复核：**本轮及直接调用链通过**。最终diff仅既有八处版本入口和唯一公告源，phone_update实际code门槛和build.rs嵌入门槛均25；未新增服务、反向依赖、业务状态、网络/安装权限或生命周期。原Updates/AppUpdates/PhoneUpdate及原工具仍拥有签名、差分和原子发布/回滚，功能沿用对应已验证来源；此结论与测试结果分别成立，不扩为实体性能或OEM通过。状态：第一阶段通过，等待固定导出/合入与一次发布。
