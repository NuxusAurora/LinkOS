# 功能隔离分支同步复验（2026-10-16）

原分支实现f5aaa6f/记录7b245da，从最新main `5cbe14abaf03f40d5309b0a8c08c8d9b82d0873b` 执行merge --no-commit --no-ff；验证后合并实现提交 `0026831`。没有操作通知同步原工作区、缓存、部署或票据，保留main已有通知模块及其协议和操作校验。

## 逐项整合与边界

- Android沿用main按实例的foregroundOwners及500ms最后退出交接，新增采集服务实例集合；投屏、音频、通知启用的既有连接保持条件不变。系统选择器结果、销毁和权限等待释放对应Activity所有权，采集仅在系统确认进入前台服务后持有，停止销毁释放。
- 保留独立文件I/O worker、迟到资源回滚、有界SessionInbox背压和可恢复运输故障分类；未扩大信任、目录或手机写回权限。可选剪贴板设置错误不污染全会话信任故障；通知/身份/信任持久化保留main失败关闭行为。
- Windows独立Business Hub供文件/聊天/剪贴板/外设查询和阻塞命令使用；clipboard/peripherals tick分开blocking worker。保留main本机API、应用升级、投屏、共享音频和通知组合。认证通道reader/writer分离，所有新增main输出都进入公平writer；音频/视频/通知发送继续2秒限时，其余有界15秒，撤销仍重查授权并用类型化回执。
- main的4096字节完整目录信封与分页优先于旧分支65536/60000例外。两端契约、SessionTextLimits和Wi-Fi/蓝牙拒绝测试已统一；实际桥接按next偏移收齐50个长文件名，单页不超过边界。旧大页协议描述及#143的14791字节单包仅是历史证据。

限定解耦复查通过：检查上述入口、直接调用方、状态/锁归属和取消/断连/销毁路径；操作系统I/O本身不可立即取消，但worker完成后负责原任务资源回滚。没有新增UI→平台内部状态反向依赖。Android运行时采用主线owner集合，原SessionOwners纯core类仅保留其隔离回归，不将其250ms策略声称为当前app运行策略。

## 第一阶段

稳定输入和产物/日志位于 `D:/tool/LinkOS/.builds/integrate-feature-isolation-20261016`。`source-330.json`与复验后324份非Markdown输入原始SHA均一致。提交前仅去掉peripheral_protocol.rs末尾多余空行，内容rstrip后相同，静态diff检查通过；此空白规范化不改变测试有效输入。

| 票号 | 命令及实际结果 |
| --- | --- |
| #327 failed | 前端15/build及core通过；Android漏适配旧activityStarted编译失败。静态检查又发现旧大页夹具和漏合并clipboard tick；停止自己的Rust编译树、关闭AVD，释放后修正。 |
| #328 failed | core98、两APK、lint0错误通过；API36外设/证书/运输分类7项在系统SystemUI ANR弹窗关闭后同源重跑通过。保存截图basic-failure.png。Rust因clipboard_status漏Tauri标注失败，结束并释放后修复。 |
| #330 passed | 取得active/ready后重跑npm test15及tsc/Vite；cargo test --offline：库5、主程序103通过，10专用测试按配置忽略；cargo build调试EXE成功。Android及契约/仪器源码与#328逐项相同，复用98项/两APK/lint0，并在新AVD轮次重跑7项通过。实际android_peripheral_host与PeripheralBridgeDeviceTest均1项通过：真实TLS、用户确认路径、Camera2拍照/文件校验、50长名多页/伪条目拒绝、页面/旋转/选择器/HOME及信任删除。 |

#330最初request返回waiting时曾误启动运行命令，已立即停止自有4进程树，不计该输出为通过证据；保留该事实。重新poll取得资格后才执行上述完整Windows重跑及设备链路，运行入口已加入票号/owner/active/ready检查。外部编排曾因Cargo查找路径及adb shell引号错误在主链路开始前退出；修正为绝对Cargo路径及显式run-as shell命令后完整链路通过，无产品源码变化。

环境为官方LinkOS_API36_B / emulator-5582、Android16/API36 AOSP；每轮ADB显式目标。使用-read-only临时写层，基础镜像qcow2大小及修改时间前后无变化；测试仅清除临时层内测试包。结束宿主、reverse、临时QR和AVD均清理，无生产EXE/真实手机安装、无驱动或系统剪贴板操作。产物为独立APK/测试APK和调试EXE，非日常发行部署。

## 第二阶段及合入

实现0026831及后续只文档候选按唯一Real_Device_Pending清单登记原功能隔离RD-044/045子范围；实体存储/OEM/蓝牙、设备外设/真实剪贴板以及共用会话所影响的投屏、音频、通知正常/异常路径待用户集中真机测试。既有旧版本通过证据保持历史，不自动覆盖本候选。尚未执行新的真机或完整视觉验收。main合入使用另领FIFO固定候选快进，合入后核对候选及相关源码，记录回执，不推送。
