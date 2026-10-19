# 任一端操作（2026-10-19）

后续集成更新：用户在拍照实时画面任务明确电脑选择拍照也先开启相机、共享取景并确认才拍；当前两端photo均自动打开系统相机流程，系统共享确认与系统快门保留。以下原电脑autoPhoto默认已被替代，手机主动发起/剪贴板及底层门控仍保留；当前入口见Photo_Live_Preview.md、RD-071。

用户要求手机也能开启麦克风、拍照给电脑，以及任一端开关剪贴板，避免双端重复操作。随后明确电脑拍照也必须不碰手机直接拍下，取代旧的电脑请求→手机系统快门流程。手机主动拍照仍用系统相机；电脑请求走现有Camera2高质量JPEG与自动对焦/测光门控，原照片传输和图片准备路径不变。两端需包含本实现；Android系统权限/后台启动限制继续保留，不绕过系统确认。

## 解耦约定（补充现状基线）

PeripheralController与Windows Hub继续独占请求/会话/超时；手机UI只发startLocal命令。手机start使用随机ID，Windows在原认证会话准备接收后回送同ID请求；失败只结清该请求。取消/断连/超时使迟到回送失效，无重连重放。PhonePeripherals只呈现，Activity只请求系统权限及启动现有采集/系统相机，CaptureService、PhonePeripherals/TransferController和Bridge分别保留硬件、照片传输与接收资源所有权。慢桥启动不持Hub锁，停止/撤销后重查预约。现有相机/麦克风桥可替换测试；不引入UI反向依赖或共用业务管理器。

请求的local标记只由core匹配手机待启动ID后赋值，不在网络接受外部local字段。Activity只据此选择手机系统相机或电脑直拍，不在UI拥有快门计时。CaptureService独占autoPhotoId/相机代际/五秒对焦超时和原十五秒JPEG超时；AutoPhotoGate只判断至少三帧、300ms后AF已结束且AE就绪，AF扫描期间不拍，已结束但未合焦的锁定结果按系统快门惯例允许拍下，真实清晰度待验，关闭/取消清理该代所有回调。固定焦点或缺省结果有明确适配，不改变实时摄像头/麦克风桥。API依据：[Android CaptureRequest](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest)和[CaptureResult](https://developer.android.com/reference/android/hardware/camera2/CaptureResult)。实体清晰度仍须实际验收。

手机Start必须同步预约任务，再在Hub登记的有界worker准备接收桥，不能堵塞session reader。预约任务受原16个活跃任务上限；启动计数在派生worker前登记，服务停止等待其结束和桥退出。取消在worker开始前也能定位原任务，准备前后都检查会话/任务存活；失败只发对应状态。已完成worker句柄及时回收，UI快照不等待慢启动；功能测试与此边界回归分别记录。

剪贴板以现有Hub作为两端命令的串行点：clipboard_set为显式动作，clipboard_mode只报告状态。Windows先保存唯一可信手机选择再回送实际设置；手机通过注入的持久化回调保存后仅回复mode，避免命令回环。配置失败不发布开启，另一手机不能抢占或关闭当前手机；连接只协商已有模式。OS访问继续隔离在Access/Port，UI读取快照，不持有文本。关闭/撤销清理pending与去重；保留原2048/4096字节、限速、ACK、敏感标记与焦点限制。

手机离线的显式开关保存enabled/pending两个布尔值，下一认证会话发送一次设置；收到电脑实际设置后清pending，普通重连只发mode。它不保存或补发正文。电脑入口当前仍要求连接手机后操作。关闭即使保存失败也在内存停止共享并报告错误；保存失败的重启持久效果不保证。

## 验证

两端契约及状态机：任一端开关、持久化失败、多手机隔离、交叉命令顺序、防回环、无重连重放；手机start匹配、PC拒绝、取消/超时迟到、原会话约束、蓝牙实时拒绝、桥失败/撤销。FIFO下core/Rust/前端、两APK/lint；API36实际原生单端入口/权限/状态/系统照片与TLS。最后复查上述调用方向、资源归属和清理路径。真实硬件/声音、OEM后台及日常安装留唯一真机待测清单。

### 单端音频接收选择与页面恢复（2026-10-19）

电脑存在多个虚拟接收端时，`peripheral_audio_choices`只响应本会话保留的手机麦克风start；手机页面展示最多8个短名称选项，点击选项以新ID发起带uint32 audio的start。仅接受当前pending麦克风的有界列表，断连清空；电脑重新核对虚拟接收列表，桥启动成功后才记本会话偏好。桌面后续未指定audio也可沿用该偏好。普通扬声器不入列表，不修改系统默认。系统适配仍仅由Windows Hub/media_bridge负责，核心只持有不可变选项；拒绝/取消/迟到回包不得采集。

PeripheralActivity的自动启动在onPostResume后投递到窗口队列，避免RESUMED之前消费startId而跳过系统相机/采集。测试覆盖选择前零桥启动、无效输出拒绝、启动失败不记偏好、pending关联/断连清空及真实TLS手机系统照片、双向麦克风、电脑直拍。第一阶段#589发现相机未自动打开与多个虚拟端需手机选择；修复后证据另见本轮验证报告，不能沿用失败票。

对焦兼容：API36的NOT_FOCUSED_LOCKED表示一次对焦已结束，按Android Camera2Basic官方快门流程接受该终态；不把ACTIVE/PASSIVE_SCAN当完成。来源 https://android.googlesource.com/platform/developers/samples/android/+/refs/heads/main/media/Camera2Basic/kotlinApp/Application/src/main/java/com/example/android/camera2basic/Camera2BasicFragment.kt 。五秒仍未结束/测光未稳则失败；JPEG分辨率/质量与原传输保持，真实清晰度需真机。#595接收目录准备错误已补wrapper；12项组件实际11通过，firstScreen因先授CAMERA违背其前置失败，队列note中12pass为记载错误，以本条及下一轮结果为准。
