# EXE 构建与手机覆盖安装（2026-10-11）

用户要求“构建exe并给手机安装”。本轮构建当前main的既有源码，更新固定电脑程序，重新构建APK并覆盖安装到实际USB手机。时间按America/Los_Angeles；手机系统安装时间单独记录。本轮没有修改功能源码、依赖、版本号或系统驱动注册。

## 来源、环境与结果

- 开始main：`6212b1fbfcd40eb9b5670e161d761b815af4399f`，包含目录完整4096B预算、根层分页及内部页面会话实现`69f887c`。任务登记后首次构建HEAD为`b74c2963c2fd6a16dc25153eb9092320fa5275ec`；成功重试HEAD为`49e9296693662ec8dcfae7026a134c1dba3ac7f1`，中间仅workbook文档提交。
- Git跟踪的android/windows/protocol/scripts加`.gitattributes`共190个输入，逐文件SHA256后按路径排序紧凑JSON计算摘要：`da6c2d7ea575681413f8e28e5b148b9bbd24ddcafa867710c9a51e0df971a3e8`。构建前后字节摘要全部一致，无未提交源码变化。
- 使用既有便携Rust MSVC/JDK21、Gradle8.13及SDK Build Tools35.0.0；Rust构建`CARGO_BUILD_JOBS=1`、`CARGO_BUILD_PIPELINING=false`。固定Rust目标、windows/dist、Android生成目录和Gradle home按FIFO串行；TEMP/TMP使用本任务缓存，最终普通客户端重启到正常TEMP。
- Windows：原生摄像头DLL/桥接器、TypeScript/Vite及Tauri无安装器release通过，Rust应用2m56s，3项既有未使用代码警告。最终普通客户端PID9424，固定路径正确，MainWindowHandle=16058294、Responding=true；这些只证明实际启动和响应。
- Android：`android-build`退出0，Gradle1m42s，55任务（21执行、34缓存），lint **0 errors / 31 warnings / 3 hints**。此入口编译core测试类，不执行core测试。APK v2签名校验通过；包名dev.linkos.app，versionName0.1.0、versionCode1，minSdk31/targetSdk36，Debug签名。
- 实体手机：HUAWEI PLA-AL10 / Android12 API31，serial`3EV0225618004634`；所有ADB操作显式指定该serial。`install -r`返回Success，MainActivity冷启动Status ok、PID4876；设备base.apk SHA256与本轮APK完全相同。firstInstallTime仍2026-09-28 19:15:11，ceDataInode仍515924；lastUpdateTime为2026-10-11 20:19:35（手机系统时间）。未卸载、清数据或重新绑定，没有逐项读取可信数据。

## 排队、失败与清理

1. #195纯文档登记任务；#196取得构建/安装资格后开始Windows构建。原PID25320由原入口停止，但构建期间资源管理器启动同路径旧PID43372（父Explorer PID12280）。最终Cargo删除固定EXE报os error5，恢复Copy-Item也被文件锁拒绝；三个旧交付文件SHA均未变。记录failed释放；没有修改构建源码。
2. #197仅更新workbook失败/恢复状态；#198重新取号，按原windows-build精确停止固定目标并重建，成功替换/启动，再完成Android构建、签名和手机安装核对。所有源码输入未变，编译进程结束。
3. 初次清理命令没有将Remove-Item非终止错误判为失败，误报缓存已清理；#198结束note中的该描述不准确。实际剩余两份0字节tmp。#199重新取号只处理交付收尾，RestartManager确认锁为PID15576/41840，均属本次普通PID32028的WebView子进程；它们继承了构建TEMP。
4. 核对32028精确路径及创建时间后停止该实例，两个子进程自行退出；解析并验证本任务缓存绝对目标后，用ErrorAction Stop删除并再次确认目录不存在。从正常用户TEMP启动固定新版PID9424，窗口响应及三个产物哈希再次核对通过。#199 note和receipt保存更正。后续使用独立TEMP构建时，交付应用须从正常环境启动后再清理；不应仅凭删除命令退出码声称清理完成。
5. 自有构建/Java进程和任务缓存已清理；普通电脑和手机应用留运行供用户使用，ADB服务保留。本轮没有启动模拟器、测试桥或新增reverse。命令副本、APK、日志和回执保存在ignored `D:/tool/LinkOS/artifacts/build-install-20261011/`。#200仅文档静态核对和本地提交，不推送。

## 交付文件

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| `.builds/phone-peripherals/cargo-target/release/linkos.exe` | 14256128 | `724d084977d36ae0b5d2f12798e6361aa37e01ec364ee9f6a9458e33ff57a738` |
| 同目录`linkos-media-bridge.exe` | 35328 | `14dc422eb32d2dc1f84b94a7ac8325d546ca7cae67b79c1a13e725ba3f7edede` |
| 同目录`LinkOSCameraSource.dll` | 130048 | `394ff6134f86eab51391ccd2c5ddd2e45d073a9ccb8f6c1978f83964d2d9f42e` |
| `artifacts/build-install-20261011/LinkOS.apk` | 38081803 | `ea5b8298a2862323cd8ead4d4ef43b3235f4904c33ad14e9491ca4ca10781f91` |

EXE沿用固定目录及相邻组件；历史2026-10-07、同日#193安装回执保留。本轮APK是main重新构建的产物，不能把旧APK哈希当作此次安装结果。

实际入口从D:/tool/LinkOS执行，构建及设备操作前先取得FIFO资格：

```powershell
# 日常交付清除继承的CARGO_TARGET_DIR，脚本默认使用固定输出。
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-build
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 install -r D:/tool/LinkOS/artifacts/build-install-20261011/LinkOS.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell am start -W -n dev.linkos.app/.MainActivity
```

原始证据包括receipt.json、source-before/after.json、两轮Windows日志及退出回执、Android日志、lint XML、APK签名/元数据、phone-before/after.json、安装/启动日志、cache-locks.json和desktop-restart/start.json。commands保存实际环境包装器及清理核对命令；不提交二进制/缓存/设备状态。

## 验收范围

静态/构建、签名、真实安装、安装包哈希及两端实际启动核对通过。本轮没有运行自动回归或第一阶段虚拟机测试，已有实现的第一阶段范围见[修复证据](Peripheral_Session_Fixes_2026-10-08.md)；本次构建不新增其结论。第二阶段真机功能/视觉未执行，[RD-036–038及其他待测项](Real_Device_Pending.md)状态不变。没有功能或依赖边界改动，不新增解耦结论；不把启动响应当作目录、相机、网络、驱动、蓝牙或视觉验收。
