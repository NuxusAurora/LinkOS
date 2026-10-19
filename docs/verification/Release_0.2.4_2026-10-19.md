# 0.2.4 Windows / Android 最新功能发布

用户要求“推送服务器最新”。基线main d3bd5ff998800992164a0f55bc3bc01b13882f24，独立codex/release-024；本轮0.2.4/code7，包含已合入的拍照实时画面/成片展示、设备名称同步、任一端操作、聊天等高及更新进度。未纳入其他未合入设计，macOS沿用等待环境的决定，不代理日常安装、不推送Git。

仅修改八处版本/打包元数据。限定解耦复查通过：更新器继续拥有签名/同签与版本、下载/回退、业务空闲门槛和系统安装确认；差分只转换候选，服务器仅处理LinkOS不可变版本、原子清单及原下载条目。本轮不新增业务状态/资源所有者或依赖方向，不扩展为全仓库结论。

## 第一阶段 #609 通过

版本实现`20fe424afb48bcc615ab2a7958e898c4194e2853`；406输入冻结摘要fd1a6f41f2517b0b033fdb27dc0b47f16850a99b1a4006e66e28893e05d6d91d，测试后逐项不变。前端25/TS/Vite、Rust库5+二进制140（18手动/硬件项ignored）、Android core119/应用与测试APK/lint、Python差分5/发布11/路由5/API客户端3、原生组件及正式签名NSIS构建全部通过。

公开0.2.3/code6两个完整包与历史SHA精确匹配后作为基线。Android实际差分重建/版本与原签名集合、Windows实际完整NSIS重建和minisign可信版本/篡改拒绝通过。Windows完整17,722,897字节，差分17,678,826字节，仅省44,071字节；APK完整38,751,504字节，差分649,848字节，约完整包1.68%。客户端只在精确基线且patch更小时用差分，否则完整回退。

| 产物 | SHA-256 |
| --- | --- |
| Windows完整NSIS | `698e34446dd66d107c69a1c83d3d10a559661b2a5ac3d47cd23514cc3b94617f` |
| Android完整APK | `9b5f6e5626723acdbceefc4329822e24daec23c28d5c166628754b01682a3704` |
| Windows从0.2.3差分 | `4173c90bef12b7affc38cc812729ac3cace7ad2cc9975f9c43f883134c5bcfea` |
| Android从0.2.3差分 | `6d1d6fcaf82fe435c0ad88c499b105efcae7a3b514021badb1b46037a9d58159` |

官方API36 x86_64/emulator-5580使用任务独立userdata/cache/SD镜像，无wipe/reset原AVD。首次六项中差分因ADB所建release-delta目录属shell UID2000触发EACCES，其余五项通过；明确cmd package UID10150后只将本任务目录归属修正，APK/源码不变，原六项重跑OK (6 tests)，3.612秒。覆盖真实APK重建及损坏SHA拒绝、更新设置、两个Provider双root互拒、照片JPEG/名称约束；不是实体系统安装通过。

正式release/custom-protocol EXE显式--test-instance release-024-609，独立身份/状态；GET update为0.2.4/disabled，status及通知中心API通过。运行SHA与候选一致，按绑定pid/started_unix_ms的原stop-request合作退出；没有访问或安装线上更新。所属AVD/qemu及空闲Gradle/Kotlin已结束，其他进程和原AVD数据保持，#609清理释放后立即提交版本。

业务源码/界面不变，原#606拍照真实系统相机/AVC/照片呈现与单端TLS等证据保持其原范围；本轮不冒充重新执行实体对焦/OEM/真实Wi-Fi/蓝牙或所有视觉矩阵。实体新版本更新/异常继续RD-059/060，功能RD-066/067/068/070/071及原未通过项按唯一清单集中测试。

## main / 发布与清理

固定候选bbef337fff27e4d3d3f48c15a269ad76dc24b2e5已从main d3bd5ff快进，实际406项输入及四候选SHA一致、工作区干净。#610的调用返回运行session时被错误记为failed；原session随后明确退出0，未回滚或改写main。#611重新取号，在已合入状态再次核对SHA/406输入/四产物及干净，通过后释放；此处纠正原错误票备注，不把它当产品失败或测试通过证据。

#612先再生成绑定实现20fe424/#609的最终清单与两个差分并逐字节重建，再复核服务器旧0.2.3两包SHA和清单、新路径/暂存不存在及发布锁可用。一次上传、一次原publish-linkos.py发布成功，时间2026-10-19 08:32:09-07:00（15:32:09Z），Nginx语法检查和原子清单就绪检查通过，没有失败重发。

公网两latest与两delta元数据逐字段精确匹配；上表四个实际完整HTTP200下载的大小/SHA全部通过。首次Python30秒读取超时、原生APK连接中断产生部分文件，均只是验证读取，不修改服务器；保留其事实，最终以8KiB流式完整APK下载80.241秒和精确SHA通过。旧0.2.3两包服务端SHA不变、旧下载HEAD200/长度一致。

- [Windows完整安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.4/LinkOS-0.2.4-setup.exe) / [从0.2.3差分](https://nuxusaurora.cn/updates/linkos/windows/0.2.4/from-0.2.3.ldp)
- [Android完整APK](https://nuxusaurora.cn/updates/linkos/android/7/LinkOS.apk) / [从0.2.3差分](https://nuxusaurora.cn/updates/linkos/android/7/from-0.2.3.ldp)

确认公开下载通过后，同一服务器发布锁下再次核对新清单及四载荷SHA，删除所属/home/ubuntu/linkos-release-0-2-4-20261019和/var/backups/nuxus-homepage/linkos-0.2.4-20261019153209，共21文件/74876114逻辑字节；正式新旧载荷保持。所有上传/下载/SSH进程结束后#612释放。未代理日常两端系统安装，实体矩阵继续唯一清单；不推送Git。

#613已将仅七项文档的固定候选90bd67e204d042249067bcf3193018e187d13d2f快进main并核对实际SHA/干净，运行源码及#612正式载荷不变，释放后清理。

本地按精确归属、无活动进程/依赖、Git跟踪与重解析点核对后，删除D:/tool/LinkOS/.builds/release-024-20261019、所属worktree的Android/前端/原生资源暂存和独立测试profile；连同先前两个Python缓存，共12308文件/5643649823逻辑字节（不是测得的物理净释放量）。测试profile的逻辑LOCALAPPDATA路径被MSIX重定向，先核对停止态runtime/本任务EXE/逻辑与实际同一文件，再只删除C:/Users/jacky/AppData/Local/Packages/OpenAI.Codex_2p2nqsd0c76g0/LocalCache/Local/LinkOS/TestInstances/release-024-609；逻辑/实际路径均已不存在，普通LinkOS数据保持。

两个自有依赖junction只解除链接，共享.tools/node_modules目标保留。管理归档后附件为archived_worktree，原C:/Users/jacky/.codex/worktrees/release-024/LinkOS目录与Git worktree登记均已核对移除；源码、提交及管理恢复快照保留。安装包、旧基线副本、日志/截图/报告、私有测试数据和原始摘要/回执均已不可再取用；后续基线从本记录不可变下载恢复并核对上表SHA，不引用已删除缓存。正式服务器新旧载荷保持。

#614仅五文档静态收尾，移除本任务workbook活动登记；无新业务/构建/设备测试/安装/发布或Git推送。
