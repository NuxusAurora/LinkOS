# Android 长边灵动岛维护

用户最新选择：竖屏左侧、横屏顶部，替代原附件的摄像头包裹/手动摄像头校准。计划 `docs/plans/Island_Cutout.md`，证据 `docs/verification/Island_Long_Edge_2026-09-28.md`，操作见 RUNBOOK“手机灵动岛长边布局”。

## 入口与归属

源码前缀 `android/app/src/main/java/dev/linkos/app/`：

| 入口 | 职责 |
| --- | --- |
| `chat/ChatService.kt` | 通知/服务、Runtime 状态订阅、草稿/展开状态、输入/发送/复制/文件、标题手势 |
| `dynamicisland/geometry/ScreenGeometryProvider.kt` / `ScreenGeometry.kt` | 每次读取 WindowMetrics、系统栏/全部切口/系统报告的手势与全屏 IME，不缓存启动分辨率 |
| `geometry/LongEdgeLayoutResolver.kt` | 纯几何：LEFT/TOP、48×190 / 190×48dp 胶囊、沿边比例、安全区域与向内展开 |
| `overlay/IslandWindowManager.kt` | 两个实际尺寸窗口、注册状态、显示/insets 监听、沿边比例、配置/IME 重算与失败/销毁清理 |
| `overlay/IslandLayoutParamsFactory.kt` | TYPE_APPLICATION_OVERLAY、LAYOUT_IN_SCREEN、fitInsetsTypes=0、ALWAYS、TOP\|START；正文展开可获键盘焦点 |
| `overlay/IslandWindowDiagnostics.kt` | debug 几何日志，不写消息、身份或认证信息 |
| `ui/LongEdgeIslandView.kt` / `ui/IslandContentView.kt` | 在实际触摸窗口内旋转标签、省略与读屏描述；可滚动黑底正文 |
| `animation/IslandAnimator.kt` | 240ms 进度，从当前帧反向、取消旧监听、尊重关闭动画 |
| `chat/ConnectionIslandDrawable.kt` | 既有连接蓝圈；背景改纯黑，认证状态仍由 Runtime/Service 决定 |

## 关键约束与已修缺陷

- geometry 不引用聊天/Service/UI；窗口层不拿 Runtime/协议/信任。Service 销毁清理订阅、动画/回调、显示/insets 监听和两个窗口；任意窗口失败回滚并提示通知入口。
- 独立注册集合管理 add/update/remove。addView 返回后、首帧前 isAttachedToWindow 仍可能 false，不能据此重复 add 或跳过移除；设备回归覆盖首帧前刷新/快速开关/销毁，避免孤立胶囊。
- IME 必须来自同一全屏坐标系的 currentWindowMetrics.windowInsets.getInsets(ime())。小正文窗的 rootWindowInsets 只描述局部交集，拿它当屏幕键盘高度会反馈偏移并挡住按钮。
- 不加全屏透明触摸窗、隐藏 API、辅助功能或 FLAG_LAYOUT_NO_LIMITS。Overlay 不能替换其他应用的系统状态栏。两窗只占实际矩形，NOT_TOUCH_MODAL 保留外围点击；系统报告的手势边界仍须 OEM 实测。
- 竖屏只沿 y、横屏只沿 x 拖；0–1 比例在本 Service 内保存，旋转/尺寸变化保留，重启中点。标签竖屏 -90°、横屏 0°，正文正常阅读，不旋转整个窗口到触区外。
- 收起隐藏 IME、保存草稿并移除正文窗，保留胶囊/比例/Drawable/服务。关闭动画期间保留正文画面，动作检查 expanded，避免重复发送。通知停止仍停止业务连接。
- 正文最大 320×340dp，空间不足限制并可滚动；动作高 48dp，窄宽单行/省略、完整 contentDescription。不能靠固定高度挤掉输入与操作。

## 更新与验证

1. 读实际源码/证据；变更后同步指导、计划、HANDOFF/RUNBOOK。新设计遵守 worktree 指导；本轮旧开发按现有 main 未提交工作例外完成。
2. 先改几何与边界用例，再改窗口/视图；业务/偏好仍按聊天指导。状态刷新不能重播连接成功外圈，不加入摄像头校准偏好。
3. 同仓库 FIFO 内**串行** android-build → android-test-build → USB 安装 → IslandGeometryDeviceTest。禁止并发覆盖同一 app/build；调查期间并发曾导致 DEX 缺类，串行 clean 重建修复，无需清用户数据。
4. `android/app/src/androidTest/java/dev/linkos/app/dynamicisland/IslandGeometryDeviceTest.kt` 8 项覆盖方向/两侧切口、内容进度/边界、IME、比例、钳制、密度/窄视口、首帧前刷新/销毁。需要可用手机与已授悬浮权限，不混跑破坏绑定的其他 instrumentation。
5. 真机核对方向 0/1/3、点击、两种沿边拖动、外围操作、输入/草稿、键盘按钮、窄分辨率、关闭动画。改设置前保存原值；结束恢复、清理本次临时文件/捕获进程，再释放票。

实际应用 widgetkit 的紧凑/展开分工与尺寸适配，activitykit 的单一实时状态、黑底/稳定入口/取消与减少动画，ios-hig-design 的触区/层级，avoid-ai-design 保留原视觉与既有蓝圈。已读 widgetkit-advanced/activitykit-patterns 的 Dynamic Island 小节，不引入 Apple API。视觉截图和功能结果分开记录。

Debug OEM 过滤日志时可暂设 log.tag.DynamicIslandGeometry=VERBOSE，结束恢复原值。官方边界：[LayoutParams](https://developer.android.com/reference/android/view/WindowManager.LayoutParams)、[WindowMetrics](https://developer.android.com/reference/android/view/WindowMetrics)、[挖孔](https://developer.android.com/develop/ui/views/layout/display-cutout)。真机状态/待测步骤统一维护 `docs/verification/Real_Device_Pending.md` 的 RD-008/RD-009/RD-024，在线生命周期/蓝圈另见 RD-006/RD-007。
