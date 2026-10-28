# LinkOS 软总线核心

2026-10-28 用户授权本应用手机/电脑自动选路与断线恢复；设计见 `docs/plans/SoftBus_Core.md`。这是复用现有可信会话的首版，不宣称OpenHarmony互通或业务无损迁移。

## 入口与边界

- `android/core/.../SoftBusCore.kt`：可注入单调时钟，进程内按设备记录5/10/20/30秒恢复退避、按身份+地址记录30秒失败降序；候选去重，近期失败地址排后，其余Wi-Fi优先。全部候选失败仍可尝试，不把健康记录当信任。
- `PairingController.kt`：唯一拥有绑定/认证、暂停、安全失败阻止、自动循环、单会话及代次取消。自动循环跳过尚未到期的设备，多设备按既有轮转；网络提示最多每秒一次提前到期/重评地址，不清除暂停或身份/协议阻止。显式重试清理对应设备恢复记录，恢复自动连接/策略变更重置记录。
- `android/app/.../pairing/AutomaticConnection.kt`：网络可达/丢失/IP属性变化提交同一提示，系统适配不决定路由。不改变权限、无线电或启动系统配对。
- Windows 复用 `session.rs` Wi-Fi/RFCOMM listener、相同认证/业务 Hub 与有界替换清理；首版不更改线上帧或Rust实现，不需要新消息协商。协议 `pairing-v1.json/routing` 记录本地恢复策略，其余原向量和解析保留。
- 应用生命周期停止/显式断开/解绑取消原连接工作；后台延时由现有协程作用域拥有。已连接会话不探速、不主动抢占；身份/协议/存储/未知错误、发凭据后不确定状态继续停止该设备恢复。文件/消息/控制均不自动重放，业务扩展继续处理原断开通知。

## 更新步骤及验证

策略变动先更新SoftBusCoreTest与控制器软总线回归；测试注入调度器单调时间，不以墙钟模拟退避。保持 `now` 为PairingController最后一个参数，原调用者尾随lambda仍是协议秒时钟。读直接调用方/自动循环/代次取消，检查网络提示不清安全阻止、两实例状态隔离及设备遗忘。

先FIFO：`:core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`；官方API36/emulator-5580运行SoftBusDeviceTest及原PinnedTrustDeviceTest、TransportFailureDeviceTest、TrustMigrationDeviceTest。SoftBusDeviceTest只验证原生协程调度和取消，不冒充蓝牙或实际在线设备。真实热点换网/桌面重启/RFCOMM/OEM后台及真实业务重新可用登记唯一真机清单。

当前结果以 `docs/verification/SoftBus_Core_2026-10-28.md` 为准；未执行项不能标记通过。文件续传、消息去重重发、多路并发、无损链路切换均未实现。
