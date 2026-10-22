# LinkOS 0.2.15 / code18

用户授权小球外观设置完成后推送现有服务器。基线main `550694a8b540cb5b6b522d1f4890a2a5286a725f`，独立`codex/release-015`，发布实现`4785aca9ddcca932231a593de2535336c27981de`。沿用八处版本入口、原证书/更新公钥/构建和发布器，包含25672a4小球尺寸、面板宽高、字号/间距持久设置、大字预览适配及共享通知列表移除关闭按钮。该六份运行源码与#883一致，功能矩阵复用该票；本轮无业务重构/新权限/协议变化，限定解耦通过。

## 必要验证

第一阶段#887通过，复用#886同源Android assembleDebug/Windows签名完整NSIS和native构建。Android lint强制分析后0错误、43警告、6提示；minSdk31/包名dev.linkos.app/原证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`保持。#886因本任务ignored local.properties的SDK冒号转义错误而failed；关闭后修正本地配置，首次lint复用了旧报告，显式对lintAnalyzeDebug/AndroidTest/UnitTest及lintReportDebug使用`--rerun`后通过；业务源码/APK没有改变。

TS/Vite四入口、原生COM激活/Start/RequestSample/Stop/JPEG缩放/缺失陈旧黑帧、publisher12/差分5通过。生产desktop_update.rs以pinned原公钥验证更新签名/受签版本0.2.15及篡改拒绝；update_delta.rs最终Windows实际差分重建和错误基线/截断向量共3项通过，Python双端逐字节重建一致。基线取回正式0.2.14并核历史SHA（Windows6220ed42、Android4f9e1ffe），没有覆盖旧载荷。

真实NSIS提取EXE/FileVersion/ProductVersion/API均0.2.15，显式隔离release015、更新禁用；本机API打开通知中心后在实际WebView调整五项，原生窗口420×620、收起144×144均通过，截图已查看。原生实际几何子范围有本票证据，真实通知/菜单、跨屏/其他DPI仍RD-065；没有启动Android AVD或安装实体客户端，不把打包视作用户安装验收。

502项windows/android/protocol/scripts受控输入按CRLF归一、路径排序紧凑JSON的SHA256为`eb54e9e8a929603e87c6735b95ebf17473aa2be3620b650df9e708961da4d644`，结束逐项一致，五载荷亦一致。Cargo缓存由A5 target只读复制至本任务独占target，后续不写共享target；共享Node/.tools使用junction，Vite优化/Gradle下载缓存在FIFO下复用。任务根`D:/tool/LinkOS/.builds/release-015-20261022`。

构建入口：原`build-media-bridge.ps1`、Android `gradlew.bat --offline --no-daemon :app:assembleDebug :app:lintDebug`、`build-release.ps1`（新APK/正式旧APK作签名参考/新native/独占target）；Rust以release+tauri/custom-protocol运行signed_两项ignored候选测试及python_vector_wrong_base_and_truncated_gzip；`package-release.py`绑定本实现/#887和四载荷导出。#888再生成/重建两patch与发布器validate通过，Windows预校验Linux发布器须使用Python `-X utf8`，不修改发布脚本。未扩大功能回归。

| 载荷 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows NSIS | 18425312 | c31ed11a5b1050f864acd82c96978c4a6c8094a7a9ecd39312d0e2c6b652b5c0 |
| Android APK | 39213571 | dd383cfcd3c56cfe77425bb1abe25043ac495b3a9e94562c015926aeda0d1dc5 |
| Windows from-0.2.14 | 18381511 | ef5e795d1f8f167bc8b6a901cc5131003f5e7e535360e8f84847cdcf3519ed43 |
| Android from-0.2.14 | 104885 | 5d79c187e2508536738170ed3db1ae6934ad93412ccaaf88e56f082d9b397987 |

NSIS内EXE SHA256 `e5a34eb978fb92cd4b32cce50355b4be82ce711903cfd26c51d835c9530f7790`，71,677,440字节。Windows patch仅比完整包少43,801字节，Android patch104,885字节；不夸大Windows节省量。

## 发布与后续

当前为已验证候选，尚未执行服务器发布；将按独立main合入票后调用原publisher一次，再核公网清单、四完整下载SHA和服务器新旧载荷。真实安装/确认/数据保持与手机系统安装仍RD-059/060/066，通知观感仍RD-065待用户集中。无日常手动安装、无GitHub附件或私有源码推送。发布、清理结果后续在本记录集中补充。
