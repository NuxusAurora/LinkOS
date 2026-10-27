## 陀螺仪与独立开关（2026-10-26）
- 顶部“体感 开/关”直接按钮、默认关，不依赖LT；未开始可预开但不采集，当前控制ready后才注册50Hz TYPE_GYROSCOPE。关只停止体感；停止/失焦/后台/设置/离开重置关，开关不保存。设置→体感设置保存0.25–4倍灵敏度和横纵反转，音量入口改为“设置”。
- 载荷AndroidGyroSource→GyroSource→GyroInput隔离原生采样/代次，GyroMotion/GyroConfig纯映射，GyroSettings在modules/gamepad/gyroscope.json保存AtomicFile/1024字节/类型范围。卸载随原目录清理；主程序/Windows/API1/v1字段不变，无原生DS4/鼠标运动协议或高采样权限。
- 0/90/180/270屏幕基向量为(wx,wy)/(-wy,wx)/(-wx,-wy)/(wy,-wx)，rx=-屏幕Y、ry=屏幕X；0.015rad/s阈值、35ms低通、150ms过期归零，拒绝非有限/旧/未来数据，旋转变化不复用。与触屏右摇杆相加径向限幅32767。InputWindow只排原始触屏/按键，真正发送时才合成体感，不排运动边沿。
- 停止前作废回调代次，缺源/注册失败隔离为短状态、不阻断普通控制、不逐帧重试；生命周期同时核feature-isolation.md实例所有权/迟到清理。
- 实现2a6c06ccdfeb19cb5ae0b2004870fb74b83feb04，候选1.3.0/code4含前轮音量，#1177 API36映射10/原输入12/宿主开关设置9/真实SensorManager注入1/大字2共34通过，限定解耦通过；#1176只有构建、not-run关闭。精确摘要/限制/复跑集中docs/verification/Gamepad_Gyroscope_2026-10-26.md。尚未发布/日常安装/推送，真实OEM/游戏RD-104待集中。
- scripts/check-gamepad-gyro.py需--serial emulator-5580、活动--ticket/--owner和独立--output，先验FIFO再执行原生输入测试、finally恢复原gyro；不并发另一uiautomator，不将离线测试前置字段说成电脑在线。主仪器仍-PgamepadTestAssets，只有仪器含精确签名fixture。

## 音量键自定义（2026-10-26）
- 入口：内嵌手柄顶部“设置”→音量加/音量减；默认LB/LT，各自可选ABXY、肩键/扳机、方向键、选择/菜单、L3/R3或系统音量。数字扳机按下为255、松开为0；不提供硬件模拟半按。
- 状态/依赖：载荷GamepadKeys拥有只读Bindings/State与本次按住状态，EmbeddedGamepad根View保留触摸模式焦点并接收窗口内KeyEvent，GamepadView合并触屏与硬件完整快照并更新高亮；沿用原InputWindow/CoreLink/隧道协议，无主APK/Windows新映射或权限。宿主API仍1。
- 持久化：GamepadKeySettings将v/up/down枚举写入现有noBackupFilesDir/modules/gamepad/volume-keys.json，AtomicFile提交；读取上限1024，坏配置回退LB/LT。仅保存成功才替换当前映射，组件卸载随原固定目录删除，不保存在主程序共享偏好。
- 生命周期：仅resumed+ready+显式控制租约时接管已映射音量键；系统音量选项与未开始时走系统。设置先stop，失焦/停止/后台清空；重复DOWN不新增输入边沿，旧长按不恢复租约；同键位组合按来源独立释放。设置关闭后需重新开始。
- 验证：实现3390cfe837cf45faa8b3f38a28b9261fe72d2281，最终#1173输入12/主宿主8/大字1共21项通过；失败与修正、实际摘要集中docs/verification/Gamepad_Volume_Keys_2026-10-26.md。复跑先FIFO，gamepad assembleDebug/assembleDebugAndroidTest/lintDebug，GamepadKeysDeviceTest与原GamepadInputDeviceTest/InputWindowDeviceTest；主仪器EmbeddedModuleDeviceTest新增实际LinkOS内设置→保存→重开→卸载测试。真实OEM音量事件、游戏响应/延迟留RD-104。原候选1.2.0/code3已并入1.3.0/code4，仍未发布，正式仍1.1.0/code2；不改主版本或旧不可变载荷。

# 可选手机游戏手柄

## 2026-10-26 内嵌修订（#1162通过，现已随0.2.27发布）
用户要求手柄内嵌 LinkOS，不作为另一个软件；两端继续可选下载、单独卸载。本节替代下方独立App交付要求，0.2.26和原组件1.0.0/code1是历史已发布状态。
- 手机 :gamepad 仍独立编译，但只产出无launcher/Activity、无资源依赖的代码载荷。EmbeddedGamepad(Activity)暴露固定create/resume/pause/focus/close，返回平台View；输入映射、InputWindow、触点及Binder调用只在载荷，主APK不引用该项目。
- 主程序 modules/EmbeddedModulePackage.kt只管固定android-embedded下载、签名/host_api/URL/大小/SHA、noBackup私有存储、AtomicFile启用和卸载。ModuleSignature.kt复用BC1.86，使用与Windows同一更新公钥，要求Minisign ED预哈希和global签名。完整复验后提取有界DEX字节，用InMemoryDexClassLoader加载，禁止任意路径/入口。
- EmbeddedGamepadActivity.kt是主程序非导出同任务横屏宿主；只转发生命周期，不解码摇杆状态。离开/失焦关闭租约，pause解绑，destroy释放载荷；卸载先stopActive和runtime.modules.close，再删除固定私有模块目录。OptionalModuleActivity内下载后直接打开，不经过系统安装器；旧独立App仅显示用户主动系统卸载入口。
- 固定分发源 .../modules/gamepad/android-embedded/latest.json + raw .sig，清单增加host_api=1、platform=android-embedded；组件1.1.0/code2与旧android源分离。package-gamepad.ps1支持-Platform android-embedded；publish-gamepad.py允许只发布已验证的一端，不能为了新手机模块重发不可变Windows1.0.0。nginx限定新源，旧源保留。
- 第一阶段：app:testDebugUnitTest的ModuleSignatureTest，原core/主APK/lint、gamepadAPK/tests；签名后的实际组件包与清单复制到独立test-assets/gamepad/{payload.apk,latest.json,latest.json.sig}，构建app测试APK时传 -PgamepadTestAssets=<test-assets>，只进入仪器APK。API36 EmbeddedModuleDeviceTest验证默认无模块、篡改/错误源/宿主拒绝、未安装独立App仍载入、同任务横屏/返回和精确卸载；原GamepadInputDeviceTest/InputWindowDeviceTest覆盖输入。测试不增加生产导出接口或任意源开关。
- 载荷与主程序同UID，属于职责解耦而非安全沙箱，仅信任官方签名代码。真实游戏/延迟/OEM生命周期仍RD-104待集中。动态代码方案仅用于当前官网签名分发；若转Play需按商店模块机制另行适配。技术依据：[Android动态代码安全](https://developer.android.com/privacy-and-security/risks/dynamic-code-loading)、[Minisign格式](https://jedisct1.github.io/minisign/)。

实现9fd6ff4，#1163固定3e56ada已合入main并核对643输入；自有包/原始资料已清理，primary保护保留干净源码，后续从配方重建。第一阶段最终#1162通过，复用#1160/#1161有效范围；卸载generation阻止旧下载迟到重装。实际源码/产物摘要、界面、未发布与清理状态集中docs/verification/Embedded_Gamepad_2026-10-26.md。

0.2.27/code30与内嵌1.1.0/code2已由#1169发布：只新增android-embedded源，旧android1/Windows1.0.0不重发。五主JSON/模块原始清单和签名/7完整公网SHA及同版双平台公告通过；API36实际官网下载→LinkOS内横屏打开→独立卸载通过。原始产物与缓存已清，后续按配方重建；准确版本、失败更正、摘要与实体限制集中docs/verification/Release_0.2.27_2026-10-26.md。

## 历史独立App方案与0.2.26发布

2026-10-26用户授权：手机横屏模拟电脑游戏手柄，双摇杆/方向键/ABXY/肩键/扳机；两端都必须可选择不下载并可单独卸载。设计、职责与解耦约定见 `docs/plans/Phone_Gamepad.md`。主程序0.2.26/code29与独立组件1.0.0/code1已发布，真机待集中，不把组件文件存在当成游戏可用。

## 入口与归属

- 手机独立 `android/gamepad` → `dev.linkos.gamepad`：GamepadActivity拥有前台/焦点与控制租约，GamepadView拥有指针ID、完整快照/死区与多指组合，CoreLink只有固定Binder契约。不依赖`:app`或`:core`、不申请INTERNET、无障碍、悬浮或存储。
- 手机主程序 `modules/OptionalModuleActivity.kt`：固定下载源/大小/SHA、APK包名版本和同签验证、系统安装与卸载确认。`modules/ModuleBridgeService.kt`：签名权限、Binder token/death及前台owner，不能暴露身份/路径/任意系统操作。`core/ModuleTunnel.kt`只拥有有界、不透明、会话隔离的组件信封；LinkApplication仅组合，PairingClient仅协商。
- 电脑独立 `modules/gamepad`：唯一`vigem-client`依赖；严格完整快照、递增序号、实际提交后回执、500ms无输入终止和中立/销毁。stdin/stdout私有管道，组件不监听网络。驱动替换限该目录，不改主程序、手机UI和隧道。
- Windows主程序 `optional_modules.rs`拥有每会话管道/子进程/有界队列，`module_packages.rs`拥有固定签名下载、启动前复验和精确文件卸载。SessionService只接入已认证Wi-Fi；协商缺失的旧端/蓝牙/安卓互连不接入组件。UI `optional-modules.ts`只显示快照和安装/卸载/停止；API和Tauri复用同一个Hub。
- `protocol/optional-module-v1.json`是隧道/IPC/组件快照契约；`protocol/desktop-api-v1.json`登记GET `/v1/modules/gamepad`和POST `/v1/modules/gamepad/action`。调用`rtk proxy py -3 -B scripts/desktop-api.py --state-dir <隔离实例状态目录> --path /v1/modules/gamepad`；动作body仅`{"action":"install|uninstall|stop|setup"}`。

## 更新约束

1. 主APK不引用`:gamepad`，主EXE不链接虚拟手柄SDK，不往主安装包/自动更新载荷里塞组件；用户主动下载才访问组件源。正式载荷不存在时明确失败，不能伪装已安装。
2. 手机组件必须和主APK同签，安装/卸载仍由Android系统确认。两端卸载都先停止本轮控制，仅删除所属APK/组件文件，保护主程序、绑定、用户收件和共享第三方驱动。
3. 手机显式开始生成新的随机ID，仅可信Wi-Fi当前电脑。重连不恢复。前台退出/失焦/取消/解绑/Binder死亡结束租约；旧ID迟发包不能影响新控制。
4. 输入完整快照，最多一包未获组件实际提交回执；手机500ms无回执停止，电脑组件500ms无输入归零退出。管道有界、写超时终止；不把旧帧排成长队重放，不在网络reader等待驱动I/O。
5. Windows清单用现有更新公钥验证原始Minisign签名；固定版本HTTPS路径、长度/SHA都核验，启动前再次验证所属清单和EXE。拒绝任意路径/URL/参数；不为缺驱动放宽系统安全策略。
6. 首版使用ViGEmBus，由用户从官方渠道显式安装；已终止维护的状态必须保留于组件说明。共享驱动不随组件卸载自动移除，不在主程序增加SDK。签名载荷准备脚本`scripts/package-gamepad.ps1`不上传、不安装驱动。

## 验证与限制

先FIFO冻结候选，再运行Kotlin ModuleTunnelTest、Rust optional_modules/module_packages与组件快照/看门狗回归；主程序同源回归包括旧端TLS/撤销/文件和API，Android两APK/测试APK及lint、WindowsTS/Vite/EXE与独立组件构建。API36执行OptionalModuleDeviceTest、GamepadInputDeviceTest及真实TLS能力/缺组件故障隔离链路；实际预览安装页/横屏控制、停止/焦点/系统卸载，移除后主程序仍可启动。视觉、触控与构建分别报告。

正常/异常场景：默认未安装无网络/进程；错误源/签名/大小拒绝；缺驱动明确失败；多指摇杆+按钮、指针抬起/取消归零；500ms心跳与回执丢失；更换会话/旧ID拒绝；卸载活跃组件、删除占用失败可重试；核心聊天/文件不受组件失败影响。真实Wi-Fi延迟/触感、Windows游戏/XInput、实体厂商生命周期、实际驱动系统确认/共享卸载留唯一真机清单。准确证据与清理以本轮verification记录为准。

## 独立组件发布
发布主程序时仍不捆绑手柄。scripts/package-gamepad.ps1生成同主APK签名的android/<code>/LinkOS-Gamepad.apk及清单、Windows/<version>/独立EXE与原更新公钥Minisign签名。先本地验证，再构造publication.json（app_version、完整source_commit、first_stage_ticket）和覆盖全部固定载荷/工具的package-sha256.json。
服务器scripts/server/publish-gamepad.py只接受/home/ubuntu/linkos-gamepad-release-*，同aurora-release锁，必须先有对应app_version主发布。固定/opt/linkos-updates/modules/gamepad目录、严格清单/尺寸/完整SHA、不可重用组件版本；失败只回退latest，保留不可变暂存供明确恢复，不自动重试。Nginx只开放对应manifest/sig及固定APK/EXE文件，不开目录索引或任意路径。
对应主版本公告仍以docs/releases为唯一文案；publish-linkos-notes.py在同锁、匹配主版本与原公告页SHA下只追加新article，旧正文逐字节保持，公开字节不符回滚。辅助脚本不安装驱动、不改业务或原Android六字段清单。新增工具验证入口scripts/tests/gamepad-publication.test.py；准确发布状态以Release_0.2.25_2026-10-26记录为准。

0.2.25正式下载联测暴露冷启动缺CryptoProvider：reqwest0.13使用rustls-no-provider，不可假定Wi-Fi/其他测试已初始化。module_packages::download_client在构建Client前安装既有ring provider，尊重已安装provider且保留默认证书/主机名校验；cold_component_https_client用全新测试进程防止其他用例掩盖。0.2.26/code29已由#1155验证/#1158发布，需包内EXE在未建Wi-Fi会话时真实HTTPS下载/独立卸载通过，不能只凭签名夹具通过。组件1.0.0/code1已不可变发布，不重发或捆绑驱动。

0.2.26正式结果：新主程序冷启动真实下载/单独卸载已通过，组件仍原不可变1.0.0/code1。两端主包、差分、组件清单/签名/完整载荷与同版双平台公告均已公网核对；原始任务包/证据已清理，重建按源码配方。准确源码/票号/SHA/限制集中docs/verification/Release_0.2.26_2026-10-26.md，不把发布或虚拟设备提交当真实游戏手感通过。

## 游戏共享签名宿主（2026-10-26）
EmbeddedModulePackage默认SignedFeatureSpec.GAMEPAD保持原ID/源/目录/入口，下载代际和锁归该Spec；SKY_ISLAND有独立代际/目录，不互相取消。Windows仅抽出signed_payload验签/有界下载基本操作，无游戏/手柄规则。原宿主8项在#1184通过；实际阶段和后续main陀螺仪同步复验集中Sky_Island_2026-10-26。

## 0.2.28 配套手柄分发
内嵌1.3.0/code4沿用原 android-embedded-only 配方、公钥及host_api=1，保留旧android/1与Windows1.0.0，不重发不可变旧载荷。#1197正式同签载荷、原公钥manifest验签和API36宿主8项有效通过，音量/体感源码与既有#1177证据对应；准确发布、清理集中Release_0.2.28_2026-10-26。实体OEM/实际游戏仍RD-104待集中。

0.2.28/code31与内嵌手柄1.3.0/code4已由#1201正式发布，原签名/公网完整SHA与同版公告通过；旧Windows1.0.0和android/1保留。此前“尚未发布”按各历史开发轮阅读；准确状态及清理集中Release_0.2.28_2026-10-26。用户新旋转瞄准反馈明确是空岛枪战控制器，不归本手柄模块。
