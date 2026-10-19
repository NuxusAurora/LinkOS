# 0.2.2 Windows / Android 安装包与差分发布

用户要求构建Windows/macOS安装包、APK上传服务器并支持差分；随后明确“先完成Windows和APK，macOS等环境”。本轮不替换日常两端、不推送Git。基线main `5b7ad428a40805fcc44a546e3753471ac937a438`，独立`codex/release-022`，版本0.2.2/code5；其他设计工作区未提交内容不属于本轮候选。

稳定证据根（独占缓存已按收尾清理）：`D:/tool/LinkOS/.builds/release-022-20261018`。复用已发布0.2.1完整NSIS/APK，发布前须核对公网清单和服务器旧包SHA；只创建不可变新版本路径，保留旧路径。macOS未构建/未上传，后续需要Mac/Xcode环境及实际平台验证。

解耦约定：仅版本元数据和现有差分仪器的版本兼容调整，转换模块不网络/不安装；原更新器负责下载/私有候选/校验/失败完整回退，保留同签/版本/系统确认和Windows空闲门槛；服务器继续现有固定路径、发布锁、原子切换与精确回滚。最终检查本轮diff及直接调用链，功能测试与解耦结论分别记录。

第一阶段计划（最终#521已完成）：前端/Rust/core相关自动回归、两APK/lint、完整签名NSIS；实际双端差分逐字节重建、minisign可信版本及篡改拒绝、API36实际APK同签重建与设置仪器、隔离EXE/API。测试先取共享FIFO，冻结候选；完成释放后立即提交实现，再单独登记真机清单。真实系统更新/原身份数据保留和网络差分安装不以构建或重建代替。

最终发布与收尾见末节；下方#518保留失败过程，不作为已通过证据。

第一阶段#518：前端19、Python差分5/发布11/路由5及Android core/双APK/lint通过；Rust在依赖bit-set编译进程以0xffffffff退出，无源码诊断，未算通过。系统事件未发现对应rustc崩溃/本轮资源耗尽证据，原因未确认；保留rust-first-attempt日志，后续单独串行、单Rust job复验，不更改依赖源码。无自有进程/设备/端口后以failed释放，未发布该候选。

随后按照片修复聊天传来的用户要求，`merge --no-commit --no-ff fd677ca`纳入8063233的独立PhotoFileProvider/UpdateFileProvider和回归/维护指导，保留历史；原authority/root/权限不变。全部新APK/NSIS和0.2.1差分须重新构建，新票补API36实际双root互拒/JPEG及更新重建共6项。尚未实际安装本发布版；照片修复独立真实复验归RD-063，本版本更新归后续登记条目。

## 最终第一阶段 #521

378项输入source-frozen.json与测试后逐项SHA保持。Rust库5/二进制122通过（15个手动项忽略），core107/双APK/lint、TypeScript/Vite及完整签名NSIS通过；前端19和Python差分5/发布11/路由5的输入与#518一致，reused-evidence.json。25项原生媒体输入与0.2.1一致，复用原helper/DLL，native-reuse.json。独立优化构建约16分钟，未覆盖其他任务输出。

实际双端COPY/DATA差分逐字节重建，Windows minisign可信版本与篡改拒绝、Rust正式NSIS差分重建各1通过。candidate-checked.json记录完整包和patch SHA：Windows完整17,632,935字节/差分17,588,829字节，仅节省44,106字节约0.25%；APK完整38,824,608字节/差分234,068字节，约完整包0.60%。两端patch均更小，不将Windows宣传成大幅节省。

官方API36 x86_64、显式emulator-5580、自有userdata/cache/key；实际APK重建/原签名集合、双provider组件与双root实际读写互拒、JPEG/命名共5项首轮通过。更新设置首轮被System UI ANR弹窗遮挡（vm-systemui-anr.xml、vm-instrument-first.log），按实际Wait按钮解除后同源码单项OK(1 test)，合计6项通过。首次run-as创建外部夹具因FUSE权限失败，普通shell创建目录后确认UID错误，仅自有AVD内root放置夹具并改回应用UID10150，恢复adbd uid2000再运行仪器；未改应用权限或产品源码。vm-check.json及两张仪器截图保留；不称模拟器已完成系统安装。

实际release/custom-protocol隔离EXE ux-521版本/API通过且测试实例更新禁用。原API runner误把实例根当state目录，45秒超时；查明描述符在state后用现有desktop-api.py调用真实GET status/update成功（native-status.json/native-update.json/native-check.json），未改产品。精确cooperative stop退出，AVD正常emu kill，PID/5580/5581/9253清空后释放票。first-stage-proof.json汇总。

限定解耦复查通过：本轮版本及仪器适配不改转换/下载/安装职责，合入的两个provider独立组件只映射原私有根；NSIS/Android平台签名、旧六字段清单、失败回退、关闭与空闲门槛保持，发布使用原固定目录/锁/回滚。检查范围仅本轮diff和直接调用链，不作为全仓库结论。

照片修复版0.2.1/code4在#519华为的实际照片正常路径通过属于8063233历史证据，不算0.2.2系统安装通过。当前手机该本地修复APK SHA与公开0.2.1不同，更新器应完整回退；不能把它当公开patch匹配基线。macOS仍按用户决定等待环境。

## 2026-10-19 · main、服务器与收尾

实现228d4eda3145f072d3f686621d80e2b851cdaeeb后单独登记RD-059/060；再合入0b143ae的已完成照片实体文档，冲突只在HANDOFF顶部，保留双方事实，运行输入不变。#530固定候选d61131255026dce21b081cf2cf0b8303e427d4c0从5b7ad428a40805fcc44a546e3753471ac937a438快进main，实际378输入和四载荷SHA核对通过，main-integration.json。主线workbook当时只有无内容差异的stat/EOL标记，确认工作/暂存差异均空后刷新索引，未纳入他人改动。#517/528/529在等待中分别因完善命令/完整SHA/静态摘要核对而撤回，未运行或移动候选；历史保留。

#531按精确passing回执生成upload-0.2.2，重新重建patch并验证固定文件集。发布前只读复查发现现有共享aurora-public-updates.conf缺LinkOS include，旧两latest均404；原manifest和安装文件仍在，旧两包SHA与首次publication-baseline一致，新版本目录不存在，工具页结构与发布锁可用。publication-preflight-route-drift.json保存诊断。没有失败部署或自动重试；原发布器一次上传/发布，在锁内补回引用、保留当时Aurora配置，只新增LinkOS版本目录和更新本工具卡片/清单。

07:06:11Z发布成功，回执publication-receipt.json，服务器上传/home/ubuntu/linkos-release-0-2-2-20261018，备份/var/backups/nuxus-homepage/linkos-0.2.2-20261019070611。两个latest与两个delta.json逐对象一致；公网读取四个完整/差分文件并流式计算SHA，状态200、长度和SHA均与本地精确载荷一致，published-assets.json。旧0.2.1两包SHA保持，旧Windows下载恢复200，nginx -t通过。

- [Windows完整安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.2/LinkOS-0.2.2-setup.exe) / [0.2.1差分](https://nuxusaurora.cn/updates/linkos/windows/0.2.2/from-0.2.1.ldp)
- [Android完整APK](https://nuxusaurora.cn/updates/linkos/android/5/LinkOS.apk) / [0.2.1差分](https://nuxusaurora.cn/updates/linkos/android/5/from-0.2.1.ldp)

本轮不代理日常系统安装，真实网络差分安装/完整回退及原状态保留仍按RD-059/060待用户集中验收。Mac按用户回复等待构建环境，未构建或上传，不当作完成平台。早期run.py vm/native-api runner错误作为诊断记录保留，复跑使用RUNBOOK标准入口及本节说明，不直接把错误runner当成功命令。

自有Cargo、Gradle项目缓存、测试profile/DPAPI状态、AVD userdata/cache/key和modem/initrd已清理；两个自有junction仅解除链接，共享目标保留。正式NSIS/签名/手机配套包、差分与元数据、上传包、测试APK/lint与24份core XML共58文件逐项SHA保持，cleanup-cache.json；全部必要命令、日志、截图和失败/修正回执保留稳定根。最终管理worktree归档、磁盘/Git登记及main文档提交的实际结果集中cleanup-final.json；本次#533只做指定七文档静态收尾，不重跑或扩展业务验收，不推送Git。
