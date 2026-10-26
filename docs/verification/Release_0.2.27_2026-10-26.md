# LinkOS 0.2.27 / code30（2026-10-26）
状态：0.2.27/code30与内嵌模块1.1.0/code2已正式发布。#1166验证/#1167导出/#1168合入/#1169发布、完整公网和实际手机下载/打开/卸载均通过；未代装日常或推送Git。

实现提交83f9dc23e0747613d53c45dbb66f1b60f4f60edc；真机条目RD-104及原更新清单保持待集中。

## 发布范围与解耦
只改原八版本字段与唯一公告docs/releases/0.2.27.md；手机1.1.0/code2签名载荷独立android-embedded源，不捆绑主包，不安装第二App。Windows组件1.0.0及旧android/1不重发。解耦复核通过：内嵌UI/映射/会话/驱动边界与已验收实现不变，原六字段Android主更新清单保持。

## 第一阶段
- #1165：同签主APK/模块/签名3/lint0错误与原生组件构建、Python发布7/原发布13/差分5/公告3通过；Node37/38，最新公告遗漏Wi-Fi连接要求触发既有文本断言，补齐实际连接要求和对应下载链接后关闭失败票，未发布。
- #1166：只改上述唯一公告；Node38、公告3、路由5通过，主APK资产重建，优化Windows NSIS/Vite/TS及签名完成。15份主APK内公告逐字节匹配源码，无手柄payload或GamepadView类；模块SHA与#1162完全一致。
- Rust使用本轮已编译依赖与原phone_update.rs/update_delta.rs，通过轻量rustc --test包装直接执行原测试，未复制实现或伪造服务；phone_update8、原差分向量/错误基线/截断1、从desktop_update.rs抽取原签名/篡改测试1、真实NSIS精确差分1均通过。包装仅调整include_str配置绝对路径，CARGO_PKG_VERSION=0.2.27；实际包内EXE/API另核同版。首次包装预检发现host/target有多个serde库，选择本轮最后构建的target库后编译通过，不是测试失败。
- 官方只读LinkOS_API36/Android16 API36 AOSP x86_64/emulator-5580：内嵌/原桥7、更新设置1、精确APK差分与原签名/篡改拒绝1、实际新公告展开/离线1，共10项通过。read-only/no-snapshot-load/save，退出后丢弃本轮overlay，不操作真手机。
- 实际NSIS包内EXE SHA f6642e3a6b42d78d97799c99ec4c51e97f9d9e208a461a2cec3b9c711679c9ac，与delivery仅原Tauri NSS/UNK三字节标记差异。新隔离r027-embedded API实报0.2.27/更新禁用/默认缺组件；正式HTTPS组件下载验签与独立卸载通过，2份主状态文件SHA保持。首轮harness误在profile根查local-api，正确位置为state子目录；修正只读调用路径后通过，未改产品。WM_CLOSE后确认精确owned PID结束，自有AVD/Gradle/Rust/EXE均已停。
- 643项非Markdown/LF规范化映射SHA256 1945f94f496a13bbd2cb31e44e99482e84aab9a82230ee4124e3e304fc7ea440，结束逐项与开始一致；公告单独SHA256 df2ec98ae4d742f139a50951b72d7d8c1d78ee5e4d0362d33f7444e232242ee9。未变功能/真实设备限制沿用内嵌实现记录，不以发布或虚拟机当真实游戏成功。

## 固定产物
| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.27_x64-setup.exe | 19288329 | f593df6674c4b6a062e182423ca8e344432e19c4905941986cd2fd0e4471fb68 |
| LinkOS.apk | 41111593 | 00f5ec07f1a2cc0fe4478c1440f895578bc5d9d523955bd08b58073828f57ace |
| windows-from-0.2.26.ldp | 19244882 | 5785d4b05c300a3fd69565f1a82c81e9baa0c3357e0bd1161e8d8fb31e3316f0 |
| android-from-0.2.26.ldp | 180997 | ce5e5210adc84a4b7f0801028263145e9c9a6def0f3628e85d9069455c74ad07 |
| LinkOS-Gamepad.apk | 2492764 | 46bb1a1881ccba99e0294616e3f6787fe599fced71187136ebb7206bf6294670 |

差分基线是从正式服务器取回、核对既有完整SHA和原APK签名/实际0.2.26/code29的精确包。Android差分较小；Windows差分接近完整包，不宣称大幅节省流量。
唯一公告预演保留全部旧正文：原页SHA cb05e34bde5e9d20880d788ae83a984d42a326f48cf881156c79d5e4a80dffa8；新页预期SHA 180d5d803ef0e68a261b625e8132ecc0125bfc9dcabc910f8791a7265ca14594。正式发布仍须核对公网包/清单、组件实际下载与对应公告。

## 后续与限制
原签名包与新android-embedded模块需经原发布器发布，不覆盖旧版本。真实游戏/触感/Wi-Fi延迟与OEM仍RD-104，实际主程序系统安装/拒绝/中断仍RD-059/060/066；ADB原RD-103/101不受本轮验收替代。任务产物当前为发布依赖，正式核验后按偏好清理；原始资料删除后在本记录追加实际结果。

## 正式导出 #1167
原package-release.py绑定83f9dc23e0747613d53c45dbb66f1b60f4f60edc/#1166，精确0.2.26基线与四载荷SHA、双端重建和原publisher.validate通过；Android仍六字段，Windows notes来自唯一同版公告。独立组件仅android-embedded/2，严格subset校验/签名/文件集合通过，不重发旧Android或Windows组件。正式发布及公网核验尚待执行。


## 正式合入、发布与公网
#1168将main从d1fca9c固定ff-only到aa53cd205286db037c61d667000be595fb15f3ae，643项规范化输入与#1166一致，核对主线干净后立即释放合入票。
#1169通过严格SSH已信任hostkey/既有密钥上传唯一暂存目录，原publish-linkos.py、android-embedded-only publish-gamepad.py与同版公告辅助脚本各执行一次并返回published，无自动重发或覆盖旧版。Nginx语法/重载通过；只新增android-embedded/2，旧android/1和Windows1.0.0保留。
五主JSON（两latest/两delta/Windows不可变版本公告）、新模块原始manifest/Minisign签名及官网index→app→tools版本/下载入口均核对通过。四新主载荷、新内嵌模块与两旧组件共7载荷，通过1MiB有界206/Content-Range读取完成完整公网SHA，与固定表及原旧SHA一致；只重试网络读取，不重试部署。
公告页新SHA256 180d5d803ef0e68a261b625e8132ecc0125bfc9dcabc910f8791a7265ca14594，与唯一同版源预演一致；去掉新article完全恢复旧页SHA cb05e34bde5e9d20880d788ae83a984d42a326f48cf881156c79d5e4a80dffa8，旧正文逐字节保持。
官方只读API36安装正式主APK后，经正常设置→可选组件从正式HTTPS下载新模块，实际私有载荷SHA46bb1a1881ccba99e0294616e3f6787fe599fced71187136ebb7206bf6294670。打开为dev.linkos.app的EmbeddedGamepadActivity，2400×1080实际页面已预览，始终未安装dev.linkos.gamepad或第二App；返回后独立卸载，私有模块目录消失、主程序保留并可重新下载。没有开始控制真实游戏，触感/延迟/OEM仍RD-104待集中。
下载：[Windows x64](https://nuxusaurora.cn/updates/linkos/windows/0.2.27/LinkOS-0.2.27-setup.exe)、[Android 12+](https://nuxusaurora.cn/updates/linkos/android/30/LinkOS.apk)、[更新公告](https://nuxusaurora.cn/projects/linkos/updates/)。主程序更新不自动下载手柄模块，用户在两端可选组件页主动下载；手机在LinkOS内打开。

## 清理与交接
同aurora-release锁内重核9份正式新旧载荷SHA、当前0.2.27/code30/模块2与公告SHA后，删除两个本轮上传目录和唯一linkos-0.2.27-20261026133512备份：27文件、82,446,214逻辑字节，精确路径已不存在，正式新旧载荷/网站保持。
本地自有EXE/AVD/编译结束后，核对精确绝对路径、Git跟踪、重解析点和占用，删除D:/tool/LinkOS/.builds/release-embedded-gamepad-20261026、设计worktree的Android输出、Windows dist/gen/target及r027-embedded隔离profile：9,666文件、2,598,218,001逻辑字节。两个自有.tools/windows/node_modules junction仅用.NET删除入口，共享目标保持。原始包/签名副本/基线副本/截图/XML/日志/报告/临时Rust验证器均已不可用；后续从源码配方与正式不可变地址重建，不宣称这些原始路径仍可复查，逻辑字节不等于准确净磁盘释放量。
当前聊天primary checkout受管理工具保护，保留小型源码，不绕保护强制删除。#1170仅限定文档收尾，无新增产品运行/安装/发布；自有登记在最后同步后移除，其他任务条目保留。未代装日常/推送Git，真实手机游戏RD-104与原更新/ADB条目仍待集中验收。
