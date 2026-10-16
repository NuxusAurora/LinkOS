# 手机投屏流畅性修复

用户反馈：华为Mate70 Pro同Wi-Fi连接，画面持续更新，但滑动/动画不流畅，其他正常。源码证据：首版采集在工作结束后再等125ms，viewer在IPC结束后再等125ms；协议上限8fps，电脑解码预算16次/秒。不能据此证明实体Wi-Fi传输延迟或手机编码耗时。

FIFO #144根因回归：前端既有停止/卸载三项通过，新增两项按预期失败。20ms IPC后仍等待125ms；已有画面在新`unchanged`契约下需保留而原实现会清屏。node退出后释放，无设备操作。日志`D:/tool/LinkOS/.builds/phone-screen-smooth/red-144.txt`。

修复候选：screen-v2目标30fps；采集/显示扣除工作耗时；复用有界像素/JPEG缓冲，等待ACK只保存最新原始画面，允许发送才编码；按序号只跨IPC传新JPEG。电脑兼容v1，仍按16次/秒预算处理旧手机，v2按60次/秒；单次ID/版本/序号/会话绑定不变。新手机需要新电脑，不自动绕过授权或落盘。

补充解耦约定：纯协议/控制器拥有时序和版本状态；采集服务独占并回收像素，仍只依赖控制器接口；Hub提供只读条件帧快照，viewer只执行查询/停止且保留代际。测试动态Activity仅在androidTest APK，无生产反向依赖；不改变其他功能/身份/持久化。完成前沿这些路径审计。

第一阶段计划：同一B36专用虚拟机/独立lane-b实际采集、TLS、原生窗口；同环境先运行旧APK/EXE比较，再运行新版本。动态Canvas每次变化经真实MediaProjection/JPEG/WSS，测6秒不同JPEG的实际img加载率和接收速率（新版至少18fps），不拿静态心跳充性能证据。继续验证拒绝/方向/全屏/两端停止/重启/断连，自动回归及构建；冻结并记录源码和产物摘要。

#145：前端7/Rust45通过4手动桥忽略/core69，生产APK/独立EXE构建及lint0错误通过。临时PowerShell未引用带点的Gradle参数造成一次包装器失败；未改源码，引用后重试通过，原日志保留。动态场景在独立test APK进程缺少目标APP的Kotlin运行时而崩溃，捕获仍是静态投屏页；旧版约7fps只是该页加载速率，不作为动态性能对照。新版本默认18不同画面/秒门槛拒绝通过。本票failed，helper/自身EXE/reverse/报告/测试包及B36关闭后释放。测试场景改为只用Android类的Java，并在采样前断言动态页面已显示；生产源码未变，已通过同源回归/构建可复用。

#146：修正测试APK后动态页面断言通过。旧APK/EXE动态接收6.63fps、实际不同JPEG加载5.65fps；候选13.23/13.31fps，全部帧不同但仍未达到18fps，判failed。生产Windows/Android同源回归及构建复用#145，测试APK重新构建通过。动态截图实际检查、不能把失败候选称完成。emukill回执后端口短暂仍在关闭中；释放后立即再次核对已退出且无监听，后续票须等实际退出再释放。

#147只改PC TCP_NODELAY，手机/场景保持同源，接收11.15fps、不同JPEG10.82fps，仍低于18fps；没有性能改善证据，撤回此实验。Windows7/Rust45及release通过。本票failed，测试helper结束，emuKill命令与之后的独立只读核对确认测试监听为0；普通6744仍在。不能将TCP合包当作已定位根因。

下一步加入内存计数诊断：核心ScreenPerformance独立只读快照统计采集/编码/ACK累计耗时和次数，不发布到UI StateFlow；采集worker记录实际耗时；Hub本地快照记录验证JPEG解码累计微秒和次数。测试报告按差值输出动态阶段平均耗时，不保存屏幕或身份，旧APK比较无此接口时显示null。先测出瓶颈再改，不叠加猜测参数。

当前：第一阶段实际动态性能未通过。实体华为/LAN、负载/功耗仍需升级两端后验收。用户正在使用`D:/tool/LinkOS/.builds/phone-screen-mirroring/cargo-target/release/linkos.exe`（本轮开始PID6744），开发期间保留；新release使用独立目录。

#148分段诊断候选：Windows前端7/Rust45通过4忽略，独立release构建成功；Android仪器报告误引入仅core拥有的Gson依赖，测试APK编译失败，未启动模拟器/设备联调。所有构建进程退出、无自有模拟器/测试端口后以failed释放。离票后改为Android JSONObject与数值getter反射，兼容旧APK无performance方法返回null；单独`:app:assembleDebugAndroidTest --no-daemon '-Pkotlin.compiler.execution.strategy=in-process' --console=plain`构建成功（46s），日志`D:/tool/LinkOS/.builds/phone-screen-smooth/android-compile-research.txt`。这是构建修复，未重新运行性能/功能测试，诊断数值尚未取得。

用户追加“大厂投屏如何解决”的调研。已核对官方资料，选择后续硬件视频管线方向，详见`docs/plans/Screen_Video_Pipeline.md`；H.264未实现，不能认为厂商采用的硬件方案已经在本项目可用。现有JPEG候选保持未提交，后续先做编码→实际解码/显示能力验证，不以软件限帧数字替代实测。所有原失败证据保留。
