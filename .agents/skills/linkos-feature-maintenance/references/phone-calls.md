# 电脑电话调查与通知回复

## 当前默认：耳机连接手机（2026-10-23用户调整）

普通电话收音/播放由手机及其耳机负责；电脑只提醒和发显式控制，消息仍用原通知回复。不自动换耳机配对、改变手机路由或启用电脑电话采集。此默认方案不依赖Windows HFP注册；旧实验失败不作为控制方案门槛。完整边界与解耦/验收见`docs/plans/Phone_Calls_Messages.md`的“当前手机音频方案”。本轮仅设计调整，未新增可执行默认设置或独立电话Hub/API，不能称电脑接听已完成。

现有入口：Android `notifications/PhoneNotifications.kt`按真实通知最多3个原动作映射随机ID；core `NotificationController.kt`负责可信会话及去重；Windows `notifications.rs`拥有只读条目/逐条结果，`notifications.ts`呈现手机实际按钮，原本机API notification_action复用同一Hub。既有路径已覆盖通知按钮的一般能力，电话应用是否提供接听/拒接/挂断及真机执行尚未验收；无按钮时手机操作，不根据文案生成动作。保留锁屏、敏感过滤、逐应用关闭、revision、单次执行、10秒未知不重试；submitted不是已接通，不增加虚假通话计时或“耳机已连接”。

独立控制若继续开发，先验证受支持Android InCallService及系统授权；不要把废弃TelecomManager.endCall当精准拒接，不冒充watch/静默改默认拨号器或绕过系统确认。后续电话真实控制/手机耳机上下行待实际实现版本单独登记，原RD-091消息/界面范围不扩大。

## 原Windows音频实验（历史）

2026-10-23用户已确认普通电话蓝牙及通知原生回复范围；方案/官方依据在`docs/plans/Phone_Calls_Messages.md`。消息反馈f618367、简约界面b5a87ab第一阶段通过，维护notifications.md，实体RD-091待集中。**电脑接听和双向电话音频尚未实现**：Win11 build26300下#930–936桌面正确身份/系统激活/先连接仍注册失败；标准UWP界面线程授权DeniedBySystem。准确状态集中`docs/verification/Phone_Calls_Messages_2026-10-23.md`。

先验证Windows PhoneLineTransportDevice能力、实际应用注册和电话音频路由。phoneLineTransportManagement及phoneCall能力、包身份、用户访问和注册是独立条件，不能用Allowed替代IsRegistered、路由及实际双向听感。现有裸EXE/NSIS尚无相关能力；必要时评估带身份伴随组件，不能自动安装证书、改驱动、移除Phone Link或假设系统一定支持。

拟建phone_calls.rs拥有领域状态/只读快照和幂等，phone_calls_windows.rs拥有系统资源、事件订阅及清理，UI/API共用Hub；这些文件尚不存在。通知继续复用notifications.rs、notifications.ts和Android PhoneNotifications.kt，单RemoteInput/原PendingIntent、revision及锁屏限制保持。submitted只表示提交手机应用；无通知回复动作时提示手机回复，不扩展为任意联系人主动发消息。

电话走系统蓝牙电话路径，不在既有audio-v1媒体链路采集/注入电话音频。手机与电脑须明确关联到已有可信设备；附近BLE/同名不能授予电话权限。默认关闭，不录音、不保存号码或正文；停止/断连不能自动挂断手机通话，不自动外放或重新接听。电话争用媒体资源由组合层显式协调，不让电话模块穿透通知或共享耳机内部状态。

独立开发工具`windows/phone-calls`含Cargo.toml/lock、src/main.rs及package/模板。默认只读枚举、不接听/拨号/录音；`--request-access <候选sha256>`显式请求访问，`--exercise-registration <候选sha256>`才注册/核对/连接，Registration guard只撤销本探针新建注册。API访问、配对接口标志、注册及音频路由各自独立，输出ready固定false，不能将探针成功退出当实际通话成功。参数只接受白名单及准确小写hex64。

复现须另领FIFO并使用独立CARGO_TARGET_DIR，普通`cargo build --offline --manifest-path windows/phone-calls/Cargo.toml`不嵌入身份。对带身份开发探针，设置`LINKOS_CALL_PROBE_IDENTITY=1`构建，复制exe、package/AppxManifest.xml和图标到任务专属目录；仅已有开发模式下按受支持Add-AppxPackage -Register/-ExternalLocation建立自有开发身份。事先拒绝覆盖同名已有包，运行结束先确认自有进程退出/注册释放，再Remove-AppxPackage移除自己创建的包并核对；不导入证书或改变开发模式。模板CN仅开发身份，不得当正式签名或发布包。

设计工作区保留未提交实验源码，不在main：`src/main.rs`新增AUMID、create_new绝对报告、最多5秒/21次注册复查、`--exercise-connect-first <候选sha256>`；Bluetooth配对筛选输出不等于接口Pairing状态。`src/uwp.rs`及`package/UwpManifest.xml`为可选`uwp-probe`开发宿主，CoreApplication主入口MTA、CoreWindow事件循环、UI线程发起授权、固定本包LocalState报告；build.rs仅此feature加APPCONTAINER且不嵌桌面身份。它们不被产品引用，不能当作可交付伴随组件。

#930–936已实际对照：21次注册复查、桌面直接/系统激活均注册false；UWP修正MTA后成功激活，但工作/UI线程授权均DeniedBySystem、退出1；桌面先ConnectAsync再RegisterApp仍connected=false/registered=false。两种宿主编译、参数2测试通过不等于电话第一阶段通过；所有电话门禁failed，临时包/进程清理，自有代码未提交、不合入。准确失败/复现及剩余限制集中上述验证记录，继续先读diff、重新FIFO；不要重复把这些已排除假设当待做工作。

下一步需确认受支持Windows调用契约或兼容环境，未确认前不堆产品电话Hub/API/UI。若需要微软支持，只准备最小复现，向外发送工单需用户明确授权。后续真正电话Hub/API/音频入口按实际实现更新，不能把拟建路径当作现有功能。真实电话/HFP/听感未测，通知真实送达统一RD-091，不冒用旧通知证据证明电话能力。
