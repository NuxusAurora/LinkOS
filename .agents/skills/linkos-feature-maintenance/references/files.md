2026-11-05 USB 调试模式新增独立宽带路由，原 Wi-Fi 能力判定允许已认证 USB，保留各功能系统确认/权限与断开清理；入口与两阶段证据统一见 [USB 有线连接](usb-wired.md)。手机连接处改为48dp的三项菜单（Wi-Fi/蓝牙/USB），取代旧双 FilterChip；UI 显示实际通道。实体 USB/媒体观感仍待集中。

共享会话发送文件时，Windows `shared_chat.rs` 按已认证会话启动独立任务；每个会话按文件顺序使用 `transfer.rs` 的两个全局传输名额。会话断开只标记该收件人的结果，后续新连接须重新选择文件。回归 `stalled_recipient_does_not_delay_other_file_offers` 和 AndroidMultiDeviceTest。

# 双向文件与动态界面更新指导

## 单文件 100 GB（2026-11-19）

普通发送、右键发送、投屏拖入、显式保存到手机、共享目录和相册下载沿用双端 transfer-v1 上限。大于原 2 GiB 的文件要求发送和接收两端都更新。TransferProtocol 与 transfer_protocol 保持 64 位大小/偏移和 64 KiB 流式分块。图片/视频剪贴板继续按 32/256 MiB 规则检查。投屏插入应用及收件缩略图各有独立的大小限制。

更新上限时同步协议 limits.file_bytes、双端常量、入口提示与 file_size_vectors。FIFO 后运行 Kotlin TransferProtocolTest、Rust transfer_protocol 和传输/相册回归，显式 API36 运行 scripts/sprint3-device-test.ps1 检查双向存储及 SHA-256。共享向量可检查恰好 100 GB 和超限 1 字节，无需创建同等大小的夹具。

## 连续流式传输（2026-10-24）

当前状态集中 `docs/verification/Transfer_Stream_2026-10-24.md`。`PairingClient`/`session.rs::connection`精确请求/回显 `X-LinkOS-Transfer-Stream: 1`，固定TLS Wi-Fi控制通道ready后使用。`SecureConnection.transferStreamV1`/只读`queuedBytes`及`Hub.attach_stream`向原Engine传能力；缺省继续窗口/单块，蓝牙/媒体不协商。契约 `transfer-v1.stream` / `pairing-v1.transfer_stream_capability`，消息字段不变。

实现cd8a50b/#1069第一阶段、#1071合入通过；#1073用户仅更新日常电脑，原手机仍旧窗口，完整连续流须两端均含本实现。实际签名/数据保持/限制和原始资料删除见上述记录，实体RD-097待集中。

ACK只为进度，发送不受确认offset约束；Android按1MiB真实WebSocket预算、Windows按8帧输出容量逐块调度。输入32帧满时 `TransferController.frame`/`Hub.route_wait`挂起；Windows等待期间必须继续轮询writer和撤销事件，不能持Hub/Sessions锁等待或排出无界队列。Engine仍独占文件/偏移/取消，最终EOF/长度/SHA/commit/complete不变；迟到ACK不回退verifying，不把网络入队当完成。预哈希保留。

FIFO：`TransferStreamTest`、Rust window_tests新stream场景及旧窗口/媒体/取消/存储回滚、TLS能力头；API36 `TransferDeviceTest`断言新流并双向100MiB/SHA。真实连续性/慢存储/混合业务/OEM仍须实体，不把协议缓冲当进程内存上限。

## Wi-Fi 传输窗口（2026-10-24）

日常双端0.2.20/code23优化安装#1058已完成，固定构建6f64a94、原签名/真实EXE与APK/数据保持、同版本区别及清理见 docs/verification/Transfer_Deploy_2026-10-24.md；用户本轮只安装，RD-097重连/吞吐仍待集中，不覆盖服务器正式包。

设计见 `docs/plans/Transfer_Window.md`，实际验证集中 `docs/verification/Transfer_Window_2026-10-24.md`。`TransferProtocol`/`transfer_protocol` 持有窗口 1048576 字节、确认批次 262144 字节及纯 `validAck/valid_ack`；协议仍使用原二进制块和文本 ACK。`PairingClient` 与 `session.rs::connection` 仅在固定 TLS Wi-Fi 控制 upgrade 请求/回显 `X-LinkOS-Transfer-Window: 1`；认证 ready 后将只读能力传入 `SecureConnection.transferWindowV1` / `Hub.attach_window`，媒体和蓝牙不协商，旧端默认 false。

Engine 分离已确认 offset 与已发送 awaiting；最多 16 个 64KiB 块在途，接收流写入并更新哈希后累计 4 块确认、尾块立即确认。新模式 ACK 必须递增、不超过已发送边界且为合法块边界或文件尾；旧模式必须等于上一块尾。全部确认后才 finish，最终长度/哈希/发布成功才 complete。输入队列新模式 32、旧模式 8，输出仍有界并施加背压；不扩大媒体/目录权限，不绕过保存校验，不依赖 UI。取消/断线/超时保留原引擎归属及来源/暂存清理。

更新须同步 `protocol/transfer-v1.json` 和 `protocol/pairing-v1.json`。FIFO 后运行 Kotlin `TransferWindowTest`/`TransferProtocolTest`、Rust `transfer::window_tests`/`transfer_protocol`/`session::tests::transfer_window_tests` 及直接调用链回归；共享 ACK 向量为 transfer-v1 的 window.ack_vectors。`TransferDeviceTest` 通过真实客户端断言协商后双向 100MiB/最终 SHA；受控 ACK 延迟基准只证明调度收益，不能等同真实 Wi-Fi。实际状态及实体待测 ID 以专项记录和唯一清单为准。

## 收件完成后呈现（2026-10-22）

`app/transfer/ReceivedFilePresentation.kt`持有linkos-chat/open-after-receive（默认true）、只读enabled、进程内lastId与通知7302；LinkRuntime完成refreshReceived后在主线程交给completed。仅completed/receive/非clipboard/非空新ID触发，先消费ID再读开关，重新开启不重放。关闭只停呈现并清通知，不改变auto-receive或文件。原生适配器未锁屏且前台owner或悬浮权限时尝试MainActivity；普通可点击通知回退，拒绝权限/系统拦截不可承诺拉起，禁止唤醒解锁或自动执行收件。

MainActivity一次消费receivedFiles extra并切tab1/page=null、隐藏IME、递增可保存请求号；ChatScreen按未处理序号选“收到的文件”，保留草稿与原手动分段。PhonePreferences.openAfterReceive只读，PhoneSetting.OpenAfterReceive调用原生适配器，PhoneLayout设置→同步与接收复用PhoneToggle。不要从传输core直接引用Activity/Compose，或把剪贴板媒体同步算作普通收件跳转。

更新需保留协议/存储/信任边界及关闭后接收行为；FIFO运行core:test、双APK/lint、ReceiveFileOpenDeviceTest及PhoneLayoutDeviceTest。Switch名称在不可点击语义子节点，测试按contentDescription再向上查可点击父节点，不能选同名文字。实现bffa558，#793 API36六项与浅深色/大字预览通过，实际范围和历史失败见docs/verification/Receive_File_Open_2026-10-22.md；真实Explorer/后台/OEM/锁屏/通知权限待RD-086。

2026-10-22右键发送/共享tracked句柄：`transfer::SendHandle`保留原安全连接live、独占取消token及Engine写入的单条只读进度；预留前失败属于本次ID，终态不被广播溢出/后续任务覆盖，clear/handle释放回收。普通Send与媒体save分流保持；入口/更新步骤和验证见[shell-send](shell-send.md)。

## 媒体按钮保存相册（2026-10-21）

电脑首页`send_file(image=true)`经`Hub.send_selected_path`复用`save_to_phone`，发送现有content/purpose=save；Android生产代码不变，由`AndroidMediaClipboard.create(offer)`分派`AndroidFileAccess.createSaved`，图片Pictures/LinkOS、视频Movies/LinkOS。普通发文件/普通聊天附件仍是无content收件，不依赖剪贴板开关。更新时保留原路径/可信能力校验、流/哈希/取消及MediaStore校验/发布/回滚归属，不在UI写收件状态或复制存储逻辑。

媒体原生筛选限当前支持的jpg/jpeg/png/gif/webp/bmp/mp4/m4v/webm/3gp；Hub同时拒绝未知媒体格式，旧对端能力不足报错，禁止静默退回普通文件。增加格式需同步协议、双端识别与真内容验证，不能只扩大筛选。Rust`selected_media_*`覆盖offer分流与拒绝回退，`MediaAlbumDeviceTest`覆盖真实Android存储、普通附件、损坏与取消。#756第一阶段及#758/#759静态同步复核通过；实际范围/命令/摘要见`docs/verification/Media_Album_2026-10-21.md`，实体RD-083待集中，未安装日常/发布。

2026-10-21电脑主窗设备卡拖入、首页最近五文件及收件降序/文字终态见[电脑工作台指导](desktop-workspace.md)。主窗拖入复用小球同一save用途，最近文件发送沿用send_file_path；原文件引擎/授权/只读手机目录保持，实体与原生OLE待唯一清单。

## 小球拖入保存与媒体用途（2026-10-20）

`floating.ts`仅小球原生Drop调用`chat.dropped(paths,true)`；目标仍固定拖入时唯一已连接设备，20文件顺序等待complete，失败/断连停余项。主窗普通附件继续原收件行为。`save_file_path`及`POST /v1/files/save-to-phone`复用`desktop_operations::save_to_phone`→Hub.save_to_phone，保留本机loopback/DPAPI及测试fixture路径校验，不加入任意接收目录参数。content能力未协商明确提示双方更新，不把存入旧Received冒充相册保存。

TransferProtocol可选content只接受purpose/mime两个字符串，旧offer序列化不变；源检查钩子仅用于媒体代际，取消/结束/队列销毁释放快照。Android`ReceiveDestination.create(offer)`默认拒绝新用途，组合`AndroidMediaClipboard`转交save给`AndroidFileAccess.createSaved`：图片Pictures/LinkOS、视频Movies/LinkOS、普通文件Download/LinkOS。MediaStore待发布→流式写入/hash→真实图片/视频识别→发布，无同名覆盖；失败/取消删除本任务pending条目。启动清理与最近列表扩展到这些本包目录，定制测试目录不扫描普通目录；不写任意手机路径。clipboard用途私有存储/原生确认详见[剪贴板](clipboard.md)。

UI延续96px小球、现有收件进度及44px操作，不新增设置/长说明；仅“正在保存到手机/已保存到手机”短状态，终态与失败沿用原快照。本轮读取ios-hig-design/avoid-ai-design/widgetkit及advanced/activitykit与patterns，将尺寸适配、单一操作、快照驱动/终态清理原则用于原小球/传输呈现，Apple API不适用。阶段/视觉边界集中Media_Clipboard验证记录；浏览器注入不证明原生OLE拖放。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

当前整合版本cf63990已同步main e89108d；#342重新验证Windows，Android输入与main#339精确相同。以下7c85a80/#340为第一轮记录；当前步骤/证据与限制以Receive_Location_Integration_2026-10-16为准。

2026-10-16收件位置入口整合：实现7c85a80，main59ccd77；Tauri组合使用Business而非Sessions总锁，Hub路径策略与独立I/O/可选配置错误均保留。Windows COM/Shell项与主线通知WinRT项取并集；#340及宽窄/键盘证据见 docs/verification/Receive_Location_Integration_2026-10-16.md，原生Explorer/实体收件按RD-042。

2026-10-07 会话所有权、慢操作/锁、合法拥塞与可选配置故障隔离更新见 [专项维护指导](feature-isolation.md)。本功能修改需核对其中对应入口、取消约束和回归；当前证据以 Feature_Isolation_2026-10-07 验证文档为准。

## 接收完成弹层的文件位置入口（2026-10-07）

- `windows/src/transfer.ts` 只在 receive/completed/location 非空时显示“打开文件位置”，支持点击、Tab/Enter及Alt+O。完成后8秒收起，鼠标停留或键盘焦点在弹层内时保留展开；点击标题可重新展开。44px按钮、明确文字及焦点描边沿用现有层级，减少动效仍走原规则。
- 解耦约定：Hub从自己的完成收件任务返回实际保存location；`main.rs::transfer_open_location` 只接受设备和任务编号，组合查询与spawn_blocking系统适配；`local_files.rs::reveal_received` 拥有文件存在性和Shell/COM/PIDL资源，不依赖UI或传输状态。UI不能提交任意路径。发送/未完成/记录失效、文件移动/删除和Shell失败返回明确错误。
- `windows_paths.rs` 参考desktop-media-receive分支的系统边界实现，保留UTF-16，处理斜杠及verbatim本地/UNC路径；仅在Shell边界转换，任务原路径不改写。`SHOpenFolderAndSelectItems` 打开目录并选中文件，不执行文件内容。此次不合入该分支的其他功能。
- 修改时核对宽窄、焦点/Alt+O、下一任务替换旧记录、改收件目录后仍定位旧文件、同名另存路径。同步命令注册和Cargo Shell features；不引入UI反向依赖，不改协议或Android。
- FIFO后执行windows-check、路径/任务授权及无文件回归、隔离浏览器状态/交互/布局；#134前端2/Rust44/构建与900/320px浏览器交互通过，源码及证据见 `docs/verification/Receive_File_Location_2026-10-07.md`。原生Shell和真实手机收件定位待唯一清单RD-042，不以浏览器夹具证明原生定位。

应用内TransferIsland经 `ui/IslandSurface.kt` 共享蓝色边线，保留详情/百分比/取消；活跃传输快拖尾，完成闭合淡出，失败/拒绝/取消清除边线。无传输时MainActivity呈现真实连接胶囊。此变化仅呈现，维护入口/生命周期与实际验证见 [灵动岛指导](island-overlay.md) 和 `docs/plans/InApp_Island_Ring.md`；夹具渲染不能算真实传输通过。

2026-09-28 手机灵动岛＋先展开图片/文件，再由ChatService的pickImage/pickFile意图转MainActivity选择器；图库契约、Uri处理及发送引擎保持原入口。维护菜单时同步核对一次消费意图、取消/草稿和方向变化；窗口指导见island-overlay.md，第一阶段#25证据见 `docs/verification/Attachment_Options_2026-09-28.md`，真机RD-027待集中验收。

当前授权 Sprint 3：Android ↔ Windows，参考 iPhone / Mac 互传。两端自动检查通过；PLA-AL10 / Android 12 已通过 USB 与无 reverse Wi-Fi 双向各 100 MiB、实际哈希一致，两端系统选择器与手机深/浅主题已检查。先读 `docs/plans/Sprint_3.md`、`protocol/transfer-v1.json`、`docs/verification/Sprint_3_2026-09-28.md`。路径均相对项目根目录。

## 协议与状态机

- Rust `windows/src-tauri/src/transfer_protocol.rs` / Kotlin `android/core/src/main/kotlin/dev/linkos/core/TransferProtocol.kt` 纯校验，不能依赖 UI、BLE 或存储；两端读取同一契约向量。改字段先改契约、两端实现与测试，不单边升级。
- id 为 32 位小写十六进制；offer 含名称、大小、SHA-256；控制文本最多 4096 字节，拒绝重复/未知字段与错误类型。二进制头为 32 ASCII id + 8 字节大端偏移，负载 1–65536 字节。文件最多 100 GB（100,000,000,000 字节，含边界），offset 必须连续；接受前不发数据、不创建收件。
- 发送：preparing（流式哈希）→ waiting → transferring（旧端/蓝牙逐块 ACK，协商Wi-Fi累计 ACK）→ verifying（等 complete）→ completed。接收：offered → 接收意图 → transferring → 校验 + 保存 → completed。拒绝/取消/错误终结任务，允许重新选取发送；发送端不得在发完数据时提前宣称完成。
- 120 秒决定超时、30 秒块超时；每连接一个任务，Windows 全局两个许可；输入/输出 Channel 8。不做恢复/断点续传。对端 busy/错误不能被解释成接受。
- 拒绝穿越/绝对路径、控制字符、Windows 保留设备名、尾随空格/点；叶名称上限 180 UTF-8 字节。目录只由本地用户/系统适配器提供。重名另存；不覆盖、不自动打开、不执行。

## Windows 引擎、授权与保存

- `transfer.rs` 的 Hub 拥有 peers、只读 Snapshot、任务与许可；Engine 拥有流、偏移、哈希和超时。`session.rs` 认证后先 attach 再发 ready，逐条路由前/发出前检查已认证 session；Guard 断连终结活跃任务并 abort 清理。send_pending 防止多窗口重复排队；BLE 不参与此链。
- `main.rs` 组合 Tauri 命令 `transfer_status`、`send_file`、`choose_received_dir`、`transfer_action`、`file_auto_receive`。`send_file` 为当前 WebviewWindow 设置 rfd 父窗口；返回 false 表示取消，true 仅表示通过 Hub request 入队（不等同传输完成），异常返回错误。主窗/浮窗共用聊天页＋入口，用 bool 避免取消误报发送；接收设备在调用前固定，选取后 Hub 仍核对已认证唯一会话和并发任务。原生选择器返回本地用户路径，不能让远端提供发送路径。原独立互传页面已并入聊天，入口/约束见 modules.md。
- 用户追加授权可信设备默认自动接收。`trust.rs` version=1 接受空权限/仅 files_auto_receive（自动）或仅 files_require_confirmation（关闭）；resume 保留，撤销删除。Android auto-receive 默认 true，可关闭后逐次确认。发送仍须本地点选或拖入；身份、长度/哈希、发布和不覆盖检查不变，详见 chat-bluetooth.md。
- 收件设置 `transfer-settings.json` version=1，绝对目录、严格解析，原子写入；默认用户 Documents/LinkOS/Received。修改目录仅影响后续接收，已有任务保留创建时目录。
- `.linkos-{id}.partial` 使用 create_new；64 KiB 同步写确保 abort 后关闭句柄；哈希与长度一致才 fsync、关闭、MoveFileExW（不允许替换）发布。同名后缀 `(n)`，Drop 尝试删除未完成文件。
- file_work 持有 I/O 与回滚对象；live 锁仅用于短检查和最终快照发布，不能保护磁盘操作。撤销先关闭 live，断连 Guard 同样关闭。锁顺序为 live → Hub，不能在 Hub 内等待 live，也不能在二者内取得会话锁。进度 updated_at 是 Hub 序号，UI 选择最近状态而非最长耗时。
- 已知限制：强杀进程/掉电可能留下 .partial；当前不会自动删除用户目录里已有文件，后续恢复需明确本应用所有权。删除失败与磁盘满/权限拒绝的真实系统表现待测；不得把 Drop 的尝试清理描述成任何环境都保证成功。

## Android 引擎、SAF 与 MediaStore

- 图片和视频入口统一复用 `transfer/ImagePickerContract.kt`。Android 选取、发送顺序与回归见 [安卓媒体多选](#安卓媒体多选)。Windows `main.rs::send_file(image=true)` 的兼容标志表示图片和视频，原生标题和合并筛选涵盖原图片格式及 mp4/mov/m4v/mkv/avi/webm/3gp/3g2/mpeg/mpg/wmv/ts/mts/m2ts，结果和取消经原 Hub。

- core `TransferController.kt` 实现可选 SessionExtension；注入 SelectedFile、ReceiveDestination/PendingFile、IO dispatcher/时钟与 autoReceive 策略。通过只读 StateFlow 暴露；不导入 Android ContentResolver 或 Compose。app LinkRuntime 组合，PairingViewModel 借用。
- 与聊天共享会话时，ChatProtocol.handles 必须经 SessionRouter.controlType 仅读严格信封/type，不得用 PairingProtocol.fields 提前验证文件 size/offset。2026-09-28 真机复现此错误导致 offer/ack 分派前断连；混合 offer/聊天/chunk/ack 回归和修复后双向附件已通过，入口/约束见 chat-bluetooth.md。只组合文件扩展的 USB 引擎测试不覆盖该组合边界。
- `AndroidFileAccess.kt` SAF 输入仅用户选择的 Uri，流式哈希后二次打开发送，变化由最终校验拒绝。接收 MediaStore Download/LinkOS/Received，IS_PENDING=1；SHA 校验后 flush/fd.sync、关闭再发布。系统分配重名；取消/断连删除 pending。
- 初始化清理仅本包、本目录、IS_PENDING=1；cleanAbandoned 与 create 同锁，首次创建前确保清理结束，不删除公开文件或其他应用数据。存储操作失败显示失败；保留正式信任数据。
- 引擎工作在 IO；生命周期锁只保护短状态/网络发布与 disconnected 的先后，存储 I/O 由 Engine 独占，旧引擎通过 socket/engine 身份检查不能更新新会话。取消预先置位，哈希每块检查。清理先脱离引用再关闭流/discard，保存期间取消也丢弃该任务迟到发布的记录，失败也不留下可复用的旧任务。
- `PairingClient.kt` 有限帧 Channel；文本/二进制限长后交付。保留 Sprint 2 TLS pin、SAN、@Keep 与 Keystore 约束。OkHttp 回调前组帧，合法流式传输缓冲有界，不代表恶意服务端巨帧内存上限已加固。
- `MainActivity.kt` OpenDocument 结果调用 fileAccess/控制器；选择器期间或后台 ChatService 活跃时保留会话，每个 Activity/采集服务/后台服务分别拥有会话，最后释放经短交接窗口关闭；ViewModel 不拥有连接。收件列表/直接打开与后台清理见 chat-bluetooth.md，旋转、选择器与后台限制需真机验证。

## UI 与动画

- Windows `src/transfer.ts` / `transfer.css` 读取真实绑定/连接与传输快照；`main.ts` 挂载四页导航。名称始终 textContent。没有网络演示设备。500ms 刷新，系统选择器等待时仍刷新状态；聊天附件与浮窗复用文件引擎。
- 全局黑色胶囊显示实际字节/耗时，可展开/收起，终态 2.5 秒后收起，取消直达引擎。ResizeObserver 为胶囊高度预留布局空间，不能遮住标题或操作。CSS t-resize/t-modal；prefers-reduced-motion 禁用过渡和按钮位移。
- 接收 dialog 必须 showModal 保持焦点范围，默认拒绝、Escape 拒绝，接收需明确点击；状态变化后关闭，不能因为背景点击默许接收。
- Android `ui/TransferComponents.kt` 保留 TransferIsland、ReceiveFileSheet、DeviceGlyph 和 fileSize；独立 TransferScreen 已移除，ChatScreen 统一附件和收件列表。MainActivity 在两个模块之外挂载进度/确认，根 Surface 使用主题 background / onBackground。弹性尺寸/真实进度，按钮语义说明展开状态，底部收件请求明确确认/拒绝。系统动画缩放由 Compose 处理。
- 隔离测试入口 `windows/tests/transfer-preview.html/.ts` 注入固定快照并明确标记测试，只供 Vite 开发，不被正式 index 导入或打包。不能用夹具证明原生传输；改 UI 后核对真实空态、长名称、窄窗口、各状态和键盘焦点。

## 验证与测试工具

- `scripts/dev.ps1 windows-check`：共享恶意输入向量、真实 TLS 双向 100000 字节、接收确认、重名不覆盖、哈希失败、取消/撤销清理；授权持久化及 resume 保留。`android-check`：协议共享向量、双向 200000 字节、接收确认、帧上限、哈希/断连清理、存储失败恢复与旧断连隔离。
- `windows-build` 输出 EXE；`android-test-build` 构建正式/测试 APK。`scripts/sprint3-device-test.ps1` 待真机连上后运行；要求 OK (1 test)、Windows 实收哈希一致；测试主机通过 transfer-host 启动，身份/QR 在 artifacts 内独立目录，不读取正式信任。
- `make-transfer-fixture.mjs` 用 ffmpeg 生成 4 秒 MP4 并合法 free atom 填充到 100 MiB。测试 Android `TransferDeviceTest.kt` 使用独立 alias/数据库、私有发送文件与专门 Download/LinkOS/TestReceived；双向保存后核对 SHA，记录耗时、端到端平均吞吐（包括准备/确认/保存）、基线/峰值 PSS（采样100ms）。Windows `sample-transfer-memory.ps1` 每200ms记录测试进程 WorkingSet/Private。
- 输出 artifacts/sprint3-device：视频、测试主机日志、benchmark.json、windows-memory.csv，均忽略；finally 移除专用 reverse/QR/私有测试文件与测试媒体，不重启 ADB。USB 成功不证明 Wi-Fi、SAF 手动操作或 Compose 外观，三者另行验收。
- 交付同步 HANDOFF/RUNBOOK/验证文件，按实际证据列未测矩阵：100 MiB USB/Wi-Fi、手机预览/大字体/横屏、系统选择器、磁盘满、掉电残留、网络故障、更多设备。不得提前承诺网速或把构建描述成真机成功。

### 安卓媒体多选

- `ImagePickerContract` 使用 AndroidX `PickMultipleVisualMedia(20)` 和 `ImageAndVideo`，优先系统媒体选择器。最终 `ACTION_OPEN_DOCUMENT` 回退改为 `ACTION_GET_CONTENT`，保留图片、视频 MIME 条件及 `EXTRA_ALLOW_MULTIPLE`。旧图库返回超额时在应用内拒绝整批。普通附件沿用 `OpenDocument`，单项媒体及取消复用 `MainActivity.sendSelected`。
- `MainActivity` 在启动选择器时记住会话和收件人，处理结果后复位选择器状态。`PairingViewModel` 中的 `MediaSendBatch` 通过 `AndroidFileAccess` 读取已选 URI，持有独立前台 owner 直到本批结束。批次等待期间旋转可保留任务。URI 留在系统授权范围内，文件流、认证会话和中止清理仍由原业务组件管理。界面与批次均使用既有状态和协议。
- 私聊每项等待 `TransferController.sendToAndWait` 返回当前文件工作器的终态。收到 `complete` 后继续下一项，失败或拒收后停止剩余项。共享会话按 `SharedChat.sendFile` 返回的消息 ID 等待各成员结果，下一项只发给本批仍有成功回执的成员。停止批次等待时，已开始的传输仍由文件控制器按既有方式结束。
- 更新时按 FIFO 运行 `TransferControllerTest` 和 `PhoneLayoutDeviceTest#mediaSendEntryAndSystemPickerAcceptImagesAndVideos`。#1617 验证 Android 16 系统选择器实际可见、两项 URI 结果及取消，核心回归验证等待当前文件收件回执后才提交下一项，以及第二项拒收。厂商图库多选手势、选图后切页和实体文件相同字节验收见 RD-140。
- 本轮开始联测：USB 双向各 100 MiB 通过（在混合分派修复前）；修复后正式 Wi-Fi txt/PNG/手机回传与蓝牙双向 131073 字节（三块）通过，源/实收 SHA-256 一致，默认免确认。原广播方式蓝牙再次回传生成 `(1)` 且原/新哈希一致、图片同样重名另存；实际图片图库打开已验证。完整 evidence 与剩余项在 `docs/verification/Chat_Bluetooth_2026-09-28.md`，不将小文件结果扩展为蓝牙大文件吞吐保证。

2026-10-01 完成提示：Android TransferIsland与Windows transfer.ts/transfer.css成功状态停留2500ms后淡出1200ms并移除；任务id/phase变化取消旧计时并重新显示，不更改引擎完成状态/文件记录。失败/取消/拒绝仅收起供查看。Windows移除后释放activity-space，淡出时inert，减少动态效果时立即移除；Compose遵循系统动画缩放。保持现有弹性宽度、信息层级和可访问按钮。验证真实Camera2桥的无相册/缓存清理/提示消失及Windows夹具完成→活动恢复，证据Photo_Transfer_Fade_2026-10-01。

2026-10-16旧分支整合：完成发送停留2.5秒后1.2秒淡出；有收件位置的完成任务保留main的8秒入口窗口，hover/focus时不移走操作。新任务/终态变化和卸载取消旧计时器，减少动态效果直接隐藏；Android Compose按任务/阶段管理visible，终态不写业务状态。整合证据见Legacy_Three_Integration_2026-10-16。

2026-10-16本功能电脑自动化新增入口与边界集中[本机API指导](desktop-local-api.md)及protocol/desktop-api-v1.json；复用原Hub、手机授权与生命周期，第一阶段证据Acceptance_Desktop_API_2026-10-16，真机RD-050关联项继续。

2026-10-22 Windows收件历史持久化/首次旧目录补录、成功提交/失败不丢文件与测试入口，见desktop-workspace.md“收件历史持久化”。不改变transfer-v1网络协议或Android；剪贴板媒体不进入收件历史。


## 相册备份与可选清理（2026-10-23）

独立相册能力复用原传输的请求/transfer精确关联、SHA-256及原子接收，完成后再校验电脑最终副本及手机当前内容。默认保留原文件；明确确认及系统授权后重验并清理仅对应已备份相册项，普通共享目录仍只读。源码、清单、API、取消/变化拒绝及验证集中[相册备份指导](album-backup.md)，第一阶段#920通过、实体RD-090待集中。

## 局域网测速、失败重传与断点续传

手机在设备管理选择已连电脑，电脑在文件记录的接收设置中选择手机。两端都支持 X-LinkOS-Speed 时可发起。Android 的 LanSpeed 编排同方向 16 MiB 内存基线与普通文件收发；Windows lan_speed.rs 只监听本次已认证会话的本机地址，验证对端地址、短时凭据。更改数据长度、顺序、超时或结果文案时同步检查两端与 transfer-v1。本轮两端依据本次认证会话、随机名称和精确大小识别回环文件，写入临时目录并校验；测速结束释放文件。手机以独立全文展示结果，测速收件跳过完成导航。前台传输提示在淡出时收缩布局高度。点击收件行按实际 MediaStore 文档定位，Windows 复用 transfer_open_location。

失败记录按原可信设备和发送源保留最近 12 条，Windows Hub 与 Android TransferController 分别拥有本次运行的记录。UI 只能按记录标识请求重传。剪贴板、投屏临时租约不复用。只要接收方拒绝或主动取消，就按该次决定结束。

普通文件达到 64 MiB 后，新 WSS 会话协商 X-LinkOS-File-Resume-Offer，RFCOMM 在 TLS 中选择 linkos-mesh-resume-offer-v1 或安卓互联的 linkos-android-mesh-resume-offer-v1。Android TransferController 和 Windows transfer Engine 在文件准备或收到 offer 时读取设置，任一端开启即可影响下一次传输或重试，已开始的任务保留原设置。只有协商成功才允许新增 offer.resume:true。旧 Wi-Fi 仍可用原建连协商，旧蓝牙完整重传。媒体和剪贴板不使用断点。恢复时仍按原可信设备、文件名、大小和 SHA-256 核验，继续执行整文件校验和原有发布流程。Android 使用私有暂存，Windows 接收断点仅在进程内有效。

检查 Android core 的 ResumeFileTest、API36 LanTransferDeviceTest 和 AndroidPeerDeviceTest，及 Windows cargo test transfer。模拟器速度只用于验证流程；真实吞吐由实体联合测试确定。

定向复验为双端按传输设置快照测试、transfer-v1 共享向量以及 AndroidPeerBluetoothDeviceTest 中运行生产握手的 TLS 字节流。实体中断与重传见 RD-123。

Android 首页 TransferIsland 用 Compose 双向 SwipeToDismissBox 跟随拖动，当前位置超过阈值后用 AnimatedVisibility 收拢占用高度。隐藏状态按传输 ID 保存，进度和完成事件不会重新弹出。手势和无障碍关闭只作用于呈现，取消任务仍需点“取消传输”。ReceiveFileOpenDeviceTest 校验左右滑、归位中间帧和新任务。

## Windows 顶部失败提示的关闭手势（2026-12-02）

`windows/src/transfer.ts` 仅对当前失败任务启用 `transfer-failure-swipe.ts`。鼠标或触屏左右拖过阈值可关闭，短拖回弹，纵向拖动交还滚动；聚焦标题后也可按 Esc 关闭。已关闭的提示按设备、任务和阶段记忆，轮询不会重新打开。传输记录、重传、接收确认及新任务继续使用原业务状态。布局用 padding-top 过渡释放顶部空间，系统“减少动态效果”会立即归位。

在已取票的隔离 Vite 服务运行 `node windows/tests/transfer-failure-swipe.check.cjs`，沿用 LINKOS_UI_URL、PLAYWRIGHT_MODULE 和 LINKOS_BROWSER。用例覆盖双向拖动、短拖、布局归位、失败历史、新任务、活动传输和键盘关闭。实际 Windows 触屏手感另行实机确认。

设备管理中的 LanSpeedControl 只读 LanSpeed.state。开始后立即显示旋转指示与真实阶段（准备、网络基准、接收、回传），运行中仅取消按钮可操作；完成、超时、失败或取消显示全文。ConnectionSwitchDeviceTest 覆盖窄屏阶段文案和独立取消。
