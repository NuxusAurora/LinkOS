# 五位数字密码绑定维护

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

用户于 2026-09-29 授权：电脑给出 5 位数字密码，手机在相同 Wi-Fi / 系统已配对蓝牙环境输入可绑定，保留扫码。计划 `docs/plans/Pairing_Key.md`，证据 `docs/verification/Pairing_Key_2026-09-29.md`，硬件状态以唯一 `Real_Device_Pending.md` 为准。

## 源码与依赖边界

| 层 | 入口与拥有者 |
| --- | --- |
| 纯密码协议 | Rust `windows/src-tauri/src/pairing_key.rs`；Kotlin core `PairingKeyProtocol.kt`；共享 `protocol/pairing-v1.json` 的 key_pairing/key_vector/spake2_rfc_vector |
| 电脑生命周期 | session.rs 的 SessionService 拥有 UDP/RFCOMM；Shared 拥有唯一 Ticket、尝试额度、pending；Tauri 返回 QrDisplay/SessionSnapshot |
| 手机适配 | app pairing/PairingKeyClient.kt 实现 core PairingKeyResolver；只访问网络/系统已配对设备，不写信任、不依赖 Compose |
| 手机状态 | PairingController.pairKey / lookupJob / generation，解析后进入原 connect→pin→签名→ready→持久化→connected |
| UI/组合 | PairingScreen.onKey/临时数字草稿；MainActivity、LinkApplication 注入 resolver；Windows pairing.ts/style.css 读快照、显示密码/截止时间 |
| 开发工具 | scripts/generate-key-vector.mjs、dev.ps1 key-host、pairing-key-device-test.ps1；core/Rust/UI/PairingKeyDeviceTest |

Android 只用 Bouncy Castle 轻量 P-256 API，不注册全局安全 Provider，不改变 TLS。Rust p256/ring 保持纯协议。密码模块不导入聊天/文件/数据库/UI；Room schema、Keystore alias、DPAPI 和原 TLS pin 保持。

## 必须保留的契约与状态

- 密码是字符串，均匀随机 00000–99999，保留前导 0；禁止转整数、固定生产密码或持久化/日志记录。输入只接受 ASCII 5 位，协议允许外围 ASCII 空格。
- RFC 9382 SPAKE2 P256/SHA256/HKDF/HMAC，M/N 点、角色/nonce 转录、LE64 字段长度、w32 大端、PBKDF2(10000,40 bytes) 模阶、双向确认与向量不可单边修改。公共 key_probe 无身份/密码；每个候选新 x，单播 start/challenge/finish/offer。禁止短密码 HMAC/普通密码校验，以免离线枚举。
- Ke 的 AES-128-GCM 只加密原 QR，12 字节新 IV、nonce AAD；之后仍 TLS 1.3/AES-256-GCM/SPKI pin/手机持钥证明。查询不写信任、不消费 token，原认证成功在同一 Shared 锁内原子消费。
- 120 秒单调+墙钟有效期。QR/密码同票据；重新生成、认证消费、停止、撤销、监听拓扑变化同时清除。最多 5 个合法新 start，正确查询也计数；重复同源同文 start 幂等；pending 10 秒，与 UDP peer / 单条 RFCOMM 连接绑定。失败 finish 删除 pending。额度耗尽只关闭密码查询，二维码仍可用。
- UDP 53318 仅所选网卡子网，1024 字节、全局有界速率；loopback 测试动态端口；与 Wi-Fi listener 同启停。蓝牙首字节区分两行 JSON 与原 TLS，BufReader 必须保留 ClientHello，不能损坏旧绑定/重连。
- Windows `bluetooth_bootstrap` 写出最终配对答复后，等待手机读完并关闭此次查询的 RFCOMM 套接字。等候由原 15 秒上限约束。Tokio 双工缓冲区的 flush 只能确认本机入队。手机随后用另一条套接字执行原 TLS 固定证书和持钥认证。复跑 `bluetooth_key_bootstrap_and_quota_share_the_ticket` 验证等待 EOF 与同票额度。
- 手机仅用户提交时查找；UDP 公共广播后单播、最多 8 候选；蓝牙最多 8 系统已配对设备/并行 2 个、每个 5 秒，总 20 秒。取消关闭实际 socket 中断阻塞 IO；策略变化/owner 停止提升 generation，旧结果不发布。后台服务仍拥有运行资源时遵循原生命周期。
- 草稿只用 remember(keyGeneration)，每次打开替换状态，取消/成功清空，不进 saved state、偏好或信任库；保留无障碍非法输入后取消重开的回归，不能只由普通手动取消推断该路径。原生数字键盘/可滚动对话框，扫码/密码同级；PC 时间由 expires 驱动，终态清空 DOM。UI 无网络/密码运算业务。

## 更新与验证

1. 读 pairing.md/transports.md/automatic-connection.md 和原源码，确认消费/取消/持久化边界；协议同时更新两端/契约。generate-key-vector.mjs 只追加公开确定性向量，保留旧随机认证向量。
2. 核对依赖方向：纯协议无平台/UI；适配器无视图/数据库；UI 无密码运算/网络；Controller 无具体无线电。替换 resolver 测试不等于真实传输。
3. 共享 FIFO：windows-check、android-check、android-test-build；RFC/前导零/错误字段/无效点/篡改/过期向量，Controller 超时/取消/策略/持久化，Rust UDP→真实 TLS/消费/刷新/停止/额度与 RFCOMM 字节流兼容。
4. AVD emulator-5580：pairing-key-device-test.ps1 -Serial emulator-5580 -SkipBuild，实际 UDP SPAKE2→pin→Keystore/Room→重连/撤销；ModuleNavigationDeviceTest 数字输入/非法输入/取消清空与截图。主机用临时 DPAPI/信任目录，脚本删 private bridge 文件、自己的 reverse 和主机票据。
5. 两端实际预览核对密码、倒计时、窄宽/键盘/取消。编译/网页不能代替原生硬件验收；真实广播/防火墙/RFCOMM、IME/OEM/高 DPI 留第二阶段。
6. 清理释放后提交实现，更新 RUNBOOK/HANDOFF/专项证据和唯一真机待测项，独立合入票快进，不推送。

## 证据限制

RFC/交叉向量和字节流测试用于互通/拒绝行为，不能替代独立密码学审计。AVD 直连 UDP 是真实协议路径，不证明真实路由器广播或蓝牙射频；硬件/网络/系统输入结果以本轮第二阶段记录为准。
