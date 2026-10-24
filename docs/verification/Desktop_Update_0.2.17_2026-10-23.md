# 电脑实际更新至 0.2.17 · 2026-10-23

用户明确授权更新电脑并保留绑定和设置。复用服务器正式584e261/0.2.17完整签名安装包及#967/#968/#970证据；不构建或修改业务源码，不重新发布、不推送Git，不调用手机安装或ADB。本轮为第二阶段指定电脑单项#972，通过范围仅如下。

## 更新与版本

通过scripts/desktop-api.py正常桌面上下文读取实际普通电脑，旧版本0.2.16/PID10116、1条绑定且手机离线；文件任务均completed、采集/声音/相册无进行中任务。原更新状态留有先前检查failed；本轮POST /v1/update/check一次成功检测0.2.17，随后POST /v1/update/install(version=0.2.17)一次接受，沿用原pinned签名校验与业务忙碌门槛，没有直接替换EXE、关闭证书验证或重复安装。

观察到downloading“正在下载差分更新”（total=18,539,622）、API短暂不可达、新普通进程PID29760出现，API版本0.2.17。实际安装目录C:/Users/jacky/AppData/Local/LinkOS/linkos.exe，正常桌面已解析物理数据目录为C:/Users/jacky/AppData/Local/dev.linkos.desktop，非Codex/MSIX影子目录。实际EXE SHA256 `285f02b872c0ea62857e850d77fb5de35760c7124726053a16379a27fe7580d6`与已核签名NSIS提取EXE完全一致；当前用户安装记录DisplayVersion=0.2.17。

正式update-cache/current-installer.exe SHA256 `572b1025117527d67be39b7fdef43218eefee21d7b7c6d4556312c711690c27c`与正式0.2.17完整NSIS一致，作为后续差分真实基线保留，不属于本任务临时缓存。

## 原绑定、设置和收件

安装前在当前用户/SYSTEM专用ACL下备份9份持久文件与旧EXE；收件按实际GET /v1/files.received_dir建立只读路径/长度/SHA基线。9文件：identity.dpapi、trusted_devices.json、connection-settings.json、clipboard-settings.json、desktop-update-settings.json、device-name.txt、notification-settings.json、received-history.json、shell-send-settings.json。前后SHA逐项相同，无last_seen例外；server_id及原1条绑定保留，自动更新enabled=true保持，没有重新绑定或重置。原87个收件共236,517,318字节的路径、大小和SHA全部相同。

临时诊断初次误用默认Received路径，已在安装前改按真实API目录补齐87文件基线；附加只读断言曾因默认GBK读取UTF-8失败，改用显式UTF-8后核对通过。该异常不写用户数据，产品自有忙碌门槛仍在安装前生效，安装API没有重发。技术版本和数据核验不代表所有UI偏好逐项视觉验收。

## 限制与清理

原手机在更新前后均离线（connected=0），不能称新版本重新认证、消息/文件或蓝牙联通通过。未调用防火墙授权；普通实例GET /v1/firewall返回configured=false、disabled=false、profiles=4、restricted=false，仅只读检查成功，不表示端口已放行或网络可达。实际UAC/策略/真实LAN和蓝牙仍RD-093；真实更新其他异常与手机系统安装仍原RD-059/060/066。没有手动操作手机，应用原有配套APK准备行为未单独验收。

#972结束后仅新版普通进程PID29760留用，安装/维护/观察子进程已结束。D:/tool/LinkOS/.builds/desktop-update-017-20261023的24文件、72,419,169逻辑字节私有备份、脚本、原始快照和回执已实际删除且目录不存在；原始证据不再可用，仅保留本记录摘要。正式应用、状态、用户收件及正式更新缓存保持。#973仅五文档静态收尾并本地提交，不改源码、重复安装或推送。
