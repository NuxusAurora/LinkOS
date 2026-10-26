# LinkOS 0.2.26 / code29 · 2026-10-26

状态：0.2.26/code29已正式发布服务器；修复冷启动TLS下载问题，实现640f0f0，第一阶段#1155/导出#1156/合入#1157/发布#1158与完整公网核验通过。组件1.0.0/code1保持独立可选，不重发；真实游戏仍待集中验收。

## 修复与边界
- module_packages::download_client在构建reqwest Client前安装原ring默认CryptoProvider，若已初始化则保留原选择；不依赖Wi-Fi或其他业务先运行，不改变HTTPS/证书/主机名/签名/摘要/固定源及超时。独立全新测试进程验证无预装provider时能构造Client，防止并发网络测试掩盖。
- 解耦复核通过：只改组件下载适配器工厂与原八版本字段/唯一公告；UI、会话、输入、驱动、组件协议和独立卸载归属保持。具体初版发布/六载荷摘要与失败诊断见Release_0.2.25_2026-10-26。

## 第一阶段 #1155
- 645项归一化输入SHA256 c1ed67971e0f6a1bc3b55461b97bba27d568ea8223255844082be5d986765e8a，结束逐项一致；未改功能/原生源码复用#1151适用证据。Node38、公告3、独立冷启动子进程回归1、phone_update门槛8、实际签名/篡改拒绝/精确Windows差分/真实组件虚拟设备ACK及卸载3通过。
- Android主/测试APK和lint0错、优化release/同签完整NSIS完成，原APK证书保持；14份包内公告与唯一源全字节一致。主程序不捆绑手柄APK/EXE或驱动；组件仍原1.0.0/code1。
- 官方只读LinkOS_API36/Android16 x86_64/显式5580：实际新版公告1、设置/桥2、精确0.2.25→0.2.26 APK重建/原签名/拒改1通过，已查看0.2.26实际公告截图。既有AVD release-delta先同盘保全、finally恢复，自有overlay退出丢弃。
- Python双端0.2.25→0.2.26全字节重建通过；基线为刚发布且完整公网SHA核对的0.2.25固定候选，没有重新下载或改旧包。
- 实际NSIS包内EXE acd031bedae82b4c0d63f7bedb32781e54ef504e1ad6f4b9129e56d02f203bbd，与delivery仅原Tauri NSS/UNK标记差异；API实报0.2.26/测试实例禁用更新。未建立Wi-Fi会话的全新实例从正式HTTPS源完成组件下载/签名安装、单独卸载，3份原主状态文件SHA保持；不会再出现旧worker panic。
- 辅助启动器仅重定向stderr使捕获stdout句柄等待；查明无API连接后，通过独立本机API完成实际下载/卸载并正常停止，启动器随后结束，未改产品绕过或隐瞒旧版下载失败。测试根13164与版本实例均退出，自有AVD29556已停、5580不可达，所有构建/仪器结束后passed释放票。

## 固定载荷

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.26_x64-setup.exe | 19278243 | 06d69b07b6af6a6a1d5804a49a9dc4c8fedefcec835d732cfd9cdeb7a16860c4 |
| LinkOS.apk | 41077741 | 90478761e41bb91a78b4eef475261fe9d5f1472eb5dfc218ff696ecc95d7bb4c |
| android-from-0.2.25.ldp | 54401 | 4cbf5748255e74ab016eeb96039f0336cd3333972709865bd3abb2e040b54322 |
| windows-from-0.2.25.ldp | 19234784 | c6871437196b09d7659bcbb58bbf4359254cab1aa070d8b2db64304f1caf896c |

## 限制
真实手机到实际游戏/触感/延迟与驱动/OEM仍RD-104，ADB真实网络/OEM仍RD-103/101，实际更新拒绝/中断/系统安装仍原RD-059/060/066待集中；本轮不安装日常或推送Git。缓存/服务器暂存仍为发布依赖，收尾按用户偏好清理；正式新旧载荷保留。

## 正式导出 #1156
原exporter绑定640f0f09f9b2b800e59f509d7365430e43ec9852与#1155 passing回执，四SHA/精确0.2.25基线/双端差分复建与原publisher.validate通过。唯一公告与双平台article静态预演通过，移除新article全字节恢复旧页d6585d4f。组件1.0.0/code1和原签名/路由保持，不重发组件。


## 合入、发布与公网结果
#1157将main从ec30a9b固定ff-only到ab3b83d5e7407818927b9358e2ff93f49f6e471c，645项实际归一化输入全部一致，干净状态确认后立即释放main锁。
#1158在严格SSH已信任hostkey/原密钥和唯一r026目录上传后，原publish-linkos.py一次返回published；NGINX语法/重载、主清单/差分路由通过。公告辅助脚本同aurora-release锁、原页SHA守卫，仅追加0.2.26 article，原页d6585d4f4f637ef7a6c489958718467e2c8bf590372d47165b2255227327c2d3全字节保持；新页SHA256 cb05e34bde5e9d20880d788ae83a984d42a326f48cf881156c79d5e4a80dffa8与公网完整正文一致。两个publisher本版本各执行一次，无覆盖旧版本或自动重发。
五主JSON（两latest/两delta/Windows不可变公告）、两组件manifest与原始签名、四新载荷及两独立组件全部从公网通过有界1MiB的206/Content-Range读取完成完整SHA核对。新四SHA见表，组件仍为Android c33f1defa29b807b051573b4b4f577bf841e3211472539de8e6a967b13bbacdd、Windows 47991e3969f860c107c1f568e79423e16b11a8bbb1218cf97d310664cb08ad81。官网index→app→tools版本链和下载入口、同版本双平台公告逐项一致。
下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.26/LinkOS-0.2.26-setup.exe)、[Android 12+](https://nuxusaurora.cn/updates/linkos/android/29/LinkOS.apk)、[更新公告](https://nuxusaurora.cn/projects/linkos/updates/)。手柄由两端设置“可选组件”主动下载、独立卸载；共享驱动仍需本人系统确认，不随组件移除。
真实手机/电脑日常安装均未代更新，Git源码未推送，真实游戏/RD-104及ADB/OEM/RD-103/101、真实更新原条目保持待用户集中真机测试。

## 清理与交接
完成公网核验后，在aurora-release锁下重核八个正式新旧文件SHA与当前0.2.26/code29/公告SHA，删除本任务r025主/组件与r026三个上传目录、两个发布备份：50文件、163,050,710逻辑字节，精确路径已不存在；正式0.2.24/0.2.25/0.2.26和组件1.0.0载荷保持。
本地停止所有自有EXE/组件/AVD/构建后，核对精确绝对路径、无跟踪文件/重解析点/活动依赖，删除D:/tool/LinkOS/.builds/release-gamepad-20261026、worktree自有Android .gradle/.kotlin/三模块build、Windows dist/gen/target以及r025-gamepad、r025-module-diag、r026-gamepad、r026-version四个隔离profile：共10,822文件、3,172,255,355逻辑字节。自有.tools与windows/node_modules两junction仅解除入口，共享目标、日常安装、用户资料及驱动保持；原始包/签名副本/日志/截图/XML/回执/诊断脚本已不可用，必要时按源码配方与不可变正式包重建，不把原始路径称为仍可复查。
沿当前聊天primary checkout保护保留干净源码worktree与已合入分支，不绕保护强制删除。workbook自有活动条目已移除，其他任务记录保持；逻辑字节不等于准确净磁盘释放量。#1159仅限定文档静态收尾，无新增产品运行/安装或发布。
