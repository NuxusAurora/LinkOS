# 最新本地双端构建 · 2026-10-23

用户要求构建最新构建；固定main `5cff17af5012783b2c9f69a576a933496fa0c7ac`，复用本聊天独立worktree。无功能/协议/版本变更，沿用0.2.17/code20，包含直接Wi-Fi/蓝牙切换。本地重建不是官网现有0.2.17载荷，不上传或覆盖同版本正式包。

#984构建与包检查通过：Android assembleDebug、原native组件、TS/Vite、原build-release.ps1的完整更新签名NSIS；Windows实际release/custom-protocol优化构建成功（6m35s），既有unused/deprecation警告不自动修复。APK包名dev.linkos.app/minSDK31/版本20与0.2.17、原证书SHA `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`通过，正式参考APK完整SHA bbcabed4c18b64918548b8c7f31a679caaded90ad6899dca630c7d4158030057核对一致。

使用原tauri.conf.json固定公钥做Ed25519+BLAKE2b数据签名及trusted comment签名校验，受签版本0.2.17，翻转载荷字节拒绝。NSIS实际解包EXE FileVersion/ProductVersion为0.2.17、嵌入新APK逐字节一致，手机包manifest SHA存在于EXE，helper/DLL资源一致。包内EXE SHA `12e83df8a4fe2b13de86861895cb03a22048090cabdfd21794e207b31c7be494`。首次直接比较包内EXE与独立EXE不相等，查明仅偏移66794746连续3字节的NSS/UNK打包标记；按精确差异检查通过，未改源码或把独立UNK版冒充NSIS版。

交付根：`D:/tool/LinkOS/.builds/latest-local-5cff17a/delivery`。用户本次要求的最终安装包/APK、更新签名、build.json和BUILD.txt保留供使用，其余临时产物清理。

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS-0.2.17-local-5cff17a-setup.exe | 18581857 | `7c9c5fa146032cf3a9c9ed07012114f351211e4a523f07e45ff6108e0276f405` |
| LinkOS-0.2.17-local-5cff17a-setup.exe.sig | 436 | `bd28d9f30a054dfdcad7bd79ffddc90d2b3e5304d313153d6dc49a3c552c46ce` |
| LinkOS-0.2.17-local-5cff17a.apk | 39279255 | `f4f55956361a8a73dd328cd3294bb4ad16bd938f3f8aca36b2016836cd7371c6` |

无日常安装、应用启动、真实手机/模拟器操作、官网更新、GitHub发布或源码推送。本轮只做构建及包检查，功能第一阶段复用Connection_Switch_2026-10-23记录的未变运行输入，RD-094及原真机矩阵仍待用户集中；构建成功不算实体切换通过。

清理：本轮创建的Gradle/Kotlin后台编译进程在Android成功后精确停止，构建/签名/解包工具均结束后释放#984。核对无跟踪/重解析点及精确绝对路径后，删除原生/Gradle/Rust输出、重复包/参考APK、解包、原始日志等6682文件、2,280,496,304逻辑字节，核对缓存根仅delivery；worktree app/core build、.gradle/.kotlin、Windows dist/target/gen已清，两个自有junction解除，共享.tools/node_modules保留。原始报告/参考/解包不可用。源worktree因已知主checkout保护保留，不绕过保护重删；workbook本任务条目移除，其他记录保持。
