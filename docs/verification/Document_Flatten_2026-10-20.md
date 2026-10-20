# 扫描展平 · 2026-10-20

实现 `59c6d4b7d3a3f299d68675b9a3ff0933efcdcc07`；基线main e7f32141。最终459个规范化源码输入SHA256：11a8c1af43f934c86cc4416536e615e976850e1f0f6c733a057bbe978c52cde9，测试前后相同。

第一阶段#687：JDK21、离线Gradle `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug` 成功；core143项。官方LinkOS_API36 / emulator-5580 / Android16 API36，DocumentScanDeviceTest5、SystemPhoto2、FileProvider2、AutoPhotoGate1，共10项；深色font1.3曲边测试1项、横屏预览重建1项通过。实际拍照二级菜单、系统相机进入/取消、完整表格预览、曲边手柄移动超过24px及曲线跟随、浅深/大字/横屏已查看。设置已还原、应用和自有AVD退出后释放票。

#685虽然自动测试通过，实际预览发现全幅阴影表格误裁，整票failed；改为只接受不接触照片边缘的完整纸边，增加整幅渐变表格原样回退回归。#686发现手势事件快于重组时位移丢失，整票failed；改为手势内累计并加强原生位置断言，最终#687通过。不把早期通过项替代最终验收。

限定自审/解耦：几何/轮廓纯core，无Android/UI依赖；系统图片适配器负责EXIF、采样、临时文件和原子替换；ViewModel区分已应用/编辑草稿，编辑不能发送，折叠网格/失败保留上次输出；UI只发命令。普通PNG发送沿用现有可信文件服务；无Windows/协议/联网模型依赖变更。已复核取消、尺寸上限、原图保持、重建和会话清理。

设计应用ios-hig-design/avoid-ai-design及widgetkit/activitykit适用原则：内容优先、48dp目标、紧凑工具、只读状态、忙碌禁用及终态清理；不使用Apple API。适用HIG自评8/10，实体触摸/读屏矩阵未验收。已有全局悬浮胶囊可能覆盖局部画面，保持既有行为，集中真机时核对可移动性及手柄可达。

第二阶段RD-069待用户集中真机测试：真实斜拍、平滑卷边、中文小字/弱表格线、原图对照、角点/曲边手动微调、取消/重置/非法网格、权限/内存/进程恢复、真实电脑PNG收件。只近似展平可见平滑纸面，不恢复遮挡或背面内容，不承诺任意折痕、OCR或可编辑表格。公开服务器仍0.2.7/code10，本轮未发布。

原始日志/截图/APK和构建缓存仅临时使用，完成合入后按项目规则清理，仅保留本记录文字摘要。

app-debug.apk：39497707 bytes，SHA256 `14e7434c5fadda4c9bd0813d797ce66418a09517624284811494cc1e336d9f22`。

app-debug-androidTest.apk：2131701 bytes，SHA256 `80ad04d4a72eb87d0854d21ca7c1ab7034a2b88abe8c72da8ef64c34ab527991`。
