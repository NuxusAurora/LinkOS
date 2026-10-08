# 手机灵动岛四边与 LinkOS 单实例（2026-09-28）

本轮用户授权替代旧长边交互：默认左边，可在同一次拖动中走遍四边；左右边文字逐字竖排，上下边横排。缩小胶囊与字号，展开为「➕ / 发送 / 收起 / 隐藏」，已展开时双击胶囊打开聊天软件。隐藏保留后台连接与草稿，通知「显示胶囊」恢复。

未连接为带渐淡拖尾的短线，3600ms 一圈；连接中 950ms 一圈。成功沿当前头部位置继续，轨迹不擦除，完成一圈闭合后停留 150ms、1800ms 淡出；同状态消息不重播。系统关闭动画时静态短线/短暂实圈。

## 解耦与尺寸

2026-10-07用户追加要求更扁、够放中间文字：可见黑底/蓝边短轴默认约24dp，随实际字号/字形自适应；窗口仍44dp以保留原点击/拖动范围，字仍居中。LongEdgeIslandView拥有DrawableWrapper与视觉边界；Service只提供原Drawable，geometry/窗口/手势及业务生命周期不变。

- ChatService 只组合真实 Runtime 快照、聊天/草稿、通知和手势命令。胶囊展示不改变信任或连接策略。
- LongEdgeLayoutResolver 保持纯几何，保存四边枚举与比例，WindowManager 独占双窗、拖动游标、测量、显示/IME 监听。厚44dp、长度随文本在64–128dp内适配，正文宽最多296dp、高按内容且最多260dp；空历史区隐藏，消息最多96dp，动作44dp。不新增全屏透明窗。
- IslandBorderMotion 为可直接验收的呈现时钟；Drawable 仅沿 PathMeasure 画轮廓和可取消动画，Service 销毁/隐藏清理，不进入 core/网络。
- Windows InstanceGuard 持有同一会话内命名内核对象；入口在窗口、托盘、身份、监听创建前获取，已有实例直接退出，异常不继续启动。退出/崩溃由 OS 释放，跨 checkout 与 debug/release 共用锁。Android 已有 singleTask Activity 和单进程 Service，沿用并验证重复启动。
- 使用 widgetkit（紧凑/展开分工、尺寸和触区）、activitykit（单一状态、连续成功轨迹和结束/减少动画）、ios-hig-design（清晰层级、系统字体/缩放、44dp动作）与 avoid-ai-design（已有纯黑白/蓝线，仅调整密度）。Apple 原生 API 不适用于 Android/Windows。

## 验证

第一阶段共用 FIFO：core/Rust/前端自动回归，Android 模拟器几何/窗口/动效测试与实际四边、动作、双击、草稿、隐藏恢复、IME、旋转截图。Windows 实际双启动核对进程及第二个启动提前退出。源码/产物摘要、票号、环境和结果写入本轮 verification。

真机 OEM 触控、手势边界、后台与实际连接转态留到 Real_Device_Pending 的本轮条目；禁止注入假在线设备。第一阶段通过清理后提交实现，再另提交清单，最新 main 无变化且干净可用时快进合入，不推送。
