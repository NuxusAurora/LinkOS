2026-11-05 USB 调试模式新增独立宽带路由，原 Wi-Fi 能力判定允许已认证 USB，保留各功能系统确认/权限与断开清理；入口与两阶段证据统一见 [USB 有线连接](usb-wired.md)。手机连接处改为48dp的三项菜单（Wi-Fi/蓝牙/USB），取代旧双 FilterChip；UI 显示实际通道。实体 USB/媒体观感仍待集中。

# 手机屏幕投屏

2026-10-20已按用户接受的免Root范围扩展控制、同projection声音和文件交付；源码/新契约/所有权/实际证据见[交互维护](interactive-mirroring.md)。未协商旧端与系统相机照片预览仍仅观看，独立共享声音互斥保持；以下历史纯观看证据不扩大到新增功能。

2026-10-19拍照画面组合入口见[外设指导](phone-peripherals.md#拍照实时画面与成片展示2026-10-19)：SystemPhotoActivity每次独立系统确认并拥有一个screenVideo ID，复用现有AVC服务和电脑自动窗口，照片结果/取消/电脑stop/断连精确停止。编码器/媒体契约/独立投屏页面保持；已有投屏不接管。默认完整屏幕用于显示外部系统相机，受保护取景/OEM与真实Wi-Fi需实体验收。不得将照片ID当作视频ID或停止别人的投屏。

## 2026-10-18 电脑窗口画面占比

实现4594ad2，开发候选尚未发布/替换日常。入口 `windows/src-tauri/src/screen_viewport.rs`、`screen_window.rs`/`screen_video_window.rs`，以及两份screen HTML、`screen.css`、`screen-chrome.ts`和各viewer。JPEG/AVC共用布局：取消底栏/边距，完整等比画面覆盖内容区；短控制栏叠放，指针静止1.8秒后隐藏，指针操作/键盘聚焦唤出，空态/错误/终态保留，unload释放计时器/监听器，44px操作/可见焦点/减少动效保持。

窗口几何属于Tauri组合层，Hub只提供已验证的只读宽高。首帧及尺寸变化时按当前显示器工作区/缩放/边框适配并限制位置，长边最多960逻辑像素；最大化/全屏不抢改，回到普通窗口后可应用待处理尺寸。尺寸计算限制浮点舍入误差；同尺寸快照不重复设置窗口，不能将几何状态放进协议、Hub或解码器。手动改宽高比/非同宽高比全屏仍完整等比留黑边；90%目标仅适配后的普通窗口，不裁切/拉伸手机画面。

更新时同时覆盖JPEG及AVC，保留精确id停止/全屏权限、轮询过期帧保护与播放器恢复。检查横竖屏、首个未知→有效尺寸、不同DPI/工作区、全屏返回、窄窗口/焦点/终态及卸载清理。自动入口Rust screen_viewport tests、前端screen-chrome/viewer tests，实际AVD脚本`scripts/screen-video-device-test.mjs`量化完整视频帧占内容区≥90%且控件不溢出；androidTest Manifest必须保留ScreenVideoMotionActivity注册（仅测试APK）。#501实际AVC横竖/全屏返回99.80%–99.95%，原生生命周期OK1；JPEG浏览器夹具/前端与Rust结果、失败/清理及复跑集中[本轮证据](../../../../docs/verification/Screen_Viewer_Fill_2026-10-18.md)。真实Huawei/跨显示器/不同DPI观感按RD-061集中验收；不将模拟器或短视频当长时/实体性能通过。

2026-10-16手机布局：ScreenActivity默认当前已认证电脑，多个可信目标通过“更换电脑”展开；MainActivity通过只读active快照提供跨页准确ID停止入口。PhoneHeader统一返回；系统MediaProjection确认、互斥、Activity owner、失败清理仍归原适配器/Controller。验证/限制集中导航指导及Phone_Device_Layout计划，第一阶段通过，RD-049待真机验收。

## Huawei后台断开与私有诊断（2026-10-11）

用户在真实Huawei API31拔USB后Home/其他App约10秒断开，两条Wi-Fi SocketException先于采集服务回收；标准后台权限/电池白名单已放行。用户将华为应用启动“自动管理”改为“手动管理”后反馈恢复。先检查“设置→应用和服务→应用启动管理→LinkOS”，关闭自动管理并允许后台运行；电池优化白名单不能替代该厂商设置。特殊设置由用户确认，不能为保活卸载/禁用系统组件，或扩大为自动重新投屏。实际时长与范围见[排查证据](../../../../docs/verification/Screen_Background_Diagnostics_2026-10-11.md)，完整真机矩阵继续RD-043。

源码入口`screen/ScreenSessionDiagnostics.kt`、`LinkApplication.kt`、`pairing/PairingClient.kt`、`ScreenVideoCaptureService.kt`、core `ScreenVideoController.kt`。只在绑定/异常/结束向私有AtomicFile写最多32项；保留事件顺序、异常类别/固定错误枚举、localClosing及网络/电源布尔值/importance，不保存画面、身份/ID、地址或异常原文。组合根注入可选观察器，PairingClient不依赖screen；观察器/IO失败不得阻断原清理。主动关闭标记仅诊断，不改变网络/授权/超时/状态机。修改时复查cancel/close/失败、旧ID及采集销毁路径，保持有界存储，重跑Controller回归、ScreenSessionDiagnosticsDeviceTest隐私/IO失败及受影响实际视频矩阵。

宿主`scripts/screen-video-device-test.mjs --background true`启用Home/Settings各30秒且后台聊天关闭的实际控制/视频连续性检查，其他参数及FIFO规则保持。#227第一版短视频矩阵26.52fps通过，#228追加诊断分类/隐私仪器2通过；没有本轮10分钟或新版本完整OEM矩阵结论。读取诊断只用明确serial的`adb shell run-as dev.linkos.app cat files/screen-session-diagnostics.json`，不提交原始私有数据；首次SocketException没有具体errno，第二版失败尚未捕获，不假定CPU/Wi-Fi锁或心跳超时为根因。

## 2026-10-11 恢复修复及main生命周期集成

实现770b9f0，第一阶段最终#205 passed；第6步P2关闭，主代理对播放器/精确ID调用链/Runtime生命周期的范围限定解耦复核通过。源摘要、命令、产物、失败及视觉保留项集中见`docs/verification/Screen_Recovery_Integration_2026-10-11.md`，当前待测版本只维护RD-043及直接受影响RD-036–038；实体Huawei同5GHz/硬件/LAN/端到端/OEM继续待用户集中验收。集成轮不重新部署；后续用户选择仅替换电脑，已由#209完成，手机仍为旧APK，实际摘要/启动及恢复路径见`docs/verification/Screen_Deploy_2026-10-11.md`。

`ScreenVideoPlayer.error`在reset后捕获epoch；recover Promise reject必须同时匹配当前epoch和generation且未disposed才能dispose/fail。configure、retire、consume/output/error各自保留原归属检查，不用新全局状态、协议或放宽期限代替。保留四项回归：新代首IDR后旧失败、support等待期间旧失败、当前恢复失败仍结束、dispose后失败不重复停止；复跑player10及相关viewer/Hub/core回归和实际视频矩阵。纯状态回归不能冒充实体网络故障。

`LinkRuntime`复用main前台owner集合与500ms宽限，字段必须在立即执行的StateFlow订阅之前初始化。活跃条件为页面owner、ChatService、JPEG/AVC采集任一活跃；ScreenActivity在onStart/onStop/onDestroy按owner入口登记/释放。采集active只维持连接，不构成新的采集授权。更改此链同时核对Main/Peripheral/Screen、系统选择器/权限返回、旋转、Home、停止及断连，参见外设指导新增集成段。

专用B原测试信任非空时先成功备份隔离DB并记录恢复字节，不清生产Keystore/信任；失败中断留下的本票绑定清理后才重测。目录allow夹具结束恢复default再跑外设空根桥。#205同门槛短矩阵复测通过但保留23.92fps五秒样本失败，本版600秒趋势未重跑，不能复用旧#186为新版长时通过。

## 视频第6步结构复查（2026-10-11，修复前历史未通过）

主代理最终跨链复查完成，P2位于 `windows/src/screen-video-player.mjs:72`：旧recover Promise的catch只看disposed，迟到失败可销毁已配置并接收首IDR的新代。#201既有player6项通过，deferred复现确认、failed释放；本轮只提交文档，未修实现。逐项边界/源码摘要/复现fixture见 `docs/verification/Screen_Video_Structure_2026-10-11.md`。第5步6268522及#179/#186功能证据保留，不把其通过当第6步结构通过。

后续修改在reset之后捕获本次恢复epoch/generation，失败只允许作用于仍属于该次恢复的资源；新配置或退休后忽略旧失败。必须补新代首IDR后旧recover失败不dispose/stop、当前恢复失败仍结束两种回归，并保留旧decoder/consume/停止清屏回归。按FIFO验证后另提交实现及更新RD-043候选，再复查受影响调用链；不为修复引入新全局状态、协议变更或放宽期限。Huawei同5GHz/真实硬件/端到端/OEM继续待用户集中真机验收，步骤6当前不能标记通过。

## 视频第5步维护入口（2026-10-08，历史）

#186第一阶段通过：603秒不同26.65fps、全部窗口≥25.30、资源增量/本地延迟门槛和完整异常矩阵；当轮实现6268522。证据 `docs/verification/Screen_Video_Acceptance_2026-10-08.md`，源码/产物摘要/命令/失败历史集中在该记录，运行入口见RUNBOOK。后续第6步发现的P2已由上方770b9f0修复并复核；Huawei同5GHz集中真机继续待测。以下步骤1–4状态为历史。

本轮生产只改纯 `windows/src-tauri/src/screen_video.rs`。Stream拥有 `pressure_since`；tick播放态消费龄≥180ms持续≥2秒、上次恢复≥5秒时复用request_recovery退休依赖/新配置/首IDR，配置清零压力和旧queue_ms。持续响应的慢消费不能仅靠2秒无消费超时处理，否则TCP积压可能阻塞实际Ping/Pong。恢复3次/10秒、等配置/首IDR5秒及15秒活性保持，不增加独立无界reader队列或放宽期限。Hub的capacity被session媒体reader调用，必须同时核对subscriber剩余槽（Config也占四槽）、4AU和4MiB；恢复排空仍只接受合法退休包。状态/队列/生命周期仍属Hub，平台/窗口不反向进入纯层。

保留 `sustained_slow_consumption_retires_backlog_before_media_ping_is_starved` 与 `metadata_slots_also_backpressure_the_bounded_subscriber_queue` 回归及第4步全部预算/旧代际/超时回归。变更阈值或Channel容量时追踪capacity调用方、config/reset/end及旧consume，重跑同源npm/Rust/core/宿主门槛测试与实际矩阵；按FIFO从干净HEAD加当前相关修改构建，不能打包旧JPEG候选。第5步范围限定解耦复查通过不替代第6步最终独立复查。

测试入口：androidTest的ScreenVideoBridgeDeviceTest/ScreenVideoMotionActivity，`scripts/screen-video-device-test.mjs`，新增lib/screen-video-acceptance.mjs、screen-video-resources.ps1、screen-video-close-window.py与scripts/tests/screen-video-acceptance.test.mjs。acceptance≥600秒、每约30秒记录本地单调时钟/不同画面/队列/PC全子进程资源及Android PSS；资源排除首分钟后比较前后三分之一中位数，预算见模块与专项记录。不得把PC本地receive→draw当端到端，或把smoke/序号/重复帧当10分钟有效FPS。

静态/保护夹具须CLEAR_TOP+SINGLE_TOP触发onNewIntent，并核对实际still/secure/window flag报告；NEW_TASK移到前台不保证传入新intent。零AU仅在测试APK用自己Controller lock保护media delegate，保留原认证WSS/PingPong；恢复在新有序config之前切回，finally仅在仍是自己的delegate时清理，避免旧序号缺口或覆盖新会话。真实video_consumed延迟仍保留payload/headers并核对数量。WM_CLOSE只匹配精确标题及本次EXE路径；通知发送实际PendingIntent；锁屏须实证KeyguardLocked，熄屏不等于锁定。

专用B无安全PIN且空测试信任；宿主保存/恢复POST_NOTIFICATIONS及disabled-keyguard状态，不改变生产权限行为。仪器motion期限seconds+120、其他180秒，所有阶段都要宿主完成信号。结束等待仪器、关闭自己的EXE/reverse/QR/报告/信号并恢复设置，调用方关闭AVD、确认进程/端口消失再释放票；失败残留只成功备份后清理自己的专用B绑定，不能操作物理手机/他人信任。临时缓存清理，持久产物/证据保存。无输入/音频/录像/自动投屏。

UI审查沿用ios-hig-design、widgetkit/activitykit及相关参考、avoid-ai-design detect，实际看正式横屏/停止/保护截图及控件几何；画面优先、比例contain、停止可达和终态清屏保持。部分CDP截图缺工具栏，不冒充完整视觉或OEM动效验收；Huawei硬件/电脑实际硬件/LAN/温度和辅助功能留RD-043。

## 视频第4步维护入口（2026-10-07，历史）

最终实现379db01（含798707a），#163本步通过；证据 `docs/verification/Screen_Video_Recovery_2026-10-07.md`，下一步视频计划第5步至少10分钟/完整矩阵，再第6步最终结构/真机。以下第3步“过载/方向结束”和JPEG说明为历史，不能套用到当前AVC恢复。

纯策略 `android/core/.../ScreenVideoAdaptation.kt`由ScreenVideoController拥有，注入发送端单调时钟、writer字节和接收本地消费龄，不依赖Android/UI/网络实现。每秒采样，queued≥524288或queue_ms≥180为不健康；queued<65536且queue_ms<60为健康，中间态清连续计数。2次不健康降一档、至少5秒保持、12次健康升一档。4/2/1Mbps、1280/720上限30fps，再1Mbps、960/540上限24fps及0.6Mbps、640/360上限15fps；16像素对齐，不能放宽协商尺寸/FPS。反馈3秒后过期，不能直接相减两端时钟。

`protocol/screen-media-v1.json`、ScreenMediaProtocol.kt与screen_media.rs同步严格解析 `video_feedback`：原认证control、同request/id/binding/current generation，每秒一次，queue_ms整数0..15000；旧代际忽略、未来代际拒绝。这是未发布AVC开发契约扩展，旧第3步候选不识别feedback，两端同步更新；旧JPEG客户端走原路径，不自动AVC/JPEG降级。

Controller在整AU入队前核对4MiB预算，满时不发送部分AU；退休旧依赖并等待writer<64KiB，再由service重建codec。`ScreenVideoCaptureService.kt`同一handler独占所有平台资源，只首次创建VirtualDisplay；方向/质量尺寸/FPS/恢复均detach旧Surface、释放旧codec、resize/setSurface新Surface，精确+1配置再请求IDR。仅码率变化可setParameters；API34+捕获resize、31–33配置变化同路处理，不持久化或复用系统授权创建第二个display。

Rust纯Hub保留单残片2MiB/500ms、4AU/4MiB本地窗和TCP背压；2秒未消费、残片失联、decoder错误或超过两倍协商帧率的接收突发进入退休/新配置/IDR恢复。积压解除的到达速率不是编码帧率，不能直接结束合法会话；配置重置接收预算。恢复≤3次/10秒，等新配置≤5秒，**每个配置等首IDR也≤5秒**；心跳只维持普通已播放会话，不能延长等IDR。超限结束并要求重新系统确认。保留非法包/未来代际/身份不匹配的拒绝；恢复排空仅接受有界且结构合法的退休当前代际包。

窗口 `video_recover`仅允许精确 `video-<id>`；Hub不引用Tauri/UI。player epoch退休关闭旧decoder/最新VideoFrame/时间戳及两个canvas，迟到输出/error/consume不能影响新代际；viewer清屏显示恢复，保留停止，实际新包才显示画面。无界缓存、输入/音频/录像/自动投屏不得加入。

更新顺序：唯一契约/共享向量→纯策略/Controller及Hub→单资源所有者service→认证/窗口组合→player/viewer和回归。必须保留滞回/上下限、首IDR、旧消费/请求、恢复预算/超时、新配置预算及有心跳无首IDR的回归。按FIFO在干净索引副本运行npm/Rust/core/两APK/lint/release，排除旧JPEG候选；真实宿主加 `--recovery true`，具体环境/命令及清理见RUNBOOK。Tauri invoke只读，测试通过保留payload/headers的真实fetch延迟并验证数量，不能声称未生效注入已测试弱网。强停残留只在下一活动票备份后清理本轮专用B绑定。

最终证据：前端11/Rust54+5/core76/lint0错误20 warnings；B真实仪器1、20秒不同26.37fps/local p95 21.6ms，方向gen1–3、decoder恢复gen4、4Mbps降2Mbps、解除突发恢复gen5、静态16秒及双端停止/重授权/断连通过。静态AVD仍编码重复帧，零AU心跳、所有低档尺寸/FPS与回升、10分钟及完整矩阵留第5步；Huawei硬件/PC实际硬件/LAN/OEM留RD-043，待用户集中真机测试。原11修改/3未跟踪JPEG候选摘要保持，不提交/打包；普通程序未替换、main未合入、未推送。

UI实际应用已读ios-hig（状态层级/可达停止）、widgetkit及参考（尺寸/比例/单状态）、activitykit及参考（恢复清旧帧、实际播放才恢复画面）、avoid-ai-design（原系统字体/平色、画面优先）。实际预览方向/普通/全屏/停止及几何；CDP部分合成层截图缺工具栏，完整可见截图和限制在证据记录，不把技术检查冒充动画质量。外部design-md/transitions-dev缺失，不声称使用；不移植Apple原生API。

## 视频第3步维护入口（2026-10-07）

实现1c81389，当前ScreenActivity默认AVC；#156本步真实播放/生命周期及短时24fps门槛通过，证据 `docs/verification/Screen_Video_Stream_2026-10-07.md`。下文JPEG和步骤1–2为历史/兼容维护，不代表当前默认入口。第4–6步恢复/方向/10分钟/最终结构和真实硬件/LAN仍未完成。

所有者：core `ScreenVideoController.kt`持有当前认证control/目标/request/binding、协商与只读StateFlow，停止通过按ID注入，不引用Android/UI；`ScreenVideoCaptureService.kt`独占单次授权、notification/projection/display/Surface/encoder与handler/IO任务，晚回调核对id。`VideoConnection.kt`复用PairingClient pin/SAN/TLS1.3及PhoneKey挑战签名，媒体WSS `/linkos/media`仅resume、不改信任、不替换原控制。LinkApplication只组合路由及可见/活动原因，聊天后台关闭也可主动采集，结束恢复原策略。

Rust `screen_video.rs`只拥有认证控制session、可信device/request/selection、assembler及有限IPC/活性；无Tauri/UI反向依赖。`session.rs`在原控制协商video_offer/accept/stop，媒体独立鲜活挑战签名后核对同device/当前control/同request/binding/selected和一次transport；断连/撤权/Guard关闭失效对象。`screen_video_window.rs`注册Tauri二进制Channel与独立 `video-<id>` 窗口，必须精确本次窗口才能订阅/消费/停止；main负责组合、tick和关闭。主页面screen_status只返回媒体元数据，不能广播像素给无关窗口。

有限预算：手机整AU含分块header入队前≤4 MiB；单AU2 MiB/块60,000及500ms重组不变。PC最多4 AU/4 MiB消费窗，满时媒体socket等待本地空间形成TCP背压，2秒未消费结束；不用逐帧网络ACK阻塞手机、不任意丢弃差分帧。JS `screen-video-player.mjs`拥有decoder输入≤8、时间戳≤32、一个最新VideoFrame，真实输出尺寸校验，旧/停止回调close；viewer Promise等待≤5，停止同时关闭decoder/RAF、清媒体canvas与采样canvas。5秒Ping维护静态活性、15秒失联结束，不用心跳算帧率。本步方向改变明确停止，恢复/自适应/新代际在第4步实现。

更新步骤：先唯一screen-media-v1与两端共享向量/纯层，再controller/媒体认证/平台采集，最后窗口/二进制推送与decoder。不得把JPEG ACK约束带入AVC；保留协议边界、队列/包预算、正向依赖、单次系统授权和无录像/输入/音频。认证失败/旧请求/重复transport/错窗口、残片/IPC超时/decoder出错及旧回调要保留可验证的拒绝与清理。按transport保留接收错误，旧Guard不能停止新请求。方向适配应复用同一VirtualDisplay，不能以同次授权重建第二个display。

验证：FIFO下npm test/build、Rust全回归、core:test/APK/lint；显式init `scripts/screen-video-stream.init.gradle`只启用测试manifest/motion Java Activity。直接cargo release要 `--features tauri/custom-protocol`；真实宿主 `scripts/screen-video-device-test.mjs`见RUNBOOK，B5582显式目标、test-instance lane-b、CDP9241，真实配对及系统同意/取消。统计实际解码/绘制/相邻不同像素、PC同端帧龄；20秒不同画面≥24为本步门槛，10分钟仍第5步。测试schema v1要求全局票。宿主清理自身QR/phase/EXE/reverse，调用方关闭本轮AVD并等待端口/进程消失再释放。可见几何核对普通/全屏恢复，viewport截图补足默认surface截图中的合成层缺失。

本轮旧JPEG候选11修改/3未跟踪保留；构建从仅本轮的干净Git索引副本执行，不能混入旧失败候选。#155/#156干净前端9/Rust51+5/core73/lint0错误20 warnings，真实仪器1、20秒不同27.48fps/local p95 19.7ms。软件AVD不证明Huawei硬件或实体Wi-Fi，PC硬件偏好不是实际硬件证据。步骤4–6、通知/OS关窗等完整矩阵仍待执行，唯一真机条目RD-043待集中验收；不替换普通程序或推送。

界面原则实际读取ios-hig/widgetkit/activitykit/avoid-ai-design，沿用现有系统字体、平色/焦点、手机48dp与电脑44px操作，状态真实、结束清屏、画布contain完整比例。指定design-md/transitions-dev路径仍缺失，无新增装饰动效，不声称使用缺失技能。Apple原生API不适用于当前栈。

## 视频第2步维护入口（2026-10-07）

实现b00c50a，`protocol/screen-media-v1.json`、core `ScreenMediaProtocol.kt`、Rust `screen_media.rs`及纯库lib.rs。纯层拥有协商值和assembler残片；无平台/UI/生产Controller/Hub依赖，local transport和时间由适配器传入。LPSV64字节、AVC Annex B、连接binding/请求ID、严格代际/序号/PTS、首IDR；接收能力只能收窄，单AU2 MiB、块60,000、连续offset且不交错，首片500ms到期。非法输入清空残片并要求新配置+IDR；不同local transport拒绝且不改状态。协议字段不授信。

后续修改先更新唯一协议及共享向量，再两端模块/回归；config/NAL这里只验证包络，不能把通过当作码流解码或SPS实际尺寸有效。第3步需在正式认证/每次系统授权后构造assembler，在同一有序媒体流按配置→首IDR交付，限制发送/完成AU/decoder队列，查询真实codec支持和实际输出尺寸；即使没有后续包也定时调用expire清理失联残片，静态画面活性由单独心跳判断。停止/断连/撤权销毁对象，`close()`只关闭可恢复代际，不能留作授权对象；不自动JPEG回退，不把测试通道改为生产认证。

验证按FIFO执行Rust `cargo test --lib`、core:test及两APK/lint；B5582显式安装，唯一JSON推入app私有files，`ScreenMediaDeviceTest`消费同源5有效/39非法控制、7协商、19包、26轨迹。命令/清理见RUNBOOK及 `docs/verification/Screen_Media_Contract_2026-10-07.md`；#150 Rust5/core75/lint0/ART1通过，未测试UI/视频播放。正式步骤3–6未接入；首版RD-043待测版本保持，本步只补前置证据，JPEG旧失败不重算通过。

## 首版与第1步历史

用户另要求参考大厂解决卡顿。官方调研与视频链路规划见 `docs/plans/Screen_Video_Pipeline.md`：MediaProjection → MediaCodec Surface/H.264 → 有限媒体队列 → 电脑低延迟解码/推送显示。正式 H.264 链路尚未接入，硬件编解码能力未验证；不要把规划的流控/新通道套用到现有 JPEG 契约。当前 JPEG 候选动态约13fps，第一阶段未通过，仍未提交或交付；下述v2/诊断入口为未提交候选源码，首版有效证据仍只适用v1。

2026-10-07视频步骤1能力探针 `80319dd` / FIFO #149通过，见 `docs/verification/Screen_Video_Capability_2026-10-07.md`。入口为androidTest的VideoProbeActivity/VideoProbeService、`android/app/src/videoProbe/AndroidManifest.xml`、`scripts/screen-video-probe.init.gradle`及`screen-video-probe.mjs`/`scripts/lib/screen-video-*.mjs`。显式init脚本仅选择测试manifest；正式APK/生产协议不变。采集资源归服务，临时包预算归Node，decoder/一个最新VideoFrame归WebView；模块不依赖生产Controller/Hub，不借用Kotlin运行时。修改时同步有界解析回归、真实系统拒绝/授权、实际AVC播放/不同画面和停止释放；脚本要求本worktree全局活动票及专用B，通过test-instance隔离。测试入口/产物在RUNBOOK，不得把CDP/loopback令牌当正式身份认证媒体通道。当前约29.47fps仅为20秒软件编码能力探针；真实硬件、WSS/LAN、方向变化及10分钟门槛未验证，步骤2–6未接入，JPEG旧失败结果不因此重算通过。

用户2026-10-07授权首版：选择已绑定电脑、Wi-Fi画面显示、系统每次确认、两端停止。仅屏幕；无输入控制/音频/录像/自动采集。#142第一阶段通过，证据见 `docs/verification/Screen_Mirroring_2026-10-07.md`，真机按唯一清单集中验收。

2026-10-07用户反馈Mate70 Pro同Wi-Fi动画/滑动不流畅。修复开发中：screen-v2采集/显示目标30fps，工作耗时包含在帧间隔内；电脑保留v1的8fps/16次解码预算，v2使用60次预算容忍抖动。新手机需新版电脑，旧电脑不支持时不能当作网络问题。新证据在 `docs/verification/Screen_Smooth_2026-10-07.md`，首版证据不证明30fps或实体LAN性能。

新增入口：`protocol/screen-v2.json`及两端共享向量；版本绑定单次start、状态/ACK、帧和stop，不允许混版。控制器仍拥有认证状态，采集服务独占并回收复用的行对齐/裁剪像素缓冲和最新JPEG；等待ACK覆盖最新原始画面，允许发送才编码，最终静态变化不丢失。尺寸变化/结束回收像素，单个在途包、64000载荷、1280/720尺寸不变。慢网络不排队，不把30fps目标当保证。

viewer按33.333ms时隙扣除IPC耗时，`screen_frame(id,afterSequence)`/Hub.frame只传新JPEG；`unchanged=true`保留已有图，stale/停止为false并清图。只读状态不先clone再clear大图。保留停止代际和卸载清理；平台服务和Hub不反向依赖UI，未修改其他功能/身份/持久化。

性能联调：仅测试APK中的ScreenMotionActivity绘制真实动态场景，经系统采集发送，未注入伪造线上帧。脚本测6秒接收序号速率、原生img实际load数及不同JPEG数，`motion.json`留证；新版默认至少18不同画面/秒，旧版比较显式`--min-fps 0`仅作基线。测试Activity位于androidTest，不进入应用APK；exported入口仅存在测试APK，结束force-stop测试包。不能拿序号心跳/重复JPEG当流畅性证明。

诊断所有者：ScreenController.performance返回独立ScreenPerformance计数快照，worker用work记录采集/编码耗时、控制器按同一单调时钟记录ACK耗时；不更新UI StateFlow，下一次prepare清零，旧ID不能污染。Hub的只读本地Snapshot含decoded/decode_us，不属于网络契约。脚本按动态阶段计数差计算采集/编码/ACK/解码均值，旧版无接口为null。只保存非敏感数值，不写系统/用户数据，不把诊断作为性能通过。场景Java仅依赖Android类，独立测试APK不能借用目标APP的Kotlin运行时。

## 入口与依赖

- `protocol/screen-v1.json` 与 Kotlin `ScreenController.kt` / Rust `screen.rs`：独立 LPSC/JSON 契约和两端共享向量。SessionRouter/session.rs 在文件之前分派；认证成功才 attach，断连/revoke 的 Guard/扩展清理。
- Kotlin ScreenController 拥有目标电脑、请求ID、单次授权状态、序号/在途帧和只读 StateFlow。`prepare` 对当前 Wi-Fi 认证连接绑定请求；连接变化清除；`activate` 仅接收相同待授权ID。系统采集关闭通过注入的 ID 限定停止广播，不依赖页面。
- 首版Android `screen/ScreenActivity.kt` 选择已绑定电脑，复用 PairingController.resume；历史系统 ActivityResult 后启动 `ScreenCaptureService.kt`，当前默认入口改接上述ScreenVideoCaptureService。两种服务都声明 mediaProjection FGS，在 getMediaProjection 前进入前台；不存 token，不重启自动采集；通知/页面停止。
- LinkRuntime 通过独立屏幕页可见计数及 screen.active 的去重观察聚合连接活动原因。授权弹窗和采集不依赖 ChatService；结束恢复原策略。不要在所有 idle/connected 状态更新时关闭手动连接，也不要让另一页面的 onStop 覆盖屏幕页活动。
- ScreenCaptureService 独占一个 VirtualDisplay、两个图像缓冲和一个最新JPEG；handler串行转换/尺寸变化/销毁。14+ onCapturedContentResize 复用 resize/setSurface，不重复 createVirtualDisplay；31–33 配置变化同路处理。
- Rust screen::Hub 只有认证会话和单个活跃投屏。`screen_window.rs` 独立适配窗口，main.rs注入/命令/关闭；WebView只消费快照。`screen-viewer.ts` 显示独立窗口；`screen-panel.ts` 主窗摘要/停止；窗口 capabilities 仅本地 screen-*。

## 关键约束

1. 不从绑定/蓝牙发现获得屏幕权限；手机用户每次系统确认。授权期间换电脑/断连使旧ID失效；拒绝不会发送 screen_start。
2. 首版只 Wi-Fi，不改变身份/绑定/摄像头/文件契约。连接时不自动发送新协议，新电脑不向旧手机发未知控制；两端升级才支持投屏，旧电脑收到用户主动 screen_start 可能拒绝并断连。
3. 一次只向一台电脑发送；电脑同时最多一个投屏，其他手机收到失败。帧必须属于同一认证会话与请求ID；二进制尺寸/序号/时间/JPEG逐项检查，JPEG解码前限制像素。
4. 首版v1的8fps及16次/秒解码预算保留；v2按上文30fps时隙/60次解码预算维护。质量或尺寸降低以适配单个现有WSS消息，不增加无界分块缓存。仅一个媒体包在途，收到对应ACK才发下一个；等待ACK保留最新原始画面，静态复用JPEG保持活性。
5. 无新包2秒不显示旧帧，10秒停止。两端停止/窗口关闭/撤权/断连/退出清空画面并关闭平台资源。晚到旧帧不恢复显示，旧回调/旧窗口不停止新请求。screen-viewer 以 generation 丢弃停止前未完成的读取及错误；开始停止即增加代际，结束不继续轮询。新窗口按本次投屏ID创建，测试必须按ID选择，不能取任意旧 screen.html 页。
6. 不落盘/保存屏幕/写剪贴板；仅隔离测试保存证据。受保护内容尊重系统屏蔽；显示失败不进行权限绕过。

## 更新和验证

修改契约 -> 两端纯层/共享向量 -> 平台适配 -> UI/入口。维护方不能把实际投屏改为摄像头或按最近图片猜测。每次核查单次授权、跨会话拒绝、停止/新会话代际和handler清理。

先按FIFO领票：`scripts/dev.ps1 windows-check` / `android-check` / `android-test-build`；EXE用独立 CARGO_TARGET_DIR + windows-build -BuildOnly。ScreenControllerTest、screen_tests覆盖向量、授权/ACK、目标/蓝牙、尺寸/非法JPEG、断连/撤权/超时/帧清空；复用已有绑定、聊天和文件回归。

实际联调 `scripts/screen-device-test.mjs --ticket <活动票> --owner <owner> --lane b --exe <本worktree隔离EXE> --python-libs <Pillow/zxingcpp目录> --out <任务独立证据目录>`。仅专用AVD，boot_completed=1、两APK已安装且无生产信任；测试使用真实系统确认及真实身份配对。脚本通过 test-instance.py 显式隔离 lane-b，CDP9241只用于自己EXE；清理自身EXE/reverse/QR/报告，不关闭他人进程。调用方关闭自己启动的AVD后释放票。

验收正常/异常：拒绝不采集、实际JPEG到原生窗口、静态/动态画面、横竖屏、全屏/缩放、两端停止、重新确认新ID、断连清空；真实手机/OEM、保护内容、Wi-Fi延迟/后台/锁屏进入唯一真机清单，不把模拟器或构建当真机通过。

当前证据：前端5（含停止后延迟帧/错误及退出）、Rust44通过4手动桥忽略、core66、APK/lint0错误；B36实际授权/拒绝/MediaProjection/WSS/独立原生窗口/横竖/全屏/两端停止/重新授权/断连仪器1通过。实际窗口及手机画面截图已查看；未测试真实手机、真实LAN、保护应用、通知停止和OS窗口关闭，第二阶段覆盖。测试选择器须忽略系统按钮标签大小写、等 ActivityResult 终态和按钮启用，拒绝权限预授予或伪造在线设备。

UI落实：ios-hig清晰层级/安全边距/48dp控件；widgetkit单状态/单动作/窄宽自适应；activitykit真实就绪/流式/结束及旧帧清除；avoid-ai-design沿用现有设计系统，以画面为中心、平色/系统字体/可见焦点。指定transitions-dev及design-md目录缺失，未声称使用；本轮无装饰动画。

2026-10-16本功能电脑自动化新增入口与边界集中[本机API指导](desktop-local-api.md)及protocol/desktop-api-v1.json；复用原Hub、手机授权与生命周期，第一阶段证据Acceptance_Desktop_API_2026-10-16，真机RD-050关联项继续。
# 通知打开接续（2026-11-06）

ScreenActivity可接收LinkRuntime私有PendingIntent的`notificationOpen`随机票，向通知适配器查询原peer，仍由原投屏控制器及系统确认开始。真正streaming且页面resumed后才消费原通知contentIntent；原有同peer投屏直接复用，声音默认关。取消/失效不打开原App，失败只停止本页新建的精确投屏ID；正常结束接续页面不停止已交给用户操作的投屏。原通知和票归通知适配器，不传正文/Intent到协议或持久化。维护/实际阶段统一[通知指导](notifications.md#2026-11-06-回复入口与原通知投屏接续)。

安卓首页单击「屏幕投屏」时，已连接可投屏的电脑直接进入系统共享确认。正在投屏时单击停止，离线时进入选机页面。长按在首页打开投屏选项。「允许电脑控制」和「共享声音」默认开启，选择存于 Android 私有偏好，由 `ScreenActivity` 在下次启动时读取。菜单里的「控制权限」打开系统无障碍设置，用户自行启用「LinkOS控制」。开关按原协商支持、录音授权和控制服务实际状态生效。通知接续使用该次独立选项。按 FIFO 用 `PhoneLayoutDeviceTest` 核对开关与系统设置入口，使用可信 TLS 联调核对首页单击、系统取消与设置生效。
