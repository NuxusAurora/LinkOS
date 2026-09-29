# 聊天、后台悬浮与仅蓝牙

2026-09-28 用户在 Sprint 3 真机补测过程中追加授权，当前源码入口已实现；最终回归与设备/视觉验收待用户后续联测。最新安排“先做实现，稍后再测”。授权限下述功能，不自动包括远控、系统通知镜像或自动读取短信/剪贴板。

## 确认的行为

- 两端只保留聊天与连接两个主模块：聊天合入文件互传，连接合入附近发现，具体入口和兼容要求见 `Two_Modules.md`。

- 手机与电脑双向聊天，手动复制消息/验证码，＋选图片或文件，附件复用流式文件传输；可信设备默认自动接收，可关闭。身份及 SHA-256 校验自动进行。
- 手机离开主界面后保持后台连接，可拖动、收起/展开的悬浮胶囊提供阅读、输入与复制。按住标题拖动，轻点展开/收起；展开按钮“收起”回到胶囊并保留入口、草稿及服务。用户从前台启用后台服务与系统悬浮权限，可显式停止；系统强行停止不能继续消息。
- 电脑关闭主窗口后驻留托盘，可隐藏的小球点击展开聊天，拖入文件发到明确选中的在线手机。托盘能恢复/隐藏浮窗、打开主界面与真正退出。
- ＋面板上方显示桌面/文档/下载检索范围的最近改动 5 个文件；同日后续按用户要求，下方“从文件管理器选择”使用 Windows 原生文件选择窗口，目录导航/搜索由系统提供，替代应用内手写路径浏览。本地用户点选才发送，取消不产生任务，不自动读取远端路径、不自动执行收到内容。
- 手机提供本应用“收到的文件”列表，图片及其他文件点选调用合适查看应用并授予临时只读 Uri；无应用给出可理解提示，无需手动找目录。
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
3. 两端聊天 UI、电脑球/托盘/拖入、＋近期与系统文件选择；实际预览键盘、长消息/路径、收起、取消选择与复制。
4. Android 后台所有权/前台服务/悬浮授权和编辑交互；前后台真实双向消息与文件，停止服务清理。
5. RFCOMM 字节流、固定身份 TLS、蓝牙地址选择/认证；关闭 Wi-Fi 后实际双向消息与附件，错误身份/撤销/超时拒绝。
6. 构建、相关回归、边界复查；更新技能、RUNBOOK/HANDOFF/证据、提交相关源码与文档，不推送。

## 当前实现与后续安排

用户已进一步授权 Wi-Fi 和蓝牙均可独立开启/关闭、各自完整链路以及双开选择较优传输。实现与验收矩阵见 `docs/plans/Dual_Transport.md`：固定优先 Wi-Fi，并在符合安全条件的可用性失败时回退蓝牙；不采用实时测速或并发聚合。新版两个地址均持久化，Windows 两监听共享身份/信任/一次性票据。新增代码本轮构建证据与待联测项见 `docs/verification/Dual_Transport_2026-09-28.md`，不得由旧版真机结果推定新矩阵通过。

- 2026-09-28 同日追加手机灵动岛可拖动、移除“隐藏”改为实际“收起”。Service 内接入标题手势、屏幕边界及配置变化适配；本次 APK 构建、Wi-Fi ADB 安装和竖屏拖动/收起/草稿检查通过，未重测连接/消息协议。位置仅保留于本服务实例，横屏/多指/读屏矩阵待用户后续联测；详见 `docs/verification/Island_2026-09-28.md`。
- 2026-09-28 用户追加手机灵动岛默认开启、连接时蓝色虚线绕轮廓移动、成功实线后淡出。实现/生命周期及维护入口见聊天与蓝牙指导；本轮验证范围见 `docs/verification/Island_2026-09-28.md`，未测矩阵继续按 RUNBOOK 排队联测。

- 已实现入口：共享聊天与自动接收策略；两端聊天/附件；电脑小球、托盘和拖入；近期文件/系统文件选择；手机收件打开；Application 生命周期、前台服务/悬浮；Classic RFCOMM + SSLEngine 固定身份 TLS、蓝牙地址选择与原认证复用。
- 新增 windows-compile/android-build 只编译和静态检查，不执行测试。用户后续开始联测时再运行 check 与实际设备验收，累计场景见 HANDOFF/RUNBOOK，证据范围见 docs/verification/Chat_Bluetooth_2026-09-28.md。
- 初次实现阶段没有手机新 APK 安装/后台胶囊或仅蓝牙真机结果；后续实际已验收子项按最新 verification/HANDOFF 登记，不将历史 Sprint 3 设备结果当作新功能通过。

## 平台依据

[Windows RFCOMM listener](https://learn.microsoft.com/en-us/uwp/api/windows.networking.sockets.streamsocketlistener)、[Android BluetoothSocket](https://developer.android.com/reference/android/bluetooth/BluetoothSocket)、[Android 后台连接](https://developer.android.com/develop/connectivity/bluetooth/ble/background)、[悬浮窗口](https://developer.android.com/reference/android/view/WindowManager.LayoutParams)。构建不等于真机成功；设备限制和未执行项须单独记录。
