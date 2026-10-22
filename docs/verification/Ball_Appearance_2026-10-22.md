# 小球外观设置与移除通知关闭按钮

基线main `e4722818b7ade195915c02c2fd3cc661d3e414a8`；独立`codex/ball-appearance`，实现`25672a4`。用户要求小球/展开窗口尺寸、字号和间距调节，追加去掉截图中的“关闭手机通知”。展开→外观提供五项滑杆、即时文字/间距呈现、change后保存及原生尺寸应用、恢复默认。范围与实现入口集中[通知维护指导](../../.agents/skills/linkos-feature-maintenance/references/notifications.md#2026-10-22-小球外观设置与移除关闭按钮)。共享notifications.ts移除dismiss控件/回调，主窗和浮窗均生效；原回复/原应用动作、同步开关继续保留。

## 验证

第一阶段FIFO #883通过：Windows宿主、Edge无头renderer/IPC夹具，Node33、TypeScript、Vite四入口、Rust窗口定向3项（非法/非有限尺寸、工作区钳制、锚点及预览高度），offline release/custom-protocol完整EXE。Edge外观6组覆盖五项设置/原生调用参数、22px/150%/320×420深色滚动、保存重载/损坏恢复/恢复默认、关闭控件缺席、48px小球和大字预览在272×279/394缩放/受限视口内；通知交互15组含回复准确revision、原动作、菜单资源、切模式/断连/八秒计时；角标81/96px、三缩放、浅深色/2与99+/红点及透明绘制通过。已查看大字设置、通知列表和预览截图。未运行Android/AVD（无手机源码变化），夹具不是在线手机或原生窗口实际缩放验收。

命令：windows目录`npm test`/`npm run build`；`cargo test --offline --manifest-path windows/src-tauri/Cargo.toml floating::tests`；`cargo build --offline --manifest-path windows/src-tauri/Cargo.toml --release --features tauri/custom-protocol --bin linkos`。Cargo环境复用main的`.tools/cargo`/`.tools/rustup`，target为本任务独占缓存；node_modules只读依赖junction复用main，Vite共享优化缓存受FIFO保护。Vite端口1458，分别运行`scripts/check-floating-appearance.mjs`、`check-notification-center.mjs`、`check-notification-badge.mjs`，URL为`http://127.0.0.1:1458/tests/notification-center-preview.html`。Playwright来自本会话load_workspace_dependencies运行时，未新增依赖。

六份运行输入文件名/SHA映射排序JSON的SHA256为`c5492d86e54fd4183edb3c6e493edd002c8ec2e934393256371320318b51ea19`（floating.html、floating.ts/css/appearance.mjs、notifications.ts、floating.rs），测试后逐项一致。EXE 22,704,128字节，SHA256 `8b7dc7cf8b2f0faebc315f5e66022f416d651cf3a055dcfa3e59738395e518c8`，仅验证编译，不是含手机升级载荷/签名的发布安装包。原有8项未使用导入/代码警告保留，没有无关修复。

历史：#881运行代码检查通过但新增夹具过早点击未完成import的按钮；关闭后仅修正等待就绪。#882五组外观与完整构建通过，额外检查复现最大字预览top约-54px，故如实failed；关闭后新增有界previewHeight及CSS剩余视口滚动，#883全量定向复验通过。不把前两票算作最终通过。

## 解耦与界面原则

限定复查通过：独立归一化模块只定义呈现配置/可注入存储读取；floating.ts组合UI与串行窗口命令，Rust校验/布局只依赖参数和当前窗口；未引入通知Hub/手机/网络反向依赖。旧命令省略新增可选参数仍保留默认尺寸；未读、回复草稿、菜单资源和计时取消仍由原模块拥有，排队回调销毁后不再发命令。共享通知组件只是移除关闭控件，底层协议/API既有dismiss能力保留。功能测试与本结论范围相互独立。

实际读取ios-hig-design、widgetkit及advanced参考、activitykit及patterns、avoid-ai-design及目录/方向参考；沿用系统字族/语义色/克制外观，增加语义滑杆/值、44px操作区、窄窗滚动和大字换行；原有计时终止/减少动态效果保持。未增加说明卡片/装饰层或Apple平台API。

## 后续与交付边界

RD-065追加本实现集中验收：真实Windows小球与展开尺寸、重启恢复、跨屏/DPI/边缘位置、真实软件通知及回复/原动作。未替换日常客户端、未安装手机、未发布、未推送；当前日常不会因源码合入自动更新。清理/最终合入事实在本记录收尾补充。

## 清理

第一阶段结束后，精确核对独占路径、无重解析点及无活动依赖，删除任务缓存（8679文件5,914,063,894逻辑字节）和worktree前端dist（17文件197,802逻辑字节），共8696文件5,914,261,696逻辑字节，均确认不存在；node_modules依赖junction已解除，共享依赖/缓存保持。仅报告逻辑文件大小，未测净磁盘释放量。安装包/原始截图和源码摘要JSON已删除，复跑需按本记录从源码重建；用户图片/日常安装/数据未动。自有workbook活动登记已移除，其他记录保持。

## 本地合入

#884固定候选`dead4df538f33a1392984fc633e6f03862ee4dac`将干净main从e472281快进，HEAD及工作区核对通过，windows/scripts相对已验证实现25672a4无差异后立即释放。管理归档完成，附件为archived_worktree，原目录及Git登记均已移除；Git源码/恢复快照保留，未验证归档恢复。#885仅本记录与HANDOFF静态收尾，无新增运行代码/测试/安装/发布/推送。
