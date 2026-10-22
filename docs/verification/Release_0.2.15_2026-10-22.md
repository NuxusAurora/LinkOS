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

#889将main550694a快进至固定候选`4dc9367f69319754cf39108b2fd8112987615f5d`，HEAD/干净状态及运行文件与4785aca一致后立即释放。#890原publisher在aurora-release锁下一次成功published，UTC2026-10-22 14:57:01（洛杉矶10月22日07:57:01），两latest/两delta JSON、四公网完整下载长度/SHA与上表一致，服务器四新载荷及两个旧0.2.14完整包SHA保持。

官网入口通过index→portal/app.js→tools-view.js的0.2.15查询版本链及LinkOS卡片核对；首页HTML只是模块壳，首次直接在壳内断言卡片失败，按实际公开模块复核通过，没有重新发布。下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.15/LinkOS-0.2.15-setup.exe) · [Android](https://nuxusaurora.cn/updates/linkos/android/18/LinkOS.apk)。没有重试部署/覆盖旧载荷，没有日常手动安装、GitHub附件或私有源码推送；真实安装/确认/数据保持仍RD-059/060/066，真实通知/跨屏/其他DPI仍RD-065待集中。

## 清理

同一aurora-release锁下核对本轮receipt、目录归属、精确源SHA且无符号链接后，删除上传`/home/ubuntu/linkos-release-015-20261022`和唯一备份`/var/backups/nuxus-homepage/linkos-0.2.15-20261022145701`，共21文件76,204,938逻辑字节；正式新旧载荷保持。SSH/核验结束后释放#890。

本地编译/验证/隔离EXE结束，源码保存后，核对精确绝对路径、无跟踪内容/重解析点和活动依赖，删除独占任务根、worktree Android app/core build与.gradle/.kotlin、Windows dist/gen/target、两处Python缓存、ignored SDK配置及隔离profile release015，共7091文件2,780,616,870逻辑字节，均确认不存在。两依赖junction已解除，共享Node/.tools/Gradle缓存/A5 target保留；未删除其他任务旧缓存。逻辑字节不等于物理净释放。原始包/截图/日志/回执和摘要清单已删除，复跑需依源码与正式不可变载荷重建；自有workbook活动登记已移除，其他记录保持。

#891固定bfe4aa57发布及清理记录已快进main，运行内容保持。管理release-015 worktree已归档，archived_worktree附件、磁盘目录不存在和Git登记移除均核对；源码/分支/恢复快照保留，未验证恢复。#892仅本记录和HANDOFF静态收尾，不增加测试、部署、安装或源码推送。
