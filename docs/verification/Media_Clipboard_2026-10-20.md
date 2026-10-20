# 双向媒体剪贴板与小球保存 · 2026-10-20

- 工作区：`C:/Users/jacky/.codex/worktrees/media-clipboard/LinkOS`，分支`codex/media-clipboard`，基线`34186fc17d48f302e6202a2bb4878e0cb2b9bfbf`。
- 用户选择：沿用共享开关自动同步图片/视频；显式拖入图片/视频保存相册、普通文件保存手机文件夹。范围与解耦前置约定见[计划](../plans/Media_Clipboard.md)。
- 当前：#656/#658适用第一阶段通过，#659同步静态复核，#660已将候选`0a89404f4ce6bd5f52fcb16aafe7cfc05c64a66a`本地快进main。实体/OEM/蓝牙/常用App与原生OLE拖放待唯一清单RD-079，不更新日常安装、不发布、不推送。
- 任务产物及原始证据已删除，下面历史路径不可取用；后续按受版本管理的源码/配方重建。共享工具、Gradle依赖及node_modules、日常安装和当前用户粘贴引用不动。管理worktree已归档，Git登记及磁盘源码/产物移除，恢复快照保留。

## 第一阶段计划

`#650`取得资格前main已合入文档拍照`7a3ab1c`，未启动测试/构建/设备，以not-run释放。仅对本任务独立工作区的未提交内容作自有Git stash快照`e31e0d0b7fa1e74fa1d3ea49bf76e462acbcac28`，随后`merge --no-commit --no-ff main`并按固定stash SHA应用；只有HANDOFF/RUNBOOK/workbook三个顶部状态块冲突，已逐块保留两项功能，未整选ours/theirs。新main只新增文档集成/工具及维护记录，无Android/Windows主程序改动；已读文档拍照指导，核对现有photo API/原图路径/剪贴板seq与原目标守卫，媒体远端/拍照原生写入的Origin标志抑制回传，不改变文档桥调用方式。最终运行源码仍须重测，stash待提交保存与核对后仅删除本任务快照。

`#653`等待时审查发现Android文本原生写入与异步clipboard监听间的代际窗口，已取消等待（未启动任何资源）。释放后在AndroidClipboard.write同步增加revision，并补同Main调用内断言/旧媒体目的地拒绝/原文字保留的组件回归，待完整实际TLS联调覆盖。主线后来`3d9a4d4`仅更新五文档，运行源码与已纳入的7a3ab1c一致；当前未提交merge工作树不能安全再嵌套merge，按先完成本轮第一阶段/提交再同步文档规则处理，最终main候选必须包含最新主线。

`#654`等待期间为补异常退出临时媒体清理而取消，未运行资源；新增Windows/Android清理回归、当前粘贴租约保留、发布成功后的精确旧租约清理和接收方最终命名，待下一票验证。原生夹具若原剪贴板含无法无损保存的GDI/owner-display格式会在修改之前拒绝运行，不能先清空用户剪贴板。

`#641`：415项输入摘要`384def3c9897172cd27cac8382137bdc7360d2aebe65deb1963d8c81be4f3409`；前端25、Rust145通过，core结果见后续汇总。Android产品APK成功，但新增仪器测试直接导入core内部implementation的Gson，`:app:compileDebugAndroidTestKotlin`失败；未执行联调与正式EXE构建，不记整阶段通过。verify/Gradle退出，自启动headless AVD PID19476已停止后以failed释放。已在释放后改为Android平台JSONObject，无产品源码修改；重新取号补齐，未变前端/Rust证据可复用。

`#644`：415项摘要`751cc813f43eeca6e0327bcf818bd5206a86b361e2b6e53eb0a296f5f760223d`，core123、双APK/lint0错误、原生组件及正式EXE构建通过；API36原文本/敏感标记1项通过。真实媒体脚本在新绑定前发现lane-a身份已在共享AVD信任列表，fresh保护失败，尚未进入媒体收发；旧finally仍对该旧测试目标执行remove，涉及共享AVD旧测试绑定，未动日常双端/生产身份。改为每轮独立实例，并增加ownPeer守卫避免失败清他人绑定。EXE11332合作停止、reverse空、宿主clipboard已恢复，自有AVD6956停止后failed释放。源码检查同时发现媒体发送状态缺少终态回流，已在释放后补类型化ID/代际进度及回归；需要对最终版本重新验证，不复用旧Rust/Android运行结论。

全局FIFO冻结候选后：core/Rust/前端共享协议与媒体状态/失败回归；APK/仪器包/lint和完整Windows EXE；显式API36/emulator-5580 headless、禁宿主clipboard桥。用`scripts/media-clipboard-device-test.mjs`实际EXE QR→真实固定证书TLS→双向PNG/MP4原生剪贴板；独立APK/UID读取系统授予的URI；保存图片/视频/普通文件落点、损坏拒绝及关闭保护；实际EXE与模拟器截图检查。历史100MiB/文字剪贴板结果不作为本轮媒体通过。

## 后置解耦检查

`#656`：418项输入摘要`ac34930555c47b1666601e7b1c4925b9311d369005a3f075f2f3fb38fba58fa1`；Rust147、启动器5、core123、双APK/lint0错误、正式EXE及原文本原生1项通过。实际QR/固定证书TLS绑定、宿主剪贴板隔离、电脑→手机PNG/MP4的原生MIME/hash通过，独立UID的PNG URI读取通过；第二次视频粘贴测试因测试Activity复用后只在onCreate读取而超时（画面仍是上次PNG），尚未执行手机→电脑和保存落点，不记整阶段通过。EXE24344、AVD33516已停止，reverse空、宿主clipboard恢复后failed释放。释放后改为onResume读取，并补Android清空/多项原生剪贴板使旧媒体失效及媒体后再次复制相同文本的回归。下一票复用未变Windows/Rust/启动器产物证据，重建Android并重跑实际双端流程。

限定后置审查通过：纯协议无系统/UI依赖；传输通过ContentAccess/ContentLease和ReceiveDestination接入，默认拒绝新用途，未依赖原生/UI；系统格式与缓存由独立适配器拥有，组合层连接业务和类型化进度，没有控制器相互所有权。重IO/解码在授权锁外、短提交重查epoch/seq；Android Main串行重查，源SelectedFile有效性及release在取消/终态/断连释放，未发布目的地abort回滚，当前OS粘贴引用保留。UI只调用服务/读取状态，save独立于clipboard开关。检查限本轮直接调用链，不扩大为全库解耦结论。

## 最终第一阶段 #658

- Windows 11宿主与官方headless LinkOS_API36 / Android API36 / emulator-5580；禁宿主剪贴板桥，独立media-clip-1792492289502，实际QR及固定证书TLS，不是伪在线设备。418输入`1fc5198f57d11bf17913e6b92938c6ba0358d4bfe0760104ede7593a86bf1711`测试后复核一致。
- #656 Rust147（18 ignored）、启动器5与正式EXE；前端25/TS/Vite及native C++证据分别复用未变#641/#644。#658仅三项Android输入改变，重新core123、双APK、lint0错误通过；原文字/敏感/焦点回归1项及完整媒体仪器1项通过。
- 实际PNG/MP4电脑→手机：原生MIME/hash、私有FileProvider及独立APK/UID的读取权限通过；手机→电脑：PNG原始hash、DIB 9×7和MP4文件剪贴板hash通过。旧文本在媒体后再复制、同步原生写文字/清空使陈旧媒体拒绝、临时缓存清理回归通过。
- 同一实际TLS的save-to-phone API完成确认后，Images Pictures/LinkOS、Video Movies/LinkOS、Download/LinkOS各一份；损坏PNG失败且无公开条目；共享关闭后原文字及任务ID保持。小球调用相同业务服务，实际鼠标OLE路径留第二阶段。
- EXE SHA256 `b29f8523361ac6beb13736a8bf5782fda99ba1f99bffce0b59a76015f4e3e590`；APK `9dadb805ac9969f94cc8fb63b06f338231074f0340847f7a703b6bb8cd1c5c9e`；仪器包`e46d2769439e3010ea52ce4c8e9b88a682db2374d919aed2d23550692a48e03e`。宿主Get-FileHash不可用，已用Python hashlib补核，不影响已完成测试。
- 已查看desktop/phone截图：只覆盖测试清理后的断连/失败短状态及测试粘贴页，不宣称小球交互/动效或实体视觉通过。实际应用ios-hig-design/avoid-ai-design/widgetkit/activitykit的适用原则：沿用卡片尺寸、短状态、现有展开/减少动画及明确终态，未改技术栈或新增介绍文案。
- 仪器测试finally撤销本轮身份、删自有公开夹具、关闭EXE41784与reverse、恢复原宿主剪贴板；自启动AVD27880已退出。#658通过释放后提交。原始证据在任务cache，收尾删除后仅保留本记录摘要。

## 第二阶段与限制

同步最新main`593bd7b8058ed55023a85fc60a3917d6f7717477`：保留主线撤回文档集成的全部删除，未恢复该功能。仅RD清单顶部和workbook相邻块冲突，逐块保留RD-079、RD-073撤回状态及其他任务登记；产品windows/android/protocol与本轮媒体/实例/API测试入口未改变，418输入只删除文档集成三个独立脚本，剩余415输入摘要`9d0f7f263499cdecad17d4785312c4220a7491c9f0b38e24a73dff6a2f060d9b`。文档集成没有被媒体功能依赖，原构建/联调证据仍适用于相同产品源码；#659独立FIFO合并输入/JSON解析/无冲突/差异静态复核通过，无构建或设备启动，不扩大实际运行验收范围；实际main合入另领票。

待用户集中真机测试：真实蓝牙/OEM后台与胶囊焦点、锁屏/撤权/断连、物理PNG/JPEG/WebP/GIF/BMP和MP4/WebM/3GP粘贴到常用应用、真实相册/文件管理器和原生OLE小球拖入/DPI/多文件/取消。视频是文件/URI，目标App须支持。Android后台无法可靠观测第三方复制；不得宣传全应用无条件后台自动读取。清单版本与条目在第一阶段通过并提交实现后登记。

## 本地合入与收尾

- 实现e4b7add、清单cdce646、同步dc44867、最终候选0a89404；#660按固定SHA从main593bd7b快进，原文档集成撤回保持，没有恢复该独立功能。#661仅四文档收尾，无产品源码修改/运行测试/安装/发布/推送。
- #660合入后首个原始字节摘要断言失败；释放记录过早写了“415逐项一致”，本条明确更正。释放后只读定位为`android/gradlew.bat`一项CRLF/LF差异，其余414项原始字节一致；415项统一LF后与被测工作区逐项一致，摘要`9416e6e94eda52944f1f4edf54d0012ff7b1e021a1cd2d8ae9d6e1420145f9dc`。main确为固定0a89404且干净，Git树相同，没有功能差异或未解决冲突；不把原始断言写成通过。
- 核对所有权、停止lease、精确绝对路径、无跟踪文件/重解析点后，删除任务`.builds/media-clipboard-20261020`、Android .gradle/app及core build、artifacts、Windows dist/gen与两个停止的media-clip-1792490246875/1792492289502 profile：15,739文件、6,717,435,891逻辑字节（非实测净磁盘空间）。两个依赖junction仅删除链接，共享目标仍存在。自有stash e31e0d0在实现保存核对后删除。
- 已使用管理归档工具；附件为archived_worktree，Git worktree登记移除，磁盘源码/产物均移除（根目录为空，不计入释放量）。不清其他任务、共享AVD、lane-a旧测试profile或日常用户数据。原始报告/截图/安装包不再保留，受版本管理文字摘要和恢复快照仍在。
