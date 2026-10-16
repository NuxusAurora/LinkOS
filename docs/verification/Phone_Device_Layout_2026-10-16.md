# 手机设备优先布局验证

客户端日期2026-10-16。用户批准设备优先预览并授权修改；独立codex/phone-device-layout，基线5cbe14abaf03f40d5309b0a8c08c8d9b82d0873b。持久证据/产物D:/tool/LinkOS/.builds/phone-device-layout-20261016；预览源仅作设计参照，不将其浏览器检查当作应用验收。

## 状态

布局候选在旧基线完成#335的UI/core/构建第一阶段；待同步最新main并完成最终集成复验。无真机操作、日常应用覆盖或推送。

## 范围与解耦

设备/聊天/设置、快捷入口、设置归位、草稿/intent、外设目录分区、投屏当前目标与全局停止。约定见Phone_Device_Layout计划；协议/core/Runtime不在本轮改动范围。后置代码结构检查待最终diff。

## 已知环境与准备记录

同仓库队列v1；#328为另一工作区活动回归，保留其状态。一次隔离纯编译启动后确认该票占用并立即Ctrl-C，输出只到Gradle单次daemon提示；未作为通过证据、未启动本轮设备测试。随后进程核对仅24312/45992指向feature-isolation的Gradle，另47820为其他任务的LinkOS_API36_B模拟器，本轮不停止或接管。该次未生成可交付证据。

本轮后续所有构建/回归/AVD在取得自身active/ready资格后执行。复用现有JDK/Gradle依赖缓存，项目缓存和输出隔离；共享缓存受Gradle锁和FIFO约束。

## 第一轮 #329（failed）

隔离Gradle core/test APK/lint构建成功，lint无Error；APK877f6a6f、仪器31723a4a。API36官方AVD LinkOS_API36/emulator-5580实际启动与设备页截图home-initial.png；23项仪器中20通过、3 UI失败（instrumentation-329.log）。既有三导航/草稿/密钥3项及其他纯仪器通过；新页测试初次节点查找/切页、名称按钮失败，保留错误与device-name-failure-329.txt（字段仍为旧名称，保存节点disabled）。

单跑新页两项同样失败，日志终端保留；未将旧截图或构建算通过。读取实际快照后补UiAutomation清缓存/等待新的可编辑节点及值落地，待重新验证。结构复核发现主窗不应订阅包含每帧Bitmap的CapturePreview，改投影为去重Boolean；确认/准备/实际共享分别展示阶段，导航选中沿用蓝色。#329应用/Gradle/AVD已停止后failed释放；模拟器短时-kill辅助进程无采集/监听资源，不操作其他工作区。

## 第二轮 #332（failed）

APK3b09a16d、仪器56f05d63；构建/lint通过、core同源复用。仪器23项中22通过（含草稿/重建/名称恢复），新首页测试对已选中“设备”节点调用无障碍click缺少action：诊断树显示当前页与selected导航存在，用户实际点选/其他导航正常。下一轮令测试从明确聊天态进入设备页，不修改产品选中语义。测试输出脚本GBK打印Unicode异常，但UTF8完整仪器日志已先落盘，以instrumentation-332.log判定失败；安装辅助截图与仪器启动短时重叠，启动截图不用于验收，后续独立visual脚本截图有效。

visual.py实际捕获设备/设置/聊天/文件分段/剪贴板/通道/权限/外设/目录/通知、浅深、320dp与1.3字体、横屏焦点；系统尺寸/字体/方向/主题均已恢复。横屏焦点截图未显示软键盘按键，不能作为完整IME通过；下一轮显式配置硬件键盘下显示IME并核对实际输入法状态。图形样式发现容器仍默认紫色，随后统一PhoneTheme蓝色主色/容器，permission特殊页缺失回退应用设置；发送成功返回消息分段。#331等待时撤回，补API34测试兼容保护与长名称限宽；#332清理后failed释放。

## 第三轮 #335（UI阶段passed）

135份Android输入摘要8b605e1f6d73f9fcd70c6e5a5cf1a0cc40aa215b36a01728e17b892c2fef054e，前后完全相同；APK7e0b13076d8828a6968affc46d87452932418874477d54b8b42e8ae60a5ecffe、仪器b839f39531934b63cac2d6e9c63cb425a2fac1ed19d40654e14ee729099a742f。core92与前轮同源复用；两APK及lint成功，仪器OK (23 tests)：三导航/密钥/草稿/重建/名称/独立入口/证书/运输分类/迁移/几何。完整build-335.log、instrumentation-335.log保存于持久根。

实际应用截图device/settings/chat等浅深、320dp/1.3字体、横竖均已查看；显式显示硬件键盘下IME，landscape-ime-state.txt及chat-landscape-ime-dark.png确认键盘实际显示，输入与发送仍可达。narrow大字内容可滚动，底部主导航稳定；未将空态截图作已连接或媒体动作成功证据。设置/尺寸/方向/字体/IME偏好恢复，应用/Gradle/AVD已停，票已释放。

限定解耦复核当前通过：纯UI快照/枚举回调→Main组合→既有Controller命令；CapturePreview只投影去重active布尔值；准确ID媒体停止与全局收件不受子页面销毁；协议/core/Runtime无本轮修改。预览示例未进入应用。真实活动媒体/接收/权限/OEM仍需第二阶段。

测试中main前进到b3c2770（会话隔离集成），本候选尚未含该提交，先保存本轮提交再按规定merge --no-commit --no-ff并复验。重叠的Main/PeripheralActivity所有权释放及新的TLS分页夹具需保留，最终阶段追加真实PeripheralBridgeDeviceTest（分区需先进入共享文件夹），不复用旧基线为新树通过。
