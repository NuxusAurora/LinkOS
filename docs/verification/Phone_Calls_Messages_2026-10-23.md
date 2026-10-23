# 电话平台调查、通知回复与面板重做

## 当前结论

用户后续改定默认“耳机连接手机，手机处理音频；电脑提醒/显式控制”。已在Phone_Calls_Messages方案和维护指导覆盖旧默认；Windows音频实验失败只保留为历史，不再阻塞这一方案。此次静态追踪PhoneNotifications原通知动作→NotificationController可信会话/revision→Windows通知Hub/UI及notification_action，已有通用原动作路径可复用；未新增功能代码、改变系统耳机连接、替换拨号器或执行电话真机测试，独立接听/挂断控制仍未完成。默认方案调整不扩大RD-091已登记的消息/界面结果。

基线`7d65688dfb8f03a9ce73a67d1e300737b98df422`；消息实现`f61836766bbd310a81cb9fd8df810d1e15ea8cba`；用户要求的简约视觉重做`b5a87ab551553a61e38992b21f13db3ebae621a0`。通知回复反馈与界面第一阶段通过；**电脑接听及双向电话音频尚未实现**，平台注册前置验证失败，不能将本轮消息/界面通过算作电话通过。未替换日常客户端、未发布或推送。实体新增范围统一见RD-091。

## 已实现

- 通知Hub为每条revision暴露`result`：idle、pending、submitted、dismissed、locked、expired、disabled、failed、unknown。10秒超时不能自动重发；不依赖UI轮询才判超时，迟到/旧revision/其他session回执不会改成成功；输出命令增加session/id/revision精确匹配。
- UI按条显示反馈、发送期间防重复，保留当前revision草稿；无原生直接回复动作提示手机回复。submitted只表示交给手机应用，不宣称送达。原手机协议和Android执行器未改；新增字段仅为桌面快照，已更新desktop-api-v1。
- 简约界面沿用现有模块：LinkOS标题、通知/聊天/外观短入口，设备与开关同排，细分隔和留白，浅灰回复输入区、深色发送按钮、圆角与浅深色对应。使用实际Microsoft YaHei UI中文字体，保持48–112px小球、22px字号/150%间距、约36px聊天输入、原菜单/草稿/未读生命周期。

## 检查与失败记录

| 票号 | 实际范围和结果 |
| --- | --- |
| #922 | Win11企业版10.0.26300只读WinRT探针退出0；API可枚举1电话候选，裸进程无包身份。仅探针检查通过。 |
| #923 | 裸EXE RequestAccess返回DeniedBySystem；独立开发包身份及phoneCall/phoneLineTransportManagement下返回Allowed，但RegisterApp后IsRegistered仍false，未执行Connect或真实电话。登记failed；探针退出，自有包及注册移除，未导入证书/移除Phone Link/更改系统配对。 |
| #924 | 预期红测：新增逐条结果测试在旧实现缺少result处失败，编译成功；退出释放后修复。 |
| #925 | 消息子范围：Node35、通知Rust11、chat1、clipboard13（1项既有真实剪贴板用例忽略）、transfer12、探针参数1通过；TS/Vite及Windows debug构建通过。Edge通知中心15、回复6与浅深/320px/22px检查通过；补拍首次定位textarea歧义，限定通知选择器后通过，未改产品修复该测试命令。 |
| #926 | 视觉首版：Node35、TS/Vite、custom-protocol Windows构建、Edge通知15/回复6/外观6/角标矩阵通过。预览后改进字体栈及次要文字对比度。 |
| #927 | 最终视觉：TS/Vite/custom-protocol构建、Edge通知15/回复6/外观6/角标矩阵通过，复用#926未变Node35；实看浅深400×620、320px/22px与长文本滚动，CDP实际字体Microsoft YaHei UI。 |
| #928 | b5a87ab的共享样式补查：主窗口notification-preview夹具1000/320px无横向溢出、原回复仅发一次、同步开关可达；未改代码。 |
| #930 | 带身份桌面探针等待5秒、21次核对，IsRegistered始终false；参数测试1通过。排除仅为立即读取过早，电话门禁failed。 |
| #931 | 直接启动与IApplicationActivationManager系统激活均取得正确Package/AUMID和AccessAllowed，注册仍false；参数测试2通过。两进程退出、自有开发包移除，电话门禁failed。 |
| #932–933 | UWP开发包注册但启动失败；补已安装VC运行库依赖仍失败。仅宿主失败，不能作为电话API结论；自有包均移除。 |
| #934 | 修正CoreApplication入口为MTA后，标准UWP/CoreWindow成功激活、枚举并写出报告；工作线程RequestAccess返回DeniedBySystem。退出码1，电话门禁failed；临时包移除。 |
| #935 | UWP经CoreDispatcher在实际HasThreadAccess=true线程发起授权、保持事件处理，仍DeniedBySystem；报告ready=false，退出1，电话门禁failed。未注册/连接，进程退出、临时包移除。 |
| #936 | 带身份桌面探针在Allowed后先ConnectAsync再RegisterApp：connected=false、路由CannotRouteToLocalDevice，注册21次仍false；参数测试2通过。电话门禁failed，进程退出、自有包移除。 |

最后Windows custom-protocol EXE SHA256：`c8417918de1fbae3c9dbd0f75a00e14f8e1663c455e02d27eafc42b0da7cad53`。有既有未使用代码警告，未扩展修订。浏览器均为独立夹具和headless Edge，不生成产品假在线设备，不发送真实消息。1438预览与自有浏览器/构建进程均已结束，所有本票已释放；没有实体听感或真实应用送达回执。

复跑：在独立worktree和输出目录先FIFO，`npm test`、`npm run build`、`cargo test --offline --manifest-path windows/src-tauri/Cargo.toml notifications::tests`；原消息检查补chat/clipboard/transfer相关过滤。最终包内UI用`cargo build --offline --features tauri/custom-protocol --manifest-path windows/src-tauri/Cargo.toml`。Vite通过createServer显式cacheDir指向任务目录，随后运行`check-notification-center.mjs`、`check-notification-replies.mjs`、`check-floating-appearance.mjs`及`check-notification-badge.mjs`，URL为测试夹具。初次Vite曾使用共享node_modules/.vite依赖预构建，后续已隔离；不删除共享依赖缓存。

## 解耦与设计复核

消息状态仍只归notifications Hub；展示函数notification-reply.mjs只映射文案，不拥有网络、系统权限或持久化状态，UI/API共用同一快照。CSS及设置markup仅影响既有主窗/浮窗调用方，ID、命令及路由未变。手机仍只执行本地PendingIntent，未把Windows电话接口耦合到通知或媒体Hub。限定检查通过，不代表未实现电话模块已通过解耦验收。

已读HIG、widgetkit及advanced参考、activitykit及patterns参考、avoid-ai-design及目录参考；实际落实信息层级、44px操作、窄窗/大字、紧凑/展开状态及减少动效，采用既有设计系统内的局部调整。浅深色及大字已实际预览；Windows原生DPI/多屏、真实手机/消息应用仍待RD-091，未做Apple API或平台原生评分。

## 电话未完成项与续接

标准电话路径的本机注册未成功，原因尚未确认，不能推断所有第三方/所有系统都不支持。已实际排除注册读取延迟、缺少AUMID/未系统激活、只有桌面宿主及授权不在UI线程、连接顺序这几种局部假设。Windows电话/蓝牙服务PhoneSvc、BTAGService、bthserv当时运行；没有启动/停止服务。Bluetooth已配对筛选器能枚举目标手机，但接口的Pairing=false不是父设备是否已配对的证据，输出已改成selected_by_paired_filter；没有重配、改驱动或清用户设置。

设计分支保留未提交的实验诊断源码：独立crate的Cargo.toml/lock、build.rs、src/main.rs、src/uwp.rs及package/UwpManifest.xml。包括AppInfo/AUMID、21次有界复查、create_new绝对报告路径、明确候选的connect-first及可选uwp-probe宿主；不依赖产品Tauri/UI/通知或媒体服务。两种宿主均编译，参数测试2项通过；UWP成功运行但退出1，且所有实际电话门禁失败，**不作为已通过电话功能提交/合入**。本次只提交调查文字，main仍无电话Hub/API或通话控制。

当前实验源集合摘要`f1ac9048a457f8dc58be52e17340fc94128f633505b0a5b6f2de99b565eb84c5`，按上述六个相对路径的`路径:文件SHA256小写`依次以LF连接后作UTF-8 SHA256，仅标识交接时磁盘内容，不将不同宿主历次测试冒充同一版本。限定解耦复核：实验crate/可选宿主不被产品引用，命令参数显式选择候选，报告不覆盖既有文件，开发身份与报告归本探针；功能门禁未通过、UWP退出1仍为保留项，不能作为产品平台适配器使用。

最小复现边界：Win11企业版10.0.26300/x64；独立开发身份仅声明phoneCall/phoneLineTransportManagement，桌面宿主另有runFullTrust/unvirtualizedResources，UWP另有bluetooth。桌面设置LINKOS_CALL_PROBE_IDENTITY=1构建，UWP以`cargo build --locked --offline --features uwp-probe --manifest-path windows/phone-calls/Cargo.toml`构建；分别使用独立CARGO_TARGET_DIR。只在既有开发模式下注册自有开发包，保留准确候选sha256，不放入真实设备名/设备ID。系统激活使用PackageFamilyName!Probe及AO_NOERRORUI，不用设计模式或私有API；完成检查后注销仅本探针新建注册、移除自有包。下一步需要确认Windows受支持的调用契约或在其他兼容Windows/蓝牙环境验证；无证据时不补虚构能力令牌、不假设增加任意权限可修复，不向外提交未经授权的支持工单。

官方依据：[包身份](https://learn.microsoft.com/en-us/windows/apps/desktop/modernize/grant-identity-to-nonpackaged-apps)、[系统应用激活](https://learn.microsoft.com/en-us/windows/win32/api/shobjidl_core/nf-shobjidl_core-iapplicationactivationmanager-activateapplication)、[CoreApplication与MTA入口](https://learn.microsoft.com/en-us/uwp/api/windows.applicationmodel.core.coreapplication)、[能力声明](https://learn.microsoft.com/en-us/windows/apps/package-and-deploy/app-capability-declarations)。这些文档不能替代本机注册或双向声音的成功证据。

方案保留`docs/plans/Phone_Calls_Messages.md`，新产品电话入口/API及双向声音尚无交付。消息真实送达与OEM后台/锁屏不能靠模拟器或submitted证明，按唯一清单后续集中验收。

## 产物与空间

交付预览保存在本聊天visualizations目录，作为用户查看的新版界面参考，不是运行中客户端截图。已核对无活动占用、无跟踪内容及重解析点后，删除5775文件/7,891,594,073逻辑字节：桌面target、dist、Vite独占缓存、原始截图/日志与临时诊断包。原始证据不再可用，上述版本/票号/关键摘要为保留结论；两张用户交付预览保留。自有node_modules junction已解除，共享依赖目标保持；初次共享依赖预构建缓存没有删除。

此前为Windows音频故障复现暂留probe-target、uwp-target及exercise/compare脚本；用户随后改定手机音频默认，解除本轮对这些产物的依赖。已核对绝对路径、无活动进程/临时包、无跟踪内容与重解析点，删除`D:/tool/LinkOS/.builds/phone-calls-messages-20261023`整目录：2573文件/888,769,475逻辑字节，实际目录不存在。实验源码仍在独立worktree，不归档或丢弃；旧脚本/构建不再可用，重现旧实验须按源码和文字配方重新准备。无主线安装、生产身份、用户收件或共享依赖改动。

续查早先另删除12文件/2,106,707逻辑字节：两个已移除临时包的本地文件副本及本轮JSON原始报告；已核对无本任务进程/包、无Git跟踪或重解析点，目录实际不存在。#930–936原始报告不再可用，保留本节文字结果；之后的剩余产物删除见前段，计数不重复。
