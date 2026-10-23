# A5 PDF、Office、视频内容缩略图

实现 `c3255b6`，基线main `29130437d206ab5701e7b216bdcf7817367d1e90`，独立`codex/a5-document-thumbnails`。用户选择复用已有Office/LibreOffice、缺组件时提示。计划与边界见[A5设计](../plans/A5_Content_Thumbnails.md)，维护入口为desktop-workspace指导。实现与第一阶段已完成，实体扩展归RD-088；本轮不替换日常、不发布或推送。B从B1自动连接体验开始，按原对标计划推进。

## 实现与依赖

Hub仍按完成收件/持久历史的device/id定位并拒绝重解析点，Tauri和HTTP复用同一服务。content_thumbnail独占格式、工作进程、作业对象和临时目录；图片沿用原photo_preview。PDF用Windows.Data.Pdf渲染第一页，视频用Windows MediaComposition按比例抽靠前帧，Shell内容缩略图仅作回退。Office先取系统内容图，缺失/纯色空图用已安装LibreOffice将私有副本转PDF再渲染；不安装或捆绑引擎、不操作用户已有Office实例。

Office白名单为DOC/DOCX、XLS/XLSX、PPT/PPTX、ODT/ODS/ODP，宏扩展名不接入；视频白名单MP4/M4V/MOV/MKV/AVI/WebM/WMV/3GP仍依赖系统解码器。PDF/Office源128MiB、视频2GiB；最终160px/512KiB JPEG，保留图片原32MiB/8192边长/25MP/128MiB解码界限。格式头拒绝明显伪装/损坏文档。Office私有配置禁宏、活动内容、不可信来源链接和Writer/Calc自动更新，原件不写入。

最多两工作进程，先等待gate再进入kill-on-close作业，单进程768MiB、最多8子进程；PDF/视频24秒、Office90秒，只有thumbnail HTTP放宽至100秒、CLI105秒/正式上下文子进程110秒，其余预算保持。结束先停止并等待作业内进程归零再清目录。界面仍只处理Preview，保留可见行两并发、60项内存缓存、generation失效和销毁清理；缺Office组件显示“缺少组件”及具体提示，失败仍可打开原件。退役行不再更新，已开始的后台工作在预算内收尾；没有新增磁盘缩略图缓存或收件元数据版本。

## 第一阶段与证据范围

Windows 11企业版10.0.26300/Build26300，Edge renderer及实际release EXE/WebView。未修改Android，未运行APK/AVD或真实手机收件；本机渲染成功不等于不同Office/编解码器、手机端到端或全部DPI验收。

- #895：Node33、TS/Vite四入口、Rust content_thumbnail3/photo_preview2/transfer12/desktop_operations3/local_api10通过，Edge新增格式/两并发/缺组件/退役/销毁及原收件搜索/设备隔离/失败、360/720/1440/深色预览通过。
- #896：最终视频实现的Rust3及优化EXE、实际收件位置PDF、DOC/DOCX、XLS/XLSX、PPTX、MP4七种有效内容、三损坏/错误设备拒绝、原件SHA与临时目录清理、真实WebView通过；逐张检查发现旧PPT为系统纯黑图，故本票整体如实failed，不计该PPT通过。
- #897：补纯色系统Office图回退，Rust4和优化EXE通过；实际PPT及三损坏文件、错误设备、内容像素与真实WebView、原件SHA和新临时目录无残留通过，逐图确认蓝色标题/正文。复用上面未变的七格式和其他测试有效子范围；共31个不同Rust相关用例及Node33。未重复全库/双端回归。

实际MP4抽帧约680ms、PDF约594ms；Office冷生成约25–40秒（最终PPT约29秒）。八种真实内容图和原生列表均已查看，PDF确认红色第一页而非蓝色第二页；旧PPT不再是黑图。Office不同安装/缺组件机器、其他编解码器/旋转/DRM、加密文档、多屏DPI及手机真实接收仍待RD-088。最终版本没有再人为耗尽90秒预算触发超时；作业结束/目录清理已实测，超时异常矩阵仍留集中验收。

最终10输入文件名/SHA映射JSON摘要：`bdc1ce8a6226fc35d3dbe336f9585d784078face6a3d10d96ae731ec2cc85f3d`，测试结束逐项未变。EXE 22,952,448字节，SHA256 `7e76b04745b66823bd6b4c2943bf951795ca7a2227379c829a062cacb0f235f1`；为含真实前端的优化EXE，不是新的签名发布安装包。保留原8项未使用导入/代码警告，没有无关修复。

## 复跑入口

FIFO资格下，Windows目录`npm test`、`npm run build`；Cargo定向`content_thumbnail::tests`、`photo_preview::tests`、`transfer::tests`、`desktop_operations::tests`、`local_api::tests`及`cargo build --offline --release --features tauri/custom-protocol --bin linkos`，指定独占CARGO_TARGET_DIR。前端Vite独占端口1461，PLAYWRIGHT_MODULE/LINKOS_BROWSER/LINKOS_UI_URL/LINKOS_UI_OUTPUT使用本任务路径，运行`windows/tests/content-thumbnails.check.cjs`、`inbox-content.check.cjs`。

当前工作区依赖加载工具返回的Python运行`scripts/make-content-thumbnail-fixtures.py <独占fixtures> --ffmpeg <已有ffmpeg> --libreoffice <已有soffice.exe>`；调用已有.com控制台入口生成旧Office夹具。随后`node scripts/check-content-thumbnails-native.mjs <repo> <EXE> <fixtures> <独占输出> [精确夹具名]`；脚本仅创建显式隔离测试实例，按本机API及真实WebView验收，核对SHA/像素/清理并停止实例。默认全格式，限定名称用于有证据复用的定向修复；不指向日常数据。安装组件后重启LinkOS可清除原缺组件的内存失败缓存。

## 失败更正与结构复查

#893夹具首次40秒转换超时；#894原生脚本错误依赖CLI隐藏的业务错误文案，且暴露清临时目录时序问题，后修成状态码判定及等待作业归零。#895实际AppData收件位置的MP4 Shell失败；同SHA在D盘夹具成功，sharing1/5/7与四种job flags排除文件锁/限额后，以直接媒体抽帧修复。#896黑图为视觉失败，由#897回退与像素验收更正。另一个正常桌面诊断命令被PowerShell拆分`-env:`参数，精确停止自有10516/36028，不作为产品故障或通过证据；一次PowerShell WinRT诊断在COM集合方法调用处停止，不作为最终抽帧证据。

限定解耦复查通过：检查最终diff及Hub→适配器→photo_preview、Tauri/HTTP组合和inbox调用链。授权/历史仍由Hub拥有，适配器不依赖UI、手机、会话或修改其状态；只有组合入口和格式契约扩展。临时文件/子树/并发由适配器收尾，UI只读副本、迟到与销毁不回写旧行；原图片、信任、持久历史与打开操作保持。依赖Windows系统组件及可选本机Office引擎是明确的系统边界；没有为此重构无关模块。功能证据与本结构结论分别成立。

实际读取并应用ios-hig-design、widgetkit及advanced参考、avoid-ai-design及检测/方向参考：沿用收件内容优先、72/56px等比显示、系统字体与既有深浅色/焦点/打开操作，仅增加短错误与可访问描述，不增说明卡片或装饰。原生截图为实际文件，宽窄/深色为明确夹具；不扩展为真实多屏DPI/手机视觉通过。

## 合入与清理

第一阶段通过后立即提交实现c3255b6，409e5a67保存RD-088与维护文档。#898将main从`29130437d206ab5701e7b216bdcf7817367d1e90`快进固定候选`409e5a67e5831651ee122e75c4236921250febc7`；HEAD/分支/工作区干净，windows/scripts/protocol与已验收实现Git对象一致，检查后立即释放。未推送。

已清理19个确切目录、13,918文件/9,755,336,651逻辑字节：自有`.builds/a5-document-thumbnails-20261022`、worktree前端dist、四个明确隔离thumb实例及13个自有诊断/失败worker临时目录；全部目标确认不存在。递归前逐项核对绝对路径、无重解析点/活动进程/跟踪源码，node_modules junction仅解除入口，共享依赖/日常安装/用户数据保持。未测净磁盘释放量；原始截图、日志、夹具、源码摘要JSON和EXE已删除，不再可用，复跑从已提交源码重建。自有workbook活动记录移除时逐项确认之前内容与HEAD一致，其他记录保持。

管理worktree `C:/Users/jacky/.codex/worktrees/a5-document-thumbnails/LinkOS`已归档；附件为archived_worktree、磁盘目录不存在且Git worktree登记移除均已核对，Git历史/恢复快照及共享依赖保持，未验证归档恢复。#899仅本记录与HANDOFF两文档静态收尾，不追加运行/设备验收。
