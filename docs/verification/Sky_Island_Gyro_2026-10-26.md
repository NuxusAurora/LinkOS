# 空岛枪战二维点瞄准（2026-10-26）

实现23ef0ec797de3c80e6e7713d51fac2bdb69bbcf9，含main8b9999a；独立codex/sky-gyro-calibration。用户最终规则：yaw/pitch上下左右移动目标，忽略拧转；人物至目标连线为发射方向；P1–P4红蓝绿黄，人物/线/点同色。Android控制器1.2.0/code3、Windows游戏1.2.0已发布；主程序0.2.28、手柄1.3.0保持。旧0.2.28正式发布与清理见Release_0.2.28_2026-10-26。

## 已验证范围

- #1217最终第一阶段通过：708非Markdown输入不变，规范SHA475854c098a9aa0d2a8ce16e3a0fc4338e4c3847ee6dc03ebfab6c71308fe670。JVM10（纯轴向、四屏、正反/同时、拧转不动、100/200/边界/零与坏时间、目标/共享协议向量）；模块APK/AndroidTest/lint构建通过，无lint错误。命令`:skyIsland:testDebugUnitTest :skyIsland:assembleDebug :skyIsland:assembleDebugAndroidTest :skyIsland:lintDebug --offline --no-daemon`。
- 官方LinkOS_API36 / emulator-5580，Android16 AOSP x86_64，Emulator37.1.11、只读无快照。最终模块触摸/音量/完整快照/取消3、私有AtomicFile设置1通过；实际已发布0.2.28宿主SHA4a56e974ad4ea8a744e9b2ce30cdeb5fdbed0635f66d77fa6da4719e7f85f027，单独测试APK使用生产签名管理器验签/加载实际DEX，同一任务宿主。默认100→原生滑条175→真实保存、调零0、焦点保持、独立卸载保留主程序1；1600x900窄横屏/font1.3同项1；真实SensorManager yaw横移/pitch纵移/Z拧转不动、零与settings暂停、调用焦点释放1通过。四张最终截图实际查看，标签完整，调零短Toast为系统反馈。配置/分辨率/传感器复原并结束AVD。
- 原生传感器测试有明确离线前置：仅隔离适配器边界，未建立/伪造联网设备，不当作实际对战或TLS输入通过。源码入口scripts/check-sky-gyro.py，显式serial/ticket/owner；驱动恢复虚拟陀螺仪，旧回调不能复活。
- 同源#1216 Node25（原引擎18+二维7）/发布器12/Cargo1与release构建通过。涵盖双端共享几何、四象限实际发射、旧角度输入兼容、无效/不完整坐标拒绝、重合不扣子弹/道具、场地边界、同色线/点。此前#1213/#1214票据把Cargo写7是笔误，准确为1。
- 最终Windows EXE实际loopback静态路由/页面运行，隔离stdio renderer fixture四席，由真实页面绘制，并实际查看截图。四颜色精确像素均>1200，枪/虚线/点方向一致；不代表四台实体玩家。未代点日常房间窗口、未改防火墙或系统权限。
- 主程序/手机手柄源码不改；game-v1可选成对aimX/Y由原不透明桥转发；引擎兼容旧输入，新控制器需要1.2电脑游戏。Minisign清单与APK同主程序证书由package-sky-island.ps1和实际宿主验证。

补充#1218第一阶段真实链路1通过：原0.2.28 AndroidTest APK的测试代码/manifest不变，仅将三个sky-island资产替换为本轮精确签名1.2清单/载荷并用同debug证书重签、apksigner验证。原GameRoomDeviceTest运行于API36，实际1.2 EXE/headless页面QR→真实TLS房间→生产0.2.28桥→1.2新双坐标输入→游戏seq回执通过；错误pin拒绝、信任/核心owner不变、焦点退出通过。未使用renderer虚拟席位，未改产品/测试源码或系统防火墙。此项仍是一台模拟器，不代表真实相机/OEM或多人。自有AVD/EXE/浏览器已结束，日常游戏PID21108保持。

## 固定交付摘要

| 平台 | 版本 | 字节数 | SHA256 |
| --- | --- | ---: | --- |
| Android内嵌控制器 | 1.2.0/code3 | 2555189 | 7797d9d7fb2fb38e5dcff7ce2f148ab2acf955c3d23e288690609ec4d9b33e6b |
| Windows独立游戏 | 1.2.0 | 1799168 | 7a2408aea64805c75e1346f8714c57f83f388e39e7e2f2755b4a2ec48e5042be |

清单SHA：Android2bd07a451b929f4e70d8823016d107191ce1958b85043141ac1b295759a2ea3f；Windows6ed2766cb562c5512c4d39535d19ef4b52f938974b3b80766bdf9c5ca9154aee。签名原字节分别0eed87df384727f9d77df28b0ce849c9b959168aaf429e5dcce6585519793645、41c8c15cbbaa00ba86ada1b4ebaf23bacafb4b727287b1444fb0ec11788692ad。

## 更正与限制

#1211构建轻量测试宿主缺AndroidX；#1212已构建、未开AVD时因用户澄清输入撤回。#1213轻量测试宿主旧Lifecycle与0.2.28冲突，测试启动前失败；同票Windows探针早于DOM加载失败。#1214/1215测试依赖图缺少离线缓存的旧传递版本；读取生产完整依赖图，固定Lifecycle2.9.4、coroutines1.10.2、core1.17、activity1.11、collection1.5、savedstate1.3.3后#1216实际宿主与原生测试通过。#1216预览底部标签紧、controls截图早帧，关闭票后上移摇杆中心并补合成帧等待，#1217完整复验通过。首次run-as读取外部PNG被拒绝，所得88字节不是图片；改用正常adb pull取得真PNG，未把失败输出当截图。

解耦后置审查通过（限本轮）：纯映射/目标、Android租约、私有配置/原生设置各有状态；UI组合，不让桥/主程序解析规则；游戏aim.mjs集中几何供枪/绘制/发射调用；取消/卸载/失败仅作用本组件；旧路径仍有测试。公开坐标契约为必要依赖，不改其他模块。

已实际应用ios-hig-design、widgetkit、activitykit及avoid-ai-design的适用原则：原生滑条/整数值、48dp操作、内嵌同窗口不失焦、短状态、窄屏/大字与状态停止；保持既有暗色和朴素布局，无说明卡片。Apple API不适用于本项目。

实体OEM轴向/物理手感、实际相机/多人/网络延迟仍RD-105/106/107待用户集中真机测试，未代装日常手机/电脑，未推送Git。

## 合入、正式发布与清理

#1219将固定b0b1f743b31c05adf3c83722861c0593c9b8ae35从codex/sky-gyro-calibration快进main8b9999a，合后指针/干净状态与708被测输入一致，立即释放main票。#1220只运行一次正式publish-sky-island.py，复用aurora-release.lock，同时发布Android1.2/code3及Windows1.2；正式版本目录不可变。清单/原始Minisign签名/两个完整载荷共六项经公网读回与固定本地字节逐字相同。主Windows/Android清单仍0.2.28，独立手柄仍1.3.0。

- Android正式载荷：https://nuxusaurora.cn/updates/linkos/games/sky-island/android-embedded/3/LinkOS-SkyIsland.apk
- Windows正式载荷：https://nuxusaurora.cn/updates/linkos/games/sky-island/windows-x86_64/1.2.0/linkos-sky-island.exe
- 官网公告：https://nuxusaurora.cn/projects/linkos/updates/；本轮新增id=release-sky-island-1-2-0，明确Android和Windows1.2及各自下载。页面SHA592383cd6965977049e375578e173df7840ed1e3268101626347b203a64c248c；原18205字节全部保持（原SHA3a247c5b56b946c4a22b06706c16295fba3006b60bae1ee0d95b05caa8bb0565）。规范公告源docs/game-releases/sky-island/1.2.0.md；用户需两端卸载旧组件后重新下载，主程序不用重装。

服务器自有暂存/home/ubuntu/linkos-sky-island-release-gyro-20261026-1217和上传tar均已删除，12文件6006896逻辑字节；正式载荷/清单/公告保持。本地D:/tool/LinkOS/.builds/sky-gyro-calibration-20261026、任务worktree的android/.gradle及android/skyIsland/build精确核对无Git跟踪/重解析点/占用后删除，共2590文件573828050逻辑字节。两处.tools/windows/node_modules依赖junction仅解除，D:/tool/LinkOS共享目标保持。原始APK/EXE副本、截图/日志/测试报告/清单/临时脚本已不可用，后续按源码配方重新构建，不把删除目录仍称可复查证据。

管理archive_worktree返回“The task's primary checkout cannot be removed.”，未绕过保护；C:/Users/jacky/.codex/worktrees/sky-gyro-calibration/LinkOS保留干净小型源码、无生成物/依赖junction。旧本任务codex/release-028分支已正常删除且原worktree此前归档，Git恢复快照保持；当前受保护分支保留。空间数为逻辑字节，未宣称准确物理净释放。#1221仅本轮七份文档静态收尾，无新增构建/发布/设备操作。
