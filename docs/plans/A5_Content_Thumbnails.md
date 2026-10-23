# A5 PDF、Office 与视频内容缩略图

2026-10-22 用户要求先补齐本项再开始 B；Office明确选择优先复用已有Office/LibreOffice，缺组件时提示，不捆绑大型引擎。基线main29130437，独立codex/a5-document-thumbnails。

## 实现与边界

1. 保留现有收件列表、搜索、筛选和160px图片副本；前端可见行两并发、60项内存缓存及generation失效机制扩展格式，不增自动扫描。
2. Hub仍唯一解析完成receive或持久历史device/id，拒绝重解析点；content_thumbnail适配器只接收已授权本地文件路径。PDF使用Windows.Data.Pdf第一页；Office向Windows Shell请求THUMBNAILONLY；视频优先Windows MediaComposition按比例抽取靠前帧，Shell作为回退，绝不用图标冒充内容。实际AppData收件位置的Shell位置依赖已由同SHA对照复现。
3. Office系统内容预览不可用时，使用已装LibreOffice将私有副本转PDF再渲染第一页。查App Paths及有限已知安装目录；独立配置禁宏/活动内容/不可信来源链接和Writer/Calc自动更新，不连接用户正在运行的文档实例，不安装软件。DOC/DOCX、XLS/XLSX、PPT/PPTX及ODF在白名单内；宏扩展名不接入。视频依赖系统解码器，损坏/加密/无组件明确失败。
4. 渲染进程在身份、锁与Tauri初始化前单独分支；父进程创建私有临时目录，worker先等gate，父进程将其加入kill-on-close作业后才放行。最多两worker，每进程768MiB、最多8子进程、PDF/视频24秒、Office90秒时限（仅thumbnail API100秒，其余30秒保持；CLI105秒）；PDF/Office源128MiB，视频2GiB，最终仍<=160px/512KiB JPEG。生成图像经原图片解码界限复核；结束清子树/临时文件，不改原件或持久收件元数据。

## 解耦约定

路径授权/任务状态归Hub，格式/系统组件/进程/临时资源归content_thumbnail，像素边界与JPEG编码归photo_preview，UI只读Preview。可选Office组件缺失不阻止PDF/视频或原打开操作。Tauri与HTTP复用同一业务服务；不引入网络/手机端/会话的反向依赖。后置检查追踪失败、超时、销毁、迟到结果及资源清理；功能验证和结构结论分开记录。

## 验证与顺序

先隔离编译，再按FIFO运行Node、TS/Vite、Rust相关模块与正式EXE构建。scripts/make-content-thumbnail-fixtures.py生成真实PDF、三种现代及三种旧Office和MP4；scripts/check-content-thumbnails-native.mjs在显式测试实例走本机API与真实WebView核对像素、原件SHA、错误与身份，浏览器content-thumbnails.check.cjs覆盖两并发/缺组件/迟到/销毁。宽窄/深色沿用收件定向预览。待第一阶段通过并提交，再将真实手机接收/不同组件机器/多屏DPI集中RD-088；未实际覆盖不计通过。

B1–B4在本轮完成后推进，本轮不安装日常、不发布或推送。
