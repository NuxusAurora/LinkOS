# 相册备份与可选清理

2026-10-23；基线 main `83aa07e82d37347a47c121750697391f2d4e5c43`，独立 `codex/album-backup` worktree；实现 `0fec95b219021ff41f90eef40bfa94b51336275a`。用户授权图片和视频备份到电脑、校验后可选清理，默认保留手机原文件；实现及维护见 [方案](../plans/Album_Backup.md) 与 [维护指导](../../.agents/skills/linkos-feature-maintenance/references/album-backup.md)。

## 已验证

- #916 core145、Node33、TS/Vite、双 APK/lint、API36 `AlbumMediaDeviceTest` 1项：真实 MediaStore 图片/视频、peer隔离、校验后仍保留、源变化和取消不删、仅匹配已校验条目可删除、连接能力清除。
- #917 Windows Rust201项通过、21项默认忽略；桌面宽760/窄360/深色确认界面实际渲染检查及6项行为检查：默认不清理、默认焦点保留、取消/Esc不删、明确确认仅一次、窄屏无横向溢出。实际 custom-protocol EXE 在独立 `album-backup-917` 实例运行，本机认证 `/v1/album-backup` 返回只读空状态；未使用日常身份/绑定。
- #918 等待 extension hello 的回归补齐，Rust202项通过、21项默认忽略；最终电脑 custom-protocol EXE 构建通过。21项忽略包含需要设备/签名发行候选的独立入口，不计入通过。
- #919、#920：官方 `LinkOS_API36_B` / `emulator-5582`，Android16/API36 AOSP x86_64，Emulator37.1.11/WHPX；`android_album_backup_host` + `AlbumBackupBridgeDeviceTest` 各1项最终通过。真实配对 pinned TLS、原文件协议接收/原子提交、最终副本大小/SHA-256与清单、手机当前内容核对；电脑发出保留阶段信号后，手机逐字节确认两项原文件仍在；随后明确批次 token、两次真实系统 WRITE 授权、电脑再次校验和手机再次校验后，仅删除两项自有夹具，电脑备份仍可读。夹具为759字节 JPEG及32字节视频容器字节，验证媒体枚举/原字节备份，不证明可播放视频、长视频性能或大相册吞吐。
- #920最终双 APK及lint通过（0 errors，既有warnings保留）；安装 APK 与本次产物SHA一致。最终手机确认页系统栏避让截图已检查。最终同候选 warm MainActivity 复验设备23.891秒、宿主40.75秒通过。

最终526项非 Markdown Git源码/配置/协议/测试输入按路径排序、文件内容CRLF规范化为LF后逐项SHA-256，再对紧凑排序JSON求SHA：`602dbb7317eca8f4ba8259923970eae7f386b9fb4bf4ca91370c8b37235c9a58`。

产物摘要（均为内部验证包，未安装日常或发布）：

| 产物 | SHA-256 |
| --- | --- |
| 最终主 APK | e01477b3034a149f2957e50ee6f171b1a57f1ccddcff3ec463a499231a32bb65 |
| 最终测试 APK | ccba3bb6d733df4bc516e4714e628f1aaf6615cf3901978b4c572d01d0ca04e2 |
| Windows custom-protocol EXE | 6b211a6ab5b66ddce5d26426a1f2ff578e3b685322ab5a0abe75156afed3e0e2 |

## 失败、修复与环境限制

#916新增Rust联调测试错误字段导致编译失败，并发现暗色删除按钮对比不足；均修正后复验。#917发现连接快照早于手机工具hello，备份现在最多等待15秒工具就绪，不提前发送或重试删除。#918首次隔离宿主未准备required received目录导致安全拒收，后续宿主自行创建；系统授权测试驱动最初遗漏大写ALLOW，#919修正大小写匹配。以上失败票不作为通过证据。

#919曾出现模拟器System UI ANR，在只操作测试模拟器的“Wait”后自动授权驱动继续通过。#920初次冷启动也被SystemUI ANR阻塞并触发握手超时；等待系统恢复、预热MainActivity后，同一源码/同一安装产物重跑完整链路通过。未重启ADB、重置AVD或操作真手机；不把环境恢复解释为真实手机稳定性通过。浏览器连接工具不可用，桌面UI检查使用独立headless Edge组件测试夹具，不在日常产品里加入模拟在线设备。

## 解耦复查

本次及直接调用链通过：相册适配器独占MediaStore/会话能力/源重验；Controller只验证请求；桌面独立Hub拥有批次、文件和清单；UI/本机API使用同一服务的只读快照和明确命令。系统适配器没有UI依赖，未复制传输协议或共享目录写接口；断连、取消、Activity关闭和撤回使未完成的清理失效。测试实例备份目录也限制在本实例根内。现有单传输引擎及2GiB限制作为必要依赖保留。

## 交付边界

仅备份系统索引到的本地图片和视频，排除pending/trashed；每批最多20000项，单文件2GiB。每次建立独立批次，不覆盖或自动去重；文件以能力ID及扩展名保存，manifest.json保留原名称、大小、摘要和电脑位置。清理资格不跨进程/会话恢复；未校验、缺失或变化项目不删。Android当前逐项请求系统授权；电脑原收件目录还可能保留接收副本。没有自动恢复、云图库备份或目录任意写回。

真实OEM相册、常用视频格式和长视频、实际Wi-Fi/蓝牙、系统拒绝、权限撤回/后台/锁屏、磁盘满及大相册表现统一由RD-090集中验收。日常两端、版本号、服务器下载/公告及Git远端未改。

测试自有进程、临时安装、ADB reverse及本轮启动AVD均已清理。已删除本任务 .builds/album-backup-20261023、worktree内Android app/core build、.gradle/.kotlin、Windows dist/gen及唯一album-backup-917测试profile，共12337文件、7,951,275,719逻辑字节；八个精确目录实际不存在，未测量磁盘净释放量。原始包、日志、截图和测试回执均不再可用，后续须从源码重建；共享工具/依赖、日常身份/收件/安装及其他任务目录保留。
