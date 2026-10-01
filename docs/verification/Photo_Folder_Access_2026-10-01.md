# 拍照等待与全部权限

- 用户症状：一直处于拍照中，未确认相册落盘；不是已证实的文件权限失败。
- 基线：main b53db94，设计分支 codex/photo-folder-access。
- #101只读诊断：ADB无目标；已有普通桌面外设客户端PID24860，不停止用户客户端。源码没有JPEG等待超时，只有失败回调；这是无限忙状态的确定缺陷，但OEM不返回JPEG的原因尚待真机日志。
- 变更：JPEG15秒超时/中止恢复，快门暂停预览，相册异常不阻止私有缓存发送；全部必要运行时/特殊权限申请，系统共享存储默认对绑定电脑只读开放，可撤回，能力/路径边界不变。
- UI遵循既有Compose设计系统；读取avoid-ai-design和ios-hig-design，使用语义字样/系统权限界面、可换行操作、清晰共享开关；实际视觉待验证。
- 第一阶段：#103/104/105通过；实现8db3b20、6d96087、c74a88f。第二阶段：RD-036–039待用户集中真机测试。
- Android官方说明：https://developer.android.com/training/data-storage/manage-all-files；自己的MediaStore照片不需要所有文件权限；系统保护目录仍不可访问。

## 最终证据与复用范围

官方LinkOS_API36/emulator-5580，AOSP Android16/API36。#102构建/core61/lint0通过，但新增权限helper初始化过早造成Activity NPE，失败释放后改为lazy prefs；不是最终版本。#103同源Rust外设3、tsc/Vite、Android core61/两APK/lint0，目录与外设仪器3、实际Camera2→固定TLS→JPEG校验落盘仪器1和宿主1通过；手机外设、权限入口和相机预览实际查看。#104排队缓存生命周期修改后Android两APK/lint0、仪器3及真实相机桥仪器1（13.106秒）/宿主1再次通过；相机流与传输代码在#105未变。#105只修正Android父目录/媒体可浏览、data/obb过滤及测试，Android构建/lint0、目录仪器3（4.711秒）通过；core61/Rust3/UI同源复用，未扩大为物理通过。lint为0错误18警告3提示。

实际命令：隔离设计worktree设置JAVA_HOME为D:/tool/LinkOS/.tools/java/jdk-21.0.12.1+1，ANDROID_HOME为本机SDK，复用共享Gradle工具缓存D:/tool/LinkOS/.tools/gradle-home（FIFO独占），执行 `android/gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --console=plain --offline`。构建目录在本worktree内；Rust使用独立CARGO_TARGET_DIR及离线 `cargo test --no-run`，宿主过滤android_peripheral_host，外设回归过滤peripherals::tests。Windows前端依赖只读复用main的node_modules，dist输出在本worktree，tsc/Vite通过。

仪器安装均显式 `adb -s emulator-5580 install -r -g <APK>` 与 `install -r -t <testAPK>`；目录测试临时设置MANAGE_EXTERNAL_STORAGE app-op allow，再用 `am instrument -w -r -e class dev.linkos.app.peripherals.PeripheralDeviceTest,dev.linkos.app.peripherals.SharedStorageDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`。真实桥测试前恢复app-op默认；宿主设置独立LINKOS_BRIDGE_OUTPUT与PORT=0，读取实际QR端口，经私有files交付QR并使用同端口reverse，仪器为PeripheralBridgeDeviceTest。#103/#104端口54588/51265，均已移除，宿主退出0，app force-stop，无私有JPEG剩余；自己启动的AVD已关闭。未操作实体设备/普通客户端/系统剪贴板。

最终运行源码188文件映射摘要 `0d5b958c4e4589375d84800be57ac40f3e86df93e632f82b0d5a177ee7715d86`（git跟踪android/windows/protocol/scripts路径，逐文件SHA后排序JSON再SHA）；应用APK `e58e0ae2a6a2bac9ce02e4e94924f65c6a07064df25fc58347f6961be34b4874`，仪器APK `3186cb2531b998c593c27456c36ccf146c480fc1722a71a4f6d750cf380db50c`。交付APK和日志/截图/模拟器接收JPEG位于本worktree ignored `artifacts/photo-folder-access-2026-10-01`；临时QR/身份/构建缓存清理后不作为保留证据。

解耦复查（事后补充基线）：平台权限由PermissionSetup串行编排，不启用领域功能；PhoneFolders负责授权策略、SharedStorageFolders负责本机能力/路径；UI只调用命令/查询，Android core无Activity/存储依赖。CaptureService拥有相机/超时/代际；PhonePeripherals拥有传输订阅及排队/进行中清理；照片与相册写入异常解耦。追踪最终调用方、终态/断连路径及diff，未新增反向或循环依赖；应用runtime组装保留原结构。相册提供器永久阻塞、进程被系统杀死后的缓存清扫、OEM Camera2特性仍有平台限制；本轮没有物理HAL日志，不能证明OEM根因已消除。

实际使用avoid-ai-design、ios-hig-design：沿用Compose语义字体/系统控件、设置只做局部修改、操作可换行、共享状态与开关明确。activitykit及activitykit-patterns：等待期限、超时终态与取消清理、旧代际隔离；未引入Apple API。verification-before-completion/decoupling-check/maintaining-handoff-docs用于上述证据与结构复查。桌面业务未变，main因原普通EXE运行占用保持b53db94，候选留独立分支，未推送。
