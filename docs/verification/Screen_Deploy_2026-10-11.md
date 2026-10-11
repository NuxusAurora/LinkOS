# 已验证投屏版电脑程序替换

2026-10-11 用户要求“替换”，随后明确选择“先只替换电脑”。本次电脑替换完成；手机安装取消，实体手机仍为此前已安装的无投屏 APK。没有启动手机投影、修改生产绑定或新增真机功能/视觉验收。

## 来源与实际结果

- 源码实现 `770b9f079a1d3e929a7d913d445c9a77c5da5391` 已合入 main；部署起点 main `70b2ad7e722bc6b858ab8dc00f230e201d7995c7` 与该实现的运行源码 diff 为空。本次复用[第一阶段 #205 的准确产物](Screen_Recovery_Integration_2026-10-11.md)，没有重建。
- 固定程序 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe` 已从旧版 SHA256 `724d084977d36ae0b5d2f12798e6361aa37e01ec364ee9f6a9458e33ff57a738` 替换为新版 `937980a1c09aef382f7b84d935f4f2bb1666a7506fb33c28817a92bd965a48d7`。
- 相邻 `linkos-media-bridge.exe` SHA256 `14dc422eb32d2dc1f84b94a7ac8325d546ca7cae67b79c1a13e725ba3f7edede`、`LinkOSCameraSource.dll` SHA256 `394ff6134f86eab51391ccd2c5ddd2e45d073a9ccb8f6c1978f83964d2d9f42e` 已与验证来源逐一核对，字节相同，仅复制了改变的 EXE。
- 停止前确认旧 PID46816 的精确路径及创建时间，原三文件成功备份。新版从正常用户 TEMP 启动，PID40800、主窗口非零且持续响应。生产 `identity.dpapi` / `trusted_devices.json` 替换前、启动后及最终复核字节摘要一致。
- 旧三文件保留在 `D:/tool/LinkOS/.builds/screen-deploy-20261011/previous-release`，各 SHA 与替换前记录一致，可按 FIFO 及精确实例核对规则恢复。不得覆盖正在运行的文件或清除生产数据。

## 票据、命令与限制

FIFO #208 仅登记任务及更正过期投屏索引，提交 `70b2ad7`。#209 取得 active/ready 后执行替换及启动核对；首次脚本在任何替换操作之前因 NoProfile 环境缺少 Get-FileHash 而退出，改为隔离脚本内 .NET SHA256 后成功。产品源码未改变。原票包含手机子范围，显式 `adb -s 3EV0225618004634 get-state/getprop` 返回 device not found；用户随后取消手机安装，因此整票如实按 interrupted 关闭，电脑子范围结果 passed。没有安装任何 APK、重启 ADB、操作模拟器、建立 reverse 或遗留测试进程。普通 PID40800 留运行供用户使用。#210 仅静态文档收尾及本地提交，不推送。

实际替换及复核命令副本在 `.builds/screen-deploy-20261011/commands/{replace-desktop,verify-desktop}.ps1`；`artifacts-before.json`、`desktop-before.json`、`desktop-after.json`、`desktop-final.json` 保存产物、进程、生产状态摘要和最终范围。第一次嵌套 PowerShell 清理调用的变量被外层展开，未删除目录，包装命令的成功退出与输出不作为清理证据；随后改用明确路径校验的 `commands/cleanup-cache.ps1`，实际删除并核对不存在，`cleanup.json` 保存最终回执。持久回执、命令副本、旧三文件及新版应用 APK 保留。当前 APK 安装状态只按此前[安装记录](Build_Install_2026-10-11.md)，准备好的新版 LinkOS.apk SHA256 为 `959bdd1a00307515ab4895800658e2606462fea53722f70a5457bcd5753a45ce`。

本次仅文件摘要、备份及启动响应通过；第一阶段证据复用 #205，不新增虚拟机或物理投屏测试。RD-043、RD-036–038 继续[待用户集中真机测试](Real_Device_Pending.md)。电脑启动不证明旧手机具备投屏入口或两端投屏已通过。无功能源码变更，沿用原实现的解耦结论，不增加新结论。
