# 手动选路保留备用通道（2026-10-28）

基线 main e46d7a6c9c20b5fe6a6b2b965e1cff18bf0f5f66，独立 codex/softbus-auto-bluetooth。用户要求手动选择连接方式不关闭另一通道，保持软总线自动选路。

前置实体诊断：#1289在明确Huawei USB目标读取到手机0.2.30/code33、仅Wi-Fi及后台关闭，电脑API为0.2.30且仅蓝牙；Windows文件属性0.2.9不能代表实际应用版本。#1291按用户要求恢复双端双通道和手机后台，原绑定保持；#1292短停/恢复电脑服务后手机后台约15秒自动蓝牙重连通过。此为原0.2.30配置恢复的单项证据，不作为下述新实现真机通过。#1288未连接未运行，#1290未执行配置检查，票均已释放。

手机选择时只启用目标通道并保留另一路原开关，当前尝试优先目标，临时不可达回退已启用路线；LinkRuntime按控制器实际策略持久化。电脑启动目标监听并保留另一监听，在已认证且协商过能力的会话中发送受限路线请求。Wi-Fi使用请求/回显头，蓝牙使用新增ALPN；旧手机明确不支持，手机明确关闭的目标不被远端启用。状态始终反映实际连接，业务不重放。协议入口 pairing-v1.json、desktop-api-v1.json，维护入口 references/transports.md。

## 验证

- #1293预期红灯：旧实现选蓝牙后将wifi=true改成false。#1294/#1295/#1296定向控制器、debug编译、Rust切换接口及真实TLS协商通过；后续以组合第一阶段为准。
- #1297：Rust bin 274通过、26项桥接/硬件测试忽略；lib10通过。Android core198项零失败，双APK及lint通过。离线便携JDK21/Gradle-home来自D:/tool/LinkOS/.tools，SDK为本机官方；Android输出在本worktree，Rust使用独立.builds/transport-selection/cargo-target。
- 同票官方LinkOS_API36 / Android16 x86_64 / emulator-5580安全与软总线7项通过，连接行紧凑场景断言失败，因此整票failed。#1298截图诊断发现上一busy场景尚未更新；单次通过不作为最终证据。#1299新增等待误读子节点enabled导致超时，整票failed。最终测试等待目标语义状态出现，保留原同排/尺寸/可点及忙碌禁用断言；没有修改产品布局。
- #1300重建测试APK，API36运行SoftBusDeviceTest、PinnedTrustDeviceTest、TransportFailureDeviceTest、TrustMigrationDeviceTest、ConnectionSwitchDeviceTest，OK(8 tests)。紧凑场景截图已目视核对连接行；测试夹具全屏状态栏重叠不代表正式页面布局验收。自有AVD均停止，未操作物理手机。
- #1301：Node38项、TypeScript/Vite通过；独立cargo release --offline --locked --features tauri/custom-protocol构建通过。实际softbus-select-1301隔离实例API返回0.2.30、Wi-Fi监听且更新禁用，精确stop-request退出PID29700。未修改前端呈现；未调用未变媒体组件，无日常安装/发布/推送。
- debug APK SHA256 6a53c21b3f17adf4e4f690e5a0423c9c1566b3252e8408c08971b91ab2b530bc；最终仪器APK 397e13aac256f224ef73db72dcef5972c32fc894d9ed012e3d3aaa829dd90b78。#1300/#1301结合#1297未变运行输入的有效子范围，组合第一阶段通过。

## 解耦复查

通过：控制器独占身份、单会话、代次和路线策略；app仅适配能力与持久化。Windows SessionService拥有监听和会话请求，desktop_control不再通过关闭备用服务模拟选路。UI未加入网络/信任逻辑；请求只允许两种固定值，沿用当前认证会话及有界watch状态，不授予权限。显式关闭策略、旧端兼容、取消与旧业务清理保持。真实跨端RFCOMM、旧端实际组合、反复选择/后台/OEM与物理靠近仍待集中验收，不能以模拟器/独立两端测试替代。

## 合入与清理
实现80e30aa、待测登记93acbf4；#1302固定210a098已快进main，HEAD/干净工作区及完整候选树一致，票已释放。RD-112待用户集中真机测试；未安装日常/发布/推送。
清理前确认本任务目标无Git跟踪内容、无重解析点、无活动进程依赖；已删除13585文件、3789150628逻辑字节的构建缓存/APK/EXE/原始截图及隔离profile，精确目标核实不存在；node_modules junction已解除，共享依赖保留。原始资料不再可用，可按源码与本文命令复跑。
