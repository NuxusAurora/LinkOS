# 手柄陀螺仪与独立开关（2026-10-26）
实现 2a6c06ccdfeb19cb5ae0b2004870fb74b83feb04；基线855f92a818a316e1e5890544e7f7ac9ae779a8da，沿用codex/phone-gamepad。用户选择顶部独立“体感 开/关”，默认关、不依赖LT；设置保存灵敏度/水平与垂直反转，原音量映射入口归入“设置”。候选模块1.3.0/code4包含前轮音量，尚未发布；正式仍0.2.27/code30与内嵌1.1.0/code2。未安装日常、未推送。

## 完成与解耦
限定调用链复查通过：AndroidGyroSource仅适配TYPE_GYROSCOPE/20,000微秒监听，GyroSource可替换采样；GyroMotion/GyroConfig为无UI/存储依赖的纯映射，GyroInput独占开关/最新样本/监听代次，EmbeddedGamepad组合原输入窗口与生命周期。未修改主程序运行代码、Windows、v1字段或宿主API1；主APK SHA与前轮相同，包内无GyroInput或组件assets。

体感开启且当前控制resumed/ready才采集；未开始可预开但不采集。关闭只停体感，普通手柄保留；停止/失焦/暂停/设置/离开重置关，开关不保存。停止前作废代次，旧回调不恢复；150ms无新数据归零，拒绝非有限/旧时间/未来数据，旋转改变不复用旧轴样本。缺源/注册失败只显示短状态、不阻断普通控制、不逐帧重试。无高采样权限/后台服务/原始运动存储。

按Display物理方向映射0/90/180/270=(wx,wy)/(-wy,wx)/(-wx,-wy)/(wy,-wx)，rx=-屏幕Y、ry=屏幕X；0.015rad/s噪声阈值、35ms低通，角速度不积分。0.25–4倍灵敏度/横纵反转，右摇杆触屏与体感相加后径向限制32767，其他字段保持。InputWindow只排原始触屏/按键，真正发送时合成最新体感，避免关闭后复放排队的旧体感；在途仍按既有ACK/500ms看门狗处理。

GyroSettings在现有noBackupFilesDir/modules/gamepad/gyroscope.json原子保存v/sensitivity/invert_x/invert_y，1024字节/类型/范围校验，坏配置回退。开关不保存，卸载随固定组件目录清除。此目录是与主程序卸载的必要既有边界，无循环或反向依赖。不提供原生DS4/DualSense/鼠标运动协议，游戏自身摇杆死区和握持轴向仍须真机调整。

## 第一阶段
- #1176：模块/主APK/仪器及模块lint构建通过，功能未执行；核对官方Display物理方向后修正90/270符号，先按not-run清理释放，再修改复验。
- #1177：最终主/模块/两仪器APK构建、模块lint0错误/10警告、实际公钥签名fixture/同签/无launcher通过。官方LinkOS_API36，Android16/API36，emulator-5580只读无窗口实例：GyroDeviceTest10+原输入12=22，EmbeddedModuleDeviceTest8+开关设置/保存/重开/卸载1=9，真实SensorManager/AVD注入1，1.3字号体感/音量2，共34次通过。
- 原生测试由scripts/check-gamepad-gyro.py等待仪器标记后注入0.4:0.6:0，实际首个滤波帧rx=-5705、ry=-8558；关后中立并保持本地控制ID，再开可注册，失焦/暂停注销且listener=null。测试先解绑Binder/定时器，只准备离线输入前置字段并冻结InputWindow时钟；没有伪在线设备或网络ACK。证明Android采样到模块快照，不是手机到Windows游戏。
- 默认2400×1080与1.3字号的直接开关/设置/原音量入口截图已查看，原生列表/标签/关闭未裁切。字体恢复1.0，gyro恢复原0:0:0，无reverse；构建/仪器/自有AVD均结束。
- 被测19输入规范SHA-256：2ba9ad07ba47ecea9b88618279e63fd676b2a5ab2141157a786502ad2790080e。

| 验证包 | 字节 | SHA-256 |
| --- | ---: | --- |
| 主APK（运行代码未改） | 41111240 | 2613d12db652b2cec9b8abb29f97dd1149bba3a5d49309bfd7b9232144755755 |
| 模块1.3.0/code4 | 2618793 | beb2398369a24c2e572242a15ae25eb39018a2f2959e9cf1241f8588c3fea5cf |
| 模块仪器 | 2236038 | 684819cf1898476cdb53677cddb9e21c641a6133155a056b3339a41d7db9b2d1 |
| 主仪器（精确签名fixture） | 3746456 | 6afbeed971adbd21818f9de83d40830b5a77232229a0e092693464c98f32fc74 |

## 复跑/复查
先FIFO，复用JDK21/SDK36与gradle-home，隔离项目缓存；执行:gamepad:assembleDebug/:gamepad:assembleDebugAndroidTest/:gamepad:lintDebug/:app:assembleDebug。scripts/package-gamepad.ps1 -Platform android-embedded以主APK核同签并签清单；实际payload.apk/latest.json/latest.json.sig置于独立test-assets/gamepad，以-PgamepadTestAssets=<test-assets>构建:app:assembleDebugAndroidTest，fixture只进入仪器。

目标-s emulator-5580安装模块/仪器，运行GyroDeviceTest、GamepadKeysDeviceTest、GamepadInputDeviceTest、InputWindowDeviceTest，须OK (22 tests)。移除本次dev.linkos.gamepad/test再安装主/仪器，运行EmbeddedModuleDeviceTest与GyroHostDeviceTest#switch_is_direct_off_by_default_and_settings_persist_without_enabled_state，须OK (9 tests)。原生采样：rtk proxy py -3 -B scripts/check-gamepad-gyro.py --serial emulator-5580 --ticket <活动票> --owner <原owner> --output <独立缓存>/native.log。脚本先校验当前工作区active/ready、拒绝非AVD，等待awaiting_injection才注入，验证received与OK (1 test)，finally恢复原sensor、失败清理自有仪器；不安装/启动AVD或创建/关闭票。不得并发启动另一uiautomator客户端。大字追加两UI方法，结束还原字体。

实际应用ios-hig-design/avoid-ai-design：原生直接按钮明确开关状态/动作，单选灵敏度及带当前值列表、安全区/系统字号/原生触点，无介绍卡片/装饰；默认/大字已预览，Apple API/评分不套Android。按requesting-code-review复查本次diff与调用方，源隔离、代次清理、原始边沿与停止均有回归，无剩余可操作代码问题；解耦结论与功能结果分别如上。

依据：[运动传感器](https://developer.android.com/develop/sensors-and-location/sensors/motion_sensors)、[坐标/采样与注销](https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview)、[Display物理旋转](https://developer.android.com/reference/android/view/Display#getRotation())、[AVD传感器命令](https://developer.android.com/studio/run/emulator-console)。真实OEM轴向/传感器禁用/缺失、游戏死区/灵敏度/延迟与Wi-Fi端到端仍RD-104待用户集中真机测试。

## 后续与清理
RD-104已登记；#1178预检把共享.tools内Java工具进程误计为main占用，按failed释放且main无变化。只读核实Gradle日志的currentDir为独立sky-island-game工作区，未动其进程/文件；重新领#1179，将固定9dcd8e0fc6d09fd88bc974433921ef9a11f5e728（实现2a6c06c及文档）快进main，原855f92a。合后19输入规范摘要2ba9ad07一致且工作区干净，票立即释放。后续仅文档收尾、运行内容未变，复用#1177；本轮不发布、日常安装或推送。

已删除D:/tool/LinkOS/.builds/gamepad-gyroscope-20261026及本worktree的android/.kotlin、android/app/build、android/core/build、android/gamepad/build，共5224文件168733493逻辑字节，确认精确目录不存在；APK/签名fixture/原始日志/截图/报告不可用，后续按配方重建。两自有.tools与windows/node_modules junction已移除，共享实际目标与其他任务构建保持。删除前核无Git跟踪及深层重解析点；不是实际磁盘净释放测量。沿用本聊天primary checkout此前管理工具保护，保留小型干净源码，不绕过保护强删。工作登记已清除，其他任务条目保持。
