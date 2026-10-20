# 文档右键插入手机照片

2026-10-20用户要求“写文档时，右键插入手机照片，与copy/paste同级；主流都覆盖”。设计/解耦约定见`docs/plans/Document_Photo_Insert.md`，构建/安装/卸载及实际支持边界集中`integrations/document-photo/README.md`。最终#646构建/36桥回归/实际COM激活卸载、Chrome155与Edge155真实扩展/native/图片解码及可信paste、原位置和取消/导航/切tab/正文替换/剪贴板及前台变化拒绝通过；Writer仅包/语法静态。限定解耦通过，准确摘要/失败更正在`docs/verification/Document_Photo_Insert_2026-10-20.md`；真实软件/手机仍待唯一清单，不以域名或源文件存在宣称全部软件可用。

## 入口与边界

- `bridge/PhotoSession.cs`：`IPhotoApi`替换边界、现有DPAPI清单与严格loopback HTTP、设备去重、同设备/同photo请求ID关联、四分钟轮询、精确stop、完成原图路径/大小/JPEG及重解析点校验；完成照片不删除、不创建第二业务Hub。
- `office/OfficeAddin.cs`、`office/ribbon.xml`：同一COM类实现生命周期/IRibbonExtensibility。宿主STA拥有原Range/Document；后台仅API与轮询，恢复STA后仅原可写文档的折叠Range `AddPicture(...,false,true,range)`，不保存/替换文字。Word官方catalog中Text/List/Table/TableCell/TextTable五类菜单均一级项；忙时同项可取消，退出取消，不落到新ActiveDocument。成功尝试显示原文档窗口。
- `bridge/NativeHost.cs`、`BrowserTarget.cs`：精确扩展origin、16KiB有界UTF8帧、仅begin/poll/paste/cancel且拒绝重复/额外字段，无调用方路径/命令/API透传。native拥有一次PhotoSession与原浏览器HWND/PID/启动戳；复制后核对原前台、修饰键、文件剪贴板及序号才SendInput一次Ctrl+V，失败不转其他App。Windows输入与焦点之间无跨进程原子事务，不将“已发送”当作厂商编辑器的成功ACK。
- `browser/manifest.json`、`background.js`、`content.js`：明确域名列表/两权限，无任意网站或网页直连本机API。保存tab/frame/document token/URL/原可编辑节点与Range，导航/替换失效拒绝，支持同源隐藏输入iframe，受限跨域按独立frame；只识别标准网页菜单，不伪称任意自绘菜单兼容。主窗拍照预览仍原行为，浏览器只恢复仍active的原tab/窗口。
- `writer/document_photo.py`、Jobs/ProtocolHandler配置：UNO文档事件附加拦截器，点击时保存该文档TextCursor；工作线程只启动自己的`--photo`桥并读其一份有界结果，AsyncCallback返回UI后嵌入Graphic，取消/disposing结束自己子进程请求。无宿主环境时只做OXT/XML/Python静态检查，仍待实际UNO验证。
- `scripts/build-document-photo.ps1`、`install-document-photo.ps1`：独立包构建、当前用户CLR COM/Word/WPS/native host注册与精确归属卸载；Plan默认不写。禁止改安全策略/强制安装扩展、停止用户编辑器或覆盖他人注册。没有新Android或本机HTTP契约，因此不改protocol、主程序或重新打原APK。

## 更新与验收

从自身worktree改动，共享测试票。正常/单多手机/离线、同ID、取消/超时/迟到、已关闭/只读/受保护/切文档、原图方向/质量、不同Word/WPS位数版本、Writer事件及关闭、浏览器安装/标准与自绘菜单/iframe/刷新导航/正文替换/切tab/焦点/剪贴板/真实富文本图像支持分别核对。脚本/测试入口及票号禁止跳过；所有适配器只消费既有已授权拍照，系统确认保持。

`tests/BridgeTests.cs`通过可注入API/宿主对象验证归属与STA/嵌入；`tests/NativeTestHost.cs`仅测试构建；`tests/browser-check.cjs`实际Chrome/Edge扩展+自有窗口+OS图片剪贴板+可信paste，明确使用本地夹具/替代业务API。真实服务菜单结构和原生Word/WPS/Writer需第二阶段逐项登记，不以同属Chromium自动算通过。

源码审查需追踪取消的精确ID、UI线程、原节点/文档归属、当前用户凭据不出桥、原图不改及所有注册/子进程/剪贴板清理。功能与解耦结论分开。主代理直接审查，不派子代理。635/636/637/639/640失败与643排队误启动必须保留准确文字更正；643不计通过，最终复验须重新持active票。
