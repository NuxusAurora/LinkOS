# 自动连接与界面精简验证

## 最终合入（2026-09-29）

第一阶段#44后main新增纯规则提交956ab10。保留双方文档合并为d77cdf6，核对android/windows/protocol/scripts相对已测4b02767无差异，静态检查通过，复用#44与Windows#33。此前一次ff因其他任务正在编辑main文档被Git拒绝，未覆盖其工作。

单独取得FIFO #46（active/ready=true），固定候选`d77cdf63e4bb92e49d12792fc8cf20d243934c47`，重查main干净、无EXE、包含最新main后执行`git merge --ff-only d77cdf63e4bb92e49d12792fc8cf20d243934c47`。main从`956ab1027c7a259a52d7d91c57422803946af713`快进到该候选；HEAD一致且工作区干净，Git操作结束并passed释放。#49只维护本记录与HANDOFF，业务源码不变，无新增运行/真机通过声明，未推送。设计worktree及忽略的产物证据保留。

## 候选与范围

- 工作树 `C:/Users/jacky/.codex/worktrees/simplify-connection/New project 7`，分支codex/simplify-connection；基线main dd98a9503cfc42ffe5c4e016d6629793347ca6a3。
- 计划与边界：`docs/plans/Simplify_Connection.md`；维护入口automatic-connection.md。没有修改身份、线协议或信任存储schema；BLE独立扫描/广播运行入口移除，RFCOMM数据通道保留。
- 使用主checkout便携Java21、Gradle/Cargo缓存，产物隔离在本worktree。实际封装脚本（忽略）artifacts/simplify/build.ps1，Gradle以`--no-daemon -Pkotlin.compiler.execution.strategy=in-process`运行；Windows CARGO_TARGET_DIR为本worktree/windows/src-tauri/target。

## 第一轮 #31（失败，不能作为最终通过）

- AndroidCheck退出0：core44通过，包含PairingController20项（新增自动连接8项），APK与lint完成。WindowsCheck退出0：前端2通过，Rust20通过/2手工host忽略；WindowsBuild正式EXE完成。AndroidTestBuild完成。
- API36/Android16官方LinkOS_API36，目标emulator-5580。两APK安装Success。首次仪器命令误写IslandBorderMotionDeviceTest，实际类为IslandBorderDeviceTest；另一个失败为冷启动时15秒前旧5秒等待里无障碍树为空，System.out记录Missing消息输入空树。
- 改正类名再跑15项：14通过，ModuleNavigation在点击收起设置后立即断言旧无障碍树失败。已查对应源码line35；本轮结束后修正为先等待“连接设置”重新出现，并将节点等待从5秒增至15秒。没有将失败冒充通过。
- 实际竖屏浅色聊天/连接已查看截图，确认附近列表、长说明和装饰文案移除；随后进一步去掉空设备时“等待设备连接”和“未绑定电脑”的重复状态，需下一轮复验。
- 源集合（tracked android/windows/protocol/scripts存续文件+新connection_settings.rs；路径LF及原始字节逐项SHA256）7b0e03bc7369de7287f75bb6bec6f57eeaf250c0c8c7f4ad18994f7c1f19c6fc。下一轮测试/界面/Windows cfg(test)改动使此摘要失效。
- 日志与截图：artifacts/simplify/{android-check,android-test-build,windows-check,windows-build,instrument,instrument-retry,instrument-diagnostic}.log及chat/connection.png；均忽略不提交。构建/仪器均结束，无测试host；临时/sdcard/simplify*文件清理，未改旋转/主题/权限/信任。#31 failed释放。

## 最终第一阶段

FIFO #33 第一阶段通过。AndroidCheck/core44通过（PairingController20，其中新增8项）；APK/lint完成，lint 0 errors/21 warnings/2 hints。WindowsCheck前端2、Rust20通过/2个手工host ignored，release EXE构建成功。AndroidTestBuild成功、两个APK安装Success；API36/Android16的emulator-5580执行ModuleNavigationDeviceTest、IslandGeometryDeviceTest、IslandBorderDeviceTest，OK (15 tests)，8.179秒。

日志保存在artifacts/simplify/{android-check-33,android-test-build-33,windows-check-33,windows-build-33,instrument-33}.log。源集合SHA256：4c146b76ee2029ca711a6d4dea469e9a83bb817ca6c7a929062f38b2b5ab9828；APK：71b6defecf04309bd35b4a02054c20ad9fa161f0a9b2e415b1de4cef94607dd2；test APK：f868966fd6b160b7e533c43a933c537bb814f60a9470dd888676f20b3e6ed7e1；EXE：ba444a9bd82656dd008b0c1a2dff1cb7a80ad300e11f43c43f54a7402eed116a。

实际查看手机竖屏浅色连接/设置、横屏深色聊天/设置截图；连接页仅保留绑定、必要状态与设置，附近列表及装饰文案消失。横屏设置需要滚动；既有左侧悬浮胶囊可覆盖局部标签，本轮未修改胶囊布局。浏览器正常宽度预览聊天/连接/设置、切页保留草稿通过，无控制台错误；560px DOM无水平溢出，但工具截图缩放异常，窄屏视觉不声称通过。未启动原生候选EXE，因主checkout客户端仍在运行。

实际应用avoid-ai-design去除宣传段落/重复状态；ios-hig-design将主操作与次要设置分层；widgetkit将设备详情按需展开、保留明确空态；activitykit保持连接状态由快照驱动，不从动画推导状态；transitions-dev用于设置展开的可访问状态与reduced-motion处理。没有引入Apple平台API。

清理：构建/仪器进程结束，Vite 1429已停止、浏览器预览关闭，临时sdcard文件与测试APK移除；reverse/crash日志为空。旋转设置恢复accelerometer_rotation=1/user_rotation=0，夜间no；未操作真实手机、未修改信任。主checkout PID25172保留，不属于本轮清理范围。

## 第二阶段与限制

## 2026-09-29 main集成复验

用户要求合入；main `8a052b4`无未提交文件且原EXE占用已解除。以merge --no-commit --no-ff保留双方历史，逐块合并HANDOFF/RUNBOOK/真机清单；自动连接条目从RD-029改RD-030，主线蓝圈RD-029不变。MainActivity自动合并后核对自动连接生命周期和ConnectionIsland入口均保留，UI仅消费快照，连接核心不依赖UI。

FIFO #44在官方LinkOS_API36 / emulator-5580 (Android16/API36)复验：AndroidCheck/core44无失败、APK与lint成功；AndroidTestBuild成功；两个APK安装Success，显式am start -W就绪后ModuleNavigation、IslandGeometry、IslandBorder、InAppIsland合计OK(17 tests)，10.979秒。初次串行包装因脚本切换目录漏启动第二个构建，已从worktree正确目录单独执行成功；没有源码修改。日志artifacts/simplify/*-44.log，截图merge-44.png已实际查看，主线蓝圈和精简聊天同时可见（第一次截到启动屏，等待后重截）。Windows/protocol相对#33未变，复用其回归/构建证据。

集成源码集合SHA256 `1a3e5b7431e965c4078fe77616406c1cc46e29263f1f64b190be0b65e4814a04`；APK `62dbdc6795e4811299d6aec016eb553a2f6992b0896c88ade28fe5969a00a2c6`。清理测试APK、临时截图、app进程，无reverse/crash或Java/EXE占用，未改变旋转/主题/权限/信任，#44 passed释放后提交集成 `4b02767`。真实射频与厂商后台仍未测；RD-029/030使用本集成APK复验。

真实射频靠近/远离、蓝牙系统配对、厂商后台、Wi-Fi换网和双端重启需用户集中真机验收。自动策略基于已保存通道可达性；不是距离测量，未实现mDNS。Windows启动时没有地址/蓝牙不可用需要设置重开；手机没有蓝牙备用地址且Wi-Fi改变需要更新地址。

06:18检查存在主checkout release/linkos.exe PID25172（归属未认定），不终止也不覆盖；后续桌面预览优先独立浏览器，不把其视为原生启动恢复已测。
