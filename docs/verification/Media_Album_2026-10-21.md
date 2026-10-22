# 媒体按钮保存手机相册（2026-10-21）

实现 `88c593b0a86dccaee8ec36fcedaff52ee92b8b2e`，基线 `e2d4ad3`，分支 `codex/media-album`。原电脑首页媒体按钮仅筛选文件，仍发送不含content的普通offer，Android因此写入Download/LinkOS/Received。现在Tauri send_file将原image布尔传给Hub.send_selected_path：媒体复用save_to_phone及既有save用途，图片进入Pictures/LinkOS、视频进入Movies/LinkOS；普通文件及聊天普通附件保留旧行为。

媒体选择器只列现有协议和Android实际内容校验支持的JPG/JPEG、PNG、GIF、WebP、BMP、MP4/M4V、WebM、3GP。不支持的格式（例如MOV、HEIC）明确报错并可改用发文件，不再由媒体按钮静默保存为普通文件。小球、设备卡拖入、本机API和剪贴板入口未修改；未扩大现有格式协议或权限。

## 第一阶段

- FIFO **#756**：独立worktree和输出。TypeScript/Vite构建成功；Rust `cargo test --offline --manifest-path windows/src-tauri/Cargo.toml --bin linkos transfer -- --nocapture`完成整个原生测试目标编译，**13通过、0失败、1既有手动Android桥忽略**。新增用例核对真实序列化offer的图片/视频save元数据、普通文件及普通发送图片不含content、旧版对端和不支持格式不静默回退；既有传输/协议、取消/迟到清理等相关回归通过。未构建正式安装包或启动独立日常EXE。
- Gradle `:app:assembleDebug :app:assembleDebugAndroidTest --offline --console=plain --max-workers=2`成功，74任务；未改Android生产代码。
- 官方LinkOS_API36 / emulator-5580，Android 16 / API36：`MediaAlbumDeviceTest#savedMediaPublishesToAlbumsWhileOrdinaryAttachmentsStayInDownloads` **OK (1 test)**。通过生产AndroidMediaClipboard接收适配及真实MediaStore：PNG在Images/Pictures/LinkOS、MP4在Video/Movies/LinkOS，实际字节一致、IS_PENDING=0且Downloads无同名副本；普通PNG附件和文本仍在Download/LinkOS/Received；损坏PNG拒绝发布、取消PNG条目删除。此为原生组件存储测试，不宣称真实选择器→网络→OEM相册完整链路通过。
- 测试收件由用例finally按唯一随机名字删除；MP4夹具/设备临时文件删除，应用/仪器和本轮启动AVD关闭。构建结束后仅停止本轮新建的Gradle/Kotlin守护进程，未停止其他任务或操作真手机。首次系统Python别名不可用后改用现有`py -3`；AVD冷启动等待期间误发的第二次启动被同AVD保护拒绝，未重置或创建第二实例，最终使用原启动实例。
- 源文件SHA256映射按路径排序JSON摘要：`d06fd012280cd79b9a0ebb5665acca604a32ed6817b4335ef5b8f3f29feabc13`。应用APK：`84c57a7652bd24bd6f4471ec8dc7e6e3f506bea4a3ceb129488ba4be992edc80`；测试APK：`4a6c07765ab13d8ad669154fef9e6a8be5fa4593cdd8003d88c23f65c3589424`。
- **#758/#759**：main先后新增桌面工作区收尾文档和他人workbook登记；默认merge保留双方历史。最终同步7481d3f后，`git diff 88c593b -- windows android protocol scripts`为空，三被测源文件SHA完全不变，复用#756；这两票仅输入静态复核，没有新增设备测试。

## 限定解耦复查

通过，范围为首页原命令→Tauri选择器→Hub→既有传输元数据→Android接收适配器。选择器只选路径；Hub决定用途并复用原路径/能力校验；AndroidFileAccess继续唯一拥有MediaStore创建、真实内容校验、发布和失败删除。没有新增共享状态、UI反向依赖、持久化或协议变化；普通附件、取消/断连、剪贴板开关归属保持。UI适用原则读取ios-hig-design及components，落实系统原生选择器、准确格式筛选和短错误；没有改变页面/卡片布局或动效，不给Windows界面套用iOS平台评分，也未新增视觉通过结论。

## 复跑与第二阶段

先在同worktree取FIFO。隔离Rust target、复用已有下载依赖，按上面命令编译和测试。用ffmpeg生成1秒32×24 H.264/yuv420p MP4；显式`adb -s emulator-5580`安装本轮两APK，把视频经/data/local/tmp中转到`run-as dev.linkos.app`的`files/album-test.mp4`，然后运行：

```text
adb -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.transfer.MediaAlbumDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

结束删除夹具/中转文件并停止自有资源后释放票。实体/OEM相册、真实Windows选择器和可信会话端到端、实际蓝牙/大文件/同名/取消恢复见唯一清单 **RD-083**，状态为待用户集中真机测试；原RD-081历史不替代此修复版本。本轮未替换日常安装、发布或推送。

## 合入与清理

**#760**将固定候选`2d789a7aeda371c3914394982898996f36fd51c4`从main `7481d3f3762efb7cf1f46376c1c876efc2e085a5`快进合入，核对main恰为候选、checkout干净，全部windows/android/protocol/scripts与已测88c593b完全一致后立即释放。**#761**仅三文档收尾，移除自有活动登记并保留shell-send及其他任务记录，不重新运行功能测试。

本轮worktree内`.builds`、Android项目构建/.gradle/.kotlin、前端dist、Tauri生成目录中的**7978文件、3458815220逻辑字节**包/中间件/原始证据已删除；删除前逐项核对精确绝对路径、无Git跟踪/重解析点/活动进程。`.tools`与`windows/node_modules`两junction仅移除入口，两个共享目标仍存在。管理worktree已归档，附属类型为archived_worktree、Git工作区登记及磁盘目录均已确认移除，Git历史/恢复快照保留。原始APK/日志/摘要清单等不再可用，复核按源码重建；逻辑字节量不代表精确物理净释放量。没有日常安装、生产身份/收件或其他任务资源被删除。

登记阶段#752命令因嵌套PowerShell变量展开失败，未产生改动/提交；其passed备注错误，#753真实登记提交已更正。后续构建/测试和#760合入均以实际输出核对，未沿用该错误回执。
