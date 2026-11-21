# 旧站 Android 0.2.34 迁移更新（2026-11-21）

## 已完成

旧站 Android 更新清单已从 0.2.33/code36 提升到 0.2.34/code37。0.2.33 内置旧站地址，校验清单中的 APK 地址必须为旧站的规范路径，并关闭 HTTP 重定向。旧站直接提供完整 APK，缺少差分时 0.2.33 会回退至完整下载。安装 0.2.34 后，客户端内置的检查地址切换到 `space.nuxusaurora.com`，下一次检查可获得 0.2.35/code38。

| 入口 | 实际版本 |
| --- | --- |
| [旧站 Android 更新清单](https://nuxusaurora.cn/updates/linkos/android/latest.json) | 0.2.34/code37 |
| [旧站 0.2.34 完整 APK](https://nuxusaurora.cn/updates/linkos/android/37/LinkOS.apk) | 41,378,649 字节 |
| [新站 Android 更新清单](https://space.nuxusaurora.com/updates/linkos/android/latest.json) | 0.2.35/code38 |

复用 [0.2.34 正式发布](Release_0.2.34_2026-11-06.md) 的原始签名 APK，应用实现提交 `3fae95404bb727e6c109b874e5351e19f75756ca`。旧站到新站的整包下载超时后，使用已发布差分的相同字节和旧站 0.2.33 基包重建暂存副本。差分 SHA-256 为 `a2acb8a01d1c5013bc1e7a4f16fac88e6116bc82ffa0ad2b66a232a49268f80c`。旧站发布锁内先放置并核对 APK 可经 HTTPS 直接下载，再原子切换全局清单。

## 验证

- FIFO #1419 通过。用 `apksigner` 核对三个正式 APK 的同一签名证书，证书 SHA-256 为 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`。检查 APK 中实际编译的清单 URL，code36 指向旧站，code37/code38 指向新站。
- 官方 API 36 模拟器 `LinkOS_API36` 以 `adb install -r` 完成 0.2.33 → 0.2.34 → 0.2.35。每次核对包版本与应用私有目录验证文件，应用数据保留。实体手机中的更新界面和系统安装确认待验证。
- 从公网直接请求两站清单均获 HTTP 200，六字段匹配预期，无重定向。旧站完整 APK 下载获 HTTP 200，长度及 SHA-256 与原始发布字节一致。SHA-256 为 `b7c63299c7554b650e305c83304067ea924342bc0126e947fc75ecabc1c67d06`。
- 模拟器已清理并关闭。本机 `.builds/bridge37` 的 13 个任务文件共 166,453,486 逻辑字节，旧站 `/home/ubuntu/linkos-android-bridge-37-20261121` 的 7 个暂存文件共 83,671,447 逻辑字节，均已删除。正式载荷仍可从上述链接下载。
