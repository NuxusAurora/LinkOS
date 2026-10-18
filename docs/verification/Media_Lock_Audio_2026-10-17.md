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

待更新电脑端保留配置后，从零执行双采集30分钟熄屏，实际系统视频与CABLE录音端持续消费；然后短语音采样、客观检查和用户试听。当前长时/实际音质未通过。状态统一RD-051，photo及RD-047保持。
