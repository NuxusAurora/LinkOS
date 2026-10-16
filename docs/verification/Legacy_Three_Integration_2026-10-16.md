# 三个旧分支整合（2026-10-16）

用户要求将 desktop-media-receive、island-clipboard、photo-transfer-fade 并入main。基线main `a60ecdb19e22c95a94cbe68c19e7dd9d34043db4`；独立管理worktree `C:/Users/jacky/.codex/worktrees/legacy-three-integration/LinkOS`、分支 `codex/legacy-three-integration`。保留全部来源历史，逐支解决冲突、验证后提交；没有cherry-pick、rebase、覆盖main或部署。

| 来源分支 | 原实现 | 整合提交与证据 |
| --- | --- | --- |
| desktop-media-receive | 2508017，完整分支72d8922 | a8a3123；#348 前端15、Rust lib5+bin107，原生组件编译和注册后probe退出0。Android运行输入未变。保留main通知/音频/投屏/网卡features，复用windows_paths；图片CF_HDROP保留UTF16与Shell路径，媒体打开使用COM选择真实文件，probe先释放COM对象。 |
| island-clipboard | 2cc9162，完整分支2f2f286 | d539259；#350 Android core98、两APK、lint0；#351 API36B组件16及真实EXE/Android固定证书TLS仪器1、Node退出0。验证独立UID外部复制、无焦点不读、轻点同步并释放焦点、重复值回聊天且草稿保留、拖动/关闭不发送、双向剪贴板/短信与关闭门控；截图已查看。保留main扁平胶囊及新设置页。 |
| photo-transfer-fade | 14242ec，完整分支83dbf97 | a17d50ad223d9d5423186878e6076d1ff4770a2e；#353最终前端15、Rust5+107、Android core98/两APK/lint0；API36B实际Camera2→TLS照片校验接收、相册查询无新增、私有JPEG已清理、Compose完成提示消失、4096字节分页、旋转/SAF取消/返回/Home断连，设备1+宿主1通过。 |

#353 Edge实际组件验证发送完成2.5秒后1.2秒淡出、隐藏不被500ms轮询复活、新任务恢复可操作、有位置的收件保留8秒与Alt+O、焦点内不隐藏、320/900px及减少动态效果，截图已查看。Android实拍链的完成提示消失由仪器验证；本轮抓图是页面切换与HOME，不能用于声称逐帧淡出观感通过。真实硬件/OEM/IME/原生Shell视觉继续按真机清单。

## 失败与恢复

- #349组件首次权限弹窗挡住消息输入，旧测试还按聊天弹窗导航；其余15项通过，票按failed清理释放。新导航测试改为“设置→共享剪贴板→返回”并刷新可访问性缓存。
- #350第一次组件重跑仍被首启系统权限挡住；在专用AVD按PermissionSetup同等权限完成测试准备、确认当前测试APK构建结束再安装后16项通过。随后debug EXE继承spawnSync捕获管道，使短命启动器不返回；精确stop后没有有效CDP页面，该次实际联调失败并清理释放。
- scripts/test-instance.py显式DEVNULL三个标准流并CREATE_NO_WINDOW，仅修正工具进程生命周期；仍按runtime.json/PID创建戳/摘要核验就绪，停止按精确实例。#351真实debug start/stop与完整联调通过。最初EXE编译的PowerShell stderr记录为NativeCommandError，cargo实际上持续并最终退出0；重复编译只等待同target锁，两个编译进程均已退出。
- #352未运行，先释放not-run以补齐最终浏览器验证脚本，重新取#353。没有用失败/未执行票作通过证据。

## 解耦与代码审查

按project-workbook、decoupling-check、功能维护与requesting-code-review由主代理直接复查本次diff及调用链，通过限定范围复核。剪贴板授权/ACK仍由Controller拥有，AndroidClipboard只做一次实际焦点读取，窗口层不依赖业务，Service拥有超时与反馈并在隐藏/销毁清理；COM和PIDL作用域释放；拍照仍走原deliver清理闭包，移除图库写入不改变只读目录或采集授权；淡出只管UI任务键/计时器，不写传输业务状态。保留main的会话owner/取消、通知/音频/投屏、目录分页和收件位置快捷键，无协议变化或新增权限。

实际读取并应用ios-hig-design（现有层级/触区/焦点）、widgetkit及advanced参考（紧凑与展开、短状态/草稿）、activitykit及patterns参考（同步中仅ACK成功、终态与生命周期清理）、avoid-ai-design detect（沿用黑白蓝现有设计，无新介绍卡片）。Compose/Tauri技术栈保持。实体手机四边/锁屏/OEM与IME矩阵未测。

## 可复跑证据及限制

稳定根 `D:/tool/LinkOS/.builds/legacy-three-integration-20261016`：run.ps1、isolate.gradle、bridge.py、browser.cjs、source-*.json、各票日志、browser-result.json、island-351结果/截图、core-results、lint-results-debug.xml、delivery与artifact-manifest.json。最终320个跟踪运行/测试输入在source-final/source-353逐字节一致；主线合入后再核对main实际输入。脚本原票号仅作历史，复跑须新取票并调整当前工作区与输出路径。

第一阶段通过；第二阶段RD-036/037/038/041/042/046受影响子范围待用户集中真机测试，旧验收不自动扩展到新组合。没有重装日常手机、替换普通EXE、安装驱动/重启/推送或发布；构建不是最新完整发行安装组合。管理worktree待main合入核验后归档，仅清理本轮独占中间缓存，保留旧任务工作区和证据。

## main合入与清理回执

#354将main从a60ecdb精确快进至 `6f98c9ed781e3e9e28f0d90d40cb56e0132785a6`；实际main的320个运行/测试输入与#353候选LF归一后一致，8份仅CRLF/LF差异，原始摘要逐项保留main-merge.json。三来源分支tip均是main祖先，main干净；最终#356只做文档收尾，不改变这些运行输入。

#355先保存两APK、core XML/lint与原生组件/剪贴板联调debug EXE，再移除本轮6个独占中间目录，共4,843,007,249字节（约4.51GiB逻辑大小）；保留产物摘要未变。PowerShell最后的hashtable汇总报错发生在删除和回执保存之后，Python复算并逐目录复核不存在；未重跑删除。cleanup-receipt.json、artifact-manifest.json、delivery-manifest.json保留。qr-libs、Gradle/Android/Cargo缓存、测试桥身份已清理；共享工具和既有lane-b测试profile未删除，旧15个任务worktree未动。

本轮管理worktree已归档，list_artifacts显示archived_worktree，Git登记和磁盘目录均已移除；归档前解除node_modules junction，主线共享依赖保持。脚本中的旧worktree和缓存路径只是历史，复跑需新建/恢复独立工作区、重新构建并重新取票；clipboard-debug-linkos.exe是#351调试后端证据，需对应源码开发前端服务，不是可替换日常客户端的完整发行包。当前main已经包含三个旧分支，剩余未合入的screen-integration只有登记文档35c9867，无业务代码。

未执行真实手机/原生Shell粘贴及硬件矩阵；第二阶段按唯一清单待用户集中验收。没有推送、发布、部署或改日常两端。自有运行资源已结束，本任务workbook活动登记已关闭。
