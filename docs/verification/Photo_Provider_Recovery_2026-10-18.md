# 系统相机保存恢复 · 2026-10-18

实现8063233901d1b1f481d236c8f45afb374a2c9b6c，codex/photo-provider-recovery，基线main5b7ad428。第一阶段#516通过，实体修复版安装/回传待本轮单项复测（RD-063）。本地标记仍0.2.1/code4，正式发布须递增，不覆盖旧公开载荷；Windows实现/安装保持。

证据根D:/tool/LinkOS/.builds/photo-recovery-20261018-01a152bb，原始手机资料仅ignored保存。

## 根因及失败

#514 Huawei API31/0.2.1原绑定Wi-Fi在线：系统相机能取景/快门，确定后卡“正在保存照片...”，日志openOutputStream fail: uri is invalid，私有JPEG零字节，电脑photo仍starting。自动更新9a4bb97新增update provider，和既有photo都注册同名androidx.core.content.FileProvider；包有两个authority、实际只启动update组件。

#515 LinkOS_API36/emulator-5580在原manifest+新回归准确复现两项失败：同组件，以及实际ContentResolver报photo authority不匹配update。red-build.log/red-device.log为证。[Android ActivityThread](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android13-s3-release/core/java/android/app/ActivityThread.java)按package/name缓存本地provider，与实测相符；[FileProvider指导](https://developer.android.com/reference/androidx/core/content/FileProvider)提供子类注册模式。

#514已停止悬挂photo、退出相机，system-photo空/无camera client，远端XML清理。**更正#515“原APK恢复”备注**：AVD原APK是code2，恢复被INSTALL_FAILED_VERSION_DOWNGRADE拒绝；未加-d/卸载/清数据，AVD保留code4测试包，原APK留avd-original.apk。#516申请/收尾已明确更正。

## 修复与解耦

Manifest分别注册peripherals/PhotoFileProvider.kt、update/UpdateFileProvider.kt两个空子类，保留原.photo/.update、两个路径XML、非导出与临时授权。SystemPhotoActivity/PhonePeripherals继续拥有照片结果/撤销/缓存清理，AppUpdates与系统继续拥有签名/安装确认。

限定解耦复查通过：Manifest→独立AndroidX组件→各自私有cache根；两个调用方仍按原authority调用，无共享业务状态/反向依赖，不合并目录。协议、UI、权限/生命周期不改，不扩大为全库结论。

## 第一阶段#516

JDK D:/tool/LinkOS/.tools/java/jdk-21.0.12.1+1；GRADLE_USER_HOME复用主工作区.tools/gradle-home依赖，输出在设计worktree。

```powershell
rtk proxy .\gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --max-workers=2 --console=plain
rtk proxy <adb> -s emulator-5580 install -r <当前app-debug.apk>
rtk proxy <adb> -s emulator-5580 install -r -t <当前app-debug-androidTest.apk>
rtk proxy <adb> -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.FileProviderIsolationDeviceTest,dev.linkos.app.peripherals.SystemPhotoDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

core107/0失败/0错误/0跳过、双APK/lint成功（green-build.log）；API36 OK(4 tests)，实际双authority/root读写和互拒、独立非导出组件/临时授权、命名/JPEG校验（green-device.log）。171输入source-green.json；artifacts-green.json。修复APK SHA256 b9d377c1c045f5497d78c42ee6948f30dfeb351853f7dbd01116140f87ec70ed，38,824,612字节；测试APK SHA256 3a8be704ef6e8bde3b58645a634b73d2304da736cf50f5bffa5dd63b7b908086。仪器/fixture已清理，app force-stop、自有AVD关闭，无host/reverse/端口；释放后立即提交实现。

## 下一步

新FIFO票下备份真实手机原APK与停止时配置/信任摘要，核对签名/用户/安装时间/inode，同签覆盖修复APK，原绑定恢复后实拍/确定，核对原JPEG、图片剪贴板、图库无新增及私有清理。其他OEM/更新安装/后台矩阵保持待集中。
