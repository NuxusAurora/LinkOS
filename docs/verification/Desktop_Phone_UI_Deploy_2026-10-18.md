# 日常电脑更新为手机式界面

客户端日期2026-10-18。用户明确要求“把日常电脑客户端更新成这个新界面，保留现有绑定和设置”。本次仅本机电脑程序替换，无产品源码改动、手机安装、公开发布或Git推送。主线登记基线5105605，运行内容为已验收464ab8a/23e07fb，与#506的156项输入LF摘要全部一致。

原desktop-phone-ui归档恢复工具报告snapshot缺失；源码仍完整在main，因此新建本聊天desktop-phone-ui-deploy管理worktree及分支，从5105605构建，无恢复/改写其他工作区。

## 构建与隔离验证（#511）

独立Cargo target位于本任务task-cache，TypeScript/Vite与cargo build --offline --release --features tauri/custom-protocol --bin linkos通过。原0.2.1/code4手机更新包每个APK/ADB/DLL/NOTICE的大小与SHA按已发布manifest验证后原样嵌入，不拿上轮缺配套资源的开发测试EXE替换日常。

本次是保留当前版本号0.2.1的本地运行程序更新，没有生成/重发同版本公开安装包。按tauri-utils/platform.rs的build-patched bundle类型，暂存候选将唯一UNK标记改为原安装的NSS，恰好3字节且长度不变，保持现有NSIS自动更新路径；未经修改的Cargo原件SHA为63d769793e56ecc420155186f7d550b2c803361b1697c56b086662e6c48cea7a。helper/DLL源码相对原发布无变化，暂存组件与原安装及原发布逐字节一致。没有更改签名验证或公开更新渠道。

候选及实际安装EXE：**68,532,224字节**，SHA256 **addf4fa51e5e2591796032a6a14190faec9ada3080cebd0a13036f66e48e9959**。ui-deploy-511隔离实例PID28316、loopback/API、真实嵌入前端的三底部入口、未绑定/发送禁用和设置/更新返回通过，截图已查看，无fixture设备。该实例phone_update_phase=unavailable是测试模式禁用，不当作真实USB失败/通过。原#506前端19/Rust122/浏览器14组在输入不变范围复用。

## 日常替换与核对（#512）

API先确认文件、JPEG/AVC投屏、声音、外设及应用更新无活跃任务。原普通PID15516来自当前用户LocalAppData/LinkOS/linkos.exe；用进程句柄核对实际同一文件后精确停止。没有调用会把Wi-Fi/蓝牙偏好保存为OFF的/v1/connection/stop，也没有清应用数据或重新绑定。

停止后先备份原安装目录文件与61份持久状态（含身份/可信记录、名称/通道/剪贴板配置、原手机更新资源及完整NSIS缓存）。私有目录用当前用户/SYSTEM ACL保护；WebView和camera运行缓存保留原地不参与恢复，local-api.json是按进程轮换的凭据清单。原程序、状态和历史导出均在本任务private/，没有提交凭据或用户内容。

先暂存新EXE并核对候选SHA，再原子替换唯一linkos.exe；helper、摄像头DLL、安装脚本、卸载器及注册信息没有替换。第一次普通新进程24952实际界面三入口、原手机名/一条可信记录、原电脑名称和设置返回通过，截图已查看。随后移除检查用CDP环境参数，普通冷重开为**PID28232**；API及安装EXE摘要再次通过，9525/9526检查端口均关闭。普通新程序保留使用。

| 核对项 | 实际结果 |
| --- | --- |
| 原身份/信任/设置与资源 | 61文件前后SHA全部相同，无额外持久文件；server_id、原1台可信手机的ID/公钥/权限、电脑名保持；没有last_seen例外 |
| 设置快照 | 音频playback/capture/volume、剪贴板目标及自动更新开关前后相同；原Wi-Fi服务已恢复。通知自动策略未变，但离线自动会话候选device从旧ID重置为null，等待可信手机重新连接，不称该瞬时字段保持 |
| 已接收文件 | 原收件路径相同；17文件共135,123,450字节，升级前后相对路径/大小/SHA逐项完全相同 |
| 安装与系统 | 原helper/DLL/卸载器/脚本SHA、当前用户启动及卸载注册信息相同；版本号仍0.2.1。本机公开签名NSIS缓存字节保留 |
| 原生界面 | 日常实际加载手机式三入口、设备卡及设置分组；已绑定手机显示未连接；phone_update_status为waiting、target0.2.1，内置更新资源可用 |
| 内存历史 | 替换前2条聊天消息、1条完成任务记录均已导出private/runtime-history-backup.json；原实现历史只保存在内存，重启后聊天/任务列表为0。实际文件未丢失，不声称全部历史保持 |

首次数据比较命令因Windows默认GBK读取UTF-8回执失败，未修改用户数据；用Python -X utf8执行同一脚本后持久文件/收件核对通过。后续只读快照比较发现通知device不相同，追踪notifications.rs的open/attach_experience：原automatic=true默认策略不持久保存会话候选，断连Guard保留旧device而重启open在无配置文件时为None/automatic=true。前后notification-settings.json均不存在，新快照为“等待可信手机连接”，证明原自动策略保留；没有调用会改为automatic=false的显式select/API。settings-snapshot-comparison.json如实记录该字段不同，不将它误认配置丢失或强写旧候选。

真实手机前后离线，没有操作手机、重新绑定或验证联机发送/音视频/跨页活动功能；相关RD-062/061及其他实体矩阵继续待测。用户已获知内存历史导出与列表清空，不将其归入“绑定设置全部保留”。

## 证据、恢复与清理

稳定根 **D:/tool/LinkOS/.builds/desktop-phone-ui-deploy-20261018**：build.ps1/prepare.py/deploy.py/ui-check.cjs、input-verification.json、candidate.json、隔离及日常UI截图/回执、installed.json、verification-24952.json、verification-28232.json、clean-start.json、final-debug-ports.json和settings-snapshot-comparison.json。private/保存原程序、61份原状态、收件前摘要及API/历史备份；备份保留，不自动回写用户设置。必要回退时先新取号、API确认业务空闲及精确普通PID，再只从private/program-before/linkos.exe恢复原EXE并重新核对原状态；不能在运行中覆盖或把旧状态无条件写回。

#512只关闭实际日常界面/状态保留/冷启子范围，RD-062其余场景待用户集中验收。两个自有依赖junction只解除链接，共享.tools/node_modules保持；独占Cargo缓存和ui-deploy-511 profile已移除。管理worktree归档，archived_worktree附件、磁盘路径与Git登记移除确认；delivery完整候选、verified-frontend及必要证据/私有备份保留。#513仅六文档静态收尾，本次没有新的运行源码提交或公共发布。
