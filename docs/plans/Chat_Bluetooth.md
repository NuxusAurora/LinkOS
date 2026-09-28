# 聊天、后台悬浮与仅蓝牙

2026-09-28 用户在 Sprint 3 真机补测过程中追加授权，当前状态：实施中。实现授权限下述功能，不自动包括远控、系统通知镜像或自动读取短信/剪贴板。

## 确认的行为

- 手机与电脑双向聊天，手动复制消息/验证码，＋选图片或文件，附件复用流式文件传输；可信设备默认自动接收，可关闭。身份及 SHA-256 校验自动进行。
- 手机离开主界面后保持后台连接，屏幕上方可收起/展开的悬浮胶囊提供阅读、输入与复制。用户从前台启用后台服务与系统悬浮权限，可显式停止；系统强行停止不能继续消息。
- 电脑关闭主窗口后驻留托盘，可隐藏的小球点击展开聊天，拖入文件发到明确选中的在线手机。托盘能恢复/隐藏浮窗、打开主界面与真正退出。
- ＋面板上方显示桌面/文档/下载检索范围的最近改动 5 个文件，下方可视路径浏览；本地用户点选才发送，不自动读取远端路径、不自动执行收到内容。
- 手机提供本应用“收到的文件”列表，图片预览、其他文件点选调用合适应用并授予临时只读 Uri；无应用给出可理解提示，无需手动找目录。
- 仅蓝牙独立于 Wi-Fi：RFCOMM 承载固定身份 TLS 和现有应用认证/文件/聊天消息。复用应用绑定，系统蓝牙配对按 OS 要求；UI 显示当前连接方式，不用 BLE 广播冒充数据通道。

## 解耦约定

- core 纯聊天协议/控制器拥有受限内存历史与 ACK/重复处理；通用 SessionRouter 分派至文件/聊天，不把具体业务塞入 PairingController。
- app Application 组合并拥有 Room/Keystore/网络/控制器与作用域；Activity/ViewModel/后台 Service 仅使用只读状态和命令。Service 拥有通知和 WindowManager 悬浮资源，停止必须清理；文件系统适配仍独立。
- Windows chat hub 拥有会话与消息快照；session 统一授权/撤销并组合协议。RFCOMM 适配仅提供字节流，复用 TLS/认证，不能反向依赖 UI。
- Tauri 原生命令负责本地文件浏览/近期文件/拖入路径、浮窗与托盘；UI 不修改信任数据。附件复用 transfer，保留大小/名称/哈希/不覆盖及撤销清理。
- 蓝牙绑定地址与 Wi-Fi 地址分别处理；失败保持真实可信数据、取消所有旧任务，不静默替换身份或降级明文。

## 顺序与验收

1. 收尾 Sprint 3 实机证据与主题修复提交。
2. 共享聊天契约/恶意输入向量与双端测试，分派与可信自动接收策略。
3. 两端聊天 UI、电脑球/托盘/拖入、＋近期与目录浏览；实际预览键盘、长消息/路径、收起与复制。
4. Android 后台所有权/前台服务/悬浮授权和编辑交互；前后台真实双向消息与文件，停止服务清理。
5. RFCOMM 字节流、固定身份 TLS、蓝牙地址选择/认证；关闭 Wi-Fi 后实际双向消息与附件，错误身份/撤销/超时拒绝。
6. 构建、相关回归、边界复查；更新技能、RUNBOOK/HANDOFF/证据、提交相关源码与文档，不推送。

## 平台依据

[Windows RFCOMM listener](https://learn.microsoft.com/en-us/uwp/api/windows.networking.sockets.streamsocketlistener)、[Android BluetoothSocket](https://developer.android.com/reference/android/bluetooth/BluetoothSocket)、[Android 后台连接](https://developer.android.com/develop/connectivity/bluetooth/ble/background)、[悬浮窗口](https://developer.android.com/reference/android/view/WindowManager.LayoutParams)。构建不等于真机成功；设备限制和未执行项须单独记录。
