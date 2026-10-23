# 电脑电话接听与消息回复（设计中，未实现）

2026-10-23用户授权设计和实现；方案及官方依据集中在`docs/plans/Phone_Calls_Messages.md`。基线7d65688，独立分支`codex/phone-calls-messages`；业务源码未修改，未构建/测试，尚待确认普通电话蓝牙依赖及应用消息范围。

先验证Windows PhoneLineTransportDevice能力、实际应用注册和电话音频路由。phoneLineTransportManagement及phoneCall能力、包身份、用户访问和注册是独立条件，不能用Allowed替代IsRegistered、路由及实际双向听感。现有裸EXE/NSIS尚无相关能力；必要时评估带身份伴随组件，不能自动安装证书、改驱动、移除Phone Link或假设系统一定支持。

拟建phone_calls.rs拥有领域状态/只读快照和幂等，phone_calls_windows.rs拥有系统资源、事件订阅及清理，UI/API共用Hub；这些文件尚不存在。通知继续复用notifications.rs、notifications.ts和Android PhoneNotifications.kt，单RemoteInput/原PendingIntent、revision及锁屏限制保持。submitted只表示提交手机应用；无通知回复动作时提示手机回复，不扩展为任意联系人主动发消息。

电话走系统蓝牙电话路径，不在既有audio-v1媒体链路采集/注入电话音频。手机与电脑须明确关联到已有可信设备；附近BLE/同名不能授予电话权限。默认关闭，不录音、不保存号码或正文；停止/断连不能自动挂断手机通话，不自动外放或重新接听。电话争用媒体资源由组合层显式协调，不让电话模块穿透通知或共享耳机内部状态。

下一步按方案先完成能力探针；产品范围确认前不启动实际系统注册、安装或电话测试。后续代码、API契约和协议入口以实际实现更新本指导，不能将拟建入口当作现有功能。第一阶段按FIFO验证状态/失败清理、真实NLS/RemoteInput和UI；真实HFP/通话声音/应用送达单列唯一真机清单。当前无新真机测试条目，不冒用旧RD-048或RD-065结果。
