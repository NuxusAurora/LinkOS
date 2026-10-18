# 长时熄屏与音质验收

## 故障与修订

原最终5电脑组件及Huawei PLA-AL10/API31、APK434在#462双采集熄屏约81秒时，相机799包后失败“无法替换本机存储”；麦克风当时4619包、淘汰0。监测器停止两路与消费者，清理后释放failed票。没有达到30分钟，也未进行音质验收。USB充电、设备secure=false，测试是熄屏而非安全PIN锁定/深度Doze。

#463独立Windows组件复现MoveFileExW错误5（约1.2秒/63次发布）；#464受控目标句柄使用共享READ/WRITE/DELETE时，旧MoveFileEx仍返回5，FileRenameInfoEx的REPLACE_IF_EXISTS|POSIX_SEMANTICS成功。不能归因为手机锁屏、网络或未经证实的杀毒软件。

media_bridge.rs新增私有publish_camera_frame：完整写入并同步pending，使用带DELETE权限的写句柄和FileRenameInfoEx原子替换；旧读者保留旧快照，新读者获得完整新帧。错误保留系统诊断。仍由原有单帧有界writer发布，失败停止并按Bridge/CameraDirectory生命周期回收；不改trust::atomic_write或身份/授权存储，不改媒体协议、手机权限/APK或音频队列。

## 第一阶段 #465

Windows本机组件自动回归：Rust库5、应用115通过；新增持有旧句柄的100次发布，验证旧帧与新帧完整且pending移除。显式ignored系统摄像头消费者120秒通过（至少1800非黑样本，无demux I/O错误），helper/消费者及所属目录清理。正式custom-protocol EXE构建通过。Android未变，沿用原434，未将Windows组件测试称为模拟器/手机成功。

限定解耦复查通过：Bridge writer仅依赖私有帧发布适配器，目录及句柄各自拥有并清理；不新增UI/网络反向依赖或共享状态，持久存储调用保持原实现。主代理检查diff及创建/失败/停止调用链。

证据和独立构建目录：`D:/tool/LinkOS/.builds/media-lock-audio-20261017-01a14d31`，含evidence/rename-probe.json、raw-move-summary.json、locked30-failure.json及rust-all-posix/system-camera-posix/release-posix日志。旧#460局部通过证据保留，不代表本版长时通过。

## 第二阶段

#466仅准备命令引号错误，未运行部署/设备测试，not-run释放。#467已通过：正式电脑端更新保留原配置，普通PID31604，原434手机保持。源码与三组件摘要分别source-posix.json/artifacts-posix.json，稳定交付delivery-posix，部署前配置/旧组件仅本地deployment-posix备份。

从零持续熄屏1800秒，180个约10秒快照中两路均streaming，每分钟确认Asleep。截止1800秒mic90667包、淘汰27（约0.03%，非零且不能称无丢包），camera18165包。实际系统视频48814个非黑样本，YAVG42.6646–91.6858，PTS1800.042；CABLE录音端1655个统计块、PTS1800.284。两个FFmpeg消费者exit0、无I/O错误。仅保存电平/亮度统计，未保存这30分钟媒体。wallSeconds1802.39，最终身份/信任权限/全部设置摘要一致。

精确停相机保留麦克风；用户准备好后录制CABLE单声道48k PCM16短样本speech-after-lock.wav（9.978秒）。峰值−2.469dBFS、整体RMS−28.512dBFS、削波0；用户试听明确“清楚连续，无明显杂音”，本次语音听感子项通过。没有客观延迟、频响、回声/SNR测量，不扩大为完整音频质量矩阵。录制/等待期间也有淘汰，最终停麦96238包/38淘汰；30分钟统计仍以截止点27为准，不隐去非零淘汰。

两路最后均stopped，手机服务dumpsys为空，FFmpeg/helper和ProgramData所属帧目录均已清理，正常应用留用；#467 passed释放。USB供电、100%电量、37°C、secure=false，本次证明无安全锁熄屏持续性，不证明PIN锁、断USB深度Doze或其他OEM。photo及RD-047保持。后续仅剩原未测授权撤回/其他厂商及延迟等矩阵。main fe16623仍有他人workbook未提交，保留本设计worktree/提交，未持合入票、不推送。
