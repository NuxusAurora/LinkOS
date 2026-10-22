# Explorer 右键发送验证

## 当前状态

主体实现 `029bbd80de7be48c05da640e0619b96b6c7c9f14`，起点 `7481d3f3762efb7cf1f46376c1c876efc2e085a5`，分支 `codex/shell-send`。第一阶段已通过下述范围；下一步同步最新main/集成复验，再排队合入。未安装日常、发布或推送；真实菜单/手机/DPI/安装卸载集中RD-085。

## 已测和输入

环境为Windows11企业版10.0.26300/build26300、系统Edge和Tauri嵌入WebView，显式唯一test-instance。本轮无Android生产改动，未启动AVD或操作真实手机。

- #768：Node31、TS/Vite、Rust library10+main180通过，20项既有设备测试忽略；完整custom-protocol EXE及实际嵌入WebView/native15通过。覆盖真实Shell IDataObject/Factory多选/中文空格/COPY、严格路由/DPAPI、一次确认/固定目标、独占取消/断线停止、槽位失败、广播溢出后终态保留。
- #771：Node31/Rust190/TS/Vite/完整EXE再次通过。#775相对它仅CSS变化，158项输入逐项核对，Node/Rust证据继续适用。
- #775：Edge21全部通过，覆盖1060/320px确认框、长名省略、焦点、目标固定/断线不回退、取消/关闭/Escape、终态、开关和stale提示；TS/Vite/同源完整EXE通过。native15再次通过：冷启多选暂存、热转交复用PID/身份、离线失败无回退、取消清除。浏览器/Vite/EXE结束，实例stopped、API描述符移除后释放票。
- #775源码158项CRLF→LF摘要 `5422d1aba87420cddc1a1f13ffced97bfcbba3c4da55c1a8c600d6cbd68b1ac5`；实际EXE SHA256 `2420bbd0b17d4c6070c7f5cc76ee3cf8b6402258c0767350652d93ea2dab96d8`，编译版本0.2.11，尚不代表最新main集成版。

配方：npm test/build、cargo test --offline、cargo build --bin linkos --features tauri/custom-protocol --offline；独立target，DEV/TEST_DEBUG=0，Vite/Playwright缓存与输出独立。复跑脚本见维护指导，夹具不算手机实收。

## 失败与修正

#757只登记workbook并提交7481d3f；#766等待期间静态发现tracked预留前失败可能缺少本ID终态，主动撤票，补原连接live/有界快照及回归。#768/#771均如实failed：旧全局li>span的圆圈/grid和place-items污染文件行，计算样式定位后两次修正，#775通过。Vite首次预扫描相对input路径错误，改独立configFile=false和单夹具入口。首次纯编译配方被PowerShell5 stderr/Stop中止，调整退出判定后通过，不算测试证据。

## 解耦和界面

限定解耦复核通过：Shell只输出选择，注册只管理自己HKCU/偏好；launch只做参数和认证转交，desktop_runtime/身份前单实例保持；批次只拥有内存路径/固定目标/取消/结果，transfer仍唯一拥有可信连接/字节协议。Engine写单条tracked快照，Handle只读并释放自己token，终态不被后续任务覆盖；UI仅命令/快照，dispose解除订阅/轮询。main/commands为必要组合层，系统适配器不反向依赖UI；镜像既有广播消费保留。

实际读取HIG/components、avoid-ai-design、WidgetKit/design patterns和advanced、ActivityKit/progress patterns；确认框落实主次操作、44px触区、灰白蓝token、紧凑层级、窄窗/长名、原生progress与文字终态/stale。Apple原生API不适用。集成阶段补查窄屏设置开关flex-basis及暗色对比度，不把这些算入本次浅色确认框21项通过。

## 后续与保留

保留双方历史同步最新main，合并媒体发送/更新确认交集，完成视觉补项和集成复验，再更新RD-085并另领合入票。真实Explorer菜单/跨进程COM激活/实际收件/DPI/升级卸载待集中。原始证据、缓存及测试profile暂供集成，交付后按规则清理并在此记录结果。
