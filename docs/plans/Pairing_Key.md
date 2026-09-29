# 五位数字密码绑定（2026-09-29）

用户授权：保留扫码，电脑提供密码，手机在同一 Wi-Fi / 蓝牙环境输入即可绑定。用户指定 5 位数字，保留开头的 0。

## 行为
- 添加手机生成同一短时票据的 QR 与均匀随机 00000–99999 密码，120 秒、一次性。重新生成、任意通道拓扑变更、成功认证、撤销和停止同时失效；不持久化或记录密码。
- Wi-Fi 用 UDP 53318 广播查找；手机不需要输入 IP。系统蓝牙已配对设备通过现有 RFCOMM 服务做短时密钥查询。系统配对和网络发现均不授予信任。
- 广播只含公共 key_probe 与 nonce；每个候选新随机数，单播 RFC 9382 SPAKE2-P256-SHA256-HKDF-HMAC，双向确认后 AES-128-GCM 加密原 QR（含 pin/地址/单次 token），nonce 为 AAD。密码 PBKDF2-HMAC-SHA256 10000 次、40 字节模曲线阶映射；密码或可离线猜测的校验值不发送。取得原 QR 后继续 TLS 1.3 / AES-256-GCM / SPKI pin / Keystore 签名，直到原 auth 成功才授予信任。
- 每组票据最多 5 个有效新 key_start，Wi-Fi/蓝牙共用；同源同一请求重传幂等，pending 最长 10 秒。正确查询也计次数，额度用完可重新生成，扫码仍可用。
- 输入仅 5 个 ASCII 数字，保留前导 0；协议允许外围空格，UI 只收数字。非法格式、nonce/来源不符、未知/重复字段、无效曲线点、篡改响应、错误密码、过期均拒绝。总查找 20 秒，取消/所有运行 owner 关闭/改通道立即清理查询 socket。Wi-Fi 广播隔离/防火墙与物理 RFCOMM 留集中真机验收。

## 解耦约定
- Rust pairing_key.rs / Kotlin core PairingKeyProtocol.kt 拥有纯编解码与加密契约，不导入 UI/存储/无线电。共享向量追加 pairing-v1.json，不重写已有随机签名向量。
- Android 只用 Bouncy Castle 轻量曲线 API，不注册全局 Provider、不替换 TLS。
- SessionService 拥有唯一 Ticket（QR + 密钥）、UDP 与 RFCOMM 查询生命周期，Shared 锁内校验票据，不在查询处写信任。UDP 与 Wi-Fi listener 同启停；loopback 测试使用动态 UDP 端口。
- Android PairingKeyResolver 可替换；PairingKeyClient 只查找/验证候选，PairingController 拥有 generation、busy、取消及进入原认证流程。UI 只发意图/读状态，密钥草稿不写 saved state/偏好/信任库。查找不导入聊天或传输。
- 不修改 Keystore/DPAPI/Room schema，不改 TLS pin 校验，不恢复旧 BLE 扫描/广播 UI。取消与错误不发布 connected，也不自动重试未知密钥。
- 验收：两端共享向量与反例、Controller 取消/过期/身份/存储边界、Rust UDP/字节流查询与消费失效；AVD 实际 UDP→pin→Keystore/Room 绑定/重连/撤销，以及输入界面预览。射频/网络广播/OEM 在第二阶段。

## 界面
沿用系统字体与现有蓝白/深色设计系统，密钥为等宽可选中文本，不添加装饰卡片；扫码/密钥同级入口。HIG 原生输入/触摸目标，WidgetKit 紧凑信息层级和窄宽换行，ActivityKit 由后端截止时间驱动过期/消费/终态清理；transitions-dev 沿用原设置 accordion 与减少动态效果规则。

## 实施与证据
先协议及向量，后服务/适配与控制器、两端 UI、相关回归；同仓库 FIFO 第一阶段通过释放后提交，登记唯一 Real_Device_Pending，最终候选按独立合入票快进。当前结果见专项验证及 HANDOFF。

维护入口：[密码绑定指导](../../.agents/skills/linkos-feature-maintenance/references/pairing-key.md)。
