# LinkOS 0.2.34 / Android code37 新官网发布

用户授权新官网 https://space.nuxusaurora.com；AuroraHarness项目只读核实。实现 `3fae95404bb727e6c109b874e5351e19f75756ca`，基线 `eea401c64752201693e712815ef606d7a5ce6f13`。普通独立worktree `D:/tool/LinkOS/.worktrees/release-new-site` / `codex/release-new-site`；不代装日常、不推送Git。

主更新入口与新公告固定新域名。可选组件旧域名规范字段属于既有签名载荷，不改签名/已安装记录，仅在有界下载适配器映射原固定LinkOS路径到新HTTPS地址；原禁止重定向、验签、包名、版本及体积边界保持。限定解耦审查通过：源选择由更新/下载/发布层拥有，业务服务与签名原文不依赖官网UI，无账户/跨项目新增依赖。

服务器jackysvr1，复用本机SSH配置；载荷 `/opt/linkos-updates`，官网 `/var/www/nuxus-homepage/cn-current`，配置 `/etc/aurora-space/nginx`；`/opt/aurora-space-nginx/nginx -t -c /etc/aurora-space/nginx/nginx.conf`，reload `aurora-space-nginx`。保持原aurora-release.lock/发布器、不可变旧版本、原子切换及回滚；不改登录、Aurora控制API、数据库/其他产品。

## 第一阶段 #1379

- 官方LinkOS_API36 / emulator-5580 / Android API36；全局独占资格后冻结源码。Gradle/Cargo/原生/候选包隔离输出。Python发布13/路由5/差分5/手柄7/游戏12通过；Node38、core210、Rust290通过，29项忽略不计通过；双APK、lint0错误57警告6提示、TypeScript/Vite/原生媒体/签名NSIS构建通过。
- Rust `update_delta::tests::signed_candidate_delta_round_trip` 与 `desktop_update::tests::signed_installer_and_tamper_rejection` 各1通过：实际0.2.33→0.2.34完整NSIS重建逐字节一致、正式原签名、篡改拒绝。
- 实际同签APK安装API36；PackageDeltaDeviceTest/ReleaseNotesDeviceTest/UpdateSettingsDeviceTest共4通过：APK差分/原签名集合/包名/code37、错hash清理、最新/历史公告及更新/音频开关。实际截图已检查0.2.34、USB、双平台及新域名，无遮挡。
- 正式NSIS解压EXE以 `--test-instance release-new-site` 启动，API `/v1/update` 报0.2.34且禁自动更新；`/v1/usb` 初始idle/无设备，不碰日常实例。
- 更正：启动早期AVD offline读取未计成功，正常启动后才实际四测；外部am start非导出Activity被拒绝，未改导出权限，以instrumentation截图检查。私有截图经exec-out/run-as读取；失败cp不计通过。
- 自有EXE经stop-request结束；本轮AVD/差分目录清理后释放1379。21项LF归一源码/配置/公告集合SHA256 `42b30982037178c3276e04d8b343d04d1bcf325564cacf0d2ce1cbeed98d9dc2`，后续文档不改已测输入。

| 载荷 | 字节 | SHA256 |
| --- | ---: | --- |
| Windows0.2.34 NSIS | 19540978 | bd695d5399ad9f27edeb49a3244a73823a6f55dbccf1269377bffa2223e9bcd1 |
| Android37 APK | 41378649 | b7c63299c7554b650e305c83304067ea924342bc0126e947fc75ecabc1c67d06 |
| Windows from0.2.33 | 19497655 | bc2e3712b7c4c484c5f7d1278cd4deedc4c9170615f8bf208f5a9688ecdd430e |
| Android from0.2.33 | 904322 | a2acb8a01d1c5013bc1e7a4f16fac88e6116bc82ffa0ad2b66a232a49268f80c |

精确基包：Windows0.2.33 19476662字节 `aeb900a4064396900277397774d9c6f048bf8fff8077c9985a1e4290553b1845`；Android36 41361570字节 `d6650d4b21f39267341bd61208e5bc334b0666d8f2bd71659453869c41364810`。NSIS差分近完整包大小，不声称显著节流。

## 交付状态

第一阶段通过，待固定导出、main合入及公网发布。RD-059/060/066/114/115仍待用户集中真机测试。旧客户端固定旧.cn源，本轮不改旧服务器；不保证旧版自动发现跨域新版，首次可从新官网同签覆盖安装，保留系统安装确认。最终发布及清理结果在本文件补记。
