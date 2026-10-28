# LinkOS 软总线核心首版（2026-10-28）

## 已完成

基线 main `8fcb023f85917b6caeb09e7bacfb0deb50d261f2`，独立 `codex/softbus-core`，工作区 `C:/Users/jacky/.codex/worktrees/softbus-core/LinkOS`。用户选择本应用自动选路与断线恢复，复用原Wi-Fi/RFCOMM通信。设计与所有权见 `docs/plans/SoftBus_Core.md`，后续更新入口为 `.agents/skills/linkos-feature-maintenance/references/softbus-core.md`。

SoftBusCore集中候选排序、近期打不开地址30秒降序、每设备5/10/20/30秒退避及最多每秒一次网络提前唤醒。PairingController使用原信任/认证、单会话、代次与业务扩展。成功认证的路由在断线后仍可优先重连；自动循环不抢占已建立会话。Android网络监听加入IP属性变化提示。原线上消息/公钥/Room/Windows listener实现保持兼容，仅在pairing-v1的routing文字补充本地策略。

## 第一阶段证据

- #1273：初轮core两项失败，已关闭为failed。根因一是已认证蓝牙掉线被当作未成功打开的地址降序，根因二是原测试假设改设置后等5秒，与本轮显式设置立即唤醒不符。修正前者的分类，后者增加立即一次/5秒后一次的明确断言。初次模拟器启动附加了不支持的`-no-clipboard-share`而退出，按本机实际参数移除后启动；不计为功能通过。原生测试未在此票执行。
- #1274：冻结8项源码/协议输入，实际字节SHA集合摘要 `8a1495e2f745df11cc75372610d6270d2680541fe194d083aea6e6a242c088a4`，测试后逐项核对一致。core **196 tests / 0 failures / 0 errors / 0 skipped**，覆盖新核心4项、控制器2项，以及既有自动连接/暂停/生命周期/认证阻止/不确定auth/撤销/多设备与双通道回归。
- 同票离线Gradle命令：设置`JAVA_HOME=D:/tool/LinkOS/.tools/java/jdk-21.0.12.1+1`、`GRADLE_USER_HOME=D:/tool/LinkOS/.tools/gradle-home`、SDK为`%LOCALAPPDATA%/Android/Sdk`，在本worktree的android目录运行`gradlew.bat :core:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon --console=plain`。退出0，BUILD SUCCESSFUL；lint 0 error、56 warning、6 hint，未批量修复既有警告。共享依赖仅在全局票下使用，可变输出在本worktree/android各build及.gradle。
- 官方`LinkOS_API36`，Android16/API36 AOSP x86_64，明确`emulator-5580`，headless/swiftshader、无快照读写。实际boot完成后安装本轮双APK，四类`SoftBusDeviceTest,PinnedTrustDeviceTest,TransportFailureDeviceTest,TrustMigrationDeviceTest`得到 **OK (7 tests)**。新增原生用例验证调度唤醒、取消尚未完成的open及暂停后不恢复；其余覆盖pin/错误分类/Room迁移。这是调度与适配验证，不是实体蓝牙/真实电脑联调。
- debug APK SHA256 `27337c303d37b684daad46f762e1f0fa1f6bd40452ac673a71b113b8f7e95ab2`；test APK `5bc02d575f3bd1892aedbb065c2ba24d73620c431deb86a74f40c53dd86c3c85`。不修改版本号，不作为正式发布包。
- 构建退出后停止本票AVD内App、关闭自有模拟器并核对qemu/Gradle退出，票已释放。无新端口映射、桌面操作、日常安装、真实蓝牙或手机ADB操作。

## 限定解耦复查

**通过**：读取最终diff及PairingController自动循环/显式重试/策略切换/解绑/认证失败/清理直接调用链。纯核心只依赖core的PairingTarget与TransportPolicy，无Android、UI、Socket或存储反向依赖；时钟由构造参数注入，控制器仍唯一修改信任、单会话和安全阻止。网络适配只发提示，不清除暂停/认证失败，不自行开连接。核心每设备状态在成功、显式重试及设备遗忘时清理；调度使用原scope与取消代次，新测试验证取消与不抢占。既有业务扩展断开调用与控制器已有耦合保持，未扩大重构。

## 下一步与限制

真实手机热点/同网络换IP、电脑重启、真实蓝牙回退、OEM后台与原业务恢复由唯一真机清单集中验收。文件断点续传、消息重发去重、多路聚合、已连接无损切换均未实现；中断文件须按原入口重新发起，投屏/采集仍遵守原系统确认。发凭据后不确定、身份/协议/存储/未知错误仍停止自动恢复。

初次交付时main含其他任务未提交workbook记录，按规则不stash、不代提交或覆盖；本轮提交及真机登记后保留独立分支，main干净可用后另领合入票。无Git推送或发布。本轮无产品UI改动，不作视觉/音频验收主张。

实现提交 da28b92477b88a077e65d8ef046f9f362b871a0d，实体统一RD-111；后续文档提交不改变已测试运行内容。main原有hotspot-clipboard任务登记仍未提交，合入前提不满足，未修改main。

清理：本任务5598文件、169152700逻辑字节的APK/测试报告/原始日志/构建中间件及任务缓存已删除（worktree/android/core/build、app/build、.gradle、.kotlin以及D:/tool/LinkOS/.builds/softbus-core-20261028均核实不存在），原始资料不可再读取；仅保留本记录、摘要与源码/可复跑用例。共享Gradle/JDK/SDK保持，未删除其他任务资源。原main登记阻塞已按用户授权解决；合入后管理归档工具返回primary checkout cannot be removed，保留干净源码worktree，无活动票或进程。

## 2026-10-28 合入续办

用户明确要求解决未提交登记并提交。#1275只提交main原有workbook两条登记，保留hotspot-clipboard待诊断事实，得到975e194f03879511bc6cf938bc8b575bbec32713。设计分支按merge --no-commit --no-ff main保留双方历史，无冲突；静态核对相对已验收d2d1b07的全部变更仅workbook.md，运行代码/协议/构建输入逐项Git对象一致，#1274第一阶段与限定解耦证据沿用，无重复构建。下一步另领main固定候选快进票；真机RD-111状态保持待集中，无推送/安装/发布。

最终合入：#1276以git merge --ff-only固定候选9b235d6a24d335948b930e59c27d7694322b82cc，main由975e194快进且工作区干净。合入后核对实际main的运行树与已验收d2d1b07一致，变化仅文档，沿用#1274实际证据。#1277仅五文档静态收尾、清理本任务活动登记并保留hotspot-clipboard待诊断内容，不宣称剪贴板故障修复。管理归档因本聊天primary保护拒绝，未绕过工具删除；所有无依赖构建/包/原始资料已清理，无安装、发布或Git推送。

2026-10-28后续0.2.30收尾：原softbus管理worktree现已成功归档、Git登记移除，源码由main及可恢复快照保存；原路径仅留被进程占用的空目录，非源码/构建缓存，未强制删除。原primary保护保留说明为当时状态，现以此条及Release_0.2.30_2026-10-28为准。
