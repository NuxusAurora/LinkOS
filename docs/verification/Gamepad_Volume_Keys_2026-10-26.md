# 手柄音量键自定义（2026-10-26）

实现 3390cfe837cf45faa8b3f38a28b9261fe72d2281；基线8bb93731632625ab4ce469d8c475ebb57571b45d，独立codex/phone-gamepad。用户要求玩家自定义两个音量键；顶部“按键”分别选择数字键/扳机或系统音量，默认加LB、减LT。候选组件1.2.0/code3，正式仍0.2.27/code30 + 1.1.0/code2；本轮未发布、未安装日常、未推送。

## 完成与解耦
限定调用链复查通过：仅可选模块GamepadKeys拥有Bindings/按住状态，EmbeddedGamepad根View接收本窗口事件，GamepadView通过只读State合并触屏快照并显示按键状态，沿用InputWindow/CoreLink/Binder/隧道协议。主APK与Windows运行代码、协议字段及host_api=1保持，主APK检查无GamepadKeys实现/组件assets。根View保留触摸模式焦点，按键事件到达后只在输入状态改变时排边沿；100次repeat不挤满原4项队列。

配置由GamepadKeySettings在现有noBackupFilesDir/modules/gamepad/volume-keys.json原子保存，v/up/down枚举、读取上限1024；坏配置回退LB/LT，写成功后才更新内存映射。此固定目录是与主程序组件存储/卸载的必要既有边界，已明确记录；不使用主程序共享偏好、不增加主程序反向依赖。卸载实际删除配置且保留LinkOS。

停止/失焦/后台/设置先清空；已接管键的迟到UP被消费，旧repeat不恢复按住状态；下次新按压正常。双物理键同目标独立释放，硬件与触屏按位合并，扳机取最大值，反向方向键归中。硬件扳机按下255/松开0，半按仍通过触屏。系统音量/未开始走系统，无无障碍或全局键拦截权限。

## 第一阶段与失败更正
- #1171：模块/主APK及仪器构建、模块lint0错误，API36输入12项通过；主宿主原6项通过，新UI项超时，ADB退出0仍按失败。诊断发现冷启动System UI ANR遮挡；并发外部uiautomator诊断会干扰仪器UiAutomation，后续避免同时使用。
- #1172：补精确失败步骤/截图和实际Activity分发用例，主仪器增量构建通过；原宿主6项通过。清除模拟器系统窗口后，截图证实选项列表默认定位LB，A在上方，测试需真实滚动。Activity分发首个DOWN失败证实根View无焦点；关闭票后才修复生产焦点与测试滚动。
- #1173：最终模块/主/仪器APK构建、模块lint0错误（10警告），新签名实际载荷加载验证通过。官方LinkOS_API36、Android16/API36、emulator-5580只读无窗口实例：GamepadKeysDeviceTest7 + 原GamepadInputDeviceTest3 + InputWindowDeviceTest2 = 12；EmbeddedModuleDeviceTest8；1.3字体的UI保存/重开/卸载1，共21次通过。实际默认/大字2400×1080截图已查看，选项和关闭操作无裁切。
- Activity用例仅为离线窗口输入边界，先解绑并移除定时器，再在测试中设置本地输入前置状态；真实Activity.dispatchKeyEvent进入下载模块View，100repeat后租约字段保持、UP归零、失焦清空。没有建立伪在线设备，也不把该测试算真实电脑/游戏响应。
- 全部仪器/AVD/构建已结束，font_scale恢复1.0，无reverse映射。源码12输入规范摘要：8329cce5e1d4409516c9070620352de85658f076a171d5a9b919f22321212cf8。

## 构建与复跑
在任务worktree先FIFO，复用.tools/java JDK21、Android SDK36、.tools/gradle-home，项目Gradle缓存放任务独立目录。执行:gamepad:assembleDebug、:gamepad:assembleDebugAndroidTest、:gamepad:lintDebug和:app:assembleDebug。scripts/package-gamepad.ps1以android-embedded打包并签名，主APK作为同签参考；组件无launcher。

把实际payload.apk/latest.json/latest.json.sig复制到独立test-assets/gamepad，使用-PgamepadTestAssets=<test-assets>构建:app:assembleDebugAndroidTest，仅仪器APK包含载荷。目标-s emulator-5580，安装模块APK/仪器APK运行上述12项后卸载dev.linkos.gamepad/test，再安装主/仪器APK运行dev.linkos.app.modules.EmbeddedModuleDeviceTest（必须OK (8 tests)，不只看进程退出码）；大字追加该类#volume_key_choices_are_linkos_ui_persist_and_uninstall_with_module。冷启动先确认sys.boot_completed=1和系统窗口正常，期间不启动第二个UiAutomation客户端。

| 验证包 | 字节 | SHA-256 |
| --- | ---: | --- |
| 主APK（运行代码未改） | 41111240 | 2613d12db652b2cec9b8abb29f97dd1149bba3a5d49309bfd7b9232144755755 |
| 模块1.2.0/code3 | 2573965 | 172aad99f3aba49631b5c3328ab9f33079c4e1cef709a68b24536e6529605c7d |
| 模块仪器 | 2175149 | 4a060bc06f4a56e6ab2ad70563c3b795bd2c8c8f397232ca181792ef13295eb0 |
| 主仪器（含精确签名模块fixture） | 4588229 | f7a4b4e288376cdb4364ede157b8d00bbbe72f4fee23e75476f4c5fa30836d9f |

## UI与代码复查
实际使用ios-hig-design的原生单选/选中态、显示当前值的两行列表、可滚动选项与明确关闭操作；沿用安全区/平台字体，顶部只增加“按键”。avoid-ai-design检查无介绍卡片、渐变/徽章或营销文案。默认及1.3字体已实际预览；Apple专用评分/API不用于Android。按requesting-code-review复查本次全部diff与调用方，焦点/重复/释放/持久化/卸载问题已通过对应回归，无剩余可操作代码问题。

硬件事件与焦点依据：[Android输入事件指导](https://android.googlesource.com/platform/frameworks/base/+/63f1e2fb6b7102490b11523589b82c2101d3c079/docs/html/guide/topics/ui/ui-events.jd)。真实OEM音量拦截、同时多指与游戏端到端、延迟/触感仍RD-104待用户集中真机测试；不把模拟器当真实游戏验收。

## 后续与清理
RD-104已登记，本地实现3390cfe与文档8182018由#1174将固定81820187426db5adf5e0ffbfd948e917f2ba0268快进main（原8bb9373），合后12输入规范摘要8329cce5一致且主线干净，合入票立即释放。此处收尾仅文档，无运行内容变化，不重复业务测试；本轮不发布、日常安装或推送。

合入后已删除本任务D:/tool/LinkOS/.builds/gamepad-volume-keys-20261026及worktree内android/.kotlin、android/app/build、android/core/build、android/gamepad/build，合计5203文件、174480135逻辑字节；原始APK/签名fixture/截图/日志/报告已不可用，后续按配方重建。两自有.tools、windows/node_modules junction已移除，D:/tool/LinkOS共享工具与依赖实际目标保留。所有精确目录确认不存在，无Git跟踪内容或深层重解析点；不是实际磁盘净释放测量。沿用当前聊天primary checkout的管理保护（此前归档工具已拒绝），只保留小型干净源码，不绕过保护删除。工作登记已移除，其他任务保持。
