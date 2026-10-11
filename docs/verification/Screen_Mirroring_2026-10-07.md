# 手机屏幕投屏第一阶段记录

用户2026-10-07授权选择一台可信电脑的 Wi-Fi 画面显示，每次系统确认，两端停止。实现提交 `624f814000415d2dd06a5b663da1153d42fb02af`，独立 `codex/phone-screen-mirroring` / `C:/Users/jacky/.codex/worktrees/phone-screen-mirroring/LinkOS`，main基线 `c82d5fff12d6cc574d45bbfbc0d38864c9720935`。不含输入、音频、录像、自动采集或蓝牙实时投屏。

## 最终验证

FIFO **#142 passed**，源码冻结且结束逐文件摘要一致：`d6e690215f2075a6a36a4b67ad6af328813e82c7baa6d3c64fe337bffd80b292`。完整文件映射和原始证据在 `D:/tool/LinkOS/.builds/phone-screen-mirroring/evidence-142/`（source-142.json、各检查日志、artifacts.json、instrumentation.txt、result.json及截图）。

提交时仅Git按现有规则将 `protocol/screen-v1.json`、`windows/src-tauri/src/session_tests.rs` 的CRLF规范为LF；工作树与被测源字节仍一致，逐文件核对暂存内容只有行尾差异，无行为变化。

| 层级 | 实际结果及范围 |
| --- | --- |
| Windows | 前端5通过，含停止后延迟帧/错误和退出响应；TypeScript/Vite及隔离Tauri release通过；Rust44通过、4手动桥接忽略。screen共享向量、单目标/会话绑定/蓝牙拒绝、非法JPEG/维度、超时/撤权/清帧、认证解码限流覆盖。既有身份、聊天、文件、双路和实例隔离回归通过。 |
| Android | core66通过、APK/lint0错误（33 warning及3 information，投屏2条为UseKtx建议）；生产源码与#133一致，本轮重新编译仪器APK。ScreenController共享向量、授权/ACK/断连/目标变化/蓝牙/超时覆盖。 |
| 实际联调 | 官方AOSP `LinkOS_API36_B` / emulator-5582 / Android16 API36，未开启可选ChatService。真实QR身份配对、系统UI拒绝及重新确认、真实MediaProjection/ImageReader→固定证书WSS→独立原生WebView；仪器 **1通过，15.108秒**，未绕过系统授权或伪造在线设备。 |
| 画面及生命周期 | 竖屏576×1280、同次投屏横屏1280×576、序号持续递增及真实JPEG解码；全屏命令/还原；电脑停止后图片src移除并确认手机服务结束；新授权/新窗口ID重启；手机停止及断连均清帧/结束采集。原生竖屏、横屏、全屏、已结束窗口及手机画面截图实际查看，内容比例正确、停止控件可见。 |

采集8fps上限，JPEG载荷64000字节，长边1280/短边720；复杂画面可降质/降尺寸，只有一个包在途。电脑先校验维度再解码，每秒16次上限容忍抖动。无新帧2秒隐藏、10秒停止。画面仅内存；测试截图是隔离验收证据。

## 命令与隔离

从该worktree按共享FIFO取得活动资格后执行 `scripts/dev.ps1 windows-check`、`android-check`、`android-test-build`；独立 `CARGO_TARGET_DIR=D:/tool/LinkOS/.builds/phone-screen-mirroring/cargo-target`，`CARGO_BUILD_JOBS=2`，`windows-build -BuildOnly`。本轮临时包装器使用Gradle `--no-daemon -Pkotlin.compiler.execution.strategy=in-process`、本机便携JDK/Gradle及SDK；包装器属于独立缓存，不是源码依赖。

显式 `adb -s emulator-5582`，确认 boot_completed=1 后安装两APK、清空专用测试app数据。实际桥接：

```powershell
rtk proxy node scripts/screen-device-test.mjs --ticket 142 --owner phone-screen-mirroring-20261007 --lane b --exe D:/tool/LinkOS/.builds/phone-screen-mirroring/cargo-target/release/linkos.exe --python-libs D:/tool/LinkOS/.builds/phone-screen-mirroring/test-libs --out D:/tool/LinkOS/.builds/phone-screen-mirroring/evidence-142
```

历史票号只作证据，复跑须新领票。helper显式 `--test-instance lane-b`，独立身份/状态/WebView/收件/动态端口，CDP9241仅用于自己EXE。Pillow/zxingcpp只用于临时QR解码，二维码/令牌文件在PC和AVD删除；没有写正常信任或操作物理手机。退出helper后自身EXE、reverse、报告及手机结束，调用方关闭自己AVD再释放票。无测试监听；旧QEMU17944/23156仅Windows零线程/零句柄残留PID项，不是活动测试。

## 产物

| 产物 | 路径 / SHA-256 |
| --- | --- |
| 应用APK | `D:/tool/LinkOS/.builds/phone-screen-mirroring/LinkOS.apk` / `15b4f877cba0426dcc1d7e5dab63cd558def8f65b43f060db5d25323467e9547` |
| 仪器APK | 同目录 `LinkOS-test.apk` / `be877a5c2ede9bca71857f5416deeaac801cca49fb2d7ad4ddbd61faf1e727db` |
| 电脑EXE | 同目录 `cargo-target/release/linkos.exe` / `6b80794d8365d88a0471f4c8df3bae60fe196abc85d9b96ecc08396e246757d5` |
| 既有桥接器 / DLL | 同EXE目录 `linkos-media-bridge.exe` / `4d719479206251b6977370ea98f8bf852babce888ed51bb8a2ab24ef6f8d0b32`；`LinkOSCameraSource.dll` / `29ace61e057779cb54dd43d853f0509ef8e05412fdb1ea089e70f43d7bb6facb`；本轮未注册系统组件，投屏不依赖它们。 |

## 中间失败与修正

- #125：临时PowerShell包装器把Cargo正常stderr进度当异常；修正包装器，未据此声称Rust通过。
- #126/#127：补齐Rust Shared构造字段/分号、Kotlin空Intent及resume参数；失败清理后改源、重新领票。
- #128：两端构建通过，静态复查发现无ChatService时授权/页面离开会关闭连接；释放后加入独立活动原因及去重观察，未声称本票实际投屏通过。
- 等待#133前曾过早启动一次Android构建，已只停止自身进程并保存日志，未安装或操作设备，不用该次结果作通过证据。
- #133/#135：实际系统标签为CANCEL/SHARE SCREEN，测试选择器大小写及取消后的异步断言失败；仅修正测试并重排。
- #138：真实画面/旋转/全屏/电脑停止已有证据，重启误点尚不可点击的按钮；测试改为等待启用并按投屏ID找新窗口。#141等待票随后因前端停止竞态审查撤回。
- #142：增加前端读取代际取消及3项延迟/退出回归，重构建并通过完整实际链路。生产Android与#133一致；Rust/协议与此前一致，最终前端/EXE以#142为准。

## 解耦、UI与限制

交付差异及调用链核对：screen控制器/Hub拥有协议状态和帧，Android服务独占平台资源，窗口适配/页面消费只读快照；会话层认证后attach/分派及Guard清理。没有文件、摄像头、剪贴板或UI反向依赖去释放采集。LinkRuntime聚合屏幕页/授权/采集及原活动原因，不自动投屏；旧请求、窗口和停止前异步读取均失效。

实际读取并应用ios-hig-design（层级、安全边距/48dp）、widgetkit（真实单状态/动作、尺寸适配）、activitykit（真实生命周期及结束清帧）、avoid-ai-design（现有设计系统、平色及画面为中心、可见焦点）。指定transitions-dev及design-md目录缺失，未声称应用；本轮无装饰动效。截图预览覆盖上述实际窗口/手机画面，未覆盖所有大字体/读屏/最小窗/DPI/主题。

真实手机/API31–33/OEM、实体LAN时延/拥堵/电量、后台/锁屏/系统停止、受保护应用、通知停止、OS窗口关闭、多个可信电脑选择及多手机忙碌均进入第二阶段RD-043（协议边界有自动测试，硬件/完整交互未实际测试）。登记时其它worktree已用RD-041/042，使用新ID避免冲突。ADB转发WSS不等于实体Wi-Fi通过。main干净且仍为基线，普通客户端PID7744从固定输出运行；保留设计分支，未合入main、未替换普通程序、未推送。
