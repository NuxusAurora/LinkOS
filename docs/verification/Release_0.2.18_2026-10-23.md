# LinkOS 0.2.18/code21 · 2026-10-23

用户授权发布服务器。基线main3d519f6，复用本聊天空闲worktree建立codex/release-018；实现 `6d5e944ab2178c1ff12b6c09f1a1f17b0ecd4e0f`。仅原八处版本入口及公告源改变，包含c03621d连接处Wi-Fi/蓝牙切换；业务功能有效证据沿用Connection_Switch_2026-10-23的#977有效子范围/#978/#980，不把发布当作实体RD-094通过。不安装日常、发布GitHub或推送源码。

## 第一阶段

#986通过：核心149零失败、双APK和lint成功；Python发布12+差分5；Rust phone_update相关13、差分错误基线/截断1、最终Windows精确差分1通过（测试crate opt0，依赖release，仅功能不作性能主张）。TS/Vite及原build-release签名NSIS成功，优化release/custom-protocol构建11m07s，有既有unused/deprecation警告。原native源码未变，从#984已验证本地NSIS精确提取helper/DLL复用，候选包内逐字节核对一致。

官方LinkOS_API36/emulator-5580 Android16/API36实际安装本轮两APK：PackageDeltaDeviceTest真实0.2.17→0.2.18 APK重建/原签名集合1通过；联合设置页首次被SystemUI ANR对话框阻挡失败，XML确认后选择Wait，恢复后仅UpdateSettingsDeviceTest1重测通过并查看两截图。原release-delta测试目录及私有同名截图先保全，结束精确恢复；本轮fixture/输出已清、app与自启AVD已停止。Android包名/minSDK31/0.2.18-code21与原证书fc39e241d38b721ca27c853c17c6ca1e4fc8fcd6b32430a1a1b5dbbaacf8b783保持。

原pinned更新公钥Ed25519+BLAKE2b数据/可信注释校验及篡改拒绝通过，受签版本0.2.18；NSIS包内EXE实际版本/隔离API GET /v1/update为0.2.18、更新禁用、无模拟在线设备，合作退出/API清单删除通过；EXE SHA55e6809078b3eac7650dc55f62b6da63c1912f469ea003d9dfae2d73f3a2d53e。使用显式--test-instance release018-20261023，不操作日常身份/绑定/收件。

544项受控运行/协议/脚本/公告输入按CRLF→LF规范化聚合SHA256 `3e1143ca171b86430d028deb5be8b097b0b31df97e163eb85d047f5a4a88d58d`，待导出/合后按同集核验。解耦复查通过：最终diff仅八处版本/发布指导和公告，不引入新依赖或业务状态；更新严格版本门槛经手机更新测试与包校验核验。

## 固定载荷

| 文件 | 字节 | SHA256 |
| --- | ---: | --- |
| LinkOS_0.2.18_x64-setup.exe | 18580846 | `8ee7fb91b2ffeef9ef9209e308a056a411f8ae2f97f37c48c75e1c6cbe57368d` |
| LinkOS.apk | 39279259 | `cea0c9d141e26214514d9f25bf8988149f81096c38ef6c043f3b6d50a61dca6f` |
| windows-from-0.2.17.ldp | 18537140 | `82793b5406755543f1491c18e3f0d639fa445de2691d6ffadccb7646bffda4b8` |
| android-from-0.2.17.ldp | 592473 | `00f6ad36bac932fc8c3f31825508def7831e483c109b7fa387dba8826a1b002e` |

差分基线为正式0.2.17 NSIS SHA572b1025117527d67be39b7fdef43218eefee21d7b7c6d4556312c711690c27c、APK SHA bbcabed4c18b64918548b8c7f31a679caaded90ad6899dca630c7d4158030057；均从原不可变地址完整下载核对。双端Python重建逐字节等于目标；Windows差分18,537,140/完整18,580,846，Android592,473/完整39,279,259，均更小但不泛称大幅节省流量。正式公告采用旧页面SHA守卫下追加，移除新增article后旧页面逐字节一致；源docs/releases/0.2.18.md，双平台版本/下载链接一致，发布前后摘要记录在后续发布节。

当前：第一阶段完成，尚未发布。实体RD-059/060/066更高版本网络更新/系统安装/拒绝中断，以及RD-094真实蓝牙/双端与OEM保持待用户集中真机测试。原始资料/缓存待发布核验后按规则清理。
