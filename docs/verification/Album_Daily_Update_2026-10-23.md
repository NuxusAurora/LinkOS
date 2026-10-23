# 含相册备份的双端本地更新

用户要求电脑与手机更新到包含相册备份的最新本地主线，并明确保留手机原文件。FIFO #939从固定main `1e256f1b951422855cecef2877e9050fc97cc888`在独立album-deploy工作区构建/验证/覆盖安装，两端版本仍0.2.16/code19，为未发布的同版本本地功能更新；服务器公开0.2.16未被替换，未推送Git。包含相册实现0fec95b及主线已验证通知界面，不包含另一工作区未完成的电话实现。

## 安装与保全

- Android debug APK 39,246,487字节，SHA256 `6f633285cd4c599feef8ce74dca144ee31eea033c8b47483b32caa8a55bd4ab2`；与真机原包比对证书 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`一致，包名dev.linkos.app/min31/code19。APK构建、lint完成退出0，既有警告保留。
- 实际Huawei PLA-AL10，Android当前用户0；明确serial的`install -r --user 0`成功，安装路径实际APK SHA与候选一致，MainActivity启动ok。原UID10234、firstInstallTime、ceDataInode515924、6份偏好及信任数据库主文件摘要保持；未卸载/清数据/请求相册删除。生产信任、收件与媒体不作为缓存删除。
- Windows以`cargo build --offline --release --features tauri/custom-protocol --bin linkos`构建，退出0、8个既有warning；保留NSIS更新方式的唯一Tauri包类型标记UNK→NSS。实际EXE SHA256 `cdec6bafab5cea4926cdff180e724c9e9c91ee765e61a09038be6af824970904`。
- 独立`--test-instance shell-1df9d8ad999e`实际嵌入WebView共17项通过，包含原生启动/重复启动及相册入口、未备份不显示清理；实际相册页面截图已查看。隔离实例已停止。日常仅原位替换`C:/Users/jacky/AppData/Local/LinkOS/linkos.exe`，由正常桌面上下文启动，实际业务PID33712/物理路径正确；安装文件与候选SHA一致。系统helper/DLL、卸载器、摄像头注册未变。
- 原10份电脑持久文件逐项SHA保持，身份/可信设备/偏好未改；31个收件文件相对路径和SHA保持。安装后本机API相册快照正常，cleaned=0/can_cleanup=false。手机Wi-Fi曾关闭，用户重新连接后原绑定自动Wi-Fi在线；未修复驱动、改系统网络或重配对。

## 过程与边界

最初构建进程意外结束，具体外部原因未确认；续编译E0786指向多个缓存，检查304个rmeta发现40个文件头为全零，非源码编译错误。第一次删除143个零头缓存后仍存在缺失rlib/指纹不一致；随后确认编译退出，删除本任务独占target并全新构建成功（6分11秒）。不将第一次/中断/lint未完成状态当作通过。

用户之后自行从电脑发起F:/111下8064项真实相册备份。首次“无法读取”反馈对应长时间枚举，后续只读观察已进入备份，10项校验通过/0失败/0清理；只代表当时进展，未认定整批或RD-090通过。相册入口当前仅电脑端，手机提供原可信会话中的媒体访问。用户随后追加读取进度、日期后逐项选择、暂停/继续及暂停后显式清理需求，见[计划](../plans/Album_Backup_Controls.md)，不能把旧安装版本算作这些新需求已实现。

## 清理

#939隔离测试结束并释放。临时安装包/原APK副本/私有ACL状态备份/原始日志截图/脚本、独占target、Android项目build/.gradle/.kotlin、dist/gen和唯一测试profile已删除：最后一轮7246文件、2,214,365,525逻辑字节，全部精确目标确认不存在；此前为修复损坏缓存另有删除，未保留完整总量，不计作此数字。两个共享依赖junction只解除入口，目标保持。管理album-deploy工作区已归档，磁盘与Git worktree登记移除，恢复快照保留。原始包/证据不再可用，实际安装、用户F:/111备份、手机原件、共享依赖及其他任务保持。
