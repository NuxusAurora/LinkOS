# 使用我的电脑：2026-10-31

用户授权首版反向链路。工作分支 `codex/reverse-desktop`，基线 `376d985184930459441c2041a9d59b81a63d0318`；主版本保持0.2.32/code35，本轮不发布、不更新日常安装、不推送。

实现提交 `a6f515b30071bfea3a5ffcefa41123c12d363041`；第二阶段已另行登记[RD-114](Real_Device_Pending.md)，状态待用户集中真机测试。

## 已验证范围

- 第一阶段组合证据：#1344 的 core204、app3、前端38、原配对认证2项均通过；#1345 对最终原生适配重跑Rust7项通过，另1个ignored宿主在实际联调中单独执行通过。#1344至#1345只改变原生遮挡/窗口层级检查、测试窗口位置及仪器等待实际绘制，复用部分的运行源码未变。
- 双debug APK及Android lint通过（0 errors、57 warnings、6 hints）；TypeScript/Vite构建通过。最终Windows release主程序编译通过（12项现有警告）；没有构建/验收安装器或正式发布载荷。
- #1345 使用官方 `LinkOS_API36` / `emulator-5580`、Android API36和本机Windows，真实Pinned TLS绑定及能力协商，专用WinForms双窗口；不是注入模拟在线设备。两项仪器测试通过：真实JPEG尺寸解码、竖屏、实际手机侧栏及模式切换、触控、手机输入框发送中文、停止回执后新租约、HOME退出停止；解码尺寸拒绝及跨view滚动拒绝同票通过。
- 同票Rust宿主实际核对Windows文本框含 `LinkOS reverse 中文 abc`、窗口恢复为原矩形、租约结束；真实认证HTTP状态与旧ID停止请求通过。截图人工检查显示当前选中白色窗口和右侧应用栏，源图720×1199、view10/sequence16，非旧桌面滞留。Tauri首页/托盘停止的原生点击及实体窗口兼容性留待第二阶段，不据HTTP结果宣称视觉验收。
- 源码30项实际输入SHA-256清单的聚合摘要（相对路径排序、JSON默认序列化、LF规范化）：`e6851657a451444526a6f204f33ba35b7e633df298d03425438f39c90fc881fd`。提交前仅删除ReverseDesktopActivity.kt的EOF空行以通过diff检查，逐字节确认除此无变化，无运行语义改变；最终候选摘要为 `1bd28f2a948bf7f9e101214d28238c8f4e5093009a345f11c60f534435017ba0`，合入核对此值。不能以票据HEAD代替未提交被测源码。

## 产物摘要

| 本轮验证产物 | SHA-256 |
| --- | --- |
| app-debug.apk | f625f7226a26c1385fb84af51520ecefc3539f19962b4dbac21e3d5b426dd046 |
| app-debug-androidTest.apk | 47d0af4ebd741ce18202e6f4cd58a2c72b6c3113c884eaf4f475aa352d6da161 |
| Rust实际联调测试宿主 | 695fd723e223c035c34637d2a4be8a95934409fad62030d5b2ac8149ab386df9 |
| 最终Windows release主程序 | 4c6108a10eb56c4cbcca63fcb58798d28610cdd6d679e41bd1f5ba434b74880d |

## 失败更正与解耦

#1334–1344整体均未通过，不作整体成功证据。先后定位并修正测试准备竞争、随机token格式、Compose节点查找、系统限制激活、旧图保留/取消解码、异步竖屏几何、停止回执竞争；#1344遇焦点变化正确拒绝输入，最终补充遮挡根窗口检查并隔离测试窗口。#1343中文已实际进入本机文本框，但400ms后重开过早，仍按失败登记。#1345完成最终闭环，历史部分通过不扩展为旧版本整体通过。

限定解耦复查：Hub拥有租约/有界队列/worker，Backend独占系统句柄和窗口恢复；会话仅协商/路由，解绑同步移除路由，reader/Sessions锁不执行系统I/O。Android core拥有协议与只读状态，Compose只消费快照/发送命令，串行conflated解码与实际显示view隔离。旧ID/序号/view、回执超时、撤销后迟到输入、stopping迟到ready/丢失停止回执均有对应回归。无新增外部依赖、显示驱动、全局DPI或任意shell/路径接口。

实际应用ios-hig-design、ui-deslop、avoid-ai-design的层级/必要短状态原则，widgetkit的可适配尺寸/侧栏目标，activitykit的starting/ready/stopping与即时清图；落到Compose现有PhoneTheme、安全区、横向滚动操作和至少52dp应用按钮。图像可1–4倍缩放；不承诺第三方软件字体或布局全面自适应。主代理限定复查未发现剩余必须修正项，不能据此宣称全部实体行为已测。

## 复验与限制

独立worktree配置JDK21、Android SDK、Cargo/Rustup和Gradle依赖，所有输出指向本任务目录。FIFO下执行 `npm test`/`npm run build`、`cargo test --bin linkos reverse_desktop --offline`、两个原认证测试；Gradle `:core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon`。通过 `cargo build --tests` 找到本任务测试EXE，然后运行 `scripts/check-reverse-desktop.py --ticket <active> --owner <owner> --output <本worktree/.builds/新目录> --host-binary <该EXE>`；Windows release为 `cargo build --release --bin linkos --offline`。设置隔离 `CARGO_TARGET_DIR`，不能直接复用已清理的旧EXE。具体模块入口见[维护指导](../../.agents/skills/linkos-feature-maintenance/references/reverse-desktop.md)。

首版主屏可见GDI/JPEG，8fps是上限而非实测帧率，调试联调采集编码约0.3–0.8秒/帧；真实Wi-Fi延迟、长时间稳定性、OEM键盘/字体缩放、管理员/受保护内容、异形或固定最小窗口、多显示器、锁屏/UAC及被遮挡输入按唯一真机清单后续验收。无音频、录像和拖拽；不能宣传任意应用自动竖屏重排。没有操作真实手机。

## 收尾

本轮安装仅官方AVD。测试脚本已退出并结束自有宿主、双窗口及模拟器，删除其私有临时文件。#1345以passed释放前，核对精确绝对路径、无Git跟踪/重解析点及自有原生进程后，已删除本任务17509文件、7906135521逻辑字节：`.builds/reverse-desktop`、Android `.gradle/.kotlin/app/build/core/build`、Windows `dist`；依赖junction仅解除，共享D:/tool/LinkOS依赖保留。原始截图、日志、清单和APK/EXE已删除，不再可用；文字摘要保留。清理时源码30项摘要未变，之后仅上述EOF格式修正。实体清单RD-114已在实现提交后登记。
