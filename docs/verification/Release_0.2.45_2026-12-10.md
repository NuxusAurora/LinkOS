# LinkOS 0.2.45 / Android code48

候选源码 `906aea7b66ec257e94f20637e723824f0e3f333e`。包含 Windows 设备管理改版及 Android 聊天气泡复制、媒体多选。功能证据见 [RD-140 和 RD-141](Real_Device_Pending.md#rd-140-android-聊天气泡复制与媒体多选待用户集中真机测试)。

#1622 通过 Windows Node 40 项、TS/Vite 生产构建、Rust 305 项（31 项默认忽略）、Python 26 项和 Android 核心 216 项。Android 16/API36 的独立数据目录从正式 0.2.44/code47 同签覆盖到 0.2.45/code48，11 项仪器测试通过，包括重建正式基线 APK、检查原签名与篡改拒绝。仪器汇总的实际计数为 11，首轮脚本预期计数已按逐项通过回执复核。测试模拟器已关闭。

Windows 原签名验证、公钥验签与篡改拒绝、由 0.2.44 重建 NSIS 的 Rust 解析验证通过。Tauri 在 NSIS 内的 EXE 写入三个类型标记字节，已逐字节核对。实际包内 EXE SHA-256 为 `0b054d734fab4530f736728bfdeecc931ca07da78268d9ebb6ab2f5ea9340f74`，独立实例 API 返回 0.2.45，实例已退出。

| 签名候选载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| Windows NSIS | 20499256 | `99b28fcc87738225d8f5a293cec9a80d82c6511cc44ceb8a5c938176cf3f0435` |
| Android APK | 42601177 | `9e81737bffae01320ae733d774e55ea19d3fb60909711588cb22eade657d9b2a` |
| Windows 0.2.44 差分 | 20456256 | `de66cecf6ec29e5da820e3c235c3431fa905445eb48dfe4df485dd80092a38ba` |
| Android 0.2.44 差分 | 1118862 | `bf42969f63094c0f6c689b069070ce373b7a329be1753561530816b3e5b6ddd5` |

限定解耦复核通过。发布提交集中于八处版本入口和版本公告，生产发布器读取经候选 SHA-256 固定的完整包、差分和原格式清单。

## 正式发布

2026-12-10（太平洋时间），#1623 将固定候选 `40f6da0be090` 快进到本地 main。#1624 在 jackysvr1 和腾讯云上海的私有暂存目录从线上 0.2.44 重建两端完整包，两站各核对 11 项暂存文件。

Space 主站已切换到 0.2.45/code48，下载卡片和统一门户公告已更新。公告原页 SHA-256 为 `2aea479dd89ca1d642cd4cc11d2e872700c635d9f65e85ea6a64cd6cd0576ab6`，追加本版后的 SHA-256 为 `f3f13f7a542032da6342cbf19a0d51bfb3c669f16e026d5b16a2b594e83ac295`。旧公告地址按预期跳转统一门户，匿名访问转登录。源站 HTTP 返回的四份载荷 SHA-256 均已核对。

上海镜像已用现有 Nginx 配置上线，两站 10 份公网清单及 8 份公网完整包与差分的完整 SHA-256 均通过。单次补充 LA2 读取上海 APK 超时，公网分段读取覆盖全部字节并校验通过。旧迁移入口继续返回 Windows 0.2.33 与 Android 0.2.34。实际设备管理和厂商图库仍待 RD-141 和 RD-140 集中验收。

- [Space Windows](https://space.nuxusaurora.com/updates/linkos/windows/0.2.45/LinkOS-0.2.45-setup.exe) · [Space Android](https://space.nuxusaurora.com/updates/linkos/android/48/LinkOS.apk)
- [上海 Windows](https://nuxusaurora.cn/updates/linkos/windows/0.2.45/LinkOS-0.2.45-setup.exe) · [上海 Android](https://nuxusaurora.cn/updates/linkos/android/48/LinkOS.apk)

本地候选、编译缓存、测试实例和原始验证资料已清理，共 15,603 个文件、4,483,437,560 逻辑字节。主站暂存及发布备份清理 26 个文件、84,786,050 逻辑字节，上海暂存清理 17 个文件、84,715,433 逻辑字节。
