# 悬浮面板移除品牌标题（2026-10-28）

- 请求：移除用户截图中占用空间的LinkOS标题，收起独占标题行，保留通知/聊天/外观、收起和空白拖动。
- 基线：main `e7cc7670fe0fb863729c67764f4a4a919efa8d3d`；分支`codex/floating-header`，独立工作区`C:/Users/jacky/.codex/worktrees/floating-header/LinkOS`。
- 范围：仅`windows/floating.html`与`windows/src/floating.css`呈现；无原生/Rust/Android、协议、持久化、权限或业务状态变更。
- 解耦前置约定及复核：原`floating.ts`仍独占tab/mode、原生命令与清理；保留原DOM ID，拖动只在空白区，标签和收起按钮不触发拖动；最终diff与直接事件调用链静态核对通过。无新增外部依赖或资源生命周期。
- 设计：已实际读取ios-hig-design、widgetkit及预览参考、avoid-ai-design及目录/方向参考；app-component局部处理，沿用系统字族/语义色/选中下划线；移除品牌标题行、关闭44px、窄屏收缩标签间距。Apple平台API/评分不适用Windows。
- 实现提交：`18e8190c74e04f9d271c4782eb644f1bb197362c`；含两界面文件、通知维护指导与既有center回归的选择器/初始化等待修正。
- 静态/构建：#1313前端38测试、tsc --noEmit、完整Vite前端构建通过。仅HTML/CSS呈现变更，未重建原生EXE或Android；构建不作为原生验收。
- 第一阶段：#1315通过center15、replies6、appearance6和badge12配置（81/96px、3个DPR、浅深）；复用#1313相同源码构建。六组顶栏覆盖380×600/14px/100%浅深、320×420/22px/150%浅深、320×420/12px/50%、640×900/22px/150%，含未读99+、键盘换页、空白拖动仅发一次命令、标签/收起不发拖动命令。默认顶栏53px，大字59px，最窄大字未读状态拖动区仍31.17px、关闭44px。#1316补查稳定帧纵向位置：header top均7px，主容器和body滚动为0；截图已实际查看。Windows Edge headless渲染/IPC夹具，无模拟在线产品设备，不声称原生移动或真实消息通过。
- 失败与纠正：#1307临时入口Windows ESM路径缺file URL，未启动测试；#1308临时Vite工作目录错误，38测/tsc过而构建未过；#1313在center旧标题结构断言失败，修为只计header直接收起按钮；#1314 reload仅等待DOM而早于动态初始化，改等通知状态就绪；上述均如实failed释放。#1306/1310/1311/1312为脚本/范围核对撤回，未执行测试；#1311曾误称发布0.2.31已在main，实际仍e7cc767，已撤回纠正。#1315/#1316最终通过，未修改产品来绕过断言。
- 被测输入SHA256：floating.html `594da3918b32894e93aab657bfe747ad9eae0fd744504d8c9802186afe79434c`；floating.css `fc2e7e9688534e8c1607833017e57ea3621787eb3a49b12c9bbbde2404327786`；未变floating.ts `38fe91cdb0346d00ddea9a29eca51733f40f2336741c0cd8a0257799e757850a`。释放前逐项重核一致。
- 复跑：先FIFO，在windows目录npm test、node node_modules/typescript/bin/tsc --noEmit、Vite build；以createServer设独立cacheDir和空闲端口，运行scripts/check-notification-center.mjs、check-floating-appearance.mjs、check-notification-replies.mjs、check-notification-badge.mjs，参数为tests/notification-center-preview.html地址及独立输出。宽/字号/间距矩阵按上项检查顶栏互不覆盖、header位于视口内；截图等待布局稳定帧。原生仍按RD-065。
- 第二阶段：原生WebView、实际DPI/缩放、跨屏拖动、日常客户端观感留RD-065待用户集中测试；本轮未安装日常程序、发布或推送。
- 清理：已核对精确路径、无跟踪内容/重解析点/活动验证进程，删除本工作区`.builds/floating-header`的68文件946267逻辑字节（自有dist、Vite缓存、临时验证脚本、截图/JSON/日志）；原始证据已不可用，按上述配方复建。解除自建node_modules junction，共享`D:/tool/LinkOS/windows/node_modules`存在且保持。
- 合入与收尾：用户随后明确要求“合入”。#1317在main将原有release-031工作登记原样保存为`ee5c7fdcf92d827b35a9c5b7dde5c474d7afdaf5`，仅规范EOF换行，不删除或代做该任务；然后在本设计分支`merge --no-commit --no-ff main`，只合并workbook登记。#1318复核相对已验收860a007仅workbook变化，全部运行输入及三个UI SHA一致、两任务登记完整、无冲突/空白错误，复用#1313/#1315/#1316原范围，没有重复构建或追加实体结论。合并提交`e71e24bb5dfdd36caef032f67848de569054d188`已由#1319固定SHA快进到干净main；合并后完整Git树、UI SHA和main干净状态核对通过，立即释放。#1320只做本文等五份文档收尾并移除本任务活动登记，保留release-031原文；无运行输入变化，无安装/发布/推送。
- 工作区：合入和资源释放后调用Codex归档工具，返回“The task's primary checkout cannot be removed.”；遵从primary保护，仅保留干净源码`C:/Users/jacky/.codex/worktrees/floating-header/LinkOS`，不手工强删。先前68文件/946267逻辑字节自有缓存与依赖junction已清，未因本次合入创建新缓存；活动任务登记已结束。源码提交均已在main，可在工具允许归档时回收。
