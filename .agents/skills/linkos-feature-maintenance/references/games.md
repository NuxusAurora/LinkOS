# 游戏与空岛枪战

## 黑色子弹与抖动跳跃（1.6）

用户追加黑色子弹、手机抖动起跳及二段跳，沿用1.5玩法和原手机输入。双端候选1.6.0/code7；主程序0.2.29/code32、host_api=1与协议字段保持。`screen.mjs`仅子弹圆点/轨迹改黑，火箭/手雷保持原色。`SkyShakeMotion`独占重力过滤、时间合法性、阈值/冷却/回落再触发；`SkyShakeInput`独占前台加速度订阅与旧回调隔离；Embedded组合→`SkyControls.shake()`→原jump计数→引擎两跳上限，独立于gyroEnabled。无加速度传感器时保留原A键/摇杆跳跃。设置展开/失焦/后台/连接失败停止并清历史，不新增持久化设置。

更新时同时核对纯检测器JVM五项（两次独立动作、抑制连续/弱动作、重置/坏时间和实例隔离）、模块仪器原jump兼容、引擎二跳/落地恢复，及签名正式宿主`SkyGyroHostTest#native_shake_jumps_twice_with_aim_disabled_and_focus_releases`。原生测试必须用`scripts/check-sky-shake.py --serial emulator-5580 --ticket ... --owner ... --output ...`驱动实际SensorManager注入，不直接运行等待注入用例。`check-sky-sound.mjs --arena yes --black yes`在真实EXE页面匹配子弹圆点和轨迹，排除彩色准星后核黑色。实现ad412d9、#1263第一阶段与限定解耦通过（#1259未变Node47/Cargo），JVM15/模块7/实际宿主原生抖动及原瞄准回归通过；实体阈值/手感仍RD-110待集中，发布与实际安装按Arena_Shooter_Replacement_2026-10-27当前记录。

## 横版枪战原创替换（1.5）

用户选择原创实现，替换现有玩法但沿用模块ID/房间/手机控制。双端1.5.0/code6，实现`c1735d7`，#1253第一阶段组合通过；准确范围、失败更正与摘要集中`docs/verification/Arena_Shooter_Replacement_2026-10-27.md`，实体RD-110待集中，未发布。21枪型配置/10布局均是原创近似，不含原作战役、占点、皮肤编辑或逐项还原。

`engine.mjs`持有5命/1秒重生、主副射击、穿台、击退、武器箱与胜负；`weapons.mjs`冻结枪型配置，`maps.mjs`冻结布局，`setMap`只允许大厅；地图副本、拾取与玩家状态按Arena隔离。`lobby`主动中止并清弹丸/特效/声音/连续输入。`forest-scene.mjs`与`fighter.mjs`只读绘制，Rust静态allowlist显式内嵌这些模块。旧道具兼容字段/分支暂留，但当前地图只生成弹药和武器箱。

手机`SkyControls`左杆下推+0.55产生drop计数，回+0.30/释放重置；`EmbeddedSkyIsland`仅在当前回执`dropSupported=true`后发送，停止/失败/新加入清协商。B/音量下沿用use触发副射击，音量上主射击、Y换弹、上推/A跳跃；体感/瞄准/调零保持。回执可选`lives/weapon/weaponLabel`用于显示，手机不复制枪型表。主程序Kotlin/Rust桥继续有界不透明转发，协议说明见`protocol/game-v1.json`。

更新时一起核查配置→引擎→回执→手机显示，以及返回大厅、死亡/重生、断连/后台和旧字段组合。先FIFO执行Node engine/aim/solo/sound/drop/maps/weapons、游戏Cargo测试/release、Android skyIsland JVM/APK/仪器/lint；`check-sky-sound.mjs --arena yes`以真实EXE页面检查十图四人机/音效/800与1280布局。`check-game-room-session.mjs --port`要求图片加载且QR位于1280×900视口，实际API36签名宿主`GameRoomDeviceTest`检查TLS/drop协商/回执与后台释放；体感原生用`check-sky-gyro.py`注入驱动，不能直接运行等待注入的用例。复跑配方及未测项见上述验证记录。

## 输入与音效（1.4，2026-10-27）

本轮独立载荷1.4.0/Android code5，主程序/手柄及网络输入字段不变。第一阶段#1236组合通过，实体RD-109待集中；准确失败/有效子范围/未测项集中 `docs/verification/Sky_Controls_Sound_2026-10-27.md`；以下描述源码行为，不代替验收。

- `SkyAimPoint` 默认/调零为(0,0)，对应人物身体发射原点；仍保留重合不消耗子弹/投掷物的引擎约束，移动右摇杆或启用体感后再发射。`SkyControls` 音量加持续开火，音量减每次按下增加use，长按重复不新增；两键独立，失焦/停用释放按住状态。左摇杆标准化y≤-.55触发jump，y≥-.30或释放/取消重新武装，持续上推只一次；不改变横移和原A/B/Y触屏备用入口。
- `EmbeddedSkyIsland` 顶部直接显示体感开关；`SkyAimSettings` aim.json v2保存严格Boolean gyro和整数灵敏度，读取v1时保持灵敏度且默认开，保存自动迁移；失败保持旧值并短提示。`SkyAimPanel`仅管理灵敏度/收起，不拥有开关副本。开关关闭立即停止SensorManager，后台/失焦/设置展开仍按原生命周期停止，触控瞄准保持可用。顶部状态单独一行，操作横向容器可滚动，48dp目标与原暗色保持；SkyControls圆中心和标签按可用画布限制，窄屏大字不裁切。
- `Arena.sound/drainSounds` 只输出本地有界64项{kind,x}事件，成功射击/跳跃/换弹/拾取/治疗/装备/实际伤害/爆炸/回合转换才发声；没有系统音频依赖。`sound.mjs`加载14份网上下载的CC0原始素材（来源/许可/SHA集中`modules/games/sky-island/audio/SOURCES.md`），GameSound注入AudioContext工厂与fetch，缓存固定14种，最多24音源，位置声像与压缩限幅。`screen.mjs`每帧排空一次，可信用户操作解锁音频，音效按钮可静音，网络失败/后台停止当前声音，隐藏时丢弃旧事件，pagehide关闭上下文；设备音频不可用不影响房间/玩法。音效在电脑公共画面播放，不更改手机系统音量或采集声音。
- 静态路由allowlist仅新增 `/sound.mjs`及14条固定`/audio/<原文件名>`；主桥保持不透明输入，宿主不解析玩法或声音。不引入第三方运行库；素材原样嵌入EXE，无运行时外网依赖。首次手势立即resume，再并行加载/解码，开局等加载终态（失败仍可玩）；单文件≤1MiB/时长≤5秒/超时10秒，close取消请求且迟到解码不回填。声音API按[Web Audio规范](https://www.w3.org/TR/webaudio/)的用户激活、resume/suspend/close约束处理。
- 回归：Node engine/aim/solo/sound四组，模块JVM、SkyInputDeviceTest/SkyAimSettingsDeviceTest、签名实际宿主SkyGyroHostTest与scripts/check-sky-gyro.py；`scripts/check-sky-sound.mjs --ticket ... --owner ... --output <独立目录> --exe <本轮EXE>`校验实际EXE路由/真实用户点击/真实AudioBufferSource、14种OfflineAudioContext PCM及1280/800布局。先FIFO，明确emulator-5580，运行中冻结源码。真实手机按键/OEM、手感、多玩家及实际扬声器/耳机听感归唯一真机清单。

## 手动更新与单人（1.3）

计划docs/plans/Game_Update_Solo.md，实现233d1b8、发布3c5347e；#1223/#1225/#1226通过，#1222/#1224仅复用有效子范围。#1227固定94c4b8b合入，#1228主包0.2.29/code32及双端游戏1.3/code4与对应公告已发布，公网六完整SHA与实际EXE1.2→1.3更新通过。准确状态集中docs/verification/Game_Update_Solo_2026-10-26.md，下方1.2为前次基线，实体RD108仍待集中。

Windows games.ts和Android GamesActivity安装后显示更新/版本，沿用原生48dp与现有紧凑行、短状态/忙时禁用；实际读取ios-hig-design/widgetkit/activitykit/avoid-ai-design，适用的布局/尺寸/状态原则落地，无Apple API。#1222浏览器1000/360和#1223 API36字体1.3实际预览通过，实体视觉仍待测。

Windows game_packages拥有Offer、数字三段版本比较、固定HTTPS验签、版本目录`versions/<signed sha>/linkos-sky-island.exe`与签名active.json原子提交点。legacy manifest.json/manifest.sig/根EXE仅active不存在时兼容；坏active不得退回未验证路径。新载荷校验/同步写后调用原trust::atomic_write，提交前失败旧包保持；提交后只清已知旧文件，未知内容不删。运行中更新请求在联网前拒绝，UI禁用并保留停止按钮。Hub快照新增version，不持锁跨网络。固定action增加update，无任意路径/源；同版不取payload，降级/同版换包拒绝，取消Busy析构恢复终态。

Android EmbeddedModulePackage为SKY_ISLAND提供prepareUpdate/activateUpdate，准备保存generation/旧记录摘要，激活重核并验签/载荷。新code APK单独保存，AtomicFile installed.json为提交点，失败删新APK，提交后删旧APK；aim.json不动。GamesActivity组合层先准备，再停止自身控制器/房间租约，最后激活；包管理不依赖Activity/玩法，不动gamepad代次。卸载或其他激活使迟到token失效；原gamepad接口保持。

Arena.canStart允许一名新鲜有效输入玩家；两名以上仍至少两队。每回合solo仅start设定，lobby清除，存活不判胜，死亡/离开结束，screen查询同一canStart，无主程序规则分叉。游戏双端1.3.0/Android code4，二维点瞄准/颜色与输入保持。

复跑：Node engine/aim/solo三文件29项；主Cargo games/game_packages，真实旧1.2/新1.3签名fixture显式LINKOS_GAME_UPDATE_OLD/NEW执行ignored signed_update测试；Windows games.check.cjs用独立Vite fixture，生产目录无模拟设备。Android GameUpdateDeviceTest五项以-PgameTestAssets注入test-assets/sky-island-old及sky-island与原gamepad，真实签名APK旧→新/DEX、设置/回滚/迟到取消和实际官方同版HTTPS。写失败需非空installed.json.new目录，空目录可能被AtomicFile读清理；Compose用递归accessibility树查文本。源码/命令/票号/失败更正/解耦与实体RD108集中本轮记录；发布按原主包和组件成对公告流程。

联网同版子项的初始fixture需等于当时正式latest（#1222–1225为1.2）；发布后复跑该子项先换成当前正式签名fixture并同步版本断言，不将历史1.2同版结果冒充当前1.3。历史1.2→1.3替换/回滚fixture子项仍按旧新两份签名载荷验证。

当前空岛双平台1.2.0/Android code3已由#1220一次正式发布；#1217第一阶段、#1218实际房间新输入回执、#1219固定b0b1f74合入及公网原清单/签名/完整载荷/同版双平台公告通过。用户更新现有组件需在两端游戏页卸载旧游戏/控制器后重新下载；主程序保持0.2.28。准确SHA/更正/清理见Sky_Island_Gyro_2026-10-26，实体RD105–107待集中。下方1.0/1.1证据为对应开发/发布轮历史。

2026-10-26用户授权；最终合并树第一阶段#1186通过，含main9723658/手柄1.3；未发布。设计/解耦约定：`docs/plans/Sky_Island.md`。同一Windows电脑公共画面、2–4手机输入，不使用虚拟手柄驱动。

## 入口和归属

- 手机目录/宿主：`games/GamesActivity.kt`、`EmbeddedGameActivity.kt`、`GameBridgeService.kt`。`modules/EmbeddedModulePackage.kt`通过固定`SignedFeatureSpec.SKY_ISLAND`复用有界验签/内存DEX；私有noBackup`modules/sky-island`。与gamepad各有锁、下载代际和状态，不互相取消。主APK不引用`:skyIsland`。
- 独立`android/skyIsland`：`EmbeddedSkyIsland`拥有前台/焦点租约、Binder回执及陀螺仪，`SkyControls`拥有指针/按键/边沿，`GameLink`仅固定同UID宿主ABI。无网络/文件/无障碍权限、无launcher。无陀螺仪仍可触控瞄准。
- `core/GameTunnel.kt`经原可信TLS传递不透明game-v1信封，独立于ModuleTunnel；PairingClient/SecureConnection协商`X-LinkOS-Games:1`，旧端无能力不发送，蓝牙/Android-peer不参与。LinkApplication只组合SessionExtension。
- 电脑目录`src/games.ts`，宿主`games.rs`、包管理`game_packages.rs`。共享`signed_payload.rs`仅公钥验签与有界HTTPS操作；原gamepad契约不变。SessionService按认证会话路由，最多4个独立控制ID，与手柄running无共享。
- 本机API GET`/v1/games/sky-island` / POST同路径`/action`，仅install/uninstall/open/stop，复用原loopback/DPAPI令牌与实例隔离。通用`scripts/desktop-api.py`调用，不增加任意源/路径/参数。
- 独立`modules/games/sky-island`Rust进程拥有管道和loopback固定页面服务；ready输出端口/随机能力，宿主打开`game-sky-island`原生窗口，无Tauri远程能力。HTTP拒绝错误Host/Origin/令牌/超限/重复头，不提供通用文件服务。EOF退出，宿主退出/卸载停止自有进程/窗口。
- `engine.mjs`拥有固定步长领域状态/可注入随机源，`screen.mjs`拥有绘制和本地桥，地图/规则随游戏包更新，主程序不包含引擎/地图/传感器/驱动。

## 更新约束

规则集中计划和`protocol/game-v1.json`：100HP；20发+2备用匣；Y丢余弹、1s换弹；步枪5/s；机枪10/s、30s无限；脱战10s后从第11s开始每秒+10；单道具槽/自动拾取/弹药刷新/双跳。原创多层地图、队友免伤、爆炸自伤、回合淘汰。数值改动只在游戏引擎/测试，不改主程序分派。

输入严格序号/范围/非递减边沿计数，手机至多一个未回执包、500ms超时结束；游戏500ms输入过期归零。失焦/后台/解绑释放输入/传感器/自身租约；重连不自动加入。下载损坏/错误签名/错误源不激活；取消/卸载只作用自身目录和代际。签名动态载荷与主程序同UID，职责隔离不是安全沙箱。

## 验证与分发

先FIFO、worktree隔离输出：Node `--test modules/games/sky-island/engine.test.mjs`；游戏Cargo及主Cargo games/game_packages/原module_packages/session回归、前端build；Android core:test、skyIsland/app双APK及lint，原gamepad宿主回归。

`scripts/package-sky-island.ps1`核主APK同签/固定版本源/长度SHA并用原Minisign签名，仅本地打包不上传。正式源`https://nuxusaurora.cn/updates/linkos/games/sky-island/{android-embedded,windows-x86_64}/latest.json`与`.sig`。未发布时不得声称线上可下载，主包不得捆绑游戏。手机固定入口`dev.linkos.skyisland.EmbeddedSkyIsland(Activity)`，ABI create/resume/pause/focus(boolean)/close。

仪器fixture独立test-assets/sky-island/{payload.apk,latest.json,latest.json.sig}，`-PgameTestAssets=<root>`仅注入测试APK。API36执行SkyInputDeviceTest、EmbeddedGameDeviceTest：多指/按键/代际独立、签名来源/实际DEX/同任务/后台清理。物理陀螺仪/OEM音量、2–4真实手机/延迟手感列唯一真机清单。证据集中`docs/verification/Sky_Island_2026-10-26.md`。

技术依据：[Android传感器坐标/角速度](https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview)、[Tauri能力范围](https://tauri.app/reference/acl/capability/)。

最终大厅选队直接循环1–4，避免AlertDialog触发焦点保护退房；比赛中禁用。GameSessionDeviceTest实际TLS断言队伍2/原控制ID/继续ACK。最终控制器774213f3；先前001e4d14为历史候选，不混用。#1185手柄默认宿主8/设置1及正确SensorManager注入1通过，准确失败更正见集中记录。

## 游戏房间与人机（2026-10-26）
用户追加专用房间码，不是设备绑定码。独立游戏`src/room.rs`临时TLS/随机能力、局域网监听、二维码和撤销；`bots.mjs`只产出与手机一致的输入，引擎统一处理武器/碰撞，明确人机标记/共享4席，等候页可改队移除。房间关闭/换码终止旧连接；无信任/文件/剪贴板/通知依赖。主Windows目录操作改为创建房间，主EXE不新增网络/规则。
手机`core/GameRoom.kt`严格`linkos-game://join`解析、`GameRoomClient.kt`临时证书固定TLS/有界队列；只内存目标，非SecureConnection/SessionExtension，不接PairingController。GamesActivity游戏扫码独立结果入口，GameBridgeService只按当前游戏目标路由，下载控制器ABI保持，扫码可自动加入，背景/失焦退出。两游戏载荷1.1.0，Android code2；主APK仍不捆绑规则/传感器。
协议`game-room-v1.json`，计划`docs/plans/Sky_Island_Room.md`。验证入口：原Node引擎测试、独立Cargo测试、check-game-room-transport.py、core GameRoomTest、API36 GameRoomDeviceTest及check-game-room-session.mjs（实际WebView房间QR、错误pin拒绝、不改信任、独立输入ACK、背景清理）。本轮#1193第一阶段自动/模拟器范围通过；精确裁剪图用PURE_BARCODE，实际相机/多手机/OEM/原生房间按钮仍待实体。准确证据与失败更正集中docs/verification/Sky_Island_Room_2026-10-26.md。

游戏专用guest的GameBridgeService不登记核心foregroundOwners，避免游戏租约启动或保活其他业务自动连接；原可信游戏路径仍保留原owner生命周期。GameRoomDeviceTest断言guest时无核心GameBridgeService owner。

## 首次正式分发维护（0.2.28）

入口 `scripts/server/publish-sky-island.py` 与 `scripts/server/linkos-updates.conf` 的固定 games/sky-island 路由。客户端固定域/host_api=1/同主APK签名和私有加载契约不变，主程序不捆绑游戏。两平台1.1.0、Android code2；准确阶段与摘要集中 Release_0.2.28_2026-10-26。

更新步骤：FIFO固定源码后运行原 package-sky-island.ps1，核对两端载荷与实际fixture/原公钥签名；独立上传根必须为 `/home/ubuntu/linkos-sky-island-release-<标识>`。加入原发布脚本、publication.json（且仅 app_version/source_commit/first_stage_ticket）和全文件 package-sha256.json。根文件/平台/大小/URL/SHA集合严格校验；先通过原主发布器更新匹配 app_version 及路由，再执行一次专用发布器。复用 aurora-release.lock，已存在版本目录拒绝，失败恢复自己 latest、保留不可变已写目录；失败停止，不自动重放/覆盖。手柄的 modules/gamepad 与游戏的 games/sky-island 各自拥有清单，不互相替代。

验证：`py -3 -X utf8 -B scripts/tests/sky-island-publication.test.py` 7项覆盖固定双平台、签名缺失、篡改、未知文件/外域和公告无损追加；实际发布前另核原公钥与三个组件manifest/payload。发布后读回原JSON/原始签名、完整载荷SHA、官网对应版本公告及Nginx语法/路由。第一阶段#1197中游戏签名宿主3通过，真实扫码/多人/原生大厅仍RD-105–107；不能把发布当成这些项通过。

0.2.28配套游戏1.1.0已由#1201首次正式发布，两平台清单/原签名/完整载荷与客户端实际HTTPS下载卸载通过；原生房间操作/实体多人仍RD-105–107。用户随后反馈旋转瞄准几乎不变，另以sky-gyro-calibration修复，不能把本次发布校验扩展为该行为通过。

## 二维点瞄准与同色准星（1.2）

用户最终排除拧转，按docs/plans/Sky_Island_Gyro.md。Android SkyGyroMotion将显示旋转0–3下的X/Y映射到二维增量，Z忽略，100=每弧度一单位；SkyGyroInput拥有SensorManager注册/代次/取消，不依赖UI。SkyAimPoint拥有[-1,1]目标与触控合成；调零(.35,0)并重置积分时钟。SkyAimSettings私有AtomicFile/严格字段类型/25–400/1024字节，坏值100。SkyAimPanel原生整数滑条/250ms合并保存；无新窗口；展开停止采样，关闭按真实ready/焦点恢复。后台/失焦终止租约，旧回调不复活，触控降级保留。

game-v1输入扩展为严格成对可选aimX/Y；主Kotlin/Rust桥仍转发不透明payload。半场800x450相对人物坐标，Windows aim.mjs统一目标钳制、连线、枪和发射角。点与人物重合不扣子弹/投掷道具；新点模式步枪/火箭沿线，旧角度模式保持散布。人机仍旧角度；所有P1–P4按槽位红蓝绿黄，线点同色标P编号，队伍看数字。新模块必须配1.2电脑游戏；旧角度控制器仍被新引擎接受。维护静态allowlist新增/aim.mjs，不能把规则移入主程序。

测试：Node engine.test.mjs+aim.test.mjs共25；JVM SkyGyroMotionTest10读取protocol共享向量；模块SkyInputDeviceTest3+SkyAimSettingsDeviceTest1。精确已发布0.2.28宿主可用scripts/fixtures/sky-gyro-host独立测试APK：指定-PtestOutput与-PfixtureAssets，依赖必须匹配生产已解析图，避免打入旧Lifecycle；源码runner测试已包含生产签名安装/界面/实际原生传感器。scripts/check-sky-gyro.py要求当前worktree active票与显式AVD，注入yaw/pitch/roll并恢复；不当成实体或联网测试。最终第一阶段#1217与复用范围/失败更正见Sky_Island_Gyro_2026-10-26，实体仍RD105–107。

仅游戏组件两端升1.2/code3，主程序/手柄不升级。发布器现支持成对同版组件公告：release-notes.md来自docs/game-releases/sky-island/1.2.0.md，release-notes.json仅version/platform=all/date/notes_sha256/page_base_sha256；两清单版本必须相同，旧公告字节必须保持；主发布版本仍须匹配publication.json app_version。原子更新两latest/官网对应双平台公告并校验，失败恢复自有latest与页面，不覆盖不可变版本。发布前验证原签名与全部文件集合，发布后读回JSON/签名/完整载荷和公告，12项发布器回归是离线检查，不能代替线上结果。

安卓游戏目录入口为「设置 → 可选组件 → 游戏」，由 OptionalModuleActivity 打开 GamesActivity；游戏的下载、房间及已有安装状态仍由原模块管理。首页和设置一级列表不再列出游戏。
