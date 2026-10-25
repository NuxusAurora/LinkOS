# 相册权限短句与按需缩略图

## 实现与范围

实现 `1692a9ba1f8b4eb9e782c820d556746d4286b771`，基线 `55e610be10ac7825b11a709455bb50c20ddb3c0f`，独立工作区 `codex/album-read-failure`。本地版本仍为0.2.21/code24，不是新增正式版本。用户要求已识别的相册权限错误在电脑显示“请在手机端共享文件夹中打开权限”；文件变化、断连等其他错误不映射成权限问题。

列表先可用，仅为可见及邻近行逐张请求手机系统图片/视频预览。固定56px槽、160px JPEG/32KiB上限、当前批次/会话128张内存LRU；不传原图，不写媒体或永久缓存，不计入备份、选择、完成或清理资格。旧手机无能力标记/仅蓝牙返回空预览，失败保留类型占位。换页、换设备或离开选择阶段丢弃迟到结果。设计与职责见 `docs/plans/Album_Thumbnails.md`，维护入口 `.agents/skills/linkos-feature-maintenance/references/album-backup.md`。

## 第一阶段 #1109

FIFO owner `album-thumbnails-20261024`，全局独占，已停止资源并passed释放。被测590项源码/协议/脚本输入摘要 `d837b32552dadc7b4fecc490f66c81febde3b80880ecc88856c3c8acec175f24`，测试结束再次核对无变化；票据HEAD为基线，实际实现为上列提交。环境：Windows/MSVC、JDK21、离线Gradle/Rust，官方 `LinkOS_API36` / `emulator-5580` / API36，Edge无头渲染夹具。未操作实体手机或日常电脑安装。

- `:core:test :app:assembleDebug :app:assembleRelease :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=2`：核心180项通过；debug、未签release和test APK构建通过，lint零Error/53 Warning。新增一项UseKtx缩放风格建议，保留原生Bitmap API，未增加依赖。
- `cargo test --offline --manifest-path windows/src-tauri/Cargo.toml`：10+243项通过、24项需专项环境的测试忽略；新权限映射、共享JPEG向量/非法帧、旧端能力、设备/会话隔离、一次取出、缓存批次边界和取消释放均通过。未运行的忽略项不计为通过。
- Node38项、TS与Vite通过；`cargo build --offline --features tauri/custom-protocol`完整EXE通过，内置经原证书核验的本次debug APK与ADB包，不是安装器/发布包。
- Vite隔离1437端口：`check-album-controls.mjs`六组通过，`check-album-thumbnails.mjs`通过800ms延迟下可勾选、一次一个请求、仅邻近行、固定行高、翻页迟到拒绝、失败/无能力占位、浅深900/320px与22px正文；实际查看浅色宽屏/深色窄屏截图，无横向溢出或预览挤动。夹具蓝色块是确定性测试图，不是真实照片视觉验收。
- 模拟器 `AlbumThumbnailDeviceTest`、`AlbumMediaDeviceTest`、`AlbumAccessDeviceTest#disabledSharingReportsRecoveryThroughTheActualPeripheralRequest` 共3项通过；单独deny app-op后的缺所有文件权限1项通过，再恢复allow。只创建/删除自有测试媒体，图片/可播放MP4预览尺寸和字节有界，取消/错误peer/清单清空/撤回共享拒绝，原件逐字节保持，预览不授予清理资格。
- `session::tests::album_thumbnail_tests::android_album_thumbnail_host --exact --ignored --nocapture`配合 `AlbumThumbnailBridgeDeviceTest`，实际pinned TLS各1项通过；只传两个预览，无album_fetch、原图transfer或清理资格，手机核对原件保持并回执。宿主使用独立状态、动态端口和 `10.0.2.2`；不是实体Wi-Fi性能测试。

复跑夹具：在任务缓存以 `ffmpeg -f lavfi -i color=c=blue:s=320x240:d=1 -c:v libx264 -pix_fmt yuv420p -movflags +faststart thumbnail-fixture.mp4`生成1秒视频，显式 `adb -s emulator-5580 push`到`/data/local/tmp/linkos-album-thumbnail-test.mp4`，再`run-as dev.linkos.app cp`到私有`files/album-thumbnail-test.mp4`。先以MANAGE_EXTERNAL_STORAGE allow运行本地测试；deny用例单独执行。宿主环境 `LINKOS_BRIDGE_OUTPUT=<任务缓存>/bridge`、`LINKOS_BRIDGE_PORT=0`；生成qr.json后同样复制到手机私有`files/album-thumbnail-qr.json`，立即运行BridgeDeviceTest。测试要求未绑定的专用AVD，不能用于真实手机。结束检查自有MediaStore前缀无残留并删除视频/QR、恢复app-op/WiFi，停止自有进程。渲染脚本需设置 `LINKOS_PLAYWRIGHT_PATH`为当前已安装Playwright模块路径，Vite使用任务隔离端口；截图需实际查看。

### 本次单样本计时

| 环境/内容 | 首次请求 | 内存缓存命中 | 输出 |
| --- | ---: | ---: | --- |
| API36到宿主实际TLS，JPEG | 57.3199ms | 0.0470ms | 160×120，880字节 |
| API36到宿主实际TLS，1秒MP4 | 188.0017ms | 0.0409ms | 160×120，881字节 |

另一次本地系统生成分别39.9219ms/289.5427ms，说明单次取帧会波动。这些是简单自有夹具、宿主已运行条件下的请求计时，不是手机冷启动、完整图库或真实网络保证。HEIC/MOV/长视频、厂商图库、实体速度和后台取消仍RD-090待测；不支持或失败时允许保留占位继续选取。

### 产物摘要与执行更正

- debug APK：`67195878059cd7ceb04cb5ae73036ed6bfece6683232f1e01898e67c2895332a`；test APK：`bf4ecb9866ad88f90364563123ec46d7f60a77b9042dc7e00a0fe67dad63bafe`。
- 未签release APK：`258fd55d822c79939595daadb5eb5eb21c7cc47f3642f1f563981ade91333b15`；本次只编译，不当作可安装签名包。
- custom-protocol EXE：85,842,944字节，`0c1711caba8d8a7f8152d96bb97e585b42105a48303236ae2833f81b7f0bac3d`；原证书 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`已核。
- 初次Rust环境同时保留Path/PATH，libc构建脚本找不到rustc；规范化测试环境键并指定真实RUSTC后同源重跑通过。Vite最初相对路径重复windows、首次PowerShell环境赋值被外层展开、打包最初误指不存在的app-release.apk，以及EXE首次使用不存在的顶层custom-protocol feature，均仅启动/构建命令失败；修正为实际路径、Python子进程环境、本次debug签名包及tauri/custom-protocol后通过。未改产品源码、未将这些失败算作通过。

## 限定解耦复查

结论：**通过本轮及直接调用链范围**。复查最终diff与Tauri/本机API→相册Hub→外围Hub→PhonePeripherals→AlbumMedia调用、stop/撤权/断连及UI卸载路径：系统生成与CancellationSignal归AlbumMedia；外围Hub仅能力/帧校验/一次性结果，不启动采集bridge、不将base64塞入轮询快照；相册Hub拥有批次/会话LRU与独立串行门闩，等待不持批次或Sessions互斥；UI只调用严格query，不获取路径或修改内部状态。RAII停止请求，换批次/会话拒绝缓存，UI代次隔离迟到回调；预览失败不改变原备份/摘要/系统授权删除链。没有新增反向依赖、永久状态或第二套业务服务。上述结构复查与功能测试分别成立，不表示全仓库解耦。

UI读取并应用ios-hig-design及avoid-ai-design的层级、尺寸适配和必要状态原则，沿原Compose/Tauri技术栈；本轮电脑列表固定预览位、原生复选框、文本文件名、可失败占位，无新说明或跨功能链接。

## 后续与清理

本轮不覆盖日常EXE/APK、不发布/推送；当前Huawei仍是此前安装的布局版本，不含本次缩略图。原未完成项目、原件及旧备份保留。第二阶段见唯一RD-090新增版本/步骤，状态待用户集中真机测试。

测试后自有MediaStore条目为0、私有/临时视频和QR已删；恢复MANAGE_EXTERNAL_STORAGE default、WiFi关闭，屏幕1080×2400/420dpi、font1.0/night yes未改；停止自有模拟器/Vite/宿主，1437无监听，构建进程结束。已删除11604文件、2,439,162,944逻辑字节的本任务APK/EXE/ADB副本、日志/截图/测试状态/原始清单和构建缓存，任务缓存及app/core build、windows/dist实查不存在；自有node_modules junction移除，共享依赖保持。原始证据已不可用，只保留本记录及源码配方。沿用本聊天已核实的primary保护，源码工作区保留，不强制删除。
