# 聊天与连接两个模块

2026-09-28 用户要求合并互传/聊天及附近/连接。实际四个旧导航为附近、连接、互传、聊天；本轮仅整合两端功能入口，保留授权与原数据能力。基线为本地 main `9df91cf2c353eae50afa899302bd413f61ca1a70`，设计工作区 `codex/two-modules`。

- 聊天为默认模块：消息、手动复制、＋图片/文件、收件列表/传输记录、接收策略及真实进度/确认/取消。手机后台与自动接收偏好放在聊天设置；Windows 文件记录、目录及逐设备策略放在同页展开面板，发送设备仅由聊天选择。
- 连接为设备管理模块：Wi-Fi/蓝牙独立通道、扫码/二维码、可信记录、重连/撤销、附近扫描/广播。Android 共用一个 LazyColumn；Windows 附近广播为连接页内展开面板。发现结果仍是不可信输入。
- 保留后台/浮窗 intent 的聊天入口、系统选择器取消及目标固定语义。手机使用 SaveableStateHolder 保留各页草稿、地址编辑与滚动位置；不新增离线发送、会话或协议。
- 手机键盘由主窗 adjustResize 与根 IME inset 统一处理；输入时收起导航/冗余说明，标题、设置与输入动作保持可访问，收键盘恢复两模块导航。

## 解耦约定与验证

导航和组合属于 MainActivity/main.ts，ChatScreen/chat.ts 仅展示快照并发出已有命令。PairingScreen 组合 discoveryItems；独立发现 Controller、会话、chat/transfer、Runtime/Hub 的状态与资源归属保持原有边界。传输确认/进度保持全局呈现；Windows transfer.ts 只负责收件设置/记录和全局弹层，不再维护第二个发送设备或选择器入口。卸载计时器、原生服务/信任持久化和系统文件适配不变。

适用 ios-hig-design/avoid-ai-design 的层级、语义颜色、系统字体、触区与焦点；widgetkit 的尺寸分工和卡片层级用于连接列表；activitykit 的全局实时状态与紧凑/展开分工用于保留的传输胶囊。Windows 面板按 transitions-dev accordion 使用语义时长、aria-expanded、inert 和减少动画，参考本机 Apple DESIGN.md 的既有蓝色体系。

第一阶段：FIFO 下运行 windows-check/android-check、构建测试 APK，在官方 API36 AVD 核对两导航、设置/文件记录/附近入口、切页草稿及后台聊天 intent；实际预览竖横屏与手机深浅主题。两端协议与后台交互回归复用既有测试。真实 BLE/RFCOMM、扫码、文件送达、原生选择器与后台组合进入唯一真机待测清单；编译与导航检查不证明这些硬件场景通过。

最终集成实现 fe35c6a 已包含 main e7a8133 的四边胶囊、单实例和附件菜单；统一聊天保持 pickImage/pickFile 的类型和取消行为。第一阶段 #27 通过，过程与摘要见模块验证，第二阶段登记为唯一 RD-028。
