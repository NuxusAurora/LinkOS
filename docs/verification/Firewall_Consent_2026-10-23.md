# Windows 防火墙授权 · 2026-10-23

## 实现与范围

实现`a51f5bce0d68f02150d9221afd0b90cde6ec8384`。基线main `0b63f315f2eb47e14540adb011c7c51007a53ecb`，独立`codex/firewall-consent`。连接设置增加只读检查/重新检查及授权按钮；原生Yes/No确认、Windows UAC后，仅当前EXE的TCP53317/UDP53318入站、本地子网、专用/公用网络。复用同一服务的GET /v1/firewall及POST /v1/firewall/allow（严格空对象）。不修改蓝牙、域策略、其他规则或防火墙开关；固定Windows系统目录获取PowerShell，不依赖环境变量。完整边界及复跑入口集中[维护指导](../../.agents/skills/linkos-feature-maintenance/references/firewall.md)。

## 第一阶段：Windows 本机隔离与自动验证

本轮是Windows平台功能；使用本机Windows PowerShell 5.1真实COM、Edge headless与独立test-instance，不运行不相关Android AVD，也不将此称为Android或Windows虚拟机测试。

- #962失败：Node36与TS/Vite通过，Rust221通过/1失败/22忽略；新授权路由经空struct意外接受JSON数组[]。已改用空Map严格解析。初始界面夹具缺实际phone-shell规则导致43px检查失败，修正夹具后继续。
- #963：Node36、TS/Vite、Rust223通过/22按既有硬件/签名/夹具条件忽略；防火墙6项涵盖固定范围/路径引用、短期helper参数、test-instance拒绝、两脚本解析、真实只读COM、真实FWRule setter干跑（替换唯一持久Add调用，不写入规则）。HTTP严格空对象与端口/程序/脚本/数组/null拒绝通过。完整嵌入EXE和实际认证HTTP的GET快照、授权409（测试实例）、任意端口400及合作退出/清单删除通过。Edge自动状态检查通过，但人工视觉发现深色悬停对比与connection模式隐藏旧类名，整票按失败释放。
- #964最终通过：只改独立firewall.css及前端操作区类名、夹具/对应断言；复用未变#963后端223/22忽略与Node36。`npm run build`通过；`cargo build --manifest-path windows/src-tauri/Cargo.toml --bin linkos --features tauri/custom-protocol`生成完整嵌入前端的debug EXE。Edge `windows/tests/firewall.check.cjs`通过未配置/配置/受限/关闭/失败、等待禁用、取消后重检、connection选择器下按钮可见、760px浅色及360px深色悬停/44px/无横向溢出；两截图实际检查通过。最终EXE实例`firewall-consent-964`实际GET四字段、测试实例POST空对象409且无弹窗、任意端口400及合作退出/API清单删除通过。原#963实例也已退出；全部自有Vite/EXE与端口释放。

命令环境：`CARGO_HOME=D:/tool/LinkOS/.tools/cargo`、`RUSTUP_HOME=D:/tool/LinkOS/.tools/rustup`、本worktree独占`.task-cache/cargo-target`、共享windows/node_modules junction（Vite依赖缓存实际随junction写入共享node_modules/.vite，本轮无并发Vite；该共享缓存保留，不声称完全缓存隔离）；Edge使用系统已装路径，Playwright来自当前工作依赖。没有写入真实防火墙规则、没有安装日常EXE或修改手机。

最终EXE SHA256 `872fdf5ddc87d32f56307a4f518553abcba4da604ebbe16aff9c0de999f32d20`，38760448字节。14项本轮运行/契约/测试输入按路径排序、CRLF→LF规范化后各SHA256的紧凑JSON聚合SHA256：`b2dfd172db2968a2b86908c5a30f0ca9cddfc287a881fea3e0ecc3a71004e039`。清单如下，合后对同一组输入复核，不将换行转换当源码改变：

- `windows/src-tauri/Cargo.toml`: `756cc34149b3e9002c68954f5537460336b032dd3772579cee88fb413e475648`
- `windows/src-tauri/src/firewall.rs`: `cfbf75cfe008a2c40160145f4da0e4dda7bb25265569e8ba73a63f761b764dd7`
- `windows/src-tauri/src/main.rs`: `081643fd862efa57f75ec455a5161d45f46d5e0ec6c05dc1ab3af6c284258f39`
- `windows/src-tauri/src/desktop_control.rs`: `ade109c54059a3f9b647e76679836dcc9b3f25cb8a089cf616a6d01161a03e81`
- `windows/src-tauri/src/local_api.rs`: `302754e623aa6c3b6f15ec36c38342dd491e91d70e0a94012cc79ef18b8f6d0b`
- `windows/src-tauri/src/local_api_tests.rs`: `960d6e7254ec0ad81efb82de91c973a0a0773a73639a4692e392e88c0e572a46`
- `windows/src/firewall.ts`: `3de756d9fd5b841421bd55b230f7355e0be1ddf33f2e49b01fdef816956ca8bf`
- `windows/src/firewall.css`: `c85588ae925ee212a7162720b48a9410074f346ea09b99adf9791a6a7c32e16a`
- `windows/src/pairing.ts`: `0b31cf5d6f53aa02c0afffef883d3e195e9fe00837a6a19050334c27d6e5314b`
- `windows/tests/firewall-preview.html`: `4f7db2c18588f4eda8c1ede7194eb97fcb27f6da8a679a2b927a550921a5b5b0`
- `windows/tests/firewall-preview.ts`: `75127041d03db77cb27ecb55a425b5d3b0d99d411f80e1f5ddebc34eaf2531eb`
- `windows/tests/firewall.check.cjs`: `2c8bbcb47e99c4d3e5c2a2dd97bb895c5e35d61cd35a63eea3ca13cb826de3f1`
- `protocol/desktop-api-v1.json`: `a0ca6aa261784513ab58fa70dae54fad0a6239e2361c53a20e1e3e5ab05e30f5`
- `scripts/desktop-api.py`: `daca3565667fd09ddbd710d786271d31b5a7a41e00facba14e2b32f7a8064a29`

## 解耦复核

通过（限本轮及直接调用链）：firewall.rs拥有规则/子进程/授权防重，不反向依赖UI、Sessions或信任；UI及HTTP经同一status/allow服务，无第二份配置状态。main.rs仅组合和固定helper入口；测试实例在原生确认之前拒绝。原子guard由阻塞worker持有，HTTP超时不提前解锁；90秒过期helper拒绝迟到执行，15秒子进程与120秒外层边界配合kill/wait/join。失败/部分配置只返回未知或重新检查，配置快照不证明有效连通。保留项：系统COM、RFD确认、Windows UAC为必要适配依赖，无跨业务新耦合。

UI实际使用ios-hig-design的层级/44px/系统确认/状态反馈及avoid-ai-design的局部保留设计系统，不新增装饰卡片。局部检查8/10（深浅/窄屏/键盘焦点与状态已实现）；原生高DPI、读屏和真实UAC视觉待集中，Apple API评分项不适用。未应用widget/activity技能：本轮未改设备卡、小球或胶囊。

## 第二阶段与限制

实际普通实例原生确认的接受/拒绝、UAC接受/取消/超时、真实规则添加/重授权/部分失败、企业/第三方防火墙、手机LAN发现/连接及蓝牙独立性均未执行，统一登记RD-093，待用户集中真机测试。当前机器只读结果profiles=4（公用）、防火墙开启、configured=false、restricted=false。Windows系统蓝牙配对不授予LAN放行；代码restore_channels_at在Wi-Fi失败后仍尝试RFCOMM，无本轮蓝牙连接实测。

## 合入与清理

实现a51f5bc、真机登记62d348a、清理fd5253a已本地提交；#965将固定候选fd5253aa0faab3114ef81e3a439334875c68b2c1从0b63f315f2eb47e14540adb011c7c51007a53ecb精确快进main，合后14项规范化摘要与被测候选一致、两工作区干净，合入票已释放。未发布、未替换日常、未推送。第一阶段结束且无活动依赖后，实际删除独占.task-cache、windows/dist、两个已stopped且API清单不存在的测试profile：5612文件、7,019,864,568逻辑字节，精确路径均已不存在；未测量文件系统实际净释放量。自有node_modules junction已解除，共享目标与缓存保留。PowerShell5删除junction报NullReferenceException，改用当前pwsh原生Remove-Item后核对无junction且共享目录存在。原始EXE/截图/日志/清单已不可用，仅本记录保留摘要；源测试脚本保留。管理archive_worktree返回“The task's primary checkout cannot be removed.”，未归档；不绕过保护或手工删除。源码worktree C:/Users/jacky/.codex/worktrees/firewall-consent/LinkOS与已合入分支保留，缓存/安装包/原始证据已清理，无活动测试或依赖进程。后续仅在应用不再将其视为primary且无依赖时由管理工具归档。#966仅两文档静态收尾，不追加业务测试。
