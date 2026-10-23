# 日常手机更新与胶囊粘贴提示

基线main `f6c12a07fddfab8ad1d7ff5ab6558de69a9e17aa`，分支 `codex/daily-copy-deploy`。用户先授权保留绑定/设置覆盖手机并实测自动复制，随后改为就绪胶囊显示“点击粘贴至电脑”，沿用手动短焦点同步。Windows日常安装不更新，不发布/推送。

## #904 日常安装与真实自动复制结果

Huawei PLA-AL10/API31，明确目标3EV0225618004634；原0.2.14/code17，同证书 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783` 覆盖为0.2.15/code18。固定源码重建主APK SHA256 `46d6e2b7048705fa95c3176092ea36136b71f4070339ba8df3629266746f5ad3`，与#901逐字节相同；安装后实际拉取APK再次一致。未卸载、清数据、改签名或重绑。

安装前停止时暂存原APK、shared_prefs/databases共9文件的有界私有备份。6份偏好及主db逐字节保持，WAL/SHM因MY_PACKAGE_REPLACED自动启动改变；离线SQLite核对1原电脑deviceId/name/publicKey/endpoint/alternateEndpoint完全相同，UID10234/ceDataInode515924/firstInstallTime2026-09-28 19:15:11不变，日常电脑原手机身份与Wi-Fi连接/共享ready恢复。系统无障碍实际未启用，用户在系统页面亲自开启并确认，之后服务实际bound、TYPE_VIEW_CLICKED已订阅；未通过ADB改真实手机的无障碍安全设置。

真实Chrome本轮专用文本复制没有获得精确Windows实收；轻点胶囊后完整 `LinkOSCopyCheck20261023B` 被Win32 CF_UNICODETEXT验证，原Chrome焦点恢复。早期结果受用户并行操作、选择范围/输入追加等干扰，不计自动通过；用户明确空出一分钟后的独占G文本复制亦未自动实收，故#904 failed释放，RD-089自动触发保持失败待复测。事件采样未确定根因，不能断言所有OEM/系统都不提供复制事件，也不能把收到过手机剪贴板的API旧状态当作本次专用文本实收。独占采样观察进程已退出、远端本轮XML/截图已清理，普通双端保持；电脑较新的非夹具剪贴板未被旧备份覆盖。

## 胶囊文字增量

仅ChatService.updateIslandLabel按原ready快照显示“点击粘贴至电脑”，同步中的短状态/原ACK仍优先；同步contentDescription，沿用原手动胶囊行为。不改变原协议、身份、持久偏好、权限、窗口布局或采集范围；限定解耦核对同一读取路径与原短焦点生命周期。

实现 `2edfc14f1f24885e43ba2b46d40d225f3529a970`，第一阶段#905通过并释放：JDK21/共享Gradle依赖、独立worktree assembleDebug成功；官方LinkOS_API36/emulator-5580（Android16/API36，headless、2GiB/2核）安装本轮主APK，复用已装测试APK前拉取核对SHA256与#901的 `a63082c3673f19d53831652c662b8efc26b59aab29a912932b655f65dc8d2617` 完全相同，未变测试源码再次跑CopyGestureDeviceTest OK(2)。核对只改ChatService呈现，core144/原生文本路径等未变范围复用#901，不重跑整套回归。关闭自有AVD/进程、恢复overlay app-op default并删除设备截图后释放。

本轮主APK SHA256 `233d766fc01e7cd86671351b9e43e727c21a4c5fa7b8775cd111455d15a868f3`；日常覆盖/文字预览待执行，临时备份仍为后续安装依赖，结束后按默认清理。
