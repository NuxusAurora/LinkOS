# Workbook

## task: build-install-20261011

- 负责人：本聊天主代理；开始/更新：2026-10-11T05:04:31-07:00。
- 状态：#196已失败释放，准备重新取号；用户要求“构建exe并给手机安装”。更新：2026-10-11T05:12:38-07:00。
- 正在做：从main6212b1f的既有源码构建固定Windows EXE及Android APK，覆盖安装USB华为PLA-AL10（3EV0225618004634），核对产物、签名和实际启动。
- 涉及范围：不改源码/依赖；workbook、HANDOFF、RUNBOOK、docs/verification/Build_Install_2026-10-11.md和开发工具指导的当前交付证据。
- 共享资源：固定D:/tool/LinkOS/.builds/phone-peripherals/cargo-target、windows/dist、android/app/build及core/build、.tools/gradle-home；固定旧客户端PID25320由原构建脚本精确路径停止/备份/替换/恢复，手机install -r保留数据；所有共享操作FIFO串行。
- 独立缓存区：D:/tool/LinkOS/.builds/build-install-20261011/task-cache；持久日志/产物/命令副本保存D:/tool/LinkOS/artifacts/build-install-20261011。
- 当前改动/影响：#195仅文档登记；#196编译末尾固定EXE被新启动PID43372占用，恢复Copy-Item也被锁住，三个旧文件哈希均保持原值，备份与失败日志保留；不改构建源码，重新取号后按原入口重试。手机已重新连接并授权；构建/安装不等于功能或视觉验收，RD待测状态保持。
- 协作提示：构建/安装票申请后冻结本轮源码；保留原产物记录、可信数据及其他worktree，不推送。

2026-10-11用户单项手机APK安装已完成，FIFO #193安装/启动及设备APK哈希核对通过，#194仅文档收尾；状态与限制见docs/verification/Phone_APK_Install_2026-10-11.md。手机应用留运行，无测试宿主/reverse/临时缓存，无新增功能验收结论。

2026-10-08目录预算/内部外设页修复69f887c，第一阶段#190完成、同源#189回归复用，FIFO #191候选14b4dee已合入main；#192仅文档收尾。状态与保留项见HANDOFF、docs/verification/Peripheral_Session_Fixes_2026-10-08.md及唯一RD-036–038待测清单。

2026-10-08任务AVD/宿主/Java/端口/reverse及QR/私有身份已清理，专属task-cache已清理；新APK、命令副本/截图/日志留设计worktree artifacts/peripheral-session-fixes，独立cargo-target保留作构建产物及复跑依赖。当轮正式EXE/真手机未更新，历史#170/#171和2026-10-07证据/产物保留。不推送。
