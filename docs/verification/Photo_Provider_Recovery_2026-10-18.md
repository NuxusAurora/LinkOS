# 系统相机保存恢复 · 2026-10-18

## 2026-10-19 · 已合入与原始产物清理

修复8063233及本轮交接已随0.2.2进入main（228d4ed及后续提交），四个实现/回归文件在main核对一致；原管理worktree已归档并确认磁盘/Git登记移除，自动跟进已删除。下方保留当时测试的文字摘要，不代表仍有原始文件。

用户明确授权删除安装包、备份和验证证据：已删除整个D:/tool/LinkOS/.builds/photo-recovery-20261018-01a152bb，共140文件、131,799,216逻辑字节（125.69MiB），复查路径不存在。原APK/测试APK、私有数据备份、原始日志/截图/XML/测试报告/清单/诊断脚本均不再可用；不保留新的大体积清理证据。Git源码/测试及本文件文字结论保留，日常安装、用户收件与其他任务不变。后续需复验时从源码重建，不能把本次历史通过当作新版本验证。

用户随后明确要求“直接合入，我给予你授权”，本次纯文档合入按该最新指示不再等待共享队列；不变更任何现有票/锁或测试资源。候选将workbook.md恢复为原main提交内容，使main上其他任务的未提交登记可原样保留；合入仅影响AGENTS、HANDOFF、RUNBOOK和本文件，并核对该未提交文件前后字节一致。此授权仅用于本次文档收尾，不设为以后绕过队列的规则。

实现8063233901d1b1f481d236c8f45afb374a2c9b6c，codex/photo-provider-recovery，基线main5b7ad428。第一阶段#516及Huawei拍照单项#519通过（RD-063）。本地修复已同签覆盖手机，仍0.2.1/code4；正式发布须递增，不覆盖旧公开载荷，Windows实现/安装保持。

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

## 第二阶段单项#519

真实Huawei API31，原版本0.2.1/code4与修复APK签名SHA256同为fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783。保存phone-original.apk及停止时phone-before-data.tar，核对当前user0；install --user 0 -r成功，实际安装APK SHA与第一阶段相同。firstInstallTime仍2026-09-28 19:15:11，ceDataInode仍515924；安装后再次停止时四份偏好及trust.db/WAL/SHM共7文件SHA逐项不变。重开原绑定Wi-Fi恢复，未重绑或清数据。

先请求b37d8f…打开系统相机后返回，电脑stopped“手机已取消拍照”，私有目录空；再请求b39aa2e6f0564542b5361f31539635db，实际快门/确定后正常返回PeripheralActivity“文件已发送到电脑”，电脑completed/clipboard=true。3072×4096 JPEG完整解码，1,484,309字节，SHA256 8d2a97e28df685bb4ff95f73655256899436a0ec98fd7754ea6296a882dc54c2；实际Win32 CF_DIB/CF_HDROP均存在，后者仅一文件且与该request收件路径一致。real-verification.json保存准确路径/摘要；fixed-*.xml与日志记录实际界面/状态。

图库全部图片ID前后逐字节相同，system-photo目录空，系统相机已退出且无活动camera client；远端XML清理并返回手机主页，普通两端留用。无测试host/reverse/自有后台进程，#519清理后passed释放。成片可解码/回传通过，不新增主观对焦或其他OEM视觉结论。

用户明确授权通知“构建并发布安装包差分更新”聊天纳入8063233；已传达并补充真机结果，该聊天确认暂停未含修复的候选、同步后重建。其0.2.2包仍需自己验证，本轮证据不代替该版本验收或发布。

## 后续与合入条件

RD-063仅关闭本机正常实拍/取消重拍/原状态保留/清理子范围；旋转、断连、硬件占用、其他OEM、后续更高包系统安装确认继续待集中。main仍5b7ad428且有其他camera-flip任务的未提交workbook登记，未达到干净合入条件；不改/提交他人登记，保留已提交设计分支与worktree，待main可用后另领合入FIFO快进。未推送或公开发布。

收尾已将core测试XML及lint XML/HTML、两APK/摘要复制到稳定证据根；验证不再依赖worktree生成目录。独占android/app/build、core/build、.gradle、.kotlin四目录移除，回收123,596,753字节（约117.9MiB），cache-cleanup.json留证；共享JDK/Gradle依赖与其他任务保持。设计worktree因main合入条件未满足保留，未称已归档。
