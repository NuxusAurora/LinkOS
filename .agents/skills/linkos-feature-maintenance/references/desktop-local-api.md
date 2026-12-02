# 电脑本机 API

2026-10-24新增POST `/v1/album-backup/thumbnail`，严格 `{id,entry}` 两个32位随机句柄；复用相册Hub的当前批次/可信会话能力和128张内存LRU，返回有界160px/32KiB JPEG的data URI（base64后约44KiB）或旧端/仅蓝牙空值。无任意路径/URL，不传原图、不触发备份/清理。async分支先克隆Hub再释放Sessions锁，Tauri同一服务；协议desktop-api-v1、desktop-api.py白名单和严格路由测试同步。功能与回归见[相册指导](album-backup.md#按需缩略图与权限短句2026-10-24)，#1109通过，实体仍RD-090。

2026-10-24更新快照增加只读 `notes`，与target_version配对，下载/合成/校验/安装阶段保留。GET `/v1/update` 与 Tauri 仍复用同一 Updates 服务，`scripts/desktop-api.py --path /v1/update` 原通用返回不需增加写操作；loopback/DPAPI/实例禁用边界保持。公告来源、预算与回归见[应用内公告](package-delta.md#应用内公告与本次更新说明2026-10-24)，实际结果按当轮验证记录。

2026-10-22可选麦克风驱动入口：GET `/v1/peripherals/devices` 复用 media_bridge 只读快照，`audio` 为自动识别虚拟端、`manual_audio` 为高级设置显式选择的其他输出（高位 uint32 不透明 token，须按本次快照回传，启动重检）。POST `/v1/peripherals/driver-website` 严格空对象，仅请求打开固定 VB-CABLE 官网；不接受 url/install 等字段，不下载/安装/修改默认设备。Tauri 同服务、独立 STA COM，无 Sessions 锁内系统操作；认证/loopback/实例隔离保持。契约 desktop-api-v1、客户端 desktop-api.py 与路由拒绝测试同步；#809 实际隔离 EXE 枚举及严格字段/固定官网接受通过，实体安装/浏览器观感与第三方驱动收音仍 RD-087，维护见 [外设指导](phone-peripherals.md#应用内可选麦克风驱动入口2026-10-22)。

2026-10-20默认正式目录的客户端反重定向与一次性有界返回见[桌面运行时](desktop-runtime.md)：`scripts/desktop-api.py`从包宿主启动时转交同用户正常桌面上下文，显式测试profile维持隔离。服务路由/认证/权限不扩展；安装/持久状态验证同样必须确认实际物理目录。

2026-10-20镜像API：GET `/v1/mirror`，POST input/release/files/cancel-files/deliver/drag，PUT volume，均在`/v1/mirror/`；停止复用`/v1/screen/stop`。严格body、当前镜像ID/显示代际/编辑器token，files异步返回accepted+batch，GET批次显示真实手机交付结果，不能当消息已发送。drag仅已校验文件token、无任意路径读取；files仅明确本地文件并复用原传输。`mirror_commands.rs`组合至相同Hub/服务，不修改系统权限/发起新采集。协议desktop-api-v1、脚本desktop-api.py、完整源码/限制/验证见[交互维护](interactive-mirroring.md)。

2026-10-20新增`POST /v1/files/save-to-phone`（device/path，严格同send校验），复用desktop_operations::save_to_phone/文件Hub的save用途，接收位置由Android固定；请求只表示入队，GET /v1/files观察实际complete/failed。`scripts/desktop-api.py --path`已登记，原loopback/DPAPI/限长、唯一可信会话及测试fixtures不变；无原始剪贴板读写接口。契约与联调入口见transfer-v1/desktop-api-v1及[媒体剪贴板指导](clipboard.md#双向图片视频2026-10-20)。

2026-10-19成片显示读取：POST `/v1/peripherals/photo-preview`，严格body仅`id`（32位小写hex、已完成photo请求），调用同Hub::photo_preview，返回mime/data(base64)/width/height。显示JPEG≤512KiB/1280边长，默认外设快照仍不返回成片像素；不收路径、不改原图、不授予采集。客户端scripts/desktop-api.py及契约desktop-api-v1同步。边界与回归见外设指导拍照实时画面节。

2026-10-19悬浮通知中心GET/POST `/v1/ui/notification-center`：GET本实例visible/width/height；POST严格仅action=open/collapse/hide。local_api只解码，main组合至floating.rs，不持Sessions锁或读取正文，不开启同步。复用loopback/DPAPI/严格字段/实例隔离，客户端desktop-api.py。accepted仅代表命令接受，GET观察异步resize；验证与恢复入口集中通知指导/本轮验证记录。

2026-10-18本轮体验简化的源码入口、权限/状态/目标边界与验证步骤集中见[体验简化维护](ux-simplification.md)；本轮界面入口优先按该指导，实际通过范围以交接和唯一真机清单为准。

2026-10-21用户确认更新：GET `/v1/update`保留当前version，另含target_version和notice；PUT `/v1/update/configuration`开启立即检查。新增POST `/v1/update/check`严格空对象、POST `/v1/update/install`严格仅version且须精确匹配已检测候选。自动检查不能到下载/安装，显式安装仍有业务忙/签名门槛，忙时拒绝后由用户重试。main组合层复用Updates，原loopback/DPAPI/实例隔离及有界请求不变；测试实例三操作均拒绝。契约、调用脚本、路由拒绝和完整EXE隔离结果见[更新指导](package-delta.md#用户确认更新2026-10-21)与Update_Consent记录。

2026-10-18历史：GET更新状态/PUT偏好初次接入；音频devices增加真实headphones/default标记，显式endpoint选择按audio-settings.json持久保存；自动环境与生命周期见[自动体验指导](automatic-experience.md)。更新操作当前以2026-10-21指导为准。

2026-10-17第一阶段#449通过：GET /v1/peripherals的请求行新增只读audio_dropped_packets累计计数，由媒体桥队列拥有并经原Hub快照返回。该值表示淘汰的过时待播PCM包，不证明实际播放或音质；无新操作/权限/媒体读取接口，客户端脚本仍按原GET调用，正式EXE隔离实例的认证读取/loopback启停与合作退出已验证。最终第一阶段#459、实体单项#460已通过，原GET读取累计计数及真实CABLE信号分开验证；准确范围见外设指导及docs/verification/Media_Output_Recovery_2026-10-17.md。

2026-10-13 #266使用原fe66c42f普通API完成Huawei后台两轮真实Wi-Fi/热点恢复与消息子范围；手机新版0f0e2289，原DPAPI/信任权限及通道保持。端口占用处理必须先核对所属并具备结束无关程序的明确授权。准确证据与历史失败见[后台复测](../../../../docs/verification/Background_Network_Retest_2026-10-13.md)，当前范围只维护RD-045/046，不扩大本轮到长时/视觉或其他硬件。

用户2026-10-12要求API替代Computer Use。源码：`windows/src-tauri/src/local_api.rs`及安全/socket测试、`desktop_control.rs`共享连接适配、`protected_storage.rs`当前用户DPAPI；`main.rs`仅组合共享Sessions和监听生命周期。契约[desktop-api-v1](../../../../protocol/desktop-api-v1.json)，调用脚本`scripts/desktop-api.py`；设计/边界见[计划](../../../../docs/plans/Desktop_Local_API.md)。第一阶段#249/#250及限定解耦复核通过，准确命令、摘要、失败与清理见[验证记录](../../../../docs/verification/Desktop_Local_API_2026-10-12.md)。#252候选a91ba63已快进main，#253普通fe66c42f EXE已部署，原身份/可信公钥/权限保持、前台两网消息/各1条通过；后台热点110秒未恢复，整票failed。电脑原通道已恢复；后续网络/OEM异常仍按RD-045/046复测，不能称无感通过。

- 仅127.0.0.1动态端口，每进程随机令牌，DPAPI加密发布`local-api.json`；隔离实例放各自state，普通实例放app_local_data_dir。无Origin/CORS/重定向/代理，精确Host+Bearer认证。不要打印令牌或复制生产身份；脚本不自动重试修改请求。
- 只读状态、聊天状态、Wi-Fi/蓝牙开关、停止连接和既有可信设备消息发送；不提供授信、撤销、权限修改或采集发起。UI/API共用desktop_control→SessionService/Chat，设备身份和偏好不由HTTP层修改；返回设备状态删除public_key。手机协议未改变。
- 有界头/body/并发/时间，重复HTTP/JSON字段与传输歧义拒绝。监听退出取消/等待子请求，自己的清单按PID/端口核对后删除；重启令牌轮换。API启动失败不阻断原连接服务。DPAPI提取保持原identity.dpapi格式，不能顺带重建身份。
- 更新顺序：契约→解析和拒绝测试→共享后端操作→main组合→脚本与socket/生命周期回归→FIFO第一阶段API36联通→真机独立部署/原信任与RD-045切网验收。安全/权限范围扩展须明确授权，不以本地API存在绕过安全验证。
- 标准回归为Python客户端2项、npm test、cargo test和Android core/APK/lint。平台联测用`DesktopApiDeviceTest.kt`专用Room/Keystore，`android_desktop_api_host`通过既有`LINKOS_BRIDGE_OUTPUT`隔离宿主输出；真实HTTP脚本读取认证状态并发`api-reply`，手机/电脑都核对回执及单记录。发行EXE必须另以`--test-instance <独立id>`验证main组合、通道操作、重启轮换与runtime合作退出；不得只测HTTP替身。

## 2026-10-13 共享耳机 API

用户要求缺少必要 API 时补建并写入 md，长期规则见根 `AGENTS.md`“电脑 API 维护规则”。新增 `GET /v1/audio/status`、`GET /v1/audio/devices`、`PUT /v1/audio/configuration`（playback/capture 两字段）、`PUT /v1/audio/volume`（value 0–100）、`POST /v1/audio/stop`（当前 id）。准确契约集中在 `protocol/desktop-api-v1.json`；不提供音频 start 或原始 PCM 读取接口。

退出立即关闭监听、取消未完成输入，已派发操作按原30秒上限排空后回收任务及清单；有界枚举须先 kill/wait/join，不能 abort 请求 future 后让阻塞 worker 游离。对应回归 `shutdown_drains_dispatched_blocking_operation_and_cancels_pending_input`；原文“取消/等待子请求”按本条解释。

UI 与 HTTP 的五个音频操作均经过 `desktop_control` 调用原 `SessionService.audio` Hub，没有第二份配置/音量/会话状态。复制 Hub 后释放 Sessions 锁，阻塞工作由 spawn_blocking 执行；状态和设备选择仍由 Hub 持有，配置在运行进程内有效，活跃会话禁止换设备，旧 id 停止是 no-op。音频设备枚举由 `audio_bridge` 管理，3秒/64KiB/128设备限制，超时/超限/失败先 kill/wait 再 join；不切系统默认、不打开麦克风。HTTP 层仅认证、严格校验和派发。

更新时检查 local_api 路由及拒绝测试、desktop_control/Tauri 共享调用、audio_bridge 枚举边界、客户端 CLI 和真实 socket 状态/实例/停止回归；FIFO 第一阶段另验证实际 API36 联通与发行 EXE 组合，真机声音/硬件仍按 RD-047。初始设备标识可为空以清除选择；选择已下线设备不立即启动资源，现有音频开始流程才核对其在线状态。证据待本轮验证完成记录。

## 集中验收电脑操作API（2026-10-16，第一阶段#395通过，真机待继续）

desktop_operations.rs只解析既有文件/外设/投屏/剪贴板命令并调用现有Hub；HTTP仍经local_api原loopback/DPAPI/严格body与超时，不增加第二状态。GET files/peripherals/screen/clipboard仅快照，外设preview清空、screen不取帧；POST文件send/action/reveal、外设request/copy-photo、screen stop及PUT clipboard configuration复用既有授权；Android系统确认与只读目录边界不变，外设发起语义按下文2026-10-19追加授权。reveal只按device/id从已完成收件记录解析，禁止请求路径；send复用Hub.send_path，test-instance来源仅自身fixtures且拒绝reparse。Tauri路径发送/定位/停止投屏复用同入口。契约desktop-api-v1与客户端选择同步。验证需路由未知/重复/长度/操作拒绝、实际socket认证、断连/错误ID/实例边界、API36双向文件与照片链路以及releaseEXE快照；真机结果按唯一RD清单，不能以接口可用代替硬件通过。

2026-10-18摄像头翻转：原POST /v1/peripherals/request新增本机op=camera_flip，要求同会话streaming camera的entry、offset=0、audio=null。复用Hub，转换为协议camera+entry控制，原流不重新授权/重建Windows bridge；通过新控制ID查询completed/failed。严格参数、loopback/DPAPI及实例隔离保持。源码、回归和兼容集中phone-peripherals.md电脑端翻转节，证据Camera_Flip_2026-10-18，实体后续集中验收。

2026-10-19 单端操作授权覆盖既有peripheral/request语义：photo自动完成一次高质量JPEG采集；camera/microphone保留Android系统权限、不再多一次LinkOS确认。接口、认证、只读目录与原会话校验不变。麦克风未指定audio可沿用本会话成功接收端；多虚拟端由操作端选择，不选扬声器。维护入口见phone-peripherals.md与Single_End_Controls.md。

### A5 收件缩略图（2026-10-22）
POST `/v1/files/thumbnail`严格`{device,id}`，由同一Hub解析完成收件，拒绝任意路径/额外字段；返回`{mime,data,width,height}`有界JPEG副本，继承loopback/DPAPI/实例隔离。不在GET文件快照放入像素，按需请求。脚本desktop-api.py同步允许路径；边界/限制及命令见desktop-workspace.md的A5节。

收件历史扩展：GET /v1/files附history标识与持久收件，open/reveal/thumbnail允许空device但仅精确匹配本地补录条目，不接受路径或发起网络操作；其余动作仍要求可信设备ID。实现/限制见desktop-workspace.md收件历史节。

组网耳机使用独立的 `GET/PUT /v1/audio/group` 及对应的 Tauri 命令。界面、CLI 和本机认证 API 共用 `group_audio_commands`。set_mode 只改变本机参与意愿（off/source/sink）；source_volume 只影响当前向本机汇聚的指定设备，headphone_volume 调用当前真实耳机的 IAudioEndpointVolume。接口不传原始 PCM，进程新启动默认关闭。

GET /v1/status 的 devices[].network_transport 优先显示已认证的一跳通道，其次显示多跳共享端点的「中继」；与当前私聊业务通道的 connected、transport 独立。界面可据此显示「已连接 · 中继」，私聊、发送文件等命令仍检查自身业务会话。
