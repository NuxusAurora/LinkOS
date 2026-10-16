# Wi-Fi 与热点后台恢复

用户要求换网络自动恢复且不产生重复设备，并要求电脑API替代Computer Use。基线main dc895eb，独立codex/seamless-network-recovery。API13c860c已通过两阶段子范围并部署；#253前台Wi-Fi/热点消息与两端各1条通过，约27–36秒恢复；后台开启且ChatService运行、Home时切热点110秒无认证。准确基线见Desktop_Local_API_2026-10-12，RD-045/046保持失败待复测。

## 先诊断

#255普通Wi-Fi只读JDWP显示active=true、paused=false、blockedCount=0；#256后台热点180秒失败时同样没有安全阻止，实际TrustedDeviceClient局部变量interfaceName=tun0、network1495，与系统WIFI|VPN网络一致。直接绑定VPN并过滤其他网卡，导致热点查询错失物理出口；基线源码还排除与STA并存的wlan1。诊断20次字段/局部变量读取有每次resume/dispose，未调用app方法或写状态；已恢复电脑通道/网络，forward与观察器均结束。证据在本worktree .builds/seamless-network-recovery-20261012/real-device/hotspot-loop.json；API180秒观察留desktop-local-api worktree同根real-device/background-jdwp-256。接下来仅修物理发现出口，不调整心跳、错误分类或信任语义。

保存当前失败时的领域状态/自动重试是否阻止、选中的物理network/interface与实际发现结果、控制通道错误分类。只读取必要元数据，不导出堆、密钥、完整聊天或文件。诊断设备/端口持FIFO，明确Huawei serial；不通过点重试、重新绑定或改存储掩盖故障。STA与热点并存路径是源码缺口，尚不是唯一根因结论；一次只验证一个假设。

## 解耦约定与兼容

PairingController继续唯一拥有认证、暂停、阻止重试、代数/任务和可信路径更新；只能经过现有TLS pin/SAN/签名/ready及Room保存成功才发布连接。Android TrustedDeviceClient拥有网卡选择和UDP资源，输入固定可信编号、输出不可信地址候选，通过既有注入resolver验证；PairingClient拥有TLS/WebSocket和错误分类，安全错误不能被连通性策略降级。LinkRuntime/ChatService保留前台/后台所有权，不由发现适配器借用UI或改用户偏好。

取消/超时关闭本次Socket/任务，迟到结果不能改新代状态。身份/公钥/权限、存储格式、绑定/聊天/文件协议保持；文件/消息不自动重发。仅在确证必要边界增加可替换网络/时钟入口，不新增全局管理器或复制信任状态。真实VPN/OEM/蓝牙及热点由系统所有，不修驱动或改防火墙。UI本轮不调整。

## 实施与验收

1. 从#253失败重现及运行状态确定具体失败边界，追加有效红灯回归，再做单一最小修复；未经验证的假设只记限制。
2. 从此worktree申请FIFO，冻结源码，自动回归及官方API36 B适用真实网络/TLS/生命周期测试；保留安全拒绝、暂停、双关闭、取消、原信任/Keystore、消息和单记录。源码/产物摘要与失败、清理分别记录。
3. 第一阶段通过清理后本地提交，唯一真机清单登记，再经独立main合入票固定SHA快进；不推送。
4. 另取真机票部署同签名APK并核对生产身份/记录/权限；电脑原本机API连续观察同Wi-Fi→热点→Wi-Fi，手机Home后台服务保持，不手改地址/点连接/重绑。观察新认证、双向专用消息、稳定区间与每阶段两端记录1条；记录断开与恢复时间，不把用户等待计入纯网络延迟。
5. 对最终diff与直接调用、状态/资源/取消路径做限定解耦复核；功能和解耦结论分开。锁屏、功耗、厂商长时或无法覆盖矩阵留唯一RD清单，不扩大短时通过。
