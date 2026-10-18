# 电脑0.2.1实际更新与原状态保留

客户端日期2026-10-18（America/Los_Angeles）。用户先要求双端更新，随后明确暂缓手机，并授权继续完成电脑端0.2.1更新、检查绑定与数据。本轮复用已发布应用bf3f098的正式包及第一阶段#486证据，main基线f963b3c77cf05d709b9f22db471347b588056b3e；未改运行源码、构建、重新发布或推送Git。

证据与受保护私有备份根：D:/tool/LinkOS/.builds/upgrade-021-20261018-01a14e6b。原始命令在该根preflight.py、restart-old.ps1、watch-desktop.py、verify-desktop-494.py及JSON回执；私有状态/DB/偏好不提交。第二阶段#494仅电脑完整更新、持久状态、缓存及界面范围通过，不能代表双端完整矩阵。

## 已执行流程

#493确认电脑0.2.0及Huawei手机0.2.0/code3，原手机在更新前已离线。停止手机后备份原信任DB/偏好/文件并恢复MainActivity，未清数据或重新绑定；实际自动下载0.2.1已观察，随后用户要求暂停手机。电脑5份原持久文件及API快照已备份，原聊天/文件任务记录均为空、绑定1台。已运行旧电脑的检查周期尚未到，重启同一0.2.0普通实例触发其既有启动检查，从正式渠道下载和验签后进入waiting_idle；主窗可见37.51秒仍不安装。手机界面切离LinkOS后未操作其他应用，相关临时截图删除；Computer Use随后返回物理Escape停止，未继续输入或替代UI。观察进程停止，#493以interrupted释放，不当作安装通过。

用户再次明确只恢复电脑后，#494重新取得独占资格，确认普通PID15764、业务空闲和waiting_idle。Computer Use第一次原生最小化点击报告geometry unavailable，未假定成功；重新定位、激活并刷新窗口几何后点击观察到的最小化按钮，刷新明确返回window is minimized。约33.33秒后原API短暂不可达，新普通PID7676出现，实际版本0.2.1。没有手工运行安装器或重新下载替代包；这是旧0.2.0完整包更新路径。

## 实际核对

- Windows安装记录DisplayVersion、已安装EXE ProductVersion/FileVersion及新进程API均为0.2.1；更新API最终phase=current，界面显示“已是最新版本”。逻辑安装位置仍为C:/Users/jacky/AppData/Local/LinkOS；Computer Use实际路径仍经本次Codex宿主重定向，不能据此证明注销登录后的路径行为。
- 原identity.dpapi、trusted_devices.json、connection-settings.json、clipboard-settings.json及device-name.txt五份文件前后SHA逐项相同；可信手机ID、公钥/权限、server_id、设备名和偏好均保持，原1条绑定在新版当前手机和设置页可见。没有重新绑定、卸载或清数据。新进程的local-api.json轮换不作为用户数据丢失。
- helper/DLL与正式交付逐字节相同，实际ProgramFiles系统摄像头DLL也相同；已安装EXE仅Tauri NSIS标记与裸交付的三字节差异，限定归一后逐字节一致，未修改已安装文件。
- update-cache/current-installer.exe与正式签名完整NSIS逐字节一致，SHA256为4a5cbaf531008ca3e648a5391587b9ebbfca5d7ab874f3d8ce03a54653b68168，后续差分基线缓存实际落盘。当前用户后台启动注册存在，仅检查注册，不冒充登录启动通过。
- 原收件目录路径保持，16个文件共134879230字节可读取并计算摘要。该目录内容快照实际在新进程出现2.76秒后取得；原始脚本曾标为before，已改名received-after-replacement-494.json并在回执纠正。因此这里只证明目录/文件存在可读，不声称16文件完成升级前后字节比较。原聊天及传输历史均为空，不能证明非空历史迁移。

准确回执：desktop-visible-gate.json、desktop-update-events-493.json、desktop-update-events.json、minimize-494.json、desktop-verified-494.json、desktop-summary-494.json、desktop-update-final-494.json、desktop-ui-494.json。#494票备注约32秒是粗略值，保存的时间差为33.33秒，以回执为准。

## 手机边界与尚未验收

#494未执行代理ADB/手机界面命令，也未点击电脑“安装新版”或触发手机安装。新版电脑内置USB升级器会自动检查并准备配套APK；实际电脑界面显示手机当前0.2.0、目标0.2.1及“新版已传送到手机”。因此不能声称手机缓存完全没变，手机应用仍未更新，后续须用户恢复授权并新取号。

原手机在更新前后均离线；绑定记录保持已经证明，本轮未验证实际重新认证或跨版本业务。主窗可见延后与实际空闲安装通过，传输/采集忙碌阻塞、异常中断、拒绝/关闭、注销登录、非空历史及后续更高版本的真实网络差分仍按[RD-059–060](Real_Device_Pending.md)待测。手机系统安装矩阵同样保持待测。

## 收尾与接续

自有更新观察进程已结束，无新构建缓存或worktree；普通PID7676留运行，设置页可见，未对手机进行收尾操作。必要私有备份及证据保留供后续手机验收；#493遗留远端XML在手机暂停期间未触碰，恢复手机时再核对清理。#495仅六份文档静态收尾与本地提交，不执行新测试、安装、发布或推送。后续操作先新取号、重新核对实际PID和版本，不沿用旧票或旧进程号。
