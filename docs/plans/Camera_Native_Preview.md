# 手机取景连续性修复

实现94a6d87，第一阶段#418已通过，实体与部署仍待执行；证据及原失败/限制集中docs/verification/Camera_Preview_Performance_2026-10-16.md。TextureView已处理sensor方向，矩阵只补设备旋转和Fit；显示可见性独立于lease存活，HOME移除本地target但保留consumer，回前台恢复。Display监听覆盖180度，并在detach解除。

2026-10-16基线mainf9b744a；#414用户确认按钮/滑动正常，仅取景画面不连贯。此前photo-only约15fps逐帧YUV→JPEG→Bitmap本地显示；当前相机线程18–21%单核，不能把低CPU/gfx少超时当取景连续性通过。

采用Camera2直接输出SurfaceTexture，TextureView消费同一输出并显示方向/Fit变换，设备支持时请求30fps；photo-only不再请求YUV流，不执行逐帧JPEG转换。电脑camera流继续使用既有YUV处理/15fps节流/LPAV预算，仍与本地显示独立；照片保留原JPEG分辨率/质量/方向及手机确认快门。设备不能配置直接预览+YUV+JPEG组合时退回原bitmap路径并留证，不冒充硬件预览通过。

解耦与生命周期：CaptureService持有Camera2、Surface和输出owner；CameraPreviewOutput是Android系统适配器，不依赖Compose、Activity或业务控制器。UI只持显示lease，TextureView销毁返回false避免平台释放服务所有的texture；owner与显示lease均释放后才释放texture。快照只公开必要尺寸/方向与本地显示输出，不进入网络协议；UI不控制拍照授权。老Camera2代际不得发布已关闭输出；关闭/取消/断连/旋转/回前台须检查无残留、无使用已释放资源。

顺序：先实现输出生命周期/方向矩阵及测试，再接服务的原session和UI；扩展实际Camera2/TLS仪器测试，验证无本地bitmap路径、实际frame-present回调、采集期间旋转及HOME返回仍更新、真实快门/无图库/临时清理与停止。按FIFO做第一阶段，查看实际预览截图；桌面必须使用正式tauri/custom-protocol并真实看窗口。通过后提交/登记RD-051/排队合入，再保留原配置更新完整两端、实体取景帧与用户体验复测。暂未实现/验证时保持待测。

方向/缩放参考Android官方Camera2 camera-preview文档：https://developer.android.com/media/camera/camera2/camera-preview 。UI继续应用已读取ios-hig-design的Fit内容/安全边距/可见主操作及avoid-ai-design的inside-design-system精确修改，不新增说明或装饰。
