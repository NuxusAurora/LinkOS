# 拍照实时画面与电脑成片展示 · 2026-10-19

实现位于codex/photo-live-preview，初始main 9d0f5ca，同步e4983d5的聊天等高源码/文档后在未提交合并工作树验证。用户明确选择保留系统相机、每次系统共享确认；协议媒体/对焦/原JPEG保持，详细约定见计划及外设维护指导。

## 第一阶段过程

- #571：前端25、TS/Vite、照片展示浏览器（宽760/窄360、加载/成片/不重复读取/错误重试/换设备迟到隔离）及已有摄像头翻转浏览器通过，主代理实际查看两尺寸截图。Rust129通过、1失败：image.thumbnail会放大小图，预期30px却返回1280px。没有运行Android及实际跨端测试，整票failed；测试进程、Vite与自己启动的AVD均结束后释放。
- 修复仅对超过1280边长图片调用thumbnail，新增带真实EXIF orientation=6的JPEG方向与小图不放大回归。实际EXE测试增加内存剪贴板快照保护，只有仍为该测试收到的照片时恢复，用户后来复制的内容保留。
- #583：Rust库5/二进制131、API客户端3、Android core109、应用APK和lint通过；测试APK编译发现仪器把PairingTarget传入只接受TrustedComputer的resume，整票failed，改用既有pair(payload)。#587双APK及正式custom-protocol EXE构建成功，SystemPhoto2与FileProvider隔离2通过；首次Provider测试包名错误已纠正为dev.linkos.app.FileProviderIsolationDeviceTest并实际重跑。跨端场景尚未执行，复查后先补仪器真实前台页面、临时文件和Room清理等待，#587按interrupted释放。生产源码与前序通过证据未变，下一票只重建测试APK并执行跨端场景。
- #592：补保留蓝牙照片路径后，应用/测试APK/lint通过；原生测试入口的PowerShell wrapper误把GNU --out当作common parameter，EXE/拍照未启动、剪贴板未改。等待自己AVD/qemu实际退出后failed释放，参数改为base64 JSON。后续呈现审查确认独立投屏终态窗口仍在前景，旧后台DOM有照片不足以满足“显示出来”；新增首次成片/错误的UI组合回调、主窗定位/滚动/前置与仅main窗口权限，历史读取/重试不重复抢焦点。后续须重建正式EXE并实际验证可见几何与焦点，旧#587仅证明旧呈现构建。

- #597：最终前端25、TS/Vite、Rust136及照片浏览器（含只呈现一次的回调）通过，正式EXE重建成功。实际系统拒绝清理通过；API36实际共享按钮为SHARE SCREEN，仪器缺此标签/页面已转换时仍寻找旧按钮，跨端失败。#599适配后实际系统相机AVC解码通过；相机固定竖屏，要求width>height的旋转断言失败，未拍照，强制结束留下本测试的绑定和零字节私有临时照片。
- #601：改为检查旋转请求后同ID持续视频，不把固定竖屏冒充横屏。最初重跑因旧绑定/零字节照片触发隔离和清理断言；确认唯一Photo Preview Test PC后用原界面解绑，仅删除上票所属0字节临时照片，未清空应用数据。随后完整运行OK (1 test)，32.507秒：系统拒绝、实际相机AVC解码（576×1280，50→112包）、旋转请求期间持续画面、TLS原JPEG接收/图片剪贴板、有界API、主窗自动前置/照片进入视口、完成/取消/精确电脑停止/断连清理全部通过。presentation的panel/photo/focused/visible均true，显示副本宽960。主代理查看实际成片截图，照片可见，既有传输完成浮层短暂覆盖上部；原剪贴板已恢复，测试收件已精确移除，隔离EXE与所属AVD/qemu实际退出。

## 版本与边界

最终集成运行提交4b849be68eac1f71b2f2421b92ab44729565d029保留main53dc35a的设备名/手机主动发起/剪贴板。用户进一步明确电脑选择拍照也应先开启相机、共享取景、确认后才拍，因此PeripheralActivity两端photo均自动打开SystemPhotoActivity，替代主线电脑自动快门默认；不增加LinkOS手机确认按钮，保留系统共享确认和系统快门。对应PeripheralBridge/SingleEnd仪器更新，协议宿主共享有界视频消费助手，真实显示仍由实际EXE验收。

#606最终第一阶段：前端25/TS/Vite、Rust库5+二进制140（18项硬件/宿主ignored）、core119、API客户端3、应用/测试APK/lint、正式custom-protocol EXE构建通过；Edge照片加载/显示/不重复读取/错误重试/迟到设备/360px通过。API36组件4通过；SingleEnd实际TLS一项22.058秒覆盖手机主动及电脑请求系统拍照、手机8包/电脑6包麦克风和两端剪贴板协商（不是实体听感/OS文本粘贴证据）。实际EXE一项39.852秒覆盖完整八路径，576×1280同ID视频36→117包，成片副本宽960，主窗panel/photo/focused/visible均true。主代理查看传输浮层正常消失后的无遮挡成片截图，确认原生主窗可见；原剪贴板恢复、精确测试收件和模拟器生成截图清理，私有照片目录空，所有所属Vite/host/EXE/AVD/qemu退出。

#606冻结输入406项摘要55727948d386be63d1148888c31f66d4f4458323c43417dd3c13d1868b81e6b9。SHA256：EXE 16e4734f6e6211e3c80c1a801980a87ce509fb125ca903c7843421e90cfd82aa；App 1f1947d6aa2d9295e40d72b74fd387c6518109cebb08a0b706214e17f2b41df2；测试APK 4a9a2973cadcbcc0466b3f7680455483837b69ad610ba222fba9fdfdc2fb5da8。测试结束提交前逐项摘要一致。随后同步main8e1c93a（相对53dc35a仅四项文字收尾）；protocol/peripheral-v1的authorization与desktop-api-v1的photo result只改系统相机流程说明，逐字段静态核对无字段/向量改变，运行内容保持，不重复业务构建。最终实体条目RD-071，并更新RD-070的拍照预期；待集中真机验收，未安装日常双端/发布/推送。

#601被测输入400项摘要a9a50bc034e0cb7fc540f70f21563b352e5abdb91304d6c47d47bd5a70f928dc；生产内容复用#597正式EXE与#592应用、#599测试APK，只变跨端断言脚本。SHA256：EXE 8129d4d66cbf9343425ce939bb2fc3d733f13bd47fa7330e31759d2d0bc30d24；App 61a393bda4dc711213fd98bd20590eace9ed5338cbf8fea0b66e8ca14dee8187；测试APK b61ac49620a0ddb5f5ac0c7054216ad288ee1453d56b881b07d4ae4554fe6021。

限定解耦审查：Activity只组合既有screenVideo且按自有ID结束；照片传输所有权仍归PhonePeripherals；Hub只接受完成photo ID，解码在锁外且输入/分辨率/输出有界；本机API与Tauri复用同一只读入口，UI代际隔离、组合回调与仅main权限不侵入媒体服务。结构结论与上述功能测试分别成立。

实际应用ios-hig-design/avoid-ai-design：沿用手机工具现有层级/按钮与简短状态，成片按比例完整显示；widgetkit：360/760尺寸适配及加载/成片/重试状态；activitykit：沿用共享终态清屏，首次成片定位且重试不重复前置。浏览器两尺寸已查看，原生实际取景/成片已查看；实体OEM对焦/受保护取景、真实Wi-Fi连续性/物理旋转、蓝牙照片兼容及系统界面仍待集中真机测试。没有安装日常双端、发布或推送。

## 本地合入与清理

#607固定候选06116be17e51a91807ced07e6e4a32614bdf20ef从main8e1c93ade8817a5663366e0bf7d4b5df1ffbab3a快进；实际main SHA/干净及406项输入逐项一致（只正规化行尾），最终含协议描述同步的输入摘要cd0ea6aa0f560564ff21cfc199199f9a48d8da8dab0251e46b8c9da1cd4b8397，核对后立即释放合入票。

测试/构建无活动依赖后，精确核对归属、跟踪与重解析点，删除D:/tool/LinkOS/.builds/photo-live-preview-20261019及本工作区android/.gradle、.kotlin、app/build、core/build、artifacts、windows/dist、src-tauri/gen，共12616文件/4063996905逻辑字节；不等同于测得的物理净释放。仅停止自有且日志确认空闲的Java进程37512/38328，删除两个依赖junction本身，共享.tools/node_modules目标保留。管理归档后附件为archived_worktree，原目录及Git worktree登记均已核对不存在；源码/提交及管理恢复快照保留。原安装包、日志、截图、报告和原始摘要文件已不可再取用，复跑按源码重建；共享测试profile不清空，已精确移除自己的收件/截图。

#608仅五文档静态收尾并移除自身workbook活动登记，无新业务/构建/测试/安装/发布/推送；实体RD-071仍待用户集中测试。
