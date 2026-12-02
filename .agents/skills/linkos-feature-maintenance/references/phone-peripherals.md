2026-11-05 USB 调试模式新增独立宽带路由，原 Wi-Fi 能力判定允许已认证 USB，保留各功能系统确认/权限与断开清理；入口与两阶段证据统一见 [USB 有线连接](usb-wired.md)。手机连接处改为48dp的三项菜单（Wi-Fi/蓝牙/USB），取代旧双 FilterChip；UI 显示实际通道。实体 USB/媒体观感仍待集中。

# 手机外设、拍照与只读文件夹

2026-10-24相册缩略图增加album_thumbnail与hello中既有允许的album_backup可选标记，保留原四项。AlbumMedia系统只读生成、PhonePeripherals IO/取消、PeripheralController单帧发送和不改采集detail，不能启动相机/麦克风采集、原图transfer或新增清理资格；具体契约/兼容/回归见[相册指导](album-backup.md#按需缩略图与权限短句2026-10-24)。原共享/采集独立页面及无互链保持，#1109实际范围见专项记录。

2026-10-24共享文件夹与采集分开：MainActivity保留两个独立入口；PeripheralActivity无页内互链，共享页不显示跨功能detail或随短请求插入/移除的“查看外设请求”。共享页仅权限/开关/目录/本地反馈，采集状态/操作留在采集页。FolderSharingLayoutDeviceTest检查请求/长状态前后坐标及两页无互链；阶段、截图及实体限制集中`docs/verification/Album_Access_Layout_2026-10-24.md`。

## 应用内可选麦克风驱动入口（2026-10-22）

实现 `e3518622c86645df8c1510de2b1ef235a3e93824`：应用和安装器明确“仅手机作为电脑麦克风需要虚拟音频驱动；其他功能无需此驱动，可以跳过”。共享耳机使用原 WASAPI，不依赖此驱动。VB-CABLE 仅为推荐；不捆绑、下载、安装或卸载驱动。

Windows `peripherals.ts/css` 在 helper 可用且无已识别接收端/未手选时显示官网与安装后重检；多个已识别端只要求选择，不误报缺失。官网按钮显式调用 `peripheral_driver_website`，`audio_driver_help.rs` 在独立 STA COM 线程只打开固定供应商网址，COM 作用域释放，失败返回网址供重试；Tauri 与 loopback 共用服务，无任意 URL 参数。

`media_bridge::availability` 的 `audio` 保留已识别虚拟接收端，`manual_audio` 提供其他 WinMM 输出供高级设置显式选择，不能自动默认。后者 ID 为名称+当前索引的 uint32 摘要 token（高位置一），不是原始系统索引；启动重新枚举并拒绝重排、索引复用、消失和当前碰撞。UI 刷新保持仍有效选择。仅 `Hub::request` 的显式桌面 audio 可进入适配器验证；手机参数/隐式选择仍限制在已识别列表，手选其他端不记为手机自动偏好。系统枚举不放 Hub 锁内；实际兼容须支持现有 48kHz/16bit/单声道，不能承诺所有驱动可用，会议软件自行选择对应录音端。

回归：`media_bridge::unrecognized_outputs_are_manual_only`、`peripheral_tests::other_audio_driver_requires_an_explicit_desktop_choice`、`desktop_operations_tests`、`windows/tests/audio-driver-help.check.cjs`（配套 HTML/TS 只为组件夹具）。先取 FIFO，构建正式 custom-protocol EXE 并用独立 test-instance 验证设备快照/严格 URL 拒绝/固定官网打开；无驱动安装、供应商重启和其他驱动实收由 RD-087 集中。#809 第一阶段通过，准确命令、截图结论与限制集中 [本轮记录](../../../../docs/verification/Audio_Driver_Entry_2026-10-22.md)。

## 安装器音频驱动官方入口（2026-10-22）

用户最终选择外部官方下载，暂停 SysVAD 自研方案，原 VB-CABLE 继续保留。`scripts/check-audio-driver.ps1` 只读检查 Win32_SoundDevice 的制造商/硬件产品名，0 已安装、10 缺失、20 查询失败；禁用/问题设备不等于未安装。`scripts/installer-hooks.nsh` 的 `LINKOS_AUDIO_DRIVER_PROMPT` 只在交互安装明确缺失时提供默认“否”的原生询问，选择后打开固定 `https://vb-audio.com/Cable/`；静默更新在查询前跳过，异常不猜测缺失、不阻止安装。`scripts/build-release.ps1` 必须将检测脚本映射到安装根，不捆绑或自动下载驱动，不改默认设备或代替供应商/系统确认。测试入口 `scripts/test-audio-driver.ps1 -OutputDirectory <新目录>`，先取 FIFO；状态/范围集中 `docs/verification/Audio_Driver_Link_2026-10-22.md`，普通完整安装/浏览器及重启后组件实际验收见 RD-087。不能把 LinkOS 不分发驱动等同于供应商对所有商业使用免费授权。



## 照片复制提示（2026-10-19）

用户最新选择复用已有自动图片剪贴板，只补“已复制图片，可以粘贴”，取消自动粘贴方案。Windows peripherals.ts 的成片状态和首次完成通知仅在原结果 completed 且 clipboard=true 时显示该短提示；手动“复制照片”须 peripheral_copy_photo 成功后才提示。复制失败保留原 detail，不因照片送达或预览成功而声称复制成功。未新增系统输入、图片传输契约或分享入口；原成片展示/系统确认/可信会话/去重保持。复跑 windows/tests/photo-preview.check.cjs，覆盖成功、失败、手动复制、重复轮询、设备切换迟到及宽窄界面；具体证据与未测范围见 docs/verification/Photo_Copy_Notice_2026-10-19.md。

## 拍照实时画面与成片展示（2026-10-19）

用户选择保留系统相机、每次系统确认共享画面。SystemPhotoActivity先准备自己独占的screenVideo ID，再MediaProjection确认/现有AVC服务，首帧streaming后调用原TakePicture；API34+默认完整屏幕才能包含外部系统相机。原JPEG/EXIF、单文件URI授权、无图库写入及deliver清理保持。结果/取消/精确stop/断连/销毁停止自己ID；重建保存screenId/cameraLaunched，不存授权token。Wi-Fi已有投屏/共享手机声音时短错误，不接管其他共享；仅蓝牙保留原系统相机回传，短状态提示实时画面需Wi-Fi，不开启蓝牙媒体。完整屏幕范围由系统授权明确提示，结束自动停止；实体受保护取景/OEM限制需实测。

Windows phone-tools内最新完成photo调用peripheral_photo_preview，按比例显示成片，点击打开原图；错误可重试，原复制/所在文件夹操作保留。Hub只允许completed photo ID，photo_preview.rs负责EXIF方向/32MiB输入/8192边长/25MP及128MiB解码/1280显示边长/512KiB JPEG预算，不改原图。Tauri及本机POST /v1/peripherals/photo-preview共用Hub，默认snapshot不增加成片数据；UI代际隔离设备切换及迟到结果，成功不循环读取。新成片首次加载结束由onPhoto组合回调经main.ts的openTool定位/滚动至结果，并用Tauri标准窗口API show/unminimize/setFocus前置main；权限仅capabilities/photo-presentation.json的main，历史读取/重试不反复抢焦点，HTTP读取不触发UI。实际EXE测试检查主窗焦点与照片进入视口，不能仅检查后台DOM。

维护时核对Activity→screenVideo精确ID生命周期、PhonePeripherals原照片所有权及Windows异步代际。回归photo_preview/peripheral_tests/desktop_operations_tests、SystemPhotoDeviceTest及photo-preview.check.cjs；实际EXE+API36运行scripts/photo-preview-device-test.mjs（票号/owner/exe/out/lane），覆盖拒绝、实际系统相机AVC解码、旋转时持续画面、成片接收/显示、取消/电脑停止/断连；PeripheralBridgeDeviceTest/SingleEndDeviceTest均按系统共享确认后系统快门拍照，协议宿主仅消费有界视频包不冒充显示验收。计划docs/plans/Photo_Live_Preview.md；准确本轮结果见docs/verification/Photo_Live_Preview_2026-10-19.md：#597/#601初版通过，最终4b849be/#606集成自动/构建、实际API36及任一端TLS通过；模拟器系统相机固定竖屏，不称横屏通过，实体限制以唯一真机清单为准。

## 任一端操作（2026-10-19）

用户追加授权任一端开始外设。PeripheralActivity的“拍照给电脑/开启摄像头/开启麦克风”调用core.startLocal，发送peripheral_start；Windows peripherals::Hub绑定原认证session与同ID，复用request_bound准备接收桥后回送peripheral_request。Android在echo前只保留pending，禁止media；15秒过期/取消/断连使迟到echo失效，拒绝只结清对应id/op。四特性hello保持，手机主动命令须两端更新；旧电脑可能拒绝新显式命令。请求/媒体仍由原Controller/Hub管理，不创建第二套业务状态机。

request_bound先同步预约后将手机启动的start_reserved放Hub登记worker，不能在session reader等待桥启动。原16任务上限约束并发；starting在spawn前登记、wait_retired等待，已完成句柄回收；停止/撤销在准备前后重查，取消不会迟到发capture请求。旧电脑UI/API请求仍由既有阻塞worker调用，状态/媒体/目录的reader路径保持轻量。对应回归phone_start_returns_without_blocking_reader_and_cancel_prevents_a_late_capture_request。

PhonePeripherals present经LinkRuntime携带startId打开Activity；仅在RESUMED消费一次，Android权限仍走系统回调。主线原授权电脑自动拍照；本轮后续确认改为先取景共享再确认：core只为匹配本机待启动ID的echo赋local=true（网络不能注入），本聊天已明确保留系统相机并逐次确认共享，因此本轮集成后两端photo均走SystemPhotoActivity/系统快门；替代此处旧电脑autoPhoto默认，CaptureService内部自动拍照门控保留但不作默认photo入口。CaptureService与AutoPhotoGate拥有三帧/300ms后的AF/AE门控、五秒对焦超时及原十五秒JPEG等待；取消/关闭清代际与定时器，不用固定延时直接拍。后台不能拉起时仍受系统通知/权限限制。电脑请求自动打开系统相机流程，不再增加LinkOS手机确认按钮，系统共享确认/系统快门保留。纯重连/打开页面不启动传感器。麦克风未指定输出时只自动使用唯一已检测虚拟接收设备，缺失明确失败；多个时在手机选择接收端，以新请求开始。不回落扬声器或修改默认设备。

验证：core LocalStart回归与Rust phone_initiated/phone_start回归、双端共享validStarts/invalidStarts；API36的SingleEndDeviceTest配android_single_end_host，真实固定证书TLS、手机按钮→系统照片、电脑请求→系统确认/系统JPEG→原传输及图像准备回调，手机/电脑各发起麦克风并精确停止。AutoPhotoGateDeviceTest覆盖扫描/未合焦/AE未就绪与固定焦点。scripts/single-end-device-test.ps1需当前worktree活动全局票、明确emulator-5580和旁置同源native helper；native图像准备回调不是Win32图片剪贴板证据，仿真PCM不是实体听感。PeripheralBridgeDeviceTest保留电脑系统拍照/原目录生命周期，CameraFlipBridgeDeviceTest不再手动确认采集；系统相机独立仪器继续保留。验证状态集中当轮记录，实体清晰度/OEM/网络/系统消费仍唯一真机清单。

2026-10-18保存卡住修复8063233：照片与更新必须分别注册peripherals/PhotoFileProvider.kt、update/UpdateFileProvider.kt，不能同名FileProvider注册两个authority。保留原私有root/URI授权/结果清理；FileProviderIsolationDeviceTest覆盖实际双入口读写和互拒，SystemPhotoDeviceTest保留。#516 core107/双APK/lint及API36四项通过，#519原Huawei同签覆盖/数据保留、取消重拍/系统确定后原JPEG及实际剪贴板/图库与私有清理通过；异常/OEM/后续更新仍RD-063。准确证据见docs/verification/Photo_Provider_Recovery_2026-10-18.md。SystemPhotoActivity/PhonePeripherals仍拥有照片结果和清理，不通过合并root修复。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

## 实时输出当前维护入口（2026-10-18）

实现3617b61/dad09d8/aab023b及c179e49，第一阶段#459/#465、Huawei单项#460/#467通过；#469已将候选8d08c957快进main。30分钟无安全锁熄屏双采集及本次语音试听通过，准确失败/摘要与未测范围集中docs/verification/Media_Output_Recovery_2026-10-17.md与Media_Lock_Audio_2026-10-17.md；合入证据见Media_Output_Merge_2026-10-18.md。唯一状态RD-051，不扩大photo/RD-047或PIN锁/深度Doze/撤权及延迟回声矩阵。

- media_bridge.rs的AudioQueue保留四包预算，满时淘汰最旧PCM并累计audio_dropped_packets；共享reader不等待系统I/O，单次写入达2秒仍失败，close清空/唤醒并复用helper回收。字段只读经Hub快照到API，不是播放ACK。
- SimpleMediaSource初始化传只读帧路径；SimpleMediaStream启动禁止持锁回调源GetSourceAttributes，避免重入源锁。RequestSample本地节流最多请求34ms睡眠（非硬实时保证），不等待网络或创建全局计时器。
- CameraDirectory由Bridge拥有，SHGetKnownFolderPath取ProgramData，每次16字节CSPRNG的32hex目录，create_dir拒绝既有路径；首次写图前保护DACL，仅当前用户/SYSTEM/管理员F和LOCAL_SERVICE RX。启动失败/停止只删除所属frame.jpg/frame.pending/空目录，不扫描、迁移或放宽私有身份/信任目录。
- SimpleFrameGenerator用CreateFileW共享READ/WRITE/DELETE，读取最多2MiB完整快照并关闭句柄后WIC解码，配合publisher的FileRenameInfoEx POSIX替换；仅共享删除不足以保证旧MoveFileEx替换成功。缺失/陈旧2秒/错误仍黑屏；禁止恢复不含删除共享的SHCreateStreamOnFileEx。系统注册ProgramFiles DLL必须与候选匹配，旁置DLL不是实际消费者证据。
- 改动后先FIFO：Rust回归、原生真正Start/RequestSample/IMF2DBuffer内容/Stop/黑屏/节流，再注册匹配DLL、将helper置于测试EXE旁、明确LINKOS_FFMPEG，执行camera_frames_reach_system_consumer_and_clean_up（ignored显式运行）。要求连续120秒非黑且无demux I/O错误、停止清理，不以退出0/枚举/短窗口替代。测试stderr并发有界drain。
- 实体#460前台/HOME各30秒双采集、系统相机各10秒约23fps变化、mic7371包0淘汰和实际CABLE信号、精确停止/取消/断连/清理通过；用户发声证据另见#450。#467补充1800秒无安全锁熄屏和短语音听感通过，mic90667包淘汰27（非零）；媒体协议、确认/系统权限、默认设备和原434手机包不改，其余未测范围保持RD-051。

## 历史：2026-10-17 · 实时音视频实体复测与维护限制


#444原434双端组合/Huawei API31：摄像头输入/HOME30秒/实际rotation1期间传输及电脑停止清理局部通过；Windows虚拟摄像头DirectShow消费者超时，系统画面未通过。麦克风CABLE Output实际非静音10秒，但前台无外部消费者的独立轮也复现输出阻塞，持续性失败。准确版本、命令、证据与未测范围集中[本轮验收](../../../../docs/verification/Camera_Microphone_Real_Device_2026-10-17.md)，状态RD-051。维护定位入口media_bridge.rs音频sync_channel(4)/try_send Full及native-camera/bridge.cpp的waveOut循环；队列饱和原因尚未证明，不能直接扩大预算冒充修复。新增诊断/修复先独立worktree并重新取号；本轮没有实现改动或新解耦结论，photo和RD-047保持。

## 2026-10-16 · 系统相机拍照维护

Huawei API31实体#437取景对焦、系统相机实际JPEG/图片文件剪贴板/图库无新增/私有清理及#438放稳后主体清晰通过；不要把第一张模糊或旧Camera2结果当成片通过。当前版本/证据集中System_Camera_Photo_2026-10-16与RD-051。

实现eb2384bbe872c91a64d6f253f73d5ba62283d22a，基线main98b1218。#431全屏大小/流畅用户确认通过，但取景与成片都模糊，对焦子项失败；两端428保原身份配置更新，照片已送达/图片剪贴板就绪、采集退出，用户随后要求系统相机。新photo入口使用SystemPhotoActivity/TakePicture及单文件FileProvider授权；Camera2实时camera/microphone保持。#434最终两APK/lint/设备10、系统相机取消重拍/90与0旋转/实际TLS照片和图库/临时清理（设备1宿主1）通过；core98及Camera2回归设备1宿主1同源#433。正式custom-protocol配套phone-package-434/delivery-434已保存；332输入source-434.json、artifacts-434.json和系统相机截图在.builds/system-camera-photo-20261016。OEM对焦、回传、相册和原配置仍待真机，不以模拟器代替。限定解耦和主代理复查通过，不推送。

更新入口SystemPhotoActivity.kt、PeripheralActivity.kt的photo分派、AndroidManifest的非导出provider与photo_paths.xml（只开放system-photo私有cache）；PhonePeripherals继续拥有deliver/最终文件清理，协议不变。保存request/peer/唯一文件和待处理结果供重建；返回后仅同peer且原photo仍active可发送，断连/取消/失败撤销URI并删除该次文件；拒绝共享camera正在占用时同时开系统相机。调用真实ACTION_IMAGE_CAPTURE+EXTRA_OUTPUT，不用缩略图data，保留JPEG/EXIF（Windows原生剪贴板已有方向应用）。系统应用UI/硬件对焦由厂商负责，图库是否额外保存必须实测，不承诺OEM行为。用systemPhoto=true/cancelFirst=true与LINKOS_SYSTEM_PHOTO_CANCEL_FIRST=1运行PeripheralBridgeDeviceTest+android_peripheral_host；不传systemPhoto保留直接Camera2服务回归。

## 全屏相机维护（2026-10-16）

全屏相机实现 f02228f62638c4883977a17a137519695c0d1b8a：第一阶段#428两APK/lint、8项设备测试、实际Camera2横竖屏全屏尺寸/旋转/HOME返回/拍照TLS与图库及临时清理（设备1/宿主1）通过；core98沿用同源#425，配套custom-protocol正式包已构建。428桌面页面检查因用户Esc停止，仅复用同源425页面证据。原生服务/协议/原JPEG与绑定配置不改；centerCrop仅本地取景，系统栏退出恢复。使用ios-hig-design/avoid-ai-design落实满屏画面、48dp操作与88dp快门，限定解耦及主代理复查通过。实体全屏视觉/流畅、横竖屏、快门/停止及系统栏待复验；原RD-051网络camera/麦克风矩阵仍待测。证据与摘要在.builds/camera-fullscreen-20261016（source-428.json329项、artifacts-428.json、portrait/landscape-428.png）；不推送。

源码入口CameraCaptureScreen.kt只负责展示及原快门/停止回调；PeripheralActivity按capture与camera状态切换；LocalCameraPreview与CameraPreviewOutput仅控制显示裁切和native无障碍。不可另建Camera2会话、改变照片尺寸或网络帧预算。更新后测试8项、PeripheralBridgeDeviceTest横竖屏/返回/照片链路，并做实体视觉确认。

2026-10-16手机设备优先布局：设备页分别传section=capture/folders到PeripheralActivity，同一适配器按分区呈现；通知无extra默认capture，onNewIntent回到请求分区，重建保留分区与原permissionId/sharingPeer。页面owner/SAF回调/采集和只读权限不迁移。更新时检查目录页出现新外设请求可转到确认页，两个分区停止/授权仍可达；验证与当前限制集中导航指导及Phone_Device_Layout计划。

## 2026-10-11 投屏集成后的页面生命周期

770b9f0保留下方main目录分页和Activity owner设计，加入ScreenActivity owner及活动JPEG/AVC保活。Runtime字段必须先于立即执行的StateFlow collector初始化；每次活跃条件变化取消旧500ms关闭任务，再按当前页面/ChatService/投屏active核对。全部owner/服务/投屏都结束才允许关闭，PairingController不依赖Activity。同时检查系统选择器/权限临时owner和onDestroy释放，不把页面前台当采集授权。

最终#205 core78/目录导航等仪器10、实际Camera2/TLS照片与后台关闭的切页/旋转/SAF取消/返回/Home仪器1+宿主1通过，源码/命令/失败集中见`docs/verification/Screen_Recovery_Integration_2026-10-11.md`。SharedStorageDeviceTest要求临时allow所有文件权限；PeripheralBridgeDeviceTest空根前提要求default且无SAF授权，顺序运行时必须恢复，不能误将非空合法根认作产品缺陷。RD-036–038更新本版生命周期且保留原真机矩阵，仍待用户集中验收。

## 2026-10-08 目录帧预算与内部页会话

实现 `69f887c`，第一阶段最终 #190 通过，同运行源码的 core63/前端2/Rust41及目录/导航仪器7复用#189。实际 Camera2→固定TLS→照片校验与生命周期仪器1/宿主1通过；初次桥等待超时保留在[专项证据](../../../../docs/verification/Peripheral_Session_Fixes_2026-10-08.md)。RD-036–038按唯一清单等待集中真机复测。

- `PeripheralProtocol.listingJson/listingFits`统一使用完整外层JSON的UTF-8预算4096，预留最大next字段；最多50项。PhoneFolders及SharedStorageFolders现有分页直接复用预算，不能恢复60000的entries-only估算或扩大WSS/RFCOMM帧上限。根目录由PhonePeripherals调用listingPage，roots请求也消费offset/next；Windows peripherals.ts的“加载更多”必须支持根层。Rust Hub使用相同文本上限，两端共享listings向量由generate-peripheral-vectors.py生成。
- `LinkRuntime.foregroundStarted(owner,value)`拥有页面集合；MainActivity与PeripheralActivity在onStart登记，在onStop释放，系统选择器/权限流程保留各自页面，onDestroy始终移除旧对象。无页面且无ChatService时延迟500ms关闭，页面重建/新页面进入或后台服务启动取消旧关闭任务。PairingController仍只接收活跃布尔值，不依赖Activity；不能让任一页面停止覆盖其他页面，或强制开启悬浮胶囊才能使用外设。
- 更新生命周期时同时核对MainActivity的文件选择、后台授权和PeripheralActivity的SAF/采集授权返回路径；系统选择器在Home/锁屏/OEM后台中的组合仍需第二阶段。页面是否前台不构成采集授权。
- 回归入口：PeripheralControllerTest共享帧/分页；SharedStorageDeviceTest实际65文件全量分页；PeripheralBridgeDeviceTest在真实TLS桥下覆盖后台关闭、外设页面切换、旋转、SAF取消、返回及Home断连。仪器等待带阶段/状态诊断，首次无阶段超时尚未重现，不把随后通过当作该超时根因已修复。

2026-10-07 会话所有权、慢操作/锁、合法拥塞与可选配置故障隔离更新见 [专项维护指导](feature-isolation.md)。本功能修改需核对其中对应入口、取消约束和回归；当前证据以 Feature_Isolation_2026-10-07 验证文档为准。

<!-- 以下为旧分支当时记录；当前版本与状态以上方最新记录及本轮整合证据为准。 -->
## 2026-10-01 Windows安装与系统路径修复

`windows_paths.rs`统一Shell/CF_HDROP反斜线、本地与UNC verbatim路径，保留UTF-16；媒体桥用SHParseDisplayName/SHOpenFolderAndSelectItems打开父目录并选中真实收件文件，COM/PIDL按作用域清理。图片格式及哈希后复制/失败重试边界不变。注册后的probe必须在MFShutdown/CoUninitialize之前Reset IMFActivate，否则曾实测0xc0000005。install-camera.ps1用Start-Process -Wait -PassThru读取regsvr32退出码。系统组件已安装，signed VB-CABLE可枚举，真实手机音视频仍待RD-036。

验证FIFO#116：Rust38、显式OS剪贴板1、前端2、原生/release；实际Explorer选中/文件粘贴哈希/Paint图片粘贴通过。新增ignored回归 `actual_system_photo_clipboard_and_file_location` 须独占桌面/剪贴板取号，会留下专属测试图供实际粘贴，不能默认加入并发回归。证据见 `docs/verification/Desktop_Media_Receive_2026-10-01.md`；RD-037只完成本机系统粘贴子范围，实体手机/完整目录仍待测。

## 2026-10-01 拍照等待与统一权限

用户追加授权 LinkOS 所需全部权限、默认共享所有系统允许访问的共享存储目录。`PermissionSetup.kt` 首次启动串行申请相机、麦克风、附近设备、短信和通知，再打开所有文件访问/悬浮窗系统设置；拒绝可从“开启所需权限”重试。授予权限不自动开启采集或验证码功能，拍照仍由用户按快门。

`SharedStorageFolders.kt` 提供内部存储/挂载卷根目录，默认按可信电脑开放只读能力，与原 SAF 目录并存。所有文件权限撤回或电脑共享关闭时能力立即失效；撤回后保持关闭。断连清除随机 ID；每次访问核对电脑、权限和 canonical path，拒绝越界符号链接及系统保护目录；不传原始路径，不增加手机写回。`AndroidFileAccess.selected` 的 file URI 仅由本机目录/拍照缓存生成。

`CaptureService.kt` 快门停止连续预览，完成后恢复；捕获中止和 15 秒 JPEG 超时按请求/相机代际处理，超时退出忙状态、关闭重建相机，电脑重新请求可重试。2026-10-01用户要求不尝试保存手机相册：照片只写私有临时 JPEG，禁止相册插入/发布/媒体扫描；PhonePeripherals 在传输结束、取消、断连清理缓存。单个拍照超时不终止麦克风；已有摄像头请求重建预览。模拟器成功不能证明 Huawei HAL 通过。

验证入口：PeripheralDeviceTest、实际 Camera2/TLS 的 PeripheralBridgeDeviceTest、SharedStorageDeviceTest（隔离 AVD app-op；跨电脑/撤权/能力失效/越界链接）。#103/104相机真实模拟器链路及#105目录边界通过；Android/media保留只读访问，data/obb仍拒绝。排队阶段已登记清理回调，未开始发送就取消/断连也清理缓存。专项记录见 docs/verification/Photo_Folder_Access_2026-10-01.md，物理/OEM和强制丢失JPEG超时尚未实测，源码超时检查不当作真机通过。

2026-09-29 用户授权：手机作为系统摄像头/麦克风、电脑请求手机拍照并接收图片剪贴板和文件、浏览并使用手机授权目录。用户接受已签名虚拟音频驱动；修改另存电脑。当前证据/限制见 `docs/verification/Phone_Peripherals_2026-09-29.md`，真实驱动/手机硬件由唯一真机清单跟踪。

## 电脑端摄像头翻转（2026-10-18）

2026-10-19已包含于0.2.3/code6正式双端包：版本实现0793dff、#556回归/包验证、#558发布及公网SHA通过，准确字节与未测边界见`docs/verification/Release_0.2.3_2026-10-19.md`。本轮未代理日常安装；实体镜头/会议软件/麦克风等仍按RD-064，不能以公开下载替代验收。

- 入口：Windows peripherals.ts在活动camera任务旁显示“翻转”，使用同一peripheral_request/Hub；desktop_operations.rs的POST /v1/peripherals/request接受camera_flip，entry必须是同设备、同认证会话的streaming camera ID，offset=0、audio=null。操作忙时禁用翻转，保留停止。按钮44px高、沿用现有次级操作和窄屏换行，不增说明卡片。
- 线协议不新增hello feature：camera+非空entry表示切换已确认的原camera请求；控制使用独立ID，状态op仍为camera，Windows只读结果标为camera_flip。PeripheralRequest.cameraFlip识别该语义；共享向量在peripheral-v1.json及生成器。旧手机按已有重复camera请求安全拒绝，原采集保持；新手机保留原四项hello，当前相册预览还可声明旧解析器已允许的album_backup标记，兼容旧电脑。普通camera请求必须无entry。
- Android PeripheralController验证目标已streaming，限制一个翻转、去重，停止原请求时结清子控制；翻转失败/完成不修改原camera/microphone状态、不重置原媒体序号。PhonePeripherals只分派已验证控制，不再要求采集确认，也不能凭翻转启动新采集。
- CaptureService独占Camera2选择及代际，查到相反facing才关闭原相机；没有镜头/拍照忙先失败并保留原资源。切换保持cameraRequests和AudioRecord，重建原reader/native预览，第一张新镜头网络JPEG发出才completed；12秒超时或打开失败关闭相机并允许重开，麦克风继续。closeCamera/停止/断连撤销回调及超时，迟发回调必须检查generation。前后方向复用现有sensor/display映射，无镜像或180度旋转功能。
- 回归：PeripheralControllerTest（授权/错目标/去重/序号/失败/停止/断连）、Rust peripheral_tests与desktop_operations_tests（会话/参数/复用bridge/线向量）、camera-flip.check.cjs（按钮/忙碌/完成/窄屏/停止）、实际TLS的android_camera_flip_host+CameraFlipBridgeDeviceTest（API36 Camera2后→前→后、原请求保留、旧输出释放、停止清理）。需匹配native helper位于Rust测试EXE旁。证据集中docs/verification/Camera_Flip_2026-10-18.md；实体镜头/横竖屏/会议软件画面/麦克风并用按唯一真机清单后续集中验收，不能以API36代替实体通过。

## 入口及边界

- 契约 `protocol/peripheral-v1.json`，独立生成器 `scripts/generate-peripheral-vectors.py`；控制为认证会话中的 `peripheral_*` JSON，实时媒体为 `LPAV` 二进制（36 字节头，最大 64000 字节载荷）。JPEG 预览 / PCM 48k 单声道 LE16；两端共同向量。原文件协议保持不变。
- Android core `PeripheralController.kt` 拥有请求、序号、去重、连接与只读 StateFlow；注入 `PeripheralAccess`，不依赖 Activity、Camera2、SAF。`SessionRouter` 在文件处理之前分派外设文本；绑定不会启动传感器。
- Android app `peripherals/PhonePeripherals.kt` 为控制器系统适配；`PhoneFolders.kt` 负责 SAF 权限；`CaptureService.kt` 负责 Camera2/AudioRecord、实际预览/拍照与前台服务；`PeripheralActivity.kt` 明确确认、快门、停止和目录选择。`LinkApplication` 注入展示回调，后台受 Android 限制时使用通知打开界面。
- Windows `peripheral_protocol.rs` / `peripherals.rs` 为协议和请求 Hub；`session.rs` 将已认证连接附着 Hub，媒体先于文件分派。Tauri 的 status/request/devices/open/copy_photo 命令在 `main.rs`。`windows/src/peripherals.ts` 只消费快照，不持有手机 URI、原始文件路径、设备权限。
- `media_bridge.rs` 封装子进程、队列、系统设备检测与清理。`windows/native-camera` 的原生 COM 源基于固定 Microsoft MIT 样例，只使用手机帧；无输入/输入超过 2 秒为黑屏。会话生命周期、当前用户虚拟摄像头由桥接器创建并在结束时移除。
- DLL 需管理员执行 `scripts/install-camera.ps1` 注册；外部已签名虚拟音频设备独立安装。Rust 适配器自动识别 CABLE Input / Voicemeeter 等虚拟播放端，其他端仅允许桌面高级设置显式选择；会议软件选对应录音端，不自动修改系统默认设备。
- `transfer.rs` 的 verified commit 路径和广播进度、Android `TransferController.send` 的 transfer ID 回调供请求关联；不按“最近收到的文件”猜测。Windows `native_clipboard.rs` 在工作线程准备解码、方向、CF_DIB/PNG/CF_HDROP，在仍有效请求锁内提交剪贴板，禁用历史/云复制。

## 必须保留的行为

1. 仅认证会话产生功能权限。拒绝未知操作、重复字段、跨会话请求、原始路径、非法 ID/序号、过大媒体。摄像头/麦克风只在 Wi-Fi；蓝牙可请求目录/照片/文件，不能承载实时媒体。
2. 采集必须在手机可见界面确认并满足 CAMERA/RECORD_AUDIO 权限；相机/麦克风 FGS 通知可停止。电脑拍照仅打开请求，快门由手机点击；后台无法直接起 Activity 时必须明确使用通知。断连/撤销/任一端停止关闭对应系统资源；旧 Camera2 回调不得关闭新一代会话。
3. 手动选择的共享目录是每个可信电脑独立的 SAF **读取** grant；最多32个。默认共享存储另按2026-10-01用户授权及所有文件访问权限处理，不要求逐目录SAF grant，仍仅只读命令。不把URI/原始路径暴露电脑。随机目录能力ID仅本连接有效，每次使用检查电脑、策略和平台权限；分页50、最多枚举20000、最多缓存4096。取消/断连清理缓存，撤回共享立即停止该电脑目录/下载任务并关闭默认共享，再释放SAF grant；别的电脑仍共享同一URI时保留平台grant。提供器查询不持有UI读取偏好使用的锁。
4. 文件点击按需下载到现有收件目录，校验 SHA-256 并 atomic commit 后打开电脑副本。普通共享目录无重命名/删除/写回命令。2026-10-23另行授权的相册备份清理仅走独立会话能力、摘要重验与系统授权，见[相册备份](album-backup.md)，不能用于目录任意删除。文件复用 transfer-v1 的 validName 和 100 GB 上限。可执行类文件只在 Explorer 选中，不直接执行。
5. `peripheral_delivery` 必须早于 transfer offer，携带具体 request ID + transfer ID；只有相应手机/方向的 transfer 才显式接受。哈希失败不复制图片。剪贴板失败仍保留文件并允许重新复制；取消/断连不进行后续自动剪贴板写入。目录和相册下载从 delivery 到 offer 的准备限时为两小时，留出手机流式预哈希时间。收到 offer 后按对应进度续期。
6. 媒体队列有界；帧文件私有，仅给 Windows LocalService 读取该目录。桥接器失败/停滞及时终止并通知手机；音频输出不能回退为真实扬声器。

## 更新与验证

修改顺序：契约/共享向量 → 两端 core/Hub → 独立适配器 → 快照/UI → 对应回归。新增状态要同时检查 UI、连接替换、退出和超时。保留 upstream SHA/许可证与本地 CLSID；不要注册/覆盖 Microsoft 示例 CLSID。

纯构建：`scripts/dev.ps1 android-build`、`android-test-build`；设置独立 CARGO_TARGET_DIR 后 `windows-compile` / `windows-build`；`scripts/build-media-bridge.ps1 -OutputDirectory <独立目录>`。桥接 EXE 必须和 LinkOS EXE 同目录。

先按测试队列领第一阶段票再运行：`windows-check`、`android-check`、`PeripheralDeviceTest`、实际 pinned TLS 的 `android_peripheral_host` + `PeripheralBridgeDeviceTest`。后者使用 LINKOS_BRIDGE_OUTPUT 和 LINKOS_BRIDGE_PORT=0 隔离宿主，按实际 QR endpoint 创建同端口 adb reverse，QR 经私有 app files 输入（不要打印票据）；测试实际模拟器 Camera2 拍照、校验接收文件与非法能力拒绝，剪贴板 writer 为测试回调，不证明 OS 剪贴板成功。`linkos-media-verify.exe <DLL> <临时jpg>` 不注册 COM，验证明确加载、源属性传递、真实 JPEG 字节、letterbox 与超时黑屏。手动 UI 必须实际预览，不能用编译说明视觉通过。

当前第一阶段 #97 通过并清理；同源 #95 自动回归与原生 EXE/源验证可复用，详见专项证据。Android JUnit 协程测试显式返回 Unit；等待渲染稳定后再取截图，空白截图不作视觉通过证据。Windows helper 就绪行须接受 CRLF（media_bridge 回归覆盖），测试外设通道保留接收端直到断言结束。

真机清单涵盖 Windows 11 虚拟摄像头安装/会议软件选择、signed 音频输出/回声/延迟、真实手机相机方向/占用/后台限制、照片图片/文件粘贴、多个授权目录/撤销/断连/大文件/电脑另存。源码变化重开受影响项。

目录页同时限制50项与完整JSON帧UTF-8 4096字节（含外层和转义）；超出时返回原提供器下一offset，不丢条目。根目录也分页。最多32个SAF根目录的显示标签限256 UTF-16单元并避免拆分代理对，实际授权URI不变；系统共享卷另保留原16卷上限。核心listing再次检查大小。远端仅显示FolderFailure的受控原因，平台异常和文件准备失败使用通用说明，避免把URI/系统路径带入状态。PeripheralControllerTest覆盖转义、外层预算和根层连续分页。

2026-10-16整合a17d50a：拍照JPEG仅cacheDir临时保存，deliver原清理闭包在完成/取消/断连释放，不再插入图库。保留main页面owner、4096分页和捕获代际。#353实际API36 Camera2/TLS/无图库新增/临时清理/SAF和HOME通过；Windows图片UTF16/Shell及probe修复#348编译/回归/probe0，原生真实粘贴仍待RD-036–038。版本与稳定证据见Legacy_Three_Integration_2026-10-16.md。

2026-10-16本功能电脑自动化新增入口与边界集中[本机API指导](desktop-local-api.md)及protocol/desktop-api-v1.json；复用原Hub、手机授权与生命周期，第一阶段证据Acceptance_Desktop_API_2026-10-16，真机RD-050关联项继续。

## 拍照预览CPU优化（2026-10-16，第一阶段#401通过）

最新第三轮94a6d87：#414用户确认按钮/滑动正常，仅取景不连贯；实现与历次失败见Camera_Preview_Performance_2026-10-16。新增CameraPreviewOutput拥有SurfaceTexture/Surface与显示lease，CaptureService将直接输出放原Camera2 session，photo-only repeating仅可见本地target，camera还请求原YUV并维持原网络节流/预算。Native预览设备支持时请求30fps；无可见consumer时移除本地target，不能让无人消费的队列堵后台camera；所有消费者/owner释放后才释放texture，TextureView destroyed必须return false。LocalCameraPreview处理平台已做sensor rotation之后的设备旋转/Fit，监听Display的180度变化并在detach解除；保留原布局与bitmap回退。CaptureService当前代际取消/超时/原JPEG拍照保持，显示异常通过代际检查回原失败路径。直接三surface配置不支持时回退原两reader，不当作native成功。

更新此路径须CameraPreviewOutputDeviceTest（可见lease、四方向平台映射、owner/lease幂等释放）、YUV/尺寸及扩展PeripheralBridgeDeviceTest真实Camera2/TLS（无CPU bitmap、实际present帧、采集中旋转、HOME隐藏target/保留texture/回前台恢复、快门/图库/临时清理）。仪器UiAutomation在旋转后清缓存并有界重新观察，performAction false不能当动作成功。第一阶段#418通过，core98/lint同源415/417、输出设备7、实际设备1宿主1、最终截图与正式电脑窗口已查看。实体取景连续性/30fps、camera后台网络流及麦克风并用仍待RD-051。产物phone-package-417/delivery-417明确带custom-protocol；精确摘要artifacts-418.json，不能拿旧API-only冒烟代替正式页面。

#400原Huawei APK photo-only预览的LinkOS-camera线程持续约99-103%单核，主线程约4-10%；用户确认整机界面卡。CaptureService将YUV逐像素DirectByteBuffer访问替换为YuvPlanes适配器按行bulk get，保留row/pixel stride与buffer position/limit，NV21次序V/U不变；photo-only跳过无需发送的第二次JPEG编码，camera仍保留原payload预算和序号。旋转后只回收不再使用的中间decoded，仍被UI使用的位图不回收；代际失效时不发布新位图/网络帧。JPEG照片尺寸/质量/原始bytes、权限/请求确认/15秒超时和目录协议保持。第一阶段需YuvPlanesDeviceTest直接/只读/padded/interleaved/truncated向量、Camera2实际照片/原camera链路及core/lint；真机在相同photo-only条件重新采样并由用户确认整机流畅。基线证据位于main-dual-deploy-20261016/camera-threads-400等，不以累计gfxinfo或模拟器性能代替实体结论。

第二轮维护：#404实体CPU降至20–31%单核但用户仍卡，RD-051未通过；#405方法采样显示旋转/JPEG编码解码占相机线程约75%。LocalCameraPreview.kt仅消费原bitmap与rotation，方向变换放Canvas draw阶段；PeripheralActivity元数据map剔除bitmap/rotation并distinctUntilChanged，像素只触发预览draw。保持原Image intrinsic物理像素高度、360dp上限和Fit方向比例，避免快门被挤出首屏。CaptureService仅在实际camera流存在时生成原朝向网络JPEG，网络专用rotated在编码后回收，已发布decoded不得回收。验证PreviewDimensionsDeviceTest四方向/边界、YUV、真实Camera2/TLS照片及旋转停止和截图对照；实体CPU/界面帧和用户体验另验，不能以架构/采样代替修复通过。

2026-10-17 长时复测完成：c179e49摄像头POSIX帧替换修复，#465 Rust120项/系统相机120秒通过；#467 Huawei原434手机双采集熄屏1800秒、实际视频48814非黑样本及CABLE消费通过，mic90667包淘汰27。10秒样本无削波，用户试听“清楚连续，无明显杂音”。采集/消费者/helper/临时目录清理，身份/信任/设置保持，当时普通PID31604留用。USB充电/无安全锁，不代表深度Doze；详见docs/verification/Media_Lock_Audio_2026-10-17.md与RD-051。当时main fe16623有workbook未提交，现已按上节完成本地合入，不推送。

摄像头翻转第一阶段2026-10-19：同步main 0.2.2后#534桌面回归、#541 core109/双APK/lint及实际API36后前后和原Camera2照片/TLS/生命周期通过，实体待RD-064。按每个镜头的CONTROL_AF_AVAILABLE_MODES选择连续对焦、AUTO或OFF，支持固定焦点前置；切换先发布原camera starting，避免普通4秒无帧超时先于12秒切换超时触发。电脑stop/远端终态/输入或桥失败结清子翻转，迟到完成不恢复；failCamera清除所选镜头便于默认后置重试，麦克风继续时刷新通知。仪器finally等待自己目标实际解绑。准确失败、更正与摘要见Camera_Flip_2026-10-18记录；原始临时产物按用户新规则清理，不再作为长期可用证据。

AVD数据边界：不得将同一个官方LinkOS_API36配自定义-datadir/-data与-wipe-data当作安全隔离；#541实际清除了原userdata，错误保全备注已在#547更正。用户确认只有测试数据后#547在默认路径重建，API36/0.2.2 code5启动通过；旧数据未恢复。需要新数据的测试使用独立AVD定义，重置官方数据需相应授权。所有ADB指定序列号，不碰真实手机或借用运行实例。

最终合并edb6dd8含main aa7cb2d通知中心，#550前端25/API3/Rust5+126/TS/Vite与摄像头组件7项通过；Android171输入与#541相同复用实际Camera2。API脚本同时保留通知中心路径和camera_flip参数说明。后续实体仍按RD-064。

#553固定候选81ccd68已快进main并实际核对348输入/两契约。任务缓存/原始产物已删除，管理worktree已归档；保留官方新建AVD数据及共享工具，后续按源码重建。简短SHA/失败更正/清理字节集中验证文档，RD-064保持待用户集中真机测试。

### 单端音频接收选择与页面恢复（2026-10-19）

电脑存在多个虚拟接收端时，`peripheral_audio_choices`只响应本会话保留的手机麦克风start；手机页面展示最多8个短名称选项，点击选项以新ID发起带uint32 audio的start。仅接受当前pending麦克风的有界列表，断连清空；电脑重新核对虚拟接收列表，桥启动成功后才记本会话偏好。桌面后续未指定audio也可沿用该偏好。普通扬声器不入列表，不修改系统默认。系统适配仍仅由Windows Hub/media_bridge负责，核心只持有不可变选项；拒绝/取消/迟到回包不得采集。

PeripheralActivity的自动启动在onPostResume后投递到窗口队列，避免RESUMED之前消费startId而跳过系统相机/采集。测试覆盖选择前零桥启动、无效输出拒绝、启动失败不记偏好、pending关联/断连清空及真实TLS手机系统照片、双向麦克风、电脑直拍。第一阶段#589发现相机未自动打开与多个虚拟端需手机选择；修复后证据另见本轮验证报告，不能沿用失败票。

对焦兼容：API36的NOT_FOCUSED_LOCKED表示一次对焦已结束，按Android Camera2Basic官方快门流程接受该终态；不把ACTIVE/PASSIVE_SCAN当完成。来源 https://android.googlesource.com/platform/developers/samples/android/+/refs/heads/main/media/Camera2Basic/kotlinApp/Application/src/main/java/com/example/android/camera2basic/Camera2BasicFragment.kt 。五秒仍未结束/测光未稳则失败；JPEG分辨率/质量与原传输保持，真实清晰度需真机。#595接收目录准备错误已补wrapper；12项组件实际11通过，firstScreen因先授CAMERA违背其前置失败，队列note中12pass为记载错误，以本条及下一轮结果为准。

### 设备首页快捷操作

QuickDeviceControls 连接现有控制器。摄像头和麦克风在首页申请相应运行时权限，绑定当时的电脑。电脑接受与本次 startLocal 匹配的请求后，PhonePeripherals 直接启动 CaptureService，卡片以实际媒体流回执变蓝。摄像头卡片只有点按，麦克风保留长按选择输入；停止只针对该请求。电脑主动请求继续走 PeripheralActivity 接收流程。长按麦克风可选 AudioManager 枚举的输入，AudioRecord 初始化时应用选择，设备消失报错。共享文件夹按当前可信电脑的授权和真实存储权限显示开启；长按可进选择目录。AudioShareConsentActivity 的手动授权请求按进入时的可信电脑核对，手机声音沿用系统共享确认。ReverseDesktopActivity 首次获得焦点时发起传统模式，失焦释放。维护设备首页验证用 PhoneLayoutDeviceTest 和 FolderSharingLayoutDeviceTest。

MainActivity 由实际采集状态驱动 CaptureOperationBanner。启停时按顶部对齐展开或收拢高度，同时渐显渐隐；ReceiveFileOpenDeviceTest 验证内容在两个方向经过多个中间位置。

共享文件夹长按菜单由 QuickDeviceControls 绘制，仅含“共享所有文件夹”和“共享指定文件夹”。FolderSelectionActivity 给同一可信电脑编辑只读 SAF 目录列表，首次直接进入系统目录选择器，有现存目录时可增删；保存才更新范围，返回保留旧选择。PhoneFolders 分开存储范围与暂停状态；曾授权的显式目录保留兼容，开启指定模式不会请求所有文件权限。PhonePeripherals 在范围变更时撤销旧的目录/相册请求和句柄，界面不处理文件协议。FolderQuickModeDeviceTest 复验真实 DocumentsUI、取消、隔离保存和暂停/恢复。
