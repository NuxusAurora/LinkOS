# 拍照预览整机卡顿优化（2026-10-16）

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
