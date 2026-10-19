# 手机文件扫描 · 2026-10-19

## 实现与范围

实现 `c755ab3fa369ed41e7da01b62f601347c2a950f5`，独立 `codex/document-scan`，基线 main `e4983d5afdef191fe13d408b8dd07c77589c545e`。用户选择先生成清晰扫描图片。本地拍照→局部去阴影/纸张提白/温和灰阶对比→原图对照/重拍→确认PNG发送可信电脑；不含OCR、可编辑表格、自动裁边/透视、多页PDF或云服务。没有安装日常双端、发布或推送。

入口与维护：[扫描指导](../../.agents/skills/linkos-feature-maintenance/references/document-scan.md)、[设计/解耦约定](../plans/Document_Scan.md)。真实纸张/OEM及双端实际收件统一 [RD-069](Real_Device_Pending.md)。

## 第一阶段证据

- #579等待票主动撤回，补深色填充表头保护后重新领#581；等待/活动期间源码冻结。186项Android输入SHA256 `a5b8f267c16eeb2b1068e6bf8fc6760b99da3992374ee583836d597d8dc3ae42`，结束复核一致，立即提交实现。
- Windows本机JDK21，官方 `LinkOS_API36` / `emulator-5580`，Android16/API36 AOSP。原AVD关闭后由本票正常冷启，未重置数据/另指定userdata、未操作实体手机或日常电脑。
- 独立worktree及项目缓存，复用主目录Gradle依赖缓存（Gradle锁）；执行 `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=2`。115项核心测试全通过（新增图像6项），两APK成功；lint 0 Error / 37 Warning / 4 Hint。
- 仪器 `DocumentScanDeviceTest,SystemPhotoDeviceTest,FileProviderIsolationDeviceTest`：实际JUnit `OK (8 tests)`，无失败/崩溃；另在深色模式/字体1.3运行 `DocumentScanDeviceTest#nativePreviewOriginalRecreationAndQueuedSourceOutlivePageCleanup` 为 `OK (1 test)`。外层临时check.ps1的正则在生成时丢转义，第一次错误返回退出1；逐项核对原JUnit状态码、末尾OK及无失败后判定上述设备测试通过，不把包装命令称为退出0。该包装器不属于产品源码。
- 真实模拟器系统相机取消→重拍→快门/Done→处理→预览→再次取消、原JPEG及PNG、EXIF/尺寸上限/无效图拒绝、原图不变、页面重建、文件源在清理后独立重读均通过。原photo/update provider组件及root互拒、普通JPEG回归保持。
- 原生截图已查看：受控渐变阴影表格原图与增强，纸张提白、数字与细线可辨；深色/1.3倍字体按钮与预览清晰可达；实际系统相机返回的模拟器测试图可预览。设备首页实际点击「扫描文件」进入空态/离线禁发送。图像夹具仅测试像素，不插入假设备或证明真实纸张效果。
- 恢复原night=no/font_scale=1.0；退出扫描，私有document-scan目录无会话残留；删除本票AVD外部截图/XML，结束仪器/应用及自行启动的AVD，无宿主/端口/reverse，#581已passed释放。

被测APK SHA256 `10ff07be4c9a1483cc985870e5290aec06061c905db2a29e77e1a6ef3ef648a9`（39,198,832字节）；测试APK `a2b914f77d98f93e0a03d80493341ad8c70a1f68864355fab7568db30a787260`（1,689,320字节）。开发标记仍0.2.3/code6，非新的公开发布。

## 解耦复查

本轮及直接调用链通过：纯像素算法→Android解码/编码适配→ViewModel只读状态→Activity组合；UI不持连接控制器、不反向进入外设服务；处理无共享图像状态，单任务取消/销毁有归属。系统相机授予唯一原图URI，返回/退出撤权；不改变原外设请求/交付所有权。发送前核对原点击目标，既有TransferController独占后续进度，最多32MiB不可变PNG快照与独立流不依赖页面/临时文件，不取消其他任务。已发布位图不提前recycle。范围外原文件服务保持串行限制。

实际应用ios-hig-design（布局/语义文字/安全区/48dp操作及无障碍参考）与avoid-ai-design（沿用现有PhoneTheme，内容预览为主，仅必要操作/状态），原生浅色/深色大字体已预览；不是Apple平台，不套用Apple API或原生评分。真实双指交互/更多字体与横屏、重压/极弱线和厂商内存/相机行为未实测，留RD-069。编译/夹具不算真实模糊照片恢复，灰阶处理不保留彩色标注色义。

## 合入与清理

实现及本轮登记已本地保存。当前main仍e4983d5且存在来源未确认的 `scripts/__pycache__/` 未跟踪内容，须在合入资格下重新核对；不删除他人文件或以dirty主线强行合入。原始本地包/截图/日志及独占缓存仍在 `D:/tool/LinkOS/.builds/document-scan-20261019` 和本任务worktree构建目录，待合入/依赖条件确定后按AGENTS清理；没有将其作为长期保留证据。
