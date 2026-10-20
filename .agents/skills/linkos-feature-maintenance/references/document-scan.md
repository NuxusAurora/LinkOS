# 手机文件扫描

当前开发入口已从一级“拍照”二级菜单迁到“摄像头与麦克风”页第一排“扫描”，点击直接启动 `DocumentScanActivity(capture=true)`；扫描仍可离线使用，处理、缓存、发送与权限边界不变。正式0.2.8/code11仍是旧拍照二级入口；本轮验证与合入状态以最新交接为准，实体继续唯一清单。

展平扫描0.2.8/code11候选71028123cbee8fd0e43515b2451ec9580943dcda，#690重新验证core143/设备10+1+1及真实APK差分1通过，真实纸张仍RD-069。发布状态集中Release_0.2.8_2026-10-20，不能沿用旧0.2.7发布结论。

当前展平实现 `59c6d4b7d3a3f299d68675b9a3ff0933efcdcc07`，#687/143+10+1+1，真实纸面RD-069待测。[设计](../../../../docs/plans/Document_Flatten.md)、[证据](../../../../docs/verification/Document_Flatten_2026-10-20.md)。

- core `DocumentGeometry.kt`：复制不可变8点、投影中点、透视＋平滑曲边网格、48×48折叠/越界检查、有界双线性采样；`PaperOutline.kt`只接受完整可见明暗纸边，接触照片边缘或不确定时原幅回退，不能按亮区裁掉表格。
- ViewModel保存已应用几何/增强，草稿独立；编辑禁止发送，取消不改PNG，失败不覆盖旧文件。ScanImages先完成预览再原子替换输出；原图不变。
- UI大图与裁边/展平/增强工具，角点及边中点48dp；手势必须单次内累计位移，不能依赖逐事件重组。重测DocumentWarpTest与DocumentScanDeviceTest，断言实际节点位移、渐变整表回退、非法折叠和失败保留。
- PhotoMenu二级入口，ScanActivity的capture与PeripheralActivity的startPhoto仅首次创建消费，防重建重复拍摄；仍走既有权限/相机互斥。

2026-10-20扫描已随0.2.7/code10发布：版本7584929，#678 core136/双APK/lint0错、签名NSIS/公开0.2.6实际差分及篡改拒绝、API36扫描/更新9与APK差分1、正式EXE/API通过，#680合入及#681一次发布通过。业务源码保持2950e831；用户省略公网完整载荷下载，清单/HEAD及服务器摘要通过。准确四SHA/票据/清理见[0.2.7记录](../../../../docs/verification/Release_0.2.7_2026-10-20.md)，实体继续RD-069，不把模拟器图案算作实际纸张验收。

2026-10-19 用户要求拍照后纸张漂白、文字/表格清晰化，并确认先做清晰扫描图片。实现c755ab3，#581 core115/双APK/lint0错/API36设备8与深色大字体1、原生预览和限定解耦通过；真实纸张/OEM/双端收件待RD-069。[设计及边界](../../../../docs/plans/Document_Scan.md)、[准确证据/包装器误报更正](../../../../docs/verification/Document_Scan_2026-10-19.md)。

2026-10-20用户明确合入：集成2950e831保留main0d82e72/0.2.6/code9，#674 core136/双APK/lint0错/API36设备9及深色大字1、原生预览/限定解耦通过。SelectedFile保持content=null普通PNG，沿用新valid/release默认契约，不混用媒体剪贴板和相册保存。RD-069仍待实体；本次未发布或安装日常，历史版本证据不扩大为本集成通过。

## 入口、归属和边界

- `PhoneLayout.kt` 不再保留一级拍照或 `PhotoMenu`；非导出 `PeripheralActivity` 的“扫描”只导航到 `scan/DocumentScanActivity.kt`。扫描页组合系统相机、只读模型与原 `TransferController.send`；无电脑也可预览，不假造设备，发送瞬间重查本次选择的认证电脑。
- `core/DocumentEnhancer.kt` 为无 Android 依赖的像素纯处理。90%分位局部纸张亮度、平滑插值去阴影、灰度/温和对比增强；纸张参考下限保留深色表头的白字对比。保持细线/灰阶，不用二值化抹数字。取消检查按行，像素上限600万。
- `scan/ScanImages.kt` 有界全尺寸 JPEG 解码、EXIF八方向、最长3000、600万像素、PNG无损输出；1400长边预览与处理bitmap分离。输入128 MiB、PNG/发送32 MiB上限，处理仅在后台。支持有界透视和曲边展平；不把失焦恢复/OCR/任意折痕还原当成已实现。
- `ScanViewModel.kt` 持有 SavedStateHandle 的受限UUID会话名、单异步任务、只读 `ScanState`、私有cache `document-scan/scan-<uuid>/original.jpg, scan.png, scan.part`。配置切换保留；进程恢复重新处理本会话原图；新会话仅清理无活动owner的同名固定文件。处理失败、取消、退出清理自己的文件，已发布给Compose的bitmap交给GC，不能提前recycle渲染线程仍使用的图片。
- `DocumentScanScreen.kt` 显示原图/扫描效果、双指缩放与拖动、重拍/发送、目标与短错误；复用PhoneTheme/PhoneHeader、safeDrawing、语义字号和48dp按钮；遵循ios-hig-design与avoid-ai-design的原生/克制原则，不修改其他卡片/胶囊。
- 复用独立 `PhotoFileProvider` 组件，`photo_paths.xml` 追加私有扫描root，授权仅本次original.jpg，返回/退出撤权；不能合并photo/update provider组件。新root不改变原外设拍照的request/peer/deliver生命周期。
- 点击发送后有界读取PNG快照，在主线程调用已有文件服务；SelectedFile每次open返回独立ByteArrayInputStream。确认入队后退出扫描并清理文件，原文件进度继续；不依赖扫描页面存活、不取消别人的传输，也不承诺电脑已收到。普通文件接收，不新增图片剪贴板协议。

## 修改与验证

先按测试队列技能取第一阶段号，然后用独立Gradle项目缓存构建`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`。无新依赖、无需构建Windows。仪器目标显式`emulator-5580`：

```powershell
rtk proxy adb -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.scan.DocumentScanDeviceTest,dev.linkos.app.peripherals.SystemPhotoDeviceTest -e scanScreenshots true dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

要求JUnit OK与无instrumentation失败。`DocumentEnhancerTest`覆盖渐变阴影、细线/小数字、非二值灰阶、尺寸与取消；设备覆盖JPEG/EXIF/PNG/原图不变、无效输入/越界会话名、原生切换与重建、清理后字节源可重读、真实AVD系统相机取消/重拍/结果。真实纸张/中文小字/印章/严重折痕阴影、OEM相机、实体发送与电脑PNG哈希留唯一真机清单。

功能验证与最终调用链解耦审查分别报告；原始截图/日志/安装包按AGENTS收尾删除，保留短版本/票号/结论，恢复从源码重建。
