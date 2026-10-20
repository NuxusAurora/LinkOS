# 文档右键手机照片集成

用户2026-10-20授权主流文档编辑器一级右键“插入手机照片”。这是独立的编辑器集成包，复用已运行LinkOS的DPAPI本机API与手机系统拍照；不改变手机协议、文档保存、宏/信任中心或浏览器安全策略。实现/验证准确状态集中[维护指导](../../.agents/skills/linkos-feature-maintenance/references/document-photo.md)和本轮验收记录。

## 构建与安装

在Windows已安装.NET Framework 4.x（本机自带4.0编译器）、LinkOS已运行且可信手机在线的条件下，执行：

```powershell
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/build-document-photo.ps1 -OutputDirectory <全新绝对目录>
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/install-document-photo.ps1 -PackageDirectory <构建目录> -Mode Plan
rtk proxy powershell -NoProfile -ExecutionPolicy Bypass -File scripts/install-document-photo.ps1 -PackageDirectory <构建目录> -Mode Install
```

先退出Word/WPS再安装。注册只写当前用户、32/64位两个视图，原生DLL由CLR加载，未依赖Office PIA/VSTO或修改安全策略。安装目录必须保留，不能注册后移动/删除；这是运行依赖。Word/WPS重启后在正文、列表、表格及单元格右键使用命令；WPS版本对COM/上下文菜单的支持仍需实际验证。

Chrome/Edge在各自扩展管理页按浏览器要求启用开发者模式、加载包中的`browser/`（正式商店分发尚未发布）；浏览器仍保留安装确认，本脚本不强装扩展。扩展固定ID为`nlaamhlhfpnolpmeoodlagohihmejaip`，生产native host仅允许该精确origin。后续正式商店若改变ID，必须同时更新公开key/host origin/安装脚本并重新验证。浏览器关闭或移除扩展会结束自己的连接，不给网页令牌、路径、照片字节或任意执行接口。

LibreOffice Writer在扩展管理器中安装`LinkOS-PhonePhoto.oxt`并重启。包仅适用Windows，含自己的原生桥副本；不要关闭宏/扩展安全检查。没有实际Writer环境时，安装/菜单/UNO事件与插图结果均仍待验。

卸载先从浏览器移除本扩展、从Writer扩展管理器移除本OXT，退出Word/WPS后执行同一安装脚本`-Mode Uninstall`。它仅删除CodeBase/manifest仍指向这个目录的专用注册，不删除文档、照片、LinkOS配置或其他加载项。

## 支持范围与回退

浏览器允许域包括Google Docs、Word网页版、WPS/金山、腾讯文档、飞书/Lark、钉钉文档、Notion和语雀。浏览器原生菜单有唯一一级入口；网页自行处理右键时，扩展只在可识别且含复制/粘贴的标准`role=menu`或`goog-menu`容器加入同级按钮。非标准自绘菜单/跨域受限输入框需逐站适配，域名列入清单不代表该服务已实际通过。当前没有QQ/360浏览器、Firefox、macOS Pages或所有第三方App的通用注入能力。

单手机自动使用；多手机弹本机选择。手机仍逐次系统共享确认、系统快门；取消菜单、关闭文档、页面导航、原位置失效、超时或断连均只清理本请求。浏览器使用原Hub图片剪贴板并向核对过的原浏览器窗口发送一次正常粘贴；页面可能拒绝图片，界面只提示“照片已发送至文档，请核对插入结果”，不冒充编辑器确认。前台/进程/剪贴板变化时不尝试向其他目标补发，原照片保留。

## 验证

先从当前worktree申请共享FIFO，等待到`active`/`ready=true`且退出0；不得把申请与测试盲目串接。`scripts/check-document-photo.ps1`在任何编译/注册/桌面/剪贴板操作前再次核对Ticket、Owner及worktree，不具资格立即拒绝。参数为`-Ticket <id> -Owner <owner> -Python <实际python.exe> -PackageDirectory <包> -OutputDirectory <全新任务目录> -PlaywrightModule <playwright模块绝对目录> -Browser <chrome或msedge.exe>`，用`powershell -STA`运行。

测试建立独立浏览器profile和专用native host（退出自动卸载），使用替代业务API的测试适配器和本地富文本夹具验证真实native messaging/OS图片剪贴板/可信paste/原位置及取消、导航、切标签、正文替换、剪贴板变化和原生前台变化拒绝；自动保护原剪贴板，仅自己最后写的夹具可恢复。必要时只聚焦CDP返回PID与测试标题都匹配的自有浏览器，并恢复自己的鼠标位置。测试宿主不能打进产品包。Chrome155扩展测试使用官方CDP `Extensions.loadUnpacked`及仅此隔离profile的调试开关；不更改日常浏览器配置。

测试夹具、COM激活或语法检查均不等于真实Word/WPS/Writer或在线平台已通过；第二阶段见唯一真机待测清单。没有修改Android/Windows主程序源码，本集成不要求重复构建APK或媒体DLL。
