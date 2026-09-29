# Android 12+ 灵动岛长边定位

> 历史方案：最新用户授权已由 [Island_Perimeter.md](Island_Perimeter.md) 的四边拖动、竖排文字、紧凑尺寸与新动作替代。以下尺寸/手势和验收只描述旧版。

用户附件最初要求摄像头顶部定位；真机检查后用户改为沿长边放置，并明确选择“竖屏左侧、横屏顶部”。以最新选择为实现目标：竖屏标签旋转 -90°，横屏标签横排；正文始终正向阅读。标准 Overlay 无法替换所有应用的系统状态栏，窗口避开状态栏、挖孔、导航和系统手势区域。保留聊天、连接、草稿、复制、文件和服务生命周期。minSdk 已为 31，不加 Android 11 以下分支；不用隐藏 API、辅助功能或全屏透明窗口。

## 解耦约定

- ChatService 继续组合已有 Runtime、通知和聊天视图，不改变协议/信任或连接策略。
- geometry 读取当前 WindowMetrics / WindowInsets / DisplayCutout，resolver 只计算几何；不引用 Service、聊天或 UI 状态。每次配置/显示/IME/尺寸变化重新读取。
- IslandWindowManager 独占两个紧贴实际视图的窗口：48×190dp 竖屏胶囊 / 190×48dp 横屏胶囊，以及最大 320×340dp、可滚动的聊天内容。竖屏向右展开、横屏向下展开，不移动胶囊锚点；空间不足按可用范围限制内容。胶囊与内容相隔 4dp；外围点击由原应用接收。
- 按住胶囊或标题只能沿所在长边拖动；保存本服务实例内的 0–1 相对位置，旋转/尺寸变化重算，不跨重启持久化。摄像头包裹、相对摄像头校准由新方向取代，不列为待实施功能。
- 动画仅更新内容窗口尺寸与位置，240ms；关闭/重入从当前进度反向，取消旧帧，系统关闭动画时直接到终态。收起保留草稿，关闭键盘和内容窗口，胶囊与后台服务继续存在。
- Service 销毁清理窗口、显示监听、动画、订阅；添加任一窗口失败时回滚。系统状态栏仍在 Overlay 上方，必须真机核对点击及遮挡，不能用编译代替。

## 实现与验证入口

1. `dynamicisland/geometry`：WindowMetrics/Insets → ScreenGeometry → LongEdgeLayoutResolver，覆盖方向、系统区域、拖动比例、IME 与内容动画边界。
2. `dynamicisland/overlay`：统一 LayoutParams（fitInsetsTypes=0、CUTOUT_MODE_ALWAYS、LAYOUT_IN_SCREEN、TOP|START），显式应用安全边界；显示/insets/配置变化重算，RTL 将物理左坐标转换为 START 偏移。
3. `dynamicisland/ui`：LongEdgeIslandView 在实际触摸窗口内旋转标签；IslandContentView 自适应可滚动正文。`animation/IslandAnimator` 负责可取消进度。
4. FIFO 资格内串行构建、USB 安装、`IslandGeometryDeviceTest` 和真机方向/点击/键盘/旋转/分辨率检查。命令与后续矩阵见 RUNBOOK，实际证据见 `docs/verification/Island_Long_Edge_2026-09-28.md`。

## 调查历史（不作为最终布局验收）

- 队列 #8：USB PLA-AL10 Android 12，旧请求 y140 / 实际 y278，新请求/实际 y0。证明显式窗口坐标生效；状态栏仍在 Overlay 上层。
- #9：真实 cutout Rect(512,0,804,138)，摄像头小窗与内容窗定位/外围点击和旧 5 项几何测试通过，但点击入口挤在状态栏下方；用户据此改为长边。期间错误地并发启动两个 Gradle 构建导致 APK DEX 缺失，已串行 clean 重建并检查 DEX/重装修复，未清应用数据。
- #10：动画版只完成构建，用户调整目标时尚未安装/验收，票以 interrupted 释放。最终结果单独记录。

不启用 FLAG_LAYOUT_NO_LIMITS。实际适用 UI 指导：widgetkit 的紧凑/展开内容分工与尺寸适配；activitykit 的单一实时状态、黑底、稳定入口及取消/减少动画；ios-hig-design 的 48dp 入口/动作触区、层级和可读性；avoid-ai-design 保留已有功能视觉、使用纯黑白与既有连接蓝圈，无额外装饰。Apple API 不进入 Android。多系统/机型矩阵按 RUNBOOK 和最新 verification 记录，不以本台华为代替 Android 13–15、其他挖孔/无挖孔/折叠屏。
