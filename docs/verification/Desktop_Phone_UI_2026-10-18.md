# 电脑同手机界面 · 2026-10-18

用户要求“电脑界面太繁杂，改成和手机界面一样”。主代理实施，无子代理。独立codex/desktop-phone-ui基线d5da953；测试前以merge --no-commit --no-ff同步main b73d9b8，保留投屏窗口任务。实现提交 **464ab8a38e17c6a4cdf30265384b0f8cca610f7a**。本轮仅开发/本地合入，不部署日常、不发布/推送。

## 实际改动

- 以PhoneLayout.kt为来源：设备/聊天/设置三个底部入口；设备卡提供发图片/发文件，双列四个协同入口、剪贴板/通知短状态，以及收件入口。移除固定侧栏和全部工具堆在设备页的布局，工具单独打开并有返回。
- 多设备才显示主页选择器；聊天/详情手机名可返回设备页换目标。设置分组打开设备管理、连接方式与名称、手机/电脑更新。返回恢复原入口焦点；长名称换行/省略、浅深主题、44px以上主要操作、减少动态效果和窄屏适配。
- 可选onSummary由剪贴板/通知模块向主窗单向提供短状态。peripherals.show只切媒体/文件夹呈现，不自动采集/读目录。所有模块只挂载一次；切页保留各模块命令、状态、订阅和原卸载清理。
- send_file新增可选image，仅过滤系统图片选择器；聊天/浮窗旧调用仍选全部文件，实际文件授权/传输校验保持。点击固定device，选择目标不调用任何同步授权命令。
- scripts/phone-update-device-test.mjs适配设置→手机更新，保留旧connection选择器分支；本次仅静态核对及浏览器新页面路径覆盖，没有运行其旧版本USB安装矩阵。

## 第一阶段证据

稳定根 **D:/tool/LinkOS/.builds/desktop-phone-ui-20261018**。本轮无Android生产源码变更，无ADB、AVD或实体手机操作；Windows呈现使用隔离Edge headless虚拟浏览器和真实Tauri/WebView2测试实例，不能称作Android模拟器或实体联测通过。

| 范围 | 命令与结果 | 证据 |
| --- | --- | --- |
| 前端 | Node --test windows/tests/*.test.mjs：19通过；TypeScript --noEmit、Vite build退出0 | frontend-tests.log/.json、typescript.log/.json、frontend-build.log/.json |
| Rust | cargo test --offline --all-targets：122通过、15既有手动/设备项ignored，0失败 | rust-tests.log/.json |
| 浏览器交互 | windows/tests/desktop-shell.check.cjs：14组通过；三导航/单详情/返回焦点、双目标草稿、选择不授权、图片参数、历史ID、迟到目录隔离、通知目标、更新入口、空态/离线/失败恢复、360/720/1440px及125%缩放 | browser-506/browser-check.json；浅深/宽窄/各详情截图 |
| 原生应用 | cargo build --offline --features tauri/custom-protocol --bin linkos：退出0；dev profile，嵌入本worktree正式前端。--test-instance desktop-phone-ui-506，PID31604；真实tauri.localhost的三入口/未绑定/发送禁用/无fixture设备/设置更新返回通过；本机API GET /v1/status真实devices=[] | native-embedded-build.log/.json、native-check.json、native-runtime.json、native-api.json及native-home/settings.png |
| 最终输入 | #506的156项Windows/协议/夹具原始输入SHA与提交前逐字节一致；另存LF规范化摘要供main检出核对。#507手机升级脚本node --check退出0，原156项不变 | source-inputs.json、source-verified-506.json；脚本静态核对回执见票507 |

票号#506的Vite为127.0.0.1:5194，cache在task-cache/vite；Cargo在task-cache/cargo-target；独立测试状态/WebView为LocalAppData/LinkOS/TestInstances/desktop-phone-ui-506。没有复用普通身份/信任、改默认系统设备或写手机。原普通PID15516保持。测试浏览器/Node/Vite/构建均结束；原生以匹配pid/started_unix_ms的UTF-8无BOM stop-request正常退出，结束前复查只剩普通LinkOS。

保留原生验证产物verified-artifacts/LinkOS-UI-Test.exe，**33,293,312字节**，SHA256 **fd50127be7d63c17f1de4958f65dcac0e2a4624134168604e53cdce4a472ceee**。这是开发测试程序，非正式签名安装包。本轮标记版本仍0.2.1，发布时必须递增版本并重新打包签名，不能覆盖已发布0.2.1。

## 失败、修复与边界

- #504摘要脚本调用本机不可用的Get-FileHash退出1，未启动产品测试；改用.NET SHA256后重新取号。
- #505前端/编译检查通过，浏览器明确复现“读取失败恢复后，数据相同导致peer-context不发布，发送仍禁用”。追踪到主窗available变化未主动render；清理释放后仅补成功读取时renderDevice，#506同一失败/恢复用例通过。#505 Rust仅编译中断，没有伪记通过。
- #506最初runner的release编译没有custom-protocol，主动中断、未作为交付/测试产物；随后以明确custom-protocol的dev原生构建及嵌入页面完成验证。第一次CDP在启动前探测到ECONNREFUSED，等待就绪后重试通过。首次PowerShell带BOM的stop-request未消费，改无BOM后正常退出；不将这些早期回执当通过。
- 浅深首页、窄屏、设置和媒体/收件详情截图已实际查看。收到文件入口在小高度窗口可滚动到达；导航固定底部。fixture黄色标记和模拟设备只在测试页，不进入生产资源入口。
- 实体系统图片选择器、图片/文件真正发送、传输/投屏/声音进行中跨页、通知操作、DPI/跨显示器及读屏留唯一RD-062。旧业务专项RD条目保留，不以本轮UI检查重新认定硬件成功。

## 限定解耦与设计复查

结论：本次及直接调用链通过。导航/焦点仅归main；peer-context仍拥有唯一目标和不可变快照，摘要回调无反向依赖/新全局状态。peripherals.show不拥有/取消业务，切页不重挂模块；目录旧代际与请求ID、草稿/收件目标回归通过。send_file仅增加可选过滤，权限/文件管道保持原服务。检查了chat/notifications/clipboard/transfer/peripherals及升级测试调用方，没有新增领域→UI依赖或改变协议/持久格式。既有模块轮询/beforeunload继续保留，本轮不重构历史生命周期。

实际应用ios-hig-design的分组层级/可达按钮与焦点、avoid-ai-design的app-component模式（沿手机现有中性底色/系统字体/蓝色操作，删除重复导航和技术面板堆叠，不引入新视觉主题）、widgetkit的设备卡/双列入口/多尺寸优先级，以及activitykit的快照短状态/错误恢复与保留传输终态。没有接入Apple API或重做悬浮胶囊。

## 后续

实现已测并本地提交；RD-062待用户集中真机测试。日常0.2.1两端没有替换。

## main合入与清理

#508固定候选 **23e07fb75fbc1e82ce5ee77b00f441811ae100f0** 从b73d9b8精确快进到main，目标checkout干净、Git操作结束。实际main的156输入LF摘要全部一致；session_protocol.rs只有CRLF/LF差异，无内容变化；升级脚本实际Git blob与候选一致，已保存EXE仍为上述SHA。回执main-integration-508.json，此票不扩大实体证据。

测试进程均已退出，普通PID15516保持。两个自有依赖junction只解除链接，共享.tools/windows/node_modules目标保持；独占task-cache（Cargo/Vite）和desktop-phone-ui-506状态/WebView目录已移除并核对。管理工具归档worktree，附件已archived_worktree，磁盘路径与git worktree登记移除确认，分支/可恢复快照保留。编译前端复制到verified-frontend，验证EXE/截图/日志/摘要/回执等55文件34,084,462字节保留稳定根，清单retained-artifacts.json；具体清理回执cleanup.json。#509仅四文档静态收尾，移除本任务活动登记；不部署/发布/推送。
