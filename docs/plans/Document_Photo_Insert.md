# 文档右键插入手机照片

2026-10-20用户要求：写文档时右键一级“插入手机照片”，与复制/粘贴同级，主流编辑器都覆盖。基线main34186fc17d48f302e6202a2bb4878e0cb2b9bfbf，独立codex/document-photo-insert工作区。此请求授权本次显式拍摄及向原文档插入成片，替代“仅复制提示”在本入口的限制；普通LinkOS拍照仍保持原行为。

## 行为与覆盖

- Word/WPS文字使用COM加载项的原生文本/表格右键，保存折叠的Range后异步请求照片，原文档仍打开且可写才嵌入原图；不保存文档、不替换选中文字、不改宏/信任中心设置。
- Chrome/Edge扩展覆盖Word网页版、Google Docs、WPS/金山文档、腾讯文档、飞书/Lark、钉钉文档、Notion和语雀域名。浏览器原生菜单增加唯一一级项；网页自绘菜单在能识别复制/粘贴的标准菜单容器中增加同级一项。自绘结构未知或受限页面需明确列为未支持/待适配，不能宣称任意网站可用。
- LibreOffice Writer采用UNO扩展提供上下文菜单及固定文档光标插图；无宿主环境时只交付可安装适配器，真实菜单和嵌入结果保留待验。
- 只有一次显式菜单点击才请求采集。沿用现有手机系统相机、逐次屏幕共享确认、系统快门、可信会话和照片回传。一个在线可用手机自动使用，多个提供本机选择，离线提示。
- 完成后插入原位置；目标关闭、页面导航、原位置失效或取消时不向其他文档粘贴。超时/失联/编辑器退出仅停止自己的请求。图片仍保存于现有收件目录，取消不删除用户照片。

## 解耦约定

`integrations/document-photo/bridge`只使用既有DPAPI认证loopback API；不获得授信/目录写回权限，不调用Android内部实现、不创建第二拍照状态机。照片请求与文件归属继续由peripherals::Hub/transfer拥有。桥只关联自己的请求ID、选择设备、有限轮询、取消和已完成原图路径验证；不允许调用方提交任意API、路径或命令。

Office/UNO适配器拥有原文档及插入锚点、宿主UI线程和销毁清理；桥工作线程不访问COM/UNO对象。浏览器扩展拥有tab/frame/document/URL及可编辑目标，仅本次用户动作允许的页面可启动本机桥；网页收不到DPAPI令牌/照片路径/原图。原生粘贴仅限本次捕获的浏览器进程/窗口且目标页面再次确认，复制后再次核对焦点和剪贴板，不发送到任意前台应用。相机取消、文档/页面关闭、端口断开和超时均清理自身请求与引用。

安装为独立可卸载的当前用户集成包，显式注册Word/WPS和Chrome/Edge native host；浏览器扩展仍由浏览器安装确认。不得更改安全策略、强装扩展、改造其他软件安装文件。开发/测试采用隔离输出和浏览器profile，不替换日常LinkOS或编辑用户文档。第三方接口/版本变化逐项适配，不以统一入口声称全部软件通过。

## 实施与验证

1. 实现可替换IPhotoApi与PhotoSession，真实DPAPI/严格loopback客户端及原图验证；用有界回归验证设备选择、指定ID、取消/超时/迟到与错误。
2. Word/WPS COM加载项及当前用户安装/卸载；验证Ribbon XML原生一级菜单、STA Range归属、关闭/只读/取消/重入、嵌入而非链接。实际宿主缺失记待验，不启动/安装未经授权的软件。
3. 浏览器扩展与native messaging桥，验证菜单只出现一次、标准富文本与自绘菜单、原插入点、页面刷新/关闭/切换、焦点/进程/剪贴板变化拒绝、取消清理。通过真实隔离Chromium加载扩展及本机桥验证；本地夹具不等于各在线服务已验收。
4. Writer UNO适配器/包；检查扩展结构及注入边界，实际Writer菜单/图像嵌入按环境补测。
5. FIFO第一阶段构建新程序集/扩展，执行必要自动及浏览器功能/视觉检查；既有手机/协议未改只复用已验服务，不反复构建APK。限定解耦后置复查与功能结果分别记录。提交实现后在唯一真机清单追加实体与真实软件矩阵，更新指导/HANDOFF/RUNBOOK，按FIFO快进main，不推送/部署。

依据：[Word原生上下文扩展](https://learn.microsoft.com/en-us/visualstudio/vsto/how-to-add-commands-to-shortcut-menus?view=visualstudio)、[Word嵌入图片及Range语义](https://learn.microsoft.com/en-us/office/vba/api/word.inlineshapes.addpicture)、[WPS文字菜单ID](https://open.wps.cn/documents/app-integration-dev/wps365/client/wpsoffice/jsapi/idmso-list/wps-idmso-reference)、[Chromium原生菜单](https://developer.chrome.com/docs/extensions/reference/api/contextMenus)、[Native messaging](https://developer.chrome.com/docs/extensions/develop/concepts/native-messaging)、[Writer菜单拦截](https://api.libreoffice.org/docs/idl/ref/interfacecom_1_1sun_1_1star_1_1ui_1_1XContextMenuInterceptor.html)。WPS当前用户COM注册兼容路径尚待真实宿主核对，不将非官方示例作为通过证据。
