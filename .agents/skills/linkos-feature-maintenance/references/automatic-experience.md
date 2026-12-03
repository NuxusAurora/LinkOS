# 自动体验与 Aurora 更新

2026-12-03 起，已绑定设备采用手动连接。关闭应用、掉线或网络变化后由用户选择设备；监听和通知/耳机设置仍遵循原开关。当前排查与回归入口见[软总线](softbus-core.md)。

2026-10-18 FileProvider隔离修复8063233：AppUpdates仍用原.update authority、updates/私有root及系统安装确认，Manifest改为update/UpdateFileProvider.kt独立组件；照片用peripherals/PhotoFileProvider.kt，禁止同一组件注册两个不同root。回归FileProviderIsolationDeviceTest实际双root读写/互拒，#516与实体状态/限制见docs/verification/Photo_Provider_Recovery_2026-10-18.md、RD-063；本轮不改更新网络/签名/包版本，不重发旧公开载荷。

2026-10-18 用户授权四项自动化及 nuxusaurora.cn 发布；消息范围明确为全部普通应用通知。设计/解耦约定见 `docs/plans/Automatic_Experience.md`；第一阶段#473通过，准确证据及限定解耦审查见 `docs/verification/Automatic_Experience_2026-10-18.md`。实体/下一版本安装待集中，发布结果单独记录，不能以历史证据代替。

## 协商、通知与耳机

Wi-Fi控制WebSocket由新手机请求、新电脑回显 `X-LinkOS-Experience: 1`，只在原pinned TLS和认证后使用；BLE/未认证/蓝牙/media连接不能启用。Android `SecureConnection.experienceV1` 只为可选能力，不能授信。未协商旧端不收到自动耳机环境；通知默认开启时也等待能力或旧端明确的notification_mode，保留手动旧通知客户端协议。

`PhoneNotifications` 一次迁移 `automatic-defaults-v1`：开启/全部应用，后续使用独立excluded集合保留单应用关闭；手动测试/原API configure仍能明确白名单。新安装应用按全应用模式自动纳入。总开关关闭、系统NLS访问和实际service就绪、敏感/OTP/self/profile过滤与原动作复验保持。Windows `notifications::Hub::open` 缺省自动选择第一台支持能力的已认证手机，或已明确开启旧通知协议的手机；不抢占已有在线选择。显式select/关闭落盘 automatic=false，重启不得重新覆盖。

Windows `shared_audio.h` 枚举真实render、系统默认媒体输出和EndpointFormFactor耳机/头戴标记，不能按名称/RSSI猜测；`audio_bridge::Device` 兼容缺少新标记的旧JSON。`audio_share::Hub` 每2秒通过可替换Access枚举，发 `audio_environment`（audio-v1）仅给协商过的可信Wi-Fi会话；只传yes/no与绑定session/实际endpoint集合的代际，不传本机id或名字。设置为空时从实际默认capture/实际headphone选择，显式设备选择持久化audio-settings.json；损坏失败关闭本功能，显式保存可恢复。设备变化/消失停止原流，绝不落回扬声器播放。

Android `AutomaticAudioPolicy` 是纯事件策略；`AutomaticAudio`组合AudioDeviceCallback/只读audio状态，资源仍归原AudioShareService。手机耳机优先自动接收电脑媒体；电脑耳机就绪时前台进入原系统确认，后台只提供一次点击通知。手机采集每次仍需MediaProjection/RECORD_AUDIO；同一设备+连接代际停止/失败后不循环启动，重插/新连接可重新准备；显式开关可关闭，状态与偏好持久保留。平台拒绝后台启动时仅提示回前台，不循环拉起服务或复用授权。

## 启动与网络

`AutomaticConnection` app生命周期Wi-Fi回调只唤醒PairingController的合并队列；不清除暂停/身份失败/撤销阻止，也不抢已连接设备。控制器保留5秒兜底、串行选路和原WSS签名。`ConnectionBootReceiver` 只处理系统BOOT_COMPLETED/MY_PACKAGE_REPLACED，后台偏好允许且已有附近权限才启动原connectedDevice ChatService；无对话框/采集/绑定。ChatService保持START_STICKY但显式停止返回NOT_STICKY并保存关闭。OEM自启动/系统强停仍不可保证。Windows仅正式用户安装路径登记HKCU Run，`--background`恢复通道并隐藏主窗，不改系统StartupApproved；测试实例/开发路径不登记。

## 更新与发布

2026-10-21用户改为仅自动检查并提示：开启立即检查，发现新版弹出“已检测到新版本”，不可自动安装。当前维护入口及验证见[更新指导](package-delta.md#用户确认更新2026-10-21)；以下旧空闲自动安装/自动下载描述已由本轮替代。

0.2.1/code4完整包与差分扩展见[差分维护](package-delta.md)及protocol/package-delta-v1.json；原六字段Android清单和Tauri清单兼容0.2.0，差分元数据分离，当前状态以本轮证据为准。下方0.2.0/code3属于首次发布基线，后续不可复用版本路径。

- 唯一契约 `protocol/app-update-v1.json`；版本0.2.0、Android code3，USB配套仍原Updater/签名与数据保留校验。升级版本同时维护Android、Cargo/lock、tauri、package/lock、phone_update常量、build.rs；package-phone-update从Gradle读取版本，禁止沿用旧SHA。
- Windows `desktop_update.rs` 独立状态/偏好，通过Tauri v2 updater检查HTTPS。requireSignedVersion=true、拒绝降级、固定下载域和LinkOS路径；签名通过才安装。下载后等待主窗收起/最小化及连续30秒无文件/采集/音频/USB升级/待回执消息动作，再停listener并交给per-user NSIS。失败保留当前程序；安装启动失败恢复原通道。测试实例显式禁用，不访问发布网络或安装。GET `/v1/update`、PUT `/v1/update/configuration`及Tauri命令使用同一Updates状态；API不接受URL或任意安装参数。
- Android `AppUpdateOffer` 严格16KiB元数据、固定url、上限200MiB、SHA/包/版本/完整原签名集；`AppUpdates`流式下载和私有cache/FileProvider，系统安装器拥有最终确认。新版权限与安装必须在Android界面确认，不能宣称静默安装。设置页 `AppUpdateActivity` 保留自动开关、检查和安装；下载/网络失败不改身份数据，已安装旧缓存按固定文件名清理。
- `scripts/build-release.ps1` 接受同源APK/参考APK/native/新独立输出，用现有同签名打包器嵌入APK/官方ADB，原生资源暂存worktree内相对路径，避免跨盘资源解析；构建完整per-user NSIS并签名。私钥只在用户受限ACL目录，公钥随配置；不提交/打印/上传私钥。自动升级默认保留安装目录外业务状态；普通卸载器允许用户明确选择删除应用数据。摄像头系统组件注册仍需要管理员系统确认；本轮不改相机协议。
- `scripts/package-release.py` 只接受同实现提交的passing回执与精确载荷SHA；生成两端清单、固定文件与校验清单。`scripts/server/publish-linkos.py` 使用现有 `/var/lock/aurora-release.lock`，拒绝重用版本/错误摘要/其他产品路径，独立 `/opt/linkos-updates/`，备份并原子切清单，仅增加静态nginx片段和下载页LinkOS条目。错误回退配置/清单/页面；不改Aurora客户端、账号/网关，也不自动重试上传/部署。

2026-10-18首次发布重载后立即读清单404并精确回滚；用户明确允许恢复一次后09:27:55Z发布成功，双端HTTPS清单校验通过。发布工具1f2fa86/#475增加精确清单只读就绪等待（预算20秒、单次请求最多5秒）及显式 `--resume-staged`：只有用户明确允许失败恢复，且暂存文件集合/每个字节摘要完全匹配才可复用，绝不覆盖已发布版本。恢复包保留原manifest字节和pub_date，只替换已测工具及校验表；错误详情、回滚与成功回执见专项记录。后续已发布版本仍不能重用，应递增版本/code。

## 验证入口与限制

FIFO冻结后执行两端完整自动回归、AppUpdateOffer/AutomaticAudioPolicy/NotificationController、Rust自动选择/环境/旧端/停止/签名包篡改拒绝、Python发布校验；实际API36的AutomaticDefaultsDeviceTest、NotificationDeviceTest/Bridge、UpdateSettingsDeviceTest及适用音频平台无声测试。设备脚本 `notification-device-test.py` 会保存原APK/NLS/设置并恢复，输出实际新设置截图；设备目标必须显式。

NSIS候选安装/载荷/升级数据保留与EXE测试实例API、前端预览单独记录。静态/构建不代替第一阶段，静音样本不证明听感；真实AirPods、物理靠近/系统重启、OEM后台、通知权限/真实应用、首次安装及下一版本自动升级保留唯一Real_Device_Pending。最终diff按设计复核依赖、配置故障、旧端、停止和回调代际；保留历史耦合必须明确，不宣称全仓库零耦合。
