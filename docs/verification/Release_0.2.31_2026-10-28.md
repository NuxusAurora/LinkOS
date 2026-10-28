# LinkOS 0.2.31/code34（2026-10-28）

基线e7cc767，独立codex/release-031；实现fc2a3626b8c96ad8d093da72f3b401973fbe2f97。原八版本字段和唯一公告源递增，包含已合入的手动选路保留备用通道修复。

第一阶段#1304通过：core198、双APK/lint、Node38、Python发布13/公告3/差分5；原build-release生成原签名NSIS和APK/code34，精确0.2.30基线SHA按正式记录核对。Windows原生媒体组件从已核对正式0.2.30安装包复用。双端差分实际逐字节重建，Rust签名验证及篡改拒绝通过。官方LinkOS_API36/Android16 x86_64/emulator-5580实际APK差分/原签名集/版本、公告及设置和软总线共5项通过；NSIS实际提取EXE隔离实例30392 API为0.2.31且更新禁用，stop-request后退出，自有模拟器32352退出。功能证据沿用#1300/#1301，解耦复查限版本/打包/发布组合通过；实际安装、RF/OEM及RD-112仍待集中，不代装日常、不推送Git。

|载荷|字节|SHA256|
|---|---:|---|
|LinkOS_0.2.31_x64-setup.exe|19395519|03ce5f275b1e737e90e2d245d2ba2044b01bae22270614407e9ae284bfd3d37c|
|LinkOS.apk|41228924|43d87207a74e38e4beb3272f735bed83d09ba4db0bde8c227c4c427e3c9256e5|
|windows-from-0.2.30.ldp|19352129|13eb64de79cc7eeb72c9df6be1940ab0dea8702f83a9f99c2ae40ef1d1722078|
|android-from-0.2.30.ldp|592191|860bfb5ef4f4e6f0850b0041dd7c2a6301bd39022e3fc0262c9bb2d1be13204d|

正式发布与清理结果待下方续记；此记录不代表已经发布。公告源docs/releases/0.2.31.md，下载包和双平台公告须同步核验。
