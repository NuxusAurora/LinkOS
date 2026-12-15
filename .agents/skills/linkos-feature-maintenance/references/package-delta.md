0.2.36/code39 已发布至现有官网。#1425 原签名及精确 0.2.35 双端差分复验，#1426 导出及通过封存前缀完成私有暂存，#1428 原发布器、公告和四公网载荷完整 SHA-256 均通过。实体仍按 RD-118 与原更新清单验收。见 docs/verification/Release_0.2.36_2026-11-28.md。

2026-11-21 旧域名 Android 迁移桥接已发布。0.2.33 的 `AppUpdates` 与 `AppUpdateOffer` 只接收 `nuxusaurora.cn` 的规范 APK 地址并禁用重定向。旧站保留直出的 Android 清单和 0.2.34/code37 原签名完整 APK，旧客户端在差分不可用时下载完整包。0.2.34 自带 `space.nuxusaurora.com` 更新地址。维护时核对两端清单、旧站 APK 完整哈希及同签覆装，未来版本在新站发布。#1419 的准确证据见 [迁移记录](../../../../docs/verification/Legacy_Android_Update_Bridge_2026-11-21.md)。

0.2.35/code38 已发布至现有官网。#1415 校验原签名及精确 0.2.34 双端差分，#1417 原主包/公告发布和四载荷全量公网 SHA-256 通过。私有暂存续传与服务器重建使用同一已测差分，实体更新仍按 RD-059/060/066。准确证据与清理见 docs/verification/Release_0.2.35_2026-11-19.md。

0.2.31/code34已发布：实现fc2a362，#1304第一阶段/#1305导出/#1309原publisher及匹配双平台公告各一次成功；本机五JSON一致，服务器正式HTTPS路由四完整载荷SHA与候选一致。本机外部大文件读取超时，准确限制及清理集中Release_0.2.31_2026-10-28；日常未代装，RD-112和原更新矩阵待集中。源码分支等待main其他任务workbook清洁后取号合入，不推送Git。

0.2.30/code33已发布：b2e6ead，#1281组合第一阶段、#1283固定导出、#1284固定3f5463e合main及#1285原publisher/同版双平台公告/五JSON/四公网完整SHA通过。原八版本字段、六字段Android及精确0.2.29差分保持；实际NSIS内EXE须单独核验NSS打包标记。失败更正/准确摘要/清理集中Release_0.2.30_2026-10-28，RD-111及原更新清单待集中，无日常安装/Git推送。 原始包/资料及本轮构建缓存已清，后续从正式不可变URL恢复基线；旧softbus归档、当前primary源码保留。

# 双端完整包与差分更新

2026-12-12，0.2.46/code49 由 #1632 发布至 Space 与上海镜像。#1630 验证原签名、精确 0.2.45 双端差分和模拟器覆盖升级。公告及下载卡片应核对统一门户 current/space，不能仅检查旧站发布器收据。下载使用 Space 完整链接，操作见 RUNBOOK 与 [0.2.46 发布记录](../../../../docs/verification/Release_0.2.46_2026-12-12.md#正式发布)。

2026-12-08 腾讯云上海上线 0.2.43/code46 的独立更新镜像。只在上海使用 [Nginx 镜像片段](../../../../scripts/server/linkos-tencent-mirror.conf)，复用已签名版本目录。镜像清单仅改载荷域名，现有客户端与旧站迁移清单沿用各自入口。发布顺序及核验见 [RUNBOOK](../../../../RUNBOOK.md)，实测见 [上海镜像记录](../../../../docs/verification/Release_0.2.43_2026-12-08.md#腾讯云上海镜像)。

2026-11-06 新站迁移发布准备0.2.34/code37：主程序固定更新源为 `https://space.nuxusaurora.com/updates/linkos/`，六字段Android、原签名/包名和差分格式不变。可选组件保留旧canonical manifest URL与签名记录，下载适配仅把原固定LinkOS根替换为新站镜像；不修改已签名清单。新版发布器使用ubuntu-server、`/home/jacky/linkos-release-*`、原`aurora-release.lock`，nginx片段在`/etc/aurora-space/nginx/`，只检查/重载`aurora-space-nginx`，本地回执探测18787带固定Host，新站公网另核验。不要运行旧服务器的nginx路径或更改SSO/Aurora控制域名。准确阶段集中Release_0.2.34_2026-11-06，尚未发布时不当通过。

0.2.33/code36反向链路已于2026-11-01发布：实现ae8af4a，#1348原签名/精确0.2.32双端差分/API36更新4项和包内EXE、限定解耦通过；#1349固定导出/#1350固定ca15159合main，#1351主包及同版双平台公告各一次published，#1353五公网JSON/四载荷全量分段SHA/官网与新旧公告通过。原八版本字段/唯一公告/Android六字段保持。准确失败更正与清理集中 `docs/verification/Release_0.2.33_2026-10-31.md`；未代装日常，实体仍RD-114和原更新矩阵待集中，无Git推送。

0.2.32/code35已正式发布：保留codex/release-031历史与原公告，并加入胶囊回退/紧凑顶栏。实现8b6125a，#1328第一阶段/限定解耦、#1329固定导出、#1330固定374a564合main、#1331原主包/同版双平台公告各一次发布及五公网JSON/四载荷全部字节SHA通过；Windows完整包用经过Content-Range校验的全量分段读取。原八版本字段、六字段Android、签名与原publisher保持。准确失败/范围/清理集中Release_0.2.32_2026-10-30，实体RD-113/112和更新原矩阵继续待测，无日常安装/Git推送。

0.2.29/code32已发布：3c5347e，含游戏页手动更新/单人玩法独立1.3。原八个版本文件须同时维护，特别是build.rs嵌入APK的code门槛与phone_update::VERSION_CODE；漏改门槛曾使#1224构建正确拒绝，#1225修正后原签名/精确0.2.28差分/API36与包内EXE通过。#1226导出/#1227固定94c4b8b合入/#1228原主发布器、对应主公告及双平台游戏公告各一次，六公网完整SHA/实际组件1.2→1.3更新通过。手柄1.3保持，主APK不捆绑可选游戏；准确更正/摘要/原始资料清理与实体限制集中Game_Update_Solo_2026-10-26，RD108与原清单待集中。

0.2.26/code29已发布：640f0f0修复手柄下载冷启动TLS，#1155必要签名/精确0.2.25差分/正式EXE真实HTTPS及API36通过，#1156导出/#1157合入/#1158原publisher和同版双平台公告、五主JSON/六公网SHA通过。两端可选组件1.0.0保持独立不重发；原八字段/六字段Android清单与签名/确认流程保持。原始资料已清理，准确失败修正、源码/载荷摘要与限制集中Release_0.2.26_2026-10-26；无日常安装或Git推送，实体仍唯一清单。

0.2.23/code26已发布：036fc38/#1122必要构建、原签名、精确0.2.22差分和API36四项/包内设置通过，#1123导出/#1124合入及一次原publisher/五公网JSON/四完整SHA/对应双平台公告通过。任务包/原始证据/缓存与服务器暂存备份已清，准确状态集中docs/verification/Release_0.2.23_2026-10-25.md。版本仅原八处字段与唯一公告，原发布器/签名/Android六字段保持。

0.2.22/code25已发布49205e7：仅原八处版本入口/唯一公告，#1112同签完整包/精确0.2.21双端差分/API36更新和包内EXE、#1113导出/#1114合入、一次原publisher/五公网JSON/四完整SHA/对应双平台公告通过。原签名、Android六字段、发布器和更新确认保持；任务缓存/原始资料与服务器暂存备份已清，后续从不可变正式路径恢复。准确SHA/边界集中docs/verification/Release_0.2.22_2026-10-24.md，实体RD-059/060/066/090/100待集中，未代装日常/发布GitHub/推送源码。

0.2.20/code23已发布：13ed8c4/#1038第一阶段、#1044导出、#1046固定328f348合入及#1047一次发布/四公网完整SHA/同版本双平台公告通过；日常Windows实际EXE/API0.2.20、原身份/一绑定/87收件保持，手机用户确认0.2.20。临时包/原始资料/缓存已清，实体任务接力RD-096及异常更新仍唯一清单；准确结果/限制集中docs/verification/Release_0.2.20_2026-10-24.md。

0.2.19/code22已发布，实现415c167；#1024签名完整包/精确0.2.18差分/API36四项及#1025导出通过，#1027唯一发布与四公网完整SHA通过。版本说明只读路由7ec2c97经#1028回归/语法检查、#1030合入及#1031实际Nginx/公网精确读取通过；原票额外端点结果更正与清理集中 `docs/verification/Release_0.2.19_2026-10-24.md`。实体沿用RD-059/060/066/090/094/095，原签名、六字段Android清单与安装边界保持。

## 应用内公告与本次更新说明（2026-10-24）

- 唯一源为 `docs/releases/<version>.md`。Windows `release-notes-source.ts` 以 Vite raw glob 随 EXE 内联，`release-notes.mjs` 只用 textContent 展示；Android `syncReleaseNotes` 经 preBuild 显式依赖复制至生成 assets/releases，`ReleaseNotes.kt` 在 IO 线程只读并展示。更新页独立“更新公告”，按数字版本倒序、默认展开最新，其余折叠；兼容首次发布标题后缀和无平台标题旧公告。不要加入第二份公告文案或远程 HTML。
- `package-release.py::announcement` 要求当前版本公告存在、标题版本相符、UTF-8≤8192字节，写入原 Tauri `notes`；发布器原样保留每个 Windows 版本的 latest.json。**Android latest.json 仍为原六字段**，旧版解析会拒绝多余字段，不能直接增加 notes。下次发布先写对应版本公告，再构建两端，检查同一源的包内资源、公开公告与目标版本清单。
- Nginx `scripts/server/linkos-updates.conf` 必须单独允许数字三段版本的 `/updates/linkos/windows/<version>/latest.json`，别名固定到该版本latest.json，JSON/nosniff/immutable；只有磁盘文件存在不代表HTTP可读。0.2.19补充核验发现旧白名单仅允许完整包/差分而使此说明URI404，已补限域规则与publication回归。发布须额外从公网读取该不可变说明清单，和notes/目标版本匹配后才算通过；不扩大为任意文件或改Android六字段。
- Windows `desktop_update.rs` 独占候选版本及 notes，只读快照/API `/v1/update` 同步暴露，下载/合成/校验/安装继续保留，确认无新版时成对清空。Android `AppUpdateNotes` 仅解析目标版本的 Windows 不可变清单 notes，版本必须相等、JSON≤16384字节、正文≤8192字节；AppUpdates 固定HTTPS/无重定向/五秒可选读取，缺失/非法/失败不影响原 offer。元数据注入与 notesSource 供边界测试；自动关闭后不能发布迟到说明。
- 两端新版提示和下载页显示“本次更新 · 目标版本”，纯文本；进度/操作优先，长公告可滚动，空说明用短状态。UpdatePrompts 仍只查看，电脑安装和手机下载/安装仍需用户点击，签名、信任、系统确认与业务忙检查不变。公告是说明元数据，不能作为安装授权或包真实性证明。
- 直接调用链/生命周期：现有 Updates/AppUpdates 拥有状态；展示模块无服务反向依赖，Android读取随Composition取消、更新检查继续归app scope，未新增监听或后台轮询。构建摘要现在必须包含 `docs/releases/*.md`；不可只按windows/android树声称输入一致。
- 回归：Node `release-notes.test.mjs`、Edge `release-notes.check.cjs` 与原 update-consent/update-progress；Python `scripts/check-release-announcements.py`；core AppUpdateNotesTest共享契约向量、Android ReleaseNotesDeviceTest/UpdateConsentDeviceTest/UpdateProgressDeviceTest。精确阶段/票号/限制集中 `docs/verification/Update_Announcements_2026-10-24.md`；本轮未发布或覆盖日常安装，实体待唯一清单。

0.2.16/code19已发布服务器：34662a5/#911必要双端签名/差分与API36定向4项、#912导出、#913固定6eed154合入、#914原发布器一次发布和同版本双平台公告通过；四公网完整SHA/四JSON/官网卡片及公告字节一致。服务器25文件76,646,516、本地8730文件3,066,955,923逻辑字节任务包/备份/原始资料/缓存已删，管理worktree归档且磁盘/Git登记移除；共享依赖/正式载荷保持。公告源docs/releases/0.2.16.md，准确状态集中docs/verification/Release_0.2.16_2026-10-23.md，#915仅六文档收尾；未安装日常/推送Git，实体仍唯一清单，Chrome自动复制仍失败待兼容复测。

0.2.15/code18已发布：4785aca八处版本递增，含小球外观设置与关闭按钮移除；#887必要双端/原签名/精确0.2.14差分和包内原生几何、#888导出、#889合入及#890一次发布/四公网完整SHA通过，功能#883复用。SDK本地properties冒号须转义，修正后lint旧报告可能up-to-date，对lint分析/报告任务显式`--rerun`；Windows预校验Linux publisher用`py -X utf8`。官网卡片位于tools-view.js，按index/app/tools公开模块链核对。无发布协议变化/大量回归/日常手动安装/源码推送；原始包/证据/任务缓存已清理，正式新旧载荷与共享依赖保持。准确摘要/清理集中docs/verification/Release_0.2.15_2026-10-22.md；实体安装仍RD-059/060/066，真实通知/跨屏/DPI仍RD-065待集中。

2026-10-22 0.2.14/code17已发布并完成收尾：77adc44/#876，#877合入、#878一次发布及公网完整哈希通过，#879保存发布记录；角标真实81px WebView透明/浅底已验证，36px输入保持。3705文件982,877,361逻辑字节任务产物/原始证据/缓存与五隔离profile已删，管理worktree归档且磁盘/Git登记移除；共享依赖/正式新旧载荷保持。原始证据不可用，未测实体仍唯一清单；无大量回归/日常手动安装/源码推送。准确状态集中[记录](../../../../docs/verification/Release_0.2.14_2026-10-22.md)；#880仅文档收尾。

2026-10-22正式0.2.14/code17已发布服务器：最终集成77adc44/#876必要检查，#877固定105d238快进main，#878原发布器一次发布及四公网完整SHA/四JSON/六服务器载荷SHA通过。包含36px输入栏、透明角标缩放修复及main共享耳机静音；无大量回归、无日常手动安装/源码推送。准确版本/清理与实体限制集中[发布记录](../../../../docs/verification/Release_0.2.14_2026-10-22.md)。

2026-10-22最终0.2.14/code17候选77adc44ba1ce4b19581c7bc03b5290eedaf33d57已包含main c578052共享耳机静音；#876重建双端/签名差分/包内原生检查通过，角标#872及精确8文件#870功能结果复用。未跑大量回归；最终发布/清理集中Release_0.2.14_2026-10-22.md，实体RD-047/065/067/059/060/066待集中。

0.2.14/code17发布准备：实现7d46c60/#872必要签名、原pinned公钥/篡改拒绝、从服务器0.2.13精确双端差分和包内EXE/WebView检查通过，未变Android/lint/native复用#867。保留无大量功能回归要求，签名/原子发布/回滚使用原工具；最终合入、发布及清理以Release_0.2.14_2026-10-22.md为准，实体安装仍RD-059/060/066。角标布局与缩放维护在notifications.md，无新发布协议。

2026-10-22正式0.2.13/code16已更新服务器：15776d4含main b5d9706；#816 core144/lint、原生/TS/Vite/同签完整NSIS、原公钥/篡改拒绝/精确0.2.12双端差分及包内EXE隔离API通过，#819固定候选合入，#820原publisher一次published及四公网JSON/四完整SHA/服务器六SHA/官网卡片通过。版本仅递增原八处入口，工具职责保持；任务包/原始资料/缓存及暂存备份已清理，管理工作区归档。准确摘要/配方/限制集中docs/verification/Release_0.2.13_2026-10-22.md，实体仍RD-087及原清单，本轮无日常安装或GitHub发布；下方功能轮“未发布”为当时状态。

2026-10-22补充：安装器与应用统一说明虚拟音频驱动仅供“手机作为电脑麦克风”，其他功能无需此驱动、可以跳过；VB-CABLE 仅推荐，也可自行接入其他虚拟驱动。应用保留官网/重检入口，避免首次跳过后无处恢复。`installer-hooks.nsh` 最终文案及宏回归 #809 通过，应用实现/验证集中 Audio_Driver_Entry_2026-10-22 与 [外设指导](phone-peripherals.md#应用内可选麦克风驱动入口2026-10-22)；完整签名安装/供应商安装仍 RD-087，未发布本轮载荷。

2026-10-22本地电脑再次更新到940e0f8：#801独立构建/native15与正常PID46920/实际EXE SHA、原43持久文件和29收件保持、原绑定Wi-Fi重连通过，右键标签已“发送到手机”。用户明确取消手机更新；仍同版本0.2.12，不重发公网包，不覆盖配套旧APK/原helper/DLL。原位保护备份/包标记/清理和范围见docs/verification/Desktop_Receive_Update_2026-10-22.md，RD-085/086保持。

2026-10-22音频驱动入口：交互 NSIS 在明确缺少 VB-CABLE/Voicemeeter 硬件适配器时可选打开供应商官网；静默更新提前跳过，不捆绑/代理下载/自动安装驱动。`build-release.ps1` 的 `check-audio-driver.ps1` 资源与安装钩子须一起维护，具体退出码/失败/验证见 [外设维护](phone-peripherals.md#安装器音频驱动官方入口2026-10-22) 及 Audio_Driver_Link_2026-10-22；未发布，不把夹具测试视为完整签名安装通过。

2026-10-22日常替换补记：已验证main950aebc同版本0.2.12本地重建并替换实际用户安装EXE，#785原身份/1绑定/29收件保持、手机重连与新API通过；原组件/配套APK/NSIS更新路径保持。没有重发公开0.2.12，实体更新异常仍原清单；准确SHA、普通桌面文件视图与备份清理边界集中`docs/verification/Daily_Desktop_Replace_2026-10-22.md`。

## 用户确认更新（2026-10-21）

2026-10-22右键发送集成交集：`desktop-update.ts`发现其他HTML dialog已打开时延后显示新版提示，不提前消费notice；关闭文件/接收确认后再显示，不叠加或发起安装。`update-consent.check.cjs`增加阻挡dialog关闭后仍能提示及不自动安装的回归；本轮证据集中Shell_Send_2026-10-22，其他更新约束保持。

用户明确替代原电脑空闲自动安装与手机自动下载策略：双端false→true立即检查元数据；启动和六小时检查保留；发现新版先弹“已检测到新版本”，可稍后关闭。电脑仅用户点击“更新”才下载/签名校验/安装；任务忙明确失败，由用户重试，不排入空闲自动安装。Android仅“下载更新”发起下载，随后“安装新版”才进入系统权限/安装确认；通知只查看，不携带安装意图。

源码：Windows `desktop_update.rs`独占并发门闩、候选Update和只读快照（current version/target_version/notice分离），检查不依赖业务会话；显式install精确匹配候选版本并复用差分/完整包签名和业务忙门槛。`desktop-update.ts`全局dialog挂到body，轮询只提示一次notice，稍后/Esc不发安装命令，按钮≥44px。`main.rs`及loopback API复用相同服务；POST `/v1/update/check` `{}`、`/v1/update/install` `{version}`严格分离，测试实例保持禁用。调用脚本/契约同步。Android `AppUpdates`分离checkForUpdate/downloadUpdate，setEnabled用app scope立即检查；可替换offerSource用于元数据边界测试。`UpdatePrompts`独占Activity生命周期提示与销毁，领域服务不依赖UI；设置页保留明确下载/安装按钮。包签名、网络来源、身份/信任及发布格式保持。

回归入口：Rust local_api_tests/desktop_update；前端`update-consent.check.cjs`和原update-progress.check；API36 `UpdateConsentDeviceTest`（立即检查/只提示/稍后/并发/关闭后迟到结果）及UpdateProgressDeviceTest/UpdateSettingsDeviceTest。本轮票号、准确结果、源码摘要和实体限制集中`docs/verification/Update_Consent_2026-10-21.md`；第一阶段未完成前不得称已通过。真实桌面安装重启/OEM通知与系统安装待唯一真机清单；本轮不发布/不替换日常安装。

当前正式0.2.12/code15已发布并更新日常电脑：6f9cbf5包含相册修复与电脑工作台，#763构建/17契约、#764原签名/双端实际差分/隔离API、#767固定候选合入通过；#769原publisher一次发布、四公网JSON/四完整下载SHA/服务器六SHA、GitHub420402523三附件digest及正常电脑NSIS/真实EXE/API0.2.12、1绑定29收件保持通过。沿用原构建/签名/发布及正常桌面维护，代理下载慢速问题以TLS直连断点续读补齐，无重发。摘要/缓存清理与限制集中`docs/verification/Release_0.2.12_2026-10-21.md`，只更新电脑不代理手机，实体仍RD-082/083及原清单。

2026-10-21 LinkOS官网/GitHub首次基准公告已发布，维护源docs/releases/0.2.11.md；自身发布器tool_card须保留/projects/linkos/updates/入口、data-project-announcement及linkos-download稳定ID，公告位于copy区域而非受游客下载限制的action区域。a32aa69/#744发布器12通过，#745公告上线、#747–748官网对应下载定位通过；准确边界/链接见docs/verification/LinkOS_Announcements_2026-10-21.md。其他项目内容仅放官网工程，不进入LinkOS仓库。

此前正式0.2.11/code14已发布：ed50e20，#731签名/篡改拒绝/Python5+11及0.2.10双端实际差分通过；#732合入，#733一次发布及4公网JSON/4HEAD/6服务器SHA通过。通知功能#729沿用；Windows预校验Linux发布器用Python UTF8。准确SHA/本地与服务器清理集中docs/verification/Release_0.2.11_2026-10-21.md；当轮无手动日常安装，真实桌面/手机与安装仍待唯一清单。

GitHub 手动下载使用 [NuxusAurora/LinkOS Releases](https://github.com/NuxusAurora/LinkOS/releases)。标签绑定主仓库已发布的对应源码提交。复用正式安装包，在草稿中核对长度和完整 SHA-256。旧仓库保留历史链接。发布与失败恢复见[发布记录](../../../../docs/verification/GitHub_Release_2026-10-21.md)。应用内更新域名、签名和差分清单独立维护。

2026-10-20 此前正式0.2.10/code13已发布并更新日常电脑：含图片/视频发送与固定身份修复，#719只做必要构建/原签名版本/真实差分重建，#720固定9cf11ed合入，#721原发布器一次发布及四公网JSON/四HEAD/六服务器SHA、正常桌面NSIS安装核对通过。真实EXE/API0.2.10，身份/1绑定/22收件保持，仅trusted_devices的last_seen变化；不启动AVD或追加功能回归。源码9603d62、载荷摘要/边界/清理集中 docs/verification/Release_0.2.10_2026-10-20.md。实际日常安装、更新运行基线及不可变正式服务器载荷保留，任务副本/证据清理后不能复用；未测实体仍唯一清单。

2026-10-20 电脑更新页新增“当前版本”和“检查更新”。当前版本始终来自构建时 `CARGO_PKG_VERSION`，发现新版不得覆盖该字段；目标版本只进入短状态。`desktop_update_check` 只触发现有 `Updates` 服务并立即返回，忙碌阶段拒绝重复触发；自动更新关闭时仅检查并报告可用版本，不下载或安装。签名、固定域、差分、空闲安装和失败恢复仍归原服务，UI 不持有更新状态机。

历史0.2.8/code11已含展平与拍照二级扫描UI；#690/#691/#692通过，公网仅清单/HEAD及服务器SHA核对，无完整公网下载。准确记录docs/verification/Release_0.2.8_2026-10-20.md，实体继续唯一清单。

0.2.8/code11候选71028123cbee8fd0e43515b2451ec9580943dcda包含扫描展平及新界面，#690第一阶段通过；八处版本入口、同签包/实际差分保持既有职责。准确摘要/当前发布状态见docs/verification/Release_0.2.8_2026-10-20.md；发布后按用户要求省略公网完整载荷下载，正式旧载荷不可覆盖。

历史0.2.7/code10包含扫描，版本7584929/#678第一阶段签名双端完整包/精确公开0.2.6差分、篡改拒绝、API36扫描/更新及正式EXE/API通过，#680固定4606937合入、#681一次服务器发布通过。用户明确省略发布后的公网完整载荷下载，本轮仅清单/HEAD及服务器完整SHA核对通过，不称公网下载摘要通过。八处版本变更不改原更新/签名/业务职责；准确摘要、边界和清理集中docs/verification/Release_0.2.7_2026-10-20.md。后续版本不可覆盖已发布路径，不能复用已清理本地旧候选。

此前正式版0.2.6/code9，版本b54fc51：#668第一阶段签名完整包、从公开0.2.5实际双端差分及签名篡改拒绝、API36六项和正式EXE通过；#669固定e14e1a0合入，#670一次发布及两清单/两delta/四公网SHA通过，服务器暂存/备份已清理。准确摘要/准备问题/后续范围集中docs/verification/Release_0.2.6_2026-10-20.md，不改变既有更新/发布职责或把设备模拟器当真实安装。

2026-10-20系统相机安装补记：#627用户重新UAC确认后，既有install-camera.ps1/regsvr32退出0；Program Files实际DLL SHA与已验0.2.5一致，HKLM64本地CLSID InprocServer32核对通过，此前待注册子项已完成。传入安装旁DLL的已解析实际路径，并在提权进程内先核对同一SHA，避免路径重定向歧义；准确命令/摘要/清理及未测边界见docs/verification/Release_0.2.5_2026-10-19.md补记。

此前正式版0.2.5/code8：818910c/#618/#619第一阶段、#620实际main和四载荷核对、#621一次发布及两清单/两delta/四公网完整下载SHA通过；增加照片复制短提示。从公开0.2.4精确载荷生成差分，原签名/版本/系统确认/完整回退边界保持。#623普通日常进程/API0.2.5、六持久文件/22收件和NSIS缓存通过；系统相机#623 UAC返回取消，后于#627重新确认并完成实际DLL/注册核对。摘要/三字节标记校验更正、后续操作、清理及实体限制集中docs/verification/Release_0.2.5_2026-10-19.md；本轮包/原始证据/缓存与工作区已清理归档，后续从不可变0.2.5下载恢复基线，原功能/真实更新异常仍唯一清单待集中。

日常安装核验：Tauri打包时把主EXE内__TAURI_BUNDLE_TYPE_VAR_UNK换成NSS（tauri-utils平台安装包标记），原始delivery EXE与NSIS载荷SHA可不同；从已核签名/摘要的同一NSIS提取主EXE，核对安装路径/文件版本/实际运行PID/API及其载荷SHA。不要将旧进程仍运行或打包标记差异误判为安装错目录，不从原始delivery覆盖签名安装结果。系统摄像头同时核对Program Files/LinkOS/Camera实际注册DLL；安装旁资源更新不代表已注册，沿用scripts/install-camera.ps1管理员/UAC流程，取消则如实待办。

## 双端进度（2026-10-19）

Android `update/AppUpdates.kt`通过只读UpdateState发布downloaded/total；`UpdateDownload.kt`只负责有界流复制、成功写入计数及100ms节流，网络/私有partial清理与签名校验仍归AppUpdates。差分下载按patch大小，失败回退从0计完整APK；重建/校验清字节并显示不定进度，ready只表示下载完成。`AppUpdateActivity.kt`的AppUpdateContent为纯呈现，系统安装器仍拥有安装进度与最终确认。

Windows `desktop_update.rs`的Snapshot经原Tauri/GET /v1/update暴露downloaded与可空total，完整包接Tauri逐chunk回调，差分接bounded_download实际字节；阶段切换及完整回退清计数。下载结束后校验、waiting_idle/30秒门槛及原安装路径保持。`windows/src/update-progress.ts`仅呈现，desktop-update/phone-update复用原生progress；USB只显示检查/准备/安装的不定进度，不猜ADB百分比。总量未知不显示百分比，失败/关闭/最新隐藏进度；轮询与卸载清理归原挂载模块。

更新时核对protocol/app-update-v1.json的本机快照说明，不能向旧版严格清单加字段。FIFO验证：Rust desktop_update流式/截断/越界/实例隔离及原回归，Android核心/双APK/lint与API36 UpdateProgressDeviceTest、UpdateSettingsDeviceTest；Vite tests/update-progress-preview.html配update-progress.check.cjs验证760/360px、已知/未知总量、阶段/回退/终态和USB。预览夹具仅用于呈现，不冒充真实更新；正式公网差分/完整包、NSIS重启和Android系统安装继续唯一真机清单。

2026-10-19历史正式版0.2.3/code6（实现0793dff、#556第一阶段、#557实际main核对、#558一次发布与四公网SHA通过）汇总通知中心与摄像头翻转，完整同签APK/签名NSIS及0.2.2双端差分均上线。四SHA、实际大小、准备脚本问题及真实更新RD-059/060、功能RD-064/065待测集中`docs/verification/Release_0.2.3_2026-10-19.md`。本轮候选/证据/缓存已清理，正式载荷保留；恢复后续差分基线须从不可变下载取回并核对该记录SHA，不假设本地旧目录仍存在。共享Nginx片段再次缺LinkOS引用的来源未确认，原发布器首次发布补回；后续共享配置维护必须保留该引用。

2026-10-19历史正式发布0.2.2/code5（#521验证、#530合入核对、#531一次发布与公网下载SHA通过）：从最新已提交main构建Windows NSIS和同签APK，以已发布0.2.1完整包作为差分基线，不覆盖旧版本。用户确认macOS等待构建环境，本轮不生成或声称已发布macOS包。`PackageDeltaDeviceTest`从元数据读取基线版本，目标须与实际安装的本轮测试APK版本/code一致，避免把历史0.2.1断言当后续发布证据。该批阶段与发布结果集中`docs/verification/Release_0.2.2_2026-10-18.md`。

以下0.2.1为初次接入的历史基线；当前状态以开头0.2.3记录为准。2026-10-18用户授权完整打包、差分、手机/电脑均可更新并发布Aurora。历史版本0.2.1/code4，状态以本轮HANDOFF/验证记录及唯一真机清单为准；0.2.0已发布字节不可重用或覆盖。

## 责任与入口

唯一二进制/元数据约定protocol/package-delta-v1.json。scripts/delta-package.py生成有界gzip COPY/DATA差分，Android core/BinaryDelta.kt与Windows update_delta.rs只做转换，不网络、不安装、不修改原件。元数据九字段严格类型/大小/版本/SHA；校验base/patch/header/output大小和SHA、最多131072操作，拒绝越界、截断及尾随输出；输出上限350MiB，Android完整包仍200MiB。

Android AppUpdates先读原六字段latest.json，再尝试目标code目录delta.json及固定from-<base-version>.ldp。只有已安装sourceDir/version/SHA对应、差分更小时尝试；失败清私有partial回退一次完整下载。最终仍校验包名/严格升code与versionName/完整原签名集合，然后FileProvider交系统安装器确认。旧0.2.0严格解析器不能接收新增字段，禁止向旧清单加入delta。

Windows desktop_update保留Tauri清单/固定域/签名和空闲门槛。单独获取目标version目录delta.json；基线为状态目录update-cache/current-installer.exe，NSIS POSTINSTALL将自身复制为可选缓存，失败不阻塞安装，缺失/损坏走完整包。不得拿运行EXE当NSIS基线、直接patch安装目录或跳过Tauri Update.verify及install的签名/可信版本验证。差分只影响下载阶段，不改业务空闲/停止/恢复/用户关闭自动更新。测试实例仍禁用网络更新。

scripts/package-release.py --base-candidate <已验证旧正式候选>生成完整包和双端差分，逐字节重建核对；passing回执必须绑定当前实现及完整包/两个patch SHA。上传平铺windows/android-from-<base>.ldp和各自-delta.json；服务端只放到该产品不可变版本目录from-<base>.ldp/delta.json。脚本校验固定完整集合、hash、target与元数据，沿用aurora-release锁、七目标精确回滚/就绪等待，不更改其他产品工具或路由，不自动重试失败发布。

静态nginx白名单必须同时覆盖两端delta.json和from-<semver>.ldp；发布成功前verify_delta_routes检查两元数据及两patch HEAD长度，不能只检查latest。0.2.1首次部署进程成功后补充检查发现差分404，独立repair-linkos-routes.py只修复该已发布版本下载规则：限定原上传目录、当前清单/六个已发布文件SHA和旧配置指纹、只追加LinkOS规则，同锁备份/语法检查/重载/路由验证，失败仅回滚配置，不重发或覆盖版本。该工具是本次窄范围修复，不能作为通用重发入口；准确更正/结果见0.2.1验证记录。

## 后续维护

升级同时改Gradle code/name、package/lock、Cargo/lock、tauri、phone_update常量、build.rs。旧完整NSIS/APK基线须与已发布SHA一致；不能因patch存在声称节省流量，真实大小写入证据，客户端仅选更小匹配patch。旧0.2.0首次通过兼容完整包升级后才有差分解析器；本次发布0.2.0→0.2.1 patch本身不能证明旧客户端已使用它。

FIFO冻结后跑Python差分/发布契约、Kotlin核心和Rust交叉向量/错误基线/截断/边界；构建两APK/lint与签名完整NSIS。实际两个候选逐字节重建，Rust final delta+minisign篡改拒绝、API36 PackageDeltaDeviceTest检查真实APK包/版本/原签名集合，以及UpdateSettingsDeviceTest和隔离EXE/API。PackageDeltaDeviceTest 从目标应用的私有 files/release-delta 读取 base.apk、delta.json 和 from-<基线版本>.ldp，专用 AVD 上经 run-as 写入并核验。真实NSIS安装/缓存落盘与后续网络差分、Android系统安装/拒绝/中断/OEM仍第二阶段，不能把重建成功说成更新已安装。

2026-10-18第二阶段#494仅电脑子项通过：旧0.2.0正式下载/可见等待，收起后原更新器自动安装重启0.2.1；五份原身份/信任/偏好文件逐字节保持，完整NSIS缓存及系统组件实际一致。命令、#493物理Esc中断及范围集中[实际更新记录](../../../../docs/verification/Desktop_Update_0.2.1_2026-10-18.md)。原手机离线，用户暂缓手机安装；新电脑内置USB准备APK会自动发生，不能把“未点击安装”说成手机缓存未变。手机实际安装、真实重连及后续更高版本网络差分继续RD-059–060待测。收件摘要采于替换后，仅证明存在可读；原非空聊天/任务历史未覆盖。

随后#496用户恢复手机，已用手机应用更新的正式完整APK缓存，经本人系统授权/确认实际安装0.2.1/code4；原签名/安装时间/数据inode/可信电脑及四偏好保持。旧IP初期重试后应用自动发现当前地址，未手工改地址或重绑；另一次受控断开冷启2.84秒原身份Wi-Fi认证、双向消息通过。步骤和范围见[手机实际更新记录](../../../../docs/verification/Phone_Update_0.2.1_2026-10-18.md)。本轮没有调用USB安装或adb install，不能混称USB产品按钮通过；后续更高版本的真实网络差分、系统拒绝/中断/OEM/非空历史仍按RD-059–060待测。

0.2.17/code20已发布：584e261/#967/#968必要双端签名、精确0.2.16差分与API36更新通过，#969合入、#970原publisher一次发布和四公网完整SHA/四JSON/同版本双平台公告/官网链接通过。服务器27文件77,214,222逻辑字节及本地预核约5.91GB任务产物已清理；原始包/证据不可用，共享依赖与正式载荷保持，源码worktree因primary保护保留。准确摘要/失败更正/清理与实体边界集中docs/verification/Release_0.2.17_2026-10-23.md，不安装日常/发布GitHub/推送；版本和业务职责仍按原配方。

0.2.18/code21已发布：6d5e944/#986第一阶段，#987原exporter/#988main/#989唯一publisher及对应双平台公告、四公网完整SHA/四JSON/官网链接通过。长连接读取超时仅转直连/缺段恢复核验，不重复部署；旧版本/原公告保持。真实更新与RD-094仍待集中；准确摘要/清理见Release_0.2.18_2026-10-23.md。


0.2.21/code24已发布：仅原版本字段、phone_update实际code门槛统一及唯一公告源，原签名/精确0.2.20双端差分/原publisher沿用；#1084有效子范围/#1085必要验证、#1089导出、#1091固定ac94bbc合入及一次发布/五公网JSON/四完整SHA/同版本双平台公告通过。本地包/证据/缓存和服务器暂存备份已清，后续从不可变正式下载恢复基线；准确结果集中docs/verification/Release_0.2.21_2026-10-24.md。实体流式、互连、胶囊及更新异常仍唯一清单。

0.2.24/code27已发布服务器：USB蓝牙兼容实现0e2afea，#1128第一阶段/#1129原导出/#1130固定51af1a6合入/#1131一次原publisher、五公网JSON/四完整SHA及对应双平台公告通过。精确0.2.23基线、原签名/版本/确认保持；实体RD-102和原更新矩阵待集中。本地/服务器本任务包、备份和原始资料已清，准确结果/摘要/限制集中USB_Bluetooth_Compatibility_2026-10-25记录，未代装日常或推送源码。

0.2.25初版发布与0.2.26修复：主包沿原八版本字段/同签完整与差分/原publisher；可选手柄独立发布见phone-gamepad.md，受限静态路由同原snippet，公告追加使用publish-linkos-notes.py的原页SHA守卫。发布及已测边界集中Release_0.2.25_2026-10-26，不改变原六字段清单或主包捆绑范围。

0.2.27/code30内嵌手柄发布准备：仍原八版本字段/原签名与精确0.2.26差分；#1166通过，官网新旧公告字节守卫与手机新模块源见phone-gamepad.md。实际阶段/摘要/失败更正集中Release_0.2.27_2026-10-26，不把本段准备当已发布。

0.2.27/code30已正式发布：#1167原导出/#1168固定aa53cd2合入/#1169原主包、内嵌模块及同版公告各一次，五主JSON/7完整公网SHA与实际Android官网下载/内嵌打开/卸载通过。原六字段主清单/精确0.2.26差分保持；本轮原始资料和包/备份已清，准确摘要与限制集中Release_0.2.27_2026-10-26。

0.2.28/code31配方：3a033ac，原八处字段、原签名与六字段Android清单保持，精确0.2.27/code30基线；#1197 core190/Node38/主发布13+手柄7+游戏7+公告3+差分5/原Rust更新与验签12/API36有效15通过。实际NSIS提取EXE/API0.2.28且隔离更新禁用，693输入一致。游戏首次专用分发入口见games.md；全部发布/公告/摘要及失败、清理集中Release_0.2.28_2026-10-26，不自动改变真实更新/体感/多人待测状态。

0.2.28正式结果：#1198固定导出、#1199快进c2ecb20及693输入一致，#1201四个发布入口各一次、五主JSON/七公网完整SHA和同版公告通过；包内EXE实际API0.2.28。原始资料清理以Release_0.2.28_2026-10-26为准，主/组件职责和六字段清单不变。

2026-11-06 Space公告校验：nginx既有sub_filter在HTML首个<head>后注入 /__aurora_route.js，磁盘公告仍保持原字节；publish-linkos-notes.py只在响应预期加入同一42字节脚本，不关闭路由/登录/注入。先核旧磁盘SHA、原子追加及历史保持，再比完整响应。失败先回滚、定位后另取号恢复，不盲目重跑。Linux zlib1.3与Windows zlib-ng会生成不同但同格式差分；正式变体必须实际拉回Rust重建校验，重打包精确元数据/哈希与回执，禁止把旧压缩摘要冒充新载荷。

当前新官网证据：0.2.34/code37源3fae954，#1379应用/AVD、#1384 Linux差分Rust补验与主发布、#1388公告注入适配/四公网完整SHA通过，正式摘要/失败更正/清理及实体限制集中 docs/verification/Release_0.2.34_2026-11-06.md；原生/OEM安装体验仍RD-059/060/066/114/115待用户集中。

0.2.38/code41 原签名与精确 0.2.37 双端差分维护见 [本版验证](../../../../docs/verification/Release_0.2.38_2026-12-01.md)。Windows 公告与 Android 资产使用同一个 LF 文档，打包前按仓库 .gitattributes 检查原始换行。

0.2.39/code42 复用既有版本入口、原签名、公开 0.2.38 精确差分及双端公告。核对 API 36 覆装和更新、正式 NSIS 的签名与重建、隔离 EXE API。证据和 SHA-256 见 [发布记录](../../../../docs/verification/Release_0.2.39_2026-12-01.md)。

0.2.40 的八处版本入口、原签名、准确旧包与模拟器更新验收参见 [发布记录](../../../../docs/verification/Release_0.2.40_2026-12-01.md)。
