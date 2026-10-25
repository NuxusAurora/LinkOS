# 相册访问与共享页布局

基线main47c2f4d，独立codex/album-read-failure。#1092无设备未执行；#1095确认Huawei PLA-AL10/API31/0.2.20所有文件UID权限allow，但当前电脑共享存储false，AlbumMedia在查询前拒绝，PhonePeripherals覆盖为2 GiB通用提示。#1101经用户授权通过手机原UI开启，偏好/checked均true；原日常API完整读出 **8082项** 至selecting，selected/completed/cleaned=0、无输出目录。未传输或删除用户媒体，未安装日常APK/EXE。

用户确认读取结束后布局跳动停止。原共享页随每个短请求插入/移除“查看外设请求”，并在设置上方显示变化的跨功能detail。按用户追加要求，两功能保留主页独立入口，页内无互链；共享页只保留权限、电脑名称、共享开关/目录与本地反馈，采集状态/操作留在采集页。

## 实现与验证

- 权限实现d53877f：AlbumMedia区分系统权限与peer开关，用固定AlbumAccessFailure消息，经PhonePeripherals透传；不暴露任意异常或路径。取消、句柄、传输、重验与系统清理授权不变。
- #1098撤回未执行，失败基线来自真实failed响应及关闭偏好，不把编译错误算红测。#1099 core171通过；最初wrapper正斜杠启动失败仅修命令；随后测试替身receive误写SessionFrame导致testAPK编译失败，整票failed，关闭Gradle/AVD后修为String并重新排队。
- #1101双APK/testAPK/lint通过，复用同源core171；官方LinkOS_API36/emulator-5580真实请求错误透传、系统权限拒绝、媒体重验 **3项通过**，恢复权限default，停止测试及自启AVD。该票不涵盖后来UI修改。
- 最终#1104通过，包含main6cc4a1b通知协同；core178、Debug/Release/test APK及lint0 errors/52 warnings通过。API36共9次执行（权限/媒体3次，两页隔离/布局在浅深及320dp大字6次）通过；已查看3组代表截图，控件不移动、无互链。FolderSharingLayoutDeviceTest使用明确隔离UI替身，不写信任/不开网络或摄像头；验证请求出现/完成与长状态前后控件坐标、两页无互链，并取浅深/320dp大字截图。实际构建使用共享既有JDK21/Gradle下载缓存，project-cache和输出独立在本worktree及D:/tool/LinkOS/.builds/album-read-failure-20261024。

## 解耦与限制

检查本次及直接调用链：AlbumMedia继续独占权限/会话媒体，PhonePeripherals只组合；UI不复制业务状态、不自动改开关。限定解耦审查通过：媒体能力/安全错误仍由适配器拥有；共享页不随采集或枚举临时状态改变布局，没有新增反向依赖或可变状态副本。原版8082项枚举不代替新版实体视觉/提示验收，首次交付时新APK未装手机，后续安装见下节；完整备份、长视频、暂停及系统清理继续RD-090。

用户原件、已有备份和未完成项目保留。任务已验证并合入，原始截图/日志/安装包已清理，不再可用；仅保留文字摘要。

源码冻结29文件聚合SHA256：9c29d6f62f6d959d83d5857f42680baceb30c39ca477a2f9d227df8b68447892。Debug APK 335d5e894ce957be1f7340fb3a8f70a8af2ac9b68822bb4e9867556e852b2114；Release未签名APK 68196cbd6d33df2c248897511cb20cb9dd69b56f02ea742224faf8c77ac4a4cb。没有将未签名包称为可交付签名包。AVD权限default、主题yes、字号1.0、尺寸reset已恢复，自有截图和测试进程/AVD已清理。iOS HIG适用原则落实为稳定布局/语义字体/原生控件，avoid-ai-design只做局部去除重复跨功能链接，无新增装饰或页面重设计。

实现9694320已保存；后续同步main b8c83b8仅合并HANDOFF/RUNBOOK/通知验证/workbook文字，其中冲突逐项保留本任务摘要与最新通知收尾，未复活他人活动登记。运行输入不变时复用#1104，不重复构建。RD-090已登记新版实体检查。

## 合入与清理

#1105将固定542e9d7747aaa76867df6e1afcc3b9bf06993eda从main b8c83b8快进合入，29个被测文件摘要一致，main干净，Git结束后立即释放；无推送/发布/日常安装。

精确核对归属、无运行依赖及重解析点后删除D:/tool/LinkOS/.builds/album-read-failure-20261024（27文件9993693字节）、本worktree android/app/build（6324文件274342634字节）与android/core/build（1254文件8522675字节），均已不存在，共7605文件292859002逻辑字节；未测量物理净释放。共享工具依赖、用户相册与原有备份、其他未完成项目未清理。管理归档返回primary checkout保护，未强制删除，干净源码worktree保留。#1106只做本记录/HANDOFF/workbook文字收尾，不增加功能验收范围。

## 用户授权安装（2026-10-24）

用户要求把新版安装到手机查看。#1107从干净e962236重新离线assembleDebug，android/protocol/docs/releases树与已验9694320完全相同；未改代码或版本，复用#1104功能证据，不重复全量测试。新APK40991146字节，SHA256 **11c459b614703948cb227371ae7c22220c128ebedbe5b8d2e155f560cccc9f94**；与此前335d5e89测试包不是逐字节同包，不作同一产物宣称。ZIP CRC/包名dev.linkos.app/0.2.21 code24/min31与原签名fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783均核对通过。

Huawei PLA-AL10/API31/显式serial 3EV0225618004634、user0，实际install -r --user 0仅执行一次并Success；未卸载/清数据/降级，安装路径完整APK SHA与候选一致。UID10234、firstInstallTime 2026-09-28 19:15:11、ceDataInode515924保持。安装前后10份文件中9份（全部原偏好、信任主库和WAL）摘要一致，只有linkos-trust.db-shm不同，不声称10份全相同。最初严格快照因运行时WAL/SHM变动而在安装前拒绝；确认进程停止后更新基线，实际安装成功后严格检查仅SHM不等，再独立核对上述9份及元数据/实际APK。没有再次安装。一次内联包校验命令引号错误改用独立脚本，属于命令错误，没有改APK。

MainActivity实际启动ok；本机API确认原手机5f15809d绑定通过Wi-Fi自动认证在线，未重新配对。尝试进入共享页前手机已切到其他App，旧坐标导航未达到目标，停止继续导航；没有宣称真机布局视觉通过，留用户本人查看。#1107因该自动导航断言未通过按failed关闭，但安装/保全/启动/重连子范围实际通过。手机原件/备份/共享开关和权限未改；未传输、采集或删除媒体。设备临时XML已删，未停止用户正在使用的其他App。

本次安装包/原APK副本/快照/日志/中间件已清理：任务缓存23文件42771082字节、app/build 2206文件109578861字节、core/build 519文件4105965字节，合计2748文件156455908逻辑字节，三个精确目标均不存在；未测量物理净释放。原始资料不可用，手机实际安装/用户数据及其他任务保持。原工作区受primary保护保留源码。本次用户查看反馈仍待回执，原RD-090其他矩阵不变。
