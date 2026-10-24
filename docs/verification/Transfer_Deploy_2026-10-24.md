# 传输优化双端日常覆盖安装（2026-10-24）

用户明确要求电脑和手机更新到传输优化版，确认USB已连接授权；随后明确“先只完成安装”。本轮 #1058 用户单项安装通过并释放，不执行Wi-Fi重连/吞吐联测，不等同RD-097全部实体通过。日常两端保留运行，无公开发布或推送。

## 固定源码、构建与签名

独立 `codex/transfer-window` 工作区固定源码 `6f64a941b585e5af12f41b07aee3ff68c232f965`，包含功能实现d2735f8。运行源码/协议/脚本构建期间无变化，复用原#1050/#1052功能证据；本轮没有产品源码修改或新的依赖边界，沿用该范围解耦结论。两端仍0.2.20/code23，同版本本地覆盖，正式服务器0.2.20载荷保持原样。

缓存独占 `D:/tool/LinkOS/.builds/transfer-deploy-20261024`，已限制为当前用户/SYSTEM ACL。复用主仓库Cargo/Rustup/JDK21/Gradle依赖，worktree的windows/node_modules只以junction指向主仓库既有依赖，清理时仅解除junction。

- Android `gradlew.bat :app:assembleDebug --offline --no-daemon --max-workers=2 --console=plain` 成功；APK SHA与#1050已验收产物精确一致。
- 原 `scripts/build-release.ps1 -ApkPath <本轮APK> -ReferenceApkPath <USB提取原安装APK> -NativeDirectory <原正式安装组件副本> -OutputDirectory <本轮新candidate>`，隔离CARGO_TARGET_DIR、离线正常优化release/custom-protocol、原签名NSIS通过；没有opt0测试构建替代正式程序。原生helper/DLL相对原正式0.2.20源码未变，经正常桌面上下文复制并核对SHA后复用。
- 原公钥验证NSIS Minisign预哈希签名、全局签名及受签0.2.20版本成功，篡改拒绝。Python cryptography按当前minisign-verify 0.3.0源码的Ed25519/BLAKE2b规则核对，未改公钥或签名验证。
- NSIS提取的主EXE与未打包delivery主EXE恰好仅三字节Tauri `__TAURI_BUNDLE_TYPE_VAR_UNK`→`NSS` 标记不同，其余逐字节一致；首次将两者要求全字节相同的辅助断言因此失败，定位正常bundler标记差异后按实际包内NSS程序核对，不重建或修改程序。两原生组件包内/交付/旧安装字节一致。

| 实际载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| 本地NSIS安装器 | 18,648,317 | `e55a7fe3c7b980c072811cde1475d1bedf1bbdd52d56a6a2add10381294c8599` |
| NSIS包内/实际运行EXE | 72,777,216 | `e91cd73082dfbe9bf7e0e42706920fa30a7ccbd1ac72f78066ed1941426e1057` |
| 新APK/手机实装APK | 39,384,519 | `08451a46b6aa760baf390faf12fb0077b2588dccc30567b54d9723048e17bb71` |

## 手机真实覆盖安装

明确USB `3EV0225618004634`，HUAWEI PLA-AL10，user0，原0.2.20/code23。从真实pm path取回原APK；新旧完整包均由原package-phone-update校验原签名，证书SHA `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`。

仅force-stop本应用，私有shared_prefs/databases作当前用户私有临时备份并逐文件SHA，执行一次 `adb -s 3EV0225618004634 install --user 0 -r <本轮APK>`：Success。安装前后原firstInstallTime `2026-09-28 19:15:11`、ceDataInode `515924` 保持，10个数据库/偏好文件启动前SHA全相同；重新pull实际base.apk与新APK整包SHA一致。随后 `am start -W -n dev.linkos.app/.MainActivity` Status: ok。未卸载/清数据/降级/重绑/重启ADB，未自动重试安装。

## 电脑正常桌面安装与保全

遵循desktop-runtime指导，通过 `scripts/standalone-process.py --wait` 进入同用户正常桌面上下文，排除Codex/MSIX AppData影子；未按旧逻辑路径误判已安装版本。先用本机API核对无活跃文件/媒体/投屏/更新，原程序和8个持久文件作有界私有临时备份，收件逐项SHA登记。

原PID45132，物理 `C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`，原EXE SHA `ea9899ed42e4c8676466a753285499fbf025fc526994333d6c386b634c1a1b6f`。正常桌面一次运行本轮NSIS `/S`，exit0；新普通PID12636，实际程序路径相同、API0.2.20及物理EXE SHA与新包内NSS程序一致。原server_id c530…、1条绑定/公钥/权限、7个其他持久文件SHA保持；trusted_devices.json仅按原语义剔除last_seen后逐项相同，未笼统声称运行文件原字节永远不变。

原87个收件、236517318字节的相对路径/大小/SHA全部保持。两原生组件原字节保持。主窗口经computer-use的实际UIA读到 `http://tauri.localhost/`、设备/原极光手机及本地页面正文，确认WebView本地内容加载；截图被其他前台窗口覆盖，未据此声称视觉验收或操作用户前台应用。

准备辅助命令首次ACL SID缺少icacls的数字SID星号前缀及Python路径假设错误，均在备份/安装前失败；随后从实际sys.executable发现运行时、使用正确SID并经正常桌面调用成功，不重复安装或改系统设置。

## 本轮限制与收尾

安装后手机到电脑10.234.243.120的路由仍经移动数据；UI显示设备暂不可达。用户明确先只安装，未改Wi-Fi设置、未安排重连/测速，也不把保留信任文件当作新版本已认证重连。RD-097仍待用户集中真机测试。

安装票结束，只有用户日常双端留运行；安装/构建/维护子进程均结束，无AVD、reverse或临时测试实例。随后核对精确绝对路径、归属、无Git跟踪内容/重解析点及活动依赖，已删除6782文件、2388921557逻辑字节：整个 `D:/tool/LinkOS/.builds/transfer-deploy-20261024`（新旧包/临时备份/原始日志与回执/诊断脚本/Cargo目标），以及本worktree的 `android/.gradle`、`.kotlin`、`app/build`、`core/build`，`windows/dist`、`src-tauri/gen`、`src-tauri/target`，逐项确认不存在。原始证据和包已不可用，仅保留本文摘要及源码配方。

唯一windows/node_modules junction已按已核对的目标解除，主仓库共享node_modules及工具依赖仍存在；没有递归删除链接目标，没有移动目录冒充清理。当前用户正式安装、生产身份/收件保持；源码worktree沿原primary保护保留，不绕过管理工具删除。自身workbook活动登记已结束移除，其他任务记录保持。清理逻辑字节数不等同实测磁盘净释放。
