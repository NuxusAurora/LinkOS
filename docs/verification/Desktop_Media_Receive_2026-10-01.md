# Windows 外设安装、照片复制与目录定位（2026-10-01）

基线 main `75b74ec0c69b9ea309e8d6b788cb879269edea89`；独立分支 `codex/desktop-media-receive`，工作区 `C:/Users/jacky/.codex/worktrees/desktop-media-receive/LinkOS`；实现 `2508017`。未更改手机源码、协议、收件位置设置或信任数据。所有票已释放，不推送。

## 修复与边界

- 默认 `document_dir().join("LinkOS/Received")` 的混合分隔符曾直接送入 Explorer 和 CF_HDROP。新增 `windows_paths.rs` 在系统边界转换为反斜线，处理本地/UNC verbatim 前缀并保留 UTF-16。文件引擎仍负责真实落盘路径，不能按最近文件或新收件设置猜测历史照片位置。
- “所在文件夹”及可执行文件定位改用 `SHParseDisplayName` / `SHOpenFolderAndSelectItems`，直接定位并选中记录对应文件；COM 与 PIDL 均 RAII 清理。图片/普通文件仍由原关联打开，不自动执行 EXE。
- 注册后的旧 `linkos-media-bridge --probe` 在 COM 清理后才析构 IMFActivate，实际产生 `0xc0000005`，导致 UI 误判缺组件。现在先 Reset 再 MFShutdown/CoUninitialize；注册 DLL 的原生源未改变。
- 安装脚本改为等待 regsvr32 子进程并读取其 ExitCode，避免使用 GUI 进程调用后的不可靠 LASTEXITCODE；保留管理员要求、本项目独立 CLSID 及卸载边界。
- 解耦复查通过：路径适配不依赖 UI/会话/传输状态；媒体桥负责 COM/Shell，剪贴板只复用路径转换；未增加共享状态、反向依赖或协议变更。

## 第一阶段与本机系统验收

最终 FIFO **#116 passed**：Windows 11 本机，Rust 38/38、显式系统剪贴板回归 1/1、前端 2/2、TypeScript/Vite/release/native 构建通过。手机源码未变，原 Android #103–105 证据仅按原范围保留，本轮没有重跑 AVD 或假冒真手机。

命令（从本工作区执行，Rust 测试 target 隔离为 `D:/tool/LinkOS/.builds/desktop-media-receive/cargo-target`）：

```powershell
rtk proxy cargo test --manifest-path windows/src-tauri/Cargo.toml
rtk proxy cargo test --manifest-path windows/src-tauri/Cargo.toml actual_system_photo_clipboard_and_file_location -- --ignored --nocapture
rtk proxy npm test # windows/ 内
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/build-media-bridge.ps1 -OutputDirectory D:/tool/LinkOS/.builds/desktop-media-receive/native
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/dev.ps1 windows-build
```

显式 ignored 回归需要独占桌面/剪贴板票，使用专属测试图片，不复制用户照片。真实 Win32 OpenClipboard/SetClipboardData/GetClipboardData 验证 CF_DIB 的 9×7 尺寸及 BGR 像素、CF_HDROP 的实际路径/双零终止/无正斜线。通过 computer-use 实际预览 Shell 选中“照片 1.png”，在专属 Pasted 文件夹 Ctrl+V 后文件存在且 SHA256 一致；画图 Ctrl+V 出现 9×7 图片选区。保存截图在本工作区 `artifacts/desktop-media-receive/explorer-selected.jpg`、`explorer-paste.jpg`、`paint-paste.jpg`；测试画图已关闭，专属 Explorer/测试夹具只作本轮证据。

实际摄像头 DLL 已安装到 `C:/Program Files/LinkOS/Camera/LinkOSCameraSource.dll`，HKLM 本项目 CLSID 的 InprocServer32 与 ThreadingModel=Both 核对；管理员直接注册返回 HRESULT=0。修复后的注册探测退出0；原生 verify 的 COM 激活、只读属性、缩放、缺帧/陈旧帧黑屏通过。摄像头和音频 helper 均返回 ready，关闭 stdin 后退出0并清理。该组件检查使用专属静态夹具，不能当作真实手机画面或声音。

VB-CABLE Pack45 从 [供应商官方入口](https://vb-audio.com/Cable/) 获取。x64 setup、win10 SYS 签名 Valid，CAT 为 Microsoft Windows Hardware 签名 Valid。安装后桥接器枚举到 CABLE Input 和 CABLE In 16ch；正式 LinkOS 显示“摄像头组件可用”，已在界面选择 CABLE Input。供应商说明安装后需重启；本轮没有重启用户电脑或修改系统默认音频设备。会议软件选择对应 CABLE Output。

早期票据保留：#111 针对 verbatim 路径失败回归；#112 未执行即关闭以补充 OS 回归；#113 Rust/CF_DIB/CF_HDROP通过，但文件未选中且旧 probe 崩溃，failed；#114 缺 Shell Common feature 编译失败；#115 临时 manifest 编辑漏掉原 dev-dependencies 导致 TLS12 测试编译失败，已恢复。均先结束进程释放后修改，最终 #116 覆盖修复后的候选。不把早期票当作通过。

## 交付与剩余范围

固定 EXE 已实际覆盖并启动：`D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`，核对 PID21184 的真实路径及窗口。EXE SHA256 `0442fcba965d1addd0927cc8338b804f317772b2fa9409848e5e64a802f5d200`；桥接器 `4bc99cc656853f4e90bb0939b375b17b7c1fb786ec9429a77b61743def1adbf5`；DLL `99ae45f9c2da8865fc9aea98e2d41015e8fd2139ec58c1d92b085e28e839e972`。源码/产物逐文件摘要在 `artifacts/desktop-media-receive/hashes.json`，组件正式界面截图为 `components-ready.jpg`。

目前真实手机离线，已请求用户恢复同 Wi-Fi 连接。RD-036 的手机真实音视频/会议采集/延迟/背景异常、RD-037 的实体手机照片/方向/背景/取消、RD-038 的实际手机完整目录/另存流程仍待用户集中真机测试。RD-037 本机系统图片和文件粘贴、正确目录定位已通过；这只是子范围通过，不关闭整项。

正式用户 EXE 保留运行，按项目 main 运行占用规则本轮保留已验证分支及提交，不强行合入 main；后续普通程序退出、main干净可用时，单独领 main 合入票后快进固定候选。源码合入不需要再次覆盖当前同源 EXE。
