# 手机电话控制与通知回复

## 当前默认：手机及其耳机处理声音

2026-10-23用户要求完成此方案。电脑经可信会话呈现电话通知，显式执行原接听/拒接/挂断按钮，消息继续单RemoteInput直接回复。电话声音固定phone；没有实际路由证据不显示耳机已连接或接通计时。不调用Windows HFP注册，不改变默认拨号器/系统蓝牙配对，不采集或注入电话音频。

### 源码与依赖

- Android `notifications/PhoneCallNotice.kt`只识别CallStyle/CATEGORY_CALL元数据和受信任电话应用的旧式持续计时通知（无category仍显示unknown）；标题可取标准CallStyle Person。phonePackage限系统默认拨号器或MODIFY_PHONE_STATE持有者。呈现分类不授予控制权限。
- `PhoneNotifications.kt`独占真实通知key/PendingIntent、签名、随机id/revision、活跃通知重验；优先发布电话。最多3个原动作，标准CallStyle控制优先；不按label猜控制，不新增任意Intent。普通/响铃10分钟，持续/unknown24小时，但每次仍重验权限/通知/签名/一次执行。
- 锁屏仅标准CallStyle精确answer/decline/hangup PendingIntent、可信电话包与creatorUid匹配且无RemoteInput可例外；旧式通知/普通回复仍需解锁并重新点击。不能把此白名单扩大为全部默认拨号器按钮或借用其他UID。
- core `NotificationController.kt`拥有协商和可信会话；Wi-Fi `PairingClient.kt`请求/回显X-LinkOS-Call-Notifications:1；蓝牙 `BluetoothClient.kt`及Rust session优先linkos-call-notifications-v1，回退content/name/旧无ALPN。旧端不发call字段。
- Rust `notifications.rs`唯一Hub持有条目/会话/逐条结果；`calls_snapshot`只读投影，`call_action`共用action_inner且只允许当前call原button。多会话拒绝，不另建可变电话Hub。`desktop_control.rs/local_api.rs`提供GET /v1/calls、POST /v1/calls/action，保留loopback/DPAPI/严格字段/有界请求与实例隔离。
- `notifications.ts/css`复用主窗和浮窗列表，电话优先、44px原按钮、浅深和窄窗大字；缺少button显示手机处理。replyStatus的submitted仅请求已提交，unknown不自动重发，锁屏需重新操作。原通知移除/更新决定卡片与旧命令失效；断连/撤销只撤下电脑操作，不结束手机电话。

### 更新与验证

同步notification-v1、pairing-v1、bluetooth-session-v1、desktop-api-v1与双端契约/向量、scripts/desktop-api.py。call只允许ringing/ongoing/unknown，显式null非法，未协商不得发送；分类不是Active或路由证明。不要把旧实验windows/phone-calls接入产品或夹带未提交实验。

同FIFO冻结候选，隔离Gradle build/project/userhome与Cargo target。Rust notifications/local_api/session_call，core NotificationController共享向量及旧端剥离，Node reply反馈，TS/Vite、双APK/lint。API36 PhoneCallNoticeDeviceTest/NotificationDeviceTest验证真实CallStyle和跨UID原动作；完整桥接运行忽略测试session::call_tests::android_phone_call_host（LINKOS_BRIDGE_OUTPUT独立目录），把qr.json推入app/files/phone-call-bridge.json，启动PhoneCallBridgeDeviceTest，再scripts/check-phone-control.py --adb <绝对adb> --output <相同目录> --ticket <活动票> --owner <本任务> --scenario <answer-hangup或decline>。只操作emulator-5580的5550101/5550102模拟呼入，以Telecom当前mCalls判实际ACTIVE/结束；旧emu gsm list接听后可空，不能据此判成功/失败。AOSP通话页面前台抑制通知时，测试用户HOME后验证持续通知原Hang up；按钮缺失不制造控制。

UI用scripts/check-phone-cards.mjs、check-notification-center.mjs及既有回复回归，Vite独立cacheDir，实际查看浅深/320px/22px截图。当前准确票号/摘要/失败/证据复用与实体限制集中docs/verification/Phone_Control_2026-10-23.md，真机条目在唯一Real_Device_Pending.md。真实OEM电话按钮、锁屏、双SIM/来电等待、蓝牙承载、耳机听说和真实消息送达不可由模拟器代替。

实现e9481a8，第一阶段最终#953通过（复用#950/#941未变子范围）；持续第二GSM来电无系统通知的模拟器限制及真实音频/OEM未测均如实保留，RD-092待集中。沿用原通知开关/逐应用选择和可信选择持久化，不另存电话号码、音频或通话状态。

## 原Windows音频实验（历史）

2026-10-23用户已确认普通电话蓝牙及通知原生回复范围；方案/官方依据在`docs/plans/Phone_Calls_Messages.md`。消息反馈f618367、简约界面b5a87ab第一阶段通过，维护notifications.md，实体RD-091待集中。**电脑接听和双向电话音频尚未实现**：Win11 build26300下#930–936桌面正确身份/系统激活/先连接仍注册失败；标准UWP界面线程授权DeniedBySystem。准确状态集中`docs/verification/Phone_Calls_Messages_2026-10-23.md`。

先验证Windows PhoneLineTransportDevice能力、实际应用注册和电话音频路由。phoneLineTransportManagement及phoneCall能力、包身份、用户访问和注册是独立条件，不能用Allowed替代IsRegistered、路由及实际双向听感。现有裸EXE/NSIS尚无相关能力；必要时评估带身份伴随组件，不能自动安装证书、改驱动、移除Phone Link或假设系统一定支持。

拟建phone_calls.rs拥有领域状态/只读快照和幂等，phone_calls_windows.rs拥有系统资源、事件订阅及清理，UI/API共用Hub；这些文件尚不存在。通知继续复用notifications.rs、notifications.ts和Android PhoneNotifications.kt，单RemoteInput/原PendingIntent、revision及锁屏限制保持。submitted只表示提交手机应用；无通知回复动作时提示手机回复，不扩展为任意联系人主动发消息。

电话走系统蓝牙电话路径，不在既有audio-v1媒体链路采集/注入电话音频。手机与电脑须明确关联到已有可信设备；附近BLE/同名不能授予电话权限。默认关闭，不录音、不保存号码或正文；停止/断连不能自动挂断手机通话，不自动外放或重新接听。电话争用媒体资源由组合层显式协调，不让电话模块穿透通知或共享耳机内部状态。

独立开发工具`windows/phone-calls`含Cargo.toml/lock、src/main.rs及package/模板。默认只读枚举、不接听/拨号/录音；`--request-access <候选sha256>`显式请求访问，`--exercise-registration <候选sha256>`才注册/核对/连接，Registration guard只撤销本探针新建注册。API访问、配对接口标志、注册及音频路由各自独立，输出ready固定false，不能将探针成功退出当实际通话成功。参数只接受白名单及准确小写hex64。

复现须另领FIFO并使用独立CARGO_TARGET_DIR，普通`cargo build --offline --manifest-path windows/phone-calls/Cargo.toml`不嵌入身份。对带身份开发探针，设置`LINKOS_CALL_PROBE_IDENTITY=1`构建，复制exe、package/AppxManifest.xml和图标到任务专属目录；仅已有开发模式下按受支持Add-AppxPackage -Register/-ExternalLocation建立自有开发身份。事先拒绝覆盖同名已有包，运行结束先确认自有进程退出/注册释放，再Remove-AppxPackage移除自己创建的包并核对；不导入证书或改变开发模式。模板CN仅开发身份，不得当正式签名或发布包。

旧实验源码未进入产品提交，已随本聊天管理worktree保存为可恢复归档（身份和收尾见Phone_Control记录）；恢复后再独立取号调查：`src/main.rs`新增AUMID、create_new绝对报告、最多5秒/21次注册复查、`--exercise-connect-first <候选sha256>`；Bluetooth配对筛选输出不等于接口Pairing状态。`src/uwp.rs`及`package/UwpManifest.xml`为可选`uwp-probe`开发宿主，CoreApplication主入口MTA、CoreWindow事件循环、UI线程发起授权、固定本包LocalState报告；build.rs仅此feature加APPCONTAINER且不嵌桌面身份。它们不被产品引用，不能当作可交付伴随组件。

#930–936已实际对照：21次注册复查、桌面直接/系统激活均注册false；UWP修正MTA后成功激活，但工作/UI线程授权均DeniedBySystem、退出1；桌面先ConnectAsync再RegisterApp仍connected=false/registered=false。两种宿主编译、参数2测试通过不等于电话第一阶段通过；所有电话门禁failed，临时包/进程清理，自有代码未提交、不合入。准确失败/复现及剩余限制集中上述验证记录，继续先读diff、重新FIFO；不要重复把这些已排除假设当待做工作。

下一步需确认受支持Windows调用契约或兼容环境，未确认前不堆产品电话Hub/API/UI。若需要微软支持，只准备最小复现，向外发送工单需用户明确授权。后续真正电话Hub/API/音频入口按实际实现更新，不能把拟建路径当作现有功能。真实电话/HFP/听感未测，通知真实送达统一RD-091，不冒用旧通知证据证明电话能力。
