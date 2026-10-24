# LinkOS 0.2.19/code22 · 2026-10-24

用户明确授权把新版EXE/APK发布服务器并同步更新公告。基线 main `d42e1f2e8c82c13ddaabcc838c240d568638254a`，复用本聊天空闲源码worktree、独立 `codex/release-019`；实现 `415c167f80e42ec6a59399c2832b32e77fc23173`。包含应用内公告/本次更新说明、手机连接行布局及相册读取线程修复。仅原八处版本入口、新公告和公告测试随版本取数改变；业务功能有效子证据继承原专项记录，不把本轮发布当实体功能验收。

## 第一阶段

#1024通过：Node **38**、core **151**、Rust更新相关 **23**（包括实际签名/篡改拒绝及精确Windows差分，0忽略）、发布契约 **12**、公告导出检查 **3**；TypeScript/Vite、双APK/lint成功且lint **0错误**。重新编译原生helper/DLL，与NSIS包内两组件逐字节一致。原build-release生成优化release/custom-protocol及minisign NSIS；原pinned公钥、受签版本0.2.19及Android完整原签名集合验证通过。测试crate根包opt0、依赖release，仅证明行为；正式载荷为正常优化构建。

官方 `LinkOS_API36 / emulator-5580` Android16/API36：本轮两APK实际安装；新版本七公告/展开收起/下载说明及更新设置 **3项通过**，PackageDeltaDeviceTest从真实0.2.18 APK重建0.2.19/code22、原证书集合与篡改拒绝 **1项通过**。原release-delta三文件通过同盘改名保全、测试后SHA一致恢复，未覆盖历史夹具；自有EXE/reverse/AVD/Vite/截图已清理。原系统/用户配置保持，不操作真实手机。

APK七份assets/releases与源逐字节一致；Edge四组360/1000px深浅公告、本次更新、键盘/空状态/纯文本/原安装确认边界通过。NSIS精确提取EXE的FileVersion/ProductVersion、隔离原生API与当前版本均 **0.2.19**，七公告与新内容实际可见，深浅截图已查看；显式 `--test-instance release019-20261024` 禁止真实自动检查/安装，无模拟在线设备。包内EXE SHA `1f7b092334fb96febdf15a46b356ea511e7d6a8a8aa6064d7613a16484a81737`；APK原证书 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783` 保持。

560项受控windows/android/protocol/scripts/docs/releases输入的Git blob映射SHA256 `555c7b34c5dee92f2bf922eb87e5a355c43b384c91e7baa893e816e1d18aca4b`；实现提交/后续导出时一致。#1025原exporter按固定415c167及#1024 passing回执导出，四载荷SHA/确定性差分、原publisher.validate、notes与对应公告源、Android原六字段及16KiB清单预算核对通过，无服务器写入。

## 固定载荷与来源

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.19_x64-setup.exe | 18,628,961 | `4aa765fb1f0bd28cc8c57c99ba0defaa8245bb30457c8ad66ec893afdb45506f` |
| LinkOS.apk | 39,317,808 | `b12f0d796cce80c643a31e77a4cb58ac9a79f83fc8062cff8ab910c7be4e41a4` |
| windows-from-0.2.18.ldp | 18,585,221 | `5597e875245c86724406b396f7a0bf6a1da55c94cac1904547fce84135df7476` |
| android-from-0.2.18.ldp | 683,974 | `d18568799985c2ef924d45442d1c4d3b3c9907c3a109ad0b1850bf8cfd109b8a` |

基线从原服务器不可变地址取回并核对正式0.2.18 NSIS SHA `8ee7fb91b2ffeef9ef9209e308a056a411f8ae2f97f37c48c75e1c6cbe57368d`、APK SHA `cea0c9d141e26214514d9f25bf8988149f81096c38ef6c043f3b6d50a61dca6f`；Python双端重建与目标逐字节相同。两差分均小于完整包，Windows接近完整包大小，不泛称显著减少流量。

公告唯一源 `docs/releases/0.2.19.md`（字节SHA `e0b26dbb30fd5998761e94bf8f581eaf2e0085d0d66ead91a12e592157443073`），进入两端包内及Tauri notes。官网新article含同一Windows/Android变更及0.2.19/code22对应下载，移除新article后旧页逐字节相同；旧页面SHA `c6cf32ae9199c7aa767c02a1063482e7abdc7caf9d93f2099c36de73e9c0aae2`，候选页面SHA `f7533f8ed5ca2a493c042584fb41329b19f3d427353d1d864f4417a01daa1ab9`。未修改官网共享样式或其他作品，不声称公告页面已视觉验收。

## 发布状态与边界

已发布 **0.2.19/code22**。#1026将固定778ec74快进main并核对560项输入与四载荷；释放合入锁后，#1027仅一次SCP及原publisher发布，官网公告用同aurora-release锁、旧页面SHA守卫原子追加。四公网完整载荷的SHA与上表一致；两latest/two delta清单逐字节一致，官网页面SHA为上述f7533f8e，旧article保全、对应平台下载及首页版本缓存链均通过。没有重复上传或重发安装包。

补充核验发现Android读取的`/updates/linkos/windows/0.2.19/latest.json`返回404：文件已发布，但旧Nginx白名单漏掉版本说明路由。**#1027 note误将此额外端点列为通过，现明确更正**；该票四载荷/四JSON/官网公告的有效证据不变。配置实现`7ec2c97feec7d6de2fba68c5b5dfa045697f2102`仅新增三段数字Windows版本latest.json只读白名单、回归及指导，#1028发布回归13/公告3及服务器独立nginx-t通过，#1030快进main；客户端、公告源及四载荷未变，不重构建。#1031单次应用配置、nginx-t/reload后，公网该端点200、application/json/nosniff/immutable、逐字节匹配本版本manifest，notes精确等于公告源strip；manifest SHA `99e4e3826927860d16d25cbb1b1bca40859e711ac790536a50b43b0c0a17dd00`。四原JSON/官网页面与首页再次读取一致，四下载HEAD大小正常，服务器新四/旧两载荷完整SHA保持。实际配置SHA `6c6ce0e37ba62487b3e15c63d8124b4880121f7d97cace9ffb9c741540a033b4`。这证明公开说明地址可读，仍不代替真实Android系统安装/OEM验收。

下载：[Windows EXE](https://nuxusaurora.cn/updates/linkos/windows/0.2.19/LinkOS-0.2.19-setup.exe)、[Android APK](https://nuxusaurora.cn/updates/linkos/android/22/LinkOS.apk)、[更新公告](https://nuxusaurora.cn/projects/linkos/updates/)。

首次默认SSH身份的只读预检认证失败，未上传或改服务器；随后确认用户现有service PEM，通过显式身份只读检查/sudo及旧载荷/公告SHA，不修改SSH配置、密钥或连接。实际上传/发布若失败立即停止，不重试或修连接；本轮不发布GitHub、不推送源码、不覆盖日常EXE/手机。

**限定解耦复核通过**：仅原版本门槛/元数据与唯一公告源；测试从实际构建版本/资源清单取数，不再把六篇/0.2.18写死。原更新/签名/系统确认/发布器/信任职责和协议不变；新公告渲染只为本次已授权官网内容，发布辅助脚本不进入客户端或共享模块。真实下一版本下载/拒绝中断/系统安装/OEM仍RD-059/060/066/095，手机连接行仍RD-094，相册用户数据与大批次仍RD-090，全部按唯一清单集中验收。

服务器本轮上传目录与两临时备份已删除：27文件/77,349,151逻辑字节；路由检查/回滚临时目录另5文件/5,492逻辑字节已删除，新旧正式载荷/公告保持。本地已删除9,248文件/2,654,426,425逻辑字节：`D:/tool/LinkOS/.builds/release-019-20261024`签名包/基线/导出/公网副本/原始资料，任务worktree内Gradle/Kotlin/app/core构建、dist/target/gen/test-instance，以及MSIX实际隔离profile `LocalCache/Local/LinkOS/TestInstances/release019-20261024`。先核精确绝对路径、无跟踪文件/重解析点、自有lease停止与PID无占用；两依赖junction仅移除链接，共享工具/node_modules保持。上述原始日志、截图、回执与包副本均已不可用，后续按源码配方重建。逻辑字节数不等于精确磁盘净增。

正式服务器新旧载荷、公告、用户数据/密钥及日常安装均保留。管理工具此前明确拒绝归档本聊天primary checkout，故仅保留干净小型源码工作区`C:/Users/jacky/.codex/worktrees/update-announcements/LinkOS`，不绕过保护或直接删Git登记。任务活动条目清除，后续只需唯一清单集中真机验收。
