# 自动检查与用户确认更新（2026-10-21）

2026-10-22交付收尾：#776将固定`9c4dd3c1c5c3203d234ca1f3e490134a2126de10`从main `05660315113bd573f4c4a589cf916b9854339d76`快进合入，主线实际473输入逐项SHA与#770一致、指针与干净状态通过，随后立即passed释放；未用合入票构建、安装或清理。独占任务产物/原始证据/缓存及`update-consent-765`测试profile共10563文件、7227335584逻辑字节已删除（非精确净磁盘释放量），`.builds/update-consent-20261021`确认不存在。三个已核对的依赖junction仅移除入口，共享npm/Gradle目标保持；管理worktree已归档，Git登记与磁盘源码目录均不存在，Git提交/恢复快照保留。原始APK/EXE/截图/日志/摘要清单/临时诊断脚本不再可用，复跑须从持久源码重新构建；日常安装、生产身份/密钥/收件及其他任务资源保持。#777仅HANDOFF、本记录与workbook静态收尾。未发布本实现、未替换日常两端、未推送。

2026-10-22合入前：#774取得资格时main已前进至0566031（仅8份发布/交接文档），本票not-run释放，未修改main。设计分支再次merge --no-commit --no-ff main，逐项保留本轮新流程与主线实际0.2.12发布/清理事实，移除已结束发布任务登记且保留本轮和Shell活动记录；静态核对473项被测输入逐项SHA未变，沿用#770功能/构建/设备证据，无重复业务构建。

范围：用户要求开启立即检查，发现新版弹出提示，禁止代用户安装。基线main f1f2d46，独立codex/update-consent。双端自动检查仅元数据；电脑明确“更新”，手机明确“下载更新”及“安装新版”。保留固定来源、差分/完整包签名、任务忙门槛及Android系统确认。

解耦约定：各端更新服务拥有候选、并发和只读快照；UI只提示和发显式命令，Android提示拥有Activity订阅/销毁；Windows自动检查不再依赖SessionService，业务会话仅显式安装使用。检查/启用/通知/空闲均不可到安装器。检查与安装的API严格分离，实例隔离保持。

实现提交：`bbfb9787860c49e304df7d021d3ab73e27b31f29`。

2026-10-22最终集成：`2e47a153bf112d9567890d585a6bbeaef9987ca3`保留main b536113的0.2.12/code15发布基线。四处交接/指导的相邻新增记录逐项保留双方事实；八处版本元数据沿用主线，无整批ours/theirs或历史改写。#770同步复验通过：Node31/TS/Vite、Rust10+167、双APK/lint0错误、嵌入前端完整EXE与隔离API、Edge两组、API36五项。core144输入未变并由Gradle判定UP-TO-DATE，沿用#765结果。两端截图均实际查看；Windows稍后为灰色次操作且默认聚焦，Android原生提示仅“稍后/查看更新”，已在更新页时不重复开同页。Android提示测试使用独立AppUpdates元数据夹具，背后页面自动开关由真实原实例关闭以隔离公网检查，不据此声称已真实网络升级。

最终473项输入SHA256：`3d3b1cc6e44550402f435bfc96ffb5ae64ff45c2ca2a035c88ee3dadf2f72500`。APK `bc91a496c236b69bd3bea1bd17cf8fd2c4416523c036ecf06a8eba9921965a5c`；测试APK `be3187c31b943dec4cc548e0039999a3e37d5cb3783e89a9b3b143eec09e1ea6`；EXE `552d78f6160d6506abd7f6f45ae1e0701dcab693cfc876ebcfb9ff30b1e81933`。本轮模拟器在编译结束后启动，无SystemUI遮挡，`OK (5 tests)`；所有自有主机/模拟器结束，八张自有设备图片已删除，无reverse。限定解耦复查结论保持通过，实际桌面托盘/安装和OEM继续RD-084。

第一阶段#765通过：Node31、TS/Vite、Rust库10+主程序167（20项硬件/发布等显式ignored）、Android core144（零失败）、两APK及lint0错误，Windows嵌入前端完整EXE与隔离`--test-instance update-consent-765`实际API通过。新增POST check/install和原配置在测试实例均拒绝且快照不变，未触发任何生产安装。Edge两组通过：新版提示、稍后/Esc不安装、显式精确版本安装命令、开关/手动检查、阶段进度及360/760px布局；已人工查看360px弹窗截图，沿用现有字体/颜色、44px操作与默认“稍后”焦点。

官方LinkOS_API36/emulator-5580，Android16/API36：UpdateConsent2+UpdateProgress2+UpdateSettings1，最终`OK (5 tests)`。元数据夹具仅测试更新策略，不是在线设备或真实安装包。首次设备运行3项界面失败；实际截图/XML确认系统`System UI isn't responding`遮挡。关闭该系统弹窗、冷启MainActivity后，同源重跑五项全部通过。尝试从shell直接启动未导出的AppUpdateActivity被系统拒绝，未改变导出/权限；随后使用原MainActivity与仪器上下文。原生EXE构建首命令feature名错误，已用正确`tauri/custom-protocol`完成。源码与测试均未为这些环境问题修改。

被测473项输入（规范LF）聚合SHA256：`ff0e1ea705353ad27c33e683998514f40a6b4d35ee454d12f36b54777268a10d`。APK `760994c497aa354ae0762f6901ac9a5ad40861387b1fb2cadbd73f529266c44e`；测试APK `7479e115f4f44fe117d46f7846f76b3dc21cbaef705725207afef36a9118ea4b`；EXE `d5b138e29e9809b6851860387bca466e1ca99cd9bc7370a000c305cc3802843e`。隔离构建/命令配方：npm test/build；cargo test及cargo build --features tauri/custom-protocol；Gradle :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug；Edge tests/update-consent.check.cjs和update-progress.check.cjs；adb显式emulator-5580安装并am instrument运行上述三类。自有Vite/原生/模拟器已停，无reverse。

限定解耦复查通过：检查函数不调用下载/安装，Windows业务会话只进入显式安装，候选版本与busy门闩唯一归属；Android提示订阅由UpdatePrompts解除并清空Activity/窗口引用，服务只发布快照与通知，安装由页面显式命令加系统确认拥有。保留Tauri updater/主窗唤起与Android通知PendingIntent的必要平台适配依赖，差分/签名沿用，无跨端协议握手变化；不声称全仓库零耦合。

真实桌面后台唤起/重启、真实签名下一版升级、OEM通知/未知来源及系统安装确认继续RD-084待用户集中测试；本轮源码修复不等于已发布安装版或真机升级成功。清理已完成，事实见开头收尾记录。
