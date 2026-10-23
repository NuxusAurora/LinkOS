# 相册备份与可选清理

2026-10-23 用户授权 REQ-002，设计见 `docs/plans/Album_Backup.md`。实现0fec95b，第一阶段#920通过（Rust202/core145/Node33/桌面UI与真实API36 TLS及系统授权清理，范围与失败历史见 docs/verification/Album_Backup_2026-10-23.md）；实体待RD-090，未安装日常或发布。

## 入口与归属

- `protocol/album-backup-v1.json` 定义共享向量与两阶段清理；`peripheral-v1.json` 添加操作，`desktop-api-v1.json` 添加本机 API。
- Android core `PeripheralProtocol/PeripheralRequest` 严格解析摘要和随机条目 ID；`AlbumMedia` 独占 MediaStore 枚举、当前会话能力、摘要及删除，检查所有文件访问权限和每电脑共享开关。`PhonePeripherals` 复用原 transfer-v1 发送；普通 PhoneFolders/SAF 保持只读。
- `AlbumCleanupActivity` 在手机请求单条目的系统写入授权，返回 ready 时尚未删除，保持 Activity 生命周期。电脑重新校验副本后发送 album_commit，手机重验源摘要与大小后调用 resolver.delete。取消、断连、撤回、Activity 关闭均使未提交的删除失效。
- Windows `album_backup.rs` 拥有一个有界串行批次、状态快照、文件和 manifest.json；`SessionService` 创建同一个 Hub，Tauri 命令和本机 API 复用它。`windows/src/album-backup.ts/.css` 仅展示快照和明确命令。

## 必须保留

1. 备份完成默认保留手机原文件，清理是独立操作；prepare 返回准确数量/字节/位置和一次性 token，confirm 才执行。未备份、校验失败、清单保存失败不得清理。
2. 传输完成只是第一层校验；电脑最终落盘副本再次 SHA-256/大小校验，手机核对当前内容。系统授权后电脑再验，手机提交删除前再验。电脑文件缺失、变化或目录重定向拒绝。
3. 输出为用户选择文件夹下独立 LinkOS-Album-<随机ID> 批次；文件以条目 ID 命名且不覆盖，manifest.json 保存原文件名/大小/摘要/文件位置和已清理状态。清单临时写入、sync、原子替换；失败不自动删除手机。恢复手机文件须用户自行导入备份，本轮不提供自动恢复。
4. 当前最多 20000 项，单文件 2 GiB；枚举超过上限在下载前失败，超大文件单独报错并保留。仅本地 MediaStore 图片和视频，排除待发布及回收站；不能把云端图库或未索引文件称为已备份。拒绝不支持名称，避免静默漏项。
5. 清理资格仅当前进程/会话能力有效；重连后需重新备份，重启后不从磁盘清单恢复清理权限。已完成备份文件不因取消而删除；已提交删除无法撤回。
6. 备份复用现有收件传输，电脑收件目录仍可能保留接收副本。日常用户数据不作为任务缓存自动清理。
7. ordinary peripheral_hello 保持原四项，保证新手机仍可使用旧电脑的原工具。相册功能需两端更新；旧手机拒绝新操作时不得伪装成功。

## 修改与验证

先更新契约及共享向量、核心参数和状态，再更新适配器、Hub 和 UI/API。修改删除路径须检查 system grant → ready → 电脑再验 → commit → 手机再验 → delete 顺序及各步取消/断连。不得把权限对话框返回 OK 当作文件已删除。

取 FIFO 后运行 core AlbumBackupProtocolTest/PeripheralControllerTest、Rust album_backup/peripheral/desktop_operations 回归、TS/Vite、双 APK/lint；API36 `AlbumMediaDeviceTest` 验证图片/视频、peer隔离/原件变化/取消/能力失效，`android_album_backup_host` 配合 `AlbumBackupBridgeDeviceTest` 验证真实 pinned TLS 备份和默认保留。host 通过 LINKOS_BRIDGE_OUTPUT/PORT=0 隔离，QR 写入手机私有 album-qr.json，所有 ADB 必须明确模拟器序列号。UI 验证窄屏、深浅色、确认框默认保留、失败列表。真实大视频/OEM图库/系统授权确认集中登记唯一真机清单。

联调宿主会自行创建受隔离策略要求的received目录；若冷启动SystemUI未就绪，先等待系统恢复并预热MainActivity，不能把系统ANR下的握手超时当作功能通过。当前系统授权按项执行，大量真实媒体仍按RD-090验收。
