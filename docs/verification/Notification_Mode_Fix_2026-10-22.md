# 通知球模式切换修复 · 2026-10-22

实现137ec7b11fcfc0634a094d43cbc2b7a3d66e46a8；独立codex/notification-mode-fix，初始基线00bbd4c，已在分支同步main9a3bd8c（保留聊天输入栏改动）。未替换日常客户端、发布或推送。

## 已完成

- 原“接收模式”显示名改为“详细模式”，保留receive偏好值与默认详细行为，兼容已有localStorage。
- 根据本机锁定Tauri2.12源码menu/plugin.rs的临时create_item与menu/mod.rs::Drop链路，内联项释放会删除MenuChannels；显式CheckMenuItem/MenuItem资源保持回调存活，菜单重开、创建失败和窗口销毁释放。
- 菜单ID加notification前缀，避免托盘hide等全局ID冲突。未读/八秒预览/通知内容与动作/权限仍归原模块，无协议、Android、Rust或依赖版本修改。
- 解耦约定与复查限floating→Tauri Menu/通知center直接链路：偏好/菜单资源归floating，未读归center，通知操作归Hub；生命周期与失败清理有明确归属。复查无新增反向依赖、共享业务状态或重复分派。
- UI实际应用HIG原生互斥菜单/简短语义标签、widgetkit紧凑红点与显式阅读、activitykit切换/销毁计时清理、avoid-ai-design局部修复；不改变布局/配色，不应用Apple原生API评分。

## 验证

- #836复现票：Windows宿主Node24.18/隔离Edge；忠实原生资源生命周期夹具，在原floating.ts上得到Missing native menu handler clean，旧测试直接调用handler.onmessage会漏报。此票达到复现预期，不代表修复通过。
- #840第一阶段：Windows宿主Node24.18、前端Node31/tsc --noEmit/Vite四入口均退出0；隔离Edge15项通过、pageerror=0，覆盖双向切换/勾选、旧receive兼容、纯净红点/手动阅读、八秒预览/更新/断连、重开资源恒定3项、失败清理恢复、销毁释放。夹具只模拟原生菜单IPC及Channel消息分派，不把它称原生系统菜单或真实手机成功。检查纯净红点与320×480深色展开截图，无本轮布局异常；原生菜单视觉仍未验收。
- 受控windows/protocol及scripts/check-notification-center.mjs共207输入，以排序路径和各文件SHA256二进制摘要串联再SHA256：dd7e96fed895109b02359de32101795f78e7c2018f274d9d34255d6a8ff4cc89。实现提交前后核对源码一致；测试/Vite均已结束并释放资格。
- #843等待合入时发现main新增聊天部署五文档，主动cancel；分支同步c66af17，HANDOFF保留双方事实、workbook保留本任务并采用对方完成记录。#845重新Node31/TS/Edge15通过，207输入不变，Vite复用#840；释放后提交集成5de388f7e05159044c57fb09939fcae58ecf1279。
- #847取得合入资格时main已到87facde（收件历史），未改main，以not-run释放。同步后#849 Node31/TS/Vite四入口/Edge15与pageerror0通过；Rust/protocol/transfer与该main一致，原生回归沿用其#839，未重新构建EXE。集成提交3e007151ca1db200c33bc8480c8119fffdb32f16；最终208输入摘要ba595ae8e171b3bb1726fa13c42c9e43331c80848fa92fbc83ac9f223fd86dc6（算法同前），不再沿用207摘要描述该组合版本。
- 依赖通过任务junction复用D:/tool/LinkOS/windows/node_modules；Vite优化缓存实际位于共享node_modules/.vite，由FIFO串行保护，本轮不删除该共享目录。生产dist、截图/结果均在任务独立.builds中。
- 命令：windows目录npm test；node node_modules/typescript/bin/tsc --noEmit；node node_modules/vite/bin/vite.js build --outDir ../.builds/notification-mode-fix/dist；Vite固定空闲端口1456，scripts/check-notification-center.mjs http://127.0.0.1:1456/tests/notification-center-preview.html .builds/notification-mode-fix/check。LINKOS_PLAYWRIGHT_PATH指向load_workspace_dependencies提供的playwright。

## 下一步与限制

真实Windows系统菜单点击/勾选、托盘恢复、高DPI与真实来信按唯一清单RD-065待用户集中真机测试。前端变更未启动Android模拟器，未重建原生EXE，不把编译或浏览器夹具当实体通过。

#851从main87facde6cb0add94946cc19fd4af7c21b32ce33b快进固定89ea0d9e3282dd45977f8c5e225f48b3f2ef5072，合后指针/干净状态及208输入ba595ae摘要与#849一致，立即释放；未发布/推送或替换日常客户端。后续其他任务改动不自动扩大本轮验收范围。

已核对归属、未跟踪/无重解析点/无活动占用，删除任务独立.builds/notification-mode-fix的54文件601586逻辑字节（含两套前端dist与原始截图/结果），并解除本任务windows/node_modules junction；共享node_modules及Vite缓存保持。管理worktree归档后archived_worktree附件、原目录不存在和Git登记移除均确认，Git提交/恢复快照保留。原始证据已不可用，复跑须从源码重建。#854仅本记录、HANDOFF与workbook文字收尾，保留其他任务记录，不新增测试结论。
