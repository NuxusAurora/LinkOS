# 手柄陀螺仪（2026-10-26）
用户授权LinkOS接入陀螺仪；以855f92a为基线继续原手柄worktree。范围是现有Xbox手柄输入中的右摇杆体感映射，不声称原生DS4/DualSense运动报告或鼠标输入。用户选择独立开关按钮：顶部“体感 开/关”直接切换，默认关闭，停止/失焦/退出重置为关，开关不持久化；灵敏度和水平/垂直反转单独保存。兼容原触屏和自定义音量键；不升级主APK/Windows宿主或改变v1字段。

## 解耦与生命周期
AndroidGyroSource仅封装SensorManager的TYPE_GYROSCOPE和50Hz前台监听；通过GyroSource可替换验证，无全局传感器对象。GyroMotion只负责显示方向坐标、角速度死区/滤波/限幅和过期归零。GyroInput拥有设置、监听代次和组合；EmbeddedGamepad只组合生命周期和现有输入窗口，GamepadView保持触屏/硬件原有职责。配置在现有modules/gamepad内AtomicFile保存，卸载随目录删除。UI使用原生列表/单选，顶部“设置”→“体感设置”进入，设置先停止控制；原音量映射入口一并归入设置。

只有已开始并ready的前台控制可采集；用户开启体感且控制ready期间才采集，关闭只停止体感、保留触屏和按键；松开/停用/失焦/后台/断线/退出注销、清空，不因重连恢复。旧监听回调、非有限值、时间逆序/过期或旋转切换不能残留运动。注册失败/硬件缺失显示短状态，仍可普通手柄操作。采样只更新最新值，沿现有30Hz完整快照发送，不把每个传感器事件排为按键边沿。右摇杆与体感相加并径向限幅；原左摇杆/按钮/扳机保持。

## 验证
实现2a6c06c，第一阶段#1177共34通过，尚未发布；实际摘要/限制见../verification/Gamepad_Gyroscope_2026-10-26.md。
先FIFO：模块APK/仪器/lint和纯映射/可替换Source的方向/符号/组合/迟到/过期/注销回归；主APK与带实际签名载荷的仪器APK。API36实际传感器注册/模拟器sensor注入、宿主生命周期、设置保存/重开/随模块卸载、原音量/触屏回归和默认/大字原生页面。不能用模拟器证明OEM/真实握持轴向/游戏死区与手感，全部扩展RD-104待集中。通过后实现提交、登记真机文档、FIFO快进main；不发布/日常安装/推送。

依据：[Android运动传感器](https://developer.android.com/develop/sensors-and-location/sensors/motion_sensors)、[传感器坐标/生命周期/采样限制](https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview)、[SensorEvent角速度](https://developer.android.com/reference/android/hardware/SensorEvent)、[SensorManager方向重映射](https://developer.android.com/reference/kotlin/android/hardware/SensorManager)。50Hz不申请高采样率权限；游戏自身右摇杆死区需真机按游戏调整灵敏度，非通用原生运动协议。
