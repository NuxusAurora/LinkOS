2026-11-05 USB 调试模式新增独立宽带路由，原 Wi-Fi 能力判定允许已认证 USB，保留各功能系统确认/权限与断开清理；入口与两阶段证据统一见 [USB 有线连接](usb-wired.md)。手机连接处改为48dp的三项菜单（Wi-Fi/蓝牙/USB），取代旧双 FilterChip；UI 显示实际通道。实体 USB/媒体观感仍待集中。

设备首页的「使用我的电脑」进入 ReverseDesktopActivity 时首次获焦即申请传统模式。有效目标直接进入投屏；无可用目标留在首页提示。停止、失败和断开回到首页；恢复已离开的 Activity 时不自动开新租约。Android 用户界面只展示传统模式。旧协议模式仍用于兼容已有客户端。运行 PhoneLayoutDeviceTest 和 ReverseDesktopControllerTest，真机确认首帧、退出和授权断开。

# 使用我的电脑：反向链路

2026-11-01慢/模糊修复第一阶段#1363通过，复用#1355未变自动回归和#1361优化编码基准。最终实际1920×1200/30帧median102.282ms，竖屏720×1199中文实绘/触控/切窗/停止恢复通过；源SHA、失败更正与限制集中`docs/verification/Reverse_Desktop_Performance_2026-11-01.md`。本轮修复尚未发布，实体RD-114重开受影响项待集中；不能把0.2.33服务器旧包算成修复版本。

2026-10-31 用户明确授权开始实现。设计见 `docs/plans/Reverse_Desktop.md`。首版第一阶段#1345实际API36/TLS/原生画面、输入、模式、停止恢复通过，复用#1344未变回归；功能证据、摘要与限制集中 `docs/verification/Reverse_Desktop_2026-10-31.md`。2026-11-01用户授权后随0.2.33/code36正式发布，签名实包、差分和公告结果见 `docs/verification/Release_0.2.33_2026-10-31.md`；实体RD-114继续待集中，未代装日常/推送Git。

## 传统模式横屏操作栏（2026-12-01）

手机使用传统桌面时，DesktopViewport 保持同一个实时视图。展开时画面与右边栏分别占位，收起时仅在完整画面右侧叠加展开按钮。切换只更新本地 Compose 状态；用户点击画面仍按实际绘制矩形、缩放和当前 view 换算坐标。键盘文字、Esc 和停止沿用原租约。复制/粘贴操作电脑当前应用的剪贴板；显示所有应用打开 Windows 任务视图（固定 Win+Tab），返回桌面最小化窗口。四项新增操作须协商 X-LinkOS-Desktop-Toolbar、处于传统模式且当前视图有效，拒绝任意路径和自定义组合键。旧电脑可继续使用基础操作。

从设备页点击时固定当时已认证的目标 ID。首次获焦时仅为同一在线目标启动传统模式；换设备、没有认证目标或页面先离开时跳过自动启动。能力在认证连接公布前已同步，不等待另一个设备的协商。失焦即停；停止关闭当前 Activity，从首页可再次启动。固定操作及非法自由键覆盖在 reverse-desktop-v1 共享向量。ReverseDesktopDeviceTest 通过已认证的 Windows 桌面检查展开、彻底收起、画面增宽、连续三次切换期间同一租约新帧和收起后的触控。传统模式收起时通过实际 JPEG 色块定位点击，Windows 夹具应回显颜色；Ctrl+C/V 须到达同一原生输入框。空剪贴板另外验证真实复制和粘贴的数据变化，已有系统内容时夹具拦截快捷键以保留用户数据。Windows 原生夹具识别前台任务视图后按 Esc 退出，返回桌面验证夹具最小化后用系统撤销最小化恢复。API36 与实体触控结果分别记录。

### 横屏输入

`DesktopKeyboard.kt` 提供默认紧凑输入区。它替换右侧工具栏，保留画面完整高度，支持字母、大小写、数字和标点。「中文」切换到离线全拼，点击候选或用空格确认首项，再点「输入」提交草稿。退格先清当前拼音，再按 Unicode 码点删本地草稿，清空后通过原 `desktop_key.backspace` 删除电脑当前输入框的内容。紧凑键盘提交后保持打开。系统输入法可继续使用，单行 EditText 保留组合文本及草稿，禁用全屏提取编辑。提交继续用 `desktop_text`，按 1024 UTF-8 字节及无控制字符校验。两种电脑操作仍校验当前租约和实际画面代际。

`DesktopPinyin.kt` 只读取本地 `res/raw/desktop_pinyin.tsv` 并匹配整词或可消费的拼音前缀。词表从 AOSP PinyinIME 的 Apache 2.0 数据提交 `49aebad1c1cfbbcaa9288ffed5161e79e57c3679` 转换，原 NOTICE 随 APK。使用 `py -3 -B scripts/update-desktop-pinyin.py <本地 PinyinIME checkout>` 重建。词表不保留个人输入历史。通过真 TLS 与 Windows 原生夹具检查系统 IME 中文、紧凑拼音提交及远端退格后的实际文本。

## 入口与职责

- APK `desktop/ReverseDesktopActivity.kt`、`DesktopViewport.kt`；设备页 `PhoneAction.Desktop` 导航。沿用 Compose PhoneTheme/PhoneHeader；手机/传统模式、右侧实际窗口列表、缩放/平移、轻点/双击/长按右键、滚动、文字和固定特殊键。标题/状态/操作保留大字，模式与键盘栏可横向滚动；不将第三方 Windows 字体放大或任意应用重新排版说成已实现。
- core `ReverseDesktopController.kt`：协商后的独立 SessionExtension，序号/随机租约 ID/只读 StateFlow、严格协议、有界帧和超时。`LinkApplication` 仅组合桌面路由与 expire；Android-peer 路由不接入。页面暂停/失焦结束，前台所有者仍按 feature-isolation 实例管理。
- Windows `reverse_desktop.rs`：Hub 唯一拥有租约、输入8/输出4（旧端）或16（HD）队列及 worker；反向 JPEG 最多一张完整图像待 ACK，旧端8fps/HD20fps上限，3秒失联结束。输入/ACK唤醒，不在编码后额外固定等待；捕获起点计算下次截止时间。`session.rs` 仅认证/协商/派发及只读共享Hub，不在 reader/Sessions 锁中执行系统 I/O。Guard/stop_wifi/退出清理工作线程。系统适配由可注入 Backend 实现，单元测试 Fake 仅验证状态/取消，不计实际画面/输入通过。
- `reverse_desktop_native.rs`：专用线程 DPI context（只作用于该线程并恢复），主屏可见 GDI BGR画面、当前普通桌面检查；`reverse_desktop_jpeg.rs`独立拥有线程内WIC/COM编码器，仅接收有界像素和编码参数，不依赖Hub/UI/文件系统。HD长边1920、JPEG88/4:4:4，超预算先76再递减尺寸；旧端长边1280/JPEG65/60000字节不变。COM初始化/释放与对象在同一worker，Backend不承诺跨线程Send。Windows WIC属性见微软[JPEG格式](https://learn.microsoft.com/en-us/windows/win32/wic/jpeg-format-overview)。窗口枚举最多12，临时唯一属性防 HWND 复用，不透明 token 不接受 HWND/路径/进程命令。手机模式临时调整选中窗口为竖向，保存并恢复原 WINDOWPLACEMENT；切换/停止/Drop 均恢复本租约修改，系统阻止聚焦/输入时失败。不安装显示驱动、不改系统全局 DPI，不控制锁屏/UAC安全桌面。
- 控制为独立原子点击/双击/右键和 Unicode/固定键的按下释放对；部分 SendInput 插入失败补发所属释放，物理组合键占用时失败。输入绑定 view 与实际窗口几何，旧代次不操作新视图；手机模式点击/滚动还核对WindowFromPoint的根窗口，遮挡时结束而非点到其他应用。竖屏布局调整将选中窗口提到其原有层级顶部，不改变TopMost样式；键盘不提供任意快捷键或自动业务消息。
- 应用激活优先SetForegroundWindow；系统拒绝时只把已选token窗口无激活置顶，最多10轮/20ms采样，通过WindowFromPoint/GetAncestor及100ms SendMessageTimeout(WM_NCHITTEST)确认可见HTCAPTION才注入一次成对点击，检查实际前台结果。不点击客户区/菜单/关闭/缩放按钮，不改系统焦点策略、不用全局线程输入队列挂接；标题栏不可安全定位、窗口无响应、物理按键占用或系统桌面变化则失败并提示传统模式。技术边界见微软[窗口激活](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-setforegroundwindow)、[命中测试](https://learn.microsoft.com/en-us/windows/win32/inputdev/wm-nchittest)、[有界窗口消息](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-sendmessagetimeoutw)。
- 电脑首页 `reverse-desktop.ts` 与托盘可停止。Tauri 及本机 API 共用 Hub，`GET /v1/reverse-desktop` 与严格 `POST /v1/reverse-desktop/stop {id}`；旧 id 不停止新租约。原 loopback/DPAPI令牌/实例隔离不变，API不提供发起采集。

## 协议与更新

唯一契约 `protocol/reverse-desktop-v1.json`，协商 `pairing-v1.json`、API `desktop-api-v1.json`。双端 request/echo `X-LinkOS-Reverse-Desktop:1`；旧端无回显禁用，蓝牙/媒体/安卓互连不启用，BLE无授权作用。

2026-11-01慢/模糊修复另加双端`X-LinkOS-Reverse-Desktop-HD:1`，依赖基础能力回显；缺HD回显走LRD1，不能仅因新APK就向旧电脑发送LRD2。LRD2为56字节头，追加完整JPEG总长/偏移，单片最多60000、整图最多768000、最多13片，原64KB socket限制不变。core的DesktopFrameAssembler独占一个有界缓冲，校验身份/序号/view/尺寸/总长/连续偏移；完整JPEG才ACK，模式切换继续排空旧图并丢弃，停止/断开/新租约清缓冲。控制器与串行conflated解码各自保留原边界，不引入跨功能视频服务。

GDI直接创建top-down32bpp BGR DIB，原生内存连续复制后交给WIC32→24格式转换，不对每个像素调用Vec扩展，不使用无效alpha。常见主屏先BitBlt原尺寸一次，WIC Fant缩小后编码，避免GDI HALFTONE缩放及24bpp目标格式转换阻塞；源长边<=8192、总像素<=16000000（连续像素最多64MB），超限继续有界GDI预缩放，不分配任意原屏大小。WIC每图新建scaler，不复用其Initialize。改像素格式/stride时须检查非4倍宽度、上下方向、红蓝颜色和实际JPEG解码；`native_screen_capture_cost`在桌面FIFO下记录实际采集七次中位数，不能用它替代完整TLS验收。

优先`reverse_desktop_capture.rs`线程内D3D11/DXGI Desktop Duplication读取主屏，GPU接口只暴露有界BGRA矩形；仅默认显卡上原点(0,0)的非旋转主屏，其他情况回退上述GDI。缓存完整主屏最多16000000像素，Map按RowPitch复制，Acquire/Map均RAII配对ReleaseFrame/Unmap；LastPresentTime=0仅指针更新不能覆盖有效图像，首帧无有效缓存则临时GDI。无新帧可复用本租约最后完整主屏，几何/模式/窗口改变清缓存，首次16ms无帧临时GDI，ACCESS_LOST等错误释放GPU后回退。普通桌面/锁屏检查仍每轮先执行，不从失效接口继续发缓存。原生适配独占GPU和WIC，Hub/core/UI不引用图形接口。边界来源见微软[Desktop Duplication](https://learn.microsoft.com/en-us/windows/win32/direct3ddxgi/desktop-dup-api)。旋转、多GPU和实际驱动兼容留实体清单。

控制JSON<=4096，id/seq/字段严格验证；每认证连接最多256个已用租约ID，重复/已结束ID不重启，达到上限需重新连接。LRD1二进制48字节头（id、frame、view、w/h）+最多60000字节JPEG，w/h<=1280。成功捕获后先发送ready状态（view为十进制字符串），再发对应图像；异步SetWindowPos须确认实际竖向几何后才就绪。APK只接纳已宣布view，模式/窗口切换立即清图；使用conflated队列串行完成一次解码再取最新帧，避免持续取消解码使旧图永久滞留。真实JPEG尺寸先验证，绘制与手势使用同一缩放矩形并携带实际显示view；留白不点击，跨view手势/双指不滚动，滚动限频100ms。协议变化须同时维护Rust/Kotlin解析、共享向量和路由/旧端拒绝测试。

手机停止立即清除图像/输入，进入本地stopping；收到电脑stopped/failed确认窗口恢复后才能再次开始，迟到ready不能复活，5秒无停止回执要求重连。解绑在Shared::revoke中同步detach路由，迟到reader输入不能进入已撤销连接；正常Guard退出仍独立清理。修改这些入口须覆盖回执、超时、重启、解绑竞争和旧view。

更新顺序：改契约/向量→双端控制器→可替换系统适配→UI仅命令与快照→检查失焦/停止/断连/旧ID/token/view/未知字段/回执超时→FIFO第一阶段→提交实现→唯一真机清单→候选包含main后排队快进。不可将旧投屏、手柄授权或其测试证据当反向链路验收。

## 验证入口与限制

- Rust `reverse_desktop_tests.rs`（解析、身份/序号/view隔离、一帧背压、Guard/超时Drop、HD13片边界/旧端封包/ACK唤醒），`local_api_tests.rs` 的reverse_desktop路由；`reverse_desktop_jpeg.rs`实际WIC尺寸/BGR颜色回归及ignored `native_jpeg_quality_and_throughput`，必须在FIFO下以release优化执行该同像素1280×800七次中位数比较，不能用debug旧编码时间宣传正式版倍数。
- core `ReverseDesktopControllerTest.kt`（共享向量、旧端/蓝牙/安卓互连、ACK/输入/旧租约/超时与模式、HD未协商/乱序/超长/混view拒绝与完整ACK），app仪器 `desktop/ReverseDesktopDeviceTest.kt`。实际HD/TLS30帧记录median/p95间隔、尺寸和JPEG字节，当前专用3200×2000主屏要求长边>1280且中位间隔<125ms；数据是本机模拟器吞吐，不代表真实Wi-Fi或触屏到响应延迟。
- `scripts/check-reverse-desktop.py --ticket <active> --owner <owner> --output <本worktree/.builds/新目录> --host-binary <本任务Rust测试EXE>` 强制本工作区活动FIFO、官方emulator-5580与桌面资源，安装本轮两APK、启动测试专用WinForms窗口和Rust `android_reverse_desktop_host`，核对实际TLS/JPEG/竖屏/本机Unicode文本/恢复/停止/API；源码内Fake/构建不替代此链路。仅本次启动的模拟器/host/fixture可停止，不重启共享ADB；精确删除本次fixture内部文件。
- 主屏、GDI可见区域、JPEG最多20fps（旧端8fps）；不是硬件视频流。受保护/硬件覆盖内容、其他显示器、管理员权限应用、固定最小尺寸/自定义窗口、游戏/低延迟与实体输入法须按实际能力验证，不能宣称任意应用自适应或高帧率。截图/日志/构建产物在完成且无依赖后按规则清理，仅保留文字结论。

当前静态/编译与第一阶段结果以本轮交接为准，实体后续登记唯一 `docs/verification/Real_Device_Pending.md`。

安卓首页「使用我的电脑」仅提供单击启动或停止。QuickDeviceControls 的 hasOptions 仅对有设置的卡片开放长按。
