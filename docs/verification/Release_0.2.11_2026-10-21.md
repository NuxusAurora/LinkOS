# 0.2.11 / code14 通知预览修复发布

用户授权发布到既有服务器。基线aebd074，版本提交ed50e2048e4ec5fc9ea91eee2d3a24d7702e5524，包含9fb5b4f通知修复；仅递增八处版本入口，不改更新/签名/权限职责。不推送源码，不手动安装日常。

第一阶段#731通过：同签Android assembleDebug、原生组件、TypeScript/Vite和优化签名NSIS；APK包名/minSdk/0.2.11/code14及原证书一致，Rust生产依赖minisign-verify按pinned公钥校验签名、受签版本和改一字节拒绝；Python差分5/发布11项、双端真实差分逐字节重建通过。466项输入规范化摘要4d11cb2aa86d67e8b8a6ca83e30f8e6a5f8ee86d650fad4769166c1be610c460，构建后未变。通知前端27/Edge9沿用#729；未新增AVD、真实桌面/手机或安装验收。

| 载荷 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows NSIS | 18278212 | 72bd2b7ec9a4cd752382d01e4e1329b048402db82264e99eea5dff13f838c321 |
| Android APK | 39180767 | 84c57a7652bd24bd6f4471ec8dc7e6e3f506bea4a3ceb129488ba4be992edc80 |
| Windows from-0.2.10 | 18234377 | a36f26456d4e1a1024f93b8a961c7a4ff22ec63694e156e67f61c19146541722 |
| Android from-0.2.10 | 42189 | 07cc894c1243f655aa35831d6cf6f0fa7a084dcdfb657e4d72e5bf02ec45ace1 |

基线为不可变正式0.2.10/code13，NSIS SHA 34aef5b9a13c3637695b6fdab83f4dd57ad65cf431ee5daa4139a3025e37378d，APK SHA f3301ef5717f3f1b0aa3f594f22c429c9339b39230efd0383ce0ea61a04cb103，经SSH取回核对。Windows差分接近完整包，Android约42KB，客户端仍按实际更小且基线匹配选择。本机publisher预校验初次默认GBK解码失败，显式Python UTF8后通过，未因此重建包或重试发布。

限定解耦复查通过：版本元数据、构建器、原签名、差分转换和发布器职责保持；预览业务代码与#729相同。真实通知连续更新、多屏DPI与安装异常仍RD-065/059/060待用户集中验收。

## 发布与清理结果

#732固定54f9c8a6e202759c5126dd085962b8b09a11de69快进main，466项输入与被测源码一致，干净检查后释放；#733经原发布器及aurora-release锁一次发布成功，回执时间2026-10-22 04:59:07 UTC（本地10月21日）。四公网JSON（两latest/两delta）与候选完全一致、四下载HEAD大小正确，服务器四新载荷及两旧0.2.10载荷SHA一致。未重复公网完整载荷下载，不称公网下载SHA通过；未手动安装日常、发布GitHub或推送源码。

下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.11/LinkOS-0.2.11-setup.exe)、[Android](https://nuxusaurora.cn/updates/linkos/android/14/LinkOS.apk)。两端自动更新清单均已更新，实际系统安装及通知桌面效果仍按唯一待测清单记录。

服务器本轮暂存/home/ubuntu/linkos-release-011-notifications-20261021及回滚备份/var/backups/nuxus-homepage/linkos-0.2.11-20261022045907在锁内核对归属/无链接后删除，共21文件75809576逻辑字节，正式新旧载荷保持。#733已释放，部署及SSH进程结束。

本地任务缓存D:/tool/LinkOS/.builds/release-011-notifications-20261021及设计worktree内Android build/.gradle/.kotlin、Windows dist/gen/target共6776文件2410297122逻辑字节已核对无跟踪内容、重解析点和活动依赖后删除；原始包/基线/验证脚本及证据已不可用。两个共享依赖junction已解除，主工作区.tools/node_modules和实际安装/服务器正式载荷保持。文件逻辑大小不等于实测磁盘净释放量。管理worktree已归档，附件为archived_worktree，磁盘目录及Git登记移除；Git可恢复快照保留。#734发布记录15c895d已合入，#735仅文字收尾。
