# 连续流式传输与胶囊打开（2026-10-24）

基线main `0ac6dea8e66a898a1c7335699526f439c2152d72`，复用本聊天独立 `codex/transfer-window`。用户反馈窗口版明显提速但仍间歇停顿，授权边传边校验、不主动等待分块确认；追加胶囊展开面板的收起改为打开并进入LinkOS。

## 边界和实现

- 窗口版由已确认offset约束续传，确认迟到会停发；这是源码可发生的机制，不冒充已完成实体定位。新模式在固定TLS Wi-Fi控制upgrade精确请求/回显 `X-LinkOS-Transfer-Stream: 1`，ready后生效；缺省保留窗口或单块、媒体/蓝牙不协商。
- Engine每次安排一块，按真实发送队列空间持续续传；ACK仅报告收件偏移。全部入队并读到EOF后排finish，仍等接收端长度/SHA/保存成功后的complete。源预哈希契约不变，接收流式写入/更新SHA；不承诺网络/存储始终零等待。
- 缓冲有界：Android实际OkHttp排队及下一最大帧≤1MiB，桌面输出8帧、接收32帧。满队列挂起路由施加背压，不能拒收合法突发；Windows同时轮询writer和撤销事件，避免ACK队列互等。原Engine独占文件/偏移/清理，无新增生产后台任务或UI可变状态。
- 胶囊展开面板操作为打开/打开LinkOS语义，复用ChatService启动适配，取消短焦点、收好面板、保留草稿，再进入MainActivity，不强制切聊天页。44dp触控区与原标题/胶囊收起手势保持。应用HIG/widgetkit及advanced链接接续、activitykit及patterns的轻状态/生命周期原则；Apple平台API和评分不适用Android。

## 验证和状态

第一阶段 #1069 通过并释放：Rust 238通过/23忽略，Kotlin 171通过，双APK及lint通过。新回归覆盖无ACK连续超过窗口并发finish、complete前不成功、迟到ACK不回退verifying、实际队列满仍可取消，以及慢目的地/合法突发/空短文件；原窗口/旧端、损坏/断连回归保持。真实TLS头精确/缺省/未知/媒体隔离通过。

官方LinkOS_API36 / emulator-5580，Android16/API36 AOSP x86_64，实际固定身份TLS双向100MiB与最终SHA通过：手机到电脑3485ms/28.69MiB/s，电脑到手机2755ms/36.30MiB/s，SHA `a772570f573ad404b04ac683c258453061bbe0c7f74f44dd49f677c7599bdea2`。PSS基线71783KiB/峰值195083KiB；1MiB仅发送队列预算，不是总内存承诺。实际APK SHA `807c323b5851005592f4875f95074490e08ce297682239db1bc0a0e3ec767d81`，测试APK `2d591faf387973ce022b15ce6f2fee88048b0b02d3a16078abfe1bff332b90a3`。

CopyGestureDeviceTest两项原生测试通过，包含打开按钮进入MainActivity、再返回胶囊。实际截图预览展开面板：打开标签清晰、操作无重叠；手动点击也进入MainActivity。临时开启的后台胶囊恢复原关闭状态。AndroidPeerDeviceTest两项真实TLS兼容回归通过，新增Stream头不破坏安卓互连。测试实例/AVD已停止，reverse、设备临时截图/媒体夹具清理完成。

最终被测文件清单SHA `2cc0fe728945713832df55df52635dab76c71c44b9f3d943948111d0416355c7`，提交前逐项SHA一致。#1068首次新JUnit方法推导出非void返回类型，类初始化失败；释放票后仅把测试签名改为runBlocking<Unit>，#1069重新完整验证。产品源码无相应改动。

解耦审查：传输状态及文件资源仍由原Engine独占；TLS适配只暴露只读能力/实际队列及有界路由，不依赖UI。Windows挂起路由期间仍处理writer/撤销；Android取消沿原输入队列和清理路径。胶囊只复用现有Activity启动适配，不把UI导航放入core。功能测试与上述依赖边界结论分开成立。

缓存独占 `D:/tool/LinkOS/.builds/transfer-stream-20261024`。本轮日常安装尚未执行；实体Wi-Fi持续平滑性、厂商后台、实际慢盘与长文件留唯一清单集中测试。无发布或推送。

整合main72fa73的安卓互连后统一测试；#1067在构建/测试/设备操作前按not-run释放。自有未提交改动以patch和新文件摘要保全，恢复原文件后合入main，再逐项恢复并解决三个文档与PairingClient头部冲突；保留Android-Peer头、身份链/SocketFactory和新Stream头，无整批选边或未验证功能提交。
