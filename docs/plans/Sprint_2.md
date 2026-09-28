# Sprint 2 · 绑定与安全会话

2026-09-28 用户授权实施。沿用 V1 规格；Sprint 3–6 不在本轮范围。

## 交付与选择

- Windows 用户开启局域网服务，再生成有效期 120 秒的二维码。二维码只在本机界面显示，停止服务、重新生成、成功绑定后立即失效。
- 二维码包含版本、公开电脑名称、SPKI SHA-256 指纹（也是永久 device_id）、IPv4 WSS 地址、256 位随机令牌、Unix 秒过期时间。只接受直接 IP 地址，禁止重定向、用户信息、查询串及任意路径。
- Windows 使用 rustls TLS 1.3，仅 TLS_AES_256_GCM_SHA384；P-256 身份密钥由 DPAPI 当前用户保护。每次服务启动生成带当前 IP SAN 的自签证书，身份公钥保持稳定。Android 必须校验固定公钥、自签名、有效期与地址 SAN，不采用信任所有证书/主机名的回调。
- TLS CertificateVerify 证明电脑持有私钥；手机用 Android Keystore P-256 对服务端随机挑战和绑定上下文签名。重连必须验证已保存身份与新挑战；BLE 数据完全不参与信任决策。
- 仅提供前台会话；手机退后台断开，返回后可点击已绑定设备重连。已知地址用于重连；地址改变可手动更新局域网 IP，仍固定原公钥。mDNS 后续实施。
- 双端均提供撤销绑定。Windows 立即关闭该设备所有连接；手机本地删除时立即关闭，在线时先发送已认证撤销请求。离线删除明确提示电脑端还需移除。
- Room 保存电脑公开身份、名称、地址、last_seen；Windows trusted_devices.json 保存手机公开身份和空业务授权策略。文件损坏、私钥丢失时失败关闭，不静默重建身份或清空信任。

## 解耦约定

- `protocol/pairing-v1.json` 拥有版本、字段、签名转录及跨语言向量。Rust `session_protocol.rs` / Kotlin core `PairingProtocol.kt` 做纯校验和签名转录，不依赖 UI、BLE 或系统存储。
- Windows `identity.rs` 负责 DPAPI/证书；`trust.rs` 负责校验及原子持久化；`session.rs` 拥有 listener、令牌、连接、撤销和停止资源。Tauri 仅组合依赖、执行命令并返回只读快照。
- Android `PairingClient` 负责固定身份 TLS/WebSocket；Keystore 与 Room 是系统适配器；`PairingViewModel` 组合生命周期与异步工作，UI 只读 StateFlow。发现 Controller 不被借作网络控制器。
- 服务停止取消并等待连接任务；连接总数、消息长度、认证超时受限。签名验证后在同一锁内消费令牌和保存信任，阻止并发复用。失败不进入已认证状态。
- UI 不展示令牌文本、不记录认证消息；二维码过期清除。任何持久化失败均明确报错。业务授权始终为空。

## 实施顺序

1. 固化共享协议、严格输入校验与跨语言测试。
2. 实现 Windows 身份、原子信任存储、限流 WSS 和会话状态；测试过期/复用/重放/撤销/损坏失败。
3. 实现 Android Keystore、Room、固定身份 TLS、二维码扫描和已绑定设备 UI。
4. Windows UI 增加局域网服务、二维码、可信设备与解绑；沿用现有视觉风格。
5. 构建两端并进行协议互通、真机扫码与生命周期验证；逐项记录已测/未测。
6. 按最终调用链复查依赖和清理路径，更新 RUNBOOK/HANDOFF/验证记录，检查 staged diff 并本地提交。

## 验收

- TLS 1.2、错误指纹、非法/过期二维码、已消费令牌、未知重连设备、错误签名和旧挑战全部拒绝。
- 成功绑定才写可信记录；重启可恢复；不从损坏文件恢复为空白信任。
- 解绑关闭现存连接，旧身份无法以重连方式恢复；重新扫码需新二维码。
- BLE 测试保留；不会因为网络状态改变而授予后续文件/剪贴板/远控权限。
- 两端构建、单元测试、Android lint、真实运行与视觉检查分别记录，不以构建替代真机。

## 依据

- https://docs.rs/rustls/0.23.41/rustls/crypto/struct.CryptoProvider.html
- https://developer.android.com/privacy-and-security/keystore
- https://developer.android.com/training/data-storage/room
- https://square.github.io/okhttp/features/https/
