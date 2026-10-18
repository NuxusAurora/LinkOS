# 会话所有权与功能故障隔离

2026-10-17追加#456：Bridge独占CameraDirectory生命周期，每次随机ProgramData目录在写图前保护ACL，只有短时授权帧可供LOCAL_SERVICE读取；不放宽或搬迁用户身份/信任目录，多实例按采集隔离，启动失败/停止只删除所属文件与空目录。native帧节流最多一个本地帧间隔，不等待网络、不新增全局worker或反向源锁；实际系统消费者非黑/清理回归通过。源锁修复、音频四包队列边界保持，证据见Media_Output_Recovery_2026-10-17。

2026-10-17实时音频恢复修订第一阶段#449通过：media_bridge.rs用可关闭四包队列区分瞬时积压和持续系统写入停滞；满时淘汰最旧PCM并通过只读audio_dropped_packets暴露计数，不阻塞共享reader，单次写入达到2秒仍失败并复用Hub的stop/独立清理。替代下方历史“任何音频入队Full都终止”的处理，未扩大队列预算。摄像头source初始化传入帧路径，stream启动禁止持自身锁回调源属性；瞬时突发/持续停滞/关闭唤醒及原生实际Start/二维帧/Stop回归通过，实体仍待复测。计划与证据见docs/plans/Media_Output_Recovery.md及外设指导。

2026-10-16整合基线main5cbe14a，实现0026831；当前运行时、分页、主线组合及#328/#330证据见 docs/verification/Feature_Isolation_Integration_2026-10-16.md。以下250ms SessionOwners和65536/60000单包描述仅为历史；当前app沿用main500ms owner集合并增加captureOwners，目录统一4096字节完整信封+next分页，禁止恢复大包例外。

2026-10-07 用户授权修复审查发现的五类耦合。计划 `docs/plans/Feature_Isolation.md`；验收以 `docs/verification/Feature_Isolation_2026-10-07.md` 为准，源码存在不表示已通过。

## 入口和职责

- Android core `SessionOwners.kt` 仅管理所有者与 250ms 最后释放交接；app `LinkApplication.kt` 将 Activity 实例、ChatService 后台开关及 CaptureService 实例接入 PairingController。MainActivity / PeripheralActivity 的 onStart 登记，onStop 释放；系统选择器等待期间保留，结果或销毁释放。采集只有手机确认并成功进入前台服务后登记；停止释放。显式暂停/解绑仍直达控制器，不等交接计时，也不因新所有者而解除暂停。
- Android `TransferController.kt` 的 Engine 独占输入/输出流及 PendingFile，生命周期锁只保护引用、取消与快照/网络发布。create/write/commit/close/discard 在 IO worker。`AndroidFileAccess.kt` 的 discard 可以删除当前任务已经发布但尚未被引擎接受的 MediaStore 记录；不能扩展成清理所有公开文件。旧引擎以 socket/engine 身份阻止新状态及 ACK，断连后返回的创建/保存必须清理。
- Windows `main.rs` 组合 Business 的独立 Arc Hub；业务查询/聊天/文件操作不取得 Sessions 总锁。通道与信任命令保留会话服务所有权。clipboard.tick 和 peripherals.tick 分别在 blocking worker，互不串行等待。
- Windows `peripherals.rs` 在内部锁内预留请求，释放锁后启动可注入的桥接器，返回后重查同一会话和任务仍有效；停止/撤销期间启动结果不能发请求。桥接器退出在独立清理线程，服务停止等待已登记清理线程。媒体帧仅做有界入队，摄像头磁盘 worker 最多积压一帧，满时丢弃过期预览；音频阻塞终止对应采集并发 stop。`media_bridge.rs` 的探测/目录授权 3 秒、ready 8 秒、退出 800ms 后强制停止；不在 Hub / Shared 锁内等待。
- Windows `transfer.rs` 的 file_work 把收件创建、写入和最终保存交给独立 blocking worker，live 仅短暂读取。worker 持有 Receiving / Published 回滚对象，Future 取消后仍负责完成清理；未接受的最终文件必须删除。最终快照发布与短授权检查原子协调，不能把磁盘同步放回此锁。
- `session.rs` 认证后分离 reader / writer；writer 公平复用四个有界业务输出和类型化心跳/撤销控制队列，每次写入 15 秒上限。reader、撤销、通道停止独立驱动。每次正常发送重查信任/会话，撤销回执只由已验证的撤销请求生成；不添加认证绕过或业务重放。
- Android `SessionInbox.kt` 的可关闭背压用于 OkHttp 专用 reader。不能从 UI/main 调用 put。关闭可唤醒等待生产者并保留原因；大小/协议检查先于入队。BluetoothClient 和文件队列暂时繁忙属于 TransportUnavailableException，保留重连/另一通道选择；证书、非法帧仍不可自动回退。
- Windows clipboard-settings / transfer-settings 损坏保留原件，停用对应功能并公开错误；不阻断身份、绑定和聊天。修复/移走原件后显式设置可以恢复，不静默启用。信任/身份持久化失败保持全会话失败关闭；剪贴板偏好保存失败不能污染 Shared 的信任故障状态。

## 修改及验证

1. 生命周期变动核对所有 Activity/Service 调用方、选择器结果与旋转销毁，禁止用一个全局前台 Boolean 代替实例所有权。
2. I/O 变动核对正常提交、取消前/中/后、断连和新会话交接；旧 worker 必须拥有回滚资源，UI 不等待它。OS 操作本身可能不能中止，操作返回后执行清理，不能宣称 OS syscall 已被即时取消。
3. FIFO 下执行 `:core:test`、`:app:assembleDebug`、`:app:lintDebug`、`:app:assembleDebugAndroidTest`，前端测试/构建与 Rust tests/release。回归包括 SessionOwnersTest、SessionInboxTest、TransferControllerTest、slow_bridge_start、blocked_file_work、blocked_writer、optional_settings 与既有 TLS/撤销/文件哈希测试。
4. 运行已有 `android_peripheral_host` + 更新后的 PeripheralBridgeDeviceTest：禁用 ChatService，真实 MainActivity → PeripheralActivity、确认 Camera2 后 HOME、实际 TLS/照片哈希保存和清理。只验证模拟器，OEM 后台、慢物理存储、蓝牙和已安装系统外设留唯一真机清单。
5. 最后对照计划复查调用方向、状态归属和锁顺序，保存命令/票号/源码及产物摘要/证据。不得以“拆文件”或编译成功替代故障隔离结论。
# 大目录响应

- `SessionTextLimits.kt` 统一 Android Wi-Fi 与蓝牙发送边界：普通控制与认证 4096 字节；仅手机到电脑的 `peripheral_listing` 可用完整 65536 字节信封，条目 JSON 60000 字节、最多 50 条。
- `BluetoothFrames.write` 验证相同例外；接收电脑控制仍为 4096 字节。Rust `peripherals::route` 使用 `peripheral_protocol::LISTING_TEXT_BYTES`，其他工具消息仍走 4096 字节上限。
- 契约见 `protocol/peripheral-v1.json`、`bluetooth-session-v1.json`；回归 `SessionTextLimitsTest`、Rust `legal_large_listings_match_bluetooth_contract_and_route_on_both_channels`。模拟器桥接用自身创建的 50 个长文件名核对实际 TLS 列表和连接存活，不扩大目录授权。
- 桥接测试需在清除测试应用数据后授予 CAMERA 和共享存储 app-op；权限拒绝路径由独立 PeripheralDeviceTest 验证。测试结束删除自身目录并恢复 app-op；不要把 adb 退出码 0 当作 JUnit 成功，须检查 `OK` 和无 `FAILURES`。

## 当前证据

第一阶段FIFO #143已通过：core67、Rust48、前端2、设备7、实际Camera2/TLS/生命周期/14791字节目录1及宿主1；lint0错误，两APK与隔离release成功。详见docs/verification/Feature_Isolation_2026-10-07.md。实体蓝牙/OEM、系统外设和图片粘贴仍待唯一真机清单集中验收。
