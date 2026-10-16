# 手机设备优先布局验证

客户端日期2026-10-16。用户批准设备优先预览并授权修改；独立codex/phone-device-layout，基线5cbe14abaf03f40d5309b0a8c08c8d9b82d0873b。持久证据/产物D:/tool/LinkOS/.builds/phone-device-layout-20261016；预览源仅作设计参照，不将其浏览器检查当作应用验收。

## 状态

最终整合#339第一阶段通过，已包含main59ccd77运行内容，准确复用范围见下；真机RD-049待集中验收。无日常应用覆盖或推送。

## 范围与解耦

设备/聊天/设置、快捷入口、设置归位、草稿/intent、外设目录分区、投屏当前目标与全局停止。约定见Phone_Device_Layout计划；协议/core/Runtime不在本轮改动范围。后置代码结构检查待最终diff。

## 已知环境与准备记录

同仓库队列v1；#328为另一工作区活动回归，保留其状态。一次隔离纯编译启动后确认该票占用并立即Ctrl-C，输出只到Gradle单次daemon提示；未作为通过证据、未启动本轮设备测试。随后进程核对仅24312/45992指向feature-isolation的Gradle，另47820为其他任务的LinkOS_API36_B模拟器，本轮不停止或接管。该次未生成可交付证据。

本轮后续所有构建/回归/AVD在取得自身active/ready资格后执行。复用现有JDK/Gradle依赖缓存，项目缓存和输出隔离；共享缓存受Gradle锁和FIFO约束。

## 第一轮 #329（failed）

隔离Gradle core/test APK/lint构建成功，lint无Error；APK877f6a6f、仪器31723a4a。API36官方AVD LinkOS_API36/emulator-5580实际启动与设备页截图home-initial.png；23项仪器中20通过、3 UI失败（instrumentation-329.log）。既有三导航/草稿/密钥3项及其他纯仪器通过；新页测试初次节点查找/切页、名称按钮失败，保留错误与device-name-failure-329.txt（字段仍为旧名称，保存节点disabled）。

单跑新页两项同样失败，日志终端保留；未将旧截图或构建算通过。读取实际快照后补UiAutomation清缓存/等待新的可编辑节点及值落地，待重新验证。结构复核发现主窗不应订阅包含每帧Bitmap的CapturePreview，改投影为去重Boolean；确认/准备/实际共享分别展示阶段，导航选中沿用蓝色。#329应用/Gradle/AVD已停止后failed释放；模拟器短时-kill辅助进程无采集/监听资源，不操作其他工作区。

## 第二轮 #332（failed）

APK3b09a16d、仪器56f05d63；构建/lint通过、core同源复用。仪器23项中22通过（含草稿/重建/名称恢复），新首页测试对已选中“设备”节点调用无障碍click缺少action：诊断树显示当前页与selected导航存在，用户实际点选/其他导航正常。下一轮令测试从明确聊天态进入设备页，不修改产品选中语义。测试输出脚本GBK打印Unicode异常，但UTF8完整仪器日志已先落盘，以instrumentation-332.log判定失败；安装辅助截图与仪器启动短时重叠，启动截图不用于验收，后续独立visual脚本截图有效。

visual.py实际捕获设备/设置/聊天/文件分段/剪贴板/通道/权限/外设/目录/通知、浅深、320dp与1.3字体、横屏焦点；系统尺寸/字体/方向/主题均已恢复。横屏焦点截图未显示软键盘按键，不能作为完整IME通过；下一轮显式配置硬件键盘下显示IME并核对实际输入法状态。图形样式发现容器仍默认紫色，随后统一PhoneTheme蓝色主色/容器，permission特殊页缺失回退应用设置；发送成功返回消息分段。#331等待时撤回，补API34测试兼容保护与长名称限宽；#332清理后failed释放。

## 第三轮 #335（UI阶段passed）

135份Android输入摘要8b605e1f6d73f9fcd70c6e5a5cf1a0cc40aa215b36a01728e17b892c2fef054e，前后完全相同；APK7e0b13076d8828a6968affc46d87452932418874477d54b8b42e8ae60a5ecffe、仪器b839f39531934b63cac2d6e9c63cb425a2fac1ed19d40654e14ee729099a742f。core92与前轮同源复用；两APK及lint成功，仪器OK (23 tests)：三导航/密钥/草稿/重建/名称/独立入口/证书/运输分类/迁移/几何。完整build-335.log、instrumentation-335.log保存于持久根。

实际应用截图device/settings/chat等浅深、320dp/1.3字体、横竖均已查看；显式显示硬件键盘下IME，landscape-ime-state.txt及chat-landscape-ime-dark.png确认键盘实际显示，输入与发送仍可达。narrow大字内容可滚动，底部主导航稳定；未将空态截图作已连接或媒体动作成功证据。设置/尺寸/方向/字体/IME偏好恢复，应用/Gradle/AVD已停，票已释放。

限定解耦复核当前通过：纯UI快照/枚举回调→Main组合→既有Controller命令；CapturePreview只投影去重active布尔值；准确ID媒体停止与全局收件不受子页面销毁；协议/core/Runtime无本轮修改。预览示例未进入应用。真实活动媒体/接收/权限/OEM仍需第二阶段。

测试中main前进到b3c2770（会话隔离集成），本候选尚未含该提交，先保存本轮提交再按规定merge --no-commit --no-ff并复验。重叠的Main/PeripheralActivity所有权释放及新的TLS分页夹具需保留，最终阶段追加真实PeripheralBridgeDeviceTest（分区需先进入共享文件夹），不复用旧基线为新树通过。

## main同步

布局实现462b3d8、RD-049记录657c9c1后merge --no-commit --no-ff main(b3c2770)。逐项解决：Main权限回调同时刷新UI与releaseIfStopped；Peripheral保留section/onNewIntent/重建以及main started/owner释放，移除重复旧生命周期函数；四份文档保留双方新增段落；合并后的外设仪器先进入“共享文件夹”分区再开SAF。主线其余协议/worker/信任/通知/媒体原样保留。

追加复验使用main #330已构建的隔离Rust测试宿主副本bridge-host.exe（启动前逐项校验Rust输入与source-330；唯一peripheral_protocol尾空白规范化需核对rstrip）。宿主只输出本轮隔离目录/动态端口，使用AVD真实TLS/Camera2/长目录分页/伪能力拒绝/旋转/选择器取消/HOME；不触碰主线运行实例和真机。当前未运行，不提前声称通过。

## 最终整合 #337（passed）

141份Android输入摘要e0139746d2f01b41c84f7aafe80546976ed5ca06654db17d9d77f444fe4912d1，验证后逐项不变。core98全通过、两APK构建成功、lint0错误/25警告（保留既有警告，不等于零告警）；UI仪器23通过。实际TLS Camera2外设桥Android1项和Rust宿主1项通过：照片解码/文件校验、50长文件名多页、伪能力拒绝、内部页面/旋转/进入文件夹分区、SAF取消、返回主窗与最后HOME释放；源与回执见verification-337.json、build-337.log、instrumentation-337.log、bridge-device-337.log和bridge-host-337.log。

宿主启动前首次严格原始字节比对因换行差异退出，未启动联测。随后53份Rust输入通过与#330摘要比较：6份仅LF/CRLF不同，peripheral_protocol另有已记录尾空行规范化；通过对当前内容施加这两种限定变换重新算出原SHA，未接受其他内容差异。宿主副本SHA256 edba018e4fe3fc124ed2c7096ad40fdfe0d1bc58ffdc96736621b75056b4fabc。Windows业务无本轮修改，复用#330相关自动回归；不是新的系统剪贴板/声音或Windows横幅验收。

最终APK6da2de8ee28413444ed67c280230e475082ce3f487c83312ba4f435d22a362c7，仪器a83077e5ec757834f27a2181c620fec19e1e9ed1af0775862206c48d764b1f55，已保存artifacts/。最终device-final/settings-final实际查看；PhoneLayout/ChatScreen/PhoneTheme与#335一致，复用其浅深/窄大字/横竖真实IME证据，重叠生命周期另由本票实际联测覆盖。

限定解耦复核通过：读最终相对main差异及直接调用方；保留新主线owner集合/精确释放，UI不迁移业务状态、权限确认或采集资源，设置回调单向、共享状态只读，媒体停止准确id。Main不订阅Bitmap帧，页面切换/销毁解除UI订阅；新增外设section不改变Service取消归属。必要的Activity→Runtime组合依赖保留；无新协议或循环引用。功能测试与此结构结论分开。

清理：桥接reverse为空、应用服务为空、临时QR已移除，camera授权与存储app-op恢复，夹具目录/照片由仪器finally清理；宿主与Gradle结束、AVD kill后launcher稍延迟退出，随即确认会话结束且显式emulator-5580 get-state返回not found。#337释放时仅短时emulator退出辅助进程尚可见，无继续测试；实际退出已再次核实。

## 胶囊主线整合（59ccd77，#339通过）

合入前main前进到59ccd77：仅ChatService紧凑文字、LongEdgeIslandView字形/触区与两项几何仪器新增，以及对应文档。merge --no-commit --no-ff，三份文档保留双方新增段；无源码冲突。MainActivity、PeripheralActivity、Screen/Audio/Notification活动、PhoneLayout/ChatScreen/core/外设及Rust所有直接调用源码与#337逐项相同，外设桥背景关闭且不走胶囊绘制，可复用#337实际TLS证据；真实胶囊形状/四边触区同59ccd77 #336已验输入，复用该专项视觉，仍重建最终两APK并重跑含新增几何的完整UI组合。静态/实际预览保持阶段边界，不能把历史记录扩大为新实体机通过。

#339最终141输入摘要febee11d4bd39e25726ea4c7e2d967b6ac6275ccd969d042c5dae1b8fc30c513前后相同；core98同源复用#337（Gradle确认UP-TO-DATE），两APK/lint0错误/25警告通过，实际UI组合OK (24 tests)。proof为verification-339.json；reuse-337-in-339.json明确仅上述三份Android输入改变（新增仪器实际组合总数以runner24为准，不按注解文本计数）。UI/胶囊与业务边界静态复核通过，保留精确owner/服务取消，未增反向引用。

最终交付APK ce1115319cc45dd907d89ca1ac20f9ea7be943b192462c89ec1470949b5c201e，仪器ea249385920b9e879cd54949049614e77422ac58db85c376aacfec7bb90304ac，artifacts/同名文件已更新为此最终版本，#337旧APK不再作为交付保留。最终device-final/settings-final亦来自该APK；其余相同PhoneLayout/ChatScreen/PhoneTheme视觉沿用#335，胶囊专项沿用主线#336。服务/reverse为空，AVD会话/Gradle结束且显式5580目标not found；仅短时emulator退出辅助进程按SDK延迟自行结束。没有新真机/系统媒体验收。

## 本地合入、主线核对与归档

#341取得active/ready后确认两checkout干净、目标main无运行占用，固定e89108dd199ff1ebf46375de18e5bd2621d09c72包含最新59ccd7748f58a2eac5f33ca86e85e71e87a5c18b；在D:/tool/LinkOS执行merge --ff-only，实际main准确指向候选并保持干净。布局提交462b3d8、主线整合0501982/aa63cb4及RD-049记录均包含，未推送。

主线初次原始字节检查在android/gradlew.bat处退出1；编排未据该失败中断，#341释放note误写“141完全相同”，此处明确纠正。再次逐项核对确认140份输入原始字节相同，唯一bat对LF/CRLF作限定变换后重算得到#339原SHA，与.gitattributes的bat CRLF规则相符，脚本内容无差异；最终main-verification.json changed=[]/line_endings_only=[android/gradlew.bat]。主线校验是对实际main文件的静态核对，业务结果限定复用#339/#337，不声称额外运行main设备测试。

管理工具已将C:/Users/jacky/.codex/worktrees/phone-device-layout/LinkOS保存为archived_worktree；附件、Git登记和磁盘目录移除均已核对。持久APK/报告/截图/验证JSON位于本任务D盘稳定根，命令副本在commands/（历史WORK路径需调整）。精确核对D盘task-cache无reparse后清理该目录及自己的bridge-host.exe副本，移除23389994字节（约22.31MiB）；C盘worktree构建目录由管理归档一并回收，本轮未另统计其大小。共享JDK/Gradle/Cargo和其他worktree未删除。清理回执cleanup.json，#343仅文档收尾。
