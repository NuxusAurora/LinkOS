# LinkOS 0.2.20/code23 · 2026-10-24

用户授权包含轻量任务接力的双端日常升级，随后追加服务器发布。基线main `2df31b5527d8164aa0a384aef7420efc80007238`，本任务worktree独立 `codex/release-020`；实现 `13ed8c430fa3fbd2c8e11f1c7afc1f03ca73b907`。仅递增原版本字段/build.rs门槛和新增唯一公告源，任务接力业务输入继承b956a86及#1034有效功能证据；不推送Git、不发布GitHub。

## 第一阶段

#1038通过：Node38、core153、发布契约13、公告检查3、Rust更新相关23（包括原pinned公钥签名/篡改拒绝和精确Windows差分，0忽略）；原生组件、双APK及lint成功，lint0错误/48警告。原build-release正式优化release/custom-protocol/minisign NSIS通过；测试根包opt0/依赖release仅证明测试行为，正式载荷为正常优化构建。两原生组件与NSIS提取文件逐字节相同，APK八份公告assets与源逐字节相同。

官方LinkOS_API36/emulator-5580，Android16/API36：实际安装0.2.20/code23及测试APK；ReleaseNotesDeviceTest/UpdateSettingsDeviceTest/TaskRelayDeviceTest共5项通过，PackageDeltaDeviceTest真实0.2.19→0.2.20 APK重建、原完整证书集合与篡改拒绝1项通过。原release-delta夹具同盘改名保全，测试后SHA一致恢复；未操作真实手机。首次UI4项受System UI ANR弹窗遮挡失败，观察并点Wait恢复后同一未改APK重跑5项通过；首次差分辅助脚本误推送android-from文件名、与测试要求from-0.2.19.ldp不同而拒绝，修正仅缓存脚本后实际重跑通过，产品源码未变。

Edge公告360/1000px深浅四组、本次更新、键盘/折叠/纯文本等检查通过，截图已查看。NSIS精确提取EXE的原生API实际0.2.20、八公告/任务接力空状态及离线禁用、深浅界面通过并查看；显式独立测试实例，无模拟在线设备。提取EXE SHA `ea9899ed42e4c8676466a753285499fbf025fc526994333d6c386b634c1a1b6f`。APK保持原证书 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`。

573项windows/android/protocol/scripts/docs/releases归一化输入映射SHA256 `084d25b0278539eb228c5204881237af87ce5e955db38e75f3c95b500e695fe7`，构建后与提交/导出时相同。原私钥只供原构建器读取，未写入仓库或导出。原生EXE/AVD/Vite/预览服务已停止后释放#1038。

## 固定载荷

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.20_x64-setup.exe | 18,642,485 | `d681761e98ac92e6f6516291f18e420b102a8ac2e7b39c7fd281de82cdb42250` |
| LinkOS.apk | 39,384,519 | `ea9c179f01edea932463af0db0602800282bf337e21ed01a21e89d0746b6ad99` |
| windows-from-0.2.19.ldp | 18,598,796 | `20b95871258f6b32f3b5e0523458362cc45f824b43de2e3bd9ea0b8da225b2bb` |
| android-from-0.2.19.ldp | 635,960 | `6f8bc7d400051d833e85512d2047e2ccea3396fb5f0820ed7655c071b2cc94c3` |

基线从正式不可变0.2.19地址取回：NSIS SHA4aa765fb1f0bd28cc8c57c99ba0defaa8245bb30457c8ad66ec893afdb45506f、APK SHAb12f0d796cce80c643a31e77a4cb58ac9a79f83fc8062cff8ab910c7be4e41a4。Python双端逐字节重建通过；Windows差分接近完整包，不泛称大幅减少流量。

## 公告与发布

唯一源docs/releases/0.2.20.md随两端包及Tauri notes；Android清单保持原六字段。官网只追加同版本双平台文章，移除新article后旧页精确保持，未改共享样式/其他作品；Edge真实官方样式360/1000预览无横溢出且截图已查看。旧页面SHAf7533f8ed5ca2a493c042584fb41329b19f3d427353d1d864f4417a01daa1ab9，新页面SHA90c582df20804fcf00dff2486681b472fc25d60a1e5cb73a821634130cb3959b。原publisher、aurora-release锁、SHA守卫及单次上传策略沿用。

**已发布0.2.20/code23，双端日常已更新。** #1046将固定328f348a85d3d07bb18be0f7e2f686958822cec3快进main并核对573项输入一致、干净后释放；#1047仅一次SCP及原publisher/公告SHA守卫发布，两latest、两个delta及Windows不可变版本说明共五JSON逐字节一致，notes对应唯一公告源；官网公告SHA90c582df与候选一致，旧文章保全，首页下载/版本缓存链通过。四公网完整载荷SHA与上表一致；服务器新四/旧两载荷完整SHA也保持。Windows版本清单SHA9da04b3459d73f06d3a838bca40eab6c8ad0057f72d721eb61fa153906545a24，Android清单SHAf56ba8449ed96ec27172ef05023c720f1fae6893e05192fa10d80780dfe2938f。

公网APK两次urllib完整读取先中途断流、后超时，首轮urllib分段亦超时；没有重发服务器。其他三载荷已各完整读回并核对SHA；APK改用curl有界分段，逐段206/Content-Range/大小核对，38段覆盖全部39,384,519字节后整体SHA与正式APK一致。只重试只读请求，不修改服务器网络或客户端下载策略。

日常Windows：升级前0.2.18/PID41896，原API显式check后目标0.2.20；install请求一次返回通用失败而无成功回执，未自动重试或再次运行安装器。随后实际普通桌面PID45132、路径C:/Users/jacky/AppData/Local/LinkOS/linkos.exe、API当前0.2.20及任务接力API可用；在真实桌面进程上下文读取的安装EXE SHAea9899ed42e4c8676466a753285499fbf025fc526994333d6c386b634c1a1b6f，与NSIS提取程序精确一致，故确认升级后的实际状态，不能声称原install响应成功。identity等八个持久文件、87个收件原字节保持，API原server_id/一绑定/名称/权限保持且Wi-Fi重连。trusted_devices.json摘要随运行变化，不能称其逐字节相同；仅确认上述可见绑定/权限保持，未据摘要猜测具体字段变化。

手机由用户本聊天明确回复“已更新到0.2.20”；这是用户确认版本，未通过USB核对安装APK字节或签名。RD-096任务接力、RD-059/060/066拒绝中断及异常安装、RD-095目标公告/OEM沿原条目继续待用户集中真机测试，不把版本确认或服务器发布算作完整实体功能验收。

下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.20/LinkOS-0.2.20-setup.exe)、[Android](https://nuxusaurora.cn/updates/linkos/android/23/LinkOS.apk)、[更新公告](https://nuxusaurora.cn/projects/linkos/updates/)。

服务器本次上传/两公告辅助文件及两临时备份已删除，24文件/77,395,913逻辑字节；正式新旧载荷/公告保持。本地清理8,937文件/2,586,886,610逻辑字节：D:/tool/LinkOS/.builds/release-020-20261024、relay-daily-20261024、worktree自有Gradle/Kotlin/APK/Rust/dist/gen/pyc及隔离r020-3df33748-ea2实际profile；两junction仅解除链接，共享依赖/日常安装/生产用户数据与密钥保持。均先核精确绝对路径、无跟踪/重解析点和活动依赖，删除后确认不存在。原始包/日志/截图/回执/辅助脚本已不可用，复核按受控源码配方重建；逻辑字节数不等于精确磁盘净释放。管理工具此前明确拒绝本聊天primary checkout归档，保留干净小型源码工作区，不手工绕过保护。#1049仅本次纯文档收尾。

#1044取得资格后重新运行原exporter绑定13ed8c4/#1038回执：双端确定性差分、四SHA、publisher.validate、573项输入、同源notes和Android六字段通过。此前在等待票时误提前启动的一次仅本地导出已丢弃，不计验收，无服务器/设备写入；正式导出重新完成。Windows静态读取Linux发布器须显式Python `-X utf8`，首次默认GBK失败后正确重跑，产品源码未改。

限定解耦复核通过：仅原版本门槛/元数据与唯一公告源；原协议、信任、签名、更新/安装状态机及组件职责不变，临时发布辅助脚本不进入客户端。功能测试与解耦结论各按上述证据，不扩大为实体通过。
