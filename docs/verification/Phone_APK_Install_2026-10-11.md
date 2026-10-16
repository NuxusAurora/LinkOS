# 手机 APK 覆盖安装（2026-10-11）

2026-10-16归档补充：原安装来源APK已保全到D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved/artifacts/peripheral-session-fixes/LinkOS.apk，原SHA256不变。旧checkout已管理归档；下列实际执行命令保留当时C盘路径，后续读取文件使用保全位置。详见[释放记录](Old_Worktree_Release_2026-10-16.md#peripheral-session-fixes所属聊天归档完成379)，本次没有重新安装或功能验收。

用户要求“帮手机安装apk”。本轮只安装2026-10-08目录预算/内部外设页修复产物并核对启动。日期使用America/Los_Angeles；手机系统安装时间单独保留。

- 主线起点：`09a1357262502e8f81c4dccf964781883d7185ca`；功能实现`69f887cb14522b1a322f956c4fd7956895c20c0b`。
- APK：`D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved/artifacts/peripheral-session-fixes/LinkOS.apk`，37,815,907字节，包名`dev.linkos.app`，versionName`0.1.0`、versionCode`1`，minSdk31/targetSdk36。
- SHA-256：`99a9464c16409e9ce95f124845c955e810e40bc855c76911bcd6826098fdb3bb`，与[第一阶段#189/#190证据](Peripheral_Session_Fixes_2026-10-08.md)一致。
- 物理USB目标：HUAWEI PLA-AL10，serial`3EV0225618004634`。所有设备命令显式指定该serial。
- FIFO **#193** active/ready后安装，passed释放仅代表安装与启动成功。**#194**仅维护文档、静态核对和本地提交，不增加测试结论。

实际安装与启动命令：

```powershell
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 install -r C:/Users/jacky/.codex/worktrees/peripheral-session-fixes/LinkOS/artifacts/peripheral-session-fixes/LinkOS.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell am start -W -n dev.linkos.app/.MainActivity
```

安装返回`Success`，MainActivity冷启动返回`Status: ok`，应用PID2444。aapt核对源包元数据；`pm path`取得设备base.apk实际路径后，`shell sha256sum`确认其SHA-256与源APK完全一致；`dumpsys package`确认installed=true、stopped=false。firstInstallTime仍为`2026-09-28 19:15:11`、ceDataInode仍为515924，lastUpdateTime更新为`2026-10-11 19:56:36`（手机系统时间）。使用install -r且未卸载/清数据，应用数据目录保持；没有逐项读取配对数据或重新绑定。

持久原始回执：`D:/tool/LinkOS/artifacts/phone-apk-install-20261011/receipt.json`（ignored）。所有一次性ADB命令已退出，没有启动测试宿主/模拟器、添加reverse或生成夹具；手机LinkOS留运行供用户使用，ADB服务保留。workbook活动条目清理，无独立临时缓存需删除。

本轮没有源码修改、重建或电脑EXE替换；没有执行自动回归、虚拟机、真机功能或视觉验收。原第一阶段证据见上述链接，RD-036–038及其他[真机待测项](Real_Device_Pending.md)状态不变，继续待用户集中真机测试。本地文档提交，不推送。
