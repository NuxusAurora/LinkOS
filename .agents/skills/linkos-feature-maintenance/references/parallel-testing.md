# 测试多实例与资源队列

2026-10-24队列规则改进：按队列技能的操作→资源表申请完整并集，桌面/剪贴板占desktop-ui，main票全局独占。外部占用阻塞时ready=false，启动器start拒绝，原活动票stop仍核对owner/worktree/槽位及进程身份后允许清理；等待票不能清理。queue的poll/cancel/finish核对原工作区，跨worktree关闭恢复必须显式原路径与停止证明；启动器不接受此恢复绕过。外部阻塞详情及安全schema3仅由reserve.py管理，应用不读取队列。

2026-10-20媒体联调避免复用槽位历史身份：`test-instance.py start/stop --lane a --instance media-clip-<唯一号>`在全局独占票下使用独立identity/state/WebView/fixtures/lease，lane仍只决定emulator-5580；不改变默认lane-a/b，不复制/删除既有测试身份。自定义ID严格对齐RuntimeConfig的1–32小写/数字/短横线及保留名拒绝，非global票拒绝自定义身份；进程创建戳/EXE摘要/动态端口/合作退出和reverse归属保持。`scripts/check-test-instance.py`增加ID/资格回归；阶段与恢复限制见Media_Clipboard_2026-10-20。
入口：Windows `runtime_config.rs`（显式启动配置/目录锁）、`runtime_status.rs`（脱敏就绪清单/合作退出）、`single_instance.rs`（内核锁）、`main.rs`（组合）、`session.rs`（注入端口/loopback）、`transfer.rs`（收件目录限制）；`scripts/test-instance.py` 管理已取号槽位的 EXE 和 reverse；队列 `reserve.py` 管理 v1/v2 资格，不启动应用。

普通启动沿用原锁和 53317。显式 `--test-instance lane-a` / `lane-b` 使用各自 LocalAppData/LinkOS/TestInstances/<id>：state、webview、received、fixtures、logs。两个窗口均在创建前指定数据目录；标题/托盘标注实例，不改变小球布局。测试身份独立生成，禁止复制正式身份。测试模式仅 loopback 动态端口，BLE/RFCOMM 后端拒绝开启，收件限制本实例 received 根（包括设置载入和写入前复查）。

启动时持有命名 mutex 和独占目录文件句柄，最后随进程退出释放。runtime.json 含 PID、启动时间、EXE 哈希/路径与实际 endpoint，不含令牌/聊天。test-instance.py 校验票据 owner/worktree/槽位与 PID 创建时间；stop-request.json 只匹配当前进程启动戳，由应用正常退出，不能用进程名批量终止。未就绪或 PID 不可核实时保留票和证据。每台设备 reverse 的设备侧端口与实际主机端口一致，以保证二维码 endpoint 可直接使用；不再采用固定设备端口转到动态端口的原设计假设。

队列 v1 为兼容默认；只有无开放票且外部占用已核对后才显式 migrate。v2 资源集合原子授予、相交资源按 FIFO、全局独占屏障、最多两张活动票。slot:a/b 展开 AVD/instance 别名；desktop-ui、bluetooth-adapter、build-heavy 独占。旧脚本拒绝 schema v2，先同步入口再执行测试；不删除票库。运行中的票不得添加资源或修改代码。

更新：先核对配置→锁→全部窗口→会话/收件调用链，检查实际 APK/EXE 路径；保持业务模块不读取测试队列。变更启动/清理需验证错误参数、同 ID、不同 ID、退出重启、失效清单、启动失败和映射清理。更改端口同时检查 Kotlin、QR 和两个 bridge 脚本；它们现在要求 Serial，使用独立输出和实际监听端口。

回归：Windows RuntimeConfig/目录锁/两实例真实 TLS 状态隔离；queue check_queue.py 临时仓库并发/迁移/FIFO；实际两台 AVD + EXE 用 ParallelInstanceDeviceTest，每端 1 MiB 双向/文本/错误 pin，QR 来源于真实界面。任何 UI/剪贴板操作占 desktop-ui；真实蓝牙仍普通实例独占。验证结果以本轮 verification 为准，不以编译成功替代并发验收。

集成自动连接main后：main.rs仅普通实例restore_channels，测试实例继续固定loopback策略；连接设置也留在实例state并检查重解析点。BLE广播运行入口已由main删除，不恢复旧Advertiser；RFCOMM测试拒绝仍由SessionService后端执行。最终复验#50及RD-031，见验证文档。

2026-10-16 调试EXE联调：test-instance.py启动子进程时显式stdin/stdout/stderr=DEVNULL、CREATE_NO_WINDOW，避免控制台构建继承调用方捕获管道而让短命start命令等待整个EXE生命周期。就绪仍只依runtime.json及精确PID/摘要校验，stop仍按启动戳；不放宽实例资格。复验见Legacy_Three_Integration_2026-10-16。
