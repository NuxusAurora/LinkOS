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
