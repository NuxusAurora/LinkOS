# 游戏与空岛枪战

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
