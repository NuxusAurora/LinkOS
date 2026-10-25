# 相册访问与共享页布局

基线main47c2f4d，独立codex/album-read-failure。#1092无设备未执行；#1095确认Huawei PLA-AL10/API31/0.2.20所有文件UID权限allow，但当前电脑共享存储false，AlbumMedia在查询前拒绝，PhonePeripherals覆盖为2 GiB通用提示。#1101经用户授权通过手机原UI开启，偏好/checked均true；原日常API完整读出 **8082项** 至selecting，selected/completed/cleaned=0、无输出目录。未传输或删除用户媒体，未安装日常APK/EXE。

用户确认读取结束后布局跳动停止。原共享页随每个短请求插入/移除“查看外设请求”，并在设置上方显示变化的跨功能detail。按用户追加要求，两功能保留主页独立入口，页内无互链；共享页只保留权限、电脑名称、共享开关/目录与本地反馈，采集状态/操作留在采集页。

## 实现与验证

- 权限实现d53877f：AlbumMedia区分系统权限与peer开关，用固定AlbumAccessFailure消息，经PhonePeripherals透传；不暴露任意异常或路径。取消、句柄、传输、重验与系统清理授权不变。
- #1098撤回未执行，失败基线来自真实failed响应及关闭偏好，不把编译错误算红测。#1099 core171通过；最初wrapper正斜杠启动失败仅修命令；随后测试替身receive误写SessionFrame导致testAPK编译失败，整票failed，关闭Gradle/AVD后修为String并重新排队。
- #1101双APK/testAPK/lint通过，复用同源core171；官方LinkOS_API36/emulator-5580真实请求错误透传、系统权限拒绝、媒体重验 **3项通过**，恢复权限default，停止测试及自启AVD。该票不涵盖后来UI修改。
- 最终#1104通过，包含main6cc4a1b通知协同；core178、Debug/Release/test APK及lint0 errors/52 warnings通过。API36共9次执行（权限/媒体3次，两页隔离/布局在浅深及320dp大字6次）通过；已查看3组代表截图，控件不移动、无互链。FolderSharingLayoutDeviceTest使用明确隔离UI替身，不写信任/不开网络或摄像头；验证请求出现/完成与长状态前后控件坐标、两页无互链，并取浅深/320dp大字截图。实际构建使用共享既有JDK21/Gradle下载缓存，project-cache和输出独立在本worktree及D:/tool/LinkOS/.builds/album-read-failure-20261024。

## 解耦与限制

检查本次及直接调用链：AlbumMedia继续独占权限/会话媒体，PhonePeripherals只组合；UI不复制业务状态、不自动改开关。限定解耦审查通过：媒体能力/安全错误仍由适配器拥有；共享页不随采集或枚举临时状态改变布局，没有新增反向依赖或可变状态副本。原版8082项枚举不代替新版实体视觉/提示验收，新APK未装手机；完整备份、长视频、暂停及系统清理继续RD-090。

用户原件、已有备份和未完成项目保留。任务产物/工作区仍被验证依赖，暂保留；完成后只留文字摘要，不保留原始截图/日志/安装包。

源码冻结29文件聚合SHA256：9c29d6f62f6d959d83d5857f42680baceb30c39ca477a2f9d227df8b68447892。Debug APK 335d5e894ce957be1f7340fb3a8f70a8af2ac9b68822bb4e9867556e852b2114；Release未签名APK 68196cbd6d33df2c248897511cb20cb9dd69b56f02ea742224faf8c77ac4a4cb。没有将未签名包称为可交付签名包。AVD权限default、主题yes、字号1.0、尺寸reset已恢复，自有截图和测试进程/AVD已清理。iOS HIG适用原则落实为稳定布局/语义字体/原生控件，avoid-ai-design只做局部去除重复跨功能链接，无新增装饰或页面重设计。

实现9694320已保存；后续同步main b8c83b8仅合并HANDOFF/RUNBOOK/通知验证/workbook文字，其中冲突逐项保留本任务摘要与最新通知收尾，未复活他人活动登记。运行输入不变时复用#1104，不重复构建。RD-090已登记新版实体检查。
