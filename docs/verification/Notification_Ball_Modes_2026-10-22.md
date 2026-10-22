# 通知球右键模式 · 2026-10-22

实现 `7cbc534`；基线 `940e0f8`，同步文档主线 `81c3f65` 后集成 `35f51f5`。独立分支 `codex/notification-ball-modes`，未替换日常客户端、发布或推送。

## 行为与边界

- 小球右键系统菜单：纯净模式、接收模式（互斥勾选）、隐藏至托盘。纯净保持球与未读红点，不自动预览；显式单击可阅读。接收沿用八秒预览，不补播旧revision。
- 模式在本实例WebView localStorage保存，异常仅内存降级；不存通知正文/未读，不改变手机权限或通知同步开关。
- 展开标题只留×，保留collapse-center语义及44px目标，收回小球；隐藏复用hide_chat_ball，托盘显示入口保持。
- 解耦复查通过（限浮窗及直接调用链）：偏好和菜单归floating.ts，未读仍归notification-center.mjs，内容/动作归原notifications Hub，窗口命令不变；切换取消预览计时，销毁释放菜单和订阅。无协议/Android/Rust修改或新增依赖。
- 实际应用ios-hig-design的语义标签/系统菜单与操作目标、widgetkit的紧凑红点/展开层级、activitykit的计时与终态清理/原减少动效、avoid-ai-design的局部简化。已查浅色380×600、深色320×480及纯净红点截图；系统菜单原生外观尚未验收。

## 第一阶段

- #806：Windows宿主Node 24.18，前端31项、tsc --noEmit、Vite四入口构建通过；隔离Edge行为断言走完后，新增reload检查暴露夹具缺少Tauri unregisterListener，按failed释放。根因是事件解绑模拟不完整，补齐仅测试夹具。
- #807：隔离Edge/Playwright 13项通过、pageerror为0，包括原通知准确revision回复/关闭/断连/未读/八秒/无重复缩放，以及新菜单选项、纯净无预览、手动阅读、×不hide、偏好重载、接收恢复和隐藏命令。夹具在测试页模拟菜单IPC，不进产品dist、不代表真实手机。
- #808：合并main时仅workbook顶部并行记录冲突，逐项保留双方；主线增量仅5个交接文档，产品输入未变。合并工作树重新Node31/tsc/Edge13通过，Vite复用#806。未启动Android模拟器，因本轮无Android改动。
- Windows/protocol共200受控文件，按路径排序，以路径和各文件SHA256二进制摘要串联再SHA256：`bab3fb06b1353a549ff6b19f88fc2faf44b2e016e0ffd3232e1073caada97365`。主线合入后核对同一输入；构建不是原生菜单/真实通知验收。
- 入口：windows下npm test；node node_modules/typescript/bin/tsc --noEmit；Vite build到独立目录；隔离Vite端口1437与独立cacheDir，scripts/check-notification-center.mjs指向tests/notification-center-preview.html。现有Playwright运行时与Edge复用，无安装。

## 第二阶段与清理

真实系统菜单、托盘恢复、实际软件来信及DPI/多屏待唯一清单RD-065集中验收。未执行原生EXE重建/安装、手机联调或系统菜单视觉验收。

Vite/Edge测试已停止，#807/#808资源清理后释放。48文件652364逻辑字节的自有构建/原始截图/测试报告/Vite缓存已删除；本worktree的node_modules junction仅解除自身，共享目标保持。原始证据不再可用，复跑按源码/配方重新生成。

#811将固定候选`4cd7f9b88f0b9f6a251fed3ceaecf4d745942198`从`81c3f6504f867ca61737700d75d05c2df4ae126f`快进main，合后main指针/干净状态及上述200输入摘要一致并释放；#810仅因补全申请中的SHA撤回重领，无Git变动。管理worktree已归档，archived_worktree附件、磁盘路径不存在及Git登记移除均确认；Git分支/快照与共享依赖保留。#812只更新本记录、HANDOFF和workbook作文字收尾，不增加功能测试范围，不推送。
