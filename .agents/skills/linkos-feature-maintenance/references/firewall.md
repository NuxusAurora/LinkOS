# Windows 局域网防火墙

本轮用户授权：状态检查、用户确认并经Windows UAC后，为当前LinkOS程序放行TCP53317/UDP53318。

- 源码：`windows/src-tauri/src/firewall.rs`独占Windows COM规则检查/固定提权子进程；`windows/src/firewall.ts`仅快照及命令，挂载于pairing.ts连接设置。main.rs仅组合；不依赖会话/信任，不改蓝牙开关。
- 范围：当前EXE、入站TCP53317/UDP53318、Private/Public、RemoteAddresses=LocalSubnet、禁止边缘穿越。固定规则名LinkOS.LAN.TCP.53317.v1及LinkOS.LAN.UDP.53318.v1。覆盖安装相同路径继续适用；换路径须重新授权。不改系统网络类别、其他规则、防火墙开关或域策略。
- GET `/v1/firewall`：configured表示本功能两条规则参数完整；restricted保守提示当前配置文件的明确阻止/策略/域限制，可能存在范围更窄的规则；disabled表示当前配置中Windows防火墙未开。不是端到端可达性证明，也不能检测所有第三方防火墙。
- POST `/v1/firewall/allow`严格空对象，与Tauri firewall_allow共用原生Yes/No确认、UAC及重新查询；test-instance写入在弹窗前拒绝。沿用loopback/DPAPI/严格字段认证。调用脚本desktop-api.py支持两路，授权HTTP上限150秒/客户端155秒；超时不表示未发生修改，须GET重检，不自动重试。
- 生命周期：状态子进程15秒/64KiB上限、隐藏窗口、失败kill/wait/join。授权全进程原子防重；worker持有guard，调用方超时不释放仍运行的提权操作。固定自进程helper仅接收短期数字期限；90秒后不得开始写入，子操作15秒，外层120秒，避免遗留UAC晚确认后执行。部分失败可能仅创建一条规则，不能声称成功，重新检查/显式重试。
- 蓝牙RFCOMM不依赖这些TCP/UDP端口，restore_channels_at在Wi-Fi失败后仍尝试蓝牙；适配器/经典蓝牙能力/开关/服务权限/监听/广播及手机权限/配对另验。不保证此次防火墙功能解决蓝牙故障。
- 更新时固定契约→适配/严格解析/测试实例保护→UI状态和取消→本机API→指导及两阶段清单。第一阶段执行安全边界自动测试、PowerShell语法/只读实际COM、Windows构建与隔离EXE/API及界面。实际UAC允许/拒绝、不同网络配置/企业策略/第三方防火墙、手机局域网与蓝牙留集中实体验收。
- UI适用ios-hig-design清晰层级/系统确认/操作状态和avoid-ai-design局部修改：沿用设置排版，不新增装饰卡片；保留短状态、重新检查/授权操作。视觉结果以本轮验证记录为准。

当前状态：#963后端/自动有效子范围及#964最终Windows隔离/界面通过，实际写入/联通待集中；准确结果见docs/verification/Firewall_Consent_2026-10-23.md。不发布、不替换日常、不推送。
