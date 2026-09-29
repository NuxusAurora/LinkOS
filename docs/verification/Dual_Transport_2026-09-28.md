# Wi-Fi / 蓝牙双通道 · 2026-09-28

## 实现与验证

独立开关/共存监听、共享身份/信任/单次 QR、手机双地址/Room 1→2、Wi-Fi 优先/可用性回退、认证失败停止、实际通道展示和单会话替换清理。设计/边界见 docs/plans/Dual_Transport.md，维护见 references/transports.md。

- 开始工作树干净；一次只读 SDK adb devices -l 无连接设备。本轮未安装、未启动设备脚本、未执行自动或视觉验收，待用户后续联测。
- 初次 Windows tsc/Vite 通过，cargo check --tests 发现测试 Shared 漏 slots；补齐后 windows-compile 成功。新增组合回归后再编译成功。测试源码编译不表示测试执行。
- 早期 android-build 成功（2m50s）；其后继续修改策略/无障碍及迁移回归，不用早期结果声称最终源码全部通过。
- 构建期间另有胶囊切口任务修改 ChatService/ConnectionIslandDrawable/dynamicisland 等，队列 #9 为其占用。保留并排除其源码，没有操作其设备或释放申请。Windows 采用独立 target。Android 初次 projectsEvaluated 重定向过晚：lint/多数中间产物进入隔离目录，但 packageDebug 仍写入共享 APK 目录；已向用户报告，不能声称未覆盖其产物。改为 beforeProject 设置目录，旧混合缓存出现重复 kapt stub 编译失败；切换全新 android-isolated 输出后重新纯构建。没有删除或恢复其他任务产物；产物精确对应全部并发源码的关系未确认。
- 复查发现 IOException 分类可能把协议错误视为断网；补充 SessionProtocolException、WebSocket 拒绝码/消息超限、无效 UTF-8 与 ProtocolException 的终止分类，并补充 core/适配分类回归源码。初次隔离重试失败是缓存/输出配置问题，不作为功能通过证据。
- 最终 Windows 构建通过：TypeScript/Vite 与 Tauri release（无 bundle）成功，最后一次 Rust release 为 1m16s；本轮 Windows 测试源码先经 cargo check --tests 编译通过，未执行测试。
- 最终 Android beforeProject/全新输出构建成功，1m50s、84 项执行：core:testClasses、assembleDebug、lintDebug、assembleDebugAndroidTest。实际 APK 与测试 APK 均存在于 android-isolated/app/outputs/apk。lint XML：0 errors / 22 warnings / 2 hints；并发 dynamicisland 的 ADJUST_RESIZE/scaledDensity 过时 API、kapt 选项/多 daemon 提示保留，不声称零警告。
- 两份协议及 Room 2 schema JSON 静态解析通过；git diff --check 通过（仅 CRLF→LF 提示）。未执行 core/Rust/前端自动测试、仪器测试、双端运行或视觉验收。

## 最终产物摘要

以下均在忽略目录 `artifacts/dual-transport/`，没有安装或启动。构建含工作树当时的并发 Android 源码，未验证与其他任务当前改动完全一致；源码变化不否定既有编译回执，但不能据此宣称当前全量验收通过。

| 产物（目录内相对路径） | 字节 | SHA-256 |
| --- | ---: | --- |
| windows-target/release/linkos.exe | 12791808 | 27b3922a64507ac52e298d9e8a82d959036a9b925a030a42c284658629e9a86b |
| android-isolated/app/outputs/apk/debug/app-debug.apk | 31394366 | 644cff5712a4c57df76382c3f7479feef287e86e3bdc324f636996069990c994 |
| android-isolated/app/outputs/apk/androidTest/debug/app-debug-androidTest.apk | 894601 | 18ddcd17a8322ea0dc203bc889ac0bfa385519bafc7eda0f2c3f69da3cbe7300 |

## 解耦复查

本轮调用链结构复查通过：TransportPolicy 纯排序；Controller 独占认证/世代/单次回退，适配只提供流和分类；UI 发命令/读快照，Runtime 持有偏好/Room。Rust 两任务分别取消，共享单一信任 owner 和 16 入站名额；Active 只清理自身，业务 guard 退出回执约束替换时序。Chat/Transfer 仍经 SessionExtension/Hub，持久化和认证成功后才挂载；文件写盘错误不触发换路。没有 core→app/UI、RFCOMM→业务/UI 反向依赖。

结构检查不证明实际清理时序、Room 迁移、蓝牙收发或视觉质量。自动/真机未执行，不能声称验收通过。

## 待用户后续联测

RUNBOOK“双通道”矩阵：两端新版本/系统配对/附近权限/测试队列资格，自动回归、Room 升级、单开/双开、关闭当前及备用、错误身份/撤销、双向附件哈希和视觉。最优采用 Wi-Fi 吞吐优先，没有实时测速；蓝牙回退后保持，下次连接再优先 Wi-Fi。中断文件重新发送，消息不自动重发。
