# 横版枪战原创替换 · 2026-10-27

## 版本与范围

- 基线`21a80b08d0f3c97502b9fce91a38a85d44fce47d`，实现`c1735d7f6656c62a4025b20cfaae6f0c4d9e75e4`，分支`codex/arena-shooter-replacement`。双端游戏1.5.0，Android code6；主程序0.2.29/code32与模块/包ID保持。
- 用户选择原创实现：21枪型配置、10原创布局、森林/圆头角色、武器箱和主副射击、二段跳/穿台、击退、5命重生、自由/分队对抗、人机和中止回大厅。非原作源码/素材移植；没有战役、占点、皮肤编辑或原作逐项还原。重生1秒等数值为本版本设计。

## 第一阶段证据

#1253最终组合通过；#1251/#1252整体曾失败，仅复用下列明确且未变的有效子范围：

- Node47项：engine/aim/solo/sound/drop/maps/weapons，含严格输入、旧字段兼容、计数单调、二段跳/穿台落地、多命/终局、击退、地图实例隔离/连通性、21配置射击及冷却、武器箱和声音生命周期。
- 独立Cargo target：`cargo test --offline --locked --manifest-path modules/games/sky-island/Cargo.toml` 1/1；release成功。
- `:skyIsland:testDebugUnitTest :skyIsland:assembleDebug :skyIsland:assembleDebugAndroidTest :skyIsland:lintDebug`通过；JVM10/10，仅已有scaledDensity弃用提示。API36官方LinkOS_API36/emulator-5580模块仪器6/6通过，含下推阈值/重置、默认不发drop、显式支持才发及原音量键/体感/取消行为。
- #1252实际候选EXE + Edge headless：`node scripts/check-sky-sound.mjs --ticket ... --owner ... --output ... --exe ... --arena yes`。真实按钮加入四个人机，十图逐一开局/返回大厅、21配置加载；1280/800无横向溢出与JS异常。最终森林/暮色、四玩家状态与角色截图已检查。真实AudioBufferSource播放、静音停止、14份原CC0音效OfflineAudioContext输出非零PCM；未算作实体听感通过。
- 正式官网宿主0.2.29/code32 APK完整SHA`c577b3ac90e03909bc531d90aec986ef1cd104062d17eebf2dd9bcb84b78e3f2`。原打包签名器核对同签、包名/版本/无launcher及Minisign清单。`SkyGyroHostTest`实际内存加载新签名组件，布局/设置/调零通过；`scripts/check-sky-gyro.py`驱动原生SensorManager四方向yaw/pitch、忽略twist和失焦释放通过。
- #1253实际EXE临时TLS房间、Edge页面QR→API36正式宿主`GameRoomDeviceTest`通过。错误pin拒绝，不新增绑定/信任；回执5命、枪型/标签、dropSupported正确；新控制器下推计数与连续输入回执通过；后台关闭租约、无核心前台服务owner。测试使用动态CDP端口；`check-game-room-session.mjs --port`可指定。

被测25个源码/测试/契约文件原始字节摘要`62190bb141fa493eeef1c5ac68e3caa49f87a702228dc8c111d92ef565e2d13f`（排序相对路径+分隔符+内容）；之后仅`protocol.status`说明更新并静态JSON解析，行为/向量未改。EXE SHA256 `9909d88b0714d8eafdb1d49a8042f6854b57cfa2c189b37124193be1d6dbcfd6`；控制器APK SHA256 `d8d0499ce1d41f563bb0b752152ee154ea8b7c5b3a774288e80d2ed3a320cb78`。

## 复跑配方

先从被测worktree取全局FIFO。工具复用`D:/tool/LinkOS/.tools`内Cargo/Rustup、JDK21和gradle-home；`CARGO_TARGET_DIR`用新任务目录，Android用临时init脚本在`gradle.beforeProject`设置各项目`layout.buildDirectory`，不覆盖共享APK。正式AVD启动后等待`sys.boot_completed=1`，全部ADB显式`-s emulator-5580`。

1. Node运行上述七组`*.test.mjs`；Cargo执行测试/release；Gradle执行上述skyIsland四任务。相同候选的通过结果无需无故重复。
2. `scripts/package-sky-island.ps1 -ApkPath <模块APK> -ReferenceApkPath <核对SHA及同签的宿主APK> -ExePath <本轮EXE> -OutputDirectory <全新目录>`生成签名夹具，不上传。将android-embedded载荷改名为`<assets>/sky-island/payload.apk`，同目录放`latest.json/.sig`。
3. Android `:app:assembleDebugAndroidTest -PgameTestAssets=<assets>`；独立`-p scripts/fixtures/sky-gyro-host -PtestOutput=<独立输出> -PfixtureAssets=<assets> assembleDebug`。只在AVD安装本轮测试APK和已核对的宿主；正式宿主包名/版本/签名不因测试更改。
4. `check-sky-sound.mjs --arena yes`自启独立EXE与Edge profile；房间联调另启动同源EXE（`--stdio-game-v1`保持stdin），取ready端口/key后打开其真实页面，用独立Edge profile和动态CDP端口调用`check-game-room-session.mjs --port <CDP端口> --ticket ... --owner ... --output ...`。不输出或持久分享临时房间key。
5. `SkyGyroHostTest#inline_percentage_zero_persistence_and_layout_use_actual_host`是普通仪器用例；原生体感必须由`check-sky-gyro.py --serial emulator-5580 --ticket ... --owner ... --output <新日志>`启动并注入。独立模块仪器运行`dev.linkos.skyisland.test/androidx.test.runner.AndroidJUnitRunner`。
6. 确认自己启动的EXE/Edge/仪器、reverse及AVD结束，再释放票；实际手机、普通桌面实例和共享工具不处理。原始输出按任务清理规则删除，只保留新的文字摘要。

## 失败更正

- #1251树冠椭圆共用描边路径产生内部连线，视觉失败；改成单一轮廓，#1252实际截图确认修复。
- #1252二维码裁剪实际截到页头，ZXing ChecksumException发生于连接前，未计联机通过。测试页固定1280×900、等待图片加载/滚入视口、拒绝越界裁剪并禁用截图扩展，#1253真实扫码链路通过。
- #1252误直接运行需传感器注入驱动的原生体感用例，未注入导致yaw断言失败；改用原`check-sky-gyro.py`同票驱动后通过，没有为此修改生产代码。宿主设置布局用例独立通过。

## 解耦复查

通过，范围仅本轮与直接调用链：引擎持有规则/状态，冻结配置不反向依赖UI，画面及声音可替换；手机从回执取枪型标签，主程序保持不透明有界转发。输入协商随控制生命周期重置，回大厅清除局内资源；两个Arena状态隔离及实际后台释放均有证据。旧道具/回执兼容分支暂留，当前地图不生成旧道具，不表示全仓库零耦合。

## 第二阶段与清理

实体多手机、真实相机扫码、OEM音量/体感、网络延迟、听感和手感按唯一清单RD-110待用户集中真机测试。旧电脑/新手机及旧手机/新电脑的真实版本组合仍需实体复测。未发布、未代装日常、未推送Git。

自有测试EXE/Edge、仪器APK及自启AVD已停止/移除；正式日常游戏PID27424保持。#1254固定`c31d1a91ff1f74f14f2ddc0623019c755d2ed80e`已快进main，33变更输入与完整候选树一致，干净状态核对后释放。

已核对归属、绝对路径、无Git跟踪/重解析子项及无活动依赖后，删除7571文件/564692831逻辑字节：`D:/tool/LinkOS/.builds/arena-shooter-replacement-20261027`、本任务Temp抽帧目录、worktree内`.builds/arena-shooter-replacement`、`android/.gradle/.kotlin`、`scripts/fixtures/sky-gyro-host/.gradle/.kotlin`及清理脚本，逐项确认不存在。包、签名夹具、原始截图/日志/报告/摘要清单已不可用，复查需按配方重建。自建`windows/node_modules` junction仅解除链接，D盘共享依赖保留；原用户录屏、日常安装、密钥和源码保持。

Codex归档工具返回`The task's primary checkout cannot be removed.`，因此保留干净源码worktree，不绕过保护；没有以移动目录冒充释放。上述是文件逻辑大小，不宣称实际磁盘净释放量。

## 用户追加双端交付（2026-10-27）

用户明确要求“给电脑和手机加上”，授权发布并更新实际游戏组件；主程序保持0.2.29/code32，源码不推送。已核对旧更新聊天idle、#1242完成1.4发布与安装，保留其未提交刷新诊断与缓存。当前电脑游戏API为1.4.0，明确手机Huawei PLA-AL10 serial3EV0225618004634。

#1256重建交付检查通过：固定defd53a未变生产源码，独立Cargo release、Android assemble/lint、原发布器12项、实际EXE/Edge十图四人机/21配置/音效与1280/800布局通过。原package-sky-island核同主APK签名、版本和无launcher；原公钥两份Minisign预哈希及全局签名独立验证通过。复用#1253未变功能/模拟器证据，不重复扩大实体结论；本轮只有公告及记录变化，无新增运行依赖。

固定本轮载荷：Windows1.5.0，2416640字节，SHA256 `809b70e83a98cc8edbede890ca34854af047d22402df595615ad3fe83462ad8e`；Android1.5.0/code6，2504844字节，SHA256 `d8d0499ce1d41f563bb0b752152ee154ea8b7c5b3a774288e80d2ed3a320cb78`。电脑重建字节与前次不同，交付仅以本轮固定值核验；手机字节完全相同。公告源`docs/game-releases/sky-island/1.5.0.md`；包与公告将按原发布器一次成对发布，公网与实际安装状态待回执登记。缓存`D:/tool/LinkOS/.builds/arena-shooter-delivery-20261027`尚被本轮使用，不清理。

#1257固定0baa06c已快进main。#1258原发布器仅执行一次成功，六份公网完整文件与签名包逐字一致，同版双平台公告SHA256 `11cab88a03d84335cb63830ca629274a1147e1ab2f5ac20f291a1fe3e8fdc590`。电脑API stop/update/open实际1.5 ready，安装EXE完整SHA一致，六份身份/信任/设置/历史摘要保持。Huawei原游戏页更新后6.apk完整SHA一致，主包code32/安装时间/数据inode保持，实际内嵌控制器已显示P1/5命/枪型。手机aim.json摘要前后不同，原因未核实，未重置或恢复；#1258关闭note误写“aim settings unchanged”，此处更正，不将该项算作通过。其余实体矩阵仍RD-110待集中。

用户在安装后继续要求“把子弹做成黑色，手机抖动时起跳，可以二连跳”，本轮延续交付1.6/code7；1.5发布载荷保持不可变。源码修改前已关闭#1258，独立抖动检测→原jump计数→引擎二跳规则，不修改主程序/网络契约字段，体感瞄准关闭仍可抖动跳跃。

### 1.6第一阶段与解耦

实现`ad412d9b00043daa5851bc22d12d4c341c6033e3`；#1263组合第一阶段通过，复用#1259未变Node47/Cargo release。JVM15/15、模块API36输入/设置7/7、双APK/lint、原签名打包及两份Minisign预哈希/全局签名通过。实际EXE/Edge十图四人机、音效/800和1280布局无JS异常，匹配子弹圆点及后续轨迹，1036次fill/stroke全为`#000000`，截图已检查。正式宿主0.2.29实际签名加载：`check-sky-shake.py`经原生加速度两次独立脉冲产生jump计数2，瞄准关闭仍运行，设置/失焦解除订阅、迟到脉冲无跳；原设置/调零与`check-sky-gyro.py` yaw/pitch/忽略twist回归各1通过。

失败更正：#1259 JVM两项暴露传感器首次样本正在移动时，重力残差在120ms后误跳；改为每次新订阅必须静稳80ms再armed，#1263全部通过。#1262等待时撤回以将画面检查限为匹配轨迹的子弹，排除彩色准星；等待期间误发Gradle启动因找不到相对.bat而未创建进程/执行测试，已改绝对入口。#1263首次独立测试APK文件名误用导致安装/仪器未执行，核对实际`SkyGyroHostTests-debug.apk`后安装并由传感器驱动通过，无产品源码变化；不把失败尝试计为通过。

限定解耦复查通过：纯检测器持有重力/时序/阈值/冷却；Android适配器持有唯一前台订阅并按listener代次丢弃旧回调；组合层只将边沿传入原jump计数，不读取引擎生命/跳跃内部状态。引擎原两跳上限保留；gyroEnabled只管瞄准，退出/设置/后台清理分别覆盖。无主程序/API/输入字段新增，协议仅增加说明；旧A键和摇杆路径保持。无加速度器时沿用原跳跃方式。实际OEM动作强度与误触仍待RD-110，不外推为实体通过。

固定1.6载荷：Windows2416640字节，SHA256 `de68e3d7e41eac18abe84aed1f32e34194996cff230d5c14b1d4a51eb6088b31`；Android code7，2509728字节，SHA256 `396c0b7a85a0ba6a739ed2d3324a473ded649094172cd1b4b80b13b3b527178d`。公告源`docs/game-releases/sky-island/1.6.0.md`。自有仪器APK/截图、测试EXE/Edge与AVD已清理停止，正式宿主保留，真手机本阶段未操作；交付缓存仍待发布安装使用。

### 1.6正式发布与安装

#1266将固定`dfeb8f5d41c0c31f3b63c91cc4ed0e49f8a733fa`从0baa06c快进main，22变更文件/完整候选树与干净状态核对后释放。#1268原发布器仅执行一次成功，双端1.6/code7正式载荷、两份原JSON/签名和同版双平台公告均核验；六份公网完整文件与签名包一致，公告完整SHA256 `61d76730779b895bc128ac58556f13335f96ce7134451e4573dcb9c3b8fb1928`。

电脑经原本机API stop/update/open至1.6 ready，实际安装EXE完整SHA与本轮固定载荷一致，六份身份/信任/连接/剪贴板/通知设置/收件历史摘要保持。Huawei USB在启动更新页前断开，ADB明确serial3EV0225618004634未找到，未执行1.6手机更新，不将旧1.5控制器当作新版通过；未重启ADB或操作其他手机。#1268如实以interrupted释放，发布/电脑子范围通过。已异步请用户重新连接并解锁，或手机设置→游戏自行更新；手机1.6安装与实际抖动手感仍待确认，其他RD-110矩阵保持待集中。当前缓存仍用于交付收尾，未称已清理。

交付部分清理：两次自有服务器暂存目录经publication提交身份/绝对路径/无重解析核对后删除22文件9874465逻辑字节，正式载荷/公告保持。已结束的本地Cargo/Android/独立宿主/浏览器/AVD资料与Gradle缓存删除3188文件483129595逻辑字节，另先前自建pycache16021字节已删；当前工作区node_modules自建junction解除，共享目标保持。构建与原生/浏览器原始证据不再可用，需按上述配方重建。签名包及少量待续资料仍在`D:/tool/LinkOS/.builds/arena-shooter-delivery-20261027`，任务登记因手机1.6待装保持活动，完成后清理；未归档活动源码worktree，未推送。
