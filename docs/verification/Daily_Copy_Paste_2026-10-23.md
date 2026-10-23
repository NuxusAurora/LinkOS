# 日常手机更新与胶囊粘贴提示

基线main `f6c12a07fddfab8ad1d7ff5ab6558de69a9e17aa`，分支 `codex/daily-copy-deploy`。用户先授权保留绑定/设置覆盖手机并实测自动复制，随后改为就绪胶囊显示“点击粘贴至电脑”，沿用手动短焦点同步。Windows日常安装不更新，不发布/推送。

## #904 日常安装与真实自动复制结果

Huawei PLA-AL10/API31，明确目标3EV0225618004634；原0.2.14/code17，同证书 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783` 覆盖为0.2.15/code18。固定源码重建主APK SHA256 `46d6e2b7048705fa95c3176092ea36136b71f4070339ba8df3629266746f5ad3`，与#901逐字节相同；安装后实际拉取APK再次一致。未卸载、清数据、改签名或重绑。

安装前停止时暂存原APK、shared_prefs/databases共9文件的有界私有备份。6份偏好及主db逐字节保持，WAL/SHM因MY_PACKAGE_REPLACED自动启动改变；离线SQLite核对1原电脑deviceId/name/publicKey/endpoint/alternateEndpoint完全相同，UID10234/ceDataInode515924/firstInstallTime2026-09-28 19:15:11不变，日常电脑原手机身份与Wi-Fi连接/共享ready恢复。系统无障碍实际未启用，用户在系统页面亲自开启并确认，之后服务实际bound、TYPE_VIEW_CLICKED已订阅；未通过ADB改真实手机的无障碍安全设置。

真实Chrome本轮专用文本复制没有获得精确Windows实收；轻点胶囊后完整 `LinkOSCopyCheck20261023B` 被Win32 CF_UNICODETEXT验证，原Chrome焦点恢复。早期结果受用户并行操作、选择范围/输入追加等干扰，不计自动通过；用户明确空出一分钟后的独占G文本复制亦未自动实收，故#904 failed释放，RD-089自动触发保持失败待复测。事件采样未确定根因，不能断言所有OEM/系统都不提供复制事件，也不能把收到过手机剪贴板的API旧状态当作本次专用文本实收。独占采样观察进程已退出、远端本轮XML/截图已清理，普通双端保持；电脑较新的非夹具剪贴板未被旧备份覆盖。

## 胶囊文字增量

仅ChatService.updateIslandLabel按原ready快照显示“点击粘贴至电脑”，同步中的短状态/原ACK仍优先；同步contentDescription，沿用原手动胶囊行为。不改变原协议、身份、持久偏好、权限、窗口布局或采集范围；限定解耦核对同一读取路径与原短焦点生命周期。

实现 `2edfc14f1f24885e43ba2b46d40d225f3529a970`，第一阶段#905通过并释放：JDK21/共享Gradle依赖、独立worktree assembleDebug成功；官方LinkOS_API36/emulator-5580（Android16/API36，headless、2GiB/2核）安装本轮主APK，复用已装测试APK前拉取核对SHA256与#901的 `a63082c3673f19d53831652c662b8efc26b59aab29a912932b655f65dc8d2617` 完全相同，未变测试源码再次跑CopyGestureDeviceTest OK(2)。核对只改ChatService呈现，core144/原生文本路径等未变范围复用#901，不重跑整套回归。关闭自有AVD/进程、恢复overlay app-op default并删除设备截图后释放。

中间标签主APK SHA256 `233d766fc01e7cd86671351b9e43e727c21a4c5fa7b8775cd111455d15a868f3`；其后已由最终交互包覆盖，临时备份随下述收尾清理。

## 最终交互增量

#906中间标签包同签覆盖成功，运行时对比6份偏好仍完全相同，电脑共享ready；首张Home截图处于“正在连接”，只证明安装/数据保持，不作为就绪标签视觉通过。用户追加展开点胶囊收起、粘贴不展开、成功显示“粘贴成功”，按最终需求另做实现 `0521ddaa59cce69836689e6689978e8cb31eb84a`。

ChatService拥有展开/反馈：展开胶囊显示“点击收起”且单击收起；共享ready单击仅短焦点同步，空/重复/失败显示短“未粘贴”并保持收起，不再回退打开聊天。共享未就绪仍可点开聊天；已展开的历史双击开主窗手势由这次单击收起取代，附件选择等原主窗路径保持。原电脑applied ACK/媒体完成的detail才映射“粘贴成功”，本地读/发送接受不算成功；1800ms后回动作提示。renderPanel同步contentDescription，隐藏/销毁取消Job与本地短覆盖文字，窗口/几何/core/协议不新增依赖或状态写入。限定解耦复查通过本次与直接调用链。

第一阶段#907：双APK构建成功，API36本轮新测试APK执行CopyGestureDeviceTest OK(2)，覆盖真实短焦点与释放、手动复制/重复不展开、ACK前不报成功及applied后成功文字、展开点胶囊收起、关闭/隐藏。实际“粘贴成功”胶囊截图已查看，原App仍可见，无主窗/聊天展开；这是协议适配器ACK，不能代替真电脑实收。首设备子运行因SystemUI ANR挡启动而失败，查看系统窗口确认后选择Wait并热启动，同APK完整重跑通过，未改源码。旧Windows联调IslandClipboardScenario同步无新内容不展开的契约及关闭共享时检查草稿，本轮未重跑该整段Windows联调。

最终主APK SHA256 `0a771ea5895d3ec8c35effb5764e31264c32657d6acb8ea77c5c612695860c4f`。

## #908 最终日常覆盖与预览

最终0521dda产物同签install --user 0 -r覆盖成功，未force-stop/卸载/清数据；安装后拉取实际base.apk，完整SHA与上式一致。前后运行时tar的6份偏好逐字节一致；离线SQLite核对1原绑定的五字段一致，UID10234/ceDataInode515924/firstInstallTime不变，LinkOS无障碍仍启用，原电脑共享ready。仅安装后启动一次主窗恢复服务并回Home，实际点击粘贴不启动主窗。

已查看实体Home胶囊“点击粘贴至电脑”；单击当前无新内容时短显示“未粘贴”且保持收起，未展开聊天。未额外复制用户内容或覆盖电脑较新剪贴板；最终版实体新文本实收成功文字、展开收起组合及IME/OEM矩阵仍留RD-089，不能把#907适配器ACK截图当真实电脑实收。本票不重跑Chrome自动触发，#904失败保持。无新设备观察进程/远端临时文件，日常两端与用户数据保持，#908按该安装/预览范围passed释放。

实际应用既已读取的ios-hig-design/widgetkit/activitykit原则：单一短动作提示、点击反馈保持紧凑、展开状态单击收起、只按真实终态显示成功并有界恢复；没有新增Apple API或改变技术栈。功能与解耦结论独立，边界仍是ChatService只读业务快照并持有瞬时呈现。

## 合入与清理

#909固定候选 `5ecba0a398c2b35df82eae047b7a26f422ef2044` 从main `f6c12a07fddfab8ad1d7ff5ab6558de69a9e17aa` 快进；main HEAD、干净状态、android/protocol运行树与候选一致，未增加设备验收范围。首次释放子进程因Python启动器路径未找到失败，随后核对Git操作已结束并直接释放，未持票执行清理。

无活动进程/测试依赖后，删除任务worktree内 `.builds/daily-copy-deploy`（包/原手机APK与私有数据/剪贴板备份、截图及原始资料）、android/.gradle、android/app/build、android/core/build共4011文件/266,078,485逻辑字节，另删除自有pyc13,737字节；合计266,092,222逻辑字节，不等于测得净磁盘释放量。删除前精确路径/重解析点检查通过，清单均ignored；脚本Git跟踪复查的正则转义报错但未阻断删除，之后独立git ls-files确认上述目录无跟踪内容。原始证据不再可用。

管理工具已归档本任务worktree，目录和Git worktree登记均确认移除；Git历史/恢复快照、共享JDK/Gradle依赖与日常安装/用户数据保持。#910仅本记录、HANDOFF、workbook静态收尾并移除自有活动登记；无远端推送、服务器发布或电脑更新。
