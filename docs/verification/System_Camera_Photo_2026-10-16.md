# 系统相机拍照

## 2026-10-16 · 实体#437与#438

#436已将e006966快进main，实际332输入与#434一致。#437两端已更新phone-package-434/delivery-434，Huawei同签/首次安装时间和数据inode/停止时信任库和偏好保持；电脑普通PID24068身份/信任/配置保持，真实页面正常。用户在实际com.huawei.camera确认“现在清晰，对焦正常”；ADB快门及确认，3072x4096原JPEG送达、PIL完整解码、CF_DIB+CF_HDROP指向实际照片、全部MediaStore图片ID无新增、私有system-photo空且无采集服务。第一张成片仍模糊，未据取景直接认定成片通过；#438用户放稳后重新系统对焦/拍照，实际查看第二张键盘主体清晰，回传/clipboard正常且退出清理通过。**photo系统相机与成片子项通过**；原camera网络流/麦克风/后台及其他集中矩阵继续待测，不将此结论扩大。实现eb2384b；本轮未推送。

证据：`.builds/system-camera-photo-20261016/deploy-437`与`retest-438`，含私有备份、准确APK/配置回执、收件快照/图库与清理记录；隐私资料不提交。

实现eb2384bbe872c91a64d6f253f73d5ba62283d22a，基线main98b1218。#431全屏大小/流畅用户确认通过，但取景与成片都模糊，对焦子项失败；两端428保原身份配置更新，照片已送达/图片剪贴板就绪、采集退出，用户随后要求系统相机。新photo入口使用SystemPhotoActivity/TakePicture及单文件FileProvider授权；Camera2实时camera/microphone保持。#434最终两APK/lint/设备10、系统相机取消重拍/90与0旋转/实际TLS照片和图库/临时清理（设备1宿主1）通过；core98及Camera2回归设备1宿主1同源#433。正式custom-protocol配套phone-package-434/delivery-434已保存；332输入source-434.json、artifacts-434.json和系统相机截图在.builds/system-camera-photo-20261016。OEM对焦、回传、相册和原配置仍待真机，不以模拟器代替。限定解耦和主代理复查通过，不推送。

更新入口SystemPhotoActivity.kt、PeripheralActivity.kt的photo分派、AndroidManifest的非导出provider与photo_paths.xml（只开放system-photo私有cache）；PhonePeripherals继续拥有deliver/最终文件清理，协议不变。保存request/peer/唯一文件和待处理结果供重建；返回后仅同peer且原photo仍active可发送，断连/取消/失败撤销URI并删除该次文件；拒绝共享camera正在占用时同时开系统相机。调用真实ACTION_IMAGE_CAPTURE+EXTRA_OUTPUT，不用缩略图data，保留JPEG/EXIF（Windows原生剪贴板已有方向应用）。系统应用UI/硬件对焦由厂商负责，图库是否额外保存必须实测，不承诺OEM行为。用systemPhoto=true/cancelFirst=true与LINKOS_SYSTEM_PHOTO_CANCEL_FIRST=1运行PeripheralBridgeDeviceTest+android_peripheral_host；不传systemPhoto保留直接Camera2服务回归。

#432系统相机实际回传通过但lint发现readNBytes为API33，已改DataInputStream.readFully支持API31；#433后补结果处理重建与加载超时路径，#434复验通过。图库/私有缓存属于第一阶段结果，Huawei仍待实测。官方契约：https://developer.android.com/guide/components/intents-common 。
