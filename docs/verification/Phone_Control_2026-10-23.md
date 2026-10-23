# 手机音频电话控制与通知回复（2026-10-23）

实现 `e9481a82abfc9548d1027bb4cb0014b5b833e207`；第一阶段最终#953通过；真机RD-092待用户集中。

基线1e256f1b951422855cecef2877e9050fc97cc888，codex/phone-calls-messages。手机及其耳机负责音频；无电脑电话采集/注入、无拨号器替换。消息f618367/界面b5a87ab及RD-091保留，本轮新增电话通知控制。

第一阶段：官方LinkOS_API36 / emulator-5580，Android16/API36，sdk_phone64_x86_64 BE2A.250530.026.D1，系统默认com.android.dialer。无真实业务呼叫/消息和物理音频验收。#941 Rust lib10+bin211通过（22个依赖设备的测试忽略），Node36、TS/Vite、完整tauri/custom-protocol debug EXE、core146、双APK/lint0错通过；API36 PhoneCallNotice/Notification适配2测试，真实跨UID RemoteInput/原按钮/更新/撤回/关闭/OTP过滤；Edge电话卡片4+通知中心15检查通过并实际查看浅深/320px/大字截图。Windows测试保留既有warning；Android保留既有弃用/kapt警告，均未当功能成功。

#941电话桥接JUnit非void入口失败，#944模拟器SDK大小写导致假定跳过，均未当通过；修正测试。#945原通知Answer经固定TLS和DPAPI本机API已使Telecom REQUEST_ACCEPT→SET_ANSWERED→SET_ACTIVE；旧emu gsm list在接听后为空，验证脚本改以当前Telecom调用集合判定。#946–947真实接听通过但挂断链路未过；AOSP前台撤下通知，HOME后持续通知实际有Hang up/ONGOING_EVENT/showChronometer，却没有CATEGORY_CALL。修复为默认拨号器或MODIFY_PHONE_STATE电话应用的持续计时通知仅呈现unknown；不猜文案、不增加锁屏权限。

#950排队时误提前启动自有隔离Gradle和AVD，尚无安装/测试；CLI33628/daemon9376/emulator12224/qemu3696均已停止，早启动结果不采纳，恢复冻结等待前序资格。后续正式资格及结果见下文。

边界：PhoneNotifications拥有真实PendingIntent/签名/revision；NotificationController拥有能力与可信会话；Windows NotificationHub唯一拥有条目/结果/幂等；/v1/calls为其只读投影，/v1/calls/action仅当前电话原button，UI复用同一Hub。Wi-Fi X-LinkOS-Call-Notifications请求/回显、蓝牙call ALPN优先并回退content/name/无ALPN；旧端不发call。call=null/非法值拒绝，两端共享向量通过。多个同设备会话拒绝；旧revision/过期/重复/断连/撤权不能重放；10秒unknown不重试。持续通知24小时仍逐次核对原通知与权限；call不作为真实Active/耳机连接证明。

解耦复查范围：上述直接链路，UI与本机API无第二份可变电话状态，不依赖UI的Android系统适配器、core/Rust无反向或循环业务依赖；断连/撤回清条目与pending，原通知决定动作生命周期，停止不会结束手机电话。未引入音频资源/通话存储。限定通过，不代表全库零耦合。

UI实际应用HIG层级和44px原按钮、widgetkit紧凑/展开/窄窗大字与缺少动作状态、activitykit按原通知revision过渡和断连撤下、avoid-ai-design沿用简约面板。无伪造计时或耳机已连状态。浏览器截图与实体DPI/听感结论分开。

第二阶段：真实手机/OEM/锁屏及标准CallStyle、旧式通知需解锁、双SIM/等待来电、实际耳机听说/断开、通知按钮缺失/撤回/长期通话和Wi-Fi/蓝牙、真实应用消息送达，登记新的唯一真机条目。submitted仅请求提交；通知缺少动作或通话界面抑制通知时手机处理，不承诺全部机型。

#950正式资格于16:35:51Z取得，新增旧式通知修复已重做core146/双APK/lint0错及API36适配2测试通过；实际原Answer使Telecom ACTIVE、旧revision409、原Hang up使Telecom当前mCalls/电脑卡片清空均通过。连续第二模拟GSM呼入TC@2在RINGING卡住、系统无任何电话通知并记录STATE_TIMEOUT，因此整票failed，不将缺通知当成功。诊断独立bridge950b同样无系统通知，已清理自建TC@2并等Telecom空、两宿主及AVD退出，恢复空的listener user0。

最终#953通过：两次独立官方AVD冷启动，`--scenario decline`1检查、`--scenario answer-hangup`3检查，分别真实原Decline→Telecom当前mCalls为空、Answer→ACTIVE、旧revision HTTP409、原Hang up→电话/电脑卡片移除。两次Android桥接各OK(1 test)、Rust host各1通过；实际安装APK与本轮SHA一致。复用#950未变Android产品输入、#941未变Windows/core/Node/UI输入的有效子范围。各轮测试号码5550101/5550102只为模拟呼入，无真实业务呼叫。全程`-no-audio`，不测实体声音。两宿主、电话、模拟器及监听授权均已清理恢复。

最终冻结30文件摘要（路径→文件SHA256的sort_keys JSON再SHA256，含测试/计划）：`3a5593df4817021115ca0b09fb17f10a909b1001850f85f536df342846a6abc1`；验收后只更新文字指导/清单，不改变运行输入。产品APK 39,489,043字节，SHA256 `81b1567052661e7b8e506ead0ea02c29a11e529e9d46db71540a367a223e52ad`；instrumentation APK 2,473,125字节，`26c3530c454b31d0ba96ed2dc930b0100c603020aefb1218d7507ece59c7e32e`；Windows custom-protocol debug EXE 38,316,032字节，`f2bffd68e2eb59f23991cff9fe65ae1d77f788aa8da3e32567a2f096ee2b912d`。

复现入口见维护phone-calls.md。Gradle使用JDK21、独立userhome/project/build与只读modules-2缓存，`--offline --no-daemon --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process`；原共享脚本缓存magic value错误通过独立可写home避开，不改共享缓存。Rust使用独立CARGO_TARGET_DIR，`cargo test --locked --offline -- --test-threads=2`、`cargo build --features tauri/custom-protocol --locked --offline`；早期误用custom-protocol裸feature无此feature，已修正为依赖feature并成功。Vite/browser为renderer夹具，只有真实桥接证明电话动作。

本轮未替换日常安装、发布或推送。旧windows/phone-calls未提交实验不纳入实现。main合入与产物清理结果在收尾补记；原始测试资料按用户空间规则删除后不再可用。

同步主线4ca5626b1d51e2cb91eafdad99342c22f8dd91b5：以merge --no-commit --no-ff保留相册更新历史。逐项合并双方文档摘要/活动登记，desktop-api.py白名单保留calls与相册scan/catalog/select/select-range/begin/pause/resume全部路由；desktop-api-v1自动合并后核对两类接口均在。手机/电话领域与协议运行输入未变，复用#953/#950对应证据；合并工作树的Windows构建/Rust/前端/实际API桥接另取票复验后补结果。

合并复验#956通过：529个运行/配置/测试输入（排除旧phone-calls实验）的路径→SHA256排序JSON摘要`4598425f3cddbf9c7cefd606685677d876669740420b45b3988f7a4a15dc6a00`前后相同。Rust lib10+bin216通过/22忽略，Node36/TS/Vite和完整custom-protocol EXE通过；Edge电话卡片4及实际预览通过，合并后的原本机API/脚本真实桥接Answer→Telecom ACTIVE、Hang up→系统电话/卡片移除、旧revision409共3检查，Android桥接1/Rust宿主1通过。Android与独立拒接/通知回复运行输入未变，沿用#953/#950对应范围。已恢复空listener user0并确认电话、宿主、AVD、Vite全部退出。合并不改变原手机耳机及真实连续来电未测限制。

集成实现提交`db1e135f578379cdaac46715f3bafedb1127ff88`，双亲保留电话89e203c与main4ca5626历史；RD-092已更新此待测版本。后续仅文字更新可复用#956，运行输入改变需重新取号。

合入申请#958因前序#957将main更新为8daeb17而主动撤回，未操作main。同步8daeb17只涉及7个Markdown文档：保留最新相册安装/清理事实、电话当前实现和各自真机状态，未把旧“电话仅设计”或旧“相册未安装”覆盖回来。529运行输入逐项哈希仍与#956相同，纯文字同步复用原验证，不重复设备测试。

最终本地main为`eb837e9cb2fb65c73eccf0c751d6afb10a1a5dcf`：#959将8daeb17快进到此SHA，但合后原始字节哈希检查因两文本行尾而failed，未回退。核对仅android/gradlew.bat、scripts/desktop-api.py存在CRLF/LF差异，无非换行内容差异；#960在干净main对同SHA幂等快进核验passed，527文件原始字节相同、2文本规范化相同，529输入规范化摘要`d8c9cc4ea0f902add35603ceaab29cef1e3dc4076e810ebadd12e87ee4d2fda9`。两票均已立即释放，不把#959检查失败隐藏或当功能失败；运行结果沿用#956，真机仍RD-092待集中。

收尾已删除自有D:/tool/LinkOS/.builds/phone-control-20261023（预检21,807文件/8,874,862,316逻辑字节，随后新增237字节核验JSON也已删除），另22文件/649,975字节的本工作区生成物，合计21,830文件/8,875,512,528逻辑字节；非磁盘净释放测量。首次删除遇旧失败构建的日志壳31084占用，已验证归属并关闭；再删93文件/1,088,421字节含前次剩余71文件/438,446字节，不重复累计。android/.kotlin、android/build、windows/dist、windows/src-tauri/gen及独立缓存均已不存在；仅解除自有windows/node_modules junction，共享目标保留。APK/EXE/截图/XML/日志/清单/原始核验资料不再可用，后续从源码配方重建。

管理worktree已归档，磁盘路径与Git worktree登记均已移除；本聊天archived_worktree身份`C:\Users\jacky\.codex\worktrees\phone-calls-messages\LinkOS`，附件01a169bc-a302-7833-93d0-93d7801c01eb。旧Windows HFP/UWP未提交实验保存为可恢复快照，未夹带main，不删除恢复引用；共享依赖、日常安装和用户数据保持。本任务workbook活动条目已移除，#961仅上述六文档静态收尾，无新构建/实体/发布/推送。
