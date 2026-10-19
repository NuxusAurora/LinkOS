# 0.2.3 Windows / Android 最新功能发布

用户要求“把最新功能放到服务器”。基线main `81ccd68ca5bbfc8cda1fd5596432b74c45617e1b`，独立`codex/release-023`，0.2.3/code6；包含已合入的悬浮手机通知中心864f9b9和电脑前后摄像头翻转9c6e07e。仅修改八处版本/打包元数据；发布沿用nuxusaurora.cn固定LinkOS路径、原发布锁和精确回滚，旧版本不可覆盖，不推送Git。

解耦约定及限定静态复查：更新器继续拥有下载、签名/同签/版本检查、失败完整回退、空闲门槛与系统安装确认；差分只转换候选，服务器只处理LinkOS目录、原子清单及既有下载条目。本轮没有新增业务状态、资源所有者或依赖方向；不把该结论扩展到全仓库。

## 第一阶段 #556 通过

实现提交`0793dff30f77d6298d13c9e81babd1ed7730afe9`。FIFO #556冻结386输入，测试后逐项摘要不变；前端25、Rust库5/二进制126（16手动项忽略）、core109/双APK/lint、TypeScript/Vite及完整签名NSIS通过。Python差分/发布/路由/API客户端回归通过。25项原生媒体输入及两原生产物与0.2.2一致，经逐项SHA核对复用。

真实双端差分逐字节重建、Windows minisign可信版本及篡改拒绝、正式NSIS差分重建各项通过。Windows完整17,616,483字节，差分17,572,347字节，仅省44,136字节；APK完整38,685,968字节，差分389,794字节，约完整包1.01%。客户端仍仅在基线匹配且patch更小时使用差分，否则完整回退。

| 产物 | SHA-256 |
| --- | --- |
| Windows完整NSIS | `b181fb4a73bafc1f4dd9621607c887a0ab61b37b53aaccaaf11424954997c722` |
| Android完整APK | `d14241148f65c8679181213b466d48be3b43a6aebb4975a34a51898b1540748c` |
| Windows从0.2.2差分 | `47db56970a7115a96192825fa1ab262d94f11dc51523cb5ec6479485986a0a59` |
| Android从0.2.2差分 | `79095ee21d1c927c7dbdfa8feff66d5a2931906b2ddb1facbb8bc027fce18892` |

官方API36 x86_64、明确emulator-5580与本轮独立userdata/cache/key，实际APK差分重建/原签名集合、更新设置、两个Provider解析/双root读写互拒及照片JPEG/名称共六项通过。准备脚本误按旧`userId=`解析，本机输出实际为`appId=10150`；`cmd package list packages -U`独立确认UID后，以原六项仪器直接执行通过，没有修改产品源码、APK或仪器。原失败保留为准备错误，不能当应用失败或抹掉；模拟器已正常关闭。模拟器不代表真实系统更新安装通过。

正式release/custom-protocol隔离EXE显式`--test-instance ux-556`，版本0.2.3、更新禁用及通知中心本机API通过，合作退出的进程句柄确认结束。启动用RTK封装在主程序就绪后未返回，仅结束本轮封装后继续原API校验，没有终止普通应用。AVD、端口5580/5581/9253及本轮测试进程已清理，#556释放。

源码与界面仅版本元数据改变，通知中心原#546 Edge八项/原生窗口及摄像头#541实际Camera2/TLS、#550合并回归保持历史归属；本次不冒充重新完成这些视觉/硬件矩阵。限定解耦复查通过，范围是本轮八处元数据及直接打包/更新调用链。

## main 与发布

版本元数据释放后立即提交，再单独提交RD-059/060及RD-064/065本批登记。同步main 97583518仅涉及六份文档；HANDOFF顶部冲突逐项保留本轮发布及摄像头已合入/清理事实，没有选择整批ours/theirs。386运行输入摘要保持，复用#556，不重复完整构建。

#557将固定候选`e1b0e62f3b105281c7aac24205413f7fe7ff5fad`从`97583518e4c1d5374ec4226fb686ef441de86d2b`快进main。实际主线376输入字节一致，另10项仅CRLF/LF且规范化内容/Git blob与实现一致，四个载荷SHA均保持；核对后立即释放合入锁。

#558首次准备上传前，公网旧0.2.2清单返回404，未执行上传或部署。只读SSH确认旧两清单、两完整包与早先基线完全一致，新路径未使用、发布锁可用；共享`aurora-public-updates.conf`缺LinkOS include，变化来源未确认。原发布器一次上传/部署，在锁内补回引用并保留当时其他配置。2026-10-19 02:22:44-07:00（09:22:44Z）正式发布0.2.3/code6成功，无失败重发。

公网两latest与两delta元数据精确匹配，以下四个实际下载均HTTP200、大小及SHA匹配上表；旧0.2.2两包SHA保持且旧下载恢复200。后续修改共享Nginx片段必须保留LinkOS include，否则已有下载仍会再次404。

- [Windows完整安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.3/LinkOS-0.2.3-setup.exe) / [从0.2.2差分](https://nuxusaurora.cn/updates/linkos/windows/0.2.3/from-0.2.2.ldp)
- [Android完整APK](https://nuxusaurora.cn/updates/linkos/android/6/LinkOS.apk) / [从0.2.2差分](https://nuxusaurora.cn/updates/linkos/android/6/from-0.2.2.ldp)

本轮没有代理日常系统安装；真实更新、真实通知/DPI与摄像头硬件继续RD-059/060/064/065待用户集中验收，macOS仍等待环境。没有把构建、重建或空态API当作真实安装/业务/视觉通过，不推送Git。

## 清理与交接

#558在同一服务器发布锁下确认当前版本/旧包摘要及旧下载200后，删除本轮上传暂存`/home/ubuntu/linkos-release-0-2-3-20261019`和临时回滚目录`/var/backups/nuxus-homepage/linkos-0.2.3-20261019092244`，共21文件/74,337,590逻辑字节；正式新旧版本载荷保留。发布/上传/下载进程结束后释放票。

本地精确核对归属、跟踪、活动进程和重解析点后，删除`D:/tool/LinkOS/.builds/release-023-20261019`（8,536文件/4,847,182,250逻辑字节）及本任务worktree的Android/前端/原生生成目录；合计11,487文件/4,958,929,677逻辑字节。只解除两个自有依赖junction，共享工具和node_modules目标保持。原始包、日志、截图/报告、清单和私有测试状态已不可用，不能再引用为现存证据；正式版本字节可从上述不可变地址取回并与上表SHA核对，恢复差分base-candidate时按公开版本/code构建phone-package/manifest.json，不假设本地旧候选仍在。

管理worktree已归档，附件为archived_worktree，磁盘目录与Git worktree登记已实际移除；其他任务工作区保持。#559仅九份文字文档/指导与workbook收尾，静态核对并本地提交，不重测、不推送。
