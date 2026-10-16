# 拍照预览整机卡顿优化（2026-10-16）

## #423实体直接取景和照片子项通过，新增全屏需求

USB恢复后Huawei user0同签覆盖phone-package-417，APK SHA256 `cb6992e6eb3c2bd2f8680258b322ea43af43306c489a8da42e700e2a48991fa2`；安装前后firstInstallTime/inode与停止状态信任DB/WAL/SHM/shared_prefs保持，启动成功。覆盖脚本内部installed检查在启动前通过；手动重复installed检查放在启动之后因数据库正常变动断言失败，不作为数据迁移失败，不能在启动后继续要求DB字节一致。电脑保留delivery-417/PID29788，原绑定实际Wi-Fi请求/照片送达证明可用。

用户要求代理操作应用内按钮，本轮ADB按真实LinkOS前台节点打开取景与快门；普通应用内确认不再反复要求用户代点，系统特殊权限仍由用户处理。直接取景PID27773，top-H相机3.5/1/1.5/1.5/1%单核；reset后的gfx约8.45秒250帧、4帧超时(1.60%)，无slow bitmap upload。该窗口约29.6次界面绘制/秒，不当传感器帧率测量。首轮用户没看到，随后自动再次打开并保持，用户实际观察后明确“画面已经流畅”，才登记连续性通过。

随即ADB拍一张真实照片：电脑实际JPEG完整解码、CF_DIB/CF_HDROP及实际收件路径匹配，手机LinkOS owner MediaStore IDs前后不变、cache临时JPEG为空，dumpsys无CaptureService。照片原文件/摘要及格式证据见retest-421/photo-result-423.json、peripherals-photo-423-private.json；私有内容不提交。此轮快门由ADB执行，回执旧模板userConfirmedShutter已改为shutterByAdbInLinkOS，用户仅确认流畅度；未冒称真实外部软件粘贴验收。

#423仅性能/照片子范围passed释放。用户另要求“手机画面太小，做成相机那样大小，全屏”，进入新UI设计；RD-051网络camera/后台/麦克风并用与原其他集中矩阵仍未通过。全屏改动后需重新验证取景/方向/快门/停止，不把本次旧小尺寸UI结果自动算新UI通过。

## 当前部署与恢复条件（#420/#421）

#420已将固定候选72fcb4c7d1a0aed73f0c6cb320cf63ad0ab1da80快进main，实际main328输入与#418一致、工作区干净。#421更新前原Huawei serial 3EV0225618004634已不在ADB列表，`adb devices -l`为空；phone preflight未通过，后续签名校验因缺preflight备份即失败，无安装/卸载/清数据动作。手机仍上一轮phone-package-407（2d8305…），**尚未更新直接取景版**，不得将此刻体感当94a6d87验收。

电脑delivery-417已保留身份DPAPI、可信keys/permissions和配置更新，日常PID29788；实际普通窗口已查看页面正常，原手机显示离线。当前是兼容协议下的临时版本不齐，需USB恢复后先完成手机同签覆盖，再用新真机票复测。电脑与旧手机原协议保持兼容，但本时点无连接不声称真实认证/消息通过。#421 interrupted释放，无测试host/AVD/reverse，不重启ADB/修驱动；已询问用户重新USB连接并解锁原手机。回执retest-421，现有辅助脚本可完成preflight→phone（须前一步成功才执行），不需要重复覆盖已核对电脑。新票取得资格后再操作设备。

## 直接取景候选94a6d87（第一阶段#418通过，实体待复测）

#414第二轮实体PID13611，camera单核20.6/18.5/19/17.5/21%，独立gfx77帧2超时、无慢位图上传，精确停止后无CaptureService。用户先说“改善明显，但仍有卡顿”，随后明确“取景画面不连贯，按钮和滑动正常”。因此整机交互已改善，剩余失败是取景连续性；不能继续把它描述为按钮/整机阻塞，亦不能用低CPU关闭此项。

第三轮实现94a6d87，基线mainf9b744a，计划[直接取景](../plans/Camera_Native_Preview.md)。Camera2直接输出服务所有的SurfaceTexture，TextureView只借用显示lease，设备支持时请求30fps；photo-only repeating不加YUV target，故不再逐帧JPEG往返/Bitmap发布。网络camera仍用原15fps节流/LPAV/JPEG方向与预算；原照片JPEG分辨率/质量/手机快门/图库策略不变。没有可见取景consumer时从repeating移除本地target，photo-only暂停重复帧但保留确认的会话，camera网络仍可请求YUV。显示lease与服务owner均释放后才释放texture；TextureView不释放服务的consumer。直接三输出不支持时回退原bitmap路径，不声称该设备直接路径成功。

第一阶段历史：#415编译通过，复查发现隐藏本地consumer可能阻塞网络，主动中断补可见性；#416输出lease/方向/YUV7、扩展实际Camera2/TLS通过，截图发现重复sensor rotation失败；按TextureView已处理sensor方向修正，仅补设备旋转与Fit，并监听180度Display变化。#417方向截图已正常、照片宿主通过，后续仪器目录导航performAction false导致设备整轮失败。#418只改仪器helper清缓存/有界重新观察，不改手机业务APK，目录导航及完整设备测试通过；该失败属于仪器观察/点击问题，平台内部具体原因未进一步证明，不泛称业务bug。

#418最终source-418.json共328输入稳定；核心98同源#415、两APK/lint同源#417，设备输出lease可见性/四方向/YUV7通过。官方API36 B emulator-5582 headless/read-only实际Camera2/TLS设备1/宿主1通过：photo-only无CPU bitmap且实际TextureView更新至少3帧，采集中旋转90/0后仍更新、HOME移除本地target且保留texture、返回前台继续更新、真实快门/JPEG送达/图库无新增/临时清理和原目录/生命周期回归。camera-preview-418.png已查看：方向、Fit和原首屏快门布局正常；非实体30fps证据，不包含真实camera网络流/麦克风并用/OEM矩阵。

当前候选完整产物是phone-package-417与delivery-417（此次已明确tauri/custom-protocol），仪器APK另存instrumentation-418.apk；artifacts-418.json记录10项文件大小与SHA。Windows业务/前端未改，复用已核实同源dist，仅重新嵌入新APK；实际独立camera-ui-418窗口已查看聊天页正常，API通过。自有PID33956/宿主/AVD/reverse均清理后释放#418，再提交实现。保留旧版产物证据，不能根据目录数字误认为这次417仍是此前错误407包。

主代理限定复查/解耦通过：CameraPreviewOutput只依赖Android图形/Surface、无Compose/Activity/协议控制器；服务拥有采集资源、代际和失败，UI仅借consumer并报告可见性/显示失败；View事件仅投递到原相机handler，不承接业务权限；owner与lease幂等释放、有界失败回退，已确认拍照不因重配重复提交。UI继续采用已读HIG的Fit/安全边距/原主操作与avoid-ai-design inside-design-system最小修改。设备帧更新/几何/资源测试不代替实体连续性与全字号/读屏评分。

## 当前状态与桌面打包纠正

当前main74403de（实现c3317d5）；#409合入后实际main326输入与#407一致。#410手机同签覆盖成功，原安装时间/inode、停止状态DB/WAL/SHM与shared_prefs保持，新APK SHA256 `2d830532cc13141601ad9ad7dd3b3de156a761e11f9d8b9cc3f81e87676b2bd9`。但用户截图发现电脑窗口ERR_CONNECTION_REFUSED：直接Cargo release未启用`tauri/custom-protocol`，Tauri仍加载开发地址127.0.0.1:1420。此前#401/#407桌面仅API冒烟，不能证明窗口可用，相关“完整组合可用”推断作废；#410失败，相机第二轮实体复验未执行。不是手机Wi-Fi或绑定丢失，未改防火墙/代理。

#411同源码/同phone-package-407显式`cargo build --offline --release --features tauri/custom-protocol`重新构建，稳定桌面产物delivery-411替代delivery-407（错误旧包保留作证据，禁止再次部署）。Computer Use检查独立camera-ui-411真实前台聊天页正常，API通过；尝试连接页导航被用户输入保护拒绝，未执行，原#411票备注中“连接页/导航通过”纠正为未测试。首次遮挡窗口截图不是LinkOS界面，未采信；激活后的目标窗口才用于视觉判断。测试PID26748结束。

#412恢复普通固定EXE三件套，当前日常PID29104，身份DPAPI/可信设备keys及permissions/配置核对保持；已实际查看普通前台聊天页，正常显示“已连接·Wi-Fi”和原手机，页面恢复。日常程序有意保留，无测试宿主/AVD/reverse/手机采集残留。回执在retest-410与retest-412（后者辅助脚本复用的JSON ticket字段误留410，以队列412、PID29104和目录为准）。RD-051仍失败待第二轮实体CPU/用户体感/真实快门复测，原集中矩阵继续。仅本地，不推送。

## 问题、边界与实现

集中真机#398用户先反馈“手机拍照的时候卡卡的”，追问明确“整个手机界面都卡”。照片/剪贴板/图库与其他已通过子范围见[部署记录](Main_Dual_Deploy_2026-10-16.md)，不能据照片送达关闭性能问题。

#400在原APK/Huawei PLA-AL10 API31、用户明确打开photo-only取景且不按快门时，以准确PID23563采样top-H四次。LinkOS-camera约103/99/99/100%单核，主线程约4–10%、RenderThread约2–7%；采样后API按准确request id停止，无CaptureService残留、不保存画面。cpuinfo为不同累计窗口，不与top混作同区间统计。证据根 `D:/tool/LinkOS/.builds/main-dual-deploy-20261016` 的camera-threads/cpu/memory/gfx相关400文件；gfxinfo累计数据不当本次独立测量。

独立worktree `C:/Users/jacky/.codex/worktrees/camera-preview-performance/LinkOS`，分支codex/camera-preview-performance，基线main51d28d5，实现6b97e5e。只改相机适配：YuvPlanes按行bulk get并处理row/pixel stride、position/limit，NV21 V/U次序保持；photo-only不执行网络预览第二次JPEG编码；旋转后回收不再使用的decoded，仍显示的位图不回收；失效代际不再发布位图/帧。拍照分辨率/质量/原始JPEG、预览尺寸/15fps目标、手机确认、协议预算、超时/取消不变。未改UI或权限。

## 第一阶段#401

持久证据根 `D:/tool/LinkOS/.builds/camera-preview-performance-20261016`：source-401.json记录324项输入，artifacts.json记录完整delivery三文件/同签名phone-package APK/仪器APK；输出使用本任务独占main-dual Cargo target及本worktree Android目录，未覆盖日常安装或其他任务。

- core98、两APK及lint0错误通过（android-401.log）。YuvPlanesDeviceTest在官方API36 B emulator-5582 headless/read-only通过3项，覆盖12组尺寸/平面排列/填充/非零position和只读DirectBuffer、最后一行无padding、截断/非法尺寸/stride拒绝，输出与逐像素参考完全一致、位置不变。
- 该模拟器复制微基准12帧：reference137767921ns，bulk10453940ns，约13.18倍。仅复制步骤的合成环境对比，不代表整机提速或真实手机CPU降幅。
- 实际Camera2/TLS PeripheralBridgeDeviceTest设备1/宿主1通过：原手机确认、真实预览/快门/JPEG送达、图库无新增、私有临时JPEG清理、50长名分页及外设页/旋转/SAF取消/返回/HOME生命周期回归。截图camera-preview-401.png已查看，可见真实模拟器场景、预览和快门，不能代替Huawei的流畅度验收。
- Windows业务源码与API已验source395一致，复用确证相同的Rust测试宿主（含API新增实现）；未重新声称运行Rust全套。打包新APK验证签名与参考相同，重新构建内嵌该APK的release EXE及复用同源helper/DLL；实际隔离lane-b启动/API快照/合作退出通过。
- 仪器/宿主/隔离EXE已结束，reverse为空，AVD退出后释放#401。普通日常两端仍保持原版，尚未进行修复版本真机复测。

## 复查与第二阶段

主代理代码复查和限定解耦结论通过：YuvPlanes仅ByteBuffer与格式布局，无Activity/网络/业务状态依赖；CaptureService继续拥有线程、ImageReader/Bitmap、请求/代际与失败回收。UI仍消费原只读CapturePreview；helper不改buffer位置或触碰已发布Bitmap，网络压缩仅在原camera请求存在时执行，payload预算不变。复查范围仅本改动及CaptureService/PeripheralActivity调用链，不把单元或布局测试当全库审查。

RD-051及RD-036/041/049相机性能子范围待用户集中真机复测：合入后从当前main部署完整组合，保持绑定/配置，同条件用户打开photo-only预览，先核对实际App PID后采样同top-H四次，记录相机/主线程及用户整机体验；拍一张照片复验原质量/图库无新增/临时清理，精确停止。再验camera共享、停止/取消/旋转/后台及与麦克风并用，未测试不扩展结论；修复性能不自动关闭全部集中验收矩阵。不推送。

## 第二阶段#404与剩余耗时诊断#405

#403将7d75ddf快进main并核对324输入。#404同签完整组合覆盖Huawei和普通电脑，原绑定/身份/配置保持；实际手机PID8166。两轮photo-only相机线程top-H分别27.5/20/24.5/26%、20.6/24/30.5/25.5%单核，原99–103%明显下降，但用户明确反馈“好一点，但还是有点卡”，因此#404性能失败，不关闭RD-051。各轮均准确停止请求并复查CaptureService退出；原JPEG拍照复验尚未执行。

#405在同版本用户确认取景后进行8秒sampling=1000us方法采样，不采集或保存画面。camera-methods-405.trace及method-summary-405.json：LinkOS-camera归集约2.134秒CPU，Bitmap.createBitmap旋转约0.691秒、JPEG解码约0.479秒、JPEG编码约0.433秒，三者约占75%。单独reset的gfx窗口77帧、18帧超时，方法采样本身有扰动，不作为无干扰性能基线；不能把方法采样进出次数当实际摄像头帧率。采样停止后精确停止请求，复查无CaptureService；手机临时trace删除。原始trace含方法/线程信息，保存在ignored证据目录，不提交。

## 第二轮实现与第一阶段（进行中）

CaptureService本地快照增加rotation，发布原解码位图；photo-only不再CPU创建旋转位图，原camera网络JPEG仍在服务内按相同Matrix旋转/编码，完成后仅回收网络专用中间位图。LocalCameraPreview只读快照并在Canvas绘制阶段旋转，按原Image intrinsic像素高度/360dp上限与Fit比例约束；元数据流移除bitmap/rotation并去重，像素刷新不再使整个外设页重组。原照片JPEG、权限/用户确认、资源代际/停止/超时均保持。

#406 core98/lint、YUV与四方向几何5项、实际Camera2/TLS设备1宿主1通过；截图比较发现第一版绘制区域比原Image高，挤压首屏快门，故本票视觉失败并修正尺寸后重新排队。原截图/回执保留。Windows默认脚本因worktree缺Tauri依赖入口失败，转用已有同源前端dist及隔离Cargo构建；最终候选、打包与复验结果后续补充。未完成时不声称已通过或已部署。

#407最终326输入source-407.json稳定，Android两APK/lint通过，未改core复用#406的98项；官方API36 B方向/YUV5及实际Camera2/TLS设备1宿主1、照片/图库/临时清理/导航旋转取消通过。camera-preview-407.png已人工对照401，方向、Fit尺寸、首屏快门/取消恢复原布局。phone-package-407同签，delivery-407完整三件套，隔离lane-b实际启动/外设API快照/合作退出通过；测试宿主、EXE、AVD、reverse均清理。#406曾在隔离Cargo纯构建仍运行时提前释放票，其构建随后成功结束；未同时启动下一测试或其他构建，本次#407全部资源结束后释放。camera实时网络流未在本轮实际执行，留第二阶段，不把photo链路当camera流通过。

实现c3317d5。主代理限定解耦/代码复查通过：服务发布只读bitmap/rotation、不反向依赖Compose；控件只订阅去掉像素后的去重元数据，Canvas在draw阶段读取像素；本地已发布位图不回收，camera网络专用旋转中间位图在编码finally回收，0度返回原位图时不回收。原Camera2/取消/超时/拍照与payload预算保留。ios-hig-design落实原安全边距、内容Fit与可见主操作；avoid-ai-design采用inside-design-system，仅替换绘制，不加卡片/装饰/说明文案。视觉仅API36上述截图及流程，未作新实体流畅、全字号/读屏验收，不能给全平台HIG满分。
