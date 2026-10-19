# 投屏画面占比（2026-10-18）

用户要求手机画面至少占投屏窗口90%。实现 `4594ad234ecadf8c306669a7be880e8bdd2f9720`，独立 `codex/screen-fill-90`，基线 `d5da95378088e4665695d8db18bcc4b6e17601ac`。仅本地开发候选，版本标记仍为0.2.1；没有发布或替换日常0.2.1。后续正式发布须递增版本并重新构建签名包。

## 改动与边界

- JPEG与AVC窗口取消底栏及画面内边距；画面完整等比显示，控制栏叠放在画面上，指针静止1.8秒后隐藏，移动/按下指针及键盘聚焦可唤出。等待、错误和结束状态始终显示控制栏，保留44px按钮、全屏、Esc及原停止语义，减少动效设置取消淡出过渡。
- `screen_viewport.rs`只消费已认证Hub快照的宽高，在首个有效尺寸和后续尺寸变化时按当前显示器工作区、缩放及系统边框适配普通窗口，长边上限960逻辑像素；保持窗口中心并限制在工作区内。显式最大化/全屏时不抢改窗口尺寸。不逐帧重设窗口，不裁切/拉伸画面或写入Hub状态。
- 90%针对自动适配后的普通窗口内容区。用户手动改成其他宽高比、最大化或在宽屏显示器全屏显示竖屏手机时，等比完整显示会保留必要黑边；不把非同宽高比全屏声称为90%面积。
- 手机生产代码、媒体协议、授权、解码/背压和持久化未改。Android仅补注册原有仪器专用运动Activity；该页面只进入androidTest APK。

## 第一阶段证据

稳定证据根：`D:/tool/LinkOS/.builds/screen-fill-90-20261018-01a14e6b`。`source-frozen.json`记录373项实际输入，提交前逐字节核对一致；`artifacts.json`记录被测EXE/两APK的SHA和大小，`verified-artifacts/`保留载荷。工具与依赖只读复用；Cargo输出、AVD数据、Gradle项目缓存独立，既有Gradle下载缓存复用。

| 票号 | 实际执行与结果 |
| --- | --- |
| #499 | 前端19项、TypeScript/Vite通过；Headless Edge用正式构建的JPEG页面呈现夹具，360×780/960×443/320×693占比100%/99.9826%/99.9519%，无溢出，控件隐藏/指针唤出/Tab保持/终态可见通过，截图已查看。Rust121通过、1失败、15忽略；浮点乘法产生640.0000000000001及500.00000000000006，严格工作区边界断言失败。记录failed并清理后在尺寸源头约束到可用边界。 |
| #500 | Rust122通过、15手工忽略，隔离custom-protocol debug EXE构建通过。实际API36 AVC竖屏内容99.9519%，全屏通过；旧androidTest Manifest缺少已有ScreenVideoMotionActivity注册，motion前ActivityNotFound，记录failed、清理后修复测试入口。 |
| #501 | 当前两APK构建通过；官方LinkOS_API36、明确emulator-5580、Android API36、Windows原生隔离EXE（--test-instance lane-a）实际运行ScreenVideoBridgeDeviceTest，OK (1 test)，52.037秒。真实MediaProjection拒绝/确认、独立WSS/AVC/二进制Channel/WebCodecs、横竖屏切换、全屏返回、注入解码错误后恢复、延迟消费反馈、静态16秒、电脑/手机停止、重新系统授权及断连清理通过。截图已查看。唯一相对#500的输入变化为仪器Manifest；前端和Windows输入逐字节不变，复用#499前端/浏览器及#500 Rust/EXE证据。 |

实际普通窗口测量（完整帧等比缩放后的面积 / 内容区面积）：

| 场景 | 内容区 | 视频帧 | 占比 |
| --- | --- | --- | --- |
| 竖屏 | 353×784 | 576×1280 | 99.9519% |
| 全屏返回 | 353×784 | 576×1280 | 99.9519% |
| 横屏 | 807×364 | 1280×576 | 99.8018% |

原生测量还检查控件均在窗口内且无横向溢出。证据 `native-video/result.json` / `instrumentation.txt` / `windows-video-*.png`；浏览器夹具 `browser.json` / `jpeg-*.png` / `controls-*.png`。短视频motion只采4秒、不同画面约20.44fps，本轮用于布局与生命周期检查，不是24fps/长时性能验收。浏览器是呈现夹具，不代替真实投屏；模拟器不等于实体Huawei。

复跑先按FIFO冻结当前工作区，使用 `npm test`、`npm run build`、`cargo test --offline --manifest-path windows/src-tauri/Cargo.toml` 和独立目标构建 `cargo build --offline --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml`。两APK从该工作区构建、安装到明确AVD；运行 `scripts/screen-video-device-test.mjs --ticket <票号> --owner <owner> --lane a --exe <隔离EXE> --python-libs <已有Pillow/zxingcpp> --out <独立证据目录> --seconds 4 --min-fps 1 --recovery true`。缓存中的device.mjs只替换原脚本的解释器、工作区/导入路径，未改变断言或产品代码。以后需按可用工作区调整路径；不要操作日常真实手机或复用旧票。

## 技能与限定解耦复查

已读取ios-hig-design、avoid-ai-design及其目录/方向参考、widgetkit和activitykit及相关参考：落实内容优先、单色工具界面、短状态/单行省略、窄尺寸适配、44px操作、焦点可见、终态明确、少量淡出且尊重减少动效。未引入Apple平台API。实际视觉覆盖上述浏览器夹具和Windows显示API36视频；不同DPI/OEM的实体外观仍待验收。

主代理对本次及直接调用链复查通过：Hub继续拥有会话/验证尺寸及停止；Tauri组合层拥有窗口位置和尺寸缓存；前端chrome只拥有短期指针计时器/监听器并在unload释放。JPEG轮询并发保护、AVC Player及精确id授权保持，未引入反向UI依赖、协议或共享可变领域状态。功能测试与解耦结论分别记录，不以拆文件代替边界判断。

## 清理与后续

#501结束前仪器、独立EXE、CDP及本轮reverse由finally清理，AVD已明确emulator-5580 emu kill并等待退出；日常原PID15516保留，未操作真实手机。实体不同DPI/显示器、Huawei方向/系统授权及操作观感见唯一清单RD-061，待用户集中真机测试；未重新运行Android core/lint、10分钟视频或其他硬件矩阵。

#502将main从d5da953快进到固定候选 `6da8067f0a0a03cb3e663a2def3b355a5e6ef6a2`。在实际main核对373项输入和3项保存载荷；仅android/gradlew.bat、windows/src-tauri/src/session_protocol.rs存在既有换行差异，规范化及Git blob均一致；工作区干净，证据main-integration.json。#503仅四份文档收尾，不改运行输入、不增加测试或部署结论，不推送。

已确认测试PID30836退出后，核对Codex路径重定向的实际lane-a目录，仅清理本轮profile、Cargo/Gradle项目缓存及AVD数据/密钥镜像；两条依赖junction只解除自身，主线共享目标保持。3项被测产物、373输入摘要、测试日志/截图和必要回执保留稳定证据根；cleanup-cache.json记录绝对目标。管理worktree已归档为可恢复附件，磁盘与Git登记移除已核对，见cleanup-final.json；不清理其他聊天工作区或继续历史待办。
