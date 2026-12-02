# 共享文本剪贴板与短信验证码维护

## Android 系统选词菜单（2026-12-02）

标准选词工具栏可能只报告菜单打开和关闭，点击「复制」没有单独的无障碍点击事件。ClipboardCopyGesture 继续识别明确标为复制的按钮（含布局与图片按钮），另在同一共享会话内记住有「复制」动作的菜单来源包和时间。菜单须在十秒内关闭，随后 1.2 秒内收到系统包 com.android.systemui 的 ViewGroup 文本复制公告，内容精确匹配该系统包当前语言的 clipboard_text_copied 资源。资源缺失时跳过此路径。选择文字、菜单出现、普通应用通知单独均不能启动读取。

MirrorAccessibilityService 从系统包资源解析提示，不取窗口节点。ChatService 拥有紧凑胶囊的短焦点并在读取后立即释放；AndroidClipboard 仍校验新单条纯文本与实际焦点，Controller 负责订阅、去重及回执。修改事件类型时同时核对 mirror_accessibility.xml、服务、识别器与 CopyGestureDeviceTest。独立 UID 的 ClipboardSourceActivity 用真正的系统选词菜单；只有测试 APK 使用 WindowInspector 定位自己窗口内的按钮。各厂商公告、常用 App、实际 Windows 粘贴按 RD-089 验收。

## 全组网剪贴板（2026-12-01）

组端点由已认证邻居发现并建立端到端连接。普通文本、图片和视频按当前开启共享的端点分别投递，可跨未直接绑定的设备。群通道的剪贴板只接受 mode、普通 text 与 ack。Android 的 GroupClipboard 与 Windows Hub::attach_group 分别拥有每个连接的接收状态、限速、去重和回执。一次本地复制同时遇到私聊和组通道时优先使用组订阅。验证码保留给原来的私聊会话，系统标记的敏感 Android 文本不进入组广播。组连接不能修改远端设置。

Android 组合层给每个组文件引擎提供 AndroidMediaClipboard.groupDestination 与 ClipboardController.groupSession。Windows 组通道的剪贴板挂到同一个 Hub，捕获媒体按 MediaDispatch 的目标进入request_clipboard。此入口给每台设备独立等候传输槽位，持许可交给对应组会话或已绑定私聊会话。图片沿用 32 MiB 上限，视频沿用 256 MiB，上下行仍复用 transfer-v1 的大小与摘要校验。Windows Hub::poll 在同一系统剪贴板序号上先探测媒体，再探测普通文本；系统临时占用时保留序号、下一轮重试。发送端只准备一个原生快照，每个接收端有独立传输与订阅许可。收到远端写入时系统来源标志抑制回传。拒收、退出或本机新复制使旧的媒体提交失效。Android 观察到新的敏感或不支持的文件 URI 时也递增 revision，仅跳过发送。Android 仍需真实窗口焦点读取系统剪贴板。

Windows 配置读取原 v1 的 device 并迁移到 v2 的 group_enabled，Android 的本机开关同时持久化 clipboard-group-enabled。更新时先核对 protocol/clipboard-v1.json，再核对 GroupClipboard、原生适配器及两端文件引擎的组通道路由。领票后运行 ClipboardControllerTest、Windows clipboard::tests 与 clipboard::media_tests。AndroidMultiDeviceTest 使用四个真实 TLS 端点检查未互绑叶节点、关闭中继和单叶退出。在同一 AVD 上由一个叶节点读取本地 MediaStore MP4，另一个叶节点签收、写入自己的缓存和系统剪贴板，独立 UID 的粘贴应用核对类型与 SHA-256。测试 APK 的 clipboard-star.mp4 是 ffmpeg 生成的一秒钟 32×24 纯色 H.264 视频，运行时添加合法 free box 覆盖跨帧传输。MediaClipboardDeviceTest.groupImagePastesFromNativeClipboardAndRevokedLeaseCannotReplaceIt 校验独立 UID 原生粘贴与作废许可。真机和大视频进度按当轮 HANDOFF 与唯一真机清单核验。

## 无新内容时展开聊天（2026-10-28）

用户反馈持续“未粘贴”阻止展开，取代此前手动空/重复不展开要求。`ChatService.expandOrSyncClipboard/completeClipboardTap/expandPanel`：手动新内容发送接受仍保持收起，成功仅原ACK/媒体完成；无新内容、空/不支持/读取失败时释放一次焦点后展开聊天，1200ms手动焦点超时也回退。展开前取消旧反馈Job/覆盖文字，共享未就绪使用同一展开入口；已有展开点击收起，草稿和四动作保持。自动复制的空/重复/过期/失败仍静默且不展开；锁屏、隐藏、停止后不能由迟到回调展开。下节2026-10-23的手动“未粘贴”保持收起仅为历史行为。

解耦：Service只消费capture Boolean及真实窗口/解锁状态，不读取正文或改Controller/去重/epoch/ACK；AndroidClipboard、窗口层、协议及持久化保持原职责。回归`CopyGestureDeviceTest`覆盖共享保持开启的重复/空内容展开、草稿/再次收起展开、自动失败不展开和手动新内容/ACK；断言等待240ms收起动画终态。`IslandClipboardScenario`同步该期望及当前胶囊收起入口。`ClipboardDeviceTest`等待原生界面时只关闭新版公告，不下载/安装。第一阶段及限制集中[验证记录](../../../../docs/verification/Capsule_Paste_Expand_2026-10-28.md)，实体按唯一清单，不把协议适配器当真实电脑实收。

实际应用widgetkit明确点击回退、activitykit紧凑/展开状态优先级和反馈清理、ios-hig-design原44dp触区/明确读屏动作；保留既有尺寸与动画，不引入Apple API。

## 无障碍复制触发胶囊（2026-10-23）

日常Huawei单项#904已同签0.2.14/code17→本源码0.2.15/code18、原6偏好/1绑定与身份保持；用户系统重启用无障碍。Chrome标准复制的自动触发未通过，手动轻点胶囊完整文本经原Wi-Fi实收到Windows，不能据模拟器结果宣称OEM通过。用户随后要求就绪胶囊显示“点击粘贴至电脑”、展开点胶囊收起、粘贴不展开及成功短状态“粘贴成功”：ChatService.updateIslandLabel以展开/短反馈/ready/连接状态排序；已就绪的粘贴点击无内容/重复/失败保持收起并显示“未粘贴”，共享未就绪仍可点开聊天；展开时点击收起，不保留历史展开双击开主窗。只有原detail为已同步到电脑（含媒体完成）才映射“粘贴成功”，发送接受不算成功，1800ms后恢复动作；反馈Job/覆盖文字在隐藏销毁时清理。原真实短焦点/自动识别边界不变，未新增全局监控或配置。准确候选/复验/安装与限制集中 `docs/verification/Daily_Copy_Paste_2026-10-23.md`。

用户明确授权识别复制操作后仅胶囊短暂获得焦点同步文本、完成立即释放、不打开主界面，替代本功能此前“不接入无障碍”的限制；不扩大投屏控制授权。入口 `ClipboardCopyGesture.kt`、`MirrorAccessibilityService.kt`、`ChatService.kt`、`AndroidClipboard.kt`，组合层 `LinkRuntime.clipboardCopyGesture` 只连接无正文、无重放的信号。系统入口复用[投屏交互维护指导里的无障碍服务](interactive-mirroring.md#源码与依赖)。

服务仅接收已暴露的 `TYPE_VIEW_CLICKED`、有限控件类及精确中英文复制标签；拒绝自身、密码、过期/重复、选择/提示事件。不读取节点树，保持 `canRetrieveWindowContent=false`，不抓取页面文本。无通用“复制完成”无障碍事件，未暴露标签、其他语言/自绘菜单/快捷键可能不覆盖，保留单击胶囊路径，不声称检测所有App复制。180ms等待系统写入后，仅原共享epoch、就绪且有现存可见紧凑胶囊才尝试；不启动后台服务、恢复隐藏或打开Activity。

ChatService拥有单次1200ms焦点上限；真实焦点回调内只读取事件附近的新单条plain-text（剪贴板时间戳容差300ms），不自动媒体同步。读取后finally立即释放，不等待网络ACK；成功短状态复用原Controller回执。自动失败/空/重复不展开聊天，手动点击的原聊天回退保持。锁屏/关共享/断连/拖动/隐藏/服务销毁及无障碍中断取消，延迟回调校验监听者和epoch。禁止以定时抢焦点、Toast或文本选择冒充复制。

FIFO内构建core/双APK/lint，API36 `CopyGestureDeviceTest` 覆盖精确识别拒绝、独立UID真实复制事件、真实胶囊焦点与释放、重复/旧剪贴板/关闭。该设备测试使用明确的协议适配socket，不能据此声称实际配对电脑实收。真实常用App/OEM、键盘/IME、触控和网络实收按本轮唯一真机清单。准确阶段见 `docs/verification/Copy_Gesture_Focus_2026-10-23.md`。

## 双向图片/视频（2026-10-20）

用户已选择沿用现有共享开关自动同步媒体；设计`docs/plans/Media_Clipboard.md`，实际阶段见`docs/verification/Media_Clipboard_2026-10-20.md`。Android后台仍须Activity或胶囊实际焦点，不接入输入法/无障碍。支持PNG/JPEG/WebP/GIF/BMP图片与MP4/WebM/3GP视频，目标App须接受图片/文件/URI；不承诺所有App都有视频粘贴入口。

契约`transfer-v1.json::content/media_vectors`及`clipboard-v1.json::media`；Wi-Fi控制升级X-LinkOS-Content请求/回显，Bluetooth优先linkos-content-v1 ALPN并隐含名称同步。旧端不发content字段，保留文字和普通文件。用途clipboard要求双方开关及选定可信端；图片32MiB、视频256MiB，单项、无重连补发。TransferController/Hub继续独占分块/hash/取消，原生成功才complete。

Windows`clipboard.rs::capture_media/MediaLease`以现有seq与epoch/会话门控，重I/O/图像解码在授权锁外；`PreparedMedia`仅在锁内执行短原生提交。`native_clipboard_media.rs`读取PNG/DIB/CF_HDROP，图片写PNG/DIB/文件列表，视频写CF_HDROP，LinkOS-Origin避免回传并禁OS历史/云。快照属于实例state/clipboard-media，源复制与处理有界；当前系统剪贴板引用的incoming文件跨进程退出保留，替换后清旧引用。测试实例CF_HDROP来源仅自身fixtures，生产源来自实际用户复制。发送终态由原文件Hub的类型化进度携带不序列化的本机epoch/seq标识回到组合层，旧进度不能覆盖新复制；Android按同一发送ID及epoch/revision消费快照，失败/取消/完成清终态，避免停在准备中。

Android`AndroidClipboard.kt`只在真实焦点读单个content URI，revision/时间戳去重；`AndroidMediaClipboard.kt`在IO复制原始可读URI为有界私有outgoing快照，通过SelectedFile有效性/释放钩子复用原传输。incoming经尺寸/hash/真实格式校验，在Main串行重查原ClipboardController epoch、ready及revision后写ClipData；独立只读ClipboardFileProvider仅暴露files/clipboard/incoming，无公开相册副本。保留当前URI供其他UID粘贴，替换清旧文件。Android无焦点时无法观测第三方剪贴板变化，平台限制保持，不宣称后台全自动读取或全局原子次序。

与小球save用途独立；关闭剪贴板不能关闭显式文件保存。复跑：FIFO内core/Rust共享向量与媒体取消/原生失败回归，构建双APK与正式EXE后运行`scripts/media-clipboard-device-test.mjs --ticket N --owner OWNER --exe <本轮EXE>`；该入口只用emulator-5580及每轮新建media-clip-<唯一号>实例，要求全局票、headless AVD且禁宿主剪贴板桥，CDP9237空闲。用现有Android ZXing解实际EXE QR，无外装解码依赖。`scripts/media-clipboard-native.py`仅同worktree全局票下创建/检查系统夹具，备份/恢复原剪贴板；业务开关/保存走本机API。真实双向媒体、独立APK/UID读取URI、相册/下载分流及损坏拒绝必须实际通过，实体/OEM/蓝牙/第三方App与原生拖放按唯一RD清单。

媒体联调在独立粘贴Activity切换期间为测试作用域注册会话owner，只保持真实已认证连接的调度；原生读取仍由真实窗口焦点控制，不授予读取权，也不作为后台/OEM生命周期通过证据。测试仅撤销本轮新建身份；fresh前置失败不删预存可信项。

异常退出清理：Windows启动只清自身outgoing随机名快照与incoming内部`.linkos-ID.partial`，当前`clipboard-ID.ext`租约保留；Hub记录启动时旧发布文件集合，下一次原生写成功后在授权锁外清旧集合及上个租约。接收最终文件名由MediaLease按ID/MIME生成，发送方name不能进入内部临时命名空间。Android启动/首用串行清outgoing及ID.partial，未完成媒体先写partial、验证后无覆盖move为ID.ext；只在新原生写成功后删除明确的上个租约和启动旧文件集合，不扫描/删除后来新任务的文件。实际系统仍引用的当前文件跨退出保留，不按普通测试产物清理。

## 任一端开关（2026-10-19）

用户本轮授权任一端开关，取代下文历史“双端分别开启”。protocol/clipboard-v1.json新增clipboard_set，原mode仍仅协商状态；只在已认证会话路由。Windows Hub串行处理本机select及手机set，保存唯一device后回送实际set；Android持久化结果，仅回复mode，无set回环。手机不能抢占/关闭另一台已选手机。保存失败不发布开启，关闭保存失败仍在内存停用并报告，重启持久效果不保证。保留原settings v1/限速/正文大小/ACK/敏感标记/真实焦点和可选配置故障隔离。

Android ClipboardController通过persist(enabled,pending)注入组合层的单次SharedPreferences.commit，UI不写正文或设置内部状态。离线显式开关仅保存两个布尔值，连接发送一次未确认set；收到实际设置清pending，普通重连只mode，无正文补发。LinkRuntime用restore恢复，不将历史enabled自动变成新用户命令。Windows clipboard.ts及PhoneLayout.kt将双端操作提示改为短同步状态。电脑设置入口仍要求当前手机已连接；两端须更新方支持新命令。

回归：两端共享向量；core eitherEnd/failedRemote/offlineExplicit与Rust either_end/failed_phone；保留dedup/ACK/OTP/多手机/可选配置测试。SingleEndDeviceTest+android_single_end_host真实TLS验证手机开启/关闭、电脑开启、手机再次关闭及持久化；ClipboardDeviceTest另验证原生文本/敏感/焦点适配。相关源码、阶段与实体限制以当轮记录和唯一RD清单为准，不能把Boolean协商测试算成实际系统文本成功。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

2026-10-07 会话所有权、慢操作/锁、合法拥塞与可选配置故障隔离更新见 [专项维护指导](feature-isolation.md)。本功能修改需核对其中对应入口、取消约束和回归；当前证据以 Feature_Isolation_2026-10-07 验证文档为准。

用户于 2026-09-29 授权；计划 docs/plans/Shared_Clipboard.md。当前证据与未测边界以 docs/verification/Shared_Clipboard_2026-09-29.md 与唯一 Real_Device_Pending 清单为准。

## 入口与依赖边界

- 契约 protocol/clipboard-v1.json，Rust clipboard.rs/clipboard_tests.rs，Kotlin core ClipboardController.kt/ClipboardControllerTest.kt。会话只作认证后分派；session.rs、LinkApplication 的 SessionRouter 接入。UI 无法获得正文/验证码快照。
- Windows Hub 拥有单一共享手机选择、每会话 mode/ACK、事件摘要去重/限速、pending 10 秒上限和本地序号。Access 可替换；native_clipboard.rs 只处理 Win32 文本/原生内存。main.rs 传入窗口 HWND 并每 350ms 调用 tick；未开启或没有就绪手机时不读取正文。
- Android core Controller 拥有协商、ACK 和摘要去重；ClipboardPort 可替换。app clipboard/AndroidClipboard.kt 处理系统 API 与焦点，OtpSmsReceiver.kt 处理受保护新短信广播；LinkRuntime 组合并保存显式开关，MainActivity 处理短信权限/窗口焦点/text/plain 分享。所有 Controller 调用在 Main dispatcher 串行；UI 只调用命令。
- 手机设置现归设备页“同步”入口与设置页“共享剪贴板”，OTP/当前同步在该子页；PhoneLayout.kt只消费快照、回调原命令，主窗继续拥有权限/焦点。电脑聊天主窗口共享剪贴板设置不变；浮球面板不新增设置。Compose滚动子页/语义标签/系统Switch；桌面仍复用既有展开与减少动画。新版布局证据见Phone_Device_Layout_2026-10-16，实体/OEM限制仍按唯一清单。

## 关键约束

1. Android 未保存开关时默认开启；Windows 在首次认证会话且无设置文件时保存该设备。已有关闭或选定设备优先，损坏设置保持关闭。双方 mode on 才接收/发送正文。关闭后丢弃待发数据；解绑使旧会话失效。认证锁保持到 Windows 原生写入结束，防止撤销竞态。
2. 文本 2048 UTF-8 字节，完整控制包 4096；未知/重复字段、JSON 类型、ID、控制字符、UTF-8/尺寸都在业务解析层校验，不放宽配对解析器。20 控制包/秒，pending 20，ACK 10 秒；只确认实际原生写入成功。
3. 模式回复只在状态改变时发送，防止 on 回环。远端文本写入更新全局原生序号/手机 expected text；禁止转发到其他手机。事件去重保存最多64个 ID/摘要，不建立内容历史；失败写入不登记成功摘要。
4. 只持久化 Windows clipboard-settings.json v1 的可选手机身份与 Android linkos-chat 开关；损坏设置报错，不把未知内容视作空列表。Windows 写 pending/fsync/MoveFileEx，失败不发布授权。
5. Android 10+ 无焦点不读取系统剪贴板；返回 LinkOS、系统分享或用户单击灵动胶囊实现手机→电脑。悬浮服务本身不赋予读取权限。ChatService 单击时令紧凑窗口短暂可获得焦点，LongEdgeIslandView.onWindowFocus 上报实际焦点，再调用 AndroidClipboard.captureFromFocusedWindow 一次；不修改 Activity focused 标记，不赋予持续读取权。无新文本回到原聊天，拖动不读；1200ms/失焦/隐藏/停止均取消并清理。不接入默认输入法/特权绕过。方案与证据入口为 docs/plans/Island_Clipboard_Tap.md、docs/verification/Island_Clipboard_Tap_2026-09-29.md。
6. RECEIVE_SMS 仅请求新短信接收，无 READ_SMS、无默认短信应用替换、无 NotificationListener。Receiver 需要 BROADCAST_SMS 发送方权限，拒绝非系统 action/多来源异常；受保护的 SMS_RECEIVED 送达事件定义新短信，不用运营商/SMSC 的发送时间判断本地接收时间。#64 模拟器发送时间未来约1小时曾导致错误拦截；不得恢复该过滤。OtpExtractor 只接受验证码语义附近唯一4–8位数字（保留前导0）；歧义/普通短信不覆盖。只有共享就绪且短信开关开启才读取并写入码值；是否已失效由验证码签发方判断。
7. Android OTP ClipData 标记敏感；远端写入 Windows 时声明不进入 OS history/cloud（平台支持情况需真机验证）。不打印短信正文/码值/QR，不离线队列、不重连补发。
8. Android 36.1 的 RECEIVE_SENSITIVE_NOTIFICATIONS 属于 signature/preinstalled/knownSigner/role 权限，普通 LinkOS 无法靠普通权限弹窗获得；若系统拦截 OTP，自动接收不可保证，手动分享仍可用。RECEIVE_SMS 是 hard-restricted，安装器与 OEM 影响实际授予；不要求特权修复。
9. 两端支持 clipboard-v1 后才开启。关闭的客户端不主动发送新契约，支持旧客户端原聊天/文件；开启与旧版通信会提示会话协议错误。

## 更新顺序

先修改契约与两端共享向量，再改协议/Controller/Hub；原生接口单独更新；最后接组合/生命周期和只读 UI。撤权/断连先关闭业务、清理pending/摘要，过期或旧回调不能写入新会话。对应维护 RUNBOOK、HANDOFF、计划与真机清单；相关源改变重开待测版本。

## 验证入口

- 按同仓库 FIFO 执行 scripts/dev.ps1 windows-check、android-check、android-test-build、windows-build；输出只在当前设计 worktree。
- 专用 headless LinkOS_API36_B / emulator-5582 上 ClipboardDeviceTest 覆盖原生 ClipData、敏感标记、防回传与设置可访问；这属于适配/组件测试，不声称独立注入的 socket 是真实配对设备。无窗口启动，避免模拟器 Qt 宿主剪贴板桥影响证据。
- scripts/clipboard-device-test.mjs --ticket N --owner OWNER --lane b --python-libs PATH：Node22+ 和 Pillow/zxing-cpp；只启动该 worktree 的显式 test-instance lane-b，通过实际 EXE QR/真实应用身份配对。先在协议共享关闭时写宿主预检文本，确认模拟器剪贴板独立，再验证 Win32/Android 双向剪贴板、新系统短信广播、关闭 OTP/共享，并保存原生宽窄 UI。脚本需全局票且 AVD 已就绪，CDP端口9237为空；测试后关闭其 EXE/reverse、删临时QR/设备报告；调用方关闭自己启动的 B，不关闭借用的 A。真实 Bluetooth/OEM/36.1 敏感短信、后台/锁屏/物理粘贴仍属第二阶段。
- 实际应用 avoid-ai-design、ios-hig-design 与 transitions-dev 到现有设置层级/触控尺寸/可访问折叠和 reduced motion；activitykit 适用状态原则落实为只读轻量状态、不含验证码、10秒 ACK 过期提示、关闭/断连终态更新。保留 Compose/Tauri，不使用 Apple 原生 API。
- 胶囊单击的第一阶段命令：headless B 已就绪并授权 overlay 后，`node scripts/clipboard-device-test.mjs --ticket N --owner OWNER --lane b --island true --exe <已核对Windows同源EXE> --python-libs <Pillow/zxing-cpp目录>`。测试APK的 ClipboardSourceActivity 是独立 UID，IslandClipboardScenario 在真实认证连接后检查后台拒读/单击原生同步/焦点释放/重复及草稿/拖动/关闭门控；截图在设备 external files 的 island-*.png，拉至 artifacts/island-clipboard。组件/仪器成功与真实 OEM/IME/触控分别记证据。
- 分析最终 diff：core/协议不导入 app/UI；NativeClipboard 不依赖业务；UI不含正文状态；Pairing只通过可选 SessionExtension，保留聊天/文件注册顺序与鉴权。

2026-10-16整合d539259保留main新导航：共享设置在设置→共享剪贴板，ChatScreen不恢复旧弹窗；ChatService单击经真实焦点回调调用captureFromFocusedWindow，窗口层仅管理短焦点，隐藏/销毁清理回调和Job。#351实际固定证书TLS/独立UID/原生双向/单击/草稿/拖动/关闭/SMS通过；OEM/锁屏/IME和真实蓝牙待RD-036/046。当前组合及复跑见docs/verification/Legacy_Three_Integration_2026-10-16.md。

2026-10-16本功能电脑自动化新增入口与边界集中[本机API指导](desktop-local-api.md)及protocol/desktop-api-v1.json；复用原Hub、手机授权与生命周期，第一阶段证据Acceptance_Desktop_API_2026-10-16，真机RD-050关联项继续。
