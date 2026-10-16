# 收件位置快捷入口同步复验（2026-10-16）

当前最终同步实现 `cf639907998ae3057257708ff311a07612c570ca`，已包含最新main `e89108dd199ff1ebf46375de18e5bd2621d09c72` 的手机设备布局；#342最终复验通过。下方#340及7c85a80为本轮第一次稳定候选历史。

从最新main `59ccd7748f58a2eac5f33ca86e85e71e87a5c18b`（含本轮前两支）合并到receive-file-location；实现合并提交 `7c85a802f19ef9143f21e63a41bfeca5e51c83ef`。保留双方历史，未rebase/覆盖main。通知源码、契约、设置、原工作区和产物未操作。

## 冲突和边界

- Cargo的windows功能项逐项取并集：保留main的UI_Notifications/Data_Xml_Dom等，增加系统COM/Shell/Common定位接口，无依赖版本升级。
- 保留main Business Hub和独立I/O worker、可选配置错误状态；transfer_open_location从Business.files只读取指定device/id的已完成收件实际location，再将系统Shell操作交给blocking worker，不重新获得Sessions总锁。
- Hub新增received_location，未完成/发送/无路径/失效及跨设备任务拒绝。修改收件默认目录不会改变既有完成任务的保存位置。文件必须为实际绝对文件路径；系统适配处理DOS/UNC与路径分隔符，不拼接命令行、不执行接收文件。
- UI只在已完成收件且有路径时显示“打开文件位置”，Alt+O与Enter沿用用户明确操作；重复/修饰键/忙/确认框及卸载监听清理按原组件处理。错误保留短提示，没有新增介绍或假在线设备。

限定解耦复查通过：UI→typed command→Hub只读路径→local_files/windows_paths系统边界；Hub不依赖UI或Shell，OS调用不持会话/Hub锁。文件I/O取消回滚测试与位置策略测试均保留。应用既有风格局部审查使用ios-hig-design/avoid-ai-design，紧凑完成卡片按widgetkit保留44px触区/宽度适配、按activitykit保留真实终态/减少动效和焦点停留，不新增Apple API或动效。

## 第一阶段 FIFO #340 passed

证据稳定根 `D:/tool/LinkOS/.builds/integrate-receive-location-20261016`；运行入口先核对票号、owner、active/ready。325份非Markdown源输入在前后原始SHA完全一致。

- npm test15及TypeScript/Vite构建成功。
- cargo test --offline：库5、主程序107通过、10项专用设备/原生测试默认忽略；包含真实TLS撤销/关闭、blocked writer/I/O、可选配置及新增位置策略/路径转换/系统适配错误回归。cargo build调试EXE成功，保存delivery/linkos.exe及SHA回执，未替换日常EXE。
- 使用当前运行时Node Playwright + 已安装Edge headless，将本工作区实际transfer.ts转译后装入隔离HTML夹具；仅mock Tauri命令与专用完成收件数据，不加入正式应用。实际点击、Alt+O、Enter均携带正确device/id；移走/删除错误显示，所有非完成阶段/发送/无路径隐藏；900/320px无横向溢出、按钮至少44px、减少动效transition为0、终态8.5秒后聚焦按钮仍可用。wide/narrow截图已查看。browser-result.json保留逐项结果。
- 老Python Playwright工具只读导入检查发现greenlet二进制与当前Python不匹配，未运行旧浏览器脚本、未安装依赖；改用已配置当前Node运行时的Playwright，测试生产组件与原场景不变。
- 相对main的Android和协议Git差异为空，复用#336同源core98/两APK/lint0与官方API36几何/交互及#330同源会话链路证据；本轮不再重复Android构建或设备操作。
- 浏览器及编译/测试进程已结束；本轮task-cache已按绝对路径/无重解析点核对清理。复用的是同一当前聊天第一支独占Cargo缓存，复用前已将第一支调试EXE保存delivery/linkos.exe；没有覆盖其他任务或日常产物。未操作真实手机、系统资源管理器选中、剪贴板或真实联系人。

第二阶段RD-042按7c85a80版本待用户集中真机测试：原生Explorer确实选中收到的文件、真实手机收件、文件移动/删除/网络目录与DPI/多屏仍未验收。浏览器夹具不证明原生Shell动作成功，也不证明完整正式页面的全部视觉。

## 前两支当前状态与剩余清理

feature-isolation已由#334固定候选b3c2770快进main；island-slim已由#338固定候选59ccd77快进main。主线分别核对324份输入，行尾差异和第一支末尾空行规范化见各稳定证据根main-merge回执。第二支主线核对仅2份checkout行尾转换，运行内容一致。

两支worktree均干净；attach_worktree分别返回“This worktree is owned by another task.”，当前聊天没有管理归档附件。未绕过管理工具删除目录或Git元数据；待所属聊天管理归档/平台允许转接。它们不是未提交开发；新证据和当前APK/调试EXE已在稳定D盘。第三支合入后同样检查归档资格；本任务独占编译缓存待全部复用结束再回收，保留APK/EXE及证据。没有推送或部署。

## 最新main同步与最终复验 #342

#340释放、实现/文档提交后，main由其他任务前进至e89108d（手机布局，已含本轮前两支）。在原分支再次merge --no-commit --no-ff；只有HANDOFF/RUNBOOK/真机清单三份文档冲突，保留双方最新记录，无源码冲突。相对第一次候选Windows原始输入完全相同，Android/协议与最新main Git树相同；保留main既有通知设置页面组合，不作额外通知修改。

重新取号#342后，前端15/tsc+Vite、Rust库5/主程序107（10专用忽略）、Edge实际组件全部场景再次通过。327份非Markdown输入前后SHA相同。调试EXE复用#340相同Windows输入的已验产物；本次没有变化的Windows功能不反复重建。

对main已提交#339的source-339.json全部141份Android输入与当前候选逐项核对，原始SHA全部相同（0行尾例外）；检查verification-339.json，复用其core98、两APK、lint0错误/25警告、UI24及明确复用的#337实际TLS设备1/宿主1。该链路的会话/传输既有行为未被本分支新只读位置查询改变；Windows完整Rust回归另已重跑。相关证明保存在android-reuse-339.json与verification-342.json，不将外部任务的测试称为本聊天重新执行。没有追加虚拟机或真机操作。

#342结束前浏览器/测试进程结束，临时profile清理；随后立即提交合并实现cf63990。本次复验候选包含新main，真机RD-042的当前版本以cf63990及最终文档候选为准，第一阶段/第二阶段范围不扩大。

合入票#344轮到时，main再次前进至abd3834（手机布局归档/清理，全部7份差异均Markdown）。未更新main，not-run释放后在本分支merge该最新main；无冲突，327份运行输入与#342原始SHA仍完全一致。只做文档静态核对后提交此纯文档同步，复用#342业务证据，再领新的固定候选合入票。

## 最终合入与缓存收尾

#345已将固定候选faab4b1910eb9a11de0de6b1dcd16462841f5cc9从abd3834快进main；实际327输入一致（5份仅checkout行尾），main干净。第三支管理接管同样因属于其他任务被拒，三个工作区均保留。#346已完成本轮独占中间缓存清理，保留产物迁移至delivery/core-results及根目录lint XML；旧输出目录已删除。清理数字、稳定路径及归档限制统一见[最终收尾](Sequential_Branch_Integration_2026-10-16.md)。没有推送或部署。
