# LinkOS 应用内灵动岛蓝圈（2026-09-28）

用户要求在 LinkOS 应用内的灵动岛也显示蓝色圆环。沿用已有黑色胶囊、蓝色短线与渐淡拖尾：无传输时顶部呈现真实连接状态，点击进入连接页；传输存在时同一位置呈现原详情、百分比与取消操作。应用内呈现不依赖悬浮权限或后台服务开关。

## 边界与实现

- MainActivity 组合只读 PairingState / TransferState；不增加信任、业务命令或协议。空闲连接显示等待/连接中/已连接；活跃传输用快拖尾，完成闭合淡出，失败/拒绝/取消清除边线。
- `ui/IslandSurface.kt` 的非交互 AndroidView 位于 Compose 内容底层，复用 `ConnectionIslandDrawable` / `IslandBorderMotion`。背景固定28dp圆角，在紧凑/展开、宽度变化时按实际bounds重算路径；不侵占按钮触区或重复读屏节点。
- Drawable 保留后台胶囊默认半圆角/黑色；可配置应用内圆角/底色。Native View 独占附着/可见/释放清理，隐藏或离开前台停止动画，恢复继续当前轨迹；同一状态刷新不重播成功。网络和Runtime不反向依赖呈现层。
- 实际应用 widgetkit 紧凑状态/展开详情/尺寸适配，activitykit 单一状态源/终态清理/持续轨迹/减少动画，ios-hig-design 安全区/至少48dp触区/文本状态，avoid-ai-design app-component局部调整/既有黑白蓝配色。按用户蓝圈方向实施，不变更技术栈。

## 验证

在所属worktree取得共享FIFO后串行运行Android core/assemble/lint、测试APK构建，显式安装至官方 `emulator-5580`。仪器覆盖实际前台蓝色像素/位移/点击、展开背景及终态清除，复验既有边线/几何/两模块导航。另实际截图核对横竖屏、浅深色、键盘与后台关闭/无悬浮权限时应用内仍显示。真实在线转态、文件过程、OEM/读屏/大字体在唯一Real_Device_Pending登记；直接渲染夹具只证明呈现，不作为真实收发通过。
