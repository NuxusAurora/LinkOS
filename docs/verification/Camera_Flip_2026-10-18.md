# 电脑使用手机摄像头：前后翻转

实现9c6e07e29ecb1acf52f7b518da129ace394f6a65，基线main 5b7ad428；独立codex/camera-flip。后续同步main 0.2.2/照片Provider隔离修复并补测；未发布、未安装日常两端、不推送。最终合入和空间清理结果在本文收尾登记。

## 实现与验证范围

摄像头任务旁的“翻转”调用原Hub和本机API；已确认的Camera2采集切换前后镜头，保留原流ID、序号和麦克风。未确认/错目标/重复/忙碌/无镜头应拒绝；停止/断连清理子控制。协议和维护入口集中外设指导，运行命令见RUNBOOK。

2026-10-19第一阶段：#527前端19、TS/Vite、API客户端3、Rust5+123（16既有手动项忽略）、core109、双APK与lint零错误/33警告；Edge组件交互7项及760/360px截图已查看。#532实际API36/emulator-5580 CameraFlipBridgeDeviceTest与原PeripheralBridgeDeviceTest各OK1，真实TLS宿主各1通过。

同步main 0.2.2后#534桌面前端19/TS/Vite/API3/Rust5+123和Android core109/双APK/lint通过，随后为相机失败清理修正而中断。#535重新构建通过，但设备仪器在已有可信记录的隔离前置检查拒绝，未采集。

最终#541：344项LF规范化输入一致，core109/双APK/lint零错误/33警告；API36实际Camera2后→前→后及TLS宿主各OK1，原ID保留、包数2→22→36、重复及停止后拒绝、旧输出释放。原PeripheralBridgeDeviceTest/宿主各OK1，实际JPEG传输/哈希、无图库新增/私有清理、旋转及HOME生命周期通过。剪贴板仅准备回调；native helper仅证实接受帧，不证明会议软件消费。仪器finally等待本测试目标真正解绑后结束。相机打开失败清除selectedCameraId以便默认后置重试，麦克风继续时刷新前台通知。

关键SHA256：输入集合4035ca274d23441bf4268c1d6997e0ef85285a2a3b571619ea51471774baf3e4；APK 72c795dfaf94ef09d1eb65dcc3a5c7ac718561c6f906f78b811e9bdc195d3abc；测试APK 2bda1e3dd939bff96561d0d7b481fab9d98de2e1c8fd0938bc1d2c39d841482e；复用匹配helper a142ad7e437a9fe920f6259659328d447ea86680ddd248cb788110db309de9db。

随后同步main aa7cb2d的通知中心，合并提交edb6dd89c7ef7bbefca1e4365bd141a2f9d377cc。逐项合并API脚本的新增路径与翻转帮助，保留双方指导/交接/工作记录；协议新路径与camera_flip并存。#550前端25、TS/Vite、API客户端3、Rust库5+主程序126（16既有忽略）及Edge摄像头7项通过，760/360px实际截图已查看，进程/Vite结束。Android171输入与#541逐项相同，复用其Camera2实测；没有再次重置AVD。最终348个输入的LF规范化SHA集合按路径排序拼接“路径 空格 SHA256 换行”，集合SHA256为5bf94fe61007ed1beb7e5f84283953ff7190c9eb5a4b8069ac67204d0e390445。后续仅文字记录不改变这些受测输入。

保留失败：#527的原拍照追加回归在连接20秒超时，整票failed；初始编排误把旧宿主只有127.0.0.1 SAN的地址改成10.0.2.2。保存的initial-photo-failure.txt显示“电脑身份或TLS校验失败”；#532保持原QR并使用其精确端口adb reverse后通过，未放宽TLS校验。首次Cargo因PATH没有shim而未启动，改用本机实际toolchain绝对路径后全回归通过。测试前多次撤票均未执行测试；#527是上述实际失败，不掩盖为通过。

实体镜头/方向、实际Windows会议软件画面、麦克风并用和OEM后台需第二阶段，登记RD-064后由用户集中验收。本功能尚未打包发布或安装到日常两端。

## AVD误清除及重建更正

#541误以为自定义-datadir/-data可隔离-wipe-data，实际删除了官方LinkOS_API36的原userdata镜像。已关闭票据中“原userdata元数据未变”备注错误并撤回：功能测试通过，但环境保全失败；config.ini保持不等于userdata保持。没有操作真实手机。

用户明确回复“只有测试数据，可以重建”后，#547在官方默认数据路径重建AVD，API36启动、安装本轮0.2.2/code5并实际启动应用PID2096通过，config.ini SHA cbd66c1a9854291f037803504e7f90ddc26945a3544055a76928dcc6b4ce1aa9不变。旧数据未恢复；这是经确认的测试环境重建。#547票据已更正#541错误备注，应用/模拟器均停止。后续不得把同一个官方AVD配自定义-data与-wipe-data当作安全隔离；使用独立AVD定义，重置官方数据须有相应授权。

## 解耦与UI

限定解耦结论：通过。复查Tauri/本机API→Hub、协议→core→PhonePeripherals→CaptureService、状态/媒体返回及停止/断连/超时/桥失败路径；UI只发命令和读快照，Hub拥有会话/控制ID，core拥有授权及原媒体序号，CaptureService拥有镜头/代际/12秒超时、按镜头AF能力回退与资源。未新增反向UI依赖或共享可变领域状态，未修改AudioRecord/原生桥或持久格式。既有服务/线程和界面轮询保留；真实硬件结论与结构结论分开。

应用ios-hig-design的次级操作层级、明确动作和44px按钮，avoid-ai-design的现有设计系统内局部修改，widgetkit的紧凑状态/禁用/窄宽适配。没有引入新主题或Apple API。上述组件实际宽窄截图已查看，活动状态以独立明确标识的测试夹具呈现，不加入生产入口；实体/原生WebView活动状态观感待RD-064。Apple原生评分不适用于Windows/Compose。

## 合入与空间清理

#553将固定候选81ccd68ca5bbfc8cda1fd5596432b74c45617e1b从e21d6ca5987df543bfc6d7c94ccc1a09a8cebbe6快进main；实际main上348输入规范化SHA、两契约JSON、diff-check及干净状态通过后立即释放。同步e21d6ca仅四篇文档，受测输入与#550一致，不重复构建。此后仅文字收尾，不扩展测试范围。

合并锁释放后，#554在无AVD进程时删除失效旧snapshots/default_boot/ram.img，4,295,032,832逻辑字节；用户确认后#547重建的新userdata/config保留。独占任务根D:/tool/LinkOS/.builds/camera-flip-20261018、worktree内Android中间目录、Windows dist/gen及两个依赖junction已清理，共7,522文件/3,869,551,454逻辑字节；junction只移除链接，共享.tools/node_modules实际目录保持。两部分共8,164,584,286逻辑字节，未将此数当作实测净释放空间。

Codex管理worktree已归档，磁盘目录和Git worktree登记均核对移除，保留可恢复Git快照而非声称零占用。原日志/截图/安装包/临时身份/清单已不可用，后续验收按源码重建；测试源码与简短摘要保留。日常应用、真实手机、共享工具/其他任务及官方新建AVD运行数据未清理。#555仅六文档收尾并移除本任务workbook活动项，不构建、安装、发布或推送。
