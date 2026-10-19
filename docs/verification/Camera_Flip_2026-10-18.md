# 电脑使用手机摄像头：前后翻转

需求：电脑使用手机摄像头时提供翻转。基线main 5b7ad428a40805fcc44a546e3753471ac937a438，独立codex/camera-flip；本轮不部署日常两端、不发布、不推送。

## 实现与验证范围

摄像头任务旁的“翻转”调用原Hub和本机API；已确认的Camera2采集切换前后镜头，保留原流ID、序号和麦克风。未确认/错目标/重复/忙碌/无镜头应拒绝；停止/断连清理子控制。协议和维护入口集中外设指导，运行命令见RUNBOOK。

2026-10-19第一阶段通过：#527前端19、TS/Vite、API客户端3、Rust5+123（16既有手动项忽略）、core109、两APK与lint零错误/33警告；Edge组件实际交互7项及760/360px截图已查看。#532实际官方API36/emulator-5580 CameraFlipBridgeDeviceTest与原PeripheralBridgeDeviceTest各OK1，真实TLS宿主各1通过。后→前→后保留原ID，接收包数0→21→35；重复/停止后翻转拒绝，旧本地输出释放。原Camera2 JPEG实际传输/哈希/准备剪贴板回调、无图库新增、临时清理及页面/HOME生命周期通过；回调不代表OS图片剪贴板验收。

342项输入LF摘要核对相同，APK SHA256 e3952269c980bb420b8085ae5e633a7abc23141a0ff02fa9aefd4982ebe5a5bb；测试APK 33f741b35cc0612af078a1ec1c3627d54d2d12848e3a0ef48120b713a0b286a4。源码、完整命令、日志、组件截图与artifacts-532.json保存D:/tool/LinkOS/.builds/camera-flip-20261018，初轮证据/载荷/前端保留stage-527。native helper复用#511同源组件，SHA a142ad7e437a9fe920f6259659328d447ea86680ddd248cb788110db309de9db；本轮只证明帧被原桥接器接受，不证明实体会议软件消费。自有AVD/宿主/helper/Vite/端口转发结束，永久AVD config.ini哈希保持；两镜头仅以启动参数emulated启用。

保留失败：#527的原拍照追加回归在连接20秒超时，整票failed；初始编排误把旧宿主只有127.0.0.1 SAN的地址改成10.0.2.2。保存的initial-photo-failure.txt显示“电脑身份或TLS校验失败”；#532保持原QR并使用其精确端口adb reverse后通过，未放宽TLS校验。首次Cargo因PATH没有shim而未启动，改用本机实际toolchain绝对路径后全回归通过。测试前多次撤票均未执行测试；#527是上述实际失败，不掩盖为通过。

主线已前进到0.2.2/照片Provider修复；当前受测仍为本设计的5b7ad42基线，接下来同步并复验。实体镜头/方向、实际Windows会议软件画面、麦克风并用和OEM后台需第二阶段，登记RD-064后由用户集中验收。本功能尚未打包发布或安装到日常两端。

## 解耦与UI

限定解耦结论：通过。复查Tauri/本机API→Hub、协议→core→PhonePeripherals→CaptureService、状态/媒体返回及停止/断连/超时/桥失败路径；UI只发命令和读快照，Hub拥有会话/控制ID，core拥有授权及原媒体序号，CaptureService拥有镜头/代际/12秒超时、按镜头AF能力回退与资源。未新增反向UI依赖或共享可变领域状态，未修改AudioRecord/原生桥或持久格式。既有服务/线程和界面轮询保留；真实硬件结论与结构结论分开。

应用ios-hig-design的次级操作层级、明确动作和44px按钮，avoid-ai-design的现有设计系统内局部修改，widgetkit的紧凑状态/禁用/窄宽适配。没有引入新主题或Apple API。上述组件实际宽窄截图已查看，活动状态以独立明确标识的测试夹具呈现，不加入生产入口；实体/原生WebView活动状态观感待RD-064。Apple原生评分不适用于Windows/Compose。
