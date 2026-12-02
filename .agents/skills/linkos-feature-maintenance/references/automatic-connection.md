2026-10-28软总线首版覆盖下文固定5秒/总是Wi-Fi优先的旧策略：见[软总线维护](softbus-core.md)。近期失败地址30秒降序、每设备5/10/20/30秒退避、网络提示提前重试；安全阻止和已连会话保持。

# 自动连接与界面精简

2026-10-20正式启动环境固定、profile锁与开机延迟Wi-Fi恢复见[桌面运行时](desktop-runtime.md)。启动无地址时等待网络并在地址出现后恢复一次；用户关闭、身份/存储错误和蓝牙失败不进无界重试。下文旧“无地址只能手动重开”已由此替代，阶段/限制以专项验证为准。

2026-10-18启动/换网增强：合并唤醒、只调度不清除暂停/身份失败，系统boot/package-replaced与START_STICKY、正式用户安装的Windows后台自启动见[自动体验指导](automatic-experience.md)。既有身份/通道/撤销约束保持；物理靠近与OEM仍须本轮实际验收。

2026-10-07 会话所有权、慢操作/锁、合法拥塞与可选配置故障隔离更新见 [专项维护指导](feature-isolation.md)。本功能修改需核对其中对应入口、取消约束和回归；当前证据以 Feature_Isolation_2026-10-07 验证文档为准。

用户授权及解耦约定：`docs/plans/Simplify_Connection.md`。本轮删除独立附近发现功能；首次绑定仍扫码，系统蓝牙配对不是 LinkOS 信任。附近意指已保存通道可达，不宣称精确距离感知或实现了 mDNS。

## 状态与入口

- Android core `PairingController.kt`：默认自动策略，`setAutomaticActive` 由 app 生命周期启停；每轮完成后等待5秒再试，串行尝试已保存且通道允许的设备，按 lastSeen 排序并轮转。连接后不另起轮询连接，不抢占已连接设备。
- 只有 TransportUnavailableException、发凭据前超时可自动重试；身份/协议/存储/未知错误、auth 后超时和 revoked 阻止该设备自动重试。本轮没有修改签名/TLS/Room/线协议。明确重试设备或恢复自动连接才清除相应阻止；UI message 不是策略输入。
- `disconnect` 表示用户暂停，跨前后台切换保留到本进程结束；内部 `closeConnection` 仅做代数/任务/扩展/Socket清理，不改变暂停意图。双通道关闭没有候选；解绑先阻止重试，不能在删除期间抢连。文件和消息不自动重发。
- app `LinkApplication.kt::LinkRuntime` 组合前台/后台服务状态；`MainActivity` 维护前台及选择器保留，`ChatService` 启动/销毁报告资源所有权。通知停止连接明确暂停；服务意外销毁时若前台仍可见，前台接管。扫码前暂停，取消恢复原自动状态；成功扫码使用原安全流程。
- Windows `connection_settings.rs` 保存 `connection-settings.json` 的 wifi/bluetooth/ip；缺省开启两通道，关闭偏好跨重启保留。使用现有 atomic_write，损坏失败关闭，不把损坏当默认。`main.rs` setup 启动恢复，`SessionService::restore_channels/remember_channels` 处理状态；关闭应用只清理 listener 不覆盖偏好。启动无地址/不支持蓝牙报错，可在连接设置重开；不后台无限尝试恢复电脑无线电。地址优先用保存且仍在本机的地址，否则当前候选首项；换网后手机可能需要更新地址，蓝牙已保存时仍可用。

## 界面与移除项

- 两端聊天删除重复“自动连接”按钮及教程式空态；保留消息/文件、草稿、发送状态、错误、连接入口及后台设置。
- Android DeviceManagementScreen 显示本机和各台设备状态、重连及暂停/恢复。地址、名称与解绑在每台设备详情，PairingScreen 处理扫码、数字码和二维码。Compose 仅读状态和发命令，认证及链路生命周期由 PairingController / MeshLinks 持有。
- Windows main/pairing/modules：删除宣传副标题、Sprint/英文编号、附近广播面板及定时查询；设备优先，添加手机按需显示二维码，设置采用现有t-acc（aria/inert/减少动态效果），身份/解绑在详情。连接状态来自后端，二维码过期/消费/错误及时隐藏。
- 已删除 app `ui/DiscoveryScreen.kt`、`discovery/DiscoveryViewModel.kt`、`bluetooth/AndroidBleScanner.kt`、Windows `bluetooth.rs` 和相关 Tauri 广播命令；Android 不再申请 BLUETOOTH_SCAN。`protocol/discovery-v1.json`、两端纯编解码及core DiscoveryController/测试只保留历史兼容资料，没有运行时入口；不要重新挂回UI。

## 更新与验证

修改策略扩展 PairingControllerTest：临时离线后重试、已连接断网、暂停/恢复/前后台、无设备/解绑/双关、身份失败、auth后不确定、写盘失败、撤销、多设备串行。禁止从名称/RSSI建立信任；不能把测试替身注入正式UI。

Windows设置修改运行 connection_settings 测试和原TLS/session回归，验证关闭设置重启不重开、启动错误真实可见，界面设置仍能恢复通道。两端构建/自动及API36导航草稿按FIFO；实体BLE/RFCOMM靠近/远离、厂商后台、换网、扫码和文件实际发送在唯一真机清单集中验收。

技能实际应用：avoid-ai-design去掉模板化说明/标签；ios-hig-design采用系统字、语义色/操作区；widgetkit设备名与状态优先，详情按需展开；activitykit使用真实连接/暂停/失败状态，不用显示层定时器控制连接；transitions-dev沿用21-accordion的折叠与可访问性。证据见 `docs/verification/Simplify_Connection_2026-09-28.md`；未测项目不得凭构建扩展为通过。


2026-10-12原绑定恢复在Wi-Fi开启时先查找固定编号的新路由，失败回退保存端点；空路由须退出busy后允许重试，身份/协议失败仍阻止自动重试。已连蓝牙不被抢占，显式暂停/通道关闭和取消继续有效。入口与7b915ca/#234证据见[可信设备指导](trusted-device-discovery.md)，RD-045真实切网/OEM待测；旧版仅缓存地址的说明作为基线。

2026-10-12后续#253通过新本机API观察前台Wi-Fi/热点认证及消息，两端记录各1条；用户开启后台、Home+ChatService运行后切热点超过110秒未恢复，完整网络范围failed。STA/热点并存的发现接口选择是待验证缺口，尚非已确证唯一根因；后续修复需保留TLS/pin/签名/暂停/撤销及生命周期边界。准确部署、计时/异常/清理见[本轮记录](../../../../docs/verification/Desktop_Local_API_2026-10-12.md)，实时状态只维护RD-045/046。

2026-10-12后台发现出口修复：入口TrustedDiscoveryRoutes.kt/TrustedDeviceClient.kt，保持Controller重试/暂停/认证/存储唯一归属；维护与实测边界见[可信发现指导](trusted-device-discovery.md)，第一阶段与失败记录集中Seamless_Network_Recovery_2026-10-12，真实后台复测待RD-045/046。
