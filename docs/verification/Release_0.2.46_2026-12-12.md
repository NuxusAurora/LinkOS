# LinkOS 0.2.46 / Android code49

发布源码 `64eb9a91c5042991e3a329408fa1e80515fad847`，含电脑直连文件互传 `fa0b18f7`。两台实体电脑和日常升级分别待 [RD-142、RD-143](Real_Device_Pending.md#rd-142-windows-电脑直连互传待用户集中真机测试)。

## 第一阶段 #1630

Windows 原生桥、TS/Vite 生产构建、Node 40 项、Rust 307 项通过（默认忽略 31 项，另显式通过其中两项签名与差分验证）。Python 公告 3 项、发布 13 项、差分和路由各 5 项通过。Android 首轮核心测试中 TransferControllerTest 第 209 行提前检查清理计数失败，源码先发布 failed 状态再执行 cleanup，存在时序窗口。未改源码，重跑全部 216 项通过，双 APK 构建成功。

Android 16/API 36 独立模拟器 LinkOS_046（emulator-5580）从正式 0.2.45/code48 同签覆盖到 0.2.46/code49，已安装 APK 哈希一致。PackageDelta、UpdateConsent、UpdateProgress、ReleaseNotes、UpdateSettings、FileProviderIsolation 六组共 11 项通过。Windows 验证签名、篡改拒绝，从旧包重建 NSIS 完全一致。包内 EXE 与构建输出仅差 Tauri 类型标记 UNK → NSS 三字节，SHA-256 为 `e43504a0eede8f8a4dcaf6a7071574f738c75d50fc0ba29e05620a128a5ed43d`，隔离实例 rel046 的 /v1/update 返回 0.2.46。模拟器与实例均已退出，未操作日常安装。

| 候选 | 字节 | SHA-256 |
| --- | ---: | --- |
| LinkOS_0.2.46_x64-setup.exe | 20595897 | `3772cde33abd8be9714545cb8f5acff0cfda6b52e23d97a879bb2af01b672100` |
| LinkOS.apk | 42601820 | `acebfe4e4c357efb86c5749f642d0f6285dd77428f5186db1016a646189e48cc` |
| windows-from-0.2.45.ldp | 20552990 | `118b6e8c696db60de54a5081d716ff55074aae373787ed9389d9817ae3d8cecf` |
| android-from-0.2.45.ldp | 54228 | `c8886d23c5ed1c9ed15ac7b93902562038f912a04b834aa9462fdf643b221b90` |

限定解耦复核通过。发布改动限八处版本入口及公告，沿用原协议、签名和独立更新清单。复验从项目 FIFO 取票，按 RUNBOOK 运行桌面与 Android 回归，使用 scripts/build-release.ps1、scripts/delta-package.py 和原版 0.2.45 安装包，另运行 Rust 的 signed_candidate_delta_round_trip 和 signed_installer_and_tamper_rejection。

## 正式发布

2026-12-12（太平洋时间），#1631 将 `e37369521e38` 快进到本地 main。#1632 由 Space 和上海镜像分别用线上 0.2.45 重建并核对 11 个文件。主站 SSH 上传缓慢，上海先放置版本目录，主站从上海 HTTPS 取得差分。主站首次 sudo 未通过，重新认证后发布成功，再切换上海镜像清单。生产载荷均与上表一致。

两站 10 份公网清单和 8 个文件已完整核对。上海大文件及 Space APK 单次下载多次超时，按字节范围重试后核验了全部内容。Space APK 使用 82 段，拼接后 SHA-256 与签名包一致。网络慢时可使用上海镜像。上海旧迁移入口清单字节保持不变，Windows 为 0.2.33，Android 为 0.2.34。

原发布器仅修改旧站下载卡片。统一门户原卡片仍是 0.2.42，且根域名的相对下载地址返回 404。核对原文件哈希并持锁原子更新统一门户 /space/ 中的 LinkOS 卡片及两层脚本缓存版本，改用 Space 绝对地址，其他项目不变。公告从 `f3f13f7a542032da6342cbf19a0d51bfb3c669f16e026d5b16a2b594e83ac295` 更新为 `7fc1471f6f84080b6b67fd484404cf0c9470d77419868cb0f9f341af2a770f2b`，历史文章字节不变。已复查实际门户文件、旧地址 302 和匿名登录跳转 303，未登录做视觉验收。

- [Space Windows](https://space.nuxusaurora.com/updates/linkos/windows/0.2.46/LinkOS-0.2.46-setup.exe) · [Space Android](https://space.nuxusaurora.com/updates/linkos/android/49/LinkOS.apk)
- [上海 Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.46/LinkOS-0.2.46-setup.exe) · [上海 Android](https://nuxusaurora.cn/updates/linkos/android/49/LinkOS.apk)

已删除本地发布及测试产物 15,436 个文件、8,909,251,346 逻辑字节，主站暂存和发布备份 34 个文件、87,223,044 逻辑字节，上海暂存 17 个文件、83,841,874 逻辑字节。保留正式服务所需版本目录。
