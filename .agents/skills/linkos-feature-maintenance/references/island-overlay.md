# Android 四边灵动岛维护

## 系统实时通知优先（2026-12-01）

后台胶囊启用时，手机发起的文件传输和手动接收的文件优先交给系统展示。`TransferController` 在只读 `TransferState.userInitiated` 标注发起或手动接收。`dynamicisland/SystemTransferIsland.kt` 只将准备、等候、传输及校验映射为通用文案和实际百分比。自动接收、媒体剪贴板、聊天、空闲连接和传输终态都没有实时通知。通知点按回到应用内传输卡片，文件名、设备名、路径和聊天内容留在各自原入口。

顺序为已配置且允许焦点通知的 HyperOS 3 超级岛、Android 16 Live Updates、已获悬浮权限的 LinkOS 四边胶囊。`XiaomiTransferIsland.kt` 用公开设置与厂商 provider 识别协议和权限，在本地通知附带模板数据。通知进入活动列表只能证明 Android 已收下通知，小米设备是否真实上岛须实机验证。Android 16 额外按系统 `FLAG_PROMOTED_ONGOING` 确认。系统呈现时暂停收起胶囊，已展开编辑及短时剪贴板操作可先结束。系统拒绝/降级、结束或断连后按现有权限恢复胶囊。隐藏或停止后台服务会移除传输通知。应用内传输详情、取消、胶囊草稿和原剪贴板焦点仍由原入口管理。

小米接入需为 `dev.linkos.app` 的对应签名开通并通过文件传输场景审核。以 Gradle 属性 `linkosXiaomiIslandAppId` 和 `linkosXiaomiIslandBusiness` 提供官方 App ID 与获批的场景标识。默认构建不配置这两个值，调试包和正式包使用各自登记的签名。运行依赖普通通知权限、未关闭的“文件传输进度”通道及系统对应开关。系统已为 LinkOS 开放 Live Updates，或设备符合超级岛版本及配置要求时，可在未授权悬浮窗的情况下开启后台服务。可从应用“系统权限”授予悬浮窗权限，再由后台服务通知的“显示胶囊”恢复四边胶囊。[小米开发指南](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2131) · [小米接入流程](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2132) · [Android Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update)

复验时在测试队列内运行 Android `:core:test`、两个调试 APK、`SystemTransferIslandDeviceTest` 和原胶囊几何、边线与应用内传输装饰测试。API 36 的无权限分支检查回退，已开放实时通知的系统用仪器参数 `-e requireLiveUpdate true` 核对系统标志、更新和回收。小米认证、上岛外观、降级策略及其他厂商的状态栏表现按唯一真机清单验收。

2026-10-28当前手动点击回退：无新内容/空/不支持/读取失败或短焦点超时，释放紧凑焦点并展开聊天，保留共享开启/草稿；新内容发送保持紧凑，自动失败不展开。入口/清理/验证及限制集中[剪贴板指导](clipboard.md#无新内容时展开聊天2026-10-28)，替代下方旧无内容不展开约束。

2026-10-23最新用户交互覆盖下方历史手势：展开时单击胶囊收起（显示“点击收起”），不再使用展开双击打开主窗；共享ready时收起胶囊为“点击粘贴至电脑”，粘贴/空/重复/失败不展开正文，未就绪仍可点开聊天。成功仅原电脑applied ACK/媒体完成后显示“粘贴成功”，本地读取/发送接受不算成功；状态停留后回动作提示。ChatService拥有短反馈/取消，窗口与几何层不读ClipboardController，44dp触区及尺寸/动效不改。相关CopyGestureDeviceTest覆盖ACK前后、手动成功/空重复、展开点收起，IslandClipboardScenario草稿改在关闭共享时验证；准确证据集中Daily_Copy_Paste_2026-10-23记录，未据此修复RD-089的Chrome自动触发失败。

2026-10-16同步main b3c2770后的实现b211801与#336证据见 docs/verification/Island_Slim_Integration_2026-10-16.md。24dp可见面与44dp触区分离、同一Drawable动画/状态归属保持；AVD四边及字号/交互已复验，真实IME/OEM与状态组合仍待RD-046。

## 应用内蓝圈（2026-09-28）

应用内入口 `MainActivity.kt` 在TransferState idle时显示 `ui/TransferComponents.kt::ConnectionIsland`，其他状态保留TransferIsland详情；点击连接胶囊进入连接页。两者经 `ui/IslandSurface.kt` 共用 `chat/ConnectionIslandDrawable.kt` 的蓝色拖尾和成功闭合淡出。Activity仅组合只读快照；无传输等待/连接中/成功分别映射IDLE/CONNECTING/CONNECTED，活跃传输映射CONNECTING，完成映射CONNECTED，其余终态传null清除边线。业务状态机/权限/信任不随呈现改变。

IslandBorderView作为底层装饰，不点击、不读屏；实际尺寸变化重算28dp圆角路径。Drawable默认参数仍适用于后台半圆角黑胶囊，应用内使用原171719底色。隐藏/窗口不可见/移除时setVisible(false)取消动画及Runnable，恢复可见时继续轨迹，重复同状态不重播；onRelease再清理。维护布局时保留至少48dp触区/文本stateDescription、原传输百分比/详情/取消、无悬浮权限和后台关闭时的应用内呈现。

计划与边界见 `docs/plans/InApp_Island_Ring.md`；仪器入口 `ui/InAppIslandDeviceTest.kt`，连同边线/几何/模块导航在显式API36 AVD按FIFO运行。实际应用内横竖屏/浅深色/键盘截图另核对；夹具终态渲染不代表真实连接/文件成功。第一阶段结果见 `docs/verification/InApp_Island_Ring_2026-09-28.md`，第二阶段统一登记Real_Device_Pending。

2026-09-28 附件菜单：ChatService拥有attachmentsExpanded，＋仅切换正文底部44dp等宽图片/文件行，不重建输入框；窗口refresh重新测量。配置变化保留菜单/草稿，collapsePanel/removePanel清菜单。openChat分别传pickImage/pickFile，MainActivity一次消费并复用既有pickFile(image)，结果/异常仍走原处理。不能直接从Service读取Uri或绕过认证；不新增core依赖。API36 #25菜单/两选择器/取消/草稿/旋转通过，真实图库/在线发送待RD-027；见 `docs/verification/Attachment_Options_2026-09-28.md`。

最新授权见 `docs/plans/Island_Perimeter.md`：默认左边，可同一次拖动遍历四边；左右逐字竖排、上下横排。原 `Island_Cutout.md` 与 `Island_Long_Edge_2026-09-28.md` 为旧固定长边方案/验收。当前证据见 `docs/verification/Island_Perimeter_2026-09-28.md`，操作见 RUNBOOK“手机灵动岛四边布局”。

## 源码与状态归属

前缀 `android/app/src/main/java/dev/linkos/app/`：

| 入口 | 职责 |
| --- | --- |
| `chat/ChatService.kt` | 真实Runtime订阅、通知/服务、草稿/展开/隐藏、动作及标题手势；保留隐藏前的位置快照 |
| `dynamicisland/geometry/ScreenGeometryProvider.kt` / `ScreenGeometry.kt` | 每次读取WindowMetrics、系统栏/全部切口/手势与全屏IME，不缓存启动分辨率 |
| `geometry/LongEdgeLayoutResolver.kt` | 纯几何，LEFT/TOP/RIGHT/BOTTOM、厚44dp、长度随文本在64–128dp内适配、指针投影/6dp角落滞回、沿边比例、安全区和向内展开 |
| `overlay/IslandWindowManager.kt` | 双窗注册、显示/insets监听、beginDrag游标/moveBy投影、位置快照、正文测量、配置/IME及失败清理 |
| `overlay/IslandLayoutParamsFactory.kt` / `IslandWindowDiagnostics.kt` | 标准Overlay参数；debug几何日志不写消息/身份 |
| `ui/LongEdgeIslandView.kt` / `IslandContentView.kt` | 11sp竖排/横排、代码点省略与读屏描述；按内容测量的滚动黑底正文 |
| `animation/IslandAnimator.kt` | 240ms展开进度，反向/取消/关闭动画 |
| `chat/ConnectionIslandDrawable.kt` / `IslandBorderMotion.kt` | PathMeasure单短线/渐淡拖尾、纯呈现时钟、成功连续轨迹/闭合/淡出 |

## 约束与更新步骤

- 2026-10-07扁平胶囊：LongEdgeIslandView.setCompactBackground用DrawableWrapper保持原44dp窗口/触区，只将黑底及同一蓝边Drawable在短轴居中收至约24dp。厚度至少容纳实际字体高度/竖排最宽字形加8dp，字体放大自动增加；原11sp及其44dp窗口上限沿用。左右变窄、上下变矮；切边和标签变化只刷新包裹Drawable边界，不改变Service连接状态、窗口几何或动画时钟。不要直接将ChatService的background恢复为decoration，也不要把24dp误用成触区大小。专项证据见 `docs/verification/Island_Slim_2026-10-07.md`。

<!-- 旧分支历史记录，当前整合版本以本轮证据为准。 -->
剪贴板单击共享：用户授权见 docs/plans/Island_Clipboard_Tap.md。IslandWindowManager.setCompactFocusable 仅改收起窗口焦点参数，FLAG_ALT_FOCUSABLE_IM 避免接管输入法；LongEdgeIslandView.onWindowFocus 仅回报实际焦点。ChatService 校验用户单击与共享就绪、调用系统剪贴板适配器一次后立即解除可焦点状态，1200ms/失焦/隐藏/停止清理。无新文本或共享关闭继续原聊天；窗口层不导入剪贴板/Runtime。同步中/ACK终态只显示安全摘要，沿用44dp触区、64–128dp长度与四边排字，不增加窗口或动画。测试/真机限制见 clipboard.md 与专项验证。

- geometry不引用聊天/Service/UI，窗口层不拿Runtime/协议/信任；仅Service供应认证状态。视效或几何变化不修改协议/持久化信任。
- 两窗只占真实矩形，NOT_TOUCH_MODAL保留外围点击；不用全屏透明窗、隐藏API、辅助功能或FLAG_LAYOUT_NO_LIMITS，不能替换系统状态栏。
- 注册集合管理add/update/remove；首帧前isAttachedToWindow可能false，不能据此重复add/跳过移除。任意窗口失败回滚；销毁/隐藏清理动画、回调、显示/insets监听和两窗。
- IME必须取全屏WindowMetrics.windowInsets，不能用小窗rootWindowInsets当屏幕键盘高度。
- 四边/0–1比例仅Service实例保存；旋转/尺寸变化和隐藏恢复保留，重启默认左边中点。beginDrag建立游标，moveBy投影到最近边，跨角不松开即可换边。左右逐字竖排字形正立，上下横排，正文正常阅读。
- 正文宽最多296dp、高按内容测量且最多260dp；空历史区隐藏，历史最多96dp，空间不足整窗滚动。动作44dp/单行/完整contentDescription，顺序「➕ / 发送 / 收起 / 隐藏」。展开后胶囊单击保持，双击打开聊天；拖动/多指/CANCEL重置双击状态，首次展开那一击不计作已展开双击。
- 收起关闭IME/正文、保留草稿/胶囊/服务；隐藏清理两窗及动效、保留连接/草稿/位置，通知「显示胶囊」恢复。通知停止才停止连接。
- 边线未连接3600ms一圈、连接中950ms；切换保留头部。成功保留轨迹继续一圈直至闭合、停留150ms/1800ms淡出；重复相同状态不重播。关闭动画静态短线/短暂实圈。不得注入假在线设备用于通过业务验收。
- 修改时先核对源码和当前证据、同步纯几何/边界测试，再改视图/窗口/手势；独立worktree与共享FIFO规则仍适用。同步本指导、聊天指导、计划、HANDOFF/RUNBOOK和真机清单。

## 验证入口

串行Android构建→test APK构建→显式AVD安装→instrumentation，全部在FIFO资格内。
`android/app/src/androidTest/java/dev/linkos/app/dynamicisland/IslandGeometryDeviceTest.kt` 12项覆盖四角连续拖动、四边向内展开/旋转/IME、密度/窄视口/窗口注册及4边×3字号实际Bitmap文字边界/44dp触区；与边线组合要求 `OK (14 tests)`。
`chat/IslandBorderDeviceTest.kt` 2项覆盖加速、连续轨迹、重复状态、结束和双方向实际Bitmap；专用外部文件夹island-border-review保存图像，检查后清理。
实际UI另核对四边/动作/双击/草稿/隐藏恢复/IME/旋转和截图，不把几何/编译当视觉通过。OEM手势/后台和真实连接转态留到Real_Device_Pending。

旧长边调查：#8显式坐标修复；#9旧摄像头方案与并发Gradle缺类调查；#11/#12修复首帧前重复注册，#13/#14修复局部IME反馈，#15旧48×190dp版本真机最终回归。历史证据保留在Island_Long_Edge文档，不作为本版通过。

实际适用widgetkit紧凑/展开分工及尺寸触区、activitykit单一状态与连续成功/结束/减少动画、ios-hig-design层级/字体缩放/44dp动作、avoid-ai-design既有纯黑白/蓝线的密度调整；Apple API不进入Android。多系统/机型视觉与后台只能据各自实际证据报告。

2026-10-16整合胶囊剪贴板：保留setCompactBackground和44dp触区；onWindowFocus只报告事件，Service负责一次读取/1200ms超时/ACK反馈，IslandWindowManager只切换compactFocusable与ALT_FOCUSABLE_IM并在dispose移除回调。#351实际轻点/焦点释放/草稿/拖动关闭通过，单API36竖屏截图已看；四边/IME/OEM仍RD-046。见Legacy_Three_Integration_2026-10-16。
