2026-11-05 USB 调试模式新增独立宽带路由，原 Wi-Fi 能力判定允许已认证 USB，保留各功能系统确认/权限与断开清理；入口与两阶段证据统一见 [USB 有线连接](usb-wired.md)。手机连接处改为48dp的三项菜单（Wi-Fi/蓝牙/USB），取代旧双 FilterChip；UI 显示实际通道。实体 USB/媒体观感仍待集中。

设备首页的「共享耳机」点按开始/停止当前可信 Wi-Fi 会话。长按在电脑耳机与手机耳机之间选择，手机端按 AudioManager 热插拔结果选择输出，系统要求的采集确认由 AudioShareActivity 发起。仅真实 streaming 状态标蓝。用 PhoneLayoutDeviceTest 查看面板，双端音质、实体耳机路由与权限撤回按真机清单复验。

# 共享耳机

2026-10-22双向来源静音：手机发送分支新增`audio/MediaMuteLease.kt`，Service独占租约，Application仅组合遗留恢复；不改共用PlaybackRecorder或投屏。实现15688ba/#870双APK/lint0错误/core4/API36定向5通过，静音下独立UID合成媒体仍采集到非零PCM；真实双向听感及OEM重开RD-047，未安装日常/发布。失败/强杀限制、摘要与命令集中[本轮记录](../../../../docs/verification/Shared_Headphones_Mute_2026-10-22.md)。后续修改先核对持久标记、重复租约拒绝、原本静音保持、失败回滚与Service销毁；强杀仅能下次应用启动尝试恢复，不能承诺立即恢复。

2026-10-20投屏声音借用抽取的`audio/PlaybackRecorder.kt`：它只拥有AudioRecord；独立PlaybackCapture wrapper仍拥有自己的projection，close时才停止。投屏服务唯一拥有projection，先关MirrorAudioSender子资源再关视频/投影，不能启动第二投影或复用会停止父资源的wrapper。MEDIA/GAME/UNKNOWN、排除自身、不回退麦克风；新默认输出sink不要求耳机，原共享耳机选路不变。入口/预算/回归与两阶段边界见[交互维护](interactive-mirroring.md)。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

2026-10-18授权自动检测和开启：0.2.0的真实endpoint枚举、能力协商、自动策略/系统确认与持久设置见[自动体验指导](automatic-experience.md)。下述历史显式发起规则由该轮授权按相应范围更新；本轮听感与靠近/后台证据尚未完成。

2026-10-16手机布局：设备页耳机入口复用AudioShareActivity，PhoneHeader统一返回，MainActivity以AudioShareState.active展示跨页停止并传准确id给原stop命令；音频方向/设备/系统确认及服务生命周期不改。布局验证与限制集中导航指导及Phone_Device_Layout计划；原声音证据不自动扩展为新版界面验收。

2026-10-15用户自行实测确认通过，RD-047本次共享耳机间断问题关闭；实现92e3fbb已在main，本次没有源码修复或新增代理测试。后续不再仅凭下述#312旧失败启动诊断修复。反馈原文、未重新核对的版本/时长与未单独核实扩展矩阵见[专项补充](../../../../docs/verification/Shared_Audio_Matrix_2026-10-13.md#用户自行验收补充2026-10-15)，当前状态以唯一清单顶部为准；下方均保留各轮历史证据。

2026-10-13用户授权两端可选、媒体混播，耳机型号AirPods Max。设计与平台依据见[计划](../../../../docs/plans/Shared_Headphones.md)。第一阶段通过且日常组合已部署；初版证据见[验证记录](../../../../docs/verification/Shared_Headphones_2026-10-13.md)，当前硬件分项以唯一RD-047及下述最新证据为准。

最新#312双向长时/后台真机结果：电脑声音到手机AirPods的受控普通/Home/完整锁屏子范围通过，手机声音到电脑AirPods在三个场景均有听感间断，整票failed并清理；精确范围、供音夹具修正、名义锁屏条件变化及完整补测见[双向长时证据](../../../../docs/verification/Shared_Audio_Matrix_2026-10-13.md)。当前没有实测传输丢包率，也没有定位或修复该方向根因。后续用仅统计诊断区分Android拒送/确认窗口、Windows播放队列丢弃和native欠载；诊断尚未实现，不扩大为新采集权限或保存用户PCM。

#310历史补充：连续组帧修复92e3fbb已合入并部署，#308原生连续性/静音故障/自动与发行API验证通过，#309在main实际复验通过；#310 Huawei API31/AirPods接手机的15秒原创旋律，用户确认流畅且电脑无外放，API准确停止与原静音/音量保持通过。普通EXE仍e83d9ab7、helper6bb5c493、手机c2417111；来源与限制见[连续音频证据](../../../../docs/verification/Shared_Audio_Continuity_2026-10-13.md)。#310未覆盖项及后续当前分项统一维护RD-047，不扩展历史单项听感。

## 入口与职责

- `protocol/audio-v1.json`包含严格控制、LPAU PCM帧及双端向量；0.2.0新增协商后的audio_environment，未协商旧端不发。自动接收仅真实耳机/可用端点事件；手机采集仍每次系统确认。仅可信认证Wi-Fi；蓝牙会话明确失败。
- Android core `AudioShareController.kt`独立拥有方向/随机ID/ACK窗口/超时，只读StateFlow；`LinkApplication.kt`一次注册router、tick和活跃连接条件。core不依赖投屏/外设/Compose。
- app `audio/AudioShareService.kt`拥有`PlaybackCapture.kt`单次AudioRecord/MediaProjection适配器、耳机AudioTrack、设备回调/有界缓冲；`AudioShareActivity.kt`权限/耳机方向及音量；MainActivity聊天入口。新service非导出，FGS mediaProjection/mediaPlayback类型；不申请排他focus、不改通信模式、不采集麦克风/通话。通知停止Intent以随机会话id作identifier，不用FLAG_UPDATE_CURRENT覆盖另一代token。
- Windows `audio_share.rs`Hub管理认证会话、唯一方向、endpoint配置/音量/ACK/期限/状态，平台通过Access/Stream替换；`audio_bridge.rs`管理原生子进程、启动超时和有界PCM管道；`native-camera/shared_audio.h`WASAPI shared render/loopback，复用`linkos-media-bridge.exe`独立`--share-*`模式，无摄像头注册、默认设备或蓝牙操作。
- session.rs认证后attach、guard detach、revoke、文本/二进制各单次分派；main.rs仅命令/tick注册。`audio-share.ts/css`现有聊天中的分组设备/状态/停止及独立接收音量，不持有网络/平台资源。

## 保留约束与修改方法

先契约/共享向量→两端控制器→平台适配→只读快照/UI→回归。PCM48k双声道LE16，包4–7680字节/4字节对齐；单方向，最多4个未确认包，3秒无ACK/input结束，开始10秒，缓冲至多4包。Android播放满队列丢最旧，Windows本地有界管道丢新包；不能无限积压或回放历史声音。帧序号确认绑定本会话ID，跨会话/方向/重复包拒绝。断连/撤销/超时/停止/设备消失/平台错误清理，重连不采集；旧授权/旧服务回调按ID失效。

手机发送是系统允许的播放副本，只MEDIA/GAME/UNKNOWN及同profile允许采集的App；共享期间由独立租约静音手机媒体，停止恢复，OEM真实听感待RD-047，不承诺任意App重定向。手机发送与投屏projection互斥，保持既有投屏授权/停止语义；接收可与投屏共存。耳机选择排除扬声器/SCO，锁定实际设备，拔出停止；Windows明确选择endpoint，不自动回退默认扬声器。Windows会复制该endpoint全部应用声音，不能按usage过滤；私人通话须先停止共享，UI必须保留此说明。

`PairingClient`只校验非空二进制外层上限，各协议decoder负责自己的帧头/最小长度；不能恢复文件协议41字节的外层下限，否则合法32字节LPAU帧会导致断连。文件decoder的40字节帧头与payload校验不变。

Windowshelper启动读取READY有3秒上限，失败先kill/wait再join；线程仅写PCM队列不回调Hub锁，Hub持有io但worker不持有Hub/Arc，避免销毁死锁/引用环。原native麦克风单声道/虚拟输出行为不改变。

连续音乐：Windows WASAPI短分片必须在`shared_audio.h`采集适配内组为7680字节/40ms再写IPC，保留跨分片余量（单个7680字节缓冲），包括静音数据。不能把常见1920字节/10ms原生片段直接作为网络包；四包窗口只剩40ms时，正常Wi-Fi确认延迟会丢弃大量PCM。线上decoder仍接受4–7680字节，协议字段、四包窗口、3秒期限及系统静音租约不变。更新时以真实虚拟WASAPI合成连续信号+80ms延迟ACK检验时长保留率，不只检验峰值；`audio_share_tests::native_sender_continuity_with_delayed_ack`需明确`LINKOS_AUDIO_ENDPOINT`和同目录helper。根因/前后证据见`docs/verification/Shared_Audio_Continuity_2026-10-13.md`，真实AirPods音乐听感单独复测。

## 验证

按测试FIFO先取号：`scripts/dev.ps1 windows-check`、`android-check`、`android-test-build`；原生`build-media-bridge.ps1 -OutputDirectory <本任务输出>`，helper需与被测EXE同目录。两端协议共享vectors/packetVector；core AudioShareControllerTest、Rust audio_share_tests覆盖窗口、非法ACK、停止/过期/连接代际/跨会话/方向及资源释放。ART AudioShareDeviceTest读取私有files/audio-v1.json，实际48k立体声AudioTrack静音写入/释放、耳机过滤及断开入口生命周期。静音PCM不证明混播听感；模拟器没有实体AirPods不冒充耳机/蓝牙通过。

第一阶段#273 core88、Rust5+84、双APK/lint0、API36音频/系统12项通过；#272实际Keystore/Room/pinTLS最短PCM双向与停止1项及宿主1项、原生Stream故障清理1项通过，#270 WASAPI合成PCM及电脑浏览器预览通过。`scripts/shared-headphones-device-test.ps1`明确serial/隔离host测试EXE；`scripts/shared-audio-native-check.py`明确helper/endpoint，优先虚拟播放端。debug-only CaptureProbe Activity/Service只供平台仪器使用，无release入口，不生成在线设备或落盘音频。

第二阶段只维护唯一真机清单。系统采集初始化/静音读出/授权撤回已测；实际应用/混播/后台/锁屏/停止当前分项见上述#312及RD-047，受保护内容、profile/切网、其他OEM、小时级、音质延迟及完整异常矩阵仍待验收。长时测试信号独立于状态读取，锁屏同时检查实际休眠与本地媒体，条件变化需记录/补测；streaming快照和连续序号不能证明未丢PCM。UI已实际预览手机两种方向的未连接/无耳机状态及电脑设备设置；完整活动音量/通知/动效/字号/读屏未验收。使用既有蓝色/系统字体、分组选择/Slider、48dp按钮及可滚动安全区；紧凑状态只显示方向和当前阶段，终态通知撤下，不把构建当视觉或听感验收。

## 本机自动化入口（2026-10-13）

电脑音频状态、在线 render 设备、playback/capture 选择、共享音量和按会话 id 停止均经 `desktop_control.rs` 同时服务 Tauri 与本机 HTTP API。五个路径及有界枚举维护见 `desktop-local-api.md` 和唯一契约 `protocol/desktop-api-v1.json`，客户端 `scripts/desktop-api.py`。手机端耳机已连接时，先枚举 Windows 当前播放端，用其精确 id 配置 capture；配置不会采集或改变系统默认。声音发起及系统确认沿用手机入口，实体听感仍待 RD-047；不以配置成功声称听感通过。

## Windows capture 静音租约（2026-10-13追加）

原“发送端可能本地出声”现在仅适用于Android；用户明确要求电脑发送只在耳机出声、结束恢复。`audio_bridge.rs` 独占 MuteLease 子进程，先获取 STATE 原mute值再发送 MUTE 并等待 READY，失败清理，capture Stream 销毁后以 stdin EOF 释放。`shared_mute.h` 持有 endpoint mutex 与 IAudioEndpointVolume，不依赖Hub/UI/网络；仅修改当前明确render端的mute位。原值true保持true，外部取消静音使租约结束、Hub健康检查停止，不重新静音。父程序强制退出也关闭管道；强制子进程终止时 Bridge 用已知原值有界恢复，不覆盖另一租约。默认设备、音量、蓝牙及Android采集不改。

更新时检查 STATE→MUTE→READY 两阶段、防超时脱离线程、启动回滚、capture故障、断连/撤销/id停止/退出路径；不能先杀静音租约再声称析构已恢复。离线端点恢复可能失败，记录限制。原生测试 `scripts/shared-audio-mute-check.py`，Rust原生Stream故障测试；实际声卡的静音采集与用户听感分开确认。界面保持既有分组/语义标签/禁用状态，仅短状态“耳机播放中 · 电脑已静音”，去除介绍性段落，采集字段明确所有声音。准确证据集中Desktop_Audio_API_2026-10-13，第二阶段统一RD-047。
