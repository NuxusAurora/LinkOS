# Android 手机/平板互连验证

范围由用户确认：可信绑定、聊天、文件/图片/视频互传及共享剪贴板。设计/边界见`docs/plans/Android_Peers.md`，维护入口`references/android-peers.md`。实现4c481d9，整合baa7a4684141e18ef268a905a38a0933e39cfce6包含main0ac6dea；第一阶段通过，实体RD-098待集中。不安装日常/发布/推送。

## 本地主线与清理

## 用户手动安装包

用户追加要求“打包新版APK给我，我装到小米手机和vivo平板上试试”。#1070从本任务独立worktree的固定72fa73fa8857f50996633965da8a14c8bd15aaa1导出，产品源码/协议/scripts/docs/releases与已测baa7a46的Git差异为空，构建前后也无本轮产品源码改动。复用现有JDK21、SDK36和Gradle依赖，`gradlew.bat :app:assembleDebug --offline --no-daemon --max-workers=2 --console=plain --project-cache-dir <任务缓存>/gradle-project`成功（1m1s），没有为打包重跑整套回归或启动AVD/操作真机；功能/解耦结论仍限#1064及#1063有效范围。

apksigner verify/print-certs成功，原签名证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`保持；aapt核包名dev.linkos.app、0.2.20/code23、minSDK31/target36。ZIP CRC与实际DEX内AndroidPeerListener/PeerTlsCertificate入口核对通过；交付副本完整SHA一致。包40875495字节，SHA256 `7e30271260a232bb5a6016af8595a2c6bb240a1675c8aa5fa93637b62f429d47`，保存C:/Users/jacky/Downloads/LinkOS-0.2.20-Android-Peers-72fa73f.apk，保留这一份用户实际安装依赖。此重建SHA与#1064旧APK不同，不声称字节复现或本轮已安装/运行；原源码功能证据不扩大为两实体通过。

这是含安卓互连的0.2.20同版本本地测试包，不替换官网下载包、不改电脑版本；两端都安装同一APK，可原签名覆盖，无需卸载/清数据。两端Android12+、同Wi-Fi，任一端显示二维码，另一端扫码，按RD-098执行；本轮未安装小米/vivo、未发布/推送。之后main合入的cd8a50b连续流及胶囊打开不包含在此固定72fa73f包内，不能混用新main功能结论。

辅助PS的Get-FileHash命令不可用及一次内联Python引号错误只影响哈希输出，在签名/包校验已完成后改独立Python标准库校验/导出同一APK；未改产品或重复构建。构建/校验进程结束、#1070 passed释放后，按精确路径/无跟踪内容/无重解析点校验，删除本worktree app/build（2117文件108878806字节）、core/build（495文件3947722字节）、空android/.kotlin及D:/tool/LinkOS/.builds/android-peers-apk-20261024（17文件1837095字节），共2629文件114663623逻辑字节。原始日志/校验输出/打包脚本现不可用；Downloads交付APK、共享依赖与干净源码checkout保留，前轮管理归档primary保护不强行绕过。#1072仅文档收尾，不增加设备验收范围。

### 前轮主线合入和清理

#1065在干净main将0ac6dea8e66a898a1c7335699526f439c2152d72以`merge --ff-only`快进固定928f65fe7985d37c4c9f383f082c31621b18f6c3（含已测baa7a46和静态核对文档），核对HEAD精确相等、Git结束且工作区干净后立即释放。合后353输入路径相同，逐文件归一化内容无差异；仅1项原始换行差异，main原始汇总900607536ed8a9322a0800548b1a7afbae68ee0528880686c3beca43e71f0a2d，双方归一化清单摘要ac8c5a9af2c4e066155e44c9c1bb9af674bbbc5f86a7708f28447951ffe19dd6。票据备注“已静态比对”细化为本次合后归一化比较，不复用原始总SHA宣称字节完全相同；未新增运行/设备测试，未推送。

合入并释放后核对本任务无活动构建/测试：仅早期失效rtk/pwsh包装进程35212/42800无实际子构建，已结束包装，未停止共享Java守护进程。Windows精确路径、无跟踪内容/重解析点校验后，删除自身worktree android/app/build（3972文件154574606字节）、android/core/build（989文件7306268字节）、空android/.kotlin，以及D:/tool/LinkOS/.builds/android-peers-20261024（60文件10709916字节），合计5021文件172590790逻辑字节；这些原始日志/截图/XML/APK/摘要及诊断脚本现不可用。仅移除自身.tools junction，D:/tool/LinkOS/.tools共享依赖及已安装AVD应用/原身份/用户收件保留，不声称精确净磁盘释放量。

管理archive_worktree返回`The task's primary checkout cannot be removed.`，因此未强删管理元数据或源码checkout；C:/Users/jacky/.codex/worktrees/android-peers/LinkOS与codex/android-peers保持干净、已被main包含。活动workbook登记已结束，保留本摘要；#1066只维护本轮交接/计划/此记录/workbook，静态核对，不增加业务验收范围。

## 整合主线的最终验证

#1064验证未提交合并树后保存为baa7a46；353个Android/protocol/scripts输入SHA256 `f2700d83dccd4141d7e6c5c08c0f28d97723720cacb1e6b0c46b7e05753a5010`，前后一致（不含公告源，不将该摘要扩展为全仓库）。主线0.2.20/code23与文件窗口保留；PairingClient请求合并两种能力，旧电脑路径保留transferWindowV1；安卓接收本轮不回显可选window，原8帧有界队列和兼容逐块双向传输保持。通用连接消息/无障碍和本机名说明改“设备/对端”，电脑专属5位码/蓝牙入口仍明确电脑。冲突逐项保留双方指导、交接、清单及协议，不覆盖主线历史。

命令：在本worktree Android目录，JDK21/SDK36/共享现有Gradle依赖及独立project-cache，`gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --console=plain`；core168/0失败、双APK及lint0错误通过。app APK SHA256 `81d11d6bb08751698c3350b0a54fc50488a1b599baa31a0d6b485e302f6f5d59`，test APK `a4743b751e96383621a3c0c6aa16f7862e6c594e01ecaae442d2ac0ea65c8122`。

官方API36/5580安装两APK后，`am instrument -w -r -e class <classes> dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`：AndroidPeerDeviceTest2、PinnedTrustDeviceTest2、ClipboardDeviceTest#nativeClipboardWriteSensitivityAndProtocolGates1、PeerPairingUiDeviceTest1通过。ConnectionSwitchDeviceTest首轮在compact读取bounds380/405不一致，原因未确证（疑为重组期间多次无障碍快照）；同源码/同APK独立重跑完整默认/320dp-font1.3/忙碌/已连checked/管理页1项通过，无修改放宽断言。已实际查看最终QR及compact截图：连接行/控件等高；fixture无系统insets不能当主产品顶部验收。最终QR包含原生剪贴板系统提示但未遮挡二维码/关闭，成功解码。未变tablet/font1.5沿#1063有效视觉子范围，未变Windows源码/配方沿main#1050/#1058，不重复宣称本轮Windows实测。

清理仪器临时身份/Room/收件和自身QR/连接截图，恢复原Wi-Fi关闭；本人AVD及Gradle进程结束，#1064 passed释放后立即提交整合。限定解耦审查复核：能力只影响原连接接口/适配器与业务协商，UI不依赖套接字；原身份/单会话/受限路由/取消归属与计划一致。实体仍未执行。

## 第一阶段结论与解耦复核

#1063最终输入352项SHA256 `0788927cb8a8d3a062a90de4f4109b5a55b3fb2b42e9f99dcedfcc9b8c981e1c`，前后相同；双APK构建成功、lint0错误。debug APK SHA256 `430b4fd7961abed8473a2def41fe6e5a5e9c9d1e28aabb6b62e6f9eab36509cb`，测试APK `db890234e868549ff3e3a1b651dbc9b9d175d076e006978d35cd9148c970dee1`。core163/0失败；未变业务与安全源码沿用#1061原生双角色2项、PinnedTrust2项、原生Clipboard1项，具体覆盖及环境故障见下方。API36 #1063实际UI二维码UTF8全文解码/关闭：1080×2400-420dpi深色、2560×1600-320dpi横屏浅色、手机font1.5浅色共3项通过，截图已实际查看，标题/状态/关闭无裁切；原主页/系统媒体选择入口2项通过。应用清理自身临时身份/Room/收件，测试截图已移除；size/density reset、font1.0/night yes/原Wi-Fi关闭恢复，本人启动AVD已关闭，票passed释放。

限定审查与解耦：PairingController独占信任/票据/选中会话；listener仅拥有有界网络资源，UI只读快照并下命令；原业务控制器复用，安卓路由只注册chat/transfer/clipboard。原Keystore身份不迁移，RAM TLS密钥通过原签名链验证；不全局注册provider，不放宽TLS/pin/hostname。解绑取消并等待pending写入，双向自动拨号以认证身份仲裁；core含两种竞态反例。读过并实际应用ios-hig-design导航/层级、widgetkit紧凑信息与尺寸适配、activitykit连接状态/取消一致性及avoid-ai-design必要文案；原生Compose实现，未引入Apple API。功能结果和依赖审查分别成立，不扩大成真实LAN/OEM验证。

第二阶段未测：两台真实小米/vivo、LAN/热点/AP隔离、厂商后台/锁屏、相机扫码及双实体系统文本/媒体剪贴板；原生双角色的剪贴板协议使用内存port，另有原生Clipboard适配单项通过，不能据此宣称两台实体系统剪贴板通过。

## 调试历史与更正

- 基线：main `2df31b5527d8164aa0a384aef7420efc80007238`，独立分支`codex/android-peers`，管理工作区`C:/Users/jacky/.codex/worktrees/android-peers/LinkOS`；任务缓存`D:/tool/LinkOS/.builds/android-peers-20261024`。
- #1039/1040/1041/1042等待时主动撤回，分别补取消/容量、监听资源交接、网络地址/横屏、身份加载门控；未运行测试，无通过结论。
- #1043：core XML实际160项、34 suite、0失败。票据备注误写151项，#1045已明确更正。app编译发现监听参数`List<String>=`词法歧义，已修正为空格分隔；未安装APK/跑仪器。已清自身AVD后failed释放。该轮352个Android/protocol/scripts输入摘要`56487d6ac8997a4b4075f677ca376005ace2e7c019332c9e3e3647f4caf0f0fd`。
- #1045：core160结果同源复用；双APK及lint 0错误通过。debug APK `c59fd8532d2aaea46945955b165c0ecc1d675c5e8273d8c7b9e08957a126eae9`，测试APK `b18bb47895a657b3ecb0dda17a62a243955d871b73dc9441afd7002b29fb39e4`。API36官方`LinkOS_API36/emulator-5580`，1080×2400/420dpi/font1.0/深色；安装本轮两APK成功。AndroidPeerDeviceTest：身份库不可读不生成替代身份通过；真实双角色初始连接30秒超时，第一阶段未通过。仪器finally清理临时别名/内存Room/收件/监听；本人启动AVD已关闭，票failed释放。
- 下一步：新增TLS/WebSocket challenge单项探针、带阶段的客户端/监听/认证失败回调；先定位边界，再修复并按FIFO复验。原生剪贴板、QR实际解码/手机和平板视觉尚未执行。实体小米/vivo、LAN/热点、后台/锁屏及真实媒体剪贴板均未测试；第一阶段通过后才登记实现SHA到唯一真机清单。

#1048分层诊断：core160、双APK/lint通过；API36立即在TLS/WebSocket challenge探针失败，服务端Conscrypt TLS1.3明确`NO_CERTIFICATE_SET`，未到应用认证；身份存储反例仍通过。已清自身AVD、仪器临时身份/Room/监听/收件，failed释放。Conscrypt的[服务端证书选择](https://raw.githubusercontent.com/google/conscrypt/master/common/src/main/java/org/conscrypt/NativeSsl.java)和[密码到证书类型映射](https://raw.githubusercontent.com/google/conscrypt/master/common/src/main/java/org/conscrypt/SSLUtils.java)说明仅TLS1.3套件不提供EC类型；[Android密钥文档](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec.Builder#setDigests(java.lang.String...))另要求TLS原始摘要签名授权，原身份只有SHA256。下一候选改为专用BCJSSE服务器context及RAM TLS密钥，由原Keystore身份签证书；严格原pin/两张链/主机名/TLS1.3-AES256，不迁移身份、不放宽旧端安全要求。新增链伪造/过期/缺根等反例，尚待构建及实测。

当前未提交：本轮实现、指导/计划与此记录，原因是第一阶段未通过。临时原始资料尚保留用于活动故障定位；完成后按项目规则清理。

#1051：新增身份链反例后core XML161项0失败；bctls1.86/bcutil1.86联网解析、Kotlin编译成功，APK资源合并因3份`META-INF/LICENSE.md`重复失败，尚未测设备。构建已结束、本人启动AVD关闭、failed释放。下一轮合并而非删除全部许可证文本，并继续离线构建；WebSocket有界负载改为批量读取避免逐字节TLS读取，native复验同时覆盖更换RAM TLS密钥后保留原pin的重连。

#1057：离线core161/双APK/lint通过；API36分层诊断在setup明确`DEFAULT SecureRandom not available`，BCJSSE对null随机源请求Android没有的算法，未进入TLS。已用标准平台`SecureRandom()`显式注入，未更改全局provider或降低随机性；原身份存储反例仍通过。仪器finally及本人AVD清理完成、failed释放。此前#1053/1055等待撤回，补了OkHttp有界flush及双方向解绑ACK断言、BCJSSE1.86精确`EC/secp256r1`选择器适配，未将等待当通过。

后置生命周期复查补充：Controller登记尚未认领的incoming Job；本机/对端解绑先取消并join pending认证写入，再删除记录，防止迟到Room写入重建已撤销信任。claim前读取快照，claim后至业务/连接状态发布不再挂起；暂停/取消/无活动owner也取消pending认证。新增不可取消慢存储的离线解绑竞态回归。#1059等待撤回后修订，尚待验证。

#1061：core163/双APK/lint通过，输入352项SHA256 `7bd1cb28e54c3452f056955c2e00ab2d0092fed0aef4694683c62f9b6c657b1f`。API36 AndroidPeerDeviceTest两项通过，包含生产TLS/独立Keystore+Room、错pin、双向聊天/180k普通文件/PNG+MP4/剪贴板协议、换RAM密钥保留原pin重连和双方解绑ACK；PinnedTrust2项及原生Clipboard单项通过。首轮界面被SystemUI ANR挡住，关闭后复验；AVD原Wi-Fi关闭，临时开启后实际二维码解码发现中文名变问号，修正ZXing显式UTF-8并禁止断言输出邀请。未把部分通过当整阶段完成；原Wi-Fi关闭已恢复、自身AVD已停、票failed释放。#1060等待撤回补同peer自动拨号与incoming仲裁，两个新增竞态core反例均已在本票通过。下一轮仅UI编码变化，复用同源core/native安全及业务通过结论，重构建并复验二维码/媒体入口等受影响UI。
