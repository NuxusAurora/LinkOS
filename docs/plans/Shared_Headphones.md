# 共享耳机

2026-10-13用户要求手机和电脑共享耳机而不抢夺，明确选择两端都支持、可选择耳机所在端，以及音乐/视频/游戏媒体声音同时听，耳机型号AirPods Max。实施基线 main `3eeb3999810adb14ff20adc916a49cfa8dae1cd6`，独立 `codex/shared-headphones`。当前：第一阶段通过，真实耳机与部署待集中验收，证据见[验证记录](../verification/Shared_Headphones_2026-10-13.md)。

## 行为

耳机固定连接用户选择的一端；另一端通过既有可信认证Wi-Fi会话发送PCM媒体声音。每个共享会话只有一个方向，切换须先停止，接收声音与本地媒体混合，不请求独占设备、不修改默认设备、不管理蓝牙配对。手机入口选择“耳机连电脑/手机”；电脑配置明确输出端/采集端，两端及手机常驻通知可停止。接收音量独立可调。

Android播放采集API自Android10可用，本App仍保持既有minSdk31。发送使用AudioPlaybackCapture、RECORD_AUDIO和每次MediaProjection系统确认，仅MEDIA/GAME/UNKNOWN；不采集麦克风/通话，不创建屏幕画面。拒绝采集的应用可能静音；共享音频是复制，Android发送端本地播放保留，不能承诺系统级重定向或静默其他应用。手机发送与既有投屏不能同时申请两个projection，明确提示先停止其中一个。接收端锁定用户选择的有线/USB/蓝牙耳机；设备消失停止，不回退扬声器。Windows采集明确选定的播放端WASAPI loopback，播放使用shared mode；该播放端全部应用声音都会被复制，不能像Android一样按usage过滤，设置页提示私人通话前停止共享。保护内容、独占应用及真实硬件延迟留第二阶段。

依据：[Android播放采集](https://developer.android.com/media/platform/av-capture)、[Android音频焦点](https://developer.android.com/media/optimize/audio-focus)、[Windows loopback](https://learn.microsoft.com/en-us/windows/win32/coreaudio/loopback-recording)。用户明确要求媒体混播；Android接收不申请排他音频焦点，不设通信模式、不自动暂停本地播放器。

## 解耦约定

- 独立audio-v1控制与LPAU二进制契约；48kHz双声道PCM16LE，单包最多40ms/7680字节；会话随机ID、单调序号、累计确认、最多4个未确认包和3秒失联超时。不落盘、不录音；不从BLE产生能力，蓝牙实时音频拒绝。
- Android core AudioShareController拥有认证连接/方向/序号/期限，只暴露只读StateFlow；平台service拥有PlaybackCapture单次AudioRecord/MediaProjection适配器、耳机AudioTrack、设备回调和有界播放队列。Activity只负责权限、选择与命令。关闭资源由注入回调按ID执行，旧授权/旧线程不能影响新会话；通知PendingIntent以id作identifier隔离。
- Windows audio_share Hub拥有已认证会话、唯一活动方向/状态、ACK和资源生命周期；audio_bridge仅拥有原生子进程及有界PCM队列，native WASAPI helper仅操作明确endpoint。UI调用命令和读取快照，平台层不依赖UI。session/router组合层只注册一次；文件/投屏/外设协议保持。
- 断连、撤销、两端停止、超时、helper错误、projection撤回和耳机拔出都释放本代资源并清空缓冲；重连不自动采集。不得依赖采集线程回调持有Hub锁或制造Arc循环。
- 必须复核最终diff、组合层调用、两实例隔离、取消/旧授权/旧ID、方向和跨会话拒绝、断连设备清理；结构复查和功能结果分别记录。

## 实施与验收

1. 契约与共享向量、两端控制器，覆盖非法字段/大小/方向、ACK窗口、过期/断开/停止/重开。
2. Android采集/播放service及耳机选择，Windows独立WASAPI helper及有界桥；沿用系统控件、已有字体/色彩、分组行和清晰状态，不新增营销装饰。
3. 两端入口、正常/加载/空/错误/禁用状态及独立音量；常驻通知显示方向和停止，结束立即撤下，避免每音频帧刷新UI。
4. FIFO第一阶段：两端自动回归/构建/lint；官方API36真实AudioTrack/AudioRecord/系统授权撤回与服务清理仪器，模拟耳机不可作为实体耳机通过。Windows原生编译和隔离helper验证。实际UI预览须单独记录；无硬件声音试听不声称听感通过。
5. 第一阶段清理释放后提交实现，登记唯一真机清单，更新维护指导/HANDOFF/RUNBOOK；候选含最新main且资格满足再另取main合入票快进，不推送。
6. 第二阶段用户集中验收：真实耳机双向媒体混播、支持/拒绝采集应用、拔插/蓝牙音质及profile、后台/锁屏/OEM、切网/停止/延迟/无回声；不以构建或合成PCM代替。

## 电脑发送端静音（2026-10-13 用户追加确认）

用户实际听到 AirPods 声音，同时电脑外放，明确要求只在耳机播放、停止共享后恢复原状态。Windows capture Bridge 获取独立原生静音租约，只改变已选 capture render endpoint 的 mute 位，不修改默认播放端、系统音量或蓝牙。先读取原值，再静音；不能取得租约或静音失败则共享启动失败。正常停止、启动回滚、采集故障、断连与父程序退出释放租约；原本静音的设备保持静音。用户主动取消静音使租约失效并停止共享，不再次强制静音。

适配入口 `audio_bridge.rs` → `native-camera/shared_mute.h`；原生子进程以 stdin EOF 识别父程序退出，命名 mutex 排除同端重复持有。强制结束静音子进程后的恢复由 Bridge 执行有界恢复；端点消失/驱动失效时只能报告失败，不承诺操作离线设备。Windows 端接口配置不触发静音，仍由已授权手机开始流程触发。五个既有音频 API 无需增加另一套共享状态；精确 stop 释放静音。

合成音频、原值两种情况、并发冲突、取消静音、强制子进程故障和父程序退出回归：活动 FIFO 下运行 `scripts/shared-audio-mute-check.py --helper <本轮helper> --endpoint <虚拟render-id> --out <独立JSON>` 及 Rust 原生 Stream 仪器测试；实际 Realtek 静音下传输/耳机听感留第二阶段。Android 发送端静音行为不在本次新增实现中。
