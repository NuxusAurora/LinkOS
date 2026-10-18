# 体验简化验证（2026-10-18）

用户要求落实原八项繁琐点及新版三项疑点。主代理在codex/ux-simplification实施，基线main29cb9b575734557379965387f1e27e9a63fd4fce；未委派代码、未操作日常两端、未发布或覆盖0.2.0。计划及边界见[实施约定](../plans/UX_Simplification.md)，维护入口见[体验简化指导](../../.agents/skills/linkos-feature-maintenance/references/ux-simplification.md)。

## 行为变化

- 首次启动不再连续申请采集、短信、文件或悬浮权限；具体功能及系统权限页各自申请，后台自动恢复只使用已有授权。系统采集/投屏/通知确认保留。
- 手机首页与设置的剪贴板状态区分未开启、等待连接、等待电脑开启、已就绪；当前同步按钮需要两端就绪，后台提示与胶囊运行状态一致。
- 完成收件历史保留打开文件/所在文件夹，收件目录有直接入口。新本机API只接受原Hub完成收件device/id或配置目录，不接受任意路径，复用原文件类型保护。
- 电脑导航改为设备/聊天/通知/设置；设备页提供投屏、耳机、手机工具、文件及剪贴板。顶部当前手机统一聊天、外设、通知和文件呈现；草稿按手机保存，切换不授予权限，迟到目录结果不进入其他手机界面。
- 麦克风方向及耳机自动选项使用短中文，技术路由折叠到高级设置；唯一可用虚拟接收设备沿用自动选择，多设备仍需明确选择。
- 配对入口、输入约束和失败/取消提示统一配对码；手工地址放故障排查，离线设备直接重新连接；手机外设空态指向电脑设备页的手机工具。Wi-Fi已连接时显示真实连接状态，蓝牙原诊断保留在高级区域。
- 通知列表支持名称/包名搜索、仅看已开启及当前可见项批量操作，一次保存/刷新，保留其他应用排除和未来应用默认。

## 第一阶段

稳定证据根：D:/tool/LinkOS/.builds/ux-simplification-20261018-01a14e6b。361项输入逐项SHA在source-frozen.json；工具链/环境及精确命令在run.py及各模式JSON/log。源码摘要包含未提交候选，票据HEAD不是被测源码摘要。临时构建路径仅本任务所有，未覆盖其他任务APK/EXE。

| 范围 | 证据与结论 |
| --- | --- |
| FIFO #481 | 前端18、Rust5+119（14项手动桥接忽略）、core106、API客户端、TypeScript/Vite、两APK/lint及API36仪器1+2+6通过。实际通知搜索/批量关闭/已开启过滤/恢复通过。视觉发现窄窗口checkbox因旧全局flex-basis折行，并找到残留配对错误术语，清理后failed释放，再修整并重排；不能把该票记为最终通过。原报告保留phase-481/ |
| FIFO #482 | 最终361输入原样，前端18、Rust5+119（14手动桥接忽略）、core106及API客户端通过；TypeScript/Vite、两APK、lint和custom-protocol release成功。清除本任务AVD中的测试应用数据后重新安装，九项仪器再次1+2+6通过；浏览器夹具最终宽窄回归通过。真实EXE ux-482的内嵌前端、离线导航/禁用态和本机状态读取通过，native-devices/settings截图已查看；认证API不存在收件409、任意path/目录参数400。自有Vite/AVD/native及构建进程/端口清理后passed释放 |
| 浏览器呈现 | windows/tests/ux-preview.html明确标注测试数据，导入实际组件；browser-check.cjs核对双目标草稿、选择不自动授权、固定请求ID、迟到目录隔离、通知分离、历史按钮超过8.5秒仍可用、连接状态及360px无横向溢出。最终宽窄截图已实际查看，开关文字正常。它不能证明真实双手机或Explorer行为 |
| Android界面 | 官方LinkOS_API36/API36 x86_64，明确emulator-5580；数据/cache/key均在本轮独立目录，未操作物理serial。UXSettings先在采集/SMS/存储/悬浮均未授予时检查首屏；PhoneLayout/ModuleNavigation/NotificationSettings检查导航、重建草稿、前导0/无效配对码/取消重开及筛选入口。实际查看浅色首页、通知搜索和外设空态；另检查840×1860/1.3字体/深色外设页面，提示可读，无文字裁切 |

## 解耦及界面审查

按decoupling-check前置约定逐项复核直接调用链：peer-context只有不可变呈现快照与选择，没有连接/授权服务；UI只调用既有业务命令，聊天及外设在发起时捕获ID，旧目录结果经代际丢弃。权限系统适配不依赖Compose；core仅修改可见配对错误文字，不改变协议字段/加密/信任。通知批量操作仍在原持久化拥有者；文件Tauri/API共用原Hub与系统适配，无任意路径接口。限定范围解耦结论通过，不等于全库架构审查。

实际应用ios-hig-design的稳定导航/短状态和44px/48dp操作；avoid-ai-design用于沿用现有字体、颜色和朴素分区；widgetkit用于设备卡片就绪状态及宽窄层级；activitykit用于传输胶囊明确设备名、保留终态及减少动态效果行为。未引入Apple API，未改传输动效时长；现有动效全矩阵不在本轮视觉通过范围。

## 实体及交付边界

真实双手机切换/断连、OEM权限拒绝和永久拒绝、后台复制、文件Shell打开/移动删除/危险扩展名定位、真实音频设备和听感仍须第二阶段。模拟器与夹具不替代这些场景；原历史通过证据保留，受本轮界面影响的场景以新真机条目补测。

本次开发元数据仍为0.2.0/code3，隔离正式前端EXE不含USB升级载荷，不是可发布安装包。日常两端保持之前安装的0.2.0；后续发布须递增版本/code、生成同源同签载荷并按发布流程验证，不能覆盖已发布0.2.0。

最终产物保存在verified-artifacts，29项逐项字节/SHA在artifacts.json；原生桥接EXE/DLL复用未改源码的#473正式交付，不重新注册系统驱动。final-input-proof.json确认361输入与最终冻结相同。独立AVD启动曾因旧模板路径/未复制独立加密key失败，修正本地启动参数后完成启动，不涉及产品源码；初次Vite预览曾使用共享依赖的默认缓存，已停止并在后续改为独立cacheDir，未清除共享缓存。

第一阶段清理释放后立即提交实现a41f875389058cf6c5d18b6604ee6d64cd18c5d1，再单独登记[RD-056–058](Real_Device_Pending.md)，文档候选3306d59464db77b6429b7405ee248bb4c856f8e3。

## main与清理

独立FIFO #483将main从29cb9b575734557379965387f1e27e9a63fd4fce快进到固定3306d59464db77b6429b7405ee248bb4c856f8e3；实际main的361输入、静态JSON/差异检查和29产物SHA通过，main干净。8项原始字节仅CRLF/LF差异，规范化及Git blob一致，完整列表在main-integration.json；未新增业务内容，复用#482验证。#484只做本节/HANDOFF/workbook文档收尾，不扩展测试范围，不推送。

自有native ux-482按pid/started_unix_ms精确请求停止，AVD/Vite/构建进程和监听端口清理；仅遗留系统TimeWait不算监听占用。两个自有.tools/node_modules junction先核对目标，仅解除链接，共享目标保持。独占Cargo/Gradle/Vite/profile及AVD镜像缓存经Windows绝对路径边界检查后清理，必要APK/EXE/DLL/报告/截图/来源摘要保持，cleanup-cache.json记录。已合入干净worktree用Codex管理工具归档，可恢复附件为archived_worktree，磁盘和Git登记已移除；其他media-output-recovery工作区未操作。未替换日常客户端、未操作物理手机、未部署或发布。
