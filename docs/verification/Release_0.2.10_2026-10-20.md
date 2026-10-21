# 0.2.10 / Android code13 发布与电脑更新

用户明确授权发布并更新电脑端，要求不跑多余回归。源基线 `543d492`，版本提交 `9603d62eeda58471db67dd2acaa8f5bb49abad98`，包含图片/视频发送与固定身份修复；本轮仅改八处版本入口及维护记录。未执行 npm test、cargo test、core 测试、lint、AVD、真机业务回归，不将本轮发布检查称为新增功能/实体验收。

## 发布必要检查

#719 通过：Android 仅 assembleDebug、原生组件及 TypeScript/Vite、完整优化 Windows NSIS 构建；APK 包名/minSdk/0.2.10/code13及原证书一致。使用原 pinned 公钥/生产依赖 minisign-verify 校验安装器签名、受签版本及改一字节拒绝；两个真实差分逐字节重建与目标 SHA 一致。7-Zip 从该签名安装器仅提取 linkos.exe，ProductVersion 为0.2.10，SHA256 为 `c781e49056e06b5f3dfa94eac9d33811bb62d6e1086b43ee95ba28581a14baa1`，用于实际安装核对，不能以未经打包标记处理的原始EXE代替。

347项规范化生产/构建输入在构建后保持，汇总 SHA256：`d655f053b2a26f05747f4e853fdf34b21a675fe7ea3c7dc270b50f3bf9e043f3`。原功能证据仍为各专项记录的 #711 / #714 / #716；本轮只验证发布边界。版本号与既有打包器/签名、不可变目录、更新服务/正常桌面维护的职责未变，限定解耦复查通过。

| 载荷 | 字节数 | SHA256 |
| --- | ---: | --- |
| Windows NSIS | 18281083 | 34aef5b9a13c3637695b6fdab83f4dd57ad65cf431ee5daa4139a3025e37378d |
| Android APK | 39180767 | f3301ef5717f3f1b0aa3f594f22c429c9339b39230efd0383ce0ea61a04cb103 |
| Windows from-0.2.9.ldp | 18256378 | b441a81a4af6e16c85a616f16af450ca4b47560d931b4b57bec236291725b01c |
| Android from-0.2.9.ldp | 299437 | 3ddddbca11c97c78070f287040dbbc02db89475df0416bbcfa43e130396f2cd3 |

差分基线为服务器不可变0.2.9/code12：NSIS `74f3e9001f8153ea7cd38a701c6f6b01498887f23853ec42673e170a6c2fd84c`、APK `00a5364424f795fcb4510ca4bd267a1be3cc57045102b084e3675e41f3a645cd`。HTTP/SFTP取回未完成后停止对应读传输，最终以有界 SSH stdout 流取回并核对完整SHA；没有因此重复服务器发布。窗口路径清单检查最初误把Win32的verbatim前缀视为重定向，已使用既有 redirected 边界；最终正常桌面清单记录版本0.2.9、6份持久文件、1绑定、22收件。临时版本读取命令遇到外层PowerShell变量展开，仅修正该读取命令；已过的签名/差分检查未重跑。

## 发布与安装状态

#720将固定候选9cf11ed6a6eed39c789a47414eabd3d59fd7021d快进main，347项生产输入一致；#721经原发布器及aurora-release锁一次发布成功，回执时间2026-10-21 03:31:59 UTC（本地10月20日）。四公网JSON（两latest及两delta）与候选完全一致，四下载HEAD大小一致，服务器四新载荷SHA及两份旧0.2.9/code12载荷SHA保持。未重复下载公网完整载荷，不称公网完整下载SHA通过。

安装前API确认无活动传输/屏幕/外设请求，音频已为断连failed终态；只停止路径及摘要匹配的日常0.2.9进程8060。相同签名NSIS经standalone-process.py正常桌面上下文静默安装退出0，重新启动后真实ProductVersion及API均0.2.10，实际API进程31788；EXE摘要与上列包内载荷完全一致。原identity.dpapi及其余持久配置摘要保持，1个可信设备规范化内容相同（仅last_seen更新），22收件内容/目录相同，自动更新仍启用。无生产数据复制到测试profile或服务器，没有重新注册未改动的系统相机组件。

下载：[Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.10/LinkOS-0.2.10-setup.exe)、[Android](https://nuxusaurora.cn/updates/linkos/android/13/LinkOS.apk)。本轮未代理手机安装；真实手机/OEM、自然隔夜、后续系统更新及媒体实收仍为唯一清单 RD-059/060/066/080/081，不能由发布/桌面维护核对推断功能通过。

服务器本轮暂存 `/home/ubuntu/linkos-release-010-media-20261020-01` 和唯一回滚备份 `/var/backups/nuxus-homepage/linkos-0.2.10-20261021033159` 在成功核对后已删除，合计21文件/76091282逻辑字节，正式旧新载荷及共享锁保持。#721释放，SSH/NSIS维护进程结束，仅日常新版继续运行。

本轮 `.builds/release-010`、Android build/.gradle/.kotlin、Windows dist/gen/target 已核对无跟踪内容、重解析点和活动依赖后删除，合计6641文件/2499812041逻辑字节；原始包、基线、日志、提取载荷、临时清单与编译缓存已不可用。`.tools` / node_modules 两个依赖 junction 已移除，共享目标保留；实际服务器正式载荷、日常安装和产品更新基线缓存保留。不推送Git。辅助进程只读检查命令首次外层PowerShell转义错误，后改为单引号literal命令完成空闲核对，未因此重复发布/安装或已通过验证。

#722固定5b65682de82b105557ec218e3bb1e0fde82fd1b9已快进main并核对干净，仅七文档、运行输入未变。空闲无票/进程依赖后管理worktree归档成功，磁盘路径及Git登记已移除（归档前666文件/5066707逻辑字节checkout；Git可恢复快照保留）。#723仅在main串行更新HANDOFF/RUNBOOK/本文/workbook四文档，移除自有活动登记；不增加构建/测试/发布/安装次数。上述为文件逻辑大小，未测量实际磁盘净释放字节。
