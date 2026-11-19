# 相册备份与可选清理

## 按需缩略图与权限短句（2026-10-24）

实现1692a9b，设计 `docs/plans/Album_Thumbnails.md`，第一阶段#1109、耗时/范围/失败更正集中 `docs/verification/Album_Thumbnails_2026-10-24.md`。现随0.2.22/code25正式发布服务器，准确发布与清理见Release_0.2.22_2026-10-24记录；实体RD-090待集中，本轮未代装日常。

- 权限恢复文案在Windows外围Hub的album_access_detail映射已识别的相册权限/共享错误为“请在手机端共享文件夹中打开权限”；不能把其他错误全部冒充权限问题。
- `album_thumbnail`复用线上LPAV kind1单帧（seq/time=0）和completed，严格当前随机entry、offset=0、无sha256；160px/32KiB JPEG，Windows还实际解码限制尺寸/分配。当前手机hello在原四项外声明既有允许的album_backup标记；旧电脑接受该标记，新电脑仅Wi-Fi且有标记时发预览。旧四项手机返回本地空预览，不能发未知操作或下载原图代替。
- AlbumMedia只读loadThumbnail、必要缩放/JPEG、取消与bitmap释放；PhonePeripherals IO组合、stop/撤权/关闭取消。缩略图不能改采集detail、打开采集、发transfer或授予删除资格。
- peripherals.rs私有一次性结果不进入普通快照；album_backup.rs独立门闩一次1张、当前批次/会话LRU最多128张，慢等待不持Job/Sessions锁。取消/开始备份/新批次清缓存，失联/换会话拒绝缓存；无永久缓存。UI `album-backup.ts/.css` IntersectionObserver只请求可见及邻近行、固定56px槽、代次与设备隔离迟到回复，失败保留占位。
- Tauri `album_thumbnail`和POST `/v1/album-backup/thumbnail`共用Hub，严格 `{id,entry}`；无原始路径。后续修改同时维护三协议、共享JPEG向量、core/Rust/设备/renderer回归；复跑命令和自有MP4配方见专项记录，不对日常图库运行夹具。

2026-10-24访问失败：AlbumMedia分别检查所有文件权限和当前peer共享开关，以固定AlbumAccessFailure经PhonePeripherals返回，不能把共享关闭误报为100 GB限制，不能自动打开开关。AlbumAccessDeviceTest覆盖权限拒绝/实际请求错误；#1095根因与#1101经用户授权原UI恢复后8082项读取（未选择/传输/删除），以及新版布局阶段集中`docs/verification/Album_Access_Layout_2026-10-24.md`。重验与系统清理顺序不变。

2026-10-23“读取相册”桌面闪退修复0b47e46：同步Tauri入口不能依赖调用线程的Tokio运行时，Hub四个任务启动统一用`tauri::async_runtime::spawn`。普通线程回归覆盖scan/begin/start/cleanup，原取消、校验及系统确认不变。实际IPC脚本`scripts/check-album-runtime-native.mjs`必须经desktop_runtime正常桌面上下文运行，显式隔离实例；离线诊断不伪造在线手机。#1001最终通过，失败/安装与限制集中`docs/verification/Album_Read_Crash_2026-10-23.md`；完整用户相册仍RD-090。

2026-10-23用户追加读取动效、修改日期筛选后逐项勾选、暂停/继续及暂停时显式清理已校验项目；设计与解耦边界见 `docs/plans/Album_Backup_Controls.md`。实现59d15b0，最终第一阶段#952及#949有效子范围通过，#954已合入，#955日常电脑EXE87551c37已安装/数据保全通过；准确证据、换行核验更正、清理与限制集中 `docs/verification/Album_Controls_2026-10-23.md`。此前双端本地安装#939及用户旧8064项批次进展集中 `docs/verification/Album_Daily_Update_2026-10-23.md`；手机原件未清理，新增控制实体仍按RD-090，不把安装或自有模拟器删除当作日常删除验收。

## 范围与暂停维护（本轮）

- `album_backup.rs` Hub独占entries/selected/worker/cleaning/pause_requested/paused_from；scan仅枚举，初始不选，catalog按100项分页，select为1–100精确句柄原子校验，select_range按modified秒边界批量选择。begin冻结非空选择后才创建目录/发起原传输；旧显式全量start保留兼容。筛选日期是文件修改日期，结束日UI转换为次日零点排他边界。
- 快照仅增加listed/selected/pause_requested计数/状态；不能把整本相册塞入每700ms快照。目录创建/文件I/O不持Hub互斥，worker或cleaning未结束时不得覆盖当前Job；取消读取末尾必须进入cancelled，不能复活selecting。UI有界分页、原生复选框及文本节点呈现文件名，保持跨页选择；迟到catalog回复按批次/序号丢弃。
- 读取页、完整复制/源重验/manifest持久后才checkpoint；pause先pending，phase=paused后不发新fetch。resume仅同进程当前批次，清空token，不承诺重连/重启恢复。暂停清理保持备份worker等待，cleaning期间禁止resume，原安全删除链不变，清理结束回paused。cleaning独立生命周期防止取消后旧清理回调覆盖新批次。
- Tauri与本机API复用上述Hub，新增scan/catalog/select/select-range/begin/pause/resume路由；严格参数见desktop-api-v1及客户端。album-backup-v1只补本地工作流说明，手机线上帧/权限未改变。
- 回归入口：Rust album_backup/desktop_operations；`session_tests::android_album_backup_host`与原API36设备夹具现在覆盖scan默认不选、单选/范围选择、暂停/继续及原保留/系统确认清理；夹具仍仅删除测试模拟器自有两媒体，严禁用于用户日常相册。UI `windows/tests/album-preview` + `scripts/check-album-controls.mjs`覆盖读取动效、分页/日期、浅深320px大字、暂停边界与默认保留。先FIFO；真实相册/长视频/暂停等待/手机系统确认继续RD-090。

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
4. 当前最多 20000 项，单文件复用 transfer-v1 的 100 GB 上限，手机预哈希和清理重验限时两小时；枚举超过上限在下载前失败，超大文件单独报错并保留。仅本地 MediaStore 图片和视频，排除待发布及回收站；不能把云端图库或未索引文件称为已备份。拒绝不支持名称，避免静默漏项。
5. 清理资格仅当前进程/会话能力有效；重连后需重新备份，重启后不从磁盘清单恢复清理权限。已完成备份文件不因取消而删除；已提交删除无法撤回。
6. 备份复用现有收件传输，电脑收件目录仍可能保留接收副本。日常用户数据不作为任务缓存自动清理。
7. peripheral_hello保留原四项，并可带旧电脑已允许的album_backup标记用于缩略图协商，不能发旧解析器未知feature。相册/缩略图需相应两端更新；旧手机无缩略图能力只显示占位，拒绝新操作不得伪装成功。

## 修改与验证

先更新契约及共享向量、核心参数和状态，再更新适配器、Hub 和 UI/API。修改删除路径须检查 system grant → ready → 电脑再验 → commit → 手机再验 → delete 顺序及各步取消/断连。不得把权限对话框返回 OK 当作文件已删除。

取 FIFO 后运行 core AlbumBackupProtocolTest/PeripheralControllerTest、Rust album_backup/peripheral/desktop_operations 回归、TS/Vite、双 APK/lint；API36 `AlbumMediaDeviceTest` 验证图片/视频、peer隔离/原件变化/取消/能力失效，`android_album_backup_host` 配合 `AlbumBackupBridgeDeviceTest` 验证真实 pinned TLS 备份和默认保留。host 通过 LINKOS_BRIDGE_OUTPUT/PORT=0 隔离，QR 写入手机私有 album-qr.json，所有 ADB 必须明确模拟器序列号。UI 验证窄屏、深浅色、确认框默认保留、失败列表。真实大视频/OEM图库/系统授权确认集中登记唯一真机清单。

联调宿主会自行创建受隔离策略要求的received目录；若冷启动SystemUI未就绪，先等待系统恢复并预热MainActivity，不能把系统ANR下的握手超时当作功能通过。当前系统授权按项执行，大量真实媒体仍按RD-090验收。
