# 共享耳机连续音乐卡顿

2026-10-13用户先确认“耳机听到了，电脑没有外放”，随后报告“电脑的音乐也进入耳机了但是很卡”。#304只确认短提示音可达及电脑无外放，连续音乐未通过，不能据此宣称共享耳机完成。当前电脑为e83d9ab7 EXE/5006821b helper，手机c2417111 APK、Huawei PLA-AL10/API31、AirPods Max接手机。前一轮API/静音与部署记录见[API验证](Desktop_Audio_API_2026-10-13.md)，唯一真机状态见[RD-047](Real_Device_Pending.md)。

## 根因与修复范围

基线main/设计分支410a767，保持同一独立worktree。生产main.rs每10ms调用audio Hub；WASAPI GetBuffer实际返回1920字节，即48k立体声PCM16的10ms。原生适配直接写每个分片，Hub最多四个未确认包且窗口满时丢弃采集包，因此原四包窗口只容纳40ms音乐。#305虚拟CABLE真实采集8秒（去除首秒后699包，全为1920字节），6.9804秒实际时间有6.99秒PCM，原生采集自身连续。#306真实Bridge+Hub+虚拟WASAPI，模拟80ms确认延迟、7秒连续660Hz合成PCM，测量末6秒仅收到2.64秒声音（43.93%），峰值601；回归确实失败。不是用编译、静音峰值或假在线设备判定卡顿。

单项修复在Windows采集适配内保留一个7680字节缓冲，将短分片和静音无损组为40ms IPC/网络包。余量跨WASAPI分片保留；不增加网络四包数、不改变48k/立体声/PCM16或decoder范围，不改Android/系统默认设备/音量/身份。静音租约仍由Bridge拥有，采集停止时kill/wait、线程join、租约恢复路径保留。Hub/UI/HTTP不持有组帧状态。

解耦前置约定见workbook本任务。完成前复查native采集→Bridge四包队列→Hub确认窗口→session发送、停止/EOF/故障路径；解耦结论与连续性/真机听感分别记录。

## 证据与待验证

证据根目录`D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565`。#305 `continuity-native-baseline.json`；#306 `continuity-red.log`及result。两票均已回收自己的helper/读写线程并释放。#305脚本退出时管道析构报OSError，进程已reap且退出0；不影响仅元数据测量，下一轮完善流关闭。

上文为原中断任务的接手基线。第一阶段最新结果及限制如下；实体Realtek/AirPods音乐、后台/OEM、丢网和音质/延迟继续单独真机复测。

## 恢复验证 #308

实现 `92e3fbb`。2026-10-13（America/Los_Angeles）由聊天01a137cb恢复原中断工作区；读取原聊天确认interrupted，并以进程清单核对无LinkOS/helper/Cargo/Rust/AVD进程后，将遗留#307按interrupted释放。#307的green因无PCM失败，保留原日志，不算通过，也未认定其失败原因已经证实。

#308取得active/ready后串行执行，运行输入摘要 `87b074cfd0d1f49ab373d203b88857dabd72f8950c73f5261a9a19dc157c3d96`，每阶段前后核对一致。证据与命令位于 `D:/tool/LinkOS/.builds/desktop-audio-api-20261013-01a13565/resume-01a137cb/`：`run.py`、`suite.py`、`source.json`、各阶段log/result、`mute.json`、`delivery.json`、`release-smoke.json`。

- Windows虚拟WASAPI CABLE精确endpoint上的实际Bridge/Hub与合成660Hz声音，80ms延迟ACK，末6.010秒得到6.000秒PCM（99.83%，150个7680字节包，peak601）；实际回归通过，旧实现#306为43.93%。没有采集或保存用户音乐。
- 原生组件重新构建通过；静音原值false/true、音量保持、并发租约拒绝、用户取消静音、父进程退出及采集/guardian故障清理通过。最终虚拟端mute=false、标量音量0.424138，与初始一致。
- Cargo全目标lib5/bin89通过，9项专用原生/宿主fixture ignored；本轮另显式运行连续性1项、原生Stream故障1项。不能将ignored算通过。
- 实际隔离发行EXE的五音频API、合作退出、监听/清单消失和专属profile删除通过；生产身份/信任摘要保持。结束核对无LinkOS/helper/Cargo/Rust/AVD残留，#308 passed释放后立即提交实现。

与#295源码清单逐文件比较，只有原生header及Rust测试改变。发行Rust/前端/Android/协议/依赖及内嵌升级包输入均相同，因此复用#295已验EXE `e83d9ab7049b9de56004cb699e9e7b278b63d6a3f14a6c99c9a62a7423330abb`、相机DLL `3efe94ea82e1255aefa54b2c5d981cf2044f2d61280ca7870f4f57621318abfd`，搭配本轮新helper `6bb5c49325ac9977dca6ac28ac8219b34a7ea213d03a6ad5c0a71695aab953bd`；组合实际执行了上述发行冒烟。没有重新构建EXE或Android包；Android API36实际TLS/协议证据按未变输入复用#295，不声称本轮重新执行Android虚拟机。唯一真机范围见RD-047。

限定解耦复查：**通过，本轮diff及直接调用链**。7680字节组帧及余量由原生采集函数栈独占，依次经有界stdout→Bridge四包队列→Hub确认窗口→session发送；Hub、HTTP、UI及Android不持有组帧状态，协议上限/四包窗口/3秒期限未变。成功/静音/跨分片只在满包时发送；释放原生采集缓冲后继续读取，停止/EOF/故障沿原Bridge kill/wait→worker join→静音租约恢复路径。未引入共享可变状态或反向依赖。最终diff、调用方、实际延迟ACK/Stream/静音故障回归为证据；音频实际听感另行验收。保留项：最多40ms组帧延迟，超过四包时长的网络阻塞仍会丢包，不能称任意网络均无卡顿。

## main合入、部署及实体耳机 #309 / #310

#309将固定文档候选`bcdba539162334f2a14920c6305d58e3ddaf4e6d`从main410a767精确快进；按本轮用户合并后检测规则，在main实际源码上重新编译并运行原生延迟ACK连续性测试，1项通过（6.011秒测量取得6.040秒PCM，整包跨测量边界允许小幅超出）。main实际289文件与受测摘要一致且工作区干净；Git与测试结束、子进程清理后释放。命令和回执为`main-merge.py`、`main-merge.json`及`main-post-merge.log`。项目明确不推送。

#310普通桌面原程序已不在运行，先保存DPAPI摘要、固定可信字段、偏好和Realtek端原mute/volume，再只替换helper，EXE和相机DLL摘要保持。普通新程序PID23584运行于`D:/tool/LinkOS/.builds/phone-peripherals/cargo-target/release/linkos.exe`；五音频API配置精确Realtek render端，不改变系统默认设备、静音或系统音量。普通唯一可信手机原Wi-Fi认证恢复；手机由用户手动开始，API观察到anchor=phone、streaming及确认。真实Huawei PLA-AL10/API31当前APK重新从设备读取SHA256，确认c2417111，与同源已验版本相同，未重装或清数据。

本轮以新helper播放15秒低幅原创测试旋律（内存生成，不落盘），手机AirPods Max接收。用户明确反馈“流畅，电脑无外放”；只证明这段旋律的该方向听感，不扩展为任意音乐/游戏、两路混播、长时、延迟质量或所有异常均通过。测试期间API保持同一streaming会话；仅为诊断记录采集包数/字节数/峰值，未保存用户音乐或PCM。手机实际共享和停止页面已查看，限本轮状态/耳机项，不新增跨主题、字号、读屏或动效通过结论；无UI源码变更。

随后用当前准确会话id调用API停止。原Realtek状态本来为mute=true、标量音量0，停止后仍true/0；证明原本静音保持，并非本轮将音量改成0。生产身份、连接/名称偏好及去除last_seen后的固定可信字段保持。ADB确认手机AudioShareService结束，手机页面为“电脑已停止声音共享”；原生采集/guardian、旋律播放与诊断读取子进程均回收，只保留普通应用23584供用户继续使用。#310按上述子范围passed释放；独立证据`production-before/deployment/observed/stopped.json`、`phone-proof.json`、`phone-active/current.png/xml`、`listening-probe.json`、`user-feedback.json`及`final-processes.json`。耳机连电脑方向、任意真实媒体混播、独立音量/后台/OEM/切网/异常完整矩阵继续RD-047待测。

## 缓存与工作区收尾

本任务`cargo-target`（逻辑5125677237字节，约4.77GiB）、原task-cache及resume空task-cache已核对绝对路径、无reparse、无执行进程后删除；删除后路径不存在，9项必要产物/证据摘要保持，命令和回执`cleanup.ps1`/`cleanup.json`。第一次清理因系统PowerShell未提供Get-FileHash，在任何删除前退出；改为.NET SHA256后完成核对与清理。保留稳定目录中的发行组合、原始失败/验收证据和私有恢复备份；共享工具及日常运行程序保持。

**工作区未归档、未删除**：当前聊天`list_artifacts`为空，`attach_worktree`对原`C:/Users/jacky/.codex/worktrees/desktop-audio-api/LinkOS`返回`This worktree is owned by another task.`，因此未取得当前聊天可使用的管理归档标识；没有绕过管理工具手动移除。恢复条件为原拥有聊天执行管理归档，或管理工具允许归属转接。源码、文档均提交且合入后，保留干净工作区与该归属限制；不称整个共享耳机验收完成。
