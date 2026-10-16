# 三分支顺序整合收尾（2026-10-16）

三支均已同步当时最新 main、保留双方历史、解决冲突、按 FIFO 复验后快进合入。最后运行候选为 `faab4b1910eb9a11de0de6b1dcd16462841f5cc9`；后续 #347 仅文档收尾，不改变已验证运行输入。

| 分支 | 实现提交 | 合入票与候选 | 第一阶段证据 |
| --- | --- | --- | --- |
| feature-isolation | 0026831 | #334 / b3c2770 | #328 Android core98、两APK、lint0；#330 前端15、Rust5+103、API36基础7及实际TLS桥设备1/宿主1 |
| island-slim | b211801 | #338 / 59ccd77 | #336 core98、两APK、lint0、几何边线14、12组Bitmap及四边触区/展开/草稿实测 |
| receive-file-location | cf63990 | #345 / faab4b1 | #342 前端15、Rust5+107、Edge组件交互/宽窄屏/焦点；Android141输入原始SHA与main #339相同，明确复用其core98/两APK/lint0/UI24及范围内#337 TLS证据 |

主线合入后分别核对324、324、327份实际输入，checkout行尾差异及首次核对纠正保存在对应main-merge回执。第三支期间main另有手机布局提交，已再次同步并复验；#344因main纯文档前进未执行合入，释放后同步，327运行输入未变，重新取#345。失败、中断及环境修正详见各专项记录，不将早期失败算作通过。

限定依赖边界复核通过；功能隔离采用main现行4096字节分页及500ms生命周期策略，保留已有通知/音频/投屏能力；收件定位读取实际已完成任务路径，系统Shell操作交给blocking worker。没有操作通知同步任务、工作区或产物，没有推送、部署或替换日常两端，没有操作真实手机。

第一阶段已通过；第二阶段仍按唯一清单 `Real_Device_Pending.md` 集中验收：RD-044/045相关会话、RD-046后台胶囊子范围、RD-042原生Explorer/真实收件/DPI/多屏/网络目录等。模拟器截图、浏览器夹具及构建不能替代这些验收。

## Worktree与清理

三个原工作区 `C:/Users/jacky/.codex/worktrees/{feature-isolation,island-slim,receive-file-location}/LinkOS` 均干净且HEAD已被main包含。逐一调用管理接管工具均返回 `This worktree is owned by another task.`，无法取得本聊天归档附件；因此目录与Git登记仍保留，未绕过管理工具删除。后续须由所属聊天归档，或平台允许转接后归档；没有未合入代码等待处理。

#346确认本轮独占缓存无运行进程/无重解析点，按核验过的绝对路径清理8个目标、10227个文件、6,351,439,882字节（约5.92 GiB逻辑大小）；D盘实测可用空间增加5,877,911,552字节（约5.47 GiB）。保留161份证据/产物的SHA全部未变。仅删除本轮Cargo/Android/Gradle中间缓存和桥接测试身份；共享工具、其他任务与通知产物未动。

稳定证据根均在 `D:/tool/LinkOS/.builds/`：

- `integrate-feature-isolation-20261016`：source/verification/main-merge回执、日志/桥接结果；APK和调试EXE位于delivery，core XML位于core-results，lint XML在根目录。
- `integrate-island-slim-20261016`：source/verification/main-merge回执、截图/Bitmap；两APK位于delivery，core XML位于core-results，lint XML在根目录。
- `integrate-receive-location-20261016`：#340/#342验证、android-reuse-339、main-merge-345、浏览器结果/截图、delivery/linkos.exe，以及cleanup-plan-346/preserved-before-346/cleanup-receipt-346.json。

历史脚本中的android、gradle-project、cargo-target等输出路径已清理，复跑需在隔离工作区重新构建取号。保留APK是各票当时精确产物，前两支APK不包含后来手机布局，不能当作最新main的完整发布组合安装。后续真实验收从当前main构建匹配两端；本轮未发布。

专项记录：[功能隔离](Feature_Isolation_Integration_2026-10-16.md)、[胶囊](Island_Slim_Integration_2026-10-16.md)、[收件位置](Receive_Location_Integration_2026-10-16.md)。
