# LinkOS 0.2.23/code26 · 2026-10-25

当前状态：**0.2.23/code26已发布服务器，双平台公告、五公网JSON与四完整载荷SHA核验通过**。本轮不代装日常手机/电脑，不发布GitHub或推送源码；实体未测项继续唯一清单。

用户要求推送服务器；从main `fe190b87ddf87a7a8ea6383d017564a695249281`，沿用本聊天独立worktree，分支`codex/release-023-settings`。只修改原八处版本入口与唯一公告`docs/releases/0.2.23.md`。包含已合入的开机自启动/USB和无线ADB设置（b85bfbe，功能有效范围#1119/#1117/#1118）；实体RD-101不因发布而通过。旧`codex/release-023`实际为历史0.2.3分支，保持。

解耦约定及后置复核：通过，限原版本字段、公告只读打包及其直接调用链。签名、差分、用户安装确认、偏好/信任和原子发布/回滚继续归原服务及工具；未新增业务状态、反向依赖或权限。phone_update与build.rs的手机code门槛均26，其他功能源码未变。

## 第一阶段 #1122

实现提交`036fc3853c86c0b833f5d41acfa24b97f96f17eb`。Node38、公告3/发布13/差分5、core180均通过；双APK/testAPK、lint零Error/67 Warning；native同源构建及实际COM Start/取帧/八帧375ms/Stop与JPEG失效检查通过。正式NSIS为正常优化release（4m40s），原公钥/受签版本/篡改拒绝与实际Windows差分等Rust更新23项全部通过，含两项显式ignored专项，0未执行；测试主包opt0只用于行为检查，不进入正式NSIS。

官方LinkOS_API36 / emulator-5580 / Android16 API36 / user0：0.2.22→0.2.23实际APK差分、原完整签名集合及篡改拒绝1项通过；ReleaseNotes/UpdateSettings共3项通过，实际0.2.23更新页已查看；11份APK公告与唯一源逐字节一致。首轮三项UI被System UI无响应弹窗挡住，截图定位后选择Wait，未改源码，原三项同源重跑全部通过，不把首轮整组当通过。尝试从shell打开未导出AppUpdateActivity被系统拒绝，实际入口继续为原instrumentation，不扩大Activity导出权限。

AVD原release-delta同盘改名保全后恢复，三个原私有截图恢复；首次shell二进制传输产生CRLF转换，按逐字节可逆转换恢复PNG并验证所有chunk CRC，再用exec-out核对原截图字节一致。未重置AVD、重启共享ADB或操作真实手机；进程停止前已恢复原测试夹具。

NSIS经7-Zip解包，实际EXE SHA `664c4eed26dd473761e0aee561102593cc95be3a3bd3e4b82e9c879b5ad069c5`；两native资源与本轮native逐字节相同。包内EXE与delivery只有Tauri的3字节bundle标记NSS/UNK差异，已按本地tauri-utils平台源码确认，并仅归一该标记后全字节比较一致，不改实际包内EXE。隔离`r023-package`实际API版本0.2.23、网络更新禁用、空设备/默认关闭ADB及自启动测试实例禁写均通过，新设置画面已查看；原生日常安装保持。

被测609项归一化源码/协议/脚本/公告输入映射SHA `fdeb25008841c57bb20ac4978bb4c9d693bd1bb096ee7deca403d9218ea76e03`，构建与提交前复核不变。APK证书`fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`保持；候选及原始资料已按下节清理，不再可用。

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.23_x64-setup.exe | 19146615 | `9915205eb4114308f14f8c86abf23f7b2231ddb8dd95ea80e334ceface56a442` |
| LinkOS.apk | 40993060 | `f3df608ac1b6afc2fd17e7a2431c3d6aa0bf5b1ca91a7b3f02874bce3ae7e273` |
| windows-from-0.2.22.ldp | 19103116 | `6c14e3a036a04568a4717e2c6a42d8b3990fd04b9c91d8a0199ca60f6edbfccc` |
| android-from-0.2.22.ldp | 51839 | `e06689cc5f4a684ec368681689464d30dfaf6016650a0575ae6f2494700cbd99` |

精确公开0.2.22基线NSIS SHA `f6a9699fdbdd657a7a2121d0cea605304da0f9092630e66b42c2568a3c703aa9`、APK SHA `a105de4188a090848f324448547c8d49aeaed8bedd4198bf31a9d4c76468942c`，从原服务器不可变路径取回并与历史发布记录核对；Python两端全字节重建相同。Android差分约52KB；Windows差分接近完整包，不宣称明显节省。

## 发布与实体边界

沿用原package-release.py、publish-linkos.py及aurora-release锁；Android latest仍六字段，公告唯一源同时进入包内、Windows notes及对应双平台公告页。SSH域名别名没有既有known_hosts条目，首次只读预检被严格校验拒绝；随后确认DNS指向已登记的111.229.103.70，使用既有IP主机信任和nuxusaurora.pem，不新增/放宽host key，不改服务器凭据。

#1123固定实现036fc38与proof1122经原package-release.py导出，原publisher.validate、四载荷摘要、609输入及同源notes/Android六字段通过。#1124将main从fe190b8固定快进`326adb36afcfee0fe8075ed76bbedefa18a5257c`，合后指针/干净状态及全部609输入一致，立即释放；服务器发布不占main锁。

唯一上传`/home/ubuntu/linkos-release-r023-20261025`，原publish-linkos.py在aurora-release锁下一次返回published；Nginx语法/重载及清单/差分路由通过。对应公告在同锁下以旧页SHA `0c912e283837a63bfeff1bf5edfaecf6c6898eedfefa8d43337e9a571587bcd5`守卫，仅插入0.2.23 article，移除此article逐字节恢复原页。首次辅助命令误填预期SHA，在任何写入前被拒；只读确认页面未变且备份未生成后，修正参数完成一次写入，未重复发布。新页SHA `1adbed88f5cb84c958561712eef4ec41ad894ce8d977a5f6c32ee20d61f92bf7`与公网完整正文相同。

五公网JSON（两latest、两delta、Windows不可变说明）解析内容与导出完全一致，notes与唯一公告源一致；官网卡片双下载/公告入口及index→app→tools版本缓存链通过。四公开载荷用1MiB有界206/Content-Range分段完整读取，全文件SHA与上表一致；服务器新四/旧两载荷SHA均正确，旧0.2.22不覆盖。下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.23/LinkOS-0.2.23-setup.exe)、[Android 12+](https://nuxusaurora.cn/updates/linkos/android/26/LinkOS.apk)、[双平台公告](https://nuxusaurora.cn/projects/linkos/updates/)。

真实USB/无线配对、实际键鼠/OEM锁屏和自然登录继续RD-101，真实网络差分/系统安装/拒绝中断/数据保持继续RD-059/060/066，其他原清单保持待用户集中真机测试；本轮未更新日常安装。

## 产物清理

公网核验完成后，在服务器发布锁下复核当前版本/正式载荷/公告SHA，删除本次上传、公告辅助目录和`/var/backups/nuxus-homepage/linkos-0.2.23-20261025074819`，共25文件79,429,659逻辑字节，正式新旧载荷保留。本地核对精确绝对路径、无跟踪文件/重解析点/活动进程后，删除`D:/tool/LinkOS/.builds/release-023-20261025`、本worktree自有Kotlin/app/core构建、local.properties、dist/gen/target及r023-package隔离profile，共9,760文件2,578,089,694逻辑字节；九个目标逐项确认不存在，两自有依赖junction解除，共享目标保持。原始包/日志/截图/回执/辅助脚本已不可用，后续从源码配方或不可变正式下载恢复；逻辑字节数不等于准确净释放。日常安装、共享工具/缓存、他任务和用户资料保持。

#1125仅七份文档收尾快进main并核对内容一致。管理归档工具随后返回“The task's primary checkout cannot be removed.”，因此保留本聊天干净源码worktree，不绕保护手动删除；生成物与缓存已清。
