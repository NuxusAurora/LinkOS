# LinkOS 0.2.44 / Android code47

候选源码 `1ac2b7fd08e693be113638759919b24c2ace93c6`，包含 Windows 蓝牙配对码答复、RFCOMM 短写续写和主窗口拖放。功能回归见 [RD-139](Real_Device_Pending.md#rd-139--windows-蓝牙传输与主窗口拖放待用户集中真机测试)。

#1609 通过 Node 40 项、TypeScript/Vite、Windows Rust 305 项（另有 31 项忽略）、发布契约等 Python 21 项、Android 核心 215 项和两份 APK。Android 16/API36 从正式 0.2.43/code46 同签覆盖安装后通过 7 项更新仪器测试，包括从旧 APK 实际重建。Windows 从正式 0.2.43 重建签名安装包并通过生产 Rust 解析器、原更新公钥与篡改拒绝测试。签名 NSIS 内实际 EXE 的隔离 API 返回 0.2.44，EXE SHA-256 为 `2d1a71b2c8b91aa343b6af99a05d8a0ca851c592b028a92e24b02e8583869ea0`。首轮仪器和隔离 API 命令的参数核对问题已更正并复测。

| 签名候选载荷 | 字节 | SHA-256 |
| --- | ---: | --- |
| Windows NSIS | 20481165 | `4a127ae7f091964526d24e178b4fbf2696199bb1ca77d47c29666d61f9be4992` |
| Android APK | 42584166 | `896bea95800fc8d1cde40914114a7cc0379d81e8121479331030e3745e7cc5ee` |
| Windows 0.2.43 差分 | 20438234 | `681da69e5353e34bb7b1ebfa61ebd850b430eb90055b1f686d7e3e3c2e3c8905` |
| Android 0.2.43 差分 | 53206 | `327e1d1d99256b70f8d9a12bb38b0bd4f26aa30e1006bf11b89c390cf1284656` |

#1610 把签名候选及记录快进到本地 main。#1611 经 LA2 中继在 jackysvr1 以及腾讯云上海各用已发布 0.2.43 文件重建双端完整包。两边全部 11 项包和配置 SHA-256 通过，上传和暂存票已关闭。

待源站 sudo 授权后运行原发布器、在统一门户追加公告，再切换上海镜像。两个公网最新 Android 清单仍返回 0.2.43/code46。两个服务器的私有暂存路径分别为 `/home/jacky/linkos-release-044-20261209` 和 `/home/ubuntu/linkos-release-044-20261209`，本地固定发布导出位于 `D:/tool/LinkOS/.builds/release-044-20261209/release`。已清理 15,484 个编译及测试文件，共 4,111,970,867 逻辑字节。保留待发布的签名载荷、暂存和必要回执。
