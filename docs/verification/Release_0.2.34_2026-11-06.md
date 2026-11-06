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
| Windows本地初始差分（未上架） | 19497655 | bc2e3712b7c4c484c5f7d1278cd4deedc4c9170615f8bf208f5a9688ecdd430e |
| Android from0.2.33 | 904322 | a2acb8a01d1c5013bc1e7a4f16fac88e6116bc82ffa0ad2b66a232a49268f80c |

精确基包：Windows0.2.33 19476662字节 `aeb900a4064396900277397774d9c6f048bf8fff8077c9985a1e4290553b1845`；Android36 41361570字节 `d6650d4b21f39267341bd61208e5bc334b0666d8f2bd71659453869c41364810`。NSIS差分近完整包大小，不声称显著节流。

## 交付状态

第一阶段与正式发布已完成。RD-059/060/066/114/115仍待用户集中真机测试。旧客户端固定旧.cn源，本轮不改旧服务器；不保证旧版自动发现跨域新版，首次可从新官网同签覆盖安装，保留系统安装确认。最终发布及清理结果在本文件补记。


## 正式发布与恢复

- #1382将固定f7d8b271243c6af852845e37a38fab5c55577020从eea401c快进本地main，21项已测输入一致、checkout干净。源3fae954的两完整安装包与Android差分均保持上表摘要，不重新签名、不代装日常。
- #1384主发布器仅执行一次并返回published；版本0.2.34/code37、原版本0.2.33及既有组件保持。生产路径与下载卡已更新。源码提交仍3fae95404bb727e6c109b874e5351e19f75756ca，正式release.json第一阶段票为1384，复用#1379同源全套证据。
- 传输更正：SCP/rsync出现慢速/断连，客户端发送进度及子进程退出不能代替服务器实际落盘；按服务器大小与完整SHA核实。停止自有发送器后，仅按/proc中的rsync实参定位并停止本轮三个暂存目录的接收器。利用已到达XZ前缀恢复原NSIS、旧36 APK+原Android差分重建APK；两者完整SHA与第一阶段一致。
- Linux zlib1.3与Windows1.3.1.zlib-ng压缩结果不同，首次生成被原哈希守卫拒绝，未发布该未验证输出。随后实际拉回Linux差分，#1384用产品Rust `signed_candidate_delta_round_trip` 1项通过、逐字节重建同一正式签名NSIS后明示重打包元数据/校验索引/回执。正式Windows差分19497670字节，SHA256 `82af3ddbe320e6f72cbd39baa0a8e7f74852d68f4dc150dd6ce4aa00aaccb7e4`；旧bc2e3712本地候选不得当正式载荷。协议/客户端/签名校验未放宽。
- 原公告发布器一次失败并自动恢复旧磁盘SHA `6157277d31b4c5088aefbcfa1a943ad1cdaaa5ee546ed7b71d2eb757a696416b`：Space nginx既有sub_filter向首个head注入42字节路由脚本，响应与磁盘不同。未关闭注入/路由/登录或改服务配置。修正只调整预期响应，磁盘字节与旧公告保全检查保持。
- #1388 Python发布13/手柄7/游戏12通过，真实旧磁盘/HTTP注入契约通过；修正后公告恢复仅执行一次并返回published。公告源码修正提交 d50e08ddc188dfe098c4e9aeb75e59e6da93c3ec；限定解耦复查通过，适配属于服务器发布层，不改变客户端运行输入，因此复用#1379应用/AVD与#1384实际差分证据，不重复构建客户端。
- #1384五公网JSON（Windows全局/版本清单、Android全局、两差分元数据）与Windows完整NSIS SHA通过；#1388组合读取四载荷全部字节、作品卡/两个平台下载URL、新公告和旧公告保全通过。Python本机SSL EOF读取未计成功，改系统curl IPv4且保留标准TLS证书检查；无降级/跳过验签。其余已完成的实际完整读取在重跑时按精确URL/大小/SHA复用，不把中断流计成功。
- 正式公告磁盘SHA `d750f5335df3a86d60c643361755eedc904771690527882b9efe62798aa88753`，移除本轮文章后原公告字节SHA仍6157277。公网响应SHA 791938748165736f0a6ecb385fe53e94566538a0aecfa34d3d4d561a222d43d0（含原路由注入）。
- 下载： https://space.nuxusaurora.com/updates/linkos/windows/0.2.34/LinkOS-0.2.34-setup.exe ； https://space.nuxusaurora.com/updates/linkos/android/37/LinkOS.apk 。公告 https://space.nuxusaurora.com/projects/linkos/updates/ 。主站入口 https://space.nuxusaurora.com/#tools 。未将Aurora控制API用于LinkOS。

## 清理与限制

- 服务器49文件129467684逻辑字节本轮暂存/压缩分片/辅助脚本/临时回滚备份已删，精确范围为/home/jacky下linkos-release/parts/small-034-20261106及本轮notes/delta辅助文件、/var/backups/nuxus-homepage/linkos-0.2.34-20261106105644；正式/opt载荷与历史版本保持。
- 本地13956文件4575666871逻辑字节任务包、原始证据、传输片段、构建输出与隔离profile已删除；两条自有依赖junction仅解除，共享目标保持。精确根为D:/tool/LinkOS/.builds/release-new-site-20261106、任务worktree内.tools/android构建缓存/windows生成输出及%LOCALAPPDATA%/LinkOS/TestInstances/release-new-site。缓存目录已确认不存在，不以逻辑字节数宣称精确磁盘净释放量。
- 原始日志、截图、报告、包、传输清单在清理后不可复查；仅本记录保留版本/票号/摘要/结论，按维护配方可重建。原USB primary源码checkout和其他活动任务/共享依赖保持。本任务普通checkout在完成合入且无依赖后按Git流程回收。
- 第二阶段RD-059/060/066/114/115仍待用户集中：真实系统更新/原身份信任收件保持、USB授权/拔线/撤销、OEM后台、画面和输入手感、实际原生客户端网络。发布/签名/模拟器不等于实体通过。不推送Git，不安装日常客户端，不触碰旧.cn服务器。

## 最终本地合入与checkout回收

#1390将固定580c96314da0c6df41ae79ddd440234674092fcc从f7d8b271243c6af852845e37a38fab5c55577020快进main，已核干净与仅文档/已测公告脚本差异；应用正式载荷仍源3fae954，不代表后续main新功能已发布。合入票释放后，普通worktree D:/tool/LinkOS/.worktrees/release-new-site 已经git worktree remove，磁盘确认不存在；已合并codex/release-new-site分支以-d回收，源码和全部提交由main保留。原USB primary与其他任务checkout保持。#1391仅静态文档收尾，不扩展功能或真机结论；无推送、无活动测试/安装/发布依赖。
