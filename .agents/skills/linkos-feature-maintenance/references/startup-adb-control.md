# 开机自启动与 ADB 控制

2026-10-24用户明确追加电脑开机自启动开关及USB/无线ADB投屏、鼠标键盘控制授权。ADB为独立可选路径，不扩大为任意shell API、Root、自动解锁或自动发送业务消息；手机USB调试/无线调试及配对确认仍由用户完成。阶段与准确限制集中 `docs/verification/Startup_ADB_Control_2026-10-24.md`，实体按唯一清单。

## 所有权与入口

- `windows/src-tauri/src/startup.rs::Startup`拥有 `startup-settings.json`（version1/enabled）。保持历史安装版缺省开启；关闭只删除HKCU Run的LinkOS值，并持久化关闭，下一次启动不重加。仅当前用户LocalAppData正式安装位置可写；开发/测试实例拒绝。外部StartupApproved只读显示，绝不覆盖系统禁用。
- `adb_control.rs::Hub`拥有 `adb-control.json`（version1/enabled，默认关闭）、设备快照、准备/操作串行资格、自有scrcpy子进程、取消标记及监视线程。开启后准备组件，不开始控制；重启只恢复偏好，不下载/扫描/配对/连接/控制。用户准备/刷新/选择设备/开始；关闭、停止、退出取消在途操作并结束自有窗口，仍保留系统ADB调试信任及共享ADB服务。
- `adb_control_tools.rs`是固定官方scrcpy 3.3.3 Windows x64适配器。独立HTTP线程先安装ring默认provider，异常回收准备态；固定HTTPS下载、50MiB上限、120秒下载/10秒连接、公布SHA256核对；每次准备从已校验zip重建允许的平面exe/dll/server/license条目，拒绝路径重解析点；20秒提取/15秒ADB命令限时、有界输出和取消。组件保存在实例state的`adb-control-3.3.3`，是运行依赖，不是任务缓存。升级版本必须同步URL、SHA和本节来源并重新验证，不能从PATH任取工具。
- `system_settings_commands.rs`是Tauri/API组合适配器；`main.rs`只组合/退出，不存第二份偏好。`system-settings.ts/.css`只拥有表单草稿/轮询/焦点，调用命令并读取快照，不读注册表、不运行程序；退出卸载轮询，配对码提交/关闭后立即清空。
- 原会话/媒体投屏不依赖ADB模块。ADB手机以系统调试授权作为独立信任边界，不把BLE候选/已绑定LinkOS设备映射成ADB授权，也不自动选择唯一设备。全程显式serial；offline/unauthorized禁止开始，开始前重新枚举。正式模式排除模拟器，测试模式只接受emulator-5580/5582，拒绝物理无线配对/连接。

## 边界与失败

无线为Android11+系统无线调试：用户输入配对IPv4:端口和六位配对码，再输入单独的连接IPv4:端口。只接受RFC1918 IPv4和非零端口，不开放主机名/公网/任意参数；配对码通过stdin提交、Zeroizing临时保存，Debug脱敏，不进偏好/快照/日志。旧版已由用户启用的局域网ADB也可明确连接；不自动执行`adb tcpip`改变手机监听配置。

scrcpy固定显示屏幕与鼠标键盘、1920最大边/60fps上限，不自动开启声音、剪贴板同步或唤醒手机。显式粘贴为键盘操作；原LinkOS共享剪贴板另行控制。窗口按PID关闭/禁用拖入；Download/LinkOS为组件的固定拖入兜底目的地，不开放路径参数。退出优先WM_CLOSE等待两秒，失败才kill/wait自有子进程；不调用共享kill-server/重启ADB、不清系统配对钥匙。

开始前及运行中约400ms轮询`dumpsys window policy`：须KeyguardServiceDelegate `showing=false`、`screenState=SCREEN_STATE_ON`及`interactiveState=INTERACTIVE_STATE_AWAKE`三项同时满足；无法识别、锁屏、熄屏或连接失败停止控制。该检查有轮询/系统响应延迟，不承诺瞬时阻断，OEM未暴露状态则拒绝开始，不能改为默认通过。后台监视绑定准确PID，旧控制结果不能停止新控制。失败回到真实错误状态，可重新准备/刷新，不自动重试连接或控制。

## 更新与验证

同FIFO：前端Node/TS/Vite、Rust startup/adb_control/system_settings_commands/local_api及相关回归；`windows/tests/system-settings.check.cjs`配合明确夹具预览页验证开关/忙碌/设备授权/选择/配对码清空/错误/停止/窄屏深浅和卸载。真实API通过隔离EXE `--test-instance startup-adb-test`，启动官方AVD前取号，显式`emulator-5580`，准备官方资源、实际投屏和输入、锁屏/关闭/退出清理。夹具设备不进产品、模拟器不证明实体USB/无线调试/OEM。

本机API契约 `protocol/desktop-api-v1.json`：GET `/v1/system-settings`，PUT `/startup`和`/adb`，POST `/adb/prepare|refresh|pair|connect|start|stop`（后缀均相对`/v1/system-settings`）；严格字段、loopback/DPAPI和30秒HTTP操作上限保持，长下载异步返回准备状态。客户端 `scripts/desktop-api.py`列出以上固定路径，绝不新增通用shell入口。

来源：[固定版本及公布SHA](https://github.com/Genymobile/scrcpy/blob/v3.3.3/doc/windows.md)、[scrcpy连接](https://github.com/Genymobile/scrcpy/blob/v3.3.3/doc/connection.md)、[Android无线调试](https://developer.android.com/tools/adb#wireless-android11-command-line)。

第一阶段最终#1119通过，后端有效范围#1117/#1118；实际USB/无线及键鼠未通过，待RD-101。原始任务缓存完成后清理，准确摘要集中验证记录。

## 组件下载故障恢复（2026-10-26）

2026-10-26用户截图ADB组件下载失败已在普通桌面恢复：本机系统代理127.0.0.1:7897到官方GitHub资源TLS握手失败，直连可达；固定3.3.3官方zip7286191字节及SHA256核对通过，#1135将已校验归档放入原运行目录并调用现有prepare，实际API为ready/组件已就绪，请刷新设备。未改应用源码或系统代理，未扫描/连接/控制手机，实体仍RD-101；运行组件保留，临时恢复材料按收尾清理。维护步骤见ADB指导故障恢复节。

先通过GET /v1/system-settings核对enabled/phase/detail/active，再分别核对固定官方地址的直连与系统代理路径；不关闭TLS校验、不更换任意镜像、不修改全局代理。确认是下载链路问题后，可在FIFO资格下将固定URL下载且SHA256与本文固定值一致、大小不超过50MiB的归档放入普通桌面实际state/adb-control-3.3.3/official.zip，再调用POST /v1/system-settings/adb/prepare {}，等待GET返回ready。写入前必须确认没有活跃控制或准备任务，拒绝重解析点，使用同用户正常桌面上下文核对物理目录；现有工具适配器仍负责重新校验、白名单解压与失败清理。官方归档与runtime为功能运行依赖，不能当任务缓存删除。此恢复不会修复代理配置，未来重新下载仍取决于可用网络。

## 手机 ADB 信息页（2026-10-26）

用户确认采用本机IP+打开系统无线调试方案，配对码仍在系统页面查看。源码入口android/app/.../adb/AdbSetupActivity.kt与WirelessAdbPlatform.kt；PhoneAction.Adb由设置菜单进入，Manifest非导出Activity。适配器仅用既有ACCESS_NETWORK_STATE读取ConnectivityManager中非VPN的Wi-Fi网络IPv4，过滤回环/未指定/链路本地/多播/IPv6并去重；没有Wi-Fi时清空地址。页面只消费只读快照，onResume/显式刷新重新读取，不订阅后台、不存配对码/端口、不启动ADB、不改系统开关。

先只读核对开发者选项是否开启；未开启直接打开系统设置并给出短提示，绝不代开。已开启时系统跳转先尝试固定无线调试action，未导出/受限时回退公开开发者选项并定位toggle_adb_wireless，再回退系统设置；两类失败均捕获并给短状态，不依赖隐藏Binder或系统权限。直达action的厂商支持需实体核验，不承诺全部机型直达；配对码与配对/连接端口仍由用户在系统页查看。

更新时只改此适配器和页面，设置菜单只导航，不复用LinkRuntime中的绑定码或把LinkOS五位码当ADB六位码。UI采用现有PhoneTheme/Header、20dp边距、48dp按钮、可选择IPv4文本与语义浅深色，无装饰卡片/动效。按FIFO构建双APK/lint，API36运行AdbSetupDeviceTest及相关PhoneLayoutDeviceTest，预览浅深/大字/断Wi-Fi与返回刷新；Android系统调试页面、OEM及实体联网实际地址按唯一清单，准确结果集中Phone_ADB_Info_2026-10-26记录。

实现697c9af，第一阶段最终#1141双APK/lint0错53警告、API36定向4项、真实10.0.2.16及开发者关闭时Settings主页回退、最终深色与有效浅色1.5倍字体/断网预览和限定解耦通过；实体/OEM直达及局域网按RD-103待集中，未安装日常/发布/推送。原始任务资料按收尾清理，不承诺长期留存。
