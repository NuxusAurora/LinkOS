# 手机0.2.1系统更新、原数据与双端重连

客户端日期2026-10-18（America/Los_Angeles）。用户恢复手机升级及两端重连验收；第二阶段FIFO #496限定此单项通过，#497仅文档收尾。main基线f3ab0b3dc75c7c78def045159d0fe5a1641c0bfa，复用已发布应用bf3f098及第一阶段#486正式APK，未改源码/协议、构建、重新发布或推送Git。此前电脑自动更新证据见[电脑记录](Desktop_Update_0.2.1_2026-10-18.md)。

稳定证据根D:/tool/LinkOS/.builds/phone-upgrade-021-20261018-01a14e6b；原始命令在common.py、preflight.py、verify-installed.py、reconnect-check.py、phone-ui.py、cleanup-and-summary.py。受保护private目录保存安装前后数据/偏好/信任快照及API结果，不提交用户资料。设备为真实HUAWEI PLA-AL10/API31/user0，所有ADB显式指定同一物理serial，不操作模拟器或其他手机。

## 安装与原状态

本轮开始手机实际0.2.0/code3；电脑已退出，已安装EXE仍0.2.1，因此以--background正常启动，普通PID15516。先停止手机保存9份原DB/偏好/文件及电脑5份原持久文件，再恢复手机；没有卸载、清数据、降级或重新绑定。

旧APK与正式目标APK签名证书SHA256均为fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783。手机“应用更新”已就绪0.2.1，复用此前正式网络下载的cache/updates/LinkOS-4.apk；本轮没有为了重复下载而删除候选。缓存APK与发布载荷逐字节摘要相同：38824220字节，SHA256为7b3db21d0b0ee6931ada6c459a367bf75df3629fdd96c988a823197cc23a3131。0.2.0首跳是完整包，不能称本轮使用差分。

点击应用内“安装新版”后，Android打开LinkOS的“安装外部来源应用”系统页面。用户本人开启允许并确认系统安装，回复安装完成；代理没有自动操作系统许可/安装确认，也没有使用adb install、pm install或电脑USB安装按钮替代该流程。实际base.apk SHA等于目标载荷，dumpsys为0.2.1/code4，更新页实际显示0.2.1及“已是最新版本”。

首次安装时间仍2026-09-28 19:15:11，ceDataInode仍515924、user0保持。受控安装后停止快照中，原9文件有8份SHA完全相同，包括信任DB/WAL/SHM、四份偏好及屏幕诊断；变化为profileInstalled安装配置标记。该快照不能断言系统此前完全未启动过新版。原1条电脑的deviceId/deviceName/publicKey保持，linkos-chat、linkos-folders、linkos-notifications、linkos-permission-setup四份XML所有原值及最终文件SHA保持，涵盖原目录/通知/连接等配置。证据phone-before.json、phone-installed-verified.json、phone-before-files.json、phone-after-files.json、final-state-check.json。

## 原绑定重新认证与双向消息

开始连接时，电脑IP已变化，手机保存旧地址，界面先多次显示正在连接/暂不可达。只读排查确认手机可信电脑ID仍等于当前server_id；单次ICMP未响应，未据此修改防火墙或系统网络。打开设备详情/故障排查并聚焦地址框后，在尚未输入新地址、未点击“使用此地址连接”之前，应用自行发现新地址，实际恢复原可信Wi-Fi连接，地址随认证更新。没有手工修改地址、数据库、公钥或绑定。截图/XML的09旧地址、11自动更新和12已连接及automatic-address-recovery.json记录这一过程；不能把初次发现过程说成即时成功。

恢复后另做一次受控手机force-stop→电脑API实际观察断开→重新打开MainActivity。2.84秒后原手机ID、电脑server_id及Wi-Fi可信会话恢复，证明原身份/Keystore仍可认证。随后通过电脑本机API发送“LinkOS 0.2.1 reconnect check 496”，确认delivered并在手机看到；再从手机原空草稿输入“linkos-0.2.1-phone-check-496”并点击发送，手机显示已送达，电脑API收到同一条incoming记录。两条自用测试消息保留，未操作剪贴板、通知、采集或其他设备。

电脑identity.dpapi、连接/剪贴板设置、名称四文件SHA保持；trusted_devices.json仅last_seen随成功认证更新，原device_id/public_key/permissions等字段保持。手机可信记录的endpoint/lastSeen随后可正常更新，不将其当绑定丢失。证据reconnect-events.json、reconnect-verified.json、desktop-state-after-reconnect.json、private/final-chat.json及手机14/17两方向界面。2.84秒仅表示地址恢复后的这次冷启，不表示初次旧IP发现耗时。

## 范围与收尾

本轮为真实手机完整更新、系统接受安装、原持久状态、实际Wi-Fi认证重连与双向消息子范围通过；与#494电脑完整自动安装/原状态/NSIS缓存证据合并使用。[RD-059](Real_Device_Pending.md)仍保留拒绝/异常中断/忙碌阻塞/登录/非空历史/OEM等未测矩阵；原聊天和任务历史为空，不能证明非空历史迁移。后续更高版本的真实网络差分、锁屏长时及蓝牙/其他业务未由本轮验收。

自有旧APK缓存39280932字节删除并核对task-cache目录不存在；本轮远端XML及#493遗留XML已删除。必要私有备份、证书、命令、回执和22组界面证据保留稳定根；ADB共享服务及正常应用不停止。最终手机回设备页、电脑后台普通PID15516，两端保持Wi-Fi连接；无后台测试进程、新worktree或构建缓存。test-summary-496.json集中最终范围，#497静态核对与本地提交后将准确SHA写cleanup-final-497.json，不推送。
