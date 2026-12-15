## 两台 Windows 电脑直接互传

两台电脑都需要 0.2.46 或更新版本（实现 `fa0b18f7`）。使用同一可互访的 IPv4 局域网，在两端「设置 → 设备管理」开启 Wi-Fi 服务。甲点「显示配对码」，乙点「连接电脑」，输入甲显示的 IPv4 地址及五位码，再点「配对并连接」。邀请 120 秒有效，重新生成会替换上一次邀请。若无法连接，请检查两端是否允许局域网互访、UDP 53318 和 TCP 53317 是否可达。不要在公网开放端口。

两端均可在设备管理选中对方后点「发文件」，也可回首页选择目标后发送或拖入文件。图片和视频按普通文件保存。自动接收可在文件设置中关闭。断开后从电脑详情点「重新连接」，对方 IP 改变时先改地址。电脑连接只支持文件，断线后需重新发送。本机接口见 [电脑直连维护](.agents/skills/linkos-feature-maintenance/references/desktop-peer.md) 与 [契约](protocol/desktop-api-v1.json)。

复验先从任务 worktree 取测试票，使用独立 CARGO_TARGET_DIR。执行 `npm --prefix windows ci`、`npm --prefix windows test`、`npm --prefix windows run build`、`cargo test --offline --locked --manifest-path windows/src-tauri/Cargo.toml --config profile.test.package.sha2.opt-level=3 --bin linkos`、`cargo build --offline --locked --manifest-path windows/src-tauri/Cargo.toml --bin linkos`。直连用例为 `session::desktop_peer::tests::pc_pair_send_both_ways_restart_reverse_resume_and_revoke`。Edge 定向运行 `node scripts/check-connection-switch.mjs . <独立输出目录>` 与 `node scripts/check-shell-send.mjs . <另一输出目录>`，主窗按电脑工作台指导运行 `windows/tests/desktop-shell.check.cjs`。实体范围见 [RD-142](docs/verification/Real_Device_Pending.md#rd-142-windows-电脑直连互传待用户集中真机测试)。

Android 私聊气泡与照片多选（2026-12-10）。在聊天气泡末尾右侧点双方框复制正文。打开「＋ → 图片和视频」，在系统选择器选择最多 20 项并确认。私聊逐项等待收件回执，共享会话向仍成功接收的本批成员继续发送。相关回归使用 `TransferControllerTest`、`ChatConnectionLayoutDeviceTest` 和 `PhoneLayoutDeviceTest#mediaSendEntryAndSystemPickerAcceptImagesAndVideos`，复跑命令和实体步骤见 [RD-140](docs/verification/Real_Device_Pending.md#rd-140-android-聊天气泡复制与媒体多选待用户集中真机测试)。

Windows 仅蓝牙与全窗口拖放（2026-12-09）。系统蓝牙配对后，从「添加手机」取得电脑的五位配对码，在手机 LinkOS 输入。设备已绑定时手动选择连接。Windows 主窗口的设备、聊天、设置和工具详情都能拖入文件，松手时发给提示中的手机。复跑命令与实体步骤见 [RD-139](docs/verification/Real_Device_Pending.md#rd-139--windows-蓝牙传输与主窗口拖放待用户集中真机测试)。

手动连接（2026-12-03）：在设备列表选择已绑定设备连接。检查掉线后重新打开聊天页、切换网络时能否保持断开。多设备发同一文件时，让其中一台等待确认或中途断开，核对其余设备的文件字节与独立回执。回归入口为 PairingControllerTest、SoftBusDeviceTest、AndroidMultiDeviceTest 和 Windows shared_chat 的收件人隔离测试。

0.2.46/code49 已发布官网。双端更新继续由原发布器、SSH 中继和发布锁管理，发布进程使用 `umask 022`。旧公告入口转向统一门户，现行公告文件位于 `/var/www/aurora-public-portal/current/space/projects/linkos/updates/index.html`，来源由统一门户的 `/space/` 路由读取。发布公告前先核对当前门户目录及旧页 SHA-256，发布后核对新条目、历史条目和登录跳转。旧站脚本与统一门户不同步，必须另核对统一门户 current/space 下 index.html、portal/app.js 和 portal/tools-view.js 的脚本版本与 LinkOS 卡片。下载用 https://space.nuxusaurora.com/updates/linkos/ 下的版本绝对地址，统一门户根域名的同名相对地址会返回 404。持发布锁校验原文件摘要，原子替换，保留其他项目与旧发布目录。版本摘要见 [0.2.46 发布记录](docs/verification/Release_0.2.46_2026-12-12.md#正式发布)。

腾讯云上海镜像目前是 0.2.46/code49。上海的 `/etc/nginx/snippets/linkos-updates.conf` 包含 [镜像清单片段](scripts/server/linkos-tencent-mirror.conf)，复用 `/opt/linkos-updates/{windows,android}/<版本>`。随新版本补镜像时，先核对正式载荷与精确基线的 SHA-256，可用 `scripts/delta-package.py` 的 `apply` 重建。持上海 `/run/lock/aurora-release.lock` 先放置完整的版本目录，再更新独立镜像清单。镜像清单仅改完整包 URL 的域名，旧站 `windows/latest.json` 与 `android/latest.json` 继续分发迁移版本。运行 `nginx -t`，新增或变更配置时重载 Nginx，再验证公网清单、四份全量 SHA-256 和旧清单字节。验收见 [0.2.46 发布记录](docs/verification/Release_0.2.46_2026-12-12.md#正式发布)。

0.2.42 曾在最新清单回退后用 `--resume-staged` 恢复发布。Profile 源站健康检查访问 `127.0.0.1:18782/api/session` 时带 `Host: profile.nuxusaurora.com`。见[0.2.42 发布记录](docs/verification/Release_0.2.42_2026-12-03.md)。

0.2.41/code44 双端从官网原始 0.2.40/code43 生成并验证差分，使用现有签名及发布流程。已发布包、同版公告和验收记录见[0.2.41 发布记录](docs/verification/Release_0.2.41_2026-12-02.md)。

2026-12-01 安卓后台文件传输优先使用系统实时通知。使用与原后台胶囊相同的开关，从可信会话发起文件发送或手动接收，再切到桌面查看进度。运行条件、超级岛构建属性、四边胶囊回退和复跑命令见[系统实时通知维护](.agents/skills/linkos-feature-maintenance/references/island-overlay.md#系统实时通知优先2026-12-01)。

0.2.36/code39 已发布官网。使用既有双端签名发布流程，以官网可下载的精确 0.2.35 为差分基线。构建、设备仪器、正式载荷与发布状态见[发布记录](docs/verification/Release_0.2.36_2026-11-28.md)。

2026-11-22 日常 Windows 已运行 0.2.35。旧版从旧域名检查仍显示 0.2.33 时，使用新官网的正式签名 NSIS 覆盖安装，然后从本机 API 核对版本和新站更新检查。具体证据见[日常安装记录](docs/verification/Release_0.2.35_2026-11-19.md#2026-11-22-日常-windows-安装)。

旧域名 Android 迁移。手机 0.2.33 在应用更新页检查、下载并安装 0.2.34，再从 0.2.34 检查新域名上的 0.2.35。旧站提供原签名完整 APK 和同域清单。发布核对及复跑见[迁移记录](docs/verification/Legacy_Android_Update_Bridge_2026-11-21.md)。

0.2.35/code38 已发布官网。候选构建、双端签名差分和公网核验见[发布记录](docs/verification/Release_0.2.35_2026-11-19.md)。Android 差分设备测试的输入目录见[更新维护](.agents/skills/linkos-feature-maintenance/references/package-delta.md)。

2026-11-06 LinkOS0.2.34/code37已发布新官网space.nuxusaurora.com，包含USB及反向画面优化；应用实现3fae954，公告校验修正d50e08d。#1379第一阶段、#1384实际Linux差分Rust补验/主包发布、#1388公告恢复/四公网完整SHA/新旧公告通过，限定解耦通过；清理结果集中[发布记录](docs/verification/Release_0.2.34_2026-11-06.md)。实体RD-059/060/066/114/115仍待集中，无日常安装/Git推送。

2026-11-05 USB调试有线入口：电脑连接→USB→准备组件→刷新并显式选择已授权设备→连接，首次扫描USB二维码；已绑定在手机连接方式菜单选择USB。主会话/媒体沿用原系统确认和功能开关。`GET /v1/usb`及`POST /v1/usb/{prepare,refresh,start,stop,qr}`通过原DPAPI本机API，start只接serial，其他严格{}；不接shell/端口/路径。固定手机端口53319映射本实例loopback动态端口，已有映射不覆盖，清理待办接回原设备再停止。源码/复跑见[USB维护](.agents/skills/linkos-feature-maintenance/references/usb-wired.md)，结果与限制[USB记录](docs/verification/USB_Wired_2026-11-05.md)，实体RD-115待集中；已由#1374固定704d4db合入本地main，第一阶段#1373通过；当前日常安装尚未更新。

2026-11-01 反向画面性能：双端需回显X-LinkOS-Reverse-Desktop-HD:1才启用1920/768000字节LRD2；单片仍<=60000，旧端LRD1保持1280/60000。复跑FIFO下的reverse_desktop回归、release native_jpeg_quality_and_throughput及scripts/check-reverse-desktop.py；API36输出performance.json记录30帧间隔/分辨率，实体Wi-Fi体验按RD-114，精确结果见docs/verification/Reverse_Desktop_Performance_2026-11-01.md。

## 2026-11-02 旧产物与证据路径

部分历史 .builds 原始报告、截图及旧安装包已清理，旧记录中的相关原始路径不再保证可用；重新验证须使用源码、当前工具链与独立输出。当前 scripts/dev.ps1 默认构建目标 .builds/phone-peripherals/cargo-target、.tools、待续任务及模拟器保持。清理范围和保留项集中见 docs/verification/Cache_Cleanup_2026-10-13.md 的 2026-11-02 节。


2026-11-01 0.2.33/code36已发布：继续原build-release.ps1→package-release.py --base-candidate→原publisher及同版双平台公告，精确0.2.32基线/原签名/Android六字段保持。#1348实际签名/差分/API36更新四项和包内EXE通过；#1351各一次发布，#1353公网五JSON/四载荷全部字节SHA/官网与公告一致通过（大文件改有界分段续读）。[复跑、摘要与清理](docs/verification/Release_0.2.33_2026-10-31.md)，实体RD-114及原更新矩阵待集中，未代装日常/推送Git。

2026-10-30 0.2.32/code35已正式发布：保留0.2.31并加入胶囊修复/紧凑顶栏，实现8b6125a；#1328第一阶段、#1330合main、#1331原包与同版双平台公告发布及四载荷全量SHA通过。原实体矩阵继续待测，无日常安装/Git推送。准确结果/失败更正与清理集中docs/verification/Release_0.2.32_2026-10-30.md。

2026-10-28 LinkOS0.2.30/code33已正式发布：b2e6ead，#1281组合第一阶段/#1283固定导出、#1284固定3f5463e合main、#1285原主发布器与同版双平台公告各一次published，五公网JSON/四载荷完整SHA/官网及公告字节一致；实体RD-111与原更新清单仍待集中，无日常安装/Git推送。准确失败更正/摘要/清理集中[本轮记录](docs/verification/Release_0.2.30_2026-10-28.md)。 本地10262文件/2682281690逻辑字节任务产物已清，两junction解除；旧softbus已归档（空目录占用保留），当前primary保护源码保留，活动登记结束。

2026-10-28 LinkOS软总线核心首版da28b92已本地提交：#1274 core196/双APK/lint/API36七项及限定解耦通过，实体RD-111待用户集中真机测试；#1275登记已保存，#1276固定9b235d6已快进main并核运行输入一致；本轮活动登记结束，primary保护保留干净源码worktree。失败地址降序、每设备恢复退避和网络合并唤醒，复用原认证/单会话与业务断开规则。入口与复跑见[软总线指导](.agents/skills/linkos-feature-maintenance/references/softbus-core.md)，实际阶段集中[本轮记录](docs/verification/SoftBus_Core_2026-10-28.md)；真机集中验收，不自动重放业务。

2026-10-27 手机手柄横版枪战原创替换1.5/code6：实现c1735d7，#1253组合第一阶段通过；[运行/复验配方与摘要](docs/verification/Arena_Shooter_Replacement_2026-10-27.md)、[游戏维护](.agents/skills/linkos-feature-maintenance/references/games.md)、[设计范围](docs/plans/Arena_Shooter_Replacement.md)。沿用原sky-island组件及游戏页/本机API；控制器同签APK与独立EXE仍由`package-sky-island.ps1`打包，未发布。实体统一RD-110；原生体感用现有注入驱动，房间截图检查支持动态CDP端口和固定测试视口。

2026-10-26空岛双端1.2/code3已发布：23ef0ec，二维yaw/pitch瞄准点、拧转忽略、100灵敏度/调零，P1–P4红蓝绿黄同色人物/线/点。#1217第一阶段/#1218实际房间回执/#1219固定b0b1f74合入/#1220一次发布、六公网完整字节及对应双平台公告通过；主程序0.2.28保持。维护[游戏指导](.agents/skills/linkos-feature-maintenance/references/games.md)，准确范围/失败更正/摘要与清理见[记录](docs/verification/Sky_Island_Gyro_2026-10-26.md)。自有本地2590文件573828050逻辑字节、服务器12文件6006896逻辑字节已删，两依赖junction解除；primary保护拒绝归档，保留干净源码。实体RD105–107待集中，无日常安装/Git推送，活动登记结束。

2026-10-27空岛输入与现成音效1.4.0/code5已实现：准星默认/调零人物中心、体感可关闭并保存、音量减道具、左杆上推跳跃；14份网上CC0原始音效离线内嵌且可静音。第一阶段#1236组合通过（Node37/Cargo1/Android JVM10+模块5/签名API36宿主原生体感与窄屏大字/真实浏览器14素材输出），限定解耦通过；准确范围、SHA、失败更正、复跑及清理集中[本轮记录](docs/verification/Sky_Controls_Sound_2026-10-27.md)，维护入口[游戏指导](.agents/skills/linkos-feature-maintenance/references/games.md#输入与音效14，2026-10-27)。#1237固定6d0b851已快进main并核43文件；3593文件624083560逻辑字节任务产物/缓存及两junction已清，primary保护保留源码。实体RD-109待用户集中真机测试；未发布、未代装日常、未推送，主包仍0.2.29/code32。


0.2.28/code31已发布：3a033ac，#1197验证/#1198导出/#1199固定c2ecb20合入/#1201原主包、手柄1.3、游戏1.1及同版双平台公告各一次发布；七公网完整SHA、清单/官网和隔离实际EXE游戏HTTPS下载卸载通过。准确失败/摘要/清理集中[发布记录](docs/verification/Release_0.2.28_2026-10-26.md)；实体仍唯一清单，旋转瞄准反馈另由sky-gyro-calibration修复，无日常安装/Git推送。

2026-10-26游戏房间/人机与专用扫码已实现：独立房间TLS/临时二维码，不建立设备信任，guest不唤醒核心前台服务；两游戏载荷1.1.0/code2。第一阶段自动/模拟器#1193通过（Node18/core190/真实TLS/实际房间和原可信输入/宿主11按有效范围），限定解耦通过。原生房间按钮点击被自动审批拦截未计通过，实体相机/多人/系统确认待集中；未发布/代装日常/推送。入口[游戏指导](.agents/skills/linkos-feature-maintenance/references/games.md)，准确范围/失败更正/摘要见[本轮记录](docs/verification/Sky_Island_Room_2026-10-26.md)。 实现20df10a、实体登记873e1c0已由#1194固定快进main，25源码输入一致；实体统一RD-105/106/107。11,287文件/4,964,439,258逻辑字节任务产物/原始资料/缓存及两个profile已清，一处依赖junction解除，共享依赖保持；primary保护拒绝归档，干净源码保留，活动登记结束。

2026-10-26游戏与《空岛枪战》最终合并树第一阶段#1186通过：同一电脑公共画面、2–4手机独立输入与签名下载模块；Node15/Rust269/core188及API36签名宿主/实际TLS输入和切队保持租约通过，限定解耦通过。已保留main9723658手柄1.3；实现e46bc35/集成c6ae7c6，#1187固定a85a2db已快进本地main且61源码输入一致，实体统一[RD-105/106](docs/verification/Real_Device_Pending.md)待用户集中真机测试，未发布/代装日常/推送。入口[游戏维护](.agents/skills/linkos-feature-maintenance/references/games.md)，准确失败更正/摘要见[本轮记录](docs/verification/Sky_Island_2026-10-26.md)。 14,405文件/8,713,971,616逻辑字节任务包、原始资料、构建缓存及三个测试profile已删，一处依赖junction解除，共享依赖保持；primary保护拒绝归档，干净源码worktree保留，活动登记结束。

2026-10-26手柄陀螺仪已实现：2a6c06ccdfeb19cb5ae0b2004870fb74b83feb04，候选1.3.0/code4含前轮音量；顶部独立“体感 开/关”，设置保存灵敏度/横纵反转，停止/离开重置关，运动映射现有右摇杆。#1177输入22/宿主开关设置9/真实SensorManager注入1/大字2共34通过，限定解耦通过；主APK/Windows/协议/API1不变，音量入口改为“设置”。尚未发布/日常安装/推送，真实手机/游戏仍RD-104待集中；准确摘要/限制/复跑见[本轮记录](docs/verification/Gamepad_Gyroscope_2026-10-26.md)和[指导](.agents/skills/linkos-feature-maintenance/references/phone-gamepad.md#陀螺仪与独立开关2026-10-26)。 #1179固定9dcd8e0已快进main并核19输入；5224文件168733493逻辑字节自有产物/原始资料/缓存及两junction已清，共享工具和其他构建保持，primary保护保留源码。

2026-10-26手柄音量键自定义已实现：3390cfe837cf45faa8b3f38a28b9261fe72d2281，候选1.2.0/code3；顶部“按键”分别配置音量加/减，默认LB/LT，可保留系统音量。#1173输入12/实际宿主分发与设置8/大字1通过，限定解耦通过；尚未发布，真实OEM/游戏仍RD-104。准确失败修正、SHA与复跑集中[本轮记录](docs/verification/Gamepad_Volume_Keys_2026-10-26.md)，更新入口见[手柄指导](.agents/skills/linkos-feature-maintenance/references/phone-gamepad.md#音量键自定义2026-10-26)。 #1174固定8182018已快进main并核12输入；5203文件174480135逻辑字节任务产物/原始资料/缓存与两junction已清，共享依赖保持，primary保护保留源码。

0.2.27/code30与内嵌手柄1.1.0/code2已发布服务器：#1166验证/#1167导出/#1168固定aa53cd2合入/#1169发布与7完整公网SHA、同版双平台公告通过。手机实际官网下载→LinkOS内横屏打开→独立卸载通过，无第二App；电脑组件保持1.0.0。准确摘要和已清理资料见[发布记录](docs/verification/Release_0.2.27_2026-10-26.md)，真实游戏RD-104及原更新/ADB矩阵仍待集中，未代装日常/推送Git。

2026-10-26手柄已改为LinkOS内嵌可选页面：主程序同任务横屏宿主+私有签名模块，无第二App图标/安装器；可选下载、独立卸载与在途取消保持。第一阶段#1162最终通过，复用#1160核心/输入和#1161视觉；准确摘要、复跑及未发布/实体限制集中[本轮记录](docs/verification/Embedded_Gamepad_2026-10-26.md)和[维护指导](.agents/skills/linkos-feature-maintenance/references/phone-gamepad.md)。未更新服务器/日常，实体RD-104待集中。 #1163固定3e56ada已快进main并核对643输入一致；自有包/原始资料/构建缓存已清理，primary保护保留干净源码，准确清理限制见本轮记录。

# LinkOS 运行与验证

2026-10-28手机胶囊：共享保持开启时，无新可同步内容/空/重复/读取失败，手动点击展开聊天；新内容仍同步并保持收起，自动复制失败不展开。展开后点胶囊收起，草稿保留；“打开”进入App。维护入口[剪贴板指导](.agents/skills/linkos-feature-maintenance/references/clipboard.md#无新内容时展开聊天2026-10-28)，复跑/阶段/未测限制集中[记录](docs/verification/Capsule_Paste_Expand_2026-10-28.md)，实体RD-113待用户集中验收。

原创枪战1.6/code7：黑色子弹/轨迹、手机明显抖动起跳，空中第二次抖动二跳，落地恢复；原上推/A键保留，抖动独立于体感瞄准开关。先静稳片刻，设置展开/失焦/后台停止传感器。实现ad412d9、#1263第一阶段与限定解耦通过，#1268双端包/同版公告已发布且电脑已更新；手机因USB断开尚未更新，可在手机设置→游戏点击更新至1.6。精确载荷/失败更正集中[记录](docs/verification/Arena_Shooter_Replacement_2026-10-27.md)。复验入口[游戏指导](.agents/skills/linkos-feature-maintenance/references/games.md#黑色子弹与抖动跳跃16)及scripts/check-sky-shake.py，真实OEM阈值/手感/多人仍RD-110待集中。

游戏更新/单人操作：已发布主程序0.2.29/code32安装游戏后显示“更新”和版本，先更新两端主程序，再点游戏更新到1.3/code4；Windows游戏运行中先停止，手机激活新版前关闭自身控制器/房间，保留灵敏度配置。一台手机扫码后无须添加人机即可开始，死亡/离开结束；多人仍至少两队。准确发布/完整摘要与清理见[记录](docs/verification/Game_Update_Solo_2026-10-26.md)，源码边界与重跑入口见[游戏指导](.agents/skills/linkos-feature-maintenance/references/games.md#手动更新与单人13)，实体RD108待集中。

0.2.26/code29已发布服务器：冷启动手柄HTTPS下载修复640f0f0，#1155第一阶段（有效子范围#1151）、#1156固定导出/#1157快进ab3b83d并核645输入、#1158一次原publisher/双平台公告/五主JSON及组件manifest-sig/六完整公网SHA/官网链通过。两端手柄1.0.0/code1独立可选，默认不下载、可单独卸载，不捆绑驱动；正式EXE真实下载/卸载和原状态保全通过，实体游戏/延迟仍RD-104，ADB/OEM和更新仍唯一清单。服务器50文件163,050,710、本地10,822文件3,172,255,355逻辑字节任务包/备份/原始资料/缓存已清，两junction解除、共享依赖保持；primary保护下保留干净源码worktree，活动登记结束。准确失败修正/摘要/边界集中[发布记录](docs/verification/Release_0.2.26_2026-10-26.md)，未代装日常或推送Git。

0.2.25/code28已初次发布，冷启动组件下载缺TLS provider在正式联测确认并由0.2.26修复；旧正式载荷与组件1.0.0保留，历史票号/六SHA/原页与失败诊断见[初版发布记录](docs/verification/Release_0.2.25_2026-10-26.md)。

2026-10-26可选手机手柄已实现：两端默认不下载、独立组件与单独卸载，主程序只保留管理入口/最小签名桥。实现1f0f86a、集成c6f2bcf，#1147第一阶段及限定解耦通过（有效子范围#1137/#1140/#1142/#1145），#1149固定d6e61cb已快进main并核对44输入除换行外一致；真实手机到游戏端到端/手感/延迟仍RD-104待集中。14,487文件/7,888,443,679逻辑字节任务包/原始资料/构建缓存与profile已清，两junction解除、共享依赖保持；primary保护拒绝归档，干净源码worktree保留。准确证据/历史相册时序复核/限制集中[记录](docs/verification/Phone_Gamepad_2026-10-26.md)，更新见[手柄指导](.agents/skills/linkos-feature-maintenance/references/phone-gamepad.md)。未发布/安装日常/推送，活动登记结束。

手机设置→ADB显示当前Wi-Fi IPv4，刷新地址/返回前台重读，打开无线调试失败则回退开发者选项/系统设置；配对码和端口仍在系统页。源码及复验见[ADB指导](.agents/skills/linkos-feature-maintenance/references/startup-adb-control.md#手机-adb-信息页2026-10-26)，阶段集中Phone_ADB_Info_2026-10-26记录。

ADB下载失败的固定官方归档恢复及代理诊断见[ADB维护指导](.agents/skills/linkos-feature-maintenance/references/startup-adb-control.md#组件下载故障恢复2026-10-26)；本轮#1135只验证组件ready，未证明设备控制通过。

0.2.24/code27已发布服务器：USB外接蓝牙安全RFCOMM后备及错误码/EOF清理实现0e2afea，#1128第一阶段（#1127有效子范围）、#1129原导出/#1130固定51af1a6合入、#1131一次原publisher/五公网JSON/四完整SHA及同版双平台公告通过。实体RD-102及原更新清单仍待集中，未代装日常/推送源码。服务器23文件79,522,686、本地16,612文件5,526,838,886逻辑字节任务产物/原始资料/缓存已清，两依赖junction解除；准确结果/限制集中[记录](docs/verification/USB_Bluetooth_Compatibility_2026-10-25.md)。
管理归档受当前聊天primary保护拒绝，干净源码worktree保留；本任务生成物/缓存与活动登记均已清，准确限制见上述记录。

0.2.23/code26已发布服务器：含开机自启动与USB/无线ADB设置，036fc38/#1122必要签名/精确双端差分/API36四项及包内设置通过，#1123导出/#1124固定326adb3快进main并核对609输入；一次原publisher、五公网JSON/四完整SHA及对应双平台公告通过。服务器25文件79,429,659、本地9,760文件2,578,089,694逻辑字节任务包/原始资料/缓存已清，两依赖junction解除。准确状态集中[发布记录](docs/verification/Release_0.2.23_2026-10-25.md)，实体RD-101及原更新清单仍待集中；未代装日常/发布GitHub/推送源码。

电脑设置“启动与控制”入口及GET `/v1/system-settings`、自启动/ADB配置、准备/刷新/配对/连接/开始/停止固定API见[维护指导](.agents/skills/linkos-feature-maintenance/references/startup-adb-control.md)。实现b85bfbe/#1119，#1120固定49e5b4a已合入main；组件按需固定官方scrcpy3.3.3并核SHA，默认不自动控制，熄屏/锁屏/未知状态停止。实体USB/无线/实际键鼠/自然登录RD-101待集中；任务原始资料已清理，复跑须按配方重建，准确范围与摘要见[记录](docs/verification/Startup_ADB_Control_2026-10-24.md)。

0.2.22/code25已发布：原build-release.ps1/package-release.py/publish-linkos.py流程，精确公开0.2.21/code24双端基线、唯一公告docs/releases/0.2.22.md和Android六字段保持。#1112必要签名/实际差分/API36更新和包内EXE、#1113导出、#1114合入及一次发布/五公网JSON/四完整SHA/双平台公告通过；本任务包/原始证据/缓存及服务器暂存备份已清，后续从源码/不可变正式路径恢复。命令、摘要与限制集中[记录](docs/verification/Release_0.2.22_2026-10-24.md)，真实安装/相册/通知仍唯一清单；不代装日常或推送源码。

相册预览：两端包含1692a9b后，可信Wi-Fi读取列表先可用，固定56px槽按可见行串行取160px JPEG，旧端/失败占位。Tauri album_thumbnail、本机POST /v1/album-backup/thumbnail仅{id,entry}；接口与取消/缓存边界见[维护指导](.agents/skills/linkos-feature-maintenance/references/album-backup.md#按需缩略图与权限短句2026-10-24)。先FIFO运行core/Rust/Node、双APK/lint、check-album-controls/check-album-thumbnails与API36 AlbumThumbnailDeviceTest/BridgeDeviceTest及ignored宿主；MP4私有夹具、计时/摘要与失败更正见[专项记录](docs/verification/Album_Thumbnails_2026-10-24.md)。#1109第一阶段通过，真实速度/OEM待RD-090，不将模拟器或构建当日常安装通过。

2026-10-24本地同源APK覆盖安装及原数据/签名核对见Album_Access_Layout_2026-10-24用户安装记录：只执行一次install -r，实际版本/路径SHA及原绑定复核；SHM摘要不同须区别于主库/WAL和偏好，不把字节摘要或启动成功扩展为整项真机视觉验收。

2026-10-24相册访问/共享布局：AlbumAccessDeviceTest分别在API36 all-files allow/deny下核对共享关闭和系统权限错误；原媒体回归AlbumMediaDeviceTest。FolderSharingLayoutDeviceTest核对短请求/长状态前后坐标、两页无互链，snapshotPrefix区分浅深/320dp大字截图；最后恢复权限/尺寸/字体/主题。先FIFO，范围/实际命令/证据集中[记录](docs/verification/Album_Access_Layout_2026-10-24.md)。

安卓双端通知：试用包C:/Users/jacky/Downloads/LinkOS-0.2.21-Android-Notifications-da65a87.apk，两端使用同一原签名0.2.21/code24包覆盖安装；其字节SHA ddedd6e7与#1100实际测试APK一致，非官网正式0.2.21载荷。可信连接后在设备页开启“通知同步”，再进入“对端通知”查看、点原按钮或明确回复。发布本机通知需用户授予系统通知访问；仅接收无需NLS，系统提醒是独立通知权限，未授权仍可用内存列表。原通知没有RemoteInput则不显示通用回复。维护/命令入口见[通知指导](.agents/skills/linkos-feature-maintenance/references/notifications.md)与[完整校验记录](docs/verification/Android_Peer_Notifications_2026-10-24.md)；#1093/#1097及最终#1100第一阶段通过，OEM/锁屏/真实消息送达统一RD-100待用户集中验收；不可将提交回执当送达，不自动重试。

该实现已由#1102固定6cc4a1b快进main并核对369输入。任务构建/日志/截图/XML/清单等原始资料已清，只保留上列用户安装依赖和文字配方；需重验时按FIFO重新构建，不引用已删原始文件。共享工具及其他任务产物保持，源码因primary保护保留，#1103仅四文档收尾。

0.2.21/code24已发布服务器：43d2d44/#1084有效子范围/#1085第一阶段、#1089固定导出及#1091快进ac94bbc/587输入核对通过。一次原publisher发布、五公网JSON/四完整载荷SHA及同版本双平台公告通过；本地约2.55GB逻辑产物/缓存、服务器暂存与备份已清，日常安装未替换，实体仍唯一清单。准确范围集中[发布记录](docs/verification/Release_0.2.21_2026-10-24.md)。

新版连续流/胶囊打开手动安装包：C:/Users/jacky/Downloads/LinkOS-0.2.20-Stream-Open-80044bc.apk，Android12+、原签名0.2.20/code23可同版本覆盖；同一包含#1069的实际测试APK，亦含安卓互连，可与当前已更新电脑协商Stream。用户自行安装，手机实体尚未确认；#1081导出与SHA/清理/限制集中[记录](docs/verification/Transfer_Stream_2026-10-24.md#用户手动安装包)，RD-097/099待集中，不以本地导出代替服务器发布。

小米/vivo手动试用包：C:/Users/jacky/Downloads/LinkOS-0.2.20-Android-Peers-72fa73f.apk，0.2.20/code23同版本本地测试包，沿原签名可覆盖安装；两端都用此包，Android12+、同Wi-Fi，一端添加设备→显示二维码，另一端扫码。固定源码72fa73f，未包含之后连续流改动，也非官网正式0.2.20字节；完整SHA/校验与限制见[打包记录](docs/verification/Android_Peers_2026-10-24.md#用户手动安装包)，RD-098保持待测。

2026-10-24连续流与胶囊打开实现cd8a50b/#1071固定021b07c合入：FIFO后复用窗口节全回归/双APK-lint/API36双向100MiB入口，另运行TransferStreamTest、CopyGestureDeviceTest及AndroidPeerDeviceTest；#1069第一阶段通过。#1073仅日常电脑原签名正常桌面覆盖/实际EXE162b9d43与原数据保持、原手机Wi-Fi恢复；用户先只更新电脑，手机未装，完整流式/打开按钮须之后手机更新。准确构建安装配方、签名/协商/背压/EOF约束、预览与原始资料已清限制集中docs/verification/Transfer_Stream_2026-10-24.md；实体RD-097/099待集中，不发布或推送。

安卓蓝牙邀请窗口可提前打开，等待超过两分钟会自动换码。系统蓝牙或 LinkOS 通道未就绪时，按码下提示准备两台设备。扫码端请使用包含正式扫码入口修复的版本。回归 `AndroidPeerBluetoothDeviceTest` 时需执行整个类，覆盖正式客户端分派和 TLS 字节流。

安卓通过蓝牙配对（2026-11-28）：两端使用支持此功能的新版，在 Android 系统蓝牙设置先互相配对，授予 LinkOS「附近设备」权限并开启其蓝牙通道。一端在「添加设备」点「显示二维码」，另一端点「扫码绑定」。实体蓝牙另按唯一真机清单验收。按测试 FIFO 运行 `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`，API36 用 `pairing.AndroidPeerBluetoothDeviceTest` 验证 Bluetooth TLS/帧与绑定，用 `ui.PeerPairingUiDeviceTest` 回归二维码入口。详细边界见[安卓互连维护](.agents/skills/linkos-feature-maintenance/references/android-peers.md#android-蓝牙配对与重连2026-11-28)。

安卓互连（2026-10-24）：两端需包含本功能的新APK，同Wi-Fi，在“添加设备→显示二维码”生成120秒一次邀请，另一端“扫码绑定”；可信后复用聊天、文件/媒体及共享剪贴板。电脑5位码和蓝牙客户端保持，安卓接收端本轮仅Wi-Fi二维码；遵守原系统焦点/锁屏/接收开关。维护/测试命令见[android-peers.md](.agents/skills/linkos-feature-maintenance/references/android-peers.md)，实际证据/第二阶段限制见[记录](docs/verification/Android_Peers_2026-10-24.md)。不以模拟器双角色代替小米/vivo局域网和厂商后台验收。

Wi-Fi传输窗口（2026-10-24）：源码/约束见 `.agents/skills/linkos-feature-maintenance/references/files.md` 的窗口节。FIFO后从设计worktree运行 `cargo test --offline --locked --manifest-path windows/src-tauri/Cargo.toml --bin linkos`（传输/会话在bin；lib仅10项）与 Android `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`（已有screen-video-stream.init.gradle）；`scripts/sprint3-device-test.ps1 -Serial emulator-5580 -SkipBuild` 断言新能力协商并双向100MiB/SHA。隔离CARGO_TARGET_DIR与工作树Android build，复用已有工具依赖；DEV/TEST debug=0、incremental=0。#1050通过，准确环境/摘要/受控收益和未测实体集中 `docs/verification/Transfer_Window_2026-10-24.md`，RD-097待集中，不把模拟器当真实Wi-Fi。 双端0.2.20/code23的本地优化覆盖安装#1058与正常桌面/USB原签名、数据保全和限制集中[安装记录](docs/verification/Transfer_Deploy_2026-10-24.md)，正式公开载荷保持。

0.2.20/code23已发布：13ed8c4/#1038第一阶段、#1044导出、#1046固定328f348合入及#1047一次发布/四公网完整SHA/同版本双平台公告通过；日常Windows实际EXE/API0.2.20、原身份/一绑定/87收件保持，手机用户确认0.2.20。临时包/原始资料/缓存已清，实体任务接力RD-096及异常更新仍唯一清单；准确结果/限制集中[发布记录](docs/verification/Release_0.2.20_2026-10-24.md)。

任务接力专用页面和电脑本机 `/v1/relay` 接口已从源码移除。手机系统分享继续使用「LinkOS 发送到设备」，电脑接收使用聊天或收到的文件。本机脚本用 `GET/POST /v1/chat` 读写聊天文本，文件用 `/v1/files`。旧版 0.2.20 的验收命令需从对应版本复跑。

0.2.19/code22已发布服务器及对应官网公告，#1024/#1025原签名/精确0.2.18差分、七公告与API36通过，#1027四公网完整SHA通过；版本说明Nginx白名单修正7ec2c97经#1031实际应用及公网精确读取通过。后续发布须保留`windows/<数字三段版本>/latest.json`只读路由，不能用根latest可读代替该端点验证。命令、摘要、历史检查更正与清理集中[发布记录](docs/verification/Release_0.2.19_2026-10-24.md)，不把模拟器或发布当实体通过。

2026-10-24应用内公告：唯一源`docs/releases/<version>.md`随EXE内联、APK生成assets/releases；两端设置更新页独立历史，新版提示/下载说明复用对应版本Tauri notes。发布先写当前版本公告，Android latest.json六字段保持兼容；构建摘要须包含公告源。入口/预算/命令集中[维护](.agents/skills/linkos-feature-maintenance/references/package-delta.md#应用内公告与本次更新说明2026-10-24)与[验证记录](docs/verification/Update_Announcements_2026-10-24.md)，已随0.2.19发布，实体RD-095待集中，未替换日常安装。

2026-10-23相册任务四个启动入口使用应用运行时，不能假定同步Tauri命令的UI线程有Tokio上下文。普通线程回归在album_backup.rs，实际IPC回归为`scripts/check-album-runtime-native.mjs <repo> <exe> <output> [--expect-crash]`，先FIFO并用desktop_runtime.launch从正常桌面启动Node；EXE始终显式独立test-instance。2026-10-24集成3647a81同步main980204d，#1010及#1009有效子项通过，#1011固定b257a02已合入main；Node复跑需恢复现有共享依赖入口。修复/日常安装/清理及未测范围见[专项记录](docs/verification/Album_Read_Crash_2026-10-23.md)。

APK连接行（2026-10-23，78a40b4）：首页和设备管理共用ConnectionTransportRow，左侧重新连接/正在连接/已连接，右侧Wi-Fi/蓝牙，同一行48dp；原回调/启用条件保持。FIFO下运行ConnectionSwitchDeviceTest，覆盖同行等高、320dp字体1.3、忙碌禁用和管理页；已连需等待实际checked，不能读取旧无障碍快照。#1006最终通过，深色截图须显式核对系统uiMode=0x21，不能只看文件名。详见[本轮记录](docs/verification/Connection_Inline_2026-10-23.md)与[通道指导](.agents/skills/linkos-feature-maintenance/references/transports.md)，实体RD-094布局补充待集中；不代表已替换日常APK。

2026-10-23普通电脑已通过应用内实际差分更新至0.2.17：#972真实PID29760/安装记录/API及正式NSIS提取EXE SHA一致，原身份/1绑定/9持久配置SHA及87收件236,517,318字节保持，自动更新true不变；手机前后离线，实际重连/防火墙UAC仍待集中。24文件72,419,169逻辑字节本轮私有备份/原始资料已清理，正式更新缓存保留；准确范围/更正见[电脑更新记录](docs/verification/Desktop_Update_0.2.17_2026-10-23.md)。无新源码、手机安装、服务器变更或推送。

正式0.2.17/code20已发布服务器：584e261/#967/#968必要双端签名/精确0.2.16差分/API36更新及包内EXE通过，#969固定0786bd3合入，#970原发布器一次发布与四公网完整SHA/四JSON/同版本双平台公告/官网入口核验通过。服务器暂存备份及约5.91GB本地预核任务产物已清理，共享依赖保持，源码worktree因既有primary保护保留；未安装日常/发布GitHub/推送。准确失败更正、版本/摘要/清理及实体限制集中[发布记录](docs/verification/Release_0.2.17_2026-10-23.md)，真实UAC/蓝牙/电话/相册及更新仍唯一清单。

电话默认手机音频（e9481a8）：耳机直接连接手机，双端开启可信通知同步，电话通知按能力协商显示真实原按钮。GET `/v1/calls`只读当前电话视图（audio=phone），POST `/v1/calls/action`严格接收device/id/revision/action，只执行当前原button；调用仍用`scripts/desktop-api.py --path ... --method POST --json ...`，不接受号码/任意Intent/回复文本。UI共用通知Hub，缺少按钮在手机处理；旧式通知锁屏仍需解锁，不显示虚假计时/耳机连接。完整入口、兼容/生命周期和重跑命令见[电话指导](.agents/skills/linkos-feature-maintenance/references/phone-calls.md)。最终#953第一阶段通过（复用#950/#941子范围），真实耳机/OEM/锁屏/连续来电与蓝牙承载待RD-092；准确失败及摘要见`docs/verification/Phone_Control_2026-10-23.md`。本地main已含eb837e9并经#960核对，工作区/任务缓存已清理；本轮电话功能尚未更新日常安装/发布/推送。

2026-10-23双端含相册版本先由#939本地安装，新增读取动效、修改日期/逐项选择、暂停/继续与暂停后显式清理实现59d15b0，#952/#949适用第一阶段通过、#954已合入，#955日常电脑EXE87551c37/业务PID12272已更新。入口在电脑：“读取相册→修改日期/逐项选择→选择位置并备份所选”；暂停等待当前文件校验，清理只限本次已校验项目且默认保留，须明确确认及手机系统授权。手机原相册协议未变；当时手机离线，重新连接后测试，实体新增范围仍RD-090。源码、复跑和交付/清理状态集中[维护指导](.agents/skills/linkos-feature-maintenance/references/album-backup.md)及[控制记录](docs/verification/Album_Controls_2026-10-23.md)。实际收件、F:/111备份和手机原件是用户数据，任务清理不得删除；原始测试资料已按记录删除，后续从源码重建。

通知简约界面b5a87ab/逐条回复f618367：#927/#928及实体RD-091保留原范围；原通知直接回复仍须用户显式发送，submitted仅交给手机应用，unknown不自动重发，无能力显示手机回复。原Windows电脑音频#930–936失败记录是历史调查，不作为本轮手机音频控制的前置门槛，禁止将媒体共享当电话上下行音频。

2026-10-23相册备份实现0fec95b，第一阶段#920通过：REQ-002图片/视频备份到电脑，默认保留原文件；清理需独立确认、电脑/手机重验及系统授权。入口与命令见[维护指导](.agents/skills/linkos-feature-maintenance/references/album-backup.md)，设计见[方案](docs/plans/Album_Backup.md)。真实API36 TLS图片/视频备份、默认保留及系统授权后的重验清理通过；准确范围/失败/摘要集中[本轮记录](docs/verification/Album_Backup_2026-10-23.md)，实体RD-090待集中；未安装日常/发布。

0.2.16/code19已发布服务器：34662a5/#911必要双端签名/差分与API36定向4项、#912导出、#913固定6eed154合入、#914原发布器一次发布和同版本双平台公告通过；四公网完整SHA/四JSON/官网卡片及公告字节一致。服务器25文件76,646,516、本地8730文件3,066,955,923逻辑字节任务包/备份/原始资料/缓存已删，管理worktree归档且磁盘/Git登记移除；共享依赖/正式载荷保持。公告源docs/releases/0.2.16.md，准确状态集中docs/verification/Release_0.2.16_2026-10-23.md，#915仅六文档收尾；未安装日常/推送Git，实体仍唯一清单，Chrome自动复制仍失败待兼容复测。

2026-10-23最新胶囊动作：展开时点胶囊收起；共享ready时点“点击粘贴至电脑”只同步，不因空/重复/失败展开聊天，原applied ACK（或媒体完成）后短显示“粘贴成功”。未就绪仍可点开聊天，历史展开双击开主窗由此次单击收起替代。ChatService统一反馈与renderPanel描述；0521dda/#907双APK及API36增强CopyGestureDeviceTest2、成功截图通过。真实日常覆盖/原设置保持状态集中[记录](docs/verification/Daily_Copy_Paste_2026-10-23.md)，不将Chrome自动触发记为通过。

胶囊手动粘贴提示（2026-10-23）：共享ready且无短反馈时显示“点击粘贴至电脑”，contentDescription同义；点击复用原真实焦点读取、立即释放/原ACK状态，无新内容显示“未粘贴”且保持收起。最终0521dda/#908已同签覆盖日常Huawei，原绑定/设置/无障碍保持，动作提示及无新内容不展开已实体预览；成功文字及展开收起的最终版实体组合待RD-089。Chrome自动触发#904未通过，手动路径真实实收通过，RD-089自动项不能称通过。准确版本/视觉结果集中[记录](docs/verification/Daily_Copy_Paste_2026-10-23.md)。

2026-12-02 标准选词菜单新增系统确认路径。启用 LinkOS控制、后台紧凑胶囊和共享剪贴板，在其他 App 长按后点复制，电脑应可直接 Ctrl+V。按队列在 API36 分别以前台 LinkOS 为起点运行 CopyGestureDeviceTest、ClipboardDeviceTest#nativeClipboardWriteSensitivityAndProtocolGates；模拟器前置具备附近设备与悬浮窗授权。详见[剪贴板维护](.agents/skills/linkos-feature-maintenance/references/clipboard.md#android-系统选词菜单2026-12-02)。

手机复制自动同步（2026-10-23）：在用户从 Android 系统设置 → 无障碍启用「LinkOS控制」、共享剪贴板已就绪且手机已解锁、紧凑胶囊可见时，精确复制按钮事件触发短焦点，仅同步新文本并立即释放；不打开主界面、不展开聊天、不恢复隐藏，识别不到仍可手动轻点胶囊。无障碍系统确认由用户完成；功能不要求启动投屏。入口为ClipboardCopyGesture/MirrorAccessibilityService/ChatService/AndroidClipboard，维护见[剪贴板指导](.agents/skills/linkos-feature-maintenance/references/clipboard.md#无障碍复制触发胶囊2026-10-23)。FIFO后构建core/双APK/lint，显式API36 emulator-5580运行CopyGestureDeviceTest（2项）和ClipboardDeviceTest#nativeClipboardWriteSensitivityAndProtocolGates（1项）；#901第一阶段通过，实际配对电脑实收/常用App/OEM/键盘与取消矩阵待RD-089，准确命令/摘要/失败与清理见[记录](docs/verification/Copy_Gesture_Focus_2026-10-23.md)。不自动安装日常版本。

A5文档/视频缩略图（2026-10-22）：`content_thumbnail.rs`接完成收件路径，PDF用系统第一页渲染、视频直接媒体抽帧并保留Shell回退；Office用系统内容图或已装LibreOffice的独立配置/私有副本，纯色系统图回退重渲染。缺组件显示短状态；安装组件后重启可清掉失败内存缓存。原件/历史与打开保持；thumbnail API单独100秒，其余API保持30秒。源码、格式、限额、FIFO和生成夹具/原生复跑集中[维护指导](.agents/skills/linkos-feature-maintenance/references/desktop-workspace.md#a5-文档与视频缩略图2026-10-22)和[验收记录](docs/verification/A5_Content_Thumbnails_2026-10-22.md)；第一阶段#897通过，实体待RD-088。本轮未替换日常/发布。

0.2.15/code18已发布服务器：4785aca含小球外观与通知关闭按钮移除；#887必要双端/签名/实际差分/包内EXE、#888导出、#889合入及#890一次发布/四公网完整SHA通过，功能复用#883。原始包/证据/本轮缓存已清理，共享依赖/正式新旧载荷保持；复跑按[记录](docs/verification/Release_0.2.15_2026-10-22.md)重建。无日常手动安装/源码推送，实体RD-059/060/065/066继续待集中。

小球外观（2026-10-22，25672a4）：展开小球→外观，调直径48–112、窗口宽320–640/高420–900、字号12–22、间距50%–150%，放开滑杆保存/应用尺寸，恢复默认重置五项；实际窗口受工作区/DPI限制。主窗/浮窗通知列表不再显示“关闭手机通知”，回复和原动作保留。#883第一阶段及限定解耦通过，真实桌面/DPI仍RD-065；当前日常未替换。源码边界/回归配方见[通知指导](.agents/skills/linkos-feature-maintenance/references/notifications.md#2026-10-22-小球外观设置与移除关闭按钮)，准确摘要/失败/清理见[验证记录](docs/verification/Ball_Appearance_2026-10-22.md)。

2026-10-22 0.2.14/code17已发布并完成收尾：77adc44/#876，#877合入、#878一次发布及公网完整哈希通过，#879保存发布记录；角标真实81px WebView透明/浅底已验证，36px输入保持。3705文件982,877,361逻辑字节任务产物/原始证据/缓存与五隔离profile已删，管理worktree归档且磁盘/Git登记移除；共享依赖/正式新旧载荷保持。原始证据不可用，未测实体仍唯一清单；无大量回归/日常手动安装/源码推送。准确状态集中[记录](docs/verification/Release_0.2.14_2026-10-22.md)；#880仅文档收尾。

2026-10-22正式0.2.14/code17已发布服务器：最终集成77adc44/#876必要检查，#877固定105d238快进main，#878原发布器一次发布及四公网完整SHA/四JSON/六服务器载荷SHA通过。包含36px输入栏、透明角标缩放修复及main共享耳机静音；无大量回归、无日常手动安装/源码推送。准确版本/清理与实体限制集中[发布记录](docs/verification/Release_0.2.14_2026-10-22.md)。

2026-10-22最终0.2.14/code17候选77adc44ba1ce4b19581c7bc03b5290eedaf33d57已包含main c578052共享耳机静音；#876重建双端/签名差分/包内原生检查通过，角标#872及精确8文件#870功能结果复用。未跑大量回归；最终发布/清理集中Release_0.2.14_2026-10-22.md，实体RD-047/065/067/059/060/066待集中。

0.2.14/code17准备与角标维护：原生96px窗在系统缩放下可只有81 CSS px，透明画布用min(96px,实际视口)，64px圆面/角标相对中心，不能以深色底验收。先FIFO运行scripts/check-notification-badge.mjs（81/96px、浅深/缩放/透明），再查同包实际WebView。签名/精确差分/包内隔离API沿用原发布流程；7d46c60/#872必要验证通过，无大量回归，最终发布/清理见[记录](docs/verification/Release_0.2.14_2026-10-22.md)，本轮不手动日常安装。

2026-10-22当前日常为固定42c126e运行输入/0.2.13，普通PID29192，安装主程序C:/Users/jacky/AppData/Local/LinkOS/linkos.exe；聊天控件36px、上距6px，保留空提示收起和原业务。#861原49持久文件/绑定/29收件及历史ID保持、手机重连；正常桌面维护步骤、准确SHA及已删任务产物见[本轮记录](docs/verification/Chat_Slim_36_2026-10-22.md)。只跑必要构建/定向界面，实体/DPI仍RD-067；以下旧日常/44px条目按历史阅读。

聊天36px入口：chat.css的chat-draft与`.chat-window .chat-compose button`统一36px，后者须覆盖主窗默认44px；空提示归零保留，有错误正常显示。必要构建与主窗/浮窗宽窄浅深/多行/错误定向检查、准确源码/EXE及日常状态集中[记录](docs/verification/Chat_Slim_36_2026-10-22.md)，不扩大回归或将其算作实体/DPI验收。

2026-10-22当前日常为固定cbbbd99运行输入/0.2.13，普通PID37676，主程序C:/Users/jacky/AppData/Local/LinkOS/linkos.exe；聊天空提示栏归零，悬浮面板底部约10px。#857原身份/绑定/49持久文件/29收件及持久历史ID保持、原手机重连；包含main收件历史和通知菜单修复。正常桌面更新须空闲API、精确进程句柄、私有ACL备份、原子替换并核SHA/数据，排除运行锁和API描述符，不能将received-history.json当缓存删除。必要检查/准确SHA/已删临时产物与未测范围集中[本轮记录](docs/verification/Chat_Bottom_Gap_2026-10-22.md)，以下日常版本为历史。

聊天下方留白维护：chat.css的`.chat-notice:empty`仅压缩空提示，非空错误保持原显示；同仓库FIFO后运行必要TS/Vite/正式EXE构建与Edge空/错误/清空四组，禁止把夹具算作真实手机。最终源码/票据/日常安装/原数据检查与清理集中[记录](docs/verification/Chat_Bottom_Gap_2026-10-22.md)，实体仍RD-067。

2026-10-22 日常电脑已更新为收件历史集成87facde的本地0.2.13（#848最终正常PID51636）。已恢复29条旧收件并核对再次冷启后的ID/元数据/真实缩略图，原文件/身份/绑定保留。入口「设备→收到的文件」无需重新发送；旧来源不可恢复的文件标为来源未记录，新普通收件自动保存历史。metadata文件为状态目录received-history.json，勿当缓存删除；原件丢失仍保留记录并明确报错。准确SHA/验证/限制和已删除的任务产物见[本轮记录](docs/verification/Received_History_2026-10-22.md)，旧日常版本条目按历史阅读。

2026-10-22 收件历史由received_history.rs版本1 received-history.json保存，Hub合并实时任务与历史；首次补录配置收件目录直接文件，未知发送方留空。history=true不触发完成岛，原件缺失保留记录；列表/缩略图重启恢复，像素仍按需读取。FIFO验证脚本`node scripts/check-inbox-history-native.mjs <repo> <EXE> <独占输出>`会两次冷启显式隔离实例，不能指向日常数据。入口/配方/阶段与限额见[记录](docs/verification/Received_History_2026-10-22.md)和工作台指导；此前“本次运行记录”仅适用于旧版本。

2026-10-22 当前日常电脑为含44px紧凑聊天栏的固定9a3bd8c运行输入，0.2.13，普通PID49340；#838原身份/绑定/48持久文件/29磁盘收件保持、原手机重连通过。沿用正常桌面API/精确进程/私有ACL备份/原子替换，持久文件核对排除local-api.json及独占desktop-profile.lock；#832仅必要TS/Vite/EXE与Edge四组，无大量回归。源码、复跑、SHA、未测RD-067及已删临时产物集中[本轮记录](docs/verification/Chat_Flatter_2026-10-22.md)；下方旧日常版本按历史阅读。

2026-10-22 当前日常EXE为含A5的固定96610a0构建，0.2.13，C:/Users/jacky/AppData/Local/LinkOS/linkos.exe；#828原数据保持/手机重连。收到的文件列表仍是本次运行任务历史，重启后需新收件展示，原磁盘文件保留。日常替换仍通过正常桌面API/进程句柄和私有ACL备份；准确SHA/配套资源与边界见[记录](docs/verification/Desktop_Inbox_A5_Update_2026-10-22.md)，旧版本条目按历史阅读。

2026-10-22 A5收件：文件记录支持文件名搜索、全部/已接收筛选，接收设置可折叠；完成收件JPEG/PNG/GIF首帧/WebP/BMP按需显示160px副本，其他类型保留系统打开。入口inbox-content.ts/transfer.ts、Hub.thumbnail及POST `/v1/files/thumbnail`严格device/id，desktop-api.py可调用；FIFO复验命令及阶段见[记录](docs/verification/Inbox_Content_A5_2026-10-22.md)，实体RD-088待集中。

当前正式0.2.13/code16已更新服务器（2026-10-22）：版本15776d4，#816同签完整包/0.2.12实际差分/原pinned签名和包内EXE隔离API通过；#819合入/#820一次发布及四公网JSON/四完整下载SHA/服务器六SHA/官网卡片通过。复跑继续build-release.ps1→package-release.py --base-candidate→唯一上传目录/原publish-linkos.py，不覆盖旧版；任务包/缓存/原始证据已清理，准确摘要/配方/下载与限制集中 [本轮记录](docs/verification/Release_0.2.13_2026-10-22.md)。本轮无日常安装，实体仍唯一清单；下方各轮“未发布”为当时状态。

应用内麦克风驱动入口（2026-10-22）：仅“手机作为电脑麦克风”需要虚拟音频驱动，其他功能无需此驱动、可跳过。手机工具缺失提示旁可随时点“VB-CABLE 官网下载”或“安装后重新检测”；VB-CABLE 仅推荐，其他兼容虚拟驱动在高级音频设置选其接收端，会议软件选对应录音端。自动选择只使用已识别虚拟端；其他输出从不自动选择，不改系统默认。端点变化后重检重选，实际格式不支持会失败。新 API 为 GET `/v1/peripherals/devices`、POST `/v1/peripherals/driver-website` `{}`。FIFO 后运行 TS/Vite、Cargo release/custom-protocol tests/build、`audio-driver-help.check.cjs`（Vite fixture/Edge/独立输出环境变量），以 test-instance 验证真实快照及固定官网服务；具体配方/阶段见 [记录](docs/verification/Audio_Driver_Entry_2026-10-22.md)，供应商安装/其他驱动实收按 RD-087。未发布或替换日常应用。

当前日常电脑已于2026-10-22再次更新到固定main940e0f8（同版本0.2.12，含“发送到手机”标签），实际路径C:/Users/jacky/AppData/Local/LinkOS/linkos.exe、普通PID46920；#801原身份/绑定/43持久文件及29收件保持，原手机重连通过。用户取消手机更新，配套旧APK与组件保持；本次实际摘要和维护步骤见[电脑收件入口更新记录](docs/verification/Desktop_Receive_Update_2026-10-22.md)。下面950aebc替换为此前历史基线，不作为当前EXE摘要。

收件自动打开（2026-10-22）：手机设置→同步与接收→“收到文件后打开 LinkOS”默认开启，独立于自动接收。`transfer/ReceivedFilePresentation.kt`拥有偏好/去重/通知/系统拉起，LinkRuntime完成刷新后组合，MainActivity消费receivedFiles请求并让ChatScreen选收件分段；Windows标签在shell_registration.rs。先按FIFO运行Android core:test/双APK/lint、ReceiveFileOpenDeviceTest与PhoneLayoutDeviceTest，Windows shell_registration::tests；真实后台/OEM/锁屏及Explorer链路按RD-086。#793六项及预览/摘要见[记录](docs/verification/Receive_File_Open_2026-10-22.md)，不等于日常已安装。

## 安装器可选音频驱动链接（2026-10-22）

用户选择从 [VB-CABLE 官网](https://vb-audio.com/Cable/) 自行下载安装。交互安装明确缺失才提供默认“否”的可选链接；已有设备/查询异常/静默更新均跳过，不下载/捆绑/安装或卸载驱动。安装后按供应商说明重启，再刷新 LinkOS 组件并使用 CABLE Input / CABLE Output。入口 `scripts/check-audio-driver.ps1`、`installer-hooks.nsh`、`build-release.ps1`；FIFO 后执行 `scripts/test-audio-driver.ps1 -OutputDirectory <新独立目录>`。实际阶段见 [验证记录](docs/verification/Audio_Driver_Link_2026-10-22.md)，完整安装/视觉/浏览器仍 RD-087，不代表已发布。

当前日常电脑为2026-10-22从已验证main950aebc独立构建的本地0.2.12，实际运行路径`C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`；#785物理版本/新API/原身份、1绑定及29收件保持通过。后续替换先通过普通桌面API确认空闲、精确核对运行路径/PID，在停止后保护性备份并逐项核对，再原位替换和冷启；勿将历史固定构建目录视为当前安装位置。配套APK/组件及NSIS路径须保持，工具宿主虚拟化文件视图以独立普通桌面上下文复核。命令、SHA、数据与清理范围见[日常替换记录](docs/verification/Daily_Desktop_Replace_2026-10-22.md)；非实体功能/视觉验收，原始任务包已清理。

右键发送入口见[维护指导](.agents/skills/linkos-feature-maintenance/references/shell-send.md)和[计划](docs/plans/Shell_Send.md)。本功能安装版按偏好登记当前用户经典菜单，设置→系统集成可关闭；`--send-files -- <1..20本机文件>`只进入确认，按普通文件收件。#782固定7eb0df6已合入main，#780 Edge27/更新避让/同源EXE/native15与#779 Node31/Rust192通过，#781运行输入一致；真实菜单/手机/DPI/安装卸载归RD-085。本轮原始产物/缓存/测试profile已清理，按源码和配方取号重建；未替换日常安装，范围集中[记录](docs/verification/Shell_Send_2026-10-22.md)。测试显式test-instance/独立输出，不修改日常菜单/身份。

新增需求与优先级统一维护于[需求等级文档](docs/Requirements.md)。登记项的待细化状态不代表已具备运行入口；实施和验收仍按项目既有流程执行。

2026-10-21更新流程改为用户确认：自动开启只立即检查/弹提示；电脑“更新”才下载并安装，手机“下载更新”后另点“安装新版”。本机API新增POST `/v1/update/check` `{}`和`/v1/update/install` `{"version":"精确候选版本"}`，原PUT配置使用同一立即检查入口。维护/复跑入口见[更新指导](.agents/skills/linkos-feature-maintenance/references/package-delta.md#用户确认更新2026-10-21)，当前阶段和未测项集中[本轮记录](docs/verification/Update_Consent_2026-10-21.md)；不得以旧空闲自动安装策略验收本轮。

当前正式0.2.12/code15已发布，日常电脑已更新：6f9cbf5包含相册修复与电脑工作台，#763/#764必要检查、#767合入及#769官网/GitHub/实际NSIS/EXE/API/原数据保持通过。沿用build-release/package-release及原publisher；正常电脑维护经standalone-process，身份与原1绑定29收件保持，自动更新恢复原true。准确载荷SHA、慢速读取续传及产物/工作区清理集中[0.2.12记录](docs/verification/Release_0.2.12_2026-10-21.md)，本轮只更新电脑，手机不安装、实体仍唯一待测清单。

电脑首页「发图片和视频」现走Hub.send_selected_path→已有save用途，手机写Pictures/LinkOS或Movies/LinkOS；普通文件/聊天附件保持原收件。媒体筛选限现有支持格式，不支持格式用发文件，旧端能力不足明确报错。维护入口references/files.md，FIFO下Rust transfer定向回归及API36 MediaAlbumDeviceTest命令/夹具见[相册修复记录](docs/verification/Media_Album_2026-10-21.md)；#756第一阶段通过，后随0.2.12发布并更新电脑，实体/真实选择器链路仍按RD-083待集中。

2026-10-21工作台首增量已随#751固定2e5d1f7合入main（集成59a9034保留公告发布器），#750 Node31及72项输入/双端/protocol一致性通过，原#739构建/Edge22证据复用；RD-082实体待测。任务缓存/dist/原始证据与清理脚本已删，管理worktree已归档，复跑从main源码按下段入口重新生成隔离产物；旧证据不再可取。该阶段未发布/安装，后已随0.2.12发布并更新日常电脑。

2026-10-21电脑工作台首增量：实现6868616，宽屏≥860px左侧导航/双区，窄屏保留紧凑导航；主窗设备卡可拖入，首页最近五文件可发送，收件按最新排序/文字终态。维护入口[desktop-workspace](.agents/skills/linkos-feature-maintenance/references/desktop-workspace.md)，边界与顺序见[Vivo_Experience_Alignment](docs/plans/Vivo_Experience_Alignment.md)。#739前端Node31/TS/Vite/Edge22通过，原生/实体RD-082；未生成安装包或替换日常程序，当前公开0.2.11不因本轮源码改变。复跑先取FIFO，windows目录npm test/npm run build，独占Vite与PLAYWRIGHT_MODULE/LINKOS_BROWSER/LINKOS_UI_URL/LINKOS_UI_OUTPUT运行tests/desktop-shell.check.cjs；夹具明确为测试数据，不做实收证明。Shell右键发送下一步，尚无可用入口。

LinkOS公告入口为/projects/linkos/updates/；GitHub v0.2.11已正式发布首次基准公告（仅正文/原官网下载链接），旧v0.2.10附件保持。后续publish-linkos.py::tool_card必须保留data-project-announcement、linkos-download ID、copy区域公告链接；tests/release-publication.test.py覆盖后续版本保留。官网通用公告/导航源码仅在官网工程，维护与实际范围集中[公告记录](docs/verification/LinkOS_Announcements_2026-10-21.md)。

此前正式0.2.11/code14已发布：ed50e20/#731签名完整包及0.2.10差分通过，#732合入/#733一次发布和公网清单/HEAD及服务器SHA通过。沿用build-release.ps1/package-release.py/publish-linkos.py，Windows预校验用Python -X utf8。准确SHA、限制/清理集中[记录](docs/verification/Release_0.2.11_2026-10-21.md)，真实桌面/手机和安装仍唯一清单；当轮未手动更新日常。

GitHub 手动下载使用 [NuxusAurora/LinkOS Releases](https://github.com/NuxusAurora/LinkOS/releases)。发布前核对远端目标提交的双端版本，按[发布记录](docs/verification/GitHub_Release_2026-10-21.md)核对草稿、附件和公开标签。旧仓库只保留历史链接。应用内更新继续使用官网服务。

此前正式0.2.10/code13已发布，日常电脑已用同一签名NSIS更新：#719必要构建/签名/真实差分、#720合入、#721一次发布与实际安装核对通过，身份/绑定/收件保持。沿用 build-release.ps1、package-release.py、scripts/server/publish-linkos.py；桌面维护须经 standalone-process.py 正常上下文，核对真实EXE/状态与API，避免Codex/MSIX影子路径。用户要求不追加业务回归/AVD，准确摘要及清理见 docs/verification/Release_0.2.10_2026-10-20.md。

0.2.10任务包/差分基线副本/原始证据/编译缓存及服务器暂存/备份已清理，管理worktree已归档并从磁盘/Git移除；复核须按源码重新构建，不引用已删除原始文件。#722保存发布记录，#723仅文字收尾；日常安装、生产数据、正式服务器载荷与实际更新运行基线保留。

图片和视频发送（2026-10-20）：双端首页「发图片和视频」，手机聊天/悬浮胶囊附件同样支持；手机使用 ImageAndVideo，旧系统保持双MIME选择，电脑合并图片及常见视频扩展名。入口/边界见功能维护 references/files.md；本轮只跑媒体入口与选择器聚焦验收，不执行 windows-check/android-check 或其他整套回归。#717已合入main，任务包/原始证据/缓存已清理、worktree已归档，复跑从源码重建，实体仍RD-081集中；记录见 docs/verification/Send_Media_2026-10-20.md。

## 固定身份与正常桌面运行时（2026-10-20）

实现5ccbe80已随#713/e8530a3合入main，#711第一阶段通过；本轮包/原始证据/独占缓存与隔离profile已删除，管理worktree已归档，后续按源码重建。准确摘要/清理及换行核对集中下方专项记录；日常安装尚未替换，实体统一RD-080。

维护/命令/边界集中[正式桌面运行时指导](.agents/skills/linkos-feature-maintenance/references/desktop-runtime.md)，当前阶段与证据见[专项记录](docs/verification/Stable_Device_Identity_2026-10-20.md)。Codex/MSIX可能把逻辑AppData/安装路径重定向到包LocalCache；比较版本或SHA前必须确认物理路径，`GetPackageFullName`无包不足以排除重定向。

默认正式API客户端会转交正常用户桌面上下文；显式测试profile保持隔离。已授权的安装/维护用 `py -3 -B scripts/standalone-process.py --wait --timeout 120 -- <绝对程序路径> <参数...>`，子程序把结果写明确路径，不假设原始启动PID就是最终日常PID；核对实际API PID/EXE与物理数据目录。内部正式启动标记不是用户配置，也不代替目录校验；不自动复制/合并历史不同密钥。

开机已启用Wi-Fi但暂无地址时，每三秒检查延迟启动意图，地址出现后尝试原服务一次。用户关闭会清除此意图，存储/身份/端口错误明确失败，蓝牙不循环重置。实现5ccbe80/#711第一阶段已通过，完整回归与API36入口见维护指导；三天控制器时钟/同版本覆盖安装不代表真实隔夜或下一版本更新，实体统一RD-080。

0.2.9已按用户明确免测授权合入main，任务工作区与构建缓存已清理归档；后续从源码重建，原本地包不再可用。清理/票号见docs/verification/Release_0.2.9_2026-10-20.md。

当前发布0.2.9/code12，含外设扫描入口及电脑当前版本/手动更新；用户明确跳过复测并授权合入main。手机入口为设备→摄像头与麦克风→扫描；第一排扫描/拍照给电脑，第二排开启摄像头/开启麦克风。发布及清理见docs/verification/Release_0.2.9_2026-10-20.md；不将免测交付记为第一阶段通过。

0.2.8本轮包、原始证据和独占缓存/profile已清理，工作区管理归档且磁盘/Git登记移除；#693发布记录已合入，#694仅四文档收尾。后续从同源源码及不可变0.2.8正式载荷重新准备；具体清理范围/逻辑字节和未测项集中[0.2.8记录](docs/verification/Release_0.2.8_2026-10-20.md)。

2026-10-20：0.2.8/code11已发布，含展平及拍照二级扫描界面；实现71028123cbee8fd0e43515b2451ec9580943dcda，#690第一阶段/#691固定c98224d合入/#692一次服务器发布通过。公网两latest/两delta/四HEAD、服务器四载荷SHA及旧0.2.7保持通过，按用户要求省略公网完整下载。准确摘要/限制/清理见[0.2.8记录](docs/verification/Release_0.2.8_2026-10-20.md)。实体RD-069/059/060/066待集中，未手动安装日常、未推送。

0.2.8/code11发布准备：版本71028123cbee8fd0e43515b2451ec9580943dcda包含59c6d4b展平及拍照二级扫描界面。#690第一阶段完整签名包/实际差分与API36扫描更新10＋深色大字1＋横屏1＋真实APK差分1、正式EXE/API通过；真实纸面/OEM/安装异常仍RD-069/059/060/066。准确摘要及发布状态集中[0.2.8记录](docs/verification/Release_0.2.8_2026-10-20.md)。本轮不手动安装日常、不推送；发布后省略公网完整载荷下载。

2026-10-20 展平更新：实现 59c6d4b7d3a3f299d68675b9a3ff0933efcdcc07，入口改为「拍照 → 扫描文档」，大图预览及裁边/展平/增强/重拍工具栏；四角透视、可见平滑曲边自动估计与手动微调。#687 core143、双APK/lint、API36设备10项＋深色大字1项＋横屏1项通过，实际菜单/系统相机及曲边拖动预览已核对。真实纸张/OEM/双端收件仍待RD-069；本轮未发布、未安装日常、未推送。详见[展平记录](docs/verification/Document_Flatten_2026-10-20.md)。

## 0.2.7/code10 扫描已发布（2026-10-20）

版本7584929/#678第一阶段通过；本轮沿用scripts/build-release.ps1、package-release.py --base-candidate <精确公开0.2.6>及唯一server/publish-linkos.py。#680固定4606937已合入main并核对456输入/四载荷，释放后#681一次服务器发布、两清单/两delta/四HEAD及服务器完整SHA通过；用户明确省略公网完整载荷下载，不称公网下载摘要通过。下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.7/LinkOS-0.2.7-setup.exe) / [Android](https://nuxusaurora.cn/updates/linkos/android/10/LinkOS.apk)。准确摘要、辅助命令问题及清理见[记录](docs/verification/Release_0.2.7_2026-10-20.md)。真实纸张/OEM/双端PNG及安装异常继续RD-069/059/060/066，不手动安装日常、不推送。

#682发布记录04c2c78已合入并核对456输入/四SHA。本轮服务器暂存/备份、本地包/原始证据/编译缓存和两profile已清理，管理worktree已归档且磁盘/Git登记移除；原缓存路径不可用。后续从同源源码及不可变0.2.7载荷重新准备，实际清理数量和范围集中发布记录，#683仅四文档收尾。

## 手机文件扫描（2026-10-19）

手机「设备 → 拍照 → 扫描文档」拍照，本地提白/去阴影/灰阶文字与表格线增强，原图和扫描效果可切换、双指缩放/拖动，确认「发送到电脑」使用原文件传输进度。无电脑可先预览；不写相册，扫描页退出清理私有图。输出最长3000像素/600万像素内PNG，不含OCR或可编辑表格。

源码/资源/生命周期与复跑入口见[扫描维护指导](docs/verification/Document_Scan_2026-10-19.md)，授权/解耦约定见[设计](docs/plans/Document_Scan.md)。2026-10-20集成2950e831的#674 core136/两APK/lint及API36设备9+深色大字1、限定解耦通过；准确命令/摘要/历史包装器更正见[本轮记录](docs/verification/Document_Scan_2026-10-19.md)。已随0.2.7/code10发布，真实纸张/OEM/双端收件及实际双指矩阵仍待RD-069集中验收。

## 0.2.6/code9 已发布（2026-10-20）

#668第一阶段通过，复跑继续scripts/build-release.ps1、package-release.py --base-candidate <精确公开0.2.5>和唯一server/publish-linkos.py；实际版本/SHA/命令与未测边界见docs/verification/Release_0.2.6_2026-10-20.md。先FIFO固定候选合入，另票使用既有SSH/aurora-release.lock一次发布并完整下载验SHA。#669固定e14e1a0已合入，#670一次发布及两清单/两delta/四公网SHA通过；可从https://nuxusaurora.cn/updates/linkos/windows/0.2.6/LinkOS-0.2.6-setup.exe与https://nuxusaurora.cn/updates/linkos/android/9/LinkOS.apk下载。旧公开载荷保持，未手动更新日常双端；实体未测范围保持唯一清单。

#671发布记录918ed3b已合入并再次核对449输入/四SHA；本轮包、临时备份、独占AVD/编译/profile与原始证据已删除，工作区已管理归档，旧本地缓存路径不可用。复跑从源码及不可变公开0.2.6恢复精确基线，不能依赖已删除候选；完整清理数量和范围集中本轮记录。#672仅四文档收尾，不重发服务器或安装日常版本。

## 文档右键手机照片已撤回（2026-10-20）

用户要求本功能不保留在main；独立集成源码/脚本已撤销，原拍照运行入口保持。需查阅相关代码时使用`git show codex/document-photo-insert:integrations/document-photo/README.md`，完整快照为`7a3ab1c0280449a380660f66ce884b600d0c9ba0`；维护、原验证和设计同在该分支。该分支保留，不恢复到main、不安装或发布，除非用户重新要求。RD-073为撤回状态，不计默认待测项。原worktree及缓存已移除，不依赖旧构建路径；本次仅静态树等价核对，无新增设备/视觉通过结论，详见HANDOFF。

## 双向媒体剪贴板与小球保存（2026-10-20）

沿用共享剪贴板开关自动同步新复制的图片/视频；Android无焦点仍需点胶囊。小球拖入独立save用途：图片Pictures/LinkOS、视频Movies/LinkOS、普通文件Download/LinkOS。实现e4b7add已随0a89404本地合入，#656/#658适用第一阶段及#659同步复核通过，实体待RD-079；日常安装未更新。准确摘要/清理/合入更正见[本轮验证](docs/verification/Media_Clipboard_2026-10-20.md)，原始产物已删除，按源码重建。边界见[计划](docs/plans/Media_Clipboard.md)、[剪贴板维护](.agents/skills/linkos-feature-maintenance/references/clipboard.md)及[文件维护](.agents/skills/linkos-feature-maintenance/references/files.md)。

先申请同worktree全局FIFO，构建core/Rust/前端、双APK/lint及正式EXE；headless LinkOS_API36/emulator-5580禁宿主剪贴板桥、安装本轮双APK后执行`node scripts/media-clipboard-device-test.mjs --ticket N --owner OWNER --exe <本轮EXE绝对路径>`。可选--python/--ffmpeg明确已有工具。入口使用每轮独立media-clip-<唯一号>/动态端口、CDP9237、实际EXE QR和原生clipboard夹具，自动恢复宿主剪贴板/清测试收件/仅撤销本轮新建可信记录/停止本实例与reverse。全程显式ADB目标；不能与其他桌面/剪贴板测试并行。

本机业务操作：`scripts/desktop-api.py --method POST --path /v1/files/save-to-phone --json <device/path对象>`；返回accepted后GET /v1/files观察终态。旧客户端或超限明确失败，不自动转存旧收件位置。图片32MiB、视频256MiB剪贴板上限，显式save沿用100 GB。当前粘贴引用的私有文件属于运行依赖，不按测试缓存删除；日常安装/发布不在本轮范围。

## 投屏交互与声音（2026-10-20）

#664固定c6a5cdea已本地快进main，#665核对449项规范化内容和Git树一致（31文件仅换行不同），主线清洁。任务包、原始证据/备份、专用AVD镜像缓存及测试profile已删除，worktree管理归档，不能再引用旧缓存路径复跑；准确版本/清理统计限制见专项记录。后续从main重建独立输出，第一阶段结果不代替RD-074–078实体/Explorer/听感；日常版本未更新，无发布/推送。

用户已接受免Root边界；[设计](docs/plans/Interactive_Mirroring.md)、[维护及复跑入口](.agents/skills/linkos-feature-maintenance/references/interactive-mirroring.md)、[实际验证](docs/verification/Interactive_Mirroring_2026-10-20.md)。手机选择可信Wi-Fi电脑，按次系统投屏确认；可选控制/媒体声音。控制须用户在系统启用LinkOS无障碍，API31键盘和富内容须选择LinkOS输入法；不能自动确认设置。电脑镜像画面支持鼠标/拖动/滚动、键盘组合提交，菜单含导航/独立音量/文件目标及取消；黑边/菜单不转发输入。电脑拖入当前MIME编辑器仅表示交给App；手机源App显式分享至LinkOS并点击发送，电脑文件架再原生拖到文件夹。

GET `/v1/mirror`查询能力/音频/批次；`scripts/desktop-api.py`同步input/release/volume/files/cancel-files/deliver/drag，精确id停止复用screen/stop。JSON字段及额度以`protocol/desktop-api-v1.json`和两个mirror协议为准；API不打开系统权限/新采集。旧端继续观看，声音不含麦克风/通话，源App可禁捕，锁屏/撤权终止。

所有测试先FIFO、从独立工作区和输出运行。常规验证：windows下TS/Vite和Node测试，Rust `cargo test --offline --locked`；Android `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --init-script ../scripts/screen-video-stream.init.gradle`。设备仪器/真实TLS桥及EXE参数集中维护指导；EXE须嵌入前端`--features tauri/custom-protocol`并带原生媒体helper，显式test-instance及设备serial。不得覆盖日常状态或把测试APK场景当普通App兼容矩阵。

核心#657第一阶段API31/36及20/600秒实际EXE流程通过；最终集成c0050bf经#662/#663自动与实际镜像/媒体剪贴板交集复验通过，最终桌面遮挡和交付短状态已验；同步main3d146c仅文档且产品输入相同。实体、真实Explorer、Windows输入法、多App/OEM、声学同步及端到端延迟均待唯一清单RD-074–078集中验收；不安装日常版本、不推送或发布。

## 系统相机组件补齐（2026-10-20）

#627用户重新确认UAC后，原scripts/install-camera.ps1注册成功，C:/Program Files/LinkOS/Camera/LinkOSCameraSource.dll实际SHA与已验0.2.5一致，HKLM64本地CLSID的InprocServer32准确指向该路径；此前#623待办已完成。运行时解析的安装旁DLL位于Codex LocalCache等价路径，本次传入其完整实际路径并在提权进程内校验源摘要，避免依赖提权后的路径重定向。准确摘要/命令及清理见docs/verification/Release_0.2.5_2026-10-19.md补记。仅安装/注册核对，不扩大为真实媒体/手机验收通过。

## 0.2.5/code8 已发布、日常电脑主程序已更新（2026-10-19）

本轮818910c含照片复制提示，#618/#619第一阶段通过，#620实际main核对，#621一次发布/四公网完整下载SHA通过；#623普通进程/API0.2.5、原六持久文件/22收件和完整NSIS缓存通过。系统相机UAC返回取消，注册DLL仍为旧版本，后续先FIFO再管理员运行scripts/install-camera.ps1 -Components C:/Users/jacky/AppData/Local/LinkOS并核对Program Files实际DLL。安装主EXE须与签名NSIS内NSS载荷比较，不能与原始delivery的UNK标记EXE直接比SHA；无包探针已否定写错MSIX目录的初步猜测，不删除普通安装的等价路径。完整摘要/更正/下载/清理及未测项集中[本轮记录](docs/verification/Release_0.2.5_2026-10-19.md)。#624发布记录已合入，本轮本地包/原始证据/缓存及服务器暂存/备份已删除，工作区已管理归档；下一次从源码和不可变公开0.2.5精确SHA恢复基线，不能使用旧本地路径。手机未代理安装，实体矩阵保持。

## 照片复制成功提示（2026-10-19）

收到照片且原结果clipboard=true时，电脑成片状态与首次通知显示“已复制图片，可以粘贴”；手动“复制照片”成功后同样提示，失败显示原错误。入口windows/src/peripherals.ts，复用原peripheral_copy_photo，不自动粘贴/发送。复跑先领FIFO，在独立工作区windows运行npm test、npm run build，再启动隔离Vite，以Playwright/Edge执行tests/photo-preview.check.cjs；需LINKOS_UI_URL、LINKOS_UI_OUTPUT、LINKOS_BROWSER和PLAYWRIGHT_MODULE。#615仅前端第一阶段及宽窄截图通过，原生/实体RD-072待集中，未更新日常安装；摘要/清理见[记录](docs/verification/Photo_Copy_Notice_2026-10-19.md)，维护见[外设指导](.agents/skills/linkos-feature-maintenance/references/phone-peripherals.md#照片复制提示2026-10-19)。

## 0.2.4/code7 已发布（2026-10-19）

下载：[Windows安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.4/LinkOS-0.2.4-setup.exe) / [Android APK](https://nuxusaurora.cn/updates/linkos/android/7/LinkOS.apk)。包含拍照实时画面/成片、设备名称同步、任一端操作、聊天等高和更新进度。20fe424/#609第一阶段通过，#611固定bbef337实际main核对、#612一次发布及两清单/两delta/四公网SHA通过；从公开0.2.3差分，旧路径/字节保持。继续使用原build-release/package-release/publish-linkos入口及既有发布锁，不覆盖已发布版本；准确大小/四SHA、准备/读取问题及真实RD-059/060等边界集中docs/verification/Release_0.2.4_2026-10-19.md。 本轮候选/原始证据/缓存和独立工作区已清理归档，服务器正式载荷保持；复跑从源码和不可变下载恢复，不使用旧本地目录。


## 任一端操作（2026-10-19第一阶段通过）

手机设备→摄像头与麦克风可发起“拍照给电脑/开启摄像头/开启麦克风”；任一端可开关剪贴板并同步对端。本轮拍照实时画面按用户已选系统相机集成后，两端photo均自动打开系统相机流程，保留系统共享确认和系统快门；Android系统授权和后台启动限制保留。需要两端更新，本轮尚未安装日常程序。入口、契约和解耦边界集中docs/plans/Single_End_Controls.md及功能维护的phone-peripherals.md/clipboard.md；最终集成157bb2c/#600第一阶段通过，准确失败/摘要及限制见docs/verification/Single_End_Controls_2026-10-19.md；实体待RD-070。

测试先领FIFO全局票；core/Rust/前端、双APK/lint后，显式API36 emulator-5580安装当前APK。先保持相机/麦克风未授权运行ClipboardDeviceTest后再UXSettingsDeviceTest（首屏权限前置），其余AutoPhotoGate/SystemPhoto/FileProviderIsolation/PhoneLayout；之后才授予采集权限做联调。相邻匹配native helper及Rust测试EXE准备后执行`rtk proxy pwsh -File scripts/single-end-device-test.ps1 -Ticket <票号> -Owner <owner> -HostTestBinary <本轮测试EXE> -OutputDirectory <任务独立证据目录> -Serial emulator-5580`；原生文本/敏感/设置另跑ClipboardDeviceTest，系统照片/翻转沿对应仪器。此脚本不安装真手机/修改日常身份，麦克风PCM与准备图像不等于实体声音或Win32图片剪贴板验收。

#604已快进固定53dc35a并核对主线398项输入；本任务包、原始证据、AVD及缓存已删除，独立工作区已管理归档，复跑从main源码创建新工作区/输出并取号，不依赖原缓存路径。详见本轮文字记录；RD-070待集中，日常客户端未更新。

## 设备名称自动同步（2026-10-19第一阶段通过）

两端LinkOS本机名称保存后，经已认证会话自动更新另一端；离线修改在下次连接ready后补发。Wi-Fi用X-LinkOS-Name-Sync请求/回显，蓝牙用可选ALPN；双端升级才有完整实时同步。名称更新不改绑定、公钥、权限或地址，原手机本地电脑别名会被下一次对端同步替换。系统主机名/OEM设备名检测不在本轮。

#580第一阶段及限定解耦通过；实体蓝牙/OEM后台、显示与安装待集中。维护入口、协议、复跑和准确摘要见[可信设备指导](.agents/skills/linkos-feature-maintenance/references/trusted-device-discovery.md#双端改名自动同步2026-10-19)与[本轮记录](docs/verification/Device_Name_Sync_2026-10-19.md)。先FIFO跑core/双APK/lint、Rust及两端构建；模拟器DeviceNameSyncDeviceTest需独立android_name_sync_host桥接、bridge-name.json和显式emulator-5580，后跑配对码/设置名称回归。不要复用普通客户端身份或清除AVD用户数据。

#593已将94c78d9合入main并核对18项输入；本轮测试包、临时脚本、原始日志/截图和专属缓存已删除，独立工作区已归档。复跑需从源码新建工作区和输出目录，继续复用共享工具与依赖；原D:/tool/LinkOS/.builds/device-name-sync-20261019不可取用。实体集中范围为RD-068，日常安装与公开载荷仍未更新。

## 电脑聊天输入栏等高（2026-10-19）

共享`windows/src/chat.css`的`.chat-compose`使用stretch，按钮至少44px高，主窗/浮窗继续复用两行输入与原键盘/禁用逻辑。711846d/#567前端25、TS/Vite及Edge16组通过；修改/复验入口、关键摘要和原生待RD-067边界见[聊天维护指导](.agents/skills/linkos-feature-maintenance/references/chat-bluetooth.md)及[文字记录](docs/verification/Chat_Compose_Height_2026-10-19.md)。复跑从独立worktree/windows执行原Vite配置，相对多入口要求该工作目录；仅前端改动未生成/安装新EXE。

## 拍照实时画面与成片展示（2026-10-19）

电脑“摄像头与麦克风 → 手机拍照”，手机自动打开拍照流程，确认系统共享后，电脑自动投屏窗口显示系统相机；拍照确认回传后自动结束该共享，主窗自动前置并定位最近成片，可打开原图/复制/打开所在文件夹。实时画面需要Wi-Fi；仅蓝牙仍可拍照回传并显示成片，已有投屏或手机声音共享先停止；系统确认的完整屏幕范围包含相机界面及期间其他屏幕内容。原JPEG与无图库写入边界保持。

源码SystemPhotoActivity.kt组合screenVideo，Windows peripherals.ts/photo_preview.rs/Hub::photo_preview；有界本机读取为POST `/v1/peripherals/photo-preview`，JSON仅`id`，使用scripts/desktop-api.py。FIFO内执行windows-check/android-check/android-test-build，浏览器tests/photo-preview.check.cjs检查加载/显示/错误重试/设备切换/窄宽。正式隔离EXE与已boot的API36安装本worktree双APK后，运行 `node scripts/photo-preview-device-test.mjs --ticket N --owner OWNER --lane a --exe <独立EXE> --out <独立证据目录>`；启动器显式test-instance并清理reverse/EXE。仪器PhotoLivePreviewDeviceTest使用实际系统确认、相机、AVC与照片TLS，检查拒绝/方向/显示/取消/精确停止/断连，不代替实体OEM/对焦/Wi-Fi验收。详细约定与限制见docs/plans/Photo_Live_Preview.md及外设维护指导。 最终运行集成4b849be/#606全阶段一通过，实体RD-071待集中；复跑及准确摘要集中docs/verification/Photo_Live_Preview_2026-10-19.md。 #607已合入06116be；本任务包/原始证据/缓存和独立工作区已清理归档，复跑需新建工作区及独立输出，日常安装和公开包未更新。


## 双端更新进度（2026-10-19开发实现）

93e1990在两端原更新页面增加下载字节/百分比和检查、合成、校验、安装准备的原生进度条；USB准备/安装显示不定进度。字段与阶段见protocol/app-update-v1.json及desktop-api-v1.json，维护/复跑入口集中[差分更新指导](.agents/skills/linkos-feature-maintenance/references/package-delta.md#双端进度2026-10-19)。#562/#563适用第一阶段通过，准确命令、摘要、限制及清理见[验证记录](docs/verification/Update_Progress_2026-10-19.md)，真实更新留RD-066/059/060。已随0.2.4/code7发布；后续正式发布继续递增版本/code。

#564已合入main并核对14输入；测试产物与证据根已删除，工作区已归档，复跑新建独立工作区和输出，不依赖旧路径。共享工具/依赖和公开载荷保持。

## 0.2.3/code6 最新功能已发布（2026-10-19）

下载：[Windows安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.3/LinkOS-0.2.3-setup.exe) / [Android APK](https://nuxusaurora.cn/updates/linkos/android/6/LinkOS.apk)。包含悬浮手机通知中心和电脑前后摄像头翻转；实现0793dff，#556两端回归/签名NSIS/实际差分与签名/API36六项/隔离EXE通过，#557实际main核对，#558一次发布及两清单/两delta/四公网SHA通过。差分基线0.2.2，旧路径和字节保持。

继续使用原build-release.ps1/package-release.py/publish-linkos.py，不覆盖已发布版本。共享Nginx片段曾再次丢失LinkOS include，原发布器在首次部署补回，其他配置保持；后续维护必须保留该引用。准确版本/四SHA/大小、准备错误与清理集中[0.2.3记录](docs/verification/Release_0.2.3_2026-10-19.md)。本轮本地候选、缓存、原始证据及服务器暂存/回滚副本已清理，工作区已归档；复跑从源码和不可变下载地址恢复精确基线，不能沿用已删除目录。真实系统安装、通知/DPI和摄像头硬件仍RD-059/060/064/065待集中，macOS等环境。本轮未代理安装或推送Git。

## 手机通知中心（2026-10-19第一阶段通过）

2026-10-22通知球右键“纯净模式 / 详细模式 / 隐藏至托盘”；详细沿用旧receive偏好值。Tauri菜单项必须显式创建并保留资源，避免内联临时项释放后点击无回调；重开/失败/销毁释放。纯净显示未读红点、不自动预览，单击仍可阅读；模式按WebView保存。展开只留×回小球。FIFO后执行Node/TS/Vite及check-notification-center.mjs忠实Channel/资源生命周期回归；范围与限制见[本轮记录](docs/verification/Notification_Mode_Fix_2026-10-22.md)及[通知指导](.agents/skills/linkos-feature-maintenance/references/notifications.md#2026-10-22-通知球右键模式)。

电脑小球以铃铛/未读数呈现手机通知，来信预览八秒；单击进入通知列表，支持原回复/按钮/关闭。聊天位于次级页并显示通知未读，拖入文件继续走聊天发送。系统横幅由浮窗承接。864f9b9/#546第一阶段通过，#549已合入main，未替换日常客户端，实体待RD-065；具体摘要、换行核对更正、失败/限制与清理集中[本轮记录](docs/verification/Phone_Notification_Center_2026-10-19.md)。本任务原始产物/证据已清理，后续按源码和配方重新构建。

源码、状态归属、回归步骤与限制集中[通知指导](.agents/skills/linkos-feature-maintenance/references/notifications.md)。窗口API：`desktop-api.py --path /v1/ui/notification-center`只读可见/逻辑尺寸；POST JSON action=open/collapse/hide只控制本实例窗口，不开启通知同步。浏览器渲染夹具`windows/tests/notification-center-preview.html`只用于隔离验收，脚本`scripts/check-notification-center.mjs`；原生测试须custom-protocol EXE显式--test-instance及独立profile，结束按runtime.json合作退出。

## 已完成任务的安装包、备份与原始证据

按AGENTS“已完成任务的产物清理”执行：验收/交付完成且无人依赖后默认删除本地任务安装包、临时备份和原始验证文件，只保留版本/票号/结论/关键摘要/未测项及删除说明。历史路径不保证仍在磁盘；拍照修复本轮原始目录已于2026-10-19按用户授权删除，准确范围见Photo_Provider_Recovery_2026-10-18.md顶部。活动任务、正式运行/发布及用户数据不按此条自动清理。

## 0.2.2 安装包与差分发布历史（2026-10-19）

下载：[Windows安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.2/LinkOS-0.2.2-setup.exe) / [Android APK](https://nuxusaurora.cn/updates/linkos/android/5/LinkOS.apk)。两端目标目录中的delta.json及from-0.2.1.ldp已上线；客户端按精确基线选择。

该批Windows x64 NSIS与Android同签APK为0.2.2/code5，含独立PhotoFileProvider/UpdateFileProvider；#521验证、#530实际main核对及#531发布/四公网真实下载SHA通过，[本轮记录](docs/verification/Release_0.2.2_2026-10-18.md)保存准确回执。当前正式版本以顶部0.2.3记录为准；macOS按用户决定等待Mac/Xcode环境，未构建或上传。

稳定交付.builds/release-022-20261018/release-final，实际差分checked-deltas，源摘要source-frozen.json，first-stage-proof.json及candidate-checked.json记录验证与载荷。复跑从已提交main准备独立worktree与输出，FIFO后依次调用scripts/build-release.ps1、scripts/package-release.py --base-candidate <公开0.2.1精确候选>、原服务端publish-linkos.py；签名密钥不上传，上传/部署失败停止，不自动重试。旧0.2.1路径不可覆盖。发布前发现共享snippet缺LinkOS引用，现已由原发布器补回；后续维护Aurora共享配置须保留LinkOS include，否则已有下载也会404。自有编译/profile/AVD缓存已移除，58份交付/测试文件保持；管理归档结果见同根cleanup-final.json。Windows差分本次只省约0.25%，APK约完整包0.60%；基线不匹配或损坏仍用完整包，平台签名/系统确认/空闲门槛保留。真实更新与异常仍按RD-059/060，不能用重建代替安装。

## 照片与更新Provider隔离（2026-10-18）

Manifest使用peripherals/PhotoFileProvider.kt、update/UpdateFileProvider.kt独立组件，不可同名FileProvider注册两个authority。原.photo/.update与两个私有路径XML保持。FIFO运行core/双APK/lint及FileProviderIsolationDeviceTest、SystemPhotoDeviceTest，实际双root读写/互拒和照片4项须OK。#516通过；实体RD-063与命令/失败/摘要见[恢复记录](docs/verification/Photo_Provider_Recovery_2026-10-18.md)。正式发布须递增，不覆盖旧0.2.1载荷。

## 当前日常 · 电脑手机式界面（本机0.2.1构建）

用户授权后#511同源release/custom-protocol与原配套APK资源构建/隔离通过，#512已只更新LocalAppData/LinkOS/linkos.exe。普通PID28232已无检查参数，原1绑定、61持久状态和17收件逐字节保持，Wi-Fi服务恢复；组件、卸载器、注册/NSIS缓存不变。原2聊天/1任务属内存历史，已导出私有备份，重启后列表为空；手机离线，未验证重连/活动任务跨页。

实际EXE SHA、前后比较、备份和安全回退集中[部署记录](docs/verification/Desktop_Phone_UI_Deploy_2026-10-18.md)，稳定根.builds/desktop-phone-ui-deploy-20261018。保留delivery/verified-frontend及private/备份，自有编译/profile/worktree已清理。此为本机运行程序更新，版本号仍0.2.1，公开渠道旧包没有覆盖；后续公开发布必须递增版本并重新签名打包。操作先重新核对实际PID及FIFO资格。

## 电脑同手机布局（2026-10-18）

Windows主窗为设备/聊天/设置三个底部入口；设备卡提供发图片/发文件，四个协同入口和同步行均打开独立详情。多台手机时在设备卡切换；聊天/详情右上手机名返回设备页。设置分组打开设备管理、连接方式/名称、双端更新。main.ts/phone-shell.css只管呈现，业务模块挂载一次，切页不自动请求权限或停止任务；send_file可选image只影响系统图片过滤，旧调用兼容。

Windows 设备管理支持开关 Wi-Fi 和蓝牙服务、展开 USB 面板、选择已绑定设备及复制 ID。解除绑定需要确认。已连接设备的通道切换在「设置 → 连接方式与本机名称」。按 FIFO 运行 `scripts/check-connection-switch.mjs` 和 `windows/tests/desktop-shell.check.cjs`。源码及测试范围见[设备管理维护指导](.agents/skills/linkos-feature-maintenance/references/desktop-workspace.md#设备管理)。

更新/验证见[维护指导](.agents/skills/linkos-feature-maintenance/references/ux-simplification.md)，原#506/#507证据集中[开发记录](docs/verification/Desktop_Phone_UI_2026-10-18.md)，本机#511/#512部署见上方。浏览器入口windows/tests/desktop-shell.check.cjs，参数见指导；需任务独占Vite端口/证据目录与FIFO资格。RD-062其余实体场景继续待测。

#508已将23e07fb快进main并核对156输入及升级脚本；原开发worktree和独占缓存已清理。原dev验证EXE/前端在.builds/desktop-phone-ui-20261018保留；日常使用的是上方#512的完整release本地构建。真实图片选择/跨页业务/DPI按RD-062，正式对外包须递增版本。

## 投屏窗口画面占比（开发候选，2026-10-18）

4594ad2让JPEG/AVC窗口按手机画面比例适配，移除底栏/边距，操作栏在画面上方短暂显示并自动隐藏。普通适配窗口原生API36实测99.80%–99.95%，保持完整等比；非同宽高比全屏或手动改变窗口比例仍保留黑边。当前公开/日常0.2.1未替换；后续正式发布需递增版本重新打包签名。

源码、更新约束和入口见[投屏指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md#2026-10-18-电脑窗口画面占比)；票号/373输入/实际载荷/命令和清理集中[本轮证据](docs/verification/Screen_Viewer_Fill_2026-10-18.md)。#502已合入并在实际main核对，管理worktree及本轮编译/AVD/profile缓存已清理；被测载荷和必要证据在上述稳定根保留。复跑先准备新的隔离工作区并FIFO，前端npm test/build及Rust回归、隔离custom-protocol EXE，然后从同工作区构建两APK并明确emulator-5580运行ScreenVideoBridgeDeviceTest；脚本现在量化≥90%而非依赖已移除footer的几何。仪器运动Activity必须在androidTest Manifest注册，不能加入生产Manifest；实体Huawei/DPI/跨屏见RD-061。

## 0.2.1 完整包与差分入口

维护与固定格式见[差分指导](.agents/skills/linkos-feature-maintenance/references/package-delta.md)、protocol/package-delta-v1.json；版本/命令/阶段与实际发布状态集中[0.2.1记录](docs/verification/Dual_Platform_Release_0.2.1_2026-10-18.md)。当前公开渠道为0.2.1/code4，完整EXE/APK与双端差分已发布，#491公网元数据和下载状态/长度通过。随后#494电脑实际自动升级/原持久状态/完整NSIS缓存、#496手机系统安装/原状态/双端重连及消息通过；当前两端0.2.1，详见下方日常记录。

版本同步Gradle、package/lock、Cargo/lock、tauri、phone_update常量/build.rs。FIFO冻结后按原流程构建完整同签候选，并以已发布旧NSIS/APK生成差分；Python差分/发布契约、Rust/Kotlin交叉向量/拒绝、真实双端包逐字节重建/签名、API36 PackageDeltaDeviceTest/UpdateSettingsDeviceTest及隔离正式EXE都须验证。fixture放所属模拟器应用目录并保持应用UID归属，不为读取测试夹具授予产品额外存储权限。

清理通过并提交/登记后，`scripts/package-release.py --candidate <新正式候选> --base-candidate <已核对发布SHA的旧正式候选> --output <全新上传目录> --commit <实现完整SHA> --verification <passing回执>`绑定完整NSIS/APK及两个patch摘要。新增各平台delta.json和from-<base-version>.ldp；原Tauri及Android六字段latest.json保持兼容。沿用既有SSH/发布锁与独立LinkOS脚本，一次部署失败即停止，不用Aurora客户端发布入口发布LinkOS。

发布成功前必须检查两delta.json和两patch HEAD及长度，不能只检查latest或本地文件。nginx白名单与测试入口scripts/tests/update-routes.test.py一并维护；0.2.1已发布包的下载规则窄修复工具及旧配置/六载荷/当前频道约束见差分维护，禁止拿其重发版本或放开其他产品路径。

手机以安装sourceDir重建并保留系统确认；电脑仅用SHA一致的完整NSIS可选缓存，重建后仍Tauri签名/可信版本/空闲安装。0.2.0首次升级使用完整包，新版才支持后续匹配更小的差分。完整包始终保留，差分未节省/基线缺失/校验失败时回退；关闭自动更新/取消不得引出新的完整下载。

## 体验简化开发入口（2026-10-18）

此前电脑四导航与顶部手机选择属于体验简化历史版本，最新布局见上方“电脑同手机布局”。手机权限按功能请求，设置→系统权限可逐项处理；配对统一“配对码”，地址在连接故障排查，离线卡片直接重新连接。收件历史保留打开文件/所在文件夹，通知页可搜索/仅看已开启/批量操作当前结果。入口与边界见[体验简化指导](.agents/skills/linkos-feature-maintenance/references/ux-simplification.md)，该批原证据集中[验证记录](docs/verification/UX_Simplification_2026-10-18.md)。

复跑先FIFO并冻结输入。运行npm test/build、cargo test --offline、Android core:test/两APK/lint；在清洁独立官方API36、明确emulator-5580先执行UXSettingsDeviceTest的firstScreen，再执行该类其余两项与PhoneLayoutDeviceTest、ModuleNavigationDeviceTest、NotificationSettingsDeviceTest。禁止在已授权日常手机执行“未授权”断言或清应用数据。浏览器ux-preview夹具只验证呈现与双目标请求隔离；另以custom-protocol正式前端、显式--test-instance启动检查真实空态/API，隔离输出/状态/WebView，结束精确stop-request清理。

文件API新增POST /v1/files/open（device/id）及POST /v1/files/folder（空对象），使用desktop-api.py原认证，不传任意路径。该实现已包含于上述0.2.1/code4公开包，电脑已于#494安装；功能集中矩阵仍按RD-056–058验收。后续正式版本继续递增版本与Android code并重新打包同源载荷。

## 当前日常：两端0.2.1，手机code4（2026-10-18）

#494实际旧0.2.0签名渠道下载→主窗可见延后→收起空闲安装→自动重启，电脑0.2.1及原状态/完整NSIS缓存通过；准确命令和#493中断在[电脑记录](docs/verification/Desktop_Update_0.2.1_2026-10-18.md)。随后#496用户恢复手机，Huawei同签完整APK经手机系统本人确认安装0.2.1/code4，原安装时间/数据目录/绑定及四偏好保持；原IP变化后应用自行发现新地址，再次冷启2.84秒重连和双向消息通过，未手工改地址或重新绑定。电脑当前普通PID15516（原7676已退出后正常启动），手机恢复设备页，两端Wi-Fi连接；命令/数据/时序/限制见[手机及重连记录](docs/verification/Phone_Update_0.2.1_2026-10-18.md)。后续先新取号、重核实际PID/路径/版本；用户暂缓手机时不得为清理或联测操作手机。登录、异常矩阵及后续网络差分仍待验收。

### #479双端0.2.0安装历史

#479已安装#473正式NSIS/同签APK并核对真实版本、数据保留、系统DLL及原绑定Wi-Fi连接；不再以原.builds/phone-peripherals旧日常EXE作为当前版本。Windows逻辑路径 `C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`，普通PID31904；本次打包Codex运行环境的实际进程路径为 `C:/Users/jacky/AppData/Local/Packages/OpenAI.Codex_2p2nqsd0c76g0/LocalCache/Local/LinkOS/linkos.exe`。手机HUAWEI PLA-AL10/API31为0.2.0/code3。复跑先新取FIFO并重核当前PID/明确手机serial，不能沿用旧票/旧进程号覆盖安装。

安装回执、NSIS与裸EXE三个字节类型标记差异、路径重定向/登录启动未测、原子代理实时手机复查及Windows物理Esc中断范围集中在[本轮记录](docs/verification/UI_Review_0.2.0_2026-10-18.md)。手机设备页已恢复，Windows留在连接页，两端保留运行。未做新的音视频/通知操作或完整自动更新验收；继续按Real_Device_Pending的RD-052–055子项状态执行。

## 自动体验与 Aurora 更新（0.2.0/code3）

第一阶段#473、main合入#474/#476通过，发布工具#475九项回归通过。首次发布404并回滚后，用户明确同意恢复一次，09:27:55Z已发布0.2.0/code3并通过双端HTTPS清单校验；下载入口为[nuxusaurora.cn](https://nuxusaurora.cn/#tools)。准确结果/失败/回执/安装限制见[本轮记录](docs/verification/Automatic_Experience_2026-10-18.md)，维护入口为[自动体验指导](.agents/skills/linkos-feature-maintenance/references/automatic-experience.md)。交付在D:/tool/LinkOS/.builds/automatic-experience-01a14e05/release-473；本轮未替换日常客户端或操作真实手机。实体和下一版本安装按RD-052–055待测。

候选构建：先在设计worktree以隔离CARGO_TARGET_DIR构建两APK和原生组件，再运行 `rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/build-release.ps1 -ApkPath <同源app-debug.apk> -ReferenceApkPath <已验证同签名APK> -NativeDirectory <本轮native> -OutputDirectory <全新候选目录>`。脚本生成完整per-user NSIS/.sig、配套phone-package和delivery；更新签名私钥只从用户受限目录读取，不放入候选或日志。所有自动/设备/安装验收仍先FIFO取号。

电脑连接页“电脑应用更新”显示当前安装版本，支持手动“检查更新”和自动开关；手动命令仍只触发现有固定域签名更新服务，关闭自动更新时发现新版只报告、不下载或安装。GET `/v1/update` / PUT `/v1/update/configuration`继续只提供状态与自动开关，API无任意URL/强制安装入口。手机设置→应用更新提供自动开关、检查及系统安装入口。Android通知访问、手机声音采集和安装确认由系统处理；保留总开关、应用排除及暂停。新能力只在协商过的可信会话自动启用；开发/测试EXE不登记开机启动，测试实例不检查或安装网络更新。

发布：第一阶段通过并提交/登记后，`scripts/package-release.py --candidate <候选根> --output <全新上传目录> --commit <实现完整SHA> --verification <passing回执>`核对签名版本及两端载荷SHA。沿用Aurora已有SSH密钥/known_hosts，上传唯一 `/home/ubuntu/linkos-release-<标识>/`，以 `sudo -n python3 <该目录>/publish-linkos.py <该目录>`发布；部署脚本复用aurora-release锁、独立LinkOS目录、原子清单及下载页，失败保留回执，不自动重试。禁止用Aurora客户端更新脚本发布LinkOS，禁止覆盖Aurora版本目录或操作账号/网关。

旧版首次需手动安装0.2.0；Windows安装后登记当前用户后台启动，后续新版本仅在主窗收起且连续空闲时安装。Android自动检查/下载后仍由系统确认安装。更新默认保留安装目录外状态；普通卸载时用户可显式选择删除应用数据，未实测路径不得声称已验证。

失败恢复：先只读核对七个回滚目标及暂存载荷，保留原manifest字节（包括pub_date）、签名包和上传/备份回执；只更新已验证发布工具与package-sha256。用户明确同意后才以新唯一上传目录执行 `sudo -n python3 <新上传目录>/publish-linkos.py <新上传目录> --resume-staged`；该开关不能覆盖不同字节或已发布版本。就绪等待只重读清单最多20秒，不重新部署；再次失败立即停止。

## 2026-10-18 · 已合入媒体修复的当前入口

#469已将候选8d08c957快进main；本轮仅Git和文档收尾，无重新构建、安装或采集。稳定电脑交付为`D:/tool/LinkOS/.builds/media-lock-audio-20261017-01a14d31/delivery-posix`，准确输入/组件摘要为同根`source-posix.json`与`artifacts-posix.json`，手机保持原434。#465及#467的长时/听感结果和限制见[长时验收](docs/verification/Media_Lock_Audio_2026-10-17.md)，合入及main实际核对见[本轮记录](docs/verification/Media_Output_Merge_2026-10-18.md)。实际普通进程核对仍为PID31604；未来操作重新确认PID，不能沿用旧PID19488或旧final5作为当前版本。系统回归连续观察要求已扩展到120秒，真实PIN锁/深度Doze/撤权及延迟等继续RD-051。

## 2026-10-17 · 媒体修复基础验证入口（final5历史阶段）

该阶段运行delivery-final5（.builds/media-output-recovery-20261017-01a14d31，准确artifacts-final5.json/source-final5.json），手机原434；第一阶段#459、单项实体#460通过，当时普通PID19488。原身份/信任/设置保持，采集停止；只覆盖RD-051记录的持续输出/系统消费者/停止取消断连子范围。后续posix版本与长时结果见本页当前入口，早期失败与证据集中[恢复记录](docs/verification/Media_Output_Recovery_2026-10-17.md)。

更新完整EXE/helper/DLL后，必须用scripts/install-camera.ps1更新注册表实际ProgramFiles DLL并核对SHA，旁置DLL不代表系统在用版本。Bridge自动使用每次32hex随机ProgramData临时帧目录，写图前保护DACL，仅当前用户/SYSTEM/管理员F及LOCAL_SERVICE RX，失败/停止删除自己jpg/pending/空目录，不放宽AppData。源读取最多2MiB、共享READ/WRITE/DELETE并先关文件再解码；禁止恢复会阻止原子替换的文件流。单流输出等待最多34ms，不等待网络。

系统消费者回归先领Windows票，注册匹配DLL/helper，设置LINKOS_FFMPEG后执行cargo test --offline --release --bin linkos camera_frames_reach_system_consumer_and_clean_up -- --ignored --nocapture；当前要求持续120秒非黑、无demux I/O错误和目录清理（早期final5为10秒）。原生verify须实际Start/RequestSample/二维内容/Stop，不能以平面GetTotalLength=0断言空帧；API audio_dropped_packets仅表示有界PCM淘汰，不是播放或音质ACK。普通连接恢复遇旧保存IP已失效时不要强行绑定；使用当前本机地址，备份设置的恢复仅在无活动业务且应用停止时执行。

修复分支尚未合入，原因是main既有他人未提交workbook；main干净后按独立FIFO快进，不推送。持久交付与日志保留，构建缓存/测试profile已清理，后续构建需按run.py环境重新生成独立cargo-target并先确保frontend产物可用。

## 2026-10-17 · 摄像头/麦克风复测入口与当前失败

#444第二阶段在原phone-package-434/delivery-434完成：手机摄像头Wi-Fi输入/HOME30秒/实际rotation1期间传输及电脑停止清理子项通过，Windows虚拟摄像头DirectShow消费者超时待定位；麦克风实际CABLE Output非静音10秒，但独立前台无消费者轮仍“音频输出阻塞”，持续性失败。完整命令、版本/摘要、失败/清理及下一步集中[本轮验收](docs/verification/Camera_Microphone_Real_Device_2026-10-17.md)，唯一状态RD-051。先独立worktree定位media_bridge音频队列饱和；后续修复/新增测试源码重新取号，不沿用444资格。

## 2026-10-16 · 当前系统相机双端已更新

#436已将e006966快进main，实际332输入与#434一致。#437两端已更新phone-package-434/delivery-434，Huawei同签/首次安装时间和数据inode/停止时信任库和偏好保持；电脑普通PID24068身份/信任/配置保持，真实页面正常。用户在实际com.huawei.camera确认“现在清晰，对焦正常”；ADB快门及确认，3072x4096原JPEG送达、PIL完整解码、CF_DIB+CF_HDROP指向实际照片、全部MediaStore图片ID无新增、私有system-photo空且无采集服务。第一张成片仍模糊，未据取景直接认定成片通过；#438用户放稳后重新系统对焦/拍照，实际查看第二张键盘主体清晰，回传/clipboard正常且退出清理通过。**photo系统相机与成片子项通过**；原camera网络流/麦克风/后台及其他集中矩阵继续待测，不将此结论扩大。实现eb2384b；本轮未推送。

证据：`.builds/system-camera-photo-20261016/deploy-437`与`retest-438`，含私有备份、准确APK/配置回执、收件快照/图库与清理记录；隐私资料不提交。

## 2026-10-16 · 系统相机更新与复验入口

实现eb2384bbe872c91a64d6f253f73d5ba62283d22a，基线main98b1218。#431全屏大小/流畅用户确认通过，但取景与成片都模糊，对焦子项失败；两端428保原身份配置更新，照片已送达/图片剪贴板就绪、采集退出，用户随后要求系统相机。新photo入口使用SystemPhotoActivity/TakePicture及单文件FileProvider授权；Camera2实时camera/microphone保持。#434最终两APK/lint/设备10、系统相机取消重拍/90与0旋转/实际TLS照片和图库/临时清理（设备1宿主1）通过；core98及Camera2回归设备1宿主1同源#433。正式custom-protocol配套phone-package-434/delivery-434已保存；332输入source-434.json、artifacts-434.json和系统相机截图在.builds/system-camera-photo-20261016。OEM对焦、回传、相册和原配置仍待真机，不以模拟器代替。限定解耦和主代理复查通过，不推送。

更新入口SystemPhotoActivity.kt、PeripheralActivity.kt的photo分派、AndroidManifest的非导出provider与photo_paths.xml（只开放system-photo私有cache）；PhonePeripherals继续拥有deliver/最终文件清理，协议不变。保存request/peer/唯一文件和待处理结果供重建；返回后仅同peer且原photo仍active可发送，断连/取消/失败撤销URI并删除该次文件；拒绝共享camera正在占用时同时开系统相机。调用真实ACTION_IMAGE_CAPTURE+EXTRA_OUTPUT，不用缩略图data，保留JPEG/EXIF（Windows原生剪贴板已有方向应用）。系统应用UI/硬件对焦由厂商负责，图库是否额外保存必须实测，不承诺OEM行为。用systemPhoto=true/cancelFirst=true与LINKOS_SYSTEM_PHOTO_CANCEL_FIRST=1运行PeripheralBridgeDeviceTest+android_peripheral_host；不传systemPhoto保留直接Camera2服务回归。

## 全屏相机候选运行（2026-10-16）

全屏相机实现 f02228f62638c4883977a17a137519695c0d1b8a：第一阶段#428两APK/lint、8项设备测试、实际Camera2横竖屏全屏尺寸/旋转/HOME返回/拍照TLS与图库及临时清理（设备1/宿主1）通过；core98沿用同源#425，配套custom-protocol正式包已构建。428桌面页面检查因用户Esc停止，仅复用同源425页面证据。原生服务/协议/原JPEG与绑定配置不改；centerCrop仅本地取景，系统栏退出恢复。使用ios-hig-design/avoid-ai-design落实满屏画面、48dp操作与88dp快门，限定解耦及主代理复查通过。实体全屏视觉/流畅、横竖屏、快门/停止及系统栏待复验；原RD-051网络camera/麦克风矩阵仍待测。证据与摘要在.builds/camera-fullscreen-20261016（source-428.json329项、artifacts-428.json、portrait/landscape-428.png）；不推送。

## 当前两端已更新且直接取景实体通过（2026-10-16）

#423已完成USB同签phone-package-417覆盖，当前APK cb6992…/电脑delivery-417 PID29788，原绑定配置保留；用户确认取景流畅，真实照片/剪贴板格式/图库和临时清理通过，已无CaptureService。准确回执见相机记录开头；此前“手机未更新”等段为历史。应用内打开/快门可按用户授权ADB操作，系统特殊权限用户处理。新增全屏UI由新设计实现后重新测试，不用#423小尺寸UI结果代替新UI验收。

## 当前两端版本暂不齐：等待USB（2026-10-16）

main72fcb4c/实现94a6d87已合入、328输入核对通过。电脑delivery-417已更新/实际页面正常，普通PID29788、原配置保持；手机ADB缺失，未安装直接取景版，仍phone-package-407。USB恢复后另取真机票：`.builds/camera-preview-performance-20261016/retest-421/phone-check.py preflight`成功后才运行同目录`deploy.py phone`，目标明确3EV0225618004634；脚本使用phone-package-417，保留原数据。不要再次运行本轮已完成desktop覆盖（备份目录已存在）；原手机Wi-Fi暂显示离线，恢复后实际认证再验。#421中断原因与证据集中相机记录开头，禁止以旧手机结果关闭RD-051。

## 直接取景候选运行入口（2026-10-16）

94a6d87第一阶段#418通过，下一真机版本用`.builds/camera-preview-performance-20261016/phone-package-417`及`delivery-417`（正式custom-protocol），10项摘要artifacts-418.json。CameraPreviewOutput负责原生输出与consumer lease，LocalCameraPreview处理平台方向和可见性；CaptureService保持原确认/照片/网络流。RD-051仍待用户确认实体取景连续性/实际快门，详见相机记录开头；没有合入/部署回执前不把候选写作当前日常版本。

## 当前有效日常组合（2026-10-16）

main74403de，相机实现c3317d5；手机phone-package-407，电脑必须使用delivery-411（稳定根`.builds/camera-preview-performance-20261016`），**禁止部署delivery-407电脑包**。直接Cargo需`--features tauri/custom-protocol`，`--release`本身不保证正式页面；详情[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)。#412普通PID29104窗口/原绑定Wi-Fi与身份配置已核对，手机无采集；第二轮相机CPU与体感/快门仍待新真机票，电脑API启动不代替页面验收。

## 相机第二轮复测入口（2026-10-16）

最新候选c3317d5，LocalCameraPreview绘制阶段方向变换，PeripheralActivity去重元数据，CaptureService保持照片/网络方向和位图归属。第一阶段#407及实体#404失败/#405诊断见[相机记录](docs/verification/Camera_Preview_Performance_2026-10-16.md)；稳定产物`.builds/camera-preview-performance-20261016/{delivery-407,phone-package-407}`，不要混用原delivery/phone-package。RD-051失败待复测，实际部署/采样先取新真机票，手机每次确认由用户完成。

## 当前真机版本与相机性能待查（2026-10-16）

普通电脑已更新为API实现baca94a/main631e822的完整组合，PID21816；手机保留本轮main-dual构建APK，摘要见其artifacts.json。#398已确认绑定配置及实际消息/文件/照片/目录子范围，拍照整机卡顿失败待诊断；原目录共享已恢复关闭、无活动采集。精确回执及恢复入口见[本轮补充](docs/verification/Main_Dual_Deploy_2026-10-16.md#398-后续真机与拍照卡顿反馈)，后续测试另取号，不复用已failed的#398资格。

## 最新main日常双端与复验入口（2026-10-16）

日常组合已更新为main1a34413完整构建，普通EXE固定路径保持；Huawei同签同版覆盖且原绑定配置保持。准确APK/EXE/helper/DLL摘要、旧版备份、#390第一阶段及#391局部真机证据见[部署验收](docs/verification/Main_Dual_Deploy_2026-10-16.md)。输出根.builds/main-dual-deploy-20261016；不要拿旧版同版本号识别实际内容。继续集中验收先补必要本机API、验证并另取真机票，系统确认仍由用户操作。

## 手机升级与投屏恢复旧工作区释放（2026-10-16）

phone-app-update与screen-recovery-fix两个旧checkout已管理归档；按旧工作区名称及原相对路径保全的APK/报告/测试回执位于`D:/tool/LinkOS/.builds/old-worktree-release-20261016/phone-screen-preserved/`。原发行组合、截图、日志、备份仍在各自`.builds/phone-app-update-20261011`与`.builds/screen-recovery-fix-20261011`，不是最新main交付包。历史命令中的C盘worktree路径已退役，未来复跑从当前main准备隔离环境并调整路径/重新取号；本次不触发复跑或部署。精确摘要、归档及恢复信息见[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天已归档phone-app-update与screen-recovery-fix2026-10-16)。

## USB升级API31旧工作区释放（2026-10-16）

原codex/usb-update-api31 checkout已管理归档，分支/提交保留；旧ignored dist/gen和实例回执按原相对路径保存于D:/tool/LinkOS/.builds/old-worktree-release-20261016/usb-update-api31/preserved。原APK/EXE、截图、日志、命令与备份仍在D:/tool/LinkOS/.builds/usb-update-api31-20261011及usb-deploy-20261011-01a12e5c，97文件摘要保持。历史commands/run.py硬编码旧C盘工作区，后续复跑需按实际工作路径调整并重新取号；当前归档不触发复跑、部署或设备操作。详见[释放补充](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天后续完成usb-update-api31)。

## 后台换网历史证据位置（2026-10-16）

原 seamless-network-recovery 工作区已管理归档，目录/Git登记移除。必要文件迁至 `.builds/old-worktree-release-20261016/seamless-network-recovery-preserved`，原相对路径保持，包括 `.builds/seamless-network-recovery-20261012`、`.builds/background-retest-20261013` 与 `android/*/build` 的产物/报告。189项摘要、恢复及命令路径调整见[本轮记录](docs/verification/Seamless_Network_Recovery_Archive_2026-10-16.md)；再次构建/测试从当前main或恢复源码执行并取新票，不直接执行旧辅助命令或替换日常安装。

## 旧worktree释放结果（2026-10-16）

screen-background-fix已由所属聊天#369管理归档，保全产物/报告及路径集中见[本项释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天后续完成screen-background-fix)。原D盘APK/日志/rollback保持，新增报告在`.builds/screen-background-fix-20261011/worktree-preserved-20261016/`；历史命令的旧root仅作证据，以后明确复跑须调整为最新main的可用隔离工作区并重新取号。本次不执行旧测试或部署；下方14个是首次盘点历史。

#358已移除普通pairing-key worktree并核对磁盘/Git登记；348份必要产物/证据迁移且SHA一致，扣除保留副本净释放约1.71GiB。14个管理worktree逐个被跨聊天归属拒绝，仍保留约1.33GiB（不含共享链接目标），须由所属聊天归档。Windows长路径残留已清理，分支/提交和共享工具保持。旧pairing-key产物路径现指向`.builds/old-worktree-release-20261016/pairing-key-preserved/`，原相对路径不变。完整回执与限制见[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md)；#359只文档收尾，未部署/推送。

## 三个旧分支已合入main并清理（2026-10-16）

#354候选6f98c9e已快进main，实际320运行/测试输入匹配，三旧分支完整历史均包含。#355回收本轮约4.51GiB独占中间缓存，APK/日志/摘要/截图保留；本轮管理worktree已归档，磁盘/Git登记移除。#356只文档收尾，第一阶段证据与失败/视觉限制见[整合记录](docs/verification/Legacy_Three_Integration_2026-10-16.md)；第二阶段RD-036/037/038/041/042/046仍待用户集中真机测试。未部署/推送；其他旧worktree和历史证据保持。

## 三个旧分支整合复跑（2026-10-16）

当前整合版本、精确产物/命令/失败与证据见[整合记录](docs/verification/Legacy_Three_Integration_2026-10-16.md)。胶囊单击同步复用原共享授权/ACK、短暂真实焦点；手机拍照只临时缓存不写相册；完成提示淡出，收件定位保留8秒及hover/focus。测试走独立输出与FIFO，API36B headless/read-only，先完成PermissionSetup同等测试权限再仪器；等待构建进程成功结束再安装最终APK。test-instance启动debug EXE隔离标准流，不更改日常实例。真机只维护RD-036/037/038/041/042/046受影响子范围；旧构建与旧票不能当作当前版本验收。未发布/部署/推送。

三支已依次同步、复验并合入：#334 b3c2770、#338 59ccd77、#345 faab4b1；第一阶段通过，真机/原生验收仍按RD清单。#346回收约5.92GiB本轮独占中间缓存，161份保留证据SHA一致。三个干净且已合入的管理worktree因跨任务归属拒绝归档，仍保留；通知同步未操作，不推送或部署。当前产物路径、复跑限制及完整回执见[收尾记录](docs/verification/Sequential_Branch_Integration_2026-10-16.md)。

## 手机设备优先布局（2026-10-16第一阶段通过）

#341已将最终候选e89108d快进main；main实际140输入字节相同，gradlew.bat仅LF/CRLF差异。原设计worktree已管理归档、D盘任务缓存及宿主副本已清理，后续从最新main新建隔离worktree复跑；历史commands/中的WORK路径需按新工作区调整。APK/截图/日志继续保存在下述D盘稳定根；不自动替换日常手机，实体场景按RD-049集中测试。

手机入口调整为设备/聊天/设置；添加电脑和设备卡片进入既有绑定/详情，设备页提供图片/文件及协同入口；剪贴板/验证码、通知、自动接收、本机名称、通道、后台和权限在设置维护。外设/共享文件夹按section分区，投屏默认当前可信连接；跨页保留活跃媒体停止。尚未安装日常手机。

源码MainActivity及ui/PhoneLayout.kt（含共享PhoneTheme）、ChatScreen.kt、PairingScreen.kt，功能Activity继续拥有系统授权与清理。计划docs/plans/Phone_Device_Layout.md，维护references/modules.md，证据docs/verification/Phone_Device_Layout_2026-10-16.md。最终#339两APK/lint0/API36UI24通过，同源core98与实际TLS外设设备1/宿主1沿用#337，浅深/窄大字/横竖实际IME沿用同UI#335；产物/截图/日志D:/tool/LinkOS/.builds/phone-device-layout-20261016。复跑取FIFO，在所属worktree构建core/test APK/lint，运行ModuleNavigationDeviceTest、PhoneLayoutDeviceTest、DeviceNameDeviceTest及PeripheralBridgeDeviceTest；后者先进入共享文件夹分区，再开SAF。真实动作/多电脑/媒体跨页停止/OEM只维护RD-049，不以空态或编译作通过。

## 已完成收件的文件位置入口（2026-10-16）

完成卡片“打开文件位置”或Alt+O/Enter只提交device/id，由Business.files读取原实际路径，再在blocking worker调用Shell；改默认收件目录不重定向旧任务。未完成/发送/无路径隐藏，移动删除明确报错。同步实现7c85a80，#340证据/运行入口与原生待测边界见[整合记录](docs/verification/Receive_Location_Integration_2026-10-16.md)。

## 胶囊扁平化当前复跑入口（2026-10-16）

当前绘制为24dp左右可见面/44dp触区，保留字体缩放、边线Drawable和原几何。复跑需先取号、隔离两APK并给专用AVD授悬浮测试权限；几何/边线14项及实际四边/草稿步骤与产物见[整合记录](docs/verification/Island_Slim_Integration_2026-10-16.md)。非焦点悬浮窗用dumpsys Window Frames定位，不把uiautomator未列出当作未显示。

## 功能隔离整合复跑（2026-10-16）

当前目录信封4096字节/next分页；Android保持main500ms实例owner及采集所有权，Windows reader/writer与blocking worker分别拥有资源。历史65536/60000大页及250ms app策略已替换。详见[整合记录](docs/verification/Feature_Isolation_Integration_2026-10-16.md)。

## 通知同步与操作（2026-10-15）

手机主页面「通知同步」开启总开关、手动授予系统通知访问并选择应用；Windows「通知」选择可信手机并开启。回复、原通知按钮与关闭只在通知仍有效且手机解锁时提交。设置默认关闭；操作未确认不自动重试。实现入口、契约、系统适配与测试见[通知维护指导](.agents/skills/linkos-feature-maintenance/references/notifications.md)，设计见[Notifications](docs/plans/Notifications.md)。第一阶段已通过，准确票号/命令/产物/失败和视觉边界集中[通知证据](docs/verification/Notifications_2026-10-15.md)，真实应用/OEM/锁屏/系统横幅按RD-048待用户集中真机测试；未部署日常两端。 #325已合入main，原设计worktree已管理归档；复跑从当前main新建隔离工作区或恢复归档，并调整历史命令路径。保留产物/日志在 `D:/tool/LinkOS/.builds/notification-sync-20261015`，自己的Cargo目标及测试profile已删除；验收debug EXE需要当前工作区Vite1420，不替代完整发行组合。

电脑操作优先使用 `scripts/desktop-api.py --path /v1/notifications`；配置 PUT `/v1/notifications/configuration` 用 device/enabled；操作 POST `/v1/notifications/action` 用 device/id/revision/action/text。必须从当前快照取准确标识；回执submitted仅指手机系统接受，不表示业务消息送达。沿用原DPAPI/loopback授权，不输出令牌或通知正文。

2026-10-15旧投屏JPEG/v2失败候选及旧整合merge已清理，勿按历史workbook恢复它们用于构建；当前正式投屏以main为准。三个未合入分支的后续同步/复验条件及遗留文档收尾见[工作区收尾](docs/verification/Worktree_Closeout_2026-10-15.md)。

2026-10-15 已回收旧耳机构建的中间缓存；顶层发行文件与备份保持，后续重新编译会重建缓存。路径、摘要和保留原因见[清理补充](docs/verification/Cache_Cleanup_2026-10-13.md#2026-10-15-补充清理)。

## 共享耳机用户验收状态（2026-10-15）

用户自行测试后明确确认通过；RD-047本次间断问题已按用户反馈关闭，已有实现在main，本轮仅文档收尾。反馈来源、未提供的新版本/时长明细和扩展矩阵边界集中见[专项补充](docs/verification/Shared_Audio_Matrix_2026-10-13.md#用户自行验收补充2026-10-15)。#312失败及下方复测说明保留历史；后续仅在新问题或明确扩展验收需求时另取测试票，不因旧失败自动启动修复或重测。

## 共享耳机双向长时与后台真机测试（2026-10-13）

当前分项以[RD-047](docs/verification/Real_Device_Pending.md)为准；#312实际命令、产物/设备摘要、三段时长、听感失败与受控锁屏补测集中[双向长时记录](docs/verification/Shared_Audio_Matrix_2026-10-13.md)。日常组合保持，最终共享已停止，普通应用留运行。复测先取新FIFO票、显式Huawei serial、保存原身份/配置和摘要；电脑控制使用`scripts/desktop-api.py`的音频API，测试旋律用既有helper明确render端；换方向先精确id停止，再配置和由手机开始。

持续PCM供音须在独立播放线程，API/ADB状态读取不得阻塞供音。锁屏检查同时验证实际休眠与本地媒体播放，不能仅依据分段名称或计时；被唤醒或停媒时记录条件变化并另测。声音质量由真实听感确认，与同会话持续性分开判定，不从听感估计推导传输丢包率。观察器原始命令留本轮证据目录、绑定已结束#312，复跑须重新绑定新票，不能直接沿用旧资格。源码职责仍见[共享耳机维护](.agents/skills/linkos-feature-maintenance/references/shared-headphones.md)。

## 共享耳机连续音乐修复（2026-10-13）

Windows入口`windows/native-camera/shared_audio.h`：48k立体声PCM16短分片在采集适配层组为7680字节/40ms，四包确认窗口与协议不变。明确虚拟render端并取得FIFO后，原生构建使用`scripts/build-media-bridge.ps1 -OutputDirectory <独立输出>`；将同源helper放在Cargo测试EXE旁，设置`LINKOS_AUDIO_ENDPOINT`，执行`cargo test --offline --manifest-path windows/src-tauri/Cargo.toml --bin linkos native_sender_continuity_with_delayed_ack -- --ignored --nocapture`，同时执行既有静音与原生Stream故障回归。比较连续音频时长，不能仅看峰值。准确命令/版本、#308结果与组合发行包在[连续音乐证据](docs/verification/Shared_Audio_Continuity_2026-10-13.md)，真实音乐听感只维护RD-047。EXE和手机输入未变时可保留已验EXE/APK，配套新helper后须做实际组合冒烟；本轮delivery目录为该记录的resume-01a137cb/delivery。

当前普通电脑运行固定`.builds/phone-peripherals/cargo-target/release/linkos.exe`（EXE e83d9ab7、helper6bb5c493），原绑定与连接偏好保持；Huawei APK仍同签名c2417111。电脑capture已通过API配置Realtek；手机“共享耳机→手机→开始共享”由用户发起，结束可用API按当前id停止。本轮#310旋律听感与停止子范围通过，分享现已停止；其他媒体/方向/后台矩阵见RD-047。构建target已清理，复验需重新构建并取号；稳定发行组合和原始证据保留上述delivery目录。原desktop-audio-api worktree已于2026-10-16由所属聊天管理归档；旧windows/dist及src-tauri/gen文件现位于`D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565/archived-worktree-files-20261016/`，保持原相对路径。既有发行组合/日志/私有备份未搬动；复跑需从当前main隔离工作区或恢复管理快照后按当前规则取号，不能直接沿用已删除的旧cwd。回执及恢复边界见[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#desktop-audio-api-所属聊天归档完成2026-10-16)。

## 电脑 API 旧工作区归档及历史文件删除（2026-10-13）

原 `desktop-local-api` checkout 已管理归档；曾保存的 182 个历史文件（343.28 MiB）已按用户要求全部删除，原 `.builds/desktop-local-api-20261012` 保存目录已不存在。原辅助命令、测试宿主、APK/EXE、调试符号及原始验收备份不可从该目录复用。当前入口仍是 main 的 `scripts/desktop-api.py` 与已提交维护/协议指导；后续按源码重新构建并取号验收。源码归档、摘要清单和删除回执见[归档记录](docs/verification/Worktree_Archive_Desktop_Local_API_2026-10-13.md)，Git 归档不包含这些已删除的 ignored 原文件。日常程序继续使用主目录安装路径。

## 当前后台换网部署与复测（2026-10-13）

Huawei API31已ADB同签名覆盖0f0e2289 APK，普通电脑仍fe66c42f API EXE。#266真实后台两轮Wi-Fi/个人热点往返及双向消息子范围通过，具体计时、版本/命令/证据与剩余边界集中[复测记录](docs/verification/Background_Network_Retest_2026-10-13.md)，状态只维护[真机清单](docs/verification/Real_Device_Pending.md)。电脑内嵌升级APK未重打包。复跑先FIFO，保持原绑定，手机开启后台胶囊与目标个人热点，电脑API临时关闭产品蓝牙后核对实际TCP/新认证/消息与60秒稳定，结束恢复原网络/通道。53317启动失败先只读核对端口所属，不能擅自结束无关程序；本轮用户明确授权结束占端口的WPS云服务。以下日期段落按各轮历史理解。

## 后台换网发现出口（2026-10-12）

Android入口`pairing/TrustedDiscoveryRoutes.kt`/`TrustedDeviceClient.kt`，约束见[可信发现指导](.agents/skills/linkos-feature-maintenance/references/trusted-device-discovery.md)。先FIFO：core与双APK/lint后，在官方B明确`emulator-5582`、用户已解锁且AndroidWifi有IPv4时运行`TrustedDiscoveryNetworkTest`（5），再按`scripts/pairing-key-device-test.ps1`补齐隔离宿主动态TCP reverse执行`PairingKeyDeviceTest`。都不能替代Huawei并存STA/AP/VPN后台真机。命令、源码/产物SHA、失败/清理集中见[证据](docs/verification/Seamless_Network_Recovery_2026-10-12.md)。生产电脑操作用`scripts/desktop-api.py`；热点名称为用户确认的“末光的移动设备”，不使用Computer Use。

电脑本机API第一阶段#249/#250通过，#253已部署fe66c42f普通EXE，手机生产代码未改：契约`protocol/desktop-api-v1.json`，入口`local_api.rs`/`desktop_control.rs`，调用`scripts/desktop-api.py`。普通启动在`%LOCALAPPDATA%/dev.linkos.desktop/local-api.json`发布动态地址/当前用户DPAPI加密令牌；测试实例在各自`state`发布。`rtk proxy python -B scripts/desktop-api.py`默认GET `/v1/status`；GET `/v1/chat`读取确认状态，PUT `/v1/channels/wifi`或`bluetooth`用JSON `enabled`控制通道，POST `/v1/chat`用`device`/`text`向既有可信设备发消息。Python调用`call(state_dir,method,path,body)`避免命令行JSON转义；客户端无代理/重定向/自动重试，令牌不打印。首版不提供配对、撤销、权限修改或采集。标准回归/平台桥/实际发行EXE验证方法见[维护指导](.agents/skills/linkos-feature-maintenance/references/desktop-local-api.md)，准确命令、摘要、失败及局限集中[验证记录](docs/verification/Desktop_Local_API_2026-10-12.md)。

2026-10-12日常两端已覆盖完整换网发现发行包：电脑仍运行固定`.builds/phone-peripherals/cargo-target/release/linkos.exe`，电脑该轮发行来源为API实现`13c860c`（其历史保存文件已按用户要求删除）；手机仍`.builds/trusted-discovery-deploy-20261012-01a12f6e/phone-package/LinkOS.apk`（61bf93e）；完整摘要、原身份/数据核对、#239–244及复测步骤见[部署诊断记录](docs/verification/Trusted_Discovery_Deploy_2026-10-12.md)。#244已通过产品UI移除手机旧c530记录、保留有效e1记录；冷启后Room/界面均1台电脑且蓝牙原认证恢复，电脑原身份/手机权限保持。后续#253前台切网消息/两端各1条通过，后台开启后切热点仍失败；完整无感恢复/小文件/OEM矩阵继续待修复复测，最新证据见[API及切网记录](docs/verification/Desktop_Local_API_2026-10-12.md)。再次重复时先取号比较每条记录与生产SPKI，不能按名称/IP合并不同公钥；离线移除旧电脑记录时不撤销当前电脑的有效手机绑定。下方历史段落中的“未部署/当前”仅指对应批次，当前真机状态统一见RD-045。

## 原编号发现与自定义名称（2026-10-12）

实现7b915ca，第一阶段#234通过，源码已按FIFO合入main，准确合入回执见下方验证文档；未替换日常客户端或实体手机。运行入口：手机“连接→连接设置→手机名称”，保存后下次认证同步到电脑；电脑“连接→连接设置→电脑名称”，保存用于新绑定；手机已绑定电脑“详情→设备名称”仅改本机显示名，保持原身份和权限。合法名称限制沿用1–64 UTF-8字节/无控制字符，错误输入提示缩短为单行。

协议`protocol/trusted-discovery-v1.json`、Windows `trusted_discovery.rs`/`device_name.rs`/`session.rs`，Android `TrustedDeviceClient.kt`/`TrustedDiscoveryProtocol.kt`/`PairingController.kt`/`TrustDatabase.kt`及组合层`LinkApplication.kt`。职责、兼容、维护与取消路径见[专用指导](.agents/skills/linkos-feature-maintenance/references/trusted-device-discovery.md)。UDP53318是公开编号查询，回复源地址为候选，不携带名称/绑定凭据；TCP接受当前物理LAN地址并使用原DPAPI身份，认证成功才保存新地址。仅可达LAN/热点，不支持互联网中继；已连接蓝牙不会自动被Wi-Fi发现替换，投屏仍须Wi-Fi及每次系统确认。

复跑先FIFO取号，再从最新main创建或复用可用设计worktree并隔离输出。标准npm/cargo/Gradle、`PairingKeyDeviceTest`与名称/认证/迁移仪器命令、实际来源与产物SHA集中见[验证文档](docs/verification/Trusted_Device_Discovery_2026-10-12.md)，不重复维护第二份。官方API36 B目标必须显式`emulator-5582`；2026-10-13原两APK、调试EXE、日志/截图/命令及私有回滚备份已迁移至`D:/tool/LinkOS/.builds/trusted-device-discovery-20261012-preserved`，产物分别位于`outputs/android/LinkOS.apk`、`outputs/android/LinkOS-test.apk`、`outputs/windows/linkos.exe`。旧worktree管理归档及恢复信息见[归档记录](docs/verification/Trusted_Device_Discovery_Archive_2026-10-13.md)；历史命令/JSON的旧路径仅记录当时环境，重跑须调整为当前可用工作区。测试EXE显式`--test-instance <独立id>`，仅loopback动态端口；10.0.2.2 SAN只用于AVD测试实例。发行/USB升级需按既有build-phone-update入口重新准备完整包；本轮debug EXE不能作为正式升级交付。

真实Huawei热点、换网/跨物理网卡、旧IP回退、Wi-Fi关闭/蓝牙、停止/身份失败/OEM及名称显示矩阵统一[RD-045与继承项](docs/verification/Real_Device_Pending.md)待用户集中验收。首次部署保留原Keystore/DPAPI与信任，不以重绑或清数据绕过恢复验证；记录实际手机错误和网络条件，不将旧IP推断写成已经证实的真机根因。

## 热点换网与最新真机结果（2026-10-12）

集中#230确认Huawei诊断APK/原普通0.1.1 EXE的拔USB真实LAN混合使用>10分钟、Home/其他App各>60秒及全屏子范围；热点切换后Wi-Fi未恢复，票按failed释放。来源/摘要、范围与复测入口集中见[本轮记录](docs/verification/Real_Device_Acceptance_2026-10-12.md)，状态以[唯一真机清单](docs/verification/Real_Device_Pending.md)为准。精确fps/端到端延迟、独立停止释放、重新授权、锁屏及外设剩余场景未测。

已有server_id是固定公钥SPKI摘要，IP是可变路由；此次真机仍用旧部署版，主要使用已保存端点与启动时监听。上节新版源码已加入按原编号发现与动态监听，尚未部署/复测此Huawei组合，不承诺当前日常版自动换网成功。更换网络后的复测先取号，保留原绑定并核对实际手机/电脑地址和认证状态；蓝牙不能用于只支持Wi-Fi的实时投屏。

## Huawei切后台投屏断开（2026-10-11）

本机用户将“设置→应用和服务→应用启动管理→LinkOS”从自动管理改为手动管理后恢复；允许后台运行，厂商启动管理与Android电池优化白名单分别检查。当前手机已同签名覆盖0.1.1/code2诊断APK，普通电脑未替换。诊断源/边界及后台30秒回归入口见[投屏指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)，实际首因顺序、#227/#228及当前产物SHA集中见[本轮记录](docs/verification/Screen_Background_Diagnostics_2026-10-11.md)。完整真机项目仍按RD-043集中验收。

日志私有路径`files/screen-session-diagnostics.json`，最多32项、不含画面/身份/地址/异常原文；明确真实serial后只读`adb shell run-as dev.linkos.app cat`。常规停止、投影结束也会有清理事件，先看最早非主动关闭错误，不能把后续projection_stop或encoder发送失败当首因。系统设置由用户确认，保持每次投屏系统授权，不自动恢复采集。复跑先领FIFO，不重启ADB、清数据或操作他人设备。

## USB升级API31兼容修复（2026-10-11）

实现6d5b797，#221第一阶段通过，#222固定候选2a9b0be已快进main；兼容实际Huawei Android12包级firstInstallTime和API36用户块，当前用户优先，兼容包级只读首个用户块前，不读取其他用户的安装记录。源码入口/约束见[升级维护](.agents/skills/linkos-feature-maintenance/references/phone-app-update.md)，准确回归/完整EXE、部署和失败更正见[本轮证据](docs/verification/USB_Update_API31_2026-10-11.md)。构建来源为D:/tool/LinkOS/.builds/usb-update-api31-20261011/cargo-target/release，#223已部署三个release文件到固定D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release；EXE为76856e916490c39d7dc3eb90b089e527481309f7567625c057633a51da85a35b，普通PID21636正常环境响应。配套APK仍为D:/tool/LinkOS/.builds/phone-app-update-20261011/phone-package/LinkOS.apk，已通过产品按钮升级真实Huawei至0.1.1/code2并启动，原包数据和信任摘要保持。RD-044实际认证、硬件/异常/视觉矩阵继续待用户集中验收。

复跑从codex/usb-update-api31所属worktree先取FIFO，运行commands/run.py check/release（命令副本在上述证据根保存）；CARGO_TARGET_DIR用独立cargo-target，LINKOS_PHONE_UPDATE_PACKAGE指向已核对的固定phone-package，已有CARGO_HOME/RUSTUP_HOME只读工具复用。实际升级回归沿用scripts/phone-update-device-test.mjs，明确ticket/owner、新EXE、旧APK和专用emulator-5582；调用方负责自有AVD启动/关闭，不能将该票当作实体USB成功。再次部署/真机操作另取票，保留生产身份与原数据；当前手机同版不会提供安装，不为重跑降级或清数据。原绑定连接页尚未显示已连接，后续持票核对当前LAN/电脑通道和原可信地址再做认证与收发验证。

## USB 手机升级入口（0.1.1，初版实现与历史证据）

连接页“手机应用升级”自动检查用户授权的唯一USB手机并传送配套APK，显示“安装新版”；点击后同签名覆盖dev.linkos.app，保留数据，拒绝同版/降级/目标或当前Android用户变化。首次在手机开启USB调试并信任电脑；系统确认由用户完成。配套APK随EXE提供，经USB传送，当前没有互联网更新服务器。旧v1连接协议保持，新功能不依赖旧APK实现新消息。状态、打包入口、资源与失败维护见[升级指导](.agents/skills/linkos-feature-maintenance/references/phone-app-update.md)。实现932b7ca、最终#214第一阶段及范围限定解耦复核通过，准确产物SHA、自动/AVD/UI范围与保留项见[本批证据](docs/verification/Phone_App_Update_2026-10-11.md)；真实USB/OEM/原绑定实际可用性按[RD-044](docs/verification/Real_Device_Pending.md)待用户集中测试。#214当时尚未部署，当前修复版两端部署见上节，RD-044只记录实际覆盖的子范围。

完整发行构建必须准备同签名APK与官方ADB，并编译固化到EXE；在独立worktree、FIFO下运行：

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/build-phone-update.ps1 -OutputDirectory D:/tool/LinkOS/.builds/phone-app-update-20261011 -ReferenceApkPath D:/tool/LinkOS/.builds/screen-recovery-fix-20261011/LinkOS.apk
```

该入口BuildOnly、隔离Cargo目标，不启动/替换普通EXE。仅windows-build且没有LINKOS_PHONE_UPDATE_PACKAGE时明确显示缺少配套包；不可宣称可升级。第一阶段实际UI/USB回归入口为`scripts/phone-update-device-test.mjs --ticket <实际票号> --owner <owner> --exe <隔离完整EXE> --old-apk <旧应用APK> --out <证据目录>`，显式专用emulator-5582，由调用方在同票启动/结束。实际测试实例默认禁用USB，只有明确`LINKOS_UPDATE_TEST_SERIAL=emulator-5582`才可测试；普通实例忽略该变量。该仪器仅在AVD准备/恢复旧APK夹具时使用-d，生产升级永不降级/卸载或清数据。

#215已将固定候选98acdea快进到main，#216只维护合入交接，不扩大#214范围。合入后源码内容核对与换行差异见本批证据；源码合入不等于当前普通EXE/APK已替换。后续#222/#223修复合入及实体USB部署见顶部；再次部署或实机验证仍另取FIFO并保留生产身份与原数据。

## 视频投屏恢复修复版本（2026-10-11，已合入main）

源码实现770b9f0，包含当前main的目录分页与页面连接修复及已提交AVC投屏；#206将main快进到8b99971，#207仅交接文档。手机入口“聊天→屏幕投屏”，连接已绑定电脑后每次系统确认；电脑自动打开独立画面窗口，可全屏、停止，手机页面/通知也可停止。只读画面，无音频、触控回传或录像。源码/生命周期、更新步骤见[投屏指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)，所有命令/来源/产物SHA与#205结果集中见[本轮证据](docs/verification/Screen_Recovery_Integration_2026-10-11.md)。

已验证产物在`D:/tool/LinkOS/.builds/screen-recovery-fix-20261011`：LinkOS.apk、仅AVD用LinkOS-test.apk；电脑完整目录为cargo-target/release（linkos.exe旁保留桥接器/DLL）。后续 #209 已按用户选择**仅替换普通电脑 EXE** 到既有固定路径，新版 PID40800 窗口响应、生产身份/绑定字节不变；SHA、旧三文件备份及命令见[替换记录](docs/verification/Screen_Deploy_2026-10-11.md)。该时点实体手机未更新；当前两端0.1.1部署见顶部。以后安装/覆盖固定输出/运行冒烟另取FIFO，核对真实serial和两端摘要，保留生产绑定；不把仅源码快进当成用户设备已经更新。

Runtime owner字段必须先于立即执行的StateFlow订阅初始化；ScreenActivity沿用owner入口，活动投屏纳入保活，无页面/后台服务/活动采集时500ms退出。目录仪器需要临时所有文件app-op allow，外设照片桥的空根夹具则要求恢复default且无SAF授权。专用B测试信任须为空或成功备份隔离并原字节恢复，不能清物理手机或他人绑定。#205是短时矩阵及自动回归通过；新版本10分钟/实体性能、OEM、权限与RD-036–038继续按[唯一清单](docs/verification/Real_Device_Pending.md)集中验收。

## 先前构建与手机安装（2026-10-11，电脑已被上节替换）

该轮交付EXE使用`D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`（后来已替换，准确当前摘要见上节）；Android APK为`D:/tool/LinkOS/artifacts/build-install-20261011/LinkOS.apk`，已覆盖安装USB华为PLA-AL10并启动，设备包哈希一致；该APK已被顶部0.1.1版本替换。该轮两端版本0.1.0，构建来源main49e9296（运行源码与任务起点6212b1f相同）。摘要、签名/lint、文件占用重试及临时目录清理见[历史交付记录](docs/verification/Build_Install_2026-10-11.md)。

日常执行现有`rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build`及`android-build`，共享固定输出/安装前先FIFO取号，Windows清除继承的CARGO_TARGET_DIR。若使用任务专属TEMP，构建入口启动的普通客户端也会继承它；清理前核对本次实例，必要时从正常TEMP重启，使用删除错误及目录不存在核对实际清理。只停止核对过的目标实例，不批量结束WebView或其他应用。手机安装使用显式`adb -s 3EV0225618004634 install -r <本轮APK绝对路径>`。

本次构建/签名、安装哈希和实际启动通过，没有新自动回归、虚拟机或真机功能/视觉结论。[唯一待测清单](docs/verification/Real_Device_Pending.md)继续保留RD-036–038等状态；下方带日期段落为原版本历史证据，不把2026-10-07旧产物用于本次安装核对。

## 目录分页与内部页面生命周期修复（2026-10-08）

源码实现69f887c；运行入口仍为聊天页“手机外设与共享文件夹”和电脑“打开手机文件夹”。目录及根层共用完整4096字节JSON预算，根层“加载更多”消费roots offset；无需开启后台胶囊才能在内部页面保持认证连接。前台owner在LinkApplication/MainActivity/PeripheralActivity管理，无页面/无后台服务500ms后关闭；选择器/权限流程按各自owner暂留，销毁必释放。

源码入口、边界、更新步骤见[外设维护指导](.agents/skills/linkos-feature-maintenance/references/phone-peripherals.md#2026-10-08-目录帧预算与内部页会话)；具体命令、产物摘要及#189/#190范围见[验证记录](docs/verification/Peripheral_Session_Fixes_2026-10-08.md)。先取测试票，再按所属worktree执行android-check/android-test-build与windows-check；SharedStorageDeviceTest在专用AVD临时allow所有文件app-op后运行并恢复，全部ADB显式emulator-5580。实际TLS桥使用隔离LINKOS_BRIDGE_OUTPUT、动态端口及同端口reverse，二维码不打印/提交。

第一阶段core63/前端2/Rust41、目录/导航7及实际相机/TLS/生命周期1+宿主1通过，lint0错误18警告3提示；已查看手机外设空态/真实模拟器相机预览。Windows本轮只测试/构建前端及Rust测试程序，未构建或替换正式EXE，根层多页实际原生交互待真机集中验收。新APK位于D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved/artifacts/peripheral-session-fixes/LinkOS.apk；2026-10-11已按用户要求通过FIFO #193覆盖安装到USB华为PLA-AL10并启动，安装包哈希一致，见[安装记录](docs/verification/Phone_APK_Install_2026-10-11.md)。下节2026-10-07归档产物及电脑EXE保持原版本。真实OEM/蓝牙/照片粘贴/权限异常按[RD-036–038](docs/verification/Real_Device_Pending.md)复测。

## 最新真机验收与权限入口（2026-10-08）

本轮物理USB目标`3EV0225618004634` / HUAWEI PLA-AL10 / Android12 API31，使用下节2026-10-07交付APK/EXE；main `f10f37d`运行输入未变。#170真机28/29仪器通过、密码自动取消失败；安全桥接/双向100MiB USB转发、普通实例真实LAN消息/小文件/五位密码及专用只读下载部分通过。较大目录列表和后台关闭进入外设页断连尚未通过，详见[实机命令/复现/清理](docs/verification/Real_Device_ADB_2026-10-08.md)。实时状态只维护[唯一清单](docs/verification/Real_Device_Pending.md)，不把局部通过或构建成功当作整批验收通过。

桥接脚本当前必须显式`-Serial`，`-SkipBuild`仍启动Rust测试宿主；取得FIFO资格后执行：

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint2-device-test.ps1 -Serial 3EV0225618004634 -SkipBuild
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint3-device-test.ps1 -Serial 3EV0225618004634 -SkipBuild
```

这些使用动态ADB reverse；无reverse的实体LAN需普通客户端与真实手机另测，测试实例的loopback不能冒充LAN。当前电脑`wss://10.234.160.127:53317/linkos`，手机同身份详情已更新并实际可连；换网络后重新核对当前地址，不固化本轮IP。

找不到“所有文件访问”时，从LinkOS“开启所需权限”或在持票时打开应用专属系统页：

```powershell
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell am start -W -a android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION -d package:dev.linkos.app
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s 3EV0225618004634 shell cmd appops get dev.linkos.app MANAGE_EXTERNAL_STORAGE
```

本机华为页面实际开关已开、appops allow、应用Environment API确认；特殊权限由用户在系统页确认，不能仅用dumpsys manifest granted字段判定。权限已开但根列表仍失败时，保留错误和条目数量/响应预算证据，不重复请求同一权限。该电脑的共享开关原关闭，本轮临时开启后已恢复；权限开启不覆盖用户已关闭的每电脑共享偏好。当前后台关闭会使内部外设页断连，临时开启后台只能作为验收继续条件，不能算已修复。

## 最新构建产物（2026-10-07）

源码基线 main `c82d5ff`，应用版本 `0.1.0`。日常 Windows EXE 位于 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`，同目录的 `linkos-media-bridge.exe` 和 `LinkOSCameraSource.dll` 一并更新。Android Debug APK 为 `D:/tool/LinkOS/artifacts/new-version-20261007/LinkOS.apk`，标准构建输出仍为 `android/app/build/outputs/apk/debug/app-debug.apk`。摘要、构建/签名/lint结果及限制见 [本次构建记录](docs/verification/New_Version_2026-10-07.md)。

继续从项目根目录按 FIFO 取得共享输出资格，执行 `rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build` 及 `android-build`；Windows 日常交付清除 `CARGO_TARGET_DIR`，默认覆盖固定目录并启动，隔离测试则使用独立 target 和 `-BuildOnly`。`android-build` 编译核心测试类、APK并做lint，不执行核心测试。安装手机另按测试队列和显式设备目标执行。

本次 Android 首次 DEX 构建报迁移前 C 盘根路径。确认自己的构建/守护进程停止后，持新构建票将 `android/.gradle/8.13`、`android/app/build`、`android/core/build` 的生成缓存隔离，再执行原 `android-build` 即成功。恢复仅涉及这些生成目录，不修改源码，不删除共享下载缓存或旧项目目录；隔离缓存验证后已清理。若再次出现同类错误，先检查日志中的根路径并重新取号，不能持失败票直接修复。构建成功不更新既有真机验收状态。

## 视频第6步结构门槛（2026-10-11，当前）

第6步跨链复查已执行但**未通过**，P2旧恢复失败回调缺少generation/epoch归属，会清掉新代decoder/画面。#201纯前端既有6项通过，deferred恢复Promise复现确认缺陷并以failed释放；复现fixture、26份入口摘要、身份/有限队列/取消逐项结果和后续修复验证要求集中在[结构复查记录](docs/verification/Screen_Video_Structure_2026-10-11.md)。本轮只有文档提交，无新实现/构建或设备验收；现有6268522候选及第5步功能证据继续有效，结构门槛须修复后另取FIFO复验。

当前AVC入口/命令沿用下方第5步；修改player恢复时需在reset后的请求处捕获本次代际/epoch，新配置或退休后忽略旧失败，同时保持当前恢复失败会结束。补两种时序回归并保留consume/decoder/dispose回归，必要设备复验按既有隔离AVD/FIFO执行，通过后提交实现再更新[RD-043](docs/verification/Real_Device_Pending.md)。Huawei同5GHz、真实硬件和端到端/LAN仍待用户集中真机验收。本轮未预览视觉/动效，不替换普通客户端、合入main或推送。

## 视频第5步长时与异常（2026-10-08，当前）

本步第一阶段#186通过：603.1276秒动态不同26.65fps，每窗≥25.30，资源增量及本地p95门槛通过，完整异常仪器1通过。生产同源#179宿主2/前端11/Rust56+5/core76、TS/Vite/release/两APK；最终仪器APK/lint0错误20 warnings。详细版本/数值/摘要、失败与适用范围集中见[第5步记录](docs/verification/Screen_Video_Acceptance_2026-10-08.md)。本轮产物根 `D:/tool/LinkOS/.builds/screen-video-acceptance-20261008`，开发候选两端同步更新；投屏本身无需外设驱动/桥，完整外设包仍按既有产物要求。

生产入口沿用下方正式AVC路径，新增约束在 `windows/src-tauri/src/screen_video.rs`：持续播放消费龄≥180ms连续2秒且上次恢复≥5秒，按原关键帧退休恢复；配置重置压力。subscriber四槽也包含配置事件，capacity同时检查槽/AU/字节。原恢复3次/10秒、配置及首IDR各5秒、500ms残片/15秒活性不变。维护见[投屏指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)。

测试源码为androidTest `ScreenVideoBridgeDeviceTest.kt` / `ScreenVideoMotionActivity.java`；宿主 `scripts/screen-video-device-test.mjs`；统计、精确EXE及子进程资源、正常OS关窗口入口依次为 `scripts/lib/screen-video-acceptance.mjs`、`screen-video-resources.ps1`、`screen-video-close-window.py`，统计回归 `scripts/tests/screen-video-acceptance.test.mjs`。所有构建/测试按全局FIFO，干净HEAD副本加本轮修改，排除旧JPEG候选；构建命令与环境见上述记录，沿用 `scripts/screen-video-stream.init.gradle` 测试manifest。B5582 boot并安装本轮两APK后，从申请票对应设计worktree运行：

```powershell
rtk proxy node --test scripts/tests/screen-video-acceptance.test.mjs
rtk proxy node scripts/screen-video-device-test.mjs --ticket <活动全局票> --owner <owner> --lane b --exe <本轮隔离EXE> --python-libs <Pillow/zxingcpp目录> --out <独立证据目录> --seconds 600 --min-fps 24 --recovery true --acceptance true
```

`acceptance`要求≥600秒和recovery；每约30秒记录PC单调时间的接收/解码/绘制/不同画面、本地p95、队列，以及EXE+WebView资源和Android PSS；门槛、热身排除与增量预算见统计模块/专项记录。仪器motion期限seconds+120，其他阶段180秒。诊断用 `--smoke true --seconds 20`，只标记matrix smoke。

矩阵包含原有授权/方向/decoder/650ms消费拥塞/双端停止/断连，加240ms持续消费完整质量阶梯/回升、真实still报告、20秒仅抑制AU但保留原认证WSS心跳、新配置后恢复、FLAG_SECURE实际flag/黑像素、精确本轮EXE窗口WM_CLOSE、真实通知PendingIntent、真实Keyguard锁屏及新系统确认。专用B应无其他信任、无安全PIN；测试临时授予通知并启用滑动锁屏，宿主保存并恢复原状态。仅测试APK反射自身media边界；不新增生产授权绕过。熄屏且锁屏disabled=true不能算锁屏通过。

宿主结束清理自身仪器/EXE/reverse/QR/报告/信号并恢复设置；调用方关闭本票AVD，核对进程和5582/5583/9241监听消失才释放。失败绑定只在确认属于自己且成功备份后清理。全部ADB明确B，不重启ADB或操作真实手机。

第5步后的第6步结构复查已执行，未通过项及修复入口见顶部；[RD-043](docs/verification/Real_Device_Pending.md)用户Huawei同5GHz集中真机仍待执行，硬件、实体端到端/LAN、OEM/温度待验。保持设计分支，不替换普通客户端、合入main或推送。下方步骤1–4命令/结果为历史。

## 视频第4步拥塞、恢复与方向（2026-10-07，历史）

当前候选 `379db01`（含798707a）。源码入口沿用下一节正式AVC，新增core `ScreenVideoAdaptation.kt`；controller拥有反馈/质量/代际/首IDR期限，service拥有同次授权的VirtualDisplay/codec Surface，Rust `screen_video.rs`管理有界恢复，窗口注册 `video_recover`，player退休旧decoder/帧，viewer清屏显示恢复。唯一 `protocol/screen-media-v1.json` 新增认证control上的 `video_feedback`，AVC两端同步更新，旧JPEG路径保留；维护见[投屏指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)。

质量4/2/1Mbps、1280/720上限30fps，再1Mbps、960/540上限24fps，0.6Mbps、640/360上限15fps；每秒采样，2次不健康降一档、5秒保持、12次健康升一档。队列有界，不任意丢H.264依赖帧；错误/超时/接收突发触发新配置+首IDR，恢复3次/10秒，等新配置和每代首IDR各5秒。旋转/尺寸仅resize/setSurface同一VirtualDisplay，不以同次授权创建第二个display；超限结束，再次开始须新系统确认。

FIFO下干净索引副本执行下一节npm/Rust/core/两APK/lint/release命令，同一 `scripts/screen-video-stream.init.gradle` 测试manifest；不得混入未通过JPEG候选。B5582/lane-b/CDP9241实际联调：

```powershell
rtk proxy node scripts/screen-video-device-test.mjs --ticket <活动全局票> --owner <owner> --lane b --exe <本轮隔离EXE> --python-libs <Pillow/zxingcpp目录> --out <独立证据目录> --seconds 20 --min-fps 24 --recovery true
```

`--recovery true`追加方向/回转、一次真实decoder错误、650ms消费IPC请求延迟/降码率、解除后的突发恢复、静态16秒。正常路径仍含系统拒绝/允许、全屏/几何、两端停止、重授权和断连。Tauri invoke只读，宿主延迟实际fetch请求、保留payload/headers并验证数量；不改身份/许可或伪造帧。失败保留result/阶段状态；强停中断仪器finally时，下一票仅备份清理自有专用B失败绑定。结束关闭自己EXE/仪器/reverse/QR/阶段文件，调用方关闭本票AVD并确认进程/端口消失后释放。

最终#163：前端11/Rust54+5/core76、两APK/release、lint0错误20 warnings；B仪器1、20秒不同26.37fps、方向/decoder/4Mbps降2Mbps/突发gen5恢复/静态/停止通过。纯回归验证首IDR不来即使心跳也5秒截止。完整环境、命令、源/产物摘要和限制见[第4步记录](docs/verification/Screen_Video_Recovery_2026-10-07.md)；产物 `D:/tool/LinkOS/.builds/screen-video-recovery-20261007/{LinkOS.apk,LinkOS-test.apk,linkos.exe}`。投屏本身无需桥/DLL，外设整包仍按既有三件产物要求核对。

第4步当时为短时验收；第5步已扩展阶段期限、长期取样和完整矩阵，当前命令/状态见顶部。唯一RD-043仍待用户集中真机测试；以下第3步“方向/过载明确停止”为历史描述。

## 视频第3步正式媒体推送（2026-10-07，本步通过）

开发候选 `1c81389`：手机聊天页“屏幕投屏”→可信电脑→每次系统确认→独立电脑视频窗口。ScreenActivity现在调用core `ScreenVideoController.kt`，app `screen/ScreenVideoCaptureService.kt`拥有采集/Surface编码，`VideoConnection.kt`与`pairing/PairingClient.kt`复用可信挑战签名/TLS连接 `/linkos/media`。Windows `screen_video.rs`拥有有界媒体流，`session.rs`认证/路由、`screen_video_window.rs`及main.rs组合窗口/二进制Channel；`screen-video.html`、`src/screen-video-viewer.ts`/`screen-video-player.mjs`/`screen-video.css`显示。主页面只有状态摘要；协议仍是唯一 `protocol/screen-media-v1.json`，旧JPEG客户端路径保留。维护见 [投屏指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)。

在设计worktree按FIFO取号后，windows目录运行npm test/build；portable Cargo及独立target运行cargo test和 `cargo build --offline --release --bin linkos --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml`。直接Cargo release必须显式custom-protocol，否则EXE访问开发URL；先完成前端build再编译。Android目录运行：

```powershell
rtk proxy .\gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon "-Pkotlin.compiler.execution.strategy=in-process" --console=plain -I ../scripts/screen-video-stream.init.gradle
```

init脚本只选择显式测试manifest `android/app/src/videoStream/AndroidManifest.xml`，仅测试APK声明独立Java动态Activity，不进入生产APK、不绕过系统授权。B boot_completed=1后显式 `adb -s emulator-5582` 安装两APK，再从设计worktree运行：

```powershell
rtk proxy node scripts/screen-video-device-test.mjs --ticket <活动票> --owner <owner> --lane b --exe <独立生产EXE> --python-libs <Pillow/zxingcpp目录> --out <独立证据目录> --seconds 20 --min-fps 24
```

宿主要求本worktree全局活动票及专用B空测试信任，复用test-instance的lane-b/CDP9241隔离；真实配对、取消/全屏系统授权、实际AVC/Channel/WebCodecs、动态像素变化、全屏/恢复几何、两端停止、再授权及断连。截图使用CDP viewport模式，不能仅凭默认surface截图缺少工具栏判定UI裁切；同时核对实际画面比例和DOM可见边界。结束宿主清理自身EXE/reverse/QR/阶段文件，调用方关闭自己启动的B并等待实际进程/监听消失，再释放票。

本步#156前端9、同源#155 Rust51+5/core73/lint0错误及两APK，真实仪器1通过；20秒不同绘制27.48fps/本地p95 19.7ms。环境、命令、干净索引导出和全部摘要见 [本步证据](docs/verification/Screen_Video_Stream_2026-10-07.md)。产物根 `D:/tool/LinkOS/.builds/screen-video-stream-20261007`：LinkOS.apk、LinkOS-test.apk、cargo-target/release/linkos.exe。原dirty JPEG候选未混入这些产物。

本版方向变化会停止，拥堵/decoder异常明确退出，重启须新系统授权；第4步处理适应/恢复/方向，第5–6步10分钟/最终结构/真机。此20秒验证不能替代实体Wi-Fi、硬件能力或长时稳定性。[RD-043](docs/verification/Real_Device_Pending.md)包含本次开发版本/摘要，仍待用户集中真机测试；普通EXE未替换。下节第1–2步及首版路径为历史，当前默认视频入口以上述源码为准。

## 视频第2步媒体契约

实现 `b00c50a`，独立 `protocol/screen-media-v1.json`、`android/core/src/main/kotlin/dev/linkos/core/ScreenMediaProtocol.kt`、`windows/src-tauri/src/screen_media.rs`（由纯库lib.rs导出）。正式采集/会话/UI未接入，旧JPEG候选仍未通过；第3步在现有投屏worktree接入。边界与修改步骤见 [投屏指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)。

按FIFO取号，portable Cargo及独立CARGO_TARGET_DIR执行 `rtk proxy cargo test --manifest-path windows/src-tauri/Cargo.toml --lib`；Android目录用项目JDK/GRADLE_USER_HOME执行 `rtk proxy .\gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --console=plain`。同票B API36安装两APK，把唯一protocol JSON推入目标app `files/screen-media-v1.json`，运行 `ScreenMediaDeviceTest`；完整环境、命令和清理见 [专项记录](docs/verification/Screen_Media_Contract_2026-10-07.md)。向量改变时两端一起复验，不复制第二份永久向量。

#150 Rust5/core75、两APK/lint0错误、ART向量1通过；持久输出 `D:/tool/LinkOS/.builds/screen-media-contract-20261007`。两APK含保留的未通过JPEG候选，只作协议仪器证据。硬件/LAN/10分钟及正式视频第3–6步未验证；RD-043补前置证据，不改首版待测版本。

## 视频管线能力探针（2026-10-07，第1步已通过）

测试模块 `80319dd`，#149实际API36 B软件Surface AVC→真实Tauri WebCodecs/RAF通过，动态不同画面29.47fps。完整命令/产物摘要/范围见 [能力记录](docs/verification/Screen_Video_Capability_2026-10-07.md)。正式投屏仍JPEG；下节的“硬件视频未实现”继续适用于正式功能，不能使用探针代替正式认证链路。

源入口：`android/app/src/androidTest/java/dev/linkos/app/screen/VideoProbeActivity.java` / `VideoProbeService.java`；独立 `android/app/src/videoProbe/AndroidManifest.xml`；`scripts/screen-video-probe.init.gradle`；`scripts/screen-video-probe.mjs`、`scripts/lib/screen-video-probe.mjs` / `screen-video-webcodecs.mjs`；解析回归 `scripts/tests/screen-video-probe.test.mjs`。仅测试APK声明探针；不增加生产依赖/CSP或权限。适用于专用API36 B，非旧Android或真实手机安装入口。

先按FIFO领全局独占票，在android目录显式编译 `rtk proxy ./gradlew.bat :app:assembleDebugAndroidTest --no-daemon '-Pkotlin.compiler.execution.strategy=in-process' --console=plain -I ../scripts/screen-video-probe.init.gradle`，复制 `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` 到任务独立输出；不要使用普通android-test-build覆盖此overlay后仍以旧摘要验收。Node回归 `rtk proxy node --test scripts/tests/screen-video-probe.test.mjs`。同票启动B、确认boot_completed=1、显式 `adb -s emulator-5582` 安装原首版APK及新测试APK后运行 `rtk proxy node scripts/screen-video-probe.mjs --ticket <活动票> --owner <owner> --exe <隔离EXE> --out <独立证据目录> --seconds 20`。

脚本要求专用B/当前worktree活动全局票，CDP9241须空闲，EXE显式lane-b，临时媒体socket只绑定127.0.0.1且以本进程令牌限制；通过CDP提交有界实际编码字节而不放宽CSP。真实系统取消后必须无媒体连接，重新授权后测实际绘制像素变化；性能只记录，无正式24fps/10分钟通过声明。结束脚本清理测试包、socket/reverse/EXE/decoder；调用方关闭自己启动的B并确认5582/5583/9241监听消失后释放票。

本次持久输出 `D:/tool/LinkOS/.builds/screen-video-capability-20261007`：测试APK、`run-149/result.json` / `webview-avc-motion.png`、构建/运行/AVD日志和source/artifact摘要。原首版EXE仍在`.builds/phone-screen-mirroring/cargo-target/release/linkos.exe`，未覆盖。电脑真正硬件解码和Huawei/LAN仍待验证；第2步纯契约已通过，正式视频步骤3–6未实现，后续真机统一见RD-043。

## 投屏滑动流畅性修复（2026-10-07，验证中）

当前修复第一阶段未通过：JPEG/v2候选B36动态实测约13fps，未达18fps门槛，未提交实现/交付；原首版产物保持。官方方案调研与后续H.264实施/验收步骤见 [视频链路规划](docs/plans/Screen_Video_Pipeline.md)，硬件视频功能尚未实现。以下命令用于未提交JPEG候选的验证，不代表已发布功能。

Mate70 Pro/Wi-Fi反馈对应screen-v2目标30fps，原v1保持8fps兼容。手机和电脑都需更新才能用v2，签名/信任和单次系统确认不变。入口仍为ScreenCaptureService/ScreenController、screen.rs、screen-viewer.ts；契约增加`protocol/screen-v2.json`，共享向量及时隙/版本/停止迟到响应回归。不含H264/音频/输入控制。

本轮输出隔离于`D:/tool/LinkOS/.builds/phone-screen-smooth`；当前首版EXE不覆盖。按FIFO运行windows-check/android-check/android-test-build及独立release。桥脚本新增真实动态测试Activity（仅测试APK），旧APK/EXE基线显式`--min-fps 0`，新版默认`--min-fps 18`；`motion.json`记录接收/显示/不同画面速率。AVD转发不证明华为实体LAN性能，目标30fps不作为实测保证。记录见`docs/verification/Screen_Smooth_2026-10-07.md`。

## 共享耳机（2026-10-13，第一阶段通过）

2026-10-16归档补充：本节首次实现worktree已管理归档，旧APK/前端/报告保留于`D:/tool/LinkOS/.builds/old-worktree-release-20261016/shared-headphones-preserved/`下原相对路径；原worktree `.builds/shared-headphones-20261013`截图/日志/摘要现位于上述保存根同相对路径。原D盘`shared-headphones-20261013/native`的EXE/DLL与main合入回执保持，已回收的中间target重跑时须重新构建。迁移/SHA清单见[验证归档补充](docs/verification/Shared_Headphones_2026-10-13.md#2026-10-16旧工作区归档与证据迁移)；本次不改变功能验收状态，当前状态仍以唯一RD清单及后续音频验收记录为准。

维护：[共享耳机指导](.agents/skills/linkos-feature-maintenance/references/shared-headphones.md)；设计：[Shared_Headphones](docs/plans/Shared_Headphones.md)；来源/产物/证据：[本轮验证](docs/verification/Shared_Headphones_2026-10-13.md)。当前未部署日常安装，真机/听感/活动视觉统一[RD-047](docs/verification/Real_Device_Pending.md)。两端须含本实现；旧同版APK/内嵌包和旧EXE不支持新audio-v1功能，未来部署重新构建发行EXE/配套helper与同签名APK并保持原身份/信任。

手机聊天页“共享耳机”选择耳机连接电脑或手机，每次仅一个方向，换方向先停。电脑展开“共享耳机”→“音频设备”，明确选择接收耳机输出或要复制的电脑播放端；手机接收先连接耳机、刷新并选择实际设备。当前可信Wi-Fi连接后开始；手机发送每次系统音频/MediaProjection确认，收到远端声音与本地媒体混播，接收端提供独立音量，两端页面/手机常驻通知可停止。耳机消失、断连/撤销/超时/失败停止，不自动回退默认扬声器或重启共享。

Android只复制系统允许的MEDIA/GAME/UNKNOWN，拒绝采集的App可能静音，发送与投屏projection互斥；接收可以与投屏共存，不采集屏幕或麦克风。Windows复制明确播放端的全部应用声，不能按媒体usage过滤，私人通话前停止。手机发送期间由`MediaMuteLease.kt`静音媒体并在停止恢复，原本静音保持；电脑发送期间静音所选采集播放端，停止后恢复原静音位。Android强杀只能下次应用启动尝试恢复；不改铃声/闹钟/通话，不承诺任意App重定向、AirPods直接双源混播或游戏零延迟，不改变蓝牙配对/系统默认音频设备。15688ba/#870第一阶段及复跑命令、摘要与限制见[静音记录](docs/verification/Shared_Headphones_Mute_2026-10-22.md)，新增静音实体范围见RD-047。

源码：`protocol/audio-v1.json`；Android core `AudioShareController.kt`及app `audio/AudioShareActivity.kt`/`AudioShareService.kt`/`PlaybackCapture.kt`，组合入口LinkApplication/MainActivity；Windows `audio_share.rs`/`audio_bridge.rs`、`native-camera/shared_audio.h`及`audio-share.ts/css`，main/session注册。`build-media-bridge.ps1`产出独立`--share-devices/capture/play`模式，helper必须与被运行的EXE或测试EXE同级。

测试先取得FIFO资格、冻结本轮源码：`scripts/dev.ps1 windows-check`/`android-check`/`android-test-build`及隔离原生编译；日志混合重定向时按验证记录直接调用Cargo并核对实际退出码/结果。API36 `AudioShareDeviceTest`读取本轮`audio-v1.json`至私有files，实际平台采集测试需在60秒内确认AVD系统对话框；debug-only CaptureProbe没有release入口。真实Android↔Windows认证最短PCM双向与停止：`rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/shared-headphones-device-test.ps1 -Serial emulator-5580 -HostTestBinary <本任务Rust测试EXE>`，脚本只创建/移除自己的动态reverse、使用隔离身份，核对instrumentation及host结果。实际WASAPI：`rtk proxy python -B scripts/shared-audio-native-check.py --helper <隔离helper> --endpoint <明确在线render-id>`，优先已安装的虚拟render端，核对PCM并清理helper；`native_stream_trait_play_capture_and_failure_release --ignored`另核对Rust Stream生命周期。以上合成/静音PCM不代替听感或实体耳机，当前结果和摘要以本轮验证记录为准。

## 手机屏幕投屏（2026-10-07，第一阶段通过）

首版入口：手机聊天页“屏幕投屏” -> 选择已绑定电脑（必要时连接） -> “开始投屏” -> 系统屏幕共享确认。只有当前 Wi-Fi 连接可开始；电脑自动打开独立手机画面窗口，可缩放/全屏/停止，关窗口也停止。手机页面和前台通知均可停止。两端需要支持本版。投屏页及授权/采集期间维持连接，无需启用聊天后台服务；结束后恢复原后台策略。

本轮实现 `624f814000415d2dd06a5b663da1153d42fb02af`，隔离产物：`D:/tool/LinkOS/.builds/phone-screen-mirroring/LinkOS.apk`；电脑 `D:/tool/LinkOS/.builds/phone-screen-mirroring/cargo-target/release/linkos.exe`（同目录保留桥接器/DLL，投屏本身无需注册摄像头或音频驱动）。#142 第一阶段通过，前端5/Rust44/core66/lint0错误及实际系统授权/画面/旋转/停止/重启/断连，见 [专项记录](docs/verification/Screen_Mirroring_2026-10-07.md)。普通客户端仍运行，保留独立分支，未替换正式产物；真实手机/OEM及LAN按唯一清单RD-043集中验收。

源码：`protocol/screen-v1.json`；Android core ScreenController、app screen/ScreenActivity/ScreenCaptureService；Windows screen.rs/screen_window.rs、src/screen-viewer.ts/screen-panel.ts、screen.html。职责、兼容、限制与更新步骤见 [维护指导](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)。画面仅在内存，不录制；首版8fps上限、长边1280/短边720、JPEG每帧64000字节上限，复杂画面/网络拥堵降低质量或尺寸。音频/输入不包含。

第一阶段从设计worktree按FIFO运行windows-check/android-check/android-test-build；隔离EXE指定`CARGO_TARGET_DIR=D:/tool/LinkOS/.builds/phone-screen-mirroring/cargo-target`并windows-build -BuildOnly。实际链路脚本：`rtk proxy node scripts/screen-device-test.mjs --ticket <票号> --owner <owner> --lane b --exe <本轮EXE> --python-libs <Pillow/zxingcpp库目录> --out D:/tool/LinkOS/.builds/phone-screen-mirroring/evidence`，专用B须已启动并明确`adb -s emulator-5582`安装两APK。真实系统授权/拒绝、MediaProjection、TLS、原生显示、旋转/两端停止/重启/断连及截图；结束清理脚本自身实例/reverse/QR，关闭本轮启动的B再释放。第二阶段按唯一真机清单由用户集中执行。

## 接收完成后打开文件位置（2026-10-07）

电脑文件接收并校验保存后，顶部传输弹层显示“打开文件位置”；点击、Tab/Enter或Alt+O打开资源管理器并选中实际收件。完成后8秒收起，鼠标停留或焦点在弹层内则保留；收起后点击标题重新展开。文件移动/删除或记录被下一任务替换时明确报错。

入口：`windows/src/transfer.ts` / `transfer.css` → `main.rs::transfer_open_location` → `transfer.rs::received_location` / `local_files.rs::reveal_received` / `windows_paths.rs`。不改协议或Android。验证先FIFO取号，再从设计worktree运行 `rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check`；证据和第二阶段限制见 `docs/verification/Receive_File_Location_2026-10-07.md`。

本轮实现d2d6ab5，#134自动/浏览器通过；没有生成或部署新EXE，正在运行的旧客户端暂未包含入口。第二阶段按唯一清单RD-042：先取号，显式设置隔离 `CARGO_TARGET_DIR` 后执行 `windows-build -BuildOnly` 生成对应版本；用户退出旧普通客户端后启动新版，实际手机接收完成再核对资源管理器选中。源码合入须等main无占用并重新核对最新main，独立领main合入票，不沿用测试票。

## Wi-Fi 自动选址排除虚拟网卡（2026-10-01）

Windows新源码`src-tauri/src/lan_addresses.rs`使用GetIfEntry2硬件标志与连接状态，仅保留物理Wi-Fi/以太网IPv4；设置里不再提供Hyper-V/VPN等虚拟地址，保存的旧虚拟地址在启动时回退。无有效物理接口时报无可用地址，不默默启动虚拟网卡。保留合法172/10/192网段；多物理网卡仍可在连接设置选择，没有实现手机子网发现或运行时热换地址。

验证在设计worktree按FIFO执行`cargo test --manifest-path windows/src-tauri/Cargo.toml`（便携CARGO_HOME/RUSTUP_HOME指向D:/tool/LinkOS/.tools，CARGO_TARGET_DIR独立）。#119 Rust40通过4忽略、前端构建与同源本机枚举成功，见docs/verification/Wifi_Physical_Address_2026-10-01.md。2026-10-07核对 main `c82d5ff` 已包含实现 `1786c1f`，本次固定 EXE 已重建。手机原地址不会自动更改，使用新版后按实际Wi-Fi endpoint更新手机详情并重试；RD-040待集中验收。

<!-- 以下为旧分支当时记录；当前版本与状态以上方最新记录及本轮整合证据为准。 -->
## 已安装Windows外设与图片路径修复（2026-10-01）

固定EXE已更新为实现 `2508017` 并启动；摄像头已注册，VB-CABLE已安装。手机工具显示摄像头组件可用；音频选择 `CABLE Input`，会议软件选择 `CABLE Output`。供应商要求安装后重启电脑，本轮未自动重启。真实手机当前离线，连接同一Wi-Fi并在手机确认采集后继续RD-036–038。

“复制照片”提供图片和真实文件剪贴板；“所在文件夹”打开并选中对应已保存文件，移动/删除后报错。系统路径在 `windows_paths.rs` 转换，Shell/CF_HDROP不直接使用混合分隔符或verbatim前缀；probe先释放COM对象再关闭COM，安装脚本等待regsvr32退出码。FIFO#116通过本机系统粘贴、选中及构建，见[验证记录](docs/verification/Desktop_Media_Receive_2026-10-01.md)。源码仍在独立 `codex/desktop-media-receive`；正常EXE占用main，未强行合入。磁盘固定产物已为修复版。

系统剪贴板回归为显式ignored测试：先领桌面/剪贴板独占票，设置独立 `CARGO_TARGET_DIR` 后执行 `rtk proxy cargo test --manifest-path windows/src-tauri/Cargo.toml actual_system_photo_clipboard_and_file_location -- --ignored --nocapture`；再按输出夹具验证Paint图片粘贴、Explorer文件粘贴及哈希，清理自身资源。

## 电脑构建覆盖旧版本（2026-10-01）

日常交付固定使用 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`。清除旧 `CARGO_TARGET_DIR` 后执行 `rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build`。脚本从 Git common-dir 找到主工作区，先备份 EXE/桥接器/DLL，只停止目标路径旧进程，成功覆盖并启动；失败恢复旧文件。配对、身份、设置、收件和 DLL 注册路径保持原位，不自动注册组件。

隔离测试显式设置自己的 `CARGO_TARGET_DIR` 并追加 `-BuildOnly`；正在运行的目标拒绝覆盖，不启动普通实例。共享输出/程序操作先FIFO取号；日常交付不要沿用任务专属target。构建期间会短暂停机，使用组件DLL的会议软件需先关闭。Windows PowerShell5原生stderr正常提示由进程退出码判定。证据见 [固定输出替换](docs/verification/Desktop_Replace_2026-10-01.md)。

## 拍照恢复与所需权限（2026-10-01）

手机首次启动会统一申请 LinkOS 使用的权限，系统特殊权限页需要用户确认；以后从聊天页或“手机外设与共享文件夹”点“开启所需权限”重试。相机/麦克风/验证码功能仍各自按用户操作启动。

授予“所有文件访问”后，电脑文件夹刷新可浏览手机共享存储和挂载卷；默认为已绑定电脑只读开放。手机外设页“向这台电脑共享所有目录”可关闭，关闭后取消目录任务并作废能力；Android 系统保护目录不能通过本功能开放。原系统目录选择仍可使用。

拍照等待 JPEG 最多15秒，超时明确报错，电脑重新发起拍照可重试。相册保存异常不阻断私有缓存JPEG发送；发送完成/取消/断连清理缓存。入口：PermissionSetup.kt、peripherals/SharedStorageFolders.kt、CaptureService.kt、PhonePeripherals.kt。验证按同仓库FIFO：android-check/test-build、PeripheralDeviceTest、SharedStorageDeviceTest、实际Camera2/TLS PeripheralBridgeDeviceTest；本轮证据及限制见 docs/verification/Photo_Folder_Access_2026-10-01.md。

本轮独立设计工作区 `C:/Users/jacky/.codex/worktrees/photo-folder-access/LinkOS`，第一阶段#103/104/105通过；安装产物 `artifacts/photo-folder-access-2026-10-01/LinkOS.apk`，SHA256 `e58e0ae2a6a2bac9ce02e4e94924f65c6a07064df25fc58347f6961be34b4874`。电脑业务代码/协议未变，现有外设EXE可配合；无需替换正在运行的电脑客户端。物理手机安装/测试先取号并显式选择真机serial，系统权限需要用户在手机确认；ADB当前无真机可用，本轮未安装真机。main因运行占用暂未合入；本轮产物不能用原main APK代替。

## 旧构建与测试样本清理（2026-10-01）

2026-10-19 #536已删除主目录Android的10个旧编译中间目录及JDK/ADB/WIL三个重复下载包；安装后的工具、APK/JAR/报告及正式/差分基线候选保持。下一次Android构建重新生成中间目录。按最新AGENTS已清理本轮原始审计文件，精确范围、字节数和820项保留SHA核对结论见[本轮清理记录](docs/verification/Workspace_Cleanup_2026-10-19.md)。不改变功能验收状态。

2026-10-13 追加清理旧 Cargo 中间缓存，记录及保留条件见[当轮回执](docs/verification/Cache_Cleanup_2026-10-13.md)。现存顶层 EXE/DLL/APK 和原验收证据保持；被清理的 `.fingerprint/build/deps/examples/incremental` 需要下次构建重新生成，首次构建会较慢。活动构建根与共享工具缓存排除，不能整批删除 `.builds`，也不能跟随 worktree 的工具 junction 清理共享目录。原历史产物与测试结论仍以各轮记录为准。

已删除旧 shared-clipboard target、island-clipboard APK、dual-transport 构建输出、discoverable EXE 和历史 100 MiB 传输样本；原验收日志、截图和摘要仍保留。历史命令引用的已删除产物需先按对应构建/测试脚本重新生成。清理明细见 ignored `artifacts/cleanup-20261001.json`。

保留 `.builds/phone-peripherals/` 外设构建，以及正在运行的 `.builds/pairing-key/cargo-target/release/linkos.exe` 和关联目录。清理未变更源码、测试脚本、工具或 `docs/verification/Real_Device_Pending.md`；历史测试结果仍只适用于原记录版本。

## 手机摄像头、麦克风、拍照与只读目录

维护入口：[外设指导](.agents/skills/linkos-feature-maintenance/references/phone-peripherals.md)，设计：[Phone_Peripherals](docs/plans/Phone_Peripherals.md)，证据：[第一阶段/限制](docs/verification/Phone_Peripherals_2026-09-29.md)。手机在聊天界面打开“手机外设与共享文件夹”；电脑在聊天模块展开“手机工具”。两端连接新版本后可请求拍照/目录，实时音视频需要 Wi-Fi。拍照由手机确认并点击快门；共享目录通过系统目录选择器读取授权，电脑下载后使用并另存，手机原件不写回。

构建从设计 worktree 执行；日常交付使用本文件开头的固定输出，隔离验收才设置独立 CARGO_TARGET_DIR 并追加 -BuildOnly；`windows-build` 同时构建原生源/桥接器，将桥接 EXE 与 DLL 放到 release 目录，不注册组件。DLL 的 COM 注册单独需要管理员；Windows 11 中用户选择 `LinkOS Phone Camera`，音频选择所安装虚拟线缆的录音端，例如 `CABLE Output`。不要把收到 PCM 或 JPEG 扩展为会议软件成功使用的证据。

```powershell
$env:CARGO_TARGET_DIR = 'D:/tool/LinkOS/.builds/phone-peripherals/cargo-target'
$env:CARGO_BUILD_JOBS = '1'
$env:CARGO_BUILD_PIPELINING = 'false'
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/build-media-bridge.ps1 -OutputDirectory 'D:/tool/LinkOS/.builds/phone-peripherals/native'
# 用户在管理员 PowerShell 中执行。仅安装本项目 CLSID，不安装音频驱动。
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/install-camera.ps1 -Components 'D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release'
# 卸载同一组件：上述命令追加 -Uninstall。
```

音频驱动使用用户接受的供应商已签名版本，例如 [VB-CABLE 官方入口](https://vb-audio.com/Cable/)，独立安装后点电脑“刷新组件”，选择虚拟播放端（例如 `CABLE Input`）。驱动安装/重启属于用户环境步骤；应用不下载、不静默安装或切换默认麦克风。项目默认不打包 MSI/安装器，发布 EXE 时同时保留桥接 EXE/DLL。

第一阶段测试先取号：`windows-check`、`android-check`；Android `PeripheralDeviceTest` 检查断开界面、未授权树/能力拒绝；`android_peripheral_host` + `PeripheralBridgeDeviceTest` 实际模拟器 Camera2、系统权限、TLS pin、JPEG 文件哈希/原子接收、撤销与资源清理。原生 `linkos-media-verify.exe <DLL> <临时jpg>` 验证未注册组件的属性和帧输入；不替代 Windows 系统虚拟摄像头的实际安装。对应包在本 worktree 的 android/app/build/outputs/apk 下，Rust/原生输出隔离于 `.builds/phone-peripherals/`。

相关契约/入口：`protocol/peripheral-v1.json`；core `PeripheralController.kt`；app `peripherals/`；Rust `peripheral_protocol.rs` / `peripherals.rs` / `media_bridge.rs`；Tauri `peripherals.ts/css`；原生 `windows/native-camera/`；图片/文件提交 `native_clipboard.rs` / `transfer.rs`。改变这些路径或状态后同时维护指导、运行命令及真机清单。

本轮第一阶段 #97 已通过（复用同源 #95 自动回归）：Rust36/core61/前端2/lint、原生 COM 源、隔离 EXE 组件检测和界面；B API36 仪器10、实际 Camera2→固定TLS→JPEG哈希接收桥接1与宿主1。实际产物/摘要和限制见专项证据。退出旧客户端后运行 `D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`；APK 在 `C:/Users/jacky/.codex/worktrees/phone-peripherals/LinkOS/android/app/build/outputs/apk/debug/app-debug.apk`。系统摄像头组件及音频驱动尚未安装，本轮未执行真机验收。

实现提交 `738083c`；第二阶段按 [唯一清单 RD-036–038](docs/verification/Real_Device_Pending.md) 集中执行。源码合入不会替换正在运行的旧客户端，验收应使用本轮上述产物；每次安装/启动/系统交互仍须测试取号。提交前原生上游示例仅清理行尾空白，逐文件归一与被测源码一致，专项证据保留了两份摘要。

本地 main 已通过合入票 #98 快进至候选 `2686e99`（实现 `738083c` + 真机清单），工作区核对干净；#99 仅补写合入文档。产物仍使用上面的 phone-peripherals 独立路径，既有普通旧客户端没有被替换。详细前后 SHA 与合入记录见专项证据。

照片桥接宿主设置 `LINKOS_BRIDGE_OUTPUT=<独立临时目录>`、`LINKOS_BRIDGE_PORT=0`；从 QR 的实际 endpoint 读取端口（不打印 QR 内容），用 `adb -s <目标> reverse --no-rebind tcp:<端口> tcp:<端口>` 转发，不替换 QR 主机名以免破坏证书校验。将 QR 经 `/data/local/tmp` 复制到测试 app 私有 `files/peripheral-qr.json`，删除临时副本，再执行 `dev.linkos.app.peripherals.PeripheralBridgeDeviceTest`。宿主输出 PHOTO_VERIFIED 后创建该输出目录的 `done` 并等待退出0；清理本票 reverse、测试采集/进程和临时 QR/identity，保留验证照片。此桥接使用准备图片回调，不修改系统剪贴板。

## 当前项目目录：D 盘（2026-09-29）

实体主工作区为 `D:/tool/LinkOS`。新操作从这里进入；旧 C 盘根目录仅保留映射供现有聊天和脚本访问，没有实体项目文件。main 的本地 `core.worktree` 指向新目录，所有 worktree 共用迁入后的 `.git/linkos-test-queue/queue.sqlite3`，原票号保留。

| 内容 | 当前路径 |
| --- | --- |
| 主线代码、文档、便携工具 | `D:/tool/LinkOS`、`.tools/` |
| 保留的 #77 集成工作区 | `D:/tool/LinkOS/.worktrees/pairing-key/New project 7` |
| 外部 Rust/Gradle 缓存 | `D:/tool/LinkOS/.builds/` |
| #77 Windows 集成 EXE | `D:/tool/LinkOS/.builds/pairing-key/cargo-target/release/linkos.exe` |
| #77 Android APK | `D:/tool/LinkOS/.worktrees/pairing-key/New project 7/android/app/build/outputs/apk/debug/app-debug.apk` |
| 迁移清单、SHA-256、退休工作区 artifacts | `artifacts/project-relocation-2026-09-29/`（ignored） |

```powershell
Set-Location 'D:/tool/LinkOS'
rtk git status --short --branch
rtk git worktree list
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py status
```

`.worktrees/` 和 `.builds/` 在本地 `.git/info/exclude` 排除，不将 nested worktree 或缓存加入 main。主线 Windows target 已启用 NTFS 压缩，摘要一致；普通运行/构建入口沿用本文。系统 SDK、AVD 和个人应用状态沿用原本机位置。

已清理 android-emulator、chat-attachment-options、desktop-simplify、island-in-app-ring、island-perimeter-lock、parallel-test-instances、shared-clipboard、simplify-connection、two-modules 共 9 个工作区，其提交和验收记录保留。历史记录中的这些路径只作来源定位；继续对应设计时从最新 main 按既有规则建立新 worktree。当前集中真机使用上表 #77 产物。

维护步骤见 [工作区迁移指导](.agents/skills/linkos-feature-maintenance/references/workspace-relocation.md)，实际核对见 [迁移记录](docs/verification/Project_Relocation_2026-09-29.md)。本轮没有新增功能测试结果。

## 集中实机 ADB：本轮入口与限制（2026-09-29）

最新 #83 已连接 HUAWEI PLA-AL10 / Android 12 / API 31；27 项 Android 仪器为 25 通过、2 失败，范围与原因见 [实机记录](docs/verification/Real_Device_ADB_2026-09-29.md)，状态只维护在 [唯一清单](docs/verification/Real_Device_Pending.md)。此前 #80/#81 连接超时是历史记录；当前地址仍为 `10.234.96.191:5555`，后续每批重新确认地址和物理型号。ADB 连接本身不是功能通过证据。

按 FIFO 从 `D:/tool/LinkOS/.worktrees/pairing-key/New project 7` 申请第二阶段票；取得 active/ready 后，显式 `adb -s <物理serial>` 安装 #77 集成 APK。系统栈入口为 TrustMigrationDeviceTest、TransportFailureDeviceTest、PinnedTrustDeviceTest；手机界面入口为 ModuleNavigationDeviceTest、InAppIslandDeviceTest、IslandGeometryDeviceTest、IslandBorderDeviceTest。ClipboardDeviceTest 的 `settingsAreAccessibleAndRemainOffByDefault` 只检查设置可达，未运行会覆盖剪贴板的适配器测试，不能当成真实共享/短信验收。

已有物理设备的桥接命令从上述产物工作区运行，先确认没有旧宿主/端口占用，并沿用已验证的独立 Rust 缓存，避免误触发另一 target 的重编译：

```powershell
$env:CARGO_TARGET_DIR = 'D:/tool/LinkOS/.builds/pairing-key/cargo-target'
$env:CARGO_BUILD_JOBS = '1'
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint2-device-test.ps1 -Serial 10.234.96.191:5555 -SkipBuild
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint3-device-test.ps1 -Serial 10.234.96.191:5555 -SkipBuild
```

SkipBuild 只跳过 Android 构建，Rust 宿主仍经 cargo test 启动。本轮 Sprint 2 真实 Keystore/Room/固定 TLS/错误 pin/恢复/撤销通过；Sprint 3 等待 240 秒超时。两脚本使用动态 localhost + ADB reverse，无线 ADB 不改变这条转发路径的性质；不证明无 reverse 的 LAN、蓝牙或相机扫码。分别输出至该工作区 artifacts/sprint2-device、sprint3-device/10.234.96.191_5555；本轮脱敏摘要及人工复核保存在 main 的 ignored artifacts/real-device-2026-09-29/run-83。

密码桥接脚本 pairing-key-device-test.ps1 目前仅接受 emulator-5580/5582，测试源码查找地址固定为 10.0.2.2；共享剪贴板脚本也固定 AVD 并使用模拟器 SMS。不要绕过这些约束把脚本结果算作实体广播、RFCOMM或运营商 SMS 通过。实机本轮仅确认输入前导 0、稳定坐标取消/重开为空；原自动取消失败仍待定位。用户人工确认电脑标题拖动可用，更多 DPI/屏幕和在线组合继续按清单执行。

## 五位数字密码绑定

最终集成实现 `4e4c11e` 包含main共享剪贴板，第一阶段#77通过；集中真机使用 `D:/tool/LinkOS/.worktrees/pairing-key/New project 7/android/app/build/outputs/apk/debug/app-debug.apk` 和 `D:/tool/LinkOS/.builds/pairing-key/cargo-target/release/linkos.exe`，摘要及限制见专项证据。Git合入仅更新源码，main忽略目录中的历史产物需要重新构建后使用；RD-033/034/035使用当前集成版本验收。

电脑“连接”→“添加手机”同时显示二维码和 **5 位数字密码**（含前导 0）；手机“连接”→“密钥绑定”输入后点“绑定”。密码 120 秒有效，扫码/密码共用一次性票据；重新生成使旧票据失效。每组密码最多 5 次查询（正确查询也计数），用完可重新生成，二维码仍可使用。

Wi-Fi：两端在同一局域网、开启 Wi-Fi 通道，电脑所选地址需可达。查找使用 UDP 53318，防火墙需允许当前专用网络入站；访客网/客户端隔离/广播屏蔽可能阻止发现。蓝牙：开启两端蓝牙通道、授权手机蓝牙连接，先在系统中配对；密码通过现有 LinkOS RFCOMM 服务查询。原安全认证成功后才成为可信设备。

入口：Rust pairing_key.rs/session.rs；Android core PairingKeyProtocol.kt/PairingController.kt、app pairing/PairingKeyClient.kt/ui/PairingScreen.kt；Windows src/pairing.ts/style.css；契约 protocol/pairing-v1.json。约束见 [密码绑定指导](.agents/skills/linkos-feature-maintenance/references/pairing-key.md)。

按共享 FIFO 取得第一阶段资格后：

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-test-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/pairing-key-device-test.ps1 -Serial emulator-5580 -SkipBuild
```

向量生成：rtk proxy node scripts/generate-key-vector.mjs（仅维护时有意执行；保留旧 auth/QR 向量）。AVD key-host 用临时状态/动态 TCP/UDP；脚本安装当前 worktree APK，仅清理自身端口/private 文件，证据在 artifacts/pairing-key-device/emulator-5580。本轮结果见 [专项证据](docs/verification/Pairing_Key_2026-09-29.md)，真实广播/RFCOMM、系统键盘与 DPI 按唯一真机清单集中验收。

## 当前 · 自动连接与精简界面

两端启动后自动使用已开启通道连接已绑定设备；Android临时离线后每轮结束等待5秒重试，手机留后台需灵动岛前台服务实际运行。首次绑定：电脑连接页“添加手机”→手机“扫码绑定”或“密钥绑定”（5位数字）。蓝牙仍需系统配对和已保存地址。附近列表/重扫/旧BLE广播已删除，以下旧Sprint 1发现操作仅为历史证据；密码查找的按需UDP广播见上节。

连接页只展示设备和状态；手机“暂停连接”本进程保留，“恢复自动连接”继续。设备详情包含重试/地址/解绑，连接设置包含通道与蓝牙权限；电脑设置保存到应用数据目录connection-settings.json，重启恢复，损坏报错。无法监听/蓝牙不可用需在设置重开，Wi-Fi地址变更仍可能需要手机详情更新地址；没有实现mDNS或精确距离检测。聊天删除装饰性说明，草稿、附件、接收设置和消息状态保留。

入口：Android core PairingController、app LinkApplication/MainActivity/ChatService/ui PairingScreen/ChatScreen；Windows src main/pairing/chat/modules、src-tauri main/session/connection_settings。维护 [自动连接指导](.agents/skills/linkos-feature-maintenance/references/automatic-connection.md)，计划docs/plans/Simplify_Connection.md。

验证在设计worktree按FIFO运行windows-check、android-check、android-test-build/WindowsBuild及API36 ModuleNavigationDeviceTest；原源码/产物与实际命令、结果见docs/verification/Simplify_Connection_2026-09-28.md。实体靠近/离开重连、双端重启/系统蓝牙、换网和后台留第二阶段集中验收，不能用模拟器替代射频结果。


2026-09-29：应用内灵动岛蓝圈三提交已通过 `merge --ff-only` 合入本地 main（候选 `8cfb9ec`）；源码及运行入口沿用下文，第一阶段复用 FIFO #34，第二阶段 RD-029 待用户集中真机测试。合入证据见 [蓝圈验证记录](docs/verification/InApp_Island_Ring_2026-09-28.md)。

## 小组件技能应用与核对

相关 UI 工作按 `AGENTS.md`“小组件与实时活动技能必须实际应用”执行：设备卡片、悬浮卡片和电脑小球展开面板使用全局 `widgetkit`；手机胶囊、实时状态、进度、倒计时和展开/收起动效使用全局 `activitykit`。涉及两类时都读取并落实，安装本身不算应用。交付记录技能路径、对应界面、采用的设计点；视觉和动效按项目测试队列实际预览，未预览时记录待验证。此规则在 Compose / Tauri 中采用适用原则，不引入 Apple 原生 API。

## 当前范围

主导航为“聊天 / 连接”两个模块。聊天默认打开，消息、图片/文件均从输入框发送；Windows 通过“文件记录与接收设置”展开收件目录、自动接收策略和记录，Android 收件列表在聊天正文、后台/自动接收在右上角“设置”。连接管理通道/绑定/自动重连；两端连接设置与设备详情按需展开，附近扫描/广播已移除。源码及维护入口见 `.agents/skills/linkos-feature-maintenance/references/modules.md` 和 `docs/plans/Two_Modules.md`。

Sprint 1–3 基线已实现并完成记录中的本机验收。追加功能已加入源码入口，本轮自动回归及部分 Wi-Fi 聊天/后台/附件/收件图片打开通过；仅蓝牙与剩余子项按下方累计清单登记。历史证据见各 Sprint 的 verification，新增范围/证据见 `docs/plans/Chat_Bluetooth.md` 和 `docs/verification/Chat_Bluetooth_2026-09-28.md`；输入与通知镜像未授权。

## 默认测试策略与后续联测

本轮新增双通道操作与待联测矩阵见下文“Wi-Fi 与蓝牙独立开关及自动选路”；旧单通道真机记录保留为历史证据。

2026-09-28 用户最新指定两阶段测试，取代此前“无手机连自动测试也暂缓”的安排。唯一真机待测入口为 [Real_Device_Pending.md](docs/verification/Real_Device_Pending.md)，本手册保留操作方法与历史证据，不再作为第二份实时待测状态清单。

1. 第一阶段：设计 worktree 保存稳定源码及差异/摘要，虚拟机就绪后先取 FIFO 资格，执行可覆盖的功能/界面测试与相关自动回归。Android 场景使用实际可用模拟器，Windows 端/交叉回归按现有脚本的宿主条件运行；`windows-check`、`android-check` 包含自动测试，不要求真手机。记录虚拟机/系统/API/目标、基线 HEAD 与未提交差异、产物摘要、命令、票号和证据；不能把 check 或构建本身称作虚拟机功能验收。
2. 第一阶段全部适用测试通过、进程/资源清理并释放后，确认待提交源码与被测内容一致，立即本地提交本轮实现。随后编辑唯一真机待测文档，登记这一次的实现 SHA、第一阶段证据及真机条目，再单独提交清单/交接文档；待测真机不阻塞提交和符合条件的 main 快进。仅构建成功、第一阶段失败/未执行不当作通过。
3. 第二阶段：用户后续要求集中真机测试时，读清单全部未通过项（待测、失败待复测、阻塞），核对实际版本/产物及目标真机、依赖/设备条件，取同一 FIFO 后执行。逐项更新状态、设备/OS、版本、票号、证据和失败/阻塞原因；未完成项继续保留，不删除旧通过证据。源码变化时重开受影响的已通过项，避免旧版本结果自动套到新版本。
4. 虚拟机安装中或不可用：继续开发、文档与必要静态检查/隔离编译，记录“第一阶段待虚拟机”，不占票、不启动测试或反复查询安装。没有真手机仅暂停第二阶段，不重启 ADB 或修复驱动。模拟器不覆盖的真蓝牙、硬件、厂商后台、真实相机/网络/显示输入明确列入第二阶段。用户明确指定单项测试时按其要求执行并标注阶段。
5. 两阶段都遵守取号/代码冻结/结束清理；清单的维护时机在活动票释放后，等待期间不改源码或待测内容。HANDOFF 只记录本轮摘要、条目 ID/链接及环境限制。静态/构建、自动回归、虚拟机功能/视觉、真机结果分开报告；历史结果仅覆盖原记录版本。纯文档规则更新只需静态核对，无需手机或虚拟机。

每次登记必须包含批次/条目 ID、实现提交及产物版本、第一阶段票号/环境/实际结果/证据、真机功能与异常场景、准备条件、步骤/命令、通过标准、用户操作和状态。已有同一场景只更新版本/影响范围，保留旧结果；新增场景使用新 ID。格式与当前累计条目见真机文档；未实现功能登记为“开发中/未具备测试条件”，不能伪装为可验收。

第一阶段常用入口是 `scripts/dev.ps1 windows-check` / `android-check`，以及按需要的 `android-test-build`。模拟器安装/启动/instrumentation 均在取得资格后执行，使用 SDK adb 的显式 `-s <模拟器标识>`，不能误操作已连接真手机；真机阶段显式核对物理目标。现有自动选择设备的脚本须先确认目标确为本阶段设备，不能在多设备情况下碰运气。第一阶段的具体虚拟机测试命令、网络可用性与不支持项，在安装完成后按实际环境记录，不假定新测试入口已经存在。

## 新设计 worktree 与 main 合入

向同仓库 main 合入必须单独领取现有 FIFO 的 `main 合入` 票，同仓库多任务共用，不同仓库隔离。等待冻结候选，取得 active/ready=true/退出码0 后重查 main，以绑定的完整 SHA 快进，核对并记录后释放。需同步/复验时先释放再处理并重新排队，不能持合入票等待测试票。纯文档直接维护 main 也须先取号；命令及恢复见 [main 合入取号](.agents/skills/linkos-test-queue/references/worktree-integration.md#main-合入取号)。下文 Git 示例的最终快进须在活动合入票内执行，并将分支名替换为申请绑定的完整 SHA；禁止 merge 的限制适用于测试票和等待票。

本地 main 已于 2026-09-28 按用户指示，由当前开发分支 `codex/linkos-sprint1` 直接更名；更名时提交为 `9df3a7e`。原 checkout 仍是 main 工作区，现有未提交胶囊切口开发保留在原位置，各功能验收状态沿用 HANDOFF。创建新设计时读取最新 main SHA；未提交文件不会随 worktree 自动复制，不能为了取主线基线顺手提交、stash 或丢弃他人的工作。

默认从最新本地 main 的已提交版本创建独立 `codex/<设计名>` 分支和 worktree；源码、指导、构建与测试都在该工作区。创建前检查 Git 工作区及 Codex `list_artifacts`，优先沿用同一设计的可用 worktree；需要新隔离区时使用 `create_worktree`，明确已核对的 main SHA 为 ref，等待返回路径后建立分支。详细入口：`.agents/skills/linkos-test-queue/references/worktree-integration.md`。这不改变新设计的实施授权，也不自动搬迁既有未提交工作；纯文档规则更新按静态核对交付。

| 阶段 | 操作与通过条件 |
| --- | --- |
| 开发 | 核对 main 基线，准备设计 worktree；源码、依赖及 APK/EXE 输出独立，手机/端口等仍是共享资源 |
| 测试候选 | 在设计分支合入最新 main，逐项解决内容/语义冲突；测试前保存稳定工作树、基线 HEAD、暂存/未提交差异与摘要，不要求预先提交本轮实现 |
| 取号 | 从被测 worktree 按下节申请同一 FIFO；等待及测试期间不修改候选，变更前撤回/清理并释放，之后重新申请 |
| main 改变 | 当前稳定工作树继续测试，通过清理后提交；同步 main 的合并工作树重新取号做第一阶段复验，通过后提交合并结果并更新真机条目 |
| 最终合入 | 第一阶段通过且已提交、候选包含最新 main、真机清单已登记，main checkout 干净无人占用；仅 `merge --ff-only`，失败则回到设计分支同步/复验；第二阶段待测不阻塞 |
| 结果 | 核对 main 指向最终候选，记录原 main / 被测源码摘要 / 实现与最终 SHA、阶段/票号/证据与真机条目 ID；不推送，空闲 worktree 可按工具归档 |

以下 Git 命令仅在阶段条件满足、没有自己的未关闭测试票时执行；替换工作区绝对路径和候选完整 SHA。测试票及等待票内不能执行 merge，最终快进必须持活动合入票。main 未签出时先准备可用工作区签出；已签出时使用它原来的 checkout，不能强制移动 checked-out ref。

```powershell
# 在设计 worktree 核对版本；新候选提交前同步主线并解决冲突：
rtk proxy git -C "<设计 worktree 绝对路径>" status --short
rtk proxy git -C "<设计 worktree 绝对路径>" rev-parse main
rtk proxy git -C "<设计 worktree 绝对路径>" merge --no-commit --no-ff main
# 解决冲突并保存 HEAD/差异/源码摘要，从该工作区取号做第一阶段。
rtk proxy git -C "<设计 worktree 绝对路径>" rev-parse HEAD
# 第一阶段通过并清理释放后提交被测实现/合并结果，再登记真机清单并提交文档。
# 验收后重新核对主线是否仍为候选祖先；非零退出则同步后重新取号复验：
rtk proxy git -C "<设计 worktree 绝对路径>" merge-base --is-ancestor main HEAD
# 取得活动合入票并重查全部条件后，于干净可用的 main checkout 执行：
rtk proxy git -C "<main checkout 绝对路径>" merge --ff-only <申请绑定的候选完整SHA>
rtk proxy git -C "<main checkout 绝对路径>" rev-parse HEAD
```

main 再次前进导致不能快进时，保留主线，回到设计 worktree merge/解决→重新取号做第一阶段→通过清理后提交→更新真机版本/条目，再尝试快进。禁止强制覆盖、整批 ours/theirs 或在 main 制造未验证的新树；不默认 rebase 已共享/已验收提交。测试后只补文档且运行内容/环境未变，可关联被测源码摘要与实现 SHA 复用证据；运行内容变化重新取号。main 缺失、checkout 脏/占用时保留设计分支，不能自行 stash/丢弃工作。第二阶段真机待测不阻塞已通过第一阶段并登记清单的合入；第一阶段未通过不能冒充通过合入。

## 测试申请与排队

2026-10-24规则/工具改进实现4077ae4、集成61f933b，#1077/#1078各队列16+启动器/调用方8通过，#1079固定1de23e7已合入main并核对六脚本；自有缓存已清，primary保护保留干净源码worktree。精确摘要、失败修正、恢复与未测边界集中[队列记录](docs/verification/Test_Queue_Safety_2026-10-24.md)。没有生产schema迁移或设备/业务验收，不推送。

项目默认技能：[测试队列](.agents/skills/linkos-test-queue/SKILL.md)；入口 `scripts/reserve.py`，需要支持SQLite serialize的Python 3.11+与Git。本机先核 `rtk proxy py -3 --version`（本轮3.14.6）；不用命中Store别名的python。v1全局FIFO，v2相交资源FIFO/最多两活动，完整操作→资源表及分项示例以技能为准；main票全局独占。各阶段scope/command写明实际目标，授权内直接执行。纯静态/编译遵循共享资源边界。

未登记外部占用用 `block-external --owner <观察者唯一ID> --note <PID/启动时间/资源来源>` 暂停授予；不是普通测试票，不改变既有FIFO。ready=false时不开始下一项，原活动票可清理关闭；原占用停止核实后 `unblock-external --block <编号> --owner <原owner> --note <停止证据> --confirm-stopped`，最后关闭恢复原模式。持久化schema3仅为安全阻塞，旧入口会拒绝，改用新版并明确--project，不能删库；不自动并发迁移、不自动超时恢复。poll/cancel/finish核对原worktree；关闭恢复例外和审计参数见技能。回归入口为 `check_queue.py` 和 `scripts/check-test-instance.py`，仅用临时仓库/合成状态，不要求启动AVD或业务构建。

从被测设计 worktree 的仓库根目录执行；`chat-id` 换成聊天 ID 或一次生成后沿用的 UUID，票号换成申请实际返回值。从其他目录调用时，在 action 前加 `--project "被测 worktree 绝对路径"`，确保票据记录真实工作区及候选 HEAD：

```powershell
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py status
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py request --owner "chat-id" --scope "第一阶段：Windows 本轮自动回归" --command "scripts/dev.ps1 windows-check"
# 等候时仅查询自己已提交的申请，不修改代码或先运行测试：
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py poll --ticket 1 --owner "chat-id"
# 仅在 ready=true、state=active、退出码 0 后执行原命令：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
# 测试进程结束且测试资源清理后释放（失败填 failed，中断填 interrupted，未执行填 not-run）：
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py finish --ticket 1 --owner "chat-id" --result passed --note "实际结果及证据路径；进程/资源已清理" --confirm-stopped
# 等待时要改代码或取消，先撤回申请；之后开发完重新申请，不能保留旧排位：
rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py cancel --ticket 1 --owner "chat-id" --note "撤回申请，调整实现后重新排队"
```

同一仓库/关联 worktree 共用 Git common-dir 下 `linkos-test-queue/queue.sqlite3`，自动建库，不进入提交。SQLite 事务原子发号，严格 FIFO；无活动申请且自己是队首时立即获得资格，否则退出码 2、`ready=false`。释放后队首通过 `poll` 取得资格，新申请不会插队。退出码 1 为错误，参数错误可能为 2，始终同时核对 JSON 状态。跨目录调用在 action 前加 `--project "仓库或 worktree 路径"`。

等待约每 15–30 秒查询一次，单次等待不超过 60 秒；报告票号/排位，不在等待期间编辑、格式化、生成或还原代码/配置/协议/资源，不切分支/合并，也不安装产物、占用测试端口或更改设备状态。轮到后核对源码/产物，再执行本轮测试。需要修复时先结束并释放资格，开发后重新排队。

未登记外部测试不会自动检测，首次申请前核对日志/进程/占用；发现后先登记独立外部阻塞，不能用普通等待票冒充占用。聊天/工具退出不自动释放原票或阻塞，没有超时抢占；确认原进程和资源停止后分别关闭。数据库异常不删库，代码冻结仍由协作规则落实。

队列工具回归：取得本项目测试资格后执行 `rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/check_queue.py` 与 `rtk proxy py -3 -B scripts/check-test-instance.py`。覆盖v1单活动/v2双活动、资源FIFO/屏障、事务并发、外部阻塞及最后关闭恢复、旧入口拒绝、工作区校验/显式关闭恢复，以及槽位阻塞下启动拒绝/原票清理。仅临时Git仓库与合成状态/自有Python进程，不使用应用数据或手机，不代替业务/实体或实际多聊天验收。

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 多工作区测试排队与冻结 | 第一阶段目标虚拟机/测试环境可用，两个已授权工作区共用仓库 | A 取号测试，B 申请等待；A 清理释放后 B poll 并执行，核对 B 等待时源码/资源 | 单活动票、FIFO 顺序、等待无写入/冲突操作、失败/取消无残留 | 安排现有工作区；不为流程验证默认创建聊天或子代理 | 第一阶段流程待验；第二阶段继续同一队列 |
| worktree / main 并发更新与真机登记 | main 基线、可用第一阶段环境、两个授权工作区、独立产物 | A 测稳定候选，B 使 main 增加已验证提交；A 通过清理后提交，再 merge 最新 main、取号复验、通过后提交合并结果/清单，最后 ff-only；不能快进则重复 | 双方内容/产物保留，冲突在设计分支解决；第一阶段证据对应源码与提交、真机条目完整，main 仅快进；真机待测不阻塞合入 | 虚拟机安装完成后提供可用环境并安排现有工作区 | 第一阶段流程待验；本轮仅规则静态核对，无协作/设备/合入实测 |

## 目录与入口

功能更新前读取项目技能 `.agents/skills/linkos-feature-maintenance/SKILL.md`，其 `references/features.md` 覆盖所有现有功能和 V1 规划功能。根目录 `AGENTS.md` 是强制入口。新增或修改功能时同步更新对应指导的源码/资产路径、约束、运行与验证方法及证据状态；规划指导不授予后续 Sprint 实施权限。绑定专项更新步骤见 `references/pairing.md`。

| 路径 | 用途 |
| --- | --- |
| `docs/LinkOS_V1_Spec.md` | 审查后的完整 V1 规格 |
| `docs/plans/Sprint_1.md` / `docs/plans/Sprint_2.md` / `docs/plans/Sprint_3.md` | 发现、绑定及文件计划、模块职责和验收 |
| `protocol/discovery-v1.json` | Manufacturer Data 格式和两端共享测试向量 |
| `windows/src-tauri/src/main.rs` | Tauri 命令组合和退出清理 |
| `windows/src-tauri/src/protocol.rs` | 广播编码和协议测试 |
| `windows/src/main.ts` | 桌面文件/连接/发现导航及页面挂载 |
| `android/app/src/main/java/dev/linkos/app/MainActivity.kt` | 权限和前台生命周期入口 |
| `android/core/src/main/kotlin/dev/linkos/core/DiscoveryController.kt` | 扫描窗口、去重、过期、节流和回调隔离 |
| `scripts/dev.ps1` | 本地构建便捷入口 |
| `.agents/skills/linkos-test-queue/SKILL.md` / `scripts/reserve.py` / `scripts/check_queue.py`（后两项位于该技能目录） | 默认测试申请、FIFO 队列、代码冻结指导及工具自身回归 |
| `docs/verification/Real_Device_Pending.md` | 每轮实现提交后的统一真机待测登记，以及用户后续集中验收的全部未通过项目与结果 |
| `scripts/repair-adb-interface.ps1` | 单个 Huawei/Honor WinUSB ADB 接口的只读诊断及可回退修复 |
| `windows/vite.config.ts` | 排除 Rust 构建目录的前端文件监听配置 |
| `windows/app-icon.svg` / `windows/src-tauri/icons/` | 桌面图标源文件与构建所需 PNG/ICO |

## Windows 开发环境

需要 Node.js 20.19+ 或 22.12+、Rust stable MSVC、Visual Studio C++ Build Tools、Windows SDK、WebView2。原生后端只面向 Windows。

本机已发现 VS 18 BuildTools。便携 Rust 安装在 `.tools/cargo` 和 `.tools/rustup`，便携 JDK 21 在 `.tools/java`；未修改系统 PATH。这些目录不提交，新机器可安装相应工具链后使用同样源码。RTK 为本机 shell 约定；没有 RTK 的普通环境可去掉命令的 `rtk` / `rtk proxy` 前缀。

从仓库根目录：

```powershell
rtk npm --prefix windows ci
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-dev
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
```

`windows-check` 依次执行前端测试、TypeScript/Vite 构建、Rust 测试；本机均已通过。`windows-build` 也已通过，生成可独立启动的 `windows/src-tauri/target/release/linkos.exe`。前端输出为 `windows/dist/`。未配置安装包或签名。提交的 `Cargo.lock` 固定了本次验证所用 Rust 依赖。

图标按 Android 现有图形制作。重新生成：`rtk npm --prefix windows run tauri -- icon app-icon.svg --output ../artifacts/generated-icons`，再将其中的 `icon.ico` 与 `icon.png` 复制至 `windows/src-tauri/icons/`。Tauri 的 `gen/` 与编译缓存忽略，不提交。

只预览网页：`rtk npm --prefix windows run dev`，地址 `http://127.0.0.1:1420`。普通浏览器没有原生桥，不能证明广播、蓝牙、浮窗或传输。关闭桌面主窗口隐藏到托盘；托盘“退出 LinkOS”才释放广播、连接、后台文件任务和 RFCOMM。

## Android 开发环境

JDK 21、Android SDK Platform 36、AGP 默认 Build Tools 35.0.0、Gradle Wrapper 8.13；最低 API 31 / target API 36。
设置 `ANDROID_HOME` 或不提交的 `android/local.properties` 中的 `sdk.dir`。便捷脚本默认使用 `%LOCALAPPDATA%/Android/Sdk`。本机已根据现有许可自动安装 Platform 36 revision 2 与 Build Tools 35.0.0。

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
```

脚本运行 `:core:test :app:assembleDebug :app:lintDebug`，Gradle 缓存放在 `.tools/gradle-home`。2026-09-28 Sprint 2 最终核心测试 16/16；APK 构建通过；lint 为 0 errors / 17 warnings / 1 hint，分类及保留原因见 Sprint 2 验证记录。`DiscoveryTest.packetsPreserveTheCountdownAndDoNotExtendTheScan` 覆盖持续报文不重置倒计时提示或扫描截止时间；修复位于 `DiscoveryController.kt`，Compose 继续读取现有只读状态。

首次运行需下载 Gradle 与 Maven 依赖。脚本将已有 `HTTPS_PROXY`（优先）/ `HTTP_PROXY` 的无凭据 HTTP 代理地址传给 Gradle；Java 不会自动读取这些 shell 变量。需要代理认证时，用本机私有 Gradle 配置，不能提交凭据。本轮 Kotlin 编译器依赖跳转 GitHub 的直连超时在传入代理后恢复。Wrapper 首次下载独立于 Gradle 构建；本轮超时的发行包使用官方地址续传后按 properties 中的 SHA-256 校验完成。SDK 许可未接受或下载失败时停止并记录原因，不跳过检查。

输出与报告：

- APK：`android/app/build/outputs/apk/debug/app-debug.apk`
- 核心测试：`android/core/build/reports/tests/test/index.html`
- Android lint：`android/app/build/reports/lint-results-debug.html`

Gradle Wrapper 源码来自 Gradle v8.13.0 官方仓库；发行包 SHA-256 已固定在 properties，Wrapper JAR SHA-256 应为 `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f`。

## Android 官方模拟器

测试多实例并发的拟议入口、资源隔离、队列迁移和验收见 [设计计划](docs/plans/Parallel_Test_Instances.md)。当前尚未实施，文中测试参数与新脚本不可直接使用；仍按本节单 AVD 和现行全局 FIFO 操作。

本机已安装并启动：Android Emulator 稳定版 37.1.11；官方 Android 16 / API 36 AOSP x86_64 镜像 revision 2（无需 Google 商店），AVD `LinkOS_API36`，专用端口 5580 / 序列号 `emulator-5580`。使用 4 GiB RAM、4 核、1080×2400、420 dpi、4 GiB 数据分区及自动 GPU；本次 `-accel-check` 返回 0，WHPX 10.0.26200 可用，无需修改 BIOS 或重启。SDK 在 `%LOCALAPPDATA%/Android/Sdk`，AVD 在 `%USERPROFILE%/.android/avd`。桌面快捷方式“LinkOS 安卓虚拟机”用于日常手动启动；代理自动启动与测试必须先取号，同一 AVD 已开时直接使用。#16 首次验证 core 36 项、仪器 14 项通过，lint 0 errors；胶囊竖屏显示/展开/收起/拖动、横屏顶部已实际预览，范围与限制见 [环境验收记录](docs/verification/Emulator_2026-09-28.md)。

```powershell
# 只读环境诊断。
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/emulator/emulator.exe" -accel-check
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/emulator/emulator.exe" -list-avds
# 取得 FIFO 资格后启动；也可用桌面快捷方式。禁止同一个 AVD 重复启动。
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/emulator/emulator.exe" -avd LinkOS_API36 -port 5580 -gpu auto -no-boot-anim -no-snapshot-load
```

启动命令占用当前终端；另一终端在同一活动票中操作。以 `get-state` 返回 `device` 且 `sys.boot_completed` 为 `1` 判定启动完成；按启动日志限时检查，不无限轮询。设备无响应时查看本次日志，不能直接重启共享 ADB。以下 APK 路径相对被测 worktree，先构建并保存 SHA-256，不能复用来源不明的共享 APK：

```powershell
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s emulator-5580 get-state
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s emulator-5580 shell getprop sys.boot_completed
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-test-build
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s emulator-5580 install -r android/app/build/outputs/apk/debug/app-debug.apk
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s emulator-5580 install -r -t android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s emulator-5580 shell am start -W -n dev.linkos.app/.MainActivity
# 无外部主机依赖的证书适配、选路错误分类、Room 迁移回归，共 6 项。
rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" -s emulator-5580 shell am instrument -w -r -e class dev.linkos.app.pairing.PinnedTrustDeviceTest,dev.linkos.app.pairing.TransportFailureDeviceTest,dev.linkos.app.pairing.TrustMigrationDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

新 AVD 首次进入 App 需按实际场景授予附近设备、通知和“显示在其他应用上层”权限。UI 冒烟核对启动无崩溃、权限失败可恢复、后台胶囊显示/展开/收起/拖动，并保存实际截图；上述 6 项仪器结果需出现 `OK (6 tests)`，同时检查 `INSTRUMENTATION_FAILED`、失败数与崩溃日志，不能只看 ADB 进程退出码。最新主线的 `dev.linkos.app.dynamicisland.IslandGeometryDeviceTest` 另含 8 项长边/IME/窗口回归，在已授权悬浮权限的 AVD 可追加到 class 列表，组合运行要求 `OK (14 tests)`；几何与注册回归不代替实际界面预览。

模拟器通过 `10.0.2.2` 访问电脑回环地址；电脑 listener 必须实际可达。`adb reverse` 只转发应用测试所需端口，创建前核对现有映射，结束仅移除本票创建的映射，不批量 `--remove-all`。TCP/WSS 联调仍走真实认证及证书 pin，不能用模拟在线设备替代。当前 `sprint2-device-test.ps1` / `sprint3-device-test.ps1` 必须显式传 `-Serial`；模拟器和手机并存时只操作指定目标，等价 ADB 步骤同样显式 `-s`。默认 HostPort=0，由脚本读取实际动态端口并创建、清理自己的 reverse。

| 场景 | 默认测试环境 / 通过标准 | 剩余要求 |
| --- | --- | --- |
| 安装、启动、权限、UI/悬浮窗、不同尺寸与系统版本 | 官方 AVD；无崩溃、可恢复权限状态、实际可见交互正确 | 厂商皮肤、后台保活与真实触控仍需补测 |
| Keystore/Room/系统 TLS 适配与主机自动测试 | 本轮产物对应的 AVD 仪器结果或主机报告通过 | 不扩展为真实射频互通 |
| 聊天/文件/TLS 认证 | AVD 与真实电脑可达网络，消息内容与文件哈希一致、错误身份被拒绝 | 实际 Wi-Fi 切换/断网矩阵单独登记 |
| BLE 发现、RFCOMM、USB、厂商后台、真实相机扫码 | 可用真机与相关电脑硬件，按已有累计清单 | 待用户后续联测；模拟器不代替 |

来源：[官方命令行工具](https://developer.android.com/tools/sdkmanager)、[AVD 管理](https://developer.android.com/tools/avdmanager)、[硬件加速](https://developer.android.com/studio/run/emulator-acceleration)、[模拟器网络](https://developer.android.com/studio/run/emulator-networking)。官方仓库 XML 与下载 ZIP 的公布校验核对后安装；已有 SDK/手机驱动不覆盖，下载、AVD、APK 与截图保持本地，不入 Git。

## ADB 连接诊断

2026-09-29 集中真机预检：用户提供的无线地址 `10.234.96.191:5555` 在 #80 / #81 两次连接超时10060，尚无可操作的物理 ADB 目标；用户提示手机可能已换 IP。当前 Windows 只读检查识别 PLA-AL10 / WinUSB ADB Interface、PnP问题码0，但该接口的两个 DeviceInterfaceGUID 字段和修复标记均为空。没有执行修复或重启 ADB；下方2026-09-28的成功修复为历史证据，不代表本次接口注册状态。完整预检见 [Real_Device_ADB_2026-09-29](docs/verification/Real_Device_ADB_2026-09-29.md)。

无线重试时先向用户核实手机当前 IP 与 **ADB连接端口**，使用新测试票执行 `adb connect <实际IP:端口>`；检查连接输出及显式 `adb -s <实际IP:端口> get-state`，成功后核对型号、OS/API和非模拟器标记，才安装并测试。ADB connect 本次超时仍返回进程退出码0，因此必须检查输出，不能只看退出码。网络邻居条目可能是缓存，不证明端口连通；不能仅凭同一 Wi-Fi 或旧IP开始仪器测试。失败后确认连接进程结束且没有自有测试资源，再按实际未执行结果释放票。

此前 ADB 列表为空时，Windows 识别 PLA-AL10 和标准 FF/42/01 WinUSB ADB Interface，问题码 0，但缺少 DeviceInterfaceGUID(s)。2026-09-28 用户完成修复后，get-state 已返回 device；只读脚本确认标准 GUID `{F72FE0D4-CBCB-407D-8814-9ED673D0DD6B}` 与 RepairMarker=1，APK 安装及调试正常。保持 USB 调试开启和数据连接稳定；无需再执行修复。

`scripts/repair-adb-interface.ps1` 无开关时只读检查；`-Apply` 需要管理员，仅允许一个已连接、VID 12D1 的标准 ADB WinUSB 接口，且拒绝覆盖已有注册值。它补充标准 ADB GUID 并重启该接口；`-Undo` 仅撤回该脚本标记的改动。不安装驱动，不读取手机数据，不输出序列号。已验证非管理员拒绝写入、接口不存在拒绝执行和修复后只读检查；本轮未执行回退。

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/repair-adb-interface.ps1
# 以下命令须在管理员 PowerShell 中运行：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/repair-adb-interface.ps1 -Apply
# 如需回退：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/repair-adb-interface.ps1 -Undo
```

依据：[Microsoft WinUSB 注册说明](https://learn.microsoft.com/en-us/windows-hardware/drivers/usbcon/winusb-installation)、[Android 官方 ADB USB 描述符中的 GUID](https://android.googlesource.com/platform/packages/modules/adb/+/refs/heads/android13-qpr3-c-s11-release/daemon/usb_ffs.cpp)。ADB 37.0.1 的新旧 USB 后端及独立官方 36.0.2 均曾检查，未解决本轮症状；版本切换不能替代正确的接口注册。ADB 服务由所有本机调试会话共享，诊断时避免并发重启。

## BLE 真机验收（本机组合已执行）

1. 先确认 ADB 返回 device，再安装并启动客户端。若 adb 未加入 PATH，从仓库根目录执行：

   ```powershell
   rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" get-state
   rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" install -r android/app/build/outputs/apk/debug/app-debug.apk
   rtk proxy "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe" shell am start -W -n dev.linkos.app/.MainActivity
   ```
2. 启动 Windows 客户端，公开名称设为 `My PC`，点击开启广播。必须观察真实 `Started` 状态；`Waiting`、`Aborted` 不算成功。
3. 安装 APK、打开 App，在系统提示中授予附近设备权限；拒绝时应显示可恢复提示。无 BLE 或蓝牙关闭时不崩溃。
4. 扫描窗口内看到 `My PC`、Windows 版本、RSSI；中文 `我的电脑` 可测试完整 12 字节边界。
5. 手机持续扫描中停止电脑广播，10 秒后显示“暂未发现”；30 秒扫描结束后显示“上次扫描结果 / 扫描已停止”，不能继续声称实时在线。
6. 测试重复启动/停止、退后台、蓝牙关闭、权限拒绝/撤回和高频重新扫描；后台无无限扫描。
7. 记录设备型号、OS、驱动、结果与截图；不记录手机序列号或个人数据。生成证据放 `artifacts/`，不提交缓存和生成产物。

本机实测：中英文名称与 Windows 11 正确，RSSI 约 -41～-47 dBm；停止广播后捕获“13 秒前 / 暂未发现”；最新 APK 的系统扫描记录为 30081ms。退后台后 started/stopped 计数相等。快速旋转可触发 10 秒限流提示，稍后可重新扫描；原旋转设置已恢复。

PLA-AL10 的附近设备权限在应用信息 → 其他权限 → 附近设备中恢复；返回 LinkOS 后自动扫描。测试蓝牙开关优先使用手机设置：该设备的 `svc bluetooth` 虽完成切换，命令进程仍会因厂商 AppOps 异常退出，必须独立核对实际状态。

公共广播可能被伪造；BLE 发现不授予 Sprint 2 的信任或任何业务权限。0xFFFF 是内部测试 ID，正式分发前必须更换方案或合法分配。

## Sprint 2 使用与入口

1. 两设备连接可互访的局域网。Windows 启动 `windows/src-tauri/target/release/linkos.exe`，点击左侧“安全连接”，选择手机可访问的本机 IPv4，开启连接服务。只监听所选地址的 TCP 53317；不自动新增防火墙规则。
2. 点击“生成绑定二维码”；手机打开“安全连接”→“扫码绑定”，按系统提示允许相机后扫描。二维码 120 秒有效、只能消费一次；重新生成立即使旧码失效。
3. 两端都显示安全会话已连接才算成功。蓝牙发现与连接独立；手机灵动岛默认开启，获得必要权限且前台服务实际运行后，退后台保留连接；关闭服务或服务无法运行时离开会断开，返回后可在已绑定电脑卡片重连。
4. 地址变化时，电脑停止并在新 IPv4 开启服务；手机“更新地址”输入 `wss://新IPv4:53317/linkos` 后连接。仍核对原电脑公钥，不因地址变化自动接受新身份。
5. 双端提供解除绑定。在线手机解绑会请求电脑同时撤销；离线仅移除本机并提示在电脑移除。电脑解绑使该手机全部旧会话失效。二维码或连接失败时检查有效期、两端时间、所选网卡、AP 隔离、防火墙和 VPN；不得关闭证书验证来排障。

| 功能 | 入口与所有者 |
| --- | --- |
| 字段、签名转录与共享向量 | `protocol/pairing-v1.json`、Rust `session_protocol.rs`、Kotlin core `PairingProtocol.kt` |
| Windows DPAPI / TLS | `windows/src-tauri/src/identity.rs` |
| Windows 原子信任存储 | `windows/src-tauri/src/trust.rs` |
| Windows listener / QR / 认证 / 撤销 | `windows/src-tauri/src/session.rs`，由 `main.rs` 注册 Tauri 命令 |
| Windows 绑定界面 | `windows/src/pairing.ts`、`style.css`，由 `main.ts` 挂载 |
| Android 状态与生命周期 | core `PairingController.kt`、app `pairing/PairingViewModel.kt`、`MainActivity.kt` |
| Android Keystore / Room / TLS | app `pairing/PhoneKey.kt`、`TrustDatabase.kt`、`PairingClient.kt` |
| Android 扫码与界面 | `MainActivity.kt` 的 ScanContract、`ui/PairingScreen.kt` |
| 持久化 schema / 备份排除 | `android/app/schemas/`、`android/app/src/main/res/xml/data_extraction_rules.xml` |
| 维护和升级方法 | `.agents/skills/linkos-feature-maintenance/references/pairing.md` |

Windows 正式状态位于 `%LOCALAPPDATA%/dev.linkos.desktop/`：`identity.dpapi` 是当前 Windows 用户保护的私钥，`trusted_devices.json` 仅存公开身份与显式授权策略（旧记录空权限；Sprint 3 可仅含 files_auto_receive）；`transfer-settings.json` 存收件目录。Android 正式 Room 库为应用私有 `linkos-trust.db`，Keystore alias 为 `linkos.identity.v1`。损坏/丢失时保留文件，服务失败关闭；不要以删除数据、自动重建密钥或放宽校验作为默认修复。

## Sprint 2 验证

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
# 已连接并授权 USB 调试的手机：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint2-device-test.ps1 -Serial 3EV0225618004634
```

Windows check 包含 7 项 Rust 测试（其中真实 TLS 集成测试覆盖多个认证/撤销场景）和 2 项既有前端测试；另有 1 个手动设备主机测试默认忽略。Android core 共 16 项测试。设备脚本构建、安装测试 APK，通过 USB reverse 的动态端口验证真实 Android Keystore、Room 和固定身份 WSS，最终必须有 `OK (1 test)`；该测试不会读取或删除正式可信记录。输出位于忽略的 `artifacts/sprint2-device/<serial>/`，临时 QR 与 reverse 在结束时清理。APK 可保留供重跑；正式 APK 不包含测试主机或 QR 注入入口。上方 Serial 为本机物理设备示例，换设备时先核对并替换。

`scripts/dev.ps1 android-test-build` 仅构建 `app-debug.apk` 和 `app-debug-androidTest.apk`；`device-host` 是设备脚本调用的独立测试主机。`scripts/generate-pairing-vectors.mjs` 会改写共享契约与公开向量，普通验证不要执行。Room schema 是版本化源契约，需提交；测试日志、设备截图、QR、DPAPI 和产物不提交。

手动验收：实际扫码、过期/旧码拒绝、双方状态、手机前后台、两端退出再启动与重连、任一端解绑、旧连接关闭、错误地址恢复。USB 测试不证明局域网路由或相机；每种证据单独记入验证文件。图形或扫描失败时先诊断当前接口，不重跑已完成的 ADB 驱动修复。

Android/OkHttp 适配注意：`PinnedTrust` 三参数 `checkServerTrusted` 由 Android 反射调用，必须保留 `@Keep`。缺失时本机出现已完成 TLS 但 `peerCertificates` 为空的失败；修复后真实手机互通通过。仍使用默认 IP SAN 验证与严格 SPKI/self-signature/validity 检查。依赖升级必须复验此路径。

## 界面参考

相关 UI 任务默认使用以下全局技能，触发规则见 `AGENTS.md`：

- `C:/Users/jacky/.codex/skills/ios-hig-design/SKILL.md`：整体苹果风格设计。
- `C:/Users/jacky/.codex/skills/widgetkit/SKILL.md`：小组件卡片、尺寸、刷新和交互状态。
- `C:/Users/jacky/.codex/skills/activitykit/SKILL.md`：实时活动、进度、倒计时和灵动岛式呈现。

2026-09-28 已使用 Codex skill-installer 安装。技能在用户全局目录，不随项目提交；下一轮对话可发现新技能。其他机器可用 Skills CLI 恢复：

```powershell
rtk npx skills add wondelai/skills --skill ios-hig-design -a codex -g -y
rtk npx skills add dpearson2699/swift-ios-skills --skill widgetkit --skill activitykit -a codex -g -y
```

确认三个 `SKILL.md` 存在，并在新对话中确认技能可见。只采用适用设计原则，实现仍使用 Compose / Tauri。此前技能安装步骤没有修改界面；Sprint 2 已将这些原则用于绑定页，并按 `avoid-ai-design` 复查本轮新增 UI。

本机设计参考：`D:/Code/codex/codex-study/awesome-design-md/design-md/apple/DESIGN.md`，只借鉴中性色、蓝色操作和间距。Toast 使用 `D:/Code/codex/codex-study/awesome-design-md/.agents/skills/transitions-dev/22-toast.md`，保留减少动态效果支持。

## Sprint 3 使用与入口

1. 用 Sprint 2 步骤建立安全连接。默认进入“聊天”；两端只保留“聊天 / 连接”。文件从聊天输入框＋选择，附近发现合入连接页。在线状态来自认证会话，BLE 信号不授予文件权限。
2. 手机→电脑：点已连接电脑的“选择文件发送”，在系统选择器选图片、视频、PDF、ZIP 或其他文件；可信设备默认自动接收，电脑关闭对应手机“自动接收此手机”后显示确认弹窗，偏好重连保留。
3. 电脑→手机：聊天页选择已连接手机，＋→从文件管理器选择；手机默认自动接收，聊天→设置关闭“可信设备自动接收”后显示底部确认请求。
4. 顶部进度胶囊显示真实字节、百分比与耗时，可展开/收起及取消；对端完成长度/SHA-256 校验与保存后才显示完成。后台传输须启用前台服务，平台/OEM 限制与实际效果待本轮联测。
5. 超过旧 2 GiB 上限需要两端均更新。复跑双端边界向量与 API36 双向哈希见[文件维护](.agents/skills/linkos-feature-maintenance/references/files.md#单文件-100-gb2026-11-19)。Windows 默认 Documents/LinkOS/Received，可点“更改”选择目录；Android 存 Download/LinkOS/Received。重名另存，不覆盖、不自动打开/执行。100 GB 上限、64 KiB 分块、每连接一个任务、Windows 同时最多两个。取消/断连需重新选文件发送。

| 功能 | 源码与所有者 |
| --- | --- |
| 文件契约 / 共享向量 | `protocol/transfer-v1.json`、Rust `transfer_protocol.rs`、Kotlin core `TransferProtocol.kt` |
| Windows 流式任务 / 校验 / 原子保存 / 目录设置 | `windows/src-tauri/src/transfer.rs`，由 `session.rs` 注册认证后的连接生命周期 |
| Windows 原生文件/目录选择 / 命令 | `windows/src-tauri/src/main.rs`（rfd）、`trust.rs`（独立自动接收权限） |
| Android 文件状态机与可替换流 | `android/core/src/main/kotlin/dev/linkos/core/TransferController.kt`，`PairingController.kt` 的可选 SessionExtension |
| Android SAF / MediaStore | `android/app/src/main/java/dev/linkos/app/transfer/AndroidFileAccess.kt`、`MainActivity.kt`、`pairing/PairingViewModel.kt` |
| 桌面页面 / 动画 / 接收弹窗 | `windows/src/transfer.ts`、`transfer.css`、`main.ts` |
| 手机聊天收件 / 胶囊 / 收件底部面板 | `android/app/src/main/java/dev/linkos/app/ui/ChatScreen.kt` / `TransferComponents.kt`，MainActivity 挂载 |
| 隔离 UI 状态夹具 | `windows/tests/transfer-preview.html` / `.ts`，仅开发环境，明确显示测试标签 |
| 自动测试 / 真机测试 | `session_tests.rs`、两端 TransferProtocol/TransferController 测试；Android app `androidTest/.../transfer/TransferDeviceTest.kt` |
| 维护与迁移指导 | `.agents/skills/linkos-feature-maintenance/references/files.md` |

UI 动效使用 transitions-dev 的 01-card-resize、06-modal 和 Apple 活动/组件原则；网页遵守 prefers-reduced-motion，Compose 遵守系统动画缩放。字体、状态语义和按钮尺寸继续用系统主题。两端视觉证据分别记录，手机深/浅主题与实际收件/传输已目视检查。

## Sprint 3 验证

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-check
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-test-build
# 手机连上并已授权 USB 调试，桌面连接服务停止、53317 空闲后：
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/sprint3-device-test.ps1 -Serial 3EV0225618004634
```

本轮自动测试：Windows 前端 2/2、Rust 11 passed / 2 ignored；Android core 20/20，APK/lint 通过（0 errors / 17 warnings / 1 hint）；测试 APK 构建通过。两个 ignored 为需设备参与的测试主机。Windows 实际发布版已查看空态与页签；浏览器状态夹具核对等待、进度展开/收起、完成、错误与接收焦点。更多结果见 Sprint 3 验证文件。

设备脚本使用 `scripts/make-transfer-fixture.mjs` 生成 4 秒、恰好 104857600 字节的合法 MP4（需要 ffmpeg/ffprobe；本机 PATH 已有）；测试 `transfer-host` 仅监听 loopback，通过 USB reverse 双向传送并核对实际保存内容。Android 使用独立测试数据库/Keystore alias 与专用 TestReceived 目录，不读取正式绑定；最终必须匹配 OK (1 test) 和 Windows SHA-256。脚本安装 APK，finally 清理专用 QR/reverse/私有测试文件；不重启 ADB、不修改防火墙。生成内容在忽略的 `artifacts/sprint3-device/`：benchmark.mp4、benchmark.json（两向耗时、端到端平均 MiB/s、基线/峰值 PSS KiB）、windows-memory.csv（200ms WorkingSet/Private 采样）及日志。采样峰值不等于瞬时峰值；端到端吞吐包含准备/确认/保存，不作为网络带宽承诺。

用户随后连接 ADB：USB instrumentation OK (1 test)，双向各 100 MiB、实际保存哈希一致；无 reverse 的真实 Wi-Fi 正式客户端通过 SAF / Windows 原生选择器双向各 100 MiB、哈希一致。手机深/浅主题、收件面板和真实进度已目视检查；MainActivity 的根 Surface 修复深色背景，更新 APK 已安装。夜间模式恢复 yes。详细耗时/内存与证据见验证文件；长名称/空文件/拒绝/取消/断网/撤权/磁盘满、手机横屏/大字体/读屏与减少动态效果仍需扩展真机矩阵，不能以自动脚本替代。

界面夹具：启动 Vite 后打开 `http://127.0.0.1:1420/tests/transfer-preview.html`，用“测试状态”切换与操作。仅提供固定数据，正式 index 不导入，生产 dist 不包含夹具。任何夹具状态不能作为在线/互通证据。

限制：Android OkHttp 在回调前组帧，应用帧限制不能保证恶意已信任电脑的巨帧内存上限；Windows 强杀/掉电可能留下 .partial，当前不自动扫描删除用户目录。普通取消/断连的清理已自动测试，真实删除失败/满盘与掉电仍待验证。

## 聊天、后台胶囊、小球与仅蓝牙

### Wi-Fi 与蓝牙独立开关及自动选路

2026-09-28 新授权/实现，维护入口 `.agents/skills/linkos-feature-maintenance/references/transports.md`，计划 `docs/plans/Dual_Transport.md`，验证 `docs/verification/Dual_Transport_2026-09-28.md`。两个服务已支持共存，不再使用旧互斥模式。

1. 电脑“安全连接”分别开关 Wi-Fi/蓝牙。Wi-Fi 先选本机 IPv4；蓝牙先在两端系统设置配对。两端开关控制本应用，不替用户切换系统无线电。可以两个同时开启；“全部关闭”停止两者。
2. 手机“连接”分别开关 Wi-Fi/蓝牙，偏好重启保留。首次扫码绑定；双开二维码携带两个地址，需要本轮两端版本。已有绑定可“设置蓝牙地址”选择系统已配对电脑，或“更新地址”填写 wss://IPv4:53317/linkos。地址只是候选，不免身份验证；原绑定、公钥和信任保留。
3. 手机自动重连在已允许且有地址的通道中优先 Wi-Fi；建连失败/超时尝试蓝牙。已认证通道断开可有界重连另一尚未尝试的通道；证书/身份/协议/持久化失败停止。当前通道在手机卡片、电脑可信列表与主窗/浮窗聊天提示中显示。
4. 关闭备用通道保留当前连接；关闭当前通道/开启 Wi-Fi（原为蓝牙-only）会重新选择并清理旧会话。首次绑定进行中改开关取消并提示重新扫码；双关不连接。切换中断的文件重新选择发送，聊天消息不自动重发。
5. 最优选择目前采用 Wi-Fi 吞吐优先的固定策略，没有实时测速/多通道聚合。回退至蓝牙后保持该会话，下次自动连接再优先 Wi-Fi。收到“状态未知”时等待状态恢复，不把旧快照当实时在线。

标准构建：`scripts/dev.ps1 windows-compile` / `windows-build` / `android-build` / `android-test-build`。标准产物路径仍为 `windows/src-tauri/target/release/linkos.exe`、`android/app/build/outputs/apk/debug/app-debug.apk`、`android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`；覆盖正在验收的共享产物先取得队列资格。

本轮存在其他手机验收，最终构建采用忽略目录隔离输出，实际交付 EXE 为 `artifacts/dual-transport/windows-target/release/linkos.exe`，APK 为 `artifacts/dual-transport/android-isolated/app/outputs/apk/debug/app-debug.apk`，测试 APK 为同目录下 `apk/androidTest/debug/app-debug-androidTest.apk`。Gradle 必须在 beforeProject 设置 buildDirectory；projectsEvaluated 过晚，仍会写共享 APK，已发生并记录在 verification，旧混合 kapt 缓存需改用新目录。本轮未安装/启动验收。电脑使用新版前从托盘退出旧客户端，以免占用同一监听端口/信任库；后续联测再安装新 APK。

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 双通道自动回归/迁移 | 可用手机、新源码/工具链、FIFO 资格 | windows-check、android-check；android-test-build 后安装两 APK，am instrument -w -e class dev.linkos.app.pairing.TrustMigrationDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner；同一入口 class 改为 TransportFailureDeviceTest 执行分类回归 | 两端自动回归通过，迁移 OK (1 test)、分类 OK (3 tests)，旧公钥/地址/记录保留，备用地址重启保持 | 连接并授权调试手机 | 待用户后续联测；本轮只编译测试源码 |
| Wi-Fi-only / 蓝牙-only | 两端新版本、已绑定、系统蓝牙配对/附近权限；专用消息及附件 | 两端只开一种→连接→双向消息、图片、131073 字节文件→关服务 | 显示实际通道/送达，文件 SHA-256 一致，停止清理；蓝牙-only 无 IP 依赖 | 配对、切换系统无线、核对收件 | 待用户后续联测 |
| 双开、回退、当前/备用开关 | 两端新版本/双地址、Wi-Fi 可访问与可控断开、蓝牙正常、资格 | 双开自动连→关闭备用→恢复备用并停 Wi-Fi→重连蓝牙→下一次自动连 Wi-Fi；关闭当前、两者全关 | 双开优先 Wi-Fi；备用关闭不影响当前；可用性失败换路一次；无双会话/重复发送；中断文件清理并明确重发 | 保持应用/方向稳定，切换开关和可访问网络 | 待用户后续联测 |
| 错误身份/撤销/不确定绑定 | 可控测试身份、双方新版本、临时数据、资格 | 错误 pin/证书/ready/撤销；auth 后断开再切换；首次绑定中改开关 | 认证失败停止，不以换路免验证；单次 token 不重复消费/发送，不确定时重新生成二维码；原信任保留 | 重新扫码，协助断连及权限操作 | 待用户后续联测 |
| 开关持久化/视觉/无障碍 | 新版本/已有 v1 DB 备份、长名称、大字体、读屏；资格 | 升级→重启；开关切换/等待/失败/双地址/窄窗；读屏操作；蓝牙权限拒绝/撤回 | 开关语义/标签清楚，无假在线/裁切；旧绑定及双地址保留，权限错误可恢复 | 提供可用显示/字体/读屏环境并操作系统权限 | 待用户后续联测；未预览，不声称视觉通过 |

### 手机灵动岛默认开启与连接外圈（历史动画证据）

以下为旧虚线/900ms/400ms动画的历史说明及验收，当前短线拖尾和成功闭合动画以“手机灵动岛四边布局”为准。

入口：`LinkApplication.kt::backgroundEnabled`（SharedPreferences `linkos-chat/background-enabled`，缺省 true）→`MainActivity.kt::restoreBackground/setBackground`（前台启动、系统权限）→`chat/ChatService.kt`（实际服务、窗口与状态订阅）→`chat/ConnectionIslandDrawable.kt`（绘制/动画）。聊天页开关展示偏好，实际未运行时显示“授权并开启灵动岛”；手动关闭和通知“停止连接”持久保存关闭，系统销毁只改变实际运行状态。没有新增协议、信任或媒体权限。

连接中以蓝色虚线沿胶囊边缘流动；PairingState 身份验证成功后转实线，停留 900ms 再在 400ms 内淡出外圈，聊天入口继续可用。失败/断开撤掉外圈。消息刷新不重播；移除窗口/停止服务取消动画与定时回调。系统动画关闭时虚线静止，成功实线 900ms 后直接撤掉。前台服务实际运行才可保留后台会话，OEM 强杀不保证在线。

构建命令：`rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-build`，输出 `android/app/build/outputs/apk/debug/app-debug.apk`；共享产物覆盖/安装/视觉验收先申请测试队列。Wi-Fi ADB 唯一可用目标时按已核实的 `adb -e install -r` 安装，不重启 ADB、不清除信任。证据 `docs/verification/Island_2026-09-28.md`。

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 默认开关与生命周期 | 新 APK、悬浮/附近设备权限、测试队列资格、已绑定电脑 | 前台启动→连接→退桌面→返回；关闭开关→冷启动→重新开启 | 默认开启并实际显示；后台真实在线；关闭持久保留且服务退出，重新开启可恢复 | 保持方向稳定，授权及前后台切换 | 本机默认开启/后台在线/关闭冷启动保持关闭通过；Android 13+ 通知拒绝、悬浮拒绝/撤回及 Activity 重建待用户后续联测 |
| 连接外圈、重连与减少动态效果 | 两端安全连接服务、新 APK、可观察握手过程、测试资格 | 连接观察虚线流动→成功实线→外圈消失；失败/快速重连/消息刷新/拖动收起再展开；系统关闭动画后复测 | 成功仅跟随认证；轮廓不裁切；旧淡出不清除新连接；静止模式无旋转且成功提示清理 | 观察连接过程，协助切换连接/系统动画设置 | 成功实线与淡出在实际 Wi-Fi 已目视确认；握手很短未捕获虚线运动，剩余场景待用户后续联测 |

### 手机灵动岛四边布局

最新方向见 `docs/plans/Island_Perimeter.md`；维护入口 `.agents/skills/linkos-feature-maintenance/references/island-overlay.md`，结果 `docs/verification/Island_Perimeter_2026-09-28.md`。默认左边中点，左右文字逐字竖排、上下横排；窗口/触区厚44dp、长度随文本在64–128dp内适配，字体11sp。2026-10-07可见黑底/蓝边改为约24dp，按字号/字形增加余量，入口 `LongEdgeIslandView.setCompactBackground`，实际范围见 `docs/verification/Island_Slim_2026-10-07.md`。按住拖遍四边，向上到边顶切换顶部。旋转/IME重新计算，隐藏恢复保留本Service位置，重启回默认位置。

轻点展开后按钮为「＋ / 发送 / 收起 / 隐藏」；此时再双击胶囊打开软件聊天。正文按内容测量（最多296×260dp），空历史区隐藏；收起保存草稿/关闭IME，隐藏保留后台连接/草稿，通过通知「显示胶囊」恢复。短线带渐淡拖尾：等待3600ms一圈，连接中950ms；成功保留当前轨迹继续一圈闭合，停留150ms再1800ms淡出。

FIFO内从所属worktree依次android-check → android-test-build → 显式 `adb -s emulator-5580 install -r` 两APK → `am instrument -w -r -e class dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`，要求OK(14 tests)。APK路径同下节，生成图在应用外部files/island-border-review和island-slim-review，检查后清理。实际预览四边/IME/草稿/四动作/双击/隐藏恢复与旋转，不能用几何或构建代替。真机OEM/射频连接状态等按Real_Device_Pending本轮项等待集中验收。

### LinkOS 单实例

Windows `windows/src-tauri/src/single_instance.rs` 在main入口持有会话级命名内核锁；跨checkout及debug/release共用，重复启动直接退出，托盘/隐藏窗口仍持有，真正退出/进程死亡由OS释放。异常获取失败不继续创建窗口/监听。此版重复启动不主动唤起已隐藏主窗，从已有托盘打开。Android沿用MainActivity singleTask/同进程Service。

FIFO内运行 `scripts/dev.ps1 windows-check` 的 `single_instance::tests`，验证同进程/跨进程争用与退出释放；实际EXE双启动、托盘存活和退出后重启另验。维护入口 `.agents/skills/linkos-feature-maintenance/references/single-instance.md`，证据同Island_Perimeter。

### 手机灵动岛长边布局（历史48×190dp版本）

以下为旧长边版本的操作/证据，不适用于当前四边布局；最新入口见上节。

本台历史结果见 Island_Long_Edge verification；最新待测/通过状态唯一维护于 `docs/verification/Real_Device_Pending.md` 的 RD-008/RD-009/RD-024（在线组合另关联 RD-006/RD-007）。本节提供运行入口和标准，不据此自动把其他设备标记通过。

当前方向由用户指定：竖屏左侧（标签旋转 -90°），横屏顶部（标签横排）；胶囊默认沿边中点，可按住沿边拖，比例仅在 Service 内保留。展开竖屏向右/横屏向下，正文正常阅读，空间不足可滚动。轻点胶囊切换，正文“收起”关闭键盘并保存草稿；胶囊/后台服务保留。Overlay 避开系统栏与切口，不替换系统状态栏。

源码：`chat/ChatService.kt::headerGestures/renderPanel/collapsePanel` → `dynamicisland/{geometry,overlay,ui,animation}`，前缀 `android/app/src/main/java/dev/linkos/app/`。维护入口 `.agents/skills/linkos-feature-maintenance/references/island-overlay.md`；计划 `docs/plans/Island_Cutout.md`；结果 `docs/verification/Island_Long_Edge_2026-09-28.md`。旧 positionPanel/usableSize 已移至独立几何/窗口层。

本轮用户指定有线 ADB，先按同仓库队列取号，然后**串行**执行（勿同时启动两个构建覆盖 app/build）：

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-test-build
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -d install -r android/app/build/outputs/apk/debug/app-debug.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -d install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -d shell am instrument -w -e class dev.linkos.app.dynamicisland.IslandGeometryDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner
```

需可用手机、已授悬浮权限、实际 foreground service；instrumentation 以 `OK (8 tests)` 判断，不能只看 adb 退出码。Debug 几何日志 tag 为 DynamicIslandGeometry，不含聊天/认证数据；OEM 过滤时暂设对应 log.tag=VERBOSE 并在结束恢复原值。APK/测试 APK/lint 输出在 android/app/build/outputs 与 reports；截图/XML/日志留在忽略 artifacts/island-cutout。

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 方向/挖孔/触摸/双窗/外围 | USB 手机、新 APK、悬浮权限、FIFO | 竖屏/两侧横屏，轻点开关、竖屏上下/横屏左右拖，外围导航；读 geometry/dumpsys | LEFT/TOP 正确、标签方向正确，入口避开状态栏/挖孔；无误展开、外围可点；收起仅胶囊窗/服务保留 | 保持前台与方向稳定，允许受控旋转 | 本台 Android 12 已通过；其他机型待用户后续联测 |
| 输入/IME/草稿/窄分辨率 | 新 APK/系统键盘、保存原 wm size/旋转设置 | 输入专用草稿→收起→再展开；方向/分辨率变化并滚动正文；结束清草稿/恢复设置 | 按全屏 IME 避让，输入/动作可达，草稿完整；实际窗限于可用屏幕，无残窗 | 不发送私人内容，协助切换其他输入法 | 本台 IME/草稿/1080×2324 已通过；其他 IME/字体待用户后续联测 |
| 动画/注册与销毁 | 8 项设备回归、新 APK，保存原动画 scale | 常规开关/关闭系统动画；首帧前刷新/开关/销毁回归 | 240ms 向内展开，胶囊不随内容尺寸漂移；禁动画立即终态；无重复 add/遗留窗口 | 后续手动快速连续点击、多指与权限撤回 | 本台终态及注册回归已通过；快速实际触摸/撤回权限待用户后续联测 |
| 设备/可访问性/在线组合 | Android 13–15/其他挖孔/无挖孔/折叠或多窗口、大字体/读屏、可信电脑/测试附件、FIFO | 上述矩阵，加读屏开关、多指取消、连接中蓝圈/消息/文件/复制与权限撤回 | 标题/动作可访问，认证与连接不受窗口影响；失败完整清理、蓝圈不重播 | 提供适用设备，开启读屏/字体、联电脑并操作原生权限 | 待用户后续联测；不以本台或历史在线结果替代 |

### 历史 · 手机灵动岛自由拖动与收起

以下为旧自由拖动版本的历史记录；当前源码/操作/待测矩阵以上节长边布局为准。原 ChatService 的 usableSize/positionPanel 已被 geometry/IslandWindowManager 取代，当前收起会移除独立正文窗、保留胶囊和服务。

构建/安装沿用上节命令；实际手势验收共用测试队列。2026-09-28 队列 #7 下 android-build 成功、lint 0 errors / 22 warnings / 2 hints，Wi-Fi ADB 安装 Success；竖屏胶囊/展开标题拖动、收起入口保留、草稿再展开保留、右下边缘限制及键盘关闭通过。未执行 core 自动测试、未重测实际连接。证据和产物摘要见 `docs/verification/Island_2026-09-28.md` 的同日追加小节。

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 胶囊/展开标题拖动、收起与草稿 | 新 APK、悬浮权限、Wi-Fi ADB、测试队列资格 | 拖胶囊→轻点展开→拖标题→输入本地草稿→收起→再展开；拖到四边再展开/收起 | 实际移动，拖完不误切换；收起保留入口和草稿、键盘关闭、服务仍前台；边缘位置可访问 | 保持方向/前台应用稳定，观察手势；草稿不用发送 | PLA-AL10 / Android 12 竖屏拖动、右下边界、收起/草稿及服务通过；更多边缘/配置组合待用户后续联测 |
| 横屏/大字体/IME/多指/读屏 | 新 APK、适用手机/IME、读屏和系统设置、测试资格；连接中动效另需安全会话 | 展开并输入→切换横屏/字体/键盘→拖动和收起；多指加入/取消；读屏执行标题点击；连接中拖动收起再展开 | 标题与动作可访问，取消不误点击，读屏可展开/收起；草稿保持，动效不重播 | 切换设置/方向、输入法及读屏，观察实际状态 | 待用户后续联测；固定展开高度超过可用高度时仍可能裁切，本轮不宣称全屏幕适配 |

### 展开窗口拖动与手机相册选择

2026-09-28 后续修复入口：电脑 `windows/src/floating.ts/.css` 的 `.chat-header > div`→`floating.rs::drag_chat_ball`；手机 `MainActivity.kt`→`transfer/ImagePickerContract.kt`→既有 AndroidFileAccess/TransferController。电脑展开后按住顶部“设备聊天”/连接状态区移动；手机聊天＋→图片调用系统照片选择器，旧系统调用图库，文件入口仍调用 OpenDocument。图库应用不止一个时由系统选择应用，不硬编码品牌。选择/取消和启动失败均恢复选择状态；选择期间 Activity 重建保存 pickingFile。

构建使用 `scripts/dev.ps1 windows-build` / `android-build`。输出仍为 `windows/src-tauri/target/release/linkos.exe` 和 `android/app/build/outputs/apk/debug/app-debug.apk`。用户要求“用wifi adb”，最终无线安装命令为 `rtk proxy <SDK>/platform-tools/adb.exe -e install -r android/app/build/outputs/apk/debug/app-debug.apk`，本轮 PLA-AL10 返回 Success；`-e` 仅适用于当前唯一可用的 TCP/IP 目标，多无线目标时使用已核实的 `-s`。不要自动断开其他连接或重启 ADB。覆盖共享产物、安装和设备操作先按项目测试队列申请，取得资格后执行。

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 电脑展开窗拖动 | 新 EXE，其他显示环境按可用性 | 按住顶部标题/连接状态区左右/上下移动；操作收起/隐藏、消息选择、输入；补测小球拖动、跨屏/DPI、边缘展开/收起 | 窗口实际移动，标题不被选中，控件继续可用，窗口保持可访问 | 手动确认拖动并切换可用屏幕 | 待用户后续联测；旧 EXE 已复现，新版自动拖拽未形成有效位移证据 |
| 手机图库选图与取消 | 新 APK、Wi-Fi ADB、可信连接、专用图标测试图、非空草稿、测试资格 | 聊天＋→图片→图库/照片选择器，停留至少 60 秒→选图确认；再次打开后取消；文件入口回归 | 图库期间连接保持，实际发送完成且源/收件哈希一致；取消不新建任务，草稿/连接保持 | 暂时保持手机方向/前台应用不变，选择专用测试图和取消 | 图库/相册列表、一次短时空草稿取消、文件入口通过；后续选图中断连，原因尚未确定；实际收件哈希/非空草稿待用户后续联测 |
| 原生照片选择器与失败恢复 | Android 13+ 或支持系统照片选择器的设备；可控重建/断连条件 | 图片选择中重建 Activity；取消、断连、不可读 Uri、无图库应用 | 使用图片选择界面，异常明确提示，可重试，未绕过认证或新增媒体扫描权限 | 提供适用手机并操作异常条件 | 待用户后续联测 |

证据：`docs/verification/Floating_Gallery_2026-09-28.md`。手机专用测试图 `Pictures/LinkOS_Picker_Test/linkos-photo-picker.png` 来自仓库图标；不将图库截图或私人照片作为发送夹具。UI XML/截图和临时观察脚本留在忽略的 artifacts。

用户已于 2026-09-28 要求“开始测试”。本轮已安装 APK 并完成部分联测，逐项状态见下表和 verification 的本轮联测小节；手机暂不可用时仍仅执行构建/静态检查：

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-compile
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 android-build
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
```

windows-compile 执行 TypeScript/Vite 和 cargo check --tests；android-build 编译 core 测试源码、Debug APK 与 lint，均不执行测试。windows-build 输出正式 EXE，构建前从托盘真正退出此前客户端。后续开始联测时运行 windows-check/android-check，并按下表核对实际设备；不用历史结果代替本轮回归。

使用步骤：

1. 两端可独立开关 Wi-Fi 和蓝牙，电脑可同时监听。蓝牙需先完成系统配对，扫码或选择已配对设备后仍验证绑定公钥。手动连接时可用的无线通道均可建立会话，先完成安全连接的通道用于认证和聊天。
2. 两端聊天页发送文本，点“复制”手动复制消息/验证码；＋可选图片/文件。聊天仅内存保存每设备最近 200 条，进程退出丢弃，没有离线队列；“已送达”仅表示对端收到，30 秒无确认/断连显示未送达。
3. 手机“后台灵动胶囊”默认开启，按系统操作允许附近设备与悬浮权限，Android 13+ 请求通知权限；前台服务实际启动后，离开/关闭主界面仍维持会话。按住胶囊/展开面板标题拖动，轻点展开可输入、发送或打开文件选择器；展开后的四动作是＋、发送、收起、隐藏，复制在软件聊天页使用。连接蓝色外圈动画及具体状态见上节。“收起”回到胶囊，入口、草稿及服务保留；通知“停止连接”保存关闭偏好并停服务清理。强行停止/OEM 杀进程不保证继续收发。
4. 电脑默认显示蓝色可拖动小球（逻辑窗口 96×96），按钮最大直径 64 CSS px，按实际视口宽/高减 24px 适配并居中，给四边和阴影留出空间。点击展开 320×560 的聊天窗口，发送框随窗口宽度收窄，选择接收手机；拖入最多 20 个文件会依次发送到拖入时选定的在线设备，失败/断连停止剩余。×隐藏，小球隐藏至本进程退出；托盘可恢复小球/主窗。关闭主窗保留连接，托盘“退出 LinkOS”真正结束。颜色/视口布局入口 `windows/src/floating.css`，窗口尺寸/屏幕边缘定位入口 `windows/src-tauri/src/floating.rs`，`BALL_WINDOW_SIZE` 同时用于创建和 `ball_layout` 收起；改动后运行 `windows-build`，启动新 EXE 核对启动及展开后收起的小球四边、输入/＋/发送按钮无裁切。
5. 电脑主窗/浮窗的＋上方显示 Desktop/Documents/Downloads 已检索范围内最新修改的 5 文件；最多 20000 项、深度 6，并标明检索边界。下方点“从文件管理器选择”打开 Windows 原生文件选择窗口，使用系统的地址栏、目录导航与搜索选择文件。确定后发往打开选择器时选中的手机；取消保留附件面板和消息草稿，不创建任务。无接收手机或选择期间断连会明确提示，不保留离线发送队列。近期列表只读元数据；用户选定/拖入且通过认证会话检查后才读取发送内容。入口 `windows/src/chat.ts/.css`、`src-tauri/src/main.rs::send_file`（rfd 父窗口及选择/取消）、`local_files.rs::recent`；旧应用内路径/筛选及 browse_files 已移除。构建用 windows-compile/windows-build，真实附件收发按后续联测表执行。
6. 可信设备默认自动接收，电脑可逐设备关闭、手机聊天页可全局关闭，关闭后恢复原接收确认。免逐文件确认不免身份、撤销和 SHA-256 检查；已存空 Windows 权限按用户最新要求解释为自动，旧客户端不认识 files_require_confirmation，新数据请用本轮版本。
7. 手机“互传”与“聊天”中的“收到的文件”列出本应用最近 50 个已保存收件，点击即用合适查看应用打开，临时只读权限，无需文件管理器定位；缺少查看应用会提示。不会自动打开/执行。

| 功能 | 入口/状态所有者 |
| --- | --- |
| 聊天协议与共享向量 | protocol/chat-v1.json；Rust chat.rs、Kotlin core ChatController.kt |
| 通用分派与应用生命周期 | SessionRouter/SessionExtension；LinkApplication.kt/LinkRuntime、PairingViewModel.kt、MainActivity.kt |
| 手机后台/悬浮/沿边拖动/收起/复制 | app/chat/ChatService.kt；app/dynamicisland 的 geometry/overlay/ui/animation；ConnectionIslandDrawable.kt；Manifest connectedDevice 服务及权限 |
| 电脑小球、托盘与手动复制 | src-tauri/src/floating.rs；floating.html、src/floating.ts/.css、src/chat.ts/.css |
| 最近文件/系统文件选择/拖入发送 | src/chat.ts/.css；src-tauri/src/local_files.rs::recent、main.rs::send_file/send_file_path；transfer.rs send_pending 与任务终态 |
| 可信接收及收件打开 | trust.rs；LinkRuntime 偏好、AndroidFileAccess.received、ChatScreen、MainActivity ACTION_VIEW |
| 真正仅蓝牙数据通道 | protocol/bluetooth-session-v1.json；rfcomm.rs/session.rs；PairingClient/BluetoothClient.kt；core BluetoothStreams.kt |
| 更新与验收记录 | .agents/skills/linkos-feature-maintenance/references/chat-bluetooth.md；docs/verification/Chat_Bluetooth_2026-09-28.md |

累计联测状态（已通过子项及待用户后续联测）：

| 功能/场景 | 准备条件 | 步骤或命令 | 通过标准 | 用户配合 | 状态/证据 |
| --- | --- | --- | --- | --- | --- |
| 本轮自动回归 | 当前源码、工具链、可用手机 | windows-check、android-check；设备脚本仅按需要运行 | 自动检查通过，失败修复后复查 | 连接手机并安排联测 | 前端 2/Rust 14（忽略 2）/core 26、证书入口真机 2 项、Sprint 2 WSS 设备桥通过；USB 双向 100 MiB 通过，混合会话另经修复后真机附件验证。对应验证记录中的修复构建，后续并发 UI 改动另行验收 |
| 聊天/验证码/附件 | 两端新构建、安全连接、测试文本/图片/文件 | 双向消息/复制、＋选附件、超长/断连/ACK 失败 | 内容一致、真实送达状态，失败不丢草稿，附件哈希一致 | 手机输入与选择器 | Wi-Fi 双向文本/图片文件哈希通过；收尾新产物沿用绑定重连 TLS 1.3/双向文本送达再次通过。复制粘贴、超长/断连/ACK 失败仍待用户后续联测 |
| 后台胶囊 | 手机悬浮/附近设备/通知权限 | 启用→退主界面→拖动/展开输入复制/选文件→收起/再展开→停止；拒绝/撤回权限、旋转/IME/主题 | 后台实际双向收发，收起保留入口/草稿；停止断连清理、可恢复错误 | 允许必要权限、前后台切换 | 历史退主界面双向消息/后台文件接收通过；同日新 APK 竖屏拖动/收起/草稿通过，新交互下连接与其余矩阵待用户后续联测 |
| 小球/托盘/近期文件 | Windows 新 EXE、在线手机、可发送夹具 | 拖动/点击/隐藏恢复/关主窗；拖 1/多文件；＋近期排序与系统文件选择；真正退出 | 发送至明确目标、逐件完成、失败停止、最新 5 项正确，DPI 不裁切，Exit 释放资源 | 手机接收与核对 | 点击/展开/收起、近期最新 5 项排序及边界标记通过；拖入/托盘/跨屏仍待用户后续联测 |
| 聊天＋系统文件选择 | 新 EXE、在线手机、图片/文件、消息草稿 | 主窗和浮窗＋→从文件管理器选择→确定/取消；选择期间切换接收设备/断连，已有任务、长路径及再次选取 | 原生对话框可见，取消不创建任务/不丢草稿，确定后发往打开时的目标且哈希一致，断连/忙碌明确提示且可重试 | 手机接收核对、选文件/切换设备/断连 | 主窗草稿取消/近期发送、浮窗 Wi-Fi 原生图片发送与主窗蓝牙原生文件/图片发送通过；断连/切换/忙碌/长路径待用户后续联测 |
| 收窄后的悬浮发送框 | 新 EXE、在线手机；不同 DPI/显示器 | 展开小球，输入长中文/英文及多行消息、IME 输入，＋选择附件；在屏幕边缘展开/收起 | 输入框、＋和发送按钮均可见，长内容在框内换行，实际发送成功，窗口不超工作区 | 手机接收核对、选择可用显示缩放环境 | 当前屏幕长中文/英文多行实际送达、布局及图片发送通过；真实 IME/DPI/跨屏仍待用户后续联测 |
| 小球裁切修复 | 新 EXE、可用的不同显示缩放/显示器；未读/拖入状态另需在线手机和文件 | 启动→展开→收起；跨屏拖动、屏幕右侧/底部收起；接收消息显示未读点、拖入文件 | 圆形四边完整、位置适配工作区，未读点/外圈不裁切，点击和拖入可用 | 切换可用显示缩放/屏幕、连接手机并发送消息/核对文件 | 待用户后续联测；本机当前显示环境启动/收起外观已核对 |
| 可信自动接收/文件打开 | 已绑定设备、测试图片/PDF/无查看器类型 | 默认双向免确认、关闭后确认、重启保留；收到列表点开；重名/取消/撤销 | 未知设备拒绝、校验不绕过、直接打开或明确提示、无未完成发布 | 手机点开/权限/解绑 | Wi-Fi/蓝牙默认双向免确认及哈希、图片图库打开、两端重名另存保留原件通过；开关持久化/逐次确认、其他类型和异常路径待用户后续联测 |
| 仅蓝牙 | 系统已配对、支持 Classic RFCOMM、两端新构建 | 关闭两端 Wi-Fi；电脑仅蓝牙→手机选择电脑/首次 QR；双向文本/图片/文件，错误身份、关蓝牙、撤销、停止 | endpoint bt://，无 IP 依赖，真实双向一致，异常清理/无明文降级 | 系统配对、Wi-Fi/蓝牙切换 | 手机 Wi-Fi关闭、无 reverse/TCP监听时双向文本/131073 字节文件、电脑→手机图片及停止清理通过；初次 RFCOMM失败原因未确定；两端 Wi-Fi同时关闭和其余矩阵待用户后续联测 |

证书反射入口的聚焦真机回归：`scripts/dev.ps1 android-test-build` 后安装 `android/app/build/outputs/apk/debug/app-debug.apk` 与 `android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`，执行 SDK adb 的 `shell am instrument -w -e class dev.linkos.app.pairing.PinnedTrustDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`，要求 `OK (2 tests)`。完整固定身份 WSS、错误 pin、Keystore/Room 与撤销回归仍用 `scripts/sprint2-device-test.ps1`，要求 `OK (1 test)`；它使用独立信任和临时 USB reverse，不替代真正无 IP 的蓝牙通道测试。


## 手机灵动岛图片/文件菜单

展开胶囊→＋→正文底部“图片 / 文件”；再点＋收回。图片调用照片选择器（旧系统图库），文件调用OpenDocument。选类型后先收起并复用MainActivity，取消保留悬浮草稿；收起/隐藏清空菜单，方向变化保留菜单/草稿。

入口 `android/app/src/main/java/dev/linkos/app/chat/ChatService.kt`（菜单/草稿）、`MainActivity.kt`（一次消费pickImage/pickFile）、`transfer/ImagePickerContract.kt`。按FIFO在设计worktree执行android-check，显式 `adb -s emulator-5580 install -r android/app/build/outputs/apk/debug/app-debug.apk`；核对＋开关、两选择器、取消/草稿、收起重开与旋转。证据 `docs/verification/Attachment_Options_2026-09-28.md`；物理图库/在线发送按RD-027集中验收。

## 电脑端内容精简

入口：`windows/src/main.ts/pairing.ts/chat.ts/transfer.ts`；样式`style.css/modules.css`。聊天保留输入/附件与“文件与接收设置”；连接页保留已绑定设备、添加手机、折叠连接设置及设备详情；主线已移除附近广播。口号、开发标签与英文编号已删除，必要状态/错误/限制仍显示。

在设计worktree先按FIFO取号，再在windows目录运行 `rtk proxy npm.cmd test`、`rtk proxy npm.cmd run build`；预览用 `rtk proxy node node_modules/vite/bin/vite.js --host 127.0.0.1 --port 1486 --strictPort`。检查两导航/草稿保留/文件与连接设置折叠及520px窄宽，结束关闭预览进程/标签并释放。静态产物在windows/dist；正式EXE仍需scripts/dev.ps1 windows-build，独立构建输出，先确认旧实例/队列占用。本轮没有构建新EXE或替换主线运行程序。

证据 `docs/verification/Desktop_Simplify_2026-09-28.md`；原生界面、共享浮窗、在线功能按RD-032验收。前端/浏览器成功不代表原生或真机通过。

## 测试多实例与两路模拟器（2026-09-29）

入口：windows/src-tauri/src/runtime_config.rs、runtime_status.rs、scripts/test-instance.py；[维护指导](.agents/skills/linkos-feature-maintenance/references/parallel-testing.md)；[验证记录](docs/verification/Parallel_Test_Instances_2026-09-29.md)。该历史工作区已在完整迁移中清理，原 artifacts 保存在迁移证据目录；当前集中验收使用本文开头的 #77 集成产物。

普通无参数启动仍单实例。测试参数 --test-instance lane-a / lane-b：标题/托盘标识实例，状态/身份/信任/收件/WebView在 %LOCALAPPDATA%/LinkOS/TestInstances/<id>；最近文件只读 fixtures，收件不能越出 received。测试实例默认仅 loopback 动态端口，BLE/RFCOMM在后端拒绝。原生文件选择器/拖入/剪贴板仍属共享桌面，必须取得 desktop-ui。UI近期文件说明仍沿用“桌面/文档/下载”，测试返回内容实际仅 fixtures。

A：LinkOS_API36 / emulator-5580，原配置保留。B：LinkOS_API36_B / emulator-5582，API36 AOSP x86_64，数据在 D:/LinkOS-Test-AVDs/LinkOS_API36_B.avd（C盘空间不足，专用B已迁往D盘），4 GiB / 2vCPU。先取号并确认端口及设备归属，再按需启动B：

    rtk proxy powershell -NoProfile -Command 'Start-Process -FilePath "$env:LOCALAPPDATA/Android/Sdk/emulator/emulator.exe" -ArgumentList @("-avd","LinkOS_API36_B","-port","5582","-memory","4096","-cores","2","-gpu","auto","-no-window","-no-boot-anim","-no-snapshot-load","-no-snapshot-save") -WindowStyle Hidden'
    rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 shell getprop sys.boot_completed

以下从被测worktree执行，替换票号和owner；同一候选两槽联调可使用一张 global-exclusive 票。启动器不代取票、不启动AVD，要求指定模拟器已boot_completed=1。直接启动EXE不会创建reverse，完整联调使用启动器：

    rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py request --owner my-test --scope "第一阶段：双实例" --command "两台AVD/真实EXE双向联调"
    rtk proxy python scripts/test-instance.py start --lane a --ticket 42 --owner my-test --exe windows/src-tauri/target/release/linkos.exe
    rtk proxy python scripts/test-instance.py start --lane b --ticket 42 --owner my-test --exe windows/src-tauri/target/release/linkos.exe
    rtk proxy python scripts/test-instance.py status --lane a
    rtk proxy python scripts/test-instance.py stop --lane a --ticket 42 --owner my-test
    rtk proxy python scripts/test-instance.py stop --lane b --ticket 42 --owner my-test

票号42仅为示例，必须使用request实际返回的active票。status仅显示最后一次runtime.json诊断快照，不是存活证明；启动/清理会核对PID创建时间、路径及本次reverse。失败保留lease，先恢复清理，再finish；不能按进程名批量结束。只关闭本轮启动的B（adb -s emulator-5582 emu kill），借用A不关闭；确认资源清理再finish。fixtures和收件证据由所属实例保留，二维码/配对令牌不进入提交。

双模拟器回归：各自安装本worktree APK与测试APK，通过真实EXE界面的二维码，将解码JSON送入各自 files/parallel-qr.json，再运行：

    adb -s <serial> shell am instrument -w -r -e lane <a或b> -e class dev.linkos.app.pairing.ParallelInstanceDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner

测试手机发送phone-a/b与1MiB，EXE界面选择当前已连接手机，发送reply-a/b并发送fixtures/reply-a.bin或reply-b.bin；文件字节为索引mod251加lane偏移（a=1,b=2，取低8位）。报告 files/parallel-report.json 及 OK (1 test) 必须一致。测试使用真实配对，不引入身份豁免。完成后删除设备报告/二维码；关闭测试进程前保存所需脱敏证据。

原桥接脚本现在必须给Serial（旧文档无Serial示例已被此契约替代）：

    rtk proxy powershell -File scripts/sprint2-device-test.ps1 -Serial emulator-5580 -SkipBuild
    rtk proxy powershell -File scripts/sprint3-device-test.ps1 -Serial emulator-5582 -SkipBuild

默认HostPort=0，生成二维码后读取实际端口，设备侧同端口reverse --no-rebind；输出分别在artifacts/sprint2-device/<serial>与sprint3-device/<serial>。内存采样器仍按linkos测试进程名采集，多个桥接host并行时不得把该CSV作为单槽内存证据。

队列切换：status显示schema_version=1时仍全局FIFO；新版兼容v1。所有使用中的checkout先同步新脚本/规则，核对无活动/等待票及外部测试占用，再执行：

    rtk proxy py -3 -B .agents/skills/linkos-test-queue/scripts/reserve.py migrate --confirm-idle

工具创建备份、保留历史，升级到v2；当前共享库尚未执行。旧入口会拒绝v2，不能删库、绕过或猜测占用。迁移后request一次声明全部资源，例如 --resource slot:a --resource desktop-ui；互不相交的两张票可并发，相交资源FIFO。构建声明build-heavy，物理蓝牙声明bluetooth-adapter。不传resource仍全局独占。出现问题先停止新申请，保留现库与备份，全部占用清理后处理，不能在线回退丢失新票。

自动回归（同样先取票）：scripts/check-test-instance.py，.agents/skills/linkos-test-queue/scripts/check_queue.py，scripts/dev.ps1 windows-check，scripts/dev.ps1 android-check。队列自测使用临时仓库，不能用其通过代替共享库已迁移。

## 应用内灵动岛蓝圈

打开LinkOS：顶部黑色胶囊显示等待/正在连接/已连接和蓝色拖尾，点击进入连接页；存在文件任务时显示原传输详情、百分比/取消以及蓝圈。此呈现不依赖后台灵动胶囊或悬浮权限；活跃传输快拖尾、成功闭合淡出、失败/拒绝/取消清除。关闭系统动画时沿用静态短线/短暂实圈。后台四边胶囊仍按原入口操作。

源码：`android/app/src/main/java/dev/linkos/app/ui/TransferComponents.kt`、`ui/IslandSurface.kt`、`chat/ConnectionIslandDrawable.kt`；MainActivity组合真实快照。路径/边界/更新步骤见 `.agents/skills/linkos-feature-maintenance/references/island-overlay.md`，计划 `docs/plans/InApp_Island_Ring.md`。

按FIFO运行android-check与android-test-build后，显式 `adb -s emulator-5580` 安装所属worktree两APK；先 `shell am start -W -n dev.linkos.app/.MainActivity --ez chat true` 确认页面就绪，再运行 `shell am instrument -w -r -e class dev.linkos.app.ui.InAppIslandDeviceTest,dev.linkos.app.ui.ModuleNavigationDeviceTest,dev.linkos.app.dynamicisland.IslandGeometryDeviceTest,dev.linkos.app.chat.IslandBorderDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`。实际前台/点击与渲染仪器范围见测试源码；另核对关闭后台/撤回悬浮权限仍可见、浅深色/横竖屏/键盘、传输详情/取消和终态清理。#34的core36/17项仪器及已预览范围、冷启读树/IME与横屏低高度限制见 `docs/verification/InApp_Island_Ring_2026-09-28.md`；真实在线/文件/OEM在唯一Real_Device_Pending的RD-029集中验收。

多实例与自动连接集成（19dc923）：普通启动恢复已保存通道，测试启动忽略通道自动恢复并仅启用loopback；测试RFCOMM后端拒绝。BLE扫描/广播运行入口已随主线移除。最新产物/验收见多实例验证文档#50，真机待测编号RD-031。

合入状态：2026-09-29 FIFO #52已将上述实现快进合入main候选ce22b57，#53记录文档；不代表main忽略目录下旧EXE已重新构建或替换。#50 历史产物原在 parallel-test-instances 工作区，该目录已清理，原 artifacts 保留在迁移证据目录；历史哈希见#50记录，当前集成验收使用本文开头 #77 的新路径。共享库仍v1，队列迁移步骤及其他checkout同步要求不变。
## 共享剪贴板与验证码（2026-09-29）

实现f882e56及清单0e611d1已通过FIFO #72合入本地main；#74只记录文档。#72 原工作区已清理，原 artifacts 保存在迁移证据目录；当前集成 APK/EXE 使用本文开头 #77 的新路径。历史摘要见 [专项证据](docs/verification/Shared_Clipboard_2026-09-29.md)；合入源码不会自动替换main忽略目录中的旧产物。两端须更新到本版后启用，真实设备按RD-033/034集中验收。

两端更新后，电脑聊天页展开“共享剪贴板设置”，为选中的手机开启；手机“聊天 → 设置”开启“共享剪贴板”。显示就绪后新复制文本自动同步。电脑每次仅选择一台可信手机，换手机会停止旧手机共享。

手机同一设置里开启“短信验证码自动复制”，首次授予短信接收。只在共享就绪时提取新短信中的唯一4–8位数字码，写手机剪贴板并同步到电脑；不开启短信历史或全部通知同步。Android 10+ 后台不能持续读取。手机在其他应用复制后轻点已启用的灵动胶囊：新文本一次同步并立即释放焦点，胶囊保留收起；无新文本或共享关闭时展开原聊天。也可返回 LinkOS 或系统分享 text/plain 到 LinkOS。拖动不触发同步；需后台服务/悬浮权限及双方共享就绪。系统/安装器可能拒绝 RECEIVE_SMS；36.1 敏感权限限制可能屏蔽 OTP。权限拒绝时在系统应用权限中检查，仍不可用可手动分享。

灵动岛单击入口：ChatService.expandOrSyncClipboard、AndroidClipboard.captureFromFocusedWindow、IslandWindowManager.setCompactFocusable、LongEdgeIslandView.onWindowFocus；方案 docs/plans/Island_Clipboard_Tap.md。第一阶段在本设计独立worktree按FIFO运行 android-check/android-test-build，再在 headless emulator-5582 安装两APK并授权 overlay，使用 `node scripts/clipboard-device-test.mjs --ticket N --owner OWNER --lane b --island true --exe D:/tool/LinkOS/.builds/pairing-key/cargo-target/release/linkos.exe --python-libs <Pillow/zxing-cpp目录>`。Windows运行源码未改，可在核对同源与#77摘要后复用EXE；Android必须本设计新构建。实际Windows剪贴板测试会写专用夹具，结束恢复文本；设备截图在external files，原始证据 artifacts/island-clipboard，专项记录 docs/verification/Island_Clipboard_Tap_2026-09-29.md。真实手机按唯一待测清单验收。

本轮#90被测产物的同摘要副本：`.builds/island-clipboard/app-debug.apk`、`app-debug-androidTest.apk`；普通试用安装生产APK前者。新版本真实Huawei/IME/OEM/权限矩阵为Real_Device_Pending的RD-036，尚未安装到物理手机。双方共享就绪后，在其他应用复制并轻点收起胶囊；没有新文本则展开聊天。不要用旧`.builds/pairing-key`中的手机APK测试新入口。

入口：protocol/clipboard-v1.json，Windows src-tauri/src/clipboard.rs/native_clipboard.rs/session.rs/main.rs 与 src/chat.ts/modules.css；Android core ClipboardController.kt、app clipboard/AndroidClipboard.kt/OtpSmsReceiver.kt、LinkApplication/MainActivity、ui/ChatScreen。维护指导 .agents/skills/linkos-feature-maintenance/references/clipboard.md；设计 docs/plans/Shared_Clipboard.md。

先取 FIFO 票，执行 windows-check/android-check/android-test-build/windows-build；资源较紧时 Windows 构建设置 CARGO_BUILD_JOBS=1。本设计 Rust target 独立保存在 D:/tool/LinkOS/.builds/shared-clipboard/target（旧工作区已清理，缓存保留），不覆盖其他任务输出。专用 LinkOS_API36_B 在取得资格后以 -port 5582 -no-window -no-snapshot-load -no-snapshot-save 启动；显式 emulator-5582 安装本 worktree 的 app-debug.apk/app-debug-androidTest.apk。无窗口避免 Qt 宿主剪贴板共享干扰；脚本另做独立性预检。原生组件仪器：

    rtk proxy C:/Users/jacky/AppData/Local/Android/Sdk/platform-tools/adb.exe -s emulator-5582 shell am instrument -w -r -e class dev.linkos.app.clipboard.ClipboardDeviceTest,dev.linkos.app.ui.ModuleNavigationDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner

实际 EXE/AVD 双向与短信：在全局活动票下，AVD已就绪、9237空闲，提供含 Pillow/zxing-cpp 的现有 Python library directory：

    rtk proxy node scripts/clipboard-device-test.mjs --ticket <实际票号> --owner <owner> --lane b --python-libs <Pillow与zxing-cpp目录>

默认原生 EXE 为本 worktree windows/src-tauri/target/release/linkos.exe；启动器显式 --test-instance lane-b，隔离身份/状态/WebView/端口；结果/截图在 artifacts/shared-clipboard，不能提交二维码或产物。脚本清理自身EXE/reverse/临时QR；调用方关闭自己启动的 B，不关闭借用的 A。真机集中测试见唯一 Real_Device_Pending 清单，静态/构建/第一阶段/第二阶段分别报告。

## 共享耳机本机 API

长期补建规则见 `AGENTS.md`“电脑 API 维护规则”。调用客户端与当前用户 DPAPI 清单：`scripts/desktop-api.py`；请求契约集中 `protocol/desktop-api-v1.json`。普通实例默认 state 为 `%LOCALAPPDATA%/dev.linkos.desktop`，测试实例必须显式 `--state-dir` 指向自己的 state，不复制生产信任。

```powershell
rtk proxy python -B scripts/desktop-api.py --path /v1/audio/status
rtk proxy python -B scripts/desktop-api.py --path /v1/audio/devices
rtk proxy python -B scripts/desktop-api.py --method PUT --path /v1/audio/configuration --json '{"playback":"","capture":"枚举返回的精确设备id"}'
rtk proxy python -B scripts/desktop-api.py --method PUT --path /v1/audio/volume --json '{"value":70}'
rtk proxy python -B scripts/desktop-api.py --method POST --path /v1/audio/stop --json '{"id":"状态返回的32位小写十六进制id"}'
```

手机连接耳机时 capture 为电脑音乐实际播放的 render 端；电脑连接耳机时 playback 为耳机 render 端。设备选择只在本进程保存，重启须重新配置；活跃会话先按当前 id 停止再换设备。音量为共享流 0–100，不是系统音量；过期 id 不会停止新会话。不提供 start/API 绕过手机系统确认。Windows 枚举失败/超时返回409，3秒内停止并回收 helper。源码维护入口：`local_api.rs`、`desktop_control.rs`、`audio_bridge.rs`；Tauri 在 `main.rs` 使用同一适配。

按 FIFO 验证 `scripts/tests/desktop-api-client.test.py`、Cargo 全目标（不能仅 `--lib`，本机 API 测试在 main 二进制）、npm test/build、API36 既有真实 TLS/API 联通及隔离发行 EXE。真机听感、OEM 和实体设备异常单独记录 RD-047，构建和合成 PCM 不等于听感。

共享耳机电脑发送静音入口：`windows/src-tauri/src/audio_bridge.rs` / `windows/native-camera/shared_mute.h`。仅共享开始持有租约，API configuration 不改变系统；POST `/v1/audio/stop` 精确停止同时释放租约。第一阶段使用已安装虚拟 render 端运行 `scripts/shared-audio-mute-check.py --helper <本轮隔离helper> --endpoint <精确id> --out <独立JSON>`，检查静音下合成PCM、原静音/音量恢复、冲突、用户取消及父程序异常退出；实际电脑到AirPods听感与停止后外放按RD-047复测。

## 功能隔离修复（2026-10-07）

外设页面与已确认采集不依赖聊天胶囊开启；会话实例所有权入口 `SessionOwners.kt`、LinkRuntime、MainActivity、PeripheralActivity、CaptureService。文件 Engine 在独立 worker 执行存储与回滚；Windows Business 独立 Hub、外设异步启动/清理、网络独立读写及 15 秒写入超时。损坏 clipboard-settings.json / transfer-settings.json 保留原文件，只禁用对应功能，修复或移走原件后显式重设；身份/信任故障仍阻止会话。

维护入口 `.agents/skills/linkos-feature-maintenance/references/feature-isolation.md`；计划 `docs/plans/Feature_Isolation.md`；命令与验收证据 `docs/verification/Feature_Isolation_2026-10-07.md`。按 FIFO 运行 core/Rust/前端、两端构建/lint，然后 API36 `android_peripheral_host` + `PeripheralBridgeDeviceTest` 验证后台关闭的页面跳转、采集后 HOME、实际照片 TLS/哈希及清理。源码/构建/模拟器与物理设备结果分别报告。

### 功能隔离修复验收与产物（2026-10-07）

专项证据：`docs/verification/Feature_Isolation_2026-10-07.md`；源码LF摘要：同目录Feature_Isolation_Source_2026-10-07.json。持久产物与日志：主区历史证据目录 `.builds/old-worktree-release-20261016/feature-isolation-preserved/artifacts/feature-isolation-delivery-20261007`，LinkOS.apk、LinkOS-test.apk、linkos.exe及同目录桥接器/DLL。主区普通EXE未更新。

复测先取号。按官方AVD入口显式emulator-5580启动/安装；清除测试应用数据后再grant CAMERA，桥接目录夹具需MANAGE_EXTERNAL_STORAGE测试app-op allow；权限拒绝由独立PeripheralDeviceTest覆盖。启动隔离Rust `session::tests::android_peripheral_host --ignored --nocapture`（LINKOS_BRIDGE_OUTPUT独立目录、LINKOS_BRIDGE_PORT=0），将其QR私下复制到手机files/peripheral-qr.json，使用实际动态端口reverse；运行PeripheralBridgeDeviceTest。须同时核对JUnit OK1和宿主OK1；写宿主done并等退出，恢复app-op default、移除本轮reverse、停止自己的AVD后释放。无UI按钮时先确认系统ANR/权限弹窗，不能据ADB退出码认定通过。

第二阶段本批条目为Real_Device_Pending.md的RD-044–045，实现f5aaa6f；真实蓝牙/OEM/驱动及OS图片粘贴按该清单集中验收。代码已保存于codex/feature-isolation，主区普通客户端运行时不执行main合入。

拍照只使用私有临时JPEG发送电脑，禁止写手机相册。传输完成提示停留2.5秒后1.2秒淡出：CaptureService.kt、ui/TransferComponents.kt、windows/src/transfer.ts及transfer.css。验收入口PeripheralBridgeDeviceTest和windows/tests/transfer-preview.html；证据docs/verification/Photo_Transfer_Fade_2026-10-01.md。


2026-10-16：wifi-physical-address旧工作区已管理归档；旧dist/gen按原相对路径位于.builds/old-worktree-release-20261016/wifi-physical-address-preserved，receipt.json保存12份SHA；外部.builds/wifi-physical-address诊断/构建保持。复跑使用最新main与当次授权，历史worktree路径不再可用；清理事实集中docs/verification/Old_Worktree_Release_2026-10-16.md的wifi节，无新功能测试/部署。

## peripheral-session-fixes历史证据位置（2026-10-16）

旧checkout已由所属聊天管理归档；原artifacts/peripheral-session-fixes/及Android报告/outputs、Windows dist/gen保持相对路径迁移至D:/tool/LinkOS/.builds/old-worktree-release-20261016/peripheral-session-fixes-preserved。外部Rust探针保留在同根external-cargo-target，原独占target已移除；复跑须使用当前main及实际工作区，不依赖已归档checkout。102文件逐项SHA及附件/磁盘/Git核对见[释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md#peripheral-session-fixes所属聊天归档完成379)，日常产物与RD状态未改。


## island-slim历史证据与归档位置（2026-10-16）

旧island-slim工作区已管理归档。旧APK/截图/日志/Android报告可从 `D:/tool/LinkOS/.builds/old-worktree-release-20261016/island-slim-preserved` 按原相对路径读取，例如 `artifacts/island-slim-20261007/LinkOS.apk`；这是历史产物，SHA保持。当前集成验证产物继续使用 `.builds/integrate-island-slim-20261016`。80文件清单、管理归档/磁盘/Git核对及临时登记异常集中在 [释放记录](docs/verification/Old_Worktree_Release_2026-10-16.md) 与同父目录 `island-slim-receipt.json`；本轮无功能或真机验收变化。

2026-10-16所属聊天已管理归档feature-isolation旧worktree，磁盘/Git登记移除；历史产物与SHA迁移位置见 [旧worktree释放补充](docs/verification/Old_Worktree_Release_2026-10-16.md#所属聊天已归档feature-isolation2026-10-16)。main已包含b3c2770；既有整合证据和真机待测状态保持，本次没有业务/功能验收或部署变更。


2026-10-16 Wi-Fi历史外部构建路径更新：.builds/wifi-physical-address已清理，必要诊断EXE与原probe源码/锁/编译元信息位于.builds/old-worktree-release-20261016/wifi-physical-address-preserved/external-build，保留原相对路径；清单cache-cleanup-receipt.json。旧源码path导入仅作历史来源，复跑须按对应提交准备源码，不能直接使用已删除worktree路径。详见docs/verification/Old_Worktree_Release_2026-10-16.md的Wi-Fi缓存续清节。

## 集中验收操作API（第一阶段#395通过，真机待继续）

scripts/desktop-api.py新增files/peripherals/screen/clipboard相关path，准确method/body及边界以protocol/desktop-api-v1.json为准；API不能代替手机采集或特殊权限确认。文件发送test-instance限定自身fixtures；reveal只接受已完成收件device/id，不接受任意打开路径。

## 拍照预览CPU复验（开发中）

API36先YuvPlanesDeviceTest及实际Camera2/TLS外设仪器；修复前基线#400为实体LinkOS-camera约99-103%单核。真机另取号，经用户打开photo-only预览，先核对当前App PID再top-H四次，记录前台/后台及UI反馈，按准确request id停止；不保存相机画面。保持原JPEG输出/图库无新增及临时文件清理。

## 电脑端摄像头翻转（2026-10-18）

活动摄像头任务旁点 翻转切换前后镜头；手机首次采集确认仍保留。UI/peripheral_request与本机POST /v1/peripherals/request共用Hub；body为device、op=camera_flip、entry=当前streaming camera的32位ID、offset=0、audio=null。scripts/desktop-api.py --method POST --path /v1/peripherals/request --json <上述JSON>，再GET /v1/peripherals查询返回控制ID的completed/failed；原camera请求保留。切换中禁用翻转，停止可用。旧手机安全拒绝，更新双端后可用。

维护入口：CaptureService/PhonePeripherals/PeripheralController、Windows peripherals.ts/peripherals.rs/desktop_operations.rs与protocol/peripheral-v1.json、desktop-api-v1.json；详细边界见外设skill的电脑端翻转节。按FIFO运行windows-check、android-check、android-test-build；Vite测试页tests/camera-flip-preview.html由camera-flip.check.cjs检查360/760px、请求与忙碌状态。API36仪器CameraFlipBridgeDeviceTest搭配Rust ignored android_camera_flip_host，LINKOS_BRIDGE_OUTPUT为隔离目录、LINKOS_BRIDGE_PORT=0；读取qr.json后写入指定AVD私有files/camera-flip-qr.json，匹配native helper放测试EXE旁，使用QR实际10.0.2.2动态端口，不需ADB reverse。测试停止/断连后清理自己host/helper/AVD。证据集中docs/verification/Camera_Flip_2026-10-18.md；实体前后画面/方向、会议软件与麦克风并用留唯一真机清单。

原拍照追加回归仍用android_peripheral_host+PeripheralBridgeDeviceTest：该旧宿主证书仅127.0.0.1 SAN，必须保持原QR，按其动态端口创建并清理本票adb reverse；不能直接改成10.0.2.2。新的android_camera_flip_host使用isolated，证书含10.0.2.2，可直接访问。两者都在明确API36序列号与活动FIFO下运行；#532补测通过，失败记录及边界见Camera_Flip_2026-10-18。

AVD数据边界：不得将同一个官方LinkOS_API36配自定义-datadir/-data与-wipe-data当作安全隔离；#541实际清除了原userdata，错误保全备注已在#547更正。用户确认只有测试数据后#547在默认路径重建，API36/0.2.2 code5启动通过；旧数据未恢复。需要新数据的测试使用独立AVD定义，重置官方数据需相应授权。所有ADB指定序列号，不碰真实手机或借用运行实例。

摄像头翻转#553已合入main 81ccd68，#550合并后Windows回归/宽窄组件及#541实际Camera2范围通过，实体待RD-064。独占产物与worktree已清理/归档，原日志和安装包不再可用；按源码重建匹配双端后验收，摘要/环境更正/清理范围集中docs/verification/Camera_Flip_2026-10-18.md。

### 2026-10-21 通知预览闪动维护

windows/src/floating.ts更新预览直接替换内容，同mode不重复ball_layout；scripts/check-notification-center.mjs连续3次revision应零额外native布局调用。先FIFO，在独立Vite夹具运行该脚本（现有Playwright、Edge）；#729前端27/Edge9/tsc与Vite通过，原生桌面/手机集中RD-065。详情见docs/verification/Phone_Notification_Center_2026-10-19.md；本轮无日常安装。


2026-10-22 聊天栏已压至44px、默认一行；实现4d3a8cf，#832必要构建及Edge浅深/宽窄四组通过，未跑大量回归。主窗/浮窗共用；多行滚动、发送/草稿边界保持。合入/电脑安装与清理集中docs/verification/Chat_Flatter_2026-10-22.md；实体/DPI仍RD-067。

## Windows 防火墙状态与授权

连接设置→局域网防火墙：重新检查/授权放行。用户确认及UAC后仅当前EXE的TCP53317、UDP53318入站，本地子网、专用/公用配置；不会因系统蓝牙配对自动放行。状态含策略/可能阻止和关闭提示，不代表真实网络可达。GET /v1/firewall、POST /v1/firewall/allow（严格{}，原生确认仍由用户处理）；测试实例拒绝写入。源码、生命周期与复跑范围见[维护指导](.agents/skills/linkos-feature-maintenance/references/firewall.md)。第一阶段#964 Windows隔离/自动及界面通过（后端有效子范围#963复用），实际UAC写入与手机联通待集中；准确版本/失败更正见docs/verification/Firewall_Consent_2026-10-23.md，不替换日常。

手机设备首页、设备管理和电脑设备连接状态旁可选择 Wi-Fi 或蓝牙。电脑可用 `scripts/desktop-api.py` 调用 `PUT /v1/connection/transport`，提交 `{"transport":"wifi"}` 或 `{"transport":"bluetooth"}`，通过 `GET /v1/status` 查看生效通道。验证目标期间，现有通道仍可聊天。目标认证就绪后，设备保持在线并切换发送通道。目标不可达时沿用仍可用的原会话。设备离线后按原手动重连流程恢复。源码、复验入口和射频边界见[双通道指导](.agents/skills/linkos-feature-maintenance/references/transports.md)。

切换回归：按FIFO执行 Android :core:test、ConnectionSwitchDeviceTest（仅UI夹具）；Windows cargo test --release --config profile.release.package.linkos.opt-level=0 transport_selection，以及 LINKOS_PLAYWRIGHT_PATH 指向现有playwright后 node scripts/check-connection-switch.mjs <repo> <独占输出>。最终#980前端/Edge与#978 API2/API36 UI1、#977 core149和双端构建有效子范围通过；RD-094真实双端待集中，准确边界见专项记录。

2026-10-23最新本地构建入口/文件/摘要：docs/verification/Latest_Local_Build_2026-10-23.md；原build-release.ps1流程不变，交付根D:/tool/LinkOS/.builds/latest-local-5cff17a/delivery。同版本本地包勿覆盖官网正式0.2.17；本轮只构建未安装。

0.2.18/code21已发布服务器；复跑仍沿用build-release.ps1→package-release.py --base-candidate <准确旧正式包>→原publisher与原页面SHA守卫公告追加，不能覆盖正式版本。本轮#986/#987/#988/#989及四公网SHA/清单/公告/清理集中Release_0.2.18_2026-10-23.md。

2026-10-28 手动选路修订（第一阶段通过，真机待集中）：选路保留另一条已启用通道；认证会话协商受限切换提示，实际状态仍看 /v1/status；手机显式关闭的通道不受远端开启。协议与回归入口见 .agents/skills/linkos-feature-maintenance/references/transports.md。
悬浮面板紧凑顶栏（2026-10-28）：`floating.html`三标签、`center-drag`空白拖动区、`collapse-center`同行；`floating.css`仅负责紧凑尺寸与窄窗间距。业务事件仍在floating.ts。实现18e8190，#1315/#1316第一阶段通过，正常53px/大字59px；#1318确认同步仅文档且全部运行输入不变，#1319固定e71e24b已合main。既有四通知检查配方和当前阶段见[通知指导](.agents/skills/linkos-feature-maintenance/references/notifications.md#2026-10-28-悬浮面板紧凑顶栏)与[记录](docs/verification/Floating_Header_2026-10-28.md)。无日常安装/发布；原生DPI集中RD-065。

0.2.31发布沿用package-delta.md原签名/精确0.2.30双端差分、原publisher和同版双平台公告。候选/实际状态与清理集中Release_0.2.31_2026-10-28；不以发布当日常安装通过。
2026-10-31 “使用我的电脑”：更新双端后在APK设备页进入，可信Wi-Fi连接电脑，选手机/传统模式并“开始使用”；右侧为实际窗口，轻点/双击/长按、单指滚动、双指1–4倍缩放、键盘文字/固定键。停止立即清图，等待电脑恢复回执后可重新开始；失焦/退出/断连不自动续控。电脑首页/托盘或认证API `GET /v1/reverse-desktop` / `POST /v1/reverse-desktop/stop {id}` 可查停，API不提供发起。首版主屏可见JPEG，第三方字体/布局不能普遍重排，固定窗口可用传统模式。第一阶段#1345通过，实体待集中；[复验命令、摘要及限制](docs/verification/Reverse_Desktop_2026-10-31.md)、[模块维护](.agents/skills/linkos-feature-maintenance/references/reverse-desktop.md)。旧测试包/原始证据已按规则删除，须从源码隔离重建；本轮未发布或更新日常安装。
2026-11-06通知回复：更新双端后，原通知有单个自由文本RemoteInput（含Wearable扩展）时显示原回复；无快捷回复但有原Activity入口且可信宽带/投屏能力就绪时，可点击“打开并投屏”，手机沿原页面/系统确认后打开原通知，已有投屏复用。普通无动作“仅查看”，不提供通用自动发送。入口/边界及维护见[通知指导](.agents/skills/linkos-feature-maintenance/references/notifications.md#2026-11-06-回复入口与原通知投屏接续)，准确阶段和复验集中[记录](docs/verification/Notification_Reply_Completion_2026-11-06.md)，实体RD-116。原`/v1/notifications`及`/v1/notifications/action`即可查询/调用新原button，未新增任意Intent/路径API。FIFO下构建双APK及notificationFixture，再运行`scripts/notification-device-test.py --ticket N --owner OWNER --serial emulator-5580 --out <独立目录>`；脚本只接受专用qemu AVD，保全原单APK/监听、允许debug版本降级后恢复，不用于真手机。独立CARGO_TARGET_DIR，结束确认整个宿主树和自有AVD停止；原生11项及浏览器四组配方详见指导。

共享剪贴板在手机无保存选择时默认开启，电脑首次认证连接选定一个可信设备。电脑聊天框 Ctrl+V 可暂存一张最多 16 MiB 的 PNG 截图，点发送传给当前设备；文字草稿保留。

0.2.37 恢复入口为 docs/verification/Release_0.2.37_2026-12-01.md。公告回归读取当前版本对应的公告正文；提取 NSIS 后的隔离 API 烟测需保持票号对应 AVD 在线。

## Android 系统分享直发

两台 Android 先在「添加设备」完成可信绑定。在相册、文件管理器或浏览器选「分享 → LinkOS 发送到设备」，选择接收手机、平板或电脑，核对内容并点「发送」。未连接的已绑定设备可在列表内点选重连。文本到聊天，普通文件到收件；发送端每批最多 20 个文件。

第一阶段在独立 worktree 持测试票运行 Gradle `:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`。在专用 Wi-Fi AVD 安装两个 debug APK，按 AndroidPeerDeviceTest 原回归准备有效的一秒 MP4 到应用 files/album-test.mp4；结束清理本轮夹具。运行 `adb -s emulator-5580 shell am instrument -w -e class dev.linkos.app.relay.DirectShareDeviceTest,dev.linkos.app.relay.DirectSharePeerDeviceTest,dev.linkos.app.pairing.AndroidPeerDeviceTest dev.linkos.app.test/androidx.test.runner.AndroidJUnitRunner`。直发联测需 AVD 当前会话空闲；测试以独立 Keystore 和 Room 对端连接实际应用，点击生产发送按钮并逐字节比较双向收件。Android 到电脑联调运行 `rtk proxy py -3 -B scripts/direct-share-device-test.py --ticket <活动全局票> --owner <owner> --out <任务输出> --serial emulator-5580`，使用同源 Android 双 APK、独立 Rust target 和原本机聊天 API。

0.2.38/code41 包含设备直发和蓝牙扫码修复。构建沿原双平台签名流程和精确 0.2.37 差分；公告源文件遵守仓库 LF 换行规范。验收与发布状态见 [0.2.38 记录](docs/verification/Release_0.2.38_2026-12-01.md)。

## Wi-Fi 测速与中断重传

电脑文件记录 → 接收设置 → 局域网测速，或手机设备管理 → 已连电脑 → 局域网测速。两端均需更新；结果以手机方向标注，16 MiB 测试文件经普通传输引擎校验并在临时目录回收。手机的完整结果显示在测速按钮下方，完成时停留在当前页。桌面 API 以 POST /v1/files/speed 发起，GET /v1/status 的设备 speed_detail 提供结果。文件失败后原发送端的失败记录可重传。至少一端单独启用“大文件断点续传”后重连 Wi-Fi；64 MiB 起生效。Windows API 使用 PUT /v1/files/resume 和 POST /v1/files/action 的 retry。原文件无法读取时需要重新选择。

安卓互配时一端生成 Wi-Fi 绑定二维码和五位码，另一端选择输入配对码。功能和复测入口见文件维护及 Android 互连指导。

模拟器复验用 API36 和 Windows 隔离测试宿主。运行 Rust 忽略用例 session::tests::android_lan_speed_resume_host，LINKOS_BRIDGE_OUTPUT 指向本轮专用目录，将生成的 bridge.json 复制到模拟器应用私有 files/lan-transfer-bridge.json。运行 LanTransferDeviceTest#speedAndInterruptedUpload；结束后在宿主目录创建 stop 并检查宿主退出码。AndroidPeerDeviceTest 的双身份用例需预置合法短视频 files/album-test.mp4。

混合链路中继开发中。纯协议回归在取号后运行 Android `:core:test` 和 Windows `cargo test --manifest-path windows/src-tauri/Cargo.toml --bin linkos`。互操作向量见 `protocol/mesh-crypto-v1.json`，当前范围见[软总线指导](.agents/skills/linkos-feature-maintenance/references/softbus-core.md#混合链路中继)。

会话消息中继的 #1472 在同一 Android 核心和 Windows 单元测试入口验证。范围见[聊天维护指导](.agents/skills/linkos-feature-maintenance/references/chat-bluetooth.md#多设备共享会话消息)。

中继链路回归使用 Android MeshRelayDeviceTest、PeerPairingUiDeviceTest、AndroidPeerBluetoothDeviceTest，以及 Windows session::tests::real_tls_pair_replay_resume_revoke_and_shutdown。API36 使用 emulator-5580，真实双无线仍须两阶段取号验证。

混合中继供已绑定设备在直连不可达时自动使用。剪贴板和通知仍按原功能开关。聊天页打开「共享会话」，在线组网设备自动参与，新消息显示回执数。Windows 用已认证本机 API 查询和发送共享消息。复验入口为 MeshBusinessDeviceTest、Windows real_tls_pair_replay_resume_revoke_and_shutdown 和现有配对回归。先领测试票。

0.2.39/code42 使用原签名工具和公开 0.2.38 载荷重建双端差分。候选与验收命令对应的证据见 [0.2.39 记录](docs/verification/Release_0.2.39_2026-12-01.md)。

设备首页的“管理全部设备”进入设备管理，添加设备支持扫码、数字码及显示二维码。连接列表区分当前业务设备和认证组网邻居。64 MiB 起的普通大文件可按下一次传输设置启用续传，两端更新后适用于 Wi-Fi 和蓝牙。安卓复验跑 AndroidMultiDeviceTest、AndroidPeerBluetoothDeviceTest、ConnectionSwitchDeviceTest、ChatConnectionLayoutDeviceTest，Windows 复验跑 cargo test --bin linkos。 [验证记录](docs/verification/Android_Multi_Device_2026-12-01.md)

重建 0.2.40 双端差分时，使用官网 0.2.39/code42 原始完整包。验签、覆盖安装和隔离实例验证见 [发布记录](docs/verification/Release_0.2.40_2026-12-01.md)。

更新组网内各端后，直接绑定的邻居可为间接设备中继共享聊天、附件和普通剪贴板；各端共享剪贴板按本机设置。点击聊天顶部的设备名可切换私聊。操作与测试入口见软总线、组聊天与剪贴板维护指导。

设备首页可点按共享耳机、摄像头、麦克风、共享文件夹，长按选择耳机连接位置或麦克风输入设备。实际开启状态由系统与业务状态驱动。使用我的电脑按传统模式打开。维护见手机外设指导。

2026-12-01 传统桌面横屏工具栏与收起/展开回归按[反向链路维护指导](.agents/skills/linkos-feature-maintenance/references/reverse-desktop.md)执行。四个新增固定操作须双端更新，画面、键盘、Esc 与停止兼容旧电脑。

设备首页点摄像头或麦克风，首次使用在首页授权，再看卡片变蓝和电脑端接收。相机卡片点按启停，麦克风长按选择输入。耳机连在电脑时，在手机确认 Android 的录制或投放提示后即可共享允许捕获的播放音频。安卓定向复验在专用 API36 给 CAMERA / RECORD_AUDIO 权限后跑 QuickCaptureDeviceTest。

组网耳机在耳机所在手机开启，其他设备各自开启共享，手机作为来源还需当次系统同意。长按首页“共享耳机”可查看参与设备并设置各来源增益；耳机所在手机显示实际系统耳机总音量。停止其中一路后其余来源继续。API36 的 AndroidMultiDeviceTest 通过四个独立身份验证中继、多源及退出；实体断耳机、双平台静音、听感按真机清单验收。
首页扫码点开直接配对；传输横幅左右滑动仅关闭当前提示，新传输仍展示。外设状态条跟随实际采集，进出均以高度和透明度过渡。

本轮设备列表与耳机弹窗的仪器截图保存在调试应用的私有 filesDir。持测试票从已选模拟器读取本轮截图，例如在 PowerShell 7.4+ 执行 `adb -s emulator-5580 exec-out run-as dev.linkos.app cat files/connection-device-management.png > connection-device-management.png`。其他用例替换为其实际生成的文件名；将宿主输出放入本票缓存，核对后清理。

在手机长按“共享文件夹”选择共享范围。指定模式可添加或移除目录后保存，关闭状态下设置范围后，单击卡片即可按保存的范围开启；再次点按暂停。选择器取消和断线不会将选择授权给其他电脑。相关 API36 仪器为 FolderQuickModeDeviceTest。

设备首页顶部为本机真实名称与连接开关，目标文件接收端另列。关闭本机连接后测试真实端口停止接受连接，再开启时检查监听恢复。管理页从我的设备起，连接帮助位于传输区后；图标沿用已识别设备类型。API36 的 ConnectionSwitchDeviceTest 及 core PairingControllerTest 覆盖入口、停用及恢复。

安卓首页单击「使用我的电脑」或「屏幕投屏」开始或停止。已连接支持投屏的电脑时，「屏幕投屏」单击直接打开 Android 系统确认。长按可调整默认开启的「允许电脑控制」「共享声音」，或进入「控制权限」。设置及核对命令见[投屏维护](.agents/skills/linkos-feature-maintenance/references/screen-mirroring.md)。

「使用我的电脑 → 键盘」可在紧凑键盘点「中文」使用离线拼音。提交后仍可继续输入，草稿为空时「退格」删除电脑当前输入框的字符。验证见[横屏输入](.agents/skills/linkos-feature-maintenance/references/reverse-desktop.md#横屏输入)。前往「设置 → 可选组件 → 游戏」管理游戏组件。

聊天点顶部设备条展开选择；点「＋ → 拍照」，点快门拍照、按住录像，松开预览后可重拍或发送。蓝牙与改名回归 AndroidPeerBluetoothDeviceTest、速度与详情 ConnectionSwitchDeviceTest、拍摄 ChatCameraDeviceTest；射频另行实测。

安卓聊天点击顶部设备条展开紧贴排列的设备列表。共享会话单独从页签进入。验证中继时，先让两台已绑定终端经第三台建立已认证链路，查看「已连接 · 中继」，再恢复直连或断开中继，分别核对通道名称和离线状态。
