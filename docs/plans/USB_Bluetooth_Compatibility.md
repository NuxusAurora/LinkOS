# USB 蓝牙适配兼容 · 2026-10-25

用户反馈台式机 USB 外接蓝牙不可用，授权兼容并更新服务器；尚无具体型号或失败码，不能断言个别硬件根因。

## 解耦约定

RFCOMM 系统适配层独占 WinRT 与原生 Winsock 监听、SDP 广播、socket 和有界泵的生命周期；session 只接收类型化连接并沿用原 16 名额、引导、TLS 1.3、SPKI 固定与认证路由。UI、业务 Hub、手机协议和持久身份不新增适配器策略。原生通道仅在 WinRT 启动失败后使用，失败保留两个阶段错误码。所有失败/停止/队列溢出必须释放本模块资源，禁止切换系统无线电、削弱认证或自动重绑。

## 实施与边界

1. 保留原 WinRT 通道，错误保留 HRESULT；提供统一连接/桥接所有权。
2. 增加经典 Windows API 枚举和原生 RFCOMM 后备。只在枚举到唯一有效经典无线电时发布其真实地址；多个无线电且 WinRT 失败时明确拒绝歧义，不能猜测 SDP 实际所属或误报外接适配器。Microsoft 蓝牙栈之外驱动与 BLE-only 接收器不能承诺支持。
3. 原生 listener 强制 SO_BTH_AUTHENTICATE 和 SO_BTH_ENCRYPT，保留原 UUID，动态 RFCOMM channel 与 SDP；非阻塞有界收发、部分发送、停止/失败清理。
4. 定向自动回归验证后备策略、错误、真实 Windows socket 桥双向大数据/背压/断开/销毁；纯 socket 测试不等于真实 Bluetooth。
5. 0.2.24/code27 同签完整/差分包、必要更新回归及 API36 更新检查后，提交实现、登记实体矩阵、FIFO 快进 main；沿用原发布器及锁发布，核验双平台公告与下载摘要。

## 第一/二阶段

阶段结果集中 docs/verification/USB_Bluetooth_Compatibility_2026-10-25.md。真实 USB 型号/驱动、系统配对、SDP、TLS、聊天/文件、插拔重启与多适配器场景统一列入 Real_Device_Pending；不以模拟器或 TCP 代替实体通过。
