# 文档右键插入手机照片 · 2026-10-20

本轮用户授权主流文档一级“插入手机照片”，原文档位置接收成片。基线main`34186fc17d48f302e6202a2bb4878e0cb2b9bfbf`，独立`codex/document-photo-insert`。设计/解耦约定在[计划](../plans/Document_Photo_Insert.md)，源码/安装/复跑在[集成说明](../../integrations/document-photo/README.md)。没有改手机/主程序协议、系统确认、安全设置或日常安装，没有发布/推送。

## 当前状态

最终候选已具Word/WPS正文、列表、表格及单元格原生菜单与STA保留Range嵌入；Chrome/Edge域名限定扩展与精确origin native bridge；Writer UNO/OXT。#646在active/ready=true/退出0后执行并通过本轮适用第一阶段，原643无资格轮次不计验收。

真实Word/WPS/Writer未安装，不能声称实际宿主通过；浏览器测试使用自己的在线域名路由夹具与替代业务API，只证明接入/原生消息/图片剪贴板/可信paste及固定位置链路，不代表腾讯/飞书等实际服务通过。用户真实手机/OEM/画质/系统快门及协议沿用原验收，仍需新集成场景集中复核。

## 已执行记录与更正

- 首次纯编译因C#5不支持构造器ComVisible与finally内await失败，按错误位置修正，未混称通过。
- #635：全组件编译及35桥回归/DPAPI通过；缓存Chromium启动UNKNOWN，改用系统Chrome后旧扩展命令行开关无效。额外COM检查已激活并读取资源，但诊断脚本对CLR解包的对象无条件ReleaseComObject导致尾部错误；finally卸载完成。后续正式回归加IsComObject核对并通过，不把该诊断脚本整轮算成功。
- #636：全组件/35回归/实际当前用户COM激活与卸载通过；Chrome155 CDP真实拒绝match_origin_as_fallback与Google路径的组合。改为match_about_blank。
- #637：Chrome155实际加载固定扩展ID成功；测试路由单星仅匹配单层，未拦截多层夹具URL，定位超时；改双星，未称菜单/插图通过。
- #638：全组件编译、35桥回归、实际DPAPI loopback与COM激活卸载；Chrome155独立profile真实扩展/native messaging/OS图像剪贴板/可信paste、固定原插入位置、取消/导航及Writer语法/OXT/XML通过。menu/inserted截图已看，菜单与复制/粘贴同级；原图64×40，截图选中态覆盖后续补解码断言。此后增加表格单元格/原节点失效/手机名称字段及测试资格门禁，不能直接覆盖最终候选。
- #639/640：补安全路径时在begin之前失败，640明确测试 helper 的SetForegroundWindow被Windows规则拒绝，未操作照片剪贴板；不视为产品守卫失败。测试仅对CDP绑定且标题匹配的自有浏览器必要时点击标题栏取得真实前台，鼠标按条件恢复。
- #643：请求仍为waiting时，主代理错误地串接启动测试，约08:58:37Z–08:59:05Z运行，641于08:58:48Z激活，存在共享桌面/剪贴板短暂重叠的可能。该轮虽输出安全场景断言通过，**不计验收**；自有浏览器/native/注册均结束，剪贴板只按最后为自己夹具条件恢复。08:59:46Z取消643，已向用户说明；测试入口新增Ticket/Owner/worktree活动票核对，之后必须重新排队，不发送其他聊天消息或操作他人票据。

## 范围审查

主代理按requesting-code-review及decoupling-check直接检查本次新增适配器与既有API直接调用链。微软官方Word控制目录经GitHub connector读取，blob SHA `496176fe3792c4d2652f693affb9b90e68e0f58c`；五菜单ID均存在，去掉对各菜单未必含有的Paste定位依赖。设备名称采用现有`device_id/device_name`字段；UI不持业务内部状态。浏览器补原节点仍连接/Range仍归属目标检查，防正文替换后回落到新节点。

新依赖为Windows自带.NET Framework 4.x（现有编译器），没有下载/安装新工具或修改Tauri/Android技术栈。PhoneSession仅关联既有Hub请求，Office/UNO拥有原文档/线程，浏览器拥有原tab/frame/token，native拥有原HWND/PID/启动戳与一次粘贴；不向网页开放路径/令牌/原图/任意命令。Windows全局输入检查与SendInput不是跨进程原子事务，且在线服务可能拒绝图像，因此产品只报已提交并要求核对，不能报全部编辑器已插入成功。

## 最终验证、提交与清理

#646：`build-document-photo.ps1`最终四组件/OXT及浏览器包编译通过。`check-document-photo.ps1`无效票负例在解析/编译/注册/桌面/剪贴板之前退出1，未创建输出目录；随后显式传646/owner/真实Python，在Chrome`155.0.8059.85`及Edge`155.0.4283.62`分别运行：36项API/生命周期/STA/五菜单/原文档嵌入回归，实际DPAPI loopback与当前用户COM激活/卸载，实际扩展ID/native消息、OS图片剪贴板、可信paste、64×40解码/原位置，取消、导航、切tab、正文节点替换、剪贴板改变及native前台改变拒绝全部通过。两个最终菜单/成片截图已查看；Writer仅Python语法/OXT必需项/XML通过，没有真实UNO宿主通过结论。该轮自有浏览器/native/COM与host注册结束，脚本仅在剪贴板仍为自身夹具时恢复，鼠标按自有操作位置条件恢复。

被测27项源码/直接依赖清单SHA256：`2fb8d4c79fe3600c84627a4be841e9afd68abed54e96ba9df7f382bdc6923aa4`。产物SHA256：Common DLL `a810a952d92975b9f58953655bcb906c10052df318ddc732f318a80c0f738696`；Office DLL `f823bda8ceef0adab202c2b36206602ab8662adac1dc674831edc6663ca4f6f3`；Host EXE `340e6dec348cc6375f06da058b3d46856aceaed073b9f06db1522fb3e5bf7e18`；Writer OXT `e759ef670dfb51b8183b29466789b758adbb3b20c3a44bc0fd6f95d0a251c361`。

限定代码/解耦复查通过：本次变化均在集成包和构建/注册/测试入口；原Hub/协议/Android/主程序无变化，调用仅原有API；UI线程、原锚点与请求取消/文件归属边界明确。原生OS依赖及实际编辑器兼容作为保留项，不能以模拟宿主或本地夹具覆盖。实际应用ios-hig-design的原生菜单/短操作/语义状态与avoid-ai-design的局部系统样式原则，没有新增介绍/卡片页面；系统菜单和本轮浏览器夹具已预览，真实Word/WPS/Writer及多手机选择器仍待集中视觉验收。

实现已提交`b6750748f6bb86bc93000b2eac27390c9b116398`，随后独立登记唯一清单RD-073为`7a3ab1c0280449a380660f66ce884b600d0c9ba0`。#649取得active/ready=true/退出0后，在干净可用的D:/tool/LinkOS将main从`34186fc17d48f302e6202a2bb4878e0cb2b9bfbf`以固定候选`--ff-only`快进至上述7a3ab1c，实际main/27项被测输入SHA/干净状态逐项核对通过；Git结束后finally释放票，不增加真实编辑器/手机验收范围，不推送。

合入锁释放后核对精确绝对路径、无Git跟踪/重解析点、无进程或注册依赖，原生PowerShell删除`D:/tool/LinkOS/.builds/document-photo-insert-20261020`全部2107文件/144813818逻辑字节，包括包、DLL/EXE/OXT测试副本、原始截图/报告、浏览器profile、诊断脚本、临时Word目录及缓存；目录不存在已确认，原始证据/产物不可用，没有以移动目录代替释放。未测量物理净可用空间，不将逻辑大小称作精确磁盘净增。管理工具已将本任务worktree归档为archived_worktree，随后确认C盘checkout目录和Git worktree登记均移除；共享Git可恢复快照/分支及源码保留，其他任务/共享依赖/日常安装保持。

#651仅五文档收尾及静态核对/本地提交，移除自己的workbook活动项；无新构建/测试/安装/发布/推送。真实软件/手机仍RD-073待集中；后续从main源码和构建配方重建并保留实际安装依赖，不使用旧缓存路径。
