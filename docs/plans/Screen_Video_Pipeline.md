# 投屏视频链路调研与实施方案

2026-10-07，用户反馈华为 Mate70 Pro 同 Wi-Fi 下画面连续更新，但滑动和动画不流畅，并要求参考大厂做法。本文记录调研和分步实施；第1–5步已有各自范围历史验证，第6步2026-10-11发现的P2已在770b9f0修复，受影响播放器/调用链与main生命周期复核及#205第一阶段通过。第二阶段仍待用户集中真机验收，新版长时/实体性能不由旧证据自动覆盖。现有授权仍只包含用户主动开始的只读屏幕投屏。

## 查到的公开证据

| 来源 | 可确认的做法 | 对 LinkOS 的意义 |
| --- | --- | --- |
| [微软 Miracast 发送端要求](https://learn.microsoft.com/en-us/windows-hardware/design/device-experiences/wireless-projection-pc-manufacturers) | 硬件 AVC/H.264 编码为必需，HEVC 为高分辨率可选能力；推荐 5GHz 网络。 | 手机采集优先接视频编码器输入 Surface，减少 CPU 像素读取和图片压缩。 |
| [微软接收端指导](https://learn.microsoft.com/en-us/windows-hardware/design/device-experiences/wireless-projection-receiver-manufacturers) | 按网络条件调节码率，支持动态分辨率/帧率和 IDR 请求；低延迟模式建议接收端延迟小于 50ms。 | 有限队列、拥堵反馈和关键帧恢复要纳入设计；50ms 是其接收端建议，不是本项目端到端保证。 |
| [华为多屏协同卡顿排查](https://consumer.huawei.com/cn/support/content/zh-cn15965707/) | WLAN 频段/信道、同时下载以及 CPU 占用可造成卡顿；建议两端同 5GHz 网络。 | Wi-Fi 干扰仍需真机排查。这份资料没有披露 Huawei Share 内部编解码/传输实现，不能据此声称采用特定协议。 |
| [scrcpy 官方架构](https://github.com/Genymobile/scrcpy/blob/master/doc/develop.md) | 默认传送 H.264 视频；视频、音频和控制分 socket/线程；客户端默认尽快显示，避免额外视频缓冲。 | 可参考成熟视频管线和延迟策略；其 ADB/shell/隐藏 API 的授权方式不移植到 LinkOS。 |
| [Android MediaProjection](https://developer.android.com/media/grow/media-projection)、[MediaCodec](https://developer.android.google.cn/reference/android/media/MediaCodec) | 系统画面输出到 Surface，编码器可使用输入 Surface；每次采集仍必须取得系统授权。 | 使用公开 API 连接 MediaProjection → MediaCodec，保持现有前台服务和单次授权生命周期。 |
| [Android MediaFormat](https://developer.android.com/reference/android/media/MediaFormat)、[WebCodecs 规范](https://www.w3.org/TR/webcodecs/) | Surface 输入可限制编码帧率；可配置 B 帧数量。WebCodecs 可查询解码配置支持并提供硬件偏好与低延迟提示。 | 帧率和无重排序策略应显式设置；WebView/GPU 是否真正硬件解码须实际核验，偏好不是保证。 |

这些资料支持采用硬件视频编码、低延迟解码和拥堵控制的方向；不证明各厂商私有协议完全相同，也不证明当前 Huawei 设备已具备所需运行能力。

## 当前代码与实际瓶颈证据

首版是 ImageReader → RGBA/Bitmap → JPEG → 已认证 WSS → Rust 完整 JPEG 解码 → Base64 → WebView 轮询/图片加载。协议 8fps，采集与显示均在完成工作后再等 125ms，且每帧等待 ACK，实际吞吐还会受处理时间和往返时间限制。

未提交的 screen-v2 候选改为 30fps 时隙、复用像素缓冲、条件 IPC；同一 API36 B 模拟器真实动态画面，首版接收/不同图片加载约 6.63/5.65fps，候选约 13.23/13.31fps，未达到 18fps 验收门槛。单独试验 PC TCP_NODELAY 后没有改善证据，已撤回。详见 [专项记录](../verification/Screen_Smooth_2026-10-07.md)。模拟器加转发不能证明 Huawei 实体 Wi-Fi 性能；目前没有证据确认手机网络传输慢。

H.264 利用帧间信息压缩的特性适合这种连续画面。改为视频流有望降低带宽及 CPU 工作，但实际收益须测量；简单把 JPEG 参数调到 60fps 无法消除目前链路的处理与等待。

## 解耦约定

- `android/core/.../ScreenController.kt` 继续拥有认证目标、请求 ID、状态、流控及超时，只依赖传输契约、注入时钟和按 ID 关闭采集的适配器。纯层不依赖 MediaCodec、Activity 或 UI。
- `android/app/.../screen/ScreenCaptureService.kt` 独占 MediaProjection、VirtualDisplay、编码器、Surface 与工作线程。方向变化替换编码 Surface 并 resize 同一 VirtualDisplay，不复用授权创建第二个 VirtualDisplay；结束按代际清理资源。
- Rust `screen.rs` 拥有已认证流和有上限的媒体队列，只做协议/尺寸/序号/预算验证和路由；视频解码不放在文件/聊天处理循环中。平台窗口/IPC 在 `screen_window.rs`、`main.rs` 组合层接入，Hub 不反向依赖 UI。
- `screen-viewer.ts` 消费明确的媒体订阅和只读状态，负责 decoder/画面资源、订阅解除及迟到回调丢弃。组件不修改 Hub 或手机内部状态；窗口关闭停止本 ID，不停止新的请求。
- 新媒体通道的认证由会话适配层复用已有信任。短期能力必须绑定当前认证连接、目标电脑和本次请求 ID，断连/撤权即作废；不把公开端口、设备发现或静态 bearer token 当授权。
- 现有 v1/JPEG 路径兼容、单次系统确认和内存-only 边界保留；不新增输入、音频、录像、剪贴板或自动投屏。协议适配不修改文件/聊天/相机契约。

## 实施顺序与门槛

1. **先验证完整视频管线能力。** 同一设计 worktree，在专用 AVD 测 MediaProjection → MediaCodec Surface 的实际编码输出；记录编码器名称、`isHardwareAccelerated`、配置及输出帧率。先用兼容性较广的 H.264，候选默认 720p/30fps、约 4Mbps，设置帧率限制、无 B 帧和短 GOP。这些是起始参数，按实测调整。电脑在真实 Tauri WebView 查询 WebCodecs AVC 配置和安全上下文，解码实际输出流并显示；不以 API 存在或支持查询代替播放验证。若不能使用，再评估原生 Media Foundation 解码适配器。虚拟机软件编码不冒充 Huawei 硬件编码。
2. **稳定新媒体契约后再接入。** 单独版本/能力协商，不把 H.264 塞进现有 JPEG 字段。规定 codec 配置/SPS/PPS、关键帧标记、时间戳、方向变化代际、长度上限、分块和超时；关键帧可能超过现有 64000 字节，必须有限重组。Rust/Kotlin 共享有效与非法向量，拒绝混版、错会话、重放、乱序、超长及失联残片。不自动降级绕过权限。
3. **持续推流与低延迟显示。** 取消视频路径的逐帧 stop-and-wait，使用有上限的发送/接收流控窗口和有限队列；控制与文件不拖住视频。首选具备当前身份绑定的独立媒体连接，先复用安全会话控制，不同时重写整个传输栈。PC 通过推送传递二进制数据，取消 JPEG 完整 CPU 解码、Base64 和取图轮询；优先低延迟解码，输出立即显示并释放 VideoFrame。主页面状态仍低频只读，不广播媒体给无关窗口。
4. **处理拥堵、恢复与方向变化。** 队列满时不无限堆积；H.264 差分帧不能像独立 JPEG 那样任意丢弃。发生丢帧/重建时丢弃失效依赖、请求关键帧，以本次代际配置重新开始。按统计降低码率，再降低分辨率/帧率；设置上下限和滞回，避免反复切换。低开销心跳用于静态画面活性，不能将静态无编码帧误判掉线，也不能把心跳计入有效帧率。
5. **第一阶段验收再提交。** FIFO 中执行相关两端自动回归及专用 API36 的真实系统授权、动态画面、方向变化、窗口关闭/两端停止、断连、拥堵/解码错误、重新授权。记录接收、解码输出和实际绘制次数、有效不同画面、帧龄/队列深度以及时间统计；默认 30fps 下持续动态画面有效绘制至少 24fps 为视频候选门槛，不靠序号或重复帧凑数。帧龄使用同端单调时钟或经校准的跨端时间，不能直接相减两个设备时钟。运行不少于 10 分钟，资源和延迟不随时长累积。必要目标按设备能力明确分档。
6. **独立结构复查与第二阶段。** 追踪状态所有者、依赖方向、取消回调和媒体订阅，确认没有 UI/平台反向引用或无界缓存。第一阶段通过并释放后提交实现，更新唯一真机清单 RD-043 的实现版本和测试步骤。用户集中验收 Huawei Mate70 Pro 同 5GHz 网络的滑动/动画、后台/锁屏、手机温度和持续运行；实体低延迟/硬件加速未实测前保留待验证状态。

## 主要风险与决策

WebCodecs 受 WebView 版本、系统 codec、GPU 与配置影响，硬件偏好可能回退或拒绝。MediaCodec 厂商实现的配置、尺寸对齐和 resize 行为需要真机验证。采用已有 WSS 可简化身份复用，但 TCP 丢包会阻塞后续媒体，所以先量化实际局域网表现，持续存在明显问题再评估 WebRTC 的认证信令/RTP 拥堵控制与 Android 依赖；不同时引入 UDP 自制重传加密协议。

接收端不得再完整 CPU 解码后才发 ACK；也不得只删除校验却把不受限制的复杂数据交给解码器。编码边界、队列预算、超时、decoder 错误和停止必须构成可观察的失败路径。

## 当前状态

2026-10-07，第1步能力探针已实施并由 FIFO #149 通过：真实系统授权 → MediaCodec Surface AVC → 实际 Tauri WebView WebCodecs → RAF 绘制；6秒动态不同画面约29.47fps，20秒598帧，系统拒绝及停止释放通过。实现 `80319dd`；命令、配置、原始证据、解耦复查和限制见 [能力验证记录](../verification/Screen_Video_Capability_2026-10-07.md)。模拟器 `c2.android.avc.encoder` 为软件编码；电脑实际硬件加速仍未证明。

该探针只存在于显式构建的测试APK和CDP注入，使用临时loopback/ADB reverse测试通道，没有修改生产CSP、媒体协议或正式投屏功能；不构成WSS/实体Wi-Fi/10分钟性能验收。screen-v2/JPEG 候选仍未提交、未交付，性能第一阶段未通过；原首版 EXE/APK 保留，运行程序未替换，未合入 main、未推送。

2026-10-07，第2步已完成：实现 `b00c50ae19ca496899f51655d02f7d4f2bfd7dfb`，独立 `protocol/screen-media-v1.json` 与Rust/Kotlin纯模块。能力选择只能收窄；LPSV连接代际/请求绑定，配置/SPS/PPS/方向代际、IDR/序号/PTS、单AU2 MiB/块60,000及500ms重组清理。FIFO #150 Rust5/core75/两APK/lint0错误及API36 ART同源向量1通过，源码未变；命令、摘要与解耦复查见 [第2步证据](../verification/Screen_Media_Contract_2026-10-07.md)。协议模块不调用采集/网络/UI，不注册生产分派；正式适配器提供已认证transport handle、系统授权和销毁，并在同一有序媒体流按配置→首IDR交付，限制decoder/显示队列。

2026-10-07，第3步实现 `1c81389a99aa09ca2a09fda63d5611fa30f2f1c6`，正式单次系统授权/Surface AVC、当前控制/可信身份绑定的独立WSS、有限发送/重组/四AU本地窗口与TCP背压、二进制Channel/WebCodecs。#156通过干净候选的短时实际功能/界面：系统拒绝/允许、20秒不同画面27.48fps、全屏/恢复几何、两端停止/清屏、新系统授权及断连；PC接收至绘制p95 19.7ms不代表端到端。前端9、同源Rust51+5/core73/两APK/lint0；源/产物摘要及证据见 [第3步记录](../verification/Screen_Video_Stream_2026-10-07.md)。旧JPEG候选完整保留未提交，干净构建排除，普通程序未替换、未合入main/推送；RD-043登记本次开发版本。

2026-10-07，第4步完成：主体 `798707a`，最终首IDR截止修正 **`379db01a1f7a14bb01ffe5de55919d336b186fc0`**。每秒反馈/有限质量阶梯和滞回，新配置+首IDR恢复，同次系统授权的方向/尺寸代际与同一VirtualDisplay resize/setSurface；恢复3次/10秒，等新配置及首IDR各5秒期限。#163前端11/Rust54+5/core76/两APK/release/lint0，B真实仪器1、20秒不同26.37fps、方向/decoder/650ms真实IPC延迟降4Mbps到2Mbps、积压突发gen5恢复、静态16秒和停止/重授权/断连通过；#162中间候选也通过。源/产物摘要、失败修正、分层复查和限制见[第4步记录](../verification/Screen_Video_Recovery_2026-10-07.md)。恢复不增加系统授权或输入/录像，超限结束后由用户再次确认。

2026-10-08，第5步完成：**#186 passed**并清理释放，正式动态603.1276秒、16,071不同画面、**26.65fps**，每窗≥25.30；资源增量预算及本地p95前后23.5/25.3ms通过。全部质量档/实际尺寸FPS/回升、零AU20秒原WSS心跳、实际FLAG_SECURE、方向/decoder/拥塞、两端/OS窗口/通知停止、真实Keyguard锁屏、重新授权/控制断连通过。同源#179宿主2/前端11/Rust56+5/core76与构建，最终仪器APK/lint0错误20 warnings。修复持续慢消费Pong积压和IPC配置事件漏计槽；完整数字/来源/边界复查/视觉与失败历史见[第5步记录](../verification/Screen_Video_Acceptance_2026-10-08.md)，固定实现SHA见RD-043。

2026-10-11，**第6步结构复查已执行、未通过**：跨手机Controller/平台服务/媒体认证/Rust Hub/窗口/decoder追踪，职责、依赖及应用层有限预算成立；player旧代recover Promise迟到失败缺少epoch/generation归属，可销毁已配置的新代。#201现有player6项通过，deferred复现确认；逐项结论、源摘要和最小修复/回归建议见[结构复查记录](../verification/Screen_Video_Structure_2026-10-11.md)。本轮只提交文档，下一步修复并按FIFO复验后重查结构。

2026-10-11，修复及集成实现770b9f0：reset后捕获恢复epoch/generation，旧失败不能停止新decoder，当前失败仍结束；ScreenActivity复用main页面owner、活动采集保活并修正订阅前初始化。#203先确认RED，最终#205自动回归/实际短视频完整矩阵/目录导航及Camera2/TLS生命周期通过、资源清理后提交，受影响调用链范围限定解耦复核通过。全部数字、初次失败、来源/产物及新版长时保留项集中见[集成记录](../verification/Screen_Recovery_Integration_2026-10-11.md)。旧复查P2在此关闭，原失败证据不删除。

Huawei同5GHz真机仍待用户集中验收；AVD及消费注入不证明实体端到端/弱网、硬件加速、温度或OEM结果，RD-043更新770b9f0且保持待用户集中真机测试。主线按独立合入FIFO推进，不重新部署或推送；旧6268522和#186只保留历史范围。

本轮实际分层入口更新：新增core ScreenVideoController持有认证目标/状态；app ScreenVideoCaptureService拥有平台资源，VideoConnection认证适配；Rust screen_video.rs纯Hub、screen_video_window.rs组合、session.rs认证；screen-video-player.mjs/viewer拥有decoder/画面。上文解耦约定中ScreenController/ScreenCaptureService、screen.rs/window/viewer为最初路径，当前新AVC按这些独立模块维护，旧路径保留JPEG兼容，避免混改未通过候选。
