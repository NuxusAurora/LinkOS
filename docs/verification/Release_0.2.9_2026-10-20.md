# 0.2.9/code12 发布

后续用户授权电脑日常更新：#699从正式Windows地址下载安装包，关闭旧0.2.5进程，NSIS /S退出0；LocalAppData/LinkOS/linkos.exe的ProductVersion/FileVersion为0.2.9，重新启动PID12500。未删除应用数据，不宣称数据逐字节核对或功能测试通过。临时下载包删除被环境策略拒绝，保留.builds/desktop029-install待清理。

用户明确要求上传并跳过检查。源码 c947ea7b42a95a5980d9b06b1b7d3b8731ed2c92，包含手机一级拍照移除、外设页扫描/拍照与摄像头/麦克风两排入口，以及电脑当前版本与手动检查更新。

签名Windows安装包、Android APK及从0.2.8生成的双端差分已打包。未补跑功能、设备或发布后下载检查；发布元数据明确标记 user-authorized-no-check-20261020，不代表第一阶段通过。

首次默认SSH身份上传被拒绝，服务器未修改。用户再次授权后，显式使用既有 nuxusaurora.pem，scp退出0，原发布器在aurora-release锁内返回published、版本0.2.9/code12，退出0；自带nginx语法与清单就绪步骤完成。服务器回滚目录为 /var/backups/nuxus-homepage/linkos-0.2.9-20261020152833。

Windows：https://nuxusaurora.cn/updates/linkos/windows/0.2.9/LinkOS-0.2.9-setup.exe

Android：https://nuxusaurora.cn/updates/linkos/android/12/LinkOS.apk

未安装日常客户端、未推送Git。用户明确授权免复测合入及清理，#697已将固定2c43157ac5ede0d46ab28c82607317de4111634b快进main并释放；未新增测试结论。

任务工作区已通过管理工具归档，磁盘目录及Git worktree登记均移除。本轮.builds、Android构建/.gradle、Windows dist/target/gen共2442325414逻辑字节随工作区删除，原安装包/差分/原始缓存不再可用；未测量磁盘净释放。共享D:/tool/LinkOS/.tools与windows/node_modules仍存在。源码在main及归档保存；正式服务器载荷保持。
