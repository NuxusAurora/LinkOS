# 拍照预览整机卡顿优化（2026-10-16）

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
