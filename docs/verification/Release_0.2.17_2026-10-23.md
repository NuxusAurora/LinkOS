# LinkOS 0.2.17 / code20 · 2026-10-23

用户明确授权发布现有服务器。基线main `be83a2d60064f1b63ef78952d9bf99988e69be7f`，复用本聊天空闲worktree并建立`codex/release-017`；实现 `584e261935588cff5af57fb5d9ff99dcf1a8b157`。仅递增原八处版本及新增docs/releases/0.2.17.md，包含已合入防火墙、相册控制及电话通知操作。功能有效证据分别沿用#964/#952/#956；真实UAC/蓝牙/OEM/原通知与清理授权仍唯一真机清单，不以发布替代验收。不安装日常两端、不发布GitHub、不推送Git。

## 第一阶段

#967通过：Python发布12/差分5、Kotlin核心146、双APK/lint（0错误、56警告、6提示），原minSdk31/包名与证书SHA256 `fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783`保持。原生DLL实际COM激活、Start/RequestSample/Stop、二维样本/JPEG缩放及缺失/陈旧黑帧通过；Windows防火墙6/手机更新8/差分错误基线截断1、最终原pinned公钥签名/受签版本及篡改拒绝1、真实Windows差分1通过。TS/Vite和同签完整NSIS构建成功。

官方LinkOS_API36/emulator-5580 Android16/API36安装本轮两APK后，UpdateSettingsDeviceTest1及PackageDeltaDeviceTest真实APK重建/版本/原签名集合1通过；两设置截图实际查看。AVD存在此前release-delta目录，首次环境预检拒绝覆盖（未运行产品测试），随后同设备精确改名保全、测试后恢复原目录/文件名/长度；原SYSTEM_ALERT_WINDOW=allow恢复。本轮生成的私有截图清理，自有AVD已关闭。

签名NSIS提取EXE的FileVersion/ProductVersion及实际隔离release017的GET /v1/update均0.2.17，更新禁用；GET /v1/firewall可读、授权POST在测试实例返回409且无弹窗，合作退出/API清单删除通过。实际提取EXE SHA256 `285f02b872c0ea62857e850d77fb5de35760c7124726053a16379a27fe7580d6`。没有普通实例UAC写规则、真实NSIS安装或手机实体联通。

469项本轮受控运行/协议/脚本/版本/公告输入（CRLF→LF规范化）聚合SHA256 `a2b0c339c5eb9612324ab39cdf7995ca039b8287e3740c1f3dfee4f08fb81afa`；结束核对不变。解耦通过：八处版本/公告只改变发布身份与文案，复用原构建/签名/差分/发布职责，不改业务状态、信任、系统授权或更新协议；版本门槛经手机更新回归验证。

## 固定载荷

| 文件 | 字节数 | SHA256 |
| --- | ---: | --- |
| LinkOS-0.2.17-setup.exe | 18583377 | `572b1025117527d67be39b7fdef43218eefee21d7b7c6d4556312c711690c27c` |
| LinkOS.apk | 39262871 | `bbcabed4c18b64918548b8c7f31a679caaded90ad6899dca630c7d4158030057` |
| windows-from-0.2.16.ldp | 18539622 | `0a2fbda79ed9c2cef1fbe93cc16ed3d4b7ac8c95e58d882a2a52c145979f0f07` |
| android-from-0.2.16.ldp | 681462 | `caece8757dfbffab9f4ad8d144f175bc0e6e6d7d77ef282fa7d640cc3fad6752` |

基线为服务器正式0.2.16 NSIS SHA `09d5d375bf30f21e656526346c9a82eaf7698bb0e690fcafcf24a422efae6b5a`及APK SHA `1663f068fd28761afef020af20c66a892a138a87c566cf8888faf0f65021a998`，原始下载均已核对。#968最终导出再次逐字节重建双patch并通过publisher.validate。首次导出命令误填完整SHA，被回执守卫在创建输出前拒绝；更正为实际SHA后通过，未影响候选或服务器。

公告采用实际在线页面的追加保留方式：原SHA `6da2bc46aaf1bd5a38d5fc680d1b70ddea4e47572910f95d5825ce703cf33381`，新SHA `05ddbabd42bed17c14c316a3010260b8fbcfdf391a7c358b1e75b9b7e496e1f4`，Markdown源SHA `34ea3e3016eb4f46a81ffc434982ddd443a84242d8f416949b0a0581dbdc0917`；移除新增article后原页面逐字节一致，Windows0.2.17/Androidcode20链接与包身份一致，不重跑首次页面生成器、不改通用官网源码。

## 发布与清理

当前仅本地候选已验证，待FIFO合入、一次正式上传/发布及四公网JSON/四完整SHA/同版本公告/官网卡片核验。原始任务载荷/日志/截图/备份与独占构建缓存待发布无依赖后清理；正式新旧服务器载荷保持。管理工具此前将本聊天worktree视为primary，不能删除，后续按实际结果记录。唯一真机清单保持待集中，发布不自动关闭旧条目。
