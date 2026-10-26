# LinkOS 0.2.25 / code28 · 2026-10-26

状态：0.2.25/code28及独立组件1.0.0/code1已初次发布，六公网SHA与公告通过；正式下载联测发现冷启动TLS缺陷，已由0.2.26/code29修复并正式发布。最终交付/清理见[0.2.26记录](Release_0.2.26_2026-10-26.md)，旧版本保持不可变。

## 范围与解耦
- 复用本设计worktree C:/Users/jacky/.codex/worktrees/phone-gamepad/LinkOS，codex/phone-gamepad，main基线780a06b1c7ac5a6552e30ebf423662460363225a；独占缓存D:/tool/LinkOS/.builds/release-gamepad-20261026。
- 原八处版本字段递增0.2.25/code28；唯一公告docs/releases/0.2.25.md含Windows/Android与可选组件/ADB信息页。主安装包不包含独立手柄APK/EXE/驱动；组件版本1.0.0/code1独立路径。
- 原build-release/package-release/publish-linkos、原更新公钥与Android六字段清单保持。新增publish-gamepad.py只负责固定组件发布，publish-linkos-notes.py只追加对应版本公告，同aurora-release锁；NGINX只开放固定manifest/sig及不可变APK/EXE。失败回滚latest/公告，不自动重试或覆盖已发布版本。
- 限定解耦复核通过：两条发布链分别拥有校验/路径/生命周期，业务输入、驱动适配、签名Binder与UI/主更新策略未改变；无新增SDK进入主EXE，server helper不安装驱动/日常，不修改账号/网关。

## 第一阶段 #1151
- 644项源码/协议/脚本/原生/公告归一化输入映射SHA256 a5a60d31af9a55348b16bf405ec928923f0cf676f85c9e6f5a6e656e3587b171，构建/测试后逐项无变化。相关手柄与ADB功能证据沿Phone_Gamepad_2026-10-26/Phone_ADB_Info_2026-10-26对应源码复用。
- 新发布工具5项、原发布13项、公告3项、差分5项、Node38项通过；组件3项通过。Android主/手柄/两测试APK与lint通过，两模块0 Error，未处理无关警告；原生DLL/helper及完整优化release NSIS构建通过。
- 使用实际候选执行release profile、tauri/custom-protocol的原公钥签名/篡改拒绝、精确Windows差分、独立签名组件安装/真实ViGEm设备ready/输入ACK/卸载共3项通过；phone_update门槛8项通过。没有默认执行全业务或其他ignored设备测试，不把未执行算通过。
- 精确0.2.24 NSIS/APK由已信任SSH不可变路径取回，完整SHA与旧发布记录一致；Python双端实际差分逐字节重建成功。Windows patch接近完整包，不宣称显著省流。
- 官方LinkOS_API36、Android16/API36 x86_64、显式emulator-5580、自有只读headless无快照：手柄6、更新公告/设置/主桥4、真实APK差分与原签名集合/拒改1通过。公告初轮整组折叠断言失败，源未改，原样单独1项和整组4项复测通过，原因未确定，不声称首轮全零失败。更新页实际截图显示0.2.25及正确双平台公告；13份包内公告与唯一源全字节一致。
- APK包名/版本/最小API31及原证书fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783保持。主APK DEX无dev/linkos/gamepad实现，独立APK由同证书签名。
- 7-Zip静态提取NSIS，包内主EXE ecf9cf41e02eb3d55263e6f794f4eb755c1b587ee484d22d6e6ffdf628b6a790与delivery仅Tauri NSS/UNK标记差异；两native资源与本轮输出一致，无gamepad载荷。实际包内EXE --test-instance r025-gamepad，API版本0.2.25/更新禁用/组件未安装通过。
- 初次打包在APK尚未完成时aapt拒绝，空输出清理后按依赖完成重建；signed脚本曾在临时文件尚未写完时未启动，随后正确执行。均为辅助调度问题，无源码放宽或服务器部署。真实旧AVD差分目录先同盘改名保全，finally恢复；本轮只读overlay随退出丢弃，不修改AVD持久数据。
- 第一阶段结束：14112自有AVD已退出、5580不可达，24108包内EXE按带PID/启动时间stop-request正常退出；构建/仪器/组件子进程全部结束后释放票，日常实例保持。

## 固定候选载荷

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.25_x64-setup.exe | 19257228 | 3213c2519f2e4e1a1f7319d69516e87c39d1c3a06906331ad7c63c829e8475b0 |
| LinkOS.apk | 41076954 | 08fafb183f054718d38670cbaf0e65f3a24647320ca07bc30891621a4963143a |
| android-from-0.2.24.ldp | 782006 | 1dee891a682890c0e0d19b9488eb20587d0296bcfaf1faa9a5c8c5a4a083a27a |
| windows-from-0.2.24.ldp | 19213751 | a796804e55067696117771272638542e6dff37ea53381412318184e6aa20201f |
| LinkOS-Gamepad.apk | 2493356 | c33f1defa29b807b051573b4b4f577bf841e3211472539de8e6a967b13bbacdd |
| linkos-gamepad.exe | 334336 | 47991e3969f860c107c1f568e79423e16b11a8bbb1218cf97d310664cb08ad81 |

## 后续与限制
正式导出必须绑定实现完整SHA/#1151 passing回执与六载荷摘要；发布后核验主清单/差分/不可变公告、组件manifest/sig及全部公开载荷摘要，同版本双平台公告与官网入口一致后才可报告完成。
真实手机到游戏端到端/触感/延迟/驱动安装与OEM仍RD-104，ADB真实网络/OEM仍RD-103/101，真实更新/系统安装拒绝中断仍RD-059/060/066待集中；签名/模拟器/发布不能替代。当前缓存为发布依赖，结束后按偏好清理。

## 正式导出 #1152
原package-release.py绑定实现ac3e73ae42ca347eb6b3b8d489c9cb03b2a307ce及#1151回执，精确0.2.24基线、四载荷SHA和实际差分复建一致；原publisher.validate通过。独立组件publication/app_version/源SHA与严格固定文件集合、完整SHA通过；同版canonical notes/双平台article与旧公告逐字节保持静态预演通过。Windows导入Linux验证器首次未设置UTF8而拒绝解码，按既有指导-X utf8复核同一导出通过，无源码放宽或服务器写入。

## 首次发布与冷启动缺陷
#1153固定ec30a9b快进main，644归一化输入全部一致。#1154原publisher、独立组件publisher、原页SHA守卫公告均各一次成功；Nginx/五主JSON/组件manifest-sig/六公网完整SHA/官网链与双平台公告全部一致。公告页从9ab0f419变d6585d4f，旧article字节保持。
发布后正式包内EXE隔离API首次下载真实组件时RemoteDisconnected；29624诊断实例stderr确认reqwest0.13.5/rustls-no-provider无CryptoProvider导致worker panic。签名/设备提交夹具未经过真实网络Client构造，未发现此路径。#1154因此failed释放，不把包在线说成客户端下载成功；32968/29624均已退出，不影响日常实例。
保留不可变0.2.25/code28与组件1.0.0/code1，不覆盖/自动重试旧发布；修复将以0.2.26/code29重新验证和发布，缓存与服务器暂存仍为该修复的精确基线/清理依赖。服务器首次备份/上传待最终发布验证后清理。

本轮r025原上传/组件暂存与备份及全部本地原始证据已按最终0.2.26收尾清理，不再可用；正式0.2.25和组件1.0.0载荷保持。准确合计与限制集中最终记录，不能继续将上文旧缓存视为实际依赖。
