# 连续流式传输与胶囊打开（2026-10-24）

## 用户手动安装包

用户后续要求提供新版手机APK自行安装。#1081固定源码`80044bcbf090f6133eb199b1ce65ad5f748ebb18`，Android树与已测实现cd8a50b无差异；离线JDK21/Gradle assembleDebug成功（1m19s），不改业务/协议/依赖，无新解耦边界。保留一份 `C:/Users/jacky/Downloads/LinkOS-0.2.20-Stream-Open-80044bc.apk`，40875495字节、SHA256 `807c323b5851005592f4875f95074490e08ce297682239db1bc0a0e3ec767d81`，与#1069实际通过功能/胶囊测试的APK逐字节相同。

apksigner原证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`通过，aapt确认dev.linkos.app、0.2.20/code23、minSDK31/target36；ZIP CRC与DEX的Stream协商/胶囊打开/AndroidPeerListener入口核对通过，导出副本SHA一致。可原签名同版本覆盖，Android12+；本地测试包包含连续流、胶囊打开及安卓互连，并非官网正式0.2.20载荷。本轮不代装、不操作ADB、不发布/推送，不把导出算实体通过，RD-097/099仍待用户安装及集中真机测试。

#1081释放后，核精确路径/无跟踪文件/无重解析点/无活动依赖，清除本worktree android/app/build（2117文件108892616字节）、core/build（501文件3981186字节）、空android/.kotlin及整个 `D:/tool/LinkOS/.builds/transfer-stream-apk-20261024`（16文件1835306字节），合计2634文件114709108逻辑字节，逐项确认不存在。原始日志/回执/脚本不可用，保留本文摘要与唯一Downloads安装依赖；共享工具、旧的他任务APK和日常电脑保持。沿既有primary保护保留干净源码checkout。#1082仅文档收尾，活动登记结束。

基线main `0ac6dea8e66a898a1c7335699526f439c2152d72`，复用本聊天独立 `codex/transfer-window`。用户反馈窗口版明显提速但仍间歇停顿，授权边传边校验、不主动等待分块确认；追加胶囊展开面板的收起改为打开并进入LinkOS。

## 边界和实现

- 窗口版由已确认offset约束续传，确认迟到会停发；这是源码可发生的机制，不冒充已完成实体定位。新模式在固定TLS Wi-Fi控制upgrade精确请求/回显 `X-LinkOS-Transfer-Stream: 1`，ready后生效；缺省保留窗口或单块、媒体/蓝牙不协商。
- Engine每次安排一块，按真实发送队列空间持续续传；ACK仅报告收件偏移。全部入队并读到EOF后排finish，仍等接收端长度/SHA/保存成功后的complete。源预哈希契约不变，接收流式写入/更新SHA；不承诺网络/存储始终零等待。
- 缓冲有界：Android实际OkHttp排队及下一最大帧≤1MiB，桌面输出8帧、接收32帧。满队列挂起路由施加背压，不能拒收合法突发；Windows同时轮询writer和撤销事件，避免ACK队列互等。原Engine独占文件/偏移/清理，无新增生产后台任务或UI可变状态。
- 胶囊展开面板操作为打开/打开LinkOS语义，复用ChatService启动适配，取消短焦点、收好面板、保留草稿，再进入MainActivity，不强制切聊天页。44dp触控区与原标题/胶囊收起手势保持。应用HIG/widgetkit及advanced链接接续、activitykit及patterns的轻状态/生命周期原则；Apple平台API和评分不适用Android。

## 验证和状态

第一阶段 #1069 通过并释放：Rust 238通过/23忽略，Kotlin 171通过，双APK及lint通过。新回归覆盖无ACK连续超过窗口并发finish、complete前不成功、迟到ACK不回退verifying、实际队列满仍可取消，以及慢目的地/合法突发/空短文件；原窗口/旧端、损坏/断连回归保持。真实TLS头精确/缺省/未知/媒体隔离通过。

官方LinkOS_API36 / emulator-5580，Android16/API36 AOSP x86_64，实际固定身份TLS双向100MiB与最终SHA通过：手机到电脑3485ms/28.69MiB/s，电脑到手机2755ms/36.30MiB/s，SHA `a772570f573ad404b04ac683c258453061bbe0c7f74f44dd49f677c7599bdea2`。PSS基线71783KiB/峰值195083KiB；1MiB仅发送队列预算，不是总内存承诺。实际APK SHA `807c323b5851005592f4875f95074490e08ce297682239db1bc0a0e3ec767d81`，测试APK `2d591faf387973ce022b15ce6f2fee88048b0b02d3a16078abfe1bff332b90a3`。

CopyGestureDeviceTest两项原生测试通过，包含打开按钮进入MainActivity、再返回胶囊。实际截图预览展开面板：打开标签清晰、操作无重叠；手动点击也进入MainActivity。临时开启的后台胶囊恢复原关闭状态。AndroidPeerDeviceTest两项真实TLS兼容回归通过，新增Stream头不破坏安卓互连。测试实例/AVD已停止，reverse、设备临时截图/媒体夹具清理完成。

最终被测文件清单SHA `2cc0fe728945713832df55df52635dab76c71c44b9f3d943948111d0416355c7`，提交前逐项SHA一致。#1068首次新JUnit方法推导出非void返回类型，类初始化失败；释放票后仅把测试签名改为runBlocking<Unit>，#1069重新完整验证。产品源码无相应改动。

解耦审查：传输状态及文件资源仍由原Engine独占；TLS适配只暴露只读能力/实际队列及有界路由，不依赖UI。Windows挂起路由期间仍处理writer/撤销；Android取消沿原输入队列和清理路径。胶囊只复用现有Activity启动适配，不把UI导航放入core。功能测试与上述依赖边界结论分开成立。

实体Wi-Fi持续平滑性、厂商后台、实际慢盘与长文件留唯一清单RD-097，手机胶囊RD-099集中测试。手机本轮未安装；无发布或推送。

整合main72fa73的安卓互连后统一测试；#1067在构建/测试/设备操作前按not-run释放。自有未提交改动以patch和新文件摘要保全，恢复原文件后合入main，再逐项恢复并解决三个文档与PairingClient头部冲突；保留Android-Peer头、身份链/SocketFactory和新Stream头，无整批选边或未验证功能提交。

## 提交、合入及电脑安装

第一阶段释放后立即提交实现/集成`cd8a50b`，实体清单另提交`021b07c63c086cafc4ecfebac2461770220f5d96`。#1071将main72fa73精确快进021b07c，工作区干净。原始逐字节检查发现PairingClient在main checkout为CRLF、被测worktree为LF；辅助脚本在此断言后仍关闭了合入票，随即重新核对全部差异只有换行、归一化源码完全一致。没有修改程序或把未核对差异算通过，原票说明中的匹配应按此归一化结论理解。

用户原双端更新授权续接#1073；USB目标缺失后用户明确“先只更新电脑”，因此没有安装或操作手机数据。构建固定021b07c，保持0.2.20/code23；复用#1069精确APK，但APK仅用于正式电脑包内原手机更新载荷，不能称手机已更新。原签名参考改用已核对留在Downloads的72fa73f安卓互连APK（SHA `7e30271260a232bb5a6016af8595a2c6bb240a1675c8aa5fa93637b62f429d47`），其原证书fc39e241…通过原package-phone-update校验；未改签名身份，也未清理该他任务交付件。

`scripts/build-release.ps1`、隔离CARGO_TARGET_DIR、离线正常优化release及原签名NSIS成功，release编译9m04s。前端正式构建通过。正常桌面复制的原生helper/DLL与上轮已核对SHA保持；原公钥验证Minisign预哈希/全局签名及受签版本0.2.20，篡改拒绝。包内NSS EXE与交付UNK EXE仅原Tauri三字节标记不同，其余完全一致；两原生组件包内字节保持。

| 实际载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| NSIS | 19,045,383 | `379cc93b60dd90f487b0a092a7a5dfb54eca52a3ee79af8633127762e48d3444` |
| 包内/实际运行EXE | 74,314,240 | `162b9d4304b9d1379ea5269379f3d627429d058f5e25cc92fc52b82bed0a1bf0` |

安装前本机API确认没有活跃文件/音频/投屏/相册备份/更新任务；当前用户/SYSTEM私有ACL内临时备份原EXE和9个持久文件，登记实际收件目录87文件/236517318字节的逐项SHA。通过standalone-process正常桌面只执行一次NSIS `/S`，exit0，再启动实际安装EXE；旧PID12636→新PID49412，CIM证实 `C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`，物理文件SHA与上表包内NSS完全相同，API0.2.20，update-cache/current-installer.exe与本轮NSIS一致。

原server_id c530…保持，1条原绑定/公钥/权限语义保持（仅忽略last_seen）；8个其他持久文件完整SHA、87个原收件路径/大小/SHA逐项保持。后续API实际观察原手机connected=true、transport=Wi-Fi；只证明本轮新电脑程序恢复原可信连接，不等于新双端流式或实体吞吐通过。旧手机继续协商窗口模式；完整连续流与胶囊打开须手机之后安装包含实现的APK。电脑仅后端传输变更，未声称本轮电脑新视觉验收。

辅助准备首次Python别名不可用、一次PS/内联Python查询引号问题未执行产品操作，改实际Python路径/正确参数后继续。正常桌面安装前路径辅助断言未去掉Windows扩展前缀而失败，备份和安装标记均未建立；改用仓库原redirected检查后一次安装成功，不是重复安装。

## 收尾

#1073按实际电脑子范围通过释放，构建/NSIS/维护子进程已结束，只有用户日常LinkOS留运行。核对精确绝对路径、无Git跟踪内容/重解析点及活动依赖后，删除整个 `D:/tool/LinkOS/.builds/transfer-stream-20261024`（安装包、临时备份、原始日志/截图/XML/摘要、Cargo目标和诊断脚本），及本worktree的android/.gradle、.kotlin、app/build、core/build，windows/dist、src-tauri/gen、src-tauri/target、scripts/lib/__pycache__，逐项核对不存在。原始资料和本轮APK已不可用，只留本文文字结论/源码配方；需手机更新时重新构建。

自有windows/node_modules junction已仅解除链接，共享目标仍存在；日常实际安装/生产身份/收件和他任务Downloads APK保持。清理脚本在全部删除及不存在检查完成后，最后用Measure-Object汇总OrderedDictionary的属性失败，未输出精确总文件数/逻辑大小；再次独立核对所有目标确已不存在，不虚报净释放空间。管理归档再次因“The task's primary checkout cannot be removed.”拒绝，干净源码worktree保留，不绕过保护删除。自身workbook活动登记移除。#1076仅文档收尾，不扩展已测范围。
