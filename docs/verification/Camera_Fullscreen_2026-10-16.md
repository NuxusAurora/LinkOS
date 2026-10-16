# 全屏相机验收

全屏相机实现 f02228f62638c4883977a17a137519695c0d1b8a：第一阶段#428两APK/lint、8项设备测试、实际Camera2横竖屏全屏尺寸/旋转/HOME返回/拍照TLS与图库及临时清理（设备1/宿主1）通过；core98沿用同源#425，配套custom-protocol正式包已构建。428桌面页面检查因用户Esc停止，仅复用同源425页面证据。原生服务/协议/原JPEG与绑定配置不改；centerCrop仅本地取景，系统栏退出恢复。使用ios-hig-design/avoid-ai-design落实满屏画面、48dp操作与88dp快门，限定解耦及主代理复查通过。实体全屏视觉/流畅、横竖屏、快门/停止及系统栏待复验；原RD-051网络camera/麦克风矩阵仍待测。证据与摘要在.builds/camera-fullscreen-20261016（source-428.json329项、artifacts-428.json、portrait/landscape-428.png）；不推送。

#425/426系统UI ANR与首次全屏教学遮挡，#427原生预览缺无障碍节点使尺寸断言失败；#428补节点并处理模拟器已观察到的系统教学后全链路通过。旧失败保留；#427超时清理触发旧传输关闭异常，不将其计通过。

源码入口CameraCaptureScreen.kt只负责展示及原快门/停止回调；PeripheralActivity按capture与camera状态切换；LocalCameraPreview与CameraPreviewOutput仅控制显示裁切和native无障碍。不可另建Camera2会话、改变照片尺寸或网络帧预算。更新后测试8项、PeripheralBridgeDeviceTest横竖屏/返回/照片链路，并做实体视觉确认。
