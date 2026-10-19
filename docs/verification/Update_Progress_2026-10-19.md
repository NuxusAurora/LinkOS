# 双端更新进度 · 2026-10-19

实现 `93e19907e222320850c74f4f9e4eeac13e713b20`，基线main `8c6e41284bc38594ca0219629e25a36e4e3964cd`，设计分支codex/update-progress。

手机和电脑的原更新页新增原生横向进度条。下载按实际成功写入/接收字节显示百分比及大小，差分按patch大小，回退完整包从零重新计数；未知总量仅显示已下载量。检查、合成、校验、准备安装使用不定进度，下载就绪表示下载完成，不表示系统安装完成。USB准备/安装仅显示不定进度。失败/最新/终止阶段清活动进度，原系统确认、可信来源、签名校验和Windows空闲安装门槛保留。

## 第一阶段

- #561：前端25、Android core109/双APK/lint、API36五项及浏览器行为通过，但视觉发现自动更新checkbox受全局input宽度影响，整票failed。首次Vite从仓库根启动导致HTTP响应超时，改为既有windows根启动后通过；不归因产品下载服务。首次Rust输出未收回，不据此声称通过。
- #562：局部checkbox修正后，前端25/TS/Vite、core109/双APK/lint 0 errors、API36 `UpdateProgressDeviceTest`两项、`UpdateSettingsDeviceTest`一项及`FileProviderIsolationDeviceTest`两项全部通过。Edge 760×740/360×740的已知/未知总量、重置、就绪/失败/关闭、USB及checkbox检查通过，截图实际查看；Android可访问范围值37%、校验无百分比、就绪100%、错误隐藏通过。截图等待绘制后重拍，避免语义树先于画面的误差。Rust新增HTTP测试缺原Tauri流程的ring provider初始化，127通过/1失败/16忽略，整票failed后清理释放。
- #563：仅修正上述测试初始化和禁用其代理，未变生产路径；最终Rust合计133通过、16个既有依赖真实硬件/包的测试忽略，前端25/TS/Vite再次通过。`cargo build --offline --features tauri/custom-protocol`通过，6项既有警告；实际自建EXE以`--test-instance update-progress-563`启动，认证GET /v1/update返回disabled、downloaded=0、total=null，核对实际EXE SHA并通过原stop-request正常退出0。首次误用custom-protocol短特性名被Cargo拒绝，按现有依赖特性名改正，无源码改动。
- #563逐项核对#562输入，仅desktop_update.rs测试初始化变化；最终Android/前端源码与#562一致，因此复用对应有效构建、模拟器和视觉证据，不把失败整票视为通过。测试进程、AVD、仪器、预览1438和设备上本轮截图均清理后释放。

测试环境：Windows本机/Edge，官方AVD LinkOS_API36、Android 16 API36、emulator-5580。Android两APK/lint使用本设计工作区和共享只读依赖下载/串行Gradle缓存，Cargo独立target；未安装实体手机、未替换日常电脑、未发布新版本或推送Git。开发包版本仍0.2.3/code6，公开同版本包没有进度实现，后续正式发布必须递增版本/code。

## 关键摘要与复跑

- 最终15个实现输入（含一份维护指导）的规范JSON摘要：`eed587a1cff2557f381a823b6e0572e17371ff63011bfb3aac54058f46d43c8f`；后续纯文字交接不改变被测运行内容。
- 其中14个源码/协议/回归输入（剔除Markdown）的规范JSON摘要：`a4b53cb7f68c9fbbbcf19d37bcbeac03f34b64a57f8dca2ecfc51c25da1af99d`，用于main合入后逐文件核对。
- 测试EXE：`c2869eed15e6f44e9a08496ab0b07615fd42541fbfe6546a2bb6238176f9a16c`。
- 测试APK：`76a40b9f7a094d331f5e1749a8b707969bd7bcccd2e7e58c7e9e8c75b8243467`；仪器APK：`265b8188aa237bdc5cdaf075f7c0c729b04e6dd4494e0118872d983ea965d352`。这些是开发测试载荷，不是正式更新包。
- 复跑先按FIFO；Windows用npm test/build及cargo test --offline，构建嵌入前端时使用tauri/custom-protocol；Android用`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`，显式目标运行上述三类仪器。浏览器用windows根Vite服务及`windows/tests/update-progress.check.cjs`，设置LINKOS_UI_URL、LINKOS_UI_OUTPUT、PLAYWRIGHT_MODULE、LINKOS_BROWSER。预览夹具仅用于UI，不代表真实网络更新。

## 解耦复查

通过，范围仅更新服务→快照→两更新页及原本机API。Android辅助流复制仅依赖流/允许谓词/计数回调，AppUpdates独占状态、partial回滚与签名/包检查；Activity只消费快照和原命令。Windows下载回调只更新独立Updates，原Tauri与API共用快照；共享update-progress仅呈现，不反向依赖任一更新器。核对回退、失败、并发偏好更新、Activity销毁和原轮询卸载路径，未新增全局可变状态、监听器或跨功能控制。原Windows自动安装仍依赖业务空闲判断，属于既有必要组合；本轮不重构它。

实际读取ios-hig-design、widgetkit（原生Gauge/横条原则）、activitykit（阶段/终态及过渡）、avoid-ai-design（现有组件局部调整）。落实语义颜色、原生横条、尺寸适配、可访问范围、短状态和等宽数字，不加装饰/说明。Apple专属API不适用于Android/Windows，不给本项目套用iOS平台分数。未覆盖真实读屏、大字体/深色完整矩阵、厂商安装器与NSIS安装/重启；集中见RD-066及原RD-059/060。

## 合入与清理

第一阶段完成后立即提交实现，真机条目RD-066另做文档提交。固定候选合入/实际main检查及最终缓存、原始证据清理结果在收尾时补记。本轮证据根D:/tool/LinkOS/.builds/update-progress-20261019在收尾后不作为长期可用路径。
