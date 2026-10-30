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

## 正式发布
#1305固定导出归档54072498字节、SHA256 9417a607d67808fe119e175ec16f6cf8879279d34df26ed1ebc09e634f9079f0。#1309原publish-linkos.py及匹配publish-linkos-notes.py各执行一次，均published；服务器0.2.31/code34已生效。
本机五JSON实际读取一致。首次核验临时脚本使用错误delta路径导致404，改为原版本化路径后元数据一致；本机完整和分段载荷读取均遇超时，不将其算作公网四完整SHA通过。服务器使用curl --resolve到正式TLS/HTTP路由读取全部四载荷，SHA与上表候选一致；公告页625339e5f758c911765d732518e92314fce30c4871531247d07bd769b7f66825，双平台正文与同源notes一致，移除新article后旧页SHA仍b144f0c2ee029bca816b74b79936be3f58c4aa94cff64eccc4b126e9a403faa5；首页/工具链接正确。服务器普通公网地址交叉读取未完成，已停止自有核验进程。
同aurora-release锁清理26文件134773887逻辑字节的本任务上传目录/归档/脚本和精确备份，正式载荷/清单/公告摘要前后保持；独立清理脚本随后删除。用户日常安装未操作。
main存在floating-header任务未提交workbook，按规则保留其改动；已发布源码与记录保存在codex/release-031，待主线干净后单独取号合入，未擅自提交其他任务登记。

本地清理：10285文件2745456984逻辑字节任务包/基线/差分/EXE/APK/原始资料及构建缓存和隔离profile已删除，两自建依赖junction已解除，共享目标保持。原始资料不再可用；源码因待main合入仍保留，正式服务器载荷保持。
