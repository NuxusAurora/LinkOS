# LinkOS 0.2.43 / Android code46

候选源码 `4d30a69249e901597244301202ba7f2a17c9b6a9`，包含无线通道交接和蓝牙聊天。Windows USB 升级目标与 Android code46 一致。签名仍使用既有 Android 签名身份和 Windows 更新公钥。

- #1597 通过 Android 核心 215 项、双 APK、API36 从 0.2.42/code45 同签覆盖后的更新仪器 4 项，及 Windows Node 40 项、TypeScript/Vite、USB 升级 Rust 8 项、Python 21 项。Android 与 Windows 均从正式 0.2.42 载荷重建新签名包。Windows 实际差分在生产 Rust 解析器上通过，篡改后签名拒绝。
- 签名 NSIS 内 EXE SHA-256 为 `f9078a6927ce6e59ad7a710f2a39c93732d8c8aa6fefc32fdfa45f1f9da7e6cb`，隔离 API 返回 0.2.43。与未打包 EXE 的三字节差异为 Tauri 写入的 NSIS 类型标记。
- 精确旧包经源站原有中继读出并核对 0.2.42 发布记录 SHA-256。公网全量和若干范围请求遇到超时，已基于正确旧包完成候选重建。实体换路按 [RD-138](Real_Device_Pending.md#rd-138--wi-fi-与蓝牙切换待用户集中真机测试) 验收。

| 签名候选载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| Windows NSIS | 20468694 | `4ef8661840007c78b7eb768bf5121337410a54d253cfd5e15bbedaef6197a915` |
| Android APK | 42583663 | `790bfc72b0878d3443c865eb3d990c38343664401cff695e9befb34cb2d364df` |
| Windows 0.2.42 差分 | 20425734 | `e3c43ce663488e9464dd8133ff711120d45d4480369a1bd4603fbbc2783e1d2e` |
| Android 0.2.42 差分 | 598535 | `fbb35883956a50de5f76fb30bc2288a406a936a1fa59fb97c84803efbafb47c5` |

#1598 将已测试的候选快进至本地 main。#1599 通过 LA2 SSH 中继在源站私有目录用正式 0.2.42 文件重建双端完整包并核对全部 11 项 SHA-256。

#1601 在 2026-12-08 太平洋时间完成正式发布。公网两端最新清单、Windows 版本公告清单和两份差分清单均与候选一致，Space 下载卡片已更新。旧公告发布器请求遇到统一门户重定向并回退了旧页。随后在原发布锁内向当前统一门户公告文件追加 0.2.43 条目，保留原有条目，源站文件 SHA-256 为 `58e78432899e5f8c0fb64bdf8aa82191b13203de8a140afe1f6ce1d522775e0c`。统一门户入口的登录跳转通过核对。

四份载荷通过源站 HTTP 完整 SHA-256 核验。公网两份差分的首尾区间及两份完整安装包的开头区间与候选一致。完整公网下载因超时未通过复核。源站发布暂存与回滚副本已清理 27 个文件、84,183,971 逻辑字节。本地分两阶段清理 11,786 个文件、2,844,308,752 逻辑字节，原始资料已移除。

## 腾讯云上海镜像

2026-12-08 太平洋时间，#1603 在腾讯云上海 `VM-0-8-ubuntu` 的现有 HTTPS Nginx 上发布独立镜像。原站差分经 LA2 SSH 中继取出，使用上海已有的正式 0.2.42 安装包重建双端 0.2.43。两份完整包和两份差分均与上表的 SHA-256 一致，保留原签名。

- [Windows 镜像清单](https://nuxusaurora.cn/updates/linkos/mirror/windows/latest.json) · [完整安装包](https://nuxusaurora.cn/updates/linkos/windows/0.2.43/LinkOS-0.2.43-setup.exe)
- [Android 镜像清单](https://nuxusaurora.cn/updates/linkos/mirror/android/latest.json) · [完整 APK](https://nuxusaurora.cn/updates/linkos/android/46/LinkOS.apk)

`nginx -t`、HTTPS 回环、两份公网镜像清单及两份差分元数据核对通过。四份公网载荷的全部字节均已校验。Windows 完整包单请求在本机直连和 LA2 各超时一次，随后本机用十段 HTTP 206 重组并通过完整 SHA-256。旧域名 Windows 0.2.33 和 Android 0.2.34 迁移清单的公网字节保持一致。客户端继续使用内置 Space 更新源，本轮只验收镜像分发。

镜像片段只注册两条清单路由，复用既有版本载荷目录。Space 发布器、旧更新入口和应用代码均无该片段依赖。上海发布锁已释放，删除本任务本地 5 个文件、21,055,838 逻辑字节及服务器暂存 14 个文件、105,137,858 逻辑字节，正式镜像文件保留。
