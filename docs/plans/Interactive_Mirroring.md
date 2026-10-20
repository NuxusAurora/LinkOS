# 投屏交互与声音对齐设计

2026-10-20；状态：**用户已回复“接受”，免Root方案及拖放边界已确认；核心d88fe857第一阶段#657通过，最终集成记录及实体RD-074–078见专项验证**。

用户要求补齐电脑鼠标键盘控制、镜像内双向拖放和投屏声音，并达到苹果级别。本设计将这一目标拆为可验收行为；免 Root 的 Android 公共接口不能直接保证苹果示例中的镜像直接拖出和手机锁定后继续操作。苹果官方列出了照片/文件等示例，没有保证所有第三方App都支持拖放；两端都需要建立实际App兼容矩阵。不得把替代流程或开发计划记为对等完成。

实现从main已提交34186fc17d48f302e6202a2bb4878e0cb2b9bfbf的独立codex/interactive-mirroring工作区推进，minSdk31/targetSdk36。核心d88fe857、第一阶段#657及最终集成结论集中[验证记录](../verification/Interactive_Mirroring_2026-10-20.md)，实际维护入口[interactive-mirroring](../../.agents/skills/linkos-feature-maintenance/references/interactive-mirroring.md)。日常安装和发布保持原版本。以下保留设计目标及未被第一阶段覆盖的验收门槛。

## 目标及平台差异

| 交互 | 苹果官方行为 | 建议的 LinkOS 交付与限制 |
| --- | --- | --- |
| 鼠标 | 点按、按住、滚动、轻扫 | 无障碍手势：点按、长按、连续拖动、纵向滚动及 Shift 横向滚动；手势排队与取消必须实测，不能仅按松开后的轨迹回放充当实时拖动 |
| 键盘 | 键入与快捷键、主屏幕和 App 切换 | 中文输入法组合提交、英文、emoji、删除、选择/光标、Enter；返回、主屏幕、最近任务提供短按钮及 Windows 快捷键。应用自定义快捷键按实际支持登记 |
| 声音 | 手机媒体在 Mac 播放，Mac 调整接收音量 | 同一系统投屏授权内采集允许的媒体播放，在电脑正常输出设备播放；独立静音/音量，不要求耳机。Android 允许 App 拒绝采集，通话/麦克风不在本轮范围，不能保证手机端同时静音 |
| 电脑拖入手机 | 拖到对应 App 接收位置 | 目标输入框支持 MIME 且用户启用 LinkOS 输入法时，可通过 commitContent 交付图片等内容；输入框可忽略精确插入坐标。其他文件提供系统分享或保存收件的明确选择，不能称为直接拖入任意 App |
| 手机拖到电脑 | 直接从照片/文件等 App 拖到桌面 | 公共接口不能从镜像像素取得第三方 App 的原始文件/拖放载荷。建议由源 App 的系统分享/文件选择交给 LinkOS，接收完成后从镜像窗口的小型文件托盘原生拖到 Explorer；这是分享接续流程，尚非苹果示例中从照片/文件直接拖出 |
| 锁屏与授权 | iPhone 保持锁定且可镜像交互 | Android 15 QPR1+ 锁屏会自动结束 MediaProjection；保留系统授权和撤权，不承诺锁屏后继续远控或免系统确认 |

本设计推荐公共 API、免 Root 路线。镜像直接拖出、锁屏使用和手机端强制静音若要进一步接近苹果体验，需要进一步确认厂商提供的系统集成能力，不能凭 Root/ADB 或模拟触摸保证实现。用户已回复“接受”，确认上述差异及首次无障碍/必要输入法设置；这不代替每次系统确认。

## 设计时基线与复用边界

- 视频已使用 `protocol/screen-media-v1.json`、core `ScreenVideoController.kt`、app `screen/ScreenVideoCaptureService.kt`、Windows `screen_media.rs`/`screen_video.rs`/`screen_video_window.rs` 和 `screen-video-player.mjs`/`screen-video-viewer.ts`。已有代际、IDR恢复、有界队列、精确窗口 ID 和完整等比显示；当前 viewer 只暴露停止/全屏，没有输入或文件拖放通道。
- `screen/ScreenActivity.kt` 与 `audio/AudioShareActivity.kt`/`AudioShareService.kt` 显式阻止手机音频采集和投屏共存。`audio/PlaybackCapture.kt` 总是自行取得并销毁 MediaProjection，不能在组合投屏时直接调用 `open()`，也不能直接删除互斥检查后启动第二个授权。
- `protocol/audio-v1.json`、core `AudioShareController.kt`、Windows `audio_share.rs`/`audio_bridge.rs`/`native-camera/shared_audio.h` 已有 PCM48k/立体声/16位、有界确认窗口和原生播放；现有共享耳机业务限制和线包没有视频同步时间戳。可复用底层格式/播放适配，不把投屏逻辑塞入共享耳机 Controller 或沿用无时间戳包冒充音画同步。
- Windows `chat.ts`/`floating.ts` 的拖入只调用 `send_file_path`。文件引擎为 `transfer.rs`、`transfer_protocol.rs`、Android core `TransferController.kt` 与原 SAF/MediaStore 适配。应复用传输、哈希、取消和保存流程，不从聊天 UI 借用状态或两小时轮询循环。
- Android `MainActivity.kt` 当前 ACTION_SEND 只消费 EXTRA_TEXT；现有 `.photo` 和 `.update` FileProvider 各有独立类与根目录。新增文件分享接收/富内容 Provider 必须独立声明，不能扩大照片/更新 Provider 的可见目录。

## 解耦约定

| 职责/资源 | 归属与依赖 |
| --- | --- |
| 本次镜像目标、能力、控制许可和子资源 ID | 新增纯 MirrorSession 状态机；通过组合根连接现有视频、输入、音频、文件引擎，只提供命令及只读快照。核心协议/控制器不依赖 Compose、Tauri、AccessibilityService 或 WASAPI |
| 手机手势/编辑器 | Android 平台适配器，注入到纯输入控制器；只接收当前认证镜像会话的有界命令，不暴露通用 Intent、shell 或系统输入注入服务 |
| MediaProjection/VirtualDisplay/编码器 | ScreenVideoCaptureService 独占拥有，一个系统授权只调用一次 getMediaProjection/一次 createVirtualDisplay；旋转/恢复继续 resize/setSurface |
| 投屏音频采集 | 从 PlaybackCapture 提取只拥有 AudioRecord 的适配器，借用当前 projection，close 不停止 projection；组合服务关闭 recorder/reader 后才销毁唯一 projection。独立共享耳机继续自己拥有原授权 |
| Windows 播放和声音路由 | 投屏音频控制器拥有有界队列与原生播放句柄；复用底层 WASAPI 适配。默认选电脑当前输出、独立静音/接收音量，不改变系统默认设备或借用耳机业务状态 |
| 文件传输与跨 App 内容交付 | 原传输引擎拥有源流、校验和正式收件；新增交付适配器只管理与当前镜像关联的批次、富内容临时 URI、native drag 和交付状态。文件字节不经过输入 JSON |
| UI 与自动化 | viewer 只消费快照和调用精确 ID 命令；Tauri/本机 API 统一调用同一服务，平台适配不反向引用 UI。组合层负责释放，而不是依靠某个页面仍存活 |

时钟、输入执行、PCM播放、URI访问与文件拖放放在需替换的适配边界，以便独立验证；不新增通用事件总线。共享耳机和投屏音频的资源冲突在组合根原子决定，不能读取状态后竞态启动或停止别人的业务。现有视频流、文件持久收件和用户输入法均有自己的归属，不能在一个镜像窗口退出时粗暴清空全局状态。

## 输入与授权设计

1. 手机投屏页保留目标电脑与开始/停止，增加“允许电脑控制”“共享声音”的会话选项。观看不依赖无障碍权限；控制需用户在 Android 系统设置明确启用对应服务。Android 系统投屏确认每次保留；需要全屏坐标时 API34+使用 default-display 配置并实测 OEM 行为，无法确认捕获区域与触摸显示一致时禁用坐标控制。
2. 新增的无障碍服务声明最小所需手势/编辑能力，平台绑定权限正确配置。只在当前镜像允许控制时执行命令；权限仍开着但会话结束时不接受操作。无密码/整页内容回传，不保存按键、输入文字或跨应用节点树。
3. API33+可使用 Accessibility InputMethod 的 commitText/编辑操作。API31–32的完整 Unicode 编辑，以及富内容交付，建议提供独立 LinkOS InputMethodService，由用户启用并在系统选择；不静默替换默认输入法。电脑使用自身 IME 组合完成后提交，避免拼音中间态变成重复字符。无当前可用连接时返回短状态，不用全字段替换或剪贴板绕过。
4. Canvas内容矩形按 contain 算法扣除黑边，再映射归一化坐标。协议绑定当前视频尺寸/旋转代际和 display；旧画面/旧代际/恢复/尺寸不确定期间拒绝输入。坐标越界、非有限数、超长轨迹、未知按键和过量请求严格拒绝。
5. 连续按住/拖动使用有界串行手势执行及 continuation；不能每个 move 发新 dispatchGesture，因为官方行为会取消正在进行的其他手势。失焦、pointercancel、窗口离开、释放控制、手机锁定/撤权、断连和窗口关闭均释放持有状态并清空尚未执行的输入。系统不提供撤回已完成点击的能力，不能声称能回滚已经执行的动作。
6. 输入仅对聚焦镜像窗口生效；正常桌面快捷键与 Ctrl+C/V 的系统含义需明确映射，不能全局抢键。只转发用户在镜像中的明确操作；粘贴使用既有剪贴板权限与有界文本规则，不因启用控制扩大后台剪贴板采集。

## 声音与同步设计

- 投屏服务从同一 projection 创建 playback capture AudioRecord，仅 MEDIA/GAME/UNKNOWN、同用户 profile、排除 LinkOS自身；RECORD_AUDIO 在开启声音时检查/系统确认，不回退到麦克风。声音权限拒绝或源 App 禁止捕获时仍可观看，准确区分“未授权”“不可用”和“正在播放”；静音样本本身不能证明源 App 禁止捕获。
- 建议新增独立、明确协商的 `mirror-audio-v1` 时间戳媒体契约。复用 PCM48k/双声道/16位，单片不超过40ms；带当前mirror/video绑定、音频代际、单调序号及采集时间。需先验证 AudioTimestamp 与视频输出 PTS 的同源映射，不能直接比较手机与电脑时钟。
- 音频传输与视频/输入保持独立有界媒体队列；满队列以实时性策略丢弃/重同步，累计过期片不能在恢复后补播。视频恢复更换有效配置时同步调整音频播放基准。输出采用有界 jitter 缓冲及共享时间线，避免音频立即播放而视频任意恢复。协议要明确预算、超时、旧代际和静音处理，跨 Kotlin/Rust 使用相同向量。
- 建议局域网验收目标：音画偏差绝对值 p95≤100ms，输入端到端可见响应 p95≤150ms；这是 LinkOS 的待验证目标，非苹果公开指标。跨端需测试夹具/外部拍摄校准；本地IPC计时不等于端到端。
- 手机可能同时外放，Android 公共 playback capture 不保证重定向/静音源 App。电脑音量仅调整接收流；耳机拔出与输出设备变化按明确用户策略暂停或切换，不暗中改默认设备。已有共享耳机活动时展示冲突选择，不自动抢占；投屏独有子资源只按自身ID停止。

## 双向文件交付设计

电脑拖入：native drop取得明确用户选择的本地文件→规范路径/拒绝目录和重解析点/检查上限→原文件引擎传给当前可信手机→哈希完成→由用户选择的目标交付。原文件上限和背压保持；建议批次≤20、逐项串行，取消/超限不启动剩余项。路径不发送到手机、远端名称不作为本地路径、重复名称不覆盖。

对当前编辑器：需 LinkOS IME实际激活、EditorInfo 声明 MIME且 InputConnection仍属于本次编辑器，才可 commitContent；输入框变化后不能把排队图片交给新会话/新应用。read-only content URI仅暴露本批次临时已完成文件，并有严格归属/期限和清理；跨进程 grant生命周期要实测。接收方返回 true可能只是异步接收，界面只能显示“已交给应用”，不能声称照片已上传/消息已发送。拒绝或未支持则保留文件并提供系统分享/保存，不自动发送消息。

手机拖出：新增只接收用户显式 ACTION_SEND/ACTION_SEND_MULTIPLE 的文件入口；验证 content URI权限/数量/MIME/实际读取预算，不能执行传入 Intent、抓取远程链接或任意遍历存储。沿原文件传输送到电脑，完成后托盘项绑定已校验的本地文件。原生 drag适配器仅向 Explorer交出这些文件，按系统复制语义；拖放取消不删除正式收件，临时导出仅在确认无消费者后释放。拖放开始/取消/目标拒绝、中文路径、重名、大文件均需 Windows原生实测；DOM的dragstart或下载成功不能替代。

本设计没有找到免系统集成即可截获任意第三方 App原生DragEvent并提取载荷的公共桥。连续鼠标拖动可以操作手机App内部UI，但不代表能把它的原始文件拖出电脑窗口。这一项保持能力缺口，不用截图、共享目录浏览或“已保存到手机”替代验收。

## 协议、兼容及本机 API

已新增 `protocol/mirror-control-v1.json`、`mirror-audio-v1.json` 与两端纯校验模块，共享严格向量及边界以实际契约为准。控制能力在已认证会话中显式协商，未协商的旧端不收到未知消息；已有 screen-v1/screen-media-v1客户端保留纯观看路径。输入采用严格键集合、随机mirror ID、认证会话绑定、单调序号、帧几何代际、明确能力和有界载荷/速率；数值预算在能力验证后固定到唯一协议，不用扩展BLE信任。

现有文件字节继续 transfer-v1；需要关联批次/交付结果时在协商的镜像控制中引用已授权 transfer ID，不复制另一套传输协议。新旧版本不兼容时显示功能不可用，不能降级到未认证网络、ADB或任意Intent执行。

电脑本机 API补建镜像快照、控制许可状态、精确ID停止/失焦释放、音量/静音、明确文件批次与已授权输入命令等缺失入口；严格复用业务服务及 loopback/DPAPI令牌/实例隔离/参数限额，绝不通过API开启手机系统权限或新一轮采集。同步已存在的 `protocol/desktop-api-v1.json`、`scripts/desktop-api.py` 和维护指导。Tauri命令校验 `video-<id>`与当前镜像关联，旧窗口无权操作新会话。

## 界面约定

沿现有画面优先、系统字体和平色控件，不复制苹果外观截图或引入营销卡片。短工具栏容纳返回/主屏幕/最近任务、控制状态、声音、全屏与停止；窄窗口将次要操作收入菜单，主停止始终可达。电脑44px/手机48dp操作目标、键盘可达焦点、大字体与减少动效保持。黑边和工具栏点击不会向手机发送输入。

加载、授权、控制关闭、恢复、声音不可用、拖放接受/拒绝、完成和终态由只读快照派生。指针或编辑器活动期间保留必要控制提示，恢复/尺寸变化立即解除输入；结束清画面与实时状态，不留“正在控制”的过期胶囊。文件托盘只在有明确项目时出现，发送/交付/应用接受分别显示真实短状态。

本设计已读取 ios-hig-design及手势/权限参考、widgetkit及相关布局/状态指导、activitykit及生命周期参考、avoid-ai-design；已在Compose/Tauri落实短控制、44px目标、窄菜单、状态生命周期与减少动效；#657查看真实横竖窗口/菜单且353px视口无横向溢出。听感/物理输入与苹果等效体验仍未验收。

## 实际进展

步骤0已确认；步骤1–5在公共API范围实现，#657验证API31/36输入、同projection、跨测试APK UID只读内容、原件双向SHA、原生COM载荷契约及默认输出非零PCM；实际Explorer动作仍待实体。步骤6自动回归和API36真实EXE/系统授权/TLS 20秒及600秒流程通过，最终桌面反馈/遮挡及与媒体剪贴板的合并交集经#662/#663复验通过。600秒29.326fps、本地解码尾部P95 22.3ms不能当端到端，声音软件队列也不代表声学同步/听感。未覆盖门槛统一在RD-074–078，不因表中目标而宣称已通过。

## 实施顺序与验收门槛

| 步骤 | 可交付结果 | 进入下一步条件 |
| --- | --- | --- |
| 0 设计确认 | 用户明确接受免Root方案、新无障碍/必要输入法设置及平台差异，或指定要求继续研究系统合作 | 不在尚未接受的替代流程上宣称满足完整苹果目标 |
| 1 能力验证 | API31与API36手势 continuation、Unicode/IME、MIME富内容与拒绝、同projection音视频采集/共同时间基准、Windows真实native drag小范围验证 | 确认可行边界；失败先修或更新设计，不先铺完整UI |
| 2 协议与纯状态机 | 两端严格向量、协商、ID/会话/几何代际、速率/预算、取消与超时；新增本机API契约 | 错会话/重放/过期回调拒绝，旧端观看路径不受影响 |
| 3 输入控制 | Android适配、IME、viewer映射及组合根；按需系统设置与会话控制 | 点按/长按/滚动/实时拖动、中文/emoji/光标/失焦/横竖切换实测；输入不得落到旧/不可见画面 |
| 4 同步声音 | recorder借用、独立媒体通道、有界播放、音画同步、正常输出与音量 | 原共享耳机/拍照预览回归；拒权/禁捕/耳机拔出/旋转/恢复/撤权可用且资源归属正确 |
| 5 文件交付 | native drop、原传输批次、IME富内容/系统分享、手机分享接续和原生拖出 | 真正目标应用收到原文件/URI及Explorer实际字节SHA；明确替代/不支持矩阵，不自动点发送 |
| 6 综合验收与交付 | FIFO下双端回归、API36实际TLS/MediaProjection/窗口、必要API31兼容；解耦后置复查；本地提交/唯一RD条目/main队列 | 各步骤实际通过才更新状态；无真机不伪造，按项目规则留集中验收 |

测试申请前固定worktree输入摘要与产物，所有设备/构建/桌面测试共用现有FIFO。第一阶段至少覆盖允许/拒绝、错误绑定/旧ID、窗口关闭/失焦、输入法切换、镜像停止/锁屏/撤权、网络失联/恢复、旋转/黑边/高DPI、满队列与文件取消清理；API31不能用API36结果替代。通过后先清理释放再提交实现，并在唯一 `docs/verification/Real_Device_Pending.md` 登记新增真实设备项。核心实现已提交d88fe857并登记唯一RD-074–078；最终合并版本及其复验另记，旧RD证据不自动扩大。

第二阶段使用真实手机、实际Windows输入/显示/声音/Explorer及用户常用App：长按/拖动与中文连续输入、原始媒体与音画同步、双向文件原件/目标App能力矩阵、Wi-Fi波动/后台/OEM权限/锁屏与快捷停止。连续10分钟性能与资源趋势、外部校准的端到端延迟、用户实际听感/操作体验分别记录；软件AVD和本地计时不能替代实体通过。

解耦后置复查必须沿组合根→纯控制器→平台适配/窗口/API核对状态写入、资源拥有者、旧回调、取消/销毁、Provider边界及双实例隔离，与功能结果分别报告。本轮已按组合根、平台资源、协议和窗口逐项复查，限定结论见专项验证，与功能通过分开。结束按全局规则删除无依赖任务包/缓存/原始证据，只保留文字版本/票号/摘要与未测项。

## 官方依据（2026-10-20读取）

- [Apple：iPhone镜像](https://support.apple.com/zh-cn/120421)，页面标注2026-10-15；输入、声音、拖放和锁定使用是本轮参照目标，不把其平台行为当作Android已支持。
- [Android：AccessibilityService](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService)：用户启用服务、手势能力、dispatchGesture取消已有手势；平台适配必须实测。
- [Android：Accessibility InputMethod](https://developer.android.com/reference/android/accessibilityservice/InputMethod)及[AccessibilityInputConnection](https://developer.android.com/reference/android/accessibilityservice/InputMethod.AccessibilityInputConnection)：API33+输入与编辑接口，不能据此宣称API31具备相同路径。
- [Android：Image keyboard support](https://developer.android.com/develop/ui/views/touch-and-input/image-keyboard)：IME commitContent与目标声明MIME合作，返回接受不代表目标应用已完成业务发送。
- [Android：Drag and drop in multi-window mode](https://developer.android.com/develop/ui/views/touch-and-input/drag-drop/multi-window)：源View启动、目标View接收、跨应用content URI授权；本设计对任意App桥接缺口的判断来自这些接口约束及源码现状，非官方给出的“LinkOS不支持”结论。
- [Android：Media projection](https://developer.android.com/media/grow/media-projection)：每次授权/单次token与VirtualDisplay、捕获区域、系统撤权与Android15 QPR1+锁屏自动停止。
- [Android：Capture video and audio playback](https://developer.android.com/media/platform/av-capture)：RECORD_AUDIO、projection同意、同profile、源App采集策略与AudioRecord播放采集配置。

以上为设计时官方依据；实际构建/设备/视觉/性能范围以专项验证为准，实体听感与端到端指标尚未验收。
