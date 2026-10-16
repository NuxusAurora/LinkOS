# 胶囊扁平化同步复验（2026-10-16）

从最新main `b3c27704d6ad834eadb19f12e51ef90c8ed2a509` 合并到island-slim；仅文档出现冲突，逐项保留主线最新状态及原设计记录，源码自动合并后复查。实现合并提交 `b211801d23be8fc024c645b2600f6694fe938a4e`。相对该main仅ChatService背景装配、LongEdgeIslandView和几何测试改变，没有Windows、协议、通知模块或功能状态改动。

## 实际设计与解耦

使用ios-hig-design、avoid-ai-design（既有组件局部审查）、widgetkit及activitykit，并读取相关紧凑/展开、字形缩放与状态生命周期参考。可见黑底/蓝线普通短轴约24dp，原44dp触区不变；字体/字形决定更大字号厚度，长标签沿用省略与完整读屏状态；Service继续拥有真实连接、草稿及手势，View只包装并绘制同一Drawable，不重建边线动画时钟。无Apple API或新依赖。

限定解耦复核通过：只检查View→Drawable/edge以及ChatService装配/销毁直接调用链，几何、WindowManager和业务状态边界保持。动态边线与终态处理沿用主线，不因视觉变薄改变连接或通知权限。

## 第一阶段 FIFO #336 passed

- 独立Gradle输出 `D:/tool/LinkOS/.builds/integrate-island-slim-20261016/android`；core98、app与test APK成功，lint0错误。Windows/协议Git差异为空，复用同源main已验证的#330结果。
- 官方LinkOS_API36_B、emulator-5582、Android16/API36 AOSP，1080×2400/420dpi，-read-only临时写层。所有ADB显式目标。
- IslandGeometryDeviceTest + IslandBorderDeviceTest `OK (14 tests)`。12组Bitmap覆盖四边×1/1.5/2倍字体，检查可见面小于触区、字形位于背景内、普通厚度约24dp；窗口注册/刷新/销毁、键盘几何和边线结束淡出包含在14项中。
- 实际四边拖动：left窗口[21,1107][136,1294]，top[450,189][625,304]，right[944,1102][1059,1289]，bottom[467,2138][642,2253]；四边截图已查看，文字居中且无裁切。实际底部外缘触区（可见黑底外）点击展开成功；输入专用integration-draft、收起再展开保留，截图已查看。没有向设备发送消息或伪造在线状态。
- 初次14项中窗口注册测试因夹具清除app后漏授SYSTEM_ALERT_WINDOW而失败1项，appops显示default/rejectTime，保存geometry-missing-overlay-permission.log。补齐模拟器测试前置后同源全14项通过。实际UI脚本最初从uiautomator找不到非焦点悬浮窗，但截图和ChatService证明已显示；改用dumpsys Window Frames定位，继续执行真实触摸，产品源码未变。
- `source-336.json`中324份非Markdown输入前后原始SHA一致。独立日志、两APK、12组Bitmap、四边/展开/草稿截图、窗口边界、smoke-result和verification-336回执均保留上述稳定目录。自有应用/服务、临时XML及AVD已结束，底层AVD的qcow2大小/修改时间前后不变；无真手机/日常程序操作。

## 第二阶段与清理

唯一清单RD-046后台胶囊子范围按实现b211801重开版本，真实OEM/触控、大字读屏、连接/传输/成功状态组合及实际IME避让待用户集中真机测试。本轮验证了几何键盘回归，没有把输入草稿截图称为真实软键盘显示通过；未部署日常两端。

第一支功能隔离已于#334合入main b3c2770；主线实际324份源码已核对，18份仅checkout CRLF/LF转换，另1文件仅末尾多余空行规范化。#334首次raw核对遇行尾差异即退出，但finish备注提前描述完成；后续完整归一比较补齐通过，纠正回执保存在前一稳定证据根main-merge-334.json。没有用失败的raw比较推导测试通过。第一支归档attach返回This worktree is owned by another task，未直接删除或修改管理元数据，暂保留原worktree；独立编译缓存仍供本任务后续第三支复用。
