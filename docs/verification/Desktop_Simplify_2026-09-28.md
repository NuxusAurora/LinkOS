# 电脑端内容精简 · 2026-09-28

## 版本与范围

- 基线 main `3e07561583fc3b6a409404dab177ff78946ea743`，实现 `0d2f8630c726a60dc684247c3e7d7f38de6f9ca4`；分支 `codex/desktop-simplify`，工作区 `C:/Users/jacky/.codex/worktrees/desktop-simplify/New project 7`。
- 删除侧栏口号、顶部英文标签、Sprint标记、页脚宣传句及发现/连接编号。压缩聊天空态、附件按钮、连接和收件提示，保留权限/错误、二维码时效、断线重发、名称字节上限和最近文件检索范围。
- 删除空壳样式，导航改为有间距的纵向列表；聊天区使用移除顶部/页脚后释放的高度。
- 六个被改源码按路径和逐文件SHA256合成摘要 `05c264cb948a804d561131a0a1a8173ac9875c20b74dac91e4fbf3e068a3ff17`。测试期间没有修改运行源码，提交内容与预览一致。

## 检查与证据

- FIFO #35，owner `desktop-simplify-20260928`；完成后 passed 释放，仅代表登记的前端回归和浏览器预览范围。
- `rtk proxy npm.cmd test`：2 passed / 0 failed。`rtk proxy npm.cmd run build`：TypeScript与Vite成功，输出本工作区 `windows/dist`。`git diff --check`通过。
- 内置 Chromium 浏览器，Vite `127.0.0.1:1486`，默认1280×720；实际查看聊天、连接截图，导航/按钮可见，口号及装饰标签已删除。
- 通过真实页面操作检查聊天→连接设备→聊天，草稿“简洁版草稿 123”保留；文件与接收设置、附近可见展开/收起，aria-expanded同步。没有注入模拟设备。
- 520×800响应式视口：聊天及展开连接页 document scrollWidth/clientWidth 均505/505，无横向溢出。窄宽截图被浏览器捕获缩放，不能作为精细字体/DPI视觉验收；原生显示另测。
- 浏览器error日志为空；截图在忽略目录 `artifacts/desktop-simplify/chat.png`、`connection.png`、`narrow-chat.png`。预览标签关闭，viewport恢复，Vite退出，1486无监听。
- 本轮未修改Android或Rust，没有运行Android模拟器、Rust回归或构建/启动新EXE；本机主线已有客户端PID25172运行，保留原进程。浏览器不是Windows虚拟机或原生WebView2，不以此宣称原生/真机通过。

## 设计与边界复查

- 读取avoid-ai-design及catalog/aesthetic references，使用克制的中性色、单一蓝色操作强调、系统字体、左对齐层级；本轮按用户明确简洁方向做局部删除，未换字体或引入依赖。
- ios-hig-design应用于标题层级、可访问名称及操作触区；widgetkit及advanced参考应用于设备区/共享聊天浮窗的精简信息；activitykit及patterns参考用于保留真实连接状态、读取失败状态和二维码倒计时。未引入Apple API。
- 结构复查通过：main只组合页面，chat/pairing/transfer仍消费既有快照与命令；DOM ID、事件、轮询/清理、认证和存储不变。配对detail只去掉重复endpoint拼接，各通道地址仍原位可见。无新增共享状态或反向依赖。

## 交付边界

前端回归与浏览器预览完成；原生Windows界面/悬浮展开、真实二维码和在线状态、附件选择/收发、DPI/读屏仍未测，见唯一清单RD-032。主线checkout有原客户端运行依赖，保留独立分支，不合入main、不推送，不替换正在运行的EXE。

## 2026-09-29 main集成复验

- 合并main `8a052b4dcda9799a39c8962df71d14b5fa69cca9`，实现合并提交 `4d78dac`。HANDOFF/RUNBOOK两处内容冲突逐段保留双方记录；main的应用内蓝圈占用RD-029，本功能调整为RD-032并同步引用。
- 第一阶段FIFO #43：前端2/2通过，tsc/Vite成功；没有源码冲突。`git diff HEAD -- windows`在合并提交前为空，桌面与#35同源，复用其浏览器/草稿/折叠证据；`git diff main -- android protocol scripts`为空，Android复用main的#34 API36/17项仪器证据。两端没有协议或调用链交叉改动。
- 测试进程均退出，未启动新服务/设备操作，#43 passed释放后立即提交合并。原生EXE未重建、未安装；RD-032仍待用户集中真机测试。

- 后续同步main纯规则提交956ab10，HANDOFF逐段保留两项记录；运行源码/协议/构建配置与#43完全一致，只做文档静态核对，复用已有测试证据。后续合入按新规则另取绑定完整SHA的合入票。

## 最终交叉集成 · 2026-09-29

- #47取得资格时main已前进d77cdf6，not-run释放，未覆盖main。在设计分支逐项融合main：删除附近广播/空态，保留新电脑名称设置、通道恢复、按需二维码、设备详情；保留本轮短文案、导航间距/小标题/窄窗高度；二维码短倒计时附勿分享。
- 最终实现f00a5d4，FIFO #51前端2/2、tsc/Vite通过；浏览器1280×720截图connection51.png已查看，连接设置开关、文件折叠及切页草稿merge51 draft通过，520×800聊天/连接展开均505/505无横溢，error日志为空。未注入在线设备。结束关闭浏览器、恢复viewport、Vite退出且1486无监听。
- Android/protocol/scripts/Rust与d77cdf6无差异，复用主线#44模拟器17项/core44及#33后端证据。前端重新预览以本条替代#35旧连接页；真实连接/二维码到期/附件及原生浮窗仍未测。
- main后续926217d仅追加手机端合入文档，逐段保留双方HANDOFF；运行源码与#51一致，静态diff检查通过。电脑端待测项调整为RD-032，保留RD-030自动连接与RD-029蓝圈记录。

## 多实例最终集成复验

- 2026-09-29 最终同步 main c23dc43（多实例），实现提交 fdee101。FIFO #55 前端 2/2 与 tsc/Vite 通过；前端与 #51 完全同源，复用其浏览器视觉/折叠/草稿证据；Android、Rust、协议和脚本与 main c23dc43 同源，复用 #50 自动回归与 AVD 证据。进程退出后已释放票。RD-032 待用户集中真机测试，未重建/部署原生客户端。

## main 合入结果

- FIFO 合入票 #56 已将 main 从 c23dc43b389344706c6c198c0be3e271e600f209 快进至 17d9cdfb5c5ae3467f33dfdca65fcfc8b1dd924c；核对 HEAD 精确一致、工作区干净且无 LinkOS 进程，已 passed 释放。#57 仅补记本文与专项验证文档，不改变运行源码。前端 #55、浏览器 #51、同源后端/Android #50 证据有效；原生界面与真实收发 RD-032 仍待用户集中真机测试。未推送、未部署。下方旧候选/未合入描述为历史状态。
