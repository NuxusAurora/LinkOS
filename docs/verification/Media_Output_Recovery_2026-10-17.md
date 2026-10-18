# 实时媒体输出恢复（2026-10-17）

## 当前状态与版本

用户要求修复麦克风输出阻塞和虚拟摄像头读帧超时，并重新测试。实现分三次保存：3617b61（音频队列与源锁）、dad09d8（服务帧目录与节流）、aab023b（文件共享竞争与目录名）。最终第一阶段#459、第二阶段Huawei单项复测#460通过；只关闭本轮实际覆盖子项，其他RD矩阵不扩大。

独立分支codex/media-output-recovery，基线main fe1662320221faf13be59db864e24b00d49fa50c，工作区C:/Users/jacky/.codex/worktrees/media-output-recovery/LinkOS。main已有他人未提交workbook七行，保留且不纳入本任务；尚未满足合入条件，没有申请或持有main合入票、没有推送。干净main可用后，从本分支固定候选按共享FIFO申请main合入并核对快进结果；main若前进，先关闭申请、同步并按规则复验。

## 实际修复与边界

- media_bridge.rs保留四包预算，满时淘汰最旧待播PCM并累计audio_dropped_packets，网络reader不等待系统I/O；单次系统管道写入达到2秒仍失败。close清队列并唤醒worker，复用原helper回收。计数不是播放ACK或音质证明。
- SimpleMediaSource初始化向stream传递只读帧路径，Start不再持stream锁回调GetSourceAttributes重入非递归源锁。RequestSample的节流本身最多请求34ms本地睡眠（非硬实时保证），避免数百fps重复解码，不等待手机输入或新增全局计时器。
- 此机FrameServer读取持续存在的私有AppData帧返回80070003，同组件读取ProgramData受控图正常。Bridge现在持有每次16字节CSPRNG、32hex命名的独立ProgramData帧目录；create_dir拒绝已有路径，写图前保护DACL，仅当前用户/SYSTEM/管理员F、LOCAL_SERVICE RX。失败/停止只删自己的frame.jpg、frame.pending及空目录；身份/信任/其他状态不搬迁、不放宽权限。
- 原SHCreateStreamOnFileEx不允许删除共享，短暂解码占用会阻止producer原子替换。改用CreateFileW共享READ/WRITE/DELETE，最多2MiB完整内存快照，先关文件再WIC解码。错误、缺失或超过2秒的帧仍黑屏。临时ETW诊断已移除。
- 唯一API变动为原GET /v1/peripherals的只读累计字段；媒体协议、系统权限、采集确认、默认设备和手机APK未改。目录生命周期属于Windows Bridge，源只读帧，统计单向经Hub快照流向API；没有UI反写或新共享控制器。限定解耦复查通过，功能证据另列。

## 第一阶段与失败历史

| 票号 | 真实结果 |
| --- | --- |
| #446 | 旧代码200ms消费者暂停触发音频Full，实际source Start挂起15秒，failed。 |
| #447–449 | Rust lib5/bin114通过，原helper定速1500包/30秒无持续写入阻塞；首次冷AVD fullscreen viewport超时，#448预热10项后API36真实Camera2/TLS设备1宿主1通过，冷失败根因未完全证明。原生测试错误使用平面长度断言，#449改以IMF2DBuffer读取460800字节实际内容，Start/Stop/缺失陈旧黑屏及正式EXE隔离API通过。保留各次失败，不改写为首轮通过。 |
| #450 | 实体麦克风前台60/HOME60/双采集30秒持续，12908包淘汰10（约0.077%），用户发声时CABLE Output10秒RMS−20.81dB/峰值−2.88dB；系统相机0帧/I/O error，整票failed。 |
| #451–452 | 查明实际COM注册DLL在ProgramFiles而非EXE旁，旧SHA dab0198f…；补安装匹配8ea738d3…后超时消除，但输出全黑。MFTrace没有有效消费者回执，不算通过；未确认的麦克风请求超时也未算双采集通过。 |
| #453–454 | 显式临时ETW证明AppData路径GetFileAttributesExW返回80070003；ProgramData受控JPEG得到813非黑样本/YAVG77.875。测试图不是在线手机；ETW、helper、设备和目录全部清理。 |
| #455–456 | 新系统回归先发现SID筛选误含前缀S，启动前拒绝并回收空目录；修正后#456 Rust119、真正Bridge→注册FrameServer至少8非黑帧/目录清理、正式EXE隔离API通过。 |
| #457 | 真实手机首次非黑36样本/YAVG70.05–72.66，但150输入包时原子替换失败，实际仅消费1.64秒，整票failed；据此修订删除共享/内存快照及32hex名称。 |
| #458 | Rust119、原生生命周期/节流/二维内容/黑屏通过。扩展测试前发现10秒stderr应并发有界读取，interrupted清理后调整测试，不算完成第一阶段。 |
| #459 | 最终Rust lib5/bin114通过，13硬件项默认忽略；显式系统回归连续10秒至少150非黑样本、无demux I/O错误、32hex目录与停止清理通过。原生复用同源#458；正式custom-protocol EXE的独立media-output-459认证API、loopback/空设备/停止连接/合作退出0通过。Android未改，复用同源#448 API36与434 APK/core98/lint证据。 |

二维缓冲区的平面GetTotalLength曾为0，但实际2D内容和真正系统消费者均可读取；验证使用IMF2DBuffer GetContiguousLength/ContiguousCopyTo，未盲目为生产缓冲区添加SetCurrentLength。参考[Microsoft IMF2DBuffer](https://learn.microsoft.com/en-us/windows/win32/api/mfobjects/nn-mfobjects-imf2dbuffer)。

## 第二阶段 #460 最终实体复测

设备Huawei PLA-AL10/API31，显式ADB目标3EV0225618004634，原phone-package-434 SHA256 61658b6a4fc7706105beb72ed8be8180c59033b27a05285f0189b52b5a4f4dee不变，没有重装或清除手机数据。电脑最终完整delivery-final5与注册ProgramFiles DLL均匹配artifacts-final5.json。部署前备份，手机应用确认由用户已授权的ADB操作。

| 项目 | 实际证据 |
| --- | --- |
| 双采集持续 | 前台30秒、HOME30秒两路packets持续增长；麦克风最终7371包、淘汰0，无输出阻塞。 |
| Windows系统相机 | 前台10秒229分析样本、末PTS10.011942、YAVG67.3712–73.5597；HOME10秒236分析样本、末PTS10.034207、YAVG66.9811–74.0183。约23fps，非黑且变化，无demux I/O错误/超时。 |
| Windows虚拟录音端 | CABLE Output前台/HOME各10秒、各463050样本，均非静音；本轮环境电平RMS约−48.78/−54.50dB，用户发声的明确证据另见#450。不保存录音。 |
| 精确停止 | 停camera时其1283包转stopped，mic5585包仍streaming；未停止无关采集。 |
| 断连/重连 | 重开camera后停止LinkOS Wi-Fi通道，两路均“连接已断开，采集已停止”（预期终态failed），mic7371包/camera396包；恢复后原请求不自动采集。 |
| 手机取消 | 新camera请求手机“取消”，0包转stopped，采集服务为空。 |
| 隔离与清理 | 实测DACL只有当前用户、SYSTEM、管理员F和LOCAL_SERVICE RX；最终无FFmpeg/helper、无ProgramData帧目录、无手机采集服务。 |
| 原配置 | 原保存IP已不属于当前网卡，显式恢复旧IP获正确409拒绝；自动当前地址恢复连通后，在无活动业务时停自身应用、回写原保存设置并重启。最终普通PID19488、原可信Wi-Fi连接恢复，identity哈希、公钥/权限和全部settings逐项保持。 |

本轮仅null sink及电平/亮度统计，没有保存原始录音/视频。没有新的主观音质、视觉方向/清晰度或延迟验收；长时锁屏、撤权、厂商后台及完整RD-036/049/050矩阵仍待用户集中真机测试。photo与用户已确认的RD-047保持。

## 持久证据、命令与后续

证据根D:/tool/LinkOS/.builds/media-output-recovery-20261017-01a14d31：source-final5.json（78输入）、artifacts-final5.json、delivery-final5/、run.py/avd.py/real.py/deploy-final5.py、各次日志/回执、real/460-summary.json及460-final-config-invariants.json。原组件与私有配置备份仅本地ignored保留，不提交秘密。源码及实际组件哈希在#460结束前重新匹配。

第一阶段命令入口run.py all/release/native <label>；实际系统回归需匹配注册DLL、相邻helper、明确LINKOS_FFMPEG，执行cargo test --offline --release --bin linkos camera_frames_reach_system_consumer_and_clean_up -- --ignored --nocapture。build-media-bridge.ps1原生验证必须经过真正Start/RequestSample/Stop和二维内容。第二阶段real.py显式phone目标、request/click/consumer/samples/stop；部署还需scripts/install-camera.ps1更新实际注册位置，旁置DLL不足以证明在用版本。任何测试先从被测worktree领取共享FIFO，改源码前先结束票。

全部测试票已关闭。自有task-cache、cargo-target及449/449b/456/459隔离测试profile已清理；日志/最终交付/必要旧组件与备份保留。工作区因main合入条件未满足而保留，无设备或测试锁；下一步仅在干净main可用时按合入规则推进，不重新采集或扩大真机通过范围。
