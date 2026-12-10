# 电脑工作台与文件快捷操作

设计与能做/受限项统一见 `docs/plans/Vivo_Experience_Alignment.md`。工作台增量包含Windows桌面工作台、设备拖入、最近文件与收件排序/终态；后续右键Shell发送独立维护于[shell-send](shell-send.md)，阶段按本轮交接。本指导不取代相应验证记录与唯一真机清单。

## 源码与边界

- `windows/src/main.ts`组合唯一导航/目标与已挂载的聊天、传输、剪贴板等模块。`phone-shell.css`仍是主窗专用样式：≥860px左侧导航、设备与内容主区/工具次区；窄屏底部导航。主窗样式不控制小球或媒体窗口。
- `peer-context.mjs`仍拥有不可变呈现选择；导航、设备切换、hover不启用功能或发起采集。长设备名两行截断，title保留全文；现有短状态与无障碍名称保持。
- 主窗口使用 Tauri 原生 WebView 拖放事件，设备、聊天、设置和工具详情均可接收。适配器 `device-drop.mjs` 在文件进入时固定当前在线手机，悬停时在窗口中央显示收件手机名称。取消、离开或销毁清理高亮，收件手机变化或离线时须重新拖入。每次 1–20 件。
- 主窗口只注册一次 `onDragDropEvent`，关闭时解绑。发送将固定收件手机交给 `mountChat().dropped(paths,true,device)`，复用原顺序、终态、断连和错误处理以及 `save_file_path`。悬浮小球沿用同一发送器，投屏窗口由自己的文件入口处理。
- `recent-files.ts`只读取原`recent_files`最多5项元信息，显示文件后缀、名称、大小与发送按钮；文件正文不读取，不增自动索引。显式刷新；失败清旧列表并可重试；离线禁发，名称用textContent。发起时固定当前手机，通过同一聊天发送器调用原send_file_path；原文件上限/可信会话/路径校验在业务层执行。
- `transfer.ts`既有快照与打开命令保持，历史按updated_at降序，增加已发送/已接收/未完成/取消/拒绝的文字终态。打开/定位仍仅完成接收且具location时可用，不接受UI任意路径。

## 更新与验证

先按测试队列取号。用 `tests/device-drop.test.mjs` 验证窗口各处、取消、目标变化、离线、批量上限、销毁和失败，用 `npm run build` 验证 TS 和生产打包。Edge 夹具覆盖四类页面并查看传输状态卡出现时的收件人提示。实体原生 Explorer 拖放见 [RD-139](../../../../docs/verification/Real_Device_Pending.md#rd-139--windows-蓝牙传输与主窗口拖放待用户集中真机测试)。

`tests/desktop-shell.check.cjs`对明确标记的`tests/ux-preview.html`夹具执行真实前端：侧栏/三入口、草稿与目标隔离、最近文件发送/失败/文本安全、原生事件适配、收件结果排序、360/720/1440、长名称、深浅/缩放/减少动态效果。PLAYWRIGHT_MODULE、LINKOS_BROWSER、LINKOS_UI_URL、LINKOS_UI_OUTPUT均使用本任务路径。夹具原生事件是模拟回调，不证明Windows OLE拖入/真手机实收通过；不得把夹具设备放入正式入口。

每次改动核对：主窗无第二套聊天/文件Controller；选择目标不授予业务权限；发送绑定正确设备；切页不结束真实任务；无订阅或迟到异步更新泄漏。真实Explorer/DPI/缩放、手机相册与Download落点、多件/断连/忙碌及视觉集中到唯一清单。A4 Shell集成必须另行补齐命令转交、实例隔离、可关闭注册、卸载和真实验收，不能只写注册表后声称完成。

## 设备管理

`windows/src/pairing.ts` 渲染连接方式、已绑定设备和选中设备详情。宽屏双栏，卡片区随可用宽度折成单栏。设备 ID 显示前 12 位，复制通过现有原生剪贴板命令使用完整 ID。上次连接读取 `last_seen`，连接状态读取现有只读快照。解除绑定确认锁定打开时的设备 ID，执行前核验设备仍然存在。刷新失败隐藏状态和详情，命令开始前发出的迟到快照不会覆盖新结果。

顶部 Wi-Fi 与蓝牙开关复用监听服务的启停命令。USB 打开原有选设备和系统授权面板。针对已连接设备的通道切换由「设置 → 连接方式与本机名称」下的 `select_transport` 执行。设备详情只处理本页选择，手机端按手动连接规则发起连接。

导航由 `main.ts` 负责，`device-management.css` 只作用于设备管理。更新时运行 `scripts/check-connection-switch.mjs` 和 `windows/tests/desktop-shell.check.cjs`。前者覆盖开关、选择、焦点、配对码、复制、USB 展开、取消及确认解绑、读失败恢复和深浅宽窄布局。后者覆盖主窗入口、回退和设置。夹具模拟命令边界，真手机及系统 USB 授权按真机待测清单执行。

## A5 收件内容（2026-10-22）

`transfer.ts`仍消费同一快照/打开命令；接收设置使用原生details折叠，文件记录优先。范围与文件名搜索只过滤本地快照，保持最近在前、文字终态和device/id动作，不请求新目录权限。
`inbox-content.ts`只管理可见行IntersectionObserver、两并发加载、最多60个显示副本内存缓存。key为device/id/updated_at，重绘清队列/observer并递增generation，迟到结果不更新旧行；beforeunload释放。错误/不支持类型显示扩展名；原件仍能按原动作打开/定位。新增样式限文件记录，不控制小球/活动岛；系统字体、内容优先、紧凑尺寸与深浅色及焦点按HIG/widgetkit/avoid-ai-design应用原则。
后端 `Hub.thumbnail`仅解析完成receive任务路径，拒绝重解析点；图片复用`photo_preview::thumbnail`最长边160px、方向修正及原有32MiB/8192/25MP/128MiB解码界限，JPEG返回<=512KiB，不改原件、不持久缓存。Tauri `transfer_thumbnail`及POST `/v1/files/thumbnail`同用desktop_operations服务。文档/视频现由下节content_thumbnail适配器生成；已删除/损坏/不支持/超限降级类型标识，GIF只取首帧。
验证：FIFO下Node/TS/Vite、Rust transfer缩略图/photo_preview/desktop_operations回归及release build；Edge `inbox-content.check.cjs`和`desktop-shell.check.cjs`，沿用PLAYWRIGHT_MODULE/LINKOS_BROWSER/LINKOS_UI_URL/LINKOS_UI_OUTPUT独立路径。仅夹具与本地图片，不证明真手机/DPI。进度见docs/verification/Inbox_Content_A5_2026-10-22.md。

## A5 文档与视频缩略图（2026-10-22）

`content_thumbnail.rs`只接Hub已解析的完成收件/持久历史路径，分派PDF第一页、视频MediaComposition靠前帧/比例缩放及Shell回退、Office系统内容图/LibreOffice私有副本转PDF。系统Office纯色空图不算内容，回退文档引擎。前端`inbox-content.ts`扩白名单与短错误/无障碍描述，仍只消费Preview，不接任意路径，不复制历史/传输控制器。

用户选择复用已有Office/LibreOffice，不下载/捆绑引擎。发现入口仅App Paths及已知安装根有限枚举；Office宏扩展名不接入，LO私有配置禁宏/活动内容/不可信来源链接及自动更新。PDF/Office128MiB、视频2GiB；输出再经原photo_preview界限压到160px/512KiB。父进程最多两worker，gate后才进入作业，768MiB单进程/8进程/kill-on-close；PDF/视频24秒、Office90秒，先等待作业归零再清私有临时目录。UI退役只丢结果，已开始后台在预算内收尾；组件安装后需重启清掉原失败缓存。原件、信任和received-history版本不变。

`main.rs`私有worker入口在身份/单实例/Tauri前结束；`transfer.rs`只做路径授权及调用，`photo_preview.rs`继续独占输出编码。`local_api.rs`只有`Operations(Thumbnail)`放宽至100秒；`scripts/desktop-api.py`该路径105秒/正式上下文子进程110秒，其他原预算不变。契约同步`protocol/desktop-api-v1.json`，没有新增手机协议或网络权限。

更新时核对：白名单前后端一致、文件头/限额、来源完整、不把图标/空黑图当内容，正常/损坏/加密/缺组件/解码失败、超时/子树/目录清理、两个请求和退役行；不在渲染器依赖UI、Session或直接读取任意路径。原打开/定位、图片方向和历史查找均保留。系统Shell具有位置/组件差异，视频不能只用D盘夹具证明AppData真实收件可用。

FIFO后按[本轮记录](../../../../docs/verification/A5_Content_Thumbnails_2026-10-22.md)运行Rust相关模块、Node/TS/Vite/release、前端content-thumbnails/inbox-content检查及`scripts/make-content-thumbnail-fixtures.py`→`check-content-thumbnails-native.mjs`。后者支持第五参数精确夹具名，定向复验必须记录哪些未变子范围复用；校验实际像素/原件SHA/错误设备/临时清理，并查看原生截图，不只检查img加载成功。第一阶段#897通过，#893–896失败与子范围见记录；实体/其他引擎或编解码器/DPI继续RD-088，不代表已安装日常。

## 收件历史持久化（2026-10-22）
`received_history.rs`独占版本1 received-history.json元数据，Hub.load在原收件设置读取后初始化，成功普通receive提交后、completed广播前通过spawn_blocking写入。存储锁独立于会话/任务锁，原子写由trust::atomic_write提供；写失败保留文件/内存记录并显示detail，损坏文件禁止覆写。最多10000条/16MiB，超限明确提示，不静默删旧。仅元数据，不存缩略图；图片沿用按需安全解码。
首次无存储时补录当前收件目录直接普通文件，跳过隐藏/system/reparse/partial/子目录，来源不可恢复时device_id为空、显示来源未记录。已有历史后不重复扫描；更改目录保留既有记录，已移动/缺失原件保留记录，动作错误沿用原提示。UI允许未知来源本地条目跨当前设备筛选呈现，history=true只作为列表不进入活动岛；其他已知来源仍按当前手机过滤。Tauri/HTTP仍按device/id精确查找，空device仅用于已持久化本地未知来源，不授予业务权限；测试实例路径仍限制received根。
验证FIFO下received_history测试、transfer::two_real_receipts_survive_same_session_and_hub_restart_with_thumbnail、原photo_preview/transfer/desktop_operations回归、Node/TS/Vite/release build。`scripts/check-inbox-history-native.mjs <repo> <EXE> <独占输出>`真实两次冷启同一隔离profile，旧文件/稳定ID/图片恢复/缺失文件与无完成提示；原inbox-content/desktop-shell浏览器回归。来源与错误边界见docs/plans/Received_History.md，阶段见Received_History_2026-10-22验证记录。

收件历史本轮实现cf80042/集成87facde：#839第一阶段与限定解耦通过，#848已更新日常电脑并验证29旧条目/真实缩略图跨冷启恢复，原数据保持；ActivityKit的历史不重建实时活动原则落实为history行不进入focused活动岛。RD-088剩余真实新收件/DPI/用户观感待集中。任务证据/缓存已删除并管理归档，准确SHA/命令/历史集中Received_History_2026-10-22，不把旧物理路径当作仍有原始证据。
