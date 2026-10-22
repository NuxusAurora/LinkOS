# 自动检查与用户确认更新（2026-10-21）

范围：用户要求开启立即检查，发现新版弹出提示，禁止代用户安装。基线main f1f2d46，独立codex/update-consent。双端自动检查仅元数据；电脑明确“更新”，手机明确“下载更新”及“安装新版”。保留固定来源、差分/完整包签名、任务忙门槛及Android系统确认。

解耦约定：各端更新服务拥有候选、并发和只读快照；UI只提示和发显式命令，Android提示拥有Activity订阅/销毁；Windows自动检查不再依赖SessionService，业务会话仅显式安装使用。检查/启用/通知/空闲均不可到安装器。检查与安装的API严格分离，实例隔离保持。

实现提交：`bbfb9787860c49e304df7d021d3ab73e27b31f29`。

第一阶段#765通过：Node31、TS/Vite、Rust库10+主程序167（20项硬件/发布等显式ignored）、Android core144（零失败）、两APK及lint0错误，Windows嵌入前端完整EXE与隔离`--test-instance update-consent-765`实际API通过。新增POST check/install和原配置在测试实例均拒绝且快照不变，未触发任何生产安装。Edge两组通过：新版提示、稍后/Esc不安装、显式精确版本安装命令、开关/手动检查、阶段进度及360/760px布局；已人工查看360px弹窗截图，沿用现有字体/颜色、44px操作与默认“稍后”焦点。

官方LinkOS_API36/emulator-5580，Android16/API36：UpdateConsent2+UpdateProgress2+UpdateSettings1，最终`OK (5 tests)`。元数据夹具仅测试更新策略，不是在线设备或真实安装包。首次设备运行3项界面失败；实际截图/XML确认系统`System UI isn't responding`遮挡。关闭该系统弹窗、冷启MainActivity后，同源重跑五项全部通过。尝试从shell直接启动未导出的AppUpdateActivity被系统拒绝，未改变导出/权限；随后使用原MainActivity与仪器上下文。原生EXE构建首命令feature名错误，已用正确`tauri/custom-protocol`完成。源码与测试均未为这些环境问题修改。

被测473项输入（规范LF）聚合SHA256：`ff0e1ea705353ad27c33e683998514f40a6b4d35ee454d12f36b54777268a10d`。APK `760994c497aa354ae0762f6901ac9a5ad40861387b1fb2cadbd73f529266c44e`；测试APK `7479e115f4f44fe117d46f7846f76b3dc21cbaef705725207afef36a9118ea4b`；EXE `d5b138e29e9809b6851860387bca466e1ca99cd9bc7370a000c305cc3802843e`。隔离构建/命令配方：npm test/build；cargo test及cargo build --features tauri/custom-protocol；Gradle :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug；Edge tests/update-consent.check.cjs和update-progress.check.cjs；adb显式emulator-5580安装并am instrument运行上述三类。自有Vite/原生/模拟器已停，无reverse。

限定解耦复查通过：检查函数不调用下载/安装，Windows业务会话只进入显式安装，候选版本与busy门闩唯一归属；Android提示订阅由UpdatePrompts解除并清空Activity/窗口引用，服务只发布快照与通知，安装由页面显式命令加系统确认拥有。保留现有签名/差分和通知PendingIntent系统适配依赖，无跨端协议握手变化。

真实桌面后台唤起/重启、真实签名下一版升级、OEM通知/未知来源及系统安装确认待RD-084用户集中测试。未发布、未安装日常、未推送。原始证据与可重建任务包在完成合入/解除依赖后按规则清理。
